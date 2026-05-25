package com.subwaybell.feature.settings

import com.subwaybell.core.domain.model.AlertMode
import com.subwaybell.core.domain.model.CalendarMode
import com.subwaybell.core.domain.model.ReminderSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SettingsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun loadsReminderSettings() = runTest {
        val store = FakeSettingsStore(ReminderSettings.default().copy(advanceStationCount = 2))
        val viewModel = SettingsViewModel(store)

        assertEquals(2, viewModel.state.value.settings.advanceStationCount)
    }

    @Test
    fun updatesAdvanceStationCountWithinValidRange() = runTest {
        val store = FakeSettingsStore(ReminderSettings.default())
        val viewModel = SettingsViewModel(store)

        viewModel.setAdvanceStationCount(0)

        assertEquals(1, store.settings.value.advanceStationCount)

        viewModel.setAdvanceStationCount(3)

        assertEquals(3, store.settings.value.advanceStationCount)
    }

    @Test
    fun updatesAlertModesCalendarAndCorrectionToggles() = runTest {
        val store = FakeSettingsStore(ReminderSettings.default())
        val viewModel = SettingsViewModel(store)

        viewModel.setTransferAlertMode(AlertMode.Sound)
        viewModel.setDestinationAlertMode(AlertMode.Vibrate)
        viewModel.setCalendarMode(CalendarMode.Weekend)
        viewModel.setTransferLocationCorrection(false)
        viewModel.setDestinationLocationCorrection(false)

        val settings = store.settings.value
        assertEquals(AlertMode.Sound, settings.transferAlertMode)
        assertEquals(AlertMode.Vibrate, settings.destinationAlertMode)
        assertEquals(CalendarMode.Weekend, settings.calendarMode)
        assertEquals(false, settings.enableTransferLocationCorrection)
        assertEquals(false, settings.enableDestinationLocationCorrection)
    }

    private class FakeSettingsStore(initialSettings: ReminderSettings) : SettingsStore {
        val settings = MutableStateFlow(initialSettings)

        override val reminderSettings = settings

        override suspend fun updateReminderSettings(settings: ReminderSettings) {
            this.settings.value = settings
        }
    }
}
