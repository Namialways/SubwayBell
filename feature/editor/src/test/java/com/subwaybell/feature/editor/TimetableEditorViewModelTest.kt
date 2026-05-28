package com.subwaybell.feature.editor

import androidx.lifecycle.SavedStateHandle
import com.subwaybell.core.data.repository.TimetableRuleType
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class TimetableEditorViewModelTest {
    @get:Rule
    val mainDispatcherRule = TimetableMainDispatcherRule()

    @Test
    fun loadsInitialLineAndDraftFromSavedState() = runTest {
        val repository = FakeTimetableEditorRepository(
            lines = listOf(
                timetableLine("line-1", name = "Line 1"),
                timetableLine("line-2", name = "Line 2"),
            ),
            draftsByLine = mutableMapOf(
                "line-1" to timetableDraft(),
                "line-2" to timetableDraft(
                    profiles = listOf(
                        timetableProfileDraft(profileId = "weekend", name = "Weekend", ruleType = TimetableRuleType.Weekend, isDefault = true),
                    ),
                    segments = listOf(
                        timetableSegmentDraft(
                            segmentId = "seg-2",
                            lineId = "line-2",
                            profileId = "weekend",
                            fromStationId = "station-a",
                            toStationId = "station-b",
                            durationSeconds = 180,
                        ),
                    ),
                ),
            ),
        )

        val viewModel = TimetableEditorViewModel(
            savedStateHandle = SavedStateHandle(mapOf(TimetableEditorRouteArgs.LineId to "line-1")),
            repository = repository,
        )
        advanceUntilIdle()

        assertEquals("line-1", viewModel.state.value.selectedLineId)
        assertEquals(listOf("line-1", "line-2"), viewModel.state.value.lines.map { it.lineId })
        assertEquals("workday", viewModel.state.value.selectedProfileId)
        assertEquals("seg-a-b", viewModel.state.value.selectedSegmentId)
        assertFalse(viewModel.state.value.isDirty)
        assertEquals("line-1", repository.lastLoadedLineId)
    }

    @Test
    fun loadsTheDefaultProfileFirstWhenDraftHasMultipleProfiles() = runTest {
        val repository = FakeTimetableEditorRepository(
            lines = listOf(timetableLine("line-1", name = "Line 1")),
            draftsByLine = mutableMapOf(
                "line-1" to timetableDraft(
                    profiles = listOf(
                        timetableProfileDraft(profileId = "workday", name = "Weekday", isDefault = false),
                        timetableProfileDraft(profileId = "weekend", name = "Weekend", ruleType = TimetableRuleType.Weekend, isDefault = true),
                    ),
                    segments = listOf(
                        timetableSegmentDraft(segmentId = "seg-workday", profileId = "workday"),
                        timetableSegmentDraft(segmentId = "seg-weekend", profileId = "weekend"),
                    ),
                ),
            ),
        )
        val viewModel = TimetableEditorViewModel(
            savedStateHandle = SavedStateHandle(mapOf(TimetableEditorRouteArgs.LineId to "line-1")),
            repository = repository,
        )
        advanceUntilIdle()

        assertEquals("weekend", viewModel.state.value.selectedProfileId)
        assertTrue(viewModel.state.value.selectedProfile?.isDefault == true)
        assertEquals("seg-weekend", viewModel.state.value.selectedSegmentId)
    }

    @Test
    fun switchingLinesWithUnsavedChangesRequiresConfirmation() = runTest {
        val repository = FakeTimetableEditorRepository(
            lines = listOf(
                timetableLine("line-1", name = "Line 1"),
                timetableLine("line-2", name = "Line 2"),
            ),
            draftsByLine = mutableMapOf(
                "line-1" to timetableDraft(),
                "line-2" to timetableDraft(
                    profiles = listOf(timetableProfileDraft(profileId = "weekend", name = "Weekend", ruleType = TimetableRuleType.Weekend)),
                    segments = listOf(timetableSegmentDraft(segmentId = "seg-2", lineId = "line-2", profileId = "weekend")),
                ),
            ),
        )

        val viewModel = TimetableEditorViewModel(
            savedStateHandle = SavedStateHandle(mapOf(TimetableEditorRouteArgs.LineId to "line-1")),
            repository = repository,
        )
        advanceUntilIdle()

        viewModel.updateSelectedProfileName("Changed")
        viewModel.requestLineChange("line-2")
        advanceUntilIdle()

        assertTrue(viewModel.state.value.isDirty)
        assertEquals("line-1", viewModel.state.value.selectedLineId)
        assertEquals("line-2", viewModel.state.value.pendingLineSwitch?.lineId)

        viewModel.confirmPendingLineSwitch()
        advanceUntilIdle()

        assertEquals("line-2", viewModel.state.value.selectedLineId)
        assertFalse(viewModel.state.value.isDirty)
        assertNull(viewModel.state.value.pendingLineSwitch)
        assertEquals("line-2", repository.lastLoadedLineId)
    }

    @Test
    fun savePersistsNormalizedDraftAndClearsDirtyState() = runTest {
        val repository = FakeTimetableEditorRepository(
            lines = listOf(timetableLine("line-1", name = "Line 1")),
            draftsByLine = mutableMapOf("line-1" to timetableDraft()),
        )

        val viewModel = TimetableEditorViewModel(
            savedStateHandle = SavedStateHandle(mapOf(TimetableEditorRouteArgs.LineId to "line-1")),
            repository = repository,
        )
        advanceUntilIdle()

        viewModel.updateSelectedProfileName("Weekday Peak")
        viewModel.save()
        advanceUntilIdle()

        assertFalse(viewModel.state.value.isDirty)
        assertNull(viewModel.state.value.errorMessage)
        assertEquals("line-1", repository.lastSavedLineId)
        assertEquals("Weekday Peak", repository.lastSavedDraft?.profiles?.single()?.name)
    }

    @Test
    fun changingSegmentDurationMarksItAsUserCalibrated() = runTest {
        val repository = FakeTimetableEditorRepository(
            lines = listOf(timetableLine("line-1", name = "Line 1")),
            draftsByLine = mutableMapOf(
                "line-1" to timetableDraft(
                    segments = listOf(
                        timetableSegmentDraft(
                            segmentId = "seg-a-b",
                            sourceType = "distanceEstimate",
                            isUserCalibrated = false,
                        ),
                    ),
                ),
            ),
        )

        val viewModel = TimetableEditorViewModel(
            savedStateHandle = SavedStateHandle(mapOf(TimetableEditorRouteArgs.LineId to "line-1")),
            repository = repository,
        )
        advanceUntilIdle()

        viewModel.updateSelectedSegmentDurationSeconds("210")
        viewModel.save()
        advanceUntilIdle()

        val segment = repository.lastSavedDraft?.segments?.single()
        assertEquals(210, segment?.durationSeconds)
        assertEquals("userCalibration", segment?.sourceType)
        assertEquals(true, segment?.isUserCalibrated)
    }

    @Test
    fun selectingAnotherProfileAsDefaultClearsThePreviousDefault() = runTest {
        val repository = FakeTimetableEditorRepository(
            lines = listOf(timetableLine("line-1", name = "Line 1")),
            draftsByLine = mutableMapOf(
                "line-1" to timetableDraft(
                    profiles = listOf(
                        timetableProfileDraft(profileId = "workday", name = "Weekday", isDefault = true),
                        timetableProfileDraft(profileId = "weekend", name = "Weekend", ruleType = TimetableRuleType.Weekend, isDefault = false),
                    ),
                    segments = listOf(
                        timetableSegmentDraft(segmentId = "seg-a-b", profileId = "workday"),
                        timetableSegmentDraft(segmentId = "seg-a-b-w", profileId = "weekend"),
                    ),
                ),
            ),
        )
        val viewModel = TimetableEditorViewModel(
            savedStateHandle = SavedStateHandle(mapOf(TimetableEditorRouteArgs.LineId to "line-1")),
            repository = repository,
        )
        advanceUntilIdle()

        viewModel.requestProfileChange("weekend")
        advanceUntilIdle()
        viewModel.toggleSelectedProfileDefault(true)
        advanceUntilIdle()

        val profiles = viewModel.state.value.profiles.associateBy { it.profileId }
        assertFalse(profiles.getValue("workday").isDefault)
        assertTrue(profiles.getValue("weekend").isDefault)
    }

    @Test
    fun changingSelectedSegmentEndpointShowsContinuityWarningBeforeApplying() = runTest {
        val repository = FakeTimetableEditorRepository(
            lines = listOf(timetableLine("line-1", name = "Line 1")),
            draftsByLine = mutableMapOf("line-1" to timetableDraft()),
        )

        val viewModel = TimetableEditorViewModel(
            savedStateHandle = SavedStateHandle(mapOf(TimetableEditorRouteArgs.LineId to "line-1")),
            repository = repository,
        )
        advanceUntilIdle()

        viewModel.updateSelectedSegmentFromStationId("station-z")
        advanceUntilIdle()

        assertEquals("station-a", viewModel.state.value.selectedSegment?.fromStationId)
        assertTrue(viewModel.state.value.continuityWarning != null)

        viewModel.confirmContinuityWarning()
        advanceUntilIdle()

        assertEquals("station-z", viewModel.state.value.selectedSegment?.fromStationId)
        assertNull(viewModel.state.value.continuityWarning)
    }

    @Test
    fun copyingSelectedProfileDuplicatesItsSegmentsAndSelectsTheCopy() = runTest {
        val repository = FakeTimetableEditorRepository(
            lines = listOf(timetableLine("line-1", name = "Line 1")),
            draftsByLine = mutableMapOf(
                "line-1" to timetableDraft(
                    profiles = listOf(
                        timetableProfileDraft(profileId = "workday", name = "Weekday", isDefault = true),
                    ),
                    segments = listOf(
                        timetableSegmentDraft(segmentId = "seg-a-b", profileId = "workday"),
                        timetableSegmentDraft(
                            segmentId = "seg-b-c",
                            profileId = "workday",
                            fromStationId = "station-b",
                            toStationId = "station-c",
                        ),
                    ),
                ),
            ),
        )

        val viewModel = TimetableEditorViewModel(
            savedStateHandle = SavedStateHandle(mapOf(TimetableEditorRouteArgs.LineId to "line-1")),
            repository = repository,
        )
        advanceUntilIdle()

        viewModel.copySelectedProfile()
        advanceUntilIdle()

        assertEquals(2, viewModel.state.value.profiles.size)
        assertTrue(viewModel.state.value.selectedProfileId?.startsWith("profile-") == true)
        assertEquals(4, viewModel.state.value.segments.size)
        assertTrue(viewModel.state.value.segments.any { it.profileId == viewModel.state.value.selectedProfileId })
    }

    @Test
    fun deletingSelectedProfileRemovesItsSegmentsAndSelectsAnotherProfile() = runTest {
        val repository = FakeTimetableEditorRepository(
            lines = listOf(timetableLine("line-1", name = "Line 1")),
            draftsByLine = mutableMapOf(
                "line-1" to timetableDraft(
                    profiles = listOf(
                        timetableProfileDraft(profileId = "workday", name = "Weekday", isDefault = true),
                        timetableProfileDraft(profileId = "weekend", name = "Weekend", ruleType = TimetableRuleType.Weekend, isDefault = false),
                    ),
                    segments = listOf(
                        timetableSegmentDraft(segmentId = "seg-a-b", profileId = "workday"),
                        timetableSegmentDraft(segmentId = "seg-b-c", profileId = "workday", fromStationId = "station-b", toStationId = "station-c"),
                        timetableSegmentDraft(segmentId = "seg-a-b-w", profileId = "weekend"),
                        timetableSegmentDraft(segmentId = "seg-b-c-w", profileId = "weekend", fromStationId = "station-b", toStationId = "station-c"),
                    ),
                ),
            ),
        )

        val viewModel = TimetableEditorViewModel(
            savedStateHandle = SavedStateHandle(mapOf(TimetableEditorRouteArgs.LineId to "line-1")),
            repository = repository,
        )
        advanceUntilIdle()

        viewModel.requestProfileChange("weekend")
        advanceUntilIdle()
        viewModel.deleteSelectedProfile()
        advanceUntilIdle()

        assertEquals(listOf("workday"), viewModel.state.value.profiles.map { it.profileId })
        assertEquals(listOf("workday"), viewModel.state.value.segments.map { it.profileId }.distinct())
        assertEquals("workday", viewModel.state.value.selectedProfileId)
    }

    @Test
    fun deletingTheDefaultProfilePromotesAnotherProfileToDefault() = runTest {
        val repository = FakeTimetableEditorRepository(
            lines = listOf(timetableLine("line-1", name = "Line 1")),
            draftsByLine = mutableMapOf(
                "line-1" to timetableDraft(
                    profiles = listOf(
                        timetableProfileDraft(profileId = "workday", name = "Weekday", isDefault = true),
                        timetableProfileDraft(profileId = "weekend", name = "Weekend", ruleType = TimetableRuleType.Weekend, isDefault = false),
                    ),
                    segments = listOf(
                        timetableSegmentDraft(segmentId = "seg-a-b", profileId = "workday"),
                        timetableSegmentDraft(segmentId = "seg-a-b-w", profileId = "weekend"),
                    ),
                ),
            ),
        )
        val viewModel = TimetableEditorViewModel(
            savedStateHandle = SavedStateHandle(mapOf(TimetableEditorRouteArgs.LineId to "line-1")),
            repository = repository,
        )
        advanceUntilIdle()

        viewModel.deleteSelectedProfile()
        advanceUntilIdle()

        val profiles = viewModel.state.value.profiles.associateBy { it.profileId }
        assertEquals(listOf("weekend"), viewModel.state.value.profiles.map { it.profileId })
        assertTrue(profiles.getValue("weekend").isDefault)
        assertEquals("weekend", viewModel.state.value.selectedProfileId)
    }

    @Test
    fun addingSegmentTargetsSelectedProfileAndSelectionFollowsNewSegment() = runTest {
        val repository = FakeTimetableEditorRepository(
            lines = listOf(timetableLine("line-1", name = "Line 1")),
            draftsByLine = mutableMapOf(
                "line-1" to timetableDraft(
                    profiles = listOf(
                        timetableProfileDraft(profileId = "workday", name = "Weekday", isDefault = true),
                        timetableProfileDraft(profileId = "weekend", name = "Weekend", ruleType = TimetableRuleType.Weekend),
                    ),
                    segments = listOf(
                        timetableSegmentDraft(segmentId = "seg-a-b", profileId = "workday"),
                        timetableSegmentDraft(segmentId = "seg-b-c", profileId = "workday", fromStationId = "station-b", toStationId = "station-c"),
                        timetableSegmentDraft(segmentId = "seg-a-b-w", profileId = "weekend"),
                    ),
                ),
            ),
        )

        val viewModel = TimetableEditorViewModel(
            savedStateHandle = SavedStateHandle(mapOf(TimetableEditorRouteArgs.LineId to "line-1")),
            repository = repository,
        )
        advanceUntilIdle()

        viewModel.requestProfileChange("weekend")
        advanceUntilIdle()
        viewModel.addSegment()
        advanceUntilIdle()

        assertEquals("weekend", viewModel.state.value.selectedProfileId)
        assertEquals(2, viewModel.state.value.segments.count { it.profileId == "weekend" })
        assertTrue(viewModel.state.value.selectedSegment?.profileId == "weekend")
    }

    @Test
    fun insertingSegmentBeforeSelectedSegmentCopiesCurrentDataAndKeepsItInOrder() = runTest {
        val repository = FakeTimetableEditorRepository(
            lines = listOf(timetableLine("line-1", name = "Line 1")),
            draftsByLine = mutableMapOf(
                "line-1" to timetableDraft(
                    profiles = listOf(
                        timetableProfileDraft(profileId = "workday", name = "Weekday", isDefault = true),
                    ),
                    segments = listOf(
                        timetableSegmentDraft(segmentId = "seg-a-b", profileId = "workday"),
                        timetableSegmentDraft(segmentId = "seg-b-c", profileId = "workday", fromStationId = "station-b", toStationId = "station-c"),
                    ),
                ),
            ),
        )

        val viewModel = TimetableEditorViewModel(
            savedStateHandle = SavedStateHandle(mapOf(TimetableEditorRouteArgs.LineId to "line-1")),
            repository = repository,
        )
        advanceUntilIdle()

        viewModel.selectSegment("seg-b-c")
        viewModel.insertSegmentBefore()
        advanceUntilIdle()

        val profileSegments = viewModel.state.value.segments.filter { it.profileId == "workday" }
        assertEquals(3, profileSegments.size)
        assertEquals("station-b", profileSegments[1].fromStationId)
        assertEquals("station-c", profileSegments[1].toStationId)
        assertTrue(profileSegments[1].segmentId != "seg-b-c")
    }
}
