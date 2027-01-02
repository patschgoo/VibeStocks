package com.vibestocks.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/** Parses the Yahoo Finance v8 "chart" endpoint response. */
object YahooParser {

    data class Chart(
        val symbol: String,
        val currency: String?,
        val name: String?,
        val points: List<PricePoint>,
        val dividends: List<Dividend> = emptyList(),
        /** The day of the last trade Yahoo knows, in the exchange's time zone. */
        val lastTradeDay: Long? = null,
    )

    class YahooException(message: String) : Exception(message)

    fun parseChart(body: String): Chart {
        val root = Json.parseToJsonElement(body).jsonObject
        val chart = root["chart"]?.jsonObject ?: throw YahooException("No chart in response")
        val error = chart["error"]
        if (error != null && error !is JsonNull) {
            val desc = (error as? JsonObject)?.get("description")?.jsonPrimitive?.contentOrNull
            throw YahooException(desc ?: "Yahoo returned an error")
        }
        val result = (chart["result"] as? JsonArray)?.firstOrNull()?.jsonObject
            ?: throw YahooException("Empty result")
        val meta = result["meta"]?.jsonObject
        val symbol = meta?.get("symbol")?.jsonPrimitive?.contentOrNull ?: ""
        val rawCurrency = meta?.get("currency")?.jsonPrimitive?.contentOrNull
        // London (GBp/GBX) and Johannesburg (ZAc) quote in the minor unit; show pounds and rand instead.
        val (currency, scale) = when (rawCurrency) {
            "GBp", "GBX" -> "GBP" to 0.01
            "ZAc" -> "ZAR" to 0.01
            "ILA" -> "ILS" to 0.01
            else -> rawCurrency to 1.0
        }
        // Yahoo stamps bars at the exchange's local time (monthly bars at local midnight), so a bar
        // only lands on the right calendar day when read in the exchange's own time zone.
        val zone = meta?.get("exchangeTimezoneName")?.jsonPrimitive?.contentOrNull
            ?.let { runCatching { ZoneId.of(it) }.getOrNull() }
            ?: meta?.get("gmtoffset")?.jsonPrimitive?.longOrNull
                ?.let { runCatching { ZoneOffset.ofTotalSeconds(it.toInt()) }.getOrNull() }
            ?: ZoneOffset.UTC
        val name = meta?.get("longName")?.jsonPrimitive?.contentOrNull
            ?: meta?.get("shortName")?.jsonPrimitive?.contentOrNull

        val timestamps = (result["timestamp"] as? JsonArray)?.map { it.jsonPrimitive.longOrNull } ?: emptyList()
        val indicators = result["indicators"]?.jsonObject
        val adj = (indicators?.get("adjclose") as? JsonArray)?.firstOrNull()?.jsonObject
            ?.get("adjclose")?.jsonArray
        val quote = (indicators?.get("quote") as? JsonArray)?.firstOrNull()?.jsonObject
        val close = quote?.get("close") as? JsonArray
        val volume = quote?.get("volume") as? JsonArray
        // Prefer dividend/split adjusted closes; fall back to plain closes.
        val values = adj ?: close ?: JsonArray(emptyList())

        fun num(arr: JsonArray?, i: Int) =
            arr?.getOrNull(i)?.let { if (it is JsonNull) null else it.jsonPrimitive.doubleOrNull }?.takeIf { it.isFinite() && it > 0 }
                ?.times(scale)

        val points = ArrayList<PricePoint>(timestamps.size)
        for (i in timestamps.indices) {
            val ts = timestamps[i] ?: continue
            val v = num(values, i) ?: continue
            val day = Instant.ofEpochSecond(ts).atZone(zone).toLocalDate().toEpochDay()
            val vol = volume?.getOrNull(i)?.let { if (it is JsonNull) null else it.jsonPrimitive.doubleOrNull }?.takeIf { it.isFinite() && it > 0 }
            points += PricePoint(day, v, num(close, i), vol)
        }
        // Yahoo sometimes repeats the latest bar; keep one point per day.
        val dedup = points.associateBy { it.epochDay }.values.sortedBy { it.epochDay }

        // events.dividends: {"<timestamp>": {"amount": 0.51, "date": <timestamp>}, ...}
        val divs = ((result["events"] as? JsonObject)?.get("dividends") as? JsonObject)?.values?.mapNotNull { e ->
            val o = e as? JsonObject ?: return@mapNotNull null
            val ts = o["date"]?.let { if (it is JsonNull) null else it.jsonPrimitive.longOrNull } ?: return@mapNotNull null
            val amount = o["amount"]?.let { if (it is JsonNull) null else it.jsonPrimitive.doubleOrNull }
                ?.takeIf { it.isFinite() && it > 0 } ?: return@mapNotNull null
            Dividend(Instant.ofEpochSecond(ts).atZone(zone).toLocalDate().toEpochDay(), amount * scale)
        }.orEmpty()
        val lastTrade = meta?.get("regularMarketTime")?.let { if (it is JsonNull) null else it.jsonPrimitive.longOrNull }
            ?.let { Instant.ofEpochSecond(it).atZone(zone).toLocalDate().toEpochDay() }
        return Chart(symbol, currency, name, dedup, mergeDividends(minorUnitFix(divs, dedup, scale)), lastTrade)
    }

