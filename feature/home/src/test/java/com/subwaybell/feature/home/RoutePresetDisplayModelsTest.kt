package com.subwaybell.feature.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class RoutePresetDisplayModelsTest {
    @Test
    fun routePathLabelUsesStationNames() {
        val route = routePreset("commute").copy(
            startStationId = "station-a",
            transferStationIds = listOf("station-b"),
            endStationId = "station-d",
        )
        val stationNames = mapOf(
            "station-a" to "苹果园",
            "station-b" to "西直门",
            "station-d" to "北京南站",
        )

        assertEquals("苹果园 -> 西直门 -> 北京南站", route.stationPathLabel(stationNames))
    }

    @Test
    fun routePathLabelDoesNotLeakUnknownStationId() {
        val route = routePreset("commute").copy(
            startStationId = "station-secret",
            transferStationIds = emptyList(),
            endStationId = "station-d",
        )

        val label = route.stationPathLabel(mapOf("station-d" to "北京南站"))

        assertEquals("未知站点 -> 北京南站", label)
        assertFalse(label.contains("station-secret"))
    }
}
