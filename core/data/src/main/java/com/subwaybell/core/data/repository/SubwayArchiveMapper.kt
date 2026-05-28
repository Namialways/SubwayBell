package com.subwaybell.core.data.repository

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
import com.subwaybell.core.data.json.ArchiveDataSource
import com.subwaybell.core.data.json.ArchiveServiceWindow
import com.subwaybell.core.data.json.ArchiveLine
import com.subwaybell.core.data.json.ArchiveDirectionOverride
import com.subwaybell.core.data.json.ArchiveRoutePreset
import com.subwaybell.core.data.json.ArchiveSettings
import com.subwaybell.core.data.json.ArchiveStation
import com.subwaybell.core.data.json.ArchiveStationGroup
import com.subwaybell.core.data.json.ArchiveStationLayout
import com.subwaybell.core.data.json.ArchiveTimetableProfile
import com.subwaybell.core.data.json.ArchiveTimetableSegment
import com.subwaybell.core.data.json.ArchiveTransferRelation
import com.subwaybell.core.data.json.SubwayBellArchive
import com.subwaybell.core.domain.model.AlertMode
import com.subwaybell.core.domain.model.BranchType
import com.subwaybell.core.domain.model.CalendarMode
import com.subwaybell.core.domain.model.DirectionOverride
import com.subwaybell.core.domain.model.LayoutMode
import com.subwaybell.core.domain.model.Line
import com.subwaybell.core.domain.model.ReminderSettings
import com.subwaybell.core.domain.model.RoutePreset
import com.subwaybell.core.domain.model.Station
import com.subwaybell.core.domain.model.StationGroup
import com.subwaybell.core.domain.model.StationLayout
import com.subwaybell.core.domain.model.TimetableProfile
import com.subwaybell.core.domain.model.TimetableRuleType
import com.subwaybell.core.domain.model.TimetableSegment
import com.subwaybell.core.domain.model.TransferRelation
import com.subwaybell.core.domain.model.TravelDirection

object SubwayArchiveMapper {
    private const val SchemaVersion = 3

    fun archiveToEntities(archive: SubwayBellArchive): SubwayDataEntities {
        val lines = archive.lines.map {
            LineEntity(
                lineId = it.lineId,
                name = it.name,
                color = it.color,
                isLoop = it.isLoop,
                branchType = it.branchType,
                layoutMode = it.layoutMode,
            )
        }

        val stations = archive.lines.flatMap { line ->
            line.stations.map { station ->
                StationEntity(
                    stationId = station.stationId,
                    stationGroupId = station.stationGroupId,
                    lineId = line.lineId,
                    name = station.name,
                    aliases = station.aliases,
                    stationOrder = station.order,
                    latitude = station.latitude,
                    longitude = station.longitude,
                    radiusMeters = station.radiusMeters,
                    isTransferStation = station.isTransferStation,
                    layoutX = station.layout.x,
                    layoutY = station.layout.y,
                )
            }
        }

        val routePresetTransfers = archive.routePresets.flatMap { route ->
            route.transferStationIds.mapIndexed { index, stationId ->
                RoutePresetTransferEntity(
                    routeId = route.routeId,
                    stationId = stationId,
                    transferOrder = index,
                )
            }
        }

        return SubwayDataEntities(
            stationGroups = archive.stationGroups.map {
                StationGroupEntity(
                    stationGroupId = it.stationGroupId,
                    displayName = it.displayName,
                    aliases = it.aliases,
                    latitude = it.latitude,
                    longitude = it.longitude,
                    radiusMeters = it.radiusMeters,
                )
            },
            lines = lines,
            stations = stations,
            transferRelations = archive.transferRelations.map {
                TransferRelationEntity(
                    transferId = it.transferId,
                    fromStationId = it.fromStationId,
                    toStationId = it.toStationId,
                    fromLineId = it.fromLineId,
                    toLineId = it.toLineId,
                    walkingMinutes = it.walkingMinutes,
                    samePlatform = it.samePlatform,
                    notes = it.notes,
                )
            },
            timetableProfiles = archive.timetableProfiles.map {
                TimetableProfileEntity(
                    profileId = it.profileId,
                    name = it.name,
                    ruleType = it.ruleType,
                    isDefault = it.isDefault,
                )
            },
            timetableSegments = archive.timetableSegments.map {
                TimetableSegmentEntity(
                    segmentId = it.segmentId,
                    lineId = it.lineId,
                    profileId = it.profileId,
                    fromStationId = it.fromStationId,
                    toStationId = it.toStationId,
                    direction = it.direction,
                    durationSeconds = it.durationSeconds,
                    sourceType = it.sourceType,
                    isUserCalibrated = it.isUserCalibrated,
                )
            },
            directionOverrides = archive.directionOverrides.map { it.toEntity() },
            dataSources = archive.dataSources.map { it.toEntity() },
            serviceWindows = archive.serviceWindows.map { it.toEntity() },
            routePresets = archive.routePresets.map {
                RoutePresetEntity(
                    routeId = it.routeId,
                    name = it.name,
                    startStationId = it.startStationId,
                    endStationId = it.endStationId,
                    createdAtEpochMillis = it.createdAt,
                    updatedAtEpochMillis = it.updatedAt,
                )
            },
            routePresetTransfers = routePresetTransfers,
        )
    }

