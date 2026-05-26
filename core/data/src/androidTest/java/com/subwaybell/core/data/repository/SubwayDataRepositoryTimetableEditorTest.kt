package com.subwaybell.core.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.subwaybell.core.data.db.SubwayBellDatabase
import com.subwaybell.core.data.db.entity.LineEntity
import com.subwaybell.core.data.db.entity.StationEntity
import com.subwaybell.core.data.db.entity.StationGroupEntity
import com.subwaybell.core.data.db.entity.TimetableProfileEntity
import com.subwaybell.core.data.db.entity.TimetableSegmentEntity
import com.subwaybell.core.domain.model.ReminderSettings
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SubwayDataRepositoryTimetableEditorTest {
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
    fun loadTimetableDraftReturnsProfilesAndSelectedLineSegments() = runBlocking {
        seedLines()
        seedProfiles("workday", "weekend")
        seedLineSegments("line-1", "workday", 100)
        seedLineSegments("line-2", "weekend", 300)

        val draft = repository.loadTimetableDraft("line-1")

        assertEquals(listOf("workday", "weekend"), draft.profiles.map { it.profileId })
        assertEquals(listOf("line-1"), draft.segments.map { it.lineId }.distinct())
        assertEquals(setOf("seg-line-1-workday-a-b", "seg-line-1-workday-b-a"), draft.segments.map { it.segmentId }.toSet())
    }

    @Test
    fun saveTimetableDraftUpdatesMetadataAndDurationsWithoutReplacingUnrelatedRows() = runBlocking {
        seedLines()
        seedProfiles("workday", "weekend")
        seedLineSegments("line-1", "workday", 100)
        seedLineSegments("line-2", "workday", 300)

        val result = repository.saveTimetableDraft(
            "line-1",
            draft(
                profiles = listOf(profile("workday", name = "Weekday Peak", isDefault = false)),
                segments = bidirectionalSegments("line-1", "workday", durationSeconds = 150),
            ),
        )

        assertTrue(result is SaveTimetableResult.Success)
        assertEquals("Weekday Peak", repository.getTimetableProfiles().single { it.profileId == "workday" }.name)
        assertEquals(listOf(150, 150), repository.getTimetableSegments().filter { it.lineId == "line-1" }.map { it.durationSeconds })
        assertEquals(listOf(300, 300), repository.getTimetableSegments().filter { it.lineId == "line-2" }.map { it.durationSeconds })
    }

    @Test
    fun saveInvalidTimetableDraftReturnsFailureWithoutPartialRoomUpdate() = runBlocking {
        seedLines()
        seedProfiles("workday")
        seedLineSegments("line-1", "workday", 100)

        val result = repository.saveTimetableDraft(
            "line-1",
            draft(
                profiles = listOf(profile("workday", name = "Changed")),
                segments = bidirectionalSegments("line-1", "workday", durationSeconds = 150).map {
                    if (it.direction == "forward") it.copy(durationSeconds = 0) else it
                },
            ),
        )

        assertTrue(result is SaveTimetableResult.Failure)
        assertEquals("Workday", repository.getTimetableProfiles().single().name)
        assertEquals(listOf(100, 100), repository.getTimetableSegments().map { it.durationSeconds })
    }

    @Test
    fun saveTimetableDraftFailsBeforeWritingWhenSegmentIdBelongsToAnotherLine() = runBlocking {
        seedLines()
        seedProfiles("workday", "weekend")
        seedLineSegments("line-1", "workday", 100)
        seedLineSegments("line-1", "weekend", 120)
        seedLineSegments("line-2", "workday", 300)

        val collidingSegments = bidirectionalSegments("line-1", "workday", durationSeconds = 150).map {
            if (it.direction == "forward") {
                it.copy(segmentId = "seg-line-2-workday-a-b")
            } else {
                it
            }
        }

        val result = repository.saveTimetableDraft(
            "line-1",
            draft(
                profiles = listOf(profile("workday", name = "Should Not Persist")),
                segments = collidingSegments,
            ),
        )

        assertTrue(result is SaveTimetableResult.Failure)
        val failure = result as SaveTimetableResult.Failure
        assertTrue(failure.errors.any { it.code == TimetableValidationErrorCode.DuplicateSegmentId })
        assertEquals(setOf("workday", "weekend"), repository.getTimetableProfiles().map { it.profileId }.toSet())
        assertEquals(4, repository.getTimetableSegments().filter { it.lineId == "line-1" }.size)
        assertEquals(listOf(100, 100), repository.getTimetableSegments().filter { it.lineId == "line-1" && it.profileId == "workday" }.map { it.durationSeconds })
        assertEquals(listOf(120, 120), repository.getTimetableSegments().filter { it.lineId == "line-1" && it.profileId == "weekend" }.map { it.durationSeconds })
        assertEquals(listOf(300, 300), repository.getTimetableSegments().filter { it.lineId == "line-2" }.map { it.durationSeconds })
        assertEquals(
            setOf(
                "seg-line-1-workday-a-b",
                "seg-line-1-workday-b-a",
                "seg-line-1-weekend-a-b",
                "seg-line-1-weekend-b-a",
            ),
            repository.getTimetableSegments().filter { it.lineId == "line-1" }.map { it.segmentId }.toSet(),
        )
    }

    @Test
    fun removingProfileOrSegmentOnlyAffectsSelectedLine() = runBlocking {
        seedLines()
        seedProfiles("workday", "weekend")
        seedLineSegments("line-1", "workday", 100)
        seedLineSegments("line-1", "weekend", 120)
        seedLineSegments("line-2", "weekend", 300)

        val result = repository.saveTimetableDraft(
            "line-1",
            draft(
                profiles = listOf(profile("workday")),
                segments = bidirectionalSegments("line-1", "workday", durationSeconds = 150),
            ),
        )

        assertTrue(result is SaveTimetableResult.Success)
        assertEquals(listOf("workday"), repository.getTimetableSegments().filter { it.lineId == "line-1" }.map { it.profileId }.distinct())
        assertEquals(listOf("weekend"), repository.getTimetableSegments().filter { it.lineId == "line-2" }.map { it.profileId }.distinct())
        assertTrue(repository.getTimetableProfiles().any { it.profileId == "weekend" })
    }

    @Test
    fun unreferencedProfilesAreCleanedUpOnlyAfterNewSnapshotIsWritten() = runBlocking {
        seedLines()
        seedProfiles("workday", "special")
        seedLineSegments("line-1", "workday", 100)

        val result = repository.saveTimetableDraft(
            "line-1",
            draft(
                profiles = listOf(profile("special", name = "Event Service", ruleType = TimetableRuleType.Special)),
                segments = bidirectionalSegments("line-1", "special", durationSeconds = 210),
            ),
        )

        assertTrue(result is SaveTimetableResult.Success)
        assertEquals(listOf("special"), repository.getTimetableProfiles().map { it.profileId })
        assertEquals(listOf("special"), repository.getTimetableSegments().map { it.profileId }.distinct())
    }

    @Test
    fun exportedArchiveAfterSaveRoundTripsTimetableGraph() = runBlocking {
        seedLines()
        seedProfiles("workday")
        seedLineSegments("line-1", "workday", 100)

        val result = repository.saveTimetableDraft(
            "line-1",
            draft(
                profiles = listOf(profile("workday", name = "Weekday")),
                segments = bidirectionalSegments("line-1", "workday", durationSeconds = 180),
            ),
        )
        assertTrue(result is SaveTimetableResult.Success)

        val exported = repository.exportArchive("2026-05-26T00:00:00+08:00", ReminderSettings.default())
        val secondDatabase = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            SubwayBellDatabase::class.java,
        )
            .allowMainThreadQueries()
            .build()
        try {
            val secondRepository = SubwayDataRepository(secondDatabase)
            secondRepository.replaceWithArchive(exported)

            assertEquals(
                repository.getTimetableProfiles().map { it.profileId to it.name },
                secondRepository.getTimetableProfiles().map { it.profileId to it.name },
            )
            assertEquals(
                repository.getTimetableSegments().map { it.segmentId to it.durationSeconds }.sortedBy { it.first },
                secondRepository.getTimetableSegments().map { it.segmentId to it.durationSeconds }.sortedBy { it.first },
            )
        } finally {
            secondDatabase.close()
        }
    }

    private suspend fun seedLines() {
        val dao = database.subwayBellDao()
        val lineIds = listOf("line-1", "line-2")
        dao.insertStationGroups(
            lineIds.flatMap { lineId ->
                listOf(
                    group(stationId(lineId, "a")),
                    group(stationId(lineId, "b")),
                )
            },
        )
        dao.insertLines(
            lineIds.map {
                LineEntity(
                    lineId = it,
                    name = "Line ${it.removePrefix("line-")}",
                    color = "#C23A30",
                    isLoop = false,
                    branchType = "none",
                    layoutMode = "horizontal",
                )
            },
        )
        dao.insertStations(
            lineIds.flatMap { lineId ->
                listOf(
                    station(stationId(lineId, "a"), lineId, 1),
                    station(stationId(lineId, "b"), lineId, 2),
                )
            },
        )
    }

    private suspend fun seedProfiles(vararg profileIds: String) {
        database.subwayBellDao().insertTimetableProfiles(
            profileIds.map { profileId ->
                TimetableProfileEntity(
                    profileId = profileId,
                    name = profileId.replaceFirstChar { it.uppercase() },
                    ruleType = if (profileId == "weekend") "weekend" else if (profileId == "special") "special" else "weekday",
                    isDefault = profileId == "workday",
                )
            },
        )
    }

    private suspend fun seedLineSegments(lineId: String, profileId: String, durationSeconds: Int) {
        database.subwayBellDao().insertTimetableSegments(
            bidirectionalSegments(lineId, profileId, durationSeconds).map {
                TimetableSegmentEntity(
                    segmentId = it.segmentId,
                    lineId = it.lineId,
                    profileId = it.profileId,
                    fromStationId = it.fromStationId,
                    toStationId = it.toStationId,
                    direction = it.direction,
                    durationSeconds = it.durationSeconds,
                )
            },
        )
    }

    private fun draft(
        profiles: List<TimetableProfileDraft>,
        segments: List<TimetableSegmentDraft>,
    ) = TimetableEditorDraft(profiles = profiles, segments = segments)

    private fun profile(
        profileId: String,
        name: String = profileId.replaceFirstChar { it.uppercase() },
        ruleType: TimetableRuleType = TimetableRuleType.fromStoredValue(
            if (profileId == "weekend") "weekend" else if (profileId == "special") "special" else "weekday",
        ),
        isDefault: Boolean = profileId == "workday",
    ) = TimetableProfileDraft(
        profileId = profileId,
        name = name,
        ruleType = ruleType,
        isDefault = isDefault,
    )

    private fun bidirectionalSegments(
        lineId: String,
        profileId: String,
        durationSeconds: Int,
    ) = listOf(
        segment(lineId, profileId, "a", "b", "forward", durationSeconds),
        segment(lineId, profileId, "b", "a", "backward", durationSeconds),
    )

    private fun segment(
        lineId: String,
        profileId: String,
        fromSuffix: String,
        toSuffix: String,
        direction: String,
        durationSeconds: Int,
    ) = TimetableSegmentDraft(
        segmentId = "seg-$lineId-$profileId-$fromSuffix-$toSuffix",
        lineId = lineId,
        profileId = profileId,
        fromStationId = stationId(lineId, fromSuffix),
        toStationId = stationId(lineId, toSuffix),
        direction = direction,
        durationSeconds = durationSeconds,
    )

    private fun group(stationId: String) =
        StationGroupEntity(
            stationGroupId = groupId(stationId),
            displayName = "Station ${stationId.takeLast(1).uppercase()}",
            aliases = emptyList(),
            latitude = 39.0,
            longitude = 116.0,
            radiusMeters = 250,
        )

    private fun station(stationId: String, lineId: String, order: Int) =
        StationEntity(
            stationId = stationId,
            stationGroupId = groupId(stationId),
            lineId = lineId,
            name = "Station ${stationId.takeLast(1).uppercase()}",
            aliases = emptyList(),
            stationOrder = order,
            latitude = 39.0,
            longitude = 116.0,
            radiusMeters = 250,
            isTransferStation = false,
            layoutX = 0,
            layoutY = 0,
        )

    private fun stationId(lineId: String, suffix: String) = "station-${lineId.removePrefix("line-")}-$suffix"
    private fun groupId(stationId: String) = "group-${stationId.removePrefix("station-")}"
}
