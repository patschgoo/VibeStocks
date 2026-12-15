package com.vibestocks.core

import java.time.LocalDate
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sqrt

object MetricsCalculator {

    /** Minimum history needed before metrics are computed at all. */
    const val MIN_MONTHS = 24

    fun compute(history: PriceHistory, today: LocalDate = LocalDate.now()): Metrics? {
        val monthly = toMonthEnds(history.monthly)
        if (monthly.size < MIN_MONTHS) return null

        val first = monthly.first()
        val last = monthly.last()
        val years = (last.epochDay - first.epochDay) / 365.25
        val totalReturn = last.close / first.close - 1
        val cagr = if (years > 0) (last.close / first.close).pow(1 / years) - 1 else 0.0

        val monthReturns = monthly.zipWithNext { a, b -> b.close / a.close - 1 }
        val positiveMonths = monthReturns.count { it > 0 }.toDouble() / monthReturns.size

        val yearReturns = yearReturns(monthly, today)
        val full = yearReturns.filter { !it.partial }
        val positiveYears = if (full.isEmpty()) 0.0 else full.count { it.returnPct > 0 }.toDouble() / full.size

        val daily = history.daily.filter { it.close > 0 && it.close.isFinite() }.sortedBy { it.epochDay }
        val positiveDays = if (daily.size >= 20) {
            val r = daily.zipWithNext { a, b -> b.close / a.close - 1 }.filter { it != 0.0 }
            if (r.isEmpty()) null else r.count { it > 0 }.toDouble() / r.size
        } else null

        val (pos5, worst5) = rolling(monthly, 60)
        val dd = drawdowns(monthly)
        val quarters = Quarters.stats(monthly, today)

        val meanM = monthReturns.average()
        val sdM = sqrt(monthReturns.sumOf { (it - meanM) * (it - meanM) } / (monthReturns.size - 1).coerceAtLeast(1))

        // Yahoo sometimes returns coarser than monthly bars for long histories; annualize by actual spacing.
        val spacingDays = monthly.zipWithNext { a, b -> (b.epochDay - a.epochDay).toDouble() }.sorted()
            .let { it[it.size / 2] }.coerceAtLeast(1.0)
        return Metrics(
            years = years,
            cagr = cagr,
            totalReturn = totalReturn,
            yearReturns = yearReturns,
            positiveYears = positiveYears,
            fullYears = full.size,
            positiveMonths = positiveMonths,
            positiveDays = positiveDays,
            positive5y = pos5,
            worst5yCagr = worst5,
            maxDrawdown = dd.maxDrawdown,
            longestRecoveryMonths = dd.longestMonths,
            stillRecovering = dd.longestIsOpen,
            currentDrawdown = dd.current,
            trendR2 = logTrendR2(monthly),
            volatility = sdM * sqrt(365.25 / spacingDays),
            lostQuarters = quarters.lostRecent,
            upQuarterStreak = quarters.upStreak,
        )
    }

    /**
     * One point per calendar month (the last one). Yahoo's monthly series can contain extra rows
     * (e.g. the current day, or dividend dates), which would otherwise distort monthly stats.
     */
    internal fun toMonthEnds(points: List<PricePoint>): List<PricePoint> =
        points.filter { it.close > 0 && it.close.isFinite() }
            .groupBy { LocalDate.ofEpochDay(it.epochDay).let { d -> d.year * 12 + d.monthValue } }
            .toSortedMap()
            .map { (_, pts) -> pts.maxBy { it.epochDay } }

    /**
     * Month-by-month returns (dividends included): year -> 12 slots (Jan..Dec), null where unknown.
     * The newest month may be incomplete.
     */
    fun monthlyTable(points: List<PricePoint>): java.util.SortedMap<Int, List<Double?>> {
        val ends = toMonthEnds(points)
        val out = java.util.TreeMap<Int, MutableList<Double?>>()
        ends.zipWithNext { a, b ->
            val da = LocalDate.ofEpochDay(a.epochDay)
            val db = LocalDate.ofEpochDay(b.epochDay)
            // Only consecutive months make a monthly return.
            if (da.plusMonths(1).let { it.year == db.year && it.monthValue == db.monthValue }) {
                out.getOrPut(db.year) { MutableList(12) { null } }[db.monthValue - 1] = b.close / a.close - 1
            }
        }
        @Suppress("UNCHECKED_CAST")
        return out as java.util.SortedMap<Int, List<Double?>>
    }

