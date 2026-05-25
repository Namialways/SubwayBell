package com.subwaybell.feature.editor

import com.subwaybell.core.data.repository.LineDraft
import com.subwaybell.core.data.repository.SaveLineResult
import com.subwaybell.core.data.repository.SubwayDataRepository
import com.subwaybell.core.domain.model.Line
import com.subwaybell.core.domain.model.Station
import com.subwaybell.core.domain.model.StationGroup
import javax.inject.Inject

interface LineEditorRepository {
    suspend fun getLines(): List<Line>

    suspend fun getLine(lineId: String): Line?

    suspend fun searchStations(query: String, limit: Int = 30): List<Station>

    suspend fun searchStationGroups(query: String, limit: Int = 30): List<StationGroup>

    suspend fun saveLineDraft(draft: LineDraft, confirmDeletion: Boolean = false): SaveLineResult

    suspend fun deleteLine(lineId: String, confirmDeletion: Boolean = false): SaveLineResult
}

class DefaultLineEditorRepository @Inject constructor(
    private val dataRepository: SubwayDataRepository,
) : LineEditorRepository {
    override suspend fun getLines(): List<Line> = dataRepository.getLines()

    override suspend fun getLine(lineId: String): Line? = dataRepository.getLine(lineId)

    override suspend fun searchStations(query: String, limit: Int): List<Station> =
        dataRepository.searchStations(query, limit)

    override suspend fun searchStationGroups(query: String, limit: Int): List<StationGroup> {
        if (query.isBlank()) return emptyList()
        return dataRepository.getStationGroups()
            .filter { group ->
                group.stationGroupId.contains(query, ignoreCase = true) ||
                    group.displayName.contains(query, ignoreCase = true) ||
                    group.aliases.any { alias -> alias.contains(query, ignoreCase = true) }
            }
            .take(limit)
    }

    override suspend fun saveLineDraft(draft: LineDraft, confirmDeletion: Boolean): SaveLineResult =
        dataRepository.saveLineDraft(draft, confirmDeletion)

    override suspend fun deleteLine(lineId: String, confirmDeletion: Boolean): SaveLineResult =
        dataRepository.deleteLine(lineId, confirmDeletion)
}
