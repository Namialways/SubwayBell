package com.subwaybell.core.data.json

class SubwayBellJsonValidator {
    fun validate(archive: SubwayBellArchive): List<String> = buildList {
        if (archive.schemaVersion != SUPPORTED_SCHEMA_VERSION) {
            add("Unsupported schemaVersion: ${archive.schemaVersion}")
        }

        addDuplicateErrors("stationGroupId", archive.stationGroups.map { it.stationGroupId })
        addDuplicateErrors("lineId", archive.lines.map { it.lineId })
        addDuplicateErrors("transferId", archive.transferRelations.map { it.transferId })
        addDuplicateErrors("profileId", archive.timetableProfiles.map { it.profileId })
        addDuplicateErrors("segmentId", archive.timetableSegments.map { it.segmentId })
        addDuplicateErrors("routeId", archive.routePresets.map { it.routeId })

        val stationIds = archive.lines.flatMap { it.stations }.map { it.stationId }.toSet()
        addDuplicateErrors("stationId", archive.lines.flatMap { it.stations }.map { it.stationId })

        archive.lines.forEach { line ->
            val orders = line.stations.map { it.order }
            if (orders.any { it <= 0 }) {
                add("Line ${line.lineId} contains non-positive station order")
            }
            if (orders.distinct().size != orders.size) {
                add("Line ${line.lineId} contains duplicate station order")
            }
            line.stations.forEach { station ->
                if (archive.stationGroups.none { it.stationGroupId == station.stationGroupId }) {
                    add("Station ${station.stationId} references missing stationGroupId ${station.stationGroupId}")
                }
            }
        }

        val lineIds = archive.lines.map { it.lineId }.toSet()
        archive.transferRelations.forEach { transfer ->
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
        }

        val profileIds = archive.timetableProfiles.map { it.profileId }.toSet()
        archive.timetableSegments.forEach { segment ->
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
            if (segment.durationSeconds <= 0) {
                add("Segment ${segment.segmentId} has non-positive duration")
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
                            it.direction == "forward"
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
        const val SUPPORTED_SCHEMA_VERSION = 1
    }
}
