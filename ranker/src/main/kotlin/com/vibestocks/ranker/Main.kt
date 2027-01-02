package com.vibestocks.ranker

import com.vibestocks.core.Asset
import com.vibestocks.core.AssetType
import com.vibestocks.core.PriceHistory
import com.vibestocks.core.Ranked
import com.vibestocks.core.RankedAsset
import com.vibestocks.core.RankedFile
import com.vibestocks.core.UniverseParser
import com.vibestocks.core.YahooParser
import java.io.File
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import java.time.LocalDate
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * Builds ranking.json.gz. The core list (the curated assets, every ETF and every share on Xetra except
 * Germany's smallest, the larger Hong Kong shares and China's CSI 300) is refreshed each night; the long tail (smaller German shares and every other
 * common stock listed in the US) a batch at a time, so Yahoo never sees a big burst of requests.
 *
 * Usage: ranker --curated assets.json --out ranking.json.gz [--previous old.json.gz] [--minutes 150]
 *        [--extended 2500] [--rate 3]
 */
fun main(args: Array<String>) {
    val opt = args.toList().zipWithNext().filter { it.first.startsWith("--") }.associate { it.first.drop(2) to it.second }
    val curated = File(opt["curated"] ?: "app/src/main/assets/assets.json")
    val out = File(opt["out"] ?: "ranking.json.gz")
    val previous = opt["previous"]?.let(::File)?.takeIf { it.exists() && it.length() > 0 }
    val minutes = opt["minutes"]?.toLong() ?: 150
    val extendedBatch = opt["extended"]?.toInt() ?: 2500
    val rate = opt["rate"]?.toDouble() ?: 3.0
    // The short-term Bets list is a separate run: --bets bets.json.gz --ranking ranking.json.gz
    opt["bets"]?.let { BetsRun(File(opt["ranking"] ?: "ranking.json.gz"), File(it), opt["minutes"]?.toLong() ?: 70, rate).run(); return }
    Ranker(curated, out, previous, minutes, extendedBatch, rate).run()
}

