package com.subwaybell.core.data.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.subwaybell.core.data.db.entity.DirectionOverrideEntity
import com.subwaybell.core.data.db.entity.LineEntity
import com.subwaybell.core.data.db.entity.RoutePresetEntity
import com.subwaybell.core.data.db.entity.RoutePresetTransferEntity
import com.subwaybell.core.data.db.entity.StationEntity
import com.subwaybell.core.data.db.entity.StationGroupEntity
import com.subwaybell.core.data.db.entity.TimetableProfileEntity
import com.subwaybell.core.data.db.entity.TimetableSegmentEntity
import com.subwaybell.core.data.db.entity.TransferRelationEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SubwayBellDatabaseTest {
    private lateinit var database: SubwayBellDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, SubwayBellDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun insertsAndReadsSubwayData() = runBlocking {
        val dao = database.subwayBellDao()

        dao.insertStationGroups(listOf(StationGroupEntity("group-a", "Station A", emptyList(), 39.0, 116.0, 250)))
        dao.insertLines(listOf(LineEntity("line-1", "Line 1", "#C23A30", false, "none", "horizontal")))
        dao.insertStations(
            listOf(
                StationEntity(
                    stationId = "station-a",
                    stationGroupId = "group-a",
                    lineId = "line-1",
                    name = "Station A",
                    aliases = emptyList(),
                    stationOrder = 1,
                    latitude = 39.0,
                    longitude = 116.0,
                    radiusMeters = 250,
                    isTransferStation = false,
                    layoutX = 0,
                    layoutY = 0,
                ),
            ),
        )
        dao.insertTransferRelations(
            listOf(TransferRelationEntity("transfer-1", "station-a", "station-a", "line-1", "line-1", 0, true, null)),
        )
        dao.insertTimetableProfiles(listOf(TimetableProfileEntity("workday", "Workday", "weekday", true)))
        dao.insertTimetableSegments(
            listOf(TimetableSegmentEntity("seg-1", "line-1", "workday", "station-a", "station-a", "forward", 120)),
        )
        dao.insertRoutePresets(listOf(RoutePresetEntity("route-1", "Commute", "station-a", "station-a", 1, 1)))
        dao.insertRoutePresetTransfers(listOf(RoutePresetTransferEntity("route-1", "station-a", 0)))
        dao.insertDirectionOverrides(listOf(DirectionOverrideEntity("override-1", "line-1", "station-a", "station-a", "forward", 1, 1)))

        assertEquals(1, dao.getLines().size)
        assertEquals(1, dao.getStationsForLine("line-1").size)
        assertEquals(1, dao.getRoutePresetTransfers("route-1").size)
        assertEquals("forward", dao.findDirectionOverride("line-1", "station-a", "station-a")?.selectedDirection)
    }
}
