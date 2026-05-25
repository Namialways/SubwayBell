package com.subwaybell.core.domain.session

class RouteSessionEngine {
    fun reduce(
        state: RouteSessionState,
        event: RouteSessionEvent,
    ): RouteSessionTransition = when (event) {
        is RouteSessionEvent.StartRoute -> RouteSessionTransition(
            newState = RouteSessionState.preparing(
                routeId = event.routeId,
                startedAtEpochMillis = event.startedAtEpochMillis,
            ),
        )

        is RouteSessionEvent.DataLoaded -> RouteSessionTransition(
            newState = state.copy(
                phase = SessionPhase.Running,
                settings = event.settings,
                segments = event.segments,
                calendarProfileId = event.calendarProfileId,
                currentSegmentIndex = 0,
                errorMessage = null,
            ),
        )

        is RouteSessionEvent.StationProgress -> handleStationProgress(state, event.stationId)

        RouteSessionEvent.LocationUnavailable -> if (state.phase == SessionPhase.TransferWindow) {
            RouteSessionTransition(
                newState = state.copy(phase = SessionPhase.Running),
                effects = listOf(RouteSessionEffect.UseTimetableFallback),
            )
        } else {
            RouteSessionTransition(state)
        }

        is RouteSessionEvent.TransferLocationConfirmed -> RouteSessionTransition(
            newState = state.copy(
                phase = SessionPhase.TransferConfirmed,
                currentSegmentIndex = event.nextSegmentIndex,
                lastCorrectionAtEpochMillis = event.confirmedAtEpochMillis,
            ),
        )

        RouteSessionEvent.Pause -> if (state.phase == SessionPhase.Running) {
            RouteSessionTransition(state.copy(phase = SessionPhase.Paused))
        } else {
            RouteSessionTransition(state)
        }

        RouteSessionEvent.Resume -> if (state.phase == SessionPhase.Paused) {
            RouteSessionTransition(state.copy(phase = SessionPhase.Running))
        } else {
            RouteSessionTransition(state)
        }

        RouteSessionEvent.DestinationReached -> RouteSessionTransition(
            state.copy(phase = SessionPhase.Completed),
        )

        is RouteSessionEvent.FatalDataError -> RouteSessionTransition(
            state.copy(
                phase = SessionPhase.Error,
                errorMessage = event.message,
            ),
        )

        RouteSessionEvent.Stop -> if (state.phase == SessionPhase.Paused) {
            RouteSessionTransition(RouteSessionState.idle())
        } else {
            RouteSessionTransition(state)
        }

        RouteSessionEvent.Reset -> if (state.phase == SessionPhase.Error) {
            RouteSessionTransition(RouteSessionState.idle())
        } else {
            RouteSessionTransition(state)
        }
    }

    private fun handleStationProgress(
        state: RouteSessionState,
        stationId: String,
    ): RouteSessionTransition {
        if (state.phase != SessionPhase.Running) {
            return RouteSessionTransition(state.copy(currentStationId = stationId))
        }

        val segment = state.segments.getOrNull(state.currentSegmentIndex)
            ?: return RouteSessionTransition(
                state.copy(
                    phase = SessionPhase.Error,
                    errorMessage = "Missing current segment",
                ),
            )

        val currentIndex = segment.stationIds.indexOf(stationId)
        val targetIndex = segment.stationIds.indexOf(segment.targetStationId)

        if (currentIndex < 0 || targetIndex < 0) {
            return RouteSessionTransition(state.copy(currentStationId = stationId))
        }

        val stationsUntilTarget = targetIndex - currentIndex
        if (stationsUntilTarget < 0 || stationsUntilTarget > state.settings.advanceStationCount) {
            return RouteSessionTransition(state.copy(currentStationId = stationId))
        }

        return when (segment.targetType) {
            SegmentTarget.Transfer -> RouteSessionTransition(
                newState = state.copy(
                    phase = SessionPhase.ApproachingTransfer,
                    currentStationId = stationId,
                ),
                effects = buildList {
                    add(RouteSessionEffect.PlayTransferAlert(state.settings.transferAlertMode))
                    if (state.settings.enableTransferLocationCorrection) {
                        add(RouteSessionEffect.EnableTransferLocationCorrection)
                    }
                },
            )

            SegmentTarget.Destination -> RouteSessionTransition(
                newState = state.copy(
                    phase = SessionPhase.ApproachingDestination,
                    currentStationId = stationId,
                ),
                effects = buildList {
                    add(RouteSessionEffect.PlayDestinationAlert(state.settings.destinationAlertMode))
                    if (state.settings.enableDestinationLocationCorrection) {
                        add(RouteSessionEffect.EnableDestinationLocationCorrection)
                    }
                },
            )
        }
    }
}
