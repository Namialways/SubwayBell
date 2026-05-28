package com.subwaybell.feature.editor

import com.subwaybell.core.data.repository.SaveTimetableResult
import com.subwaybell.core.data.repository.TimetableEditorDraft
import com.subwaybell.core.data.repository.TimetableProfileDraft
import com.subwaybell.core.data.repository.TimetableRuleType
import com.subwaybell.core.data.repository.TimetableSegmentDraft
import com.subwaybell.core.domain.model.Line
import com.subwaybell.core.domain.model.Station
import com.subwaybell.core.domain.model.TimetableProfile
import com.subwaybell.core.domain.model.TimetableRuleType as DomainTimetableRuleType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

@OptIn(ExperimentalCoroutinesApi::class)
class TimetableMainDispatcherRule(
    val dispatcher: TestDispatcher = StandardTestDispatcher(),
) : TestWatcher() {
    override fun starting(description: Description) {
        Dispatchers.setMain(dispatcher)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}

class FakeTimetableEditorRepository(
    private var lines: List<Line> = emptyList(),
    private val draftsByLine: MutableMap<String, TimetableEditorDraft> = mutableMapOf(),
    private val stationSearchResults: List<Station> = emptyList(),
) : TimetableEditorRepository {
    var lastLoadedLineId: String? = null
    var lastSavedLineId: String? = null
    var lastSavedDraft: TimetableEditorDraft? = null
    var saveHandler: suspend (String, TimetableEditorDraft) -> SaveTimetableResult = { lineId, draft ->
        draftsByLine[lineId] = draft
        SaveTimetableResult.Success(draft)
    }

    override suspend fun getLines(): List<Line> = lines

    override suspend fun loadTimetableDraft(lineId: String): TimetableEditorDraft {
        lastLoadedLineId = lineId
        return draftsByLine[lineId] ?: TimetableEditorDraft()
    }

    override suspend fun searchStations(query: String, limit: Int): List<Station> =
        stationSearchResults.filter { station ->
            station.stationId.contains(query, ignoreCase = true) ||
                station.name.contains(query, ignoreCase = true) ||
                station.aliases.any { alias -> alias.contains(query, ignoreCase = true) }
        }.take(limit)

    override suspend fun saveTimetableDraft(lineId: String, draft: TimetableEditorDraft): SaveTimetableResult {
        lastSavedLineId = lineId
        lastSavedDraft = draft
        val result = saveHandler(lineId, draft)
        if (result is SaveTimetableResult.Success) {
            draftsByLine[lineId] = result.draft
        }
        return result
    }
}

fun timetableLine(
    lineId: String,
    name: String = lineId,
    stations: List<Station> = listOf(
        timetableStation("station-a", lineId = lineId, order = 1),
        timetableStation("station-b", lineId = lineId, order = 2),
        timetableStation("station-c", lineId = lineId, order = 3),
    ),
) = line(
    lineId = lineId,
    name = name,
    stations = stations,
)

fun timetableStation(
    stationId: String,
    lineId: String,
    order: Int,
    name: String = stationId,
) = station(
    stationId = stationId,
    lineId = lineId,
    order = order,
    name = name,
)

fun timetableDraft(
    profiles: List<TimetableProfileDraft> = listOf(
        timetableProfileDraft(),
    ),
    segments: List<TimetableSegmentDraft> = listOf(
        timetableSegmentDraft(segmentId = "seg-a-b"),
        timetableSegmentDraft(segmentId = "seg-b-c", fromStationId = "station-b", toStationId = "station-c"),
    ),
) = TimetableEditorDraft(
    profiles = profiles,
    segments = segments,
)

fun timetableProfileDraft(
    profileId: String = "workday",
    name: String = "Weekday",
    ruleType: TimetableRuleType = TimetableRuleType.Weekday,
    isDefault: Boolean = true,
) = TimetableProfileDraft(
    profileId = profileId,
    name = name,
    ruleType = ruleType,
    isDefault = isDefault,
)

fun timetableSegmentDraft(
    segmentId: String = "seg-a-b",
    lineId: String = "line-1",
    profileId: String = "workday",
    fromStationId: String = "station-a",
    toStationId: String = "station-b",
    direction: String = "forward",
    durationSeconds: Int = 120,
    sourceType: String = "unknown",
    isUserCalibrated: Boolean = false,
) = TimetableSegmentDraft(
    segmentId = segmentId,
    lineId = lineId,
    profileId = profileId,
    fromStationId = fromStationId,
    toStationId = toStationId,
    direction = direction,
    durationSeconds = durationSeconds,
    sourceType = sourceType,
    isUserCalibrated = isUserCalibrated,
)

fun timetableProfiles(vararg profileIds: String): List<TimetableProfile> =
    profileIds.mapIndexed { index, profileId ->
        TimetableProfile(
            profileId = profileId,
            name = profileId,
            ruleType = if (profileId == "weekend") DomainTimetableRuleType.Weekend else DomainTimetableRuleType.Weekday,
            isDefault = index == 0,
        )
    }
