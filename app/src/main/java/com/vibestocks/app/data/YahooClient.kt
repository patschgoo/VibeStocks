package com.vibestocks.app.data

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
        val monthly = YahooParser.parseChart(get(YahooParser.chartUrl(symbol, "max", "1mo")))
        val daily = YahooParser.parseChart(get(YahooParser.chartUrl(symbol, "5y", "1d")))
        PriceHistory(
            symbol = symbol,
            currency = monthly.currency,
            name = monthly.name,
            monthly = monthly.points,
            daily = daily.points,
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
            http.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                when {
                    resp.isSuccessful -> return body
                    // 404 bodies still carry Yahoo's error description, let the parser surface it.
                    resp.code == 404 && body.contains("\"chart\"") -> return body
                    resp.code == 429 && attempt < 3 -> { attempt++; delay(1500L * attempt) }
                    else -> throw IOException("HTTP ${resp.code} from Yahoo Finance")
                }
            }
        }
    }
}
