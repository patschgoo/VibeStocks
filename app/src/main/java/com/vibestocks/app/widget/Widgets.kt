package com.vibestocks.app.widget

import com.vibestocks.core.txf
import com.vibestocks.core.tx
import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import com.vibestocks.core.WidgetItem
import com.vibestocks.core.WidgetSnapshot
import java.time.LocalDate

/*
 * Each widget has a few layouts, each drawn for one size on the home screen. When you resize a widget it
 * switches to the layout made for the new size instead of stretching one (SizeMode.Exact gives the real size):
 *  - Watchlist: 1 row high = slim strip, 2 rows = list, 3+ rows = cards with a 1-year chart.
 *  - One asset: 1×1 = score ring, 1 row wide = row with ring and chart, 2×2 and up = square with chart.
 *  - Pick of the day: like one asset, and a full card at 4×2.
 */

/** Below this height a widget is one row high. */
private val ONE_ROW = 120.dp
/** From this width a widget is (nearly) the full width of the home screen. */
private val WIDE = 250.dp
/** From this height the watchlist has room for chart cards. */
private val CARDS = 240.dp

// ---------- watchlist ----------

class WatchlistWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snap = WidgetStore.load(context)
        if (snap == null) WidgetWork.rebuildSoon(context, force = true)
        val pal = Pal.of(context)
        provideContent { WatchlistContent(context, pal, snap) }
    }
}

@Composable
internal fun WatchlistContent(context: Context, pal: Pal, snap: WidgetSnapshot?) {
    val size = LocalSize.current
    val items = snap?.watch.orEmpty()
    when {
        snap == null -> Message(context, pal, tx("Watchlist"), tx("Loading… open VibeStocks once if this stays empty."))
        items.isEmpty() -> Message(context, pal, tx("Watchlist"), tx("Tap ☆ on an asset's page in VibeStocks to see it here."))
        size.height < ONE_ROW -> WatchStrip(context, pal, items, size)
        size.height < CARDS || size.width < WIDE -> WatchList(context, pal, snap, items, size)
        else -> WatchCards(context, pal, snap, items, size)
    }
}

