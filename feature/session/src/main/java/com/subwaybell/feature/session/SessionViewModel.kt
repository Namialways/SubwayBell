package com.subwaybell.feature.session

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.subwaybell.core.domain.session.RouteSessionState
import com.subwaybell.core.domain.session.SessionPhase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@HiltViewModel
class SessionViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val controller: RouteSessionController,
    private val permissionReader: SessionPermissionReader,
    private val serviceStarter: SessionServiceStarter,
) : ViewModel() {
    private val dispatcher = Dispatchers.Main.immediate
    private val requestedRouteId = savedStateHandle.get<String>(SessionRouteArgs.RouteId)
        ?.takeIf { it.isNotBlank() }
    private val mutableState = MutableStateFlow(
        SessionUiState(
            requestedRouteId = requestedRouteId,
            permissions = permissionReader.currentStatus(),
        ),
    )

    val state: StateFlow<SessionUiState> = mutableState.asStateFlow()

    init {
        viewModelScope.launch(dispatcher) {
            controller.state.collectLatest { session ->
                mutableState.value = mutableState.value.copy(session = session)
            }
        }
        startRoute()
    }

    fun startRoute() {
        val routeId = requestedRouteId
        val permissions = permissionReader.currentStatus()
        mutableState.value = mutableState.value.copy(permissions = permissions)
        when {
            routeId == null -> {
                mutableState.value = mutableState.value.copy(message = "Route id missing")
            }
            !permissions.canStartWhileVisible -> {
                mutableState.value = mutableState.value.copy(message = "Missing required permission")
            }
            else -> {
                mutableState.value = mutableState.value.copy(message = null)
                serviceStarter.start(routeId)
            }
        }
    }

    fun pause() {
        controller.pause()
    }

    fun resume() {
        controller.resume()
    }

    fun stop() {
        serviceStarter.stop()
    }

    fun refreshPermissions() {
        mutableState.value = mutableState.value.copy(
            permissions = permissionReader.currentStatus(),
            message = null,
        )
    }
}

data class SessionUiState(
    val requestedRouteId: String? = null,
    val session: RouteSessionState = RouteSessionState.idle(),
    val permissions: SessionPermissionStatus = SessionPermissionStatus(
        fineLocationGranted = false,
        backgroundLocationGranted = false,
        notificationsGranted = false,
        ignoringBatteryOptimizations = false,
    ),
    val message: String? = null,
) {
    val routeId: String?
        get() = session.routeId ?: requestedRouteId

    val canRestart: Boolean
        get() = requestedRouteId != null && permissions.canStartWhileVisible

    val canPause: Boolean
        get() = session.phase == SessionPhase.Running ||
            session.phase == SessionPhase.ApproachingTransfer ||
            session.phase == SessionPhase.TransferWindow ||
            session.phase == SessionPhase.ApproachingDestination ||
            session.phase == SessionPhase.Alerting

    val canResume: Boolean
        get() = session.phase == SessionPhase.Paused

    val canStop: Boolean
        get() = session.phase != SessionPhase.Idle
}

object SessionRouteArgs {
    const val RouteId = "routeId"
}