    /** Calendar-year returns: last close of a year vs. last close of the year before. */
    internal fun yearReturns(monthly: List<PricePoint>, today: LocalDate): List<YearReturn> {
        val lastCloseByYear = monthly.groupBy { LocalDate.ofEpochDay(it.epochDay).year }
            .mapValues { (_, pts) -> pts.maxBy { it.epochDay } }
            .toSortedMap()
        val years = lastCloseByYear.keys.toList()
        val out = mutableListOf<YearReturn>()
        for (i in 1 until years.size) {
            val y = years[i]
            val prev = lastCloseByYear.getValue(years[i - 1])
            if (years[i - 1] != y - 1) continue
            // A year is complete once it is over and the data continues past it (or reaches December).
            val lastPt = lastCloseByYear.getValue(y)
            val partial = y >= today.year ||
                (i == years.lastIndex && LocalDate.ofEpochDay(lastPt.epochDay).monthValue != 12)
            out += YearReturn(y, lastPt.close / prev.close - 1, partial)
        }
        return out
    }

    /** Share of positive windows and worst annualized return over windows of [months]. */
    internal fun rolling(monthly: List<PricePoint>, months: Int): Pair<Double?, Double?> {
        if (monthly.size <= months) return null to null
        var pos = 0
        var n = 0
        var worst = Double.MAX_VALUE
        for (i in months until monthly.size) {
            val r = monthly[i].close / monthly[i - months].close
            if (r > 1) pos++
            n++
            val ann = r.pow(12.0 / months) - 1
            if (ann < worst) worst = ann
        }
        return pos.toDouble() / n to worst
    }

    internal data class Drawdowns(val maxDrawdown: Double, val longestMonths: Int, val longestIsOpen: Boolean, val current: Double)

    internal fun drawdowns(monthly: List<PricePoint>): Drawdowns {
        var peak = monthly.first().close
        var peakIdx = 0
        var maxDd = 0.0
        var longest = 0
        var longestOpen = false
        for ((i, p) in monthly.withIndex()) {
            if (p.close >= peak) {
                // Months from the old peak until it is reached again; 1 means no dip in between.
                val len = if (i - peakIdx > 1) i - peakIdx else 0
                if (len > longest) { longest = len; longestOpen = false }
                peak = p.close
                peakIdx = i
            } else {
                val dd = p.close / peak - 1
                if (dd < maxDd) maxDd = dd
            }
        }
        val openLen = monthly.lastIndex - peakIdx
        if (openLen > longest) { longest = openLen; longestOpen = true }
        return Drawdowns(maxDd, longest, longestOpen, monthly.last().close / peak - 1)
    }

    /** R² of linear regression of ln(price) on time. */
    internal fun logTrendR2(monthly: List<PricePoint>): Double {
        val n = monthly.size
        if (n < 3) return 0.0
        val xs = monthly.map { it.epochDay.toDouble() }
        val ys = monthly.map { ln(it.close) }
        val mx = xs.average()
        val my = ys.average()
        var sxy = 0.0; var sxx = 0.0; var syy = 0.0
        for (i in 0 until n) {
            val dx = xs[i] - mx; val dy = ys[i] - my
            sxy += dx * dy; sxx += dx * dx; syy += dy * dy
        }
        if (sxx == 0.0 || syy == 0.0) return 0.0
        val slope = sxy / sxx
        // A falling trend should not count as "steady growth".
        if (slope <= 0) return 0.0
        return (sxy * sxy) / (sxx * syy)
    }

}
