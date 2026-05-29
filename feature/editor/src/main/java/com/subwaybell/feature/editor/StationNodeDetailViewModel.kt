package com.subwaybell.feature.editor

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.subwaybell.core.data.repository.SaveLineResult
import com.subwaybell.core.data.repository.SaveTimetableResult
import com.subwaybell.core.data.repository.TimetableEditorDraft
import com.subwaybell.core.domain.model.Line
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

object StationNodeDetailRouteArgs {
    const val LineId = "lineId"
    const val StationId = "stationId"
}

data class StationNodeDetailUiState(
    val isLoading: Boolean = true,
    val line: Line? = null,
    val stationId: String = "",
    val stationName: String = "未知站点",
    val node: LineEditorNodeUiState? = null,
    val profiles: List<TimetableEditorProfileUiState> = emptyList(),
    val selectedProfileId: String? = null,
    val segments: List<TimetableEditorSegmentUiState> = emptyList(),
    val isSavingStation: Boolean = false,
    val isSavingTimetable: Boolean = false,
    val errorMessage: String? = null,
) {
    val relatedSegments: List<TimetableEditorSegmentUiState>
        get() = segments.filter { segment ->
            segment.profileId == selectedProfileId &&
                (segment.fromStationId == stationId || segment.toStationId == stationId)
        }

    val timetableEditorState: TimetableEditorUiState
        get() = TimetableEditorUiState(
            isLoading = false,
            lines = listOfNotNull(line),
            selectedLineId = line?.lineId,
            profiles = profiles,
            selectedProfileId = selectedProfileId,
            segments = segments,
        )
}