/** One row high: up to 4 assets side by side with score and change. */
@Composable
private fun WatchStrip(context: Context, pal: Pal, items: List<WidgetItem>, size: DpSize) {
    val n = ((size.width.value - 40) / 92).toInt().coerceIn(1, 4)
    Frame(pal, pad = 10.dp) {
        Row(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Box(GlanceModifier.clickable(openApp(context))) {
                androidx.glance.Image(androidx.glance.ImageProvider(com.vibestocks.app.R.drawable.widget_logo), tx("VibeStocks"), GlanceModifier.width(18.dp).height(18.dp))
            }
            items.take(n).forEach { a ->
                Spacer(GlanceModifier.width(8.dp))
                Column(GlanceModifier.defaultWeight().clickable(openApp(context, a.symbol))) {
                    Text(shortName(a.name), style = style(pal.ink, 12.5f, FontWeight.Bold), maxLines = 1)
                    Spacer(GlanceModifier.height(3.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ScoreChip(pal, a.score)
                        Spacer(GlanceModifier.width(4.dp))
                        Change(pal, a, 11.5f)
                    }
                }
            }
        }
    }
}

/** Two rows high (or narrow): a list, as many rows as fit. */
@Composable
private fun WatchList(context: Context, pal: Pal, snap: WidgetSnapshot, items: List<WidgetItem>, size: DpSize) {
    val narrow = size.width < WIDE
    val fit = ((size.height.value - 24 - 26) / 38).toInt().coerceIn(1, 8)
    val shown = items.take(if (items.size > fit) (fit - 1).coerceAtLeast(1) else fit)
    Frame(pal) {
        Column(GlanceModifier.fillMaxSize()) {
            Header(context, pal, tx("Watchlist"), pricesLabel(snap.pricesDay, snap.built))
            Column(GlanceModifier.fillMaxWidth()) {
                shown.forEach { a -> if (narrow) NarrowRow(context, pal, a) else ListRow(context, pal, a) }
            }
            if (shown.size < items.size) {
                Text(
                    txf("+{0} more in the app", items.size - shown.size),
                    style = style(pal.mute, 11f),
                    modifier = GlanceModifier.padding(top = 3.dp).clickable(openApp(context)),
                )
            }
        }
    }
}

@Composable
private fun ListRow(context: Context, pal: Pal, a: WidgetItem) {
    Row(
        GlanceModifier.fillMaxWidth().height(38.dp).clickable(openApp(context, a.symbol)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(GlanceModifier.defaultWeight()) {
            Text(a.name, style = style(pal.ink, 13.5f, FontWeight.Bold), maxLines = 1)
            Row(verticalAlignment = Alignment.CenterVertically) {
                price(a)?.let { Text(it, style = style(pal.mute, 11f), maxLines = 1) }
                if (resultsText(a.earnings) != null) {
                    Spacer(GlanceModifier.width(5.dp))
                    ResultsTag(pal, a.earnings)
                }
            }
        }
        Spacer(GlanceModifier.width(6.dp))
        Change(pal, a)
        Spacer(GlanceModifier.width(6.dp))
        ScoreChip(pal, a.score)
    }
}

@Composable
private fun NarrowRow(context: Context, pal: Pal, a: WidgetItem) {
    Row(
        GlanceModifier.fillMaxWidth().height(38.dp).clickable(openApp(context, a.symbol)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(GlanceModifier.defaultWeight()) {
            Text(shortName(a.name), style = style(pal.ink, 13f, FontWeight.Bold), maxLines = 1)
            Change(pal, a, 11f)
        }
        Spacer(GlanceModifier.width(4.dp))
        ScoreChip(pal, a.score)
    }
}

/** Three or more rows high and wide: cards with a 1-year chart, two per row. */
@Composable
private fun WatchCards(context: Context, pal: Pal, snap: WidgetSnapshot, items: List<WidgetItem>, size: DpSize) {
    val rows = ((size.height.value - 24 - 26) / 124).toInt().coerceIn(1, 4)
    val shown = items.take(rows * 2)
    val usedRows = (shown.size + 1) / 2
    val cardH = ((size.height.value - 24 - 26 - (rows - 1) * 8) / rows).dp
    val cardW = ((size.width.value - 24 - 8) / 2).dp
    Frame(pal) {
        Column(GlanceModifier.fillMaxSize()) {
            Header(context, pal, tx("Watchlist"), pricesLabel(snap.pricesDay, snap.built))
            Column(GlanceModifier.fillMaxWidth()) {
                for (r in 0 until usedRows) {
                    if (r > 0) Spacer(GlanceModifier.height(8.dp))
                    Row(GlanceModifier.fillMaxWidth().height(cardH)) {
                        Card(context, pal, shown[r * 2], cardW, cardH, GlanceModifier.defaultWeight())
                        Spacer(GlanceModifier.width(8.dp))
                        shown.getOrNull(r * 2 + 1)?.let { Card(context, pal, it, cardW, cardH, GlanceModifier.defaultWeight()) }
                            ?: Spacer(GlanceModifier.defaultWeight())
                    }
                }
            }
        }
    }
}

@Composable
private fun Card(context: Context, pal: Pal, a: WidgetItem, w: Dp, h: Dp, modifier: GlanceModifier) {
    val tag = resultsText(a.earnings) != null
    val chartH = (h.value - 20 - 34 - 16 - (if (tag) 18 else 0) - 8).coerceAtLeast(0f).dp
    Column(
        modifier.fillMaxHeight().background(pal.inner).cornerRadius(16.dp).padding(10.dp).clickable(openApp(context, a.symbol)),
    ) {
        Row(GlanceModifier.fillMaxWidth()) {
            Text(shortName(a.name), style = style(pal.ink, 13f, FontWeight.Bold), maxLines = 2, modifier = GlanceModifier.defaultWeight().height(34.dp))
            Spacer(GlanceModifier.width(4.dp))
            ScoreChip(pal, a.score)
        }
        Spacer(GlanceModifier.height(4.dp))
        Spark(context, pal, a.spark, (w.value - 20).dp, chartH)
        Spacer(GlanceModifier.height(4.dp))
        ChangeLine(pal, a)
        if (tag) {
            Spacer(GlanceModifier.height(4.dp))
            ResultsTag(pal, a.earnings)
        }
    }
}

// ---------- one asset ----------

class AssetWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snap = WidgetStore.load(context)
        val widgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(id) }.getOrNull()
        val chosen = widgetId?.let { WidgetStore.assetFor(context, it) }
        val symbol = chosen ?: snap?.watch?.firstOrNull()?.symbol ?: snap?.pick?.symbol
        val item = symbol?.let { snap?.find(it) }
        // Just chosen and not in the file yet: build it, this widget redraws when done.
        if (snap == null || (chosen != null && item == null)) WidgetWork.rebuildSoon(context, force = true)
        val pal = Pal.of(context)
        provideContent { AssetContent(context, pal, item, null) }
    }
}

