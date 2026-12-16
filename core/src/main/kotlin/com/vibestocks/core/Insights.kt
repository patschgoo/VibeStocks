package com.vibestocks.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Earnings, analyst views and fund holdings from Yahoo's quoteSummary endpoint, and headlines from
 * Yahoo search and Google News. Everything is optional: Yahoo leaves out what it doesn't have
 * (European stocks have fewer analysts, ETFs have no earnings), and the app shows what is there.
 */
@Serializable
data class Insights(
    val earnings: Earnings? = null,
    val analysts: Analysts? = null,
    val holdings: Holdings? = null,
    /** Sales and profit figures for the hype check (price against the business). */
    val business: Business? = null,
)

/** From Yahoo's financialData, as fractions: 0.45 = +45 %. */
@Serializable
data class Business(
    /** Sales of the latest quarter against the same quarter a year before. */
    val revenueGrowth: Double? = null,
    val earningsGrowth: Double? = null,
    /** Profit as a share of sales over the last 12 months; below 0 = losing money. */
    val profitMargin: Double? = null,
)

/** Profit per share for one quarter. [actual] is null for quarters still to come. */
@Serializable
data class Quarter(
    /** Epoch day of the quarter's end. */
    val end: Long,
    val expected: Double?,
    val actual: Double? = null,
    /** Expected sales for a coming quarter. */
    val revenueExpected: Double? = null,
) {
    /** Actual against expected, as a fraction (0.04 = 4 % better than expected). */
    val surprise: Double? get() = if (actual != null && expected != null && expected != 0.0) (actual - expected) / kotlin.math.abs(expected) else null
}

@Serializable
data class YearForecast(val end: Long, val eps: Double?, val growth: Double?, val revenueGrowth: Double? = null)

@Serializable
data class Earnings(
    /** Next results date, epoch seconds; null when Yahoo doesn't know it. */
    val next: Long? = null,
    /** Yahoo's date is a guess based on past dates. */
    val nextEstimated: Boolean = false,
    val past: List<Quarter> = emptyList(),
    val coming: List<Quarter> = emptyList(),
    val years: List<YearForecast> = emptyList(),
    val currency: String? = null,
    /** Next dividend cut-off (ex) day and payment day, epoch seconds, when Yahoo knows them. */
    val exDividend: Long? = null,
    val dividendDate: Long? = null,
) {
    val isEmpty get() = next == null && past.isEmpty() && coming.isEmpty() && years.isEmpty()
}

/** Buy/Hold/Sell counts for one month; [monthsAgo] 0 = this month. */
@Serializable
data class RatingCount(val monthsAgo: Int, val strongBuy: Int, val buy: Int, val hold: Int, val sell: Int, val strongSell: Int) {
    val buys get() = strongBuy + buy
    val sells get() = sell + strongSell
    val total get() = buys + hold + sells
}

/** One analyst's change, e.g. "Morgan Stanley, Overweight, raised target to 650". */
@Serializable
data class RatingChange(
    val epochSec: Long,
    val firm: String,
    val toGrade: String,
    val fromGrade: String? = null,
    /** up, down, main (kept), init (started covering), reit (repeated). */
    val action: String? = null,
    val target: Double? = null,
    val priorTarget: Double? = null,
)

@Serializable
data class Analysts(
    val counts: List<RatingCount> = emptyList(),
    val targetMean: Double? = null,
    val targetLow: Double? = null,
    val targetHigh: Double? = null,
    val price: Double? = null,
    val opinions: Int? = null,
    val currency: String? = null,
    val changes: List<RatingChange> = emptyList(),
) {
    val now: RatingCount? get() = counts.firstOrNull { it.monthsAgo == 0 }?.takeIf { it.total > 0 } ?: counts.minByOrNull { it.monthsAgo }?.takeIf { it.total > 0 }
    val isEmpty get() = now == null && targetMean == null

    /** "Mostly Buy", "Mixed", ... from this month's counts. */
    val mood: String? get() {
        val n = now ?: return null
        val t = n.total.toDouble()
        return when {
            n.buys / t >= 0.7 -> tx("Mostly Buy")
            n.buys / t >= 0.5 -> tx("More Buy than Hold")
            n.sells / t >= 0.5 -> tx("Mostly Sell")
            n.hold / t >= 0.5 -> tx("Mostly Hold")
            else -> tx("Mixed")
        }
    }

    /** Change in Buy ratings against the oldest month Yahoo gives (usually 3 months ago). */
    val buyChange: Int? get() {
        val n = now ?: return null
        val old = counts.filter { it.total > 0 }.maxByOrNull { it.monthsAgo }?.takeIf { it.monthsAgo > 0 } ?: return null
        return n.buys - old.buys
    }
}

