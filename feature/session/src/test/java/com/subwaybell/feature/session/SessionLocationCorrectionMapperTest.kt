package com.subwaybell.feature.session

import com.subwaybell.core.domain.model.AlertMode
import com.subwaybell.core.domain.model.CalendarMode
import com.subwaybell.core.domain.model.ReminderSettings
import com.subwaybell.core.domain.model.TravelDirection
import com.subwaybell.core.domain.session.RouteSegment
import com.subwaybell.core.domain.session.RouteSessionState
import com.subwaybell.core.domain.session.SegmentTarget
import com.subwaybell.core.domain.session.SessionPhase
import com.subwaybell.core.location.LocationSample
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionLocationCorrectionMapperTest {
    @Test
    fun mapsTransferWindowLocationNearNextLineAndAwayFromOriginalStation() {
        val state = transferWindowState()
        val locations = mapOf(
            "transfer-in" to SessionStationLocation("transfer-in", latitude = 39.0, longitude = 116.0, radiusMeters = 150),
            "transfer-out" to SessionStationLocation("transfer-out", latitude = 39.001, longitude = 116.001, radiusMeters = 150),
            "next" to SessionStationLocation("next", latitude = 39.002, longitude = 116.002, radiusMeters = 150),
        )

        val mapped = SessionLocationCorrectionMapper().mapTransferSample(
            state = state,
            stationLocations = locations,
            sample = sample(latitude = 39.002, longitude = 116.002, capturedAt = 245_000),
        )

        assertTrue(mapped.leftOriginalStation)
        assertTrue(mapped.nearNextLineStation || mapped.nearNextLineNextStation)
        assertTrue(mapped.nearNextLineNextStation)
        assertTrue(mapped.withinNextDepartureWindow)
        assertTrue(mapped.movingTowardNextDirection)
    }

    @Test
    fun mapsTransferWindowLocationStillAtOriginalStationAsNotConfirmed() {
        val state = transferWindowState()
        val locations = mapOf(
            "transfer-in" to SessionStationLocation("transfer-in", latitude = 39.0, longitude = 116.0, radiusMeters = 180),
            "transfer-out" to SessionStationLocation("transfer-out", latitude = 39.004, longitude = 116.004, radiusMeters = 120),
            "next" to SessionStationLocation("next", latitude = 39.006, longitude = 116.006, radiusMeters = 120),
        )

        val mapped = SessionLocationCorrectionMapper().mapTransferSample(
            state = state,
            stationLocations = locations,
            sample = sample(latitude = 39.0, longitude = 116.0, capturedAt = 245_000),
        )

        assertFalse(mapped.leftOriginalStation)
        assertFalse(mapped.nearNextLineStation)
        assertFalse(mapped.nearNextLineNextStation)
    }

    @Test
    fun reportsDestinationReachedWhenLocationIsInsideDestinationRadius() {
        val state = transferWindowState().copy(
            phase = SessionPhase.ApproachingDestination,
            currentSegmentIndex = 1,
        )
        val locations = mapOf(
            "end" to SessionStationLocation("end", latitude = 39.01, longitude = 116.01, radiusMeters = 160),
        )

        val reached = SessionLocationCorrectionMapper().isDestinationReached(
            state = state,
            stationLocations = locations,
            sample = sample(latitude = 39.01, longitude = 116.01, capturedAt = 450_000),
        )

        assertTrue(reached)
    }

    @Test
    fun doesNotReportDestinationReachedWhenLocationIsOutsideDestinationRadius() {
        val state = transferWindowState().copy(
            phase = SessionPhase.Alerting,
            currentSegmentIndex = 1,
        )
        val locations = mapOf(
            "end" to SessionStationLocation("end", latitude = 39.01, longitude = 116.01, radiusMeters = 120),
        )

        val reached = SessionLocationCorrectionMapper().isDestinationReached(
            state = state,
            stationLocations = locations,
            sample = sample(latitude = 39.02, longitude = 116.02, capturedAt = 450_000),
        )

        assertFalse(reached)
    }

    @Test
    fun mapsLocationNearCurrentSegmentStationToStationProgress() {
        val state = transferWindowState().copy(phase = SessionPhase.Running)
        val locations = mapOf(
            "a" to SessionStationLocation("a", latitude = 39.0, longitude = 116.0, radiusMeters = 120),
            "b" to SessionStationLocation("b", latitude = 39.005, longitude = 116.005, radiusMeters = 140),
            "transfer-in" to SessionStationLocation("transfer-in", latitude = 39.01, longitude = 116.01, radiusMeters = 140),
        )

        val progress = SessionLocationCorrectionMapper().mapStationProgress(
            state = state,
            stationLocations = locations,
            sample = sample(latitude = 39.005, longitude = 116.005, capturedAt = 166_000),
        )

        assertEquals("b", progress?.stationId)
        assertEquals(166_000L, progress?.observedAtEpochMillis)
    }

    @Test
    fun ignoresLocationThatIsNotNearAnyCurrentSegmentStation() {
        val state = transferWindowState().copy(phase = SessionPhase.Running)
        val locations = mapOf(
            "b" to SessionStationLocation("b", latitude = 39.005, longitude = 116.005, radiusMeters = 80),
        )

        val progress = SessionLocationCorrectionMapper().mapStationProgress(
            state = state,
            stationLocations = locations,
            sample = sample(latitude = 39.02, longitude = 116.02, capturedAt = 166_000),
        )

        assertEquals(null, progress)
    }

    private fun transferWindowState() = RouteSessionState.running(
        routeId = "commute",
        startedAtEpochMillis = 0,
        calendarProfileId = "workday",
        settings = ReminderSettings(
            advanceStationCount = 1,
            transferAlertMode = AlertMode.Vibrate,
            destinationAlertMode = AlertMode.Sound,
            enableTransferLocationCorrection = true,
            enableDestinationLocationCorrection = true,
            calendarMode = CalendarMode.Workday,
            locationTickSeconds = 15,
        ),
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
    ).copy(phase = SessionPhase.TransferWindow)

    private fun sample(latitude: Double, longitude: Double, capturedAt: Long) = LocationSample(
        latitude = latitude,
        longitude = longitude,
        accuracyMeters = 10f,
        capturedAtEpochMillis = capturedAt,
    )
}