/** One asset in the layout made for the widget's size. [label] replaces the price line ("Pick of the day"). */
@Composable
internal fun AssetContent(context: Context, pal: Pal, item: WidgetItem?, label: String?) {
    val size = LocalSize.current
    when {
        item == null -> Message(context, pal, label ?: tx("VibeStocks"), tx("Loading… open VibeStocks once if this stays empty."))
        size.width < 110.dp && size.height < ONE_ROW -> AssetDot(context, pal, item)
        size.height < ONE_ROW -> AssetRow(context, pal, item, label, size)
        else -> AssetSquare(context, pal, item, label, size)
    }
}

/** 1×1: the score ring on a disc, the name under it, like an app icon. */
@Composable
private fun AssetDot(context: Context, pal: Pal, a: WidgetItem) {
    Column(
        GlanceModifier.fillMaxSize().clickable(openApp(context, a.symbol)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Ring(context, pal, a.score, 54.dp, 4.5.dp, 16f, disc = pal.disc)
        Spacer(GlanceModifier.height(4.dp))
        Text(shortName(a.name), style = style(androidx.compose.ui.graphics.Color.White, 11.5f), maxLines = 1)
    }
}

/** One row high: ring, name, price and change, and a small chart when wide. */
@Composable
private fun AssetRow(context: Context, pal: Pal, a: WidgetItem, label: String?, size: DpSize) {
    Frame(pal, pad = 10.dp) {
        Row(GlanceModifier.fillMaxSize().clickable(openApp(context, a.symbol)), verticalAlignment = Alignment.CenterVertically) {
            Ring(context, pal, a.score, 46.dp, 4.dp, 15f)
            Spacer(GlanceModifier.width(10.dp))
            Column(GlanceModifier.defaultWeight()) {
                label?.let { Text(it, style = style(pal.mute, 10.5f, FontWeight.Medium), maxLines = 1) }
                Text(a.name, style = style(pal.ink, 15f, FontWeight.Bold), maxLines = 1)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    price(a)?.let { Text("${it} · ", style = style(pal.mute, 11.5f), maxLines = 1) }
                    Change(pal, a, 11.5f)
                }
            }
            if (size.width >= WIDE) {
                Spacer(GlanceModifier.width(8.dp))
                Spark(context, pal, a.spark, 80.dp, 34.dp)
            }
        }
    }
}