@Serializable
data class Holding(val name: String, val symbol: String? = null, val weight: Double, val country: String? = null, val sector: String? = null)

@Serializable
data class Holdings(
    /** Biggest first. From Yahoo: the top 10; from a fund company's file: every holding. */
    val top: List<Holding> = emptyList(),
    /** Sector name to share of the fund. */
    val sectors: List<Pair<String, Double>> = emptyList(),
    val countries: List<Pair<String, Double>> = emptyList(),
    /** True when [top] is the complete list. */
    val complete: Boolean = false,
    /** How many holdings the fund has, when known. */
    val count: Int? = null,
) {
    val isEmpty get() = top.isEmpty() && sectors.isEmpty()
}

@Serializable
data class Headline(val title: String, val source: String?, val link: String, val epochSec: Long?)

object InsightsParser {

    const val MODULES = "calendarEvents,earningsHistory,earningsTrend,recommendationTrend,financialData,upgradeDowngradeHistory,topHoldings,price"

    fun quoteSummaryUrl(symbol: String, crumb: String): String =
        "https://query2.finance.yahoo.com/v10/finance/quoteSummary/" + java.net.URLEncoder.encode(symbol, "UTF-8") +
            "?modules=${MODULES}&crumb=" + java.net.URLEncoder.encode(crumb, "UTF-8")

    fun newsUrl(symbol: String): String =
        "https://query2.finance.yahoo.com/v1/finance/search?q=" + java.net.URLEncoder.encode(symbol, "UTF-8") +
            "&quotesCount=0&newsCount=12&listsCount=0"

    /** Google News in German, searched by name: "Microsoft Aktie", "iShares Core MSCI World ETF", "Bitcoin Kurs". */
    fun germanNewsUrl(name: String, type: AssetType): String {
        val word = when (type) { AssetType.STOCK -> tx("Aktie"); AssetType.ETF -> "ETF"; else -> "Kurs" }
        val q = "\"" + name.substringBefore(" (").trim() + "\" " + word
        return "https://news.google.com/rss/search?q=" + java.net.URLEncoder.encode(q, "UTF-8") + "&hl=de&gl=DE&ceid=DE:de"
    }

    /**
     * English Google News for the hype check's headline count, between two dates (Google gives at most 100).
     */
    fun englishNewsUrl(name: String, type: AssetType, after: java.time.LocalDate, before: java.time.LocalDate): String {
        val word = when (type) { AssetType.STOCK -> "stock"; AssetType.ETF -> "ETF"; else -> "price" }
        val q = "\"" + name.substringBefore(" (").trim() + "\" " + word + txf(" after:{0} before:{1}", after, before)
        return "https://news.google.com/rss/search?q=" + java.net.URLEncoder.encode(q, "UTF-8") + "&hl=en-US&gl=US&ceid=US:en"
    }

    // ---------- quoteSummary ----------

    fun parse(body: String): Insights {
        val root = Json.parseToJsonElement(body).jsonObject
        val qs = root["quoteSummary"]?.jsonObject ?: throw YahooParser.YahooException(tx("No quoteSummary in response"))
        val err = qs["error"]
        if (err != null && err !is JsonNull) {
            throw YahooParser.YahooException((err as? JsonObject)?.get("description")?.jsonPrimitive?.contentOrNull ?: tx("Yahoo returned an error"))
        }
        val r = (qs["result"] as? JsonArray)?.firstOrNull() as? JsonObject ?: throw YahooParser.YahooException(tx("Empty result"))
        val currency = r.obj("price")?.str("currency") ?: r.obj("financialData")?.str("financialCurrency")
        return Insights(
            earnings = earnings(r, r.obj("financialData")?.str("financialCurrency") ?: currency)?.takeUnless { it.isEmpty },
            analysts = analysts(r, currency)?.takeUnless { it.isEmpty },
            holdings = holdings(r)?.takeUnless { it.isEmpty },
            business = r.obj("financialData")?.let { f ->
                Business(f.raw("revenueGrowth"), f.raw("earningsGrowth"), f.raw("profitMargins"))
                    .takeIf { it.revenueGrowth != null || it.profitMargin != null }
            },
        )
    }

