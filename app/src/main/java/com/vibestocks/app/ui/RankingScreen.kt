package com.vibestocks.app.ui

import com.vibestocks.core.txf
import com.vibestocks.core.tx
import androidx.compose.foundation.background
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.scaleOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vibestocks.core.AssetType
import com.vibestocks.core.Kinds
import com.vibestocks.core.Metrics
import com.vibestocks.core.SearchHelp
import com.vibestocks.core.YahooParser
import kotlinx.coroutines.delay
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RankingScreen(
    state: UiState,
    vm: RankingViewModel,
    dark: Boolean,
    onToggleTheme: () -> Unit,
    classic: Boolean,
    onSetClassic: (Boolean) -> Unit,
    onOpen: (String) -> Unit,
    /** Opens the broker fee comparison. */
    onOpenFees: () -> Unit = {},
    /** Opens the Help screen. */
    onOpenHelp: () -> Unit = {},
    /** Opens the Settings dialog (shared with Home). */
    onOpenSettings: () -> Unit = {},
    /** Open on the price filter sheet (--es pricesheet 1 for CI). */
    startWithPriceSheet: Boolean = false,
    /** Goes up by one each time the Ranking tab is tapped while it is already open: jump to the top. */
    scrollToTop: Int = 0,
) {
    var showPrice by rememberSaveable { mutableStateOf(startWithPriceSheet) }
    var showAdd by remember { mutableStateOf(false) }
    val visible = state.visible
    val hidden = remember(state) { state.hidden(visible) }
    val lookup = rememberSearchLookup(state, vm, empty = visible.isEmpty() && hidden.isEmpty())
    // Region drives the broker estimate. A search by ISIN is kept with the asset, so the same search finds it again.
    val add = { s: String, t: AssetType, name: String?, searched: String? ->
        val sym = s.trim().uppercase()
        vm.addAsset(sym, t, emptyList(), name = name, region = SearchHelp.region(sym), isin = searched?.let(SearchHelp::isin))
        // Show the new asset straight away: the ranking's filters could hide it.
        onOpen(sym)
    }
    val listState = rememberLazyListState()
    // Rows move while prices load or when the sort/filter changes; keep the top of the ranking in view.
    // Coming back from a detail page or another tab is not a change, so the list stays where it was.
    val listKey = listOf(state.sort, state.type, state.broker, state.minYears, state.query, state.refreshing, state.collection, state.watchOnly, state.maxPrice, state.onePerIndex, state.hideHyped, state.showCashLike).joinToString("|")
    var lastListKey by rememberSaveable { mutableStateOf<String?>(null) }
    // The whole page scrolls, title and filters included. Scrolling back up a little brings the search and
    // the filter row back as a bar on top (the "quick bar"); scrolling down or reaching the top hides it.
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    var quick by remember { mutableStateOf(false) }
    var quickHeight by remember { mutableIntStateOf(0) }
    val nearTop by remember { derivedStateOf { listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset < with(density) { 140.dp.toPx() } } }
    val headerOut by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 } }
    LaunchedEffect(nearTop) { if (nearTop) quick = false }
    val quickScroll = remember {
        object : NestedScrollConnection {
            // Only the finger's (and fling's) scrolling arrives here, never a jump made in code.
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y > 6f && !nearTop) quick = true
                else if (available.y < -6f) quick = false
                return Offset.Zero
            }
        }
    }
    LaunchedEffect(listKey) {
        if (lastListKey != null && lastListKey != listKey) {
            if (quick && quickHeight > 0) {
                // Changed from the quick bar: show the first row right under it and keep the bar.
                listState.scrollToItem(1)
                listState.scrollBy(-quickHeight.toFloat())
            } else listState.scrollToItem(0)
        }
        lastListKey = listKey
    }
    var seenTop by rememberSaveable { mutableIntStateOf(scrollToTop) }
    LaunchedEffect(scrollToTop) {
        if (scrollToTop != seenTop) {
            seenTop = scrollToTop
            quick = false
            listState.animateScrollToItem(0)
        }
    }

    val title = @Composable {
        ScreenTitle(
            title = tx("VibeStocks"),
            subtitle = rankingSubtitle(state),
            actions = {
                IconButton(onClick = onToggleTheme) {
                    Icon(if (dark) Icons.Default.LightMode else Icons.Default.DarkMode, if (dark) tx("Switch to light mode") else tx("Switch to dark mode"))
                }
                IconButton(onClick = { vm.load(force = true) }) { Icon(Icons.Default.Refresh, tx("Refresh prices")) }
                IconButton(onClick = onOpenSettings) { Icon(Icons.Default.Settings, tx("Settings")) }
                FilledIconButton(onClick = { showAdd = true }) { Icon(Icons.Default.Add, tx("Add a stock or ETF")) }
                Spacer(Modifier.width(8.dp))
            },
            // It sits inside the scrolling list; the Scaffold already keeps it below the status bar.
            windowInsets = WindowInsets(0, 0, 0, 0),
        )
    }

    Scaffold { pad ->
        if (state.noData) {
            Column(Modifier.padding(pad)) {
                title()
                NoConnection(onRetry = vm::retry)
            }
            return@Scaffold
        }
        val pickedBroker = state.brokers.firstOrNull { it.id == state.broker }
        Box(Modifier.padding(pad).fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().nestedScroll(quickScroll),
                // Room for the fee bar, so it never hides the last row.
                contentPadding = PaddingValues(bottom = if (pickedBroker != null) 84.dp else 24.dp),
                verticalArrangement = Arrangement.spacedBy(if (classic) 0.dp else 8.dp),
            ) {
                // Title, search, chips, filters and notes scroll away with the list.
                item(key = "header") {
                    Column {
                        title()
                        Filters(state, vm, onPrice = { showPrice = true })
                        val max = state.maxPrice
                        if (max != null && !state.fractionHintSeen) FractionHint(
                            max,
                            onShowAll = { vm.setMaxPrice(null) },
                            onGotIt = vm::dismissFractionHint,
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                        )
                        StatusCard(state, onRetry = vm::retry, modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp))
                    }
                }
                val divSort = state.sort.dividend
                // When sorting by dividends, the assets that pay nothing follow under their own heading.
                val firstNonPayer = if (divSort) visible.indexOfFirst { it.score != null && !state.divLeads(it) } else -1
                val nonPayers = if (firstNonPayer >= 0) visible.count { it.score != null && !state.divLeads(it) } else 0
                itemsIndexed(visible, key = { _, r -> r.asset.symbol }) { i, r ->
                    if (i == firstNonPayer) {
                        Text(
                            if (state.sort == SortKey.DIV_YIELD) txf("Don't pay out, or yield unknown · {0}", nonPayers) else txf("Don't pay out · {0}", nonPayers),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = if (classic) 16.dp else 20.dp, top = 12.dp, bottom = 4.dp),
                        )
                    }
                    val rank = if (r.score != null && (!divSort || state.divLeads(r))) i + 1 else null
                    val watched = r.asset.symbol in state.watchlist
                    // Shown only because of the search: say it has less history than the filter asks for.
                    val young = r.metrics?.takeIf { it.years < state.minYears }?.let { years(it.years) }
                    if (classic) {
                        ClassicRow(rank = rank, row = r, price = sharePrice(state, r), watched = watched, dim = divSort && !state.divLeads(r), young = young, earningsDay = state.earnings[r.asset.symbol], onClick = { onOpen(r.asset.symbol) })
                        HorizontalDivider()
                    } else {
                        Box(Modifier.padding(horizontal = 16.dp)) {
                            AssetRow(rank = rank, row = r, price = sharePrice(state, r), sort = state.sort, watched = watched, dim = divSort && !state.divLeads(r), young = young, earningsDay = state.earnings[r.asset.symbol], onClick = { onOpen(r.asset.symbol) })
                        }
                    }
                }
                // Nothing found, or something missing: says why and offers the next step.
                if (state.query.isNotBlank()) item(key = "search help") {
                    SearchHelpSection(
                        state, vm, visible, hidden, lookup,
                        onAdd = { h -> add(h.symbol, h.type, h.name, state.query) },
                        onOpen = onOpen,
                    ) { r, why ->
                        val price = sharePrice(state, r)
                        val watched = r.asset.symbol in state.watchlist
                        val faded = why.isNotEmpty()
                        if (classic) {
                            ClassicRow(rank = null, row = r, price = price, watched = watched, dim = faded, young = null, earningsDay = null, why = why, onClick = { onOpen(r.asset.symbol) })
                            HorizontalDivider()
                        } else Box(Modifier.padding(horizontal = 16.dp)) {
                            AssetRow(rank = null, row = r, price = price, sort = state.sort, watched = watched, dim = faded, young = null, earningsDay = null, why = why, onClick = { onOpen(r.asset.symbol) })
                        }
                    }
                }
                item {
                    Text(
                        tx("Display only, not financial advice. Past performance does not predict future returns."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    )
                }
            }
        // Scrolled back up a little: search and the filter row, without scrolling all the way.
        AnimatedVisibility(
            visible = quick,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Surface(color = MaterialTheme.colorScheme.background, shadowElevation = 6.dp, modifier = Modifier.fillMaxWidth().onSizeChanged { quickHeight = it.height }) {
                Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 6.dp)) {
                    SearchField(state, vm)
                    FilterRow(state, vm, onPrice = { showPrice = true })
                }
            }
        }
        // Once the filters are out of sight: one tap back to the top.
        AnimatedVisibility(
            visible = headerOut,
            enter = scaleIn() + fadeIn(),
            exit = scaleOut() + fadeOut(),
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = if (pickedBroker != null) 84.dp else 16.dp),
        ) {
            SmallFloatingActionButton(
                onClick = { quick = false; scope.launch { listState.animateScrollToItem(0) } },
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ) { Icon(Icons.Default.ArrowUpward, tx("Back to the top")) }
        }
        // While a broker filter is on, its fees stay in view; tap for every broker.
        if (pickedBroker != null) FeeBar(
            pickedBroker,
            Modifier.align(Alignment.BottomCenter).padding(horizontal = 12.dp, vertical = 10.dp),
            onClick = onOpenFees,
        )
        }
    }
    if (showPrice) PriceSheet(state, onApply = { p, h -> vm.setMaxPrice(p); vm.setHideHyped(h); showPrice = false }, onDismiss = { showPrice = false })
    if (showAdd) AddDialog(vm, onDismiss = { showAdd = false }, onAdd = { s, t, name ->
        showAdd = false
        add(s, t, name, null)
    })
}

