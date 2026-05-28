package com.subwaybell.core.data.repository

data class TimetableEditorDraft(
    val profiles: List<TimetableProfileDraft> = emptyList(),
    val segments: List<TimetableSegmentDraft> = emptyList(),
)

data class TimetableProfileDraft(
    val profileId: String,
    val name: String,
    val ruleType: TimetableRuleType,
    val isDefault: Boolean = false,
)

data class TimetableSegmentDraft(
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

data class TimetableValidationError(
    val code: TimetableValidationErrorCode,
    val message: String,
    val entityId: String? = null,
    val lineId: String? = null,
    val profileId: String? = null,
    val stationId: String? = null,
)

enum class TimetableValidationErrorCode {
    DuplicateProfileId,
    DuplicateSegmentId,
    DuplicateSegmentPair,
    InvalidRuleType,
    MissingLineId,
    MissingProfileId,
    MissingFromStationId,
    MissingToStationId,
    InvalidDirection,
    NonPositiveDuration,
    MissingSegmentPair,
    UnexpectedSegmentPair,
}

data class TimetableEditorLineDraft(
    val lineId: String,
    val isLoop: Boolean = false,
    val stationIdsByOrder: List<String> = emptyList(),
)

data class TimetableRuleType private constructor(
    val storedValue: String,
    val semantic: Semantic,
    val isValid: Boolean,
) {
    enum class Semantic {
        Weekday,
        Weekend,
        Holiday,
        Special,
        Unknown,
    }

    companion object {
        fun fromStoredValue(value: String): TimetableRuleType =
            when (value.lowercase()) {
                "weekday", "workday" -> Weekday
                "weekend" -> Weekend
                "holiday" -> Holiday
                "special" -> Special
                else -> TimetableRuleType(value, Semantic.Unknown, isValid = false)
            }

        val Weekday = TimetableRuleType("weekday", Semantic.Weekday, isValid = true)
        val Weekend = TimetableRuleType("weekend", Semantic.Weekend, isValid = true)
        val Holiday = TimetableRuleType("holiday", Semantic.Holiday, isValid = true)
        val Special = TimetableRuleType("special", Semantic.Special, isValid = true)
    }
}

sealed interface SaveTimetableResult {
    data class Success(val draft: TimetableEditorDraft) : SaveTimetableResult
    data class Failure(val errors: List<TimetableValidationError>) : SaveTimetableResult
}
