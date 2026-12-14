package com.vibestocks.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.vibestocks.app.data.Repository
import com.vibestocks.core.Asset
import com.vibestocks.core.AssetType
import com.vibestocks.core.Broker
import com.vibestocks.core.BrokerRules
import com.vibestocks.core.YahooParser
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
)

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
}

/** Ready-made lists: one tap answers "what is steady?" without setting filters. */
enum class Preset(val label: String, val sub: String) {
    NEVER_LOST_5Y("Never lost over 5 years", "Every 5-year period ended higher"),
    SMOOTHEST("Smoothest ride", "Closest to a straight line upward"),
    BOUNCE_BACK("Quick to bounce back", "Recovered from every drop within 2 years"),
    SHALLOW("Shallow dips", "Never fell more than 25 %"),
}

enum class TypeFilter(val label: String) { ALL("All"), STOCK("Stocks"), ETF("ETFs") }

data class UiState(
    val brokers: List<Broker> = emptyList(),
    val rows: List<Row> = emptyList(),
    val sort: SortKey = SortKey.SCORE,
    val type: TypeFilter = TypeFilter.ALL,
    /** Broker id, or null for any broker. */
    val broker: String? = null,
    val query: String = "",
    val watchlist: Set<String> = emptySet(),
    val watchOnly: Boolean = false,
    /** Hide assets with less history than this many years. */
    val minYears: Int = 5,
    val refreshing: Boolean = false,
    /** Ready-made list shown in the ranking, or null for everything. */
    val collection: Preset? = null,
    /** Symbols picked for the Compare screen (up to [MAX_COMPARE]). */
    val compare: List<String> = emptyList(),
) {
    /** Symbols that belong to [c], judged on all loaded assets. */
    fun members(c: Preset): Set<String> {
        val ok = rows.filter { it.metrics != null }
        val picked = when (c) {
            Preset.NEVER_LOST_5Y -> ok.filter { (it.metrics!!.positive5y ?: 0.0) >= 0.999 }
            Preset.SMOOTHEST -> ok.filter { it.metrics!!.cagr > 0 }.sortedByDescending { it.metrics!!.trendR2 }.take(10)
            Preset.BOUNCE_BACK -> ok.filter { it.metrics!!.longestRecoveryMonths <= 24 }
            Preset.SHALLOW -> ok.filter { it.metrics!!.maxDrawdown >= -0.25 }
        }
        return picked.map { it.asset.symbol }.toSet()
    }

    val loadingCount get() = rows.count { it.loading }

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
            }
            return sorted + rest.sortedBy { it.asset.name }
        }

    companion object {
        const val MAX_COMPARE = 4
    }
}

class RankingViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = Repository(app)
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state
    private val limiter = Semaphore(4)

    init {
        _state.update { it.copy(watchlist = repo.watchlist()) }
        load(force = false)
    }

    fun load(force: Boolean) {
        val universe = repo.loadUniverse()
        _state.update { s ->
            val old = s.rows.associateBy { it.asset.symbol }
            s.copy(
                brokers = universe.brokers,
                rows = universe.assets.map { a -> old[a.symbol]?.copy(asset = a, loading = true) ?: Row(a) },
                refreshing = true,
            )
        }
        universe.assets.forEach { fetch(it, force) }
    }

    private fun fetch(asset: Asset, force: Boolean) = viewModelScope.launch {
        val row = limiter.withPermit {
            try {
                val h = repo.history(asset.symbol, if (force) 0 else Repository.DAY_MS)
                val m = MetricsCalculator.compute(h)
                Row(
                    asset = asset, history = h, metrics = m, score = m?.let(Scoring::score),
                    error = if (m == null) "Less than ${MetricsCalculator.MIN_MONTHS / 12} years of data" else null,
                    loading = false,
                )
            } catch (e: Exception) {
                Row(asset, error = e.message ?: e.javaClass.simpleName, loading = false)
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
        _state.update { it.copy(rows = it.rows.filter { r -> r.asset.symbol != sym } + Row(asset)) }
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
        repo.removeCustom(symbol)
        _state.update { it.copy(rows = it.rows.filter { r -> r.asset.symbol != symbol }) }
    }

    fun lastUpdated(symbol: String) = repo.lastUpdated(symbol)
}
