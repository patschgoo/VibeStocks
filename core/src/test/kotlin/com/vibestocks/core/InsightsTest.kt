package com.vibestocks.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class InsightsTest {
    private val stock = """
    {"quoteSummary":{"result":[{
      "price":{"currency":"USD","regularMarketPrice":{"raw":498.2,"fmt":"498.20"}},
      "calendarEvents":{"earnings":{"earningsDate":[{"raw":1801425600,"fmt":"2027-01-28"}],"isEarningsDateEstimate":false}},
      "earningsHistory":{"history":[
        {"epsActual":{"raw":3.81},"epsEstimate":{"raw":3.66},"quarter":{"raw":1767139200,"fmt":"2025-12-31"},"period":"-4q"},
        {"epsActual":{"raw":4.08},"epsEstimate":{"raw":3.85},"quarter":{"raw":1774915200,"fmt":"2026-03-31"},"period":"-3q"},
        {"epsActual":{"raw":4.22},"epsEstimate":{"raw":4.10},"quarter":{"raw":1782777600,"fmt":"2026-06-30"},"period":"-2q"},
        {"epsActual":{"raw":4.16},"epsEstimate":{"raw":4.20},"quarter":{"raw":1790726400,"fmt":"2026-09-30"},"period":"-1q"}]},
      "earningsTrend":{"trend":[
        {"period":"0q","endDate":"2026-12-31","earningsEstimate":{"avg":{"raw":4.35}},"revenueEstimate":{"avg":{"raw":80300000000}}},
        {"period":"+1q","endDate":"2027-03-31","earningsEstimate":{"avg":{"raw":4.48}},"revenueEstimate":{"avg":{"raw":82000000000}}},
        {"period":"0y","endDate":"2027-06-30","growth":{"raw":0.13},"earningsEstimate":{"avg":{"raw":16.9},"growth":{"raw":0.13}}},
        {"period":"+1y","endDate":"2028-06-30","earningsEstimate":{"avg":{"raw":19.3},"growth":{"raw":0.14}}}]},
      "recommendationTrend":{"trend":[
        {"period":"0m","strongBuy":12,"buy":34,"hold":7,"sell":1,"strongSell":0},
        {"period":"-1m","strongBuy":12,"buy":33,"hold":8,"sell":1,"strongSell":0},
        {"period":"-3m","strongBuy":11,"buy":33,"hold":9,"sell":1,"strongSell":0}]},
      "financialData":{"currentPrice":{"raw":498.2},"targetHighPrice":{"raw":700},"targetLowPrice":{"raw":480},"targetMeanPrice":{"raw":612},"numberOfAnalystOpinions":{"raw":54},"financialCurrency":"USD"},
      "upgradeDowngradeHistory":{"history":[
        {"epochGradeDate":1764806400,"firm":"Morgan Stanley","toGrade":"Overweight","fromGrade":"Overweight","action":"main","currentPriceTarget":650,"priorPriceTarget":600},
        {"epochGradeDate":1761782400,"firm":"DZ Bank","toGrade":"Hold","fromGrade":"Buy","action":"down"}]}
    }],"error":null}}
    """.trimIndent()

    @Test fun readsEarningsPastAndComing() {
        val e = assertNotNull(InsightsParser.parse(stock).earnings)
        assertEquals(1801425600, e.next)
        assertEquals(4, e.past.size)
        assertEquals(0.041, e.past.first().surprise!!, 0.001)
        assertTrue(e.past.last().surprise!! < 0)
        assertEquals(listOf(4.35, 4.48), e.coming.map { it.expected })
        assertEquals(80.3e9, e.coming.first().revenueExpected!!, 1.0)
        assertEquals(2, e.years.size)
        assertEquals(0.14, e.years.last().growth!!, 1e-9)
    }

    @Test fun readsAnalysts() {
        val a = assertNotNull(InsightsParser.parse(stock).analysts)
        assertEquals("Mostly Buy", a.mood)
        assertEquals(46, a.now!!.buys)
        assertEquals(2, a.buyChange)
        assertEquals(612.0, a.targetMean)
        assertEquals(54, a.opinions)
        assertEquals("Morgan Stanley", a.changes.first().firm)
        assertEquals("down", a.changes[1].action)
    }

    @Test fun etfHasHoldingsButNoEarnings() {
        val etf = """{"quoteSummary":{"result":[{"price":{"currency":"EUR"},
          "topHoldings":{"holdings":[{"symbol":"AAPL","holdingName":"Apple Inc","holdingPercent":{"raw":0.047}},{"symbol":"NVDA","holdingName":"NVIDIA Corp","holdingPercent":{"raw":0.053}}],
          "sectorWeightings":[{"technology":{"raw":0.28}},{"financial_services":{"raw":0.16}},{"realestate":{"raw":0}}]},
          "earningsTrend":{"trend":[]},"recommendationTrend":{"trend":[]}}],"error":null}}"""
        val i = InsightsParser.parse(etf)
        assertNull(i.earnings)
        assertNull(i.analysts)
        val h = assertNotNull(i.holdings)
        assertEquals("NVIDIA Corp", h.top.first().name)
        assertEquals(listOf("Technology", "Finance"), h.sectors.map { it.first })
    }

    @Test fun readsYahooNewsAndGoogleRss() {
        val y = """{"news":[{"title":"Old","publisher":"Reuters","link":"https://a","providerPublishTime":100},{"title":"New","publisher":"Barron's","link":"https://b","providerPublishTime":200}]}"""
        assertEquals(listOf("New", "Old"), InsightsParser.parseNews(y).map { it.title })
        val rss = """<rss><channel><item><title>Microsoft-Aktie: Zahlen am 28. Januar - finanzen.net</title><link>https://news.google.com/x</link><pubDate>Tue, 15 Dec 2026 10:00:00 GMT</pubDate><source url="https://www.finanzen.net">finanzen.net</source></item></channel></rss>"""
        val h = InsightsParser.parseRss(rss).single()
        assertEquals("Microsoft-Aktie: Zahlen am 28. Januar", h.title)
        assertEquals("finanzen.net", h.source)
        assertNotNull(h.epochSec)
    }

    @Test fun trendFromDailyPrices() {
        val days = (0 until 400).map { PricePoint(20_000L + it, 100.0 + it * 0.1) }
        val lt = assertNotNull(Trend.longTerm(days))
        assertTrue(lt.vsAverage > 0)
        assertEquals("Uptrend", lt.label)
        val st = assertNotNull(Trend.shortTerm(days))
        assertEquals(100.0, st.rsi, 1e-9)
        assertTrue(st.pressure > 0.9)
        assertNull(Trend.longTerm(days.take(100)))
    }
}
