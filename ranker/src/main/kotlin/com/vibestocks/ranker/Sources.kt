package com.vibestocks.ranker

import com.vibestocks.core.Asset
import com.vibestocks.core.AssetType

/** One stock or ETF to rank, and whether it is in the nightly core list or the slow long tail. */
data class Candidate(val asset: Asset, val extended: Boolean, val source: String)

/** Parses the public lists the universe is built from. Pure functions, so they can be tested offline. */
object Sources {

    // ---------- iShares fund holdings (CSV from ishares.com) ----------

    /**
     * Equity holdings of an iShares fund as Yahoo symbols. Rows whose exchange we can't map
     * are counted in [unmapped] (exchange name to count) and left out.
     */
    fun parseIShares(csv: String, unmapped: MutableMap<String, Int> = mutableMapOf()): List<Asset> {
        val lines = csv.replace("﻿", "").lines()
        val h = lines.indexOfFirst { it.startsWith("Ticker,") || it.startsWith("\"Ticker\",") }
        if (h < 0) return emptyList()
        val head = splitCsv(lines[h], ',')
        fun col(name: String) = head.indexOfFirst { it.equals(name, true) }
        val iTicker = col("Ticker"); val iName = col("Name"); val iClass = col("Asset Class")
        val iLoc = col("Location"); val iEx = col("Exchange")
        val out = ArrayList<Asset>()
        for (line in lines.drop(h + 1)) {
            if (line.isBlank()) break
            val f = splitCsv(line, ',')
            if (f.size < head.size - 2) break
            val cls = f.getOrNull(iClass).orEmpty()
            if (!cls.equals("Equity", true)) continue
            val ticker = f.getOrNull(iTicker).orEmpty().trim()
            val ex = f.getOrNull(iEx).orEmpty().trim()
            val loc = f.getOrNull(iLoc).orEmpty().trim()
            if (ticker.isEmpty() || ticker == "-") continue
            val sym = yahooSymbol(ticker, ex, loc)
            if (sym == null) { unmapped.merge(ex.ifEmpty { "?" }, 1, Int::plus); continue }
            val region = regionOf(loc)
            out += Asset(
                symbol = sym,
                name = prettyName(f.getOrNull(iName).orEmpty()),
                type = AssetType.STOCK,
                region = region,
                // Emerging markets are mostly not at German brokers; the usual rules would claim they are.
                brokers = if (region == null || region in DEVELOPED) emptyList() else listOf("-"),
            )
        }
        return out
    }

    private val US_CLASS = mapOf(
        "BRKB" to "BRK-B", "BFB" to "BF-B", "BFA" to "BF-A", "LENB" to "LEN-B", "HEIA" to "HEI-A", "MOGA" to "MOG-A",
        "CWENA" to "CWEN-A", "GEFB" to "GEF-B", "UHALB" to "UHAL-B", "BIOB" to "BIO-B", "CRDA" to "CRD-A",
        "GTNA" to "GTN-A", "LGFA" to "LGF-A", "LGFB" to "LGF-B", "NWSA" to "NWSA", "FOXA" to "FOXA",
    )

