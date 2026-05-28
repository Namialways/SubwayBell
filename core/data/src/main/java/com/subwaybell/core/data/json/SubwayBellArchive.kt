package com.subwaybell.core.data.json

import kotlinx.serialization.Serializable

@Serializable
data class SubwayBellArchive(
    val schemaVersion: Int,
    val exportedAt: String,
    val settings: ArchiveSettings,
    val stationGroups: List<ArchiveStationGroup>,
    val lines: List<ArchiveLine>,
    val transferRelations: List<ArchiveTransferRelation>,
    val timetableProfiles: List<ArchiveTimetableProfile>,
    val timetableSegments: List<ArchiveTimetableSegment>,
    val directionOverrides: List<ArchiveDirectionOverride> = emptyList(),
    val dataSources: List<ArchiveDataSource> = emptyList(),
    val serviceWindows: List<ArchiveServiceWindow> = emptyList(),
    val routePresets: List<ArchiveRoutePreset>,
)

@Serializable
data class ArchiveSettings(
    val advanceStationCount: Int,
    val transferAlertMode: String,
    val destinationAlertMode: String,
    val calendarMode: String,
    val locationTickSeconds: Int,
    val enableTransferLocationCorrection: Boolean = true,
    val enableDestinationLocationCorrection: Boolean = true,
)

@Serializable
data class ArchiveStationGroup(
    val stationGroupId: String,
    val displayName: String,
    val aliases: List<String>,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val radiusMeters: Int = 250,
)

@Serializable
data class ArchiveLine(
    val lineId: String,
    val name: String,
    val color: String,
    val isLoop: Boolean = false,
    val branchType: String = "none",
    val layoutMode: String = "horizontal",
    val stations: List<ArchiveStation>,
)

@Serializable
data class ArchiveStation(
    val stationId: String,
    val stationGroupId: String,
    val name: String,
    val aliases: List<String>,
    val order: Int,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val radiusMeters: Int = 250,
    val isTransferStation: Boolean = false,
    val layout: ArchiveStationLayout = ArchiveStationLayout(),
)

@Serializable
data class ArchiveStationLayout(
    val x: Int = 0,
    val y: Int = 0,
)

@Serializable
data class ArchiveTransferRelation(
    val transferId: String,
    val fromStationId: String,
    val toStationId: String,
    val fromLineId: String,
    val toLineId: String,
    val walkingMinutes: Int,
    val samePlatform: Boolean = false,
    val notes: String? = null,
)

@Serializable
data class ArchiveTimetableProfile(
    val profileId: String,
    val name: String,
    val ruleType: String,
    val isDefault: Boolean = false,
)

@Serializable
data class ArchiveTimetableSegment(
    val segmentId: String,
    val lineId: String,
    val profileId: String,
    val fromStationId: String,
    val toStationId: String,
    val direction: String,
    val durationSeconds: Int,
    val sourceType: String = "unknown",
    val isUserCalibrated: Boolean = false,
)

@Serializable
data class ArchiveDirectionOverride(
    val overrideId: String,
    val lineId: String,
    val fromStationId: String,
    val toStationId: String,
    val selectedDirection: String,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
)

@Serializable
data class ArchiveDataSource(
    val sourceId: String,
    val operator: String,
    val url: String,
    val fetchedAt: String,
    val contentHash: String,
    val notes: String? = null,
)

@Serializable
data class ArchiveServiceWindow(
    val windowId: String,
    val lineId: String,
    val profileId: String,
    val direction: String,
    val stationId: String,
    val terminalStationId: String,
    val serviceKind: String,
    val firstTrain: String? = null,
    val lastTrain: String? = null,
    val sourceId: String,
)

@Serializable
data class ArchiveRoutePreset(
    val routeId: String,
    val name: String,
    val startStationId: String,
    val transferStationIds: List<String>,
    val endStationId: String,
    val createdAt: Long,
    val updatedAt: Long,
)
