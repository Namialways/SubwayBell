package com.subwaybell.core.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.subwaybell.core.data.db.SubwayBellDatabase
import com.subwaybell.core.data.json.ArchiveDataSource
import com.subwaybell.core.data.json.ArchiveServiceWindow
import com.subwaybell.core.data.json.ArchiveLine
import com.subwaybell.core.data.json.ArchiveRoutePreset
import com.subwaybell.core.data.json.ArchiveSettings
import com.subwaybell.core.data.json.ArchiveDirectionOverride
import com.subwaybell.core.data.json.ArchiveStation
import com.subwaybell.core.data.json.ArchiveStationGroup
import com.subwaybell.core.data.json.ArchiveTimetableProfile
import com.subwaybell.core.data.json.ArchiveTimetableSegment
import com.subwaybell.core.data.json.SubwayBellJsonCodec
import com.subwaybell.core.data.json.SubwayBellArchive
import com.subwaybell.core.domain.model.ReminderSettings
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SubwayDataRepositoryTest {
    private lateinit var database: SubwayBellDatabase
    private lateinit var repository: SubwayDataRepository
    private val codec = SubwayBellJsonCodec()

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, SubwayBellDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = SubwayDataRepository(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun replaceWithArchiveStoresLinesRoutesAndExportShape() = runBlocking {
        repository.replaceWithArchive(testArchive())

        val line = repository.getLine("line-1")
        val route = repository.getRoutePreset("route-1")
        val exported = repository.exportArchive("2026-05-25T00:00:00+08:00", ReminderSettings.default())

        assertEquals(listOf("station-a", "station-b"), line?.stations?.map { it.stationId })
        assertEquals(listOf("station-b"), route?.transferStationIds)
        assertEquals(listOf("station-a", "station-b"), exported.lines.first().stations.map { it.stationId })
        assertEquals(testArchive().dataSources, exported.dataSources)
        assertEquals(testArchive().serviceWindows, exported.serviceWindows)
    }

    @Test
    fun replaceWithArchiveStoresDirectionOverridesAndExportsThem() = runBlocking {
        val archive = codec.decode(archiveJsonWithDirectionOverrides())

        repository.replaceWithArchive(archive)

        val overrides = database.subwayBellDao().getDirectionOverrides()
        assertEquals(listOf("override-1"), overrides.map { it.overrideId })

        val exported = repository.exportArchive("2026-05-25T00:00:00+08:00", ReminderSettings.default())
        assertEquals(1, exported.directionOverrides.size)
        assertEquals("override-1", exported.directionOverrides.first().overrideId)
        assertEquals("2026-05-25T00:00:00+08:00", exported.exportedAt)
    }

    @Test
    fun replaceWithInvalidArchiveFailsBeforeWriting() = runBlocking {
        val invalid = testArchive().copy(schemaVersion = 999)

        val result = runCatching { repository.replaceWithArchive(invalid) }

        assertTrue(result.isFailure)
        assertEquals(emptyList<Any>(), repository.getLines())
    }

    @Test
    fun saveRoutePresetValidatesAndPersists() = runBlocking {
        repository.replaceWithArchive(testArchive())

        val result = repository.saveRoutePreset(
            RoutePresetDraft(
                name = "Evening",
                startStationId = "station-b",
                endStationId = "station-a",
            ),
        )

        assertTrue(result is SaveRoutePresetResult.Success)
        val saved = (result as SaveRoutePresetResult.Success).routePreset
        assertEquals("Evening", repository.getRoutePreset(saved.routeId)?.name)
    }

    @Test
    fun saveInvalidRoutePresetDoesNotWrite() = runBlocking {
        repository.replaceWithArchive(testArchive())

        val result = repository.saveRoutePreset(
            RoutePresetDraft(
                name = "Broken",
                startStationId = "station-a",
                endStationId = "missing",
            ),
        )

        assertTrue(result is SaveRoutePresetResult.Failure)
        assertEquals(1, repository.getRoutePresets().size)
    }

    @Test
    fun deleteRoutePresetRemovesPreset() = runBlocking {
        repository.replaceWithArchive(testArchive())

        repository.deleteRoutePreset("route-1")

        assertEquals(null, repository.getRoutePreset("route-1"))
    }

    private fun testArchive() = SubwayBellArchive(
        schemaVersion = 3,
        exportedAt = "2026-05-25T00:00:00+08:00",
        settings = ArchiveSettings(
            advanceStationCount = 1,
            transferAlertMode = "vibrate",
            destinationAlertMode = "sound",
            calendarMode = "auto",
            locationTickSeconds = 15,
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
        directionOverrides = listOf(
            ArchiveDirectionOverride(
                overrideId = "override-1",
                lineId = "line-1",
                fromStationId = "station-a",
                toStationId = "station-b",
                selectedDirection = "forward",
                createdAtEpochMillis = 1,
                updatedAtEpochMillis = 2,
            ),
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

    private fun archiveJsonWithDirectionOverrides(): String {
        val encoded = codec.encode(testArchive())
        if (encoded.contains("\"directionOverrides\"")) return encoded

        return encoded.substringBeforeLast("}") +
            """,
  "directionOverrides": [
    {
      "overrideId": "override-1",
      "lineId": "line-1",
      "fromStationId": "station-a",
      "toStationId": "station-b",
      "selectedDirection": "forward",
      "createdAtEpochMillis": 1,
      "updatedAtEpochMillis": 2
    }
  ]
}"""
    }

}
