package com.vibestocks.core

import java.time.LocalDate
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MetricsTest {
    private val today = LocalDate.of(2026, 12, 14)

    /** Month-start points from [start], with closes produced by [price] for month index i. */
    private fun monthly(start: LocalDate, months: Int, price: (Int) -> Double) =
        (0 until months).map { PricePoint(start.plusMonths(it.toLong()).toEpochDay(), price(it)) }

    private fun history(monthly: List<PricePoint>) = PriceHistory("T", "USD", "Test", monthly, emptyList())

    @Test
    fun steadyGrowthGetsPerfectConsistency() {
        // 10 % per year, compounded monthly, 20 years.
        val g = 1.10.pow(1.0 / 12)
        val m = MetricsCalculator.compute(history(monthly(LocalDate.of(2006, 1, 1), 240) { 100 * g.pow(it) }), today)!!
        assertEquals(0.10, m.cagr, 0.003)
        assertEquals(1.0, m.positiveYears)
        assertEquals(1.0, m.positiveMonths)
        assertEquals(1.0, m.positive5y)
        assertEquals(0.0, m.maxDrawdown)
        assertEquals(1.0, m.trendR2, 1e-5)
        assertEquals(0, m.longestRecoveryMonths)
        val s = Scoring.score(m)
        // Everything is maxed except growth (10 % of the 15 % cap).
        assertEquals(30 * (m.cagr / 0.15) + 70, s.total, 0.5)
    }

    @Test
    fun crashAndRecoveryIsMeasured() {
        // Flat 100 for 12 months, drop to 50 for 6 months, back to 100 after that.
        val pts = monthly(LocalDate.of(2010, 1, 1), 48) { i ->
            when {
                i < 12 -> 100.0
                i < 18 -> 50.0
                else -> 100.0 + (i - 18)
            }
        }
        val m = MetricsCalculator.compute(history(pts), today)!!
        assertEquals(-0.5, m.maxDrawdown, 1e-9)
        // Peak at month 11, recovered (>= peak) at month 18.
        assertEquals(7, m.longestRecoveryMonths)
        assertEquals(false, m.stillRecovering)
        assertEquals(0.0, m.currentDrawdown)
    }

    @Test
    fun yearReturnsUseDecemberCloses() {
        val pts = monthly(LocalDate.of(2020, 1, 1), 36) { i -> if (i < 12) 100.0 else if (i < 24) 110.0 else 99.0 }
        val yrs = MetricsCalculator.yearReturns(pts, today)
        assertEquals(listOf(2021, 2022), yrs.map { it.year })
        assertEquals(0.10, yrs[0].returnPct, 1e-9)
        assertEquals(-0.1, yrs[1].returnPct, 1e-9)
        assertTrue(yrs.none { it.partial })
    }

    @Test
    fun currentYearIsPartial() {
        val pts = monthly(LocalDate.of(2024, 1, 1), 36) { 100.0 + it }
        val yrs = MetricsCalculator.yearReturns(pts, today)
        assertTrue(yrs.last { it.year == 2026 }.partial)
    }

    @Test
    fun decliningAssetHasZeroSteadiness() {
        val pts = monthly(LocalDate.of(2000, 1, 1), 120) { 100.0 * 0.99.pow(it) }
        val m = MetricsCalculator.compute(history(pts), today)!!
        assertEquals(0.0, m.trendR2)
        assertEquals(0.0, m.positiveYears)
        assertTrue(m.stillRecovering)
        assertTrue(Scoring.score(m).total < 15)
    }

    @Test
    fun shortHistoryIsRejectedOrHasNoRollingStats() {
        assertNull(MetricsCalculator.compute(history(monthly(LocalDate.of(2025, 1, 1), 12) { 100.0 }), today))
        val m = MetricsCalculator.compute(history(monthly(LocalDate.of(2023, 1, 1), 36) { 100.0 + it }), today)
        assertNotNull(m)
        assertNull(m.positive5y)
    }

    @Test
    fun quarterlyBarsStillCountFullYears() {
        // Quarterly points (Jan, Apr, Jul, Oct) growing 2 % per quarter for 20 years.
        val pts = (0 until 80).map { PricePoint(LocalDate.of(2000, 1, 1).plusMonths(3L * it).toEpochDay(), 100 * 1.02.pow(it)) }
        val m = MetricsCalculator.compute(history(pts), today)!!
        assertEquals(18, m.fullYears) // 2001–2018; 2019 ends in October
        assertEquals(1.0, m.positiveYears)
        assertEquals(0.0, m.volatility, 1e-6)
    }

    @Test
    fun extraRowsInAMonthAreCollapsed() {
        val pts = monthly(LocalDate.of(2010, 1, 1), 36) { 100.0 + it } +
            PricePoint(LocalDate.of(2010, 6, 15).toEpochDay(), 50.0)
        val m = MetricsCalculator.toMonthEnds(pts)
        assertEquals(36, m.size)
        assertEquals(50.0, m.first { LocalDate.ofEpochDay(it.epochDay) == LocalDate.of(2010, 6, 15) }.close)
    }

    @Test
    fun monthlyTableHasOneCellPerMonth() {
        val pts = monthly(LocalDate.of(2020, 1, 1), 14) { 100.0 + it }
        val t = MetricsCalculator.monthlyTable(pts)
        assertEquals(listOf(2020, 2021), t.keys.toList())
        assertNull(t.getValue(2020)[0]) // no December 2019 to compare with
        assertEquals(1.0 / 100, t.getValue(2020)[1]!!, 1e-9)
        assertEquals(1.0 / 112, t.getValue(2021)[1]!!, 1e-9)
        assertNull(t.getValue(2021)[2])
    }

    @Test
    fun brokerRulesUseSegments() {
        val tr = Broker("TR", "Trade Republic", covers = listOf(Segment.STOCK_US, Segment.STOCK_EU, Segment.ETF_UCITS))
        val spy = Asset("SPY", "SPDR", "US78462F1030", AssetType.ETF)
        val eunl = Asset("EUNL.DE", "World", "IE00B4L5Y983", AssetType.ETF)
        val custom = Asset("XYZ", "X", type = AssetType.STOCK, brokers = listOf("OTHER"))
        assertEquals(false, BrokerRules.offers(tr, spy))
        assertEquals(true, BrokerRules.offers(tr, eunl))
        assertEquals(false, BrokerRules.offers(tr, custom))
    }
}
