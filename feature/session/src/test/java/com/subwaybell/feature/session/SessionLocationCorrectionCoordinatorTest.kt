package com.subwaybell.feature.session

import com.subwaybell.core.domain.model.AlertMode
import com.subwaybell.core.domain.model.CalendarMode
import com.subwaybell.core.domain.model.ReminderSettings
import com.subwaybell.core.domain.model.TravelDirection
import com.subwaybell.core.domain.session.RouteSegment
import com.subwaybell.core.domain.session.RouteSessionState
import com.subwaybell.core.domain.session.SegmentTarget
import com.subwaybell.core.domain.session.SessionPhase
import com.subwaybell.core.domain.session.TransferLocationSample
import com.subwaybell.core.location.LocationClient
import com.subwaybell.core.location.LocationSample
import com.subwaybell.core.location.SubwayLocationRequest
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SessionLocationCorrectionCoordinatorTest {
    @Test
    fun collectsTransferWindowLocationsAndMapsThemToTransferSamples() = runTest {
        val client = FakeLocationClient()
        val states = MutableStateFlow(transferWindowState())
        val samples = mutableListOf<TransferLocationSample>()
        val progress = mutableListOf<StationProgressObservation>()

        val job = SessionLocationCorrectionCoordinator(client, SessionLocationCorrectionMapper()).start(
            scope = this,
            states = states,
            stationLocations = { stationLocations() },
            onStationProgress = { observation -> progress += observation },
            onTransferSample = { sample -> samples += sample },
            onDestinationReached = {},
            onLocationUnavailable = {},
        )
        advanceUntilIdle()

        client.emit(sample(latitude = 39.0, longitude = 116.0, capturedAt = 240_000))
        client.emit(sample(latitude = 39.002, longitude = 116.002, capturedAt = 245_000))
        advanceUntilIdle()

        assertEquals(listOf(15_000L), client.requests.map { it.intervalMillis })
        assertEquals(2, samples.size)
        assertEquals(true, samples.last().nearNextLineNextStation)
        assertEquals("transfer-in", progress.single().stationId)
        assertEquals(240_000L, progress.single().observedAtEpochMillis)

        job.cancel()
    }

    @Test
    fun doesNotCollectLocationsOutsideCorrectionWindows() = runTest {
        val client = FakeLocationClient()
        val states = MutableStateFlow(transferWindowState().copy(phase = SessionPhase.Running))
        val samples = mutableListOf<TransferLocationSample>()

        val job = SessionLocationCorrectionCoordinator(client, SessionLocationCorrectionMapper()).start(
            scope = this,
            states = states,
            stationLocations = { stationLocations() },
            onStationProgress = { _ -> },
            onTransferSample = { sample -> samples += sample },
            onDestinationReached = {},
            onLocationUnavailable = {},
        )
        advanceUntilIdle()

        client.emit(sample(latitude = 39.002, longitude = 116.002, capturedAt = 245_000))
        advanceUntilIdle()

        assertEquals(emptyList<SubwayLocationRequest>(), client.requests)
        assertEquals(emptyList<TransferLocationSample>(), samples)

        job.cancel()
    }

    @Test
    fun collectsDestinationWindowLocationsAndReportsDestinationReached() = runTest {
        val client = FakeLocationClient()
        val states = MutableStateFlow(
            transferWindowState().copy(
                phase = SessionPhase.ApproachingDestination,
                currentSegmentIndex = 1,
            ),
        )
        var destinationReachedCount = 0

        val job = SessionLocationCorrectionCoordinator(client, SessionLocationCorrectionMapper()).start(
            scope = this,
            states = states,
            stationLocations = { stationLocations() + ("end" to SessionStationLocation("end", 39.01, 116.01, 160)) },
            onStationProgress = { _ -> },
            onTransferSample = { _ -> },
            onDestinationReached = { destinationReachedCount += 1 },
            onLocationUnavailable = {},
        )
        advanceUntilIdle()

        client.emit(sample(latitude = 39.01, longitude = 116.01, capturedAt = 450_000))
        advanceUntilIdle()

        assertEquals(listOf(15_000L), client.requests.map { it.intervalMillis })
        assertEquals(1, destinationReachedCount)

        job.cancel()
    }

    @Test
    fun reportsUnavailableWhenTransferWindowHasNoStationCoordinates() = runTest {
        val client = FakeLocationClient()
        val states = MutableStateFlow(transferWindowState())
        var unavailableCount = 0

        val job = SessionLocationCorrectionCoordinator(client, SessionLocationCorrectionMapper()).start(
            scope = this,
            states = states,
            stationLocations = { emptyMap() },
            onStationProgress = { _ -> },
            onTransferSample = { _ -> },
            onDestinationReached = {},
            onLocationUnavailable = { unavailableCount += 1 },
        )
        advanceUntilIdle()

        client.emit(sample(latitude = 39.002, longitude = 116.002, capturedAt = 245_000))
        advanceUntilIdle()

        assertEquals(1, unavailableCount)

        job.cancel()
    }

    private class FakeLocationClient : LocationClient {
        val requests = mutableListOf<SubwayLocationRequest>()
        private val updates = MutableSharedFlow<LocationSample>(extraBufferCapacity = 8)

        override fun locationUpdates(request: SubwayLocationRequest): Flow<LocationSample> {
            requests += request
            return updates
        }

        override suspend fun currentLocation(): LocationSample? = null

        fun emit(sample: LocationSample) {
            updates.tryEmit(sample)
        }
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

    private fun stationLocations() = mapOf(
        "transfer-in" to SessionStationLocation("transfer-in", latitude = 39.0, longitude = 116.0, radiusMeters = 150),
        "transfer-out" to SessionStationLocation("transfer-out", latitude = 39.001, longitude = 116.001, radiusMeters = 150),
        "next" to SessionStationLocation("next", latitude = 39.002, longitude = 116.002, radiusMeters = 150),
    )

    private fun sample(latitude: Double, longitude: Double, capturedAt: Long) = LocationSample(
        latitude = latitude,
        longitude = longitude,
        accuracyMeters = 10f,
        capturedAtEpochMillis = capturedAt,
    )
}
