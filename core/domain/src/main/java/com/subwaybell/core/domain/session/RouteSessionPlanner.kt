package com.subwaybell.core.domain.session

import com.subwaybell.core.domain.model.DirectionOverride
import com.subwaybell.core.domain.model.Line
import com.subwaybell.core.domain.model.ReminderSettings
import com.subwaybell.core.domain.model.RoutePreset
import com.subwaybell.core.domain.model.TimetableProfile
import com.subwaybell.core.domain.model.TimetableSegment
import com.subwaybell.core.domain.model.TransferRelation
import com.subwaybell.core.domain.model.TravelDirection
import java.time.LocalDate

data class RouteSessionPlanRequest(
    val routePreset: RoutePreset,
    val lines: List<Line>,
    val transferRelations: List<TransferRelation> = emptyList(),
    val timetableProfiles: List<TimetableProfile>,
    val timetableSegments: List<TimetableSegment>,
    val directionOverrides: List<DirectionOverride> = emptyList(),
    val settings: ReminderSettings,
    val calendarDate: LocalDate,
)

data class RouteSessionPlan(
    val routeId: String,
    val calendarProfileId: String,
    val settings: ReminderSettings,
    val segments: List<RouteSegment>,
)

class RouteSessionPlanner {
    private val directionResolver = DirectionResolver()
    private val timetablePlanner = TimetablePlanner()

    fun build(request: RouteSessionPlanRequest): RouteSessionPlan {
        require(request.lines.isNotEmpty()) { "At least one line is required" }
        require(request.timetableProfiles.isNotEmpty()) { "At least one timetable profile is required" }

        val calendarProfile = timetablePlanner.selectProfile(
            calendarMode = request.settings.calendarMode,
            date = request.calendarDate,
            profiles = request.timetableProfiles,
        )

        val legs = buildLegs(request)

        val segments = legs.mapIndexed { index, leg ->
            val linePlan = selectLinePlan(
                fromStationId = leg.fromStationId,
                toStationId = leg.toStationId,
                lines = request.lines,
                directionOverrides = request.directionOverrides,
            )
            val orderedStations = linePlan.orderedStations
            val fromIndex = orderedStations.indexOfFirst { it.stationId == leg.fromStationId }
            val toIndex = orderedStations.indexOfFirst { it.stationId == leg.toStationId }
            require(fromIndex >= 0) { "Unknown fromStationId: ${leg.fromStationId}" }
            require(toIndex >= 0) { "Unknown toStationId: ${leg.toStationId}" }
            require(toIndex >= fromIndex) {
                "Destination must be after start in travel path for ${linePlan.line.lineId}"
            }

            val stationIds = orderedStations.subList(fromIndex, toIndex + 1).map { it.stationId }
            val plannedDurations = stationIds.zipWithNext().map { (from, to) ->
                request.timetableSegments.firstOrNull { segment ->
                    segment.lineId == linePlan.line.lineId &&
                        segment.profileId == calendarProfile.profileId &&
                        segment.direction == linePlan.direction &&
                        segment.fromStationId == from &&
                        segment.toStationId == to
                }?.durationSeconds ?: error(
                    "Missing timetable segment from $from to $to on line ${linePlan.line.lineId}",
                )
            }

            RouteSegment(
                segmentIndex = index,
                lineId = linePlan.line.lineId,
                direction = linePlan.direction,
                fromStationId = leg.fromStationId,
                toStationId = leg.toStationId,
                stationIds = stationIds,
                plannedDurationsSeconds = plannedDurations,
                targetStationId = leg.toStationId,
                targetType = if (leg.transferAfterSegment) SegmentTarget.Transfer else SegmentTarget.Destination,
                transferAfterSegment = leg.transferAfterSegment,
            )
        }

        return RouteSessionPlan(
            routeId = request.routePreset.routeId,
            calendarProfileId = calendarProfile.profileId,
            settings = request.settings,
            segments = segments,
        )
    }

