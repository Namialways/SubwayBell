package com.subwaybell.feature.editor

import com.subwaybell.core.data.repository.DeletionImpact
import com.subwaybell.core.data.repository.LineDraft
import com.subwaybell.core.data.repository.StationNodeDraft
import com.subwaybell.core.domain.model.BranchType
import com.subwaybell.core.domain.model.LayoutMode
import com.subwaybell.core.domain.model.Line
import com.subwaybell.core.domain.model.Station
import com.subwaybell.core.domain.model.StationGroup
import com.subwaybell.core.domain.model.StationLayout
import java.util.UUID

object LineEditorRouteArgs {
    const val LineId = "lineId"
}

enum class LineEditorAction {
    Save,
    Delete,
}

data class LineEditorConfirmation(
    val action: LineEditorAction,
    val impact: DeletionImpact,
)

data class LineListUiState(
    val isLoading: Boolean = true,
    val lines: List<Line> = emptyList(),
    val selectedLineId: String? = null,
    val errorMessage: String? = null,
    val confirmation: LineEditorConfirmation? = null,
) {
    val isEmpty: Boolean
        get() = !isLoading && lines.isEmpty()
}

data class LineEditorNodeUiState(
    val nodeId: String = UUID.randomUUID().toString(),
    val stationId: String = "",
    val stationGroupId: String = "",
    val name: String = "",
    val aliases: List<String> = emptyList(),
    val order: Int = 1,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val radiusMeters: Int = 250,
    val isTransferStation: Boolean = false,
    val layout: StationLayout = StationLayout(),
)

data class LineEditorUiState(
    val lineId: String? = null,
    val name: String = "",
    val color: String = "#C23A30",
    val isLoop: Boolean = false,
    val branchType: BranchType = BranchType.None,
    val layoutMode: LayoutMode = LayoutMode.Horizontal,
    val nodes: List<LineEditorNodeUiState> = emptyList(),
    val selectedNodeId: String? = null,
    val nodeSearchQuery: String = "",
    val stationSearchQuery: String = "",
    val stationSearchResults: List<Station> = emptyList(),
    val stationGroupSearchQuery: String = "",
    val stationGroupSearchResults: List<StationGroup> = emptyList(),
    val isLoading: Boolean = true,
    val isDirty: Boolean = false,
    val errorMessage: String? = null,
    val confirmation: LineEditorConfirmation? = null,
)

fun Line.toEditorUiState(): LineEditorUiState =
    LineEditorUiState(
        lineId = lineId,
        name = name,
        color = color,
        isLoop = isLoop,
        branchType = branchType,
        layoutMode = layoutMode,
        nodes = stations.map { it.toEditorNodeUiState() },
        selectedNodeId = stations.firstOrNull()?.stationId,
        isLoading = false,
    )

fun Station.toEditorNodeUiState(): LineEditorNodeUiState =
    LineEditorNodeUiState(
        nodeId = stationId.ifBlank { UUID.randomUUID().toString() },
        stationId = stationId,
        stationGroupId = stationGroupId,
        name = name,
        aliases = aliases,
        order = order,
        latitude = latitude,
        longitude = longitude,
        radiusMeters = radiusMeters,
        isTransferStation = isTransferStation,
        layout = layout,
    )

fun LineEditorNodeUiState.toDraftNode(): StationNodeDraft =
    StationNodeDraft(
        stationId = stationId,
        stationGroupId = stationGroupId,
        name = name,
        aliases = aliases,
        order = order,
        latitude = latitude,
        longitude = longitude,
        radiusMeters = radiusMeters,
        isTransferStation = isTransferStation,
        layout = layout,
    )

fun LineEditorUiState.toDraft(originalBranchType: BranchType?): LineDraft =
    LineDraft(
        lineId = lineId,
        name = name,
        color = color,
        isLoop = isLoop,
        branchType = branchType,
        originalBranchType = originalBranchType,
        layoutMode = layoutMode,
        nodes = nodes.sortedBy { it.order }.map { it.toDraftNode() },
    )

fun LineEditorNodeUiState.userVisibleSummary(): String =
    buildList {
        add("第 $order 站")
        if (isTransferStation) add("换乘站")
        add("定位半径 $radiusMeters 米")
    }.joinToString(" · ")

fun List<LineEditorNodeUiState>.matchingStationQuery(query: String): List<LineEditorNodeUiState> {
    val keyword = query.trim()
    if (keyword.isBlank()) return this
    return filter { node ->
        node.name.contains(keyword, ignoreCase = true) ||
            node.aliases.any { alias -> alias.contains(keyword, ignoreCase = true) }
    }
}

fun Station.userVisibleSummary(): String =
    buildList {
        add("第 $order 站")
        if (isTransferStation) add("换乘站")
    }.joinToString(" · ")

fun BranchType.userVisibleLabel(): String =
    when (this) {
        BranchType.None -> "无分支"
        BranchType.Branch -> "支线"
    }
