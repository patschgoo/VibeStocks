package com.vibestocks.app.widget

import com.vibestocks.core.tx
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.vibestocks.app.MainActivity
import com.vibestocks.app.R
import com.vibestocks.core.AssetType
import com.vibestocks.core.WidgetItem
import com.vibestocks.core.Widgets
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

/** The app's colours for a widget: dark or light like the app, on its card colour or see-through. */
internal class Pal(val dark: Boolean, val clear: Boolean) {
    val bg = if (dark) Color(0xFF0E131C) else Color(0xFFFFFFFF)
    /** Inner cards (the watchlist's chart cards). */
    val inner = when {
        clear -> if (dark) Color(0x55000000) else Color(0x66FFFFFF)
        dark -> Color(0xFF000000)
        else -> Color(0xFFF3F5F9)
    }
    val ink = if (dark) Color(0xFFEEF2F8) else Color(0xFF0F172A)
    val mute = when {
        clear && dark -> Color(0xFFD3DAE6)
        dark -> Color(0xFF9AA6BA)
        clear -> Color(0xFF2E3746)
        else -> Color(0xFF5B6577)
    }
    val line = when {
        clear -> if (dark) Color(0x40FFFFFF) else Color(0x300F172A)
        dark -> Color(0xFF263247)
        else -> Color(0xFFE3E7EE)
    }
    val pos = if (dark) Color(0xFF3DDC97) else Color(0xFF0A7F5F)
    val neg = if (dark) Color(0xFFFF8A7A) else Color(0xFFC0362C)
    val chipBg = if (dark) Color(0xFF0F3D2E) else Color(0xFFD9F2E9)
    val chipInk = if (dark) Color(0xFFB9F3DA) else Color(0xFF06402F)
    val tagBg = if (dark) Color(0xFF263247) else Color(0xFFE3E7EE)
    val track = if (dark) Color(0xFF263247) else Color(0xFFE3E7EE)
    /** Disc behind the 1×1 score ring. */
    val disc = if (clear) Color(0x66000000) else bg

    fun score(s: Int): Color = when {
        s >= 75 -> pos
        s >= 60 -> if (dark) Color(0xFF9BD84A) else Color(0xFF4F8A10)
        s >= 45 -> if (dark) Color(0xFFF2B84B) else Color(0xFFB26A00)
        else -> neg
    }

    fun change(v: Double): Color = if (v >= 0) pos else neg

    companion object {
        fun of(context: Context): Pal {
            val clear = WidgetStore.transparent(context)
            // See-through widgets sit on the wallpaper: light text reads on most of them.
            if (clear) return Pal(dark = true, clear = true)
            val dark = when (WidgetStore.themeOverride ?: WidgetStore.theme(context)) {
                "dark" -> true
                "light" -> false
                else -> (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            }
            return Pal(dark, clear = false)
        }
    }
}

internal fun style(color: Color, size: Float, weight: FontWeight = FontWeight.Normal) =
    TextStyle(color = ColorProvider(color), fontSize = size.sp, fontWeight = weight)

/** Opens the app, on this asset's page when [symbol] is given. */
internal fun openApp(context: Context, symbol: String? = null) = actionStartActivity(
    Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        // A distinct address per asset, so each row gets its own tap action.
        data = Uri.parse("vibestocks://widget/" + Uri.encode(symbol ?: "home"))
        symbol?.let { putExtra("symbol", it) }
    },
)

/** The widget's outer box: rounded, on the card colour unless the see-through setting is on. */
@Composable
internal fun Frame(pal: Pal, modifier: GlanceModifier = GlanceModifier, pad: Dp = 12.dp, content: @Composable () -> Unit) {
    val base = GlanceModifier.fillMaxSize().appWidgetBackground().cornerRadius(24.dp)
    Box(
        modifier = (if (pal.clear) base else base.background(pal.bg)).then(modifier).padding(pad),
        content = content,
    )
}

