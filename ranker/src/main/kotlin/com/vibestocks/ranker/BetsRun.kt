package com.vibestocks.ranker

import com.vibestocks.core.BaseRates
import com.vibestocks.core.Bet
import com.vibestocks.core.BetKind
import com.vibestocks.core.Bets
import com.vibestocks.core.BetsData
import com.vibestocks.core.BetsFile
import com.vibestocks.core.Daily
import com.vibestocks.core.Fact
import com.vibestocks.core.InsightsParser
import com.vibestocks.core.Odds
import com.vibestocks.core.Ranked
import com.vibestocks.core.RankedAsset
import com.vibestocks.core.Signals
import com.vibestocks.core.YahooParser
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Builds bets.json.gz, the short-term "Bets" list, every weeknight after the US close.
 *
 * Universe: US-listed common stocks from the published ranked list. Every one gets two years of daily
 * prices (volume, breakouts, run-ups, dips, IPO lock-ups and the base rates behind the odds); the liquid
 * ones also get short interest, insider buys and rating changes from Yahoo; results candidates and the
 * most-traded names get option chains; Nasdaq gives past results dates; ApeWisdom gives Reddit mentions;
 * Google News headlines give FDA dates and index additions.
 *
 * Usage: ranker --bets bets.json.gz --ranking ranking.json.gz [--minutes 70] [--rate 3]
 */
