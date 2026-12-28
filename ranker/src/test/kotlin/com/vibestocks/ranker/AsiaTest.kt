package com.vibestocks.ranker

import com.vibestocks.core.RankedAsset
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals

class AsiaTest {
    private val head = listOf("Stock Code", "Name of Securities", "Category", "Sub-Category", "Board Lot", "ISIN", "Expiry Date", "Subject to Stamp Duty", "Shortsell Eligible")
    private fun row(code: String, name: String, isin: String, cat: String = "Equity", short: String = "Y") =
        listOf(code, name, cat, "Equity Securities (Main Board)", "50", isin, "", "Y", short)

    @Test
    fun picksTheLargerHongKongShares() {
        val a = Asia.parseHkex(listOf(
            listOf("List of Securities"), listOf("Updated as at 28/12/2026"), head,
            row("09880", "UBTECH ROBOTICS", "CNE100006CQ4"),
            row("00700", "TENCENT", "KYG875721634"),
            row("80700", "TENCENT-R", "KYG875721634"),
            row("02800", "TRACKER FUND", "HK2800008867", cat = "Exchange Traded Products"),
            row("08001", "TINY CO", "KYG000000001", short = ""),
        ))
        assertEquals(listOf("9880.HK", "0700.HK"), a.map { it.symbol })
        assertEquals("CNE100006CQ4", a[0].isin)
        assertEquals("Ubtech Robotics", a[0].name)
    }

    @Test
    fun readsAnXlsxWithGapsAndSharedStrings() {
        val bytes = ByteArrayOutputStream().also { o ->
            ZipOutputStream(o).use { z ->
                fun put(n: String, s: String) { z.putNextEntry(ZipEntry(n)); z.write(s.toByteArray()); z.closeEntry() }
                put("xl/sharedStrings.xml", "<sst><si><t>Stock Code</t></si><si><r><t>A &amp;</t></r><r><t> B</t></r></si></sst>")
                put("xl/worksheets/sheet1.xml", """<worksheet><sheetData><row r="1"><c r="A1" t="s"><v>0</v></c><c r="C1" t="s"><v>1</v></c></row>""" +
                    """<row r="2"><c r="A2"><v>700</v></c><c r="B2" t="inlineStr"><is><t>x</t></is></c><c r="AA2"><v>5</v></c></row></sheetData></worksheet>""")
            }
        }.toByteArray()
        val rows = Asia.readXlsx(bytes)
        assertEquals(listOf("Stock Code", "", "A & B"), rows[0])
        assertEquals(listOf("700", "x"), rows[1].take(2))
        assertEquals("5", rows[1][26])
    }

    @Test
    fun parsesTheCsi300Table() {
        val html = """<table><tr><th>Ticker</th><th>Company</th></tr>
            <tr>
            <td><a href="x">SSE</a>:&#160;<a href="y">600519</a>
            </td><td><a href="z">Kweichow Moutai</a></td><td>Consumer Staples</td></tr>
            <tr><td>SZSE: 300750</td><td>A &amp; B</td></tr><tr><td>Other</td><td>1</td></tr></table>"""
        val a = Asia.parseCsi300(html)
        assertEquals(listOf("600519.SS" to "Kweichow Moutai", "300750.SZ" to "A & B"), a.map { it.symbol to it.name })
        assertEquals(listOf("-"), a[0].brokers)
    }

    @Test
    fun keepsTheHongKongListingOfACompanyListedTwice() {
        fun a(s: String, n: String) = RankedAsset(symbol = s, name = n)
        val l = listOf(a("2318.HK", "Ping An Insurance (Group) Company of China, Ltd."), a("601318.SS", "Ping An Insurance (Group) Company of China, Ltd."), a("600519.SS", "Kweichow Moutai Co., Ltd."))
        assertEquals(listOf("2318.HK", "600519.SS"), Asia.dropTwins(l).map { it.symbol })
    }
}
