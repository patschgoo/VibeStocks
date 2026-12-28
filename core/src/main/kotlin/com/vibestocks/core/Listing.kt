package com.vibestocks.core

/**
 * Plain-language facts about where and how an asset is listed, for beginners:
 * which exchange a symbol's ending stands for, which country an ISIN points to,
 * and short "good to know" tips that fit one asset.
 */
object Listing {
    /** Yahoo symbol endings and the exchange they stand for. No ending means a US exchange. */
    private val EXCHANGES = mapOf(
        "DE" to tx("Xetra (Frankfurt)"),
        "F" to tx("the Frankfurt exchange"),
        "SG" to tx("the Stuttgart exchange"),
        "MU" to tx("the Munich exchange"),
        "SW" to tx("SIX Swiss Exchange (Zurich)"),
        "PA" to tx("Euronext Paris"),
        "AS" to tx("Euronext Amsterdam"),
        "BR" to tx("Euronext Brussels"),
        "LS" to tx("Euronext Lisbon"),
        "MI" to tx("Borsa Italiana (Milan)"),
        "MC" to tx("the Madrid exchange"),
        "L" to tx("the London Stock Exchange"),
        "CO" to tx("Nasdaq Copenhagen"),
        "ST" to tx("Nasdaq Stockholm"),
        "HE" to tx("Nasdaq Helsinki"),
        "OL" to tx("the Oslo exchange"),
        "VI" to tx("the Vienna exchange"),
        "TO" to tx("the Toronto exchange"),
        "T" to tx("the Tokyo exchange"),
        "HK" to tx("the Hong Kong exchange"),
        "SS" to tx("the Shanghai exchange"),
        "SZ" to tx("the Shenzhen exchange"),
        "AX" to tx("the Australian exchange"),
    )

    private val COUNTRIES = mapOf(
        "US" to tx("the US"), "IE" to tx("Ireland"), "LU" to tx("Luxembourg"), "DE" to tx("Germany"), "FR" to tx("France"),
        "NL" to tx("the Netherlands"), "CH" to tx("Switzerland"), "GB" to tx("the UK"), "DK" to tx("Denmark"), "SE" to tx("Sweden"),
        "FI" to tx("Finland"), "NO" to tx("Norway"), "IT" to tx("Italy"), "ES" to tx("Spain"), "BE" to tx("Belgium"), "AT" to tx("Austria"),
        "JP" to tx("Japan"), "CA" to tx("Canada"), "AU" to tx("Australia"), "KY" to tx("the Cayman Islands"), "BM" to tx("Bermuda"),
        "JE" to tx("Jersey"), "PT" to tx("Portugal"), "CN" to tx("China"), "HK" to tx("Hong Kong"),
    )

    private val CURRENCIES = mapOf(
        "EUR" to "euros", "USD" to tx("US dollars"), "CHF" to tx("Swiss francs"), "GBP" to tx("British pounds"),
        "GBp" to tx("British pence"), "DKK" to tx("Danish kroner"), "SEK" to tx("Swedish kronor"), "NOK" to tx("Norwegian kroner"),
        "JPY" to tx("Japanese yen"), "CAD" to tx("Canadian dollars"), "HKD" to tx("Hong Kong dollars"), "AUD" to tx("Australian dollars"),
        "CNY" to tx("Chinese yuan"),
    )

    /** The symbol's ending, e.g. "DE" for "EUNL.DE", or null for a US symbol like "BRK-B". */
    fun suffix(symbol: String): String? = symbol.substringAfterLast('.', "").takeIf { it.isNotEmpty() && symbol.contains('.') }

