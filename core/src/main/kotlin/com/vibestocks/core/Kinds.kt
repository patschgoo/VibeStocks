package com.vibestocks.core

/**
 * Names and warnings for the kinds of things the app lists beyond stocks and ETFs: commodities (ETCs),
 * coins and currencies, plus spotting the leveraged, short and knock-out products the app never scores.
 * Everything works on names alone, so it runs the same in the nightly ranker and on the phone.
 */
object Kinds {

    fun label(t: AssetType): String = when (t) {
        AssetType.STOCK -> "Stock"
        AssetType.ETF -> "ETF"
        AssetType.COMMODITY -> "Commodity"
        AssetType.CRYPTO -> "Crypto"
        AssetType.CURRENCY -> "Currency"
    }

    /** What one unit is called in "12.40 € per share". */
    fun unit(t: AssetType): String = when (t) {
        AssetType.CRYPTO -> "coin"
        AssetType.CURRENCY -> "unit"
        else -> "share"
    }

    // ---------- leveraged, short and knock-out products ----------

    enum class Risk(val tag: String, val title: String, val body: String) {
        LEVERAGE(
            "Leverage", "Leveraged product",
            "This product moves two or three times as much as its index, every day. That daily reset eats value when markets go up and down, " +
                "so it can lose money over months even when the index ends up higher. It is built for short trades, not for holding, so the app doesn't score it.",
        ),
        SHORT(
            "Short", "Short (bet on falling prices)",
            "This product rises when its index falls. Markets climb over the long run, so holding a short product tends to lose money, " +
                "and the daily reset makes it worse. It is built for short trades or hedging, so the app doesn't score it.",
        ),
        KNOCKOUT(
            "Knock-out", "Knock-out certificate",
            "A leveraged bet with a barrier: if the price touches it, the certificate is worth (almost) nothing, often within a day. " +
                "Many also expire. It is built for trading, so the app doesn't score it.",
        ),
    }

    private val KNOCK = Regex("""\b(knock[- ]?out|turbo|mini[- ]?future|optionsschein|warrant|faktor|factor certificate|\bko\b)""", RegexOption.IGNORE_CASE)
    // "Short Duration", "Short-Term" and "Ultrashort" bond funds are ordinary funds.
    private val SHORT = Regex("""(\bshort\b(?![- ]?(duration|term|dated|maturity|date))|\binverse\b|\bbear\b|-\s?[1-9](\.\d)?\s?x\b|\bx\s?-[1-9]\b)""", RegexOption.IGNORE_CASE)
    private val LEVER = Regex("""(leverag|\blev\b|\b[2-9](\.\d)?\s?x\b|\bx\s?[2-9]\b|\b[2-9]x\b|\bultra(?!short)\b|\bbull\b)""", RegexOption.IGNORE_CASE)

    /** Why the product named [name] doesn't belong in a long-term ranking, or null for an ordinary one. */
    fun risk(name: String): Risk? = when {
        KNOCK.containsMatchIn(name) -> Risk.KNOCKOUT
        SHORT.containsMatchIn(name) -> Risk.SHORT
        LEVER.containsMatchIn(name) -> Risk.LEVERAGE
        else -> null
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
            "gold" -> "Gold"
            "silver", "silber" -> "Silver"
            "platinum", "platin" -> "Platinum"
            "palladium" -> "Palladium"
            else -> "Metals"
        }
    }

    /** The small tag on a commodity's row: the metal for physical ETCs, otherwise a futures warning. */
    fun commodityTag(name: String): String = backedMetal(name) ?: FUTURES_TAG

    const val FUTURES_TAG = "Rolls futures"
}
