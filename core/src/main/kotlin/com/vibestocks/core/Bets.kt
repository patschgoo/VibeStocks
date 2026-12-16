package com.vibestocks.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Short-term "bets": the risky side of the app, kept apart from the long-term ranking.
 *
 * Built every weeknight on GitHub (see the ranker's BetsRun) and downloaded by the app as bets.json.gz.
 * Every bet says how it can lose ([BetSide]), why it was flagged, the date that matters and, where the
 * data allows, what happened after similar setups in the past ([Odds]). Odds are counts of past cases,
 * never a promise.
 */
@Serializable
data class BetsFile(
    @SerialName("v") val version: Int = 1,
    /** When the file was built, epoch milliseconds. */
    @SerialName("b") val built: Long,
    /** Epoch day of the closing prices the bets are based on. */
    @SerialName("d") val day: Long,
    @SerialName("bs") val bets: List<Bet>,
)

/** Whether the worst case is losing the stake, or more than the stake. */
enum class BetSide { STAKE, MORE }

/** How much the data behind a signal can be trusted. */
enum class Quality(val label: String) { SOLID("solid"), LIMITED("limited"), PATCHY("patchy"), UNOFFICIAL("unofficial") }

/** The kinds of signals, which side they belong to, and where their data comes from. */
enum class BetKind(val label: String, val title: String, val side: BetSide, val quality: Quality, val source: String) {
    RESULTS(tx("Results"), tx("Results coming up"), BetSide.STAKE, Quality.SOLID, tx("Nasdaq earnings calendar, past beats and misses")),
    UPGRADES(tx("Upgrades"), tx("Analyst upgrades"), BetSide.STAKE, Quality.SOLID, tx("Rating changes from Yahoo, years of history")),
    INSIDERS(tx("Insiders"), tx("Insider buying"), BetSide.STAKE, Quality.SOLID, tx("SEC Form 4 filings (via Yahoo), US only")),
    VOLUME(tx("Volume"), tx("Volume spike"), BetSide.STAKE, Quality.SOLID, tx("Yahoo daily prices")),
    BREAKOUT(tx("Breakout"), tx("52-week high on heavy volume"), BetSide.STAKE, Quality.SOLID, tx("Yahoo daily prices")),
    BOUNCE(tx("Bounce"), tx("Oversold big name"), BetSide.STAKE, Quality.SOLID, tx("Yahoo daily prices")),
    SQUEEZE(tx("Squeeze"), tx("Short squeeze setup"), BetSide.STAKE, Quality.SOLID, tx("Yahoo short interest, twice a month, US only")),
    OPTIONS(tx("Options"), tx("Unusual options"), BetSide.STAKE, Quality.LIMITED, tx("Yahoo option chains, most-traded US names")),
    FDA("FDA", tx("FDA decision dates"), BetSide.STAKE, Quality.PATCHY, tx("Picked out of headlines, no free calendar")),
    INDEX(tx("Index"), tx("Index additions"), BetSide.STAKE, Quality.PATCHY, tx("Picked out of headlines (“to join S&P 500”)")),
    BUZZ("Buzz", tx("Reddit buzz"), BetSide.STAKE, Quality.UNOFFICIAL, tx("ApeWisdom mention counts, unofficial")),
    SHORT(tx("Short"), tx("Short a run-up"), BetSide.MORE, Quality.SOLID, tx("Yahoo daily prices")),
    SELL_OPTIONS(tx("Sell options"), tx("Sell options before results"), BetSide.MORE, Quality.LIMITED, tx("Yahoo option chains, past results moves")),
    LEVERAGE(tx("Leverage"), tx("Margin on a deep dip"), BetSide.MORE, Quality.SOLID, tx("Yahoo daily prices")),
    LOCKUP(tx("Lock-up"), tx("IPO lock-up ending"), BetSide.MORE, Quality.SOLID, tx("First trading day + about 180 days")),
    ;

    companion object {
        fun of(code: String) = entries.firstOrNull { it.name == code }
    }
}

/**
 * What happened after similar setups: [win] cases went the bet's way, [lose] went against it, out of [n].
 * The rest moved too little to count either way.
 */
@Serializable
data class Odds(
    @SerialName("w") val win: Int,
    @SerialName("l") val lose: Int,
    @SerialName("n") val n: Int,
    @SerialName("wl") val winLabel: String,
    @SerialName("ll") val loseLabel: String,
    /** "of 100 similar past cases, a month later" */
    @SerialName("t") val basis: String,
)

/** One line of "why it's flagged", with where it comes from. */
@Serializable
data class Fact(@SerialName("t") val text: String, @SerialName("s") val source: String)

@Serializable
data class Bet(
    @SerialName("s") val symbol: String,
    @SerialName("n") val name: String,
    /** [BetKind] name. */
    @SerialName("k") val kind: String,
    @SerialName("p") val price: Double,
    @SerialName("c") val currency: String = "USD",
    /** Price change since [changeFrom], as a fraction. */
    @SerialName("ch") val change: Double? = null,
    @SerialName("cf") val changeFrom: Long? = null,
    /** The date that matters (epoch day), what it is, and whether it is only roughly known. */
    @SerialName("dt") val date: Long? = null,
    @SerialName("dl") val dateLabel: String? = null,
    @SerialName("da") val dateRough: Boolean = false,
    @SerialName("o") val odds: Odds? = null,
    /** Why there are no odds, when [odds] is null. */
    @SerialName("no") val noOdds: String? = null,
    /** 1..5: how many signs fire and how strongly. */
    @SerialName("st") val strength: Int = 1,
    /** One line: the main reason, then details. */
    @SerialName("w") val why: String,
    @SerialName("wb") val whyBold: String,
    @SerialName("f") val facts: List<Fact> = emptyList(),
    /** Next-day moves after the last few results, oldest first, as fractions. */
    @SerialName("pm") val pastMoves: List<Double> = emptyList(),
    /** Move the options market expects around the date, as a fraction (straddle / price). */
    @SerialName("im") val impliedMove: Double? = null,
    /** Yearly volatility used for the payoff table (implied if known, else from the last year's prices). */
    @SerialName("vol") val volatility: Double? = null,
    @SerialName("rk") val risk: String? = null,
) {
    val betKind: BetKind? get() = BetKind.of(kind)
    val side: BetSide get() = betKind?.side ?: BetSide.STAKE
    /** A stable id for stars and "new since yesterday". */
    val id: String get() = "${kind}:${symbol}"
}

object Bets {
    const val FORMAT = 1
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false; explicitNulls = false }

    fun encode(f: BetsFile): String = json.encodeToString(BetsFile.serializer(), f)
    fun decode(s: String): BetsFile = json.decodeFromString(BetsFile.serializer(), s)
    fun readable(f: BetsFile) = f.version <= FORMAT

    /** The "capped way" to make the same bet with at most the stake at risk. */
    fun cappedWay(kind: BetKind): String? = when (kind) {
        BetKind.SHORT, BetKind.LOCKUP -> tx("A put warrant or knock-out short (Trade Republic, Scalable): you can lose only what you put in.")
        BetKind.SELL_OPTIONS -> tx("Sell, but also buy cheaper options further out (an “iron condor”), so the worst case has a floor.")
        BetKind.LEVERAGE -> tx("A 2× factor certificate or knock-out long: you can lose only what you put in.")
        else -> null
    }

    /** How the worst case reads on a card. */
    fun maxLoss(side: BetSide) = if (side == BetSide.STAKE) tx("Max loss: your stake") else tx("Loss: no limit")
}