    fun ArchiveSettings.toDomain(): ReminderSettings =
        ReminderSettings(
            advanceStationCount = advanceStationCount,
            transferAlertMode = transferAlertMode.toAlertMode(),
            destinationAlertMode = destinationAlertMode.toAlertMode(),
            enableTransferLocationCorrection = enableTransferLocationCorrection,
            enableDestinationLocationCorrection = enableDestinationLocationCorrection,
            calendarMode = calendarMode.toCalendarMode(),
            locationTickSeconds = locationTickSeconds,
        )

    fun entitiesToArchive(
        exportedAt: String,
        settings: ReminderSettings,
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
    ): SubwayBellArchive {
        val stationsByLine = stations.groupBy { it.lineId }
        val transfersByRoute = routePresetTransfers.groupBy { it.routeId }

        return SubwayBellArchive(
            schemaVersion = SchemaVersion,
            exportedAt = exportedAt,
            settings = settings.toArchiveSettings(),
            stationGroups = stationGroups.map { it.toArchiveStationGroup() },
            lines = lines.map { line ->
                ArchiveLine(
                    lineId = line.lineId,
                    name = line.name,
                    color = line.color,
                    isLoop = line.isLoop,
                    branchType = line.branchType,
                    layoutMode = line.layoutMode,
                    stations = stationsByLine[line.lineId]
                        .orEmpty()
                        .sortedBy { it.stationOrder }
                        .map { it.toArchiveStation() },
                )
            },
            transferRelations = transferRelations.map { it.toArchiveTransferRelation() },
            timetableProfiles = timetableProfiles.map { it.toArchiveTimetableProfile() },
            timetableSegments = timetableSegments.map { it.toArchiveTimetableSegment() },
            directionOverrides = directionOverrides.map { it.toArchiveDirectionOverride() },
            dataSources = dataSources.map { it.toArchiveDataSource() },
            serviceWindows = serviceWindows.map { it.toArchiveServiceWindow() },
            routePresets = routePresets.map { route ->
                ArchiveRoutePreset(
                    routeId = route.routeId,
                    name = route.name,
                    startStationId = route.startStationId,
                    transferStationIds = transfersByRoute[route.routeId]
                        .orEmpty()
                        .sortedBy { it.transferOrder }
                        .map { it.stationId },
                    endStationId = route.endStationId,
                    createdAt = route.createdAtEpochMillis,
                    updatedAt = route.updatedAtEpochMillis,
                )
            },
        )
    }

    fun LineEntity.toDomain(stations: List<StationEntity>): Line =
        Line(
            lineId = lineId,
            name = name,
            color = color,
            isLoop = isLoop,
            branchType = branchType.toBranchType(),
            stations = stations.sortedBy { it.stationOrder }.map { it.toDomain() },
            layoutMode = layoutMode.toLayoutMode(),
        )

    fun StationEntity.toDomain(): Station =
        Station(
            stationId = stationId,
            stationGroupId = stationGroupId,
            lineId = lineId,
            name = name,
            aliases = aliases,
            order = stationOrder,
            latitude = latitude,
            longitude = longitude,
            radiusMeters = radiusMeters,
            isTransferStation = isTransferStation,
            layout = StationLayout(layoutX, layoutY),
        )

    fun StationGroupEntity.toDomain(): StationGroup =
        StationGroup(
            stationGroupId = stationGroupId,
            displayName = displayName,
            aliases = aliases,
            latitude = latitude,
            longitude = longitude,
            radiusMeters = radiusMeters,
        )

    fun TransferRelationEntity.toDomain(): TransferRelation =
        TransferRelation(
            transferId = transferId,
            fromStationId = fromStationId,
            toStationId = toStationId,
            fromLineId = fromLineId,
            toLineId = toLineId,
            walkingMinutes = walkingMinutes,
            samePlatform = samePlatform,
            notes = notes,
        )

