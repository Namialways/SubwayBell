package com.subwaybell.core.data.repository

import com.subwaybell.core.domain.model.RoutePreset

data class RoutePresetDraft(
    val routeId: String? = null,
    val name: String = "",
    val startStationId: String? = null,
    val transferStationIds: List<String> = emptyList(),
    val endStationId: String? = null,
)

sealed interface SaveRoutePresetResult {
    data class Success(val routePreset: RoutePreset) : SaveRoutePresetResult
    data class Failure(val errors: List<String>) : SaveRoutePresetResult
}
