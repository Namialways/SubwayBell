package com.subwaybell.feature.session

import com.subwaybell.core.domain.model.AlertMode
import com.subwaybell.core.domain.model.CalendarMode
import com.subwaybell.core.domain.model.ReminderSettings
import com.subwaybell.core.domain.model.TravelDirection
import com.subwaybell.core.domain.session.RouteSegment
import com.subwaybell.core.domain.session.RouteSessionState
import com.subwaybell.core.domain.session.SegmentTarget
import com.subwaybell.core.domain.session.SessionPhase
import org.junit.Assert.assertEquals
import org.junit.Test

class SessionProgressFormatterTest {
    @Test
    fun formatsRunningSegmentWithNextAlertAndDelay() {
        val state = runningState().copy(
            currentStationId = "a",
            delayOffsetSeconds = 45,
        )

        val summary = SessionProgressFormatter().format(state)

        assertEquals("Running - line-1", summary.title)
        assertEquals("Current: a; next alert: b; target: transfer-in; delay +45s", summary.text)
        assertEquals("b", summary.nextAlertStationId)
        assertEquals("delay +45s", summary.delayLabel)
        assertEquals(
            listOf(
                "Segment 1/2: line-1 Forward",
                "Current station: a",
                "Next alert station: b",
                "Target transfer: transfer-in",
                "Timing: delay +45s",
            ),
            summary.detailLines,
        )
    }

    @Test
    fun clampsNextAlertToFirstStationWhenAdvanceCountExceedsSegmentLength() {
        val state = runningState().copy(
            settings = settings(advanceStationCount = 10),
        )

        val summary = SessionProgressFormatter().format(state)

        assertEquals("a", summary.nextAlertStationId)
        assertEquals("Next alert: a; target: transfer-in; on time", summary.text)
    }

    @Test
    fun formatsPreparingStateWithoutRouteData() {
        val state = RouteSessionState.preparing(
            routeId = "morning-route",
            startedAtEpochMillis = 1_000,
        )

        val summary = SessionProgressFormatter().format(state)

        assertEquals("Preparing route data", summary.title)
        assertEquals("Route: morning-route; on time", summary.text)
        assertEquals(null, summary.nextAlertStationId)
        assertEquals(listOf("Route: morning-route", "Timing: on time"), summary.detailLines)
    }

    @Test
    fun includesErrorMessageWhenSessionHasError() {
        val state = RouteSessionState.idle().copy(
            phase = SessionPhase.Error,
            errorMessage = "Unable to load route data",
        )

        val summary = SessionProgressFormatter().format(state)

        assertEquals("Error", summary.title)
        assertEquals("Unable to load route data; on time", summary.text)
        assertEquals(listOf("Unable to load route data", "Timing: on time"), summary.detailLines)
    }

    private fun runningState() = RouteSessionState.running(
        routeId = "commute",
        startedAtEpochMillis = 0,
        calendarProfileId = "workday",
        settings = settings(),
        segments = listOf(
            RouteSegment(
                segmentIndex = 0,
                lineId = "line-1",
                direction = TravelDirection.Forward,
                fromStationId = "a",
                toStationId = "transfer-in",
                stationIds = listOf("a", "b", "transfer-in"),
                plannedDurationsSeconds = listOf(120, 120),
                targetStationId = "transfer-in",
                targetType = SegmentTarget.Transfer,
                transferAfterSegment = true,
            ),
            RouteSegment(
                segmentIndex = 1,
                lineId = "line-2",
                direction = TravelDirection.Forward,
                fromStationId = "transfer-out",
                toStationId = "end",
                stationIds = listOf("transfer-out", "next", "end"),
                plannedDurationsSeconds = listOf(90, 120),
                targetStationId = "end",
                targetType = SegmentTarget.Destination,
            ),
        ),
    )

    private fun settings(advanceStationCount: Int = 1) = ReminderSettings(
        advanceStationCount = advanceStationCount,
        transferAlertMode = AlertMode.Vibrate,
        destinationAlertMode = AlertMode.Sound,
        enableTransferLocationCorrection = true,
        enableDestinationLocationCorrection = true,
        calendarMode = CalendarMode.Workday,
        locationTickSeconds = 15,
    )
}
