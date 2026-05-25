package com.subwaybell.feature.editor

import com.subwaybell.core.data.repository.DeletionImpact
import com.subwaybell.core.data.repository.LineDraft
import com.subwaybell.core.data.repository.SaveLineResult
import com.subwaybell.core.data.repository.StationNodeDraft
import com.subwaybell.core.domain.model.BranchType
import com.subwaybell.core.domain.model.LayoutMode
import com.subwaybell.core.domain.model.Line
import com.subwaybell.core.domain.model.Station
import com.subwaybell.core.domain.model.StationGroup
import com.subwaybell.core.domain.model.StationLayout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(
    val dispatcher: TestDispatcher = StandardTestDispatcher(),
) : TestWatcher() {
    override fun starting(description: Description) {
        Dispatchers.setMain(dispatcher)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}

fun line(
    lineId: String,
    branchType: BranchType = BranchType.None,
    stations: List<Station> = listOf(
        station("station-a", lineId = lineId, order = 1),
        station("station-b", lineId = lineId, order = 2),
    ),
    name: String = lineId,
    color: String = "#3366FF",
    isLoop: Boolean = false,
    layoutMode: LayoutMode = LayoutMode.Horizontal,
) = Line(
    lineId = lineId,
    name = name,
    color = color,
    isLoop = isLoop,
    branchType = branchType,
    stations = stations,
    layoutMode = layoutMode,
)

fun station(
    stationId: String,
    lineId: String,
    order: Int,
    stationGroupId: String = stationId,
    name: String = stationId,
    aliases: List<String> = emptyList(),
    latitude: Double? = null,
    longitude: Double? = null,
    radiusMeters: Int = 250,
    isTransferStation: Boolean = false,
    layoutX: Int = 0,
    layoutY: Int = 0,
) = Station(
    stationId = stationId,
    stationGroupId = stationGroupId,
    lineId = lineId,
    name = name,
    aliases = aliases,
    order = order,
    latitude = latitude,
    longitude = longitude,
    radiusMeters = radiusMeters,
    isTransferStation = isTransferStation,
    layout = StationLayout(layoutX, layoutY),
)

fun stationGroup(
    stationGroupId: String,
    displayName: String = stationGroupId,
    aliases: List<String> = emptyList(),
    latitude: Double? = null,
    longitude: Double? = null,
    radiusMeters: Int = 250,
) = StationGroup(
    stationGroupId = stationGroupId,
    displayName = displayName,
    aliases = aliases,
    latitude = latitude,
    longitude = longitude,
    radiusMeters = radiusMeters,
)

fun lineDraftFromLine(line: Line): LineDraft =
    LineDraft(
        lineId = line.lineId,
        name = line.name,
        color = line.color,
        isLoop = line.isLoop,
        branchType = line.branchType,
        originalBranchType = line.branchType,
        layoutMode = line.layoutMode,
        nodes = line.stations.map { it.toDraftNode() },
    )

fun lineFromDraft(draft: LineDraft): Line =
    Line(
        lineId = draft.lineId.orEmpty().ifBlank { "line-generated" },
        name = draft.name,
        color = draft.color,
        isLoop = draft.isLoop,
        branchType = draft.branchType,
        stations = draft.nodes.map { node ->
            station(
                stationId = node.stationId,
                lineId = draft.lineId.orEmpty().ifBlank { "line-generated" },
                order = node.order,
                stationGroupId = node.stationGroupId,
                name = node.name,
                aliases = node.aliases,
                latitude = node.latitude,
                longitude = node.longitude,
                radiusMeters = node.radiusMeters,
                isTransferStation = node.isTransferStation,
                layoutX = node.layout.x,
                layoutY = node.layout.y,
            )
        },
        layoutMode = draft.layoutMode,
    )

private fun Station.toDraftNode() = StationNodeDraft(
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

class FakeLineEditorRepository(
    lines: List<Line> = emptyList(),
    private val stationSearchResults: List<Station> = emptyList(),
    private val stationGroupSearchResults: List<StationGroup> = emptyList(),
) : LineEditorRepository {
    var lines: List<Line> = lines
    var saveHandler: suspend (LineDraft, Boolean) -> SaveLineResult = { draft, _ ->
        SaveLineResult.Success(lineFromDraft(draft))
    }
    var deleteHandler: suspend (String, Boolean) -> SaveLineResult = { lineId, confirmDeletion ->
        val line = this.lines.firstOrNull { it.lineId == lineId }
        if (line == null) {
            SaveLineResult.Failure(listOf("Line $lineId not found"))
        } else if (confirmDeletion) {
            this.lines = this.lines.filterNot { it.lineId == lineId }
            SaveLineResult.Success(line)
        } else {
            SaveLineResult.RequiresConfirmation(
                DeletionImpact(
                    lineId = lineId,
                    stationIds = line.stations.map { it.stationId },
                ),
            )
        }
    }
    var lastSavedDraft: LineDraft? = null
    var lastSaveConfirmDeletion: Boolean? = null
    var lastDeletedLineId: String? = null
    var lastDeleteConfirmDeletion: Boolean? = null

    override suspend fun getLines(): List<Line> = lines

    override suspend fun getLine(lineId: String): Line? = lines.firstOrNull { it.lineId == lineId }

    override suspend fun searchStations(query: String, limit: Int): List<Station> =
        stationSearchResults.filter { station ->
            station.stationId.contains(query, ignoreCase = true) ||
                station.name.contains(query, ignoreCase = true) ||
                station.aliases.any { alias -> alias.contains(query, ignoreCase = true) }
        }.take(limit)

    override suspend fun searchStationGroups(query: String, limit: Int): List<StationGroup> =
        stationGroupSearchResults.filter { group ->
            group.stationGroupId.contains(query, ignoreCase = true) ||
                group.displayName.contains(query, ignoreCase = true) ||
                group.aliases.any { alias -> alias.contains(query, ignoreCase = true) }
        }.take(limit)

    override suspend fun saveLineDraft(draft: LineDraft, confirmDeletion: Boolean): SaveLineResult {
        lastSavedDraft = draft
        lastSaveConfirmDeletion = confirmDeletion
        val result = saveHandler(draft, confirmDeletion)
        if (result is SaveLineResult.Success) {
            lines = lines.filterNot { it.lineId == result.line.lineId } + result.line
        }
        return result
    }

    override suspend fun deleteLine(lineId: String, confirmDeletion: Boolean): SaveLineResult {
        lastDeletedLineId = lineId
        lastDeleteConfirmDeletion = confirmDeletion
        val result = deleteHandler(lineId, confirmDeletion)
        if (result is SaveLineResult.Success) {
            lines = lines.filterNot { it.lineId == lineId }
        }
        return result
    }
}