    fun TimetableProfileEntity.toDomain(): TimetableProfile =
        TimetableProfile(
            profileId = profileId,
            name = name,
            ruleType = ruleType.toTimetableRuleType(),
            isDefault = isDefault,
        )

    fun TimetableSegmentEntity.toDomain(): TimetableSegment =
        TimetableSegment(
            segmentId = segmentId,
            lineId = lineId,
            profileId = profileId,
            fromStationId = fromStationId,
            toStationId = toStationId,
            direction = direction.toTravelDirection(),
            durationSeconds = durationSeconds,
            sourceType = sourceType,
            isUserCalibrated = isUserCalibrated,
        )

    fun RoutePresetEntity.toDomain(transfers: List<RoutePresetTransferEntity>): RoutePreset =
        RoutePreset(
            routeId = routeId,
            name = name,
            startStationId = startStationId,
            transferStationIds = transfers.sortedBy { it.transferOrder }.map { it.stationId },
            endStationId = endStationId,
            createdAtEpochMillis = createdAtEpochMillis,
            updatedAtEpochMillis = updatedAtEpochMillis,
        )

    fun DirectionOverrideEntity.toDomain(): DirectionOverride =
        DirectionOverride(
            overrideId = overrideId,
            lineId = lineId,
            fromStationId = fromStationId,
            toStationId = toStationId,
            selectedDirection = selectedDirection.toTravelDirection(),
            createdAtEpochMillis = createdAtEpochMillis,
            updatedAtEpochMillis = updatedAtEpochMillis,
        )

    fun DirectionOverride.toEntity(): DirectionOverrideEntity =
        DirectionOverrideEntity(
            overrideId = overrideId,
            lineId = lineId,
            fromStationId = fromStationId,
            toStationId = toStationId,
            selectedDirection = selectedDirection.toArchiveValue(),
            createdAtEpochMillis = createdAtEpochMillis,
            updatedAtEpochMillis = updatedAtEpochMillis,
        )

    private fun StationGroupEntity.toArchiveStationGroup(): ArchiveStationGroup =
        ArchiveStationGroup(
            stationGroupId = stationGroupId,
            displayName = displayName,
            aliases = aliases,
            latitude = latitude,
            longitude = longitude,
            radiusMeters = radiusMeters,
        )

    private fun StationEntity.toArchiveStation(): ArchiveStation =
        ArchiveStation(
            stationId = stationId,
            stationGroupId = stationGroupId,
            name = name,
            aliases = aliases,
            order = stationOrder,
            latitude = latitude,
            longitude = longitude,
            radiusMeters = radiusMeters,
            isTransferStation = isTransferStation,
            layout = ArchiveStationLayout(layoutX, layoutY),
        )

    private fun TransferRelationEntity.toArchiveTransferRelation(): ArchiveTransferRelation =
        ArchiveTransferRelation(
            transferId = transferId,
            fromStationId = fromStationId,
            toStationId = toStationId,
            fromLineId = fromLineId,
            toLineId = toLineId,
            walkingMinutes = walkingMinutes,
            samePlatform = samePlatform,
            notes = notes,
        )

    private fun TimetableProfileEntity.toArchiveTimetableProfile(): ArchiveTimetableProfile =
        ArchiveTimetableProfile(
            profileId = profileId,
            name = name,
            ruleType = ruleType,
            isDefault = isDefault,
        )