@Composable
private fun Filters(state: UiState, vm: RankingViewModel, onPrice: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.padding(horizontal = 16.dp)) {
        SearchField(state, vm)
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TypeFilter.entries.forEach { t ->
                VibeChip(selected = state.type == t, onClick = { vm.setType(t) }, label = t.label)
            }
            VibeChip(
                selected = state.watchOnly,
                onClick = { vm.setWatchOnly(!state.watchOnly) },
                label = tx("Watchlist"),
                leadingIcon = { Icon(Icons.Default.Star, null, Modifier.size(16.dp)) },
            )
        }
        // Ready-made lists: tap one to see only its members, tap again to see everything.
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // The same index from many fund companies (and one company listed twice) fills the top; one is enough.
            VibeChip(selected = state.onePerIndex, onClick = { vm.setOnePerIndex(!state.onePerIndex) }, label = tx("One per index"))
            Preset.entries.forEach { p ->
                VibeChip(
                    selected = state.collection == p,
                    onClick = { vm.setCollection(if (state.collection == p) null else p) },
                    label = p.label,
                    accent = true,
                )
            }
        }
        FilterRow(state, vm, onPrice)
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                txf("{0} of {1} shown", state.visible.size, state.rows.size),
                style = MaterialTheme.typography.bodySmall,
                color = c.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            if (state.filtered) {
                TextButton(onClick = vm::resetFilters, contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Text(tx("Reset"), fontWeight = FontWeight.Bold)
                }
            } else {
                Spacer(Modifier.height(40.dp))
            }
        }
        if (state.collection == Preset.NEVER_LOST_QUARTER) CashLikeNote(state, vm)
        if (state.sort == SortKey.DIV_YIELD && state.doubtfulYields > 0) {
            Text(
                tx("Yields over 25 % look like data errors and are left out of this sort and High dividends."),
                style = MaterialTheme.typography.bodySmall,
                color = c.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, bottom = 4.dp),
            )
        }
    }
}

