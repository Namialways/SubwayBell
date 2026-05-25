package com.subwaybell.core.domain.session

import com.subwaybell.core.domain.model.AlertMode
import com.subwaybell.core.domain.model.ReminderSettings
import com.subwaybell.core.domain.model.TravelDirection
import org.junit.Assert.assertEquals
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
        val state = runningState(listOf(transferSegment())).copy(phase = SessionPhase.TransferWindow)

        val transition = engine.reduce(state, RouteSessionEvent.LocationUnavailable)

        assertEquals(SessionPhase.Running, transition.newState.phase)
        assertTrue(transition.effects.contains(RouteSessionEffect.UseTimetableFallback))
    }

    @Test
    fun validTransferWindowSamplesConfirmTransfer() {
        val state = runningState(
            segments = listOf(transferSegment(), destinationSegment()),
        ).copy(phase = SessionPhase.TransferWindow)

        val transition = engine.reduce(
            state,
            RouteSessionEvent.TransferLocationConfirmed(nextSegmentIndex = 1, confirmedAtEpochMillis = 10),
        )

        assertEquals(SessionPhase.TransferConfirmed, transition.newState.phase)
        assertEquals(1, transition.newState.currentSegmentIndex)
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
    ) = RouteSegment(
        segmentIndex = 0,
        lineId = "line-1",
        direction = TravelDirection.Forward,
        stationIds = stationIds,
        targetStationId = stationIds.last(),
        targetType = SegmentTarget.Transfer,
    )

    private fun destinationSegment(
        stationIds: List<String> = listOf("transfer", "near", "end"),
    ) = RouteSegment(
        segmentIndex = 1,
        lineId = "line-2",
        direction = TravelDirection.Forward,
        stationIds = stationIds,
        targetStationId = stationIds.last(),
        targetType = SegmentTarget.Destination,
    )
}
