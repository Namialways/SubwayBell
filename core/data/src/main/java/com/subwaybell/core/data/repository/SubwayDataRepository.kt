package com.subwaybell.core.data.repository

import androidx.room.withTransaction
import com.subwaybell.core.data.db.SubwayBellDatabase
import com.subwaybell.core.data.db.SubwayBellDao
import com.subwaybell.core.data.db.entity.DirectionOverrideEntity
import com.subwaybell.core.data.db.entity.LineEntity
import com.subwaybell.core.data.db.entity.RoutePresetEntity
import com.subwaybell.core.data.db.entity.RoutePresetTransferEntity
import com.subwaybell.core.data.db.entity.StationEntity
import com.subwaybell.core.data.db.entity.StationGroupEntity
import com.subwaybell.core.data.db.entity.TimetableProfileEntity
import com.subwaybell.core.data.db.entity.TimetableSegmentEntity
import com.subwaybell.core.data.db.entity.TransferRelationEntity
import com.subwaybell.core.data.json.SubwayBellArchive
import com.subwaybell.core.data.json.SubwayBellJsonValidator
import com.subwaybell.core.domain.model.BranchType
import com.subwaybell.core.domain.model.LayoutMode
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
    private val database: SubwayBellDatabase,
    private val validator: SubwayBellJsonValidator = SubwayBellJsonValidator(),
) {
    private val dao: SubwayBellDao = database.subwayBellDao()
    private val lineEditorValidator = LineEditorValidator()
    private val timetableEditorValidator = TimetableEditorValidator()

    fun validateArchive(archive: SubwayBellArchive): List<String> = validator.validate(archive)

    suspend fun replaceWithArchive(archive: SubwayBellArchive) {
        val errors = validateArchive(archive)
        require(errors.isEmpty()) {
            errors.joinToString(separator = "\n", prefix = "地铁数据文件无效:\n")
        }

        val entities = SubwayArchiveMapper.archiveToEntities(archive)
        dao.replaceSubwayData(
            stationGroups = entities.stationGroups,
            lines = entities.lines,
            stations = entities.stations,
            transferRelations = entities.transferRelations,
            timetableProfiles = entities.timetableProfiles,
            timetableSegments = entities.timetableSegments,
            directionOverrides = entities.directionOverrides,
            dataSources = entities.dataSources,
            serviceWindows = entities.serviceWindows,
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
            directionOverrides = dao.getDirectionOverrides(),
            dataSources = dao.getDataSources(),
            serviceWindows = dao.getServiceWindows(),
            routePresets = routePresets,
            routePresetTransfers = routePresets.flatMap { dao.getRoutePresetTransfers(it.routeId) },
        )
    }

    suspend fun hasAnyLines(): Boolean = dao.countLines() > 0

    suspend fun getStationGroups(): List<StationGroup> =
        dao.getStationGroups().map { SubwayArchiveMapper.run { it.toDomain() } }

    suspend fun getStations(): List<Station> =
        dao.getStations().map { SubwayArchiveMapper.run { it.toDomain() } }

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

    suspend fun loadTimetableDraft(lineId: String): TimetableEditorDraft =
        loadTimetableDraftFromDao(lineId)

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

    suspend fun saveLineDraft(draft: LineDraft, confirmDeletion: Boolean = false): SaveLineResult {
        val normalized = lineEditorValidator.normalizeNodeOrders(draft)
        val lineId = normalized.lineId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        val existingLine = getLine(lineId)
        val effectiveDraft = normalized.copy(
            originalBranchType = normalized.originalBranchType ?: existingLine?.branchType,
        )
        val errors = lineEditorValidator.validate(effectiveDraft)
        if (errors.isNotEmpty()) {
            return SaveLineResult.Failure(errors)
        }

        val allStationsById = dao.getStations().associateBy { it.stationId }
        val currentStations = dao.getStationsForLine(lineId)
        val currentStationIds = currentStations.map { it.stationId }.toSet()

        val preparedStations = buildPreparedStations(
            draft = effectiveDraft,
            lineId = lineId,
            allStationsById = allStationsById,
        ) ?: return SaveLineResult.Failure(listOf("站点已属于其他线路"))

        val preparedStationIds = preparedStations.mapTo(mutableSetOf()) { it.station.stationId }
        val removedStationIds = currentStationIds - preparedStationIds
        val impact = collectDeletionImpact(
            lineId = lineId,
            stationIds = removedStationIds,
        )
        if (removedStationIds.isNotEmpty() && !confirmDeletion) {
            return SaveLineResult.RequiresConfirmation(impact)
        }

        val lineEntity = LineEntity(
            lineId = lineId,
            name = effectiveDraft.name.trim(),
            color = effectiveDraft.color.trim(),
            isLoop = effectiveDraft.isLoop,
            branchType = effectiveDraft.originalBranchType?.toArchiveValue() ?: effectiveDraft.branchType.toArchiveValue(),
            layoutMode = effectiveDraft.layoutMode.toArchiveValue(),
        )
        val stationGroups = preparedStations
            .map { it.stationGroup }
            .distinctBy { it.stationGroupId }
        val stations = preparedStations.map { it.station }

        var wroteLine = false
        database.withTransaction {
            if (existingLine != null && dao.getLine(lineId) == null) {
                return@withTransaction
            }

            val currentStations = dao.getStationsForLine(lineId)
            val currentRemovedStationIds = currentStations.map { it.stationId }.toSet() - preparedStationIds
            if (currentRemovedStationIds.isNotEmpty()) {
                val currentImpact = collectDeletionImpact(
                    lineId = lineId,
                    stationIds = currentRemovedStationIds,
                )
                dao.deleteRoutePresetTransfersByRouteIds(currentImpact.routePresetIds)
                dao.deleteRoutePresetsByIds(currentImpact.routePresetIds)
                dao.deleteTimetableSegmentsByIds(currentImpact.timetableSegmentIds)
                dao.deleteDirectionOverridesByIds(currentImpact.directionOverrideIds)
                dao.deleteTransferRelationsByIds(currentImpact.transferRelationIds)
                dao.deleteStationsByIds(currentRemovedStationIds.toList())
            }

            dao.insertStationGroupsIgnore(stationGroups)
            dao.updateStationGroups(stationGroups)
            dao.insertLinesIgnore(listOf(lineEntity))
            dao.updateLines(listOf(lineEntity))

            val existingStations = dao.getStationsForLine(lineId)
            if (existingStations.isNotEmpty()) {
                val tempOffset = existingStations.size + stations.size + 1000
                dao.updateStations(
                    existingStations.map { station ->
                        station.copy(stationOrder = station.stationOrder + tempOffset)
                    },
                )
            }

            dao.insertStationsIgnore(stations)
            dao.updateStations(stations)
            wroteLine = true
        }

        if (!wroteLine) {
            return SaveLineResult.Failure(listOf("未找到线路 $lineId"))
        }

        return SaveLineResult.Success(
            line = getLine(lineId) ?: error("线路未写入"),
        )
    }

    suspend fun deleteLine(lineId: String, confirmDeletion: Boolean = false): SaveLineResult {
        val line = getLine(lineId) ?: return SaveLineResult.Failure(listOf("未找到线路 $lineId"))
        val impact = collectDeletionImpact(
            lineId = lineId,
            stationIds = line.stations.mapTo(mutableSetOf()) { it.stationId },
        )
        if (!confirmDeletion) {
            return SaveLineResult.RequiresConfirmation(impact)
        }

        var deleted = false
        database.withTransaction {
            val currentLine = dao.getLine(lineId) ?: return@withTransaction
            val currentImpact = collectDeletionImpact(
                lineId = lineId,
                stationIds = dao.getStationsForLine(lineId).map { it.stationId }.toSet(),
            )

            dao.deleteRoutePresetTransfersByRouteIds(currentImpact.routePresetIds)
            dao.deleteRoutePresetsByIds(currentImpact.routePresetIds)
            dao.deleteTimetableSegmentsByIds(currentImpact.timetableSegmentIds)
            dao.deleteDirectionOverridesByIds(currentImpact.directionOverrideIds)
            dao.deleteTransferRelationsByIds(currentImpact.transferRelationIds)
            dao.deleteStationsByIds(currentImpact.stationIds)
            dao.deleteLineById(lineId)
            deleted = currentLine.lineId == lineId
        }

        if (!deleted) {
            return SaveLineResult.Failure(listOf("未找到线路 $lineId"))
        }

        return SaveLineResult.Success(line = line)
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
                ?: error("路线方案未写入"),
        )
    }

    suspend fun saveTimetableDraft(lineId: String, draft: TimetableEditorDraft): SaveTimetableResult {
        return try {
            database.withTransaction {
                val lineDraft = buildTimetableLineDraft(lineId)
                    ?: return@withTransaction SaveTimetableResult.Failure(listOf(missingLineError(lineId)))
                val validation = timetableEditorValidator.validateForSave(draft, listOf(lineDraft))
                if (validation is SaveTimetableResult.Failure) {
                    return@withTransaction validation
                }
                val normalized = (validation as SaveTimetableResult.Success).draft
                val profileEntities = normalized.profiles.map { it.toEntity() }
                val segmentEntities = normalized.segments.map { it.toEntity() }
                val segmentIds = segmentEntities.mapTo(mutableSetOf()) { it.segmentId }
                val profileIds = profileEntities.mapTo(mutableSetOf()) { it.profileId }
                val existingSegments = dao.getTimetableSegmentsForLine(lineId)
                val existingSegmentIds = existingSegments.mapTo(mutableSetOf()) { it.segmentId }
                val existingProfileIdsForLine = existingSegments.mapTo(mutableSetOf()) { it.profileId }

                val foreignSegmentId = dao.getTimetableSegments()
                    .firstOrNull { it.segmentId in segmentIds && it.lineId != lineId }
                if (foreignSegmentId != null) {
                    return@withTransaction SaveTimetableResult.Failure(listOf(duplicateForeignSegmentError(foreignSegmentId)))
                }

                val staleSegmentIds = existingSegmentIds - segmentIds
                if (staleSegmentIds.isNotEmpty()) {
                    dao.deleteTimetableSegmentsForLineByIds(lineId, staleSegmentIds.toList())
                }

                dao.insertTimetableProfilesIgnore(profileEntities)
                val profileUpdateCount = dao.updateTimetableProfiles(profileEntities)
                if (profileUpdateCount != profileEntities.size) {
                    throw TimetableWriteRollback(writeCountError("profile"))
                }

                dao.insertTimetableSegmentsIgnore(segmentEntities)
                segmentEntities.forEach { segment ->
                    val updateCount = dao.updateTimetableSegmentForLine(
                        segmentId = segment.segmentId,
                        lineId = lineId,
                        profileId = segment.profileId,
                        fromStationId = segment.fromStationId,
                        toStationId = segment.toStationId,
                        direction = segment.direction,
                        durationSeconds = segment.durationSeconds,
                        sourceType = segment.sourceType,
                        isUserCalibrated = segment.isUserCalibrated,
                    )
                    if (updateCount != 1) {
                        throw TimetableWriteRollback(
                            writeCountError(
                                entityType = "segment",
                                entityId = segment.segmentId,
                            ),
                        )
                    }
                }

                val profileIdsToCheck = (existingProfileIdsForLine + profileIds).filter {
                    dao.countTimetableSegmentsForProfile(it) == 0
                }
                if (profileIdsToCheck.isNotEmpty()) {
                    dao.deleteTimetableProfilesByIds(profileIdsToCheck)
                }

                SaveTimetableResult.Success(loadTimetableDraftFromDao(lineId))
            }
        } catch (error: TimetableWriteRollback) {
            SaveTimetableResult.Failure(listOf(error.validationError))
        }
    }

    suspend fun deleteRoutePreset(routeId: String) {
        dao.deleteRoutePreset(routeId)
    }

    private suspend fun collectDeletionImpact(
        lineId: String,
        stationIds: Set<String>,
    ): DeletionImpact {
        val stationIdSet = stationIds.toSet()
        val transferRelationIds = dao.getTransferRelations()
            .filter {
                it.fromLineId == lineId ||
                    it.toLineId == lineId ||
                    it.fromStationId in stationIdSet ||
                    it.toStationId in stationIdSet
            }
            .map { it.transferId }
            .sorted()
        val timetableSegmentIds = dao.getTimetableSegments()
            .filter {
                it.lineId == lineId ||
                    it.fromStationId in stationIdSet ||
                    it.toStationId in stationIdSet
            }
            .map { it.segmentId }
            .sorted()
        val directionOverrideIds = dao.getDirectionOverrides()
            .filter {
                it.lineId == lineId ||
                    it.fromStationId in stationIdSet ||
                    it.toStationId in stationIdSet
            }
            .map { it.overrideId }
            .sorted()
        val routePresetIds = buildList {
            for (route in dao.getRoutePresets()) {
                val transfers = dao.getRoutePresetTransfers(route.routeId)
                if (
                    route.startStationId in stationIdSet ||
                    route.endStationId in stationIdSet ||
                    transfers.any { transfer -> transfer.stationId in stationIdSet }
                ) {
                    add(route.routeId)
                }
            }
        }.sorted()

        return DeletionImpact(
            lineId = lineId,
            stationIds = stationIds.sorted(),
            transferRelationIds = transferRelationIds,
            timetableSegmentIds = timetableSegmentIds,
            directionOverrideIds = directionOverrideIds,
            routePresetIds = routePresetIds,
        )
    }

    private suspend fun buildTimetableLineDraft(lineId: String): TimetableEditorLineDraft? {
        val line = dao.getLine(lineId) ?: return null
        return TimetableEditorLineDraft(
            lineId = line.lineId,
            isLoop = line.isLoop,
            stationIdsByOrder = dao.getStationsForLine(lineId)
                .sortedBy { it.stationOrder }
                .map { it.stationId },
        )
    }

    private suspend fun loadTimetableDraftFromDao(lineId: String): TimetableEditorDraft =
        TimetableEditorDraft(
            profiles = dao.getTimetableProfiles().map { it.toDraft() },
            segments = dao.getTimetableSegmentsForLine(lineId).map { it.toDraft() },
        )

    private fun missingLineError(lineId: String): TimetableValidationError =
        TimetableValidationError(
            code = TimetableValidationErrorCode.MissingLineId,
            message = "未找到线路 $lineId",
            lineId = lineId,
        )

    private fun duplicateForeignSegmentError(segment: TimetableSegmentEntity): TimetableValidationError =
        TimetableValidationError(
            code = TimetableValidationErrorCode.DuplicateSegmentId,
            message = "区间 ${segment.segmentId} 已属于线路 ${segment.lineId}",
            entityId = segment.segmentId,
            lineId = segment.lineId,
            profileId = segment.profileId,
        )

    private fun writeCountError(
        entityType: String,
        entityId: String? = null,
    ): TimetableValidationError {
        val entityLabel = when (entityType) {
            "profile" -> "时刻表"
            "segment" -> "区间"
            else -> entityType
        }
        val message = buildString {
            append(entityLabel).append("写入没有影响预期数据")
            if (entityId != null) append(": ").append(entityId)
        }
        return TimetableValidationError(
            code = TimetableValidationErrorCode.DuplicateSegmentId,
            message = message,
            entityId = entityId,
        )
    }

    private suspend fun buildPreparedStations(
        draft: LineDraft,
        lineId: String,
        allStationsById: Map<String, StationEntity>,
    ): List<PreparedStation>? {
        val preparedStations = mutableListOf<PreparedStation>()
        for (node in draft.nodes) {
            val stationId = node.stationId.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
            val stationGroupId = node.stationGroupId.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
            val existingStation = allStationsById[stationId]
            if (existingStation != null && existingStation.lineId != lineId) {
                return null
            }

            val stationGroup = StationGroupEntity(
                stationGroupId = stationGroupId,
                displayName = node.name,
                aliases = node.aliases,
                latitude = node.latitude,
                longitude = node.longitude,
                radiusMeters = node.radiusMeters,
            )
            val station = StationEntity(
                stationId = stationId,
                stationGroupId = stationGroupId,
                lineId = lineId,
                name = node.name,
                aliases = node.aliases,
                stationOrder = node.order,
                latitude = node.latitude,
                longitude = node.longitude,
                radiusMeters = node.radiusMeters,
                isTransferStation = node.isTransferStation,
                layoutX = node.layout.x,
                layoutY = node.layout.y,
            )
            preparedStations += PreparedStation(stationGroup = stationGroup, station = station)
        }
        return preparedStations
    }

    private fun DeletionImpact.hasDependencies(): Boolean =
        transferRelationIds.isNotEmpty() ||
            timetableSegmentIds.isNotEmpty() ||
            directionOverrideIds.isNotEmpty() ||
            routePresetIds.isNotEmpty()

    private fun BranchType.toArchiveValue(): String =
        when (this) {
            BranchType.None -> "none"
            BranchType.Branch -> "branch"
        }

    private fun LayoutMode.toArchiveValue(): String =
        when (this) {
            LayoutMode.Horizontal -> "horizontal"
            LayoutMode.Vertical -> "vertical"
        }

    private fun TimetableProfileEntity.toDraft(): TimetableProfileDraft =
        TimetableProfileDraft(
            profileId = profileId,
            name = name,
            ruleType = TimetableRuleType.fromStoredValue(ruleType),
            isDefault = isDefault,
        )

    private fun TimetableSegmentEntity.toDraft(): TimetableSegmentDraft =
        TimetableSegmentDraft(
            segmentId = segmentId,
            lineId = lineId,
            profileId = profileId,
            fromStationId = fromStationId,
            toStationId = toStationId,
            direction = direction,
            durationSeconds = durationSeconds,
            sourceType = sourceType,
            isUserCalibrated = isUserCalibrated,
        )

    private fun TimetableProfileDraft.toEntity(): TimetableProfileEntity =
        TimetableProfileEntity(
            profileId = profileId,
            name = name.trim(),
            ruleType = ruleType.storedValue,
            isDefault = isDefault,
        )

    private fun TimetableSegmentDraft.toEntity(): TimetableSegmentEntity =
        TimetableSegmentEntity(
            segmentId = segmentId,
            lineId = lineId,
            profileId = profileId,
            fromStationId = fromStationId,
            toStationId = toStationId,
            direction = direction.lowercase(),
            durationSeconds = durationSeconds,
            sourceType = sourceType,
            isUserCalibrated = isUserCalibrated,
        )

    private data class PreparedStation(
        val stationGroup: StationGroupEntity,
        val station: StationEntity,
    )

    private class TimetableWriteRollback(
        val validationError: TimetableValidationError,
    ) : RuntimeException(validationError.message)
}
