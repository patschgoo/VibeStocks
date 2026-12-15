package com.vibestocks.core

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class RankedTest {
    @Test fun roundTripKeepsTheRankingNumbers() {
        val start = LocalDate.of(2010, 1, 31)
        val monthly = (0 until 150).map { i ->
            val d = start.plusMonths(i.toLong()).withDayOfMonth(1).plusMonths(1).minusDays(1)
            PricePoint(d.toEpochDay(), 100.0 * Math.pow(1.008, i.toDouble()) * (1 + 0.02 * Math.sin(i / 3.0)), 90.0 + i)
        }
        val h = PriceHistory("TEST", "USD", "Test", monthly, emptyList(), emptyList())
        val asset = Asset("TEST", "Test Corp")
        val r = assertNotNull(Ranked.summarize(asset, h, today = 20000))
        val back = Ranked.decode(Ranked.encode(RankedFile(built = 1, fx = mapOf("USD" to 0.95), assets = listOf(r)))).assets.single()
        val m0 = MetricsCalculator.compute(h)!!
        val m1 = back.metrics!!.toMetrics()
        assertEquals(Scoring.score(m0).total, Scoring.score(m1).total, 0.05)
        assertEquals(60, back.spark.size)
        assertEquals(239.0, back.price)
    }

    @Test fun sigKeepsFiveDigits() {
        assertEquals(123.46, Ranked.sig(123.456789))
        assertEquals(0.0012346, Ranked.sig(0.00123456))
    }
}
