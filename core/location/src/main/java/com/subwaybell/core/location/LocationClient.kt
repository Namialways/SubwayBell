package com.subwaybell.core.location

import kotlinx.coroutines.flow.Flow

interface LocationClient {
    fun locationUpdates(request: SubwayLocationRequest = SubwayLocationRequest()): Flow<LocationSample>

    suspend fun currentLocation(): LocationSample?
}

data class SubwayLocationRequest(
    val intervalMillis: Long = 15_000,
    val minUpdateIntervalMillis: Long = 5_000,
    val maxUpdateDelayMillis: Long = 0,
    val priority: LocationPriority = LocationPriority.HighAccuracy,
)

enum class LocationPriority {
    HighAccuracy,
    Balanced,
}
