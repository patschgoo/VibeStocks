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
      "adjclose":[{"adjclose":[80.0,82.5,null,84.0]}]}}],"error":null}}
    """.trimIndent()

    @Test
    fun parsesAdjustedClosesAndSkipsNulls() {
        val c = YahooParser.parseChart(sample)
        assertEquals("EUNL.DE", c.symbol)
        assertEquals("EUR", c.currency)
        assertEquals("iShares Core MSCI World UCITS ETF USD (Acc)", c.name)
        assertEquals(listOf(80.0, 82.5, 84.0), c.points.map { it.close })
        assertEquals(19723L, c.points.first().epochDay) // 2024-01-01
    }

    @Test
    fun surfacesYahooErrors() {
        val err = """{"chart":{"result":null,"error":{"code":"Not Found","description":"No data found, symbol may be delisted"}}}"""
        val e = assertFailsWith<YahooParser.YahooException> { YahooParser.parseChart(err) }
        assertEquals("No data found, symbol may be delisted", e.message)
    }
}
