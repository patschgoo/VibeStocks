package com.vibestocks.core

import java.time.LocalDate

/**
 * Spots price histories from Yahoo that can't be real, so they aren't scored or ranked. Two patterns cover
 * nearly all the broken ones seen in the big list:
 *  - a jump in one month that real prices don't make (a fund moving 3x, a stock quadrupling, or a spike
 *    that is undone the month after), usually a missing split or a price quoted in the wrong unit;
 *  - growth with dividends far above the price's own growth plus what the dividends could add, which means
 *    Yahoo's dividend-adjusted prices are broken (e.g. dividends counted in the wrong currency).
 * Runs the same in the nightly ranker and on the phone.
 */
object DataCheck {

    /** Why a history looks wrong; [month] is the epoch day of the bad month, if there is one. */
    data class Issue(val code: String, val month: Long? = null) {
        /** Compact form for the ranked file, e.g. "jump:12000". */
        fun encode(): String = if (month != null) "${code}:${month}" else code

        /** One plain sentence for the detail page. */
        fun explain(): String = when (code) {
            JUMP -> txf("Yahoo's prices for this jump {0}by more than real prices move in one month.", month?.let { txf("in {0} ", monthName(it)) } ?: "")
            SPIKE -> txf("Yahoo's prices for this shoot up or down {0}and back again the next month.", month?.let { txf("in {0} ", monthName(it)) } ?: "")
            DIVIDENDS -> tx("Yahoo's growth with dividends is far higher than the price growth plus the dividends paid could explain.")
            else -> tx("Yahoo's price history for this looks wrong.")
        }

        companion object {
            fun decode(s: String?): Issue? {
                if (s.isNullOrBlank()) return null
                val code = s.substringBefore(':')
                return Issue(code, s.substringAfter(':', "").toLongOrNull())
            }
        }
    }

    const val JUMP = "jump"
    const val SPIKE = "spike"
    const val DIVIDENDS = "div"

    /** Yields above this are data errors in practice; such a yield is shown as unknown. */
    const val MAX_YIELD = 0.25

    fun check(type: AssetType, h: PriceHistory, m: Metrics?, d: DividendStats?): Issue? =
        check(type, MetricsCalculator.toMonthEnds(h.monthly), m, d)

    /** [months] are month-end total-return closes, oldest first. */
    fun check(type: AssetType, months: List<PricePoint>, m: Metrics?, d: DividendStats?): Issue? {
        val c = months.map { it.close }
        val fund = type == AssetType.ETF || type == AssetType.COMMODITY
        for (i in 1 until c.size) {
            val prev = c[i - 1]
            val cur = c[i]
            if (prev <= 0 || cur <= 0) continue
            val r = cur / prev
            val next = c.getOrNull(i + 1)?.takeIf { it > 0 }?.let { it / cur }
            when {
                // Funds hold many things at once; a third or three times the value in a month doesn't happen.
                fund && (r > 3 || r < 1.0 / 3) -> return Issue(JUMP, months[i].epochDay)
                // A share that isn't a penny stock doesn't quadruple in a month.
                type == AssetType.STOCK && r > 4 && prev >= 1 -> return Issue(JUMP, months[i].epochDay)
                // Up 4x then down 60 % (or the mirror image) is a bad price, not a market.
                type == AssetType.STOCK && next != null && ((r > 4 && next < 0.4) || (r < 0.2 && next > 2.5)) ->
                    return Issue(SPIKE, months[i].epochDay)
            }
        }
        if (m != null && d != null && type != AssetType.CRYPTO) {
            val pg = d.priceGrowth
            if (pg != null) {
                val y = (d.yield ?: 0.0).coerceIn(0.0, MAX_YIELD)
                if (m.cagr - pg > maxOf(2 * y + 0.05, 0.15)) return Issue(DIVIDENDS)
            }
        }
        return null
    }

    private fun monthName(epochDay: Long): String {
        val d = LocalDate.ofEpochDay(epochDay)
        return d.month.getDisplayName(java.time.format.TextStyle.FULL, com.vibestocks.core.Lang.locale) + " " + d.year
    }
}
