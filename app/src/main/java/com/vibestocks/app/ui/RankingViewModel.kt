package com.vibestocks.app.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.vibestocks.app.data.AppRelease
import com.vibestocks.app.data.AppUpdate
import com.vibestocks.app.data.Repository
import com.vibestocks.core.Asset
import com.vibestocks.core.AssetType
import com.vibestocks.core.Broker
import com.vibestocks.core.BrokerRules
import com.vibestocks.core.YahooParser
import com.vibestocks.core.DividendStats
import com.vibestocks.core.Dividends
import com.vibestocks.core.Metrics
import com.vibestocks.core.MetricsCalculator
import com.vibestocks.core.PriceHistory
import com.vibestocks.core.ScoreBreakdown
import com.vibestocks.core.Scoring
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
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
) {
    /** Paid a dividend in the last 12 months. */
    val pays: Boolean get() = dividends?.pays == true
}

/** A short message with an Undo action, shown at the bottom of the screen. */
data class Notice(val id: Long, val text: String, val undo: Undo)

sealed interface Undo {
    data class Added(val symbol: String) : Undo
    data class Removed(val row: Row) : Undo
}

enum class SortKey(val label: String) {
    SCORE("Score"),
    CAGR("Growth / yr"),
    POS_YEARS("% positive years"),
    POS_5Y("% positive 5-yr periods"),
    POS_MONTHS("% positive months"),
    STEADY("Steadiness (R²)"),
    DRAWDOWN("Smallest max drop"),
    RECOVERY("Fastest recovery"),
    HISTORY("Longest history"),
    DIV_YIELD("Dividend yield"),
    DIV_GROWTH("Dividend growth"),
    ;

    val dividend: Boolean get() = this == DIV_YIELD || this == DIV_GROWTH
}

/** Ready-made lists: one tap answers "what is steady?" without setting filters. */
enum class Preset(val label: String, val sub: String) {
    NEVER_LOST_5Y("Never lost over 5 years", "Every 5-year period ended higher"),
    SMOOTHEST("Smoothest ride", "Closest to a straight line upward"),
    BOUNCE_BACK("Quick to bounce back", "Recovered from every drop within 2 years"),
    SHALLOW("Shallow dips", "Never fell more than 25 %"),
    STEADY_DIVIDEND("Steady dividend payers", "Paid more each year for 10+ years in a row"),
    HIGH_DIVIDEND("High dividends", "Pay out 3 % or more of the price each year"),
}

enum class TypeFilter(val label: String) { ALL("All"), STOCK("Stocks"), ETF("ETFs") }

