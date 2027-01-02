package com.vibestocks.app.ui

import com.vibestocks.core.tx
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vibestocks.core.PricePoint

/** The 0–100 score as a ring that fills up, with the number in the middle. */
@Composable
fun ScoreRing(score: Double, big: Boolean = false) {
    val size = if (big) 76.dp else 46.dp
    val stroke = if (big) 7.dp else 4.dp
    val color = scoreColor(score)
    val track = MaterialTheme.colorScheme.surfaceVariant
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val w = stroke.toPx()
            val inset = Offset(w / 2, w / 2)
            val arc = Size(this.size.width - w, this.size.height - w)
            drawArc(track, 0f, 360f, useCenter = false, topLeft = inset, size = arc, style = Stroke(w))
            drawArc(
                color, -90f, (score / 100.0 * 360.0).toFloat().coerceIn(0f, 360f), useCenter = false,
                topLeft = inset, size = arc, style = Stroke(w, cap = StrokeCap.Round),
            )
        }
        Text(
            score.toInt().toString(),
            fontFamily = Display,
            fontWeight = FontWeight.Bold,
            fontSize = if (big) 26.sp else 15.sp,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** A tiny price line of the last [months] monthly closes (dividends included). */
@Composable
fun Sparkline(points: List<PricePoint>, modifier: Modifier = Modifier, months: Int = 60) {
    val values = remember(points, months) { points.sortedBy { it.epochDay }.takeLast(months).map { it.close } }
    if (values.size < 2) { Box(modifier); return }
    val color = if (values.last() >= values.first()) Positive else Negative
    Canvas(modifier) {
        val min = values.min()
        val span = (values.max() - min).takeIf { it > 0 } ?: 1.0
        val pad = 1.5.dp.toPx()
        val h = size.height - 2 * pad
        val path = Path()
        values.forEachIndexed { i, v ->
            val x = i.toFloat() / (values.size - 1) * size.width
            val y = pad + (h - (v - min) / span * h).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color, style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** The last [count] finished quarters as small bars: green up, red down, height by size (capped at 25 %). */
@Composable
fun QuarterBars(quarters: List<com.vibestocks.core.Quarters.Quarter>, modifier: Modifier = Modifier, count: Int = 12) {
    val values = remember(quarters, count) { quarters.takeLast(count).map { it.change } }
    if (values.isEmpty()) { Box(modifier); return }
    val up = Positive
    val down = Negative
    Canvas(modifier) {
        val slot = size.width / count
        val gap = (slot * 0.25f).coerceAtMost(2.dp.toPx())
        val cap = (values.maxOf { kotlin.math.abs(it) }.coerceIn(0.05, 0.25))
        val start = count - values.size
        values.forEachIndexed { i, v ->
            val h = ((kotlin.math.abs(v) / cap).coerceAtMost(1.0) * size.height).toFloat().coerceAtLeast(2.dp.toPx())
            drawRect(
                if (v >= 0) up else down,
                topLeft = androidx.compose.ui.geometry.Offset((start + i) * slot + gap / 2, size.height - h),
                size = androidx.compose.ui.geometry.Size(slot - gap, h),
            )
        }
    }
}

/** Pill-shaped filter chip: white when off, ink when on. */
@Composable
fun VibeChip(selected: Boolean, onClick: () -> Unit, label: String, accent: Boolean = false, leadingIcon: (@Composable () -> Unit)? = null) {
    val c = MaterialTheme.colorScheme
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, fontWeight = FontWeight.SemiBold) },
        // A ready-made list is grey like the other chips while off, and bright green with a tick while on.
        leadingIcon = if (accent && selected) ({ Icon(Icons.Default.Check, null, Modifier.size(16.dp)) }) else leadingIcon,
        shape = CircleShape,
        border = null,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = c.surfaceContainer,
            labelColor = c.onSurface,
            iconColor = c.onSurfaceVariant,
            selectedContainerColor = if (accent) c.primary else c.secondary,
            selectedLabelColor = if (accent) c.onPrimary else c.onSecondary,
            selectedLeadingIconColor = if (accent) c.onPrimary else c.onSecondary,
        ),
    )
}

