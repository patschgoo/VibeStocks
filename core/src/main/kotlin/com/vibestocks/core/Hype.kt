package com.vibestocks.core

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The hype check: how far a price has run ahead of its usual pace and of the business behind it.
 *
 * Six signs, each lit from 0 (off) to 1 (fully lit). The percentage is how much of them is lit, weighted:
 *  - Run-up (25): the last 6 months against the usual 6-month move
 *  - Above its 10-month average (20): roughly the 200-day line
 *  - Trading volume (15): the last full month against the 12 before
 *  - Price against sales (20): the last 12 months' price change against sales growth; losing money adds to it
 *  - Analysts' target (10): price above their average target
 *  - Headlines (10): this week's English headlines against the weeks before
 *
 * Signs without data are left out of the weighting. The nightly list only has prices, so its rows use the
 * first three ([fromPrices]); the detail page adds the rest. Not a forecast: hyped prices can keep rising.
 */
object Hype {

    enum class Sign(val label: String, val weight: Int) {
        RUN_UP(tx("Run-up, 6 months"), 25),
        ABOVE_AVERAGE(tx("Above its 10-month average"), 20),
        VOLUME(tx("Trading volume"), 15),
        PRICE_VS_SALES(tx("Price vs sales, 1 year"), 20),
        TARGET(tx("Vs analysts' target"), 10),
        HEADLINES(tx("Headlines this week"), 10),
    }

    /** One sign: how lit it is (0..1) and its own number in words, e.g. "+212 % (usual ±40 %)". */
    data class Reading(val sign: Sign, val level: Double, val value: String)

    data class Result(val percent: Int, val readings: List<Reading>) {
        val word: String get() = word(percent)
    }

    /** Rows get a red tag from this percentage. */
    const val HIGH = 60

    fun word(percent: Int) = when {
        percent >= HIGH -> tx("High hype")
        percent >= 30 -> tx("Some hype")
        else -> tx("Calm")
    }

    /** From monthly bars alone (the nightly list); null without a year of prices. */
    fun fromPrices(monthly: List<PricePoint>): Result? = compute(monthly, null, null, null)

    /**
     * [monthly] = monthly bars, oldest first or not; [business] and [analysts] from Yahoo; [buzz] = English
     * headline counts for this week and the 3 weeks before.
     */
    fun compute(
        monthly: List<PricePoint>,
        business: Business?,
        analysts: Analysts?,
        buzz: Buzz?,
    ): Result? {
        val m = monthly.sortedBy { it.epochDay }
        if (m.size < 12) return null
        val v = m.map { it.close }
        val out = ArrayList<Reading>()

        // Run-up: the last 6 months against the usual size of a 6-month move (median, last 10 years).
        val r6 = v.last() / v[v.size - 7] - 1
        val moves = (maxOf(0, v.size - 127) until v.size - 7).map { abs(v[it + 6] / v[it] - 1) }
        val usual = if (moves.size >= 12) median(moves) else 0.3
        val run = minOf(lerp(r6, 0.25, 0.8), lerp(r6 / usual.coerceAtLeast(0.05), 1.5, 3.0))
        out += Reading(Sign.RUN_UP, run, txf("{0} (usual ±{1})", pct(r6, true), pct(usual, false)))

        // Above the 10-month average.
        val avg = v.takeLast(10).average()
        val gap = v.last() / avg - 1
        out += Reading(Sign.ABOVE_AVERAGE, lerp(gap, 0.15, 0.6), pct(gap, true))

        // Volume: the last full month (the newest bar may be a part month) against the median of the 12 before.
        val vols = m.dropLast(1).map { it.volume }
        if (vols.size >= 13 && vols.takeLast(13).all { it != null && it > 0 }) {
            val last = vols.last()!!
            val before = median(vols.takeLast(13).dropLast(1).map { it!! })
            val ratio = last / before
            out += Reading(Sign.VOLUME, lerp(ratio, 1.5, 3.5), String.format(com.vibestocks.core.Lang.locale, tx("%.1f× normal"), ratio))
        }

        // Price against sales over the last 12 months.
        val r12 = if (v.size >= 13) v.last() / v[v.size - 13] - 1 else null
        val sales = business?.revenueGrowth
        if (r12 != null && sales != null) {
            val ahead = (1 + r12) / (1 + sales.coerceAtLeast(-0.5)) - 1
            val loss = (business.profitMargin ?: 0.0) < 0
            val lvl = (lerp(ahead, 0.4, 1.5) + if (loss && r12 > 0.5) 0.3 else 0.0).coerceAtMost(1.0)
            out += Reading(Sign.PRICE_VS_SALES, lvl, txf("Price {0}, sales {1}", pct(r12, true), pct(sales, true)) + if (loss) tx(", loss") else "")
        }

        // Above the analysts' average target.
        val target = analysts?.targetMean
        val price = analysts?.price
        if (target != null && price != null && target > 0 && price > 0) {
            val over = price / target - 1
            out += Reading(Sign.TARGET, lerp(over, 0.0, 0.3), if (over >= 0) txf("{0} above", pct(over, false)) else txf("{0} below", pct(-over, false)))
        }

        buzz(buzz)?.let { (week, usualWeek) ->
            val ratio = week / usualWeek.coerceAtLeast(1.0)
            out += Reading(Sign.HEADLINES, lerp(ratio, 2.0, 5.0), (if (week >= CAP) "${CAP}+" else "${week}") + txf(" (usual {0})", usualWeek.roundToInt()))
        }

        val w = out.sumOf { it.sign.weight }
        val percent = (out.sumOf { it.level * it.sign.weight } / w * 100).roundToInt().coerceIn(0, 100)
        return Result(percent, out)
    }

