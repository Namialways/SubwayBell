package com.subwaybell.core.data.repository

import com.subwaybell.core.domain.model.Line
import com.subwaybell.core.domain.model.LayoutMode
import com.subwaybell.core.domain.model.Station
import com.subwaybell.core.domain.model.TransferRelation
import org.junit.Assert.assertTrue
import org.junit.Test

class RoutePresetConnectionValidatorTest {
    private val validator = RoutePresetConnectionValidator()

    @Test
    fun connectedRoutePassesValidation() {
        val errors = validator.validate(
            draft = RoutePresetDraft(
                name = "Commute",
                startStationId = "a",
                transferStationIds = listOf("b"),
                endStationId = "d",
            ),
            lines = sampleLines(),
            transferRelations = sampleTransfers(),
        )

        assertTrue(errors.isEmpty())
    }

    @Test
    fun disconnectedRouteFailsValidation() {
        val errors = validator.validate(
            draft = RoutePresetDraft(
                name = "Broken",
                startStationId = "a",
                transferStationIds = listOf("b"),
                endStationId = "z",
            ),
            lines = sampleLines(),
            transferRelations = sampleTransfers(),
        )

        assertTrue(errors.isNotEmpty())
    }

    private fun sampleLines() = listOf(
        line("line-1", "a", "b"),
        line("line-2", "c", "d"),
    )

    private fun sampleTransfers() = listOf(
        TransferRelation(
            transferId = "transfer-1",
            fromStationId = "b",
            toStationId = "c",
            fromLineId = "line-1",
            toLineId = "line-2",
            walkingMinutes = 3,
            samePlatform = false,
            notes = null,
        ),
    )

    private fun line(lineId: String, firstStationId: String, secondStationId: String) = Line(
        lineId = lineId,
        name = lineId,
        color = "#FF0000",
        layoutMode = LayoutMode.Horizontal,
        stations = listOf(
            station(firstStationId, lineId, 1),
            station(secondStationId, lineId, 2),
        ),
    )

    private fun station(stationId: String, lineId: String, order: Int) = Station(
        stationId = stationId,
        stationGroupId = stationId,
        lineId = lineId,
        name = stationId,
        aliases = emptyList(),
        order = order,
    )
}
