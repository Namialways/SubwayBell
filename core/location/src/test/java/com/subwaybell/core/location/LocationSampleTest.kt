package com.subwaybell.core.location

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationSampleTest {
    @Test
    fun isWithinRadiusIncludesAccuracyBuffer() {
        val sample = LocationSample(
            latitude = 39.9000,
            longitude = 116.4000,
            accuracyMeters = 30f,
            capturedAtEpochMillis = 1_000,
        )

        assertTrue(sample.isWithinRadius(39.9009, 116.4000, radiusMeters = 80))
    }

    @Test
    fun isWithinRadiusRejectsDistantSamples() {
        val sample = LocationSample(
            latitude = 39.9000,
            longitude = 116.4000,
            accuracyMeters = 10f,
            capturedAtEpochMillis = 1_000,
        )

        assertFalse(sample.isWithinRadius(39.9100, 116.4000, radiusMeters = 100))
    }
}
