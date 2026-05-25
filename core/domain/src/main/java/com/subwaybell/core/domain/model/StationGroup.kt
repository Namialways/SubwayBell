package com.subwaybell.core.domain.model

data class StationGroup(
    val stationGroupId: String,
    val displayName: String,
    val aliases: List<String>,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val radiusMeters: Int = 250,
)
