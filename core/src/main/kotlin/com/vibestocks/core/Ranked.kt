package com.vibestocks.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import com.vibestocks.core.Ranked.r
import com.vibestocks.core.Ranked.sig
import kotlin.math.roundToLong

/**
 * The big, ready-ranked list: built every night on GitHub (see the ranker module) and downloaded
 * by the app as one small file, so the phone never has to fetch thousands of price histories.
 * Field names are short to keep the file small.
 */
@Serializable
data class RankedFile(
    /** Format version; apps ignore files with a newer version than [Ranked.FORMAT] (see [Ranked.readable]). */
    @SerialName("v") val version: Int = 1,
    /** When the file was built, epoch milliseconds. */
    @SerialName("b") val built: Long,
    /** Epoch day of the closing prices most assets were refreshed with, or null in files from before Dec 2026. */
    @SerialName("pd") val pricesDay: Long? = null,
    /** Euros per one unit of each currency, e.g. "USD" to 0.95. */
    @SerialName("fx") val fx: Map<String, Double> = emptyMap(),
    @SerialName("a") val assets: List<RankedAsset>,
)

@Serializable
data class RankedAsset(
    @SerialName("s") val symbol: String,
    @SerialName("n") val name: String,
    @SerialName("i") val isin: String? = null,
    /** STOCK or ETF only, so app versions that know just those two can still read the file; see [kind]. */
    @SerialName("t") val type: AssetType = AssetType.STOCK,
    /** The real type when it is a newer one (commodity, crypto, currency); older apps ignore this key. */
    @SerialName("kd") val kind: AssetType? = null,
    @SerialName("r") val region: String? = null,
    /** Broker ids if known by hand; empty = broker rules decide; ["-"] = not at the usual German brokers. */
    @SerialName("k") val brokers: List<String> = emptyList(),
    /** Listing currency after minor units are fixed (GBP, not GBp). */
    @SerialName("c") val currency: String? = null,
    /** Latest traded price per share in [currency]. */
    @SerialName("p") val price: Double? = null,
    /** Epoch day of the first point in [spark]. */
    @SerialName("d0") val sparkStart: Long = 0,
    /** Up to 60 month-end total-return closes, oldest first (about one month apart). */
    @SerialName("sp") val spark: List<Double> = emptyList(),
    @SerialName("m") val metrics: RankedMetrics? = null,
    @SerialName("dv") val dividends: RankedDividends? = null,
    /** Epoch day these numbers were last refreshed. */
    @SerialName("u") val updated: Long = 0,
    /** Next results date of a US-listed company (epoch day), from Nasdaq's earnings calendar. */
    @SerialName("ed") val earnings: Long? = null,
    /** Belongs to the slowly refreshed long tail rather than the core list. */
    @SerialName("x") val extended: Boolean = false,
    /** Set when the price history looks wrong (see [DataCheck]); such assets aren't scored or ranked. */
    @SerialName("q") val suspect: String? = null,
    /** Epoch day of the latest price in the history. */
    @SerialName("ld") val lastDay: Long? = null,
    /** Hype check from prices only (run-up, distance above the 10-month average, volume), 0..100; see [Hype]. */
    @SerialName("hy") val hype: Int? = null,
) {
    val issue: DataCheck.Issue? get() = DataCheck.Issue.decode(suspect)

    /**
     * This row with [suspect] filled in from its own numbers when it was written before the check existed
     * (or carried over from an earlier night): the 5-year mini chart, growth and dividends are enough to
     * spot most broken histories.
     */
    fun checked(): RankedAsset {
        if (suspect != null) return this
        val found = DataCheck.check(assetType, sparkPoints(), metrics?.toMetrics(), dividends?.toStats()) ?: return this
        return copy(suspect = found.encode())
    }

    fun toAsset() = Asset(symbol = symbol, name = name, isin = isin, type = assetType, brokers = brokers, region = region)

    val assetType: AssetType get() = kind ?: type

    companion object {
        /** The "t" value for [type]: a commodity ETC reads as an ETF in old apps, coins and currencies as stocks. */
        fun legacy(type: AssetType) = when (type) {
            AssetType.ETF, AssetType.COMMODITY -> AssetType.ETF
            else -> AssetType.STOCK
        }

        fun kindOf(type: AssetType) = type.takeIf { it != AssetType.STOCK && it != AssetType.ETF }
    }

    /**
     * Numbers for the row: [metrics] plus quarter results worked out from the mini chart's month ends when
     * the file is older than those fields (good for up to about 18 quarters).
     */
    fun fullMetrics(today: java.time.LocalDate = java.time.LocalDate.now()): Metrics? {
        val m = metrics ?: return null
        if (m.qs != null) return m.toMetrics()
        return m.toMetrics(Quarters.stats(Quarters.monthsFromSpark(sparkStart, spark), today))
    }

    /** The mini chart's points, rebuilt from [spark]. */
    fun sparkPoints(): List<PricePoint> = spark.mapIndexed { i, v -> PricePoint(sparkStart + i * 30L, v) }
}