    /** Maps an iShares ticker and exchange name to a Yahoo Finance symbol, or null if unknown. */
    fun yahooSymbol(ticker: String, exchange: String, location: String): String? {
        val ex = exchange.lowercase()
        val t = ticker.trim()
        fun dashed() = t.trimEnd('.').replace('.', '-').replace('/', '-').replace(' ', '-')
        return when {
            ex.contains("nasdaq omx") || ex.contains("omx nordic") || ex.contains("nasdaq copenhagen") ||
                ex.contains("nasdaq stockholm") || ex.contains("nasdaq helsinki") -> when (location) {
                "Denmark" -> dashed() + ".CO"
                "Sweden" -> dashed() + ".ST"
                "Finland" -> dashed() + ".HE"
                "Iceland" -> dashed() + ".IC"
                else -> null
            }
            ex.startsWith("nasdaq") || ex.contains("new york stock exchange") || ex.startsWith("nyse mkt") ||
                ex.contains("nyse arca") || ex.contains("cboe bzx") || ex == "nyse" ->
                US_CLASS[t] ?: t.replace('.', '-').replace('/', '-').replace(' ', '-')
            ex.contains("london stock exchange") -> dashed() + ".L"
            ex == "xetra" || ex.contains("deutsche boerse") || ex.contains("deutsche börse") -> t + ".DE"
            ex.contains("euronext amsterdam") -> t + ".AS"
            ex.contains("euronext paris") -> t + ".PA"
            ex.contains("euronext brussels") -> t + ".BR"
            ex.contains("euronext lisbon") -> t + ".LS"
            ex.contains("irish stock exchange") || ex.contains("euronext dublin") -> t + ".IR"
            ex.contains("six swiss") -> dashed() + ".SW"
            ex.contains("borsa italiana") -> t + ".MI"
            ex.contains("bolsa de madrid") || ex.contains("mercado continuo") -> t + ".MC"
            ex.contains("oslo") -> t + ".OL"
            ex.contains("wiener boerse") || ex.contains("vienna") -> t + ".VI"
            ex.contains("tokyo") -> t + ".T"
            ex.contains("hong kong") -> t.padStart(4, '0') + ".HK"
            ex.contains("singapore") -> t + ".SI"
            ex.startsWith("asx") || ex.contains("australian") -> t + ".AX"
            ex.contains("toronto") -> dashed() + ".TO"
            ex.contains("new zealand") -> t + ".NZ"
            ex.contains("tel aviv") -> dashed() + ".TA"
            ex.contains("korea exchange (kosdaq)") || ex.contains("kosdaq") -> t.padStart(6, '0') + ".KQ"
            ex.contains("korea exchange") -> t.padStart(6, '0') + ".KS"
            ex.contains("taiwan stock exchange") -> t + ".TW"
            ex.contains("gretai") || ex.contains("taipei exchange") -> t + ".TWO"
            ex.contains("national stock exchange of india") -> t + ".NS"
            ex.contains("bombay") || ex.contains("bse ltd") -> t + ".BO"
            ex.contains("shanghai") -> t.padStart(6, '0') + ".SS"
            ex.contains("shenzhen") -> t.padStart(6, '0') + ".SZ"
            ex.contains("xbsp") || ex.contains("bovespa") || ex.contains("b3 s.a") || ex.contains("brasil bolsa") -> t + ".SA"
            ex.contains("johannesburg") -> t + ".JO"
            ex.contains("mexicana") -> t.replace(' ', '-') + ".MX"
            ex.contains("saudi") -> t + ".SR"
            ex.contains("warsaw") -> t + ".WA"
            ex.contains("bursa malaysia") -> t + ".KL"
            ex.contains("stock exchange of thailand") -> t.replace(' ', '-') + ".BK"
            ex.contains("indonesia") -> t + ".JK"
            ex.contains("philippine") -> t + ".PS"
            ex.contains("santiago") -> t + ".SN"
            ex.contains("istanbul") -> t + ".IS"
            ex.contains("athens") -> t + ".AT"
            ex.contains("budapest") -> t + ".BD"
            ex.contains("prague") -> t + ".PR"
            ex.contains("qatar") -> t + ".QA"
            ex.contains("abu dhabi") -> t + ".AD"
            ex.contains("dubai") -> t + ".DU"
            ex.contains("kuwait") -> t + ".KW"
            ex.contains("lima") -> t + ".LM"
            ex.contains("colombia") -> t + ".CL"
            ex.contains("cairo") || ex.contains("egyptian") -> t + ".CA"
            else -> null
        }
    }

    private val REGION = mapOf(
        "United States" to "US", "Germany" to "DE", "France" to "FR", "Netherlands" to "NL", "United Kingdom" to "GB",
        "Switzerland" to "CH", "Italy" to "IT", "Spain" to "ES", "Belgium" to "BE", "Ireland" to "IE", "Portugal" to "PT",
        "Austria" to "AT", "Denmark" to "DK", "Sweden" to "SE", "Finland" to "FI", "Norway" to "NO", "Japan" to "JP",
        "Hong Kong" to "HK", "Singapore" to "SG", "Australia" to "AU", "Canada" to "CA", "New Zealand" to "NZ",
        "Israel" to "IL", "Luxembourg" to "LU", "Korea (South)" to "KR", "Taiwan" to "TW", "India" to "IN", "China" to "CN",
        "Brazil" to "BR", "South Africa" to "ZA", "Mexico" to "MX", "Saudi Arabia" to "SA", "Poland" to "PL",
        "Malaysia" to "MY", "Thailand" to "TH", "Indonesia" to "ID", "Philippines" to "PH", "Chile" to "CL",
        "Turkey" to "TR", "Greece" to "GR", "Hungary" to "HU", "Czech Republic" to "CZ", "Qatar" to "QA",
        "United Arab Emirates" to "AE", "Kuwait" to "KW", "Peru" to "PE", "Colombia" to "CO", "Egypt" to "EG",
    )

    /** Developed markets: at German brokers the usual broker rules apply to these. */
    val DEVELOPED = setOf(
        "US", "DE", "FR", "NL", "GB", "CH", "IT", "ES", "BE", "IE", "PT", "AT", "DK", "SE", "FI", "NO",
        "JP", "HK", "SG", "AU", "CA", "NZ", "IL", "LU",
    )

