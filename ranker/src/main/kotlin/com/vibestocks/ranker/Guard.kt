package com.vibestocks.ranker

import com.vibestocks.core.Kinds
import com.vibestocks.core.RankedAsset

/** Last checks before tonight's list replaces the published one. Pure functions, tested offline. */
object Guard {
    /** A listing whose latest price is older than this is treated as delisted. */
    const val MAX_PRICE_AGE_DAYS = 62

    /** Tonight's list may not hold fewer assets than this share of the published one. */
    const val MIN_SHARE_OF_PREVIOUS = 0.8

    data class Cleaned(val assets: List<RankedAsset>, val geared: Int, val dead: Int)

    /**
     * Leaves out leveraged, short and knock-out products, judged on every name the asset is known by
     * (the exchange's short name may hide what Yahoo's long name says), and listings with no price for
     * [MAX_PRICE_AGE_DAYS].
     */
    fun clean(assets: List<RankedAsset>, today: Long, otherNames: Map<String, String> = emptyMap()): Cleaned {
        var geared = 0
        var dead = 0
        val kept = assets.filter { a ->
            when {
                Kinds.risk(a.name) != null || otherNames[a.symbol]?.let(Kinds::risk) != null -> { geared++; false }
                a.lastDay != null && today - a.lastDay!! > MAX_PRICE_AGE_DAYS -> { dead++; false }
                else -> true
            }
        }
        return Cleaned(kept, geared, dead)
    }

    /** Why the new list must not replace the published one, or null when it may. */
    fun shrinkProblem(newCount: Int, previousCount: Int?): String? {
        if (previousCount == null || previousCount == 0) return null
        if (newCount >= previousCount * MIN_SHARE_OF_PREVIOUS) return null
        return "Tonight's list has $newCount assets, the published one $previousCount (under ${(MIN_SHARE_OF_PREVIOUS * 100).toInt()} %). Not publishing; the app keeps the old list."
    }

    /** The day of the closing prices most of tonight's refreshed assets end on. */
    fun pricesDay(assets: List<RankedAsset>, today: Long): Long? =
        assets.filter { it.updated == today }.mapNotNull { it.lastDay }
            .groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
}
