package com.vibestocks.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vibestocks.core.Kinds
import com.vibestocks.core.SearchHelp
import com.vibestocks.core.YahooParser
import com.vibestocks.core.tx
import com.vibestocks.core.txf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** What Yahoo said about a search. */
sealed interface YahooAnswer {
    data object NotAsked : YahooAnswer
    data object Loading : YahooAnswer
    data class Found(val hits: List<YahooParser.SearchHit>) : YahooAnswer
    data object Nothing : YahooAnswer
    data class Failed(val why: String) : YahooAnswer
}

/** Everything the page knows about one search text beyond the list itself. */
@Stable
class SearchLookup(val query: String) {
    var answer by mutableStateOf<YahooAnswer>(YahooAnswer.NotAsked)
    /** Assets in the list spelled almost like the search, for "Did you mean". */
    var closest by mutableStateOf<List<Row>>(emptyList())
    /** Goes up each time the person asks Yahoo with a tap. */
    var asked by mutableIntStateOf(0)
    /** The hits that filters hide are unfolded. */
    var showHidden by mutableStateOf(false)
    var showAll by mutableStateOf(false)
}

/**
 * Asks Yahoo by itself when the list has nothing at all ([empty]), after a short pause in typing; otherwise only
 * when asked with a tap. Each search text has its own state, so a late answer never lands on another search.
 */
@Composable
fun rememberSearchLookup(state: UiState, vm: RankingViewModel, empty: Boolean): SearchLookup {
    val q = state.query.trim()
    val lookup = remember(q) { SearchLookup(q) }
    val auto = empty && q.length >= 2
    // On a first start the big list may still be on its way: give it a moment before calling it a miss.
    val listReady = state.rankingBuilt != null
    LaunchedEffect(lookup, auto, listReady, lookup.asked) {
        if (!auto && lookup.asked == 0) {
            // The list answered after all: a question cut off halfway must not keep its spinner.
            if (lookup.answer == YahooAnswer.Loading) lookup.answer = YahooAnswer.NotAsked
            return@LaunchedEffect
        }
        if (lookup.answer is YahooAnswer.Found || lookup.answer == YahooAnswer.Nothing) return@LaunchedEffect
        if (lookup.asked == 0) delay(if (listReady) 600 else 3000)
        lookup.answer = YahooAnswer.Loading
        val result = vm.search(q)
        ensureActive()
        val hits = result.getOrNull().orEmpty().distinctBy { it.symbol }
        if (hits.isEmpty() && auto) {
            val rows = state.rows
            lookup.closest = withContext(Dispatchers.Default) {
                SearchHelp.closest(q, rows.sortedByDescending { it.score?.total ?: -1.0 }) { it.asset.name }
            }
        }
        lookup.answer = when {
            result.isFailure -> YahooAnswer.Failed(result.exceptionOrNull()?.let(RankingViewModel::reason).orEmpty())
            hits.isEmpty() -> YahooAnswer.Nothing
            else -> YahooAnswer.Found(hits)
        }
    }
    return lookup
}

/**
 * Sits under the search results: says why an asset is missing (not in the list, or hidden by a filter) and offers
 * the next step. [row] draws an asset the way the list does, with the reasons it is hidden.
 */