// ---------------------------------------------------------------------------------------------------
// Signals from daily prices. Each rule looks at one day [i] of a daily series, so the same rule can be
// replayed over the past to count what happened afterwards (see [BaseRates]).
// ---------------------------------------------------------------------------------------------------

/** A daily series: closes and volumes, oldest first. */
class Daily(val days: LongArray, val close: DoubleArray, val volume: DoubleArray) {
    val size get() = close.size

    companion object {
        fun of(points: List<PricePoint>): Daily {
            val p = points.filter { it.close > 0 && it.close.isFinite() }.sortedBy { it.epochDay }
            return Daily(LongArray(p.size) { p[it].epochDay }, DoubleArray(p.size) { p[it].close }, DoubleArray(p.size) { p[it].volume ?: 0.0 })
        }
    }

    fun index(day: Long): Int {
        var lo = 0; var hi = size - 1; var ans = -1
        while (lo <= hi) { val m = (lo + hi) / 2; if (days[m] <= day) { ans = m; lo = m + 1 } else hi = m - 1 }
        return ans
    }

    fun avgVolume(end: Int, n: Int): Double {
        val from = max(0, end - n); if (end <= from) return 0.0
        var s = 0.0; for (k in from until end) s += volume[k]; return s / (end - from)
    }

    fun medianVolume(end: Int, n: Int): Double {
        val from = max(0, end - n); if (end <= from) return 0.0
        val v = volume.copyOfRange(from, end).sorted(); return v[v.size / 2]
    }

