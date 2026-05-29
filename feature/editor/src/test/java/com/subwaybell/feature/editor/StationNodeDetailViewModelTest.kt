package com.subwaybell.feature.editor

import androidx.lifecycle.SavedStateHandle
import com.subwaybell.core.data.repository.TimetableEditorDraft
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class StationNodeDetailViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun loadsStationConfigurationAndRelatedTimetableSegments() = runTest {
        val line = line(
            lineId = "line-1",
            stations = listOf(
                station("station-a", lineId = "line-1", order = 1, name = "苹果园"),
                station("station-b", lineId = "line-1", order = 2, name = "古城"),
                station("station-c", lineId = "line-1", order = 3, name = "八角游乐园"),
            ),
        )
        val viewModel = StationNodeDetailViewModel(
            savedStateHandle = SavedStateHandle(
                mapOf(
                    StationNodeDetailRouteArgs.LineId to "line-1",
                    StationNodeDetailRouteArgs.StationId to "station-b",
                ),
            ),
            lineRepository = FakeLineEditorRepository(lines = listOf(line)),
            timetableRepository = FakeTimetableEditorRepository(
                lines = listOf(line),
                draftsByLine = mutableMapOf(
                    "line-1" to TimetableEditorDraft(
                        profiles = listOf(timetableProfileDraft()),
                        segments = listOf(
                            timetableSegmentDraft(segmentId = "seg-a-b", lineId = "line-1", fromStationId = "station-a", toStationId = "station-b"),
                            timetableSegmentDraft(segmentId = "seg-b-c", lineId = "line-1", fromStationId = "station-b", toStationId = "station-c"),
                        ),
                    ),
                ),
            ),
        )
        advanceUntilIdle()

        assertEquals("古城", viewModel.state.value.stationName)
        assertEquals(
            listOf("苹果园 -> 古城", "古城 -> 八角游乐园"),
            viewModel.state.value.relatedSegments.map { it.stationPairLabel(viewModel.state.value.timetableEditorState) },
        )
    }

    @Test
    fun updatingSegmentDurationMarksUserCalibrationAndSavesTimetable() = runTest {
        val line = line(
            lineId = "line-1",
            stations = listOf(
                station("station-a", lineId = "line-1", order = 1, name = "苹果园"),
                station("station-b", lineId = "line-1", order = 2, name = "古城"),
            ),
        )
        val timetableRepository = FakeTimetableEditorRepository(
            lines = listOf(line),
            draftsByLine = mutableMapOf(
                "line-1" to TimetableEditorDraft(
                    profiles = listOf(timetableProfileDraft()),
                    segments = listOf(
                        timetableSegmentDraft(segmentId = "seg-a-b", lineId = "line-1", fromStationId = "station-a", toStationId = "station-b"),
                    ),
                ),
            ),
        )
        val viewModel = StationNodeDetailViewModel(
            savedStateHandle = SavedStateHandle(
                mapOf(
                    StationNodeDetailRouteArgs.LineId to "line-1",
                    StationNodeDetailRouteArgs.StationId to "station-b",
                ),
            ),
            lineRepository = FakeLineEditorRepository(lines = listOf(line)),
            timetableRepository = timetableRepository,
        )
        advanceUntilIdle()

        viewModel.updateSegmentDuration("seg-a-b", "180")
        viewModel.saveTimetable()
        advanceUntilIdle()

        val segment = timetableRepository.lastSavedDraft?.segments?.single()
        assertEquals(180, segment?.durationSeconds)
        assertEquals("userCalibration", segment?.sourceType)
        assertEquals(true, segment?.isUserCalibrated)
    }

    @Test
    fun updatingAliasesSavesStationConfiguration() = runTest {
        val line = line(
            lineId = "line-1",
            stations = listOf(
                station("station-a", lineId = "line-1", order = 1, name = "苹果园"),
                station("station-b", lineId = "line-1", order = 2, name = "古城"),
            ),
        )
        val lineRepository = FakeLineEditorRepository(lines = listOf(line))
        val viewModel = StationNodeDetailViewModel(
            savedStateHandle = SavedStateHandle(
                mapOf(
                    StationNodeDetailRouteArgs.LineId to "line-1",
                    StationNodeDetailRouteArgs.StationId to "station-b",
                ),
            ),
            lineRepository = lineRepository,
            timetableRepository = FakeTimetableEditorRepository(lines = listOf(line)),
        )
        advanceUntilIdle()

        viewModel.updateStationAliases("古城站，gucheng")
        viewModel.saveStation()
        advanceUntilIdle()

        assertEquals(
            listOf("古城站", "gucheng"),
            lineRepository.lastSavedDraft?.nodes?.single { it.stationId == "station-b" }?.aliases,
        )
    }
}