    /**
     * English headline counts from Google News: the last 7 days and the 3 weeks before. Google returns at most
     * [CAP] items per search, so a count at the cap means "at least".
     */
    data class Buzz(val week: Int, val threeWeeksBefore: Int) {
        val usual: Double get() = threeWeeksBefore / 3.0
    }

    const val CAP = 100

    /** This week and the usual week, or null when the counts can't say (always busy, or too few to compare). */
    fun buzz(b: Buzz?): Pair<Int, Double>? {
        if (b == null) return null
        if (b.week >= CAP && b.threeWeeksBefore >= CAP) return null
        if (b.week < 5 && b.threeWeeksBefore < 6) return null
        return b.week to b.usual
    }

    internal fun lerp(x: Double, from: Double, to: Double) = ((x - from) / (to - from)).coerceIn(0.0, 1.0)

    internal fun median(xs: List<Double>): Double {
        val s = xs.sorted()
        return if (s.size % 2 == 1) s[s.size / 2] else (s[s.size / 2 - 1] + s[s.size / 2]) / 2
    }

    internal fun pct(f: Double, signed: Boolean): String {
        val p = (f * 100).roundToInt()
        val n = String.format(com.vibestocks.core.Lang.locale, "%,d", abs(p))
        return (if (signed) (if (p >= 0) "+" else "−") else "") + n + " %"
    }
}

/**
 * The outlook: what analysts, past results and recent headlines say, summed up out of 100. Not a chance and
 * not a prediction: forecasts are often wrong. Parts without data are left out; under 3 parts, no outlook.
 */
object Outlook {

    enum class Part(val label: String, val weight: Int) {
        PROFIT(tx("Profit forecast, next year"), 25),
        SALES(tx("Sales forecast, next year"), 15),
        BEATS(tx("Beat the forecast"), 15),
        MOOD(tx("Analysts' mood"), 15),
        TARGET(tx("Analysts' target"), 15),
        NEWS(tx("News mood, last 2 weeks"), 15),
    }

    /** One part: 0 (bad) to 1 (good), and its number in words. */
    data class Reading(val part: Part, val level: Double, val value: String)

    data class Result(val score: Int, val readings: List<Reading>) {
        val word: String get() = word(score)
    }

    fun word(score: Int) = when {
        score >= 60 -> tx("Good")
        score >= 40 -> tx("Mixed")
        else -> tx("Weak")
    }

    fun compute(insights: Insights?, headlines: List<Headline>?, nowSec: Long = System.currentTimeMillis() / 1000): Result? {
        val out = ArrayList<Reading>()
        val e = insights?.earnings
        val a = insights?.analysts
        // The next full year Yahoo has a forecast for (+1y), else this one (0y).
        val year = e?.years?.lastOrNull { it.growth != null || it.eps != null }
        if (year != null) {
            val g = year.growth
            if (year.eps != null && year.eps < 0) out += Reading(Part.PROFIT, 0.1, tx("Losses expected"))
            else if (g != null) out += Reading(Part.PROFIT, Hype.lerp(g, -0.1, 0.25), Hype.pct(g, true))
        }
        e?.years?.lastOrNull { it.revenueGrowth != null }?.revenueGrowth?.let { g ->
            out += Reading(Part.SALES, Hype.lerp(g, -0.05, 0.25), Hype.pct(g, true))
        }
        val past = e?.past?.filter { it.surprise != null }.orEmpty()
        if (past.size >= 2) {
            val beats = past.count { it.surprise!! > 0 }
            out += Reading(Part.BEATS, beats.toDouble() / past.size, txf("{0} of last {1}", beats, past.size))
        }
        a?.now?.let { n ->
            if (n.total >= 3) out += Reading(Part.MOOD, Hype.lerp(n.buys.toDouble() / n.total, 0.3, 0.85), a.mood ?: tx("Mixed"))
        }
        val t = a?.targetMean
        val p = a?.price
        if (t != null && p != null && t > 0 && p > 0) {
            val up = t / p - 1
            out += Reading(Part.TARGET, Hype.lerp(up, -0.15, 0.3), if (up >= 0) txf("{0} above price", Hype.pct(up, false)) else txf("{0} below price", Hype.pct(-up, false)))
        }
        val recent = headlines.orEmpty().filter { (it.epochSec ?: 0) >= nowSec - 14 * 86_400 }.map { NewsTags.mood(it.title) }
        val good = recent.count { it > 0 }
        val bad = recent.count { it < 0 }
        if (good + bad >= 3) out += Reading(Part.NEWS, (good + 1.0) / (good + bad + 2.0), txf("{0} good, {1} bad", good, bad))

        if (out.size < 3) return null
        val w = out.sumOf { it.part.weight }
        return Result((out.sumOf { it.level * it.part.weight } / w * 100).roundToInt().coerceIn(0, 100), out)
    }
}

