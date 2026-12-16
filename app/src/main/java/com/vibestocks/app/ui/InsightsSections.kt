package com.vibestocks.app.ui

import com.vibestocks.core.txf
import com.vibestocks.core.tx
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vibestocks.core.Analysts
import com.vibestocks.core.Earnings
import com.vibestocks.core.Headline
import com.vibestocks.core.Holding
import com.vibestocks.core.Holdings
import com.vibestocks.core.InsightsParser
import com.vibestocks.core.PricePoint
import com.vibestocks.core.Trend
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

/** What the detail page needs for its Analysts, Earnings, News and Inside sections. */
class DetailExtras(
    val insights: RankingViewModel.InsightsState? = null,
    val news: RankingViewModel.NewsState? = null,
    val german: Boolean = false,
    val onGerman: (Boolean) -> Unit = {},
    val onRetryInsights: () -> Unit = {},
    val onRetryNews: () -> Unit = {},
    /** The person said Not now to Yahoo's cookie question. */
    val consentDeclined: Boolean = false,
    /** Their answer to Yahoo's cookie question: true = Accept. */
    val onConsent: (Boolean) -> Unit = {},
    /** English headline counts for the hype check; null when missing. */
    val buzz: com.vibestocks.core.Hype.Buzz? = null,
    /** The headline counts were asked for and came back (or failed). */
    val buzzDone: Boolean = false,
)

/**
 * In the EU, Yahoo asks to accept cookies before it shares analyst views, earnings and holdings. Asked once,
 * here; after Not now a short line stays with a way to change one's mind.
 */
@Composable
internal fun ConsentCard(declined: Boolean, onAnswer: (Boolean) -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().background(c.surface, RoundedCornerShape(14.dp)).padding(14.dp)) {
        if (declined) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    tx("Off: you said Not now to Yahoo's cookies, which this data needs."),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { onAnswer(true) }) { Text(tx("Accept")) }
            }
            return@Column
        }
        Text(tx("Analysts and earnings need Yahoo's OK"), style = MaterialTheme.typography.titleSmall)
        Text(
            tx("Yahoo asks you to accept cookies before it shares this data. VibeStocks only uses them to load these sections; nothing about you is sent."),
            style = MaterialTheme.typography.bodyMedium,
            color = c.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, bottom = 10.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = { onAnswer(false) }, modifier = Modifier.weight(1f)) { Text(tx("Not now")) }
            Button(onClick = { onAnswer(true) }, modifier = Modifier.weight(1f)) { Text(tx("Accept")) }
        }
    }
}

private val Grey = Color(0xFF9AA6BA)

/** A grey note with "Try again" when Yahoo or Google said no (or a spinner while loading). */
@Composable
internal fun LoadNote(loading: Boolean, error: String?, what: String, onRetry: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().background(c.surface, RoundedCornerShape(14.dp)).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
            Text(txf("Loading {0}…", what), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, modifier = Modifier.padding(start = 10.dp))
        } else {
            Text(
                txf("{0} didn't load{1}. Yahoo may be busy or changed something.", what, error?.let { " (${it})" } ?: ""),
                style = MaterialTheme.typography.bodySmall,
                color = c.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onRetry) { Text(tx("Try again")) }
        }
    }
}

// ---------- Analysts ----------