/** Says what "Never lost a quarter" counts and lets the cash-like funds it leaves out back in. */
@Composable
private fun CashLikeNote(state: UiState, vm: RankingViewModel) {
    val c = MaterialTheme.colorScheme
    val left = state.cashLikeLeftOut
    Surface(shape = MaterialTheme.shapes.medium, color = c.surfaceContainerHigh, modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(
                when {
                    state.showCashLike -> tx("No losing quarter in the last 3 years. Cash-like funds (money-market and short bonds that hardly move) are included.")
                    left > 0 -> txf("No losing quarter in the last 3 years. {0} cash-like funds left out (money-market and short bonds that hardly move).", left)
                    else -> tx("No losing quarter in the last 3 years (12 calendar quarters, dividends included).")
                },
                style = MaterialTheme.typography.bodySmall,
                color = c.onSurfaceVariant,
            )
            if (state.showCashLike || left > 0) {
                Text(
                    if (state.showCashLike) tx("Hide them") else tx("Show them"),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = c.primary,
                    modifier = Modifier.padding(top = 4.dp).clickable { vm.setShowCashLike(!state.showCashLike) },
                )
            }
        }
    }
}

@Composable
private fun SearchField(state: UiState, vm: RankingViewModel) {
    val c = MaterialTheme.colorScheme
    OutlinedTextField(
        value = state.query,
        onValueChange = vm::setQuery,
        leadingIcon = { Icon(Icons.Default.Search, null) },
        placeholder = { Text(tx("Search name, symbol or ISIN")) },
        singleLine = true,
        shape = CircleShape,
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedContainerColor = c.surfaceContainer,
            focusedContainerColor = c.surfaceContainer,
            unfocusedBorderColor = Color.Transparent,
            focusedBorderColor = c.primary,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun FilterRow(state: UiState, vm: RankingViewModel, onPrice: () -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()).padding(top = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        // First, so a price limit that is on is never scrolled out of sight.
        FiltersChip(state, onClick = onPrice)
        // A filter that is set is drawn dark, like a selected chip, so it is obvious what is on.
        Dropdown(
            label = state.sort.label,
            set = state.sort != UiState.DEFAULT_SORT,
            options = SortKey.entries.map { it to it.label },
            onPick = vm::setSort,
        )
        Dropdown(
            label = txf("≥ {0} y", state.minYears),
            set = state.minYears != UiState.DEFAULT_MIN_YEARS,
            options = listOf(0, 5, 10, 15, 20).map { it to txf("At least {0} years of history", it) },
            onPick = vm::setMinYears,
        )
        Dropdown(
            label = state.brokers.firstOrNull { it.id == state.broker }?.name ?: tx("Any broker"),
            set = state.broker != null,
            options = listOf<Pair<String?, String>>(null to tx("Any broker")) + state.brokers.map { it.id to it.name },
            onPick = vm::setBroker,
            current = state.broker,
            // Each broker's fee right in the menu, so brokers can be compared while choosing.
            sub = { id -> state.brokers.firstOrNull { it.id == id }?.let(::brokerMenuLine) },
            muted = { id -> state.brokers.firstOrNull { it.id == id }?.closed == true },
        )
    }
}

@Composable
private fun <T> Dropdown(
    label: String,
    set: Boolean,
    options: List<Pair<T, String>>,
    onPick: (T) -> Unit,
    current: T? = null,
    /** A grey second line under an option. */
    sub: (T) -> String? = { null },
    /** Greyed out option (e.g. a closed broker); its second line turns red. */
    muted: (T) -> Boolean = { false },
) {
    var open by remember { mutableStateOf(false) }
    val c = MaterialTheme.colorScheme
    Box {
        AssistChip(
            onClick = { open = true },
            label = { Text(label, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            trailingIcon = { Icon(Icons.Default.ArrowDropDown, null) },
            border = null,
            shape = CircleShape,
            colors = AssistChipDefaults.assistChipColors(
                containerColor = if (set) c.secondary else Color.Transparent,
                labelColor = if (set) c.onSecondary else c.onSurface,
                trailingIconContentColor = if (set) c.onSecondary else c.onSurface,
            ),
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { (v, text) ->
                val line = sub(v)
                val off = muted(v)
                val on = current != null && v == current
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(
                                text,
                                color = when { on -> c.primary; off -> c.onSurfaceVariant; else -> c.onSurface },
                                fontWeight = if (on) FontWeight.SemiBold else null,
                            )
                            if (line != null) Text(line, style = MaterialTheme.typography.bodySmall, color = if (off) c.error else c.onSurfaceVariant)
                        }
                    },
                    onClick = { onPick(v); open = false },
                )
            }
        }
    }
}

