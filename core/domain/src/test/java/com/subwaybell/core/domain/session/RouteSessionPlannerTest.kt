package com.subwaybell.core.domain.session

import com.subwaybell.core.domain.model.CalendarMode
import com.subwaybell.core.domain.model.Line
import com.subwaybell.core.domain.model.ReminderSettings
import com.subwaybell.core.domain.model.RoutePreset
import com.subwaybell.core.domain.model.Station
import com.subwaybell.core.domain.model.TimetableProfile
import com.subwaybell.core.domain.model.TimetableRuleType
import com.subwaybell.core.domain.model.TimetableSegment
import com.subwaybell.core.domain.model.TransferRelation
import com.subwaybell.core.domain.model.TravelDirection
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteSessionPlannerTest {
    private val planner = RouteSessionPlanner()

    @Test
    fun buildsSessionPlanFromRoutePresetWaypoints() {
        val plan = planner.build(
            RouteSessionPlanRequest(
                routePreset = RoutePreset(
                    routeId = "commute",
                    name = "Commute",
                    startStationId = "a",
                    transferStationIds = listOf("transfer"),
                    endStationId = "end",
                    createdAtEpochMillis = 1,
                    updatedAtEpochMillis = 1,
                ),
                lines = listOf(
                    line(
                        "line-1",
                        station("a", 1),
                        station("b", 2),
                        station("transfer", 3),
                    ),
                    line(
                        "line-2",
                        station("transfer", 1),
                        station("c", 2),
                        station("end", 3),
                    ),
                ),
                transferRelations = listOf(
                    TransferRelation(
                        transferId = "transfer-link",
                        fromStationId = "transfer",
                        toStationId = "transfer",
                        fromLineId = "line-1",
                        toLineId = "line-2",
                        walkingMinutes = 2,
                        samePlatform = true,
                        notes = null,
                    ),
                ),
                timetableProfiles = listOf(
                    TimetableProfile("workday", "Workday", TimetableRuleType.Weekday, isDefault = true),
                    TimetableProfile("weekend", "Weekend", TimetableRuleType.Weekend),
                ),
                timetableSegments = listOf(
                    timetableSegment("seg-a-b", "line-1", "workday", "a", "b", 120),
                    timetableSegment("seg-b-transfer", "line-1", "workday", "b", "transfer", 90),
                    timetableSegment("seg-transfer-c", "line-2", "workday", "transfer", "c", 100),
                    timetableSegment("seg-c-end", "line-2", "workday", "c", "end", 110),
                ),
                settings = ReminderSettings.default().copy(
                    advanceStationCount = 2,
                    calendarMode = CalendarMode.Workday,
                ),
                calendarDate = LocalDate.of(2026, 5, 25),
            ),
        )

        assertEquals("commute", plan.routeId)
        assertEquals("workday", plan.calendarProfileId)
        assertEquals(2, plan.settings.advanceStationCount)
        assertEquals(2, plan.segments.size)

        val first = plan.segments[0]
        assertEquals("line-1", first.lineId)
        assertEquals(listOf("a", "b", "transfer"), first.stationIds)
        assertEquals(listOf(120, 90), first.plannedDurationsSeconds)
        assertEquals(SegmentTarget.Transfer, first.targetType)
        assertTrue(first.transferAfterSegment)

        val second = plan.segments[1]
        assertEquals("line-2", second.lineId)
        assertEquals(listOf("transfer", "c", "end"), second.stationIds)
        assertEquals(listOf(100, 110), second.plannedDurationsSeconds)
        assertEquals(SegmentTarget.Destination, second.targetType)
    }

    @Test
    fun buildsSessionPlanAcrossMultipleStationSpecificTransfers() {
        val plan = planner.build(
            RouteSessionPlanRequest(
                routePreset = RoutePreset(
                    routeId = "two-transfers",
                    name = "Two transfers",
                    startStationId = "a",
                    transferStationIds = listOf("t1-out", "t2-out"),
                    endStationId = "z",
                    createdAtEpochMillis = 1,
                    updatedAtEpochMillis = 1,
                ),
                lines = listOf(
                    line("line-1", station("a", 1), station("t1-in", 2)),
                    line("line-2", station("t1-out", 1), station("m", 2), station("t2-in", 3)),
                    line("line-3", station("t2-out", 1), station("z", 2)),
                ),
                transferRelations = listOf(
                    TransferRelation(
                        transferId = "transfer-1",
                        fromStationId = "t1-in",
                        toStationId = "t1-out",
                        fromLineId = "line-1",
                        toLineId = "line-2",
                        walkingMinutes = 2,
                        samePlatform = false,
                        notes = null,
                    ),
                    TransferRelation(
                        transferId = "transfer-2",
                        fromStationId = "t2-in",
                        toStationId = "t2-out",
                        fromLineId = "line-2",
                        toLineId = "line-3",
                        walkingMinutes = 3,
                        samePlatform = false,
                        notes = null,
                    ),
                ),
                timetableProfiles = listOf(
                    TimetableProfile("workday", "Workday", TimetableRuleType.Weekday, isDefault = true),
                ),
                timetableSegments = listOf(
                    timetableSegment("seg-a-t1", "line-1", "workday", "a", "t1-in", 100),
                    timetableSegment("seg-t1-m", "line-2", "workday", "t1-out", "m", 90),
                    timetableSegment("seg-m-t2", "line-2", "workday", "m", "t2-in", 110),
                    timetableSegment("seg-t2-z", "line-3", "workday", "t2-out", "z", 120),
                ),
                settings = ReminderSettings.default().copy(calendarMode = CalendarMode.Workday),
                calendarDate = LocalDate.of(2026, 5, 25),
            ),
        )

        assertEquals(listOf("line-1", "line-2", "line-3"), plan.segments.map { it.lineId })
        assertEquals(listOf("t1-in", "t2-in", "z"), plan.segments.map { it.toStationId })
        assertEquals(listOf(SegmentTarget.Transfer, SegmentTarget.Transfer, SegmentTarget.Destination), plan.segments.map { it.targetType })
    }

    private fun line(lineId: String, vararg stations: Station) = Line(
        lineId = lineId,
        name = lineId,
        color = "#3366FF",
        stations = stations.toList(),
    )

    private fun station(stationId: String, order: Int) = Station(
        stationId = stationId,
        stationGroupId = "$stationId-group",
        lineId = "line",
        name = stationId,
        aliases = emptyList(),
        order = order,
    )

    private fun timetableSegment(
        segmentId: String,
        lineId: String,
        profileId: String,
        fromStationId: String,
        toStationId: String,
        durationSeconds: Int,
    ) = TimetableSegment(
        segmentId = segmentId,
        lineId = lineId,
        profileId = profileId,
        fromStationId = fromStationId,
        toStationId = toStationId,
        direction = TravelDirection.Forward,
        durationSeconds = durationSeconds,
    )
}