    private fun earnings(r: JsonObject, currency: String?): Earnings? {
        val cal = r.obj("calendarEvents")?.obj("earnings")
        val dates = (cal?.get("earningsDate") as? JsonArray)?.mapNotNull { (it as? JsonObject)?.num("raw")?.toLong() ?: it.raw()?.toLong() }.orEmpty()
        val next = dates.minOrNull()
        val past = (r.obj("earningsHistory")?.get("history") as? JsonArray)?.mapNotNull { h ->
            val o = h as? JsonObject ?: return@mapNotNull null
            val end = o.obj("quarter")?.num("raw")?.toLong() ?: return@mapNotNull null
            Quarter(end / 86_400, o.raw("epsEstimate"), o.raw("epsActual"))
        }.orEmpty().filter { it.actual != null }.sortedBy { it.end }.takeLast(4)
        val trend = (r.obj("earningsTrend")?.get("trend") as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
        fun endDay(o: JsonObject) = o.str("endDate")?.let { runCatching { java.time.LocalDate.parse(it).toEpochDay() }.getOrNull() }
        val coming = trend.filter { it.str("period") in setOf("0q", "+1q") }.mapNotNull { o ->
            val end = endDay(o) ?: return@mapNotNull null
            Quarter(end, o.obj("earningsEstimate")?.raw("avg"), null, o.obj("revenueEstimate")?.raw("avg"))
        }.filter { q -> past.none { it.end >= q.end - 20 } }.sortedBy { it.end }
        val years = trend.filter { it.str("period") in setOf("0y", "+1y") }.mapNotNull { o ->
            val end = endDay(o) ?: return@mapNotNull null
            YearForecast(end, o.obj("earningsEstimate")?.raw("avg"), o.obj("earningsEstimate")?.raw("growth") ?: o.raw("growth"), o.obj("revenueEstimate")?.raw("growth"))
        }.sortedBy { it.end }
        val events = r.obj("calendarEvents")
        return Earnings(
            next, cal?.get("isEarningsDateEstimate")?.let { (it as? JsonPrimitive)?.contentOrNull == "true" } ?: false, past, coming, years, currency,
            exDividend = events?.raw("exDividendDate")?.toLong()?.takeIf { it > 0 },
            dividendDate = events?.raw("dividendDate")?.toLong()?.takeIf { it > 0 },
        )
    }

    private fun analysts(r: JsonObject, currency: String?): Analysts? {
        val counts = (r.obj("recommendationTrend")?.get("trend") as? JsonArray)?.mapNotNull { t ->
            val o = t as? JsonObject ?: return@mapNotNull null
            val ago = o.str("period")?.removeSuffix("m")?.toIntOrNull()?.let { -it } ?: return@mapNotNull null
            RatingCount(ago, o.int("strongBuy"), o.int("buy"), o.int("hold"), o.int("sell"), o.int("strongSell"))
        }.orEmpty().sortedBy { it.monthsAgo }
        val f = r.obj("financialData")
        val changes = (r.obj("upgradeDowngradeHistory")?.get("history") as? JsonArray)?.mapNotNull { h ->
            val o = h as? JsonObject ?: return@mapNotNull null
            RatingChange(
                epochSec = o.num("epochGradeDate")?.toLong() ?: return@mapNotNull null,
                firm = o.str("firm") ?: return@mapNotNull null,
                toGrade = o.str("toGrade").orEmpty(),
                fromGrade = o.str("fromGrade")?.takeIf { it.isNotBlank() },
                action = o.str("action"),
                target = o.num("currentPriceTarget")?.takeIf { it > 0 },
                priorTarget = o.num("priorPriceTarget")?.takeIf { it > 0 },
            )
        }.orEmpty().sortedByDescending { it.epochSec }.take(6)
        return Analysts(
            counts = counts,
            targetMean = f?.raw("targetMeanPrice"),
            targetLow = f?.raw("targetLowPrice"),
            targetHigh = f?.raw("targetHighPrice"),
            price = f?.raw("currentPrice") ?: r.obj("price")?.raw("regularMarketPrice"),
            opinions = f?.raw("numberOfAnalystOpinions")?.toInt(),
            currency = currency,
            changes = changes,
        )
    }

    private val SECTOR_NAMES = mapOf(
        "realestate" to tx("Real estate"), "consumer_cyclical" to tx("Consumer goods"), "basic_materials" to tx("Materials"),
        "consumer_defensive" to tx("Everyday goods"), "technology" to tx("Technology"), "communication_services" to tx("Communication"),
        "financial_services" to tx("Finance"), "utilities" to tx("Utilities"), "industrials" to tx("Industry"), "energy" to tx("Energy"),
        "healthcare" to tx("Health care"),
    )

    private fun holdings(r: JsonObject): Holdings? {
        val t = r.obj("topHoldings") ?: return null
        val top = (t["holdings"] as? JsonArray)?.mapNotNull { h ->
            val o = h as? JsonObject ?: return@mapNotNull null
            Holding(o.str("holdingName") ?: o.str("symbol") ?: return@mapNotNull null, o.str("symbol"), o.raw("holdingPercent") ?: return@mapNotNull null)
        }.orEmpty().sortedByDescending { it.weight }
        val sectors = (t["sectorWeightings"] as? JsonArray)?.flatMap { s ->
            (s as? JsonObject)?.entries?.mapNotNull { (k, v) -> v.raw()?.takeIf { it > 0 }?.let { (SECTOR_NAMES[k] ?: k.replaceFirstChar { c -> c.uppercase() }) to it } }.orEmpty()
        }.orEmpty().sortedByDescending { it.second }
        return Holdings(top, sectors)
    }

    // ---------- headlines ----------

    /** Headlines from Yahoo search (the "news" array), newest first. */
    fun parseNews(body: String): List<Headline> {
        val news = Json.parseToJsonElement(body).jsonObject["news"] as? JsonArray ?: return emptyList()
        return news.mapNotNull { n ->
            val o = n as? JsonObject ?: return@mapNotNull null
            val title = o.str("title") ?: return@mapNotNull null
            val link = o.str("link") ?: return@mapNotNull null
            Headline(title, o.str("publisher"), link, o.num("providerPublishTime")?.toLong())
        }.sortedByDescending { it.epochSec ?: 0 }
    }

    private val ITEM = Regex("""<item>(.*?)</item>""", RegexOption.DOT_MATCHES_ALL)
    private fun tag(xml: String, name: String) =
        Regex("""<$name[^>]*>(.*?)</$name>""", RegexOption.DOT_MATCHES_ALL).find(xml)?.groupValues?.get(1)?.let(::unescape)?.trim()

    private fun unescape(s: String) = s.removePrefix("<![CDATA[").removeSuffix("]]>")
        .replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'").replace("&apos;", "'").replace("&amp;", "&")

    private val RFC822 = DateTimeFormatter.RFC_1123_DATE_TIME.withLocale(Locale.US)

    /** Headlines from a Google News RSS feed: titles end in " - Source", which is split off. */
    fun parseRss(xml: String): List<Headline> = ITEM.findAll(xml).mapNotNull { m ->
        val item = m.groupValues[1]
        val raw = tag(item, "title") ?: return@mapNotNull null
        val link = tag(item, "link") ?: return@mapNotNull null
        val source = tag(item, "source")
        val title = if (source != null && raw.endsWith(" - ${source}")) raw.removeSuffix(" - ${source}") else raw
        val time = tag(item, "pubDate")?.let { runCatching { java.time.ZonedDateTime.parse(it, RFC822).toEpochSecond() }.getOrNull() }
        Headline(title, source, link, time)
    }.toList().sortedByDescending { it.epochSec ?: 0 }

    // ---------- json helpers ----------

    private fun JsonObject.obj(k: String) = this[k] as? JsonObject
    private fun JsonObject.str(k: String): String? = (this[k] as? JsonPrimitive)?.contentOrNull
    private fun JsonObject.num(k: String): Double? = (this[k] as? JsonPrimitive)?.doubleOrNull
    private fun JsonObject.int(k: String): Int = num(k)?.toInt() ?: 0
    /** Yahoo wraps numbers as {"raw": 1.2, "fmt": "1.20"}; an empty {} means unknown. */
    private fun JsonObject.raw(k: String): Double? = this[k]?.raw()
    private fun JsonElement.raw(): Double? = when (this) {
        is JsonObject -> (this["raw"] as? JsonPrimitive)?.doubleOrNull
        is JsonPrimitive -> doubleOrNull
        else -> null
    }

    /** "Q4 '26" style label from a quarter's end day, by calendar quarter. */
    fun quarterLabel(endDay: Long): String {
        val d = java.time.LocalDate.ofEpochDay(endDay)
        return d.format(DateTimeFormatter.ofPattern("MMM ''yy", Lang.locale))
    }

    @Suppress("unused")
    private fun dateOf(sec: Long) = Instant.ofEpochSecond(sec).atOffset(ZoneOffset.UTC).toLocalDate()
}
