package com.subwaybell.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.subwaybell.core.data.json.SubwayBellJsonCodec
import com.subwaybell.core.domain.model.AlertMode
import com.subwaybell.core.domain.model.CalendarMode
import com.subwaybell.core.domain.model.ReminderSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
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
    private val archiveStore: SettingsArchiveStore,
) : ViewModel() {
    private val dispatcher = Dispatchers.Main.immediate
    private val codec = SubwayBellJsonCodec()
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

    fun prepareArchiveExport() {
        viewModelScope.launch(dispatcher) {
            mutableState.value = mutableState.value.copy(dataBusy = true, dataMessage = null)
            runCatching {
                val exportedAt = OffsetDateTime.now().toString()
                val archive = archiveStore.exportArchive(exportedAt)
                val fileTimestamp = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").format(OffsetDateTime.now())
                PendingArchiveExport(
                    json = codec.encode(archive),
                    fileName = "subwaybell-$fileTimestamp.json",
                )
            }.onSuccess { export ->
                mutableState.value = mutableState.value.copy(
                    dataBusy = false,
                    pendingExport = export,
                )
            }.onFailure { error ->
                mutableState.value = mutableState.value.copy(
                    dataBusy = false,
                    pendingExport = null,
                    dataMessage = "Export failed: ${error.message ?: "unknown error"}",
                )
            }
        }
    }

    fun importArchiveJson(rawJson: String) {
        viewModelScope.launch(dispatcher) {
            mutableState.value = mutableState.value.copy(dataBusy = true, dataMessage = null)
            runCatching {
                archiveStore.importArchive(codec.decode(rawJson))
            }.onSuccess {
                mutableState.value = mutableState.value.copy(
                    dataBusy = false,
                    dataMessage = "Import complete",
                )
            }.onFailure { error ->
                mutableState.value = mutableState.value.copy(
                    dataBusy = false,
                    dataMessage = "Import failed: ${error.message ?: "unknown error"}",
                )
            }
        }
    }

    fun finishArchiveExport(errorMessage: String?) {
        mutableState.value = mutableState.value.copy(
            pendingExport = null,
            dataMessage = if (errorMessage == null) "Export complete" else "Export failed: $errorMessage",
        )
    }

    fun cancelArchiveExport() {
        mutableState.value = mutableState.value.copy(pendingExport = null)
    }

    fun reportArchiveFileReadFailure(errorMessage: String) {
        mutableState.value = mutableState.value.copy(
            dataBusy = false,
            dataMessage = "Import failed: $errorMessage",
        )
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
    val dataBusy: Boolean = false,
    val pendingExport: PendingArchiveExport? = null,
    val dataMessage: String? = null,
)

data class PendingArchiveExport(
    val json: String,
    val fileName: String,
)
