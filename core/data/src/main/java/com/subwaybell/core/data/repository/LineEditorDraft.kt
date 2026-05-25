package com.subwaybell.core.data.repository

import com.subwaybell.core.domain.model.BranchType
import com.subwaybell.core.domain.model.LayoutMode
import com.subwaybell.core.domain.model.Line
import com.subwaybell.core.domain.model.StationLayout

data class LineDraft(
    val lineId: String? = null,
    val name: String = "",
    val color: String = "#000000",
    val isLoop: Boolean = false,
    val branchType: BranchType = BranchType.None,
    val originalBranchType: BranchType? = null,
    val layoutMode: LayoutMode = LayoutMode.Horizontal,
    val nodes: List<StationNodeDraft> = emptyList(),
)

data class StationNodeDraft(
    override val stationId: String,
    val stationGroupId: String,
    val name: String,
    val aliases: List<String>,
    override val order: Int,
    override val latitude: Double? = null,
    override val longitude: Double? = null,
    override val radiusMeters: Int = 250,
    val isTransferStation: Boolean = false,
    val layout: StationLayout = StationLayout(),
) : LineEditorNodeInput

sealed interface SaveLineResult {
    data class Success(val line: Line) : SaveLineResult
    data class RequiresConfirmation(val impact: DeletionImpact) : SaveLineResult
    data class Failure(val errors: List<String>) : SaveLineResult
}

data class DeletionImpact(
    val lineId: String,
    val stationIds: List<String> = emptyList(),
    val transferRelationIds: List<String> = emptyList(),
    val timetableSegmentIds: List<String> = emptyList(),
    val directionOverrideIds: List<String> = emptyList(),
    val routePresetIds: List<String> = emptyList(),
)
