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

    data class Chart(val symbol: String, val currency: String?, val name: String?, val points: List<PricePoint>)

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
        val close = (indicators?.get("quote") as? JsonArray)?.firstOrNull()?.jsonObject
            ?.get("close")?.jsonArray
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
            points += PricePoint(day, v, num(close, i))
        }
        // Yahoo sometimes repeats the latest bar; keep one point per day.
        val dedup = points.associateBy { it.epochDay }.values.sortedBy { it.epochDay }
        return Chart(symbol, currency, name, dedup)
    }

    data class SearchHit(val symbol: String, val name: String, val type: AssetType, val exchange: String?)

    /** Parses https://query2.finance.yahoo.com/v1/finance/search results; keeps stocks and ETFs only. */
    fun parseSearch(body: String): List<SearchHit> {
        val quotes = Json.parseToJsonElement(body).jsonObject["quotes"] as? JsonArray ?: return emptyList()
        return quotes.mapNotNull { q ->
            val o = q as? JsonObject ?: return@mapNotNull null
            fun str(k: String) = o[k]?.let { if (it is JsonNull) null else it.jsonPrimitive.contentOrNull }
            val symbol = str("symbol") ?: return@mapNotNull null
            val type = when (str("quoteType")) {
                "EQUITY" -> AssetType.STOCK
                "ETF" -> AssetType.ETF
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
