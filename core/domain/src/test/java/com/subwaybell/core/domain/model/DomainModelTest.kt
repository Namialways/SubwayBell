package com.subwaybell.core.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainModelTest {
    @Test
    fun reminderSettingsDefaultsMatchProductDecisions() {
        val settings = ReminderSettings.default()

        assertEquals(1, settings.advanceStationCount)
        assertEquals(AlertMode.Vibrate, settings.transferAlertMode)
        assertEquals(AlertMode.Sound, settings.destinationAlertMode)
        assertTrue(settings.enableTransferLocationCorrection)
        assertTrue(settings.enableDestinationLocationCorrection)
        assertEquals(CalendarMode.Auto, settings.calendarMode)
        assertEquals(15, settings.locationTickSeconds)
    }

    @Test
    fun stationGroupConnectsPhysicalStationsAcrossLines() {
        val group = StationGroup(
            stationGroupId = "bj-xizhimen",
            displayName = "西直门",
            aliases = listOf("Xizhimen"),
            latitude = 39.9403,
            longitude = 116.3554,
            radiusMeters = 300,
        )
        val station = Station(
            stationId = "line-2-xizhimen",
            stationGroupId = group.stationGroupId,
            lineId = "line-2",
            name = "西直门",
            aliases = emptyList(),
            order = 3,
            latitude = group.latitude,
            longitude = group.longitude,
            radiusMeters = group.radiusMeters,
            isTransferStation = true,
            layout = StationLayout(x = 10, y = 20),
        )

        assertEquals(group.stationGroupId, station.stationGroupId)
        assertTrue(station.isTransferStation)
        assertEquals(3, station.order)
    }

    @Test
    fun routePresetStoresStationCombinationOnly() {
        val preset = RoutePreset(
            routeId = "home-work",
            name = "家到公司",
            startStationId = "start",
            transferStationIds = listOf("transfer"),
            endStationId = "end",
            createdAtEpochMillis = 1_764_000_000_000,
            updatedAtEpochMillis = 1_764_000_000_000,
        )

        assertEquals(listOf("transfer"), preset.transferStationIds)
        assertFalse(preset.hasReminderSettings)
    }
}