/** "2.9 % div", "Reinvests" for a fund that pays nothing, "No dividend" for a stock; null while unknown. */
fun dividendLabel(row: Row): String? {
    val d = row.dividends ?: return null
    return when {
        d.pays -> pct(d.yield) + tx(" div")
        row.asset.type == AssetType.ETF -> tx("Reinvests")
        else -> tx("No dividend")
    }
}

/** The number shown under the mini chart: whatever the list is sorted by. */
private fun sortStat(sort: SortKey, row: Row, m: Metrics): String = when (sort) {
    SortKey.DIV_YIELD -> if (row.pays) pct(row.dividends!!.yield) + tx(" yield") else dividendLabel(row) ?: "–"
    SortKey.DIV_GROWTH -> when {
        !row.pays -> dividendLabel(row) ?: "–"
        row.dividends!!.growth != null -> pct(row.dividends.growth, 0, signed = true) + tx("/yr div")
        else -> tx("new payer")
    }
    SortKey.SCORE, SortKey.CAGR -> pct(m.cagr, signed = true) + tx("/yr")
    SortKey.POS_YEARS -> pct(m.positiveYears, 0) + tx(" yrs up")
    SortKey.POS_5Y -> pct(m.positive5y, 0) + tx(" 5y up")
    SortKey.POS_MONTHS -> pct(m.positiveMonths, 0) + tx(" mo up")
    SortKey.STEADY -> tx("steady ") + String.format(com.vibestocks.core.Lang.locale, "%.2f", m.trendR2)
    SortKey.DRAWDOWN -> pct(m.maxDrawdown, 0) + tx(" fall")
    SortKey.RECOVERY -> months(m.longestRecoveryMonths)
    SortKey.HISTORY -> years(m.years)
    SortKey.QUARTER_STREAK -> txf("{0} in a row", m.upQuarterStreak)
}

