package com.subwaybell.core.data.repository

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.subwaybell.core.data.db.SubwayBellDatabase
import com.subwaybell.core.data.json.ArchiveDataSource
import com.subwaybell.core.data.json.ArchiveServiceWindow
import com.subwaybell.core.data.json.ArchiveLine
import com.subwaybell.core.data.json.ArchiveRoutePreset
import com.subwaybell.core.data.json.ArchiveSettings
import com.subwaybell.core.data.json.ArchiveStation
import com.subwaybell.core.data.json.ArchiveStationGroup
import com.subwaybell.core.data.json.ArchiveTimetableProfile
import com.subwaybell.core.data.json.ArchiveTimetableSegment
import com.subwaybell.core.data.json.SubwayBellJsonCodec
import com.subwaybell.core.data.json.SubwayBellArchive
import com.subwaybell.core.domain.model.AlertMode
import com.subwaybell.core.domain.model.CalendarMode
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SubwayArchiveRepositoryTest {
    private lateinit var database: SubwayBellDatabase
    private lateinit var scope: CoroutineScope
    private lateinit var settingsFile: File

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, SubwayBellDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        settingsFile = context.preferencesDataStoreFile("archive_repository_test")
        settingsFile.delete()
    }

    @After
    fun tearDown() {
        scope.cancel()
        database.close()
        settingsFile.delete()
    }

    @Test
    fun importArchivePersistsDataAndSettings() = runBlocking {
        val settingsDataStore = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { settingsFile },
        )
        val settingsRepository = SettingsRepository(settingsDataStore)
        val dataRepository = SubwayDataRepository(database)
        val archiveRepository = SubwayArchiveRepository(dataRepository, settingsRepository)

        archiveRepository.importArchive(testArchive())

        val settings = settingsRepository.reminderSettings.first()
        assertEquals(2, settings.advanceStationCount)
        assertEquals(AlertMode.Sound, settings.transferAlertMode)
        assertEquals(CalendarMode.Weekend, settings.calendarMode)
        assertEquals(listOf("station-a", "station-b"), dataRepository.getLine("line-1")?.stations?.map { it.stationId })
        assertEquals(testArchive().dataSources, dataRepository.exportArchive("now", settings).dataSources)
        assertEquals(testArchive().serviceWindows, dataRepository.exportArchive("now", settings).serviceWindows)
    }

    @Test
    fun recoverPendingImportReplaysArchiveAndClearsMarker() = runBlocking {
        val settingsDataStore = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { settingsFile },
        )
        val settingsRepository = SettingsRepository(settingsDataStore)
        val dataRepository = SubwayDataRepository(database)
        val archiveRepository = SubwayArchiveRepository(dataRepository, settingsRepository)
        settingsRepository.markPendingArchiveImport(SubwayBellJsonCodec().encode(testArchive()))

        val recovered = archiveRepository.recoverPendingImportIfNeeded()

        assertTrue(recovered)
        assertEquals(null, settingsRepository.pendingArchiveImportJson.first())
        assertEquals(AlertMode.Sound, settingsRepository.reminderSettings.first().transferAlertMode)
        assertEquals(listOf("station-a", "station-b"), dataRepository.getLine("line-1")?.stations?.map { it.stationId })
    }

    @Test
    fun recoverPendingImportReturnsFalseWithoutMarker() = runBlocking {
        val settingsDataStore = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { settingsFile },
        )
        val settingsRepository = SettingsRepository(settingsDataStore)
        val dataRepository = SubwayDataRepository(database)
        val archiveRepository = SubwayArchiveRepository(dataRepository, settingsRepository)

        assertFalse(archiveRepository.recoverPendingImportIfNeeded())
    }

    private fun testArchive() = SubwayBellArchive(
        schemaVersion = 3,
        exportedAt = "2026-05-25T00:00:00+08:00",
        settings = ArchiveSettings(
            advanceStationCount = 2,
            transferAlertMode = "sound",
            destinationAlertMode = "vibrate",
            calendarMode = "weekend",
            locationTickSeconds = 15,
            enableTransferLocationCorrection = false,
            enableDestinationLocationCorrection = true,
        ),
        stationGroups = listOf(
            ArchiveStationGroup("group-a", "Station A", emptyList(), 39.0, 116.0, 250),
            ArchiveStationGroup("group-b", "Station B", emptyList(), 39.1, 116.1, 250),
        ),
        lines = listOf(
            ArchiveLine(
                lineId = "line-1",
                name = "Line 1",
                color = "#C23A30",
                stations = listOf(
                    ArchiveStation("station-a", "group-a", "Station A", emptyList(), 1),
                    ArchiveStation("station-b", "group-b", "Station B", emptyList(), 2),
                ),
            ),
        ),
        transferRelations = emptyList(),
        timetableProfiles = listOf(ArchiveTimetableProfile("workday", "Workday", "weekday", true)),
        timetableSegments = listOf(
            ArchiveTimetableSegment("seg-a-b", "line-1", "workday", "station-a", "station-b", "forward", 120),
        ),
        dataSources = listOf(
            ArchiveDataSource(
                sourceId = "source-1",
                operator = "北京地铁",
                url = "https://www.bjsubway.com/station/smcsj/",
                fetchedAt = "2026-05-28T00:00:00+08:00",
                contentHash = "sha256:test",
                notes = "首末车时间",
            ),
        ),
        serviceWindows = listOf(
            ArchiveServiceWindow(
                windowId = "window-1",
                lineId = "line-1",
                profileId = "workday",
                direction = "forward",
                stationId = "station-a",
                terminalStationId = "station-b",
                serviceKind = "full",
                firstTrain = "05:10",
                lastTrain = "23:10",
                sourceId = "source-1",
            ),
        ),
        routePresets = listOf(
            ArchiveRoutePreset("route-1", "Commute", "station-a", listOf("station-b"), "station-b", 1, 1),
        ),
    )
}