class Ranker(
    private val curatedFile: File,
    private val out: File,
    private val previousFile: File?,
    minutes: Long,
    private val extendedBatch: Int,
    rate: Double,
) {
    private val started = System.currentTimeMillis()
    private val deadline = started + minutes * 60_000
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()
    private val loggedBusy = AtomicInteger()
    private val gapMs = (1000 / rate).toLong()
    private val today = LocalDate.now().toEpochDay()
    private val busyStreak = AtomicInteger()
    @Volatile private var blocked = false

    fun run() {
        val candidates = universe()
        val prev = previousFile?.let { f ->
            runCatching { Ranked.decode(GZIPInputStream(f.inputStream()).bufferedReader().readText()) }
                .onFailure { log("Previous file unreadable: ${it.message}") }.getOrNull()
        }
        val prevBy = prev?.assets?.associateBy { it.symbol }.orEmpty()
        log("Previous file: ${prevBy.size} assets")

        val fx = fx(prev?.fx.orEmpty())
        log("FX: ${fx.size} currencies")

        val core = candidates.filter { !it.extended }
        // Long tail: never fetched first, then the longest ago.
        val ext = candidates.filter { it.extended }
            .sortedBy { prevBy[it.asset.symbol]?.updated ?: Long.MIN_VALUE }
            .take(extendedBatch)
        val fresh = fetchAll(core, "core") + fetchAll(ext, "long tail")

        val bySymbol = LinkedHashMap<String, RankedAsset>()
        val wanted = candidates.associateBy { it.asset.symbol }
        for (c in candidates) {
            val r = fresh[c.asset.symbol] ?: prevBy[c.asset.symbol]?.withAsset(c)?.checked() ?: continue
            bySymbol[c.asset.symbol] = r
        }
        // A source that failed tonight must not wipe its assets: keep last month's numbers.
        for ((s, r) in prevBy) if (s !in bySymbol && s !in wanted && today - r.updated <= 30) bySymbol[s] = r.checked()
        val dates = runCatching { earningsCalendar() }.onFailure { log("Earnings calendar: failed: ${it.message}") }.getOrDefault(emptyMap())
        val names = candidates.associate { it.asset.symbol to it.asset.name }
        val cleaned = Guard.clean(bySymbol.values.filter { it.spark.size >= 2 }, today, names)
        log("Left out: ${cleaned.geared} leveraged, short or knock-out products, ${cleaned.dead} listings without a price for ${Guard.MAX_PRICE_AGE_DAYS}+ days")
        val single = Asia.dropTwins(cleaned.assets)
        log("Hong Kong and China: ${single.count { it.symbol.endsWith(".HK") }} and ${single.count { Asia.isMainland(it.symbol) }} in the list, ${cleaned.assets.size - single.size} mainland twins left out")
        val assets = single.map { a -> a.copy(earnings = Sources.earningsFor(a, dates)) }
        log("Earnings dates: ${dates.size} companies in the calendar, ${assets.count { it.earnings != null }} assets tagged")
        log("Looks wrong (not scored in the app): ${assets.count { it.suspect != null }}")
        Guard.shrinkProblem(assets.size, prev?.assets?.size)?.let { problem ->
            log(problem)
            System.getenv("GITHUB_STEP_SUMMARY")?.let { File(it).appendText("## Ranked list NOT published\n\n$problem\n") }
            kotlin.system.exitProcess(2)
        }
        val file = RankedFile(built = System.currentTimeMillis(), pricesDay = Guard.pricesDay(assets, today), fx = fx, assets = assets)
        GZIPOutputStream(out.outputStream()).bufferedWriter().use { it.write(Ranked.encode(file)) }

        val scored = assets.count { it.metrics != null }
        val fresh24 = assets.count { it.updated == today }
        val summary = """
            |Assets in file: ${assets.size} (${assets.count { !it.extended }} core, ${assets.count { it.extended }} long tail)
            |Scored (2+ years of history): $scored
            |Refreshed tonight: $fresh24 of ${core.size + ext.size} tried${if (blocked) " (stopped early: Yahoo kept saying busy)" else ""}
            |Long tail still never loaded: ${candidates.count { it.extended && it.asset.symbol !in bySymbol }}
            |File size: ${out.length() / 1024} KB, took ${(System.currentTimeMillis() - started) / 60_000} min
        """.trimMargin()
        log(summary)
        System.getenv("GITHUB_STEP_SUMMARY")?.let { File(it).appendText("## Ranked list\n\n```\n$summary\n```\n") }
    }

    /** Keeps names, types and broker hints from tonight's sources over the stored ones. */
    private fun RankedAsset.withAsset(c: Candidate) =
        copy(name = c.asset.name.takeIf { it.isNotBlank() } ?: name, type = RankedAsset.legacy(c.asset.type), kind = RankedAsset.kindOf(c.asset.type), isin = c.asset.isin ?: isin,
            region = c.asset.region ?: region, brokers = c.asset.brokers, extended = c.extended)

    // ---------- universe ----------

    private fun universe(): List<Candidate> {
        val list = ArrayList<Candidate>()
        val curated = UniverseParser.parse(curatedFile.readText()).assets
        list += curated.map { Candidate(it, false, "curated") }
        log("Curated: ${curated.size}")

        val curatedIsins = curated.mapNotNull { it.isin }.toSet()
        val xetra = runCatching { xetraRows() }.onFailure { log("Xetra: failed: ${it.message}") }.getOrDefault(emptyList())
        val xetraUsNames = HashSet<String>()
        if (xetra.isNotEmpty()) {
            log("Xetra: ${xetra.size} instruments; types: " + xetra.groupingBy { it.type }.eachCount().entries.sortedByDescending { it.value }.take(15).joinToString { "${it.key}=${it.value}" })
            val etfs = xetra.filter { Sources.isEtf(it) && !Sources.isGeared(it) }
            val etcs = xetra.filter { Sources.isCommodity(it) && !Sources.isGeared(it) && it.isin !in curatedIsins }
            log("Xetra: left out ${xetra.count { (Sources.isEtf(it) || Sources.isCommodity(it)) && Sources.isGeared(it) }} leveraged, short or knock-out products")
            val german = xetra.filter { Sources.isShare(it) && it.isin.startsWith("DE") }
            // Foreign shares on Xetra: the big names of the US, Europe and beyond, quoted in euros.
            val foreign = xetra.filter { Sources.isShare(it) && !it.isin.startsWith("DE") && it.isin !in curatedIsins }
            val haveGroups = german.any(Sources::inDaxFamily)
            log("Xetra: ${etfs.size} ETFs, ${etcs.size} commodity ETCs, ${german.size} German shares (DAX family known: $haveGroups), ${foreign.size} foreign shares")
            list += etfs.map { Candidate(Asset(it.mnemonic + ".DE", Sources.prettyName(it.name), it.isin, AssetType.ETF, region = "EU"), false, "Xetra ETFs") }
            list += etcs.map { Candidate(Asset(it.mnemonic + ".DE", Sources.prettyName(it.name), it.isin, AssetType.COMMODITY, region = "EU"), false, "Xetra ETCs") }
            list += german.map {
                Candidate(Asset(it.mnemonic + ".DE", Sources.prettyName(it.name), it.isin, AssetType.STOCK, region = "DE"),
                    haveGroups && !Sources.inDaxFamily(it), "Xetra shares")
            }
            list += foreign.map {
                Candidate(Asset(it.mnemonic + ".DE", Sources.prettyName(it.name), it.isin, AssetType.STOCK,
                    region = if (it.isin.startsWith("US")) "US" else it.isin.take(2)), false, "Xetra foreign")
            }
            foreign.filter { it.isin.startsWith("US") }.forEach { xetraUsNames += Sources.nameKey(it.name) }
        }
        // The larger Hong Kong shares, unless Xetra or the curated list has them already.
        val haveIsins = curatedIsins + xetra.filter(Sources::isShare).map { it.isin }
        val hkRows = runCatching { Asia.readXlsx(getBytes(Asia.HKEX_LIST)) }.onFailure { log("Hong Kong: failed: ${it.message}") }.getOrDefault(emptyList())
        val hk = Asia.parseHkex(hkRows)
        val hkNew = hk.filter { it.isin !in haveIsins }
        log("Hong Kong: ${hkRows.size} rows, ${hk.size} larger shares, ${hkNew.size} new")
        if (hk.isEmpty()) hkRows.take(5).forEach { log("  Hong Kong row: ${it.joinToString("|").take(300)}") }
        list += hkNew.map { Candidate(it, false, "Hong Kong") }
        // The biggest mainland companies; those also listed in Hong Kong drop out once their names are known.
        val csi = runCatching { Asia.parseCsi300(get(Asia.CSI300_PAGE)) }.onFailure { log("CSI 300: failed: ${it.message}") }.getOrDefault(emptyList())
        log("CSI 300: ${csi.size} companies")
        list += csi.map { Candidate(it, false, "CSI 300") }

        // The long tail: every other common stock listed in the US.
        val curatedSymbols = curated.map { it.symbol.uppercase() }.toSet()
        val curatedNames = curated.map { Sources.nameKey(it.name) }.toSet()
        for (f in US_LISTS) {
            val us = runCatching { Sources.parseNasdaqTrader(get(f)) }.onFailure { log("US list $f: failed: ${it.message}") }.getOrDefault(emptyList())
            // Skip companies already in the list through Xetra or the curated list.
            val fresh = us.filter { it.symbol.uppercase() !in curatedSymbols && Sources.nameKey(it.name).let { k -> k !in xetraUsNames && k !in curatedNames } }
            log("US list ${f.substringAfterLast('/')}: ${us.size} common stocks, ${fresh.size} new")
            list += fresh.map { Candidate(it, true, "US listings") }
        }

        // First source wins: curated names and ISINs beat the lists.
        val seen = HashSet<String>()
        val unique = list.filter { seen.add(it.asset.symbol.uppercase()) }
        log("Universe: ${unique.size} (${unique.count { !it.extended }} core, ${unique.count { it.extended }} long tail)")
        return unique
    }

    /**
     * Upcoming results dates of US-listed companies from Nasdaq's public earnings calendar, one request
     * per weekday for the next 8 weeks. Keyed by ticker and by [Sources.nameKey], so Xetra listings of
     * the same companies (MSF.DE for Microsoft) get them too.
     */
    private fun earningsCalendar(): Map<String, Long> {
        val out = HashMap<String, Long>()
        var day = LocalDate.now()
        var failures = 0
        repeat(56) {
            day = day.plusDays(1)
            if (day.dayOfWeek.value >= 6) return@repeat
            val body = runCatching { get("https://api.nasdaq.com/api/calendar/earnings?date=$day") }
                .onFailure { e -> if (++failures <= 2) log("Earnings calendar $day: ${e.message}") }.getOrNull() ?: return@repeat
            for ((sym, name) in Sources.parseNasdaqEarnings(body)) {
                out.putIfAbsent("T:" + sym.uppercase(), day.toEpochDay())
                out.putIfAbsent("N:" + Sources.nameKey(name), day.toEpochDay())
            }
            Thread.sleep(300)
            if (failures > 10) return out
        }
        return out
    }

    private fun xetraRows(): List<Sources.XetraRow> {
        for (page in XETRA_PAGES) {
            val html = runCatching { get(page) }.getOrNull() ?: continue
            val link = Sources.xetraCsvLink(html) ?: continue
            log("Xetra list: $link")
            return Sources.parseXetra(get(link, csv = true))
        }
        throw IllegalStateException("no link to allTradableInstruments.csv found")
    }

    // ---------- prices ----------

    private fun fx(previous: Map<String, Double>): Map<String, Double> {
        val out = HashMap<String, Double>(previous)
        out["EUR"] = 1.0
        for (cur in CURRENCIES) {
            val rate = runCatching { YahooParser.parseChart(yahoo(YahooParser.chartUrl("EUR$cur=X", "5d", "1d"))).points.lastOrNull()?.close }.getOrNull()
            if (rate != null && rate > 0) out[cur] = Ranked.sig(1 / rate)
            pause()
        }
        return out
    }

    private fun fetchAll(list: List<Candidate>, label: String): Map<String, RankedAsset> {
        val result = java.util.concurrent.ConcurrentHashMap<String, RankedAsset>()
        val done = AtomicInteger()
        val failed = AtomicInteger()
        val pool = Executors.newFixedThreadPool(3)
        val next = AtomicInteger()
        val lock = Object()
        var lastStart = 0L
        repeat(3) {
            pool.submit {
                while (true) {
                    val i = next.getAndIncrement()
                    if (i >= list.size || blocked || System.currentTimeMillis() > deadline) break
                    // Global pacing: at most `rate` requests a second across all threads.
                    synchronized(lock) {
                        val wait = lastStart + gapMs - System.currentTimeMillis()
                        if (wait > 0) Thread.sleep(wait)
                        lastStart = System.currentTimeMillis()
                    }
                    val c = list[i]
                    try {
                        val h = history(c.asset.symbol)
                        val named = c.asset.copy(name = if (c.source == "curated") c.asset.name else h.name?.takeIf { it.isNotBlank() } ?: c.asset.name)
                        Ranked.summarize(named, h, today, c.extended)?.let { result[c.asset.symbol] = it }
                    } catch (e: Exception) {
                        failed.incrementAndGet()
                        if (failed.get() <= 25) log("  ${c.asset.symbol}: ${e.message}")
                    }
                    val n = done.incrementAndGet()
                    if (n % 250 == 0) log("$label: $n of ${list.size}, ${failed.get()} failed")
                }
            }
        }
        pool.shutdown()
        pool.awaitTermination(1, java.util.concurrent.TimeUnit.DAYS)
        log("$label: ${result.size} refreshed, ${failed.get()} failed, ${list.size - done.get()} not tried")
        return result
    }

    private fun history(symbol: String): PriceHistory {
        val chart = try {
            YahooParser.parseChart(yahoo(YahooParser.chartUrl(symbol, "max", "1mo")))
        } catch (e: YahooParser.YahooException) {
            YahooParser.parseChart(yahoo(YahooParser.chartUrl(symbol, "max", "1mo", explicitPeriod = false)))
        }
        return PriceHistory(symbol, chart.currency, chart.name, chart.points, emptyList(), chart.dividends, chart.lastTradeDay)
    }

    /** A Yahoo request with backoff; after many "busy" answers in a row the run stops asking. */
    private fun yahoo(url: String): String {
        var attempt = 0
        while (true) {
            if (blocked) throw IllegalStateException("stopped: Yahoo busy")
            val resp = runCatching { send(url) }.onFailure { if (loggedBusy.incrementAndGet() <= 3) log("Yahoo request failed: $it") }.getOrNull()
            if (resp != null && (resp.code == 200 || (resp.code == 404 && resp.body.contains("\"chart\"")))) {
                busyStreak.set(0)
                return resp.body
            }
            val code = resp?.code ?: -1
            if (resp != null && loggedBusy.incrementAndGet() <= 3) log("Yahoo HTTP $code for $url: ${resp.body.take(200).replace('\n', ' ')}")
            if (code in 400..499 && code != 429) throw IllegalStateException("HTTP $code")
            if (busyStreak.incrementAndGet() > 40) { blocked = true; log("Yahoo keeps refusing (HTTP $code); stopping for tonight") }
            if (attempt >= 3) throw IllegalStateException("HTTP $code after retries")
            attempt++
            Thread.sleep(5_000L * attempt * attempt)
        }
    }

    private class Resp(val code: Int, val body: String)

    private fun send(url: String, csv: Boolean = false, browser: Boolean = false): Resp {
        val req = Request.Builder().url(url)
            .header("User-Agent", if (browser) BROWSER_UA else UA)
            .header("Accept", if (csv) "text/csv,text/plain,*/*" else if (browser) "text/html,*/*" else "application/json")
            .build()
        return http.newCall(req).execute().use { Resp(it.code, it.body?.string().orEmpty()) }
    }

    private fun get(url: String, csv: Boolean = false): String {
        val r = send(url, csv, browser = true)
        if (r.code != 200) throw IllegalStateException("HTTP ${r.code} for $url: ${r.body.take(200).replace('\n', ' ')}")
        return r.body
    }

    private fun getBytes(url: String): ByteArray {
        val req = Request.Builder().url(url).header("User-Agent", BROWSER_UA).header("Accept", "*/*").build()
        return http.newCall(req).execute().use { r ->
            if (r.code != 200) throw IllegalStateException("HTTP ${r.code} for $url")
            r.body?.bytes() ?: ByteArray(0)
        }
    }

    private fun pause() = Thread.sleep(gapMs)

    private fun log(s: String) = println("[${(System.currentTimeMillis() - started) / 1000}s] $s")

    companion object {
        /** The app's user agent: Yahoo answers it. */
        const val UA = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120 Mobile Safari/537.36"
        const val BROWSER_UA = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124 Safari/537.36"
        val US_LISTS = listOf(
            "https://www.nasdaqtrader.com/dynamic/SymDir/nasdaqlisted.txt",
            "https://www.nasdaqtrader.com/dynamic/SymDir/otherlisted.txt",
        )
        val XETRA_PAGES = listOf(
            "https://www.xetra.com/xetra-en/instruments/instruments-traded-on-xetra/all-tradable-instruments",
            "https://www.xetra.com/xetra-en/instruments/instruments-traded-on-xetra",
            "https://www.xetra.com/xetra-de/instrumente/alle-handelbaren-instrumente",
        )
        val CURRENCIES = listOf(
            "USD", "GBP", "CHF", "JPY", "CAD", "AUD", "HKD", "SGD", "SEK", "NOK", "DKK", "ILS", "NZD", "PLN",
            "KRW", "TWD", "INR", "CNY", "BRL", "ZAR", "MXN", "SAR", "HUF", "CZK", "TRY", "IDR", "THB", "MYR",
            "CLP", "PHP", "QAR", "AED", "KWD", "PEN", "COP", "EGP", "ISK",
        )
    }
}
