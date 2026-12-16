package com.vibestocks.core

/**
 * Names and warnings for the kinds of things the app lists beyond stocks and ETFs: commodities (ETCs),
 * coins and currencies, plus spotting the leveraged, short and knock-out products the app never scores.
 * Everything works on names alone, so it runs the same in the nightly ranker and on the phone.
 */
object Kinds {

    fun label(t: AssetType): String = when (t) {
        AssetType.STOCK -> tx("Stock")
        AssetType.ETF -> "ETF"
        AssetType.COMMODITY -> tx("Commodity")
        AssetType.CRYPTO -> tx("Crypto")
        AssetType.CURRENCY -> tx("Currency")
    }

    /** What one unit is called in "12.40 € per share". */
    fun unit(t: AssetType): String = when (t) {
        AssetType.CRYPTO -> tx("coin")
        AssetType.CURRENCY -> tx("unit")
        else -> tx("share")
    }

    // ---------- leveraged, short and knock-out products ----------

    enum class Risk(val tag: String, val title: String, val body: String) {
        LEVERAGE(
            tx("Leverage"), tx("Leveraged product"),
            tx("This product moves two or three times as much as its index, every day. That daily reset eats value when markets go up and down, ") +
                tx("so it can lose money over months even when the index ends up higher. It is built for short trades, not for holding, so the app doesn't score it."),
        ),
        SHORT(
            tx("Short"), tx("Short (bet on falling prices)"),
            tx("This product rises when its index falls. Markets climb over the long run, so holding a short product tends to lose money, ") +
                tx("and the daily reset makes it worse. It is built for short trades or hedging, so the app doesn't score it."),
        ),
        KNOCKOUT(
            tx("Knock-out"), tx("Knock-out certificate"),
            tx("A leveraged bet with a barrier: if the price touches it, the certificate is worth (almost) nothing, often within a day. ") +
                tx("Many also expire. It is built for trading, so the app doesn't score it."),
        ),
    }

    // Words that say the name belongs to a traded product rather than a company ("Build-A-Bear", "Turbo Energy").
    private val PRODUCT = Regex("""\b(etf|etp|etn|etc|ucits|daily|certificate|zertifikat|tracker|index|swap|fund|futures?|long|short|call|put|x)\b|\d\s?x\b""", RegexOption.IGNORE_CASE)
    private val KNOCK = Regex("""\b(knock[- ]?out|mini[- ]?future|optionsschein|warrant|faktor|factor certificate|ko)\b""", RegexOption.IGNORE_CASE)
    private val TURBO = Regex("""\bturbo\b""", RegexOption.IGNORE_CASE)
    // Short-dated bond funds ("Short Duration", "Ultra-Short Bond", "Short-Term Treasury") are ordinary funds.
    private val SHORT = Regex(
        """((?<!ultra[- ])(?<!ultra)\bshort\b(?![- ]?(duration|term|dated|maturity|date|bond|income|treasur|government|govt|corporate|credit|euro (gov|corp)))|\bshort ?(dax|mdax|tecdax|sdax)\b|\binverse\b|-\s?[1-9](\.\d)?\s?x\b|\bx\s?-[1-9]\b)""",
        RegexOption.IGNORE_CASE,
    )
    private val BEAR = Regex("""\bbear\b""", RegexOption.IGNORE_CASE)
    private val LEVER = Regex("""(leverag|\blev\b|\blev ?(dax|mdax|tecdax|sdax)\b|\b[2-9](\.\d)?\s?x\b|\bx\s?[2-9]\b|\b[2-9]x\b|\bultra ?pro\b)""", RegexOption.IGNORE_CASE)
    private val BULL = Regex("""\bbull\b""", RegexOption.IGNORE_CASE)

    /** Why the product named [name] doesn't belong in a long-term ranking, or null for an ordinary one. */
    fun risk(name: String): Risk? {
        val product = PRODUCT.containsMatchIn(name)
        return when {
            KNOCK.containsMatchIn(name) || (product && TURBO.containsMatchIn(name)) -> Risk.KNOCKOUT
            SHORT.containsMatchIn(name) || (product && BEAR.containsMatchIn(name)) -> Risk.SHORT
            LEVER.containsMatchIn(name) || (product && BULL.containsMatchIn(name)) -> Risk.LEVERAGE
            else -> null
        }
    }

    // ---------- commodities ----------

    private val METAL = Regex("""\b(gold|silver|silber|platinum|platin|palladium|precious metals?)\b""", RegexOption.IGNORE_CASE)
    private val BACKED = Regex("""(physical|phys\b|xetra-gold|euwax|bullion|securities gold|swiss gold|euro gold|gold etc|vaulted|\bphysisch)""", RegexOption.IGNORE_CASE)
    private val CRYPTO = Regex("""\b(bitcoin|btc|ethereum|ether|crypto|solana|xrp|ripple|cardano|polkadot|litecoin|avalanche|dogecoin|chainlink|tezos|stellar|cosmos|polygon|tron|sui|aptos|bnb|binance)\b""", RegexOption.IGNORE_CASE)

    /** Whether an ETC or ETN is backed by coins rather than a commodity. */
    fun isCrypto(name: String): Boolean = CRYPTO.containsMatchIn(name)

    /** The metal an ETC holds in a vault ("Gold"), or null if it isn't backed by metal. */
    fun backedMetal(name: String): String? {
        val m = METAL.find(name) ?: return null
        if (!BACKED.containsMatchIn(name)) return null
        return when (m.value.lowercase()) {
            "gold" -> tx("Gold")
            "silver", "silber" -> tx("Silver")
            "platinum", "platin" -> tx("Platinum")
            "palladium" -> tx("Palladium")
            else -> tx("Metals")
        }
    }

    /** The small tag on a commodity's row: the metal for physical ETCs, otherwise a futures warning. */
    fun commodityTag(name: String): String = backedMetal(name) ?: FUTURES_TAG

    val FUTURES_TAG: String get() = tx("Rolls futures")
}
