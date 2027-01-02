package com.vibestocks.app.ui

import com.vibestocks.core.txf
import com.vibestocks.core.tx
import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.vibestocks.app.data.AppRelease
import com.vibestocks.app.data.AppUpdate
import com.vibestocks.app.data.Repository
import com.vibestocks.core.Asset
import com.vibestocks.app.data.YahooClient
import com.vibestocks.core.Headline
import com.vibestocks.core.Insights
import com.vibestocks.core.AssetType
import com.vibestocks.core.Broker
import com.vibestocks.core.BrokerRules
import com.vibestocks.core.Clones
import com.vibestocks.core.DataCheck
import com.vibestocks.core.YahooParser
import com.vibestocks.core.DividendStats
import com.vibestocks.core.Dividends
import com.vibestocks.core.Metrics
import com.vibestocks.core.MetricsCalculator
import com.vibestocks.core.PriceHistory
import com.vibestocks.core.PricePoint
import com.vibestocks.core.RankedAsset
import com.vibestocks.core.RankedFile
import com.vibestocks.core.ScoreBreakdown
import com.vibestocks.core.Scoring
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

data class Row(
    val asset: Asset,
    val history: PriceHistory? = null,
    val metrics: Metrics? = null,
    val score: ScoreBreakdown? = null,
    val error: String? = null,
    val loading: Boolean = true,
    /** Under two years of data: shown, but not scored yet. */
    val tooShort: Boolean = false,
    /** When the download failed and saved prices are shown instead: the time they were saved. */
    val staleSince: Long? = null,
    /** Dividend figures, or null while unknown (e.g. prices saved by an older version). */
    val dividends: DividendStats? = null,
    /** This asset's line in the big ranked list from GitHub, or null if it isn't in it. */
    val summary: RankedAsset? = null,
    /** Why the full price history of a big-list asset couldn't be loaded, or null. */
    val fullError: String? = null,
    /** Why the prices look wrong (see [DataCheck]), or null. Such rows aren't scored or ranked, only found by search. */
    val issue: DataCheck.Issue? = null,
) {
    /** Paid a dividend in the last 12 months. */
    val pays: Boolean get() = dividends?.pays == true

    /** Points for the mini chart: the full history once loaded, else the ranked list's 5 years. */
    val spark: List<PricePoint> by lazy { history?.monthly ?: summary?.sparkPoints().orEmpty() }

    /** Finished calendar quarters, oldest first, from the full history or else the ranked list's month ends. */
    val quarters: List<com.vibestocks.core.Quarters.Quarter> by lazy {
        history?.monthly?.let { com.vibestocks.core.Quarters.quarters(it) }
            ?: summary?.let { com.vibestocks.core.Quarters.quarters(com.vibestocks.core.Quarters.monthsFromSpark(it.sparkStart, it.spark)) }
            ?: emptyList()
    }

    /** Latest traded price per share in [currency]. */
    val price: Double? by lazy { history?.monthly?.maxByOrNull { it.epochDay }?.shownPrice ?: summary?.price }

    val currency: String? get() = history?.currency ?: summary?.currency

    /**
     * Hype check from prices alone (0..100), for the list's tags: the nightly list's number while it is fresh
     * (refreshed in the last 10 days), else worked out from the full history. Currencies get none.
     */
    val hype: Int? by lazy {
        if (asset.type == AssetType.CURRENCY) return@lazy null
        val today = java.time.LocalDate.now().toEpochDay()
        summary?.hype?.takeIf { summary.updated >= today - 10 } ?: history?.monthly?.let { com.vibestocks.core.Hype.fromPrices(it)?.percent }
    }

    companion object {
        /** A row straight from the big ranked list: numbers ready, full history loaded on demand. */
        fun of(r: RankedAsset): Row {
            val m = r.fullMetrics()
            // Rows from a list written before the check get it here, from their own numbers.
            val issue = r.checked().issue
            return Row(
                asset = r.toAsset(), metrics = m, score = if (issue == null) m?.let(Scoring::score) else null, loading = false,
                tooShort = m == null, dividends = r.dividends?.toStats(), summary = r, issue = issue,
            )
        }
    }
}

/** A short message with an Undo action, shown at the bottom of the screen. */
data class Notice(val id: Long, val text: String, val undo: Undo)

sealed interface Undo {
    data class Added(val symbol: String) : Undo
    data class Removed(val row: Row) : Undo
}

enum class SortKey(val label: String) {
    SCORE(tx("Score")),
    CAGR(tx("Growth / yr")),
    POS_YEARS(tx("% years up")),
    POS_5Y(tx("% 5-year spans up")),
    POS_MONTHS(tx("% months up")),
    STEADY(tx("How steady")),
    DRAWDOWN(tx("Shallowest fall")),
    RECOVERY(tx("Fastest recovery")),
    HISTORY(tx("Longest history")),
    DIV_YIELD(tx("Dividend yield")),
    DIV_GROWTH(tx("Dividend growth")),
    QUARTER_STREAK(tx("Quarters up in a row")),
    ;

