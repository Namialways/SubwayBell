package com.subwaybell.core.domain.session

import com.subwaybell.core.domain.model.BranchType
import com.subwaybell.core.domain.model.DirectionOverride
import com.subwaybell.core.domain.model.Line
import com.subwaybell.core.domain.model.TravelDirection

class DirectionResolver {
    fun resolve(
        line: Line,
        fromStationId: String,
        toStationId: String,
        overrides: List<DirectionOverride> = emptyList(),
    ): DirectionResolution {
        overrides.firstOrNull {
            it.lineId == line.lineId &&
                it.fromStationId == fromStationId &&
                it.toStationId == toStationId
        }?.let { return DirectionResolution.Resolved(it.selectedDirection) }

        if (line.branchType != BranchType.None) {
            return DirectionResolution.NeedsUserConfirmation(
                reason = DirectionAmbiguityReason.BranchLine,
                lineId = line.lineId,
                fromStationId = fromStationId,
                toStationId = toStationId,
            )
        }

        val orderedStations = line.stations.sortedBy { it.order }
        val fromIndex = orderedStations.indexOfFirst { it.stationId == fromStationId }
        val toIndex = orderedStations.indexOfFirst { it.stationId == toStationId }

        require(fromIndex >= 0) { "Unknown fromStationId: $fromStationId" }
        require(toIndex >= 0) { "Unknown toStationId: $toStationId" }

        return DirectionResolution.Resolved(
            if (line.isLoop) {
                resolveLoopDirection(orderedStations.size, fromIndex, toIndex)
            } else if (toIndex > fromIndex) {
                TravelDirection.Forward
            } else {
                TravelDirection.Backward
            },
        )
    }

    private fun resolveLoopDirection(stationCount: Int, fromIndex: Int, toIndex: Int): TravelDirection {
        val forwardSteps = if (toIndex >= fromIndex) {
            toIndex - fromIndex
        } else {
            stationCount - fromIndex + toIndex
        }
        val backwardSteps = if (fromIndex >= toIndex) {
            fromIndex - toIndex
        } else {
            fromIndex + stationCount - toIndex
        }

        return if (forwardSteps <= backwardSteps) {
            TravelDirection.Forward
        } else {
            TravelDirection.Backward
        }
    }
}

sealed interface DirectionResolution {
    data class Resolved(val direction: TravelDirection) : DirectionResolution

    data class NeedsUserConfirmation(
        val reason: DirectionAmbiguityReason,
        val lineId: String,
        val fromStationId: String,
        val toStationId: String,
    ) : DirectionResolution
}

enum class DirectionAmbiguityReason {
    BranchLine,
}
