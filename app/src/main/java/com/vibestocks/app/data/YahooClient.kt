package com.vibestocks.app.data

import android.util.Log
import com.vibestocks.core.AssetType
import com.vibestocks.core.Headline
import com.vibestocks.core.Insights
import com.vibestocks.core.InsightsParser
import com.vibestocks.core.PriceHistory
import com.vibestocks.core.YahooParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Free, keyless price data from Yahoo Finance's public chart endpoint.
 *
 * Limits: the endpoint is unofficial (no SLA, can change or rate-limit without notice),
 * prices are in the listing's own currency, and data is end-of-day.
 */
class YahooClient(
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build(),
) {
    suspend fun fetchHistory(symbol: String): PriceHistory = withContext(Dispatchers.IO) {
        val monthly = try {
            YahooParser.parseChart(get(YahooParser.chartUrl(symbol, "max", "1mo")))
        } catch (e: Exception) {
            // Some listings reject the explicit 1900 start date; Yahoo's own "max" range still works for them.
            runCatching { YahooParser.parseChart(get(YahooParser.chartUrl(symbol, "max", "1mo", explicitPeriod = false))) }
                .getOrElse { throw IOException("$symbol: ${e.message ?: e.javaClass.simpleName}", e) }
        }
        // Daily bars only sharpen the chart and the "positive days" figure; never lose an asset over them.
        val dailyChart = runCatching { YahooParser.parseChart(get(YahooParser.chartUrl(symbol, "5y", "1d"))) }
            .getOrElse { e -> Log.w(TAG, "$symbol: daily prices failed, using monthly only", e); null }
        val daily = dailyChart?.points.orEmpty()
        PriceHistory(
            symbol = symbol,
            currency = monthly.currency,
            name = monthly.name,
            monthly = monthly.points,
            daily = daily,
            dividends = YahooParser.mergeDividends(monthly.dividends, dailyChart?.dividends.orEmpty()),
        )
    }

    suspend fun search(query: String): List<YahooParser.SearchHit> = withContext(Dispatchers.IO) {
        YahooParser.parseSearch(get(YahooParser.searchUrl(query)))
    }

    // ---------- quoteSummary: earnings, analysts, holdings ----------

    /** Cookies Yahoo sets for the crumb (A1/A3, and the EU consent ones). Kept in memory only. */
    private val cookies = object : CookieJar {
        private val store = HashMap<String, Cookie>()
        @Synchronized override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) { cookies.forEach { store[it.name + "@" + it.domain] = it } }
        @Synchronized override fun loadForRequest(url: HttpUrl): List<Cookie> =
            store.values.filter { it.expiresAt > System.currentTimeMillis() && it.matches(url) }
        @Synchronized fun clear() = store.clear()
    }
    private val session: OkHttpClient by lazy { http.newBuilder().cookieJar(cookies).followRedirects(true).build() }
    private var crumb: String? = null
    private val crumbLock = Mutex()

    /** The person's answer to Yahoo's EU cookie question: true = accept for them, false = said Not now, null = not asked yet. */
    @Volatile var consentAnswer: Boolean? = null

    /** Yahoo wants cookie consent (EU) and the person hasn't said yes in the app. */
    class ConsentNeeded : IOException("Yahoo asks to accept cookies first")

    /**
     * Earnings, analyst views and fund holdings for one symbol. Yahoo wants a cookie and a matching
     * "crumb" token for this endpoint; in the EU it first shows a consent page, which is accepted the way a
     * browser would, but only once the person said yes in the app ([ConsentNeeded] until then).
     * One retry with a fresh crumb if Yahoo refuses the old one.
     */
    suspend fun fetchInsights(symbol: String): Insights = withContext(Dispatchers.IO) {
        var lastError: Exception? = null
        repeat(2) { attempt ->
            val c = crumb(fresh = attempt > 0)
            val body = try {
                send(InsightsParser.quoteSummaryUrl(symbol, c))
            } catch (e: HttpError) {
                if (e.code == 401 || e.code == 403) { lastError = e; crumb = null; return@repeat }
                throw IOException("$symbol: ${e.message}", e)
            }
            if (body.contains("Invalid Crumb", true) || body.contains("Invalid Cookie", true)) {
                Log.w(TAG, "$symbol: Yahoo refused the crumb, getting a new one"); crumb = null; lastError = IOException("Invalid crumb"); return@repeat
            }
            val parsed = InsightsParser.parse(body)
            Log.i(TAG, "$symbol: insights earnings=${parsed.earnings != null} analysts=${parsed.analysts != null} holdings=${parsed.holdings?.top?.size ?: 0}")
            return@withContext parsed
        }
        throw IOException("$symbol: ${lastError?.message ?: "Yahoo refused the request"}", lastError)
    }

    private suspend fun crumb(fresh: Boolean): String = crumbLock.withLock {
        if (!fresh) crumb?.let { return it }
        cookies.clear()
        // Any Yahoo page sets the A3 cookie; fc.yahoo.com answers 404 but sets it without a big page.
        runCatching { sendRaw("https://fc.yahoo.com/") }
        var c = runCatching { sendRaw("https://query2.finance.yahoo.com/v1/test/getcrumb").second }.getOrNull()?.trim()
        if (c.isNullOrEmpty() || c.contains("<") || c.contains("{")) {
            Log.i(TAG, "crumb: no cookie yet, trying the EU consent page")
            consent()
            c = runCatching { sendRaw("https://query2.finance.yahoo.com/v1/test/getcrumb").second }.getOrNull()?.trim()
        }
        if (c.isNullOrEmpty() || c.contains("<") || c.contains("{")) throw IOException("Yahoo gave no access token (crumb)")
        Log.i(TAG, "crumb: ok")
        crumb = c
        c
    }

    /** Accepts Yahoo's EU cookie consent like a browser: read the form, post "agree", copy the consent. */
    private fun consent() {
        val (url, page) = runCatching { sendRaw("https://finance.yahoo.com/") }.getOrNull() ?: return
        if (!url.contains("consent")) return
        if (consentAnswer != true) throw ConsentNeeded()
        fun hidden(name: String) = Regex("""name="$name"\s+value="([^"]*)"""").find(page)?.groupValues?.get(1)
        val csrf = hidden("csrfToken") ?: return
        val sessionId = hidden("sessionId") ?: Regex("""sessionId=([^&"]+)""").find(url)?.groupValues?.get(1) ?: return
        val form = FormBody.Builder()
            .add("csrfToken", csrf).add("sessionId", sessionId).add("namespace", "yahoo")
            .add("agree", "agree").add("originalDoneUrl", "https://finance.yahoo.com/")
            .build()
        runCatching {
            session.newCall(Request.Builder().url("https://consent.yahoo.com/v2/collectConsent?sessionId=$sessionId").post(form).header("User-Agent", UA).build()).execute().close()
            sendRaw("https://guce.yahoo.com/copyConsent?sessionId=$sessionId")
        }.onFailure { Log.w(TAG, "consent failed", it) }
    }

    /** GET with the cookie session; returns the final URL and the body, whatever the status. */
    private fun sendRaw(url: String): Pair<String, String> =
        session.newCall(Request.Builder().url(url).header("User-Agent", UA).build()).execute().use { it.request.url.toString() to (it.body?.string().orEmpty()) }

    private fun send(url: String): String =
        session.newCall(Request.Builder().url(url).header("User-Agent", UA).header("Accept", "application/json").build()).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful && !body.contains("quoteSummary")) throw HttpError(resp.code)
            body
        }

    // ---------- headlines ----------

    /** English headlines from Yahoo search, matched by symbol. */
    suspend fun news(symbol: String): List<Headline> = withContext(Dispatchers.IO) {
        InsightsParser.parseNews(get(InsightsParser.newsUrl(symbol)))
    }

    /** German headlines from Google News, matched by name. */
    suspend fun germanNews(name: String, type: AssetType): List<Headline> = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(InsightsParser.germanNewsUrl(name, type)).header("User-Agent", UA).build()
        http.newCall(req).execute().use { r ->
            if (!r.isSuccessful) throw IOException("HTTP ${r.code} from Google News")
            InsightsParser.parseRss(r.body?.string().orEmpty())
        }
    }

    /** English headlines from Google News by name between two dates, for the hype check's headline count. */
    suspend fun englishNews(name: String, type: AssetType, after: java.time.LocalDate, before: java.time.LocalDate): List<Headline> = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(InsightsParser.englishNewsUrl(name, type, after, before)).header("User-Agent", UA).build()
        http.newCall(req).execute().use { r ->
            if (!r.isSuccessful) throw IOException("HTTP ${r.code} from Google News")
            InsightsParser.parseRss(r.body?.string().orEmpty())
        }
    }

    private suspend fun get(url: String): String {
        var attempt = 0
        while (true) {
            val req = Request.Builder()
                .url(url)
                // Yahoo rejects requests without a browser-like user agent.
                .header("User-Agent", UA)
                .header("Accept", "application/json")
                .build()
            val failure: IOException = try {
                http.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    // 404 bodies still carry Yahoo's error description, let the parser surface it.
                    if (resp.isSuccessful || (resp.code == 404 && body.contains("\"chart\""))) return body
                    val busy = resp.code == 429 || resp.code >= 500
                    if (!busy) throw HttpError(resp.code)
                    IOException("HTTP ${resp.code} from Yahoo Finance")
                }
            } catch (e: HttpError) {
                throw e
            } catch (e: IOException) {
                // Timeouts and dropped connections are worth another try, like a busy server.
                e
            }
            if (attempt >= 3) throw failure
            attempt++
            delay(1500L * attempt)
        }
    }

    private class HttpError(val code: Int) : IOException("HTTP $code from Yahoo Finance")

    companion object {
        const val TAG = "VibeStocks"
        const val UA = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120 Mobile Safari/537.36"
    }
}