    /** The exchange a symbol trades on, e.g. "Xetra (Frankfurt)"; "a US exchange" without an ending; null if unknown. */
    fun exchange(symbol: String): String? {
        val s = suffix(symbol) ?: return tx("a US exchange")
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
            AssetType.CRYPTO -> return tx("Trades around the clock") + (cur0?.let { txf(", priced in {0}", it) } ?: "")
            AssetType.CURRENCY -> return tx("What one unit is worth") + (cur0?.let { txf(" in {0}", it) } ?: "")
            else -> {}
        }
        val parts = mutableListOf<String>()
        val ex = exchange(asset.symbol)
        val cur = currencyName(currency)
        if (ex != null) parts += txf("Traded on {0}", ex) + (cur?.let { txf(" in {0}", it) } ?: "")
        else if (cur != null) parts += txf("Priced in {0}", cur)
        country(asset.isin)?.let { parts += (if (asset.type == AssetType.ETF) tx("fund") else tx("company")) + txf(" based in {0}", it) }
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
        "SPY" to tx("iShares Core S&P 500 (SXR8.DE)"),
        "VOO" to tx("iShares Core S&P 500 (SXR8.DE)"),
        "IVV" to tx("iShares Core S&P 500 (SXR8.DE)"),
        "QQQ" to tx("iShares Nasdaq 100 (SXRV.DE)"),
        "VTI" to tx("a world or US fund listed in Europe"),
    )

    data class Tip(val title: String, val body: String)

    /** Short tips that fit this asset, most useful first. Empty when nothing special applies. */
    fun tips(asset: Asset, currency: String?): List<Tip> {
        val out = mutableListOf<Tip>()
        val sym = asset.symbol
        val name = asset.name
        when {
            sym == "GOOGL" || sym == "GOOG" || sym.startsWith("GOOGL.") || sym.startsWith("GOOG.") -> out += Tip(
                tx("Class A or C?"),
                tx("Alphabet has two shares you can buy: Class A (GOOGL) comes with a vote at the shareholder meeting, ") +
                    tx("Class C (GOOG) has none. Both cost about the same and grew almost the same, so either works for the long run."),
            )
            sym == "BRK-B" || sym == "BRK-A" -> out += Tip(
                tx("Class A or B?"),
                tx("Berkshire Hathaway's A share costs hundreds of thousands of dollars. The B share is worth 1/1,500 of it ") +
                    tx("and grows the same way, which is why most people buy B."),
            )
            CLASS.matches(name) -> out += Tip(
                tx("One of several share classes"),
                tx("This company has more than one kind of share. They usually differ in voting rights, not in what the business earns for you."),
            )
        }
        when (nameTag(name)) {
            "Dist" -> out += Tip(
                tx("It pays out"),
                tx("The dividends land in your account as cash. In Germany, up to 1,000 € of income a year is tax-free ") +
                    tx("if you give your broker an exemption order (Freistellungsauftrag).") +
                    (TWINS[sym]?.let { txf(" Its twin that reinvests is {0}.", it) } ?: ""),
            )
            "Acc" -> out += Tip(
                tx("It reinvests"),
                tx("Nothing is paid out: the dividends buy more shares inside the fund, so the price grows faster. ") +
                    tx("In Germany a small advance tax (Vorabpauschale) can still be due each January.") +
                    (TWINS[sym]?.let { txf(" Its twin that pays out is {0}.", it) } ?: ""),
            )
            "US-listed" -> out += Tip(
                tx("Hard to buy in the EU"),
                tx("Most EU brokers can't sell US-listed funds to private investors, because these funds have no EU key information document. ") +
                    tx("Look for a European fund on the same index") + (UCITS_TWIN[sym]?.let { txf(", for example {0}.", it) } ?: "."),
            )
        }
        if (Regex("""\b\dC\b""").containsMatchIn(name)) out += Tip(
            tx("What “1C” means"),
            tx("Xtrackers names its share classes like this: 1 is the class number, C means it reinvests (capitalising), D means it pays out (distributing)."),
        )
        when (asset.type) {
            AssetType.COMMODITY -> out += if (Kinds.backedMetal(name) != null) Tip(
                tx("Backed by metal"),
                tx("Each share is backed by metal in a vault, so it follows the metal price. It pays no dividend and has no profits, ") +
                    tx("so it grows only when others pay more for the metal. Many hold some gold as a calm part next to shares."),
            ) else Tip(
                tx("Rolls futures"),
                tx("This ETC holds futures contracts instead of the commodity and swaps them for later ones every month. ") +
                    tx("That often costs money, so over years it can lag far behind the commodity's own price."),
            )
            AssetType.CURRENCY -> out += Tip(
                tx("Holding a currency"),
                tx("This shows what one unit is worth in euros over time, as if you held it in cash. A currency swings but doesn't grow by itself, ") +
                    tx("and these brokers don't sell it as an investment. It matters most for how your US or Swiss shares do in euros."),
            )
            AssetType.CRYPTO -> out += Tip(
                tx("Coins or a note?"),
                tx("Trade Republic, Scalable and others sell the coins directly. Crypto notes (ETNs) on Xetra are bought like a share but cost about 1 to 2.5 % a year."),
            )
            else -> {}
        }
        if (currency != null && currency != "EUR") out += Tip(
            txf("Priced in {0}", currencyName(currency)),
            tx("In euros, what you hold also moves with the exchange rate: when the euro rises, it is worth a little less to you, and the other way round."),
        )
        if (asset.type == AssetType.STOCK && out.isEmpty()) out += Tip(
            tx("One company"),
            tx("A single company can fall much further than a fund that holds hundreds. Compare it with the MSCI World in the Compare tab."),
        )
        if (asset.type == AssetType.ETF && nameTag(name) == null && out.isEmpty()) out += Tip(
            tx("Savings plans"),
            tx("Many brokers let you put a fixed amount into an ETF every month, often for free. The Plan tab shows what that would have become."),
        )
        return out
    }
}
