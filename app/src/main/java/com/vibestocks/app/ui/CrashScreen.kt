@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.vibestocks.app.ui

import com.vibestocks.core.txf
import com.vibestocks.core.tx
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vibestocks.core.CrashTest
import com.vibestocks.core.PricePoint
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val monthYear = DateTimeFormatter.ofPattern("MMM yyyy", com.vibestocks.core.Lang.locale)
private fun day(epochDay: Long): String = LocalDate.ofEpochDay(epochDay).format(monthYear)
private fun year(epochDay: Long): String = LocalDate.ofEpochDay(epochDay).year.toString()

/** "back in 2.5 y", or how long it has been below its high so far. */
private fun wayBack(e: CrashTest.Episode, lastDay: Long): String =
    if (e.recovered) tx("back in ") + months(e.monthsBelow(lastDay)) else tx("not back yet, ") + months(e.monthsBelow(lastDay))

/** Filled line of how far the price was below its last high over time. */
@Composable
fun UnderwaterChart(monthly: List<PricePoint>, color: Color, height: Dp, modifier: Modifier = Modifier) {
    val points = remember(monthly) { CrashTest.underwater(monthly) }
    Canvas(modifier.fillMaxWidth().height(height)) {
        if (points.size < 2) return@Canvas
        val deepest = (points.minOf { it.second }).coerceAtMost(-0.05)
        val first = points.first().first
        val span = (points.last().first - first).coerceAtLeast(1L).toFloat()
        val top = 2.dp.toPx()
        fun x(d: Long) = (d - first) / span * size.width
        fun y(v: Double) = top + (v / deepest * (size.height - 2 * top)).toFloat()
        val line = Path()
        val area = Path()
        area.moveTo(0f, top)
        points.forEachIndexed { i, (d, v) ->
            if (i == 0) line.moveTo(x(d), y(v)) else line.lineTo(x(d), y(v))
            area.lineTo(x(d), y(v))
        }
        area.lineTo(size.width, top)
        area.close()
        drawPath(area, color.copy(alpha = 0.22f))
        drawPath(line, color, style = Stroke(1.8.dp.toPx(), join = StrokeJoin.Round))
    }
}

