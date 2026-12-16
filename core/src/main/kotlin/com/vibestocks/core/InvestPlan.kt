package com.vibestocks.core

import java.util.Random
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sqrt

/**
 * The "help me invest" profile on the Plan tab: from an amount, a time span, a style and a goal it builds a
 * ready mix of funds plus calm-to-risky alternatives, each with a rough range of what the money could become.
 *
 * Outcomes are deliberately sober: every share holding is assumed to earn a normal stock-market return
 * ([Kind.SHARES], about 8 % a year) with its OWN past yearly swing. A big swing therefore drags the typical
 * result down (volatility drag) instead of repeating a lucky past, which would make single shares look
 * absurdly good. Cash-like funds and bonds get their own lower returns. Not a forecast and not advice.
 */
object InvestPlan {
    const val CASH = "XEON.DE"
    const val INFLATION_BONDS = "IBCI.DE"
    const val WORLD = "EUNL.DE"
    const val TECH = "SXRV.DE"
    const val DIVIDEND = "ISPA.DE"

    enum class Style(val label: String, val short: String, val about: String) {
        SAFE(tx("Safe-ish"), tx("Safe"), tx("Mostly cash-like funds and bonds, with a small slice of shares. Calm, but grows slowly.")),
        BALANCED(tx("Balanced"), tx("Balanced"), tx("Mostly a world ETF, with bonds and cash as a cushion. Dips, but usually not deep.")),
        GROWTH(tx("Long-term growth"), tx("Growth"), tx("Shares only: a world ETF plus some tech. Can fall by a third or more along the way.")),
        RISKY(tx("Risky"), tx("Risky"), tx("Shares only, including one single company. Can lose half or more, and a single company can go to zero.")),
    }

    enum class Goal(val label: String, val short: String, val about: String) {
        GROW(tx("Grow my money"), tx("Grow"), tx("Let it grow and leave it alone.")),
        SAVE(tx("Save for something"), tx("Save up"), tx("For something you'll buy later. Money you need soon should stay calm.")),
        INCOME(tx("Extra income"), tx("Income"), tx("Uses a world fund that pays out dividends instead of the plain world ETF.")),
        INFLATION(tx("Beat inflation"), tx("Inflation"), tx("Puts more of the calm part into inflation-linked bonds.")),
    }

    /** What a holding is, with the yearly return assumed for it. */
    enum class Kind(val expected: Double) { CASH(0.02), BONDS(0.025), SHARES(0.08) }

    data class Part(val symbol: String, val kind: Kind, val weight: Double)

    data class Profile(val amount: Double, val monthly: Boolean, val years: Int, val style: Style, val goal: Goal) {
        val months: Int get() = years * 12
        val paid: Double get() = if (monthly) amount * months else amount
    }

    data class Outcome(
        val paid: Double,
        /** 1 in 10 results end lower than this. */
        val bad: Double,
        /** The middle result. */
        val typical: Double,
        /** 1 in 10 results end higher than this. */
        val good: Double,
        /** Share of results that end below the money paid in, 0..1. */
        val lossChance: Double,
    )

    /** One step of the calm-to-risky ladder shown under the mix. */
    data class Way(val level: Int, val title: String, val symbol: String, val kind: Kind, val warning: String)

    /** The ready mix for a profile. [share] is the single company used by the risky mix (null leaves it out). */
    fun mix(style: Style, goal: Goal, share: String? = null): List<Part> {
        val world = if (goal == Goal.INCOME) DIVIDEND else WORLD
        val parts = when (style) {
            Style.SAFE -> if (goal == Goal.INFLATION) {
                listOf(Part(INFLATION_BONDS, Kind.BONDS, 0.6), Part(CASH, Kind.CASH, 0.3), Part(world, Kind.SHARES, 0.1))
            } else {
                listOf(Part(CASH, Kind.CASH, 0.6), Part(INFLATION_BONDS, Kind.BONDS, 0.3), Part(world, Kind.SHARES, 0.1))
            }
            Style.BALANCED -> if (goal == Goal.INFLATION) {
                listOf(Part(world, Kind.SHARES, 0.6), Part(INFLATION_BONDS, Kind.BONDS, 0.4))
            } else {
                listOf(Part(world, Kind.SHARES, 0.6), Part(INFLATION_BONDS, Kind.BONDS, 0.3), Part(CASH, Kind.CASH, 0.1))
            }
            Style.GROWTH -> listOf(Part(world, Kind.SHARES, 0.8), Part(TECH, Kind.SHARES, 0.2))
            Style.RISKY -> if (share != null) {
                listOf(Part(world, Kind.SHARES, 0.5), Part(TECH, Kind.SHARES, 0.3), Part(share, Kind.SHARES, 0.2))
            } else {
                listOf(Part(world, Kind.SHARES, 0.5), Part(TECH, Kind.SHARES, 0.5))
            }
        }
        return parts
    }