    /** Average traded value a day over the [n] days before [end], in the listing currency. */
    fun dollarVolume(end: Int, n: Int): Double {
        val from = max(0, end - n); if (end <= from) return 0.0
        var s = 0.0; for (k in from until end) s += volume[k] * close[k]; return s / (end - from)
    }

    fun rsi(i: Int, n: Int = 14): Double? {
        if (i < n) return null
        var up = 0.0; var dn = 0.0
        for (k in i - n + 1..i) { val d = close[k] - close[k - 1]; if (d > 0) up += d else dn -= d }
        if (dn == 0.0) return 100.0
        return 100 - 100 / (1 + up / dn)
    }

    /** Yearly volatility of daily returns over the [n] days up to [i]. */
    fun volatility(i: Int, n: Int = 250): Double? {
        val from = max(1, i - n + 1); if (i - from < 20) return null
        val r = (from..i).map { ln(close[it] / close[it - 1]) }
        val m = r.average(); val v = r.sumOf { (it - m) * (it - m) } / (r.size - 1)
        return sqrt(v * 252)
    }

    fun change(i: Int, back: Int): Double? = if (i - back < 0) null else close[i] / close[i - back] - 1
}

object Signals {
    const val MONTH = 21
    const val QUARTER = 63

    /** Volume: the last 3 days averaged 3× the usual (median of the 50 before), with real money behind it. */
    fun volumeSpike(d: Daily, i: Int): Double? {
        if (i < 55) return null
        val usual = d.medianVolume(i - 2, 50); if (usual <= 0) return null
        val recent = (d.volume[i] + d.volume[i - 1] + d.volume[i - 2]) / 3
        val ratio = recent / usual
        // A stock that usually hardly trades makes any day look huge: it has to be traded for 1M$ a day already.
        return if (ratio >= 3 && usual * d.close[i] >= 1e6 && d.dollarVolume(i + 1, 3) >= 5e6 && d.close[i] >= 2) ratio else null
    }

    /** Breakout: a new 52-week closing high on at least twice the usual volume. */
    fun breakout(d: Daily, i: Int): Double? {
        if (i < 252) return null
        var hi = 0.0; for (k in i - 251 until i) hi = max(hi, d.close[k])
        if (d.close[i] <= hi) return null
        val usual = d.avgVolume(i, 50); if (usual <= 0) return null
        val ratio = d.volume[i] / usual
        return if (ratio >= 2 && d.dollarVolume(i + 1, 20) >= 2e7) ratio else null
    }

    /** Bounce: a big, heavily traded name with RSI(14) under 25. Returns the RSI. */
    fun oversold(d: Daily, i: Int): Double? {
        val r = d.rsi(i) ?: return null
        return if (r < 25 && d.dollarVolume(i + 1, 20) >= 1e8) r else null
    }

    /** Short setup: price at least doubled in 3 months (and at least $5). Returns the rise. */
    fun runUp(d: Daily, i: Int): Double? {
        val c = d.change(i, QUARTER) ?: return null
        return if (c >= 1.0 && d.close[i] >= 5 && d.dollarVolume(i + 1, 20) >= 2e6) c else null
    }

