package com.subwaybell.core.data.repository

import com.subwaybell.core.domain.model.BranchType
import com.subwaybell.core.domain.model.LayoutMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LineEditorValidatorTest {
    private val validator = LineEditorValidator()

    @Test
    fun legalBranchTypeIsPreservedAsReadOnlyMetadata() {
        val draft = validDraft(
            branchType = BranchType.Branch,
            originalBranchType = BranchType.Branch,
        )

        assertTrue(validator.validate(draft).isEmpty())
        assertEquals(BranchType.Branch, validator.normalizeNodeOrders(draft).branchType)
        assertEquals(BranchType.Branch, validator.normalizeNodeOrders(draft).originalBranchType)
    }

    @Test
    fun invalidBranchTypeValueIsRejectedBySharedValidation() {
        val errors = validator.validateLine(
            lineId = "line-1",
            layoutMode = "horizontal",
            branchType = "fork",
            nodes = validNodes(),
        )

        assertTrue(errors.any { it.contains("branchType") })
    }

    @Test
    fun radiusMetersMustBePositive() {
        val draft = validDraft(
            nodes = listOf(validNode().copy(radiusMeters = 0)),
        )

        assertTrue(validator.validate(draft).any { it.contains("radiusMeters") })
    }

    @Test
    fun latitudeAndLongitudeMustBothExistOrBothBeBlank() {
        val draft = validDraft(
            nodes = listOf(validNode().copy(latitude = 39.0, longitude = null)),
        )

        assertTrue(validator.validate(draft).any { it.contains("latitude") && it.contains("longitude") })
    }

    @Test
    fun nodeOrdersNormalizeToSequentialValuesSortedByOriginalOrder() {
        val draft = validDraft(
            nodes = listOf(
                validNode(stationId = "b", order = 20),
                validNode(stationId = "a", order = 10),
            ),
        )

        val normalized = validator.normalizeNodeOrders(draft)

        assertEquals(listOf("a" to 1, "b" to 2), normalized.nodes.map { it.stationId to it.order })
    }

    @Test
    fun draftOrderMustAlreadyBeContinuousFromOneToNodeCount() {
        val draft = validDraft(
            nodes = listOf(
                validNode(stationId = "a", order = 1),
                validNode(stationId = "b", order = 3),
            ),
        )

        assertTrue(validator.validate(draft).any { it.contains("1..n") || it.contains("continuous") })
    }

    @Test
    fun duplicateStationIdsAreRejected() {
        val draft = validDraft(
            nodes = listOf(
                validNode(stationId = "same", order = 1),
                validNode(stationId = "same", order = 2),
            ),
        )

        assertTrue(validator.validate(draft).any { it.contains("Duplicate stationId") })
    }

    @Test
    fun changingBranchTypeAwayFromOriginalFailsValidation() {
        val draft = validDraft(
            branchType = BranchType.None,
            originalBranchType = BranchType.Branch,
        )

        assertTrue(validator.validate(draft).any { it.contains("branchType") && it.contains("read-only") })
    }

    @Test
    fun saveLineRequiresConfirmationCarriesDeletionImpactDirectionOverrides() {
        val impact = DeletionImpact(
            lineId = "line-1",
            directionOverrideIds = listOf("override-1"),
        )

        val result = SaveLineResult.RequiresConfirmation(impact)

        assertEquals(listOf("override-1"), result.impact.directionOverrideIds)
    }

    private fun validDraft(
        branchType: BranchType = BranchType.None,
        originalBranchType: BranchType? = null,
        nodes: List<StationNodeDraft> = validNodes(),
    ) = LineDraft(
        lineId = "line-1",
        name = "Line 1",
        color = "#C23A30",
        isLoop = false,
        branchType = branchType,
        originalBranchType = originalBranchType,
        layoutMode = LayoutMode.Horizontal,
        nodes = nodes,
    )

    private fun validNodes() = listOf(
        validNode(stationId = "a", order = 1),
        validNode(stationId = "b", order = 2),
    )

    private fun validNode(
        stationId: String = "a",
        order: Int = 1,
    ) = StationNodeDraft(
        stationId = stationId,
        stationGroupId = "group-$stationId",
        name = stationId,
        aliases = emptyList(),
        order = order,
        latitude = 39.0,
        longitude = 116.0,
        radiusMeters = 250,
        isTransferStation = false,
    )
}