/**
 * Tags and a rough good/bad mood for headlines, from the words in them (English and German).
 * Words miss sarcasm and context, so a tag can be wrong; the app says so.
 */
object NewsTags {

    enum class Tag(val label: String) { DEAL("Deal"), RESULTS(tx("Results")), LEGAL(tx("Legal")), PRODUCT(tx("Product")) }

    private fun words(vararg w: String) = w.toList()

    // Checked in this order: a lawsuit about a deal is Legal.
    private val TAGS = listOf(
        Tag.LEGAL to words("lawsuit", "sues", "sued", "probe", "investigation", "antitrust", "regulator", "fined", "court", "settlement", tx("sec charges"), "klage", "verklagt", "ermittlung", "kartell", "strafe", "gericht"),
        Tag.DEAL to words("acquire", "acquisition", "acquires", "merger", tx("merge "), "takeover", "buyout", tx("to buy "), "deal", "contract", "partnership", tx("partners with"), "agreement", tx("stake in"), tx("übernahme"), tx("übernimmt"), "fusion", "auftrag", "vertrag", "partnerschaft", "kooperation", "beteiligung"),
        Tag.RESULTS to words("earnings", "results", "quarter", "revenue", "profit", "guidance", "eps", "q1 ", "q2 ", "q3 ", "q4 ", "quartal", "zahlen", "umsatz", "gewinn", "prognose"),
        Tag.PRODUCT to words("launch", "unveil", "introduces", tx("new product"), tx("rolls out"), "approval", "approved", "fda", tx("stellt vor"), "neues", "zulassung", tx("präsentiert")),
    )

    private val GOOD = words(
        "beat", "beats", "surge", "soar", "jump", "rally", "record", "raise", "raises", "raised", "upgrade", "strong", "growth", "wins", tx("win "), "approval", "approved", "boost", "gain", "tops", "outperform", "higher", "rises", "climbs", tx("buy rating"),
        "steigt", "rekord", "hebt", "kaufempfehlung", "stark", "gewinnt", tx("übertrifft"), tx("erhöht"), "zulassung", tx("kursziel angehoben"),
    )
    private val BAD = words(
        "miss", "misses", "plunge", "plunges", "fall", "falls", "drop", "drops", "slump", "cut", "cuts", "downgrade", "weak", "lawsuit", "probe", "fined", "loss", "losses", "warns", "warning", "layoff", "recall", "lower", "sell-off", "crash", "investigation", "sues",
        tx("fällt"), "sinkt", "einbruch", "verlust", "warnt", "senkt", "abstufung", "klage", "schwach", tx("rückruf"), "stellenabbau", "verfehlt",
    )

    /** Words match at the start of a word, so "acquire" also finds "acquires". */
    private val TAG_RX = TAGS.map { (tag, ws) -> tag to Regex(ws.joinToString("|", "(?<![\\p{L}])(?:", ")") { Regex.escape(it.trim()) }) }

    fun tag(title: String): Tag? {
        val t = title.lowercase()
        return TAG_RX.firstOrNull { (_, rx) -> rx.containsMatchIn(t) }?.first
    }

    private fun whole(ws: List<String>) = ws.map { Regex("(?<![\\p{L}])" + Regex.escape(it.trim()) + "(?![\\p{L}])") }
    private val GOOD_RX = whole(GOOD)
    private val BAD_RX = whole(BAD)

    /** +1 good, −1 bad, 0 neutral or unclear. */
    fun mood(title: String): Int {
        val t = " " + title.lowercase().replace(Regex("[^\\p{L}\\p{N} -]"), " ") + " "
        val g = GOOD_RX.count { it.containsMatchIn(t) }
        val b = BAD_RX.count { it.containsMatchIn(t) }
        return when {
            g > b -> 1
            b > g -> -1
            else -> 0
        }
    }
}