/** The crash test card on the detail page: a small underwater chart and one line per crisis. */
@Composable
fun CrashCard(monthly: List<PricePoint>, onOpen: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val episodes = remember(monthly) { CrashTest.episodes(monthly) }
    val lastDay = monthly.maxOfOrNull { it.epochDay } ?: 0L
    val firstDay = monthly.minOfOrNull { it.epochDay } ?: 0L
    Column {
        UnderwaterChart(monthly, Negative, 48.dp)
        Row(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 6.dp)) {
            Text(year(firstDay), style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
            Text(tx("Distance below the last high"), Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant, textAlign = TextAlign.Center)
            Text(year(lastDay), style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
        }
        if (episodes.isEmpty()) {
            Text(txf("It never fell {0} or more from a high.", pct(CrashTest.MIN_DEPTH, 0)), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
            return@Column
        }
        // The four deepest, in the order they happened.
        val shown = episodes.sortedBy { it.depth }.take(4).sortedBy { it.peakDay }
        shown.forEach { e ->
            Row(Modifier.padding(vertical = 3.dp)) {
                Text(CrashTest.name(e), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                FitText(pct(e.depth, 0) + " · " + wayBack(e, lastDay), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, minScale = 0.75f)
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 6.dp).clickable(onClick = onOpen).padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                if (episodes.size > shown.size) txf("See all {0} crashes", episodes.size) else tx("See every crash"),
                Modifier.weight(1f),
                color = c.primary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
            )
            Icon(Icons.Default.ChevronRight, null, tint = c.primary)
        }
    }
}

/** Full crash test: the verdict, then every crisis with its drop, the benchmark's drop and the way back. */
@Composable
fun CrashScreen(row: Row, benchmark: Row?, onBack: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val monthly = row.history?.monthly.orEmpty()
    val episodes = remember(monthly) { CrashTest.episodes(monthly) }
    val lastDay = monthly.maxOfOrNull { it.epochDay } ?: 0L
    val firstDay = monthly.minOfOrNull { it.epochDay } ?: 0L
    val bench = benchmark?.takeIf { it.asset.symbol != row.asset.symbol }?.history?.monthly
    val benchFalls = remember(episodes, bench) {
        episodes.map { e -> bench?.let { CrashTest.worstFallBetween(it, e.peakDay, e.recoveryDay ?: lastDay) } }
    }
    val longest = episodes.maxOfOrNull { it.monthsBelow(lastDay) } ?: 1
    val benchColor = c.outline
    val backColor = c.tertiary

    Scaffold(
        topBar = {
            ScreenTitle(
                tx("Crash test"),
                row.asset.name + tx(" · every crisis"),
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tx("Back")) } },
            )
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // The verdict card is dark in both themes, like the savings plan result.
            val dark = LocalDark.current
            val cardInk = if (dark) c.onSurface else c.onSecondary
            val cardMute = cardInk.copy(alpha = 0.72f)
            Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = if (dark) c.surfaceContainerHigh else c.secondary) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            if (episodes.isEmpty()) "0" else txf("{0} of {1}", episodes.count { it.recovered }, episodes.size),
                            fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 38.sp, color = cardInk,
                        )
                        Text(
                            if (episodes.isEmpty()) txf("crashes of {0} or more", pct(CrashTest.MIN_DEPTH, 0)) else tx("crashes fully recovered"),
                            Modifier.padding(start = 10.dp, bottom = 8.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = cardMute,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    UnderwaterChart(monthly, Color(0xFFFF8A7A), 96.dp)
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                        Text(year(firstDay), style = MaterialTheme.typography.labelSmall, color = cardMute)
                        Text(tx("Distance below the last high"), Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = cardMute, textAlign = TextAlign.Center)
                        Text(year(lastDay), style = MaterialTheme.typography.labelSmall, color = cardMute)
                    }
                }
            }

            if (episodes.isNotEmpty()) {
                Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = c.surfaceContainer) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                        // Wraps onto a second line at large text instead of cutting "Time to recover".
                        FlowRow(Modifier.padding(top = 12.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Legend(Negative, row.asset.symbol.substringBefore('.'))
                            if (benchFalls.any { it != null }) Legend(benchColor, tx("MSCI World"))
                            Legend(backColor, tx("Time to recover"))
                        }
                        episodes.forEachIndexed { i, e ->
                            HorizontalDivider()
                            Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(CrashTest.name(e), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        day(e.peakDay) + tx(" to ") + (e.recoveryDay?.let(::day) ?: tx("today")),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.onSurfaceVariant,
                                    )
                                }
                                BarLine(tx("Drop"), (-e.depth).toFloat(), Negative, pct(e.depth, 0))
                                benchFalls[i]?.let { BarLine(tx("MSCI World"), (-it).toFloat(), benchColor, pct(it, 0)) }
                                BarLine(
                                    if (e.recovered) tx("Back in") else tx("Below for"),
                                    e.monthsBelow(lastDay).toFloat() / longest,
                                    backColor,
                                    months(e.monthsBelow(lastDay)),
                                )
                            }
                        }
                    }
                }
            }
            Text(
                txf("A crash is a fall of {0} or more from a high, on monthly closes with dividends reinvested. ", pct(CrashTest.MIN_DEPTH, 0)) +
                    (if (benchFalls.any { it != null }) tx("MSCI World is the deepest fall of the iShares Core MSCI World ETF (in EUR) over the same months. ") else "") +
                    tx("The past does not predict the future."),
                style = MaterialTheme.typography.bodySmall,
                color = c.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Legend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(color, CircleShape))
        Spacer(Modifier.width(6.dp))
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun BarLine(label: String, fraction: Float, color: Color, value: String) {
    val c = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        FitText(label, Modifier.width(84.dp), fontSize = 13.sp, color = c.onSurfaceVariant)
        Box(Modifier.weight(1f).height(8.dp).background(c.surfaceVariant, RoundedCornerShape(4.dp))) {
            Box(Modifier.fillMaxWidth(fraction.coerceIn(0.02f, 1f)).fillMaxHeight().background(color, RoundedCornerShape(4.dp)))
        }
        FitText(value, Modifier.width(60.dp), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End)
    }
}
