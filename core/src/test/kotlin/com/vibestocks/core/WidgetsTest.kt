package com.vibestocks.core

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WidgetsTest {
    private val today = LocalDate.of(2026, 12, 15)

    private fun monthEnd(y: Int, m: Int) = LocalDate.of(y, m, 1).plusMonths(1).minusDays(1).toEpochDay()

    @Test
    fun thisYearComparesWithLastDecember() {
        val pts = listOf(
            PricePoint(monthEnd(2025, 11), 90.0),
            PricePoint(monthEnd(2025, 12), 100.0),
            PricePoint(monthEnd(2026, 6), 105.0),
            PricePoint(monthEnd(2026, 12), 120.0),
        )
        assertEquals(0.2, Widgets.thisYear(pts, today)!!, 1e-9)
    }

    @Test
    fun thisYearNeedsLastDecember() {
        val pts = listOf(PricePoint(monthEnd(2025, 10), 100.0), PricePoint(monthEnd(2026, 12), 120.0))
        assertNull(Widgets.thisYear(pts, today))
        // Nothing after December yet (early January).
        assertNull(Widgets.thisYear(listOf(PricePoint(monthEnd(2025, 12), 100.0)), LocalDate.of(2026, 1, 2)))
    }

    @Test
    fun thisYearFromSparkMonths() {
        // 60 month ends from Jan 2022: index 47 = Dec 2025, index 59 = Dec 2026.
        val spark = (0 until 60).map { i -> if (i == 47) 100.0 else if (i == 59) 111.2 else 95.0 }
        val months = Quarters.monthsFromSpark(LocalDate.of(2022, 1, 1).toEpochDay(), spark)
        assertEquals(0.112, Widgets.thisYear(months, today)!!, 1e-9)
    }

    @Test
    fun pickOfDayStaysForTheDayAndMovesOn() {
        val pool = (1..100).toList()
        val day = today.toEpochDay()
        assertEquals(Widgets.pickOfDay(pool, day), Widgets.pickOfDay(pool, day))
        assertNotEquals(Widgets.pickOfDay(pool, day), Widgets.pickOfDay(pool, day + 1))
        // 100 days in a row show 100 different assets.
        assertEquals(100, (0 until 100).map { Widgets.pickOfDay(pool, day + it) }.toSet().size)
        assertNull(Widgets.pickOfDay(emptyList<Int>(), day))
    }

    @Test
    fun snapshotRoundTripsAndFinds() {
        val a = WidgetItem("V", "Visa", score = 84, thisYear = 0.198, spark = listOf(1.0, 2.0), earnings = 20844)
        val s = WidgetSnapshot(built = 1L, watch = listOf(a), pick = WidgetItem("SXRV.DE", "iShares Nasdaq 100", AssetType.ETF))
        val back = Widgets.decode(Widgets.encode(s))
        assertEquals(s, back)
        assertEquals("Visa", back.find("V")?.name)
        assertEquals("iShares Nasdaq 100", back.find("SXRV.DE")?.name)
        assertTrue(back.find("MSFT") == null)
    }
}
