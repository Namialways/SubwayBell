package com.subwaybell.core.alerts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertPatternTest {
    @Test
    fun destinationPatternIsMoreNoticeableThanTransferPattern() {
        val transfer = AlertPatterns.transfer()
        val destination = AlertPatterns.destination()

        assertTrue(destination.timings.sum() > transfer.timings.sum())
        assertEquals(-1, transfer.repeatIndex)
        assertEquals(-1, destination.repeatIndex)
    }
}