class BetsRun(private val rankingFile: File, private val out: File, minutes: Long, rate: Double) {
    private val started = System.currentTimeMillis()
    private val deadline = started + minutes * 60_000
    private val gapMs = (1000 / rate).toLong()
    private val today = LocalDate.now().toEpochDay()
    private val cookies = object : CookieJar {
        private val store = HashMap<String, Cookie>()
        @Synchronized override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) { cookies.forEach { store[it.name + "@" + it.domain] = it } }
        @Synchronized override fun loadForRequest(url: HttpUrl): List<Cookie> = store.values.filter { it.matches(url) }
    }
    private val http = OkHttpClient.Builder().connectTimeout(20, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS)
        .cookieJar(cookies).followRedirects(true).build()
    private val lock = Object()
    @Volatile private var lastStart = 0L
    @Volatile private var crumb: String? = null
    private val busy = AtomicInteger()
    private val errors = AtomicInteger()

    private class Stock(val asset: RankedAsset, val daily: Daily) {
        var summary: BetsData.Summary? = null
        var past: List<BetsData.PastResult> = emptyList()
        var chain: BetsData.Chain? = null
        var resultsChain: BetsData.Chain? = null
        val last get() = daily.size - 1
        val price get() = daily.close[last]
        val liquid get() = daily.dollarVolume(daily.size, 20) >= 5e6
    }

    fun run() {
        val ranking = Ranked.decode(GZIPInputStream(rankingFile.inputStream()).bufferedReader().readText())
        val universe = ranking.assets.filter {
            it.assetType == com.vibestocks.core.AssetType.STOCK && it.region == "US" && !it.symbol.contains('.') &&
                it.currency == "USD" && (it.price ?: 0.0) >= 2 && it.suspect == null
        }
        log("Universe: ${universe.size} US stocks from the ranked list (${ranking.assets.size} assets)")

        // 1. Two years of daily prices for every stock.
        val stocks = ConcurrentHashMap<String, Stock>()
        parallel(universe, "daily prices") { a ->
            val chart = YahooParser.parseChart(get(YahooParser.chartUrl(a.symbol, "2y", "1d")))
            val d = Daily.of(chart.points)
            if (d.size >= 60) stocks[a.symbol] = Stock(a, d)
        }
        val newest = stocks.values.maxOfOrNull { it.daily.days[it.last] } ?: run { log("No prices at all; stopping"); kotlin.system.exitProcess(2) }
        // Only stocks that traded on the last day count for tonight's signals.
        val current = stocks.values.filter { newest - it.daily.days[it.last] <= 3 }
        val liquid = current.filter { it.liquid }
        log("Daily prices: ${stocks.size}, current ${current.size}, liquid (5M$+ a day) ${liquid.size}; prices of ${LocalDate.ofEpochDay(newest)}")

        // 2. Short interest, insider buys and rating changes for the liquid ones.
        parallel(liquid, "quote summary") { s -> s.summary = BetsData.parseSummary(yahooCrumbed { BetsData.quoteSummaryUrl(s.asset.symbol, it) }) }

        // 3. Reddit mentions and headlines.
        val buzz = runCatching { BetsData.parseApeWisdom(plain(BetsData.APEWISDOM)) }.onFailure { log("ApeWisdom: ${it.message}") }.getOrDefault(emptyList())
        log("ApeWisdom: ${buzz.size} tickers")
        val names = current.associate { Sources.nameKey(it.asset.name) to it.asset.symbol }
        // Google News sometimes answers "too many requests"; wait and ask again, up to three times.
        fun headlines(q: String): List<Pair<String, com.vibestocks.core.Headline>> {
            repeat(3) { attempt ->
                runCatching { return BetsData.match(InsightsParser.parseRss(plain(BetsData.newsUrl(q))), names) }
                    .onFailure { log("Headlines '$q' (try ${attempt + 1}): ${it.message}") }
                Thread.sleep(30_000L * (attempt + 1))
            }
            return emptyList()
        }
        val fdaNews = headlines(BetsData.FDA_QUERY)
        val indexNews = headlines(BetsData.INDEX_QUERY)
        log("Headlines: ${fdaNews.size} FDA, ${indexNews.size} index matches")

        // 4. Past results for companies reporting in the next 10 days.
        val reporting = liquid.filter { e -> e.asset.earnings?.let { it - today in 0..10 } == true }
        parallel(reporting, "past results", nasdaq = true) { s -> s.past = BetsData.parseSurprises(plain(BetsData.surpriseUrl(s.asset.symbol))) }

        // 5. Option chains: results candidates, squeeze candidates, buzz, and the 150 most traded.
        val buzzSet = buzz.take(100).map { it.ticker }.toSet()
        val optionSet = (reporting + liquid.filter { (it.summary?.short?.percentOfFloat ?: 0.0) >= 0.15 || it.asset.symbol in buzzSet } +
            liquid.sortedByDescending { it.daily.dollarVolume(it.daily.size, 20) }.take(150)).distinct()
        parallel(optionSet, "option chains") { s ->
            val c = BetsData.parseOptions(yahooCrumbed { BetsData.optionsUrl(s.asset.symbol, it) }) ?: return@parallel
            s.chain = c
            val ed = s.asset.earnings
            if (ed != null && ed - today in 0..10) {
                val exp = c.expiries.firstOrNull { it / 86_400 >= ed }
                s.resultsChain = if (exp == null || exp == c.expiry) c else BetsData.parseOptions(yahooCrumbed { cr -> BetsData.optionsUrl(s.asset.symbol, cr, exp) })
            }
        }

        // 6. What happened after the same setups in the past.
        val all = stocks.values.map { it.daily }
        val month = "a month later"
        fun longOdds(c: BaseRates.Count) = BaseRates.odds(c, "up 10 %+", "down 10 %+", { n -> "of 100 similar past cases (from $n), $month" })
        val rates = HashMap<BetKind, Odds?>()
        rates[BetKind.VOLUME] = longOdds(BaseRates.count(all, Signals.MONTH) { d, i -> Signals.volumeSpike(d, i) != null })
        rates[BetKind.BREAKOUT] = longOdds(BaseRates.count(all, Signals.MONTH) { d, i -> Signals.breakout(d, i) != null })
        rates[BetKind.BOUNCE] = longOdds(BaseRates.count(all, Signals.MONTH) { d, i -> Signals.oversold(d, i) != null })
        rates[BetKind.SHORT] = BaseRates.odds(BaseRates.count(all, Signals.MONTH, betOnFall = true) { d, i -> Signals.runUp(d, i) != null },
            "fell 10 %+ (you win)", "rose 10 %+ (you lose)", { n -> "of 100 past run-ups (from $n), $month" })
        rates[BetKind.LEVERAGE] = BaseRates.odds(BaseRates.count(all, Signals.QUARTER) { d, i -> Signals.deepDip(d, i) != null },
            "up 10 %+", "down 10 %+ more", { n -> "of 100 big names after a 40 % fall (from $n), 3 months later" })
        val ipoEvents = stocks.values.filter { it.daily.days[0] > it.daily.days[it.last] - 700 && it.daily.days[0] > newest - 720 }
            .associate { it.daily to listOf(it.daily.days[0] + Signals.LOCKUP_DAYS - 15) }
        rates[BetKind.LOCKUP] = BaseRates.odds(BaseRates.afterDays(ipoEvents, Signals.MONTH, betOnFall = true),
            "fell 10 %+ (you win)", "rose 10 %+ (you lose)", { n -> "of 100 past IPOs (from $n), around their lock-up end" }, min = 20)
        rates[BetKind.RESULTS] = longOdds(BaseRates.afterDays(reporting.associate { it.daily to it.past.map { p -> p.day } }, Signals.MONTH))
        rates[BetKind.INSIDERS] = longOdds(BaseRates.afterDays(liquid.associate { it.daily to BetsData.buyClusters(it.summary?.buys.orEmpty()) }, Signals.MONTH))
        rates[BetKind.UPGRADES] = longOdds(BaseRates.afterDays(liquid.associate { it.daily to BetsData.upgradeClusters(it.summary?.ratings.orEmpty()) }, Signals.MONTH))
        rates.forEach { (k, o) -> log("Odds $k: ${o?.let { "${it.win} win / ${it.lose} lose, ${it.basis}" } ?: "too few cases"}") }

        // 7. Tonight's bets.
        val bets = ArrayList<Bet>()
        val buzzBy = buzz.associateBy { it.ticker }
        for (s in current) bets += detect(s, rates, buzzBy[s.asset.symbol])
        val bySym = current.associateBy { it.asset.symbol }
        // Headlines: only ones that really talk about a decision date or an index change, and name a coming date.
        for ((sym, h) in fdaNews.filter { FDA_WORDS.containsMatchIn(it.second.title) }.distinctBy { it.first }) bySym[sym]?.let { s ->
            val day = BetsData.dateIn(h.title, today)?.takeIf { it >= today } ?: return@let
            bets += bet(s, BetKind.FDA, 2, "Headlines name an FDA decision.", "Biotech prices often jump or drop 30 %+ on the day.",
                listOf(Fact(h.title, h.source ?: "headline")), date = day, dateLabel = "FDA decision", rough = day == null,
                noOdds = "No track record: the date comes from headlines, not a feed.",
                risk = "A rejection or delay can halve a small biotech overnight. The date can be wrong or move.")
        }
        for ((sym, h) in indexNews.filter { INDEX_WORDS.containsMatchIn(it.second.title) }.distinctBy { it.first }) bySym[sym]?.let { s ->
            val day = BetsData.dateIn(h.title, today)?.takeIf { it >= today - 1 }
            bets += bet(s, BetKind.INDEX, 2, "Joining an S&P index.", "Index funds have to buy it by the date it joins.",
                listOf(Fact(h.title, h.source ?: "headline")), date = day, dateLabel = "Joins the index", rough = day == null,
                noOdds = "No track record: additions come from headlines, not a feed.",
                risk = "Most of the jump usually happens the day after the news; buying later often means buying the top.")
        }
        // Keep the list readable: the strongest few of each kind.
        val kept = bets.groupBy { it.kind }.flatMap { (_, l) -> l.sortedWith(compareByDescending<Bet> { it.strength }.thenBy { it.date ?: Long.MAX_VALUE }).take(PER_KIND) }
        val file = BetsFile(built = System.currentTimeMillis(), day = newest, bets = kept)
        GZIPOutputStream(out.outputStream()).bufferedWriter().use { it.write(Bets.encode(file)) }
        val summary = """
            |Bets: ${kept.size} (${bets.size} found) — ${kept.groupingBy { it.kind }.eachCount().entries.joinToString { "${it.key} ${it.value}" }}
            |Stocks: ${stocks.size} with daily prices, ${liquid.size} liquid, ${optionSet.size} option chains tried
            |Errors: ${errors.get()}, took ${(System.currentTimeMillis() - started) / 60_000} min
        """.trimMargin()
        log(summary)
        System.getenv("GITHUB_STEP_SUMMARY")?.let { File(it).appendText("## Bets\n\n```\n$summary\n```\n") }
        if (kept.isEmpty()) { log("No bets at all: not publishing"); kotlin.system.exitProcess(2) }
    }

    // ---------- the rules, applied to tonight ----------

    private fun detect(s: Stock, rates: Map<BetKind, Odds?>, buzz: BetsData.Buzz?): List<Bet> {
        val d = s.daily; val i = s.last
        val out = ArrayList<Bet>()
        val ch3 = d.change(i, Signals.QUARTER)

        Signals.volumeSpike(d, i)?.let { r ->
            out += bet(s, BetKind.VOLUME, strength(r, 3.0, 5.0, 8.0, 12.0), "Traded ${x(r)} its usual volume", "for three days in a row.",
                listOf(Fact("Last 3 days: ${x(r)} the usual daily volume", "prices")), odds = rates[BetKind.VOLUME],
                risk = "Big volume can just as well be sellers getting out. Without news it often fades within days.")
        }
        Signals.breakout(d, i)?.let { r ->
            out += bet(s, BetKind.BREAKOUT, strength(r, 2.0, 3.0, 4.0, 6.0), "New 52-week high on ${x(r)} the usual volume.", "Buyers pushed through last year's top.",
                listOf(Fact("Highest close in a year", "prices"), Fact("Volume ${x(r)} the 50-day average", "prices")), odds = rates[BetKind.BREAKOUT],
                risk = "Breakouts often slip back under the old high within weeks (a “false breakout”).")
        }
        Signals.oversold(d, i)?.let { r ->
            out += bet(s, BetKind.BOUNCE, if (r < 15) 4 else if (r < 20) 3 else 2, "Fell unusually hard and fast (RSI ${r.roundToInt()}).", "Big names often bounce after that.",
                listOf(Fact("RSI(14) ${r.roundToInt()}: under 25 counts as oversold", "prices")), odds = rates[BetKind.BOUNCE],
                risk = "Falling knives: when the reason for the fall is real, oversold can get a lot more oversold.")
        }
        Signals.runUp(d, i)?.let { r ->
            out += bet(s, BetKind.SHORT, strength(r, 1.0, 1.5, 2.5, 4.0), "Up ${pct(r)} in 3 months.", "Such run-ups often fade, but can run much further first.",
                listOf(Fact("Price up ${pct(r)} since ${dm(d.days[i - Signals.QUARTER])}", "prices")) + shortFacts(s), odds = rates[BetKind.SHORT],
                risk = "A short loses as long as the price rises, without limit. Popular shorts get squeezed, like GameStop in 2021. Borrowing the shares costs a fee, often high for hyped names.")
        }
        Signals.deepDip(d, i)?.let { r ->
            out += bet(s, BetKind.LEVERAGE, if (r <= -0.6) 3 else 2, "Down ${pct(-r)} from its 3-month high.", "Buying a dip with borrowed money doubles the gain, and the loss.",
                listOf(Fact("Fell ${pct(-r)} from the 3-month high", "prices")), odds = rates[BetKind.LEVERAGE],
                risk = "With 2× margin another −50 % wipes out your stake, and the broker sells you out on the way down (margin call). Interest runs meanwhile.")
        }
        // IPO lock-up: about 180 days after the first trading day insiders may sell.
        val first = d.days[0]
        if (first > d.days[i] - 700 && !spacLike(s)) {
            val lock = first + Signals.LOCKUP_DAYS
            if (lock - today in 0..21) out += bet(s, BetKind.LOCKUP, 2, "IPO lock-up ends around ${dm(lock)}.", "Insiders and early investors may sell from then on.",
                listOf(Fact("First trading day ${dm(first)}; lock-ups usually last 180 days", "prices")),
                date = lock, dateLabel = "Lock-up ends", rough = true, odds = rates[BetKind.LOCKUP],
                risk = "The lock-up length differs per company (check the prospectus), and an expected drop is often priced in already.")
        }
        // Results.
        val ed = s.asset.earnings
        if (ed != null && ed - today in 0..10 && s.liquid) {
            val beats = s.past.takeLast(4).count { (it.surprisePct ?: 0.0) > 0 }
            val misses = s.past.takeLast(4).count { (it.surprisePct ?: 0.0) < 0 }
            val moves = s.past.takeLast(4).mapNotNull { BetsData.resultsMove(d, it.day) }
            val usual = moves.takeIf { it.size >= 2 }?.map { abs(it) }?.average()
            val im = s.resultsChain?.let { BetsData.impliedMove(it, s.price) }
            val signs = ArrayList<String>()
            if (beats >= 3) signs += "Beat forecasts $beats of the last 4 quarters"
            if (misses >= 2) signs += "Missed forecasts $misses of the last 4 times"
            if (ch3 != null && abs(ch3) >= 0.2) signs += (if (ch3 < 0) "Already down ${pct(-ch3)} in 3 months, so hopes are low" else "Already up ${pct(ch3)} in 3 months, so hopes are high")
            if (im != null) signs += "Options expect a ±${pct(im)} move" + (usual?.let { " (usual: ±${pct(it)})" } ?: "")
            if (beats >= 3 || (ch3 != null && abs(ch3) >= 0.2) || (im != null && usual != null && im >= 1.3 * usual)) {
                val bold = signs.first() + "."
                out += bet(s, BetKind.RESULTS, (1 + signs.size).coerceAtMost(5), bold, signs.drop(1).joinToString(". ").let { if (it.isEmpty()) "" else "$it." },
                    signs.map { Fact(it, if (it.startsWith("Options")) "options" else if (it.contains("forecast")) "Nasdaq" else "prices") },
                    date = ed, dateLabel = "Results", odds = rates[BetKind.RESULTS], pastMoves = moves, im = im,
                    risk = "A beat isn't enough if the outlook disappoints. A warrant can lose most of its value in days even if the price stands still.")
            }
            // Sell options: the market expects more than this stock usually moves.
            if (im != null && usual != null && moves.size >= 3 && im >= 1.25 * usual && s.price >= 10) {
                val smaller = moves.count { abs(it) < im }
                out += bet(s, BetKind.SELL_OPTIONS, if (im >= 1.6 * usual) 3 else 2, "Options price a ±${pct(im)} move; usual results move ±${pct(usual)}.",
                    "Selling them collects about ${money(im * s.price)} a share.",
                    listOf(Fact("Straddle at today's price: ±${pct(im)}", "options"), Fact("Last ${moves.size} results moved ${moves.joinToString(", ") { signed(it) }}", "prices")),
                    date = ed, dateLabel = "Results", im = im, pastMoves = moves,
                    odds = Odds(smaller, moves.size - smaller, moves.size, "moved less than expected (you win)", "moved more (you lose)", "of its last ${moves.size} results"),
                    risk = "One big surprise wipes out many small wins: a ±30 % move costs three times what you collected.")
            }
        }
        // Insider buying: 2+ insiders within two weeks, the latest buy in the last 14 days.
        s.summary?.let { sum ->
            val recent = sum.buys.filter { it.day >= today - 14 }
            if (recent.map { it.who }.distinct().size >= 2) {
                val value = recent.sumOf { it.value ?: 0.0 }
                val who = recent.map { it.who }.distinct()
                out += bet(s, BetKind.INSIDERS, (2 + (if (who.size >= 3) 1 else 0) + (if (value >= 1e6) 1 else 0)).coerceAtMost(5),
                    "${who.size} insiders bought${if (value > 0) " ${money(value)}" else ""} of their own shares in 2 weeks.", "From their SEC filings.",
                    recent.sortedByDescending { it.day }.take(4).map { Fact("${it.who}${it.role?.let { r -> " ($r)" } ?: ""}: ${it.value?.let(::money) ?: "shares"} on ${dm(it.day)}", "SEC") },
                    date = recent.maxOf { it.day }, dateLabel = "Last buy", odds = rates[BetKind.INSIDERS],
                    risk = "Insiders are early more often than wrong: the price can keep falling for months before they're proven right.")
            }
            val ups = sum.ratings.filter { it.day >= today - 7 && it.action.equals("up", true) }.distinctBy { it.firm }
            if (ups.size >= 2) {
                out += bet(s, BetKind.UPGRADES, (1 + ups.size).coerceAtMost(5), "${ups.size} analysts upgraded it this week.", ups.joinToString(", ") { it.firm } + ".",
                    ups.map { Fact("${it.firm}: up to ${it.to}", "Yahoo") }, date = ups.maxOf { it.day }, dateLabel = "Upgraded", odds = rates[BetKind.UPGRADES],
                    risk = "Upgrades often come after the price already rose; the next move can be the other way.")
            }
            val sh = sum.short
            val pof = sh?.percentOfFloat
            if (sh != null && pof != null && pof >= 0.15 && (sh.daysToCover ?: 0.0) >= 3) {
                val up5 = d.change(i, 5) ?: 0.0
                val now = sh.shares; val before = sh.priorShares
                val rising = now != null && before != null && now > before
                val hot = buzz != null && buzz.mentions >= 50
                val st = 2 + (if (pof >= 0.25) 1 else 0) + (if (up5 >= 0.1) 1 else 0) + (if (hot) 1 else 0)
                out += bet(s, BetKind.SQUEEZE, st.coerceAtMost(5), "${pct(pof)} of free shares sold short.",
                    "${sh.daysToCover?.let { "${"%.1f".format(Locale.US, it)} days to buy them back" } ?: ""}${if (up5 >= 0.1) ", price up ${pct(up5)} in a week" else ""}${if (hot) ", Reddit is talking about it" else ""}.",
                    listOfNotNull(Fact("Short interest ${pct(pof)} of the free float", "Yahoo"),
                        sh.daysToCover?.let { Fact("Days to cover: ${"%.1f".format(Locale.US, it)}", "Yahoo") },
                        if (rising) Fact("More shares sold short than a month before", "Yahoo") else null),
                    date = sh.asOfDay, dateLabel = "Short data as of", noOdds = "No track record yet: free short-interest history is too short to test.",
                    risk = "Most heavily shorted stocks are shorted for a reason and keep falling. Real squeezes are rare and short.")
            }
        }
        // Unusual call buying.
        s.chain?.let { c ->
            val (vol, oi) = BetsData.callActivity(c)
            if (vol >= 5_000 && oi > 0 && vol >= 2 * oi) {
                val r = vol / oi
                out += bet(s, BetKind.OPTIONS, strength(r, 2.0, 3.0, 5.0, 8.0), "Call options traded ${x(r)} the open contracts.", "Someone is betting on a quick rise.",
                    listOf(Fact("Calls traded today: ${count(vol)}, open before: ${count(oi)}", "options")),
                    date = c.expiry?.div(86_400), dateLabel = "Options expire", im = null, noOdds = "No track record: free option data has no history.",
                    risk = "Big call buying is often a hedge or a covered trade, not a forecast. Bought calls expire worthless more often than not.")
            }
        }
        buzz?.let { b ->
            if ((b.mentions >= 100 && b.mentionsBefore > 0 && b.mentions >= 3 * b.mentionsBefore) || ((b.rankBefore ?: 0) - b.rank >= 30 && b.mentions >= 50)) {
                out += bet(s, BetKind.BUZZ, if (b.mentions >= 500) 3 else 2, "Reddit mentions ${if (b.mentionsBefore > 0) "${x(b.mentions.toDouble() / b.mentionsBefore)} a day before" else "jumped"}.",
                    "${b.mentions} mentions in 24 hours, rank ${b.rank}.", listOf(Fact("${b.mentions} mentions in 24 h (before: ${b.mentionsBefore})", "ApeWisdom")),
                    noOdds = "No track record: buzz counts come from an unofficial site.",
                    risk = "By the time a stock trends on Reddit, early buyers are often selling to late ones.")
            }
        }
        return out
    }

    /** Blank-cheque companies (SPACs) sit near $10 and barely move; they have no real lock-up story. */
    private fun spacLike(s: Stock) = SPAC.containsMatchIn(s.asset.name) || (s.daily.volatility(s.last) ?: 1.0) < 0.2

    private fun shortFacts(s: Stock): List<Fact> = s.summary?.short?.percentOfFloat?.let { listOf(Fact("${pct(it)} of free shares already sold short (squeeze risk)", "Yahoo")) }.orEmpty()

    private fun bet(
        s: Stock, kind: BetKind, strength: Int, bold: String, rest: String, facts: List<Fact>,
        date: Long? = null, dateLabel: String? = null, rough: Boolean = false, odds: Odds? = null, noOdds: String? = null,
        pastMoves: List<Double> = emptyList(), im: Double? = null, risk: String? = null,
    ): Bet {
        val d = s.daily; val i = s.last
        val back = Signals.QUARTER.coerceAtMost(i)
        val vol = s.chain?.let { BetsData.atmVol(it, s.price) } ?: d.volatility(i)
        return Bet(
            symbol = s.asset.symbol, name = shortName(s.asset.name), kind = kind.name, price = Ranked.sig(s.price), currency = "USD",
            change = Ranked.r(d.close[i] / d.close[i - back] - 1), changeFrom = d.days[i - back],
            date = date, dateLabel = dateLabel, dateRough = rough, odds = odds,
            noOdds = if (odds == null) noOdds ?: "Too few past cases to count." else null,
            strength = strength.coerceIn(1, 5), why = rest, whyBold = bold, facts = facts,
            pastMoves = pastMoves.map { Ranked.r(it) }, impliedMove = im?.let { Ranked.r(it) }, volatility = vol?.let { Ranked.r(it) }, risk = risk,
        )
    }

    // ---------- requests ----------

    private fun <T> parallel(list: List<T>, label: String, nasdaq: Boolean = false, work: (T) -> Unit) {
        val next = AtomicInteger(); val done = AtomicInteger(); val failed = AtomicInteger()
        val pool = Executors.newFixedThreadPool(if (nasdaq) 1 else 3)
        repeat(if (nasdaq) 1 else 3) {
            pool.submit {
                while (true) {
                    val k = next.getAndIncrement()
                    if (k >= list.size || System.currentTimeMillis() > deadline || busy.get() > 40) break
                    synchronized(lock) {
                        val wait = lastStart + (if (nasdaq) 400 else gapMs) - System.currentTimeMillis()
                        if (wait > 0) Thread.sleep(wait)
                        lastStart = System.currentTimeMillis()
                    }
                    try { work(list[k]) } catch (e: Exception) {
                        errors.incrementAndGet()
                        if (failed.incrementAndGet() <= 5) log("  $label: ${e.message}")
                    }
                    done.incrementAndGet()
                }
            }
        }
        pool.shutdown(); pool.awaitTermination(1, TimeUnit.DAYS)
        log("$label: ${done.get()} of ${list.size} done, ${failed.get()} failed")
    }

    private fun send(url: String): Pair<Int, String> =
        http.newCall(Request.Builder().url(url).header("User-Agent", Ranker.UA).header("Accept", "application/json,text/xml,*/*").build())
            .execute().use { it.code to (it.body?.string().orEmpty()) }

    /** A GET with backoff on "busy". */
    private fun get(url: String): String {
        var attempt = 0
        while (true) {
            val (code, body) = runCatching { send(url) }.getOrElse { -1 to "" }
            if (code == 200 || (code == 404 && body.contains("\"chart\""))) { busy.set(0); return body }
            if (code in 400..499 && code != 429) throw IllegalStateException("HTTP $code")
            busy.incrementAndGet()
            if (attempt >= 3) throw IllegalStateException("HTTP $code after retries")
            attempt++; Thread.sleep(4_000L * attempt * attempt)
        }
    }

    private fun plain(url: String): String {
        val (code, body) = send(url)
        if (code != 200) throw IllegalStateException("HTTP $code for $url")
        return body
    }

    /** A Yahoo request that needs the cookie + crumb pair; one fresh crumb on refusal. */
    private fun yahooCrumbed(url: (String) -> String): String {
        repeat(2) { attempt ->
            val c = crumb(attempt > 0)
            val (code, body) = send(url(c))
            if (code == 200 && !body.contains("Invalid Crumb", true)) return body
            if (code == 401 || code == 403 || body.contains("Invalid Crumb", true)) { crumb = null; return@repeat }
            if (code == 404) throw IllegalStateException("HTTP 404")
            if (code == 429 || code >= 500) { busy.incrementAndGet(); Thread.sleep(5_000) }
        }
        throw IllegalStateException("Yahoo refused the crumb")
    }

    private fun crumb(fresh: Boolean): String = synchronized(cookies) {
        if (!fresh) crumb?.let { return it }
        runCatching { send("https://fc.yahoo.com/") }
        val c = send("https://query2.finance.yahoo.com/v1/test/getcrumb").second.trim()
        if (c.isEmpty() || c.contains("<") || c.contains("{")) throw IllegalStateException("no crumb")
        crumb = c
        c
    }

    private fun log(s: String) = println("[${(System.currentTimeMillis() - started) / 1000}s] $s")

    companion object {
        const val PER_KIND = 10
        private val SPAC = Regex("(Acquisition|Capital Corp|SPAC|Merger Corp)", RegexOption.IGNORE_CASE)
        private val FDA_WORDS = Regex("(PDUFA|FDA (decision|action|approval decision))", RegexOption.IGNORE_CASE)
        private val INDEX_WORDS = Regex("(join|added to|to replace).{0,40}S&P|S&P.{0,40}(addition|to add)", RegexOption.IGNORE_CASE)
        private val DM = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
        fun dm(day: Long): String = LocalDate.ofEpochDay(day).format(DM)
        fun pct(f: Double): String = "${(abs(f) * 100).roundToInt()} %"
        fun signed(f: Double): String = (if (f >= 0) "+" else "−") + pct(f)
        fun x(r: Double): String = if (r < 10) "${"%.1f".format(Locale.US, r).removeSuffix(".0")}×" else "${r.roundToInt()}×"
        fun money(v: Double): String = when {
            v >= 1e9 -> "$${"%.1f".format(Locale.US, v / 1e9)} B"
            v >= 1e6 -> "$${"%.1f".format(Locale.US, v / 1e6)} M"
            v >= 1e3 -> "$${(v / 1e3).roundToInt()}k"
            else -> "$${"%.2f".format(Locale.US, v)}"
        }
        fun count(v: Double): String = if (v >= 1e6) "%.1f M".format(Locale.US, v / 1e6) else if (v >= 1e3) "${(v / 1e3).roundToInt()}k" else v.roundToInt().toString()
        fun strength(v: Double, vararg steps: Double): Int = 1 + steps.count { v >= it }

        private val SUFFIX = Regex("""(,?\s+(Inc\.?|Incorporated|Corp\.?|Corporation|Co\.|Company|Ltd\.?|Limited|plc|PLC|N\.V\.|S\.A\.|Holdings?|Group|Class [A-C]( Common Stock| Ordinary Shares)?|Common Stock|Ordinary Shares))+$""")
        /** "Micron Technology, Inc." to "Micron Technology". */
        fun shortName(n: String): String = n.replace(SUFFIX, "").trim().ifEmpty { n }
    }
}
