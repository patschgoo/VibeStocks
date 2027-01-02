package com.vibestocks.core

import kotlinx.serialization.Serializable

/**
 * One end-of-day point. [epochDay] = days since 1970-01-01 (UTC).
 * [close] is adjusted for splits and dividends (total return, used for all metrics).
 * [price] is the traded closing price, adjusted for splits only (what trading apps show).
 */
@Serializable
data class PricePoint(
    val epochDay: Long,
    val close: Double,
    val price: Double? = null,
    /** Shares traded in this bar (a day or a month); null when Yahoo doesn't say or it was saved before Dec 2026. */
    val volume: Double? = null,
) {
    val shownPrice: Double get() = price ?: close
}

/** One cash dividend per share, in the listing's currency, adjusted for splits like [PricePoint.price]. */
@Serializable
data class Dividend(val epochDay: Long, val amount: Double)

@Serializable
data class PriceHistory(
    val symbol: String,
    val currency: String?,
    val name: String?,
    /** Monthly adjusted closes over the full available history. */
    val monthly: List<PricePoint>,
    /** Daily adjusted closes over a shorter recent window (used for daily stats). */
    val daily: List<PricePoint>,
    /** Cash dividends, oldest first. Null = saved by a version that didn't fetch them yet. */
    val dividends: List<Dividend>? = null,
    /** The day of the last trade, when known. */
    val lastTradeDay: Long? = null,
)

/**
 * What an asset is. COMMODITY = an exchange-traded commodity (ETC) such as physical gold; CRYPTO = a coin
 * priced in euros (BTC-EUR); CURRENCY = a foreign currency priced in euros (USDEUR=X), i.e. holding dollars.
 */
enum class AssetType { STOCK, ETF, COMMODITY, CRYPTO, CURRENCY }

/** An entry of the asset universe, as curated in assets.json or added by the user. */
@Serializable
data class Asset(
    /** Yahoo Finance symbol, e.g. "AAPL", "SAP.DE", "EUNL.DE". */
    val symbol: String,
    val name: String,
    val isin: String? = null,
    val type: AssetType = AssetType.STOCK,
    /**
     * Broker ids where this asset is tradable. Empty = decided by each broker's [Broker.covers] rules.
     */
    val brokers: List<String> = emptyList(),
    val region: String? = null,
    val custom: Boolean = false,
)

/** Broad market segments used to estimate what a broker offers. */
enum class Segment { STOCK_US, STOCK_EU, ETF_UCITS, ETF_US }

@Serializable
data class Broker(
    val id: String,
    val name: String,
    val note: String? = null,
    /** Segments this broker generally offers. */
    val covers: List<Segment> = emptyList(),
    /** True if the broker offers only a selection within its segments (e.g. a few hundred ETFs). */
    val partial: Boolean = false,
    val region: String? = null,
    /** What the broker charges; null = not looked up. */
    val fees: BrokerFees? = null,
    /** The broker has shut down: kept in the list, greyed out, for people with an old account. */
    val closed: Boolean = false,
)

/**
 * A broker's price list for a buy order of a German/EU stock or ETF on its default exchange,
 * kept by hand in assets.json (see [Universe.feesChecked]). Spreads and currency exchange come on top.
 */
@Serializable
data class BrokerFees(
    /** Shown as is, e.g. "4.90 € + 0.25 %, min 9.90 €". */
    val order: String,
    /** Savings plan fee as shown, e.g. "Free", "1.5 %", "No plans". */
    val plan: String,
    val custody: String = "Free",
    /** The main catch, e.g. "2 € if you pick the exchange yourself". */
    val note: String? = null,
    val fixed: Double = 0.0,
    /** Percent of the order value (0.25 = 0.25 %). */
    val pct: Double = 0.0,
    val min: Double? = null,
    val max: Double? = null,
    /** A different flat fee for orders below [smallBelow], e.g. 1 € under 500 €. */
    val smallFee: Double? = null,
    val smallBelow: Double? = null,
    /** Stepped price lists (fee up to each order value, ascending; the last may have no limit). Wins over the rest. */
    val steps: List<FeeStep> = emptyList(),
    /** "$" for US brokers; everything else is in euros. */
    val currency: String = "€",
) {
    /** The fee for one order of [amount] (in the fee's currency). */
    fun orderCost(amount: Double): Double {
        if (steps.isNotEmpty()) return (steps.firstOrNull { it.upTo == null || amount <= it.upTo } ?: steps.last()).fee
        if (smallBelow != null && smallFee != null && amount < smallBelow) return smallFee
        var f = fixed + pct / 100 * amount
        if (min != null) f = maxOf(f, min)
        if (max != null) f = minOf(f, max)
        return f
    }
}