@Composable
internal fun AnalystsCard(a: Analysts) {
    val c = MaterialTheme.colorScheme
    val n = a.now
    Column {
        if (n != null) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(a.mood ?: "", fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.weight(1f))
                Text(txf("{0} analysts", a.opinions ?: n.total), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            }
            Row(Modifier.padding(top = 8.dp, bottom = 6.dp).fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                if (n.buys > 0) Box(Modifier.weight(n.buys.toFloat()).fillMaxSize().background(Positive))
                if (n.hold > 0) Box(Modifier.weight(n.hold.toFloat()).fillMaxSize().background(Grey))
                if (n.sells > 0) Box(Modifier.weight(n.sells.toFloat()).fillMaxSize().background(Negative))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Legend(Positive, txf("Buy {0}", n.buys))
                Legend(Grey, txf("Hold {0}", n.hold))
                Legend(Negative, txf("Sell {0}", n.sells))
            }
        }
        val mean = a.targetMean
        if (mean != null) {
            val cur = a.currency.orEmpty()
            Row(Modifier.padding(top = 16.dp), verticalAlignment = Alignment.Bottom) {
                Text(tx("Average 12-month target"), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Text("${num(mean)} ${cur}", fontWeight = FontWeight.Bold)
                a.price?.takeIf { it > 0 }?.let { p ->
                    val up = mean / p - 1
                    Text("  " + pct(up, 0, signed = true), fontWeight = FontWeight.Bold, color = if (up >= 0) Positive else Negative)
                }
            }
            val lo = a.targetLow; val hi = a.targetHigh; val p = a.price
            if (lo != null && hi != null && hi > lo) {
                val pos = { v: Double -> ((v - minOf(lo, p ?: lo)) / (maxOf(hi, p ?: hi) - minOf(lo, p ?: lo))).toFloat().coerceIn(0f, 1f) }
                val track = c.outlineVariant
                val today = c.onSurface
                val pc = Positive
                Canvas(Modifier.fillMaxWidth().padding(top = 10.dp).height(16.dp)) {
                    val y = size.height / 2
                    drawLine(track, Offset(0f, y), Offset(size.width, y), strokeWidth = 6.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
                    if (p != null) drawLine(today, Offset(pos(p) * size.width, 0f), Offset(pos(p) * size.width, size.height), strokeWidth = 3.dp.toPx())
                    drawLine(pc, Offset(pos(mean) * size.width, 0f), Offset(pos(mean) * size.width, size.height), strokeWidth = 3.dp.toPx())
                }
                Row(Modifier.fillMaxWidth()) {
                    Text(txf("Lowest {0}", num(lo)), style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant, modifier = Modifier.weight(1f))
                    if (p != null) Text(txf("Today {0}", num(p)), style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
                    Text(txf("  Highest {0}", num(hi)), style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                }
            }
        }
        // Mood over the months and the latest changes, folded away by default.
        if (a.counts.count { it.total > 0 } >= 2 || a.changes.isNotEmpty()) {
            var open by rememberSaveable { mutableStateOf(false) }
            HorizontalDivider(Modifier.padding(top = 14.dp))
            Row(Modifier.fillMaxWidth().clickable { open = !open }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(tx("Mood and latest changes"), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                a.buyChange?.takeIf { it != 0 }?.let {
                    Text(txf("  · {0} Buy{1}", if (it > 0) txf("{0} more", it) else txf("{0} fewer", -it), if (abs(it) == 1) "" else "s"), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                }
                Spacer(Modifier.weight(1f))
                Icon(if (open) Icons.Default.ExpandLess else Icons.Default.ExpandMore, if (open) "Fold" else tx("Open"))
            }
            if (open) {
                val months = a.counts.filter { it.total > 0 }.sortedByDescending { it.monthsAgo }
                if (months.size >= 2) {
                    val maxBuys = months.maxOf { it.buys }.coerceAtLeast(1)
                    val minBuys = months.minOf { it.buys }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(bottom = 8.dp)) {
                        Text(tx("Buy ratings per month"), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, modifier = Modifier.weight(1f))
                        months.forEach { m ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("${m.buys}", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                // Bars start a little below the smallest month, so small changes still show.
                                val h = 10 + 26 * (m.buys - minBuys + 1) / (maxBuys - minBuys + 1)
                                Box(Modifier.width(22.dp).height(h.dp).clip(RoundedCornerShape(5.dp)).background(Positive))
                                Text(LocalDate.now().minusMonths(m.monthsAgo.toLong()).format(DateTimeFormatter.ofPattern("MMM", com.vibestocks.core.Lang.locale)), fontSize = 11.sp, color = c.onSurfaceVariant)
                            }
                        }
                    }
                }
                a.changes.forEach { ch ->
                    HorizontalDivider()
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            buildString {
                                append(ch.firm); append(" · "); append(ch.toGrade.ifBlank { "rating" })
                                when (ch.action) {
                                    "up" -> append(txf(", up from {0}", ch.fromGrade ?: "lower"))
                                    "down" -> append(txf(", down from {0}", ch.fromGrade ?: "higher"))
                                    "init" -> append(tx(", started covering"))
                                    else -> append(tx(", kept"))
                                }
                                ch.target?.let { t ->
                                    val prior = ch.priorTarget
                                    append(
                                        when {
                                            prior == null || prior == t -> txf(", target {0}", num(t))
                                            t > prior -> txf(", target raised to {0}", num(t))
                                            else -> txf(", target cut to {0}", num(t))
                                        },
                                    )
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                        Text(date(ch.epochSec, "d MMM"), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
        }
        Text(
            tx("Targets are guesses for the next 12 months and often miss. This is what analysts say, not advice."),
            style = MaterialTheme.typography.bodySmall,
            color = c.onSurfaceVariant,
            modifier = Modifier.padding(top = 10.dp),
        )
    }
}

@Composable
private fun Legend(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(color))
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 5.dp))
    }
}

// ---------- Earnings ----------

@Composable
internal fun EarningsCard(e: Earnings, companyName: String, showNext: Boolean = true) {
    val c = MaterialTheme.colorScheme
    val uri = LocalUriHandler.current
    Column {
        e.next?.takeIf { showNext }?.let { next ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(c.primaryContainer), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.CalendarMonth, null, tint = c.onPrimaryContainer)
                }
                Column(Modifier.padding(start = 12.dp)) {
                    Text(tx("Next results"), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                    Text(date(next, "EEE d MMM yyyy"), fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    if (e.nextEstimated) Text(tx("Estimated from past dates"), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                }
            }
        }
        if (e.past.isNotEmpty() || e.coming.isNotEmpty()) {
            Text(
                txf("Profit per share{0}, last {1} and next {2} quarters", e.currency?.let { txf(" in {0}", it) } ?: "", e.past.size, e.coming.size),
                style = MaterialTheme.typography.bodySmall,
                color = c.onSurfaceVariant,
                modifier = Modifier.padding(top = 14.dp),
            )
            EpsChart(e)
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(top = 2.dp)) {
                Legend(Grey, tx("Expected"))
                Legend(Positive, tx("Beat"))
                Legend(Negative, tx("Missed"))
            }
            // The exact numbers under the chart, newest first.
            Column(Modifier.padding(top = 8.dp)) {
                (e.coming.sortedByDescending { it.end } + e.past.sortedByDescending { it.end }).forEach { q ->
                    HorizontalDivider()
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        Text(InsightsParser.quarterLabel(q.end), style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(64.dp))
                        if (q.actual != null) {
                            Text(txf("expected {0} → ", q.expected?.let(::num) ?: "–"), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                            Text(num(q.actual!!), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                            q.surprise?.let { s -> Text("  " + pct(s, 0, signed = true), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = if (s >= 0) Positive else Negative) }
                        } else {
                            Text(
                                txf("expected {0}", q.expected?.let(::num) ?: "–") + (q.revenueExpected?.let { txf(" · sales {0}", big(it)) } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = c.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                                textAlign = androidx.compose.ui.text.style.TextAlign.End,
                            )
                        }
                    }
                }
            }
        }
        if (e.years.isNotEmpty()) {
            Text(tx("Analysts' forecast for the full business year"), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                e.years.forEach { y ->
                    Column(Modifier.weight(1f).background(c.surface, RoundedCornerShape(12.dp)).padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(txf("Year to {0}", LocalDate.ofEpochDay(y.end).format(DateTimeFormatter.ofPattern("MMM yyyy", com.vibestocks.core.Lang.locale))), style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
                        Row {
                            Text(y.eps?.let { num(it) + " " + (e.currency ?: "") } ?: "–", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            y.growth?.let { g -> Text("  " + pct(g, 0, signed = true), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = if (g >= 0) Positive else Negative) }
                        }
                    }
                }
            }
        }
        Row(
            Modifier.padding(top = 12.dp).clip(RoundedCornerShape(8.dp)).clickable {
                runCatching { uri.openUri("https://www.google.com/search?q=" + java.net.URLEncoder.encode(txf("{0} investor relations earnings call", companyName), "UTF-8")) }
            }.padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.AutoMirrored.Filled.OpenInNew, null, Modifier.size(16.dp), tint = c.primary)
            Text(txf("Find the earnings call on {0}'s investor page", companyName), color = c.primary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.padding(start = 6.dp))
        }
    }
}

/** Grey ring = expected, filled dot = actual (green beat, red miss), coming quarters as rings only. */
@Composable
private fun EpsChart(e: Earnings) {
    val qs = (e.past + e.coming).sortedBy { it.end }
    val values = qs.flatMap { listOfNotNull(it.expected, it.actual) }
    if (values.isEmpty()) return
    val lo = values.min(); val hi = values.max()
    val span = (hi - lo).takeIf { it > 1e-9 } ?: 1.0
    val pos = Positive; val neg = Negative; val grid = MaterialTheme.colorScheme.outlineVariant
    val firstComing = qs.indexOfFirst { it.actual == null }
    Canvas(Modifier.fillMaxWidth().padding(top = 8.dp).height(110.dp)) {
        val n = qs.size
        val step = size.width / n
        fun x(i: Int) = step * (i + 0.5f)
        fun y(v: Double) = (size.height - 10.dp.toPx() - ((v - lo) / span).toFloat() * (size.height - 24.dp.toPx()))
        if (firstComing > 0) drawLine(grid, Offset(step * firstComing, 0f), Offset(step * firstComing, size.height), strokeWidth = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)))
        qs.forEachIndexed { i, q ->
            q.expected?.let { drawCircle(Grey, 6.dp.toPx(), Offset(x(i), y(it)), style = Stroke(1.6.dp.toPx())) }
            q.actual?.let { a -> drawCircle(if ((q.surprise ?: 0.0) >= 0) pos else neg, 6.dp.toPx(), Offset(x(i), y(a))) }
        }
    }
    Row(Modifier.fillMaxWidth()) {
        qs.forEach { q -> Text(InsightsParser.quarterLabel(q.end), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
}

// ---------- News ----------

@Composable
internal fun NewsCard(
    news: RankingViewModel.NewsState?,
    german: Boolean,
    onGerman: (Boolean) -> Unit,
    onRetry: () -> Unit,
    /** Links already shown on the Coming up card. */
    exclude: Set<String> = emptySet(),
) {
    val c = MaterialTheme.colorScheme
    val uri = LocalUriHandler.current
    var all by rememberSaveable { mutableStateOf(false) }
    Column {
        Box(Modifier.width(120.dp)) {
            Segmented(listOf(false, true), german, label = { if (it) "DE" else "EN" }, onPick = onGerman, height = 28.dp)
        }
        Text(
            if (german) tx("German headlines from Google News, found by name") else tx("English headlines from Yahoo Finance"),
            style = MaterialTheme.typography.labelSmall,
            color = c.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp, bottom = 4.dp),
        )
        when {
            news == null || (news.loading && news.items.isEmpty()) -> LoadNote(true, null, tx("Headlines"), onRetry)
            news.error != null -> LoadNote(false, news.error, tx("Headlines"), onRetry)
            news.items.isEmpty() -> Text(tx("No recent headlines."), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            else -> {
                val items = news.items.filter { it.link !in exclude }
                val shown = if (all) items else items.take(4)
                shown.forEachIndexed { i, h ->
                    if (i > 0) HorizontalDivider()
                    TaggedHeadline(h, h.epochSec?.let(::ago)) { runCatching { uri.openUri(h.link) } }
                }
                if (items.size > 4) TextButton(onClick = { all = !all }) { Text(if (all) tx("Show fewer") else txf("All {0} headlines", items.size)) }
                Text(tx("Tags and good or bad are read from the words in each headline, so they can be wrong."), style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
            }
        }
    }
}

// ---------- Trend ----------

@Composable
internal fun TrendCard(daily: List<PricePoint>, benchmark: List<PricePoint>?) {
    val lt = remember(daily, benchmark) { Trend.longTerm(daily, benchmark) } ?: return
    val st = remember(daily) { Trend.shortTerm(daily) }
    val c = MaterialTheme.colorScheme
    var short by rememberSaveable { mutableStateOf(false) }
    Column {
        if (st != null) Segmented(listOf(false, true), short, label = { if (it) tx("Short term") else tx("Long term") }, onPick = { short = it }, height = 34.dp)
        Spacer(Modifier.height(10.dp))
        if (!short || st == null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val up = lt.vsAverage >= 0
                Text(
                    lt.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                    color = if (up) c.onPrimaryContainer else c.onErrorContainer,
                    modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(if (up) c.primaryContainer else c.errorContainer).padding(horizontal = 8.dp, vertical = 2.dp),
                )
                Text(txf("  {0} {1} its 200-day average", pct(abs(lt.vsAverage), 0), if (up) tx("above") else tx("below")), style = MaterialTheme.typography.bodyMedium)
            }
            val line = Positive
            Canvas(Modifier.fillMaxWidth().padding(vertical = 8.dp).height(90.dp)) {
                val all = lt.prices + lt.averages.filterNotNull()
                val lo = all.min(); val hi = all.max(); val span = (hi - lo).takeIf { it > 1e-9 } ?: 1.0
                fun pt(i: Int, v: Double) = Offset(i * size.width / (lt.prices.size - 1).coerceAtLeast(1), (size.height - (v - lo) / span * size.height).toFloat())
                val avg = Path(); var started = false
                lt.averages.forEachIndexed { i, v -> if (v != null) { val p = pt(i, v); if (!started) { avg.moveTo(p.x, p.y); started = true } else avg.lineTo(p.x, p.y) } }
                drawPath(avg, Grey, style = Stroke(1.6.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))))
                val pr = Path()
                lt.prices.forEachIndexed { i, v -> val p = pt(i, v); if (i == 0) pr.moveTo(p.x, p.y) else pr.lineTo(p.x, p.y) }
                drawPath(pr, line, style = Stroke(2.dp.toPx()))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Legend(Positive, tx("Price, 1 year"))
                Legend(Grey, tx("200-day average"))
            }
            lt.year?.let { Kv2(tx("Last 12 months"), pct(it, 0, signed = true), if (it >= 0) Positive else Negative) }
            lt.benchmarkYear?.let { Kv2(tx("MSCI World, same time"), pct(it, 0, signed = true), null) }
            Text(
                tx("A slow signal for the big picture, from the prices the app already has. Not a timing tool."),
                style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp),
            )
        } else {
            Text(st.label, fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Text(tx("Strong sell"), fontSize = 11.sp, color = c.onSurfaceVariant, modifier = Modifier.weight(1f))
                Text(tx("Neutral"), fontSize = 11.sp, color = c.onSurfaceVariant)
                Text(tx("Strong buy"), fontSize = 11.sp, color = c.onSurfaceVariant, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.End)
            }
            val neg = Negative; val pos = Positive; val mark = c.onSurface
            Canvas(Modifier.fillMaxWidth().padding(vertical = 6.dp).height(20.dp)) {
                val y = size.height / 2
                drawRoundRect(Brush.horizontalGradient(listOf(neg, Grey, pos)), topLeft = Offset(0f, y - 6.dp.toPx()), size = androidx.compose.ui.geometry.Size(size.width, 12.dp.toPx()), cornerRadius = androidx.compose.ui.geometry.CornerRadius(6.dp.toPx()))
                val x = (st.pressure * size.width).toFloat()
                drawLine(mark, Offset(x, 0f), Offset(x, size.height), strokeWidth = 4.dp.toPx())
            }
            Kv2(tx("Last 5 days"), pct(st.fiveDays, 1, signed = true), if (st.fiveDays >= 0) Positive else Negative)
            Kv2(tx("RSI (14 days)"), String.format(com.vibestocks.core.Lang.locale, "%.0f", st.rsi), null)
            Text(
                tx("RSI over 70 means it rose fast lately, under 30 that it fell fast. Short-term signals flip every few days: use them to understand a move, not to time buying and selling."),
                style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun Kv2(label: String, value: String, color: Color?) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = color ?: MaterialTheme.colorScheme.onSurface)
    }
}

// ---------- ETF holdings ----------

@Composable
internal fun InsideCard(h: Holdings, onSeeAll: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Column {
        Text(
            if (h.complete) txf("Biggest 5 of {0} holdings", h.count ?: h.top.size) else tx("Biggest 5 holdings"),
            style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant,
        )
        val max = h.top.maxOfOrNull { it.weight } ?: 1.0
        h.top.take(5).forEachIndexed { i, x -> HoldingRow(i, x, max) }
        TextButton(onClick = onSeeAll) { Text(tx("See what's inside")) }
    }
}

@Composable
private fun HoldingRow(i: Int, x: Holding, max: Double) {
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("${i + 1}", fontSize = 12.sp, color = c.onSurfaceVariant, modifier = Modifier.width(26.dp))
        Text(x.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Box(Modifier.padding(horizontal = 8.dp).width(64.dp).height(6.dp).clip(RoundedCornerShape(3.dp)).background(c.outlineVariant)) {
            Box(Modifier.fillMaxWidth((x.weight / max).toFloat().coerceIn(0.02f, 1f)).height(6.dp).background(Positive))
        }
        Text(pct(x.weight, 1), fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(48.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
    }
}

/** Full screen: Companies (searchable), Countries and Sectors of one fund. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhatsInsideScreen(name: String, isin: String?, h: Holdings, onBack: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val uri = LocalUriHandler.current
    var tab by rememberSaveable { mutableStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    Scaffold(topBar = {
        TopAppBar(
            title = {
                Column {
                    Text(tx("What's inside"), fontFamily = Display, fontWeight = FontWeight.Bold)
                    Text(name + (h.count?.let { txf(" · {0} holdings", it) } ?: ""), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tx("Back")) } },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = c.background),
        )
    }) { pad ->
        Column(Modifier.padding(pad).padding(horizontal = 16.dp)) {
            Segmented(listOf(0, 1, 2), tab, label = { listOf(tx("Companies"), tx("Countries"), tx("Sectors"))[it] }, onPick = { tab = it }, height = 36.dp)
            Spacer(Modifier.height(10.dp))
            when (tab) {
                0 -> {
                    if (h.complete) OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true, leadingIcon = { Icon(Icons.Default.Search, null) }, placeholder = { Text(txf("Search {0} companies", h.top.size)) })
                    val list = h.top.filter { query.isBlank() || it.name.contains(query, true) || it.symbol?.contains(query, true) == true }
                    val max = h.top.maxOfOrNull { it.weight } ?: 1.0
                    LazyColumn(Modifier.weight(1f)) {
                        itemsIndexed(list, key = { i, x -> "${i} ${x.name}" }) { _, x -> HoldingRow(h.top.indexOf(x), x, max); HorizontalDivider() }
                        if (!h.complete) item {
                            Text(
                                txf("Yahoo lists the biggest {0} holdings only. The fund company publishes the full list:", h.top.size),
                                style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp),
                            )
                            TextButton(onClick = {
                                runCatching { uri.openUri("https://www.google.com/search?q=" + java.net.URLEncoder.encode(txf("{0} holdings", isin ?: name), "UTF-8")) }
                            }) { Text(tx("Find every holding of this fund")) }
                        }
                    }
                }
                1 -> WeightList(h.countries, tx("No country split for this fund from Yahoo yet. The fund company's page has it."))
                else -> WeightList(h.sectors, tx("No sector split for this fund."))
            }
        }
    }
}

@Composable
private fun WeightList(items: List<Pair<String, Double>>, empty: String) {
    val c = MaterialTheme.colorScheme
    if (items.isEmpty()) { Text(empty, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant); return }
    val max = items.maxOf { it.second }
    LazyColumn {
        itemsIndexed(items) { _, (label, w) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(130.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Box(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp)).background(c.outlineVariant)) {
                    Box(Modifier.fillMaxWidth((w / max).toFloat().coerceIn(0.02f, 1f)).height(8.dp).background(Positive))
                }
                Text(pct(w, 1), fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(56.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
            }
            HorizontalDivider()
        }
    }
}

/** "Results 28 Jan": a company reports within the next 8 weeks. Nothing for dates further out or past. */
@Composable
fun ResultsTag(epochDay: Long, modifier: Modifier = Modifier) {
    val today = LocalDate.now().toEpochDay()
    if (epochDay < today || epochDay > today + 56) return
    val c = MaterialTheme.colorScheme
    val text = when (epochDay - today) {
        0L -> tx("Results today")
        1L -> tx("Results tomorrow")
        else -> tx("Results ") + LocalDate.ofEpochDay(epochDay).format(DateTimeFormatter.ofPattern("d MMM", com.vibestocks.core.Lang.locale))
    }
    Row(
        modifier.clip(RoundedCornerShape(6.dp)).background(c.secondaryContainer).padding(horizontal = 6.dp, vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.CalendarMonth, null, Modifier.size(12.dp), tint = c.onSecondaryContainer)
        Text(text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = c.onSecondaryContainer, modifier = Modifier.padding(start = 4.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// ---------- formatting ----------

private fun num(v: Double): String = if (abs(v) >= 1000) String.format(com.vibestocks.core.Lang.locale, "%,.0f", v) else String.format(com.vibestocks.core.Lang.locale, "%.2f", v)

private fun big(v: Double): String = when {
    abs(v) >= 1e9 -> String.format(com.vibestocks.core.Lang.locale, tx("%.1f bn"), v / 1e9)
    abs(v) >= 1e6 -> String.format(com.vibestocks.core.Lang.locale, "%.0f m", v / 1e6)
    else -> String.format(com.vibestocks.core.Lang.locale, "%,.0f", v)
}

private fun date(epochSec: Long, pattern: String): String =
    Instant.ofEpochSecond(epochSec).atZone(ZoneId.of("UTC")).toLocalDate().format(DateTimeFormatter.ofPattern(pattern, com.vibestocks.core.Lang.locale))

private fun ago(epochSec: Long): String {
    val m = (System.currentTimeMillis() / 1000 - epochSec) / 60
    return when {
        m < 1 -> tx("just now")
        m < 60 -> txf("{0} min ago", m)
        m < 48 * 60 -> txf("{0} h ago", m / 60)
        else -> txf("{0} d ago", m / 1440)
    }
}

@Suppress("unused")
private fun headlineKey(h: Headline) = h.link
