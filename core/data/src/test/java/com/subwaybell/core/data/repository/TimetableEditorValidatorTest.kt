package com.subwaybell.core.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimetableEditorValidatorTest {
    private val validator = TimetableEditorValidator()

    @Test
    fun duplicateProfileIdsAreRejected() {
        val draft = validDraft(
            profiles = listOf(
                validProfile(profileId = "workday"),
                validProfile(profileId = "workday"),
            ),
        )

        assertHasError(
            validator.validate(draft, validLines()),
            TimetableValidationErrorCode.DuplicateProfileId,
        )
    }

    @Test
    fun duplicateSegmentIdsAreRejected() {
        val draft = validDraft(
            segments = validForwardSegments() + validSegment(segmentId = "seg-a-b", fromStationId = "b", toStationId = "c"),
        )

        assertHasError(
            validator.validate(draft, validLines()),
            TimetableValidationErrorCode.DuplicateSegmentId,
        )
    }

    @Test
    fun duplicateSegmentPairsAreRejected() {
        val draft = validDraft(
            segments = listOf(
                validSegment(segmentId = "seg-a-b"),
                validSegment(segmentId = "seg-a-b-2"),
            ),
        )

        assertHasError(
            validator.validate(draft, validLines()),
            TimetableValidationErrorCode.DuplicateSegmentPair,
            entityId = "line-1|workday|forward|a|b",
            lineId = "line-1",
            profileId = "workday",
            stationId = "a",
        )
    }

    @Test
    fun invalidTimetableRuleTypesAreRejected() {
        val draft = validDraft(
            profiles = listOf(validProfile(ruleType = TimetableRuleType.fromStoredValue("vacation"))),
        )

        assertHasError(
            validator.validate(draft, validLines()),
            TimetableValidationErrorCode.InvalidRuleType,
        )
    }

    @Test
    fun weekdayAndWorkdayShareWorkdaySemanticAndNormalizeToStableStoredValue() {
        val weekday = TimetableRuleType.fromStoredValue("weekday")
        val workday = TimetableRuleType.fromStoredValue("workday")
        val draft = validDraft(profiles = listOf(validProfile(ruleType = workday)))

        assertEquals(weekday.semantic, workday.semantic)
        assertEquals("weekday", validator.normalizeRuleTypes(draft).profiles.single().ruleType.storedValue)
        assertTrue(validator.validate(draft, validLines()).isEmpty())
    }

    @Test
    fun missingLineProfileAndStationReferencesAreRejected() {
        val draft = validDraft(
            segments = listOf(
                validSegment(
                    lineId = "missing-line",
                    profileId = "missing-profile",
                    fromStationId = "missing-from",
                    toStationId = "missing-to",
                ),
            ),
        )

        val errors = validator.validate(draft, validLines())

        assertHasError(errors, TimetableValidationErrorCode.MissingLineId, lineId = "missing-line")
        assertHasError(errors, TimetableValidationErrorCode.MissingProfileId, profileId = "missing-profile")
        assertHasError(errors, TimetableValidationErrorCode.MissingFromStationId, stationId = "missing-from")
        assertHasError(errors, TimetableValidationErrorCode.MissingToStationId, stationId = "missing-to")
    }

    @Test
    fun nonPositiveSegmentDurationsAreRejected() {
        val draft = validDraft(
            segments = listOf(validSegment(durationSeconds = 0)),
        )

        assertHasError(
            validator.validate(draft, validLines()),
            TimetableValidationErrorCode.NonPositiveDuration,
        )
    }

    @Test
    fun forwardAndBackwardSegmentConnectivityIsValidatedAgainstLineStationOrder() {
        val draft = validDraft(
            segments = validForwardSegments() + listOf(
                validSegment(
                    segmentId = "seg-c-a",
                    fromStationId = "c",
                    toStationId = "a",
                    direction = "backward",
                ),
            ),
        )

        val errors = validator.validate(draft, validLines())

        assertHasError(
            errors,
            TimetableValidationErrorCode.MissingSegmentPair,
            lineId = "line-1",
            profileId = "workday",
        )
        assertHasError(
            errors,
            TimetableValidationErrorCode.UnexpectedSegmentPair,
            lineId = "line-1",
            profileId = "workday",
            stationId = "c",
        )
    }

    @Test
    fun circularLineSegmentContinuityMustCloseBackToStartStation() {
        val errors = validator.validate(
            validDraft(segments = validForwardSegments()),
            validLines(isLoop = true),
        )

        assertHasError(
            errors,
            TimetableValidationErrorCode.MissingSegmentPair,
            lineId = "line-1",
            profileId = "workday",
            stationId = "c",
        )
    }

    @Test
    fun stableRuleTypesRoundTripWithoutChangingStoredValues() {
        val storedValues = listOf("weekday", "weekend", "holiday", "special")
        val draft = validDraft(
            profiles = storedValues.map { storedValue ->
                validProfile(profileId = storedValue, ruleType = TimetableRuleType.fromStoredValue(storedValue))
            },
            segments = emptyList(),
        )

        val normalized = validator.normalizeRuleTypes(draft)

        assertEquals(storedValues, normalized.profiles.map { it.ruleType.storedValue })
        assertTrue(validator.validate(draft, validLines()).isEmpty())
    }

    @Test
    fun saveValidationFailuresPreserveStructuredErrors() {
        val draft = validDraft(
            profiles = listOf(
                validProfile(profileId = "workday"),
                validProfile(profileId = "workday"),
            ),
        )

        val result = validator.validateForSave(draft, validLines())

        assertTrue(result is SaveTimetableResult.Failure)
        val failure = result as SaveTimetableResult.Failure
        val duplicateProfileError = failure.errors.first {
            it.code == TimetableValidationErrorCode.DuplicateProfileId
        }
        assertEquals("workday", duplicateProfileError.entityId)
        assertEquals("workday", duplicateProfileError.profileId)
    }

    private fun validDraft(
        profiles: List<TimetableProfileDraft> = listOf(validProfile()),
        segments: List<TimetableSegmentDraft> = validForwardSegments(),
    ) = TimetableEditorDraft(
        profiles = profiles,
        segments = segments,
    )

    private fun validProfile(
        profileId: String = "workday",
        ruleType: TimetableRuleType = TimetableRuleType.fromStoredValue("weekday"),
    ) = TimetableProfileDraft(
        profileId = profileId,
        name = profileId,
        ruleType = ruleType,
        isDefault = profileId == "workday",
    )

    private fun validForwardSegments() = listOf(
        validSegment(segmentId = "seg-a-b", fromStationId = "a", toStationId = "b"),
        validSegment(segmentId = "seg-b-c", fromStationId = "b", toStationId = "c"),
    )

    private fun validSegment(
        segmentId: String = "seg-a-b",
        lineId: String = "line-1",
        profileId: String = "workday",
        fromStationId: String = "a",
        toStationId: String = "b",
        direction: String = "forward",
        durationSeconds: Int = 120,
    ) = TimetableSegmentDraft(
        segmentId = segmentId,
        lineId = lineId,
        profileId = profileId,
        fromStationId = fromStationId,
        toStationId = toStationId,
        direction = direction,
        durationSeconds = durationSeconds,
    )

    private fun validLines(isLoop: Boolean = false) = listOf(
        TimetableEditorLineDraft(
            lineId = "line-1",
            isLoop = isLoop,
            stationIdsByOrder = listOf("a", "b", "c"),
        ),
    )

    private fun assertHasError(
        errors: List<TimetableValidationError>,
        code: TimetableValidationErrorCode,
        entityId: String? = null,
        lineId: String? = null,
        profileId: String? = null,
        stationId: String? = null,
    ) {
        assertTrue(
            errors.any {
                it.code == code &&
                    (entityId == null || it.entityId == entityId) &&
                    (lineId == null || it.lineId == lineId) &&
                    (profileId == null || it.profileId == profileId) &&
                    (stationId == null || it.stationId == stationId)
            },
        )
    }
}