/** One-of-many switch drawn as a single bar, used for the chart ranges. */
@Composable
fun <T> Segmented(options: List<T>, selected: T, label: (T) -> String, onPick: (T) -> Unit, height: Dp = 40.dp) {
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().background(c.surface, RoundedCornerShape(14.dp)).padding(4.dp)) {
        options.forEach { o ->
            val on = o == selected
            Box(
                Modifier.weight(1f).height(height).clip(RoundedCornerShape(10.dp))
                    .background(if (on) c.primary else Color.Transparent)
                    .clickable { onPick(o) },
                contentAlignment = Alignment.Center,
            ) {
                FitText(
                    label(o),
                    Modifier.padding(horizontal = 3.dp),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (on) c.onPrimary else c.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * Top bar used by every tab: a big title with one quiet line under it. Unlike Material's TopAppBar
 * (fixed 64 dp) it grows with the system font size, so the line under the title is never clipped.
 */
@Composable
fun ScreenTitle(
    title: String,
    subtitle: String,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    /** Pass WindowInsets(0, 0, 0, 0) when the title sits inside scrolling content below the status bar. */
    windowInsets: WindowInsets = WindowInsets.statusBars,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(windowInsets)
            .heightIn(min = 64.dp)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (navigationIcon != null) navigationIcon() else Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).padding(end = 4.dp)) {
            FitTitle(title)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(verticalAlignment = Alignment.CenterVertically, content = actions)
    }
}

/** A tab's title that scrolls away with the page (it sits inside the scrolling column). */
@Composable
fun ScrollingTitle(title: String, subtitle: String, actions: @Composable RowScope.() -> Unit = {}, sidePadding: Dp = 0.dp) {
    // A column with side padding would indent the bar; widen it back to the full screen width.
    ScreenTitle(
        title, subtitle, actions = actions, windowInsets = WindowInsets(0, 0, 0, 0),
        modifier = Modifier.layout { m, c ->
            val p = sidePadding.roundToPx()
            val pl = m.measure(c.copy(minWidth = c.minWidth + 2 * p, maxWidth = c.maxWidth + 2 * p))
            layout(c.maxWidth, pl.height) { pl.place(-p, 0) }
        },
    )
}

/**
 * A one-line headline that shrinks its font until it fits, so a big system font size or a crowded
 * app bar never breaks a word over two lines ("VibeStock / s").
 */
@Composable
fun FitTitle(text: String, modifier: Modifier = Modifier) {
    val base = MaterialTheme.typography.headlineMedium
    var scale by remember(text) { mutableStateOf(1f) }
    var ready by remember(text) { mutableStateOf(false) }
    Text(
        text,
        style = base.copy(fontSize = base.fontSize * scale, lineHeight = base.lineHeight * scale),
        maxLines = 1,
        softWrap = false,
        modifier = modifier.drawWithContent { if (ready) drawContent() },
        onTextLayout = { r ->
            if (r.hasVisualOverflow && scale > 0.6f) scale *= 0.9f else ready = true
        },
    )
}

/**
 * One line of text that never breaks or gets chopped: when it doesn't fit, its font shrinks step by
 * step (down to [minScale]); only below that does it end with "…". For labels and numbers in tight
 * places, so a large system font size never turns "10 years" into "10" or "+24.4 %" into "+24.4".
 */
@Composable
fun FitText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    textAlign: TextAlign? = null,
    minScale: Float = 0.6f,
) {
    val base = if (fontSize.isSpecified) fontSize else style.fontSize
    var scale by remember(text, base) { mutableStateOf(1f) }
    var ready by remember(text, base) { mutableStateOf(false) }
    Text(
        text,
        modifier.drawWithContent { if (ready) drawContent() },
        color = color,
        fontSize = if (base.isSpecified) base * scale else TextUnit.Unspecified,
        fontWeight = fontWeight,
        fontFamily = fontFamily,
        textAlign = textAlign,
        style = style,
        maxLines = 1,
        softWrap = false,
        overflow = if (scale <= minScale) TextOverflow.Ellipsis else TextOverflow.Clip,
        onTextLayout = { r ->
            if (r.hasVisualOverflow && scale > minScale && base.isSpecified) scale = maxOf(minScale, scale * 0.9f) else ready = true
        },
    )
}

/** The score as a small tinted label, for tight places such as watchlist cards. */
@Composable
fun ScoreChip(score: Double) {
    val c = MaterialTheme.colorScheme
    Text(
        score.toInt().toString(),
        fontFamily = Display,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        color = c.onPrimaryContainer,
        modifier = Modifier.background(c.primaryContainer, RoundedCornerShape(8.dp)).padding(horizontal = 7.dp, vertical = 2.dp),
    )
}

/** Dialog to choose one of the loaded assets, with a filter box. */
@Composable
fun AssetPicker(title: String, rows: List<Row>, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val q = query.trim().lowercase()
    val shown = rows.filter { q.isEmpty() || it.asset.name.lowercase().contains(q) || it.asset.symbol.lowercase().contains(q) }
        .sortedByDescending { it.score?.total ?: 0.0 }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tx("Cancel")) } },
        text = {
            Column {
                OutlinedTextField(query, { query = it }, label = { Text(tx("Name or symbol")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                LazyColumn(Modifier.heightIn(max = 360.dp).padding(top = 8.dp)) {
                    items(shown, key = { it.asset.symbol }) { r ->
                        Row(
                            Modifier.fillMaxWidth().clickable { onPick(r.asset.symbol) }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(r.asset.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(r.asset.symbol, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            r.score?.let { ScoreChip(it.total) }
                        }
                    }
                }
            }
        },
    )
}