    private fun buildLegs(request: RouteSessionPlanRequest): List<RouteLeg> {
        if (request.routePreset.transferStationIds.isEmpty()) {
            return listOf(
                RouteLeg(
                    fromStationId = request.routePreset.startStationId,
                    toStationId = request.routePreset.endStationId,
                    transferAfterSegment = false,
                ),
            )
        }

        val transferPath = selectTransferPath(
            startStationId = request.routePreset.startStationId,
            requestedTransferStationIds = request.routePreset.transferStationIds,
            endStationId = request.routePreset.endStationId,
            lines = request.lines,
            transferRelations = request.transferRelations,
            directionOverrides = request.directionOverrides,
        )

        val legs = mutableListOf<RouteLeg>()
        var legStartStationId = request.routePreset.startStationId
        transferPath.forEach { bridge ->
            legs += RouteLeg(
                fromStationId = legStartStationId,
                toStationId = bridge.inboundStationId,
                transferAfterSegment = true,
            )
            legStartStationId = bridge.outboundStationId
        }
        legs += RouteLeg(
            fromStationId = legStartStationId,
            toStationId = request.routePreset.endStationId,
            transferAfterSegment = false,
        )
        return legs
    }

    private fun selectTransferPath(
        startStationId: String,
        requestedTransferStationIds: List<String>,
        endStationId: String,
        lines: List<Line>,
        transferRelations: List<TransferRelation>,
        directionOverrides: List<DirectionOverride>,
    ): List<TransferBridge> {
        val optionsByTransfer = requestedTransferStationIds.map { transferStationId ->
            transferBridgeOptions(transferStationId, transferRelations)
        }

        var paths = optionsByTransfer.first().mapNotNull { bridge ->
            planDistance(
                fromStationId = startStationId,
                toStationId = bridge.inboundStationId,
                lines = lines,
                directionOverrides = directionOverrides,
            )?.let { distance ->
                CandidateTransferPath(bridges = listOf(bridge), totalDistance = distance)
            }
        }

        optionsByTransfer.drop(1).forEach { options ->
            paths = paths.flatMap { path ->
                options.mapNotNull { bridge ->
                    planDistance(
                        fromStationId = path.bridges.last().outboundStationId,
                        toStationId = bridge.inboundStationId,
                        lines = lines,
                        directionOverrides = directionOverrides,
                    )?.let { distance ->
                        CandidateTransferPath(
                            bridges = path.bridges + bridge,
                            totalDistance = path.totalDistance + distance,
                        )
                    }
                }
            }
        }

        val completedPaths = paths.mapNotNull { path ->
            planDistance(
                fromStationId = path.bridges.last().outboundStationId,
                toStationId = endStationId,
                lines = lines,
                directionOverrides = directionOverrides,
            )?.let { distance ->
                path.copy(totalDistance = path.totalDistance + distance)
            }
        }

        require(completedPaths.isNotEmpty()) {
            "No transfer path connects $startStationId through ${requestedTransferStationIds.joinToString()} to $endStationId"
        }

        return completedPaths.minWith(
            compareBy<CandidateTransferPath> { it.totalDistance }
                .thenBy { path -> path.bridges.joinToString { "${it.inboundStationId}->${it.outboundStationId}" } },
        ).bridges
    }

    private fun transferBridgeOptions(
        requestedTransferStationId: String,
        transferRelations: List<TransferRelation>,
    ): List<TransferBridge> {
        val relationPairs = transferRelations
            .filter { relation ->
                relation.fromStationId == requestedTransferStationId ||
                    relation.toStationId == requestedTransferStationId
            }
            .flatMap { relation ->
                listOf(
                    TransferBridge(relation.fromStationId, relation.toStationId),
                    TransferBridge(relation.toStationId, relation.fromStationId),
                )
            }
        return (relationPairs + TransferBridge(requestedTransferStationId, requestedTransferStationId)).distinct()
    }

    private fun planDistance(
        fromStationId: String,
        toStationId: String,
        lines: List<Line>,
        directionOverrides: List<DirectionOverride>,
    ): Int? =
        trySelectLinePlan(
            fromStationId = fromStationId,
            toStationId = toStationId,
            lines = lines,
            directionOverrides = directionOverrides,
        )?.distance

