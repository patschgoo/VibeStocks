package com.vibestocks.core

import kotlin.math.abs

/**
 * The trend card: a slow long-term view (price against its 200-day average, the last 12 months against
 * the MSCI World) and, one tap away, the short-term view (5-day move, RSI and a buy/sell pressure gauge).
 * Worked out from daily prices the app already has.
 */
object Trend {

    data class LongTerm(
        /** Price against its 200-day average, as a fraction (0.06 = 6 % above). */
        val vsAverage: Double,
        /** Change over the last 12 months, as a fraction. */
        val year: Double?,
        /** The MSCI World over the same 12 months, when known. */
        val benchmarkYear: Double?,
        /** The last 250 trading days for the chart: prices and their 200-day average (null where not enough days). */
        val prices: List<Double>,
        val averages: List<Double?>,
    ) {
        val label: String get() = when {
            vsAverage > 0.02 -> tx("Uptrend")
            vsAverage < -0.02 -> tx("Downtrend")
            else -> tx("Sideways")
        }
    }

    data class ShortTerm(
        /** Change over the last 5 trading days, as a fraction. */
        val fiveDays: Double,
        /** 14-day relative strength index, 0 to 100. */
        val rsi: Double,
        /** Gauge position 0 (strong sell pressure) to 1 (strong buy pressure). */
        val pressure: Double,
    ) {
        val label: String get() = when {
            pressure >= 0.8 -> tx("Strong buy pressure")
            pressure >= 0.6 -> tx("Buy pressure")
            pressure > 0.4 -> tx("Neutral")
            pressure > 0.2 -> tx("Sell pressure")
            else -> tx("Strong sell pressure")
        }
    }

    /** Needs about a year of daily prices; null when there are fewer than 200 days. */
    fun longTerm(daily: List<PricePoint>, benchmark: List<PricePoint>? = null): LongTerm? {
        val d = daily.sortedBy { it.epochDay }
        if (d.size < 200) return null
        val p = d.map { it.shownPrice }
        val avg = sma(p, 200)
        val last = p.last()
        val lastAvg = avg.last() ?: return null
        val lastDay = d.last().epochDay
        val year = changeSince(d, lastDay - 365)
        val bench = benchmark?.sortedBy { it.epochDay }?.let { b -> if (b.size >= 2) changeSince(b, lastDay - 365, lastDay) else null }
        val from = (p.size - 250).coerceAtLeast(0)
        return LongTerm(last / lastAvg - 1, year, bench, p.subList(from, p.size), avg.subList(from, avg.size))
    }

    /** Needs 15 daily prices; null with fewer. */
    fun shortTerm(daily: List<PricePoint>): ShortTerm? {
        val p = daily.sortedBy { it.epochDay }.map { it.shownPrice }
        if (p.size < 15) return null
        val five = p.last() / p[p.size - 6] - 1
        val r = rsi(p, 14)
        // RSI 30..70 spans the gauge; a strong 5-day move nudges it a little.
        val pos = ((r - 30) / 40 + five * 2).coerceIn(0.0, 1.0)
        return ShortTerm(five, r, pos)
    }

    /** Simple moving average over [n] values; null until there are [n] values. */
    fun sma(v: List<Double>, n: Int): List<Double?> {
        val out = ArrayList<Double?>(v.size)
        var sum = 0.0
        for (i in v.indices) {
            sum += v[i]
            if (i >= n) sum -= v[i - n]
            out += if (i >= n - 1) sum / n else null
        }
        return out
    }

    /** Wilder's RSI over the last [n] changes. */
    fun rsi(p: List<Double>, n: Int): Double {
        var gain = 0.0
        var loss = 0.0
        for (i in 1..n) {
            val ch = p[i] - p[i - 1]
            if (ch > 0) gain += ch else loss -= ch
        }
        gain /= n; loss /= n
        for (i in n + 1 until p.size) {
            val ch = p[i] - p[i - 1]
            gain = (gain * (n - 1) + (if (ch > 0) ch else 0.0)) / n
            loss = (loss * (n - 1) + (if (ch < 0) -ch else 0.0)) / n
        }
        if (loss == 0.0) return if (gain == 0.0) 50.0 else 100.0
        return 100 - 100 / (1 + gain / loss)
    }

    /** Change from the last price on or before [day] to the last price on or before [to]. */
    private fun changeSince(d: List<PricePoint>, day: Long, to: Long = Long.MAX_VALUE): Double? {
        val start = d.lastOrNull { it.epochDay <= day } ?: return null
        val end = d.lastOrNull { it.epochDay <= to } ?: return null
        if (end.epochDay - start.epochDay < 300 || abs(start.shownPrice) < 1e-12) return null
        return end.shownPrice / start.shownPrice - 1
    }
}
