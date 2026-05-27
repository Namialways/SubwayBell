package com.subwaybell.feature.editor

import com.subwaybell.core.domain.model.Line
import com.subwaybell.core.domain.model.Station
import com.subwaybell.core.domain.model.StationLayout

fun timetableLine(
    lineId: String,
    name: String = lineId,
    stations: List<Station> = listOf(
        timetableStation("station-a", lineId = lineId, order = 1),
        timetableStation("station-b", lineId = lineId, order = 2),
        timetableStation("station-c", lineId = lineId, order = 3),
    ),
) = Line(
    lineId = lineId,
    name = name,
    color = "#3366FF",
    isLoop = false,
    stations = stations,
)

fun timetableStation(
    stationId: String,
    lineId: String,
    order: Int,
    name: String = stationId,
) = Station(
    stationId = stationId,
    stationGroupId = stationId,
    lineId = lineId,
    name = name,
    aliases = emptyList(),
    order = order,
    latitude = null,
    longitude = null,
    radiusMeters = 250,
    isTransferStation = false,
    layout = StationLayout(),
)
