package com.subwaybell.core.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.subwaybell.core.data.db.SubwayBellDatabase
import com.subwaybell.core.data.db.entity.DirectionOverrideEntity
import com.subwaybell.core.data.db.entity.LineEntity
import com.subwaybell.core.data.db.entity.RoutePresetEntity
import com.subwaybell.core.data.db.entity.RoutePresetTransferEntity
import com.subwaybell.core.data.db.entity.StationEntity
import com.subwaybell.core.data.db.entity.StationGroupEntity
import com.subwaybell.core.data.db.entity.TimetableProfileEntity
import com.subwaybell.core.data.db.entity.TimetableSegmentEntity
import com.subwaybell.core.data.db.entity.TransferRelationEntity
import com.subwaybell.core.domain.model.BranchType
import com.subwaybell.core.domain.model.LayoutMode
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SubwayDataRepositoryLineEditorTest {
    private lateinit var database: SubwayBellDatabase
    private lateinit var repository: SubwayDataRepository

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
    fun saveNewLineDraftCreatesLineStationGroupsAndStations() = runBlocking {
        val result = repository.saveLineDraft(
            LineDraft(
                name = "New Line",
                color = "#C23A30",
                isLoop = false,
                branchType = BranchType.None,
                layoutMode = LayoutMode.Horizontal,
                nodes = listOf(
                    node(stationId = "", stationGroupId = "", name = "Beta", order = 2),
                    node(stationId = "", stationGroupId = "", name = "Alpha", order = 1),
                ),
            ),
        )

        assertTrue(result is SaveLineResult.Success)
        val line = (result as SaveLineResult.Success).line

        assertNotEquals("", line.lineId)
        assertEquals(listOf("Alpha", "Beta"), line.stations.map { it.name })
        assertEquals(2, repository.getStationGroups().size)
        assertEquals(1, repository.getLines().size)
        assertEquals(2, repository.getLine(line.lineId)?.stations?.size)
        assertTrue(repository.getLine(line.lineId)!!.stations.all { it.stationId.isNotBlank() })
    }

    @Test
    fun saveExistingLineDraftReordersWithoutDroppingDependentRows() = runBlocking {
        seedLineWithDependencies("line-1", listOf("station-a", "station-b", "station-c"))

        val result = repository.saveLineDraft(
            LineDraft(
                lineId = "line-1",
                name = "Line 1",
                color = "#C23A30",
                isLoop = false,
                branchType = BranchType.None,
                originalBranchType = BranchType.None,
                layoutMode = LayoutMode.Horizontal,
                nodes = listOf(
                    node("station-c", "group-c", "Station C", 1),
                    node("station-a", "group-a", "Station A", 2),
                    node("station-b", "group-b", "Station B", 3),
                ),
            ),
        )

        assertTrue(result is SaveLineResult.Success)
        assertEquals(listOf("station-c", "station-a", "station-b"), repository.getLine("line-1")!!.stations.map { it.stationId })
        assertEquals(listOf("station-c", "station-a", "station-b"), repository.getLines().single().stations.map { it.stationId })
        assertEquals(listOf("transfer-1"), repository.getTransferRelations().map { it.transferId })
        assertEquals(listOf("seg-1"), repository.getTimetableSegments().map { it.segmentId })
        assertNotNull(database.subwayBellDao().findDirectionOverride("line-1", "station-a", "station-b"))
        assertEquals(listOf("route-1"), repository.getRoutePresets().map { it.routeId })
    }

    @Test
    fun saveLineDraftWithoutConfirmationReturnsImpactBeforeDeletingStations() = runBlocking {
        seedLineWithDependencies("line-1", listOf("station-a", "station-b"))
        seedLineWithDependencies("line-2", listOf("station-x", "station-y"))

        val result = repository.saveLineDraft(
            LineDraft(
                lineId = "line-1",
                name = "Line 1",
                color = "#C23A30",
                isLoop = false,
                branchType = BranchType.None,
                originalBranchType = BranchType.None,
                layoutMode = LayoutMode.Horizontal,
                nodes = listOf(
                    node("station-a", "group-a", "Station A", 1),
                ),
            ),
        )

        assertTrue(result is SaveLineResult.RequiresConfirmation)
        val impact = (result as SaveLineResult.RequiresConfirmation).impact
        assertEquals(listOf("station-b"), impact.stationIds)
        assertTrue(impact.routePresetIds.contains("route-1"))
        assertTrue(repository.getLine("line-1")!!.stations.map { it.stationId }.containsAll(listOf("station-a", "station-b")))
        assertNotNull(repository.getLine("line-2"))
        assertEquals(listOf("route-2"), repository.getRoutePresets().filter { it.routeId == "route-2" }.map { it.routeId })
    }

    @Test
    fun saveLineDraftConfirmedDeletionRemovesOnlyExpectedStationData() = runBlocking {
        seedLineWithDependencies("line-1", listOf("station-a", "station-b"))
        seedLineWithDependencies("line-2", listOf("station-x", "station-y"))

        val result = repository.saveLineDraft(
            LineDraft(
                lineId = "line-1",
                name = "Line 1",
                color = "#C23A30",
                isLoop = false,
                branchType = BranchType.None,
                originalBranchType = BranchType.None,
                layoutMode = LayoutMode.Horizontal,
                nodes = listOf(
                    node("station-a", "group-a", "Station A", 1),
                ),
            ),
            confirmDeletion = true,
        )

        assertTrue(result is SaveLineResult.Success)
        assertEquals(listOf("station-a"), repository.getLine("line-1")!!.stations.map { it.stationId })
        assertEquals(emptyList<String>(), repository.getTransferRelations().filter { it.transferId == "transfer-1" }.map { it.transferId })
        assertEquals(emptyList<String>(), repository.getTimetableSegments().filter { it.segmentId == "seg-1" }.map { it.segmentId })
        assertEquals(null, database.subwayBellDao().findDirectionOverride("line-1", "station-a", "station-b"))
        assertEquals(emptyList<String>(), repository.getRoutePresets().filter { it.routeId == "route-1" }.map { it.routeId })
        assertEquals(listOf("line-2"), repository.getLines().map { it.lineId }.sorted())
    }

    @Test
    fun deleteLineWithoutConfirmationReturnsFullImpactAndLeavesDatabaseUntouched() = runBlocking {
        seedLineWithDependencies("line-1", listOf("station-a", "station-b"))
        seedLineWithDependencies("line-2", listOf("station-x", "station-y"))

        val result = repository.deleteLine("line-1")

        assertTrue(result is SaveLineResult.RequiresConfirmation)
        val impact = (result as SaveLineResult.RequiresConfirmation).impact
        assertEquals("line-1", impact.lineId)
        assertEquals(listOf("station-a", "station-b"), impact.stationIds)
        assertEquals(listOf("transfer-1"), impact.transferRelationIds)
        assertEquals(listOf("seg-1"), impact.timetableSegmentIds)
        assertEquals(listOf("override-1"), impact.directionOverrideIds)
        assertEquals(listOf("route-1"), impact.routePresetIds)
        assertEquals(setOf("line-1", "line-2"), repository.getLines().map { it.lineId }.toSet())
        assertTrue(repository.getRoutePresets().any { it.routeId == "route-1" })
    }

    @Test
    fun deleteLineWithConfirmationRemovesOnlyRelatedData() = runBlocking {
        seedLineWithDependencies("line-1", listOf("station-a", "station-b"))
        seedLineWithDependencies("line-2", listOf("station-x", "station-y"))

        val result = repository.deleteLine("line-1", confirmDeletion = true)

        assertTrue(result is SaveLineResult.Success)
        assertEquals(listOf("line-2"), repository.getLines().map { it.lineId })
        assertEquals(listOf("station-x", "station-y"), repository.getLine("line-2")!!.stations.map { it.stationId })
        assertFalse(repository.getTransferRelations().any { it.transferId == "transfer-1" })
        assertFalse(repository.getTimetableSegments().any { it.segmentId == "seg-1" })
        assertEquals(null, database.subwayBellDao().findDirectionOverride("line-1", "station-a", "station-b"))
        assertFalse(repository.getRoutePresets().any { it.routeId == "route-1" })
        assertTrue(repository.getRoutePresets().any { it.routeId == "route-2" })
    }

    @Test
    fun saveLineDraftFailsWhenStationIdBelongsToAnotherLineWithoutPartialWrite() = runBlocking {
        seedLineWithDependencies("line-1", listOf("station-a", "station-b"))
        seedLineWithDependencies("line-2", listOf("station-x", "station-y"))

        val result = repository.saveLineDraft(
            LineDraft(
                lineId = "line-1",
                name = "Line 1",
                color = "#C23A30",
                isLoop = false,
                branchType = BranchType.None,
                originalBranchType = BranchType.None,
                layoutMode = LayoutMode.Horizontal,
                nodes = listOf(
                    node("station-a", "group-a", "Station A", 1),
                    node("station-x", "group-x", "Station X", 2),
                ),
            ),
        )

        assertTrue(result is SaveLineResult.Failure)
        assertEquals(listOf("station-a", "station-b"), repository.getLine("line-1")!!.stations.map { it.stationId })
        assertEquals(listOf("station-x", "station-y"), repository.getLine("line-2")!!.stations.map { it.stationId })
    }

    private suspend fun seedLineWithDependencies(
        lineId: String,
        stationIds: List<String>,
        withDependencies: Boolean = true,
    ) {
        require(stationIds.size >= 2)
        val firstStationId = stationIds[0]
        val secondStationId = stationIds[1]
        database.subwayBellDao().insertStationGroups(
            stationIds.map { group(it, "Station ${it.removePrefix("station-").uppercase()}") },
        )
        database.subwayBellDao().insertLines(
            listOf(
                LineEntity(
                    lineId = lineId,
                    name = "Line ${lineId.removePrefix("line-")}",
                    color = "#C23A30",
                    isLoop = false,
                    branchType = "none",
                    layoutMode = "horizontal",
                ),
            ),
        )
        database.subwayBellDao().insertStations(
            stationIds.mapIndexed { index, stationId ->
                station(
                    stationId = stationId,
                    stationGroupId = groupId(stationId),
                    lineId = lineId,
                    order = index + 1,
                    name = "Station ${stationId.removePrefix("station-").uppercase()}",
                )
            },
        )
        if (!withDependencies) return

        database.subwayBellDao().insertTimetableProfiles(listOf(TimetableProfileEntity("workday", "Workday", "weekday", true)))
        database.subwayBellDao().insertTransferRelations(
            listOf(
                TransferRelationEntity(
                    transferId = transferId(lineId),
                    fromStationId = firstStationId,
                    toStationId = secondStationId,
                    fromLineId = lineId,
                    toLineId = lineId,
                    walkingMinutes = 4,
                    samePlatform = false,
                    notes = null,
                ),
            ),
        )
        database.subwayBellDao().insertTimetableSegments(
            listOf(
                TimetableSegmentEntity(
                    segmentId = segmentId(lineId),
                    lineId = lineId,
                    profileId = "workday",
                    fromStationId = firstStationId,
                    toStationId = secondStationId,
                    direction = "forward",
                    durationSeconds = 120,
                ),
            ),
        )
        database.subwayBellDao().insertRoutePresets(
            listOf(
                RoutePresetEntity(
                    routeId = routeId(lineId),
                    name = "Route ${lineId.removePrefix("line-")}",
                    startStationId = firstStationId,
                    endStationId = secondStationId,
                    createdAtEpochMillis = 1,
                    updatedAtEpochMillis = 1,
                ),
            ),
        )
        database.subwayBellDao().insertRoutePresetTransfers(
            listOf(
                RoutePresetTransferEntity(routeId(lineId), secondStationId, 0),
            ),
        )
        database.subwayBellDao().insertDirectionOverrides(
            listOf(
                DirectionOverrideEntity(
                    overrideId = overrideId(lineId),
                    lineId = lineId,
                    fromStationId = firstStationId,
                    toStationId = secondStationId,
                    selectedDirection = "forward",
                    createdAtEpochMillis = 1,
                    updatedAtEpochMillis = 1,
                ),
            ),
        )
    }

    private fun node(
        stationId: String,
        stationGroupId: String,
        name: String,
        order: Int,
    ) = StationNodeDraft(
        stationId = stationId,
        stationGroupId = stationGroupId,
        name = name,
        aliases = emptyList(),
        order = order,
        latitude = 39.0,
        longitude = 116.0,
        radiusMeters = 250,
        isTransferStation = false,
    )

    private fun group(stationId: String, displayName: String) =
        StationGroupEntity(
            stationGroupId = groupId(stationId),
            displayName = displayName,
            aliases = emptyList(),
            latitude = 39.0,
            longitude = 116.0,
            radiusMeters = 250,
        )

    private fun station(
        stationId: String,
        stationGroupId: String,
        lineId: String,
        order: Int,
        name: String,
    ) = StationEntity(
        stationId = stationId,
        stationGroupId = stationGroupId,
        lineId = lineId,
        name = name,
        aliases = emptyList(),
        stationOrder = order,
        latitude = 39.0,
        longitude = 116.0,
        radiusMeters = 250,
        isTransferStation = false,
        layoutX = 0,
        layoutY = 0,
    )

    private fun groupId(stationId: String) = "group-${stationId.removePrefix("station-")}"
    private fun routeId(lineId: String) = "route-${lineId.removePrefix("line-")}"
    private fun transferId(lineId: String) = "transfer-${lineId.removePrefix("line-")}"
    private fun segmentId(lineId: String) = "seg-${lineId.removePrefix("line-")}"
    private fun overrideId(lineId: String) = "override-${lineId.removePrefix("line-")}"
}
