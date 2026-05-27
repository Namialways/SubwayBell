package com.subwaybell.feature.editor

import com.subwaybell.core.data.repository.SaveTimetableResult
import com.subwaybell.core.data.repository.SubwayDataRepository
import com.subwaybell.core.data.repository.TimetableEditorDraft
import com.subwaybell.core.domain.model.Line
import com.subwaybell.core.domain.model.Station
import javax.inject.Inject

interface TimetableEditorRepository {
    suspend fun getLines(): List<Line>

    suspend fun loadTimetableDraft(lineId: String): TimetableEditorDraft

    suspend fun searchStations(query: String, limit: Int = 30): List<Station>

    suspend fun saveTimetableDraft(lineId: String, draft: TimetableEditorDraft): SaveTimetableResult
}

class DefaultTimetableEditorRepository @Inject constructor(
    private val dataRepository: SubwayDataRepository,
) : TimetableEditorRepository {
    override suspend fun getLines(): List<Line> = dataRepository.getLines()

    override suspend fun loadTimetableDraft(lineId: String): TimetableEditorDraft =
        dataRepository.loadTimetableDraft(lineId)

    override suspend fun searchStations(query: String, limit: Int): List<Station> =
        dataRepository.searchStations(query, limit)

    override suspend fun saveTimetableDraft(lineId: String, draft: TimetableEditorDraft): SaveTimetableResult =
        dataRepository.saveTimetableDraft(lineId, draft)
}