@Composable
private fun AssetRow(rank: Int?, row: Row, price: String?, sort: SortKey, watched: Boolean, dim: Boolean, young: String?, earningsDay: Long?, why: List<String> = emptyList(), onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Surface(onClick = onClick, shape = MaterialTheme.shapes.medium, color = c.surfaceContainer, modifier = Modifier.fillMaxWidth().alpha(if (dim) 0.75f else 1f)) {
        Row(
            Modifier.padding(start = 14.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                rank?.toString() ?: "",
                modifier = Modifier.width(28.dp),
                fontFamily = Display,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = c.onSurfaceVariant,
            )
            // Numbers from prices that look wrong aren't shown in the list at all.
            val m = row.metrics?.takeIf { row.issue == null }
            Column(Modifier.weight(1f)) {
                val (name, tag) = nameAndTag(row.asset)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (watched) Icon(Icons.Default.Star, tx("In watchlist"), Modifier.padding(start = 4.dp).size(14.dp), tint = c.primary)
                    if (young != null) YoungTag(young, Modifier.padding(start = 6.dp))
                }
                val type = Kinds.label(row.asset.type)
                val sub = when {
                    row.issue != null -> txf("{0} · {1} · prices look wrong, not ranked", row.asset.symbol, type)
                    m != null -> "${row.asset.symbol} · ${type} · ${years(m.years)}"
                    row.loading -> txf("{0} · {1} · loading…", row.asset.symbol, type)
                    row.tooShort -> txf("{0} · {1} · not scored yet (under 2 y)", row.asset.symbol, type)
                    else -> "${row.asset.symbol} · ${row.error ?: tx("no data")}"
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(sub, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (tag != null) NameTag(tag, row, Modifier.padding(start = 6.dp))
                }
                TagLine(earningsDay, row.hype, 3.dp)
                // The price of one share, so "can I buy a whole one?" is answered at a glance.
                if (why.isNotEmpty()) WhyTags(why)
                else if (price != null) FitText(txf("{0} per {1}", price, Kinds.unit(row.asset.type)), Modifier.padding(top = 2.dp), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, minScale = 0.8f)
            }
            if (m != null) {
                Spacer(Modifier.width(10.dp))
                Column(horizontalAlignment = Alignment.End) {
                    // The streak list shows the last 12 quarters as bars, so the run (and the dip before it) is visible.
                    if (sort == SortKey.QUARTER_STREAK) QuarterBars(row.quarters, Modifier.size(width = 72.dp, height = 22.dp))
                    else Sparkline(row.spark, Modifier.size(width = 60.dp, height = 22.dp))
                    val growth = sort == SortKey.SCORE || sort == SortKey.CAGR
                    FitText(
                        sortStat(sort, row, m),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = when {
                            sort.dividend -> if (row.pays) Positive else c.onSurfaceVariant
                            sort == SortKey.QUARTER_STREAK -> Positive
                            !growth -> c.onSurfaceVariant
                            m.cagr >= 0 -> Positive
                            else -> Negative
                        },
                    )
                    // The payout in every row; left out when the number above already is the yield.
                    val div = dividendLabel(row)
                    if (div != null && sort != SortKey.DIV_YIELD && !(sort == SortKey.DIV_GROWTH && !row.pays)) {
                        FitText(div, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = c.onSurfaceVariant)
                    }
                }
            }
            Spacer(Modifier.width(10.dp))
            when {
                row.score != null -> ScoreRing(row.score.total)
                row.loading -> CircularProgressIndicator(Modifier.padding(13.dp).size(20.dp), strokeWidth = 2.dp)
            }
        }
    }
}

