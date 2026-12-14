package com.vibestocks.core

import kotlinx.serialization.json.Json

object UniverseParser {
    private val json = Json { ignoreUnknownKeys = true }
    fun parse(text: String): Universe = json.decodeFromString(Universe.serializer(), text)
    fun encodeAssets(assets: List<Asset>): String =
        json.encodeToString(kotlinx.serialization.builtins.ListSerializer(Asset.serializer()), assets)
    fun decodeAssets(text: String): List<Asset> =
        json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(Asset.serializer()), text)
    fun encodeHistory(h: PriceHistory): String = json.encodeToString(PriceHistory.serializer(), h)
    fun decodeHistory(text: String): PriceHistory = json.decodeFromString(PriceHistory.serializer(), text)
}
