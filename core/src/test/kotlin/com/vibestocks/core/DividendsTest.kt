package com.vibestocks.core

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DividendsTest {
    private fun day(y: Int, m: Int, d: Int = 15) = LocalDate.of(y, m, d).toEpochDay()

    /** Quarterly payer raising its payment by 0.01 each year from 2010 to 2026, price flat at 100 then 110. */
    private fun ko(): PriceHistory {
        val divs = (2010..2026).flatMap { y -> listOf(3, 6, 9, 12).map { m -> Dividend(day(y, m, 1), 0.30 + (y - 2010) * 0.01) } }
        val monthly = (0 until 17 * 12).map { i ->
            val d = LocalDate.of(2010, 1, 1).plusMonths(i.toLong())
            PricePoint(d.toEpochDay(), 100.0 + i, if (i == 17 * 12 - 1) 110.0 else 100.0)
        }
        return PriceHistory("KO", "USD", "Coca-Cola", monthly, emptyList(), divs)
    }

    @Test
    fun yieldIsLastTwelveMonthsOverPrice() {
        val s = assertNotNull(Dividends.compute(ko()))
        // Last bar is Dec 2026; payments of Jan..Dec 2026 window: Mar/Jun/Sep/Dec 2026 at 0.46 = 1.84
        assertEquals(1.84, s.last12m, 1e-9)
        assertEquals(4, s.paymentsPerYear)
        assertEquals(1.84 / 110.0, s.yield!!, 1e-9)
        assertTrue(s.pays)
    }

    @Test
    fun countsYearsRaisedAndGrowth() {
        val s = Dividends.compute(ko())!!
        // 2011..2025 each raised over the year before.
        assertEquals(15, s.raisedYears)
        assertEquals(10, s.yearly.size)
        assertEquals(2016, s.yearly.first().first)
        assertEquals(2025, s.yearly.last().first)
        val expected = (4 * 0.45 / (4 * 0.36)).let { Math.pow(it, 1.0 / 9) - 1 }
        assertEquals(expected, s.growth!!, 1e-9)
    }

    @Test
    fun paymentSlippingIntoNextYearIsNotACut() {
        val h = ko()
        // Move the Dec 2020 payment to Jan 2021: 2020 has 3 payments, 2021 has 5, medians still rise.
        val divs = h.dividends!!.map { if (it.epochDay == day(2020, 12, 1)) it.copy(epochDay = day(2021, 1, 5)) else it }
        assertEquals(15, Dividends.compute(h.copy(dividends = divs))!!.raisedYears)
    }

    @Test
    fun specialDividendIsLeftOut() {
        val h = ko()
        val divs = (h.dividends!! + Dividend(day(2026, 1, 20), 15.0)).sortedBy { it.epochDay }
        val s = Dividends.compute(h.copy(dividends = divs))!!
        assertEquals(1.84, s.last12m, 1e-9)
        assertEquals(15, s.raisedYears)
    }

    @Test
    fun growthSkipsIncompleteFirstYears() {
        val h = ko()
        // Yahoo lists only one payment for 2016 and 2017: growth starts in 2018.
        val divs = h.dividends!!.filter { val y = LocalDate.ofEpochDay(it.epochDay).year; (y != 2016 && y != 2017) || LocalDate.ofEpochDay(it.epochDay).monthValue == 12 }
        val s = Dividends.compute(h.copy(dividends = divs))!!
        val expected = Math.pow(0.45 / 0.38, 1.0 / 7) - 1
        assertEquals(expected, s.growth!!, 1e-9)
    }

    @Test
    fun accumulatingFundPaysNothing() {
        val s = Dividends.compute(ko().copy(dividends = emptyList()))!!
        assertEquals(0.0, s.last12m)
        assertEquals(0.0, s.yield!!)
        assertTrue(!s.pays)
        assertNull(s.growth)
        assertEquals(0, s.raisedYears)
        assertTrue(s.yearly.isEmpty())
    }

    @Test
    fun oldSavedHistoryHasNoStats() {
        assertNull(Dividends.compute(ko().copy(dividends = null)))
    }

    @Test
    fun priceGrowthUsesTradedPrice() {
        val s = Dividends.compute(ko())!!
        val years = (ko().monthly.last().epochDay - ko().monthly.first().epochDay) / 365.25
        assertEquals(Math.pow(1.1, 1 / years) - 1, s.priceGrowth!!, 1e-9)
    }

    @Test
    fun parsesDividendEvents() {
        val body = """
        {"chart":{"result":[{"meta":{"currency":"USD","symbol":"KO","exchangeTimezoneName":"America/New_York"},
          "timestamp":[1704085200,1706763600],
          "events":{"dividends":{"1710423000":{"amount":0.485,"date":1710423000},"1718285400":{"amount":0.485,"date":1718285400}}},
          "indicators":{"quote":[{"close":[60.0,61.0]}],"adjclose":[{"adjclose":[59.0,60.0]}]}}],"error":null}}
        """.trimIndent()
        val c = YahooParser.parseChart(body)
        assertEquals(listOf(0.485, 0.485), c.dividends.map { it.amount })
        assertEquals(LocalDate.of(2024, 3, 14).toEpochDay(), c.dividends.first().epochDay)
    }

    @Test
    fun londonDividendGivenInPoundsIsNotShrunk() {
        // Price 4,000 pence = 40 GBP; dividend 1.50 GBP (wrongly in pounds) would read 0.015 GBP after scaling.
        val body = """
        {"chart":{"result":[{"meta":{"currency":"GBp","symbol":"ULVR.L","exchangeTimezoneName":"Europe/London"},
          "timestamp":[1704067200,1706745600],
          "events":{"dividends":{"1706745600":{"amount":1.5,"date":1706745600}}},
          "indicators":{"quote":[{"close":[4000.0,4000.0]}],"adjclose":[{"adjclose":[4000.0,4000.0]}]}}],"error":null}}
        """.trimIndent()
        assertEquals(1.5, YahooParser.parseChart(body).dividends.single().amount, 1e-9)
        // In pence (150) it is scaled to 1.50 GBP as usual.
        assertEquals(1.5, YahooParser.parseChart(body.replace("\"amount\":1.5", "\"amount\":150.0")).dividends.single().amount, 1e-9)
    }
}
