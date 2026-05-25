package com.subwaybell.core.domain.session

import com.subwaybell.core.domain.model.ReminderSettings
import com.subwaybell.core.domain.model.TravelDirection

data class RouteSessionState(
    val phase: SessionPhase,
    val routeId: String? = null,
    val startedAtEpochMillis: Long? = null,
    val calendarProfileId: String? = null,
    val settings: ReminderSettings = ReminderSettings.default(),
    val segments: List<RouteSegment> = emptyList(),
    val currentSegmentIndex: Int = 0,
    val currentStationId: String? = null,
    val delayOffsetSeconds: Int = 0,
    val lastCorrectionAtEpochMillis: Long? = null,
    val transferCorrectionSamples: List<TransferLocationSample> = emptyList(),
    val errorMessage: String? = null,
) {
    companion object {
        fun idle() = RouteSessionState(phase = SessionPhase.Idle)

        fun preparing(routeId: String, startedAtEpochMillis: Long) = RouteSessionState(
            phase = SessionPhase.Preparing,
            routeId = routeId,
            startedAtEpochMillis = startedAtEpochMillis,
        )

        fun running(
            routeId: String,
            startedAtEpochMillis: Long,
            calendarProfileId: String,
            settings: ReminderSettings,
            segments: List<RouteSegment>,
        ) = RouteSessionState(
            phase = SessionPhase.Running,
            routeId = routeId,
            startedAtEpochMillis = startedAtEpochMillis,
            calendarProfileId = calendarProfileId,
            settings = settings,
            segments = segments,
        )
    }
}

data class RouteSegment(
    val segmentIndex: Int,
    val lineId: String,
    val direction: TravelDirection,
    val fromStationId: String,
    val toStationId: String,
    val stationIds: List<String>,
    val plannedDurationsSeconds: List<Int>,
    val targetStationId: String,
    val targetType: SegmentTarget,
    val transferAfterSegment: Boolean = false,
)

data class TransferLocationSample(
    val sampledAtEpochMillis: Long,
    val leftOriginalStation: Boolean = false,
    val nearNextLineStation: Boolean = false,
    val nearNextLineNextStation: Boolean = false,
    val withinNextDepartureWindow: Boolean = false,
    val movingTowardNextDirection: Boolean = false,
)

enum class SegmentTarget {
    Transfer,
    Destination,
}

enum class SessionPhase {
    Idle,
    Preparing,
    Running,
    ApproachingTransfer,
    TransferWindow,
    TransferConfirmed,
    ApproachingDestination,
    Alerting,
    Completed,
    Paused,
    Error,
}
