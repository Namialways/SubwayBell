package com.subwaybell.feature.home

import com.subwaybell.core.data.repository.RoutePresetDraft
import com.subwaybell.core.data.repository.SaveRoutePresetResult
import com.subwaybell.core.domain.model.RoutePreset
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class HomeViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun loadsRoutePresetsAndSelectsLastUsedRoute() = runTest {
        val repository = FakeHomeRepository(
            routePresets = listOf(route("home-work"), route("home-gym")),
            lastUsedRouteId = "home-gym",
        )
        val viewModel = HomeViewModel(repository)
        advanceUntilIdle()

        val state = viewModel.state.value

        assertEquals(listOf("home-work", "home-gym"), state.routePresets.map { it.routeId })
        assertEquals("home-gym", state.selectedRouteId)
        assertTrue(state.canStart)
    }

    @Test
    fun changingSelectedPresetPersistsLastUsedRoute() = runTest {
        val repository = FakeHomeRepository(
            routePresets = listOf(route("home-work"), route("home-gym")),
            lastUsedRouteId = "home-work",
        )
        val viewModel = HomeViewModel(repository)
        advanceUntilIdle()

        viewModel.selectRoute("home-gym")
        advanceUntilIdle()

        assertEquals("home-gym", repository.lastUsedRouteId.value)
        assertEquals("home-gym", viewModel.state.value.selectedRouteId)
    }

    @Test
    fun startRouteRequiresValidSelectedPreset() = runTest {
        val repository = FakeHomeRepository(routePresets = emptyList(), lastUsedRouteId = null)
        val viewModel = HomeViewModel(repository)
        advanceUntilIdle()

        val result = viewModel.startSelectedRoute()

        assertEquals(HomeStartResult.NoRouteSelected, result)
        assertFalse(viewModel.state.value.canStart)
    }

    @Test
    fun delayedRouteLoadStillSelectsLastUsedRoute() = runTest {
        val routeGate = CompletableDeferred<Unit>()
        val repository = FakeHomeRepository(
            routePresets = listOf(route("home-work"), route("home-gym")),
            lastUsedRouteId = "home-gym",
            routeGate = routeGate,
        )
        val viewModel = HomeViewModel(repository)
        advanceUntilIdle()

        routeGate.complete(Unit)
        advanceUntilIdle()

        assertEquals("home-gym", viewModel.state.value.selectedRouteId)
    }

    private class FakeHomeRepository(
        private val routePresets: List<RoutePreset>,
        lastUsedRouteId: String?,
        private val routeGate: CompletableDeferred<Unit>? = null,
    ) : HomeRepository {
        override val lastUsedRouteId = MutableStateFlow(lastUsedRouteId)

        override suspend fun getRoutePresets(): List<RoutePreset> {
            routeGate?.await()
            return routePresets
        }

        override suspend fun getRoutePreset(routeId: String): RoutePreset? =
            routePresets.firstOrNull { it.routeId == routeId }

        override suspend fun getStations() = emptyList<com.subwaybell.core.domain.model.Station>()

        override suspend fun searchStations(query: String, limit: Int) = emptyList<com.subwaybell.core.domain.model.Station>()

        override suspend fun saveRoutePreset(draft: RoutePresetDraft): SaveRoutePresetResult =
            SaveRoutePresetResult.Success(routePresets.first())

        override suspend fun deleteRoutePreset(routeId: String) {
            // no-op for this test
        }

        override suspend fun updateLastUsedRouteId(routeId: String?) {
            lastUsedRouteId.value = routeId
        }
    }

    private fun route(routeId: String) = RoutePreset(
        routeId = routeId,
        name = routeId,
        startStationId = "$routeId-start",
        transferStationIds = emptyList(),
        endStationId = "$routeId-end",
        createdAtEpochMillis = 1,
        updatedAtEpochMillis = 1,
    )
}
