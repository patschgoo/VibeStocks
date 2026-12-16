package com.vibestocks.app.ui

import com.vibestocks.core.txf
import com.vibestocks.core.tx
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vibestocks.core.Metrics
import com.vibestocks.core.MetricsCalculator
import java.time.LocalDate
import java.util.Locale
import kotlin.math.ln

/** One line color per compared asset; they differ in lightness as well as hue. */
@Composable
private fun compareColors(): List<Color> {
    val c = MaterialTheme.colorScheme
    return listOf(c.primary, c.tertiary, Color(0xFFE08A1E), Color(0xFFB45BD6))
}

/** Two to four assets side by side: growth of the same starting amount, and the key numbers. */
@Composable
fun CompareScreen(state: UiState, vm: RankingViewModel, onOpen: (String) -> Unit) {
    val c = MaterialTheme.colorScheme
    val colors = compareColors()
    var picking by remember { mutableStateOf(false) }
    // Common period: every row measured from the same start month. Full history: each asset's own history.
    var common by rememberSaveable { mutableStateOf(true) }
    val chosen = state.compare.mapNotNull { s -> state.rows.firstOrNull { it.asset.symbol == s } }
    Scaffold { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // The title scrolls away with the page, like on every tab.
            ScrollingTitle(tx("Compare"), tx("Up to four stocks or ETFs, side by side"), sidePadding = 16.dp)
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                chosen.forEachIndexed { i, r ->
                    Surface(onClick = { vm.removeCompare(r.asset.symbol) }, shape = CircleShape, color = c.surfaceContainer) {
                        Row(Modifier.padding(start = 14.dp, end = 10.dp, top = 11.dp, bottom = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(10.dp).background(colors[i % colors.size], CircleShape))
                            Spacer(Modifier.width(8.dp))
                            Text(r.asset.symbol, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.Default.Close, txf("Remove {0}", r.asset.name), Modifier.size(16.dp), tint = c.onSurfaceVariant)
                        }
                    }
                }
                if (chosen.size < UiState.MAX_COMPARE) {
                    FilledTonalIconButton(onClick = { picking = true }) { Icon(Icons.Default.Add, tx("Add a stock or ETF to compare")) }
                }
            }
            val ready = chosen.withIndex().filter { it.value.metrics != null && it.value.history != null && it.value.score != null }
            if (ready.size < 2) {
                Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = c.surfaceContainer) {
                    Text(
                        when {
                            chosen.size > ready.size -> tx("Loading prices…")
                            chosen.isEmpty() -> tx("Tap + and pick two to four stocks or ETFs to see them side by side.")
                            else -> tx("Add at least one more to compare.")
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            } else {
                GrowthCard(ready.map { it.value }, ready.map { colors[it.index % colors.size] })
                Segmented(listOf(true, false), common, label = { if (it) tx("Common period") else tx("Full history") }, onPick = { common = it }, height = 36.dp)
                TableCard(ready.map { it.value }, ready.map { colors[it.index % colors.size] }, common, onOpen)
                Text(
                    if (common) tx("Every row except Score starts where the youngest history begins, like the chart. Score always uses the full history. Amounts are in each listing's own currency.")
                    else tx("Every row uses each one's full history, so the periods differ. Amounts are in each listing's own currency."),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.onSurfaceVariant,
                )
            }
        }
    }
    if (picking) {
        AssetPicker(
            title = tx("Add to compare"),
            rows = state.rows.filter { it.metrics != null && it.asset.symbol !in state.compare },
            onPick = { vm.addCompare(it); picking = false },
            onDismiss = { picking = false },
        )
    }
}

private const val START_AMOUNT = 1000.0

/** The first month all [rows] have prices for. */
private fun commonStart(rows: List<Row>): Long =
    rows.maxOf { r -> r.history!!.monthly.filter { it.close > 0 }.minOfOrNull { it.epochDay } ?: 0L }

/** Metrics over the common period only, or null when that period is too short to measure. */
private fun commonMetrics(row: Row, start: Long): Metrics? {
    val h = row.history!!
    return MetricsCalculator.compute(h.copy(monthly = h.monthly.filter { it.epochDay >= start }, daily = h.daily.filter { it.epochDay >= start }))
}

/** "7,337 €": the amount with its listing's currency, since compared assets can trade in different ones. */
private fun money(v: Double, currency: String?): String {
    val n = String.format(com.vibestocks.core.Lang.locale, "%,.0f", v)
    return when (currency) {
        "EUR" -> "${n} €"
        "USD" -> "${n} $"
        "GBP" -> "£${n}"
        "GBp", "GBX" -> "${n} p"
        null -> n
        else -> "${n} ${currency}"
    }
}

/** For each asset: (epochDay, value of 1,000 invested at the common start), dividends reinvested. */
private fun growthSeries(rows: List<Row>): List<List<Pair<Long, Double>>> {
    val sorted = rows.map { r -> r.history!!.monthly.filter { it.close > 0 }.sortedBy { it.epochDay } }
    val start = sorted.maxOf { it.firstOrNull()?.epochDay ?: 0L }
    return sorted.map { pts ->
        val cut = pts.filter { it.epochDay >= start }
        val base = cut.firstOrNull()?.close ?: return@map emptyList()
        cut.map { it.epochDay to START_AMOUNT * it.close / base }
    }
}