@Composable
internal fun Header(context: Context, pal: Pal, title: String, right: String?) {
    Row(
        GlanceModifier.fillMaxWidth().padding(bottom = 4.dp).clickable(openApp(context)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(ImageProvider(R.drawable.widget_logo), null, GlanceModifier.size(18.dp))
        Spacer(GlanceModifier.width(7.dp))
        Text(title, style = style(pal.ink, 14f, FontWeight.Bold), maxLines = 1, modifier = GlanceModifier.defaultWeight())
        right?.let { Text(it, style = style(pal.mute, 11f), maxLines = 1) }
    }
}

@Composable
internal fun ScoreChip(pal: Pal, score: Int?) {
    if (score == null) return
    Text(
        score.toString(),
        style = style(pal.chipInk, 12f, FontWeight.Bold),
        modifier = GlanceModifier.background(pal.chipBg).cornerRadius(7.dp).padding(horizontal = 6.dp, vertical = 1.dp),
    )
}

@Composable
internal fun Change(pal: Pal, item: WidgetItem, size: Float = 12.5f) {
    val (v, suffix) = item.thisYear?.let { it to "" } ?: item.perYear?.let { it to tx("/yr") } ?: return
    Text(pct(v) + suffix, style = style(pal.change(v), size, FontWeight.Bold), maxLines = 1)
}

/** "This year +11.2 %", or growth per year when this year isn't known. */
@Composable
internal fun ChangeLine(pal: Pal, item: WidgetItem) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(if (item.thisYear != null) tx("This year ") else tx("Per year "), style = style(pal.mute, 11f), maxLines = 1)
        val v = item.thisYear ?: item.perYear
        if (v != null) Text(pct(v), style = style(pal.change(v), 11f, FontWeight.Bold), maxLines = 1)
        else Text("–", style = style(pal.mute, 11f))
    }
}

/** Small "Results 26 Jan" tag, only for dates in the next 8 weeks (as on the Home tab). */
@Composable
internal fun ResultsTag(pal: Pal, epochDay: Long?) {
    val text = resultsText(epochDay) ?: return
    Text(
        text,
        style = style(pal.ink, 10f, FontWeight.Medium),
        maxLines = 1,
        modifier = GlanceModifier.background(pal.tagBg).cornerRadius(6.dp).padding(horizontal = 5.dp, vertical = 1.dp),
    )
}

internal fun resultsText(epochDay: Long?): String? {
    epochDay ?: return null
    val today = LocalDate.now().toEpochDay()
    if (epochDay < today || epochDay > today + Widgets.RESULTS_AHEAD_DAYS) return null
    return when (epochDay - today) {
        0L -> tx("Results today")
        1L -> tx("Results tomorrow")
        else -> tx("Results ") + LocalDate.ofEpochDay(epochDay).format(DateTimeFormatter.ofPattern("d MMM", com.vibestocks.core.Lang.locale))
    }
}

@Composable
internal fun Spark(context: Context, pal: Pal, values: List<Double>, w: Dp, h: Dp, modifier: GlanceModifier = GlanceModifier) {
    if (values.size < 2 || w < 8.dp || h < 8.dp) return
    val up = values.last() >= values.first()
    Image(
        ImageProvider(sparkBitmap(context, values, w, h, (if (up) pal.pos else pal.neg).toArgb())),
        null,
        modifier.size(w, h),
        contentScale = ContentScale.FillBounds,
    )
}

/** Score ring with the number in the middle. [disc] fills the inside (the 1×1 widget). */
@Composable
internal fun Ring(context: Context, pal: Pal, score: Int?, size: Dp, stroke: Dp, textSize: Float, disc: Color? = null) {
    Box(GlanceModifier.size(size), contentAlignment = Alignment.Center) {
        Image(
            ImageProvider(ringBitmap(context, score, size, stroke, pal.track.toArgb(), (score?.let(pal::score) ?: pal.mute).toArgb(), disc?.toArgb())),
            null,
            GlanceModifier.size(size),
        )
        Text(score?.toString() ?: "–", style = style(if (score == null) pal.mute else pal.ink, textSize, FontWeight.Bold))
    }
}

@Composable
internal fun Message(context: Context, pal: Pal, title: String, text: String) {
    Frame(pal) {
        Column(GlanceModifier.fillMaxSize().clickable(openApp(context))) {
            Header(context, pal, title, null)
            Text(text, style = style(pal.mute, 12f))
        }
    }
}

