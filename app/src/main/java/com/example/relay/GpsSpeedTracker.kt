package com.example.relay

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.os.Looper
import androidx.core.content.ContextCompat
import com.example.model.GpsSpeedState
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority

/**
 * Live phone GPS speedometer using Google Play Services FusedLocationProviderClient.
 * Converts real m/s GPS velocity into km/h and tracks peak speed + accuracy.
 */
class GpsSpeedTracker(private val context: Context) {

    private val fusedClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(context)

    private var isRunning = false
    private var peakSpeed = 0f

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val loc: Location = result.lastLocation ?: return
            val rawKmh = if (loc.hasSpeed()) {
                (loc.speed * 3.6f).coerceAtLeast(0f)
            } else {
                0f
            }
            // Filter negligible GPS drift under 1.2 km/h when stationary
            val cleanKmh = if (rawKmh < 1.2f) 0f else rawKmh
            if (cleanKmh > peakSpeed) {
                peakSpeed = cleanKmh
            }
            ClusterRelayHub.updateGpsSpeed(
                GpsSpeedState(
                    speedKmh = cleanKmh,
                    accuracyMeters = if (loc.hasAccuracy()) loc.accuracy else null,
                    isTracking = true,
                    hasFix = true,
                    peakSpeedKmh = peakSpeed
                )
            )
        }
    }

    fun hasLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    fun start() {
        if (isRunning || !hasLocationPermission()) return
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1_000L)
            .setMinUpdateIntervalMillis(500L)
            .setWaitForAccurateLocation(false)
            .build()

        runCatching {
            fusedClient.requestLocationUpdates(request, locationCallback, Looper.getMainLooper())
            isRunning = true
            ClusterRelayHub.updateGpsSpeed(
                ClusterRelayHub.gpsSpeedState.value.copy(isTracking = true)
            )
        }
    }

    fun stop() {
        if (!isRunning) return
        runCatching { fusedClient.removeLocationUpdates(locationCallback) }
        isRunning = false
        ClusterRelayHub.updateGpsSpeed(
            ClusterRelayHub.gpsSpeedState.value.copy(
                speedKmh = 0f,
                isTracking = false,
                hasFix = false
            )
        )
    }

    fun resetPeak() {
        peakSpeed = 0f
        ClusterRelayHub.resetPeakSpeed()
    }
}
