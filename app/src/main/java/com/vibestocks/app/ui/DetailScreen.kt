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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.CircularProgressIndicator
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
    /** Open with one number's explanation showing, e.g. "MAX_DROP" (used for the README screenshots). */
    startExplain: String? = null,
    /** When the broker fees were checked, e.g. "2026-12-15". */
    feesChecked: String? = null,
    onOpenFees: () -> Unit = {},
) {
    val a = row.asset
    var showCrash by rememberSaveable { mutableStateOf(startInCrash) }
    // Which number's explanation is open in the bottom sheet (the ⓘ buttons).
    var explain by rememberSaveable { mutableStateOf(Explain.entries.firstOrNull { it.name == startExplain }) }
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
                    val idLine = listOfNotNull(a.isin, row.currency, a.region).joinToString(" · ")
                    if (idLine.isNotEmpty()) Text(idLine, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val at = BrokerRules.brokersFor(a, brokers)
                    Text(
                        if (at.isEmpty() && a.brokers == listOf("-")) "Usually not sold by German brokers"
                        else if (at.isEmpty()) "Broker availability unknown"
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

            val full = row.history
            if (full != null) Section("Price") { InteractivePriceChart(full) }
            else Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer) {
                // A big-list asset: the ranking's numbers are here already, the chart needs the full history.
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (row.fullError == null) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text(
                        row.fullError ?: "Loading the full price history…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (row.fullError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = if (row.fullError == null) 12.dp else 0.dp),
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("Growth / yr", pct(m.cagr, signed = true), Modifier.weight(1f), if (m.cagr >= 0) Positive else Negative) { explain = Explain.GROWTH }
                StatTile("Years up", pct(m.positiveYears, 0), Modifier.weight(1f)) { explain = Explain.YEARS_UP }
                StatTile("Max drop", pct(m.maxDrawdown, 0), Modifier.weight(1f), Negative) { explain = Explain.MAX_DROP }
            }
            if (full != null) row.dividends?.let { d -> Section("Dividends", onInfo = { explain = Explain.DIVIDENDS }) { DividendCard(row, d) } }
            if (full != null) Section("Crash test", onInfo = { explain = Explain.CRASH }) { CrashCard(full.monthly, onOpen = { showCrash = true }) }
            Section("Key numbers", onInfo = { explain = Explain.KEY_NUMBERS }) { MetricsGrid(m) }
            row.score?.let { Section("Score breakdown", onInfo = { explain = Explain.SCORE }) { Breakdown(it) } }
            if (full != null) {
                Section("Calendar years", onInfo = { explain = Explain.YEARS }) { YearBars(m.yearReturns) }
                Section("Every month", onInfo = { explain = Explain.MONTHS }) {
                    MonthlyTable(full.monthly, m.yearReturns.associate { it.year to it.returnPct })
                }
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
    val open = explain
    val met = row.metrics
    if (open != null && met != null) {
        ExplainSheet(open, row.asset.name, met, row.score, onCrash = { explain = null; showCrash = true }, onDismiss = { explain = null })
    }
}

@Composable
private fun Section(title: String, onInfo: (() -> Unit)? = null, content: @Composable () -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                if (onInfo != null) InfoButton("What is $title?", onInfo)
            }
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurface, onInfo: () -> Unit) {
    Surface(onClick = onInfo, modifier = modifier, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                Icon(Icons.Outlined.Info, "What is $label?", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp).size(14.dp))
            }
            Text(value, fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = color, maxLines = 1)
        }
    }
}

/** The numbers on the detail page that have an ⓘ. */
private enum class Explain { GROWTH, YEARS_UP, MAX_DROP, DIVIDENDS, CRASH, KEY_NUMBERS, SCORE, YEARS, MONTHS }

private fun pts(v: Double, max: Double) = String.format(java.util.Locale.US, "%.1f of %.0f", v, max)

