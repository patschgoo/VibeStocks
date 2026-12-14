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
        val currency = meta?.get("currency")?.jsonPrimitive?.contentOrNull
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

        val points = ArrayList<PricePoint>(timestamps.size)
        for (i in timestamps.indices) {
            val ts = timestamps[i] ?: continue
            val v = values.getOrNull(i)?.let { if (it is JsonNull) null else it.jsonPrimitive.doubleOrNull } ?: continue
            if (!v.isFinite() || v <= 0) continue
            points += PricePoint(Math.floorDiv(ts, 86_400L), v)
        }
        // Yahoo sometimes repeats the latest bar; keep one point per day.
        val dedup = points.associateBy { it.epochDay }.values.sortedBy { it.epochDay }
        return Chart(symbol, currency, name, dedup)
    }

    fun chartUrl(symbol: String, range: String, interval: String, nowEpochSec: Long = System.currentTimeMillis() / 1000): String {
        val s = java.net.URLEncoder.encode(symbol, "UTF-8")
        // range=max can silently return quarterly bars for long histories; an explicit period does not.
        val span = if (range == "max") "period1=-2208988800&period2=$nowEpochSec" else "range=$range"
        return "https://query1.finance.yahoo.com/v8/finance/chart/$s?$span&interval=$interval&events=div%2Csplit&includeAdjustedClose=true"
    }
}
