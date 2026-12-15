package com.vibestocks.core

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class QuartersTest {
    private val today = LocalDate.of(2026, 12, 15)

    /** Month ends Jan 2022 .. Dec 2026 (the last one partial), each [step] times the one before. */
    private fun months(step: (Int) -> Double): List<PricePoint> {
        var p = 100.0
        return (0 until 60).map { i ->
            if (i > 0) p *= step(i)
            PricePoint(LocalDate.of(2022, 1, 1).plusMonths(i.toLong() + 1).minusDays(1).toEpochDay(), p)
        }
    }

    @Test
    fun steadyRiserNeverLosesAndStreaksAllQuarters() {
        val s = Quarters.stats(months { 1.01 }, today)
        assertEquals(0, s.lostRecent)
        // Q2 2022 (needs the Mar 2022 close) through Q3 2026.
        assertEquals(18, s.upStreak)
    }

    @Test
    fun runningQuarterIsLeftOut() {
        // A crash in Oct–Dec 2026 is the quarter still running: it doesn't count yet.
        val s = Quarters.stats(months { i -> if (i >= 57) 0.8 else 1.01 }, today)
        assertEquals(0, s.lostRecent)
    }

    @Test
    fun oneLosingQuarterEndsTheStreak() {
        // Month index 48 = Jan 2026: Q1 2026 lost.
        val s = Quarters.stats(months { i -> if (i == 48) 0.9 else 1.01 }, today)
        assertEquals(1, s.lostRecent)
        assertEquals(2, s.upStreak)
    }

    @Test
    fun flatPricesAreMissingDataNotWins() {
        val s = Quarters.stats(months { i -> if (i in 30..40) 1.0 else 1.01 }, today)
        assertNull(s.lostRecent)
    }

    @Test
    fun sparkMonthsLandOnMonthEnds() {
        val m = Quarters.monthsFromSpark(LocalDate.of(2022, 1, 31).toEpochDay(), listOf(1.0, 2.0, 3.0))
        assertEquals(LocalDate.of(2022, 3, 31), LocalDate.ofEpochDay(m[2].epochDay))
    }

    @Test
    fun rawMonthlyBarsUseTheLatestPointOfEachMonth() {
        val m = months { 1.01 }
        // An extra mid-month bar before each month end must not replace it.
        val raw = m.flatMap { listOf(PricePoint(it.epochDay - 10, it.close * 0.5), it) }.shuffled(java.util.Random(1))
        assertEquals(Quarters.quarters(m, today), Quarters.quarters(raw, today))
    }
}
