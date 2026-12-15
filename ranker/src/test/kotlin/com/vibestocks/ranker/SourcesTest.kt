package com.vibestocks.ranker

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SourcesTest {
    private val csv = """
        |iShares Core S&P 500 ETF
        |Fund Holdings as of,"Dec 12, 2026"
        |Inception Date,"May 15, 2000"
        |Shares Outstanding,"1,000,000.00"
        |Stock,"-"
        |Bond,"-"
        |Cash,"-"
        |Other,"-"
        |${' '}
        |Ticker,Name,Sector,Asset Class,Market Value,Weight (%),Notional Value,Quantity,Price,Location,Exchange,Currency,FX Rate,Market Currency,Accrual Date
        |"AAPL","APPLE INC","Information Technology","Equity","1,000","7.01","1,000","5","231.40","United States","NASDAQ","USD","1.00","USD","-"
        |"BRKB","BERKSHIRE HATHAWAY INC CLASS B","Financials","Equity","1,000","1.7","1,000","5","470.00","United States","New York Stock Exchange Inc.","USD","1.00","USD","-"
        |"NOVO B","NOVO NORDISK CLASS B","Health Care","Equity","1,000","0.4","1,000","5","400.00","Denmark","Omx Nordic Exchange Copenhagen A/S","DKK","1.00","DKK","-"
        |"700","TENCENT HOLDINGS LTD","Communication","Equity","1,000","0.4","1,000","5","400.00","China","Hong Kong Exchanges And Clearing Ltd","HKD","1.00","HKD","-"
        |"XTSLA","BLK CSH FND TREASURY SL AGENCY","Cash and/or Derivatives","Money Market","1,000","0.1","1,000","5","1.00","United States","-","USD","1.00","USD","-"
        |"ZZZ","SOMETHING","Industrials","Equity","1,000","0.1","1,000","5","1.00","Narnia","Narnia Exchange","USD","1.00","USD","-"
        |
        |"The content contained herein is owned or licensed by BlackRock"
    """.trimMargin()

    @Test fun parsesIShares() {
        val unmapped = mutableMapOf<String, Int>()
        val a = Sources.parseIShares(csv, unmapped)
        assertEquals(listOf("AAPL", "BRK-B", "NOVO-B.CO", "0700.HK"), a.map { it.symbol })
        assertEquals("Apple Inc", a[0].name)
        assertEquals("US", a[0].region)
        assertEquals(listOf("-"), a[3].brokers)
        assertEquals(emptyList(), a[2].brokers)
        assertEquals(mapOf("Narnia Exchange" to 1), unmapped)
    }

    @Test fun mapsExchanges() {
        assertEquals("BP.L", Sources.yahooSymbol("BP.", "London Stock Exchange", "United Kingdom"))
        assertEquals("SAP.DE", Sources.yahooSymbol("SAP", "Xetra", "Germany"))
        assertEquals("7203.T", Sources.yahooSymbol("7203", "Tokyo Stock Exchange", "Japan"))
        assertEquals("005930.KS", Sources.yahooSymbol("5930", "Korea Exchange", "Korea (South)"))
        assertNull(Sources.yahooSymbol("X", "Moon Exchange", "Moon"))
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
}