@HiltViewModel
class StationNodeDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val lineRepository: LineEditorRepository,
    private val timetableRepository: TimetableEditorRepository,
) : ViewModel() {
    private val dispatcher = Dispatchers.Main.immediate
    private val mutableState = MutableStateFlow(StationNodeDetailUiState())

    private val lineId: String = savedStateHandle[StationNodeDetailRouteArgs.LineId] ?: ""
    private val stationId: String = savedStateHandle[StationNodeDetailRouteArgs.StationId] ?: ""

    val state: StateFlow<StationNodeDetailUiState> = mutableState.asStateFlow()

    init {
        viewModelScope.launch(dispatcher) {
            load()
        }
    }

    fun selectProfile(profileId: String) {
        mutableState.value = mutableState.value.copy(
            selectedProfileId = profileId.takeIf { id -> mutableState.value.profiles.any { it.profileId == id } },
            errorMessage = null,
        )
    }

    fun updateStationName(name: String) {
        updateNode { copy(name = name) }
    }

    fun updateStationAliases(aliasesText: String) {
        val aliases = aliasesText
            .split(',', '，', '、', '\n')
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
        updateNode { copy(aliases = aliases) }
    }

    fun updateStationRadius(radius: String) {
        val parsed = radius.toIntOrNull()
        if (parsed == null || parsed <= 0) {
            mutableState.value = mutableState.value.copy(errorMessage = "定位半径必须大于 0")
            return
        }
        updateNode { copy(radiusMeters = parsed) }
    }

    fun updateStationCoordinates(latitude: String, longitude: String) {
        if (latitude.isBlank() && longitude.isBlank()) {
            updateNode { copy(latitude = null, longitude = null) }
            return
        }
        val parsedLatitude = latitude.toDoubleOrNull()
        val parsedLongitude = longitude.toDoubleOrNull()
        if (parsedLatitude == null || parsedLongitude == null) {
            mutableState.value = mutableState.value.copy(errorMessage = "坐标必须同时包含纬度和经度")
            return
        }
        updateNode { copy(latitude = parsedLatitude, longitude = parsedLongitude) }
    }

    fun updateTransferStation(isTransferStation: Boolean) {
        updateNode { copy(isTransferStation = isTransferStation) }
    }

    fun saveStation() {
        val current = mutableState.value
        val line = current.line ?: return
        val node = current.node ?: return
        viewModelScope.launch(dispatcher) {
            mutableState.value = mutableState.value.copy(isSavingStation = true, errorMessage = null)
            val editorState = line.toEditorUiState().copy(
                nodes = line.stations.map { station ->
                    if (station.stationId == stationId) {
                        node
                    } else {
                        station.toEditorNodeUiState()
                    }
                },
            )
            when (val result = lineRepository.saveLineDraft(editorState.toDraft(line.branchType))) {
                is SaveLineResult.Success -> {
                    val station = result.line.stations.firstOrNull { it.stationId == stationId }
                    mutableState.value = mutableState.value.copy(
                        line = result.line,
                        node = station?.toEditorNodeUiState(),
                        stationName = station?.name ?: "未知站点",
                        isSavingStation = false,
                        errorMessage = null,
                    )
                }
                is SaveLineResult.RequiresConfirmation -> {
                    mutableState.value = mutableState.value.copy(
                        isSavingStation = false,
                        errorMessage = "当前修改会影响关联数据，请在线路编辑页确认保存",
                    )
                }
                is SaveLineResult.Failure -> {
                    mutableState.value = mutableState.value.copy(
                        isSavingStation = false,
                        errorMessage = result.errors.joinToString(),
                    )
                }
            }
        }
    }

    fun updateSegmentDuration(segmentId: String, durationText: String) {
        val duration = durationText.toIntOrNull()
        if (duration == null || duration <= 0) {
            mutableState.value = mutableState.value.copy(errorMessage = "运行耗时必须大于 0 秒")
            return
        }
        mutableState.value = mutableState.value.copy(
            segments = mutableState.value.segments.map { segment ->
                if (segment.segmentId == segmentId) {
                    segment.copy(
                        durationSeconds = duration,
                        sourceType = "userCalibration",
                        isUserCalibrated = true,
                    )
                } else {
                    segment
                }
            },
            errorMessage = null,
        )
    }

    fun saveTimetable() {
        val current = mutableState.value
        if (current.line == null) return
        viewModelScope.launch(dispatcher) {
            mutableState.value = mutableState.value.copy(isSavingTimetable = true, errorMessage = null)
            val draft = TimetableEditorDraft(
                profiles = current.profiles.map { it.toDraft() },
                segments = current.segments.map { it.toDraft() },
            )
            when (val result = timetableRepository.saveTimetableDraft(current.line.lineId, draft)) {
                is SaveTimetableResult.Success -> {
                    mutableState.value = mutableState.value.copy(
                        profiles = result.draft.profiles.map { it.toUiState() },
                        segments = result.draft.segments.map { it.toUiState() },
                        isSavingTimetable = false,
                        errorMessage = null,
                    )
                }
                is SaveTimetableResult.Failure -> {
                    mutableState.value = mutableState.value.copy(
                        isSavingTimetable = false,
                        errorMessage = result.errors.joinToString { it.message },
                    )
                }
            }
        }
    }

    private suspend fun load() {
        if (lineId.isBlank() || stationId.isBlank()) {
            mutableState.value = mutableState.value.copy(isLoading = false, errorMessage = "站点参数不完整")
            return
        }
        val line = lineRepository.getLine(lineId)
        if (line == null) {
            mutableState.value = mutableState.value.copy(isLoading = false, errorMessage = "未找到线路")
            return
        }
        val station = line.stations.firstOrNull { it.stationId == stationId }
        if (station == null) {
            mutableState.value = mutableState.value.copy(isLoading = false, errorMessage = "未找到站点")
            return
        }
        val timetable = timetableRepository.loadTimetableDraft(lineId)
        val profiles = timetable.profiles.map { it.toUiState() }
        mutableState.value = StationNodeDetailUiState(
            isLoading = false,
            line = line,
            stationId = stationId,
            stationName = station.name,
            node = station.toEditorNodeUiState(),
            profiles = profiles,
            selectedProfileId = profiles.firstOrNull { it.isDefault }?.profileId ?: profiles.firstOrNull()?.profileId,
            segments = timetable.segments.map { it.toUiState() },
        )
    }

    private fun updateNode(block: LineEditorNodeUiState.() -> LineEditorNodeUiState) {
        val current = mutableState.value.node ?: return
        val updated = current.block()
        mutableState.value = mutableState.value.copy(
            node = updated,
            stationName = updated.name.ifBlank { mutableState.value.stationName },
            errorMessage = null,
        )
    }
}
