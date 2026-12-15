package com.vibestocks.app.data

import android.content.Context
import com.vibestocks.core.Asset
import com.vibestocks.core.AssetType
import com.vibestocks.core.Headline
import com.vibestocks.core.Insights
import com.vibestocks.core.PriceHistory
import com.vibestocks.core.Ranked
import com.vibestocks.core.RankedFile
import com.vibestocks.core.Universe
import com.vibestocks.core.UniverseParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream

/** Loads the curated asset universe, user-added assets, and cached price histories. */
class Repository(private val context: Context, private val client: YahooClient = YahooClient()) {

    private val prefs = context.getSharedPreferences("vibestocks", Context.MODE_PRIVATE)
    init { client.consentAnswer = yahooConsent() }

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

    /**
     * Saved added assets that can't be read (a newer format, damaged settings) are kept aside instead of
     * being overwritten with an empty list on the next add or remove.
     */
    private fun backUpUnreadableCustom() {
        val raw = prefs.getString(KEY_CUSTOM, null) ?: return
        if (runCatching { UniverseParser.decodeAssets(raw) }.isFailure) {
            prefs.edit().putString(KEY_CUSTOM + "_unreadable_" + System.currentTimeMillis(), raw).apply()
        }
    }

    fun addCustom(asset: Asset) {
        backUpUnreadableCustom()
        val list = customAssets().filter { !it.symbol.equals(asset.symbol, true) } + asset.copy(custom = true)
        prefs.edit().putString(KEY_CUSTOM, UniverseParser.encodeAssets(list)).apply()
    }

