package com.vibestocks.app.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vibestocks.core.AssetType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RankingScreen(state: UiState, vm: RankingViewModel, onOpen: (String) -> Unit) {
    var showInfo by remember { mutableStateOf(false) }
    var showAdd by remember { mutableStateOf(false) }
    val visible = state.visible
    val listState = rememberLazyListState()
    // Rows move while prices load or when the sort/filter changes; keep the top of the ranking in view.
    LaunchedEffect(state.sort, state.type, state.broker, state.minYears, state.query, state.refreshing) {
        listState.scrollToItem(0)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("VibeStocks") },
                actions = {
                    IconButton(onClick = { vm.load(force = true) }) { Icon(Icons.Default.Refresh, "Refresh prices") }
                    IconButton(onClick = { showInfo = true }) { Icon(Icons.Default.Info, "How the score works") }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAdd = true }) { Icon(Icons.Default.Add, "Add a symbol") }
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            if (state.refreshing) {
                val total = state.rows.size.coerceAtLeast(1)
                LinearProgressIndicator(
                    progress = { 1f - state.loadingCount.toFloat() / total },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Filters(state, vm)
            LazyColumn(state = listState, contentPadding = PaddingValues(bottom = 96.dp)) {
                itemsIndexed(visible, key = { _, r -> r.asset.symbol }) { i, r ->
                    AssetRow(rank = if (r.metrics != null) i + 1 else null, row = r, onClick = { onOpen(r.asset.symbol) })
                    HorizontalDivider()
                }
                item {
                    Text(
                        "Display only, not financial advice. Past performance does not predict future returns.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        }
    }
    if (showInfo) InfoDialog { showInfo = false }
    if (showAdd) AddDialog(state, onDismiss = { showAdd = false }, onAdd = { s, t, b -> vm.addAsset(s, t, b); showAdd = false })
}

@Composable
private fun Filters(state: UiState, vm: RankingViewModel) {
    Column(Modifier.padding(horizontal = 12.dp)) {
        OutlinedTextField(
            value = state.query,
            onValueChange = vm::setQuery,
            leadingIcon = { Icon(Icons.Default.Search, null) },
            placeholder = { Text("Search name, symbol or ISIN") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TypeFilter.entries.forEach { t ->
                FilterChip(selected = state.type == t, onClick = { vm.setType(t) }, label = { Text(t.label) })
            }
            Dropdown(
                label = "Broker: " + (state.brokers.firstOrNull { it.id == state.broker }?.name ?: "Any"),
                options = listOf<Pair<String?, String>>(null to "Any") + state.brokers.map { it.id to it.name },
                onPick = vm::setBroker,
            )
        }
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Dropdown(
                label = "Sort: " + state.sort.label,
                options = SortKey.entries.map { it to it.label },
                onPick = vm::setSort,
            )
            Dropdown(
                label = "History ≥ ${state.minYears} y",
                options = listOf(0, 5, 10, 15, 20).map { it to "At least $it years" },
                onPick = vm::setMinYears,
            )
        }
    }
}

@Composable
private fun <T> Dropdown(label: String, options: List<Pair<T, String>>, onPick: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        AssistChip(
            onClick = { open = true },
            label = { Text(label) },
            trailingIcon = { Icon(Icons.Default.ArrowDropDown, null) },
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { (v, text) ->
                DropdownMenuItem(text = { Text(text) }, onClick = { onPick(v); open = false })
            }
        }
    }
}

@Composable
private fun AssetRow(rank: Int?, row: Row, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            rank?.toString() ?: "",
            modifier = Modifier.width(32.dp),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(row.asset.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                Spacer(Modifier.width(6.dp))
                Text(
                    if (row.asset.type == AssetType.ETF) "ETF" else "Stock",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(4.dp)).padding(horizontal = 4.dp),
                )
            }
            val m = row.metrics
            val sub = when {
                m != null -> "${row.asset.symbol} · ${pct(m.cagr, signed = true)}/yr · ${pct(m.positiveYears, 0)} years up · max drop ${pct(m.maxDrawdown, 0)} · ${years(m.years)}"
                row.loading -> "${row.asset.symbol} · loading…"
                else -> "${row.asset.symbol} · ${row.error ?: "no data"}"
            }
            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        when {
            row.score != null -> ScoreBadge(row.score.total)
            row.loading -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        }
    }
}

@Composable
fun ScoreBadge(score: Double, big: Boolean = false) {
    Box(
        Modifier.background(scoreColor(score), RoundedCornerShape(8.dp)).padding(horizontal = if (big) 14.dp else 8.dp, vertical = if (big) 8.dp else 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            score.toInt().toString(),
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = if (big) 28.sp else 15.sp,
        )
    }
}

@Composable
private fun InfoDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("OK") } },
        title = { Text("How the score works") },
        text = {
            Text(
                """
                The score (0–100) rewards assets that grew fast AND steadily:

                • Growth, 30 pts: yearly growth rate (CAGR). 15 %/yr or more = full points.
                • Steadiness, 20 pts: how close the price follows a straight upward trend line (R² on a log chart).
                • Positive years, 15 pts: share of calendar years that ended up.
                • Positive 5-year periods, 15 pts: share of all 5-year windows that ended up.
                • Positive months, 10 pts: 50 % = 0, 75 % or more = full.
                • Max drop, 10 pts: no drop = full, a 60 % drop or worse = 0.

                Less than 10 years of history lowers the score a little.

                Prices: Yahoo Finance (free, unofficial, end-of-day, adjusted for dividends and splits, in each listing's own currency). Cached for 24 h.

                Broker lists are curated by hand and approximate. Check the broker's app before buying.

                Display only, not financial advice.
                """.trimIndent(),
            )
        },
    )
}

@Composable
private fun AddDialog(state: UiState, onDismiss: () -> Unit, onAdd: (String, AssetType, List<String>) -> Unit) {
    var symbol by remember { mutableStateOf("") }
    var etf by remember { mutableStateOf(false) }
    val picked = remember { mutableStateListOf<String>() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add a stock or ETF") },
        confirmButton = { TextButton(enabled = symbol.isNotBlank(), onClick = { onAdd(symbol, if (etf) AssetType.ETF else AssetType.STOCK, picked.toList()) }) { Text("Add") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        text = {
            Column {
                OutlinedTextField(symbol, { symbol = it }, label = { Text("Yahoo Finance symbol") }, singleLine = true)
                Text(
                    "Examples: AAPL, SAP.DE, EUNL.DE, NESN.SW. Find symbols on finance.yahoo.com.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(vertical = 4.dp),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(selected = !etf, onClick = { etf = false }, label = { Text("Stock") })
                    Spacer(Modifier.width(8.dp))
                    FilterChip(selected = etf, onClick = { etf = true }, label = { Text("ETF") })
                }
                Text("Available at:", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
                state.brokers.forEach { b ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(b.id in picked, { if (it) picked += b.id else picked -= b.id })
                        Text(b.name)
                    }
                }
            }
        },
    )
}
