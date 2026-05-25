package com.subwaybell.core.domain.session

import com.subwaybell.core.domain.model.BranchType
import com.subwaybell.core.domain.model.DirectionOverride
import com.subwaybell.core.domain.model.Line
import com.subwaybell.core.domain.model.Station
import com.subwaybell.core.domain.model.TravelDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DirectionResolverTest {
    private val resolver = DirectionResolver()

    @Test
    fun targetAfterStartResolvesForward() {
        val result = resolver.resolve(
            line = line("line-1", station("a", 1), station("b", 2), station("c", 3)),
            fromStationId = "a",
            toStationId = "c",
        )

        assertEquals(DirectionResolution.Resolved(TravelDirection.Forward), result)
    }

    @Test
    fun targetBeforeStartResolvesBackward() {
        val result = resolver.resolve(
            line = line("line-1", station("a", 1), station("b", 2), station("c", 3)),
            fromStationId = "c",
            toStationId = "a",
        )

        assertEquals(DirectionResolution.Resolved(TravelDirection.Backward), result)
    }

    @Test
    fun loopLineChoosesShorterDirection() {
        val result = resolver.resolve(
            line = line(
                "loop",
                station("a", 1),
                station("b", 2),
                station("c", 3),
                station("d", 4),
                station("e", 5),
                isLoop = true,
            ),
            fromStationId = "e",
            toStationId = "b",
        )

        assertEquals(DirectionResolution.Resolved(TravelDirection.Forward), result)
    }

    @Test
    fun branchLineWithoutOverrideNeedsUserConfirmation() {
        val result = resolver.resolve(
            line = line(
                "branch",
                station("a", 1),
                station("b", 2),
                station("c", 3),
                branchType = BranchType.Branch,
            ),
            fromStationId = "a",
            toStationId = "c",
        )

        assertTrue(result is DirectionResolution.NeedsUserConfirmation)
    }

    @Test
    fun branchLineWithOverrideUsesSavedDirection() {
        val result = resolver.resolve(
            line = line(
                "branch",
                station("a", 1),
                station("b", 2),
                station("c", 3),
                branchType = BranchType.Branch,
            ),
            fromStationId = "a",
            toStationId = "c",
            overrides = listOf(
                DirectionOverride(
                    overrideId = "override-1",
                    lineId = "branch",
                    fromStationId = "a",
                    toStationId = "c",
                    selectedDirection = TravelDirection.Backward,
                    createdAtEpochMillis = 1,
                    updatedAtEpochMillis = 1,
                ),
            ),
        )

        assertEquals(DirectionResolution.Resolved(TravelDirection.Backward), result)
    }

    private fun line(
        lineId: String,
        vararg stations: Station,
        isLoop: Boolean = false,
        branchType: BranchType = BranchType.None,
    ) = Line(
        lineId = lineId,
        name = lineId,
        color = "#000000",
        isLoop = isLoop,
        branchType = branchType,
        stations = stations.toList(),
    )

    private fun station(stationId: String, order: Int) = Station(
        stationId = stationId,
        stationGroupId = "$stationId-group",
        lineId = "line",
        name = stationId,
        aliases = emptyList(),
        order = order,
    )
}
