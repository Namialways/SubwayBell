package com.subwaybell.core.location

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class LocationSample(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float?,
    val capturedAtEpochMillis: Long,
    val speedMetersPerSecond: Float? = null,
    val bearingDegrees: Float? = null,
) {
    fun distanceToMeters(latitude: Double, longitude: Double): Double {
        val sourceLat = this.latitude.toRadians()
        val targetLat = latitude.toRadians()
        val deltaLat = (latitude - this.latitude).toRadians()
        val deltaLon = (longitude - this.longitude).toRadians()

        val haversine = sin(deltaLat / 2).pow(2) +
            cos(sourceLat) * cos(targetLat) * sin(deltaLon / 2).pow(2)
        return EarthRadiusMeters * 2 * atan2(sqrt(haversine), sqrt(1 - haversine))
    }

    fun isWithinRadius(latitude: Double, longitude: Double, radiusMeters: Int): Boolean {
        val accuracyBuffer = accuracyMeters?.coerceAtLeast(0f) ?: 0f
        return distanceToMeters(latitude, longitude) <= radiusMeters + accuracyBuffer
    }

    private fun Double.toRadians(): Double = this / 180.0 * Math.PI

    private companion object {
        const val EarthRadiusMeters = 6_371_000.0
    }
}