@Composable
fun SearchHelpSection(
    state: UiState,
    vm: RankingViewModel,
    visible: List<Row>,
    hidden: List<HiddenHit>,
    lookup: SearchLookup,
    onAdd: (YahooParser.SearchHit) -> Unit,
    onOpen: (String) -> Unit,
    row: @Composable (Row, List<String>) -> Unit,
) {
    val inList = remember(state.rows) { state.rows.mapTo(HashSet()) { it.asset.symbol } }
    Column(Modifier.fillMaxWidth().padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (visible.isEmpty() && hidden.isEmpty()) {
            Missing(state, lookup, inList, onAdd, onOpen, row)
            return@Column
        }
        if (hidden.isNotEmpty()) {
            if (visible.isNotEmpty() && !lookup.showHidden) {
                HintLine(
                    if (hidden.size == 1) tx("1 more match doesn't fit your filters") else txf("{0} more matches don't fit your filters", hidden.size),
                    tx("Show"),
                ) { lookup.showHidden = true }
            } else {
                HiddenCard(state, vm, hidden, more = visible.isNotEmpty())
                val shown = hidden.take(if (lookup.showAll) MAX_HIDDEN else FEW_HIDDEN)
                shown.forEach { h -> row(h.row, h.by.map { why(it, state, h.row) }) }
                if (!lookup.showAll && hidden.size > FEW_HIDDEN) {
                    TextButton(onClick = { lookup.showAll = true }, modifier = Modifier.padding(horizontal = 16.dp)) {
                        Text(if (hidden.size > MAX_HIDDEN) txf("Show the best {0}", MAX_HIDDEN) else txf("Show all {0}", hidden.size), fontWeight = FontWeight.Bold)
                    }
                } else if (hidden.size > MAX_HIDDEN) {
                    Small(txf("{0} more. Switch a filter off to see them all.", hidden.size - MAX_HIDDEN), Modifier.padding(horizontal = 20.dp))
                }
            }
        }
        if (lookup.query.length >= 2) NotThere(lookup, visible.map { it.asset.symbol }.toSet(), inList, onAdd, onOpen)
    }
}

private const val FEW_HIDDEN = 3
private const val MAX_HIDDEN = 20

/** The list has nothing for this search: what Yahoo found, or what else to try. */
@Composable
private fun Missing(
    state: UiState,
    lookup: SearchLookup,
    inList: Set<String>,
    onAdd: (YahooParser.SearchHit) -> Unit,
    onOpen: (String) -> Unit,
    row: @Composable (Row, List<String>) -> Unit,
) {
    val coverage = if (state.rankingBuilt == null) tx("The big list hasn't loaded yet.")
    else tx("The list holds ETFs and shares from Xetra and the US exchanges, and the larger ones from Hong Kong and China.")
    when (val a = lookup.answer) {
        is YahooAnswer.Found -> {
            val known = a.hits.any { it.symbol in inList }
            HelpCard(if (known) tx("Found under another name") else tx("Not in the list, but found")) {
                Small(if (known) tx("Yahoo Finance knows these for your search:") else coverage + " " + tx("You can add this one yourself:"))
                Hits(a.hits, inList, onAdd, onOpen)
                Small(tx("Searched on Yahoo Finance. Pick the exchange you trade on."), Modifier.padding(top = 10.dp))
            }
        }
        YahooAnswer.NotAsked, YahooAnswer.Loading -> if (lookup.query.length >= 2) HelpCard(tx("Not in the list")) {
            Small(coverage)
            Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Small(tx("Searching Yahoo Finance…"), Modifier.padding(start = 10.dp))
            }
        } else HelpCard(tx("Nothing found")) { Tip() }
        YahooAnswer.Nothing, is YahooAnswer.Failed -> {
            val failed = a as? YahooAnswer.Failed
            val guess = lookup.closest
            HelpCard(if (guess.isEmpty()) tx("Nothing found") else tx("Nothing found. Did you mean?")) {
                Small(
                    (if (failed != null) txf("“{0}” is not in the list, and Yahoo Finance couldn't be asked ({1}).", lookup.query, failed.why)
                    else txf("“{0}” is neither in the list nor on Yahoo Finance.", lookup.query)) + " " +
                        if (guess.isEmpty()) tx("Check the spelling.") else tx("This sounds similar:"),
                )
                if (failed != null) Button(onClick = { lookup.asked++ }, modifier = Modifier.padding(top = 12.dp)) { Text(tx("Try again")) }
                if (guess.isEmpty()) { Spacer(Modifier.height(12.dp)); Tip() }
            }
            if (guess.isNotEmpty()) {
                guess.forEach { row(it, emptyList()) }
                HelpCard(null) { Tip() }
            }
        }
    }
}