    fun removeCustom(symbol: String) {
        backUpUnreadableCustom()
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

    /** The saved price history only, never a download (for the home screen widgets). */
    fun savedHistory(symbol: String): PriceHistory? {
        val f = fileFor(symbol)
        return if (f.exists()) runCatching { UniverseParser.decodeHistory(f.readText()) }.getOrNull() else null
    }

    // ---------- earnings, analysts, holdings and headlines ----------

    private val insightsDir = File(context.filesDir, "insights").apply { mkdirs() }
    private val insightsJson = kotlinx.serialization.json.Json { ignoreUnknownKeys = true; explicitNulls = false }

    /** Earnings, analysts and holdings, saved for a day; a stale copy if Yahoo fails. */
    suspend fun insights(symbol: String, maxAgeMs: Long = DAY_MS): Insights = withContext(Dispatchers.IO) {
        val f = File(insightsDir, symbol.replace(Regex("[^A-Za-z0-9._-]"), "_") + ".json")
        fun saved() = if (f.exists()) runCatching { insightsJson.decodeFromString(Insights.serializer(), f.readText()) }.getOrNull() else null
        if (f.exists() && System.currentTimeMillis() - f.lastModified() < maxAgeMs) saved()?.let { return@withContext it }
        try {
            val i = client.fetchInsights(symbol)
            f.writeText(insightsJson.encodeToString(Insights.serializer(), i))
            i
        } catch (e: Exception) {
            saved() ?: throw e
        }
    }

    /** A saved copy only, never a download (for tags on Home and in lists). */
    fun savedInsights(symbol: String): Insights? {
        val f = File(insightsDir, symbol.replace(Regex("[^A-Za-z0-9._-]"), "_") + ".json")
        return if (f.exists()) runCatching { insightsJson.decodeFromString(Insights.serializer(), f.readText()) }.getOrNull() else null
    }

    private val newsCache = HashMap<String, Pair<Long, List<Headline>>>()

    /** Headlines, kept for an hour in memory. [german] = Google News by name instead of Yahoo by symbol. */
    suspend fun news(asset: Asset, german: Boolean): List<Headline> {
        val key = (if (german) "de:" else "en:") + asset.symbol
        newsCache[key]?.let { (at, list) -> if (System.currentTimeMillis() - at < 60 * 60 * 1000L) return list }
        val list = if (german) client.germanNews(asset.name, asset.type) else client.news(asset.symbol)
        newsCache[key] = System.currentTimeMillis() to list
        return list
    }

    private val buzzCache = HashMap<String, Pair<Long, com.vibestocks.core.Hype.Buzz>>()

    /** English headline counts (Google News) for this week and the 3 weeks before, kept for 6 hours in memory. */
    suspend fun buzz(asset: Asset): com.vibestocks.core.Hype.Buzz {
        buzzCache[asset.symbol]?.let { (at, b) -> if (System.currentTimeMillis() - at < 6 * 60 * 60 * 1000L) return b }
        val today = java.time.LocalDate.now()
        val week = client.englishNews(asset.name, asset.type, today.minusDays(7), today.plusDays(1)).size
        val before = client.englishNews(asset.name, asset.type, today.minusDays(28), today.minusDays(7)).size
        val b = com.vibestocks.core.Hype.Buzz(week, before)
        buzzCache[asset.symbol] = System.currentTimeMillis() to b
        return b
    }

    /** The answer to Yahoo's EU cookie question: true, false (Not now) or null (never asked). */
    fun yahooConsent(): Boolean? = prefs.getString(KEY_YAHOO_CONSENT, null)?.let { it == "yes" }

    fun setYahooConsent(ok: Boolean) {
        prefs.edit().putString(KEY_YAHOO_CONSENT, if (ok) "yes" else "no").apply()
        client.consentAnswer = ok
    }

    fun newsGerman() = prefs.getBoolean(KEY_NEWS_DE, false)
    fun setNewsGerman(on: Boolean) = prefs.edit().putBoolean(KEY_NEWS_DE, on).apply()

    private val rankedFile = File(context.filesDir, "ranking.json.gz")

    /** The big ranked list saved from the last download, or null before the first one. */
    suspend fun savedRanking(): RankedFile? = withContext(Dispatchers.IO) {
        if (!rankedFile.exists()) return@withContext null
        runCatching { Ranked.decode(GZIPInputStream(rankedFile.inputStream()).bufferedReader().use { it.readText() }) }.getOrNull()
    }

    /**
     * Downloads the big ranked list that GitHub rebuilds every night, unless the saved one is younger
     * than [maxAgeMs]. Returns the new list, or null when nothing changed.
     */
    suspend fun downloadRanking(maxAgeMs: Long = 6 * 60 * 60 * 1000L): RankedFile? = withContext(Dispatchers.IO) {
        if (rankedFile.exists() && System.currentTimeMillis() - rankedFile.lastModified() < maxAgeMs) return@withContext null
        val req = Request.Builder().url(RANKING_URL).header("User-Agent", "VibeStocks-Android").build()
        val tmp = File(context.filesDir, "ranking.part")
        rankingHttp.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw java.io.IOException("HTTP ${resp.code} for the ranked list")
            tmp.outputStream().use { out -> resp.body!!.byteStream().copyTo(out) }
        }
        // Check it reads before it replaces the saved one.
        val parsed = Ranked.decode(GZIPInputStream(tmp.inputStream()).bufferedReader().use { it.readText() })
        // A newer format this version can't fully understand: keep showing the saved list.
        if (!Ranked.readable(parsed)) { tmp.delete(); return@withContext null }
        // A list much smaller than the saved one means a bad night on GitHub: keep the bigger one.
        val saved = savedRanking()
        if (saved != null && parsed.assets.size < saved.assets.size * 0.8) { tmp.delete(); return@withContext null }
        tmp.renameTo(rankedFile)
        parsed
    }

    fun rankingSavedAt(): Long? = rankedFile.takeIf { it.exists() }?.lastModified()

    suspend fun search(query: String) = client.search(query)

    fun watchlist(): Set<String> = prefs.getStringSet(KEY_WATCH, emptySet())!!.toSet()

    fun setWatched(symbol: String, watched: Boolean) {
        val s = watchlist().toMutableSet()
        if (watched) s += symbol else s -= symbol
        prefs.edit().putStringSet(KEY_WATCH, s).apply()
    }

    fun fractionHintSeen() = prefs.getBoolean(KEY_FRACTION_HINT, false)
    fun setFractionHintSeen() = prefs.edit().putBoolean(KEY_FRACTION_HINT, true).apply()

    fun lastUpdated(symbol: String): Long? = fileFor(symbol).takeIf { it.exists() }?.lastModified()

    private fun fileFor(symbol: String) = File(cacheDir, symbol.replace(Regex("[^A-Za-z0-9._-]"), "_") + ".json")

    companion object {
        private const val KEY_CUSTOM = "custom_assets"
        private const val KEY_WATCH = "watchlist"
        private const val KEY_NEWS_DE = "news_german"
        private const val KEY_YAHOO_CONSENT = "yahoo_consent"
        private const val KEY_FRACTION_HINT = "fraction_hint_seen"
        const val DAY_MS = 24L * 60 * 60 * 1000
        const val RANKING_URL = "https://github.com/patschgoo/VibeStocks/releases/download/data/ranking.json.gz"
        private val rankingHttp = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }
}