    fun regionOf(location: String): String? = REGION[location.trim()]

    // ---------- Xetra: all tradable instruments (CSV from xetra.com) ----------

    data class XetraRow(val isin: String, val mnemonic: String, val name: String, val type: String, val group: String)

    /** All rows of Deutsche Börse's semicolon separated "all tradable instruments" file. */
    fun parseXetra(csv: String): List<XetraRow> {
        val lines = csv.replace("﻿", "").lines()
        val h = lines.indexOfFirst { l -> l.contains("ISIN") && l.contains("Mnemonic") }
        if (h < 0) return emptyList()
        val head = splitCsv(lines[h], ';')
        fun col(vararg names: String) = head.indexOfFirst { c -> names.any { c.trim().equals(it, true) } }
        val iIsin = col("ISIN"); val iMn = col("Mnemonic"); val iName = col("Instrument")
        val iType = col("Instrument Type"); val iGroup = col("Product Assignment Group Description")
        val iStatus = col("Instrument Status")
        return lines.drop(h + 1).mapNotNull { l ->
            if (l.isBlank()) return@mapNotNull null
            val f = splitCsv(l, ';')
            val isin = f.getOrNull(iIsin)?.trim().orEmpty()
            val mn = f.getOrNull(iMn)?.trim().orEmpty()
            if (isin.length != 12 || mn.isEmpty()) return@mapNotNull null
            val status = f.getOrNull(iStatus)?.trim().orEmpty()
            if (status.isNotEmpty() && !status.equals("Active", true)) return@mapNotNull null
            XetraRow(isin, mn, f.getOrNull(iName)?.trim().orEmpty(), f.getOrNull(iType)?.trim().orEmpty(), f.getOrNull(iGroup)?.trim().orEmpty())
        }
    }

    fun isEtf(r: XetraRow): Boolean {
        val t = r.type.uppercase(); val g = r.group.uppercase()
        if (t.contains("ETC") || t.contains("ETN") || g.contains("ETC") || g.contains("ETN")) return false
        return t == "ETF" || t.contains("EXCHANGE TRADED FUND") || g.contains("ETF") || g.contains("EXCHANGE TRADED FUND")
    }

    fun isShare(r: XetraRow): Boolean {
        val t = r.type.uppercase()
        return t == "CS" || t.contains("COMMON STOCK") || t.contains("SHARE") || t.contains("EQUITY") || t == "STOCK"
    }

    private val DAX_FAMILY = Regex("""\b(DAX|MDAX|SDAX|TECDAX)\b""", RegexOption.IGNORE_CASE)

    fun inDaxFamily(r: XetraRow) = DAX_FAMILY.containsMatchIn(r.group)

    /** Finds the link to the CSV on Xetra's "all tradable instruments" page. */
    fun xetraCsvLink(html: String, base: String = "https://www.xetra.com"): String? {
        val m = Regex("""href="([^"]*allTradableInstruments[^"]*\.csv)"""", RegexOption.IGNORE_CASE).find(html) ?: return null
        val href = m.groupValues[1].replace("&amp;", "&")
        return if (href.startsWith("http")) href else base + href
    }

    // ---------- helpers ----------

    /** Splits one CSV line, honouring double quotes. */
    fun splitCsv(line: String, sep: Char): List<String> {
        val out = ArrayList<String>()
        val sb = StringBuilder()
        var q = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' && q && i + 1 < line.length && line[i + 1] == '"' -> { sb.append('"'); i++ }
                ch == '"' -> q = !q
                ch == sep && !q -> { out += sb.toString(); sb.clear() }
                else -> sb.append(ch)
            }
            i++
        }
        out += sb.toString()
        return out
    }

    private val KEEP_UPPER = setOf("AG", "SE", "SA", "NV", "PLC", "ASA", "AB", "AS", "SPA", "KGAA", "ETF", "UCITS", "MSCI", "S&P", "USD", "EUR", "ADR", "REIT", "II", "III", "IV", "ACC", "DIST", "INC", "LP", "CO")

    /** "APPLE INC" to "Apple Inc"; names that already mix cases are kept. */
    fun prettyName(raw: String): String {
        val s = raw.trim()
        if (s.any { it.isLowerCase() }) return s
        return s.split(' ').joinToString(" ") { w ->
            when {
                w.uppercase().trimEnd('.', ',') in KEEP_UPPER && w.uppercase() !in setOf("INC", "CO") -> w
                w.any { it.isDigit() } -> w
                else -> w.lowercase().replaceFirstChar { it.titlecase() }
            }
        }
    }
}