    /** Deep dip: a big name 40 %+ below its 3-month high. Returns the fall (negative). */
    fun deepDip(d: Daily, i: Int): Double? {
        if (i < QUARTER) return null
        var hi = 0.0; for (k in i - QUARTER..i) hi = max(hi, d.close[k])
        val fall = d.close[i] / hi - 1
        return if (fall <= -0.4 && d.dollarVolume(i + 1, 20) >= 1e8) fall else null
    }

    /** Days since the first trading day when an IPO's lock-up usually ends. */
    const val LOCKUP_DAYS = 180L
}

/**
 * What happened after a rule fired in the past: replays it over every series, a case at most once every
 * [gap] trading days per stock, and counts how many were up or down by [move] or more [horizon] trading
 * days later. Only cases whose outcome is already known count.
 */
object BaseRates {
    data class Count(val win: Int, val lose: Int, val n: Int)

    fun count(
        series: Collection<Daily>,
        horizon: Int,
        move: Double = 0.10,
        gap: Int = Signals.MONTH,
        betOnFall: Boolean = false,
        rule: (Daily, Int) -> Boolean,
    ): Count {
        var win = 0; var lose = 0; var n = 0
        for (d in series) {
            var i = 0
            while (i < d.size - horizon) {
                if (rule(d, i)) {
                    val r = d.close[i + horizon] / d.close[i] - 1
                    n++
                    val up = r >= move; val down = r <= -move
                    if (if (betOnFall) down else up) win++
                    if (if (betOnFall) up else down) lose++
                    i += gap
                } else i++
            }
        }
        return Count(win, lose, n)
    }

    /** Outcomes after given event days (results dates, insider buys, upgrades), [horizon] trading days on. */
    fun afterDays(events: Map<Daily, List<Long>>, horizon: Int, move: Double = 0.10, betOnFall: Boolean = false): Count {
        var win = 0; var lose = 0; var n = 0
        for ((d, days) in events) for (day in days.distinct()) {
            // The close before the event day: the price you could have bought at.
            val i = d.index(day - 1); if (i < 0 || i + horizon >= d.size) continue
            val r = d.close[i + horizon] / d.close[i] - 1
            n++
            if (if (betOnFall) r <= -move else r >= move) win++
            if (if (betOnFall) r >= move else r <= -move) lose++
        }
        return Count(win, lose, n)
    }

    /** Scaled to "out of 100", or null when there were too few cases to say anything. */
    fun odds(c: Count, winLabel: String, loseLabel: String, basis: (Int) -> String, min: Int = 30): Odds? {
        if (c.n < min) return null
        val w = Math.round(100.0 * c.win / c.n).toInt(); val l = Math.round(100.0 * c.lose / c.n).toInt()
        return Odds(w, l, 100, winLabel, loseLabel, basis(c.n))
    }
}

// ---------------------------------------------------------------------------------------------------
// Payoffs: "what 100 € could do" for the plain way and the capped or geared way, plus costs and tax.
// ---------------------------------------------------------------------------------------------------

object Payoff {
    data class Row(val label: String, val values: List<Double>, val capped: Boolean = false)
    data class Table(val moves: List<Double>, val rows: List<Row>, val note: String)

    private fun cdf(x: Double): Double {
        // Abramowitz-Stegun approximation of the normal CDF; plenty for a rough table.
        val t = 1 / (1 + 0.2316419 * abs(x))
        val d = 0.3989423 * exp(-x * x / 2)
        val p = d * t * (0.3193815 + t * (-0.3565638 + t * (1.781478 + t * (-1.821256 + t * 1.330274))))
        return if (x >= 0) 1 - p else p
    }

    /** Black-Scholes price (no rates, no dividends) of a call or put. */
    fun option(s: Double, k: Double, t: Double, vol: Double, call: Boolean): Double {
        if (t <= 0 || vol <= 0) return max(0.0, if (call) s - k else k - s)
        val sd = vol * sqrt(t)
        val d1 = (ln(s / k) + sd * sd / 2) / sd
        val d2 = d1 - sd
        return if (call) s * cdf(d1) - k * cdf(d2) else k * cdf(-d2) - s * cdf(-d1)
    }

