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

    data class StationProgress(val stationId: String) : RouteSessionEvent

    data object LocationUnavailable : RouteSessionEvent

    data class TransferLocationConfirmed(
        val nextSegmentIndex: Int,
        val confirmedAtEpochMillis: Long,
    ) : RouteSessionEvent

    data object Pause : RouteSessionEvent
    data object Resume : RouteSessionEvent
    data object DestinationReached : RouteSessionEvent
    data class FatalDataError(val message: String) : RouteSessionEvent
    data object Stop : RouteSessionEvent
    data object Reset : RouteSessionEvent
}