    val dividend: Boolean get() = this == DIV_YIELD || this == DIV_GROWTH
}

/** Ready-made lists: one tap answers "what is steady?" without setting filters. */
enum class Preset(val label: String, val sub: String) {
    NEVER_LOST_QUARTER(tx("Never lost a quarter"), tx("Up in each of the last 12 quarters")),
    NEVER_LOST_5Y(tx("Never lost over 5 years"), tx("Every 5-year period ended higher")),
    SMOOTHEST(tx("Smoothest ride"), tx("Closest to a straight line upward")),
    BOUNCE_BACK(tx("Quick to bounce back"), tx("Recovered from every drop within 2 years")),
    SHALLOW(tx("Shallow dips"), tx("Never fell more than 25 %")),
    STEADY_DIVIDEND(tx("Steady dividend payers"), tx("Paid more each year for 10+ years in a row")),
    HIGH_DIVIDEND(tx("High dividends"), tx("Pay out 3 % or more of the price each year")),
    LONGEST_STREAK(tx("Longest winning streaks"), tx("Most quarters up in a row, longest first")),
}

/** Type chips; names match [com.vibestocks.core.AssetType]. "All" holds every type, mixed by score. */
enum class TypeFilter(val label: String) { ALL(tx("All")), STOCK(tx("Stocks")), ETF("ETFs"), COMMODITY(tx("Commodities")), CRYPTO(tx("Crypto")), CURRENCY(tx("Currencies")) }

/** A filter that can keep a search hit out of the ranking. The history filter isn't one: a search ignores it. */
enum class Blocker { COLLECTION, TYPE, BROKER, WATCHLIST, PRICE, HYPE, ONE_PER_INDEX }

/** A search hit that filters keep out of the list, and which ones. */
data class HiddenHit(val row: Row, val by: List<Blocker>)

