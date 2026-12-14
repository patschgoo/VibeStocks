package com.vibestocks.core

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CrashTestTest {
    private fun series(start: LocalDate, vararg closes: Double) =
        closes.mapIndexed { i, c -> PricePoint(start.plusMonths(i.toLong()).toEpochDay(), c) }

    @Test
    fun findsARecoveredFallAndIgnoresSmallDips() {
        // 100 -> 95 (small dip, ignored) -> 110 -> 55 (-50 %) -> 80 -> 120 (recovered).
        val pts = series(LocalDate.of(2019, 6, 1), 100.0, 95.0, 110.0, 80.0, 55.0, 80.0, 120.0)
        val e = CrashTest.episodes(pts).single()
        assertEquals(-0.5, e.depth, 1e-9)
        assertEquals(pts[2].epochDay, e.peakDay)
        assertEquals(pts[4].epochDay, e.troughDay)
        assertEquals(pts[6].epochDay, e.recoveryDay)
        assertEquals(4, e.monthsBelow(pts.last().epochDay))
    }

    @Test
    fun anOpenFallHasNoRecoveryDay() {
        val pts = series(LocalDate.of(2022, 1, 1), 100.0, 70.0, 80.0)
        val e = CrashTest.episodes(pts).single()
        assertEquals(-0.3, e.depth, 1e-9)
        assertNull(e.recoveryDay)
        assertTrue(!e.recovered)
    }

    @Test
    fun underwaterIsZeroAtHighs() {
        val u = CrashTest.underwater(series(LocalDate.of(2020, 1, 1), 100.0, 50.0, 100.0, 120.0))
        assertEquals(listOf(0.0, -0.5, 0.0, 0.0), u.map { it.second })
    }

    @Test
    fun benchmarkFallIsMeasuredInsideTheWindowOnly() {
        val pts = series(LocalDate.of(2020, 1, 1), 100.0, 60.0, 100.0, 90.0, 100.0)
        val worst = assertNotNull(CrashTest.worstFallBetween(pts, pts[2].epochDay, pts[4].epochDay))
        assertEquals(-0.1, worst, 1e-9)
        // No data at the start of the window: no comparison.
        assertNull(CrashTest.worstFallBetween(pts, pts[0].epochDay - 400, pts[4].epochDay))
    }

    @Test
    fun namesKnownCrises() {
        val covid = CrashTest.Episode(LocalDate.of(2020, 1, 1).toEpochDay(), LocalDate.of(2020, 3, 1).toEpochDay(), null, -0.2)
        assertEquals("Covid crash", CrashTest.name(covid))
        val other = CrashTest.Episode(LocalDate.of(2015, 5, 1).toEpochDay(), LocalDate.of(2016, 2, 1).toEpochDay(), null, -0.2)
        assertEquals("Drop of 2016", CrashTest.name(other))
    }
}
