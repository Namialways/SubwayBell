package com.subwaybell.core.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Transaction
import com.subwaybell.core.data.db.entity.DataSourceEntity
import com.subwaybell.core.data.db.entity.DirectionOverrideEntity
import com.subwaybell.core.data.db.entity.LineEntity
import com.subwaybell.core.data.db.entity.RoutePresetEntity
import com.subwaybell.core.data.db.entity.RoutePresetTransferEntity
import com.subwaybell.core.data.db.entity.ServiceWindowEntity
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

    @Query("SELECT COUNT(*) FROM lines")
    abstract suspend fun countLines(): Int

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

    @Query("SELECT * FROM timetable_segments WHERE lineId = :lineId ORDER BY profileId, segmentId")
    abstract suspend fun getTimetableSegmentsForLine(lineId: String): List<TimetableSegmentEntity>

    @Query("SELECT * FROM timetable_segments WHERE lineId = :lineId AND profileId = :profileId")
    abstract suspend fun getTimetableSegments(lineId: String, profileId: String): List<TimetableSegmentEntity>

    @Query("SELECT * FROM route_presets ORDER BY updatedAtEpochMillis DESC")
    abstract suspend fun getRoutePresets(): List<RoutePresetEntity>

    @Query("SELECT * FROM route_presets WHERE routeId = :routeId")
    abstract suspend fun getRoutePreset(routeId: String): RoutePresetEntity?

    @Query("SELECT * FROM route_preset_transfers WHERE routeId = :routeId ORDER BY transfer_order")
    abstract suspend fun getRoutePresetTransfers(routeId: String): List<RoutePresetTransferEntity>

    @Query("SELECT * FROM direction_overrides ORDER BY lineId, overrideId")
    abstract suspend fun getDirectionOverrides(): List<DirectionOverrideEntity>

    @Query("SELECT * FROM data_sources ORDER BY sourceId")
    abstract suspend fun getDataSources(): List<DataSourceEntity>

    @Query("SELECT * FROM service_windows ORDER BY lineId, profileId, direction, windowId")
    abstract suspend fun getServiceWindows(): List<ServiceWindowEntity>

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

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertStationGroupsIgnore(groups: List<StationGroupEntity>)

    @Update
    abstract suspend fun updateStationGroups(groups: List<StationGroupEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertLines(lines: List<LineEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertLinesIgnore(lines: List<LineEntity>)

    @Update
    abstract suspend fun updateLines(lines: List<LineEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertStations(stations: List<StationEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertStationsIgnore(stations: List<StationEntity>)

    @Update
    abstract suspend fun updateStations(stations: List<StationEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertTransferRelations(transfers: List<TransferRelationEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertTimetableProfiles(profiles: List<TimetableProfileEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertTimetableProfilesIgnore(profiles: List<TimetableProfileEntity>): List<Long>

    @Update
    abstract suspend fun updateTimetableProfiles(profiles: List<TimetableProfileEntity>): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertTimetableSegments(segments: List<TimetableSegmentEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertTimetableSegmentsIgnore(segments: List<TimetableSegmentEntity>): List<Long>

    @Update
    abstract suspend fun updateTimetableSegments(segments: List<TimetableSegmentEntity>): Int

    @Query(
        """
        UPDATE timetable_segments
        SET profileId = :profileId,
            fromStationId = :fromStationId,
            toStationId = :toStationId,
            direction = :direction,
            durationSeconds = :durationSeconds,
            sourceType = :sourceType,
            isUserCalibrated = :isUserCalibrated
        WHERE segmentId = :segmentId
            AND lineId = :lineId
        """,
    )
    abstract suspend fun updateTimetableSegmentForLine(
        segmentId: String,
        lineId: String,
        profileId: String,
        fromStationId: String,
        toStationId: String,
        direction: String,
        durationSeconds: Int,
        sourceType: String,
        isUserCalibrated: Boolean,
    ): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertRoutePresets(routes: List<RoutePresetEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertRoutePresetTransfers(transfers: List<RoutePresetTransferEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertDirectionOverrides(overrides: List<DirectionOverrideEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertDataSources(sources: List<DataSourceEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertServiceWindows(windows: List<ServiceWindowEntity>)

    @Transaction
    open suspend fun saveLineDraftGraph(
        line: LineEntity,
        stationGroups: List<StationGroupEntity>,
        stations: List<StationEntity>,
        stationIdsToDelete: List<String>,
        transferRelationIdsToDelete: List<String>,
        timetableSegmentIdsToDelete: List<String>,
        directionOverrideIdsToDelete: List<String>,
        routePresetIdsToDelete: List<String>,
    ) {
        deleteRoutePresetTransfersByRouteIds(routePresetIdsToDelete)
        deleteRoutePresetsByIds(routePresetIdsToDelete)
        deleteTimetableSegmentsByIds(timetableSegmentIdsToDelete)
        deleteDirectionOverridesByIds(directionOverrideIdsToDelete)
        deleteTransferRelationsByIds(transferRelationIdsToDelete)
        deleteStationsByIds(stationIdsToDelete)

        insertStationGroupsIgnore(stationGroups)
        updateStationGroups(stationGroups)
        insertLinesIgnore(listOf(line))
        updateLines(listOf(line))

        val remainingStations = getStationsForLine(line.lineId)
        if (remainingStations.isNotEmpty()) {
            val tempOffset = remainingStations.size + stations.size + 1000
            updateStations(
                remainingStations.map { station ->
                    station.copy(stationOrder = station.stationOrder + tempOffset)
                },
            )
        }

        insertStationsIgnore(stations)
        updateStations(stations)
    }

    @Transaction
    open suspend fun deleteLineGraph(
        lineId: String,
        stationIds: List<String>,
        transferRelationIds: List<String>,
        timetableSegmentIds: List<String>,
        directionOverrideIds: List<String>,
        routePresetIds: List<String>,
    ) {
        deleteRoutePresetTransfersByRouteIds(routePresetIds)
        deleteRoutePresetsByIds(routePresetIds)
        deleteTimetableSegmentsByIds(timetableSegmentIds)
        deleteDirectionOverridesByIds(directionOverrideIds)
        deleteTransferRelationsByIds(transferRelationIds)
        deleteStationsByIds(stationIds)
        deleteLineById(lineId)
    }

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
        directionOverrides: List<DirectionOverrideEntity>,
        dataSources: List<DataSourceEntity>,
        serviceWindows: List<ServiceWindowEntity>,
        routePresets: List<RoutePresetEntity>,
        routePresetTransfers: List<RoutePresetTransferEntity>,
    ) {
        clearServiceWindows()
        clearDataSources()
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
        insertDataSources(dataSources)
        insertServiceWindows(serviceWindows)
        insertDirectionOverrides(directionOverrides)
        insertRoutePresets(routePresets)
        insertRoutePresetTransfers(routePresetTransfers)
    }

    @Query("DELETE FROM service_windows")
    protected abstract suspend fun clearServiceWindows()

    @Query("DELETE FROM data_sources")
    protected abstract suspend fun clearDataSources()

    @Query("DELETE FROM direction_overrides")
    protected abstract suspend fun clearDirectionOverrides()

    @Query("DELETE FROM route_preset_transfers")
    protected abstract suspend fun clearRoutePresetTransfers()

    @Query("DELETE FROM route_preset_transfers WHERE routeId IN (:routeIds)")
    abstract suspend fun deleteRoutePresetTransfersByRouteIds(routeIds: List<String>)

    @Query("DELETE FROM route_preset_transfers WHERE routeId = :routeId")
    protected abstract suspend fun deleteRoutePresetTransfers(routeId: String)

    @Query("DELETE FROM route_presets WHERE routeId IN (:routeIds)")
    abstract suspend fun deleteRoutePresetsByIds(routeIds: List<String>)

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

    @Query("DELETE FROM transfer_relations WHERE transferId IN (:transferIds)")
    abstract suspend fun deleteTransferRelationsByIds(transferIds: List<String>)

    @Query("DELETE FROM stations")
    protected abstract suspend fun clearStations()

    @Query("DELETE FROM stations WHERE stationId IN (:stationIds)")
    abstract suspend fun deleteStationsByIds(stationIds: List<String>)

    @Query("DELETE FROM lines")
    protected abstract suspend fun clearLines()

    @Query("DELETE FROM lines WHERE lineId = :lineId")
    abstract suspend fun deleteLineById(lineId: String)

    @Query("DELETE FROM station_groups")
    protected abstract suspend fun clearStationGroups()

    @Query("DELETE FROM timetable_segments WHERE segmentId IN (:segmentIds)")
    abstract suspend fun deleteTimetableSegmentsByIds(segmentIds: List<String>)

    @Query("DELETE FROM timetable_segments WHERE lineId = :lineId AND segmentId IN (:segmentIds)")
    abstract suspend fun deleteTimetableSegmentsForLineByIds(lineId: String, segmentIds: List<String>)

    @Query("DELETE FROM timetable_profiles WHERE profileId IN (:profileIds)")
    abstract suspend fun deleteTimetableProfilesByIds(profileIds: List<String>)

    @Query("SELECT COUNT(*) FROM timetable_segments WHERE profileId = :profileId")
    abstract suspend fun countTimetableSegmentsForProfile(profileId: String): Int

    @Query("DELETE FROM direction_overrides WHERE overrideId IN (:overrideIds)")
    abstract suspend fun deleteDirectionOverridesByIds(overrideIds: List<String>)
}
