package com.subwaybell.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.subwaybell.core.domain.model.RoutePreset
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: HomeRepository,
) : ViewModel() {
    private val dispatcher = Dispatchers.Main.immediate
    private val mutableState = MutableStateFlow(HomeUiState())
    private var lastKnownRouteId: String? = null
    val state: StateFlow<HomeUiState> = mutableState.asStateFlow()

    init {
        viewModelScope.launch(dispatcher) {
            refreshRoutes()
        }
        viewModelScope.launch(dispatcher) {
            repository.lastUsedRouteId.collectLatest { routeId ->
                lastKnownRouteId = routeId
                val routes = mutableState.value.routePresets
                val selected = routeId.takeIf { id -> routes.any { it.routeId == id } }
                    ?: routes.firstOrNull()?.routeId
                mutableState.value = mutableState.value.copy(selectedRouteId = selected)
            }
        }
    }

    fun selectRoute(routeId: String) {
        viewModelScope.launch(dispatcher) {
            val exists = mutableState.value.routePresets.any { it.routeId == routeId }
            if (exists) {
                repository.updateLastUsedRouteId(routeId)
                mutableState.value = mutableState.value.copy(selectedRouteId = routeId, message = null)
            } else {
                mutableState.value = mutableState.value.copy(message = "Route not found")
            }
        }
    }

    fun startSelectedRoute(): HomeStartResult {
        val selectedRouteId = mutableState.value.selectedRouteId
        val selectedRoute = mutableState.value.routePresets.firstOrNull { it.routeId == selectedRouteId }
        return if (selectedRoute == null) {
            mutableState.value = mutableState.value.copy(message = "Select a route first")
            HomeStartResult.NoRouteSelected
        } else {
            HomeStartResult.Ready(selectedRoute.routeId)
        }
    }

    private suspend fun refreshRoutes() {
        val routes = repository.getRoutePresets()
        val selected = lastKnownRouteId.takeIf { id -> routes.any { it.routeId == id } }
            ?: mutableState.value.selectedRouteId.takeIf { id -> routes.any { it.routeId == id } }
            ?: routes.firstOrNull()?.routeId
        mutableState.value = mutableState.value.copy(routePresets = routes, selectedRouteId = selected)
    }
}

data class HomeUiState(
    val routePresets: List<RoutePreset> = emptyList(),
    val selectedRouteId: String? = null,
    val message: String? = null,
) {
    val selectedRoute: RoutePreset?
        get() = routePresets.firstOrNull { it.routeId == selectedRouteId }

    val canStart: Boolean
        get() = selectedRoute != null
}

sealed interface HomeStartResult {
    data class Ready(val routeId: String) : HomeStartResult
    data object NoRouteSelected : HomeStartResult
}
