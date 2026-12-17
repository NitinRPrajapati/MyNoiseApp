package com.ahmedabad.noisemeter.location

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * @property permitted precise location is allowed; approximate location cannot place noise samples.
 * @property enabled GPS is switched on in the phone's settings.
 * @property fix the current position, or null while there is none. Never older than a few seconds.
 * @property lastKnown an old or coarse position, only good enough for the map's first view.
 * @property headingDeg direction the phone points to, see [headingDegrees].
 * @property heldCorrectly see [isHeldCorrectly]; null without a motion sensor.
 */
data class LocationState(
    val permitted: Boolean = false,
    val enabled: Boolean = true,
    val fix: GeoFix? = null,
    val lastKnown: GeoFix? = null,
    val headingDeg: Int? = null,
    val heldCorrectly: Boolean? = null,
)

/**
 * Follows the phone's GPS receiver and compass. Uses the platform GPS provider rather than Google's
 * fused location, so accuracy and speed are the receiver's own. Call from the main thread.
 */
class LocationTracker(private val context: Context) {
    private val locationManager = context.getSystemService(LocationManager::class.java)
    private val sensorManager = context.getSystemService(SensorManager::class.java)
    private val handler = Handler(Looper.getMainLooper())

    private val _state = MutableStateFlow(LocationState())
    val state: StateFlow<LocationState> = _state.asStateFlow()

    private var followingGps = false
    private var followingCompass = false
    private var declinationDeg = 0f

    private val expireFix = Runnable { _state.update { it.copy(fix = null) } }

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            declinationDeg = GeomagneticField(
                location.latitude.toFloat(),
                location.longitude.toFloat(),
                location.altitude.toFloat(),
                location.time,
            ).declination
            _state.update { it.copy(enabled = true, fix = location.toGeoFix()) }
            handler.removeCallbacks(expireFix)
            handler.postDelayed(expireFix, MAX_FIX_AGE_MILLIS)
        }

        override fun onProviderEnabled(provider: String) = _state.update { it.copy(enabled = true) }

        override fun onProviderDisabled(provider: String) =
            _state.update { it.copy(enabled = false, fix = null) }

        // Without this override Android 9 and 10 crash, because they still call it.
        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
    }

    private val compassListener = object : SensorEventListener {
        private val rotation = FloatArray(9)

        override fun onSensorChanged(event: SensorEvent) {
            SensorManager.getRotationMatrixFromVector(rotation, event.values)
            val heading = headingDegrees(rotation, declinationDeg)
            val held = isHeldCorrectly(rotation)
            _state.update { it.copy(headingDeg = heading, heldCorrectly = held) }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    /** Starts whatever is possible now. Safe to call again, for example after permission is granted. */
    fun start() {
        if (!followingCompass) {
            sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)?.let {
                followingCompass =
                    sensorManager.registerListener(compassListener, it, COMPASS_INTERVAL_MICROS)
            }
        }
        val permitted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        _state.update { it.copy(permitted = permitted) }
        if (!permitted || followingGps) return

        if (LocationManager.GPS_PROVIDER !in locationManager.allProviders) {
            _state.update { it.copy(enabled = false) }
            return
        }
        val lastKnown = locationManager.allProviders
            .mapNotNull(locationManager::getLastKnownLocation)
            .maxByOrNull { it.time }
        _state.update {
            it.copy(
                enabled = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER),
                lastKnown = lastKnown?.toGeoFix(),
            )
        }
        locationManager.requestLocationUpdates(
            LocationManager.GPS_PROVIDER,
            GPS_INTERVAL_MILLIS,
            0f,
            locationListener,
            Looper.getMainLooper(),
        )
        followingGps = true
    }

    fun stop() {
        sensorManager.unregisterListener(compassListener)
        locationManager.removeUpdates(locationListener)
        handler.removeCallbacks(expireFix)
        followingCompass = false
        followingGps = false
        _state.update { it.copy(fix = null, headingDeg = null, heldCorrectly = null) }
    }

    private companion object {
        const val GPS_INTERVAL_MILLIS = 1000L
        const val MAX_FIX_AGE_MILLIS = 5000L
        const val COMPASS_INTERVAL_MICROS = 200_000
    }
}

private fun Location.toGeoFix() = GeoFix(
    latitude = latitude,
    longitude = longitude,
    accuracyM = if (hasAccuracy()) accuracy else null,
    speedMps = if (hasSpeed()) speed else null,
    altitudeM = if (hasAltitude()) altitude else null,
    timeMillis = time,
)
