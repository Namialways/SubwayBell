package com.subwaybell.feature.session

import com.subwaybell.core.domain.session.RouteSessionState
import com.subwaybell.core.domain.session.SessionPhase
import com.subwaybell.core.domain.session.TransferLocationSample
import com.subwaybell.core.location.LocationClient
import com.subwaybell.core.location.SubwayLocationRequest
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class SessionLocationCorrectionCoordinator @Inject constructor(
    private val locationClient: LocationClient,
    private val mapper: SessionLocationCorrectionMapper,
) {
    fun start(
        scope: CoroutineScope,
        states: StateFlow<RouteSessionState>,
        stationLocations: () -> Map<String, SessionStationLocation>,
        onStationProgress: (StationProgressObservation) -> Unit,
        onTransferSample: (TransferLocationSample) -> Unit,
        onDestinationReached: () -> Unit,
        onLocationUnavailable: () -> Unit,
    ): Job = scope.launch {
        var locationJob: Job? = null
        states.collect { state ->
            if (state.isLocationCorrectionWindow()) {
                if (locationJob?.isActive != true) {
                    locationJob = startLocationCorrectionUpdates(
                        state = state,
                        states = states,
                        stationLocations = stationLocations,
                        onStationProgress = onStationProgress,
                        onTransferSample = onTransferSample,
                        onDestinationReached = onDestinationReached,
                        onLocationUnavailable = onLocationUnavailable,
                    )
                }
            } else {
                locationJob?.cancel()
                locationJob = null
            }
        }
    }

    private fun CoroutineScope.startLocationCorrectionUpdates(
        state: RouteSessionState,
        states: StateFlow<RouteSessionState>,
        stationLocations: () -> Map<String, SessionStationLocation>,
        onStationProgress: (StationProgressObservation) -> Unit,
        onTransferSample: (TransferLocationSample) -> Unit,
        onDestinationReached: () -> Unit,
        onLocationUnavailable: () -> Unit,
    ): Job = launch {
        try {
            locationClient.locationUpdates(state.toLocationRequest()).collect { sample ->
                val locations = stationLocations()
                if (locations.isEmpty()) {
                    onLocationUnavailable()
                } else {
                    val currentState = states.value
                    mapper.mapStationProgress(currentState, locations, sample)?.let(onStationProgress)
                    if (currentState.phase == SessionPhase.TransferWindow) {
                        onTransferSample(
                            mapper.mapTransferSample(
                                state = currentState,
                                stationLocations = locations,
                                sample = sample,
                            ),
                        )
                    } else if (mapper.isDestinationReached(currentState, locations, sample)) {
                        onDestinationReached()
                    }
                }
            }
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            onLocationUnavailable()
        }
    }

    private fun RouteSessionState.toLocationRequest(): SubwayLocationRequest {
        val intervalMillis = settings.locationTickSeconds.coerceAtLeast(1) * 1_000L
        return SubwayLocationRequest(
            intervalMillis = intervalMillis,
            minUpdateIntervalMillis = minOf(5_000L, intervalMillis),
        )
    }

    private fun RouteSessionState.isLocationCorrectionWindow(): Boolean =
        phase == SessionPhase.TransferWindow ||
            phase == SessionPhase.ApproachingDestination ||
            phase == SessionPhase.Alerting
}
