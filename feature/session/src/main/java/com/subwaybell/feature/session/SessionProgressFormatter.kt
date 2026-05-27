package com.subwaybell.feature.session

import com.subwaybell.core.domain.model.TravelDirection
import com.subwaybell.core.domain.session.RouteSegment
import com.subwaybell.core.domain.session.RouteSessionState
import com.subwaybell.core.domain.session.SegmentTarget
import com.subwaybell.core.domain.session.SessionPhase
import javax.inject.Inject

data class SessionProgressSummary(
    val title: String,
    val text: String,
    val detailLines: List<String>,
    val nextAlertStationId: String?,
    val delayLabel: String,
)

class SessionProgressFormatter @Inject constructor() {
    fun format(state: RouteSessionState): SessionProgressSummary {
        val currentSegment = state.segments.getOrNull(state.currentSegmentIndex)
        val delayLabel = delayLabel(state.delayOffsetSeconds)
        return if (currentSegment == null) {
            formatWithoutSegment(state, delayLabel)
        } else {
            formatWithSegment(state, currentSegment, delayLabel)
        }
    }

    private fun formatWithoutSegment(
        state: RouteSessionState,
        delayLabel: String,
    ): SessionProgressSummary {
        val leading = state.errorMessage
            ?: state.routeId?.let { "Route: $it" }
            ?: "No route selected"
        val detailLines = listOfNotNull(
            state.errorMessage,
            state.routeId?.let { "Route: $it" },
            "Timing: $delayLabel",
        ).distinct()

        return SessionProgressSummary(
            title = phaseLabel(state.phase),
            text = "$leading; $delayLabel",
            detailLines = detailLines,
            nextAlertStationId = null,
            delayLabel = delayLabel,
        )
    }

    private fun formatWithSegment(
        state: RouteSessionState,
        segment: RouteSegment,
        delayLabel: String,
    ): SessionProgressSummary {
        val nextAlertStationId = nextAlertStationId(segment, state.settings.advanceStationCount)
        val targetTypeLabel = targetLabel(segment.targetType)
        val text = textParts(
            state.currentStationId?.let { "Current: $it" },
            nextAlertStationId?.let { "next alert: $it" },
            "target: ${segment.targetStationId}",
            delayLabel,
        )
        val detailLines = buildList {
            add(
                "Segment ${state.currentSegmentIndex + 1}/${state.segments.size}: " +
                    "${segment.lineId} ${directionLabel(segment.direction)}",
            )
            state.currentStationId?.let { add("Current station: $it") }
            add("Next alert station: ${nextAlertStationId ?: "--"}")
            add("Target $targetTypeLabel: ${segment.targetStationId}")
            add("Timing: $delayLabel")
        }

        return SessionProgressSummary(
            title = "${phaseLabel(state.phase)} - ${segment.lineId}",
            text = text,
            detailLines = detailLines,
            nextAlertStationId = nextAlertStationId,
            delayLabel = delayLabel,
        )
    }

    private fun nextAlertStationId(segment: RouteSegment, advanceStationCount: Int): String? {
        val targetIndex = segment.stationIds.indexOf(segment.targetStationId)
        if (targetIndex < 0) return null
        val alertIndex = (targetIndex - advanceStationCount.coerceAtLeast(1)).coerceAtLeast(0)
        return segment.stationIds.getOrNull(alertIndex)
    }

    private fun textParts(vararg parts: String?): String {
        val text = parts.filterNotNull().joinToString(separator = "; ")
        return text.replaceFirstChar { it.uppercase() }
    }

    private fun delayLabel(delayOffsetSeconds: Int): String =
        when {
            delayOffsetSeconds > 0 -> "delay +${delayOffsetSeconds}s"
            delayOffsetSeconds < 0 -> "early ${-delayOffsetSeconds}s"
            else -> "on time"
        }

    private fun phaseLabel(phase: SessionPhase): String =
        when (phase) {
            SessionPhase.Idle -> "Idle"
            SessionPhase.Preparing -> "Preparing route data"
            SessionPhase.Running -> "Running"
            SessionPhase.ApproachingTransfer -> "Approaching transfer"
            SessionPhase.TransferWindow -> "Transfer correction window"
            SessionPhase.TransferConfirmed -> "Transfer confirmed"
            SessionPhase.ApproachingDestination -> "Approaching destination"
            SessionPhase.Alerting -> "Alerting"
            SessionPhase.Completed -> "Completed"
            SessionPhase.Paused -> "Paused"
            SessionPhase.Error -> "Error"
        }

    private fun directionLabel(direction: TravelDirection): String =
        when (direction) {
            TravelDirection.Forward -> "Forward"
            TravelDirection.Backward -> "Backward"
        }

    private fun targetLabel(target: SegmentTarget): String =
        when (target) {
            SegmentTarget.Transfer -> "transfer"
            SegmentTarget.Destination -> "destination"
        }
}
