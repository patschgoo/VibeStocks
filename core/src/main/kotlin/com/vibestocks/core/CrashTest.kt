package com.vibestocks.core

import java.time.LocalDate

/** Every notable fall from a high: how deep it went and how long the way back took. */
object CrashTest {
    /** Falls smaller than this are everyday swings, not crashes. */
    const val MIN_DEPTH = 0.15

    /**
     * One fall from a high. [depth] is a negative fraction (-0.31 = fell 31 %).
     * [recoveryDay] is null while the price is still below the old high.
     */
    data class Episode(val peakDay: Long, val troughDay: Long, val recoveryDay: Long?, val depth: Double) {
        val recovered: Boolean get() = recoveryDay != null

        /** Months from the high until it was reached again (or until [untilDay] if still below). */
        fun monthsBelow(untilDay: Long): Int = (((recoveryDay ?: untilDay) - peakDay) / 30.44).toInt().coerceAtLeast(1)
    }

    private fun usable(monthly: List<PricePoint>) = monthly.filter { it.close > 0 }.sortedBy { it.epochDay }

    /** All falls of at least [minDepth] on monthly closes (dividends included), oldest first. */
    fun episodes(monthly: List<PricePoint>, minDepth: Double = MIN_DEPTH): List<Episode> {
        val pts = usable(monthly)
        if (pts.size < 2) return emptyList()
        val out = mutableListOf<Episode>()
        var peak = pts.first()
        var trough: PricePoint? = null
        for (p in pts.drop(1)) {
            if (p.close >= peak.close) {
                // Back at (or above) the old high: close the fall, if there was one.
                trough?.let { t ->
                    val depth = t.close / peak.close - 1
                    if (-depth >= minDepth) out += Episode(peak.epochDay, t.epochDay, p.epochDay, depth)
                }
                peak = p
                trough = null
            } else if (trough == null || p.close < trough.close) {
                trough = p
            }
        }
        trough?.let { t ->
            val depth = t.close / peak.close - 1
            if (-depth >= minDepth) out += Episode(peak.epochDay, t.epochDay, null, depth)
        }
        return out
    }

    /** For each month: how far the price is below its highest close so far (0 = at a high). */
    fun underwater(monthly: List<PricePoint>): List<Pair<Long, Double>> {
        var high = 0.0
        return usable(monthly).map { p ->
            if (p.close > high) high = p.close
            p.epochDay to (p.close / high - 1)
        }
    }

    /**
     * The deepest fall of [monthly] between two days, as a negative fraction, or null if it has
     * no data from the start of that window (used to put a benchmark next to an asset's crash).
     */
    fun worstFallBetween(monthly: List<PricePoint>, fromDay: Long, toDay: Long): Double? {
        val pts = usable(monthly)
        // The benchmark must already exist at the start of the window (allow one month of slack).
        if (pts.isEmpty() || pts.first().epochDay > fromDay + 31) return null
        val window = pts.filter { it.epochDay >= fromDay - 31 && it.epochDay <= toDay }
        if (window.size < 2) return null
        var high = window.first().close
        var worst = 0.0
        for (p in window) {
            if (p.close > high) high = p.close
            worst = minOf(worst, p.close / high - 1)
        }
        return worst
    }

    /** A familiar name for the crisis a fall belongs to, judged by when it hit bottom. */
    fun name(e: Episode): String {
        val t = LocalDate.ofEpochDay(e.troughDay)
        val ym = t.year * 100 + t.monthValue
        return when (ym) {
            in 198710..198803 -> "Black Monday"
            in 200003..200306 -> "Dot-com bubble"
            in 200801..200912 -> "Financial crisis"
            in 201105..201207 -> "Euro crisis"
            in 201810..201901 -> "Late 2018 sell-off"
            in 202002..202006 -> "Covid crash"
            in 202201..202306 -> tx("Rate shock")
            else -> txf("Drop of {0}", t.year)
        }
    }
}