    /** Leverage of a 3-month at-the-money warrant: how many % it moves per 1 % of the share. */
    fun lever(vol: Double, call: Boolean = true): Double {
        val s = 100.0; val c = option(s, s, 0.25, vol, call); val c2 = option(s * 1.01, s, 0.25, vol, call)
        return abs(c2 - c) / c * 100
    }

    private fun e(v: Double) = Math.round(v).toDouble()

    /**
     * 100 € in each way, a month later, if the price moves by each of the table's moves. Warrants are
     * 3-month at-the-money ones priced with [vol]; a month of their time value is gone by then.
     */
    fun table(kind: BetKind, vol: Double, impliedMove: Double?): Table {
        val v = vol.coerceIn(0.15, 2.5)
        val stake = 100.0
        fun warrant(call: Boolean, moves: List<Double>): List<Double> {
            val now = option(100.0, 100.0, 0.25, v, call)
            return moves.map { m -> e(stake / now * option(100 * (1 + m), 100.0, 0.25 - 1.0 / 12, v, call)) }
        }
        return when (kind.side) {
            BetSide.STAKE -> {
                val m = listOf(-0.2, 0.0, 0.2)
                val lev = lever(v)
                Table(m, listOf(
                    Row(tx("Shares"), m.map { e(stake * (1 + it)) }),
                    Row(txf("Call warrant, lever {0}", Math.round(lev)), warrant(true, m)),
                ), tx("Warrant: 3 months, at today's price, a month later."))
            }
            BetSide.MORE -> when (kind) {
                BetKind.LEVERAGE -> {
                    val m = listOf(-0.6, -0.2, 0.0, 0.2)
                    Table(m, listOf(
                        Row(tx("2× on margin"), m.map { e(stake * (1 + 2 * it)) }),
                        Row(tx("2× factor certificate"), m.map { e(max(0.0, stake * (1 + 2 * it))) }, capped = true),
                    ), tx("Margin: 100 € of yours plus 100 € borrowed; interest left out."))
                }
                BetKind.SELL_OPTIONS -> {
                    // Sell an at-the-money straddle for [im] of the price; the condor also buys wings 2 × im out.
                    val im = (impliedMove ?: 0.1).coerceIn(0.02, 0.5)
                    val m = listOf(-3 * im, -im / 2, 0.0, im / 2, 3 * im).map { Math.round(it * 100) / 100.0 }
                    val units = stake / im
                    val straddle = m.map { e(stake + units * (im - abs(it))) }
                    val wing = 2 * im; val wingCost = im * 0.25
                    val condor = m.map { mv -> e(stake + units * (im - wingCost - min(abs(mv), wing))) }
                    Table(m, listOf(Row(tx("Sell straddle"), straddle), Row(tx("Iron condor"), condor, capped = true)),
                        tx("Collect 100 € of option money, plus 100 € as cushion; at expiry."))
                }
                else -> {
                    val m = listOf(-0.2, 0.0, 0.2, 1.0, 2.0)
                    Table(m, listOf(
                        Row(tx("Short the shares"), m.map { e(stake * (1 - it)) }),
                        Row(txf("Put warrant, lever {0}", Math.round(lever(v, call = false))), warrant(false, m), capped = true),
                    ), tx("A short owes the rise: after +200 % you owe 100 € on top."))
                }
            }
        }
    }

    // ---------- costs and tax (Germany, Trade Republic style) ----------

    const val ORDER_FEE = 1.0
    const val TAX = 0.26375

    /**
     * What is left of [end] (from a 100 € stake) after a 1 € fee each way, the buy/sell gap ([spread] of
     * the money traded) and 26.4 % tax on a gain, assuming the 1,000 € allowance is used up.
     */
    fun afterCosts(end: Double, stake: Double = 100.0, spread: Double = 0.015): Double {
        val costs = 2 * ORDER_FEE + spread * (stake + max(0.0, end)) / 2
        val gain = end - stake - costs
        val tax = if (gain > 0) gain * TAX else 0.0
        return Math.round(end - costs - tax).toDouble()
    }
}
