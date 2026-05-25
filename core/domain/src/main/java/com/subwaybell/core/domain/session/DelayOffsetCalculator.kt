package com.subwaybell.core.domain.session

class DelayOffsetCalculator {
    fun calculateOffsetSeconds(
        plannedEpochMillis: Long,
        actualEpochMillis: Long,
    ): Int = ((actualEpochMillis - plannedEpochMillis) / 1_000).toInt()

    fun applyOffset(
        plannedEpochMillis: Long,
        delayOffsetSeconds: Int,
    ): Long = plannedEpochMillis + delayOffsetSeconds * 1_000L
}
