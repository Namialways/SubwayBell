package com.subwaybell.core.data.repository

import com.subwaybell.core.data.db.SubwayBellDao
import com.subwaybell.core.data.db.entity.RoutePresetEntity
import com.subwaybell.core.data.db.entity.RoutePresetTransferEntity
import com.subwaybell.core.data.json.SubwayBellArchive
import com.subwaybell.core.data.json.SubwayBellJsonValidator
import com.subwaybell.core.domain.model.Line
import com.subwaybell.core.domain.model.ReminderSettings
import com.subwaybell.core.domain.model.RoutePreset
import com.subwaybell.core.domain.model.Station
import com.subwaybell.core.domain.model.StationGroup
import com.subwaybell.core.domain.model.TimetableProfile
import com.subwaybell.core.domain.model.TimetableSegment
import com.subwaybell.core.domain.model.TransferRelation
import java.util.UUID

class SubwayDataRepository(
    private val dao: SubwayBellDao,
    private val validator: SubwayBellJsonValidator = SubwayBellJsonValidator(),
) {
    suspend fun replaceWithArchive(archive: SubwayBellArchive) {
        val errors = validator.validate(archive)
        require(errors.isEmpty()) {
            errors.joinToString(separator = "\n", prefix = "Invalid subway archive:\n")
        }

        val entities = SubwayArchiveMapper.archiveToEntities(archive)
        dao.replaceSubwayData(
            stationGroups = entities.stationGroups,
            lines = entities.lines,
            stations = entities.stations,
            transferRelations = entities.transferRelations,
            timetableProfiles = entities.timetableProfiles,
            timetableSegments = entities.timetableSegments,
            routePresets = entities.routePresets,
            routePresetTransfers = entities.routePresetTransfers,
        )
    }

    suspend fun exportArchive(exportedAt: String, settings: ReminderSettings): SubwayBellArchive {
        val routePresets = dao.getRoutePresets()
        return SubwayArchiveMapper.entitiesToArchive(
            exportedAt = exportedAt,
            settings = settings,
            stationGroups = dao.getStationGroups(),
            lines = dao.getLines(),
            stations = dao.getStations(),
            transferRelations = dao.getTransferRelations(),
            timetableProfiles = dao.getTimetableProfiles(),
            timetableSegments = dao.getTimetableSegments(),
            routePresets = routePresets,
            routePresetTransfers = routePresets.flatMap { dao.getRoutePresetTransfers(it.routeId) },
        )
    }

    suspend fun getStationGroups(): List<StationGroup> =
        dao.getStationGroups().map { SubwayArchiveMapper.run { it.toDomain() } }

    suspend fun getLines(): List<Line> =
        dao.getLines().map { line ->
            SubwayArchiveMapper.run {
                line.toDomain(dao.getStationsForLine(line.lineId))
            }
        }

    suspend fun getLine(lineId: String): Line? =
        dao.getLine(lineId)?.let { line ->
            SubwayArchiveMapper.run {
                line.toDomain(dao.getStationsForLine(line.lineId))
            }
        }

    suspend fun searchStations(query: String, limit: Int = 30): List<Station> {
        if (query.isBlank()) return emptyList()
        return dao.searchStations(query.trim(), limit).map { SubwayArchiveMapper.run { it.toDomain() } }
    }

    suspend fun getTransferRelations(): List<TransferRelation> =
        dao.getTransferRelations().map { SubwayArchiveMapper.run { it.toDomain() } }

    suspend fun getTimetableProfiles(): List<TimetableProfile> =
        dao.getTimetableProfiles().map { SubwayArchiveMapper.run { it.toDomain() } }

    suspend fun getTimetableSegments(): List<TimetableSegment> =
        dao.getTimetableSegments().map { SubwayArchiveMapper.run { it.toDomain() } }

    suspend fun getTimetableSegments(lineId: String, profileId: String): List<TimetableSegment> =
        dao.getTimetableSegments(lineId, profileId).map { SubwayArchiveMapper.run { it.toDomain() } }

    suspend fun getRoutePresets(): List<RoutePreset> =
        dao.getRoutePresets().map { route ->
            SubwayArchiveMapper.run {
                route.toDomain(dao.getRoutePresetTransfers(route.routeId))
            }
        }

    suspend fun getRoutePreset(routeId: String): RoutePreset? =
        dao.getRoutePreset(routeId)?.let { route ->
            SubwayArchiveMapper.run {
                route.toDomain(dao.getRoutePresetTransfers(route.routeId))
            }
        }

    suspend fun saveRoutePreset(draft: RoutePresetDraft): SaveRoutePresetResult {
        val errors = RoutePresetConnectionValidator().validate(
            draft = draft,
            lines = getLines(),
            transferRelations = getTransferRelations(),
        )
        if (errors.isNotEmpty()) {
            return SaveRoutePresetResult.Failure(errors)
        }

        val now = System.currentTimeMillis()
        val routeId = draft.routeId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        val existing = getRoutePreset(routeId)
        val routeEntity = RoutePresetEntity(
            routeId = routeId,
            name = draft.name.trim(),
            startStationId = draft.startStationId!!.trim(),
            endStationId = draft.endStationId!!.trim(),
            createdAtEpochMillis = existing?.createdAtEpochMillis ?: now,
            updatedAtEpochMillis = now,
        )
        val transferEntities = draft.transferStationIds.mapIndexed { index, stationId ->
            RoutePresetTransferEntity(
                routeId = routeId,
                stationId = stationId,
                transferOrder = index,
            )
        }

        dao.replaceRoutePreset(routeEntity, transferEntities)
        return SaveRoutePresetResult.Success(
            routePreset = getRoutePreset(routeId)
                ?: error("Route preset was not written"),
        )
    }

    suspend fun deleteRoutePreset(routeId: String) {
        dao.deleteRoutePreset(routeId)
    }
}
