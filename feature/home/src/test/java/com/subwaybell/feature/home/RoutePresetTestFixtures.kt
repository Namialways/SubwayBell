package com.subwaybell.feature.home

import com.subwaybell.core.domain.model.RoutePreset
import com.subwaybell.core.domain.model.Station

fun routePreset(routeId: String) = RoutePreset(
    routeId = routeId,
    name = routeId,
    startStationId = "station-a",
    transferStationIds = emptyList(),
    endStationId = "station-d",
    createdAtEpochMillis = 1,
    updatedAtEpochMillis = 1,
)

fun sampleStations(): List<Station> = listOf(
    station("station-a", "line-1", 1),
    station("station-b", "line-1", 2),
    station("station-d", "line-2", 1),
    station("station-z", "line-3", 1),
)

fun sampleRoutePresets(): List<RoutePreset> = listOf(
    routePreset("home-work").copy(transferStationIds = listOf("station-b")),
)

private fun station(stationId: String, lineId: String, order: Int) = Station(
    stationId = stationId,
    stationGroupId = stationId,
    lineId = lineId,
    name = stationId,
    aliases = emptyList(),
    order = order,
)
