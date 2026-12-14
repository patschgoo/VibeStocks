package com.vibestocks.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vibestocks.core.Broker
import com.vibestocks.core.Metrics
import com.vibestocks.core.PricePoint
import com.vibestocks.core.ScoreBreakdown
import com.vibestocks.core.Scoring
import com.vibestocks.core.YearReturn
import java.text.DateFormat
import java.time.LocalDate
import java.util.Date
import kotlin.math.abs
import kotlin.math.ln

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    row: Row,
    brokers: List<Broker>,
    rank: Int?,
    lastUpdated: Long?,
    onBack: () -> Unit,
    onRemove: () -> Unit,
) {
    val a = row.asset
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(a.symbol) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    if (a.custom) IconButton(onClick = onRemove) { Icon(Icons.Default.Delete, "Remove") }
                },
            )
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(a.name, style = MaterialTheme.typography.headlineSmall)
                    val idLine = listOfNotNull(a.isin, row.history?.currency, a.region).joinToString(" · ")
                    if (idLine.isNotEmpty()) Text(idLine, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val names = a.brokers.mapNotNull { id -> brokers.firstOrNull { it.id == id }?.name }
                    Text(
                        if (names.isEmpty()) "Broker availability unknown" else "Likely at: " + names.joinToString(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                row.score?.let {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        ScoreBadge(it.total, big = true)
                        if (rank != null) Text("#$rank", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            val m = row.metrics
            if (m == null) {
                Text(if (row.loading) "Loading…" else row.error ?: "No data", color = MaterialTheme.colorScheme.error)
                return@Column
            }

            Section("Price (log scale, adjusted)") {
                PriceChart(row.history!!.monthly, Modifier.fillMaxWidth().height(180.dp))
            }
            Section("Key numbers") { MetricsGrid(m) }
            row.score?.let { Section("Score breakdown") { Breakdown(it) } }
            Section("Calendar years") { YearBars(m.yearReturns) }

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
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            content()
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
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        items.forEach { (k, v) ->
            Row {
                Text(k, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(v, fontWeight = FontWeight.Medium)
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
private fun PriceChart(points: List<PricePoint>, modifier: Modifier) {
    val color = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier) {
        if (points.size < 2) return@Canvas
        val xs = points.map { it.epochDay.toFloat() }
        val ys = points.map { ln(it.close).toFloat() }
        val minX = xs.first(); val maxX = xs.last()
        val minY = ys.min(); val maxY = ys.max()
        val spanY = (maxY - minY).takeIf { it > 0 } ?: 1f
        fun x(v: Float) = (v - minX) / (maxX - minX) * size.width
        fun y(v: Float) = size.height - (v - minY) / spanY * size.height
        for (i in 0..4) {
            val gy = size.height * i / 4
            drawLine(grid, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
        }
        val path = Path()
        xs.indices.forEach { i -> if (i == 0) path.moveTo(x(xs[i]), y(ys[i])) else path.lineTo(x(xs[i]), y(ys[i])) }
        drawPath(path, color, style = Stroke(width = 3f))
    }
    Row(Modifier.fillMaxWidth()) {
        Text(LocalDate.ofEpochDay(points.first().epochDay).year.toString(), style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.weight(1f))
        Text(LocalDate.ofEpochDay(points.last().epochDay).year.toString(), style = MaterialTheme.typography.labelSmall)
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
                        if (y.returnPct < 0) Box(Modifier.fillMaxWidth((abs(y.returnPct) / maxAbs).toFloat()).fillMaxHeight().background(Negative))
                    }
                    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.CenterStart) {
                        if (y.returnPct > 0) Box(Modifier.fillMaxWidth((y.returnPct / maxAbs).toFloat()).fillMaxHeight().background(Positive))
                    }
                }
                Text(pct(y.returnPct, 0, signed = true), Modifier.width(56.dp).padding(start = 6.dp), fontSize = 12.sp)
            }
        }
        if (years.any { it.partial }) Text("* year to date", style = MaterialTheme.typography.labelSmall)
    }
}
