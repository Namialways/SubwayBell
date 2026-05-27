package com.subwaybell.core.domain.session

import com.subwaybell.core.domain.model.AlertMode
import com.subwaybell.core.domain.model.ReminderSettings
import com.subwaybell.core.domain.model.TravelDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteSessionEngineTest {
    private val engine = RouteSessionEngine()
    private val settings = ReminderSettings.default()

    @Test
    fun startRouteMovesIdleToPreparing() {
        val transition = engine.reduce(
            state = RouteSessionState.idle(),
            event = RouteSessionEvent.StartRoute(routeId = "home-work", startedAtEpochMillis = 1),
        )

        assertEquals(SessionPhase.Preparing, transition.newState.phase)
        assertEquals("home-work", transition.newState.routeId)
    }

    @Test
    fun dataLoadedMovesPreparingToRunning() {
        val transition = engine.reduce(
            state = RouteSessionState.preparing(routeId = "home-work", startedAtEpochMillis = 1),
            event = RouteSessionEvent.DataLoaded(
                settings = settings,
                segments = listOf(transferSegment()),
                calendarProfileId = "workday",
            ),
        )

        assertEquals(SessionPhase.Running, transition.newState.phase)
        assertEquals("workday", transition.newState.calendarProfileId)
    }

    @Test
    fun reachingAdvanceStationBeforeTransferEmitsTransferAlert() {
        val state = runningState(
            segments = listOf(transferSegment(stationIds = listOf("a", "b", "transfer"))),
        )

        val transition = engine.reduce(state, RouteSessionEvent.StationProgress("b"))

        assertEquals(SessionPhase.ApproachingTransfer, transition.newState.phase)
        assertTrue(transition.effects.contains(RouteSessionEffect.PlayTransferAlert(AlertMode.Vibrate)))
    }

    @Test
    fun reachingAdvanceStationBeforeDestinationEmitsDestinationAlert() {
        val state = runningState(
            segments = listOf(destinationSegment(stationIds = listOf("transfer", "near", "end"))),
        )

        val transition = engine.reduce(state, RouteSessionEvent.StationProgress("near"))

        assertEquals(SessionPhase.ApproachingDestination, transition.newState.phase)
        assertTrue(transition.effects.contains(RouteSessionEffect.PlayDestinationAlert(AlertMode.Sound)))
    }

    @Test
    fun unavailableLocationFallsBackToTimetableDuringTransferWindow() {
        val approaching = engine.reduce(
            runningState(listOf(transferSegment())),
            RouteSessionEvent.StationProgress("b"),
        ).newState
        val state = engine.reduce(approaching, RouteSessionEvent.ArriveTransferWindow).newState

        val transition = engine.reduce(state, RouteSessionEvent.LocationUnavailable)

        assertEquals(SessionPhase.Running, transition.newState.phase)
        assertTrue(transition.effects.contains(RouteSessionEffect.UseTimetableFallback))
    }

    @Test
    fun validTransferWindowSamplesConfirmTransfer() {
        val running = runningState(
            segments = listOf(transferSegment(), destinationSegment()),
        )
        val approaching = engine.reduce(running, RouteSessionEvent.StationProgress("b")).newState
        val window = engine.reduce(approaching, RouteSessionEvent.ArriveTransferWindow).newState

        val firstSample = engine.reduce(
            window,
            RouteSessionEvent.TransferLocationSampled(
                transferSample(
                    sampledAtEpochMillis = 10,
                    leftOriginalStation = true,
                    nearNextLineStation = false,
                    nearNextLineNextStation = false,
                ),
            ),
        )
        val transition = engine.reduce(
            firstSample.newState,
            RouteSessionEvent.TransferLocationSampled(
                transferSample(
                    sampledAtEpochMillis = 25,
                    leftOriginalStation = true,
                    nearNextLineStation = true,
                    nearNextLineNextStation = true,
                    withinNextDepartureWindow = true,
                    movingTowardNextDirection = true,
                ),
            ),
        )

        assertEquals(SessionPhase.TransferConfirmed, transition.newState.phase)
        assertEquals(1, transition.newState.currentSegmentIndex)
    }

    @Test
    fun singleTransferLocationSampleDoesNotConfirmTransfer() {
        val running = runningState(
            segments = listOf(transferSegment(), destinationSegment()),
        )
        val approaching = engine.reduce(running, RouteSessionEvent.StationProgress("b")).newState
        val window = engine.reduce(approaching, RouteSessionEvent.ArriveTransferWindow).newState

        val transition = engine.reduce(
            window,
            RouteSessionEvent.TransferLocationSampled(
                transferSample(
                    sampledAtEpochMillis = 10,
                    leftOriginalStation = true,
                    nearNextLineStation = true,
                    nearNextLineNextStation = true,
                ),
            ),
        )

        assertEquals(SessionPhase.TransferWindow, transition.newState.phase)
        assertFalse(transition.newState.transferCorrectionSamples.isEmpty())
    }

    @Test
    fun transferConfirmedReturnsToRunningWhenNextSegmentStarts() {
        val state = runningState(
            segments = listOf(transferSegment(), destinationSegment()),
        ).copy(
            phase = SessionPhase.TransferConfirmed,
            currentSegmentIndex = 1,
        )

        val transition = engine.reduce(state, RouteSessionEvent.NextSegmentStarted)

        assertEquals(SessionPhase.Running, transition.newState.phase)
        assertEquals(1, transition.newState.currentSegmentIndex)
    }

    @Test
    fun alertDueMovesApproachingDestinationToAlerting() {
        val approaching = engine.reduce(
            runningState(listOf(destinationSegment())),
            RouteSessionEvent.StationProgress("near"),
        ).newState

        val transition = engine.reduce(approaching, RouteSessionEvent.AlertDue)

        assertEquals(SessionPhase.Alerting, transition.newState.phase)
    }

    @Test
    fun timeTickCanTriggerTransferAlertFromPlannedDurations() {
        val state = runningState(
            listOf(
                transferSegment(
                    stationIds = listOf("a", "b", "transfer"),
                    plannedDurationsSeconds = listOf(120, 120),
                ),
            ),
        )

        val transition = engine.reduce(state, RouteSessionEvent.TimeTick(nowEpochMillis = 121_000))

        assertEquals(SessionPhase.ApproachingTransfer, transition.newState.phase)
        assertTrue(transition.effects.contains(RouteSessionEffect.PlayTransferAlert(AlertMode.Vibrate)))
    }

    @Test
    fun stationProgressWithActualTimeUpdatesDelayOffset() {
        val state = runningState(
            listOf(
                transferSegment(
                    stationIds = listOf("a", "b", "transfer"),
                    plannedDurationsSeconds = listOf(120, 120),
                ),
            ),
        )

        val transition = engine.reduce(
            state,
            RouteSessionEvent.StationProgress(
                stationId = "b",
                observedAtEpochMillis = 165_001,
            ),
        )

        assertEquals("b", transition.newState.currentStationId)
        assertEquals(45, transition.newState.delayOffsetSeconds)
        assertEquals(165_001L, transition.newState.lastCorrectionAtEpochMillis)
    }

    @Test
    fun timeTickUsesDelayOffsetForLaterAlertTiming() {
        val delayed = runningState(
            listOf(
                transferSegment(
                    stationIds = listOf("a", "b", "transfer"),
                    plannedDurationsSeconds = listOf(120, 120),
                ),
            ),
        ).copy(delayOffsetSeconds = 45)

        val beforeDelayedWindow = engine.reduce(
            delayed,
            RouteSessionEvent.TimeTick(nowEpochMillis = 121_000),
        )
        val insideDelayedWindow = engine.reduce(
            delayed,
            RouteSessionEvent.TimeTick(nowEpochMillis = 166_000),
        )

        assertEquals(SessionPhase.Running, beforeDelayedWindow.newState.phase)
        assertEquals(SessionPhase.ApproachingTransfer, insideDelayedWindow.newState.phase)
    }

    @Test
    fun stationProgressInTransferWindowCanStillUpdateDelayOffset() {
        val state = runningState(
            listOf(
                transferSegment(
                    stationIds = listOf("a", "b", "transfer"),
                    plannedDurationsSeconds = listOf(120, 120),
                ),
                destinationSegment(),
            ),
        ).copy(phase = SessionPhase.TransferWindow)

        val transition = engine.reduce(
            state,
            RouteSessionEvent.StationProgress(
                stationId = "transfer",
                observedAtEpochMillis = 270_001,
            ),
        )

        assertEquals(SessionPhase.TransferWindow, transition.newState.phase)
        assertEquals("transfer", transition.newState.currentStationId)
        assertEquals(30, transition.newState.delayOffsetSeconds)
    }

    @Test
    fun pauseAndResumeRoundTrip() {
        val running = runningState(listOf(transferSegment()))

        val paused = engine.reduce(running, RouteSessionEvent.Pause).newState
        val resumed = engine.reduce(paused, RouteSessionEvent.Resume).newState

        assertEquals(SessionPhase.Paused, paused.phase)
        assertEquals(SessionPhase.Running, resumed.phase)
    }

    @Test
    fun destinationReachedCompletesSession() {
        val state = runningState(listOf(destinationSegment())).copy(phase = SessionPhase.Alerting)

        val transition = engine.reduce(state, RouteSessionEvent.DestinationReached)

        assertEquals(SessionPhase.Completed, transition.newState.phase)
    }

    @Test
    fun fatalDataErrorMovesActiveSessionToError() {
        val state = runningState(listOf(destinationSegment()))

        val transition = engine.reduce(state, RouteSessionEvent.FatalDataError("bad data"))

        assertEquals(SessionPhase.Error, transition.newState.phase)
        assertEquals("bad data", transition.newState.errorMessage)
    }

    @Test
    fun stopFromPausedReturnsToIdle() {
        val state = runningState(listOf(destinationSegment())).copy(phase = SessionPhase.Paused)

        val transition = engine.reduce(state, RouteSessionEvent.Stop)

        assertEquals(SessionPhase.Idle, transition.newState.phase)
    }

    private fun runningState(segments: List<RouteSegment>) = RouteSessionState.running(
        routeId = "home-work",
        startedAtEpochMillis = 1,
        calendarProfileId = "workday",
        settings = settings,
        segments = segments,
    )

    private fun transferSegment(
        stationIds: List<String> = listOf("a", "b", "transfer"),
        plannedDurationsSeconds: List<Int> = List(stationIds.size - 1) { 120 },
    ) = RouteSegment(
        segmentIndex = 0,
        lineId = "line-1",
        direction = TravelDirection.Forward,
        fromStationId = stationIds.first(),
        toStationId = stationIds.last(),
        stationIds = stationIds,
        plannedDurationsSeconds = plannedDurationsSeconds,
        targetStationId = stationIds.last(),
        targetType = SegmentTarget.Transfer,
        transferAfterSegment = true,
    )

    private fun destinationSegment(
        stationIds: List<String> = listOf("transfer", "near", "end"),
        plannedDurationsSeconds: List<Int> = List(stationIds.size - 1) { 120 },
    ) = RouteSegment(
        segmentIndex = 1,
        lineId = "line-2",
        direction = TravelDirection.Forward,
        fromStationId = stationIds.first(),
        toStationId = stationIds.last(),
        stationIds = stationIds,
        plannedDurationsSeconds = plannedDurationsSeconds,
        targetStationId = stationIds.last(),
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
}
