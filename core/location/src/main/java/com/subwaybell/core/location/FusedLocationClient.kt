package com.subwaybell.core.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.os.Looper
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class FusedLocationClient @Inject constructor(
    @ApplicationContext context: Context,
) : LocationClient {
    private val client: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(context)

    @SuppressLint("MissingPermission")
    override fun locationUpdates(request: SubwayLocationRequest): Flow<LocationSample> = callbackFlow {
        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.locations.forEach { trySend(it.toSample()) }
            }
        }
        val locationRequest = request.toGoogleRequest()

        client.requestLocationUpdates(locationRequest, callback, Looper.getMainLooper())
            .addOnFailureListener { close(it) }

        awaitClose { client.removeLocationUpdates(callback) }
    }

    @SuppressLint("MissingPermission")
    override suspend fun currentLocation(): LocationSample? = suspendCancellableCoroutine { continuation ->
        val cancellationToken = CancellationTokenSource()
        continuation.invokeOnCancellation { cancellationToken.cancel() }

        client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cancellationToken.token)
            .addOnSuccessListener { location ->
                if (continuation.isActive) {
                    continuation.resume(location?.toSample())
                }
            }
            .addOnFailureListener {
                if (continuation.isActive) {
                    continuation.resume(null)
                }
            }
    }

    private fun SubwayLocationRequest.toGoogleRequest(): LocationRequest =
        LocationRequest.Builder(priority.toGooglePriority(), intervalMillis)
            .setMinUpdateIntervalMillis(minUpdateIntervalMillis)
            .setMaxUpdateDelayMillis(maxUpdateDelayMillis)
            .build()

    private fun LocationPriority.toGooglePriority(): Int =
        when (this) {
            LocationPriority.HighAccuracy -> Priority.PRIORITY_HIGH_ACCURACY
            LocationPriority.Balanced -> Priority.PRIORITY_BALANCED_POWER_ACCURACY
        }

    private fun Location.toSample(): LocationSample =
        LocationSample(
            latitude = latitude,
            longitude = longitude,
            accuracyMeters = if (hasAccuracy()) accuracy else null,
            capturedAtEpochMillis = time,
            speedMetersPerSecond = if (hasSpeed()) speed else null,
            bearingDegrees = if (hasBearing()) bearing else null,
        )
}
