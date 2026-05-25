package com.subwaybell.core.domain.model

data class RoutePreset(
    val routeId: String,
    val name: String,
    val startStationId: String,
    val transferStationIds: List<String>,
    val endStationId: String,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
) {
    val hasReminderSettings: Boolean = false
}