/** What a number means, with this asset's own figures and its points in the score. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExplainSheet(what: Explain, name: String, m: Metrics, s: ScoreBreakdown?, onCrash: () -> Unit, onDismiss: () -> Unit) {
    val c = MaterialTheme.colorScheme
    var value: String? = null
    var valueColor: Color = c.onSurface
    val facts = mutableListOf<Pair<String, String>>()
    val title: String
    val body: String
    when (what) {
        Explain.GROWTH -> {
            title = "Growth per year"; value = pct(m.cagr, signed = true); valueColor = if (m.cagr >= 0) Positive else Negative
            body = "How much $name grew per year on average over ${years(m.years)}, with dividends reinvested (CAGR). " +
                "In total that is ${pct(m.totalReturn, 0, signed = true)}."
            s?.let { facts += "Points in the score" to pts(it.growth, Scoring.W_GROWTH) }
            facts += "Full points at" to "15 %/yr or more"
            facts += "No points at" to "0 %/yr or less"
        }
        Explain.YEARS_UP -> {
            title = "Years up"; value = pct(m.positiveYears, 0)
            val up = Math.round(m.positiveYears * m.fullYears)
            body = "The share of full calendar years that ended higher: $up of ${m.fullYears}. The year so far doesn't count yet."
            s?.let { facts += "Points in the score" to pts(it.positiveYears, Scoring.W_POS_YEARS) }
            facts += "Positive 5-year periods" to pct(m.positive5y, 0)
            s?.let { facts += "Their points" to pts(it.positive5y, Scoring.W_POS_5Y) }
            facts += "Positive months" to pct(m.positiveMonths, 0)
        }
        Explain.MAX_DROP -> {
            title = "Max drop"; value = pct(m.maxDrawdown, 0); valueColor = Negative
            body = "The deepest fall from a high, on month-end prices. The longest time $name stayed below an old high was " +
                months(m.longestRecoveryMonths) + (if (m.stillRecovering) ", and it is still below it." else ".")
            s?.let { facts += "Points in the score" to pts(it.drawdown, Scoring.W_DRAWDOWN) }
            facts += "Full points at" to "no drop"
            facts += "No points from" to "a 60 % drop"
            facts += "Now below its high by" to pct(m.currentDrawdown, 0)
        }
        Explain.DIVIDENDS -> { title = "Dividends"; body = HelpTopic.DIVIDENDS.body.joinToString("\n\n") }
        Explain.CRASH -> { title = "Crash test"; body = HelpTopic.CRASH.body.dropLast(1).joinToString("\n\n") }
        Explain.KEY_NUMBERS -> {
            title = "Key numbers"
            body = "• Steadiness (R²): how closely the price follows a straight upward line on a log chart. 1.0 is perfectly steady.\n" +
                "• Volatility / yr: how much the price swings in a typical year. Lower is calmer.\n" +
                "• Worst 5-year period: the weakest growth per year over any 5 years in a row.\n" +
                "• Longest time below a high: the longest wait to get back to an old high.\n" +
                "• Positive days: the share of trading days that ended up, over the last 5 years."
        }
        Explain.SCORE -> {
            title = "Score breakdown"; value = s?.let { String.format(java.util.Locale.US, "%.0f", it.total) }
            body = "The score rewards growing fast AND steadily. Each bar shows how many of its points $name earned." +
                if (m.years < 10) " Its history is under 10 years, so the total is scaled down a little (×0.85 at 2 years, up to ×1.0 at 10 years)." else ""
            facts += "Growth" to "up to 30"
            facts += "Steadiness" to "up to 20"
            facts += "Positive years" to "up to 15"
            facts += "Positive 5-year periods" to "up to 15"
            facts += "Positive months" to "up to 10"
            facts += "Max drop" to "up to 10"
        }
        Explain.YEARS -> {
            title = "Calendar years"
            body = "One bar per calendar year: how much it gained (green, right) or lost (red, left), with dividends reinvested. A year marked * is the year so far."
        }
        Explain.MONTHS -> {
            title = "Every month"
            body = "Every month of every year, green when it ended higher and red when it ended lower. Handy to spot bad stretches and how often they came."
        }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = c.surfaceContainerHigh) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 22.dp, end = 22.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                value?.let { Text("  $it", fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = valueColor) }
            }
            Text(body, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
            if (facts.isNotEmpty()) Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                facts.forEach { (k, v) ->
                    Row {
                        Text(k, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                        Text(v, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            if (what == Explain.MAX_DROP || what == Explain.CRASH) {
                OutlinedButton(onClick = onCrash, modifier = Modifier.padding(top = 4.dp)) { Text("Open crash test") }
            }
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
