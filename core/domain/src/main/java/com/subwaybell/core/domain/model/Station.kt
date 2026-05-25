package com.subwaybell.core.domain.model

data class Station(
    val stationId: String,
    val stationGroupId: String,
    val lineId: String,
    val name: String,
    val aliases: List<String>,
    val order: Int,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val radiusMeters: Int = 250,
    val isTransferStation: Boolean = false,
    val layout: StationLayout = StationLayout(),
)

data class StationLayout(
    val x: Int = 0,
    val y: Int = 0,
)
