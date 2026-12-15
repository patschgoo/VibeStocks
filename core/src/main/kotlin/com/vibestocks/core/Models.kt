package com.vibestocks.core

import kotlinx.serialization.Serializable

/**
 * One end-of-day point. [epochDay] = days since 1970-01-01 (UTC).
 * [close] is adjusted for splits and dividends (total return, used for all metrics).
 * [price] is the traded closing price, adjusted for splits only (what trading apps show).
 */
@Serializable
data class PricePoint(val epochDay: Long, val close: Double, val price: Double? = null) {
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
)

enum class AssetType { STOCK, ETF }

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
)

object BrokerRules {
    fun segment(a: Asset): Segment = when (a.type) {
        AssetType.ETF -> if (a.isin?.startsWith("US") == true) Segment.ETF_US else Segment.ETF_UCITS
        AssetType.STOCK -> if (a.region == "US") Segment.STOCK_US else Segment.STOCK_EU
    }

    /** Whether [a] is (probably) tradable at [b]: explicit per-asset list wins, otherwise segment rules. */
    fun offers(b: Broker, a: Asset): Boolean =
        if (a.brokers.isNotEmpty()) b.id in a.brokers else segment(a) in b.covers

    fun brokersFor(a: Asset, all: List<Broker>): List<Broker> = all.filter { offers(it, a) }
}

@Serializable
data class Universe(val brokers: List<Broker>, val assets: List<Asset>)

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
