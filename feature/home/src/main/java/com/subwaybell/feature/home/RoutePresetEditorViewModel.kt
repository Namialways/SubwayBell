package com.subwaybell.feature.home

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.subwaybell.core.data.repository.RoutePresetDraft
import com.subwaybell.core.data.repository.SaveRoutePresetResult
import com.subwaybell.core.domain.model.Station
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class RoutePresetEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: HomeRepository,
) : ViewModel() {
    private val dispatcher = Dispatchers.Main.immediate
    private val mutableState = MutableStateFlow(RoutePresetEditorUiState())
    val state: StateFlow<RoutePresetEditorUiState> = mutableState.asStateFlow()

    private val routeId: String? = savedStateHandle.get<String>(RoutePresetEditorRouteArgs.RouteId)
        ?.takeIf { it.isNotBlank() }

    init {
        viewModelScope.launch(dispatcher) {
            val stationNamesById = repository.getStations()
                .associate { station -> station.stationId to station.name }
            mutableState.value = mutableState.value.copy(stationNamesById = stationNamesById)
            if (routeId == null) return@launch
            val preset = repository.getRoutePreset(routeId)
            if (preset == null) {
                mutableState.value = mutableState.value.copy(errorMessage = "未找到路线")
                return@launch
            }
            mutableState.value = mutableState.value.copy(
                routeId = preset.routeId,
                name = preset.name,
                startStationId = preset.startStationId,
                transferStationIds = preset.transferStationIds,
                endStationId = preset.endStationId,
            )
        }
    }

    fun setName(value: String) {
        mutableState.value = mutableState.value.copy(name = value, errorMessage = null)
    }

    fun setStartStation(stationId: String?) {
        mutableState.value = mutableState.value.copy(
            startStationId = stationId?.takeIf { it.isNotBlank() },
            errorMessage = null,
        )
    }

    fun addTransferStation(stationId: String) {
        val transfers = mutableState.value.transferStationIds
        if (stationId !in transfers) {
            mutableState.value = mutableState.value.copy(
                transferStationIds = transfers + stationId,
                errorMessage = null,
            )
        }
    }

    fun removeTransferStation(stationId: String) {
        mutableState.value = mutableState.value.copy(
            transferStationIds = mutableState.value.transferStationIds.filterNot { it == stationId },
        )
    }

    fun setEndStation(stationId: String?) {
        mutableState.value = mutableState.value.copy(
            endStationId = stationId?.takeIf { it.isNotBlank() },
            errorMessage = null,
        )
    }

    fun updateSearchQuery(query: String) {
        mutableState.value = mutableState.value.copy(searchQuery = query)
        viewModelScope.launch(dispatcher) {
            val results = if (query.isBlank()) {
                emptyList()
            } else {
                repository.searchStations(query.trim())
            }
            mutableState.value = mutableState.value.copy(searchResults = results)
        }
    }

    fun save() {
        viewModelScope.launch(dispatcher) {
            val current = mutableState.value
            val result = repository.saveRoutePreset(
                RoutePresetDraft(
                    routeId = current.routeId,
                    name = current.name,
                    startStationId = current.startStationId,
                    transferStationIds = current.transferStationIds,
                    endStationId = current.endStationId,
                ),
            )

            when (result) {
                is SaveRoutePresetResult.Success -> {
                    repository.updateLastUsedRouteId(result.routePreset.routeId)
                    mutableState.value = mutableState.value.copy(
                        routeId = result.routePreset.routeId,
                        errorMessage = null,
                    )
                }
                is SaveRoutePresetResult.Failure -> {
                    mutableState.value = mutableState.value.copy(
                        errorMessage = result.errors.firstOrNull() ?: "无法保存路线",
                    )
                }
            }
        }
    }

    fun delete() {
        val id = mutableState.value.routeId ?: routeId ?: return
        viewModelScope.launch(dispatcher) {
            repository.deleteRoutePreset(id)
            repository.updateLastUsedRouteId(null)
        }
    }
}

data class RoutePresetEditorUiState(
    val routeId: String? = null,
    val name: String = "",
    val startStationId: String? = null,
    val transferStationIds: List<String> = emptyList(),
    val endStationId: String? = null,
    val searchQuery: String = "",
    val searchResults: List<Station> = emptyList(),
    val stationNamesById: Map<String, String> = emptyMap(),
    val errorMessage: String? = null,
) {
    fun stationLabel(stationId: String?): String =
        when {
            stationId == null -> "未设置"
            stationNamesById[stationId].isNullOrBlank() -> "未知站点"
            else -> stationNamesById.getValue(stationId)
        }
}

object RoutePresetEditorRouteArgs {
    const val RouteId = "routeId"
}
