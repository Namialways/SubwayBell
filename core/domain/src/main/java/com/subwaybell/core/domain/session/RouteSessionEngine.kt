package com.subwaybell.core.domain.session

class RouteSessionEngine {
    private val delayOffsetCalculator = DelayOffsetCalculator()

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

        is RouteSessionEvent.StationProgress -> handleStationProgress(state, event)

        is RouteSessionEvent.TimeTick -> handleTimeTick(state, event.nowEpochMillis)

        RouteSessionEvent.ArriveTransferWindow -> if (state.phase == SessionPhase.ApproachingTransfer) {
            RouteSessionTransition(state.copy(phase = SessionPhase.TransferWindow))
        } else {
            RouteSessionTransition(state)
        }

        RouteSessionEvent.AlertDue -> if (state.phase == SessionPhase.ApproachingDestination) {
            RouteSessionTransition(state.copy(phase = SessionPhase.Alerting))
        } else {
            RouteSessionTransition(state)
        }

        RouteSessionEvent.NextSegmentStarted -> if (state.phase == SessionPhase.TransferConfirmed) {
            RouteSessionTransition(
                state.copy(
                    phase = SessionPhase.Running,
                    transferCorrectionSamples = emptyList(),
                ),
            )
        } else {
            RouteSessionTransition(state)
        }

        RouteSessionEvent.LocationUnavailable -> if (state.phase == SessionPhase.TransferWindow) {
            RouteSessionTransition(
                newState = state.copy(
                    phase = SessionPhase.Running,
                    transferCorrectionSamples = emptyList(),
                ),
                effects = listOf(RouteSessionEffect.UseTimetableFallback),
            )
        } else {
            RouteSessionTransition(state)
        }

        is RouteSessionEvent.TransferLocationSampled -> handleTransferLocationSample(state, event.sample)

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

    private fun handleTimeTick(
        state: RouteSessionState,
        nowEpochMillis: Long,
    ): RouteSessionTransition {
        if (state.phase != SessionPhase.Running) {
            return RouteSessionTransition(state)
        }

        val segment = state.segments.getOrNull(state.currentSegmentIndex)
            ?: return RouteSessionTransition(
                state.copy(
                    phase = SessionPhase.Error,
                    errorMessage = "Missing current segment",
                ),
            )

        val startedAt = state.startedAtEpochMillis ?: return RouteSessionTransition(state)
        val previousDurationSeconds = state.segments
            .take(state.currentSegmentIndex)
            .sumOf { it.plannedDurationsSeconds.sum() }
        val segmentStartEpochMillis = startedAt + (previousDurationSeconds + state.delayOffsetSeconds) * 1_000L
        val targetEpochMillis = segmentStartEpochMillis + segment.plannedDurationsSeconds.sum() * 1_000L
        val advanceDurationSeconds = segment.plannedDurationsSeconds
            .takeLast(state.settings.advanceStationCount.coerceAtLeast(1))
            .sum()
        val alertEpochMillis = targetEpochMillis - advanceDurationSeconds * 1_000L

        if (nowEpochMillis < alertEpochMillis) {
            return RouteSessionTransition(state)
        }

        return alertForSegment(state, segment, state.currentStationId)
    }

    private fun handleTransferLocationSample(
        state: RouteSessionState,
        sample: TransferLocationSample,
    ): RouteSessionTransition {
        if (state.phase != SessionPhase.TransferWindow) {
            return RouteSessionTransition(state)
        }

        val samples = (state.transferCorrectionSamples + sample).sortedBy { it.sampledAtEpochMillis }
        if (!isTransferConfirmed(samples)) {
            return RouteSessionTransition(state.copy(transferCorrectionSamples = samples))
        }

        val nextSegmentIndex = (state.currentSegmentIndex + 1).coerceAtMost(state.segments.lastIndex)
        return RouteSessionTransition(
            newState = state.copy(
                phase = SessionPhase.TransferConfirmed,
                currentSegmentIndex = nextSegmentIndex,
                lastCorrectionAtEpochMillis = sample.sampledAtEpochMillis,
                transferCorrectionSamples = samples,
            ),
        )
    }

    private fun isTransferConfirmed(samples: List<TransferLocationSample>): Boolean {
        if (samples.size < 2) return false

        val leftOriginal = samples.any { it.leftOriginalStation }
        val nearNextLine = samples.any { it.nearNextLineStation || it.nearNextLineNextStation }
        val inDepartureWindow = samples.any { it.withinNextDepartureWindow }
        val trendMatches = samples.any { it.nearNextLineNextStation || it.movingTowardNextDirection }

        return leftOriginal && nearNextLine && inDepartureWindow && trendMatches
    }

    private fun handleStationProgress(
        state: RouteSessionState,
        event: RouteSessionEvent.StationProgress,
    ): RouteSessionTransition {
        val stationId = event.stationId
        if (!state.phase.acceptsStationProgress()) {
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

        val correctedState = applyStationDelayOffset(
            state = state,
            stationIndex = currentIndex,
            observedAtEpochMillis = event.observedAtEpochMillis,
        ).copy(currentStationId = stationId)

        val stationsUntilTarget = targetIndex - currentIndex
        if (state.phase != SessionPhase.Running) {
            return RouteSessionTransition(correctedState)
        }

        if (stationsUntilTarget < 0 || stationsUntilTarget > state.settings.advanceStationCount) {
            return RouteSessionTransition(correctedState)
        }

        return alertForSegment(correctedState, segment, stationId)
    }

    private fun applyStationDelayOffset(
        state: RouteSessionState,
        stationIndex: Int,
        observedAtEpochMillis: Long?,
    ): RouteSessionState {
        val actualEpochMillis = observedAtEpochMillis ?: return state
        val startedAt = state.startedAtEpochMillis ?: return state
        val segment = state.segments.getOrNull(state.currentSegmentIndex) ?: return state
        val previousDurationSeconds = state.segments
            .take(state.currentSegmentIndex)
            .sumOf { it.plannedDurationsSeconds.sum() }
        val stationDurationSeconds = segment.plannedDurationsSeconds
            .take(stationIndex)
            .sum()
        val plannedEpochMillis = startedAt + (previousDurationSeconds + stationDurationSeconds) * 1_000L
        return state.copy(
            delayOffsetSeconds = delayOffsetCalculator.calculateOffsetSeconds(
                plannedEpochMillis = plannedEpochMillis,
                actualEpochMillis = actualEpochMillis,
            ),
            lastCorrectionAtEpochMillis = actualEpochMillis,
        )
    }

    private fun SessionPhase.acceptsStationProgress(): Boolean =
        this == SessionPhase.Running ||
            this == SessionPhase.ApproachingTransfer ||
            this == SessionPhase.TransferWindow ||
            this == SessionPhase.TransferConfirmed ||
            this == SessionPhase.ApproachingDestination ||
            this == SessionPhase.Alerting

    private fun alertForSegment(
        state: RouteSessionState,
        segment: RouteSegment,
        stationId: String?,
    ): RouteSessionTransition {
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