@Composable
private fun GrowthCard(rows: List<Row>, colors: List<Color>) {
    val c = MaterialTheme.colorScheme
    val series = remember(rows) { growthSeries(rows) }
    val all = series.flatten()
    if (all.size < 2) return
    val minX = all.minOf { it.first }
    val maxX = all.maxOf { it.first }
    val startYear = LocalDate.ofEpochDay(minX).year
    val endYear = LocalDate.ofEpochDay(maxX).year
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = c.surfaceContainer) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(txf("1,000 invested in {0}", startYear), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(tx("log scale"), style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
            }
            Spacer(Modifier.height(10.dp))
            val grid = c.outlineVariant
            Canvas(Modifier.fillMaxWidth().height(190.dp)) {
                val minY = ln(all.minOf { it.second })
                val spanY = (ln(all.maxOf { it.second }) - minY).takeIf { it > 0 } ?: 1.0
                val spanX = (maxX - minX).coerceAtLeast(1L).toFloat()
                for (g in 1..3) {
                    val gy = size.height * g / 4
                    drawLine(grid, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
                }
                // Draw the first pick last so it sits on top.
                series.indices.reversed().forEach { s ->
                    val path = Path()
                    series[s].forEachIndexed { i, (day, v) ->
                        val x = (day - minX) / spanX * size.width
                        val y = (size.height - (ln(v) - minY) / spanY * size.height).toFloat()
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(path, colors[s], style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Text(startYear.toString(), style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                Text(endYear.toString(), style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
            }
        }
    }
}

/** One table line: its label, a text per asset, and which asset has the best value. */
private class Line(val label: String, val values: List<String>, val best: Int, val note: String? = null)

private fun <T : Comparable<T>> bestOf(values: List<T>, lowest: Boolean = false): Int {
    var best = 0
    for (i in values.indices) {
        val cmp = values[i].compareTo(values[best])
        if ((lowest && cmp < 0) || (!lowest && cmp > 0)) best = i
    }
    return best
}

@Composable
private fun TableCard(rows: List<Row>, colors: List<Color>, common: Boolean, onOpen: (String) -> Unit) {
    val c = MaterialTheme.colorScheme
    val ends = remember(rows) { growthSeries(rows).map { it.lastOrNull()?.second ?: 0.0 } }
    val m: List<Metrics?> = remember(rows, common) {
        if (common) commonStart(rows).let { start -> rows.map { commonMetrics(it, start) } } else rows.map { it.metrics }
    }
    fun <T : Comparable<T>> line(label: String, get: (Metrics) -> T, show: (T) -> String, lowest: Boolean = false): Line {
        val vals = m.map { it?.let(get) }
        val known = vals.withIndex().filter { it.value != null }
        val best = known.let { k ->
            if (k.isEmpty()) -1 else k[bestOf(k.map { it.value!! }, lowest)].index
        }
        return Line(label, vals.map { v -> v?.let(show) ?: "–" }, best)
    }
    val lines = listOf(
        Line(tx("1,000 became"), ends.mapIndexed { i, v -> money(v, rows[i].history?.currency) }, bestOf(ends)),
        Line(tx("Score"), rows.map { it.score!!.total.toInt().toString() }, bestOf(rows.map { it.score!!.total }), note = if (common) tx("full history") else null),
        line(tx("Growth per year"), { it.cagr }, { pct(it, signed = true) }),
        line(tx("Years up"), { it.positiveYears }, { pct(it, 0) }),
        line(tx("Deepest fall"), { it.maxDrawdown }, { pct(it, 0) }),
        line(tx("Way back to a high"), { it.longestRecoveryMonths }, { months(it) }, lowest = true),
        line(tx("How steady"), { it.trendR2 }, { String.format(com.vibestocks.core.Lang.locale, "%.2f", it) }),
    )
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = c.surfaceContainer) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            // Each row's label sits on its own line above the values, so labels and units never get cut.
            Row(Modifier.height(40.dp), verticalAlignment = Alignment.CenterVertically) {
                rows.forEachIndexed { i, r ->
                    Text(
                        r.asset.symbol.substringBefore('.'),
                        color = colors[i],
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).clickable { onOpen(r.asset.symbol) },
                    )
                }
            }
            lines.forEach { line ->
                HorizontalDivider()
                Text(line.label + (line.note?.let { " (${it})" } ?: ""), Modifier.padding(top = 8.dp), fontSize = 12.sp, color = c.onSurfaceVariant)
                Row(Modifier.padding(top = 2.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    line.values.forEachIndexed { i, v ->
                        FitText(
                            v,
                            Modifier.weight(1f).padding(start = 4.dp),
                            fontSize = 13.sp,
                            textAlign = TextAlign.End,
                            fontWeight = if (i == line.best) FontWeight.Bold else FontWeight.Normal,
                            minScale = 0.7f,
                        )
                    }
                }
            }
            Text(tx("Bold marks the best value in each row."), style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))
        }
    }
}
