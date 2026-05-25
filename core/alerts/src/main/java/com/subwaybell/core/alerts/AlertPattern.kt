package com.subwaybell.core.alerts

data class AlertPattern(
    val timings: List<Long>,
    val repeatIndex: Int = -1,
)

object AlertPatterns {
    fun transfer() = AlertPattern(
        timings = listOf(0, 450, 180, 450),
    )

    fun destination() = AlertPattern(
        timings = listOf(0, 650, 220, 650, 220, 900),
    )
}