/** The denser list style: every key figure in one line and the score in a box. */
@Composable
private fun ClassicRow(rank: Int?, row: Row, price: String?, watched: Boolean, dim: Boolean, young: String?, earningsDay: Long?, why: List<String> = emptyList(), onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().alpha(if (dim) 0.75f else 1f).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(rank?.toString() ?: "", modifier = Modifier.width(30.dp), style = MaterialTheme.typography.titleSmall, color = c.onSurfaceVariant)
        Column(Modifier.weight(1f)) {
            val (name, tag) = nameAndTag(row.asset)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (watched) Icon(Icons.Default.Star, tx("In watchlist"), Modifier.padding(start = 4.dp).size(14.dp), tint = c.primary)
                if (tag != null) NameTag(tag, row, Modifier.padding(start = 6.dp))
                if (young != null) YoungTag(young, Modifier.padding(start = 6.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    Kinds.label(row.asset.type),
                    fontSize = 10.sp,
                    color = c.onSecondaryContainer,
                    modifier = Modifier.background(c.secondaryContainer, RoundedCornerShape(4.dp)).padding(horizontal = 4.dp),
                )
            }
            val m = row.metrics
            val sub = when {
                row.issue != null -> txf("{0} · prices look wrong, not ranked", row.asset.symbol)
                m != null -> txf("{0}{1} · {2}/yr{3} · {4} years up · deepest fall {5} · {6}", row.asset.symbol, price?.let { " · ${it}" } ?: "", pct(m.cagr, signed = true), dividendLabel(row)?.let { " · ${it}" } ?: "", pct(m.positiveYears, 0), pct(m.maxDrawdown, 0), years(m.years))
                row.loading -> txf("{0} · loading…", row.asset.symbol)
                row.tooShort -> txf("{0} · not scored yet (under 2 y)", row.asset.symbol)
                else -> "${row.asset.symbol} · ${row.error ?: tx("no data")}"
            }
            Text(sub, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            TagLine(earningsDay, row.hype, 2.dp)
            if (why.isNotEmpty()) WhyTags(why)
        }
        Spacer(Modifier.width(8.dp))
        when {
            row.score != null -> Box(
                Modifier.background(scoreColor(row.score.total), RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    row.score.total.toInt().toString(),
                    color = if (LocalDark.current) Color(0xFF06281C) else Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                )
            }
            row.loading -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        }
    }
}

/** The results date and a red hype tag, side by side under a row's name, when either applies. */
@Composable
private fun TagLine(earningsDay: Long?, hype: Int?, top: androidx.compose.ui.unit.Dp) {
    val hot = hype != null && hype >= com.vibestocks.core.Hype.HIGH
    if (earningsDay == null && !hot) return
    Row(Modifier.padding(top = top), verticalAlignment = Alignment.CenterVertically) {
        earningsDay?.let { ResultsTag(it, Modifier.padding(end = 6.dp)) }
        if (hot) HypeTag(hype!!)
    }
}

/** Amber "3 y" on a search hit with less history than the ranking's filter asks for. */
@Composable
internal fun YoungTag(text: String, modifier: Modifier = Modifier) {
    val dark = LocalDark.current
    Text(
        text,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        color = if (dark) Color(0xFFFFC56B) else Color(0xFF7A4B00),
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (dark) Color(0xFF3A2A0A) else Color(0xFFFFE8C2))
            .padding(horizontal = 6.dp, vertical = 1.dp),
    )
}

/**
 * Small tag for the share class or listing in plain words (Pays out, Reinvests, US fund), so it never gets
 * cut off with the name. Tapping it explains the word.
 */
@Composable
fun NameTag(tag: String, row: Row, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val open = LocalOpenWord.current
    val word = Word.forTag(tag)
    val warn = isWarningTag(tag)
    Text(
        plainTag(tag),
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        color = if (warn) c.onErrorContainer else c.onPrimaryContainer,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .then(if (word != null) Modifier.clickable { open(WordAsk(word, tagFacts(word, row))) } else Modifier)
            .background(if (warn) c.errorContainer else c.primaryContainer)
            .padding(horizontal = 6.dp, vertical = 1.dp),
    )
}