@Serializable
data class FeeStep(val upTo: Double? = null, val fee: Double)

object BrokerRules {
    fun segment(a: Asset): Segment = when (a.type) {
        AssetType.ETF -> if (a.isin?.startsWith("US") == true) Segment.ETF_US else Segment.ETF_UCITS
        AssetType.STOCK -> if (a.region == "US") Segment.STOCK_US else Segment.STOCK_EU
        // ETCs trade on Xetra like funds; coins and currencies carry their broker list by hand.
        AssetType.COMMODITY -> Segment.ETF_UCITS
        AssetType.CRYPTO, AssetType.CURRENCY -> Segment.STOCK_EU
    }

    /** Whether [a] is (probably) tradable at [b]: explicit per-asset list wins, otherwise segment rules. */
    fun offers(b: Broker, a: Asset): Boolean =
        if (a.brokers.isNotEmpty()) b.id in a.brokers else segment(a) in b.covers

    fun brokersFor(a: Asset, all: List<Broker>): List<Broker> = all.filter { offers(it, a) }

    /** Open brokers with known fees, cheapest order of [amount] first (ties by name); then the rest, closed ones last. */
    fun byCost(all: List<Broker>, amount: Double): List<Broker> =
        all.sortedWith(
            compareBy<Broker>({ it.closed }, { it.fees == null }, { it.fees?.orderCost(amount) ?: 0.0 }, { it.name.lowercase() }),
        )
}

@Serializable
data class Universe(
    val brokers: List<Broker>,
    val assets: List<Asset>,
    /** When the broker fees were last checked, e.g. "2026-12-15". */
    val feesChecked: String? = null,
)

data class YearReturn(val year: Int, val returnPct: Double, val partial: Boolean)

/** Everything computed from one [PriceHistory]. Percentages are fractions (0.07 = 7 %). */
data class Metrics(
    val years: Double,
    val cagr: Double,
    val totalReturn: Double,
    val yearReturns: List<YearReturn>,
    /** Share of full calendar years with a positive return. */
    val positiveYears: Double,
    val fullYears: Int,
    val positiveMonths: Double,
    /** Share of positive days within the daily window, or null if no daily data. */
    val positiveDays: Double?,
    /** Share of rolling 5-year windows with a positive total return, null if < 5 years history. */
    val positive5y: Double?,
    /** Worst annualized return over any 5-year window, null if < 5 years history. */
    val worst5yCagr: Double?,
    /** Worst peak-to-trough fall on monthly closes, as a negative fraction. */
    val maxDrawdown: Double,
    /** Longest time under a previous high, in months (peak to full recovery). */
    val longestRecoveryMonths: Int,
    /** True if the asset is currently still below its previous high in the longest stretch. */
    val stillRecovering: Boolean,
    val currentDrawdown: Double,
    /** R² of a straight-line fit to log(price): 1.0 = perfectly steady exponential growth. */
    val trendR2: Double,
    /** Annualized volatility from monthly returns. */
    val volatility: Double,
    /** Losing calendar quarters among the last 12 finished ones, or null without 3 clean years; see [Quarters]. */
    val lostQuarters: Int? = null,
    /** Finished calendar quarters in a row, up to the newest, that ended higher. */
    val upQuarterStreak: Int = 0,
)

data class ScoreBreakdown(
    val total: Double,
    val growth: Double,
    val steadiness: Double,
    val positiveYears: Double,
    val positive5y: Double,
    val positiveMonths: Double,
    val drawdown: Double,
)
