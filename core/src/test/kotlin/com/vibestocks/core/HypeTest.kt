package com.vibestocks.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HypeTest {
    private val day0 = 18_000L

    /** Monthly bars growing [g] a month, with the last [spike] months multiplied by [spikeX] in steps. */
    private fun bars(n: Int, g: Double, spike: Int = 0, spikeX: Double = 1.0, vol: Double = 1e6, spikeVol: Double = 1.0): List<PricePoint> {
        var v = 10.0
        return (0 until n).map { i ->
            v *= 1 + g + if (i >= n - spike) Math.pow(spikeX, 1.0 / spike) - 1 else 0.0
            // Small wiggle so moves aren't all equal.
            val w = if (i % 2 == 0) 1.01 else 0.99
            PricePoint(day0 + i * 30L, v * w, volume = if (i >= n - spike - 1) vol * spikeVol else vol)
        }
    }

    @Test fun steadyGrowerIsCalm() {
        val r = assertNotNull(Hype.fromPrices(bars(120, 0.01)))
        assertTrue(r.percent < 20, "calm: ${r.percent}")
        assertEquals("Calm", r.word)
        assertEquals(3, r.readings.size)
    }

    @Test fun hugeRunUpIsHyped() {
        val r = assertNotNull(Hype.fromPrices(bars(80, 0.005, spike = 6, spikeX = 3.0, spikeVol = 4.0)))
        assertTrue(r.percent >= Hype.HIGH, "hyped: ${r.percent} ${r.readings}")
        val run = r.readings.first { it.sign == Hype.Sign.RUN_UP }
        assertTrue(run.value.startsWith("+"), run.value)
        assertTrue(r.readings.any { it.sign == Hype.Sign.VOLUME && it.level > 0.5 })
    }

    @Test fun tooShortGivesNothing() {
        assertNull(Hype.fromPrices(bars(10, 0.01)))
    }

    @Test fun businessAndTargetAddSigns() {
        val r = assertNotNull(
            Hype.compute(
                bars(60, 0.0, spike = 12, spikeX = 3.0), Business(revenueGrowth = 0.45, profitMargin = -0.2),
                Analysts(targetMean = 40.0, price = 50.0), null,
            ),
        )
        val sales = r.readings.first { it.sign == Hype.Sign.PRICE_VS_SALES }
        assertTrue(sales.level > 0.8, "$sales")
        assertTrue(sales.value.endsWith(", loss"), sales.value)
        val t = r.readings.first { it.sign == Hype.Sign.TARGET }
        assertEquals("25 % above", t.value)
    }

    @Test fun buzzNeedsAFeedReachingBack() {
        val now = 2_000_000_000L
        fun h(daysAgo: Double) = Headline("x", null, "l", now - (daysAgo * 86_400).toLong())
        // 20 this week, 2 a week over the 7 weeks before.
        val feed = (0 until 20).map { h(it * 0.3) } + (0 until 14).map { h(8.0 + it * 3.5) }
        val (week, usual) = assertNotNull(Hype.buzz(feed, now))
        assertEquals(20.0, week)
        assertTrue(usual in 1.5..2.5, "$usual")
        // Always in the news: 100 items within 5 days can't be compared.
        assertNull(Hype.buzz((0 until 100).map { h(it * 0.05) }, now))
    }

    @Test fun outlookFromInsights() {
        val ins = Insights(
            earnings = Earnings(
                past = listOf(Quarter(1, 1.0, 1.1), Quarter(2, 1.0, 1.2), Quarter(3, 1.0, 0.9), Quarter(4, 1.0, 1.05)),
                years = listOf(YearForecast(10, 5.0, 0.13, 0.14)),
            ),
            analysts = Analysts(counts = listOf(RatingCount(0, 10, 30, 6, 1, 0)), targetMean = 118.0, price = 100.0),
        )
        val r = assertNotNull(Outlook.compute(ins, null))
        assertEquals(5, r.readings.size)
        assertEquals("3 of last 4", r.readings.first { it.part == Outlook.Part.BEATS }.value)
        assertEquals("18 % above price", r.readings.first { it.part == Outlook.Part.TARGET }.value)
        assertTrue(r.score >= 60, "${r.score}")
        assertNull(Outlook.compute(Insights(), null))
    }

    @Test fun lossesPullTheOutlookDown() {
        val ins = Insights(
            earnings = Earnings(years = listOf(YearForecast(10, -0.8, null, 0.6))),
            analysts = Analysts(counts = listOf(RatingCount(0, 2, 6, 3, 0, 0)), targetMean = 36.0, price = 47.8),
        )
        val r = assertNotNull(Outlook.compute(ins, null))
        assertEquals("Losses expected", r.readings.first { it.part == Outlook.Part.PROFIT }.value)
        assertTrue(r.score < 60, "${r.score}")
    }

    @Test fun headlineTagsAndMood() {
        assertEquals(NewsTags.Tag.DEAL, NewsTags.tag("Microsoft signs multi-year cloud deal with a European carmaker"))
        assertEquals(NewsTags.Tag.LEGAL, NewsTags.tag("EU opens antitrust probe into Microsoft's Teams bundling"))
        assertEquals(NewsTags.Tag.RESULTS, NewsTags.tag("Microsoft to report second-quarter results on 28 January"))
        assertEquals(NewsTags.Tag.DEAL, NewsTags.tag("SAP übernimmt Softwarefirma"))
        assertNull(NewsTags.tag("Five things to watch this week"))
        assertEquals(1, NewsTags.mood("Nvidia beats estimates and raises outlook"))
        assertEquals(-1, NewsTags.mood("Shares plunge after company misses forecast"))
        assertEquals(0, NewsTags.mood("Microsoft to report results on 28 January"))
    }

    @Test fun volumeIsParsed() {
        val body = """{"chart":{"result":[{"meta":{"symbol":"X","currency":"USD"},"timestamp":[1700000000,1700086400],
          "indicators":{"quote":[{"close":[10.0,11.0],"volume":[1200,null]}],"adjclose":[{"adjclose":[10.0,11.0]}]}}],"error":null}}"""
        val c = YahooParser.parseChart(body)
        assertEquals(1200.0, c.points[0].volume)
        assertNull(c.points[1].volume)
    }
}
