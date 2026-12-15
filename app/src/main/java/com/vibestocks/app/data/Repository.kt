package com.vibestocks.app.data

import android.content.Context
import com.vibestocks.core.Asset
import com.vibestocks.core.PriceHistory
import com.vibestocks.core.Universe
import com.vibestocks.core.UniverseParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Loads the curated asset universe, user-added assets, and cached price histories. */
class Repository(private val context: Context, private val client: YahooClient = YahooClient()) {

    private val prefs = context.getSharedPreferences("vibestocks", Context.MODE_PRIVATE)
    private val cacheDir = File(context.filesDir, "history").apply { mkdirs() }

    fun loadUniverse(): Universe {
        val text = context.assets.open("assets.json").bufferedReader().use { it.readText() }
        val base = UniverseParser.parse(text)
        val known = base.assets.map { it.symbol.uppercase() }.toSet()
        val custom = customAssets().filter { it.symbol.uppercase() !in known }
        return base.copy(assets = base.assets + custom)
    }

    fun customAssets(): List<Asset> =
        prefs.getString(KEY_CUSTOM, null)?.let { runCatching { UniverseParser.decodeAssets(it) }.getOrNull() }
            ?: emptyList()

    fun addCustom(asset: Asset) {
        val list = customAssets().filter { !it.symbol.equals(asset.symbol, true) } + asset.copy(custom = true)
        prefs.edit().putString(KEY_CUSTOM, UniverseParser.encodeAssets(list)).apply()
    }

    fun removeCustom(symbol: String) {
        val list = customAssets().filter { !it.symbol.equals(symbol, true) }
        prefs.edit().putString(KEY_CUSTOM, UniverseParser.encodeAssets(list)).apply()
        fileFor(symbol).delete()
    }

    /** A price history and where it came from. */
    class Loaded(val history: PriceHistory, val savedAt: Long, val stale: Boolean)

    /**
     * Returns a cached history if younger than [maxAgeMs], otherwise downloads a fresh one.
     * If the download fails, falls back to the saved copy and marks it [Loaded.stale].
     */
    suspend fun history(symbol: String, maxAgeMs: Long = DAY_MS): Loaded = withContext(Dispatchers.IO) {
        val f = fileFor(symbol)
        if (f.exists() && System.currentTimeMillis() - f.lastModified() < maxAgeMs) {
            runCatching {
                val saved = UniverseParser.decodeHistory(f.readText())
                // Saved before dividends were fetched: download once more to get them.
                if (saved.dividends != null) return@withContext Loaded(saved, f.lastModified(), stale = false)
            }
        }
        try {
            val h = client.fetchHistory(symbol)
            f.writeText(UniverseParser.encodeHistory(h))
            Loaded(h, f.lastModified(), stale = false)
        } catch (e: Exception) {
            // Offline or rate-limited: fall back to stale data if there is any.
            val saved = if (f.exists()) runCatching { UniverseParser.decodeHistory(f.readText()) }.getOrNull() else null
            saved?.let { Loaded(it, f.lastModified(), stale = true) } ?: throw e
        }
    }

    suspend fun search(query: String) = client.search(query)

    fun watchlist(): Set<String> = prefs.getStringSet(KEY_WATCH, emptySet())!!.toSet()

    fun setWatched(symbol: String, watched: Boolean) {
        val s = watchlist().toMutableSet()
        if (watched) s += symbol else s -= symbol
        prefs.edit().putStringSet(KEY_WATCH, s).apply()
    }

    fun lastUpdated(symbol: String): Long? = fileFor(symbol).takeIf { it.exists() }?.lastModified()

    private fun fileFor(symbol: String) = File(cacheDir, symbol.replace(Regex("[^A-Za-z0-9._-]"), "_") + ".json")

    companion object {
        private const val KEY_CUSTOM = "custom_assets"
        private const val KEY_WATCH = "watchlist"
        const val DAY_MS = 24L * 60 * 60 * 1000
    }
}
