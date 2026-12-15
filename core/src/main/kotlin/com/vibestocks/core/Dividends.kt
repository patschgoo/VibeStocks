package com.vibestocks.core

import java.time.LocalDate
import kotlin.math.pow

/** Dividend figures for one asset. Percentages are fractions (0.029 = 2.9 %). */
data class DividendStats(
    /** Cash paid over the last 12 months as a share of the latest traded price, or null without a price. */
    val yield: Double?,
    /** Cash per share paid over the last 12 months. */
    val last12m: Double,
    /** Number of payments in the last 12 months. */
    val paymentsPerYear: Int,
    /** Cash per share in each of the last (up to) 10 full calendar years, oldest first. */
    val yearly: List<Pair<Int, Double>>,
    /** Yearly growth of the payout across [yearly], or null with under 5 years of payouts. */
    val growth: Double?,
    /** Full calendar years in a row, up to last year, in which the payout went up. */
    val raisedYears: Int,
    /** Growth per year of the traded price alone over the whole history, or null if unknown. */
    val priceGrowth: Double?,
) {
    /** Paid something in the last 12 months. */
    val pays: Boolean get() = last12m > 0
}

object Dividends {
    /** Null when the history was saved by an older version without dividends. */
    fun compute(h: PriceHistory): DividendStats? {
        val divs = regular(h.dividends ?: return null)
        val pts = (h.monthly + h.daily).sortedBy { it.epochDay }
        val lastPt = pts.lastOrNull()
        val lastDay = maxOf(lastPt?.epochDay ?: 0L, divs.lastOrNull()?.epochDay ?: 0L)
        val recent = divs.filter { it.epochDay > lastDay - 365 }
        val last12m = recent.sumOf { it.amount }
        val price = lastPt?.price
        // A yield above 25 % is a data error in practice (e.g. a payout in the wrong unit): shown as unknown.
        val yld = (if (price != null && price > 0) last12m / price else null)?.takeIf { it <= DataCheck.MAX_YIELD }

        val lastFullYear = LocalDate.ofEpochDay(lastDay).year - 1
        val byYear = divs.groupBy { LocalDate.ofEpochDay(it.epochDay).year }
        val firstYear = byYear.keys.minOrNull()
        val yearly = if (firstYear == null) emptyList() else
            (maxOf(firstYear, lastFullYear - 9)..lastFullYear).map { y -> y to (byYear[y]?.sumOf { it.amount } ?: 0.0) }

        // Yahoo misses some payments in the first years of a listing; start where the count is complete.
        val counts = yearly.map { (y, _) -> byYear[y]?.size ?: 0 }
        val usualCount = counts.sorted().getOrNull(counts.size / 2) ?: 0
        val from = counts.indexOfFirst { it >= usualCount }.coerceAtLeast(0)
        val growth = yearly.drop(from).takeIf { it.size >= 5 && it.first().second > 0 && it.last().second > 0 }
            ?.let { (it.last().second / it.first().second).pow(1.0 / (it.size - 1)) - 1 }

        var raised = 0
        var y = lastFullYear
        while (raisedIn(byYear[y], byYear[y - 1])) { raised++; y-- }

        val withPrice = h.monthly.filter { it.price != null }
        val priceGrowth = if (withPrice.size >= 2) {
            val a = withPrice.first()
            val b = withPrice.last()
            val years = (b.epochDay - a.epochDay) / 365.25
            if (years >= 1 && a.price!! > 0) (b.price!! / a.price).pow(1 / years) - 1 else null
        } else null

        return DividendStats(yld, last12m, recent.size, yearly, growth, raised, priceGrowth)
    }

    /**
     * Leaves out one-off special dividends (e.g. Costco's), which would inflate the yield and the growth:
     * a payment over 3x the typical payment of the 3 years before it.
     */
    fun regular(divs: List<Dividend>): List<Dividend> = divs.filter { d ->
        val before = divs.filter { it.epochDay < d.epochDay && it.epochDay >= d.epochDay - 3 * 365 }
        before.size < 2 || d.amount <= 3 * median(before)
    }

    /**
     * Whether the payout went up from [prev] to [cur]. Compares the typical (median) payment, so a payment
     * that slips into the next calendar year doesn't count as a cut. If the number of payments changed,
     * a higher yearly total also counts (e.g. a switch from yearly to quarterly payments).
     */
    private fun raisedIn(cur: List<Dividend>?, prev: List<Dividend>?): Boolean {
        if (cur.isNullOrEmpty() || prev.isNullOrEmpty()) return false
        if (median(cur) > median(prev) * (1 + EPS)) return true
        return cur.size != prev.size && cur.sumOf { it.amount } > prev.sumOf { it.amount } * (1 + EPS)
    }

    private fun median(l: List<Dividend>): Double {
        val s = l.map { it.amount }.sorted()
        return if (s.size % 2 == 1) s[s.size / 2] else (s[s.size / 2 - 1] + s[s.size / 2]) / 2
    }

    private const val EPS = 1e-4
}
