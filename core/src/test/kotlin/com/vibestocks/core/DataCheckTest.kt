package com.vibestocks.core

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class DataCheckTest {
    private fun months(vararg closes: Double) = closes.mapIndexed { i, c ->
        PricePoint(LocalDate.of(2003, 1, 31).plusMonths(i.toLong()).toEpochDay(), c)
    }

    private fun steady(n: Int, from: Double = 100.0) = DoubleArray(n) { from * Math.pow(1.008, it.toDouble()) }

    @Test
    fun normalHistoryPasses() {
        assertNull(DataCheck.check(AssetType.ETF, months(*steady(120)), null, null))
        assertNull(DataCheck.check(AssetType.STOCK, months(*steady(120)), null, null))
    }

    @Test
    fun fundJumpingTenfoldIsFlagged() {
        // DHY-like: a fund whose total-return price jumps 10x in one month and stays there.
        val c = steady(24, 3.0) + steady(24, 30.0)
        val issue = assertNotNull(DataCheck.check(AssetType.ETF, months(*c), null, null))
        assertEquals(DataCheck.JUMP, issue.code)
        assertEquals(LocalDate.of(2005, 1, 31).toEpochDay(), issue.month)
        assertEquals(issue, DataCheck.Issue.decode(issue.encode()))
    }

    @Test
    fun fundCrashOfNinetyNinePercentIsFlagged() {
        val c = steady(30) + doubleArrayOf(1.0) + steady(30)
        assertEquals(DataCheck.JUMP, DataCheck.check(AssetType.ETF, months(*c), null, null)?.code)
    }

    @Test
    fun stockQuadruplingInAMonthIsFlaggedButPennyStocksAreNot() {
        val big = steady(12, 50.0) + steady(12, 250.0)
        assertEquals(DataCheck.JUMP, DataCheck.check(AssetType.STOCK, months(*big), null, null)?.code)
        val penny = steady(12, 0.2) + steady(12, 1.0)
        assertNull(DataCheck.check(AssetType.STOCK, months(*penny), null, null))
    }

    @Test
    fun realCrashThatStaysDownIsNotFlagged() {
        // Wirecard-like: −95 % in one month and no recovery is sad, but real.
        val c = steady(24, 100.0) + steady(12, 4.0)
        assertNull(DataCheck.check(AssetType.STOCK, months(*c), null, null))
    }

    @Test
    fun spikeThatIsUndoneIsFlagged() {
        val c = doubleArrayOf(0.5, 0.5, 0.5, 2.6, 0.5, 0.5)
        assertEquals(DataCheck.SPIKE, DataCheck.check(AssetType.STOCK, months(*c), null, null)?.code)
    }

    @Test
    fun dividendGrowthThatCantBeRealIsFlagged() {
        val m = Metrics(
            years = 28.0, cagr = 1.98, totalReturn = 1e9, yearReturns = emptyList(), positiveYears = 0.9, fullYears = 27,
            positiveMonths = 0.8, positiveDays = null, positive5y = 1.0, worst5yCagr = 0.5, maxDrawdown = -0.1,
            longestRecoveryMonths = 3, stillRecovering = false, currentDrawdown = 0.0, trendR2 = 0.99, volatility = 0.1,
        )
        val d = DividendStats(yield = 0.068, last12m = 0.2, paymentsPerYear = 12, yearly = emptyList(), growth = null, raisedYears = 0, priceGrowth = -0.062)
        assertEquals(DataCheck.DIVIDENDS, DataCheck.check(AssetType.STOCK, months(*steady(24)), m, d)?.code)
        // An honest high payer: 3 % price growth + 7 % yield ≈ 10 % with dividends.
        assertNull(DataCheck.check(AssetType.STOCK, months(*steady(24)), m.copy(cagr = 0.10), d.copy(priceGrowth = 0.03)))
        // Crypto is never judged on dividends.
        assertNull(DataCheck.check(AssetType.CRYPTO, months(*steady(24)), m, d))
    }

    @Test
    fun yieldsAboveTwentyFivePercentAreUnknown() {
        val r = RankedDividends(y = 505.05, l = 5.0, n = 4)
        assertNull(r.toStats().yield)
        assertEquals(0.05, RankedDividends(y = 0.05, l = 1.0, n = 4).toStats().yield)
    }

    @Test
    fun oldRowsAreCheckedFromTheirOwnNumbers() {
        val dhy = RankedAsset(
            symbol = "DHY", name = "UBS Asset Management High Yield Credit Fund", spark = List(60) { 10.0 + it * 0.1 },
            metrics = RankedMetrics(y = 28.5, g = 1.9865, tr = 3e13, py = 1.0, fy = 27, pm = 0.94, dd = -0.21, rec = 11, r2 = 0.99, vol = 0.29),
            dividends = RankedDividends(y = 0.1177, l = 1.91, n = 12, pg = -0.0619),
        )
        assertEquals(DataCheck.DIVIDENDS, dhy.checked().issue?.code)
        val fine = dhy.copy(metrics = dhy.metrics!!.copy(g = 0.05))
        assertNull(fine.checked().suspect)
    }
}
