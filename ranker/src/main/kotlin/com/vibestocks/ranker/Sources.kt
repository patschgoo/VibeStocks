package com.vibestocks.ranker

import com.vibestocks.core.Asset
import com.vibestocks.core.AssetType
import com.vibestocks.core.Kinds
import com.vibestocks.core.RankedAsset
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

/** One stock or ETF to rank, and whether it is in the nightly core list or the slow long tail. */
data class Candidate(val asset: Asset, val extended: Boolean, val source: String)

/** Parses the public lists the universe is built from. Pure functions, so they can be tested offline. */
object Sources {

    // ---------- US listings (Nasdaq Trader symbol directory) ----------

    private val NOT_COMMON = Regex("""\b(warrants?|rights?|units?|preferred|depositary shares? representing|notes? due|debentures|% |subordinated|trust preferred|when issued)\b""", RegexOption.IGNORE_CASE)

    /**
     * Common stocks listed in the US from nasdaqlisted.txt or otherlisted.txt (pipe separated).
     * ETFs, test issues, warrants, rights, units and preferred shares are left out.
     */
    fun parseNasdaqTrader(text: String): List<Asset> {
        val lines = text.lines().filter { it.isNotBlank() && !it.startsWith("File Creation Time") }
        if (lines.isEmpty()) return emptyList()
        val head = lines.first().split('|')
        fun col(vararg names: String) = head.indexOfFirst { c -> names.any { c.trim().equals(it, true) } }
        val iSym = col("Symbol", "ACT Symbol"); val iName = col("Security Name"); val iEtf = col("ETF"); val iTest = col("Test Issue")
        if (iSym < 0 || iName < 0) return emptyList()
        return lines.drop(1).mapNotNull { l ->
            val f = l.split('|')
            val sym = f.getOrNull(iSym)?.trim().orEmpty()
            val name = f.getOrNull(iName)?.trim().orEmpty()
            if (sym.isEmpty() || sym.any { it == '$' || it == '^' || it == '=' }) return@mapNotNull null
            if (f.getOrNull(iEtf)?.trim() == "Y" || f.getOrNull(iTest)?.trim() == "Y") return@mapNotNull null
            if (NOT_COMMON.containsMatchIn(name)) return@mapNotNull null
            Asset(symbol = sym.replace('.', '-'), name = cleanUsName(name), type = AssetType.STOCK, region = "US")
        }
    }

    /** "Apple Inc. - Common Stock" to "Apple Inc." */
    fun cleanUsName(raw: String): String = raw.substringBefore(" - ").substringBefore(" Common Stock").substringBefore(" Class A Common").trim()

    private val NAME_NOISE = Regex("""\b(inc|incorporated|corp|corporation|co|company|ltd|limited|plc|holdings?|group|the|sa|se|ag|nv|class [a-c]|shares?|ordinary|registered|common|stock|reg|n)\b""")

    /** A loose key for spotting the same company under two listings ("APPLE INC." and "Apple Inc."). */
    fun nameKey(name: String): String =
        name.lowercase().substringBefore(" - ").replace(Regex("[^a-z0-9 ]"), " ").replace(NAME_NOISE, " ").replace(Regex("\\s+"), " ").trim()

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

    /** Exchange-traded commodities (gold, oil, ...); crypto notes are left out, coins come from the curated list. */
    fun isCommodity(r: XetraRow): Boolean {
        val t = r.type.uppercase(); val g = r.group.uppercase()
        val etc = t == "ETC" || t.contains("EXCHANGE TRADED COMMODIT") || (g.contains("ETC") && !t.contains("ETN"))
        return etc && !Kinds.isCrypto(r.name)
    }

    /** Leveraged, short and knock-out products: never ranked (see [Kinds.risk]). */
    fun isGeared(r: XetraRow): Boolean = Kinds.risk(r.name) != null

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

    // ---------- Nasdaq earnings calendar ----------

    /** (ticker, company name) pairs from api.nasdaq.com/api/calendar/earnings?date=... */
    fun parseNasdaqEarnings(json: String): List<Pair<String, String>> {
        val root = runCatching { Json.parseToJsonElement(json).jsonObject }.getOrNull() ?: return emptyList()
        val rows = ((root["data"] as? JsonObject)?.get("rows") as? JsonArray) ?: return emptyList()
        return rows.mapNotNull { r ->
            val o = r as? JsonObject ?: return@mapNotNull null
            val sym = (o["symbol"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            sym to ((o["name"] as? JsonPrimitive)?.contentOrNull ?: "")
        }
    }

    /** The calendar date for a US stock: by ticker for a US listing, by name for its Xetra listing. */
    fun earningsFor(a: RankedAsset, dates: Map<String, Long>): Long? {
        if (a.assetType != AssetType.STOCK || dates.isEmpty()) return null
        val us = a.region == "US" || a.isin?.startsWith("US") == true
        if (!us) return null
        if (!a.symbol.contains('.')) dates["T:" + a.symbol.replace('-', '.').uppercase()]?.let { return it }
        return nameKey(a.name).takeIf { it.length >= 3 }?.let { dates["N:$it"] }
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
