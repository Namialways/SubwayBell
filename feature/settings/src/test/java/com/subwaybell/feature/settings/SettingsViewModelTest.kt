package com.subwaybell.feature.settings

import com.subwaybell.core.data.json.ArchiveSettings
import com.subwaybell.core.data.json.SubwayBellArchive
import com.subwaybell.core.data.json.SubwayBellJsonCodec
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
        val viewModel = SettingsViewModel(store, FakeSettingsArchiveStore())

        assertEquals(2, viewModel.state.value.settings.advanceStationCount)
    }

    @Test
    fun updatesAdvanceStationCountWithinValidRange() = runTest {
        val store = FakeSettingsStore(ReminderSettings.default())
        val viewModel = SettingsViewModel(store, FakeSettingsArchiveStore())

        viewModel.setAdvanceStationCount(0)

        assertEquals(1, store.settings.value.advanceStationCount)

        viewModel.setAdvanceStationCount(3)

        assertEquals(3, store.settings.value.advanceStationCount)
    }

    @Test
    fun updatesAlertModesCalendarAndCorrectionToggles() = runTest {
        val store = FakeSettingsStore(ReminderSettings.default())
        val viewModel = SettingsViewModel(store, FakeSettingsArchiveStore())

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

    @Test
    fun preparesArchiveExportJson() = runTest {
        val archiveStore = FakeSettingsArchiveStore(exportArchive = archiveFixture())
        val viewModel = SettingsViewModel(FakeSettingsStore(ReminderSettings.default()), archiveStore)

        viewModel.prepareArchiveExport()

        val pendingExport = viewModel.state.value.pendingExport
        checkNotNull(pendingExport)
        assertEquals(true, pendingExport.fileName.startsWith("subwaybell-"))
        assertEquals(true, pendingExport.json.contains("\"schemaVersion\""))
        assertEquals(true, archiveStore.lastExportedAt?.isNotBlank())
    }

    @Test
    fun importsArchiveJson() = runTest {
        val archiveStore = FakeSettingsArchiveStore()
        val archive = archiveFixture()
        val viewModel = SettingsViewModel(FakeSettingsStore(ReminderSettings.default()), archiveStore)

        viewModel.importArchiveJson(SubwayBellJsonCodec().encode(archive))

        assertEquals(archive, archiveStore.importedArchive)
        assertEquals("Import complete", viewModel.state.value.dataMessage)
    }

    private class FakeSettingsStore(initialSettings: ReminderSettings) : SettingsStore {
        val settings = MutableStateFlow(initialSettings)

        override val reminderSettings = settings

        override suspend fun updateReminderSettings(settings: ReminderSettings) {
            this.settings.value = settings
        }
    }

    private class FakeSettingsArchiveStore(
        private val exportArchive: SubwayBellArchive = archiveFixture(),
    ) : SettingsArchiveStore {
        var lastExportedAt: String? = null
        var importedArchive: SubwayBellArchive? = null

        override suspend fun exportArchive(exportedAt: String): SubwayBellArchive {
            lastExportedAt = exportedAt
            return exportArchive.copy(exportedAt = exportedAt)
        }

        override suspend fun importArchive(archive: SubwayBellArchive) {
            importedArchive = archive
        }
    }

    private companion object {
        fun archiveFixture() = SubwayBellArchive(
            schemaVersion = 2,
            exportedAt = "2026-05-26T00:00:00+08:00",
            settings = ArchiveSettings(
                advanceStationCount = 1,
                transferAlertMode = "vibrate",
                destinationAlertMode = "sound",
                calendarMode = "auto",
                locationTickSeconds = 15,
            ),
            stationGroups = emptyList(),
            lines = emptyList(),
            transferRelations = emptyList(),
            timetableProfiles = emptyList(),
            timetableSegments = emptyList(),
            directionOverrides = emptyList(),
            routePresets = emptyList(),
        )
    }
}
