package com.vibestocks.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import java.time.LocalDate

/** Parsers for the free sources behind the Bets tab. Pure functions, tested offline. */
object BetsData {

    // ---------- Yahoo quoteSummary: short interest, insider buys, rating changes ----------

    const val MODULES = "defaultKeyStatistics,insiderTransactions,upgradeDowngradeHistory"

    fun quoteSummaryUrl(symbol: String, crumb: String) =
        "https://query2.finance.yahoo.com/v10/finance/quoteSummary/" + enc(symbol) + "?modules=$MODULES&crumb=" + enc(crumb)

    data class Short(val percentOfFloat: Double?, val daysToCover: Double?, val shares: Double?, val priorShares: Double?, val asOfDay: Long?)
    data class InsiderBuy(val day: Long, val who: String, val role: String?, val value: Double?, val shares: Double?)
    data class Rating(val day: Long, val firm: String, val action: String, val to: String)
    data class Summary(val short: Short?, val buys: List<InsiderBuy>, val ratings: List<Rating>)

    fun parseSummary(body: String): Summary {
        val root = Json.parseToJsonElement(body) as? JsonObject ?: return Summary(null, emptyList(), emptyList())
        val r = ((root["quoteSummary"] as? JsonObject)?.get("result") as? JsonArray)?.firstOrNull() as? JsonObject
            ?: return Summary(null, emptyList(), emptyList())
        val ks = r["defaultKeyStatistics"] as? JsonObject
        val short = ks?.let {
            Short(num(it, "shortPercentOfFloat"), num(it, "shortRatio"), num(it, "sharesShort"), num(it, "sharesShortPriorMonth"),
                num(it, "dateShortInterest")?.let { s -> s.toLong() / 86_400 })
        }?.takeIf { it.percentOfFloat != null || it.shares != null }
        val buys = ((r["insiderTransactions"] as? JsonObject)?.get("transactions") as? JsonArray)?.mapNotNull { t ->
            val o = t as? JsonObject ?: return@mapNotNull null
            val text = str(o, "transactionText").orEmpty()
            // Open-market purchases only: not option exercises, gifts or awards.
            if (!text.startsWith("Purchase", ignoreCase = true)) return@mapNotNull null
            val day = num(o, "startDate")?.toLong()?.div(86_400) ?: return@mapNotNull null
            InsiderBuy(day, str(o, "filerName") ?: "An insider", str(o, "filerRelation"), num(o, "value")?.takeIf { it > 0 }, num(o, "shares"))
        }.orEmpty()
        val ratings = ((r["upgradeDowngradeHistory"] as? JsonObject)?.get("history") as? JsonArray)?.mapNotNull { h ->
            val o = h as? JsonObject ?: return@mapNotNull null
            Rating(num(o, "epochGradeDate")?.toLong()?.div(86_400) ?: return@mapNotNull null, str(o, "firm") ?: return@mapNotNull null,
                str(o, "action").orEmpty(), str(o, "toGrade").orEmpty())
        }.orEmpty()
        return Summary(short, buys, ratings)
    }

    /** Days on which 2+ different insiders had bought within the 14 days up to that day (the cluster's last buy). */
    fun buyClusters(buys: List<InsiderBuy>, window: Long = 14): List<Long> {
        val sorted = buys.sortedBy { it.day }
        val out = ArrayList<Long>()
        var lastHit = -1_000_000L
        for (b in sorted) {
            val inWindow = sorted.filter { it.day in b.day - window..b.day }
            if (inWindow.map { it.who }.distinct().size >= 2 && b.day - lastHit > 30) { out += b.day; lastHit = b.day }
        }
        return out
    }

    /** Days on which 2+ firms had upgraded within the 7 days up to that day. */
    fun upgradeClusters(ratings: List<Rating>, window: Long = 7): List<Long> {
        val ups = ratings.filter { it.action.equals("up", true) }.sortedBy { it.day }
        val out = ArrayList<Long>()
        var lastHit = -1_000_000L
        for (u in ups) {
            val firms = ups.filter { it.day in u.day - window..u.day }.map { it.firm }.distinct()
            if (firms.size >= 2 && u.day - lastHit > 30) { out += u.day; lastHit = u.day }
        }
        return out
    }

