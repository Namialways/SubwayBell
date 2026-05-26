package com.subwaybell.feature.editor

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.subwaybell.core.domain.model.BranchType
import com.subwaybell.core.domain.model.LayoutMode
import com.subwaybell.core.domain.model.Line
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class LineEditorScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun lineListShowsCreateOpenDeleteActions() {
        val opened = mutableListOf<String>()
        val deleted = mutableListOf<String>()
        var createClicked = false

        composeRule.setContent {
            MaterialTheme {
                LineListContent(
                    state = LineListUiState(
                        isLoading = false,
                        lines = listOf(
                            Line(
                                lineId = "line-10",
                                name = "10号线",
                                color = "#1F7A4D",
                                isLoop = false,
                                branchType = BranchType.None,
                                stations = emptyList(),
                                layoutMode = LayoutMode.Horizontal,
                            ),
                        ),
                    ),
                    callbacks = LineListCallbacks(
                        onCreateLine = { createClicked = true },
                        onOpenLine = { opened += it },
                        onDeleteLine = { deleted += it },
                    ),
                )
            }
        }

        composeRule.onNodeWithTag("line-list-create").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("line-list-open-line-10").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("line-list-delete-line-10").assertIsDisplayed().performClick()

        assertTrue(createClicked)
        assertEquals(listOf("line-10"), opened)
        assertEquals(listOf("line-10"), deleted)
    }

    @Test
    fun newLineDraftDoesNotRenderFakeLineId() {
        composeRule.setContent {
            MaterialTheme {
                LineEditorContent(
                    state = LineEditorUiState(isLoading = false),
                    callbacks = LineEditorCallbacks(),
                )
            }
        }

        composeRule.onNodeWithTag("line-editor-title").assertTextContains("新建线路")
        composeRule.onAllNodesWithText("new").assertCountEquals(0)
    }

    @Test
    fun nodeDetailStaysVisibleOnSamePageWhenSwitchingNodes() {
        composeRule.setContent {
            MaterialTheme {
                var state by remember {
                    mutableStateOf(
                        LineEditorUiState(
                            lineId = "line-10",
                            name = "10号线",
                            branchType = BranchType.None,
                            nodes = listOf(
                                LineEditorNodeUiState(
                                    nodeId = "station-a",
                                    stationId = "station-a",
                                    stationGroupId = "group-a",
                                    name = "太阳宫",
                                    order = 1,
                                ),
                                LineEditorNodeUiState(
                                    nodeId = "station-b",
                                    stationId = "station-b",
                                    stationGroupId = "group-b",
                                    name = "芍药居",
                                    order = 2,
                                ),
                            ),
                            selectedNodeId = "station-a",
                            isLoading = false,
                        ),
                    )
                }
                LineEditorContent(
                    state = state,
                    callbacks = LineEditorCallbacks(
                        onSelectNode = { selected ->
                            state = state.copy(selectedNodeId = selected)
                        },
                    ),
                )
            }
        }

        composeRule.onNodeWithTag("line-editor-node-detail").assertIsDisplayed()
        composeRule.onNodeWithText("太阳宫").assertIsDisplayed()

        composeRule.onNodeWithTag("line-editor-node-station-b").performClick()

        composeRule.onNodeWithTag("line-editor-node-detail").assertIsDisplayed()
        composeRule.onNodeWithText("芍药居").assertIsDisplayed()
    }

    @Test
    fun dirtyBackShowsConfirmationBeforeLeaving() {
        var backCalled = false

        composeRule.setContent {
            MaterialTheme {
                LineEditorContent(
                    state = LineEditorUiState(
                        lineId = "line-10",
                        name = "10号线",
                        isLoading = false,
                        isDirty = true,
                    ),
                    callbacks = LineEditorCallbacks(
                        onBack = { backCalled = true },
                    ),
                )
            }
        }

        composeRule.onNodeWithTag("line-editor-back").performClick()

        composeRule.onNodeWithTag("line-editor-dirty-dialog").assertIsDisplayed()
        assertFalse(backCalled)

        composeRule.onNodeWithTag("line-editor-discard").performClick()

        assertTrue(backCalled)
    }
}
