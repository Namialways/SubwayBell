package com.subwaybell.feature.editor

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.subwaybell.core.data.repository.TimetableRuleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class TimetableEditorScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun wideLayoutUsesSplitSurface() {
        composeRule.setContent {
            MaterialTheme {
                Box(Modifier.width(900.dp)) {
                    TimetableEditorContent(
                        state = TimetableEditorUiState(
                            isLoading = false,
                            lines = listOf(
                                timetableLine("line-1", name = "Line 1"),
                            ),
                            profiles = listOf(
                                TimetableEditorProfileUiState(
                                    profileId = "workday",
                                    name = "Weekday",
                                    ruleType = TimetableRuleType.Weekday,
                                    isDefault = true,
                                ),
                            ),
                            segments = listOf(
                                TimetableEditorSegmentUiState(
                                    segmentId = "seg-a-b",
                                    lineId = "line-1",
                                    profileId = "workday",
                                    fromStationId = "station-a",
                                    toStationId = "station-b",
                                    direction = "forward",
                                    durationSeconds = 120,
                                ),
                            ),
                            selectedLineId = "line-1",
                            selectedProfileId = "workday",
                            selectedSegmentId = "seg-a-b",
                        ),
                        callbacks = TimetableEditorCallbacks(),
                    )
                }
            }
        }

        composeRule.onNodeWithTag("timetable-editor-split").assertIsDisplayed()
    }

    @Test
    fun dirtyBackShowsConfirmationDialog() {
        var backCalled = false

        composeRule.setContent {
            MaterialTheme {
                TimetableEditorContent(
                    state = TimetableEditorUiState(
                        isLoading = false,
                        lines = listOf(timetableLine("line-1", name = "Line 1")),
                        profiles = listOf(
                            TimetableEditorProfileUiState(
                                profileId = "workday",
                                name = "Weekday",
                                ruleType = TimetableRuleType.Weekday,
                                isDefault = true,
                            ),
                        ),
                        segments = listOf(
                            TimetableEditorSegmentUiState(
                                segmentId = "seg-a-b",
                                lineId = "line-1",
                                profileId = "workday",
                                fromStationId = "station-a",
                                toStationId = "station-b",
                                direction = "forward",
                                durationSeconds = 120,
                            ),
                        ),
                        selectedLineId = "line-1",
                        selectedProfileId = "workday",
                        selectedSegmentId = "seg-a-b",
                        isDirty = true,
                    ),
                    callbacks = TimetableEditorCallbacks(
                        onBack = { backCalled = true },
                    ),
                )
            }
        }

        composeRule.onNodeWithTag("timetable-editor-back").performClick()
        composeRule.onNodeWithTag("timetable-editor-dirty-dialog").assertIsDisplayed()
        assertTrue(!backCalled)
    }

    @Test
    fun profileDropdownSwitchesSelectedProfile() {
        var requestedProfileId: String? = null

        composeRule.setContent {
            MaterialTheme {
                TimetableEditorContent(
                    state = TimetableEditorUiState(
                        isLoading = false,
                        lines = listOf(timetableLine("line-1", name = "Line 1")),
                        profiles = listOf(
                            TimetableEditorProfileUiState(
                                profileId = "workday",
                                name = "Weekday",
                                ruleType = TimetableRuleType.Weekday,
                                isDefault = true,
                            ),
                            TimetableEditorProfileUiState(
                                profileId = "weekend",
                                name = "Weekend",
                                ruleType = TimetableRuleType.Weekend,
                            ),
                        ),
                        segments = listOf(
                            TimetableEditorSegmentUiState(
                                segmentId = "seg-a-b",
                                lineId = "line-1",
                                profileId = "workday",
                                fromStationId = "station-a",
                                toStationId = "station-b",
                                direction = "forward",
                                durationSeconds = 120,
                            ),
                            TimetableEditorSegmentUiState(
                                segmentId = "seg-a-b-w",
                                lineId = "line-1",
                                profileId = "weekend",
                                fromStationId = "station-a",
                                toStationId = "station-b",
                                direction = "forward",
                                durationSeconds = 180,
                            ),
                        ),
                        selectedLineId = "line-1",
                        selectedProfileId = "workday",
                        selectedSegmentId = "seg-a-b",
                    ),
                    callbacks = TimetableEditorCallbacks(
                        onRequestProfileChange = { requestedProfileId = it },
                    ),
                )
            }
        }

        composeRule.onNodeWithTag("timetable-editor-profile-dropdown").performClick()
        composeRule.onNodeWithTag("timetable-editor-profile-option-weekend").performClick()

        assertEquals("weekend", requestedProfileId)
    }
}
