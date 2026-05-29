package com.subwaybell.feature.editor

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.subwaybell.core.data.repository.LineDraft
import com.subwaybell.core.data.repository.SaveLineResult
import com.subwaybell.core.domain.model.BranchType
import com.subwaybell.core.domain.model.LayoutMode
import com.subwaybell.core.domain.model.Line
import com.subwaybell.core.domain.model.Station
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

@HiltViewModel
class LineEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: LineEditorRepository,
) : ViewModel() {
    private val dispatcher = Dispatchers.Main.immediate
    private val mutableState = MutableStateFlow(LineEditorUiState())
    private var originalBranchType: BranchType? = null
    private var pendingAction: LineEditorAction? = null
    private var pendingDraft: LineDraft? = null
    private var pendingLineId: String? = null
    private val lineId: String? = savedStateHandle.get<String>(LineEditorRouteArgs.LineId)
        ?.takeIf { it.isNotBlank() }

    val state: StateFlow<LineEditorUiState> = mutableState.asStateFlow()

    init {
        viewModelScope.launch(dispatcher) {
            loadLine()
        }
    }

    fun updateName(name: String) {
        mutateDraft {
            copy(name = name, isDirty = true, errorMessage = null)
        }
    }

    fun updateColor(color: String) {
        mutateDraft {
            copy(color = color, isDirty = true, errorMessage = null)
        }
    }

    fun updateIsLoop(isLoop: Boolean) {
        mutateDraft {
            copy(isLoop = isLoop, isDirty = true, errorMessage = null)
        }
    }

    fun updateLayoutMode(layoutMode: LayoutMode) {
        mutateDraft {
            copy(layoutMode = layoutMode, isDirty = true, errorMessage = null)
        }
    }

    fun selectNode(nodeId: String) {
        mutableState.value = mutableState.value.copy(
            selectedNodeId = nodeId.takeIf { selected ->
                mutableState.value.nodes.any { it.nodeId == selected || it.stationId == selected }
            },
        )
    }

    fun addNode(station: Station) {
        mutateDraft {
            val node = station.toEditorNodeUiState().copy(
                nodeId = station.stationId.ifBlank { UUID.randomUUID().toString() },
            )
            val insertIndex = station.order.coerceIn(1, nodes.size + 1) - 1
            val updatedNodes = nodes.toMutableList().also { list ->
                list.add(insertIndex, node)
            }
            copy(
                nodes = normalizeNodes(updatedNodes),
                selectedNodeId = selectedNodeId ?: node.nodeId,
                isDirty = true,
                errorMessage = null,
            )
        }
    }

    fun removeNode(stationId: String) {
        mutateDraft {
            val index = nodes.indexOfFirst { it.stationId == stationId || it.nodeId == stationId }
            if (index < 0) return@mutateDraft this
            val removedWasSelected = selectedNodeId == nodes[index].nodeId || selectedNodeId == nodes[index].stationId
            val remaining = nodes.toMutableList().also { it.removeAt(index) }
            val normalized = normalizeNodes(remaining)
            val nextSelection = when {
                !removedWasSelected -> selectedNodeId
                normalized.isEmpty() -> null
                index < normalized.size -> normalized[index].nodeId
                else -> normalized.last().nodeId
            }
            copy(
                nodes = normalized,
                selectedNodeId = nextSelection,
                isDirty = true,
                errorMessage = null,
            )
        }
    }

    fun moveNode(stationId: String, targetIndex: Int) {
        mutateDraft {
            val currentIndex = nodes.indexOfFirst { it.stationId == stationId || it.nodeId == stationId }
            if (currentIndex < 0 || currentIndex == targetIndex) return@mutateDraft this
            val reordered = nodes.toMutableList()
            val node = reordered.removeAt(currentIndex)
            val boundedIndex = targetIndex.coerceIn(0, reordered.size)
            reordered.add(boundedIndex, node)
            copy(
                nodes = normalizeNodes(reordered),
                isDirty = true,
                errorMessage = null,
            )
        }
    }

    fun updateSearchQuery(query: String) {
        viewModelScope.launch(dispatcher) {
            mutableState.value = mutableState.value.copy(
                stationSearchQuery = query,
                stationGroupSearchQuery = query,
                errorMessage = null,
            )
            if (query.isBlank()) {
                mutableState.value = mutableState.value.copy(
                    stationSearchResults = emptyList(),
                    stationGroupSearchResults = emptyList(),
                )
                return@launch
            }
            val stations = repository.searchStations(query)
            val stationGroups = repository.searchStationGroups(query)
            mutableState.value = mutableState.value.copy(
                stationSearchResults = stations,
                stationGroupSearchResults = stationGroups,
            )
        }
    }

    fun updateNodeSearchQuery(query: String) {
        mutableState.value = mutableState.value.copy(nodeSearchQuery = query)
    }

    fun updateSelectedNodeName(name: String) {
        updateSelectedNode {
            copy(name = name)
        }
    }

    fun updateSelectedNodeStationGroupId(stationGroupId: String) {
        updateSelectedNode {
            copy(stationGroupId = stationGroupId)
        }
    }

    fun updateSelectedNodeRadius(radius: String) {
        val parsedRadius = radius.toIntOrNull()
        if (parsedRadius == null || parsedRadius <= 0) {
            mutableState.value = mutableState.value.copy(errorMessage = "定位半径必须大于 0")
            return
        }
        updateSelectedNode {
            copy(radiusMeters = parsedRadius)
        }
    }

    fun updateSelectedNodeCoordinates(latitude: String, longitude: String) {
        if (latitude.isBlank() && longitude.isBlank()) {
            updateSelectedNode {
                copy(latitude = null, longitude = null)
            }
            return
        }
        val parsedLatitude = latitude.toDoubleOrNull()
        val parsedLongitude = longitude.toDoubleOrNull()
        if (parsedLatitude == null || parsedLongitude == null) {
            mutableState.value = mutableState.value.copy(errorMessage = "坐标必须同时包含纬度和经度")
            return
        }
        updateSelectedNode {
            copy(latitude = parsedLatitude, longitude = parsedLongitude)
        }
    }

    fun updateSelectedNodeTransferStation(isTransferStation: Boolean) {
        updateSelectedNode {
            copy(isTransferStation = isTransferStation)
        }
    }

    fun save() {
        viewModelScope.launch(dispatcher) {
            val draft = mutableState.value.toDraft(originalBranchType)
            when (val result = repository.saveLineDraft(draft, confirmDeletion = false)) {
                is SaveLineResult.Success -> applySavedLine(result.line)
                is SaveLineResult.RequiresConfirmation -> {
                    pendingAction = LineEditorAction.Save
                    pendingDraft = draft
                    pendingLineId = draft.lineId
                    mutableState.value = mutableState.value.copy(
                        confirmation = LineEditorConfirmation(
                            action = LineEditorAction.Save,
                            impact = result.impact,
                        ),
                        isDirty = true,
                        errorMessage = null,
                    )
                }
                is SaveLineResult.Failure -> {
                    mutableState.value = mutableState.value.copy(
                        errorMessage = result.errors.joinToString(),
                    )
                }
            }
        }
    }

    fun deleteLine() {
        val currentLineId = mutableState.value.lineId ?: lineId
        if (currentLineId.isNullOrBlank()) {
            mutableState.value = mutableState.value.copy(errorMessage = "未找到线路")
            return
        }
        viewModelScope.launch(dispatcher) {
            when (val result = repository.deleteLine(currentLineId, confirmDeletion = false)) {
                is SaveLineResult.Success -> clearDraft()
                is SaveLineResult.RequiresConfirmation -> {
                    pendingAction = LineEditorAction.Delete
                    pendingDraft = null
                    pendingLineId = currentLineId
                    mutableState.value = mutableState.value.copy(
                        confirmation = LineEditorConfirmation(
                            action = LineEditorAction.Delete,
                            impact = result.impact,
                        ),
                        isDirty = false,
                        errorMessage = null,
                    )
                }
                is SaveLineResult.Failure -> {
                    mutableState.value = mutableState.value.copy(
                        errorMessage = result.errors.joinToString(),
                    )
                }
            }
        }
    }

    fun confirmPendingAction() {
        when (pendingAction) {
            LineEditorAction.Save -> confirmSave()
            LineEditorAction.Delete -> confirmDelete()
            null -> Unit
        }
    }

    fun dismissConfirmation() {
        pendingAction = null
        pendingDraft = null
        pendingLineId = mutableState.value.lineId ?: lineId
        mutableState.value = mutableState.value.copy(
            confirmation = null,
            errorMessage = null,
        )
    }

    private fun confirmSave() {
        val draft = pendingDraft ?: mutableState.value.toDraft(originalBranchType)
        viewModelScope.launch(dispatcher) {
            when (val result = repository.saveLineDraft(draft, confirmDeletion = true)) {
                is SaveLineResult.Success -> applySavedLine(result.line)
                is SaveLineResult.RequiresConfirmation -> mutableState.value = mutableState.value.copy(
                    confirmation = LineEditorConfirmation(LineEditorAction.Save, result.impact),
                    isDirty = true,
                    errorMessage = null,
                )
                is SaveLineResult.Failure -> mutableState.value = mutableState.value.copy(
                    errorMessage = result.errors.joinToString(),
                )
            }
        }
    }

    private fun confirmDelete() {
        val currentLineId = pendingLineId ?: mutableState.value.lineId ?: lineId
        if (currentLineId.isNullOrBlank()) return
        viewModelScope.launch(dispatcher) {
            when (val result = repository.deleteLine(currentLineId, confirmDeletion = true)) {
                is SaveLineResult.Success -> clearDraft()
                is SaveLineResult.RequiresConfirmation -> mutableState.value = mutableState.value.copy(
                    confirmation = LineEditorConfirmation(LineEditorAction.Delete, result.impact),
                    isDirty = false,
                    errorMessage = null,
                )
                is SaveLineResult.Failure -> mutableState.value = mutableState.value.copy(
                    errorMessage = result.errors.joinToString(),
                )
            }
        }
    }

    private suspend fun loadLine() {
        val loadedLine = lineId?.let { repository.getLine(it) }
        if (loadedLine == null) {
            mutableState.value = mutableState.value.copy(isLoading = false)
            return
        }
        originalBranchType = loadedLine.branchType
        mutableState.value = loadedLine.toEditorUiState()
    }

    private fun applySavedLine(line: Line) {
        originalBranchType = line.branchType
        pendingAction = null
        pendingDraft = null
        pendingLineId = line.lineId
        val selectedNodeId = mutableState.value.selectedNodeId?.takeIf { selected ->
            line.stations.any { station -> station.stationId == selected }
        } ?: line.stations.firstOrNull()?.stationId
        mutableState.value = line.toEditorUiState().copy(
            selectedNodeId = selectedNodeId,
            confirmation = null,
            isDirty = false,
            errorMessage = null,
        )
    }

    private fun clearDraft() {
        pendingAction = null
        pendingDraft = null
        pendingLineId = null
        originalBranchType = null
        mutableState.value = LineEditorUiState(isLoading = false)
    }

    private fun mutateDraft(block: LineEditorUiState.() -> LineEditorUiState) {
        mutableState.value = mutableState.value.block()
    }

    private fun updateSelectedNode(block: LineEditorNodeUiState.() -> LineEditorNodeUiState) {
        mutateDraft {
            val selected = selectedNodeId ?: return@mutateDraft this
            val updatedNodes = nodes.map { node ->
                if (node.nodeId == selected || node.stationId == selected) {
                    node.block()
                } else {
                    node
                }
            }
            copy(
                nodes = updatedNodes,
                isDirty = true,
                errorMessage = null,
            )
        }
    }

    private fun normalizeNodes(nodes: List<LineEditorNodeUiState>): List<LineEditorNodeUiState> =
        nodes.mapIndexed { index, node -> node.copy(order = index + 1) }
}
