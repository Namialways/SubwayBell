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
class RoutePresetListViewModel @Inject constructor(
    private val repository: HomeRepository,
) : ViewModel() {
    private val dispatcher = Dispatchers.Main.immediate
    private val mutableState = MutableStateFlow(RoutePresetListUiState())
    private var lastKnownRouteId: String? = null

    val state: StateFlow<RoutePresetListUiState> = mutableState.asStateFlow()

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
            if (mutableState.value.routePresets.any { it.routeId == routeId }) {
                repository.updateLastUsedRouteId(routeId)
                mutableState.value = mutableState.value.copy(selectedRouteId = routeId, message = null)
            }
        }
    }

    fun deleteRoute(routeId: String) {
        viewModelScope.launch(dispatcher) {
            val deletedWasSelected = mutableState.value.selectedRouteId == routeId || lastKnownRouteId == routeId
            repository.deleteRoutePreset(routeId)
            refreshRoutes()
            if (deletedWasSelected) {
                val fallback = mutableState.value.routePresets.firstOrNull()?.routeId
                repository.updateLastUsedRouteId(fallback)
                mutableState.value = mutableState.value.copy(selectedRouteId = fallback)
            }
        }
    }

    private suspend fun refreshRoutes() {
        val routes = repository.getRoutePresets()
        val stationNamesById = repository.getStations()
            .associate { station -> station.stationId to station.name }
        val selected = lastKnownRouteId.takeIf { id -> routes.any { it.routeId == id } }
            ?: mutableState.value.selectedRouteId.takeIf { id -> routes.any { it.routeId == id } }
            ?: routes.firstOrNull()?.routeId
        mutableState.value = mutableState.value.copy(
            routePresets = routes,
            selectedRouteId = selected,
            stationNamesById = stationNamesById,
        )
    }
}

data class RoutePresetListUiState(
    val routePresets: List<RoutePreset> = emptyList(),
    val selectedRouteId: String? = null,
    val stationNamesById: Map<String, String> = emptyMap(),
    val message: String? = null,
)
