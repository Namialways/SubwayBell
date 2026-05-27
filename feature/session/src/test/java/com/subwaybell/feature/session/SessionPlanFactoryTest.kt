package com.subwaybell.feature.session

import com.subwaybell.core.data.json.ArchiveLine
import com.subwaybell.core.data.json.ArchiveRoutePreset
import com.subwaybell.core.data.json.ArchiveSettings
import com.subwaybell.core.data.json.ArchiveStation
import com.subwaybell.core.data.json.ArchiveStationGroup
import com.subwaybell.core.data.json.ArchiveTimetableProfile
import com.subwaybell.core.data.json.ArchiveTimetableSegment
import com.subwaybell.core.data.json.ArchiveTransferRelation
import com.subwaybell.core.data.json.SubwayBellArchive
import com.subwaybell.core.domain.model.AlertMode
import com.subwaybell.core.domain.session.SegmentTarget
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class SessionPlanFactoryTest {
    @Test
    fun buildsPlanFromEditableArchiveRoutePreset() {
        val plan = SessionPlanFactory().build(
            archive = archive(),
            routeId = "morning-commute",
            calendarDate = LocalDate.of(2026, 5, 25),
        )

        assertEquals("morning-commute", plan.routeId)
        assertEquals("workday", plan.calendarProfileId)
        assertEquals(2, plan.settings.advanceStationCount)
        assertEquals(AlertMode.Vibrate, plan.settings.transferAlertMode)
        assertEquals(AlertMode.Sound, plan.settings.destinationAlertMode)
        assertEquals(listOf("line-1", "line-2"), plan.segments.map { it.lineId })
        assertEquals(listOf(SegmentTarget.Transfer, SegmentTarget.Destination), plan.segments.map { it.targetType })
    }

    @Test
    fun buildsRouteDataWithStationLocationsForCorrectionWindows() {
        val data = SessionPlanFactory().buildRouteData(
            archive = archive(),
            routeId = "morning-commute",
            calendarDate = LocalDate.of(2026, 5, 25),
        )

        assertEquals("morning-commute", data.plan.routeId)
        assertEquals(setOf("a", "b", "transfer", "transfer-next", "c", "end"), data.stationLocations.keys)
        assertEquals(250, data.stationLocations.getValue("transfer-next").radiusMeters)
    }

    private fun archive() = SubwayBellArchive(
        schemaVersion = 2,
        exportedAt = "2026-05-25T00:00:00+08:00",
        settings = ArchiveSettings(
            advanceStationCount = 2,
            transferAlertMode = "vibrate",
            destinationAlertMode = "sound",
            calendarMode = "weekday",
            locationTickSeconds = 15,
        ),
        stationGroups = listOf(
            stationGroup("group-a"),
            stationGroup("group-b"),
            stationGroup("group-transfer"),
            stationGroup("group-c"),
            stationGroup("group-end"),
        ),
        lines = listOf(
            line("line-1", station("a", "group-a", 1), station("b", "group-b", 2), station("transfer", "group-transfer", 3)),
            line("line-2", station("transfer-next", "group-transfer", 1), station("c", "group-c", 2), station("end", "group-end", 3)),
        ),
        transferRelations = listOf(
            ArchiveTransferRelation(
                transferId = "transfer-link",
                fromStationId = "transfer",
                toStationId = "transfer-next",
                fromLineId = "line-1",
                toLineId = "line-2",
                walkingMinutes = 2,
            ),
        ),
        timetableProfiles = listOf(
            ArchiveTimetableProfile("workday", "Workday", "weekday", isDefault = true),
            ArchiveTimetableProfile("weekend", "Weekend", "weekend"),
        ),
        timetableSegments = listOf(
            segment("line-1-a-b", "line-1", "a", "b", 120),
            segment("line-1-b-transfer", "line-1", "b", "transfer", 100),
            segment("line-2-transfer-c", "line-2", "transfer-next", "c", 90),
            segment("line-2-c-end", "line-2", "c", "end", 110),
        ),
        routePresets = listOf(
            ArchiveRoutePreset(
                routeId = "morning-commute",
                name = "Morning commute",
                startStationId = "a",
                transferStationIds = listOf("transfer-next"),
                endStationId = "end",
                createdAt = 1,
                updatedAt = 1,
            ),
        ),
    )

    private fun stationGroup(id: String) = ArchiveStationGroup(
        stationGroupId = id,
        displayName = id,
        aliases = emptyList(),
    )

    private fun line(lineId: String, vararg stations: ArchiveStation) = ArchiveLine(
        lineId = lineId,
        name = lineId,
        color = "#3366FF",
        stations = stations.toList(),
    )

    private fun station(stationId: String, groupId: String, order: Int) = ArchiveStation(
        stationId = stationId,
        stationGroupId = groupId,
        name = stationId,
        aliases = emptyList(),
        order = order,
        latitude = 39.0 + order * 0.001,
        longitude = 116.0 + order * 0.001,
    )

    private fun segment(segmentId: String, lineId: String, from: String, to: String, seconds: Int) =
        ArchiveTimetableSegment(
            segmentId = segmentId,
            lineId = lineId,
            profileId = "workday",
            fromStationId = from,
            toStationId = to,
            direction = "forward",
            durationSeconds = seconds,
        )
}