/** Settings, opened from the gear on Home and on Ranking. The app version comes first, so updates are easy to find. */
@Composable
fun SettingsDialog(
    state: UiState,
    onUpdate: () -> Unit,
    onCheck: () -> Unit,
    onBrowser: () -> Unit,
    classic: Boolean,
    onSetClassic: (Boolean) -> Unit,
    onShowInfo: () -> Unit,
    onOpenFees: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text(tx("Done")) } },
        dismissButton = { TextButton(onClick = onShowInfo) { Text(tx("Help")) } },
        title = { Text(tx("Settings")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                AppVersionSetting(state, onUpdate = onUpdate, onCheck = onCheck, onBrowser = onBrowser)
                HorizontalDivider(Modifier.padding(top = 16.dp, bottom = 12.dp))
                Text(tx("List style"), style = MaterialTheme.typography.titleSmall)
                Text(
                    tx("Cards show a mini chart and a score ring. Classic shows every key figure in one line and fits more rows."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
                )
                Segmented(listOf(false, true), classic, label = { if (it) tx("Classic") else tx("Cards") }, onPick = onSetClassic)
                HorizontalDivider(Modifier.padding(top = 16.dp, bottom = 12.dp))
                Text(tx("Broker fees"), style = MaterialTheme.typography.titleSmall)
                Text(
                    tx("What an order, a savings plan and custody cost at each broker, cheapest first."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp, bottom = 8.dp),
                )
                androidx.compose.material3.OutlinedButton(onClick = onOpenFees) { Text(tx("Compare broker fees")) }
                HorizontalDivider(Modifier.padding(top = 16.dp, bottom = 12.dp))
                WidgetBackgroundSetting()
            }
        },
    )
}

/** "App version 0.1.62" with the result of the last check and the buttons that fit it. */
@Composable
private fun AppVersionSetting(state: UiState, onUpdate: () -> Unit, onCheck: () -> Unit, onBrowser: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val release = state.newVersion
    val small = MaterialTheme.typography.bodySmall
    val gap = Modifier.padding(top = 2.dp, bottom = 8.dp)
    Text(txf("App version {0}", state.appVersion), style = MaterialTheme.typography.titleSmall)
    when {
        state.updateChecking -> Row(gap, verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
            Text(tx("Checking GitHub…"), style = small, color = c.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp))
        }
        release != null -> {
            Text(
                (if (state.updating) txf("Installing version {0}…", release.name) else txf("Version {0} is ready", release.name)) + sizeText(release.size),
                style = small, color = c.onSurfaceVariant, modifier = gap,
            )
            if (release.notes.isNotEmpty() && state.updateError == null) WhatsNew(release.notes)
        }
        state.checkError != null -> Text(state.checkError, style = small, color = c.error, modifier = gap)
        state.updateChecked -> Row(gap, verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Check, null, tint = c.primary, modifier = Modifier.size(16.dp))
            Text(
                tx("You have the latest version") + (state.updateCheckedAt?.let { txf(" · checked {0}", checkedTime(it)) } ?: ""),
                style = small, color = c.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp),
            )
        }
        else -> Text(tx("Not checked yet."), style = small, color = c.onSurfaceVariant, modifier = gap)
    }
    state.updateError?.let { Text(it, style = small, color = c.error, modifier = gap) }
    when {
        state.updateChecking -> androidx.compose.material3.OutlinedButton(onClick = {}, enabled = false) { Text(tx("Check for updates")) }
        release != null && state.updating -> LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 4.dp))
        release != null && state.updateError != null -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            androidx.compose.material3.Button(onClick = onBrowser) {
                Icon(Icons.AutoMirrored.Filled.OpenInNew, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text(tx("Download in browser"))
            }
            androidx.compose.material3.OutlinedButton(onClick = onUpdate) { Text(tx("Try again")) }
        }
        release != null -> androidx.compose.material3.Button(onClick = onUpdate) { Text(tx("Update now")) }
        else -> androidx.compose.material3.OutlinedButton(onClick = onCheck) { Text(tx("Check for updates")) }
    }
}

/** The "What's new" lines of a waiting update, from its release notes. */
@Composable
fun WhatsNew(notes: List<String>, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Surface(modifier.fillMaxWidth().padding(bottom = 10.dp), shape = RoundedCornerShape(12.dp), color = c.primaryContainer.copy(alpha = 0.5f)) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(tx("What's new"), style = MaterialTheme.typography.labelMedium, color = c.primary, fontWeight = FontWeight.Bold)
            notes.forEach { Text("• ${it}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 2.dp)) }
        }
    }
}

/** " · 14 MB", or nothing when GitHub didn't say. */
fun sizeText(bytes: Long): String = if (bytes > 0) txf(" · {0} MB", (bytes + 500_000) / 1_000_000) else ""

/** "09:14" today, else "14 Dec, 09:14". */
private fun checkedTime(millis: Long): String {
    val t = java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneId.systemDefault())
    val today = t.toLocalDate() == java.time.LocalDate.now()
    return t.format(java.time.format.DateTimeFormatter.ofPattern(if (today) "HH:mm" else "d MMM, HH:mm", com.vibestocks.core.Lang.locale))
}