    // ---------- Yahoo option chains ----------

    fun optionsUrl(symbol: String, crumb: String, expiry: Long? = null) =
        "https://query2.finance.yahoo.com/v7/finance/options/" + enc(symbol) + "?crumb=" + enc(crumb) + (expiry?.let { "&date=$it" } ?: "")

    data class Contract(val strike: Double, val bid: Double?, val ask: Double?, val last: Double?, val volume: Double, val openInterest: Double, val iv: Double?) {
        val mid: Double? get() = if (bid != null && ask != null && bid > 0 && ask >= bid) (bid + ask) / 2 else last?.takeIf { it > 0 }
    }
    data class Chain(val price: Double?, val expiries: List<Long>, val expiry: Long?, val calls: List<Contract>, val puts: List<Contract>)

    fun parseOptions(body: String): Chain? {
        val root = Json.parseToJsonElement(body) as? JsonObject ?: return null
        val r = ((root["optionChain"] as? JsonObject)?.get("result") as? JsonArray)?.firstOrNull() as? JsonObject ?: return null
        val expiries = (r["expirationDates"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.doubleOrNull?.toLong() }.orEmpty()
        val price = (r["quote"] as? JsonObject)?.let { num(it, "regularMarketPrice") }
        val o = (r["options"] as? JsonArray)?.firstOrNull() as? JsonObject
        fun list(k: String) = (o?.get(k) as? JsonArray)?.mapNotNull { c ->
            val x = c as? JsonObject ?: return@mapNotNull null
            Contract(num(x, "strike") ?: return@mapNotNull null, num(x, "bid"), num(x, "ask"), num(x, "lastPrice"),
                num(x, "volume") ?: 0.0, num(x, "openInterest") ?: 0.0, num(x, "impliedVolatility"))
        }.orEmpty()
        return Chain(price, expiries, o?.let { num(it, "expirationDate")?.toLong() }, list("calls"), list("puts"))
    }

    /** The move the market expects by expiry: price of the at-the-money call plus put, over the share price. */
    fun impliedMove(c: Chain, price: Double): Double? {
        val k = c.calls.map { it.strike }.filter { s -> c.puts.any { it.strike == s } }.minByOrNull { kotlin.math.abs(it - price) } ?: return null
        val call = c.calls.first { it.strike == k }.mid ?: return null
        val put = c.puts.first { it.strike == k }.mid ?: return null
        return ((call + put) / price).takeIf { it in 0.005..1.5 }
    }

    /** Implied volatility of the at-the-money call, if the chain has one. */
    fun atmVol(c: Chain, price: Double): Double? =
        c.calls.minByOrNull { kotlin.math.abs(it.strike - price) }?.iv?.takeIf { it in 0.05..5.0 }

    /** Calls traded today against calls open: (volume, open interest). */
    fun callActivity(c: Chain): Pair<Double, Double> = c.calls.sumOf { it.volume } to c.calls.sumOf { it.openInterest }

    // ---------- Nasdaq: past results ----------

    fun surpriseUrl(symbol: String) = "https://api.nasdaq.com/api/company/" + enc(symbol) + "/earnings-surprise"

    data class PastResult(val day: Long, val surprisePct: Double?)

    fun parseSurprises(body: String): List<PastResult> {
        val root = runCatching { Json.parseToJsonElement(body) as? JsonObject }.getOrNull() ?: return emptyList()
        val rows = (((root["data"] as? JsonObject)?.get("earningsSurpriseTable") as? JsonObject)?.get("rows") as? JsonArray) ?: return emptyList()
        return rows.mapNotNull { r ->
            val o = r as? JsonObject ?: return@mapNotNull null
            val d = str(o, "dateReported")?.let(::usDate) ?: return@mapNotNull null
            PastResult(d, str(o, "percentageSurprise")?.replace(",", "")?.toDoubleOrNull() ?: num(o, "percentageSurprise"))
        }.sortedBy { it.day }
    }

    /** "9/23/2026" to an epoch day. */
    fun usDate(s: String): Long? {
        val p = s.trim().split('/'); if (p.size != 3) return null
        return runCatching { LocalDate.of(p[2].toInt(), p[0].toInt(), p[1].toInt()).toEpochDay() }.getOrNull()
    }

    /** Close-to-close move over a results day: from the close before [day] to the close after it. */
    fun resultsMove(d: Daily, day: Long): Double? {
        val i = d.index(day - 1); if (i < 0 || i + 2 > d.size - 1) return null
        // Reports come before the open or after the close; two closes on cover both.
        return d.close[i + 2] / d.close[i] - 1
    }

    // ---------- ApeWisdom: Reddit mentions ----------

    const val APEWISDOM = "https://apewisdom.io/api/v1.0/filter/all-stocks/page/1"

    data class Buzz(val ticker: String, val mentions: Int, val mentionsBefore: Int, val rank: Int, val rankBefore: Int?)

    fun parseApeWisdom(body: String): List<Buzz> {
        val root = runCatching { Json.parseToJsonElement(body) as? JsonObject }.getOrNull() ?: return emptyList()
        return (root["results"] as? JsonArray)?.mapNotNull { r ->
            val o = r as? JsonObject ?: return@mapNotNull null
            Buzz(str(o, "ticker")?.uppercase() ?: return@mapNotNull null, num(o, "mentions")?.toInt() ?: 0,
                num(o, "mentions_24h_ago")?.toInt() ?: 0, num(o, "rank")?.toInt() ?: 999, num(o, "rank_24h_ago")?.toInt())
        }.orEmpty()
    }

    // ---------- headlines: FDA decisions and index additions ----------

    fun newsUrl(query: String) = "https://news.google.com/rss/search?q=" + enc("$query when:7d") + "&hl=en-US&gl=US&ceid=US:en"

    const val FDA_QUERY = "PDUFA date"
    const val INDEX_QUERY = "\"set to join S&P\""

    private val MONTHS = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")
    private val DATE = Regex("""\b(Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Sept|Oct|Nov|Dec)[a-z]*\.?\s+(\d{1,2})(?:st|nd|rd|th)?,?\s*(20\d\d)?""", RegexOption.IGNORE_CASE)

    /** The first date named in a headline, in the next year from [today] if the year is left out. */
    fun dateIn(text: String, today: Long): Long? {
        val m = DATE.find(text) ?: return null
        val month = MONTHS.indexOf(m.groupValues[1].take(3).lowercase()) + 1
        val day = m.groupValues[2].toInt()
        val t = LocalDate.ofEpochDay(today)
        val year = m.groupValues[3].toIntOrNull()
        return runCatching {
            if (year != null) LocalDate.of(year, month, day).toEpochDay()
            else LocalDate.of(t.year, month, day).let { if (it.toEpochDay() < today - 7) it.plusYears(1) else it }.toEpochDay()
        }.getOrNull()
    }

    /**
     * Headlines that name a company of [names] (loose name key to symbol), with that symbol. A name has to
     * be at least 5 letters, so "Apple" matches but short words don't.
     */
    fun match(headlines: List<Headline>, names: Map<String, String>): List<Pair<String, Headline>> {
        val keys = names.filterKeys { it.length >= 5 }
        return headlines.mapNotNull { h ->
            val t = " " + h.title.lowercase().replace(Regex("[^a-z0-9 ]"), " ").replace(Regex("\\s+"), " ") + " "
            val hit = keys.entries.filter { t.contains(" ${it.key} ") }.maxByOrNull { it.key.length } ?: return@mapNotNull null
            hit.value to h
        }
    }

    // ---------- json helpers ----------

    private fun enc(s: String) = java.net.URLEncoder.encode(s, "UTF-8")

    private fun prim(e: JsonElement?): JsonPrimitive? = when (e) {
        is JsonPrimitive -> e
        is JsonObject -> e["raw"] as? JsonPrimitive
        else -> null
    }

    fun num(o: JsonObject, k: String): Double? {
        val p = prim(o[k]) ?: return null
        return (p.doubleOrNull ?: p.contentOrNull?.replace(",", "")?.toDoubleOrNull())?.takeIf { it.isFinite() }
    }

    fun str(o: JsonObject, k: String): String? = (o[k] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() && it != "null" }
}
