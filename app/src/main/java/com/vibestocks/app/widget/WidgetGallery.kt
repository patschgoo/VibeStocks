package com.vibestocks.app.widget

import com.vibestocks.core.tx
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.compose

/**
 * The real widgets, drawn by Glance at fixed home screen sizes on a wallpaper-like background, so CI can
 * screenshot them for the README (a launcher can't be scripted to place widgets). Page 1: the watchlist's
 * three layouts; page 2: one asset and the pick of the day.
 */
@Composable
fun WidgetGallery(page: Int, onBack: () -> Unit) {
    val context = LocalContext.current
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        runCatching { WidgetStore.rebuild(context) }
        ready = true
    }
    val wide = 379.dp
    val specs: List<Triple<String, GlanceAppWidget, DpSize>> = if (page == 2) listOf(
        Triple(tx("One asset, 4×1"), AssetWidget(), DpSize(wide, 92.dp)),
        Triple(tx("Pick of the day, 4×2"), PickWidget(), DpSize(wide, 190.dp)),
    ) else listOf(
        Triple(tx("Watchlist, 4×1: strip"), WatchlistWidget(), DpSize(wide, 92.dp)),
        Triple(tx("Watchlist, 4×2: list"), WatchlistWidget(), DpSize(wide, 210.dp)),
        Triple(tx("Watchlist, 4×3: cards"), WatchlistWidget(), DpSize(wide, 300.dp)),
    )
    Box(
        Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF1D3B4F), Color(0xFF0B1220), Color(0xFF173327)))),
    ) {
        Column(
            Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(tx("Home screen widgets"), color = Color.White, fontSize = 24.sp)
            if (!ready) Text(tx("Loading…"), color = Color.White)
            else {
                if (page == 2) {
                    Label(tx("One asset, 1×1 and 2×2"))
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        WidgetView(AssetWidget(), DpSize(90.dp, 100.dp))
                        WidgetView(AssetWidget(), DpSize(180.dp, 190.dp))
                    }
                }
                specs.forEach { (label, widget, size) ->
                    Label(label)
                    WidgetView(widget, size)
                }
            }
        }
    }
}

@Composable
private fun Label(text: String) = Text(text, color = Color(0xFFD3DAE6), fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))

@Composable
private fun WidgetView(widget: GlanceAppWidget, size: DpSize) {
    val context = LocalContext.current
    var views by remember { mutableStateOf<RemoteViews?>(null) }
    LaunchedEffect(size) { views = runCatching { widget.compose(context, size = size) }.getOrNull() }
    AndroidView(
        factory = { FrameLayout(it) },
        update = { frame ->
            views?.let { rv ->
                frame.removeAllViews()
                frame.addView(rv.apply(context, frame))
            }
        },
        modifier = Modifier.size(size.width, size.height),
    )
}
