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
    station("station-a", "line-1", 1, name = "苹果园"),
    station("station-b", "line-1", 2, name = "西直门"),
    station("station-d", "line-2", 1, name = "北京南站"),
    station("station-z", "line-3", 1, name = "测试站"),
)

fun sampleRoutePresets(): List<RoutePreset> = listOf(
    routePreset("home-work").copy(transferStationIds = listOf("station-b")),
)

private fun station(
    stationId: String,
    lineId: String,
    order: Int,
    name: String,
) = Station(
    stationId = stationId,
    stationGroupId = stationId,
    lineId = lineId,
    name = name,
    aliases = emptyList(),
    order = order,
)