/** Leveraged, short and knock-out products: a red tag that explains why the app doesn't rank them. */
@Composable
internal fun RiskTag(risk: Kinds.Risk, modifier: Modifier = Modifier) {
    val open = LocalOpenWord.current
    Text(
        risk.tag,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        color = MaterialTheme.colorScheme.onErrorContainer,
        modifier = modifier.clip(RoundedCornerShape(6.dp))
            .clickable { open(WordAsk(Word.forRisk(risk))) }
            .background(MaterialTheme.colorScheme.errorContainer)
            .padding(horizontal = 6.dp, vertical = 1.dp),
    )
}

@Composable
private fun AddDialog(vm: RankingViewModel, onDismiss: () -> Unit, onAdd: (String, AssetType, String?) -> Unit) {
    var query by remember { mutableStateOf("") }
    var hits by remember { mutableStateOf<List<YahooParser.SearchHit>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var searching by remember { mutableStateOf(false) }
    // Search as the user types, with a short pause so we don't call Yahoo on every key.
    LaunchedEffect(query) {
        if (query.trim().length < 2) { hits = emptyList(); error = null; return@LaunchedEffect }
        delay(400)
        searching = true
        vm.search(query.trim())
            .onSuccess { hits = it; error = if (it.isEmpty()) tx("Nothing found") else null }
            .onFailure { error = txf("Search failed: {0}", it.message) }
        searching = false
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tx("Add a stock, ETF or coin")) },
        confirmButton = {
            TextButton(enabled = query.isNotBlank(), onClick = { onAdd(query, AssetType.STOCK, null) }) { Text(tx("Add as symbol")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tx("Cancel")) } },
        text = {
            Column {
                OutlinedTextField(
                    query, { query = it },
                    label = { Text(tx("Name, symbol or ISIN")) },
                    singleLine = true,
                    trailingIcon = { if (searching) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) },
                )
                error?.let { Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp)) }
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    items(hits, key = { it.symbol }) { h ->
                        Column(
                            Modifier.fillMaxWidth().clickable { onAdd(h.symbol, h.type, h.name) }.padding(vertical = 8.dp),
                        ) {
                            val risk = Kinds.risk(h.name)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(h.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                if (risk != null) RiskTag(risk, Modifier.padding(start = 6.dp))
                            }
                            Text(
                                listOfNotNull(h.symbol, Kinds.label(h.type), h.exchange).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        HorizontalDivider()
                    }
                }
                Text(
                    tx("Tip: pick the listing on the exchange you trade on (e.g. XETRA or GER for EUR prices)."),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        },
    )
}

/** "3,512 ranked · updated today 05:20" once the big list is in, else the app's tagline. */
private fun rankingSubtitle(state: UiState): String {
    val built = state.rankingBuilt ?: return tx("Steady growers, ranked")
    val ranked = state.rows.count { it.score != null }
    // The day of the closing prices, so an old list never passes for today's.
    state.pricesDay?.let { d ->
        val day = java.time.LocalDate.ofEpochDay(d).format(java.time.format.DateTimeFormatter.ofPattern("d MMM", com.vibestocks.core.Lang.locale))
        return String.format(com.vibestocks.core.Lang.locale, tx("%,d ranked · %s"), ranked, day)
    }
    val zone = java.time.ZoneId.systemDefault()
    val t = java.time.Instant.ofEpochMilli(built).atZone(zone)
    val today = java.time.LocalDate.now(zone)
    val whenText = when (t.toLocalDate()) {
        today -> tx("today ") + t.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
        today.minusDays(1) -> tx("yesterday")
        else -> t.format(java.time.format.DateTimeFormatter.ofPattern("d MMM", com.vibestocks.core.Lang.locale))
    }
    return String.format(com.vibestocks.core.Lang.locale, tx("%,d ranked · %s"), ranked, whenText)
}

/** Solid or see-through background for the home screen widgets; placed widgets redraw at once. */
@Composable
private fun WidgetBackgroundSetting() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var clear by remember { mutableStateOf(com.vibestocks.app.widget.WidgetStore.transparent(context)) }
    Text(tx("Home screen widgets"), style = MaterialTheme.typography.titleSmall)
    Text(
        tx("Watchlist, One asset and Pick of the day: long-press your home screen, then Widgets, VibeStocks. Their background:"),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
    )
    Segmented(listOf(false, true), clear, label = { if (it) tx("See-through") else tx("Solid") }, onPick = { on ->
        clear = on
        com.vibestocks.app.widget.WidgetStore.setTransparent(context, on)
        scope.launch { com.vibestocks.app.widget.WidgetStore.redraw(context) }
    })
}