    private fun TimetableSegmentEntity.toArchiveTimetableSegment(): ArchiveTimetableSegment =
        ArchiveTimetableSegment(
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

    private fun DirectionOverrideEntity.toArchiveDirectionOverride(): ArchiveDirectionOverride =
        ArchiveDirectionOverride(
            overrideId = overrideId,
            lineId = lineId,
            fromStationId = fromStationId,
            toStationId = toStationId,
            selectedDirection = selectedDirection,
            createdAtEpochMillis = createdAtEpochMillis,
            updatedAtEpochMillis = updatedAtEpochMillis,
        )

    private fun DataSourceEntity.toArchiveDataSource(): ArchiveDataSource =
        ArchiveDataSource(
            sourceId = sourceId,
            operator = operator,
            url = url,
            fetchedAt = fetchedAt,
            contentHash = contentHash,
            notes = notes,
        )

    private fun ServiceWindowEntity.toArchiveServiceWindow(): ArchiveServiceWindow =
        ArchiveServiceWindow(
            windowId = windowId,
            lineId = lineId,
            profileId = profileId,
            direction = direction,
            stationId = stationId,
            terminalStationId = terminalStationId,
            serviceKind = serviceKind,
            firstTrain = firstTrain,
            lastTrain = lastTrain,
            sourceId = sourceId,
        )

    private fun ArchiveDirectionOverride.toEntity(): DirectionOverrideEntity =
        DirectionOverrideEntity(
            overrideId = overrideId,
            lineId = lineId,
            fromStationId = fromStationId,
            toStationId = toStationId,
            selectedDirection = selectedDirection,
            createdAtEpochMillis = createdAtEpochMillis,
            updatedAtEpochMillis = updatedAtEpochMillis,
        )

    private fun ArchiveDataSource.toEntity(): DataSourceEntity =
        DataSourceEntity(
            sourceId = sourceId,
            operator = operator,
            url = url,
            fetchedAt = fetchedAt,
            contentHash = contentHash,
            notes = notes,
        )

    private fun ArchiveServiceWindow.toEntity(): ServiceWindowEntity =
        ServiceWindowEntity(
            windowId = windowId,
            lineId = lineId,
            profileId = profileId,
            direction = direction,
            stationId = stationId,
            terminalStationId = terminalStationId,
            serviceKind = serviceKind,
            firstTrain = firstTrain,
            lastTrain = lastTrain,
            sourceId = sourceId,
        )

    private fun ReminderSettings.toArchiveSettings(): ArchiveSettings =
        ArchiveSettings(
            advanceStationCount = advanceStationCount,
            transferAlertMode = transferAlertMode.toArchiveValue(),
            destinationAlertMode = destinationAlertMode.toArchiveValue(),
            calendarMode = calendarMode.toArchiveValue(),
            locationTickSeconds = locationTickSeconds,
            enableTransferLocationCorrection = enableTransferLocationCorrection,
            enableDestinationLocationCorrection = enableDestinationLocationCorrection,
        )

    private fun String.toAlertMode(): AlertMode =
        when (lowercase()) {
            "sound" -> AlertMode.Sound
            else -> AlertMode.Vibrate
        }

    private fun String.toCalendarMode(): CalendarMode =
        when (lowercase()) {
            "weekday", "workday" -> CalendarMode.Workday
            "weekend" -> CalendarMode.Weekend
            "holiday" -> CalendarMode.Holiday
            "special" -> CalendarMode.Special
            else -> CalendarMode.Auto
        }

    private fun String.toBranchType(): BranchType =
        when (lowercase()) {
            "branch" -> BranchType.Branch
            else -> BranchType.None
        }

    private fun String.toLayoutMode(): LayoutMode =
        when (lowercase()) {
            "vertical" -> LayoutMode.Vertical
            else -> LayoutMode.Horizontal
        }

    private fun String.toTimetableRuleType(): TimetableRuleType =
        when (lowercase()) {
            "weekend" -> TimetableRuleType.Weekend
            "holiday" -> TimetableRuleType.Holiday
            "special" -> TimetableRuleType.Special
            else -> TimetableRuleType.Weekday
        }

    private fun String.toTravelDirection(): TravelDirection =
        when (lowercase()) {
            "backward" -> TravelDirection.Backward
            else -> TravelDirection.Forward
        }

    private fun AlertMode.toArchiveValue(): String =
        when (this) {
            AlertMode.Vibrate -> "vibrate"
            AlertMode.Sound -> "sound"
        }

    private fun CalendarMode.toArchiveValue(): String =
        when (this) {
            CalendarMode.Auto -> "auto"
            CalendarMode.Workday -> "weekday"
            CalendarMode.Weekend -> "weekend"
            CalendarMode.Holiday -> "holiday"
            CalendarMode.Special -> "special"
        }

    private fun TravelDirection.toArchiveValue(): String =
        when (this) {
            TravelDirection.Forward -> "forward"
            TravelDirection.Backward -> "backward"
        }
}

data class SubwayDataEntities(
    val stationGroups: List<StationGroupEntity>,
    val lines: List<LineEntity>,
    val stations: List<StationEntity>,
    val transferRelations: List<TransferRelationEntity>,
    val timetableProfiles: List<TimetableProfileEntity>,
    val timetableSegments: List<TimetableSegmentEntity>,
    val directionOverrides: List<DirectionOverrideEntity>,
    val dataSources: List<DataSourceEntity>,
    val serviceWindows: List<ServiceWindowEntity>,
    val routePresets: List<RoutePresetEntity>,
    val routePresetTransfers: List<RoutePresetTransferEntity>,
)
