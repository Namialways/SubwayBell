package com.subwaybell.core.domain.session

import org.junit.Assert.assertEquals
import org.junit.Test

class DelayOffsetCalculatorTest {
    private val calculator = DelayOffsetCalculator()

    @Test
    fun calculatesDelayOffsetFromActualAndPlannedTimes() {
        val offset = calculator.calculateOffsetSeconds(
            plannedEpochMillis = 1_000_000,
            actualEpochMillis = 1_180_000,
        )

        assertEquals(180, offset)
    }

    @Test
    fun appliesDelayOffsetToLaterStations() {
        val adjusted = calculator.applyOffset(
            plannedEpochMillis = 2_000_000,
            delayOffsetSeconds = 75,
        )

        assertEquals(2_075_000, adjusted)
    }
}
