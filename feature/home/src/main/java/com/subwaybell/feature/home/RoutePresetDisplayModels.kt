package com.subwaybell.feature.home

import com.subwaybell.core.domain.model.RoutePreset

fun RoutePreset.stationPathLabel(stationNamesById: Map<String, String>): String =
    buildList {
        add(startStationId)
        addAll(transferStationIds)
        add(endStationId)
    }.joinToString(" -> ") { stationId ->
        stationNamesById[stationId]?.takeIf { it.isNotBlank() } ?: "未知站点"
    }
