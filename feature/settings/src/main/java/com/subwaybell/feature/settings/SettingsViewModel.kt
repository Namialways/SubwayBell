package com.subwaybell.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.subwaybell.core.domain.model.AlertMode
import com.subwaybell.core.domain.model.CalendarMode
import com.subwaybell.core.domain.model.ReminderSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsStore: SettingsStore,
) : ViewModel() {
    private val dispatcher = Dispatchers.Main.immediate
    private val mutableState = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = mutableState.asStateFlow()

    init {
        viewModelScope.launch(dispatcher) {
            settingsStore.reminderSettings.collectLatest { settings ->
                mutableState.value = mutableState.value.copy(settings = settings)
            }
        }
    }

    fun setAdvanceStationCount(count: Int) {
        update { copy(advanceStationCount = count.coerceAtLeast(1)) }
    }

    fun setTransferAlertMode(mode: AlertMode) {
        update { copy(transferAlertMode = mode) }
    }

    fun setDestinationAlertMode(mode: AlertMode) {
        update { copy(destinationAlertMode = mode) }
    }

    fun setCalendarMode(mode: CalendarMode) {
        update { copy(calendarMode = mode) }
    }

    fun setTransferLocationCorrection(enabled: Boolean) {
        update { copy(enableTransferLocationCorrection = enabled) }
    }

    fun setDestinationLocationCorrection(enabled: Boolean) {
        update { copy(enableDestinationLocationCorrection = enabled) }
    }

    private fun update(transform: ReminderSettings.() -> ReminderSettings) {
        viewModelScope.launch(dispatcher) {
            val next = mutableState.value.settings.transform()
            settingsStore.updateReminderSettings(next)
            mutableState.value = mutableState.value.copy(settings = next)
        }
    }
}

data class SettingsUiState(
    val settings: ReminderSettings = ReminderSettings.default(),
)
