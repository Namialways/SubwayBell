package com.subwaybell.core.domain.model

data class Line(
    val lineId: String,
    val name: String,
    val color: String,
    val isLoop: Boolean = false,
    val branchType: BranchType = BranchType.None,
    val stations: List<Station> = emptyList(),
    val layoutMode: LayoutMode = LayoutMode.Horizontal,
)

enum class BranchType {
    None,
    Branch,
}

enum class LayoutMode {
    Horizontal,
    Vertical,
}