// ---------- drawing and formatting ----------

private fun density(context: Context) = context.resources.displayMetrics.density.coerceIn(1f, 2.5f)

internal fun sparkBitmap(context: Context, values: List<Double>, w: Dp, h: Dp, color: Int): Bitmap {
    val d = density(context)
    val wp = (w.value * d).toInt().coerceAtLeast(2)
    val hp = (h.value * d).toInt().coerceAtLeast(2)
    val bmp = Bitmap.createBitmap(wp, hp, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val lo = values.min()
    val hi = values.max()
    val span = (hi - lo).takeIf { it > 0 } ?: 1.0
    val inset = 2f * d
    val line = Path()
    values.forEachIndexed { i, v ->
        val x = i * (wp - 1f) / (values.size - 1)
        val y = (inset + (hp - 2 * inset) * (1 - (v - lo) / span)).toFloat()
        if (i == 0) line.moveTo(x, y) else line.lineTo(x, y)
    }
    val area = Path(line).apply { lineTo(wp.toFloat(), hp.toFloat()); lineTo(0f, hp.toFloat()); close() }
    c.drawPath(area, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; alpha = 36; style = Paint.Style.FILL })
    c.drawPath(line, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.STROKE
        strokeWidth = 1.8f * d
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    })
    return bmp
}

internal fun ringBitmap(context: Context, score: Int?, size: Dp, stroke: Dp, track: Int, color: Int, disc: Int?): Bitmap {
    val d = density(context)
    val px = (size.value * d).toInt().coerceAtLeast(4)
    val sw = stroke.value * d
    val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    if (disc != null) c.drawCircle(px / 2f, px / 2f, px / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = disc })
    val r = RectF(sw / 2 + (if (disc != null) 3 * d else 0f), sw / 2 + (if (disc != null) 3 * d else 0f), 0f, 0f).apply {
        right = px - left
        bottom = px - top
    }
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = sw; strokeCap = Paint.Cap.ROUND }
    c.drawArc(r, 0f, 360f, false, p.apply { this.color = track })
    if (score != null) c.drawArc(r, -90f, 360f * score.coerceIn(0, 100) / 100f, false, p.apply { this.color = color })
    return bmp
}

internal fun pct(v: Double): String {
    val s = String.format(com.vibestocks.core.Lang.locale, "%.1f %%", abs(v) * 100)
    return (if (v >= 0) "+" else "−") + s
}

/** "419.01 USD", "124.33 €", "1,197 €". */
internal fun price(item: WidgetItem): String? {
    val p = item.price ?: return null
    val n = if (p >= 1000) String.format(com.vibestocks.core.Lang.locale, "%,.0f", p) else String.format(com.vibestocks.core.Lang.locale, "%,.2f", p)
    return when (item.currency) {
        null -> n
        "EUR" -> "${n} €"
        else -> "${n} ${item.currency}"
    }
}

internal fun typeLabel(t: AssetType) = when (t) {
    AssetType.STOCK -> tx("Stock")
    AssetType.ETF -> "ETF"
    AssetType.COMMODITY -> tx("Commodity")
    AssetType.CRYPTO -> tx("Crypto")
    AssetType.CURRENCY -> tx("Currency")
}

/** "15 Dec": the day of the closing prices shown. */
internal fun pricesLabel(pricesDay: Long?, built: Long): String {
    val day = pricesDay?.let(LocalDate::ofEpochDay) ?: java.time.Instant.ofEpochMilli(built).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
    return day.format(DateTimeFormatter.ofPattern("d MMM", com.vibestocks.core.Lang.locale))
}

/** Short form of a long fund name for tight spots: "iShares Core MSCI World" stays, share-class tags go. */
internal fun shortName(name: String) = name.replace(Regex("""\s*\((Acc|Dist|US-listed)\)$"""), "")
    .replace(Regex(""" UCITS ETF.*$"""), "")
    .replace(Regex(""",? (Inc\.|plc|AG|SE|N\.V\.|Holding N\.V\.)$"""), "")