    /** The four alternatives, calm to risky. [share] is the single company shown as the risky step. */
    fun ways(goal: Goal, share: String?): List<Way> = listOfNotNull(
        Way(1, tx("Calm: cash-like ETF"), CASH, Kind.CASH, tx("Grows about like a savings account. After inflation it may barely grow.")),
        if (goal == Goal.INCOME) {
            Way(2, tx("Steady: world dividend ETF"), DIVIDEND, Kind.SHARES, tx("Not truly safe: it fell about a third in 2020. Safer only if you can wait a bad year out."))
        } else {
            Way(2, tx("Steady: whole world"), WORLD, Kind.SHARES, tx("Not truly safe: world ETFs fell about 50 % in 2008–09, before this fund's data starts. Safer only if you can wait it out."))
        },
        Way(3, tx("Growth: tech-heavy ETF"), TECH, Kind.SHARES, tx("Few sectors, bigger dips: the Nasdaq 100 fell about 80 % in 2000–02.")),
        share?.let { Way(4, tx("Risky: one company"), it, Kind.SHARES, tx("One company can go to zero. If you do this, spread over many.")) },
    )

    /**
     * Keeps the parts whose yearly swing is known ([vols] by symbol) and scales their weights back up to 100 %.
     */
    fun available(parts: List<Part>, vols: Map<String, Double>): List<Part> {
        val kept = parts.filter { vols[it.symbol] != null }
        val total = kept.sumOf { it.weight }
        return if (total <= 0) emptyList() else kept.map { it.copy(weight = it.weight / total) }
    }

    /** Rough yearly swing of a mix: share holdings move together, cash and bonds on their own. */
    fun mixSwing(parts: List<Part>, vols: Map<String, Double>): Double {
        val shares = parts.filter { it.kind == Kind.SHARES }.sumOf { it.weight * (vols[it.symbol] ?: 0.0) }
        val rest = parts.filter { it.kind != Kind.SHARES }.sumOf { val v = it.weight * (vols[it.symbol] ?: 0.0); v * v }
        return sqrt(shares * shares + rest)
    }

    /**
     * Simulates [paths] monthly paths for [parts] (rebalanced every month) with [vols] as each part's yearly swing.
     * Share holdings share one market shock (they tend to fall together), which keeps the bad case honest.
     * The same inputs always give the same answer ([seed]).
     */
    fun outcome(parts: List<Part>, vols: Map<String, Double>, profile: Profile, paths: Int = 3000, seed: Long = 42L): Outcome? {
        val use = available(parts, vols)
        val months = profile.months
        if (use.isEmpty() || months <= 0 || profile.amount <= 0) return null
        val rnd = Random(seed)
        val drift = DoubleArray(use.size) { i ->
            val v = vols.getValue(use[i].symbol)
            (ln(1 + use[i].kind.expected) - v * v / 2) / 12
        }
        val sd = DoubleArray(use.size) { i -> vols.getValue(use[i].symbol) / sqrt(12.0) }
        val ends = DoubleArray(paths)
        for (p in 0 until paths) {
            var value = if (profile.monthly) 0.0 else profile.amount
            for (m in 0 until months) {
                val market = rnd.nextGaussian()
                var growth = 0.0
                for (i in use.indices) {
                    val z = if (use[i].kind == Kind.SHARES) market else rnd.nextGaussian()
                    growth += use[i].weight * exp(drift[i] + sd[i] * z)
                }
                if (profile.monthly) value += profile.amount
                value *= growth
            }
            ends[p] = value
        }
        ends.sort()
        val paid = profile.paid
        fun at(q: Double) = ends[((paths - 1) * q).toInt()]
        return Outcome(paid, at(0.1), at(0.5), at(0.9), ends.count { it < paid }.toDouble() / paths)
    }

    /** Outcome of putting everything into one asset. */
    fun single(symbol: String, kind: Kind, vol: Double, profile: Profile, paths: Int = 3000): Outcome? =
        outcome(listOf(Part(symbol, kind, 1.0)), mapOf(symbol to vol), profile, paths)
}
