package com.vibestocks.ranker

import com.vibestocks.core.RankedAsset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class GuardTest {
    private val today = 20_000L
    private fun a(s: String, n: String, last: Long? = today - 1, updated: Long = today) =
        RankedAsset(symbol = s, name = n, spark = listOf(1.0, 2.0), lastDay = last, updated = updated)

    @Test
    fun dropsGearedProductsAndDeadListings() {
        val c = Guard.clean(
            listOf(
                a("SXR8.DE", "iShares Core S&P 500"),
                a("DBPG.DE", "Xtrackers S&P 500 2x Leveraged Daily Swap UCITS ETF"),
                // Xetra's short name hides it, Yahoo's long name doesn't.
                a("DXSN.DE", "Xtrackers ShortDAX"),
                a("SOL.DE", "Solvay", last = today - 3000),
                a("UCTT", "Ultra Clean Holdings, Inc."),
                a("OLD", "Saved before lastDay existed", last = null),
            ),
            today,
            otherNames = mapOf("XYZ" to "x"),
        )
        assertEquals(listOf("SXR8.DE", "UCTT", "OLD"), c.assets.map { it.symbol })
        assertEquals(2, c.geared)
        assertEquals(1, c.dead)
    }

    @Test
    fun judgesOtherNamesToo() {
        val c = Guard.clean(listOf(a("ABC.DE", "XTR S&P500 SW")), today, mapOf("ABC.DE" to "Xtrackers S&P 500 2x Leveraged"))
        assertEquals(0, c.assets.size)
    }

    @Test
    fun refusesAListThatShrankALot() {
        assertNull(Guard.shrinkProblem(9000, 9792))
        assertNull(Guard.shrinkProblem(100, null))
        assertNotNull(Guard.shrinkProblem(1204, 9792))
    }

    @Test
    fun pricesDayIsTheMostCommonLastDayOfTonightsRefresh() {
        val l = listOf(a("A", "A", today - 1), a("B", "B", today - 1), a("C", "C", today - 4), a("D", "D", today - 9, updated = today - 3))
        assertEquals(today - 1, Guard.pricesDay(l, today))
    }
}
