package com.vibestocks.ranker

import com.vibestocks.core.Asset
import com.vibestocks.core.AssetType
import com.vibestocks.core.RankedAsset
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream
import javax.xml.stream.XMLInputFactory
import javax.xml.stream.XMLStreamConstants

/** Hong Kong and mainland China shares. Pure functions, so they can be tested offline. */
object Asia {
    /** HKEX's daily list of every listed security, with ISINs. */
    const val HKEX_LIST = "https://www.hkex.com.hk/eng/services/trading/securities/securitieslists/ListOfSecurities.xlsx"

    /** The CSI 300: the largest companies on the Shanghai and Shenzhen exchanges. */
    const val CSI300_PAGE = "https://en.wikipedia.org/wiki/CSI_300_Index"

    /**
     * The larger ordinary shares in HKEX's list (already read with [readXlsx]): those the exchange allows to
     * be sold short, which it grants only above a minimum size and turnover (about 1,000 of 2,700).
     * Yuan counters of the same share (80700 next to 700) are left out.
     */
    fun parseHkex(rows: List<List<String>>): List<Asset> {
        val h = rows.indexOfFirst { r -> r.any { it.trim().equals("Stock Code", true) } }
        if (h < 0) return emptyList()
        val head = rows[h].map { it.trim().lowercase().replace(Regex("\\s+"), " ") }
        fun col(start: String) = head.indexOfFirst { it.startsWith(start) }
        val iCode = col("stock code"); val iName = col("name of securities"); val iCat = col("category")
        val iIsin = col("isin"); val iShort = col("shortsell")
        if (listOf(iCode, iName, iCat, iIsin, iShort).any { it < 0 }) return emptyList()
        return rows.drop(h + 1).mapNotNull { r ->
            fun cell(i: Int) = r.getOrNull(i)?.trim().orEmpty()
            val code = cell(iCode).substringBefore('.').toIntOrNull() ?: return@mapNotNull null
            if (code !in 1..9999 || !cell(iCat).equals("Equity", true) || !cell(iShort).startsWith("Y", true)) return@mapNotNull null
            Asset(
                symbol = "%04d.HK".format(code), name = Sources.prettyName(cell(iName)),
                isin = cell(iIsin).takeIf { it.length == 12 }, type = AssetType.STOCK, region = "HK",
            )
        }
    }

    private val ROW = Regex("""<tr\b.*?</tr>""", RegexOption.DOT_MATCHES_ALL)
    private val CELL = Regex("""<td\b[^>]*>(.*?)</td>""", RegexOption.DOT_MATCHES_ALL)
    private val TICKER = Regex("""^(SSE|SZSE)\s*:\s*([036]\d{5})$""")

    /** The companies in Wikipedia's CSI 300 table. German brokers don't sell mainland shares, hence brokers "-". */
    fun parseCsi300(html: String): List<Asset> = ROW.findAll(html).mapNotNull { row ->
        val cells = CELL.findAll(row.value).map { text(it.groupValues[1]) }.toList()
        val m = cells.firstOrNull()?.let(TICKER::matchEntire) ?: return@mapNotNull null
        val name = cells.getOrNull(1)?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        val end = if (m.groupValues[1] == "SSE") "SS" else "SZ"
        Asset(symbol = m.groupValues[2] + "." + end, name = name, type = AssetType.STOCK, region = "CN", brokers = listOf("-"))
    }.distinctBy { it.symbol }.toList()

    private fun text(html: String) = html.replace(Regex("<[^>]*>"), "").replace("&amp;", "&").replace(Regex("&#160;|&nbsp;"), " ")
        .replace("&#39;", "'").replace(Regex("\\s+"), " ").trim()

    fun isMainland(symbol: String) = symbol.endsWith(".SS") || symbol.endsWith(".SZ")

    /** Drops the mainland listing of a company whose Hong Kong share is in the list too: that one can be bought here. */
    fun dropTwins(assets: List<RankedAsset>): List<RankedAsset> {
        val hk = assets.filter { it.symbol.endsWith(".HK") }.map { Sources.nameKey(it.name) }.filter { it.isNotEmpty() }.toSet()
        return assets.filterNot { isMainland(it.symbol) && Sources.nameKey(it.name) in hk }
    }

    // ---------- a small .xlsx reader: the first sheet's cells as text ----------

    fun readXlsx(bytes: ByteArray): List<List<String>> {
        val parts = HashMap<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val e = zip.nextEntry ?: break
                if (e.name == "xl/sharedStrings.xml" || e.name.startsWith("xl/worksheets/sheet")) parts[e.name] = zip.readBytes()
            }
        }
        val shared = parts["xl/sharedStrings.xml"]?.let(::sharedStrings).orEmpty()
        val sheet = parts["xl/worksheets/sheet1.xml"] ?: parts.entries.filter { it.key != "xl/sharedStrings.xml" }.minByOrNull { it.key }?.value
        return sheet?.let { cells(it, shared) }.orEmpty()
    }

    private fun reader(xml: ByteArray) = XMLInputFactory.newInstance().apply {
        setProperty(XMLInputFactory.SUPPORT_DTD, false)
        setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false)
        setProperty(XMLInputFactory.IS_COALESCING, true)
    }.createXMLStreamReader(ByteArrayInputStream(xml))

    private fun sharedStrings(xml: ByteArray): List<String> {
        val out = ArrayList<String>()
        val r = reader(xml)
        val sb = StringBuilder()
        var inText = false
        while (r.hasNext()) when (r.next()) {
            XMLStreamConstants.START_ELEMENT -> when (r.localName) { "si" -> sb.clear(); "t" -> inText = true }
            XMLStreamConstants.CHARACTERS -> if (inText) sb.append(r.text)
            XMLStreamConstants.END_ELEMENT -> when (r.localName) { "t" -> inText = false; "si" -> out += sb.toString() }
        }
        return out
    }

    private fun cells(xml: ByteArray, shared: List<String>): List<List<String>> {
        val out = ArrayList<List<String>>()
        val r = reader(xml)
        var row = ArrayList<String>()
        val sb = StringBuilder()
        var type: String? = null
        var col = 0
        var inValue = false
        while (r.hasNext()) when (r.next()) {
            XMLStreamConstants.START_ELEMENT -> when (r.localName) {
                "row" -> row = ArrayList()
                "c" -> {
                    type = r.getAttributeValue(null, "t")
                    // Empty cells are skipped in the file, so the position comes from the reference ("F12").
                    col = r.getAttributeValue(null, "r")?.takeWhile { it.isLetter() }?.fold(0) { n, ch -> n * 26 + (ch - 'A' + 1) }?.minus(1) ?: row.size
                    sb.clear()
                }
                "v", "t" -> inValue = true
            }
            XMLStreamConstants.CHARACTERS -> if (inValue) sb.append(r.text)
            XMLStreamConstants.END_ELEMENT -> when (r.localName) {
                "v", "t" -> inValue = false
                "c" -> {
                    while (row.size <= col) row.add("")
                    row[col] = if (type == "s") shared.getOrNull(sb.toString().trim().toIntOrNull() ?: -1).orEmpty() else sb.toString()
                }
                "row" -> out += row
            }
        }
        return out
    }
}
