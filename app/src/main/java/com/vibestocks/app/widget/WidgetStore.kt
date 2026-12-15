package com.vibestocks.app.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.util.Log
import androidx.glance.appwidget.updateAll
import com.vibestocks.app.data.Repository
import com.vibestocks.core.Asset
import com.vibestocks.core.WidgetItem
import com.vibestocks.core.WidgetSnapshot
import com.vibestocks.core.Widgets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate

/**
 * Keeps the small file all home screen widgets draw from (filesDir/widgets.json), built from the saved
 * nightly list, the watchlist and the saved price histories. Widgets never parse the big list themselves.
 */
object WidgetStore {
    private const val TAG = "VibeStocks"
    private const val PREFS = "widgets"
    private const val KEY_ASSET = "asset_"

    private fun file(context: Context) = File(context.filesDir, "widgets.json")

    fun load(context: Context): WidgetSnapshot? {
        val f = file(context)
        return if (f.exists()) runCatching { Widgets.decode(f.readText()) }.getOrNull() else null
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** The asset chosen for a single-asset widget, or null if none was chosen yet. */
    fun assetFor(context: Context, appWidgetId: Int): String? = prefs(context).getString(KEY_ASSET + appWidgetId, null)

    fun setAssetFor(context: Context, appWidgetId: Int, symbol: String) =
        prefs(context).edit().putString(KEY_ASSET + appWidgetId, symbol).apply()

    fun forget(context: Context, appWidgetIds: IntArray) =
        prefs(context).edit().apply { appWidgetIds.forEach { remove(KEY_ASSET + it) } }.apply()

    /** Solid (the app's card colour) or see-through widget background; a setting in the app. */
    fun transparent(context: Context): Boolean = context.getSharedPreferences("ui", Context.MODE_PRIVATE).getString("widget_bg", null) == "clear"

    fun setTransparent(context: Context, on: Boolean) =
        context.getSharedPreferences("ui", Context.MODE_PRIVATE).edit().putString("widget_bg", if (on) "clear" else "solid").apply()

    /** Theme forced for this run (the CI screenshots' --es theme dark), or null. */
    @Volatile var themeOverride: String? = null

    /** "dark", "light" or null (follow the phone), the app's own theme setting. */
    fun theme(context: Context): String? = context.getSharedPreferences("ui", Context.MODE_PRIVATE).getString("theme", null)

    /** True when at least one VibeStocks widget is on a home screen. */
    fun anyPlaced(context: Context): Boolean {
        val m = AppWidgetManager.getInstance(context) ?: return false
        return RECEIVERS.any { m.getAppWidgetIds(ComponentName(context, it)).isNotEmpty() }
    }

    private val RECEIVERS = listOf(WatchlistWidgetReceiver::class.java, AssetWidgetReceiver::class.java, PickWidgetReceiver::class.java)

    /** Rebuilds the widgets' file from what the app has saved, then redraws every widget. */
    suspend fun rebuild(context: Context) = withContext(Dispatchers.IO) {
        val repo = Repository(context)
        val today = LocalDate.now()
        val ranking = repo.savedRanking()
        val bySymbol = ranking?.assets?.associateBy { it.symbol }.orEmpty()
        val known: Map<String, Asset> by lazy {
            (runCatching { repo.loadUniverse().assets }.getOrDefault(emptyList()) + repo.customAssets()).associateBy { it.symbol }
        }

        fun itemOf(symbol: String): WidgetItem? {
            val base = bySymbol[symbol]?.let { Widgets.item(it, today) }
                ?: repo.savedHistory(symbol)?.let { h -> Widgets.item(known[symbol] ?: Asset(symbol, h.name ?: symbol), h, today) }
                ?: return null
            // Yahoo's date for an opened asset wins over the nightly list, as in the app.
            val saved = repo.savedInsights(symbol)?.earnings?.next?.div(86_400)?.takeIf { it >= today.toEpochDay() }
            return if (saved != null) base.copy(earnings = saved) else base
        }

        val watch = repo.watchlist().mapNotNull(::itemOf)
            .sortedWith(compareByDescending<WidgetItem> { it.score ?: -1 }.thenBy { it.name })
        val chosen = prefs(context).all.filterKeys { it.startsWith(KEY_ASSET) }.values.filterIsInstance<String>().toSet()
        val have = watch.map { it.symbol }.toSet()
        val extra = chosen.filter { it !in have }.mapNotNull(::itemOf)
        val pick = ranking?.let { Widgets.pickOfDay(Widgets.pickPool(it.assets, today), today.toEpochDay()) }?.let { Widgets.item(it, today) }

        val snap = WidgetSnapshot(
            built = System.currentTimeMillis(),
            pricesDay = ranking?.pricesDay,
            watch = watch,
            extra = extra,
            pick = pick,
            pickDay = today.toEpochDay(),
        )
        val tmp = File(context.filesDir, "widgets.part")
        tmp.writeText(Widgets.encode(snap))
        tmp.renameTo(file(context))
        Log.i(TAG, "widgets: ${watch.size} watched, ${extra.size} extra, pick ${pick?.symbol}")
        redraw(context)
    }

    /** Redraws every widget from the saved file (after a setting changed). */
    suspend fun redraw(context: Context) {
        runCatching { WatchlistWidget().updateAll(context) }
        runCatching { AssetWidget().updateAll(context) }
        runCatching { PickWidget().updateAll(context) }
    }
}
