package com.vibestocks.core

/**
 * Plain-language facts about where and how an asset is listed, for beginners:
 * which exchange a symbol's ending stands for, which country an ISIN points to,
 * and short "good to know" tips that fit one asset.
 */
object Listing {
    /** Yahoo symbol endings and the exchange they stand for. No ending means a US exchange. */
    private val EXCHANGES = mapOf(
        "DE" to "Xetra (Frankfurt)",
        "F" to "the Frankfurt exchange",
        "SG" to "the Stuttgart exchange",
        "MU" to "the Munich exchange",
        "SW" to "SIX Swiss Exchange (Zurich)",
        "PA" to "Euronext Paris",
        "AS" to "Euronext Amsterdam",
        "BR" to "Euronext Brussels",
        "LS" to "Euronext Lisbon",
        "MI" to "Borsa Italiana (Milan)",
        "MC" to "the Madrid exchange",
        "L" to "the London Stock Exchange",
        "CO" to "Nasdaq Copenhagen",
        "ST" to "Nasdaq Stockholm",
        "HE" to "Nasdaq Helsinki",
        "OL" to "the Oslo exchange",
        "VI" to "the Vienna exchange",
        "TO" to "the Toronto exchange",
        "T" to "the Tokyo exchange",
        "HK" to "the Hong Kong exchange",
        "AX" to "the Australian exchange",
    )

    private val COUNTRIES = mapOf(
        "US" to "the US", "IE" to "Ireland", "LU" to "Luxembourg", "DE" to "Germany", "FR" to "France",
        "NL" to "the Netherlands", "CH" to "Switzerland", "GB" to "the UK", "DK" to "Denmark", "SE" to "Sweden",
        "FI" to "Finland", "NO" to "Norway", "IT" to "Italy", "ES" to "Spain", "BE" to "Belgium", "AT" to "Austria",
        "JP" to "Japan", "CA" to "Canada", "AU" to "Australia", "KY" to "the Cayman Islands", "BM" to "Bermuda",
        "JE" to "Jersey", "PT" to "Portugal",
    )

    private val CURRENCIES = mapOf(
        "EUR" to "euros", "USD" to "US dollars", "CHF" to "Swiss francs", "GBP" to "British pounds",
        "GBp" to "British pence", "DKK" to "Danish kroner", "SEK" to "Swedish kronor", "NOK" to "Norwegian kroner",
        "JPY" to "Japanese yen", "CAD" to "Canadian dollars", "HKD" to "Hong Kong dollars", "AUD" to "Australian dollars",
    )

    /** The symbol's ending, e.g. "DE" for "EUNL.DE", or null for a US symbol like "BRK-B". */
    fun suffix(symbol: String): String? = symbol.substringAfterLast('.', "").takeIf { it.isNotEmpty() && symbol.contains('.') }

    /** The exchange a symbol trades on, e.g. "Xetra (Frankfurt)"; "a US exchange" without an ending; null if unknown. */
    fun exchange(symbol: String): String? {
        val s = suffix(symbol) ?: return "a US exchange"
        return EXCHANGES[s]
    }

    /** The country an ISIN's first two letters point to, e.g. "Ireland" for IE00B4L5Y983. */
    fun country(isin: String?): String? = isin?.takeIf { it.length == 12 }?.let { COUNTRIES[it.take(2)] }

    fun currencyName(code: String?): String? = code?.let { CURRENCIES[it] ?: it }

    /**
     * One plain line, e.g. "Traded on Xetra (Frankfurt) in euros, fund based in Ireland".
     * Null when nothing is known.
     */
    fun plainLine(asset: Asset, currency: String?): String? {
        val cur0 = currencyName(currency)
        when (asset.type) {
            AssetType.CRYPTO -> return "Trades around the clock" + (cur0?.let { ", priced in $it" } ?: "")
            AssetType.CURRENCY -> return "What one unit is worth" + (cur0?.let { " in $it" } ?: "")
            else -> {}
        }
        val parts = mutableListOf<String>()
        val ex = exchange(asset.symbol)
        val cur = currencyName(currency)
        if (ex != null) parts += "Traded on $ex" + (cur?.let { " in $it" } ?: "")
        else if (cur != null) parts += "Priced in $cur"
        country(asset.isin)?.let { parts += (if (asset.type == AssetType.ETF) "fund" else "company") + " based in $it" }
        return parts.takeIf { it.isNotEmpty() }?.joinToString(", ")?.replaceFirstChar { it.uppercase() }
    }

    /** The tag in a name like "Vanguard S&P 500 (Dist)", or null. */
    fun nameTag(name: String): String? = TAG.matchEntire(name)?.groupValues?.get(1)

    private val TAG = Regex("""^.*\S\s*\((Acc|Dist|US-listed)\)$""")
    private val CLASS = Regex("""^.*\(([A-C])\)$""")

