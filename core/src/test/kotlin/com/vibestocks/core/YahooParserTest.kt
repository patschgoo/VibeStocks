package com.vibestocks.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class YahooParserTest {
    // Shape of a real https://query1.finance.yahoo.com/v8/finance/chart/... response (trimmed).
    private val sample = """
    {"chart":{"result":[{"meta":{"currency":"EUR","symbol":"EUNL.DE","exchangeName":"GER",
      "instrumentType":"ETF","longName":"iShares Core MSCI World UCITS ETF USD (Acc)"},
      "timestamp":[1704067200,1706745600,1709251200,1711929600],
      "indicators":{"quote":[{"close":[80.0,82.5,null,84.0]}],
      "adjclose":[{"adjclose":[78.0,80.5,null,83.0]}]}}],"error":null}}
    """.trimIndent()

    @Test
    fun parsesAdjustedClosesAndSkipsNulls() {
        val c = YahooParser.parseChart(sample)
        assertEquals("EUNL.DE", c.symbol)
        assertEquals("EUR", c.currency)
        assertEquals("iShares Core MSCI World UCITS ETF USD (Acc)", c.name)
        assertEquals(listOf(78.0, 80.5, 83.0), c.points.map { it.close })
        assertEquals(listOf(80.0, 82.5, 84.0), c.points.map { it.price })
        assertEquals(19723L, c.points.first().epochDay) // 2024-01-01
    }

    @Test
    fun surfacesYahooErrors() {
        val err = """{"chart":{"result":null,"error":{"code":"Not Found","description":"No data found, symbol may be delisted"}}}"""
        val e = assertFailsWith<YahooParser.YahooException> { YahooParser.parseChart(err) }
        assertEquals("No data found, symbol may be delisted", e.message)
    }

    @Test
    fun parsesSearchKeepingStocksAndEtfs() {
        val body = """{"quotes":[
          {"symbol":"AAPL","shortname":"Apple Inc.","longname":"Apple Inc.","quoteType":"EQUITY","exchDisp":"NASDAQ"},
          {"symbol":"APC.DE","shortname":"APPLE INC","quoteType":"EQUITY","exchange":"GER"},
          {"symbol":"AAPL250117C00150000","quoteType":"OPTION"},
          {"symbol":"EUNL.DE","longname":"iShares Core MSCI World","quoteType":"ETF","exchDisp":"XETRA"}]}"""
        val hits = YahooParser.parseSearch(body)
        assertEquals(listOf("AAPL", "APC.DE", "EUNL.DE"), hits.map { it.symbol })
        assertEquals(AssetType.ETF, hits[2].type)
        assertEquals("GER", hits[1].exchange)
    }

    @Test
    fun readsBarsInTheExchangesTimeZone() {
        // Xetra monthly bars are stamped at local midnight: 2024-01-01 00:00 CET is 2023-12-31 23:00 UTC,
        // and 2024-07-01 00:00 CEST is 2024-06-30 22:00 UTC.
        val body = """{"chart":{"result":[{"meta":{"currency":"EUR","symbol":"SAP.DE",
          "exchangeTimezoneName":"Europe/Berlin","gmtoffset":3600},
          "timestamp":[1704063600,1719784800],
          "indicators":{"quote":[{"close":[140.0,190.0]}]}}],"error":null}}"""
        val days = YahooParser.parseChart(body).points.map { java.time.LocalDate.ofEpochDay(it.epochDay).toString() }
        assertEquals(listOf("2024-01-01", "2024-07-01"), days)
    }

    @Test
    fun tokyoBarsKeepTheirDate() {
        // 2024-03-01 00:00 JST is 2024-02-29 15:00 UTC.
        val body = """{"chart":{"result":[{"meta":{"currency":"JPY","symbol":"7203.T","gmtoffset":32400},
          "timestamp":[1709218800],"indicators":{"quote":[{"close":[3500.0]}]}}],"error":null}}"""
        assertEquals("2024-03-01", java.time.LocalDate.ofEpochDay(YahooParser.parseChart(body).points[0].epochDay).toString())
    }

    @Test
    fun londonPenceBecomePounds() {
        val body = """{"chart":{"result":[{"meta":{"currency":"GBp","symbol":"AZN.L","exchangeTimezoneName":"Europe/London"},
          "timestamp":[1704067200],"indicators":{"quote":[{"close":[10620.0]}],"adjclose":[{"adjclose":[10400.0]}]}}],"error":null}}"""
        val c = YahooParser.parseChart(body)
        assertEquals("GBP", c.currency)
        assertEquals(104.0, c.points[0].close, 1e-9)
        assertEquals(106.2, c.points[0].price!!, 1e-9)
    }

    @Test
    fun aFinishedMonthCountsFromItsLastTradeNotTheFirst() {
        fun day(s: String) = java.time.LocalDate.parse(s).toEpochDay()
        // The December bar is stamped 1 Dec; the last trade was 31 Dec 2026, 16:00 in New York.
        val body = """{"chart":{"result":[{"meta":{"currency":"USD","symbol":"X","exchangeTimezoneName":"America/New_York","regularMarketTime":1798750800},
            "timestamp":[1793505600,1796101200],"indicators":{"quote":[{"close":[10.0,11.0]}]}}],"error":null}}"""
        val c = YahooParser.parseChart(body)
        assertEquals(day("2026-12-01"), c.points.last().epochDay)
        assertEquals(day("2026-12-31"), c.lastTradeDay)
        assertEquals(day("2026-12-31"), Ranked.priceDay(c.points.last().epochDay, c.lastTradeDay))
        // A trade in a later month than the last bar belongs to a price we don't have.
        assertEquals(day("2026-12-01"), Ranked.priceDay(day("2026-12-01"), day("2027-01-04")))
        assertEquals(day("2026-12-01"), Ranked.priceDay(day("2026-12-01"), null))
    }
}
