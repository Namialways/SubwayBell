package com.subwaybell.feature.home

import com.subwaybell.core.data.repository.RoutePresetDraft
import com.subwaybell.core.data.repository.SaveRoutePresetResult
import com.subwaybell.core.domain.model.RoutePreset
import com.subwaybell.core.domain.model.Station
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class RoutePresetListViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun loadsRoutePresetsAndSelectedRoute() = runTest {
        val repository = FakeRoutePresetRepository(
            routePresets = listOf(routePreset("home-work"), routePreset("home-gym")),
            lastUsedRouteId = "home-gym",
        )
        val viewModel = RoutePresetListViewModel(repository)
        advanceUntilIdle()

        assertEquals(listOf("home-work", "home-gym"), viewModel.state.value.routePresets.map { it.routeId })
        assertEquals("home-gym", viewModel.state.value.selectedRouteId)
    }

    @Test
    fun loadsStationNamesForRouteDisplay() = runTest {
        val repository = FakeRoutePresetRepository(
            routePresets = sampleRoutePresets(),
            lastUsedRouteId = "home-work",
        )
        val viewModel = RoutePresetListViewModel(repository)
        advanceUntilIdle()

        assertEquals("苹果园 -> 西直门 -> 北京南站", viewModel.state.value.routePresets.single().stationPathLabel(viewModel.state.value.stationNamesById))
    }

    @Test
    fun selectingRoutePersistsLastUsedRoute() = runTest {
        val repository = FakeRoutePresetRepository(
            routePresets = listOf(routePreset("home-work"), routePreset("home-gym")),
            lastUsedRouteId = "home-work",
        )
        val viewModel = RoutePresetListViewModel(repository)
        advanceUntilIdle()

        viewModel.selectRoute("home-gym")
        advanceUntilIdle()

        assertEquals("home-gym", repository.lastUsedRouteId.value)
        assertEquals("home-gym", viewModel.state.value.selectedRouteId)
    }

    @Test
    fun deletingSelectedRouteFallsBackToRemainingRoute() = runTest {
        val repository = FakeRoutePresetRepository(
            routePresets = listOf(routePreset("home-work"), routePreset("home-gym")),
            lastUsedRouteId = "home-gym",
        )
        val viewModel = RoutePresetListViewModel(repository)
        advanceUntilIdle()

        viewModel.deleteRoute("home-gym")
        advanceUntilIdle()

        assertEquals(listOf("home-work"), viewModel.state.value.routePresets.map { it.routeId })
        assertEquals("home-work", viewModel.state.value.selectedRouteId)
    }

    private class FakeRoutePresetRepository(
        private var routePresets: List<RoutePreset>,
        lastUsedRouteId: String?,
    ) : HomeRepository {
        override val lastUsedRouteId = MutableStateFlow(lastUsedRouteId)

        override suspend fun getRoutePresets(): List<RoutePreset> = routePresets

        override suspend fun getRoutePreset(routeId: String): RoutePreset? =
            routePresets.firstOrNull { it.routeId == routeId }

        override suspend fun getStations(): List<Station> = sampleStations()

        override suspend fun searchStations(query: String, limit: Int): List<Station> = emptyList()

        override suspend fun saveRoutePreset(draft: RoutePresetDraft): SaveRoutePresetResult {
            val route = routePreset(
                draft.routeId ?: "saved-route",
            ).copy(
                name = draft.name,
                startStationId = draft.startStationId.orEmpty(),
                transferStationIds = draft.transferStationIds,
                endStationId = draft.endStationId.orEmpty(),
            )
            routePresets = routePresets + route
            return SaveRoutePresetResult.Success(route)
        }

        override suspend fun deleteRoutePreset(routeId: String) {
            routePresets = routePresets.filterNot { it.routeId == routeId }
        }

        override suspend fun updateLastUsedRouteId(routeId: String?) {
            lastUsedRouteId.value = routeId
        }
    }

}
