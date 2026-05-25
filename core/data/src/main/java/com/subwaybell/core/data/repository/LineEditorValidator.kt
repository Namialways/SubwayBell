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
            add("Line ${draft.lineId.orEmpty()} branchType is read-only")
        }
    }

    fun validateLine(
        lineId: String,
        layoutMode: String,
        branchType: String,
        nodes: List<LineEditorNodeInput>,
    ): List<String> = buildList {
        val label = if (lineId.isBlank()) "Line" else "Line $lineId"

        if (layoutMode.lowercase() !in ValidLayoutModes) {
            add("$label has invalid layoutMode $layoutMode")
        }
        if (branchType.lowercase() !in ValidBranchTypes) {
            add("$label has invalid branchType $branchType")
        }

        val orders = nodes.map { it.order }
        if (orders.any { it <= 0 }) {
            add("$label contains non-positive station order")
        }
        if (orders.distinct().size != orders.size) {
            add("$label contains duplicate station order")
        }
        if (orders.sorted() != (1..nodes.size).toList()) {
            add("$label station order must be continuous 1..n")
        }

        nodes
            .groupingBy { it.stationId }
            .eachCount()
            .filterValues { it > 1 }
            .keys
            .forEach { add("Duplicate stationId: $it") }

        nodes.forEach { node ->
            if (node.radiusMeters <= 0) {
                add("Station ${node.stationId} has non-positive radiusMeters")
            }
            if ((node.latitude == null) != (node.longitude == null)) {
                add("Station ${node.stationId} latitude and longitude must both be present or both be blank")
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
