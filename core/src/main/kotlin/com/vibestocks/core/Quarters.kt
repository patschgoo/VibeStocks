package com.vibestocks.core

import java.time.LocalDate

/**
 * Calendar-quarter results (Jan–Mar, Apr–Jun, Jul–Sep, Oct–Dec) from month-end closes, dividends included
 * like the rest of the app. Only finished quarters count; the one running now is left out.
 */
object Quarters {
    /** How many recent quarters "Never lost a quarter" looks at (3 years). */
    const val WINDOW = 12

    /** One finished quarter: its year, number (1..4) and change from the previous quarter's last close. */
    data class Quarter(val year: Int, val q: Int, val change: Double)

    data class Stats(
        /** Losing quarters among the last [WINDOW], or null without that much clean history. */
        val lostRecent: Int?,
        /** Finished quarters in a row, newest first, that ended higher. */
        val upStreak: Int,
    )

    /**
     * Finished quarters, oldest first. A quarter is left out when its own month-end or the previous one is
     * missing. Within a month the latest point counts, so raw monthly bars work too.
     */
    fun quarters(months: List<PricePoint>, today: LocalDate = LocalDate.now()): List<Quarter> {
        val byMonth = months.filter { it.close > 0 && it.close.isFinite() }.sortedBy { it.epochDay }.associateBy { LocalDate.ofEpochDay(it.epochDay).let { d -> d.year * 12 + d.monthValue - 1 } }
        // The month that ends the newest finished quarter.
        val nowIdx = today.year * 12 + today.monthValue - 1
        val lastEnd = nowIdx - (nowIdx % 3) - 1
        val first = byMonth.keys.minOrNull() ?: return emptyList()
        val out = ArrayList<Quarter>()
        var end = lastEnd
        while (end - 3 >= first) {
            val a = byMonth[end - 3]
            val b = byMonth[end]
            if (a != null && b != null && a.close > 0) out += Quarter(end / 12, (end % 12) / 3 + 1, b.close / a.close - 1)
            end -= 3
        }
        return out.reversed()
    }

    /**
     * True when two months in a row inside the last [n] quarters closed at exactly the same price: the
     * listing wasn't traded or its prices weren't updated, so a "flat" quarter means missing data, not a win.
     */
    fun stale(months: List<PricePoint>, n: Int, today: LocalDate = LocalDate.now()): Boolean {
        val nowIdx = today.year * 12 + today.monthValue - 1
        val lastEnd = nowIdx - (nowIdx % 3) - 1
        val from = lastEnd - 3 * n
        val inWindow = months.filter { LocalDate.ofEpochDay(it.epochDay).let { d -> d.year * 12 + d.monthValue - 1 } in from..lastEnd }
        return inWindow.zipWithNext().any { (a, b) -> a.close == b.close }
    }

    fun stats(months: List<PricePoint>, today: LocalDate = LocalDate.now()): Stats {
        val qs = quarters(months, today)
        val recent = qs.takeLast(WINDOW)
        val lost = if (recent.size == WINDOW && !stale(months, WINDOW, today)) recent.count { it.change < 0 } else null
        var streak = 0
        for (q in qs.asReversed()) if (q.change > 0) streak++ else break
        // A streak through unchanged (stale) prices isn't real: count it only up to the first flat quarter,
        // which the loop already does since a flat quarter has no gain.
        return Stats(lost, streak)
    }

    /** Month ends rebuilt from a ranked list's mini chart, which holds one close per calendar month from [startDay]. */
    fun monthsFromSpark(startDay: Long, closes: List<Double>): List<PricePoint> {
        val start = LocalDate.ofEpochDay(startDay).withDayOfMonth(1)
        return closes.mapIndexed { i, c -> PricePoint(start.plusMonths(i.toLong()).plusMonths(1).minusDays(1).toEpochDay(), c) }
    }
}