/** 2×2 and bigger: name, ring, a 1-year chart filling the rest, this year and the results date. */
@Composable
private fun AssetSquare(context: Context, pal: Pal, a: WidgetItem, label: String?, size: DpSize) {
    val tag = resultsText(a.earnings) != null
    val chartH = (size.height.value - 24 - 44 - 8 - 16 - (if (tag) 20 else 0) - 4).coerceAtLeast(0f).dp
    Frame(pal) {
        Column(GlanceModifier.fillMaxSize().clickable(openApp(context, a.symbol))) {
            Row(GlanceModifier.fillMaxWidth().height(44.dp)) {
                Column(GlanceModifier.defaultWeight()) {
                    Text(shortName(a.name), style = style(pal.ink, 15f, FontWeight.Bold), maxLines = if (label == null) 1 else 1)
                    Text(label ?: price(a).orEmpty(), style = style(pal.mute, 11f, if (label != null) FontWeight.Medium else FontWeight.Normal), maxLines = 1)
                }
                Spacer(GlanceModifier.width(6.dp))
                Ring(context, pal, a.score, 40.dp, 4.dp, 13f)
            }
            Spacer(GlanceModifier.height(8.dp))
            Spark(context, pal, a.spark, (size.width.value - 24).dp, chartH)
            Spacer(GlanceModifier.height(4.dp))
            ChangeLine(pal, a)
            if (tag) {
                Spacer(GlanceModifier.height(4.dp))
                ResultsTag(pal, a.earnings)
            }
        }
    }
}

// ---------- pick of the day ----------

class PickWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snap = WidgetStore.load(context)
        // A new day: pick again from the saved list (no download needed).
        if (snap == null || snap.pickDay != LocalDate.now().toEpochDay()) WidgetWork.rebuildSoon(context, force = true)
        val pal = Pal.of(context)
        provideContent { PickContent(context, pal, snap?.pick) }
    }
}

@Composable
internal fun PickContent(context: Context, pal: Pal, item: WidgetItem?) {
    val size = LocalSize.current
    if (item == null || size.height < ONE_ROW || size.width < WIDE) {
        AssetContent(context, pal, item, tx("Pick of the day"))
        return
    }
    Frame(pal) {
        Column(GlanceModifier.fillMaxSize()) {
            Header(context, pal, tx("Pick of the day"), tx("Top 100"))
            Row(
                GlanceModifier.fillMaxWidth().defaultWeight().clickable(openApp(context, item.symbol)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(GlanceModifier.defaultWeight()) {
                    Text(shortName(item.name), style = style(pal.ink, 16f, FontWeight.Bold), maxLines = 2)
                    val facts = listOfNotNull(typeLabel(item.type), price(item), item.years?.let { txf("{0} y", it.toInt()) }).joinToString(" · ")
                    Text(facts, style = style(pal.mute, 11.5f), maxLines = 1)
                    Spacer(GlanceModifier.height(5.dp))
                    ChangeLine(pal, item)
                }
                Spacer(GlanceModifier.width(8.dp))
                Spark(context, pal, item.spark, 100.dp, 48.dp)
                Spacer(GlanceModifier.width(8.dp))
                Ring(context, pal, item.score, 48.dp, 4.dp, 15f)
            }
            Text(tx("A new one from the top 100 each morning"), style = style(pal.mute, 10.5f), maxLines = 1)
        }
    }
}

// ---------- receivers ----------

class WatchlistWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WatchlistWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetWork.rebuildSoon(context, force = true)
        WidgetWork.ensureDaily(context)
    }
}

class AssetWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = AssetWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetWork.rebuildSoon(context, force = true)
        WidgetWork.ensureDaily(context)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        WidgetStore.forget(context, appWidgetIds)
    }
}

class PickWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PickWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetWork.rebuildSoon(context, force = true)
        WidgetWork.ensureDaily(context)
    }
}

/** Placed widgets of all kinds (for the settings text). */
internal fun placedCount(context: Context): Int {
    val m = AppWidgetManager.getInstance(context) ?: return 0
    return listOf(WatchlistWidgetReceiver::class.java, AssetWidgetReceiver::class.java, PickWidgetReceiver::class.java)
        .sumOf { m.getAppWidgetIds(android.content.ComponentName(context, it)).size }
}
