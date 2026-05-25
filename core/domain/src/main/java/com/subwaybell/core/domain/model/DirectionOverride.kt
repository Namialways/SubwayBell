package com.subwaybell.core.domain.model

data class DirectionOverride(
    val overrideId: String,
    val lineId: String,
    val fromStationId: String,
    val toStationId: String,
    val selectedDirection: TravelDirection,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
)
