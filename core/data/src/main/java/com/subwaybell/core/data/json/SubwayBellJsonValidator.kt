package com.subwaybell.core.data.json

import com.subwaybell.core.data.repository.LineEditorNodeInput
import com.subwaybell.core.data.repository.LineEditorValidator

class SubwayBellJsonValidator {
    private val lineEditorValidator = LineEditorValidator()

    fun validate(archive: SubwayBellArchive): List<String> = buildList {
        if (archive.schemaVersion !in SUPPORTED_SCHEMA_VERSIONS) {
            add("Unsupported schemaVersion: ${archive.schemaVersion}")
        }

        validateSettings(archive.settings).forEach(::add)

        addDuplicateErrors("stationGroupId", archive.stationGroups.map { it.stationGroupId })
        addDuplicateErrors("lineId", archive.lines.map { it.lineId })
        addDuplicateErrors("transferId", archive.transferRelations.map { it.transferId })
        addDuplicateErrors("profileId", archive.timetableProfiles.map { it.profileId })
        addDuplicateErrors("segmentId", archive.timetableSegments.map { it.segmentId })
        addDuplicateErrors("overrideId", archive.directionOverrides.map { it.overrideId })
        addDuplicateErrors(
            "directionOverride",
            archive.directionOverrides.map { "${it.lineId}|${it.fromStationId}|${it.toStationId}" },
        )
        addDuplicateErrors("routeId", archive.routePresets.map { it.routeId })

        val stationIds = archive.lines.flatMap { it.stations }.map { it.stationId }.toSet()
        val stationLineIds = archive.lines.flatMap { line ->
            line.stations.map { station -> station.stationId to line.lineId }
        }.toMap()
        addDuplicateErrors("stationId", archive.lines.flatMap { it.stations }.map { it.stationId })

        archive.lines.forEach { line ->
            lineEditorValidator.validateLine(
                lineId = line.lineId,
                layoutMode = line.layoutMode,
                branchType = line.branchType,
                nodes = line.stations.map { it.toLineEditorNodeInput() },
            ).forEach(::add)
            line.stations.forEach { station ->
                if (archive.stationGroups.none { it.stationGroupId == station.stationGroupId }) {
                    add("Station ${station.stationId} references missing stationGroupId ${station.stationGroupId}")
                }
            }
        }

        val lineIds = archive.lines.map { it.lineId }.toSet()
        archive.transferRelations.forEach { transfer ->
            if (transfer.walkingMinutes < 0) {
                add("Transfer ${transfer.transferId} has negative walkingMinutes")
            }
            if (transfer.fromStationId !in stationIds) {
                add("Transfer ${transfer.transferId} references missing fromStationId ${transfer.fromStationId}")
            }
            if (transfer.toStationId !in stationIds) {
                add("Transfer ${transfer.transferId} references missing toStationId ${transfer.toStationId}")
            }
            if (transfer.fromLineId !in lineIds) {
                add("Transfer ${transfer.transferId} references missing fromLineId ${transfer.fromLineId}")
            }
            if (transfer.toLineId !in lineIds) {
                add("Transfer ${transfer.transferId} references missing toLineId ${transfer.toLineId}")
            }
            if (stationLineIds[transfer.fromStationId] != null && stationLineIds[transfer.fromStationId] != transfer.fromLineId) {
                add("Transfer ${transfer.transferId} fromStationId ${transfer.fromStationId} is not on fromLineId ${transfer.fromLineId}")
            }
            if (stationLineIds[transfer.toStationId] != null && stationLineIds[transfer.toStationId] != transfer.toLineId) {
                add("Transfer ${transfer.transferId} toStationId ${transfer.toStationId} is not on toLineId ${transfer.toLineId}")
            }
        }

        val profileIds = archive.timetableProfiles.map { it.profileId }.toSet()
        archive.timetableProfiles.forEach { profile ->
            if (profile.ruleType.lowercase() !in VALID_RULE_TYPES) {
                add("Profile ${profile.profileId} has invalid ruleType ${profile.ruleType}")
            }
        }
        archive.timetableSegments.forEach { segment ->
            if (segment.direction.lowercase() !in VALID_DIRECTIONS) {
                add("Segment ${segment.segmentId} has invalid direction ${segment.direction}")
            }
            if (segment.lineId !in lineIds) {
                add("Segment ${segment.segmentId} references missing lineId ${segment.lineId}")
            }
            if (segment.profileId !in profileIds) {
                add("Segment ${segment.segmentId} references missing profileId ${segment.profileId}")
            }
            if (segment.fromStationId !in stationIds) {
                add("Segment ${segment.segmentId} references missing fromStationId ${segment.fromStationId}")
            }
            if (segment.toStationId !in stationIds) {
                add("Segment ${segment.segmentId} references missing toStationId ${segment.toStationId}")
            }
            if (stationLineIds[segment.fromStationId] != null && stationLineIds[segment.fromStationId] != segment.lineId) {
                add("Segment ${segment.segmentId} fromStationId ${segment.fromStationId} is not on lineId ${segment.lineId}")
            }
            if (stationLineIds[segment.toStationId] != null && stationLineIds[segment.toStationId] != segment.lineId) {
                add("Segment ${segment.segmentId} toStationId ${segment.toStationId} is not on lineId ${segment.lineId}")
            }
            if (segment.durationSeconds <= 0) {
                add("Segment ${segment.segmentId} has non-positive duration")
            }
        }

        archive.directionOverrides.forEach { override ->
            if (override.selectedDirection.lowercase() !in VALID_DIRECTIONS) {
                add("Direction override ${override.overrideId} has invalid selectedDirection ${override.selectedDirection}")
            }
            if (override.lineId !in lineIds) {
                add("Direction override ${override.overrideId} references missing lineId ${override.lineId}")
            }
            if (override.fromStationId !in stationIds) {
                add("Direction override ${override.overrideId} references missing fromStationId ${override.fromStationId}")
            }
            if (override.toStationId !in stationIds) {
                add("Direction override ${override.overrideId} references missing toStationId ${override.toStationId}")
            }
            if (stationLineIds[override.fromStationId] != null && stationLineIds[override.fromStationId] != override.lineId) {
                add("Direction override ${override.overrideId} fromStationId ${override.fromStationId} is not on lineId ${override.lineId}")
            }
            if (stationLineIds[override.toStationId] != null && stationLineIds[override.toStationId] != override.lineId) {
                add("Direction override ${override.overrideId} toStationId ${override.toStationId} is not on lineId ${override.lineId}")
            }
        }

        archive.routePresets.forEach { route ->
            if (route.startStationId !in stationIds) {
                add("Route ${route.routeId} references missing startStationId ${route.startStationId}")
            }
            route.transferStationIds.forEach { stationId ->
                if (stationId !in stationIds) {
                    add("Route ${route.routeId} references missing transferStationId $stationId")
                }
            }
            if (route.endStationId !in stationIds) {
                add("Route ${route.routeId} references missing endStationId ${route.endStationId}")
            }
        }

        validateTimetableConnectivity(archive).forEach(::add)
    }

