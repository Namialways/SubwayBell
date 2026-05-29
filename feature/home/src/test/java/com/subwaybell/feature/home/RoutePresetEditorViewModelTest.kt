package com.subwaybell.feature.home

import androidx.lifecycle.SavedStateHandle
import com.subwaybell.core.data.repository.RoutePresetDraft
import com.subwaybell.core.data.repository.SaveRoutePresetResult
import com.subwaybell.core.domain.model.Line
import com.subwaybell.core.domain.model.LayoutMode
import com.subwaybell.core.domain.model.RoutePreset
import com.subwaybell.core.domain.model.Station
import com.subwaybell.core.domain.model.TransferRelation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class RoutePresetEditorViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun loadsExistingRoutePresetForEditing() = runTest {
        val repository = FakeRoutePresetRepository(
            routePresets = sampleRoutePresets(),
            lastUsedRouteId = null,
        )
        val viewModel = RoutePresetEditorViewModel(
            savedStateHandle = SavedStateHandle(mapOf("routeId" to "home-work")),
            repository = repository,
        )
        advanceUntilIdle()

        assertEquals("home-work", viewModel.state.value.routeId)
        assertEquals("home-work", viewModel.state.value.name)
        assertEquals("station-b", viewModel.state.value.transferStationIds.single())
    }

    @Test
    fun loadsStationNamesForSelectedEndpoints() = runTest {
        val repository = FakeRoutePresetRepository(
            routePresets = sampleRoutePresets(),
            lastUsedRouteId = null,
        )
        val viewModel = RoutePresetEditorViewModel(
            savedStateHandle = SavedStateHandle(mapOf("routeId" to "home-work")),
            repository = repository,
        )
        advanceUntilIdle()

        assertEquals("苹果园", viewModel.state.value.stationLabel("station-a"))
        assertEquals("北京南站", viewModel.state.value.stationLabel("station-d"))
    }

    @Test
    fun unknownStationLabelDoesNotExposeStationId() = runTest {
        val repository = FakeRoutePresetRepository(
            routePresets = sampleRoutePresets(),
            lastUsedRouteId = null,
        )
        val viewModel = RoutePresetEditorViewModel(
            savedStateHandle = SavedStateHandle(),
            repository = repository,
        )
        advanceUntilIdle()

        assertEquals("未知站点", viewModel.state.value.stationLabel("station-secret"))
    }

    @Test
    fun savesValidRoutePresetAndUpdatesLastUsedRoute() = runTest {
        val repository = FakeRoutePresetRepository(
            routePresets = sampleRoutePresets(),
            lastUsedRouteId = null,
        )
        val viewModel = RoutePresetEditorViewModel(
            savedStateHandle = SavedStateHandle(),
            repository = repository,
        )
        advanceUntilIdle()

        viewModel.setName("Evening")
        viewModel.setStartStation("station-a")
        viewModel.addTransferStation("station-b")
        viewModel.setEndStation("station-d")
        viewModel.save()
        advanceUntilIdle()

        assertEquals("Evening", repository.routePresets.last().name)
        assertEquals("saved-route", repository.lastUsedRouteId.value)
    }

    @Test
    fun rejectsRoutePresetWhenDestinationMissing() = runTest {
        val repository = FakeRoutePresetRepository(
            routePresets = sampleRoutePresets(),
            lastUsedRouteId = null,
        )
        val viewModel = RoutePresetEditorViewModel(
            savedStateHandle = SavedStateHandle(),
            repository = repository,
        )
        advanceUntilIdle()

        viewModel.setName("Broken")
        viewModel.setStartStation("station-a")
        viewModel.save()
        advanceUntilIdle()

        assertEquals(0, repository.savedCount)
        assertEquals("Destination station is required", viewModel.state.value.errorMessage)
    }

    @Test
    fun rejectsDisconnectedRoutePreset() = runTest {
        val repository = FakeRoutePresetRepository(
            routePresets = sampleRoutePresets(),
            lastUsedRouteId = null,
        )
        val viewModel = RoutePresetEditorViewModel(
            savedStateHandle = SavedStateHandle(),
            repository = repository,
        )
        advanceUntilIdle()

        viewModel.setName("Broken")
        viewModel.setStartStation("station-a")
        viewModel.setEndStation("station-z")
        viewModel.save()
        advanceUntilIdle()

        assertEquals(0, repository.savedCount)
        assertEquals("Station station-z does not exist", viewModel.state.value.errorMessage)
    }

    @Test
    fun deletesExistingRoutePreset() = runTest {
        val repository = FakeRoutePresetRepository(
            routePresets = listOf(routePreset("home-work")),
            lastUsedRouteId = "home-work",
        )
        val viewModel = RoutePresetEditorViewModel(
            savedStateHandle = SavedStateHandle(mapOf("routeId" to "home-work")),
            repository = repository,
        )
        advanceUntilIdle()

        viewModel.delete()
        advanceUntilIdle()

        assertEquals(0, repository.routePresets.size)
    }

    private class FakeRoutePresetRepository(
        var routePresets: List<RoutePreset>,
        lastUsedRouteId: String?,
    ) : HomeRepository {
        override val lastUsedRouteId = MutableStateFlow(lastUsedRouteId)
        var savedCount = 0

        override suspend fun getRoutePresets(): List<RoutePreset> = routePresets

        override suspend fun getRoutePreset(routeId: String): RoutePreset? =
            routePresets.firstOrNull { it.routeId == routeId }

        override suspend fun getStations(): List<Station> = sampleStations()

        override suspend fun searchStations(query: String, limit: Int): List<Station> =
            sampleStations().filter { it.stationId.contains(query) }

        override suspend fun saveRoutePreset(draft: RoutePresetDraft): SaveRoutePresetResult {
            val startStationId = draft.startStationId
            val endStationId = draft.endStationId
            val result = when {
                startStationId == null -> SaveRoutePresetResult.Failure(listOf("Start station is required"))
                endStationId == null -> SaveRoutePresetResult.Failure(listOf("Destination station is required"))
                endStationId == "station-z" -> SaveRoutePresetResult.Failure(listOf("Station station-z does not exist"))
                else -> {
                    val route = routePreset("saved-route").copy(
                        name = draft.name,
                        startStationId = startStationId,
                        transferStationIds = draft.transferStationIds,
                        endStationId = endStationId,
                    )
                    routePresets = routePresets + route
                    SaveRoutePresetResult.Success(route)
                }
            }
            if (result is SaveRoutePresetResult.Success) {
                savedCount++
                lastUsedRouteId.value = result.routePreset.routeId
            }
            return result
        }

        override suspend fun deleteRoutePreset(routeId: String) {
            routePresets = routePresets.filterNot { it.routeId == routeId }
        }

        override suspend fun updateLastUsedRouteId(routeId: String?) {
            lastUsedRouteId.value = routeId
        }
    }

}
