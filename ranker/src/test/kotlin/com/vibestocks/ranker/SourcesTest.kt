package com.vibestocks.ranker

import kotlin.test.Test
import kotlin.test.assertEquals

class SourcesTest {
    @Test fun parsesUsListings() {
        val nasdaq = """
            |Symbol|Security Name|Market Category|Test Issue|Financial Status|Round Lot Size|ETF|NextShares
            |AAPL|Apple Inc. - Common Stock|Q|N|N|100|N|N
            |QQQ|Invesco QQQ Trust, Series 1|G|N|N|100|Y|N
            |ZZZT|Test Co - Common Stock|Q|Y|N|100|N|N
            |ABCDW|ABC Corp - Warrants|S|N|N|100|N|N
            |File Creation Time: 1215202612:00|||||||
        """.trimMargin()
        assertEquals(listOf("AAPL"), Sources.parseNasdaqTrader(nasdaq).map { it.symbol })
        val other = """
            |ACT Symbol|Security Name|Exchange|CQS Symbol|ETF|Round Lot Size|Test Issue|NASDAQ Symbol
            |BRK.B|Berkshire Hathaway Inc. Class B Common Stock|N|BRK.B|N|100|N|BRK=B
            |KO|Coca-Cola Company (The) Common Stock|N|KO|N|100|N|KO
            |C${'$'}N|Citigroup Inc. Preferred|N|C${'$'}N|N|100|N|C-N
        """.trimMargin()
        val a = Sources.parseNasdaqTrader(other)
        assertEquals(listOf("BRK-B", "KO"), a.map { it.symbol })
        assertEquals("Berkshire Hathaway Inc. Class B", a[0].name)
    }

    @Test fun nameKeysMatchAcrossListings() {
        assertEquals(Sources.nameKey("APPLE INC."), Sources.nameKey("Apple Inc."))
        assertEquals(Sources.nameKey("COCA-COLA CO."), Sources.nameKey("Coca-Cola Company (The)"))
    }

    @Test fun parsesXetra() {
        val x = """
            |Market:;XETR
            |Date Last Update:;15.12.2026
            |Product Status;Instrument Status;Instrument;ISIN;Product ID;Instrument ID;WKN;Mnemonic;MIC Code;CCP eligible;Trading Model Type;Product Assignment Group;Product Assignment Group Description;Instrument Type
            |Active;Active;SAP SE;DE0007164600;1;2;716460;SAP;XETR;Yes;Continuous;DAX;DAX;CS
            |Active;Active;ISHARES CORE MSCI WORLD UCITS ETF;IE00B4L5Y983;1;2;A0RPWH;EUNL;XETR;Yes;Continuous;ETF1;ETFs Equity;ETF
            |Active;Inactive;OLD AG;DE0000000001;1;2;1;OLD;XETR;Yes;Continuous;X;Other;CS
        """.trimMargin()
        val rows = Sources.parseXetra(x)
        assertEquals(2, rows.size)
        assertEquals(true, Sources.inDaxFamily(rows[0]))
        assertEquals(true, Sources.isShare(rows[0]))
        assertEquals(true, Sources.isEtf(rows[1]))
        assertEquals("https://www.xetra.com/resource/blob/1/abc/data/t7-xetr-allTradableInstruments.csv",
            Sources.xetraCsvLink("<a href=\"/resource/blob/1/abc/data/t7-xetr-allTradableInstruments.csv\">CSV</a>"))
    }

    @Test fun earningsCalendarTagsUsListingsAndTheirXetraTwins() {
        val json = """{"data":{"asOf":"Thu, Jan 28, 2027","rows":[{"symbol":"MSFT","name":"Microsoft Corporation","time":"time-after-hours"},{"symbol":"BRK.B","name":"Berkshire Hathaway Inc."}]}}"""
        val rows = Sources.parseNasdaqEarnings(json)
        kotlin.test.assertEquals(listOf("MSFT", "BRK.B"), rows.map { it.first })
        val dates = mapOf("T:MSFT" to 20_000L, "N:" + Sources.nameKey("Microsoft Corporation") to 20_000L, "T:BRK.B" to 20_001L)
        fun a(sym: String, name: String, isin: String?, region: String?) =
            com.vibestocks.core.RankedAsset(symbol = sym, name = name, isin = isin, region = region)
        kotlin.test.assertEquals(20_000L, Sources.earningsFor(a("MSFT", "Microsoft", "US5949181045", "US"), dates))
        kotlin.test.assertEquals(20_000L, Sources.earningsFor(a("MSF.DE", "Microsoft Corp", "US5949181045", "US"), dates))
        kotlin.test.assertEquals(20_001L, Sources.earningsFor(a("BRK-B", "Berkshire Hathaway (B)", null, "US"), dates))
        kotlin.test.assertEquals(null, Sources.earningsFor(a("SAP.DE", "SAP", "DE0007164600", "DE"), dates))
    }
}