/** The scalar part of [Metrics]; calendar years and daily figures are left out to keep the file small. */
@Serializable
data class RankedMetrics(
    val y: Double,
    val g: Double,
    val tr: Double,
    val py: Double,
    val fy: Int,
    val pm: Double,
    val p5: Double? = null,
    val w5: Double? = null,
    val dd: Double,
    val rec: Int,
    val open: Boolean = false,
    val cd: Double = 0.0,
    val r2: Double,
    val vol: Double,
    /** Losing quarters of the last 12 ([Metrics.lostQuarters]); missing in files from before Dec 2026. */
    val ql: Int? = null,
    /** Quarters up in a row ([Metrics.upQuarterStreak]); null in files from before Dec 2026. */
    val qs: Int? = null,
) {
    /** [fallback] fills the quarter numbers for rows written before the file carried them. */
    fun toMetrics(fallback: Quarters.Stats? = null) = Metrics(
        years = y, cagr = g, totalReturn = tr, yearReturns = emptyList(), positiveYears = py, fullYears = fy,
        positiveMonths = pm, positiveDays = null, positive5y = p5, worst5yCagr = w5, maxDrawdown = dd,
        longestRecoveryMonths = rec, stillRecovering = open, currentDrawdown = cd, trendR2 = r2, volatility = vol,
        lostQuarters = if (qs != null) ql else fallback?.lostRecent,
        upQuarterStreak = qs ?: fallback?.upStreak ?: 0,
    )

    companion object {
        fun of(m: Metrics) = RankedMetrics(
            y = r(m.years), g = r(m.cagr), tr = r(m.totalReturn), py = r(m.positiveYears), fy = m.fullYears,
            pm = r(m.positiveMonths), p5 = m.positive5y?.let(::r), w5 = m.worst5yCagr?.let(::r), dd = r(m.maxDrawdown),
            rec = m.longestRecoveryMonths, open = m.stillRecovering, cd = r(m.currentDrawdown), r2 = r(m.trendR2), vol = r(m.volatility),
            ql = m.lostQuarters, qs = m.upQuarterStreak,
        )
    }
}

@Serializable
data class RankedDividends(
    val y: Double? = null,
    val l: Double,
    val n: Int,
    val g: Double? = null,
    val ry: Int = 0,
    val pg: Double? = null,
) {
    fun toStats() = DividendStats(yield = y?.takeIf { it <= DataCheck.MAX_YIELD }, last12m = l, paymentsPerYear = n, yearly = emptyList(), growth = g, raisedYears = ry, priceGrowth = pg)

    companion object {
        fun of(d: DividendStats) = RankedDividends(d.yield?.let(::r), sig(d.last12m), d.paymentsPerYear, d.growth?.let(::r), d.raisedYears, d.priceGrowth?.let(::r))
    }
}

object Ranked {
    /** Highest file format this code reads. Raise it only for changes old apps would misread. */
    const val FORMAT = 1

    /** A file this app can show: not from a newer format. */
    fun readable(f: RankedFile) = f.version <= FORMAT

    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false; encodeDefaults = false; coerceInputValues = true }

    fun encode(f: RankedFile): String = json.encodeToString(RankedFile.serializer(), f)
    fun decode(text: String): RankedFile = json.decodeFromString(RankedFile.serializer(), text)

    /** Summarizes one downloaded history; null when it has no usable prices. */
    fun summarize(
        asset: Asset,
        h: PriceHistory,
        today: Long,
        extended: Boolean = false,
    ): RankedAsset? {
        val months = MetricsCalculator.toMonthEnds(h.monthly)
        if (months.isEmpty()) return null
        val m = MetricsCalculator.compute(h)
        val d = runCatching { Dividends.compute(h) }.getOrNull()
        val spark = months.takeLast(60)
        val last = h.monthly.maxByOrNull { it.epochDay }
        return RankedAsset(
            symbol = asset.symbol,
            name = asset.name,
            isin = asset.isin,
            type = RankedAsset.legacy(asset.type),
            kind = RankedAsset.kindOf(asset.type),
            region = asset.region,
            brokers = asset.brokers,
            currency = h.currency,
            price = last?.shownPrice?.let(::sig),
            sparkStart = spark.first().epochDay,
            spark = spark.map { sig(it.close) },
            metrics = m?.let(RankedMetrics::of),
            dividends = d?.let(RankedDividends::of),
            updated = today,
            extended = extended,
            suspect = DataCheck.check(asset.type, months, m, d)?.encode(),
            lastDay = last?.let { priceDay(it.epochDay, h.lastTradeDay) },
            hype = if (asset.type == AssetType.CURRENCY) null else Hype.fromPrices(h.monthly)?.percent,
        )
    }

    /**
     * The day a history's last price is from. A finished month's bar is dated the 1st but holds the month's last
     * close, so until the new month trades the last trade within that month is the real day.
     */
    fun priceDay(lastBar: Long, lastTrade: Long?): Long {
        fun month(d: Long) = java.time.YearMonth.from(java.time.LocalDate.ofEpochDay(d))
        return if (lastTrade != null && lastTrade > lastBar && month(lastTrade) == month(lastBar)) lastTrade else lastBar
    }

    /** Four decimals: plenty for percentages kept as fractions. */
    fun r(v: Double): Double = if (v.isFinite()) (v * 10_000).roundToLong() / 10_000.0 else 0.0

    /** Five significant digits: plenty for a price or a chart point. */
    fun sig(v: Double): Double {
        if (v == 0.0 || !v.isFinite()) return 0.0
        return java.math.BigDecimal(v).round(java.math.MathContext(5)).toDouble()
    }
}