/** After the results: one line to look further on Yahoo, and its answer in the same place. */
@Composable
private fun NotThere(
    lookup: SearchLookup,
    onShow: Set<String>,
    inList: Set<String>,
    onAdd: (YahooParser.SearchHit) -> Unit,
    onOpen: (String) -> Unit,
) {
    when (val a = lookup.answer) {
        YahooAnswer.NotAsked -> HintLine(tx("Not there?"), txf("Search Yahoo for “{0}”", lookup.query), strong = true) { lookup.asked++ }
        YahooAnswer.Loading -> HelpCard(null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Small(tx("Searching Yahoo Finance…"), Modifier.padding(start = 10.dp))
            }
        }
        is YahooAnswer.Failed -> HintLine(txf("Yahoo Finance couldn't be asked ({0})", a.why), tx("Try again")) { lookup.asked++ }
        YahooAnswer.Nothing -> HelpCard(null) { Small(tx("Yahoo Finance has nothing else for this search.")) }
        is YahooAnswer.Found -> {
            val more = a.hits.filter { it.symbol !in onShow }
            HelpCard(null) {
                if (more.isEmpty()) Small(tx("Yahoo Finance has nothing else for this search."))
                else {
                    Small(tx("Found on Yahoo Finance. Pick the exchange you trade on."))
                    Hits(more, inList, onAdd, onOpen)
                }
            }
        }
    }
}