data class UiState(
    val brokers: List<Broker> = emptyList(),
    /** When the broker fees in assets.json were last checked, e.g. "2026-12-15". */
    val feesChecked: String? = null,
    val rows: List<Row> = emptyList(),
    val sort: SortKey = DEFAULT_SORT,
    val type: TypeFilter = TypeFilter.ALL,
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
    val updating: Boolean = false,
    val updateError: String? = null,
) {
    /** Symbols that belong to [c], judged on all loaded assets. */
    fun members(c: Preset): Set<String> {
        val ok = rows.filter { it.metrics != null }
        val picked = when (c) {
            Preset.NEVER_LOST_5Y -> ok.filter { (it.metrics!!.positive5y ?: 0.0) >= 0.999 }
            Preset.SMOOTHEST -> ok.filter { it.metrics!!.cagr > 0 }.sortedByDescending { it.metrics!!.trendR2 }.take(10)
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
    val noData get() = rows.isNotEmpty() && rows.none { it.loading || it.history != null } && rows.any { it.error != null }

    /** Filtered and sorted rows; assets without metrics sink to the end. */
    val visible: List<Row>
        get() {
            val q = query.trim().lowercase()
            val inCollection = collection?.let(::members)
            val filtered = rows.filter { r ->
                (inCollection == null || r.asset.symbol in inCollection) &&
                (type == TypeFilter.ALL || r.asset.type.name == type.name) &&
                    (broker == null || brokers.firstOrNull { it.id == broker }?.let { BrokerRules.offers(it, r.asset) } == true) &&
                    (!watchOnly || r.asset.symbol in watchlist) &&
                    (q.isEmpty() || r.asset.name.lowercase().contains(q) || r.asset.symbol.lowercase().contains(q) ||
                        (r.asset.isin?.lowercase()?.contains(q) == true)) &&
                    (r.metrics == null || r.metrics.years >= minYears)
            }
            val (ok, rest) = filtered.partition { it.metrics != null }
            if (sort.dividend) {
                // Payers first; funds that reinvest and stocks that pay nothing follow, by score.
                val (payers, others) = ok.partition { it.pays }
                val byDiv = when (sort) {
                    SortKey.DIV_GROWTH -> payers.sortedWith(
                        compareByDescending<Row> { it.dividends!!.growth ?: Double.NEGATIVE_INFINITY }
                            .thenByDescending { it.dividends!!.yield ?: 0.0 },
                    )
                    else -> payers.sortedByDescending { it.dividends!!.yield ?: 0.0 }
                }
                return byDiv + others.sortedByDescending { it.score!!.total } + rest.sortedBy { it.asset.name }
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
                SortKey.DIV_YIELD, SortKey.DIV_GROWTH -> ok
            }
            return sorted + rest.sortedBy { it.asset.name }
        }

    /** True when any filter, sort, search or collection differs from how the ranking starts. */
    val filtered: Boolean
        get() = sort != DEFAULT_SORT || type != TypeFilter.ALL || broker != null || query.isNotBlank() ||
            watchOnly || minYears != DEFAULT_MIN_YEARS || collection != null

    companion object {
        const val MAX_COMPARE = 4
        val DEFAULT_SORT = SortKey.SCORE
        const val DEFAULT_MIN_YEARS = 5
    }
}

class RankingViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = Repository(app)
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state
    private val limiter = Semaphore(4)

    private val updater = AppUpdate(app)

    init {
        _state.update { it.copy(watchlist = repo.watchlist(), appVersion = updater.currentName) }
        load(force = false)
        checkForUpdate()
        viewModelScope.launch {
            AppUpdate.failure.collect { msg -> if (msg != null) _state.update { it.copy(updating = false, updateError = msg) } }
        }
    }

    /** Looks for a newer release on GitHub; quietly does nothing when offline. */
    fun checkForUpdate() = viewModelScope.launch {
        _state.update { it.copy(updateError = null) }
        runCatching { updater.latest() }
            .onSuccess { r -> _state.update { it.copy(newVersion = r?.takeIf { rel -> rel.code > updater.currentCode }, updateChecked = true) } }
            .onFailure { e -> _state.update { it.copy(updateChecked = true, updateError = "Couldn't check for updates: ${e.message ?: "offline?"}") } }
    }

    /** Downloads and installs [UiState.newVersion]; Android restarts the app when it is done. */
    fun installUpdate() {
        val release = _state.value.newVersion ?: return
        if (_state.value.updating) return
        if (!updater.ensureInstallAllowed()) return
        AppUpdate.failure.value = null
        _state.update { it.copy(updating = true, updateError = null) }
        viewModelScope.launch {
            runCatching { updater.install(updater.download(release)) }
                .onFailure { e -> _state.update { it.copy(updating = false, updateError = "Update failed: ${e.message ?: e.javaClass.simpleName}") } }
        }
    }

    fun load(force: Boolean) {
        val universe = repo.loadUniverse()
        _state.update { s ->
            val old = s.rows.associateBy { it.asset.symbol }
            s.copy(
                brokers = universe.brokers,
                feesChecked = universe.feesChecked,
                rows = universe.assets.map { a -> old[a.symbol]?.copy(asset = a, loading = true) ?: Row(a) },
                refreshing = true,
            )
        }
        universe.assets.forEach { fetch(it, force) }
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
                    Row(
                        asset = asset, history = h, metrics = m, score = m?.let(Scoring::score),
                        loading = false, tooShort = m == null, staleSince = stale, dividends = div,
                    )
                } catch (e: Exception) {
                    // Prices arrived but scoring tripped over them: keep the prices, say what went wrong.
                    Log.w(TAG, "${asset.symbol}: scoring failed", e)
                    Row(asset, history = h, error = "Couldn't score: ${reason(e)}", loading = false, staleSince = stale)
                }
            } catch (e: Exception) {
                Log.w(TAG, "${asset.symbol}: download failed", e)
                Row(asset, error = "Couldn't load: ${reason(e)}", loading = false)
            }
        }
        _state.update { s ->
            val rows = s.rows.map { if (it.asset.symbol == asset.symbol) row else it }
            s.copy(rows = rows, refreshing = rows.any { it.loading })
        }
    }

    fun setSort(k: SortKey) = _state.update { it.copy(sort = k) }
    fun setType(t: TypeFilter) = _state.update { it.copy(type = t) }
    fun setBroker(id: String?) = _state.update { it.copy(broker = id) }
    fun setQuery(q: String) = _state.update { it.copy(query = q) }
    fun setMinYears(y: Int) = _state.update { it.copy(minYears = y) }
    fun setWatchOnly(on: Boolean) = _state.update { it.copy(watchOnly = on) }
    fun setCollection(c: Preset?) = _state.update { it.copy(collection = c) }
    fun resetFilters() = _state.update {
        it.copy(sort = UiState.DEFAULT_SORT, type = TypeFilter.ALL, broker = null, query = "", watchOnly = false,
            minYears = UiState.DEFAULT_MIN_YEARS, collection = null)
    }

    fun setCompare(symbols: List<String>) = _state.update { it.copy(compare = symbols.distinct().take(UiState.MAX_COMPARE)) }
    fun addCompare(symbol: String) = setCompare(_state.value.compare + symbol)
    fun removeCompare(symbol: String) = setCompare(_state.value.compare - symbol)

    fun toggleWatch(symbol: String) {
        val on = symbol !in _state.value.watchlist
        repo.setWatched(symbol, on)
        _state.update { it.copy(watchlist = if (on) it.watchlist + symbol else it.watchlist - symbol) }
    }

    /** Finds stocks and ETFs by name, symbol or ISIN on Yahoo Finance. */
    suspend fun search(query: String): Result<List<YahooParser.SearchHit>> = runCatching { repo.search(query) }

    fun addAsset(symbol: String, type: AssetType, brokers: List<String>, name: String? = null, region: String? = null) {
        val sym = symbol.trim().uppercase()
        if (sym.isEmpty()) return
        val asset = Asset(symbol = sym, name = name ?: sym, type = type, brokers = brokers, region = region, custom = true)
        repo.addCustom(asset)
        _state.update {
            it.copy(
                rows = it.rows.filter { r -> r.asset.symbol != sym } + Row(asset),
                notice = Notice(System.nanoTime(), "Added ${name ?: sym}", Undo.Added(sym)),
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
                notice = removed?.let { Notice(System.nanoTime(), "Removed ${it.asset.name}", Undo.Removed(it)) },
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

    private companion object {
        const val TAG = "VibeStocks"

        /** A short, readable cause without the symbol prefix the client adds. */
        fun reason(e: Throwable): String =
            (e.message ?: e.javaClass.simpleName).substringAfter(": ").take(80)
    }
}
