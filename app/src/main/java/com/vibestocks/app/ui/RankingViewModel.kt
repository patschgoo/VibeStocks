package com.vibestocks.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.vibestocks.app.data.Repository
import com.vibestocks.core.Asset
import com.vibestocks.core.AssetType
import com.vibestocks.core.Broker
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

enum class TypeFilter(val label: String) { ALL("All"), STOCK("Stocks"), ETF("ETFs") }

data class UiState(
    val brokers: List<Broker> = emptyList(),
    val rows: List<Row> = emptyList(),
    val sort: SortKey = SortKey.SCORE,
    val type: TypeFilter = TypeFilter.ALL,
    /** Broker id, or null for any broker. */
    val broker: String? = null,
    val query: String = "",
    /** Hide assets with less history than this many years. */
    val minYears: Int = 5,
    val refreshing: Boolean = false,
) {
    val loadingCount get() = rows.count { it.loading }

    /** Filtered and sorted rows; assets without metrics sink to the end. */
    val visible: List<Row>
        get() {
            val q = query.trim().lowercase()
            val filtered = rows.filter { r ->
                (type == TypeFilter.ALL || r.asset.type.name == type.name) &&
                    (broker == null || broker in r.asset.brokers) &&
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
}

class RankingViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = Repository(app)
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state
    private val limiter = Semaphore(4)

    init { load(force = false) }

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

    fun addAsset(symbol: String, type: AssetType, brokers: List<String>) {
        val sym = symbol.trim().uppercase()
        if (sym.isEmpty()) return
        val asset = Asset(symbol = sym, name = sym, type = type, brokers = brokers, custom = true)
        repo.addCustom(asset)
        _state.update { it.copy(rows = it.rows.filter { r -> r.asset.symbol != sym } + Row(asset)) }
        viewModelScope.launch {
            fetch(asset, force = true).join()
            // Use the real name from Yahoo once known.
            val name = _state.value.rows.firstOrNull { it.asset.symbol == sym }?.history?.name
            if (name != null) {
                val named = asset.copy(name = name)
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