    /**
     * Yahoo quotes London prices in pence but has been seen to give some dividends in pounds. After scaling both
     * to pounds, such a dividend looks 100x too small (a yield far under 0.2 %); then undo the scaling for it.
     */
    private fun minorUnitFix(divs: List<Dividend>, points: List<PricePoint>, scale: Double): List<Dividend> {
        if (scale == 1.0 || divs.isEmpty()) return divs
        val last = points.lastOrNull() ?: return divs
        val lastYear = divs.filter { it.epochDay > last.epochDay - 365 }.sumOf { it.amount }
        val y = lastYear / last.shownPrice
        return if (lastYear > 0 && y < 0.002 && y / scale < 0.25) divs.map { it.copy(amount = it.amount / scale) } else divs
    }

    /** Sorted, one payment per day (the monthly and daily downloads both carry them). */
    fun mergeDividends(vararg lists: List<Dividend>): List<Dividend> =
        lists.flatMap { it }.associateBy { it.epochDay }.values.sortedBy { it.epochDay }

    data class SearchHit(val symbol: String, val name: String, val type: AssetType, val exchange: String?)

    /** Parses https://query2.finance.yahoo.com/v1/finance/search results; keeps stocks, ETFs, coins and currencies. */
    fun parseSearch(body: String): List<SearchHit> {
        val quotes = Json.parseToJsonElement(body).jsonObject["quotes"] as? JsonArray ?: return emptyList()
        return quotes.mapNotNull { q ->
            val o = q as? JsonObject ?: return@mapNotNull null
            fun str(k: String) = o[k]?.let { if (it is JsonNull) null else it.jsonPrimitive.contentOrNull }
            val symbol = str("symbol") ?: return@mapNotNull null
            val type = when (str("quoteType")) {
                "EQUITY" -> AssetType.STOCK
                "ETF" -> AssetType.ETF
                "CRYPTOCURRENCY" -> AssetType.CRYPTO
                "CURRENCY" -> AssetType.CURRENCY
                else -> return@mapNotNull null
            }
            SearchHit(symbol, str("longname") ?: str("shortname") ?: symbol, type, str("exchDisp") ?: str("exchange"))
        }
    }

    fun searchUrl(query: String): String =
        "https://query2.finance.yahoo.com/v1/finance/search?q=" + java.net.URLEncoder.encode(query, "UTF-8") +
            "&quotesCount=15&newsCount=0&listsCount=0"

    fun chartUrl(
        symbol: String,
        range: String,
        interval: String,
        nowEpochSec: Long = System.currentTimeMillis() / 1000,
        explicitPeriod: Boolean = true,
    ): String {
        val s = java.net.URLEncoder.encode(symbol, "UTF-8")
        // range=max can silently return quarterly bars for long histories; an explicit period does not.
        val span = if (range == "max" && explicitPeriod) "period1=-2208988800&period2=$nowEpochSec" else "range=$range"
        return "https://query1.finance.yahoo.com/v8/finance/chart/$s?$span&interval=$interval&events=div%2Csplit&includeAdjustedClose=true"
    }
}
