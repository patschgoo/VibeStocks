package com.vibestocks.app.data

import android.util.Log
import com.vibestocks.core.PriceHistory
import com.vibestocks.core.YahooParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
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

    private suspend fun get(url: String): String {
        var attempt = 0
        while (true) {
            val req = Request.Builder()
                .url(url)
                // Yahoo rejects requests without a browser-like user agent.
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120 Mobile Safari/537.36")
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

    private class HttpError(code: Int) : IOException("HTTP $code from Yahoo Finance")

    companion object {
        const val TAG = "VibeStocks"
    }
}