    /** Funds that come as a twin pair: the one that pays out and the one that reinvests. */
    val TWINS = mapOf(
        "VUSA.DE" to "VUAA.DE", "VUAA.DE" to "VUSA.DE",
        "VGWL.DE" to "VWCE.DE", "VWCE.DE" to "VGWL.DE",
    )

    /** European funds that track the same index as a US-listed one. */
    private val UCITS_TWIN = mapOf(
        "SPY" to "iShares Core S&P 500 (SXR8.DE)",
        "VOO" to "iShares Core S&P 500 (SXR8.DE)",
        "IVV" to "iShares Core S&P 500 (SXR8.DE)",
        "QQQ" to "iShares Nasdaq 100 (SXRV.DE)",
        "VTI" to "a world or US fund listed in Europe",
    )

    data class Tip(val title: String, val body: String)

    /** Short tips that fit this asset, most useful first. Empty when nothing special applies. */
    fun tips(asset: Asset, currency: String?): List<Tip> {
        val out = mutableListOf<Tip>()
        val sym = asset.symbol
        val name = asset.name
        when {
            sym == "GOOGL" || sym == "GOOG" || sym.startsWith("GOOGL.") || sym.startsWith("GOOG.") -> out += Tip(
                "Class A or C?",
                "Alphabet has two shares you can buy: Class A (GOOGL) comes with a vote at the shareholder meeting, " +
                    "Class C (GOOG) has none. Both cost about the same and grew almost the same, so either works for the long run.",
            )
            sym == "BRK-B" || sym == "BRK-A" -> out += Tip(
                "Class A or B?",
                "Berkshire Hathaway's A share costs hundreds of thousands of dollars. The B share is worth 1/1,500 of it " +
                    "and grows the same way, which is why most people buy B.",
            )
            CLASS.matches(name) -> out += Tip(
                "One of several share classes",
                "This company has more than one kind of share. They usually differ in voting rights, not in what the business earns for you.",
            )
        }
        when (nameTag(name)) {
            "Dist" -> out += Tip(
                "It pays out",
                "The dividends land in your account as cash. In Germany, up to 1,000 € of income a year is tax-free " +
                    "if you give your broker an exemption order (Freistellungsauftrag)." +
                    (TWINS[sym]?.let { " Its twin that reinvests is $it." } ?: ""),
            )
            "Acc" -> out += Tip(
                "It reinvests",
                "Nothing is paid out: the dividends buy more shares inside the fund, so the price grows faster. " +
                    "In Germany a small advance tax (Vorabpauschale) can still be due each January." +
                    (TWINS[sym]?.let { " Its twin that pays out is $it." } ?: ""),
            )
            "US-listed" -> out += Tip(
                "Hard to buy in the EU",
                "Most EU brokers can't sell US-listed funds to private investors, because these funds have no EU key information document. " +
                    "Look for a European fund on the same index" + (UCITS_TWIN[sym]?.let { ", for example $it." } ?: "."),
            )
        }
        if (Regex("""\b\dC\b""").containsMatchIn(name)) out += Tip(
            "What “1C” means",
            "Xtrackers names its share classes like this: 1 is the class number, C means it reinvests (capitalising), D means it pays out (distributing).",
        )
        when (asset.type) {
            AssetType.COMMODITY -> out += if (Kinds.backedMetal(name) != null) Tip(
                "Backed by metal",
                "Each share is backed by metal in a vault, so it follows the metal price. It pays no dividend and has no profits, " +
                    "so it grows only when others pay more for the metal. Many hold some gold as a calm part next to shares.",
            ) else Tip(
                "Rolls futures",
                "This ETC holds futures contracts instead of the commodity and swaps them for later ones every month. " +
                    "That often costs money, so over years it can lag far behind the commodity's own price.",
            )
            AssetType.CURRENCY -> out += Tip(
                "Holding a currency",
                "This shows what one unit is worth in euros over time, as if you held it in cash. A currency swings but doesn't grow by itself, " +
                    "and these brokers don't sell it as an investment. It matters most for how your US or Swiss shares do in euros.",
            )
            AssetType.CRYPTO -> out += Tip(
                "Coins or a note?",
                "Trade Republic, Scalable and others sell the coins directly. Crypto notes (ETNs) on Xetra are bought like a share but cost about 1 to 2.5 % a year.",
            )
            else -> {}
        }
        if (currency != null && currency != "EUR") out += Tip(
            "Priced in ${currencyName(currency)}",
            "In euros, what you hold also moves with the exchange rate: when the euro rises, it is worth a little less to you, and the other way round.",
        )
        if (asset.type == AssetType.STOCK && out.isEmpty()) out += Tip(
            "One company",
            "A single company can fall much further than a fund that holds hundreds. Compare it with the MSCI World in the Compare tab.",
        )
        if (asset.type == AssetType.ETF && nameTag(name) == null && out.isEmpty()) out += Tip(
            "Savings plans",
            "Many brokers let you put a fixed amount into an ETF every month, often for free. The Plan tab shows what that would have become.",
        )
        return out
    }
}
