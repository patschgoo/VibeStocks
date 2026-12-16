package com.vibestocks.app.ui

import com.vibestocks.core.txf
import com.vibestocks.core.tx
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vibestocks.core.PriceHistory
import com.vibestocks.core.PricePoint
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.ln
import kotlin.math.pow

enum class ChartRange(val label: String, val days: Long?) {
    M1("1M", 31), M6("6M", 183), Y1("1Y", 366), Y3("3Y", 3 * 366), Y5("5Y", 5 * 366), Y10("10Y", 10 * 366), MAX(tx("Max"), null)
}

private val dateFmt = DateTimeFormatter.ofPattern("d MMM yyyy", com.vibestocks.core.Lang.locale)
private val monthFmt = DateTimeFormatter.ofPattern("MMM yyyy", com.vibestocks.core.Lang.locale)

/**
 * Interactive price chart: drag to read date and price, tap once to pin a start point and tap again
 * to pin an end point; the change between them is shown above the chart.
 */
@Composable
fun InteractivePriceChart(history: PriceHistory, paysOut: Boolean = true) {
    var range by rememberSaveable { mutableStateOf(ChartRange.MAX) }
    // Starts on "With dividends" so its growth per year matches the Growth / yr tile below.
    var withDividends by rememberSaveable { mutableStateOf(true) }
    var hover by remember { mutableStateOf<Int?>(null) }
    var pinA by remember { mutableStateOf<Int?>(null) }
    var pinB by remember { mutableStateOf<Int?>(null) }

    // Daily data covers the last 5 years; longer ranges use monthly closes.
    val days = range.days
    val points = remember(history, range) {
        val src = if (days != null && days <= 5 * 366 && history.daily.size > 20) history.daily else history.monthly
        val sorted = src.sortedBy { it.epochDay }
        val last = sorted.lastOrNull()?.epochDay ?: 0
        days?.let { d -> sorted.filter { it.epochDay >= last - d } } ?: sorted
    }
    val daily = days != null && days <= 5 * 366
    fun value(p: PricePoint) = if (withDividends) p.close else p.shownPrice
    val logScale = range == ChartRange.MAX || range == ChartRange.Y10

    Column {
        // The switches sit below the chart; they are composed here so they also show without data.
        val switches: @Composable () -> Unit = {
            Spacer(Modifier.height(10.dp))
            Segmented(ChartRange.entries, range, label = { it.label }, onPick = { range = it; hover = null; pinA = null; pinB = null })
            if (paysOut) Spacer(Modifier.height(6.dp))
            if (paysOut) Segmented(listOf(false, true), withDividends, label = { if (it) tx("With dividends") else tx("Price") }, onPick = { withDividends = it }, height = 36.dp)
        }
        if (points.size < 2) { Text(tx("Not enough data for this range")); switches(); return@Column }

        val cur = history.currency ?: ""
        fun label(i: Int) = LocalDate.ofEpochDay(points[i].epochDay).format(if (daily) dateFmt else monthFmt)
        fun money(v: Double) = String.format(com.vibestocks.core.Lang.locale, "%,.2f %s", v, cur).trim()

        // Header: hovered point, or the comparison between pins, or the whole range.
        val (a, b) = when {
            hover != null -> (pinA ?: 0) to hover!!
            pinA != null && pinB != null -> minOf(pinA!!, pinB!!) to maxOf(pinA!!, pinB!!)
            pinA != null -> pinA!! to points.lastIndex
            else -> 0 to points.lastIndex
        }
        val va = value(points[a]); val vb = value(points[b])
        val change = vb / va - 1
        val yrs = (points[b].epochDay - points[a].epochDay) / 365.25
        Column(Modifier.padding(bottom = 10.dp)) {
            Text(money(value(points[b])), style = MaterialTheme.typography.headlineSmall)
            Text(label(b), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                txf("{0} since {1} ({2})", pct(change, signed = true), label(a), money(va)) +
                    if (yrs >= 1.5) txf(" · {0}/yr", pct((vb / va).pow(1 / yrs) - 1, signed = true)) else "",
                color = if (change >= 0) Positive else Negative,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }

        val line = MaterialTheme.colorScheme.primary
        val grid = MaterialTheme.colorScheme.outlineVariant
        val marker = MaterialTheme.colorScheme.tertiary
        val muted = MaterialTheme.colorScheme.onSurfaceVariant
        val bright = MaterialTheme.colorScheme.onSurface
        val cardBg = MaterialTheme.colorScheme.surfaceContainer
        val tagText = MaterialTheme.colorScheme.surface
        val measurer = rememberTextMeasurer()
        val tagStyle = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = tagText)
        val ys = points.map { if (logScale) ln(value(it)) else value(it) }
        val minY = ys.min(); val maxY = ys.max()
        val span = (maxY - minY).takeIf { it > 0 } ?: 1.0
        fun indexAt(x: Float, width: Float) = ((x / width) * points.lastIndex).toInt().coerceIn(0, points.lastIndex)

        // The stretch the header talks about stays bright; the rest of the line turns grey.
        val highlight: Pair<Int, Int>? = when {
            hover != null -> minOf(pinA ?: 0, hover!!) to maxOf(pinA ?: 0, hover!!)
            pinA != null && pinB != null -> minOf(pinA!!, pinB!!) to maxOf(pinA!!, pinB!!)
            pinA != null -> pinA!! to points.lastIndex
            else -> null
        }

        Canvas(
            Modifier.fillMaxWidth().height(220.dp)
                .pointerInput(points) {
                    detectTapGestures { o ->
                        val i = indexAt(o.x, size.width.toFloat())
                        when {
                            pinA == null || pinB != null -> { pinA = i; pinB = null }
                            else -> pinB = i
                        }
                    }
                }
                .pointerInput(points) {
                    detectHorizontalDragGestures(
                        onDragStart = { o -> hover = indexAt(o.x, size.width.toFloat()) },
                        onDragEnd = { hover = null },
                        onDragCancel = { hover = null },
                    ) { change, _ -> hover = indexAt(change.position.x, size.width.toFloat()) }
                },
        ) {
            fun x(i: Int) = i.toFloat() / points.lastIndex * size.width
            fun y(i: Int) = (size.height - (ys[i] - minY) / span * size.height).toFloat()
            for (g in 0..4) {
                val gy = size.height * g / 4
                drawLine(grid, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
            }
            val path = Path()
            points.indices.forEach { i -> if (i == 0) path.moveTo(x(i), y(i)) else path.lineTo(x(i), y(i)) }
            val area = Path()
            area.moveTo(0f, size.height)
            points.indices.forEach { i -> area.lineTo(x(i), y(i)) }
            area.lineTo(size.width, size.height)
            area.close()
            val stroke = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            val pinned = listOfNotNull(pinA, pinB).sorted()
            if (highlight == null) {
                drawPath(area, line.copy(alpha = 0.14f))
                drawPath(path, line, style = stroke)
            } else {
                val (lo, hi) = highlight
                // Shade the compared stretch behind the line when two dates are pinned.
                if (hover == null && pinned.size == 2) drawRect(marker.copy(alpha = 0.10f), Offset(x(lo), 0f), Size(x(hi) - x(lo), size.height))
                drawPath(area, line.copy(alpha = 0.05f))
                drawPath(path, muted.copy(alpha = 0.55f), style = stroke)
                clipRect(left = x(lo), right = maxOf(x(hi), x(lo) + 1f)) {
                    drawPath(area, line.copy(alpha = 0.16f))
                    drawPath(path, line, style = stroke)
                }
            }
            if (hover == null && pinned.isEmpty()) drawCircle(line, 4.dp.toPx(), Offset(x(points.lastIndex), y(points.lastIndex)))

            fun ringDot(i: Int, color: Color) {
                val c = Offset(x(i), y(i))
                drawCircle(color.copy(alpha = 0.22f), 12.dp.toPx(), c)
                drawCircle(cardBg, 7.5.dp.toPx(), c)
                drawCircle(color, 5.dp.toPx(), c)
            }
            fun DrawScope.tag(i: Int, text: String) {
                val t = measurer.measure(text, tagStyle)
                val padX = 6.dp.toPx(); val padY = 2.dp.toPx()
                val w = t.size.width + 2 * padX; val h = t.size.height + 2 * padY
                val left = (x(i) - w / 2).coerceIn(0f, size.width - w)
                drawRoundRect(marker, Offset(left, 0f), Size(w, h), CornerRadius(6.dp.toPx()))
                drawText(t, topLeft = Offset(left + padX, padY))
            }
            pinned.forEach { i ->
                drawLine(marker, Offset(x(i), 0f), Offset(x(i), size.height), strokeWidth = 2.dp.toPx())
                ringDot(i, marker)
            }
            if (hover == null) pinned.forEachIndexed { n, i -> tag(i, if (n == 0) tx("From") else tx("To")) }
            hover?.let { i ->
                drawLine(bright.copy(alpha = 0.9f), Offset(x(i), 0f), Offset(x(i), size.height), strokeWidth = 1.6.dp.toPx())
                ringDot(i, line)
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Text(label(0), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            Text(label(points.lastIndex), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        switches()
        Text(
            if (pinA == null) tx("Drag along the chart to read prices. Tap a point to compare from there.")
            else if (pinB == null) tx("Tap a second point to compare the two dates. Tap again to start over.")
            else tx("Tap to start a new comparison."),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
        if (logScale) Text(tx("Log scale: equal heights = equal % moves."), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
