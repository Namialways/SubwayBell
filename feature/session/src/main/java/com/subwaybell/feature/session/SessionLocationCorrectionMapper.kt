package com.subwaybell.feature.session

import com.subwaybell.core.domain.session.RouteSessionState
import com.subwaybell.core.domain.session.SessionPhase
import com.subwaybell.core.domain.session.TransferLocationSample
import com.subwaybell.core.location.LocationSample
import javax.inject.Inject

data class SessionStationLocation(
    val stationId: String,
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Int,
)

class SessionLocationCorrectionMapper @Inject constructor() {
    fun isDestinationReached(
        state: RouteSessionState,
        stationLocations: Map<String, SessionStationLocation>,
        sample: LocationSample,
    ): Boolean {
        if (state.phase != SessionPhase.ApproachingDestination && state.phase != SessionPhase.Alerting) {
            return false
        }

        val segment = state.segments.getOrNull(state.currentSegmentIndex) ?: return false
        val destination = stationLocations[segment.targetStationId] ?: return false
        return destination.contains(sample)
    }

    fun mapTransferSample(
        state: RouteSessionState,
        stationLocations: Map<String, SessionStationLocation>,
        sample: LocationSample,
    ): TransferLocationSample {
        if (state.phase != SessionPhase.TransferWindow) {
            return TransferLocationSample(sampledAtEpochMillis = sample.capturedAtEpochMillis)
        }

        val currentSegment = state.segments.getOrNull(state.currentSegmentIndex)
        val nextSegment = state.segments.getOrNull(state.currentSegmentIndex + 1)
        val originalStation = currentSegment?.targetStationId?.let(stationLocations::get)
        val nextLineStation = nextSegment?.fromStationId?.let(stationLocations::get)
        val nextLineNextStation = nextSegment?.stationIds
            ?.getOrNull(1)
            ?.let(stationLocations::get)

        val nearOriginalStation = originalStation?.contains(sample) ?: false
        val nearNextLineStation = nextLineStation?.contains(sample) ?: false
        val nearNextLineNextStation = nextLineNextStation?.contains(sample) ?: false

        return TransferLocationSample(
            sampledAtEpochMillis = sample.capturedAtEpochMillis,
            leftOriginalStation = originalStation != null && !nearOriginalStation,
            nearNextLineStation = nearNextLineStation,
            nearNextLineNextStation = nearNextLineNextStation,
            withinNextDepartureWindow = isWithinNextDepartureWindow(state, sample),
            movingTowardNextDirection = nearNextLineNextStation,
        )
    }

    private fun isWithinNextDepartureWindow(
        state: RouteSessionState,
        sample: LocationSample,
    ): Boolean {
        val startedAt = state.startedAtEpochMillis ?: return false
        val currentSegment = state.segments.getOrNull(state.currentSegmentIndex) ?: return false
        val previousDurationSeconds = state.segments
            .take(state.currentSegmentIndex)
            .sumOf { it.plannedDurationsSeconds.sum() }
        val targetEpochMillis = startedAt +
            (previousDurationSeconds + currentSegment.plannedDurationsSeconds.sum() + state.delayOffsetSeconds) * 1_000L
        val earlyWindowMillis = state.settings.locationTickSeconds.coerceAtLeast(1) * 1_000L
        val lateWindowMillis = TransferDepartureWindowMillis
        return sample.capturedAtEpochMillis in (targetEpochMillis - earlyWindowMillis)..(targetEpochMillis + lateWindowMillis)
    }

    private fun SessionStationLocation.contains(sample: LocationSample): Boolean =
        sample.isWithinRadius(latitude, longitude, radiusMeters)

    private companion object {
        const val TransferDepartureWindowMillis = 10 * 60 * 1_000L
    }
}
