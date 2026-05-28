package com.subwaybell.core.data.repository

import com.subwaybell.core.data.json.validArchive
import com.subwaybell.core.domain.model.AlertMode
import com.subwaybell.core.domain.model.CalendarMode
import com.subwaybell.core.domain.model.ReminderSettings
import org.junit.Assert.assertEquals
import org.junit.Test

class SubwayArchiveMapperTest {
    @Test
    fun archiveToEntitiesKeepsLineStationAndTransferShape() {
        val entities = SubwayArchiveMapper.archiveToEntities(validArchive())

        assertEquals(1, entities.lines.size)
        assertEquals(3, entities.stations.size)
        assertEquals("line-1", entities.stations.first().lineId)
        assertEquals(2, entities.stations[1].stationOrder)
        assertEquals(listOf("line-1-b"), entities.routePresetTransfers.map { it.stationId })
        assertEquals(0, entities.routePresetTransfers.single().transferOrder)
    }

    @Test
    fun archiveToEntitiesIncludesDirectionOverridesBundleField() {
        val entities = SubwayArchiveMapper.archiveToEntities(validArchive())

        assertEquals(1, entities.directionOverrides.size)
        assertEquals("override-1", entities.directionOverrides.first().overrideId)
    }

    @Test
    fun archiveToEntitiesIncludesV3Metadata() {
        val entities = SubwayArchiveMapper.archiveToEntities(validArchive())

        assertEquals(validArchive().dataSources, entities.dataSources.map { it.toArchive() })
        assertEquals(validArchive().serviceWindows, entities.serviceWindows.map { it.toArchive() })
    }

    @Test
    fun archiveToEntitiesIncludesSegmentCalibrationMetadata() {
        val archive = validArchive().copy(
            timetableSegments = validArchive().timetableSegments.mapIndexed { index, segment ->
                if (index == 0) segment.copy(sourceType = "userCalibration", isUserCalibrated = true) else segment
            },
        )

        val entities = SubwayArchiveMapper.archiveToEntities(archive)
        val restored = SubwayArchiveMapper.entitiesToArchive(
            exportedAt = archive.exportedAt,
            settings = SubwayArchiveMapper.run { archive.settings.toDomain() },
            stationGroups = entities.stationGroups,
            lines = entities.lines,
            stations = entities.stations,
            transferRelations = entities.transferRelations,
            timetableProfiles = entities.timetableProfiles,
            timetableSegments = entities.timetableSegments,
            directionOverrides = entities.directionOverrides,
            dataSources = entities.dataSources,
            serviceWindows = entities.serviceWindows,
            routePresets = entities.routePresets,
            routePresetTransfers = entities.routePresetTransfers,
        )

        assertEquals("userCalibration", entities.timetableSegments.first().sourceType)
        assertEquals(true, entities.timetableSegments.first().isUserCalibrated)
        assertEquals(archive.timetableSegments, restored.timetableSegments)
    }

    @Test
    fun entitiesToArchiveRestoresUiEditableShape() {
        val archive = validArchive()
        val entities = SubwayArchiveMapper.archiveToEntities(archive)
        val settings = ReminderSettings(
            advanceStationCount = 2,
            transferAlertMode = AlertMode.Sound,
            destinationAlertMode = AlertMode.Vibrate,
            enableTransferLocationCorrection = true,
            enableDestinationLocationCorrection = true,
            calendarMode = CalendarMode.Weekend,
            locationTickSeconds = 15,
        )

        val restored = SubwayArchiveMapper.entitiesToArchive(
            exportedAt = "2026-05-25T00:00:00+08:00",
            settings = settings,
            stationGroups = entities.stationGroups,
            lines = entities.lines,
            stations = entities.stations,
            transferRelations = entities.transferRelations,
            timetableProfiles = entities.timetableProfiles,
            timetableSegments = entities.timetableSegments,
            directionOverrides = entities.directionOverrides,
            dataSources = entities.dataSources,
            serviceWindows = entities.serviceWindows,
            routePresets = entities.routePresets,
            routePresetTransfers = entities.routePresetTransfers,
        )

        assertEquals(archive.lines.first().stations.map { it.stationId }, restored.lines.first().stations.map { it.stationId })
        assertEquals(archive.routePresets.first().transferStationIds, restored.routePresets.first().transferStationIds)
        assertEquals("2026-05-25T00:00:00+08:00", restored.exportedAt)
        assertEquals(archive.directionOverrides, restored.directionOverrides)
        assertEquals(archive.dataSources, restored.dataSources)
        assertEquals(archive.serviceWindows, restored.serviceWindows)
        assertEquals("sound", restored.settings.transferAlertMode)
        assertEquals("weekend", restored.settings.calendarMode)
        assertEquals(true, restored.settings.enableTransferLocationCorrection)
        assertEquals(true, restored.settings.enableDestinationLocationCorrection)
    }

    @Test
    fun archiveSettingsRestoreReminderSettings() {
        val settings = validArchive().settings.copy(
            transferAlertMode = "sound",
            destinationAlertMode = "vibrate",
            calendarMode = "weekday",
            enableTransferLocationCorrection = false,
            enableDestinationLocationCorrection = true,
        )

        val restored = SubwayArchiveMapper.run { settings.toDomain() }

        assertEquals(AlertMode.Sound, restored.transferAlertMode)
        assertEquals(AlertMode.Vibrate, restored.destinationAlertMode)
        assertEquals(CalendarMode.Workday, restored.calendarMode)
        assertEquals(false, restored.enableTransferLocationCorrection)
    }
}

private fun com.subwaybell.core.data.db.entity.DataSourceEntity.toArchive() =
    com.subwaybell.core.data.json.ArchiveDataSource(
        sourceId = sourceId,
        operator = operator,
        url = url,
        fetchedAt = fetchedAt,
        contentHash = contentHash,
        notes = notes,
    )

private fun com.subwaybell.core.data.db.entity.ServiceWindowEntity.toArchive() =
    com.subwaybell.core.data.json.ArchiveServiceWindow(
        windowId = windowId,
        lineId = lineId,
        profileId = profileId,
        direction = direction,
        stationId = stationId,
        terminalStationId = terminalStationId,
        serviceKind = serviceKind,
        firstTrain = firstTrain,
        lastTrain = lastTrain,
        sourceId = sourceId,
    )
