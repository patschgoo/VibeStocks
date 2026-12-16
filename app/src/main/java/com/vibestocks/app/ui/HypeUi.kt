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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vibestocks.core.Headline
import com.vibestocks.core.Hype
import com.vibestocks.core.NewsTags
import com.vibestocks.core.Outlook
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

// ---------- colours ----------

val HypeHot: Color
    @Composable get() = Negative
val HypeWarm: Color
    @Composable get() = if (LocalDark.current) Color(0xFFFFB547) else Color(0xFFB26A00)
/** The outlook ring is blue, so it can't be mixed up with an orange score ring. */
val OutlookBlue: Color
    @Composable get() = if (LocalDark.current) Color(0xFF8AB4FF) else Color(0xFF2F62C8)

@Composable
fun hypeColor(percent: Int): Color = when {
    percent >= Hype.HIGH -> HypeHot
    percent >= 30 -> HypeWarm
    else -> Positive
}

@Composable
fun outlookColor(score: Int): Color = when {
    score >= 60 -> Positive
    score >= 40 -> HypeWarm
    else -> HypeHot
}

// ---------- list ----------

/** Red "Hype 86 %" on a ranking row, only when the hype check is high. */
@Composable
fun HypeTag(percent: Int, modifier: Modifier = Modifier) {
    if (percent < Hype.HIGH) return
    val col = HypeHot
    Row(
        modifier.clip(RoundedCornerShape(6.dp)).background(col.copy(alpha = 0.18f)).padding(horizontal = 6.dp, vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.Whatshot, null, Modifier.size(12.dp), tint = col)
        FitText(txf("Hype {0} %", percent), Modifier.padding(start = 3.dp), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = col)
    }
}

// ---------- rings at the top of the page ----------

@Composable
fun ValueRing(
    value: Int, color: Color, size: Dp, stroke: Dp, fontSize: TextUnit, modifier: Modifier = Modifier,
    /** Moves the number sideways, e.g. toward the part of the ring another ring doesn't cover. */
    textShift: Dp = 0.dp,
) {
    val track = MaterialTheme.colorScheme.surfaceVariant
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val w = stroke.toPx()
            val inset = Offset(w / 2, w / 2)
            val arc = Size(this.size.width - w, this.size.height - w)
            drawArc(track, 0f, 360f, useCenter = false, topLeft = inset, size = arc, style = Stroke(w))
            drawArc(color, -90f, value.coerceIn(0, 100) * 3.6f, useCenter = false, topLeft = inset, size = arc, style = Stroke(w, cap = StrokeCap.Round))
        }
        Text(
            value.toString(), fontFamily = Display, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface,
            // Three digits get a little smaller so "100" fits in the uncovered part.
            fontSize = if (value >= 100) fontSize * 0.85f else fontSize,
            modifier = Modifier.offset(x = textShift), maxLines = 1, softWrap = false,
        )
    }
}

/**
 * Score in front, Hype behind it on the left and Outlook on the right (the person's pick D, Dec 2026).
 * A tap on a small ring jumps to its card. Without hype or outlook it is the plain score ring.
 */
