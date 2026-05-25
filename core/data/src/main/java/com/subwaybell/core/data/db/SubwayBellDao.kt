package com.subwaybell.core.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.subwaybell.core.data.db.entity.DirectionOverrideEntity
import com.subwaybell.core.data.db.entity.LineEntity
import com.subwaybell.core.data.db.entity.RoutePresetEntity
import com.subwaybell.core.data.db.entity.RoutePresetTransferEntity
import com.subwaybell.core.data.db.entity.StationEntity
import com.subwaybell.core.data.db.entity.StationGroupEntity
import com.subwaybell.core.data.db.entity.TimetableProfileEntity
import com.subwaybell.core.data.db.entity.TimetableSegmentEntity
import com.subwaybell.core.data.db.entity.TransferRelationEntity

@Dao
abstract class SubwayBellDao {
    @Query("SELECT * FROM station_groups ORDER BY displayName")
    abstract suspend fun getStationGroups(): List<StationGroupEntity>

    @Query("SELECT * FROM lines ORDER BY name")
    abstract suspend fun getLines(): List<LineEntity>

    @Query("SELECT * FROM lines WHERE lineId = :lineId")
    abstract suspend fun getLine(lineId: String): LineEntity?

    @Query("SELECT * FROM stations WHERE lineId = :lineId ORDER BY station_order")
    abstract suspend fun getStationsForLine(lineId: String): List<StationEntity>

    @Query("SELECT * FROM stations ORDER BY name")
    abstract suspend fun getStations(): List<StationEntity>

    @Query(
        """
        SELECT * FROM stations
        WHERE name LIKE '%' || :query || '%'
            OR stationId LIKE '%' || :query || '%'
            OR aliases LIKE '%' || :query || '%'
        ORDER BY name
        LIMIT :limit
        """,
    )
    abstract suspend fun searchStations(query: String, limit: Int = 30): List<StationEntity>

    @Query("SELECT * FROM transfer_relations ORDER BY fromLineId, toLineId")
    abstract suspend fun getTransferRelations(): List<TransferRelationEntity>

    @Query("SELECT * FROM timetable_profiles ORDER BY isDefault DESC, name")
    abstract suspend fun getTimetableProfiles(): List<TimetableProfileEntity>

    @Query("SELECT * FROM timetable_segments ORDER BY lineId, profileId, segmentId")
    abstract suspend fun getTimetableSegments(): List<TimetableSegmentEntity>

    @Query("SELECT * FROM timetable_segments WHERE lineId = :lineId AND profileId = :profileId")
    abstract suspend fun getTimetableSegments(lineId: String, profileId: String): List<TimetableSegmentEntity>

    @Query("SELECT * FROM route_presets ORDER BY updatedAtEpochMillis DESC")
    abstract suspend fun getRoutePresets(): List<RoutePresetEntity>

    @Query("SELECT * FROM route_presets WHERE routeId = :routeId")
    abstract suspend fun getRoutePreset(routeId: String): RoutePresetEntity?

    @Query("SELECT * FROM route_preset_transfers WHERE routeId = :routeId ORDER BY transfer_order")
    abstract suspend fun getRoutePresetTransfers(routeId: String): List<RoutePresetTransferEntity>

    @Query(
        """
        SELECT * FROM direction_overrides
        WHERE lineId = :lineId
            AND fromStationId = :fromStationId
            AND toStationId = :toStationId
        LIMIT 1
        """,
    )
    abstract suspend fun findDirectionOverride(
        lineId: String,
        fromStationId: String,
        toStationId: String,
    ): DirectionOverrideEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertStationGroups(groups: List<StationGroupEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertLines(lines: List<LineEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertStations(stations: List<StationEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertTransferRelations(transfers: List<TransferRelationEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertTimetableProfiles(profiles: List<TimetableProfileEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertTimetableSegments(segments: List<TimetableSegmentEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertRoutePresets(routes: List<RoutePresetEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertRoutePresetTransfers(transfers: List<RoutePresetTransferEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertDirectionOverrides(overrides: List<DirectionOverrideEntity>)

    @Transaction
    open suspend fun replaceRoutePreset(
        routePreset: RoutePresetEntity,
        transfers: List<RoutePresetTransferEntity>,
    ) {
        deleteRoutePresetTransfers(routePreset.routeId)
        insertRoutePresets(listOf(routePreset))
        insertRoutePresetTransfers(transfers)
    }

    @Transaction
    open suspend fun deleteRoutePreset(routeId: String) {
        deleteRoutePresetTransfers(routeId)
        deleteRoutePresetRow(routeId)
    }

    @Transaction
    open suspend fun replaceSubwayData(
        stationGroups: List<StationGroupEntity>,
        lines: List<LineEntity>,
        stations: List<StationEntity>,
        transferRelations: List<TransferRelationEntity>,
        timetableProfiles: List<TimetableProfileEntity>,
        timetableSegments: List<TimetableSegmentEntity>,
        routePresets: List<RoutePresetEntity>,
        routePresetTransfers: List<RoutePresetTransferEntity>,
    ) {
        clearDirectionOverrides()
        clearRoutePresetTransfers()
        clearRoutePresets()
        clearTimetableSegments()
        clearTimetableProfiles()
        clearTransferRelations()
        clearStations()
        clearLines()
        clearStationGroups()

        insertStationGroups(stationGroups)
        insertLines(lines)
        insertStations(stations)
        insertTransferRelations(transferRelations)
        insertTimetableProfiles(timetableProfiles)
        insertTimetableSegments(timetableSegments)
        insertRoutePresets(routePresets)
        insertRoutePresetTransfers(routePresetTransfers)
    }

    @Query("DELETE FROM direction_overrides")
    protected abstract suspend fun clearDirectionOverrides()

    @Query("DELETE FROM route_preset_transfers")
    protected abstract suspend fun clearRoutePresetTransfers()

    @Query("DELETE FROM route_preset_transfers WHERE routeId = :routeId")
    protected abstract suspend fun deleteRoutePresetTransfers(routeId: String)

    @Query("DELETE FROM route_presets WHERE routeId = :routeId")
    protected abstract suspend fun deleteRoutePresetRow(routeId: String)

    @Query("DELETE FROM route_presets")
    protected abstract suspend fun clearRoutePresets()

    @Query("DELETE FROM timetable_segments")
    protected abstract suspend fun clearTimetableSegments()

    @Query("DELETE FROM timetable_profiles")
    protected abstract suspend fun clearTimetableProfiles()

    @Query("DELETE FROM transfer_relations")
    protected abstract suspend fun clearTransferRelations()

    @Query("DELETE FROM stations")
    protected abstract suspend fun clearStations()

    @Query("DELETE FROM lines")
    protected abstract suspend fun clearLines()

    @Query("DELETE FROM station_groups")
    protected abstract suspend fun clearStationGroups()
}
