package com.subwaybell.core.domain.model

data class TimetableProfile(
    val profileId: String,
    val name: String,
    val ruleType: TimetableRuleType,
    val isDefault: Boolean = false,
)

enum class TimetableRuleType {
    Weekday,
    Weekend,
    Holiday,
    Special,
}
