package com.subwaybell.core.domain.session

import com.subwaybell.core.domain.model.ReminderSettings

sealed interface RouteSessionEvent {
    data class StartRoute(
        val routeId: String,
        val startedAtEpochMillis: Long,
    ) : RouteSessionEvent

    data class DataLoaded(
        val settings: ReminderSettings,
        val segments: List<RouteSegment>,
        val calendarProfileId: String,
    ) : RouteSessionEvent

    data class StationProgress(
        val stationId: String,
        val observedAtEpochMillis: Long? = null,
    ) : RouteSessionEvent

    data class TimeTick(val nowEpochMillis: Long) : RouteSessionEvent

    data object ArriveTransferWindow : RouteSessionEvent

    data object AlertDue : RouteSessionEvent

    data object NextSegmentStarted : RouteSessionEvent

    data object LocationUnavailable : RouteSessionEvent

    data class TransferLocationSampled(
        val sample: TransferLocationSample,
    ) : RouteSessionEvent

    data object Pause : RouteSessionEvent
    data object Resume : RouteSessionEvent
    data object DestinationReached : RouteSessionEvent
    data class FatalDataError(val message: String) : RouteSessionEvent
    data object Stop : RouteSessionEvent
    data object Reset : RouteSessionEvent
}
