package com.subwaybell.feature.session

import com.subwaybell.core.alerts.AlertPlayer
import com.subwaybell.core.domain.model.AlertMode
import com.subwaybell.core.domain.model.ReminderSettings
import com.subwaybell.core.domain.model.TravelDirection
import com.subwaybell.core.domain.session.RouteSegment
import com.subwaybell.core.domain.session.SegmentTarget
import com.subwaybell.core.domain.session.SessionPhase
import com.subwaybell.core.domain.session.TransferLocationSample
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class RouteSessionControllerTest {
    private val controller = RouteSessionController(NoOpAlertPlayer)

    @After
    fun tearDown() {
        controller.stop()
    }

    @Test
    fun transferAlertEffectOpensTransferWindowForLocationCorrection() {
        startRunningSession()

        controller.onStationProgress("b")

        assertEquals(SessionPhase.TransferWindow, controller.state.value.phase)
    }

    @Test
    fun confirmedTransferStartsNextSegment() {
        startRunningSession()
        controller.onStationProgress("b")

        controller.onTransferLocationSample(transferSample(10, leftOriginalStation = true))
        controller.onTransferLocationSample(
            transferSample(
                sampledAtEpochMillis = 25,
                leftOriginalStation = true,
                nearNextLineStation = true,
                nearNextLineNextStation = true,
                withinNextDepartureWindow = true,
                movingTowardNextDirection = true,
            ),
        )

        assertEquals(SessionPhase.Running, controller.state.value.phase)
        assertEquals(1, controller.state.value.currentSegmentIndex)
    }

    @Test
    fun destinationReachedCompletesSessionAfterDestinationAlert() {
        controller.start("commute", startedAtEpochMillis = 0)
        controller.loadRouteData(
            settings = ReminderSettings.default(),
            segments = listOf(destinationSegment()),
            calendarProfileId = "workday",
        )

        controller.onStationProgress("near")
        controller.onDestinationReached()

        assertEquals(SessionPhase.Completed, controller.state.value.phase)
    }

    @Test
    fun stationProgressWithObservedTimeUpdatesDelayOffset() {
        controller.start("commute", startedAtEpochMillis = 0)
        controller.loadRouteData(
            settings = ReminderSettings.default(),
            segments = listOf(transferSegment()),
            calendarProfileId = "workday",
        )

        controller.onStationProgress("b", observedAtEpochMillis = 165_000)

        assertEquals("b", controller.state.value.currentStationId)
        assertEquals(45, controller.state.value.delayOffsetSeconds)
    }

    private fun startRunningSession() {
        controller.start("commute", startedAtEpochMillis = 0)
        controller.loadRouteData(
            settings = ReminderSettings.default(),
            segments = listOf(transferSegment(), destinationSegment()),
            calendarProfileId = "workday",
        )
    }

    private fun transferSegment() = RouteSegment(
        segmentIndex = 0,
        lineId = "line-1",
        direction = TravelDirection.Forward,
        fromStationId = "a",
        toStationId = "transfer",
        stationIds = listOf("a", "b", "transfer"),
        plannedDurationsSeconds = listOf(120, 120),
        targetStationId = "transfer",
        targetType = SegmentTarget.Transfer,
        transferAfterSegment = true,
    )

    private fun destinationSegment() = RouteSegment(
        segmentIndex = 1,
        lineId = "line-2",
        direction = TravelDirection.Forward,
        fromStationId = "transfer-next",
        toStationId = "end",
        stationIds = listOf("transfer-next", "near", "end"),
        plannedDurationsSeconds = listOf(120, 120),
        targetStationId = "end",
        targetType = SegmentTarget.Destination,
    )

    private fun transferSample(
        sampledAtEpochMillis: Long,
        leftOriginalStation: Boolean = false,
        nearNextLineStation: Boolean = false,
        nearNextLineNextStation: Boolean = false,
        withinNextDepartureWindow: Boolean = false,
        movingTowardNextDirection: Boolean = false,
    ) = TransferLocationSample(
        sampledAtEpochMillis = sampledAtEpochMillis,
        leftOriginalStation = leftOriginalStation,
        nearNextLineStation = nearNextLineStation,
        nearNextLineNextStation = nearNextLineNextStation,
        withinNextDepartureWindow = withinNextDepartureWindow,
        movingTowardNextDirection = movingTowardNextDirection,
    )

    private object NoOpAlertPlayer : AlertPlayer {
        override fun playTransferAlert(mode: AlertMode) = Unit

        override fun playDestinationAlert(mode: AlertMode) = Unit

        override fun stop() = Unit
    }
}
