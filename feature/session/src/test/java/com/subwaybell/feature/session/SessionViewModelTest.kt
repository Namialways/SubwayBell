package com.subwaybell.feature.session

import androidx.lifecycle.SavedStateHandle
import com.subwaybell.core.alerts.AlertPlayer
import com.subwaybell.core.domain.model.AlertMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SessionViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun startsRequestedRouteWhenPermissionsAllowVisibleStart() = runTest(dispatcher) {
        val starter = FakeSessionServiceStarter()
        val controller = RouteSessionController(NoOpAlertPlayer)

        val viewModel = SessionViewModel(
            savedStateHandle = SavedStateHandle(mapOf(SessionRouteArgs.RouteId to "morning-commute")),
            controller = controller,
            permissionReader = FakePermissionReader(readyPermissions),
            serviceStarter = starter,
        )
        advanceUntilIdle()

        assertEquals("morning-commute", viewModel.state.value.requestedRouteId)
        assertEquals(listOf("morning-commute"), starter.startedRouteIds)
    }

    @Test
    fun doesNotStartRouteWhenBlockingPermissionsAreMissing() = runTest(dispatcher) {
        val starter = FakeSessionServiceStarter()

        val viewModel = SessionViewModel(
            savedStateHandle = SavedStateHandle(mapOf(SessionRouteArgs.RouteId to "morning-commute")),
            controller = RouteSessionController(NoOpAlertPlayer),
            permissionReader = FakePermissionReader(readyPermissions.copy(fineLocationGranted = false)),
            serviceStarter = starter,
        )
        advanceUntilIdle()

        assertEquals(emptyList<String>(), starter.startedRouteIds)
        assertEquals("Missing required permission", viewModel.state.value.message)
    }

    private class FakeSessionServiceStarter : SessionServiceStarter {
        val startedRouteIds = mutableListOf<String>()
        var stopCount = 0

        override fun start(routeId: String) {
            startedRouteIds += routeId
        }

        override fun stop() {
            stopCount += 1
        }
    }

    private class FakePermissionReader(
        private val status: SessionPermissionStatus,
    ) : SessionPermissionReader {
        override fun currentStatus(): SessionPermissionStatus = status
    }

    private object NoOpAlertPlayer : AlertPlayer {
        override fun playTransferAlert(mode: AlertMode) = Unit

        override fun playDestinationAlert(mode: AlertMode) = Unit

        override fun stop() = Unit
    }

    private companion object {
        val readyPermissions = SessionPermissionStatus(
            fineLocationGranted = true,
            backgroundLocationGranted = true,
            notificationsGranted = true,
            ignoringBatteryOptimizations = true,
        )
    }
}
