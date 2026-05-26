package com.subwaybell.feature.editor

import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class LineListViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun loadsLinesFromRepository() = runTest {
        val repository = FakeLineEditorRepository(
            lines = listOf(line("line-1"), line("line-2")),
        )
        val viewModel = LineListViewModel(repository)
        advanceUntilIdle()

        assertEquals(listOf("line-1", "line-2"), viewModel.state.value.lines.map { it.lineId })
        assertFalse(viewModel.state.value.isLoading)
        assertFalse(viewModel.state.value.isEmpty)
        assertNull(viewModel.state.value.errorMessage)
    }

    @Test
    fun deleteLineSurfacesConfirmationBeforeConfirmedDelete() = runTest {
        val repository = FakeLineEditorRepository(
            lines = listOf(line("line-1")),
        )
        val viewModel = LineListViewModel(repository)
        advanceUntilIdle()

        viewModel.deleteLine("line-1")
        advanceUntilIdle()

        assertEquals(LineEditorAction.Delete, viewModel.state.value.confirmation?.action)
        assertEquals("line-1", viewModel.state.value.confirmation?.impact?.lineId)
        assertEquals(listOf("station-a", "station-b"), viewModel.state.value.confirmation?.impact?.stationIds)
        assertNotNull(viewModel.state.value.lines.firstOrNull { it.lineId == "line-1" })

        viewModel.confirmPendingAction()
        advanceUntilIdle()

        assertEquals("line-1", repository.lastDeletedLineId)
        assertEquals(true, repository.lastDeleteConfirmDeletion)
        assertNull(viewModel.state.value.confirmation)
        assertFalse(viewModel.state.value.lines.any { it.lineId == "line-1" })
    }
}
