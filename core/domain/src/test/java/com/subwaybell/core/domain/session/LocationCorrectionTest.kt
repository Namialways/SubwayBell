package com.subwaybell.core.domain.session

import com.subwaybell.core.domain.model.AlertMode
import com.subwaybell.core.domain.model.CalendarMode
import com.subwaybell.core.domain.model.ReminderSettings
import com.subwaybell.core.domain.model.TravelDirection
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationCorrectionTest {
    private val engine = RouteSessionEngine()

    @Test
    fun disabledTransferCorrectionStillAlertsWithoutEnablingLocation() {
        val state = runningState(
            settings = ReminderSettings.default().copy(enableTransferLocationCorrection = false),
        )

        val transition = engine.reduce(state, RouteSessionEvent.StationProgress("near-transfer"))

        assertTrue(transition.effects.contains(RouteSessionEffect.PlayTransferAlert(AlertMode.Vibrate)))
        assertFalse(transition.effects.contains(RouteSessionEffect.EnableTransferLocationCorrection))
    }

    @Test
    fun transferCorrectionUsesPlainDomainSamples() {
        val window = runningState(settings = ReminderSettings.default())
            .let { engine.reduce(it, RouteSessionEvent.StationProgress("near-transfer")).newState }
            .let { engine.reduce(it, RouteSessionEvent.ArriveTransferWindow).newState }

        val first = engine.reduce(
            window,
            RouteSessionEvent.TransferLocationSampled(
                TransferLocationSample(
                    sampledAtEpochMillis = 1_000,
                    leftOriginalStation = true,
                ),
            ),
        ).newState
        val second = engine.reduce(
            first,
            RouteSessionEvent.TransferLocationSampled(
                TransferLocationSample(
                    sampledAtEpochMillis = 16_000,
                    nearNextLineStation = true,
                    withinNextDepartureWindow = true,
                    movingTowardNextDirection = true,
                ),
            ),
        )

        assertTrue(second.newState.phase == SessionPhase.TransferConfirmed)
    }

    private fun runningState(settings: ReminderSettings) = RouteSessionState.running(
        routeId = "home-work",
        startedAtEpochMillis = 1,
        calendarProfileId = CalendarMode.Workday.name,
        settings = settings,
        segments = listOf(
            RouteSegment(
                segmentIndex = 0,
                lineId = "line-1",
                direction = TravelDirection.Forward,
                fromStationId = "start",
                toStationId = "transfer",
                stationIds = listOf("start", "near-transfer", "transfer"),
                plannedDurationsSeconds = listOf(120, 120),
                targetStationId = "transfer",
                targetType = SegmentTarget.Transfer,
                transferAfterSegment = true,
            ),
            RouteSegment(
                segmentIndex = 1,
                lineId = "line-2",
                direction = TravelDirection.Forward,
                fromStationId = "transfer",
                toStationId = "end",
                stationIds = listOf("transfer", "end"),
                plannedDurationsSeconds = listOf(120),
                targetStationId = "end",
                targetType = SegmentTarget.Destination,
            ),
        ),
    )
}
