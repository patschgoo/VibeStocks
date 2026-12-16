package com.vibestocks.core

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BetsTest {
    private fun series(closes: List<Double>, volumes: List<Double> = closes.map { 1e6 }) =
        Daily(LongArray(closes.size) { 20000L + it }, closes.toDoubleArray(), volumes.toDoubleArray())

    @Test fun volumeSpikeNeedsThreeLoudDays() {
        val c = List(80) { 20.0 }
        val v = List(77) { 1e6 } + listOf(4e6, 4e6, 4e6)
        assertNotNull(Signals.volumeSpike(series(c, v), 79))
        assertNull(Signals.volumeSpike(series(c, List(80) { 1e6 }), 79))
    }

    @Test fun breakoutIsANewYearHighOnVolume() {
        val c = List(260) { 50.0 + (it % 5) } + listOf(60.0)
        val v = List(260) { 1e6 } + listOf(3e6)
        assertNotNull(Signals.breakout(series(c, v), 260))
        assertNull(Signals.breakout(series(c.dropLast(1) + 52.0, v), 260))
    }

    @Test fun runUpAndDeepDip() {
        val up = List(64) { 10.0 * (1 + it / 63.0 * 1.5) }
        assertNotNull(Signals.runUp(series(up), 63))
        val down = List(64) { 100.0 - it * 0.8 }
        assertNotNull(Signals.deepDip(series(down, List(64) { 3e6 }), 63))
        assertNull(Signals.deepDip(series(down, List(64) { 1e3 }), 63))
    }

    @Test fun baseRatesCountWinsAndLosses() {
        // Rule fires on day 0 of each series; one rises 20 %, one falls 20 %, one stays flat.
        val a = series(List(30) { if (it < 21) 10.0 else 12.0 })
        val b = series(List(30) { if (it < 21) 10.0 else 8.0 })
        val c = series(List(30) { 10.0 })
        val n = BaseRates.count(listOf(a, b, c), 21) { _, i -> i == 0 }
        assertEquals(BaseRates.Count(1, 1, 3), n)
        val fall = BaseRates.count(listOf(a, b, c), 21, betOnFall = true) { _, i -> i == 0 }
        assertEquals(1, fall.win); assertEquals(1, fall.lose)
        assertNull(BaseRates.odds(n, "up", "down", { "x" }))
        val o = BaseRates.odds(BaseRates.Count(30, 15, 100), "up", "down", { "of $it" })!!
        assertEquals(30, o.win); assertEquals(15, o.lose); assertEquals("of 100", o.basis)
    }

    @Test fun payoffsHaveTheRightShape() {
        val stake = Payoff.table(BetKind.RESULTS, 0.5, null)
        assertEquals(listOf(80.0, 100.0, 120.0), stake.rows[0].values)
        val warrant = stake.rows[1].values
        assertTrue(warrant[0] < 40 && warrant[1] < 100 && warrant[2] > 150, "warrant $warrant")
        val short = Payoff.table(BetKind.SHORT, 0.8, null)
        assertEquals(-100.0, short.rows[0].values.last())
        assertTrue(short.rows[1].values.all { it >= 0 })
        val lev = Payoff.table(BetKind.LEVERAGE, 0.6, null)
        assertEquals(-20.0, lev.rows[0].values.first())
        assertEquals(0.0, lev.rows[1].values.first())
        val sell = Payoff.table(BetKind.SELL_OPTIONS, 0.6, 0.1)
        assertEquals(200.0, sell.rows[0].values[2])
        assertTrue(sell.rows[1].values.min() > sell.rows[0].values.min())
    }

    @Test fun costsAndTaxEatIntoGains() {
        assertTrue(Payoff.afterCosts(190.0) in 150.0..170.0)
        assertEquals(97.0, Payoff.afterCosts(100.0))
        assertTrue(Payoff.afterCosts(0.0) < 0)
    }

    @Test fun parsesYahooSummary() {
        val body = """{"quoteSummary":{"result":[{"defaultKeyStatistics":{"shortPercentOfFloat":{"raw":0.19,"fmt":"19%"},"shortRatio":{"raw":6.1},
            "sharesShort":{"raw":8.0E7},"sharesShortPriorMonth":{"raw":7.0E7},"dateShortInterest":{"raw":1795132800}},
            "insiderTransactions":{"transactions":[
              {"filerName":"DOE JANE","filerRelation":"Director","transactionText":"Purchase at price 30.10 per share.","startDate":{"raw":1797292800},"value":{"raw":500000}},
              {"filerName":"ROE RICHARD","filerRelation":"Chief Executive Officer","transactionText":"Purchase at price 31.00 per share.","startDate":{"raw":1797379200},"value":{"raw":1600000}},
              {"filerName":"ROE RICHARD","transactionText":"Stock Award(Grant) at price 0.00 per share.","startDate":{"raw":1797379200}}]},
            "upgradeDowngradeHistory":{"history":[{"epochGradeDate":1797379200,"firm":"Mizuho","toGrade":"Outperform","fromGrade":"Neutral","action":"up"},
              {"epochGradeDate":1797292800,"firm":"UBS","toGrade":"Buy","fromGrade":"Neutral","action":"up"}]}}],"error":null}}"""
        val s = BetsData.parseSummary(body)
        assertEquals(0.19, s.short?.percentOfFloat)
        assertEquals(2, s.buys.size)
        assertEquals(listOf(s.buys.maxOf { it.day }), BetsData.buyClusters(s.buys))
        assertEquals(1, BetsData.upgradeClusters(s.ratings).size)
    }

    @Test fun parsesOptionsAndImpliedMove() {
        val body = """{"optionChain":{"result":[{"underlyingSymbol":"MU","expirationDates":[1797984000,1798588800],"quote":{"regularMarketPrice":100.0},
            "options":[{"expirationDate":1797984000,"calls":[{"strike":100.0,"bid":5.8,"ask":6.2,"volume":12000,"openInterest":4000,"impliedVolatility":0.8}],
            "puts":[{"strike":100.0,"bid":4.8,"ask":5.2,"volume":100,"openInterest":900}]}]}],"error":null}}"""
        val c = BetsData.parseOptions(body)!!
        assertEquals(2, c.expiries.size)
        assertEquals(0.11, BetsData.impliedMove(c, 100.0)!!, 1e-9)
        assertEquals(12000.0 to 4000.0, BetsData.callActivity(c))
        assertEquals(0.8, BetsData.atmVol(c, 100.0))
    }

    @Test fun parsesNasdaqAndApeWisdom() {
        val n = """{"data":{"earningsSurpriseTable":{"rows":[{"fiscalQtrEnding":"Aug 2026","dateReported":"9/23/2026","eps":3.1,"consensusForecast":"2.9","percentageSurprise":"6.9"},
            {"fiscalQtrEnding":"May 2026","dateReported":"6/24/2026","percentageSurprise":"-1.5"}]}}}"""
        val p = BetsData.parseSurprises(n)
        assertEquals(LocalDate.of(2026, 6, 24).toEpochDay(), p.first().day)
        assertEquals(6.9, p.last().surprisePct)
        val a = BetsData.parseApeWisdom("""{"results":[{"rank":3,"ticker":"gme","mentions":"420","mentions_24h_ago":"90","rank_24h_ago":"40"}]}""")
        assertEquals(BetsData.Buzz("GME", 420, 90, 3, 40), a.single())
    }

    @Test fun findsDatesAndNamesInHeadlines() {
        val today = LocalDate.of(2026, 12, 16).toEpochDay()
        assertEquals(LocalDate.of(2027, 1, 28).toEpochDay(), BetsData.dateIn("Kodiak gets PDUFA date of Jan. 28, 2027 for tarcocimab", today))
        assertEquals(LocalDate.of(2026, 12, 22).toEpochDay(), BetsData.dateIn("Acme set to join S&P 500, effective December 22", today))
        assertEquals(LocalDate.of(2027, 1, 5).toEpochDay(), BetsData.dateIn("decision due January 5", today))
        val h = Headline("Kodiak Sciences gets FDA date", null, "x", null)
        assertEquals("KOD", BetsData.match(listOf(h), mapOf("kodiak sciences" to "KOD", "kodak" to "KODK")).single().first)
    }

    @Test fun roundTrip() {
        val f = BetsFile(built = 1, day = 20803, bets = listOf(Bet("MU", "Micron", "RESULTS", 743.26, whyBold = "Beat.", why = "x",
            odds = Odds(34, 21, 100, "up", "down", "of 100"), pastMoves = listOf(0.1))))
        val back = Bets.decode(Bets.encode(f))
        assertEquals(f, back)
        assertEquals(BetKind.RESULTS, back.bets[0].betKind)
        assertEquals(BetSide.STAKE, back.bets[0].side)
    }
}
