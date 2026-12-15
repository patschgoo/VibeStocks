package com.vibestocks.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate

/** One asset as the home screen widgets show it: everything is worked out once, so a widget only draws. */
@Serializable
data class WidgetItem(
    @SerialName("s") val symbol: String,
    @SerialName("n") val name: String,
    @SerialName("t") val type: AssetType = AssetType.STOCK,
    /** Latest traded price per share in [currency]. */
    @SerialName("p") val price: Double? = null,
    @SerialName("c") val currency: String? = null,
    /** 0..100, or null when the asset isn't scored (too short, or the prices look wrong). */
    @SerialName("sc") val score: Int? = null,
    /** Change since the last close of last year (fraction), dividends included; null early in January or without data. */
    @SerialName("ty") val thisYear: Double? = null,
    /** Growth per year over the whole history, shown when [thisYear] is unknown. */
    @SerialName("g") val perYear: Double? = null,
    @SerialName("y") val years: Double? = null,
    /** The last 13 month-end closes, oldest first: one year of chart. */
    @SerialName("sp") val spark: List<Double> = emptyList(),
    /** Next results date (epoch day), if known and not past. */
    @SerialName("ed") val earnings: Long? = null,
)

/** What all widgets show, rebuilt after the nightly list arrives or the watchlist changes. */
@Serializable
data class WidgetSnapshot(
    /** When this was built, epoch milliseconds. */
    @SerialName("b") val built: Long,
    /** Epoch day of the closing prices, or null if unknown. */
    @SerialName("pd") val pricesDay: Long? = null,
    /** Watchlist, best score first. */
    @SerialName("w") val watch: List<WidgetItem> = emptyList(),
    /** Assets chosen for single-asset widgets that aren't on the watchlist. */
    @SerialName("x") val extra: List<WidgetItem> = emptyList(),
    /** Today's pick from the top of the ranking. */
    @SerialName("pk") val pick: WidgetItem? = null,
    /** Epoch day the pick is for. */
    @SerialName("pkd") val pickDay: Long? = null,
) {
    fun find(symbol: String): WidgetItem? =
        watch.firstOrNull { it.symbol == symbol } ?: extra.firstOrNull { it.symbol == symbol } ?: pick?.takeIf { it.symbol == symbol }
}

object Widgets {
    /** How many of the best-scored assets the pick of the day comes from. */
    const val PICK_POOL = 100
    /** Results tags show for dates up to this many days ahead (same as in the app). */
    const val RESULTS_AHEAD_DAYS = 56
    private const val CASH_LIKE_VOL = 0.03

    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    fun encode(s: WidgetSnapshot): String = json.encodeToString(WidgetSnapshot.serializer(), s)
    fun decode(text: String): WidgetSnapshot = json.decodeFromString(WidgetSnapshot.serializer(), text)

    /**
     * Change from the last month-end close of last year to the latest close, from month-end points.
     * Null when last December is missing or nothing came after it yet.
     */
    fun thisYear(months: List<PricePoint>, today: LocalDate = LocalDate.now()): Double? {
        val sorted = months.filter { it.close > 0 && it.close.isFinite() }.sortedBy { it.epochDay }
        val base = sorted.lastOrNull { LocalDate.ofEpochDay(it.epochDay).year < today.year } ?: return null
        val d = LocalDate.ofEpochDay(base.epochDay)
        if (d.year != today.year - 1 || d.monthValue != 12) return null
        val last = sorted.last()
        if (last.epochDay <= base.epochDay) return null
        return last.close / base.close - 1
    }

    /** The widget view of a row of the nightly list. */
    fun item(r: RankedAsset, today: LocalDate = LocalDate.now()): WidgetItem {
        val m = r.fullMetrics(today)
        val ok = r.checked().issue == null
        return WidgetItem(
            symbol = r.symbol,
            name = r.name,
            type = r.assetType,
            price = r.price,
            currency = r.currency,
            score = if (ok) m?.let { Scoring.score(it).total.toInt() } else null,
            thisYear = thisYear(Quarters.monthsFromSpark(r.sparkStart, r.spark), today),
            perYear = m?.cagr?.takeIf { ok },
            years = m?.years,
            spark = r.spark.takeLast(13),
            earnings = r.earnings?.takeIf { it >= today.toEpochDay() },
        )
    }

    /** The widget view of an asset with a full price history (your own assets, or ones not in the nightly list). */
    fun item(asset: Asset, h: PriceHistory, today: LocalDate = LocalDate.now()): WidgetItem {
        val months = h.monthly.filter { it.close > 0 && it.close.isFinite() }.sortedBy { it.epochDay }
        val m = MetricsCalculator.compute(h, today)
        return WidgetItem(
            symbol = asset.symbol,
            name = asset.name,
            type = asset.type,
            price = months.lastOrNull()?.shownPrice,
            currency = h.currency,
            score = m?.takeIf { it.years >= 2 }?.let { Scoring.score(it).total.toInt() },
            thisYear = thisYear(months, today),
            perYear = m?.cagr,
            years = m?.years,
            spark = months.takeLast(13).map { it.close },
        )
    }

    /**
     * The assets the pick of the day comes from: the [PICK_POOL] best scores among those with at least
     * [minYears] of history, leaving out currencies, cash-like funds and rows whose prices look wrong.
     */
    fun pickPool(assets: List<RankedAsset>, today: LocalDate = LocalDate.now(), minYears: Double = 5.0): List<RankedAsset> =
        assets.asSequence()
            .filter { it.assetType != AssetType.CURRENCY }
            .mapNotNull { r ->
                val m = r.fullMetrics(today) ?: return@mapNotNull null
                if (m.years < minYears || m.volatility < CASH_LIKE_VOL || r.checked().issue != null) return@mapNotNull null
                r to Scoring.score(m).total
            }
            .sortedWith(compareByDescending<Pair<RankedAsset, Double>> { it.second }.thenBy { it.first.symbol })
            .take(PICK_POOL)
            .map { it.first }
            .toList()

    /** One of [pool] for [epochDay]: the same all day, a different one the next day, spread over the whole pool. */
    fun <T> pickOfDay(pool: List<T>, epochDay: Long): T? {
        if (pool.isEmpty()) return null
        return pool[Math.floorMod(epochDay * 37, pool.size.toLong()).toInt()]
    }
}
