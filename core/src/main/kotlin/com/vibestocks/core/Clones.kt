package com.vibestocks.core

/**
 * Groups funds that track the same index under one key, so the ranking can show one per index instead of
 * twenty S&P 500 funds from twenty fund companies. Works on names only: the fund company, share class and
 * listing words are removed and what is left names the index ("s&p 500", "msci world hedged").
 * Shares are grouped by ISIN, so the same company listed twice counts once.
 */
object Clones {
    private val ISSUER = Regex(
        """\b(ishares|ishs|vanguard|xtrackers|x trackers|db x trackers|amundi|spdr|state street|invesco|hsbc|ubs|deka|lyxor|l&g|legal & general|""" +
            """wisdomtree|franklin|jpmorgan|jp morgan|j p morgan|comstage|dws|bnp paribas|bnpp|easy|ossiam|fidelity|blackrock|global x|vaneck|""" +
            """van eck|hanetf|first trust|pimco|nomura|goldman sachs|eqqq|core|swap|plc|icav|sicav|ii|iii|iv|v|vi|vii|viii|ix|x)\b""",
    )
    // Everything after "ETF" is the share class: currency, Acc/Dist, 1C, 2D…
    private val CLASS = Regex("""\b(ucits )?etf\b.*$""")
    private val NOISE = Regex("""\b(ucits|index|fund|acc|dist|accumulating|distributing|1c|2c|1d|2d|the)\b""")

    fun key(a: Asset): String = when (a.type) {
        AssetType.ETF, AssetType.COMMODITY -> "i:" + indexName(a.name)
        else -> a.isin?.let { "s:$it" } ?: "y:${a.symbol}"
    }

    fun indexName(name: String): String {
        val lower = name.lowercase().replace('-', ' ').replace("&amp;", "&")
        var s = lower.replace(Regex("""[()\[\],.]"""), " ")
        s = s.substringAfter(" - ", s) // "iShares VII PLC - iShares MSCI Japan" → the fund's own name
        s = CLASS.replace(s, " ")
        s = ISSUER.replace(s, " ")
        s = NOISE.replace(s, " ")
        s = s.replace(Regex("""\s+"""), " ").trim()
        if ("hedged" in lower && "hedged" !in s) s += " hedged"
        return s.ifEmpty { lower.trim() }
    }

    /** [rows] in their order, keeping only the first of each group. */
    fun <T> onePer(rows: List<T>, asset: (T) -> Asset): List<T> {
        val seen = HashSet<String>()
        return rows.filter { seen.add(key(asset(it))) }
    }
}
