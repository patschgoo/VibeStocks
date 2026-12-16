package com.vibestocks.app.ui

import com.vibestocks.core.tx
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Start screen: the watchlist as cards and the ready-made lists. */
@Composable
fun HomeScreen(
    state: UiState,
    onOpen: (String) -> Unit,
    onCollection: (Preset) -> Unit,
    onRetry: () -> Unit,
    onUpdate: () -> Unit,
    onHelp: () -> Unit = {},
    onSettings: () -> Unit = {},
    onBrowser: () -> Unit = {},
) {
    val c = MaterialTheme.colorScheme
    // The title scrolls away with the page, like on every tab.
    val title = @Composable {
        ScrollingTitle(tx("Home"), tx("Watchlist and collections"), actions = {
            IconButton(onClick = onSettings) { Icon(Icons.Outlined.Settings, tx("Settings")) }
            IconButton(onClick = onHelp) { Icon(Icons.AutoMirrored.Outlined.HelpOutline, tx("Help")) }
            Spacer(Modifier.width(4.dp))
        })
    }
    Scaffold { pad ->
        if (state.noData) {
            Column(Modifier.padding(pad)) { title(); NoConnection(onRetry = onRetry) }
            return@Scaffold
        }
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            title()
            UpdateCard(state, onUpdate = onUpdate, onBrowser = onBrowser, modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp))
            StatusCard(state, onRetry = onRetry, modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp))
            Text(tx("Watchlist"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 16.dp, top = 4.dp, bottom = 8.dp))
            val watched = state.rows.filter { it.asset.symbol in state.watchlist }
            if (watched.isEmpty()) {
                Surface(Modifier.fillMaxWidth().padding(horizontal = 16.dp), shape = MaterialTheme.shapes.medium, color = c.surfaceContainer) {
                    Text(
                        tx("Nothing here yet. Open a stock or ETF in the ranking and tap the star to keep an eye on it."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            } else {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(watched, key = { it.asset.symbol }) { r -> WatchCard(r, state.earnings[r.asset.symbol]) { onOpen(r.asset.symbol) } }
                }
            }
            Text(tx("Collections"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 16.dp, top = 20.dp, bottom = 8.dp))
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Preset.entries.forEach { col ->
                    // The number is what the ranking shows when tapped; younger members are mentioned, not counted.
                    val (shown, younger) = state.memberCounts(col)
                    Surface(onClick = { onCollection(col) }, shape = MaterialTheme.shapes.medium, color = c.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(40.dp).background(c.primaryContainer, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                                // Smaller number, and 4-digit counts shrink to fit the square instead of filling it edge to edge.
                                FitText(shown.toString(), Modifier.padding(horizontal = 4.dp), fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = c.onPrimaryContainer, minScale = 0.5f)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(col.label, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(
                                    if (younger > 0) String.format(com.vibestocks.core.Lang.locale, tx("%,d shown · %,d more under %d years"), shown, younger, state.minYears) else col.sub,
                                    style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(Icons.Default.ChevronRight, null, tint = c.onSurfaceVariant)
                        }
                    }
                }
            }
            Text(
                tx("Display only, not financial advice. Past performance does not predict future returns."),
                style = MaterialTheme.typography.bodySmall,
                color = c.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
            )
        }
    }
}

@Composable
private fun WatchCard(row: Row, earningsDay: Long?, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Surface(onClick = onClick, shape = RoundedCornerShape(20.dp), color = c.surfaceContainer, modifier = Modifier.width(160.dp)) {
        Column(Modifier.padding(14.dp)) {
            // Up to two lines, so "iShares Core MSCI World" and "iShares Core S&P 500" can be told apart.
            Row(verticalAlignment = Alignment.Top) {
                Text(row.asset.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                row.score?.let {
                    Spacer(Modifier.width(6.dp))
                    ScoreChip(it.total)
                }
            }
            Sparkline(row.spark, Modifier.padding(vertical = 8.dp).fillMaxWidth().height(40.dp), months = 12)
            val year = row.metrics?.yearReturns?.lastOrNull()
            val perYear = row.metrics?.cagr?.takeIf { row.issue == null }
            if (year == null && perYear != null) {
                // A big-list asset carries no calendar years until its full history loads.
                Row {
                    Text(tx("Per year "), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                    Text(pct(perYear, signed = true), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = if (perYear >= 0) Positive else Negative)
                }
            } else if (year == null) {
                Text(if (row.loading) tx("Loading…") else tx("No data"), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            } else {
                Row {
                    Text(if (year.partial) tx("This year ") else "${year.year} ", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                    Text(
                        pct(year.returnPct, signed = true),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (year.returnPct >= 0) Positive else Negative,
                    )
                }
            }
            earningsDay?.let { ResultsTag(it, Modifier.padding(top = 6.dp)) }
        }
    }
}