data class UiState(
    val brokers: List<Broker> = emptyList(),
    /** When the broker fees in assets.json were last checked, e.g. "2026-12-15". */
    val feesChecked: String? = null,
    val rows: List<Row> = emptyList(),
    val sort: SortKey = DEFAULT_SORT,
    val type: TypeFilter = TypeFilter.ALL,
    /** Next results date (epoch day) per symbol, from the nightly list or a saved Yahoo answer. */
    val earnings: Map<String, Long> = emptyMap(),
    /** Broker id, or null for any broker. */
    val broker: String? = null,
    val query: String = "",
    val watchlist: Set<String> = emptySet(),
    val watchOnly: Boolean = false,
    /** Hide assets with less history than this many years. */
    val minYears: Int = DEFAULT_MIN_YEARS,
    val refreshing: Boolean = false,
    /** Ready-made list shown in the ranking, or null for everything. */
    val collection: Preset? = null,
    /** Symbols picked for the Compare screen (up to [MAX_COMPARE]). */
    val compare: List<String> = emptyList(),
    /** Message with Undo after adding or removing an asset, or null. */
    val notice: Notice? = null,
    /** A newer version on the Releases page, or null. */
    val newVersion: AppRelease? = null,
    /** This app's version, e.g. "0.1.19". */
    val appVersion: String = "",
    val updateChecked: Boolean = false,
    /** A check for a new version is running (spinner in Settings). */
    val updateChecking: Boolean = false,
    /** When the last check finished, in epoch milliseconds, or null before the first one. */
    val updateCheckedAt: Long? = null,
    /** Why the last check failed, or null. */
    val checkError: String? = null,
    val updating: Boolean = false,
    /** Why the last install failed, in plain words, or null; offers the browser download. */
    val updateError: String? = null,
    /** Highest price per share in euros, or null for any price. */
    val maxPrice: Double? = null,
    /** Euros per unit of each currency, from the ranked list. */
    val fx: Map<String, Double> = emptyMap(),
    /** When GitHub built the big ranked list on show, or null without one. */
    val rankingBuilt: Long? = null,
    /** How many assets the big ranked list holds. */
    val rankingSize: Int = 0,
    /** The "savings plans buy fractions" hint was dismissed with Got it. */
    val fractionHintSeen: Boolean = false,
    /** Day of the closing prices in the big ranked list, or null if the file doesn't say. */
    val pricesDay: Long? = null,
    /** Show only the best fund per index (and each company once). */
    val onePerIndex: Boolean = false,
    /** Leave out rows whose hype check (prices only) is high; set in Filters. */
    val hideHyped: Boolean = false,
    /** "Never lost a quarter" also lists money-market and short-bond funds that hardly move. */
    val showCashLike: Boolean = false,
) {
    /** Hardly moves (yearly swing under 3 %): money-market and short-bond funds, which never lose a quarter by standing still. */
    fun cashLike(r: Row): Boolean = (r.metrics?.volatility ?: 1.0) < CASH_LIKE_VOL

    /** Cash-like funds that "Never lost a quarter" leaves out, with the current history filter. */
    val cashLikeLeftOut: Int
        get() = if (showCashLike) 0 else rows.count {
            it.score != null && it.metrics!!.lostQuarters == 0 && cashLike(it) && it.metrics.years >= minYears
        }

    /** Price per share in euros, or null when the price or its exchange rate is unknown. */
    fun priceEur(r: Row): Double? {
        val p = r.price ?: return null
        val cur = r.currency ?: return null
        return if (cur == "EUR") p else fx[cur]?.let { p * it }
    }

    /** Symbols that belong to [c], judged on all loaded assets. */
    fun members(c: Preset): Set<String> {
        val ok = rows.filter { it.score != null }
        val picked = when (c) {
            Preset.NEVER_LOST_QUARTER -> ok.filter { it.metrics!!.lostQuarters == 0 && (showCashLike || !cashLike(it)) }
            Preset.LONGEST_STREAK -> ok.filter { it.metrics!!.upQuarterStreak >= MIN_STREAK && !cashLike(it) }
            Preset.NEVER_LOST_5Y -> ok.filter { (it.metrics!!.positive5y ?: 0.0) >= 0.999 }
            Preset.SMOOTHEST -> ok.filter { it.metrics!!.cagr > 0 && it.metrics.years >= minYears }.sortedByDescending { it.metrics!!.trendR2 }.take(SMOOTHEST_COUNT)
            Preset.BOUNCE_BACK -> ok.filter { it.metrics!!.longestRecoveryMonths <= 24 }
            Preset.SHALLOW -> ok.filter { it.metrics!!.maxDrawdown >= -0.25 }
            Preset.STEADY_DIVIDEND -> ok.filter { (it.dividends?.raisedYears ?: 0) >= 10 && it.pays }
            Preset.HIGH_DIVIDEND -> ok.filter { (it.dividends?.yield ?: 0.0) >= 0.03 }
        }
        return picked.map { it.asset.symbol }.toSet()
    }

    val loadingCount get() = rows.count { it.loading }

    /** Assets whose download failed this time (some of them show saved prices instead). */
    val failedCount get() = rows.count { !it.loading && (it.error != null || it.staleSince != null) }

    /** Names of the assets counted in [failedCount]. */
    val failedNames get() = rows.filter { !it.loading && (it.error != null || it.staleSince != null) }.map { it.asset.name }

    /** The oldest saved prices on show after a failed download, or null. */
    val savedSince get() = rows.mapNotNull { it.staleSince }.minOrNull()

    /** Nothing could be loaded and nothing was saved before: a first start without internet. */
    val noData get() = rows.isNotEmpty() && rows.none { it.loading || it.history != null || it.summary != null } && rows.any { it.error != null }

    /**
     * How many members of [c] the ranking shows with the current history filter, and how many more it hides
     * for having less history.
     */
    fun memberCounts(c: Preset): Pair<Int, Int> {
        val m = members(c)
        val shown = rows.count { it.asset.symbol in m && (it.metrics?.years ?: 0.0) >= minYears }
        return shown to (m.size - shown)
    }

    /** Leads a dividend sort: pays, and for the yield sort has a believable yield. */
    fun divLeads(r: Row): Boolean = r.pays && (sort != SortKey.DIV_YIELD || r.dividends?.yield != null)

    /** Payers whose yield is too high to be real, so the yield sort leaves them out of its order. */
    val doubtfulYields: Int get() = rows.count { it.pays && it.dividends?.yield == null }

    private fun matches(r: Row, q: String): Boolean =
        q.isEmpty() || r.asset.name.lowercase().contains(q) || r.asset.symbol.lowercase().contains(q) ||
            (r.asset.isin?.lowercase()?.contains(q) == true)

    /** True when filter [b] keeps [r] out. [members] = the chosen collection's symbols, [pick] = the chosen broker. */
    private fun blocks(b: Blocker, r: Row, members: Set<String>?, pick: Broker?): Boolean = when (b) {
        Blocker.COLLECTION -> members != null && r.asset.symbol !in members
        Blocker.TYPE -> type != TypeFilter.ALL && r.asset.type.name != type.name
        Blocker.BROKER -> broker != null && pick?.let { BrokerRules.offers(it, r.asset) } != true
        Blocker.WATCHLIST -> watchOnly && r.asset.symbol !in watchlist
        // Unknown prices stay in: better one too many than a good one hidden.
        Blocker.PRICE -> maxPrice != null && (priceEur(r)?.let { it > maxPrice } ?: false)
        Blocker.HYPE -> hideHyped && (r.hype ?: 0) >= com.vibestocks.core.Hype.HIGH
        // Needs the whole sorted list, see [visible].
        Blocker.ONE_PER_INDEX -> false
    }

    /** Assets that match the search but that the filters keep out of [shown], best score first. */
    fun hidden(shown: List<Row>): List<HiddenHit> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        val have = shown.mapTo(HashSet()) { it.asset.symbol }
        val inCollection = collection?.let(::members)
        val pick = brokers.firstOrNull { it.id == broker }
        return rows.filter { it.asset.symbol !in have && matches(it, q) }
            .map { r -> HiddenHit(r, Blocker.entries.filter { blocks(it, r, inCollection, pick) }.ifEmpty { listOf(Blocker.ONE_PER_INDEX) }) }
            .sortedByDescending { it.row.score?.total ?: -1.0 }
    }

    /** Filtered and sorted rows; assets without a score sink to the end. */
    val visible: List<Row>
        get() {
            val q = query.trim().lowercase()
            // A search shows every match: young assets and ones whose prices look wrong too.
            val searching = q.isNotEmpty()
            val inCollection = collection?.let(::members)
            val pick = brokers.firstOrNull { it.id == broker }
            val filtered = rows.filter { r ->
                matches(r, q) &&
                    (searching || r.metrics == null || r.metrics.years >= minYears) &&
                    (searching || r.issue == null) &&
                    Blocker.entries.none { blocks(it, r, inCollection, pick) }
            }
            val (ok, rest) = filtered.partition { it.score != null }
            val one: (List<Row>) -> List<Row> = { if (onePerIndex) Clones.onePer(it) { r -> r.asset } else it }
            if (sort.dividend) {
                // Payers first; funds that reinvest and stocks that pay nothing follow, by score.
                // A yield too high to be real is unknown and left out of the yield order.
                val (payers, others) = ok.partition { divLeads(it) }
                val byDiv = when (sort) {
                    SortKey.DIV_GROWTH -> payers.sortedWith(
                        compareByDescending<Row> { it.dividends!!.growth ?: Double.NEGATIVE_INFINITY }
                            .thenByDescending { it.dividends!!.yield ?: 0.0 },
                    )
                    else -> payers.sortedByDescending { it.dividends!!.yield ?: 0.0 }
                }
                return one(byDiv + others.sortedByDescending { it.score!!.total }) + rest.sortedBy { it.asset.name }
            }
            val sorted = when (sort) {
                SortKey.SCORE -> ok.sortedByDescending { it.score!!.total }
                SortKey.CAGR -> ok.sortedByDescending { it.metrics!!.cagr }
                SortKey.POS_YEARS -> ok.sortedWith(compareByDescending<Row> { it.metrics!!.positiveYears }.thenByDescending { it.metrics!!.cagr })
                SortKey.POS_5Y -> ok.sortedWith(compareByDescending<Row> { it.metrics!!.positive5y ?: -1.0 }.thenByDescending { it.metrics!!.cagr })
                SortKey.POS_MONTHS -> ok.sortedByDescending { it.metrics!!.positiveMonths }
                SortKey.STEADY -> ok.sortedByDescending { it.metrics!!.trendR2 }
                SortKey.DRAWDOWN -> ok.sortedByDescending { it.metrics!!.maxDrawdown }
                SortKey.RECOVERY -> ok.sortedBy { it.metrics!!.longestRecoveryMonths }
                SortKey.HISTORY -> ok.sortedByDescending { it.metrics!!.years }
                SortKey.QUARTER_STREAK -> ok.sortedWith(compareByDescending<Row> { it.metrics!!.upQuarterStreak }.thenByDescending { it.score!!.total })
                SortKey.DIV_YIELD, SortKey.DIV_GROWTH -> ok
            }
            return one(sorted) + rest.sortedBy { it.asset.name }
        }

    /** True when any filter, sort, search or collection differs from how the ranking starts. */
    val filtered: Boolean
        get() = sort != DEFAULT_SORT || type != TypeFilter.ALL || broker != null || query.isNotBlank() ||
            watchOnly || minYears != DEFAULT_MIN_YEARS || collection != null || maxPrice != null || onePerIndex || hideHyped

    companion object {
        const val MAX_COMPARE = 4
        val DEFAULT_SORT = SortKey.SCORE
        const val DEFAULT_MIN_YEARS = 5
        const val CASH_LIKE_VOL = 0.03
        /** Shortest run of rising quarters (a year) that "Longest winning streaks" lists. */
        const val MIN_STREAK = 4
        /** How many of the steadiest climbers "Smoothest ride" lists. */
        const val SMOOTHEST_COUNT = 100
    }
}

class RankingViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = Repository(app)
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state
    private val limiter = Semaphore(4)

    private val updater = AppUpdate(app)

    /** Per symbol: what Yahoo said, or why it couldn't. */
    data class InsightsState(
        val loading: Boolean = true,
        val data: Insights? = null,
        val error: String? = null,
        /** Yahoo asks for cookie consent (EU) and the person hasn't said yes in the app. */
        val needsConsent: Boolean = false,
    )
    data class NewsState(val loading: Boolean = true, val german: Boolean = false, val items: List<Headline> = emptyList(), val error: String? = null)

    private val _insights = MutableStateFlow<Map<String, InsightsState>>(emptyMap())
    val insights: StateFlow<Map<String, InsightsState>> = _insights
    private val _news = MutableStateFlow<Map<String, NewsState>>(emptyMap())
    val news: StateFlow<Map<String, NewsState>> = _news
    /** English headline counts for the hype check, per symbol; null when they couldn't be fetched. */
    private val _buzz = MutableStateFlow<Map<String, com.vibestocks.core.Hype.Buzz?>>(emptyMap())
    val buzz: StateFlow<Map<String, com.vibestocks.core.Hype.Buzz?>> = _buzz

    fun loadBuzz(asset: Asset) {
        if (asset.symbol in _buzz.value || asset.type == AssetType.CURRENCY) return
        viewModelScope.launch {
            val b = runCatching { repo.buzz(asset) }.onFailure { Log.w(YahooClient.TAG, "${asset.symbol}: headline counts failed", it) }.getOrNull()
            _buzz.update { it + (asset.symbol to b) }
        }
    }

    private val _newsGerman = MutableStateFlow(repo.newsGerman())
    val newsGerman: StateFlow<Boolean> = _newsGerman



    init {
        _state.update { it.copy(watchlist = repo.watchlist(), appVersion = updater.currentName, fractionHintSeen = repo.fractionHintSeen()) }
        load(force = false)
        checkForUpdate()
        viewModelScope.launch {
            AppUpdate.failure.collect { msg -> if (msg != null) _state.update { it.copy(updating = false, updateError = AppUpdate.plainError(msg, it.newVersion?.name ?: tx("the new version"))) } }
        }
    }

    // ---------- earnings, analysts, holdings, headlines ----------

    fun loadInsights(symbol: String, force: Boolean = false) {
        val cur = _insights.value[symbol]
        if (!force && cur != null && (cur.loading || cur.data != null)) return
        _insights.update { it + (symbol to InsightsState(loading = true, data = cur?.data)) }
        viewModelScope.launch {
            runCatching { repo.insights(symbol, if (force) 0 else Repository.DAY_MS) }
                .onSuccess { i ->
                    _insights.update { it + (symbol to InsightsState(false, i)) }
                    rememberEarnings(symbol, i)
                }
                .onFailure { e ->
                    Log.w(YahooClient.TAG, "${symbol}: insights failed", e)
                    val consent = e is YahooClient.ConsentNeeded || e.cause is YahooClient.ConsentNeeded
                    _insights.update { it + (symbol to InsightsState(false, cur?.data, reason(e), needsConsent = consent)) }
                }
        }
    }

    private fun rememberEarnings(symbol: String, i: Insights?) {
        val next = i?.earnings?.next ?: return
        val day = next / 86_400
        if (day >= java.time.LocalDate.now().toEpochDay()) _state.update { it.copy(earnings = it.earnings + (symbol to day)) }
    }

    fun loadNews(asset: Asset, force: Boolean = false) {
        val german = _newsGerman.value
        val cur = _news.value[asset.symbol]
        if (!force && cur != null && cur.german == german && (cur.loading || cur.error == null)) return
        _news.update { it + (asset.symbol to NewsState(true, german, cur?.items.orEmpty().takeIf { cur?.german == german }.orEmpty())) }
        viewModelScope.launch {
            runCatching { repo.news(asset, german) }
                .onSuccess { list -> _news.update { it + (asset.symbol to NewsState(false, german, list)) } }
                .onFailure { e ->
                    Log.w(YahooClient.TAG, "${asset.symbol}: news failed", e)
                    _news.update { it + (asset.symbol to NewsState(false, german, emptyList(), reason(e))) }
                }
        }
    }

    private val _yahooDeclined = MutableStateFlow(repo.yahooConsent() == false)
    /** The person said Not now to Yahoo's cookie question. */
    val yahooDeclined: StateFlow<Boolean> = _yahooDeclined

    /** The answer to Yahoo's EU cookie question, asked on the first detail page that needs it. */
    fun answerYahooConsent(ok: Boolean, symbol: String) {
        repo.setYahooConsent(ok)
        _yahooDeclined.value = !ok
        if (ok) loadInsights(symbol, force = true)
    }

    fun setNewsGerman(on: Boolean, asset: Asset) {
        repo.setNewsGerman(on)
        _newsGerman.value = on
        loadNews(asset)
    }

    /** Results dates for the watchlist on Home: saved answers at once, then a quiet refresh one by one. */
    private fun loadWatchlistEarnings() = viewModelScope.launch {
        val watched = _state.value.watchlist
        watched.forEach { sym -> rememberEarnings(sym, repo.savedInsights(sym)) }
        for (sym in watched) {
            val row = _state.value.rows.firstOrNull { it.asset.symbol == sym } ?: continue
            if (row.asset.type != AssetType.STOCK) continue
            runCatching { repo.insights(sym) }.onSuccess { i -> rememberEarnings(sym, i); _insights.update { m -> if (sym in m) m else m + (sym to InsightsState(false, i)) } }
            delay(800)
        }
    }

    /** Looks for a newer release on GitHub, at start and from "Check for updates". */
    fun checkForUpdate() {
        if (_state.value.updateChecking) return
        _state.update { it.copy(updateChecking = true, checkError = null) }
        viewModelScope.launch {
            runCatching { updater.latest() }
                .onSuccess { r ->
                    _state.update {
                        val newer = r?.takeIf { rel -> rel.code > updater.currentCode }
                        it.copy(
                            newVersion = newer, updateChecked = true, updateChecking = false,
                            updateCheckedAt = System.currentTimeMillis(),
                            // A failed install of an older offer no longer applies to a different version.
                            updateError = it.updateError.takeIf { _ -> newer != null && newer.code == it.newVersion?.code },
                        )
                    }
                }
                .onFailure { _ ->
                    _state.update { it.copy(updateChecked = true, updateChecking = false, checkError = tx("Couldn't reach GitHub. Check your connection and try again.")) }
                }
        }
    }

    /** Downloads and installs [UiState.newVersion]; Android restarts the app when it is done. */
    fun installUpdate() {
        val release = _state.value.newVersion ?: return
        if (_state.value.updating) return
        if (!updater.ensureInstallAllowed()) return
        AppUpdate.failure.value = null
        _state.update { it.copy(updating = true, updateError = null) }
        viewModelScope.launch {
            val fail = { raw: String -> _state.update { it.copy(updating = false, updateError = AppUpdate.plainError(raw, release.name)) } }
            val apk = runCatching { updater.download(release) }.getOrElse { e -> fail(txf("download: {0}", e.message ?: e.javaClass.simpleName)); return@launch }
            runCatching { updater.install(apk) }.onFailure { e -> fail(e.message ?: e.javaClass.simpleName) }
        }
    }

    /** Opens the new version's APK in the browser, the way out when the in-app install fails. */
    fun downloadUpdateInBrowser() {
        val release = _state.value.newVersion ?: return
        runCatching { updater.openInBrowser(release) }
    }

    fun load(force: Boolean) {
        val universe = repo.loadUniverse()
        val own = universe.assets.map { it.symbol }.toSet()
        _state.update { s ->
            val old = s.rows.associateBy { it.asset.symbol }
            s.copy(
                brokers = universe.brokers,
                feesChecked = universe.feesChecked,
                // The curated and your own assets load their full history; the big list keeps its rows.
                rows = universe.assets.map { a -> old[a.symbol]?.copy(asset = a, loading = true) ?: Row(a) } +
                    s.rows.filter { it.summary != null && it.asset.symbol !in own },
                refreshing = true,
            )
        }
        universe.assets.forEach { fetch(it, force) }
        loadRanking(force)
        loadWatchlistEarnings()
    }

    /** Shows the saved big list at once, then fetches tonight's from GitHub if the saved one is old. */
    private fun loadRanking(force: Boolean) = viewModelScope.launch {
        if (_state.value.rankingBuilt == null) repo.savedRanking()?.let(::applyRanking)
        runCatching { repo.downloadRanking(if (force) 0 else 6 * 60 * 60 * 1000L) }
            .onSuccess { f -> if (f != null) applyRanking(f) }
            .onFailure { e -> Log.w(TAG, "ranked list download failed", e) }
    }

    private fun applyRanking(f: RankedFile) {
        Log.i(TAG, "ranked list: ${f.assets.size} assets, built ${f.built}")
        val bySymbol = f.assets.associateBy { it.symbol }
        _state.update { s ->
            // Rows with a full history (curated, your own, or opened) stay; the rest come from the new list.
            val kept = s.rows.filter { it.summary == null || it.history != null || it.asset.custom || it.loading }
                .map { r ->
                    val sum = bySymbol[r.asset.symbol] ?: return@map r.copy(summary = null)
                    // Still loading: show the list's numbers meanwhile, so the ranking is complete at once.
                    if (r.loading && r.metrics == null) Row.of(sum).copy(asset = r.asset, loading = true) else r.copy(summary = sum)
                }
            val have = kept.map { it.asset.symbol }.toSet()
            s.copy(
                rows = kept + f.assets.filter { it.symbol !in have }.map(Row::of),
                fx = f.fx,
                rankingBuilt = f.built,
                pricesDay = f.pricesDay,
                rankingSize = f.assets.size,
            )
        }
        val today = java.time.LocalDate.now().toEpochDay()
        val dates = f.assets.mapNotNull { a -> a.earnings?.takeIf { it >= today }?.let { a.symbol to it } }.toMap()
        // Yahoo's answer for an opened asset wins over the nightly list.
        _state.update { it.copy(earnings = dates + it.earnings) }
        // Placed home screen widgets show the new prices too.
        com.vibestocks.app.widget.WidgetWork.rebuildSoon(getApplication<Application>())
    }

    private val fullLoads = mutableSetOf<String>()

    /** Loads the full price history of a big-list asset (for its detail page, Compare, crash test). */
    fun ensureFull(symbol: String) {
        val row = _state.value.rows.firstOrNull { it.asset.symbol == symbol } ?: return
        if (row.history != null || row.loading || !fullLoads.add(symbol)) return
        _state.update { s -> s.copy(rows = s.rows.map { if (it.asset.symbol == symbol) it.copy(fullError = null) else it }) }
        viewModelScope.launch {
            fetch(row.asset, force = false).join()
            fullLoads.remove(symbol)
        }
    }

    private fun fetch(asset: Asset, force: Boolean) = viewModelScope.launch {
        val row = limiter.withPermit {
            try {
                val loaded = repo.history(asset.symbol, if (force) 0 else Repository.DAY_MS)
                val h = loaded.history
                val stale = if (loaded.stale) loaded.savedAt else null
                try {
                    val m = MetricsCalculator.compute(h)
                    val div = runCatching { Dividends.compute(h) }
                        .onFailure { e -> Log.w(TAG, "${asset.symbol}: dividends failed", e) }.getOrNull()
                    if (div != null) Log.i(TAG, "${asset.symbol}: dividend yield ${div.yield}, growth ${div.growth}, raised ${div.raisedYears} y")
                    val issue = DataCheck.check(asset.type, h, m, div)
                    if (issue != null) Log.w(TAG, "${asset.symbol}: prices look wrong: ${issue.encode()}")
                    Row(
                        asset = asset, history = h, metrics = m, score = if (issue == null) m?.let(Scoring::score) else null,
                        loading = false, tooShort = m == null, staleSince = stale, dividends = div,
                        summary = summaryOf(asset.symbol), issue = issue,
                    )
                } catch (e: Exception) {
                    // Prices arrived but scoring tripped over them: keep the prices, say what went wrong.
                    Log.w(TAG, "${asset.symbol}: scoring failed", e)
                    Row(asset, history = h, error = txf("Couldn't score: {0}", reason(e)), loading = false, staleSince = stale)
                }
            } catch (e: Exception) {
                Log.w(TAG, "${asset.symbol}: download failed", e)
                val sum = summaryOf(asset.symbol)
                // A big-list asset keeps its ranked numbers; only the full history is missing.
                if (sum != null) Row.of(sum).copy(asset = asset, fullError = txf("Couldn't load the full history: {0}", reason(e)))
                else Row(asset, error = txf("Couldn't load: {0}", reason(e)), loading = false)
            }
        }
        _state.update { s ->
            val rows = s.rows.map { if (it.asset.symbol == asset.symbol) row else it }
            s.copy(rows = rows, refreshing = rows.any { it.loading })
        }
    }

    private fun summaryOf(symbol: String) = _state.value.rows.firstOrNull { it.asset.symbol == symbol }?.summary

    fun setMaxPrice(p: Double?) = _state.update { it.copy(maxPrice = p) }
    fun setHideHyped(on: Boolean) = _state.update { it.copy(hideHyped = on) }

    fun dismissFractionHint() {
        repo.setFractionHintSeen()
        _state.update { it.copy(fractionHintSeen = true) }
    }

    fun setSort(k: SortKey) = _state.update { it.copy(sort = k) }
    fun setType(t: TypeFilter) = _state.update { it.copy(type = t) }
    fun setBroker(id: String?) = _state.update { it.copy(broker = id) }
    fun setQuery(q: String) = _state.update { it.copy(query = q) }
    fun setMinYears(y: Int) = _state.update { it.copy(minYears = y) }
    fun setWatchOnly(on: Boolean) = _state.update { it.copy(watchOnly = on) }
    /**
     * Switching to another collection (or off) starts from clean filters, so a leftover type, broker, price
     * limit or search never hides part of the list. The streak list opens longest first.
     */
    fun setCollection(c: Preset?) = _state.update {
        it.copy(
            collection = c, showCashLike = false,
            sort = if (c == Preset.LONGEST_STREAK) SortKey.QUARTER_STREAK else UiState.DEFAULT_SORT,
            type = TypeFilter.ALL, broker = null, query = "", watchOnly = false, minYears = UiState.DEFAULT_MIN_YEARS,
            maxPrice = null, onePerIndex = false, hideHyped = false,
        )
    }

    fun setShowCashLike(on: Boolean) = _state.update { it.copy(showCashLike = on) }
    fun setOnePerIndex(on: Boolean) = _state.update { it.copy(onePerIndex = on) }

    /** Switches off one filter that hides a search hit; the search and the other filters stay. */
    fun clearBlocker(b: Blocker) = _state.update {
        when (b) {
            Blocker.COLLECTION -> it.copy(collection = null, showCashLike = false, sort = if (it.sort == SortKey.QUARTER_STREAK) UiState.DEFAULT_SORT else it.sort)
            Blocker.TYPE -> it.copy(type = TypeFilter.ALL)
            Blocker.BROKER -> it.copy(broker = null)
            Blocker.WATCHLIST -> it.copy(watchOnly = false)
            Blocker.PRICE -> it.copy(maxPrice = null)
            Blocker.HYPE -> it.copy(hideHyped = false)
            Blocker.ONE_PER_INDEX -> it.copy(onePerIndex = false)
        }
    }

    fun resetFilters() = _state.update {
        it.copy(sort = UiState.DEFAULT_SORT, type = TypeFilter.ALL, broker = null, query = "", watchOnly = false,
            minYears = UiState.DEFAULT_MIN_YEARS, collection = null, maxPrice = null, onePerIndex = false, hideHyped = false)
    }

    fun setCompare(symbols: List<String>) {
        val picked = symbols.distinct().take(UiState.MAX_COMPARE)
        picked.forEach(::ensureFull)
        _state.update { it.copy(compare = picked) }
    }
    fun addCompare(symbol: String) = setCompare(_state.value.compare + symbol)
    fun removeCompare(symbol: String) = setCompare(_state.value.compare - symbol)

    fun toggleWatch(symbol: String) {
        val on = symbol !in _state.value.watchlist
        repo.setWatched(symbol, on)
        _state.update { it.copy(watchlist = if (on) it.watchlist + symbol else it.watchlist - symbol) }
        com.vibestocks.app.widget.WidgetWork.rebuildSoon(getApplication<Application>())
    }

    /** Finds stocks and ETFs by name, symbol or ISIN on Yahoo Finance. */
    suspend fun search(query: String): Result<List<YahooParser.SearchHit>> = runCatching { repo.search(query) }

    fun addAsset(symbol: String, type: AssetType, brokers: List<String>, name: String? = null, region: String? = null, isin: String? = null) {
        val sym = symbol.trim().uppercase()
        if (sym.isEmpty()) return
        val asset = Asset(symbol = sym, name = name ?: sym, isin = isin, type = type, brokers = brokers, region = region, custom = true)
        repo.addCustom(asset)
        _state.update {
            it.copy(
                rows = it.rows.filter { r -> r.asset.symbol != sym } + Row(asset),
                notice = Notice(System.nanoTime(), txf("Added {0}", name ?: sym), Undo.Added(sym)),
            )
        }
        viewModelScope.launch {
            fetch(asset, force = true).join()
            // Use the real name from Yahoo once known.
            val fetched = _state.value.rows.firstOrNull { it.asset.symbol == sym }?.history?.name
            if (name == null && fetched != null) {
                val named = asset.copy(name = fetched)
                repo.addCustom(named)
                _state.update { s -> s.copy(rows = s.rows.map { if (it.asset.symbol == sym) it.copy(asset = named) else it }) }
            }
        }
    }

    fun removeAsset(symbol: String) {
        val removed = _state.value.rows.firstOrNull { it.asset.symbol == symbol }
        repo.removeCustom(symbol)
        _state.update { s ->
            s.copy(
                rows = s.rows.filter { r -> r.asset.symbol != symbol },
                notice = removed?.let { Notice(System.nanoTime(), txf("Removed {0}", it.asset.name), Undo.Removed(it)) },
            )
        }
    }

    /** Takes back the add or remove that [n] announced. */
    fun undo(n: Notice) {
        when (val u = n.undo) {
            is Undo.Added -> {
                repo.removeCustom(u.symbol)
                _state.update { s -> s.copy(rows = s.rows.filter { it.asset.symbol != u.symbol }) }
            }
            is Undo.Removed -> {
                repo.addCustom(u.row.asset)
                _state.update { s -> s.copy(rows = s.rows.filter { it.asset.symbol != u.row.asset.symbol } + u.row) }
            }
        }
        clearNotice(n)
    }

    fun clearNotice(n: Notice) = _state.update { if (it.notice?.id == n.id) it.copy(notice = null) else it }

    fun lastUpdated(symbol: String) = repo.lastUpdated(symbol)

    /** Tries again after a failed download; saved prices younger than a day are kept. */
    fun retry() = load(force = false)

    companion object {
        private const val TAG = "VibeStocks"

        /** A short, readable cause without the symbol prefix the client adds. */
        fun reason(e: Throwable): String =
            (e.message ?: e.javaClass.simpleName).substringAfter(": ").take(80)
    }
}
