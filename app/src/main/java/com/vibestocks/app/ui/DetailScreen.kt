package com.vibestocks.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vibestocks.core.AssetType
import com.vibestocks.core.Broker
import com.vibestocks.core.BrokerRules
import com.vibestocks.core.Metrics
import com.vibestocks.core.ScoreBreakdown
import com.vibestocks.core.Scoring
import com.vibestocks.core.YearReturn
import java.text.DateFormat
import java.time.LocalDate
import java.util.Date
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    row: Row,
    brokers: List<Broker>,
    rank: Int?,
    lastUpdated: Long?,
    watched: Boolean,
    onToggleWatch: () -> Unit,
    onBack: () -> Unit,
    onRemove: () -> Unit,
    /** The MSCI World ETF, shown next to each crash in the crash test (null while it is not loaded). */
    benchmark: Row? = null,
    /** Open straight on the crash test (used for the README screenshots). */
    startInCrash: Boolean = false,
    /** When the broker fees were checked, e.g. "2026-12-15". */
    feesChecked: String? = null,
    onOpenFees: () -> Unit = {},
) {
    val a = row.asset
    var showCrash by rememberSaveable { mutableStateOf(startInCrash) }
    if (showCrash && row.history != null) {
        BackHandler { showCrash = false }
        CrashScreen(row = row, benchmark = benchmark, onBack = { showCrash = false })
        return
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        a.symbol + " · " + (if (a.type == AssetType.ETF) "ETF" else "Stock") + if (a.custom) " · added" else "",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    IconButton(onClick = onToggleWatch) {
                        Icon(if (watched) Icons.Default.Star else Icons.Default.StarBorder, if (watched) "Remove from watchlist" else "Add to watchlist")
                    }
                    if (a.custom) IconButton(onClick = onRemove) { Icon(Icons.Default.Delete, "Remove") }
                },
            )
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(a.name, style = MaterialTheme.typography.headlineMedium)
                    val idLine = listOfNotNull(a.isin, row.history?.currency, a.region).joinToString(" · ")
                    if (idLine.isNotEmpty()) Text(idLine, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val at = BrokerRules.brokersFor(a, brokers)
                    Text(
                        if (at.isEmpty()) "Broker availability unknown"
                        else "Likely at ${at.size} brokers: " + at.take(4).joinToString { it.name } + if (at.size > 4) " and more (see below)" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                row.score?.let {
                    Column(Modifier.padding(start = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        ScoreRing(it.total, big = true)
                        if (rank != null) Text("Rank $rank", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            val m = row.metrics
            if (m == null) {
                val h = row.history
                when {
                    row.loading -> Text("Loading…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    row.tooShort && h != null -> {
                        // Not an error: a young listing is shown, just not scored yet.
                        Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer) {
                            Text(
                                "Not scored yet: needs 2 years of history.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                        if (h.monthly.size >= 2) Section("Price") { InteractivePriceChart(h) }
                        if (h.monthly.isNotEmpty()) Section("Every month") { MonthlyTable(h.monthly, emptyMap()) }
                    }
                    else -> Text(row.error ?: "No data", color = MaterialTheme.colorScheme.error)
                }
                return@Column
            }

            Section("Price") { InteractivePriceChart(row.history!!) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("Growth / yr", pct(m.cagr, signed = true), Modifier.weight(1f), if (m.cagr >= 0) Positive else Negative)
                StatTile("Years up", pct(m.positiveYears, 0), Modifier.weight(1f))
                StatTile("Max drop", pct(m.maxDrawdown, 0), Modifier.weight(1f), Negative)
            }
            row.dividends?.let { d -> Section("Dividends") { DividendCard(row, d) } }
            Section("Crash test") { CrashCard(row.history!!.monthly, onOpen = { showCrash = true }) }
            Section("Key numbers") { MetricsGrid(m) }
            row.score?.let { Section("Score breakdown") { Breakdown(it) } }
            Section("Calendar years") { YearBars(m.yearReturns) }
            Section("Every month") {
                MonthlyTable(row.history!!.monthly, m.yearReturns.associate { it.year to it.returnPct })
            }
            val at = BrokerRules.brokersFor(a, brokers)
            if (at.isNotEmpty()) Section("Where to buy (approximate)") {
                val c = MaterialTheme.colorScheme
                Row(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                    Text("Cheapest first", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant, modifier = Modifier.weight(1f))
                    Text("Fee for a 1,000 € order", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
                }
                BrokerRules.byCost(at, TYPICAL_ORDER).forEachIndexed { i, b ->
                    if (i > 0) HorizontalDivider(color = c.outlineVariant)
                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(b.name, style = MaterialTheme.typography.bodyMedium, color = if (b.closed) c.onSurfaceVariant else c.onSurface)
                            val extra = listOfNotNull(
                                if (b.closed) "closed, no new accounts" else null,
                                if (b.partial) "selection only" else null,
                                b.note,
                            ).joinToString(" · ")
                            if (extra.isNotEmpty()) Text(extra, style = MaterialTheme.typography.labelSmall, color = if (b.closed) c.error else c.onSurfaceVariant)
                        }
                        val f = b.fees
                        if (f != null && !b.closed) {
                            val cost = f.orderCost(TYPICAL_ORDER)
                            Text(money(cost, f.currency), fontWeight = FontWeight.SemiBold, color = if (cost == 0.0) Positive else c.onSurface,
                                modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }
                Text(
                    "Which broker carries it is estimated from what each broker generally offers" +
                        (checkedDate(feesChecked)?.let { "; fees checked $it" } ?: "") + ". Check the broker's app before buying.",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
                TextButton(onClick = onOpenFees, contentPadding = PaddingValues(0.dp)) {
                    Text("All broker fees", fontWeight = FontWeight.Bold)
                }
            }

            val updated = lastUpdated?.let { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(it)) }
            Text(
                "Source: Yahoo Finance${updated?.let { ", fetched $it" } ?: ""}. Daily stats use the last 5 years. Display only, not financial advice.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurface) {
    Surface(modifier, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(value, fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = color, maxLines = 1)
        }
    }
}

@Composable
private fun MetricsGrid(m: Metrics) {
    val items = listOf(
        "Growth per year (CAGR)" to pct(m.cagr, signed = true),
        "Total return" to pct(m.totalReturn, 0, signed = true),
        "History" to years(m.years) + " since " + LocalDate.now().minusDays((m.years * 365.25).toLong()).year,
        "Positive years" to "${pct(m.positiveYears, 0)} of ${m.fullYears}",
        "Positive 5-year periods" to pct(m.positive5y, 0),
        "Worst 5-year period" to (m.worst5yCagr?.let { pct(it, signed = true) + "/yr" } ?: "–"),
        "Positive months" to pct(m.positiveMonths, 0),
        "Positive days (5 y)" to pct(m.positiveDays, 0),
        "Steadiness (R²)" to String.format(java.util.Locale.US, "%.2f", m.trendR2),
        "Volatility / yr" to pct(m.volatility, 0),
        "Max drop" to pct(m.maxDrawdown, 0),
        "Longest time below a high" to months(m.longestRecoveryMonths) + if (m.stillRecovering) " (ongoing)" else "",
        "Now below high by" to pct(m.currentDrawdown, 0),
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { (k, v) ->
            Row {
                Text(k, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(v, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun Breakdown(s: ScoreBreakdown) {
    val parts = listOf(
        Triple("Growth", s.growth, Scoring.W_GROWTH),
        Triple("Steadiness", s.steadiness, Scoring.W_STEADY),
        Triple("Positive years", s.positiveYears, Scoring.W_POS_YEARS),
        Triple("Positive 5-yr periods", s.positive5y, Scoring.W_POS_5Y),
        Triple("Positive months", s.positiveMonths, Scoring.W_POS_MONTHS),
        Triple("Max drop", s.drawdown, Scoring.W_DRAWDOWN),
    )
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        parts.forEach { (label, v, max) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, Modifier.width(150.dp), style = MaterialTheme.typography.bodySmall)
                Box(Modifier.weight(1f).height(10.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(5.dp))) {
                    Box(Modifier.fillMaxWidth((v / max).toFloat().coerceIn(0f, 1f)).fillMaxHeight().background(MaterialTheme.colorScheme.primary, RoundedCornerShape(5.dp)))
                }
                Text(String.format(java.util.Locale.US, "%4.1f / %.0f", v, max), Modifier.width(72.dp).padding(start = 8.dp), fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun YearBars(years: List<YearReturn>) {
    if (years.isEmpty()) { Text("Not enough data"); return }
    val maxAbs = years.maxOf { abs(it.returnPct) }.coerceAtLeast(0.01)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        years.reversed().forEach { y ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(y.year.toString() + if (y.partial) "*" else "", Modifier.width(52.dp), fontSize = 12.sp)
                // Left half = losses, right half = gains.
                Row(Modifier.weight(1f).height(12.dp)) {
                    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.CenterEnd) {
                        if (y.returnPct < 0) Box(Modifier.fillMaxWidth((abs(y.returnPct) / maxAbs).toFloat()).fillMaxHeight().background(Negative, RoundedCornerShape(3.dp)))
                    }
                    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.CenterStart) {
                        if (y.returnPct > 0) Box(Modifier.fillMaxWidth((y.returnPct / maxAbs).toFloat()).fillMaxHeight().background(Positive, RoundedCornerShape(3.dp)))
                    }
                }
                Text(pct(y.returnPct, 0, signed = true), Modifier.width(56.dp).padding(start = 6.dp), fontSize = 12.sp)
            }
        }
        if (years.any { it.partial }) Text("* year to date", style = MaterialTheme.typography.labelSmall)
    }
}