    private fun trySelectLinePlan(
        fromStationId: String,
        toStationId: String,
        lines: List<Line>,
        directionOverrides: List<DirectionOverride>,
    ): LinePlan? =
        runCatching {
            selectLinePlan(
                fromStationId = fromStationId,
                toStationId = toStationId,
                lines = lines,
                directionOverrides = directionOverrides,
            )
        }.getOrNull()

    private fun selectLinePlan(
        fromStationId: String,
        toStationId: String,
        lines: List<Line>,
        directionOverrides: List<DirectionOverride>,
    ): LinePlan {
        val candidates = lines.filter { line ->
            line.stations.any { it.stationId == fromStationId } &&
                line.stations.any { it.stationId == toStationId }
        }
        require(candidates.isNotEmpty()) { "No line connects $fromStationId to $toStationId" }

        val resolvedCandidates = candidates.mapNotNull { line ->
            when (val resolution = directionResolver.resolve(line, fromStationId, toStationId, directionOverrides)) {
                is DirectionResolution.Resolved -> LinePlan(
                    line = line,
                    direction = resolution.direction,
                    orderedStations = orderedStations(line, resolution.direction),
                    distance = stationDistance(line, fromStationId, toStationId),
                )
                is DirectionResolution.NeedsUserConfirmation -> null
            }
        }

        if (resolvedCandidates.isNotEmpty()) {
            return resolvedCandidates.minWith(compareBy<LinePlan> { it.distance }.thenBy { it.line.lineId })
        }

        val fallbackLine = candidates.minWith(compareBy<Line> { stationDistance(it, fromStationId, toStationId) }.thenBy { it.lineId })
        val resolution = directionResolver.resolve(fallbackLine, fromStationId, toStationId, directionOverrides)
        require(resolution is DirectionResolution.Resolved) {
            "Direction ambiguous for line ${fallbackLine.lineId} between $fromStationId and $toStationId"
        }
        return LinePlan(
            line = fallbackLine,
            direction = resolution.direction,
            orderedStations = orderedStations(fallbackLine, resolution.direction),
            distance = stationDistance(fallbackLine, fromStationId, toStationId),
        )
    }

    private fun orderedStations(line: Line, direction: TravelDirection) =
        when (direction) {
            TravelDirection.Forward -> line.stations.sortedBy { it.order }
            TravelDirection.Backward -> line.stations.sortedByDescending { it.order }
        }

    private fun stationDistance(line: Line, fromStationId: String, toStationId: String): Int {
        val orderedStations = line.stations.sortedBy { it.order }
        val fromIndex = orderedStations.indexOfFirst { it.stationId == fromStationId }
        val toIndex = orderedStations.indexOfFirst { it.stationId == toStationId }
        require(fromIndex >= 0) { "Unknown fromStationId: $fromStationId" }
        require(toIndex >= 0) { "Unknown toStationId: $toStationId" }
        return if (line.isLoop) {
            val forwardSteps = if (toIndex >= fromIndex) {
                toIndex - fromIndex
            } else {
                orderedStations.size - fromIndex + toIndex
            }
            val backwardSteps = if (fromIndex >= toIndex) {
                fromIndex - toIndex
            } else {
                fromIndex + orderedStations.size - toIndex
            }
            minOf(forwardSteps, backwardSteps)
        } else {
            kotlin.math.abs(toIndex - fromIndex)
        }
    }

    private data class LinePlan(
        val line: Line,
        val direction: TravelDirection,
        val orderedStations: List<com.subwaybell.core.domain.model.Station>,
        val distance: Int,
    )

    private data class RouteLeg(
        val fromStationId: String,
        val toStationId: String,
        val transferAfterSegment: Boolean,
    )

    private data class TransferBridge(
        val inboundStationId: String,
        val outboundStationId: String,
    )

    private data class CandidateTransferPath(
        val bridges: List<TransferBridge>,
        val totalDistance: Int,
    )
}
