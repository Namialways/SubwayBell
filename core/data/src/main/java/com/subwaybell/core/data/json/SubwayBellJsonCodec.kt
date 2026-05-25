package com.subwaybell.core.data.json

import kotlinx.serialization.json.Json
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString

class SubwayBellJsonCodec(
    private val json: Json = Json {
        prettyPrint = true
        ignoreUnknownKeys = false
        encodeDefaults = true
    },
) {
    fun encode(archive: SubwayBellArchive): String = json.encodeToString(archive)

    fun decode(rawJson: String): SubwayBellArchive = json.decodeFromString(rawJson)
}