    private fun validateSettings(settings: ArchiveSettings): List<String> = buildList {
        if (settings.advanceStationCount <= 0) {
            add("Settings advanceStationCount must be positive")
        }
        if (settings.locationTickSeconds <= 0) {
            add("Settings locationTickSeconds must be positive")
        }
        if (settings.transferAlertMode.lowercase() !in VALID_ALERT_MODES) {
            add("Settings has invalid transferAlertMode ${settings.transferAlertMode}")
        }
        if (settings.destinationAlertMode.lowercase() !in VALID_ALERT_MODES) {
            add("Settings has invalid destinationAlertMode ${settings.destinationAlertMode}")
        }
        if (settings.calendarMode.lowercase() !in VALID_CALENDAR_MODES) {
            add("Settings has invalid calendarMode ${settings.calendarMode}")
        }
    }

    private fun MutableList<String>.addDuplicateErrors(label: String, values: List<String>) {
        values
            .groupingBy { it }
            .eachCount()
            .filterValues { it > 1 }
            .keys
            .forEach { add("Duplicate $label: $it") }
    }

    private fun validateTimetableConnectivity(archive: SubwayBellArchive): List<String> = buildList {
        archive.lines.forEach { line ->
            val orderedStationIds = line.stations.sortedBy { it.order }.map { it.stationId }
            if (orderedStationIds.size < 2) return@forEach

            archive.timetableProfiles.forEach { profile ->
                val forwardPairs = archive.timetableSegments
                    .filter {
                        it.lineId == line.lineId &&
                            it.profileId == profile.profileId &&
                        it.direction.lowercase() == "forward"
                    }
                    .map { it.fromStationId to it.toStationId }
                    .toSet()

                if (forwardPairs.isNotEmpty()) {
                    orderedStationIds.zipWithNext().forEach { pair ->
                        if (pair !in forwardPairs) {
                            add("Missing forward timetable segment for line ${line.lineId}: ${pair.first} -> ${pair.second}")
                        }
                    }
                }
            }
        }
    }

    private companion object {
        val SUPPORTED_SCHEMA_VERSIONS = setOf(1, 2)
        val VALID_ALERT_MODES = setOf("vibrate", "sound")
        val VALID_CALENDAR_MODES = setOf("auto", "weekday", "workday", "weekend", "holiday", "special")
        val VALID_RULE_TYPES = setOf("weekday", "workday", "weekend", "holiday", "special")
        val VALID_DIRECTIONS = setOf("forward", "backward")
    }
}

private fun ArchiveStation.toLineEditorNodeInput(): LineEditorNodeInput =
    ArchiveStationLineEditorNodeInput(
        stationId = stationId,
        order = order,
        latitude = latitude,
        longitude = longitude,
        radiusMeters = radiusMeters,
    )

private data class ArchiveStationLineEditorNodeInput(
    override val stationId: String,
    override val order: Int,
    override val latitude: Double?,
    override val longitude: Double?,
    override val radiusMeters: Int,
) : LineEditorNodeInput