@Composable
fun ScoreHypeOutlook(score: Double, rank: Int?, hype: Int?, outlook: Int?, onHype: () -> Unit, onOutlook: () -> Unit) {
    val c = MaterialTheme.colorScheme
    if (hype == null && outlook == null) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            ScoreRing(score, big = true)
            if (rank != null) FitText(txf("Rank {0}", rank), style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
        }
        return
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.width(160.dp).height(80.dp)) {
            // The score covers the inner edge of each small ring, so their numbers sit toward the outside.
            if (hype != null) ValueRing(hype, hypeColor(hype), 52.dp, 5.dp, 16.sp, Modifier.align(Alignment.CenterStart).clip(CircleShape).clickable(onClick = onHype), textShift = (-6).dp)
            if (outlook != null) ValueRing(outlook, OutlookBlue, 52.dp, 5.dp, 16.sp, Modifier.align(Alignment.CenterEnd).clip(CircleShape).clickable(onClick = onOutlook), textShift = 6.dp)
            // The score sits on top, with a ring of page colour so the small rings tuck behind it.
            Box(Modifier.align(Alignment.Center).size(80.dp).background(c.background, CircleShape), contentAlignment = Alignment.Center) {
                ScoreRing(score, big = true)
            }
        }
        Row(Modifier.width(160.dp)) {
            // Labels shrink rather than break ("Outloo / k") or drop the rank number.
            FitText(if (hype != null) "Hype" else "", Modifier.width(52.dp), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = hype?.let { hypeColor(it) } ?: c.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            FitText(rank?.let { txf("Rank {0}", it) } ?: tx("Score"), Modifier.weight(1f), fontSize = 12.sp, color = c.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            FitText(if (outlook != null) tx("Outlook") else "", Modifier.width(52.dp), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = OutlookBlue, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}

// ---------- the two cards ----------

/** A bar from [left] through amber to [right], with a dot at [value] (0..100). */
@Composable
private fun Meter(value: Int, left: Color, mid: Color, right: Color, cut1: Float, cut2: Float, dot: Color, labels: List<String>) {
    val bg = MaterialTheme.colorScheme.surfaceContainer
    Column(Modifier.padding(top = 10.dp)) {
        Canvas(Modifier.fillMaxWidth().height(14.dp)) {
            val h = 8.dp.toPx()
            val y = (size.height - h) / 2
            val r = CornerRadius(h / 2, h / 2)
            drawRoundRect(left.copy(alpha = 0.35f), Offset(0f, y), Size(size.width * cut1, h), r)
            drawRect(mid.copy(alpha = 0.35f), Offset(size.width * cut1, y), Size(size.width * (cut2 - cut1), h))
            drawRoundRect(right.copy(alpha = 0.35f), Offset(size.width * cut2, y), Size(size.width * (1 - cut2), h), r)
            val x = (size.width * value / 100f).coerceIn(7.dp.toPx(), size.width - 7.dp.toPx())
            drawCircle(bg, 7.dp.toPx(), Offset(x, size.height / 2))
            drawCircle(dot, 5.dp.toPx(), Offset(x, size.height / 2))
        }
        Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            labels.forEach { Text(it, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

@Composable
private fun Pill(text: String, color: Color) {
    Text(
        text, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = color,
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(color.copy(alpha = 0.2f)).padding(horizontal = 9.dp, vertical = 3.dp),
    )
}

@Composable
private fun ReadingRow(label: String, value: String, dot: Color, valueColor: Color) {
    HorizontalDivider()
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(dot, CircleShape))
        Text(label, Modifier.weight(1f).padding(start = 8.dp), style = MaterialTheme.typography.bodyMedium)
        Text(value, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = valueColor, textAlign = androidx.compose.ui.text.style.TextAlign.End, modifier = Modifier.padding(start = 8.dp))
    }
}

/** Inside the "Hype check" section: the percentage, a Calm / Some / High bar and every sign with its number. */
@Composable
fun HypeCard(r: Hype.Result, stillLoading: Boolean) {
    val c = MaterialTheme.colorScheme
    val col = hypeColor(r.percent)
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${r.percent} %", fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 30.sp, color = col)
            Text(tx("of the hype signs are lit"), Modifier.weight(1f).padding(start = 8.dp), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            Pill(r.word, col)
        }
        Meter(r.percent, Positive, HypeWarm, HypeHot, 0.3f, 0.6f, col, listOf(tx("Calm"), tx("Some"), tx("High")))
        Column(Modifier.padding(top = 8.dp)) {
            r.readings.forEach { x ->
                val lit = when {
                    x.level >= 0.67 -> HypeHot
                    x.level >= 0.34 -> HypeWarm
                    else -> Positive
                }
                ReadingRow(x.sign.label, x.value, lit, if (x.level >= 0.34) lit else c.onSurfaceVariant)
            }
        }
        Text(
            (if (stillLoading) tx("Sales, analysts and headlines are still loading. ") else "") +
                tx("Not a forecast: hyped prices can keep rising for a while, or fall fast."),
            style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp),
        )
    }
}

/** Inside the "Outlook" section: the score out of 100, a Weak / Mixed / Good bar and every part. */
@Composable
fun OutlookCard(r: Outlook.Result) {
    val c = MaterialTheme.colorScheme
    val col = outlookColor(r.score)
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${r.score}", fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 30.sp, color = col)
            Text(tx("out of 100 · forecasts and news"), Modifier.weight(1f).padding(start = 8.dp), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            Pill(r.word, col)
        }
        Meter(r.score, HypeHot, HypeWarm, Positive, 0.4f, 0.6f, col, listOf(tx("Weak"), tx("Mixed"), tx("Good")))
        Column(Modifier.padding(top = 8.dp)) {
            r.readings.forEach { x ->
                val dot = when {
                    x.level >= 0.6 -> Positive
                    x.level >= 0.4 -> HypeWarm
                    else -> HypeHot
                }
                ReadingRow(x.part.label, x.value, dot, dot)
            }
        }
        Text(
            tx("Not a chance or a prediction: a summary of what analysts, past results and recent headlines say. Forecasts are often wrong."),
            style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp),
        )
    }
}

// ---------- coming up and tagged news ----------

/** A dated event on the Coming up card. */
data class Upcoming(val epochDay: Long, val title: String, val sub: String?)

@Composable
fun ComingUpCard(events: List<Upcoming>, deals: List<Headline>) {
    val c = MaterialTheme.colorScheme
    val uri = LocalUriHandler.current
    Column {
        events.forEachIndexed { i, e ->
            if (i > 0) HorizontalDivider()
            Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                val d = LocalDate.ofEpochDay(e.epochDay)
                Column(Modifier.width(46.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(d.dayOfMonth.toString(), fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text(d.format(DateTimeFormatter.ofPattern("MMM", com.vibestocks.core.Lang.locale)), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                }
                Column(Modifier.padding(start = 10.dp)) {
                    Text(e.title, style = MaterialTheme.typography.titleSmall)
                    e.sub?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant) }
                }
            }
        }
        if (deals.isNotEmpty()) {
            Row(Modifier.padding(top = if (events.isEmpty()) 0.dp else 12.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Business, null, Modifier.size(16.dp), tint = c.onSurface)
                Text(tx("Deals and big news, last 30 days"), Modifier.padding(start = 6.dp), style = MaterialTheme.typography.titleSmall)
            }
            deals.forEach { h ->
                HorizontalDivider()
                TaggedHeadline(h) { runCatching { uri.openUri(h.link) } }
            }
        }
    }
}

@Composable
private fun tagColor(t: NewsTags.Tag): Color = when (t) {
    NewsTags.Tag.DEAL -> Positive
    NewsTags.Tag.RESULTS -> MaterialTheme.colorScheme.onSurfaceVariant
    NewsTags.Tag.LEGAL -> HypeHot
    NewsTags.Tag.PRODUCT -> OutlookBlue
}

/** A headline with its tag (Deal, Results, Legal, Product) and good/bad dot above it. */
@Composable
fun TaggedHeadline(h: Headline, ago: String? = null, onOpen: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val tag = NewsTags.tag(h.title)
    val mood = NewsTags.mood(h.title)
    Column(Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(vertical = 10.dp)) {
        if (tag != null || mood != 0) Row(Modifier.padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (tag != null) Pill(tag.label, tagColor(tag))
            if (mood != 0) {
                val mc = if (mood > 0) Positive else HypeHot
                Box(Modifier.padding(start = if (tag != null) 8.dp else 0.dp).size(8.dp).background(mc, CircleShape))
                Text(if (mood > 0) tx("Good") else tx("Bad"), Modifier.padding(start = 4.dp), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            }
        }
        Text(h.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 3, overflow = TextOverflow.Ellipsis)
        val meta = listOfNotNull(h.source, ago).joinToString(" · ")
        if (meta.isNotEmpty()) Text(meta, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, modifier = Modifier.padding(top = 3.dp))
    }
}

/** Deal and legal headlines of the last 30 days, newest first, at most 3. */
fun bigNews(items: List<Headline>, nowSec: Long = System.currentTimeMillis() / 1000): List<Headline> =
    items.filter { (it.epochSec ?: 0) >= nowSec - 30 * 86_400 && NewsTags.tag(it.title).let { t -> t == NewsTags.Tag.DEAL || t == NewsTags.Tag.LEGAL } }.take(3)
