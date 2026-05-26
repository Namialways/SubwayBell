package com.subwaybell.feature.editor

import androidx.lifecycle.SavedStateHandle
import com.subwaybell.core.data.repository.DeletionImpact
import com.subwaybell.core.data.repository.LineDraft
import com.subwaybell.core.data.repository.SaveLineResult
import com.subwaybell.core.domain.model.BranchType
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class LineEditorViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun loadsExistingLineIntoDraft() = runTest {
        val repository = FakeLineEditorRepository(
            lines = listOf(line("line-1", branchType = BranchType.Branch)),
        )
        val viewModel = LineEditorViewModel(
            savedStateHandle = SavedStateHandle(mapOf(LineEditorRouteArgs.LineId to "line-1")),
            repository = repository,
        )
        advanceUntilIdle()

        assertEquals("line-1", viewModel.state.value.lineId)
        assertEquals("line-1", viewModel.state.value.name)
        assertEquals(listOf("station-a", "station-b"), viewModel.state.value.nodes.map { it.stationId })
        assertEquals("station-a", viewModel.state.value.selectedNodeId)
        assertEquals(BranchType.Branch, viewModel.state.value.branchType)
        assertFalse(viewModel.state.value.isDirty)
    }

    @Test
    fun addRemoveAndReorderNodesPreserveSelection() = runTest {
        val repository = FakeLineEditorRepository(
            lines = listOf(line("line-1")),
        )
        val viewModel = LineEditorViewModel(
            savedStateHandle = SavedStateHandle(mapOf(LineEditorRouteArgs.LineId to "line-1")),
            repository = repository,
        )
        advanceUntilIdle()

        viewModel.selectNode("station-b")
        viewModel.addNode(station("station-c", lineId = "line-1", order = 3))
        viewModel.removeNode("station-a")
        viewModel.moveNode("station-c", 0)
        advanceUntilIdle()

        assertEquals("station-b", viewModel.state.value.selectedNodeId)
        assertEquals(listOf("station-c", "station-b"), viewModel.state.value.nodes.map { it.stationId })
    }

    @Test
    fun stationSearchAndGroupSearchUpdateSeparateResultLists() = runTest {
        val repository = FakeLineEditorRepository(
            stationSearchResults = listOf(
                station("station-central", lineId = "line-1", order = 1, name = "Central"),
            ),
            stationGroupSearchResults = listOf(
                stationGroup("group-central", displayName = "Central", aliases = listOf("Main")),
            ),
        )
        val viewModel = LineEditorViewModel(
            savedStateHandle = SavedStateHandle(),
            repository = repository,
        )
        advanceUntilIdle()

        viewModel.updateSearchQuery("Central")
        advanceUntilIdle()

        assertEquals(listOf("station-central"), viewModel.state.value.stationSearchResults.map { it.stationId })
        assertEquals(listOf("group-central"), viewModel.state.value.stationGroupSearchResults.map { it.stationGroupId })
    }

    @Test
    fun updatesSelectedNodeConfiguration() = runTest {
        val repository = FakeLineEditorRepository(
            lines = listOf(line("line-1")),
        )
        val viewModel = LineEditorViewModel(
            savedStateHandle = SavedStateHandle(mapOf(LineEditorRouteArgs.LineId to "line-1")),
            repository = repository,
        )
        advanceUntilIdle()

        viewModel.updateSelectedNodeName("太阳宫")
        viewModel.updateSelectedNodeStationGroupId("group-sun")
        viewModel.updateSelectedNodeRadius("320")
        viewModel.updateSelectedNodeCoordinates("39.972", "116.448")
        viewModel.updateSelectedNodeTransferStation(true)
        advanceUntilIdle()

        val node = viewModel.state.value.nodes.first { it.stationId == "station-a" }
        assertEquals("太阳宫", node.name)
        assertEquals("group-sun", node.stationGroupId)
        assertEquals(320, node.radiusMeters)
        assertEquals(39.972, node.latitude ?: 0.0, 0.001)
        assertEquals(116.448, node.longitude ?: 0.0, 0.001)
        assertTrue(node.isTransferStation)
        assertTrue(viewModel.state.value.isDirty)
    }

    @Test
    fun saveClearsDirtyFlagAndPersistsDraft() = runTest {
        val repository = FakeLineEditorRepository(
            lines = listOf(line("line-1")),
        )
        val viewModel = LineEditorViewModel(
            savedStateHandle = SavedStateHandle(mapOf(LineEditorRouteArgs.LineId to "line-1")),
            repository = repository,
        )
        advanceUntilIdle()

        viewModel.updateName("Metro Red")
        viewModel.addNode(station("station-c", lineId = "line-1", order = 3))
        viewModel.save()
        advanceUntilIdle()

        assertNull(viewModel.state.value.confirmation)
        assertFalse(viewModel.state.value.isDirty)
        assertEquals("Metro Red", repository.lastSavedDraft?.name)
        assertEquals(listOf("station-a", "station-b", "station-c"), repository.lastSavedDraft?.nodes?.map { it.stationId })
    }

    @Test
    fun branchTypeStaysReadOnlyWhileEditing() = runTest {
        val repository = FakeLineEditorRepository(
            lines = listOf(line("line-1", branchType = BranchType.Branch)),
        )
        val viewModel = LineEditorViewModel(
            savedStateHandle = SavedStateHandle(mapOf(LineEditorRouteArgs.LineId to "line-1")),
            repository = repository,
        )
        advanceUntilIdle()

        viewModel.updateName("Updated")
        viewModel.addNode(station("station-c", lineId = "line-1", order = 3))
        viewModel.removeNode("station-a")
        advanceUntilIdle()

        assertEquals(BranchType.Branch, viewModel.state.value.branchType)
    }

    @Test
    fun saveConfirmationStateSurfacesImpactAndCanBeConfirmed() = runTest {
        val impact = DeletionImpact(lineId = "line-1", stationIds = listOf("station-b"))
        val repository = FakeLineEditorRepository(lines = listOf(line("line-1")))
        repository.saveHandler = { _, confirmDeletion ->
            if (confirmDeletion) {
                SaveLineResult.Success(line("line-1"))
            } else {
                SaveLineResult.RequiresConfirmation(impact)
            }
        }
        val viewModel = LineEditorViewModel(
            savedStateHandle = SavedStateHandle(mapOf(LineEditorRouteArgs.LineId to "line-1")),
            repository = repository,
        )
        advanceUntilIdle()

        viewModel.removeNode("station-b")
        viewModel.save()
        advanceUntilIdle()

        assertEquals(impact, viewModel.state.value.confirmation?.impact)
        assertTrue(viewModel.state.value.isDirty)
        assertFalse(repository.lastSaveConfirmDeletion ?: true)

        viewModel.confirmPendingAction()
        advanceUntilIdle()

        assertTrue(repository.lastSaveConfirmDeletion == true)
        assertNull(viewModel.state.value.confirmation)
    }

    @Test
    fun dismissConfirmationKeepsUnsavedDraftDirty() = runTest {
        val impact = DeletionImpact(lineId = "line-1", stationIds = listOf("station-b"))
        val repository = FakeLineEditorRepository(lines = listOf(line("line-1")))
        repository.saveHandler = { _, _ -> SaveLineResult.RequiresConfirmation(impact) }
        val viewModel = LineEditorViewModel(
            savedStateHandle = SavedStateHandle(mapOf(LineEditorRouteArgs.LineId to "line-1")),
            repository = repository,
        )
        advanceUntilIdle()

        viewModel.removeNode("station-b")
        viewModel.save()
        advanceUntilIdle()

        viewModel.dismissConfirmation()
        advanceUntilIdle()

        assertNull(viewModel.state.value.confirmation)
        assertTrue(viewModel.state.value.isDirty)
    }

    @Test
    fun deleteConfirmationStateSurfacesImpactAndCanBeConfirmed() = runTest {
        val impact = DeletionImpact(lineId = "line-1", stationIds = listOf("station-a", "station-b"))
        val repository = FakeLineEditorRepository(lines = listOf(line("line-1")))
        repository.deleteHandler = { _, confirmDeletion ->
            if (confirmDeletion) {
                SaveLineResult.Success(line("line-1"))
            } else {
                SaveLineResult.RequiresConfirmation(impact)
            }
        }
        val viewModel = LineEditorViewModel(
            savedStateHandle = SavedStateHandle(mapOf(LineEditorRouteArgs.LineId to "line-1")),
            repository = repository,
        )
        advanceUntilIdle()

        viewModel.deleteLine()
        advanceUntilIdle()

        assertEquals(impact, viewModel.state.value.confirmation?.impact)
        assertEquals(LineEditorAction.Delete, viewModel.state.value.confirmation?.action)

        viewModel.confirmPendingAction()
        advanceUntilIdle()

        assertTrue(repository.lastDeleteConfirmDeletion == true)
        assertNull(viewModel.state.value.confirmation)
    }
}
