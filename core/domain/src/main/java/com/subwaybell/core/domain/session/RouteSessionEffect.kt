package com.subwaybell.core.domain.session

import com.subwaybell.core.domain.model.AlertMode

sealed interface RouteSessionEffect {
    data class PlayTransferAlert(val mode: AlertMode) : RouteSessionEffect
    data class PlayDestinationAlert(val mode: AlertMode) : RouteSessionEffect
    data object EnableTransferLocationCorrection : RouteSessionEffect
    data object EnableDestinationLocationCorrection : RouteSessionEffect
    data object UseTimetableFallback : RouteSessionEffect
}

data class RouteSessionTransition(
    val newState: RouteSessionState,
    val effects: List<RouteSessionEffect> = emptyList(),
)