@Composable
private fun Hits(hits: List<YahooParser.SearchHit>, inList: Set<String>, onAdd: (YahooParser.SearchHit) -> Unit, onOpen: (String) -> Unit) {
    val c = MaterialTheme.colorScheme
    Spacer(Modifier.height(10.dp))
    hits.forEach { h ->
        HorizontalDivider(color = c.outlineVariant)
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(h.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    Kinds.risk(h.name)?.let { RiskTag(it, Modifier.padding(start = 6.dp)) }
                }
                Small(listOfNotNull(h.symbol, Kinds.label(h.type), h.exchange).joinToString(" · "))
            }
            Spacer(Modifier.width(10.dp))
            val known = h.symbol in inList
            Button(
                onClick = { if (known) onOpen(h.symbol) else onAdd(h) },
                contentPadding = PaddingValues(start = if (known) 14.dp else 10.dp, end = 14.dp),
                modifier = Modifier.heightIn(min = 36.dp),
            ) {
                if (!known) Icon(Icons.Default.Add, null, Modifier.padding(end = 4.dp).size(16.dp))
                Text(if (known) tx("Open") else tx("Add"), fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** Names the filters in the way; tapping one switches just that filter off. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HiddenCard(state: UiState, vm: RankingViewModel, hidden: List<HiddenHit>, more: Boolean) {
    val c = MaterialTheme.colorScheme
    val by = Blocker.entries.filter { b -> hidden.any { b in it.by } }
    val title = when {
        more && hidden.size == 1 -> tx("1 more match, hidden by")
        more -> txf("{0} more matches, hidden by", hidden.size)
        hidden.size == 1 -> tx("1 match, hidden by")
        else -> txf("{0} matches, hidden by", hidden.size)
    }
    HelpCard(title) {
        FlowRow(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            by.forEach { b ->
                Surface(onClick = { vm.clearBlocker(b) }, shape = CircleShape, color = c.secondary, contentColor = c.onSecondary) {
                    Row(Modifier.padding(start = 14.dp, end = 10.dp, top = 7.dp, bottom = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(label(b, state), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f, fill = false))
                        Icon(Icons.Default.Close, tx("Switch this filter off"), Modifier.padding(start = 6.dp).size(16.dp))
                    }
                }
            }
        }
    }
}

/** Amber tags: why each filter hides this asset. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WhyTags(why: List<String>) {
    FlowRow(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        why.forEach { YoungTag(it) }
    }
}

private fun label(b: Blocker, s: UiState): String = when (b) {
    Blocker.COLLECTION -> s.collection?.label.orEmpty()
    Blocker.TYPE -> s.type.label
    Blocker.BROKER -> s.brokers.firstOrNull { it.id == s.broker }?.name.orEmpty()
    Blocker.WATCHLIST -> tx("Watchlist")
    Blocker.PRICE -> txf("Up to {0}", euros(s.maxPrice ?: 0.0))
    Blocker.HYPE -> tx("No hype")
    Blocker.ONE_PER_INDEX -> tx("One per index")
}

/** Why filter [b] leaves out [r], in a few words for a tag. */
private fun why(b: Blocker, s: UiState, r: Row): String = when (b) {
    Blocker.COLLECTION -> whyNotIn(s.collection, s, r)
    Blocker.TYPE -> Kinds.label(r.asset.type)
    Blocker.BROKER -> txf("probably not at {0}", s.brokers.firstOrNull { it.id == s.broker }?.name.orEmpty())
    Blocker.WATCHLIST -> tx("not on your watchlist")
    Blocker.PRICE -> sharePrice(s, r).orEmpty()
    Blocker.HYPE -> txf("hype {0} %", r.hype ?: 0)
    Blocker.ONE_PER_INDEX -> if (r.asset.type == com.vibestocks.core.AssetType.STOCK) tx("same company is listed twice") else tx("a better fund has the same index")
}

private fun whyNotIn(p: Preset?, s: UiState, r: Row): String {
    val m = r.metrics
    if (p == null || m == null || r.score == null) return tx("not scored")
    return when (p) {
        Preset.NEVER_LOST_QUARTER -> when {
            m.lostQuarters == null -> tx("under 3 years of history")
            m.lostQuarters!! > 0 -> txf("{0} of 12 quarters down", m.lostQuarters)
            else -> tx("hardly moves")
        }
        Preset.LONGEST_STREAK -> if (m.upQuarterStreak < UiState.MIN_STREAK) txf("{0} quarters up in a row", m.upQuarterStreak) else tx("hardly moves")
        Preset.NEVER_LOST_5Y -> if (m.positive5y == null) tx("under 5 years of history") else txf("only {0} up over 5 years", pct(m.positive5y, 0))
        Preset.SMOOTHEST -> txf("not among the {0} smoothest", UiState.SMOOTHEST_COUNT)
        Preset.BOUNCE_BACK -> txf("longest recovery {0}", months(m.longestRecoveryMonths))
        Preset.SHALLOW -> txf("deepest fall {0}", pct(m.maxDrawdown, 0))
        Preset.STEADY_DIVIDEND -> if (!r.pays) tx("pays no dividend") else txf("raised {0} years in a row", r.dividends?.raisedYears ?: 0)
        Preset.HIGH_DIVIDEND -> if (!r.pays) tx("pays no dividend") else txf("yield {0}", pct(r.dividends?.yield))
    }
}

@Composable
private fun Tip() = Small(tx("Tip: the ISIN (12 characters, such as DE0007030009) or the symbol works best."))

@Composable
private fun Small(text: String, modifier: Modifier = Modifier) =
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier)

@Composable
private fun HelpCard(title: String?, content: @Composable () -> Unit) {
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.padding(16.dp)) {
            if (title != null) Text(title, fontFamily = Display, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 6.dp))
            content()
        }
    }
}

/** An outlined line under the results with one thing to tap. */
@Composable
private fun HintLine(text: String, action: String, strong: Boolean = false, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Surface(
        onClick = onClick, shape = MaterialTheme.shapes.medium, color = c.background, border = BorderStroke(1.dp, c.outlineVariant),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(text, style = MaterialTheme.typography.bodyMedium, color = if (strong) c.onSurface else c.onSurfaceVariant, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(10.dp))
            Text(
                action, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = c.primary,
                maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = if (strong) Modifier.weight(2f, fill = false) else Modifier,
            )
        }
    }
}
