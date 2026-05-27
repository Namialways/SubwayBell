package com.subwaybell.core.data.repository

import com.subwaybell.core.domain.model.BranchType
import com.subwaybell.core.domain.model.LayoutMode

interface LineEditorNodeInput {
    val stationId: String
    val order: Int
    val latitude: Double?
    val longitude: Double?
    val radiusMeters: Int
}

class LineEditorValidator {
    fun validate(draft: LineDraft): List<String> = buildList {
        addAll(
            validateLine(
                lineId = draft.lineId.orEmpty(),
                layoutMode = draft.layoutMode.toArchiveValue(),
                branchType = draft.branchType.toArchiveValue(),
                nodes = draft.nodes,
            ),
        )
        if (draft.originalBranchType != null && draft.originalBranchType != draft.branchType) {
            add("线路 ${draft.lineId.orEmpty()} 的分支类型不可修改")
        }
    }

    fun validateLine(
        lineId: String,
        layoutMode: String,
        branchType: String,
        nodes: List<LineEditorNodeInput>,
    ): List<String> = buildList {
        val label = if (lineId.isBlank()) "线路" else "线路 $lineId"

        if (layoutMode.lowercase() !in ValidLayoutModes) {
            add("$label 的布局模式无效: $layoutMode")
        }
        if (branchType.lowercase() !in ValidBranchTypes) {
            add("$label 的分支类型无效: $branchType")
        }

        val orders = nodes.map { it.order }
        if (orders.any { it <= 0 }) {
            add("$label 包含非正数站点顺序")
        }
        if (orders.distinct().size != orders.size) {
            add("$label 包含重复站点顺序")
        }
        if (orders.sorted() != (1..nodes.size).toList()) {
            add("$label 的站点顺序必须从 1 连续递增")
        }

        nodes
            .groupingBy { it.stationId }
            .eachCount()
            .filterValues { it > 1 }
            .keys
            .forEach { add("站点编号重复：$it") }

        nodes.forEach { node ->
            if (node.radiusMeters <= 0) {
                add("站点 ${node.stationId} 的定位半径必须大于 0")
            }
            if ((node.latitude == null) != (node.longitude == null)) {
                add("站点 ${node.stationId} 的纬度和经度必须同时填写或同时留空")
            }
        }
    }

    fun normalizeNodeOrders(draft: LineDraft): LineDraft =
        draft.copy(
            nodes = draft.nodes
                .sortedBy { it.order }
                .mapIndexed { index, node -> node.copy(order = index + 1) },
        )

    private fun BranchType.toArchiveValue(): String =
        when (this) {
            BranchType.None -> "none"
            BranchType.Branch -> "branch"
        }

    private fun LayoutMode.toArchiveValue(): String =
        when (this) {
            LayoutMode.Horizontal -> "horizontal"
            LayoutMode.Vertical -> "vertical"
        }

    companion object {
        val ValidBranchTypes = setOf("none", "branch")
        val ValidLayoutModes = setOf("horizontal", "vertical")
    }
}
