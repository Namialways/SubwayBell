package com.subwaybell.core.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.subwaybell.core.domain.model.AlertMode
import com.subwaybell.core.domain.model.CalendarMode
import com.subwaybell.core.domain.model.ReminderSettings
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsRepositoryTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun persistsReminderSettingsAcrossRepositoryInstances() = runTest {
        val file = temporaryFolder.newFile("settings.preferences_pb")
        val store = dataStore(file, backgroundScope)
        val repository = SettingsRepository(store)
        val customSettings = ReminderSettings(
            advanceStationCount = 2,
            transferAlertMode = AlertMode.Sound,
            destinationAlertMode = AlertMode.Vibrate,
            enableTransferLocationCorrection = false,
            enableDestinationLocationCorrection = true,
            calendarMode = CalendarMode.Holiday,
            locationTickSeconds = 20,
        )

        repository.updateReminderSettings(customSettings)
        val newRepository = SettingsRepository(store)

        assertEquals(customSettings, newRepository.reminderSettings.first())
    }

    @Test
    fun persistsLastUsedRouteAndManualCalendarOverride() = runTest {
        val store = dataStore(temporaryFolder.newFile("other.preferences_pb"), backgroundScope)
        val repository = SettingsRepository(store)

        repository.updateLastUsedRouteId("home-work")
        repository.updateManualCalendarOverride(CalendarMode.Weekend)

        assertEquals("home-work", repository.lastUsedRouteId.first())
        assertEquals(CalendarMode.Weekend, repository.manualCalendarOverride.first())
    }

    @Test
    fun persistsAndClearsPendingArchiveImportJson() = runTest {
        val store = dataStore(temporaryFolder.newFile("pending_archive.preferences_pb"), backgroundScope)
        val repository = SettingsRepository(store)

        repository.markPendingArchiveImport("{\"schemaVersion\":2}")
        assertEquals("{\"schemaVersion\":2}", repository.pendingArchiveImportJson.first())

        repository.clearPendingArchiveImport()
        assertEquals(null, repository.pendingArchiveImportJson.first())
    }

    @Test
    fun persistsAndClearsInstalledDefaultArchiveHash() = runTest {
        val store = dataStore(temporaryFolder.newFile("default_archive.preferences_pb"), backgroundScope)
        val repository = SettingsRepository(store)

        repository.markDefaultArchiveInstalled("sha256:test")
        assertEquals("sha256:test", repository.installedDefaultArchiveHash.first())

        repository.clearDefaultArchiveInstalled()
        assertEquals(null, repository.installedDefaultArchiveHash.first())
    }

    private fun dataStore(file: File, scope: CoroutineScope): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(scope = scope, produceFile = { file })
}
