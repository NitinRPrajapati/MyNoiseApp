package com.ahmedabad.noisemeter.storage

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorManager
import android.location.LocationManager
import android.media.AudioManager
import android.media.MicrophoneInfo
import android.os.Build
import java.io.IOException

private const val UNKNOWN = "not reported"

/** Phone and sensor hardware for the info file. Many phones report only part of this. */
fun deviceDetails(context: Context): List<Pair<String, String>> {
    val sensors = context.getSystemService(SensorManager::class.java)
    fun sensor(type: Int) = sensors.getDefaultSensor(type)?.let { "${it.name} (${it.vendor})" } ?: "none"
    return listOf(
        "app_version" to (context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: UNKNOWN),
        "device_manufacturer" to Build.MANUFACTURER,
        "device_model" to Build.MODEL,
        "android_version" to Build.VERSION.RELEASE,
        "microphone_hardware" to microphones(context),
        "gps_hardware" to
            (context.getSystemService(LocationManager::class.java).gnssHardwareModelName ?: UNKNOWN),
        "gyroscope_hardware" to sensor(Sensor.TYPE_GYROSCOPE),
        "compass_hardware" to sensor(Sensor.TYPE_MAGNETIC_FIELD),
    )
}

private fun microphones(context: Context): String {
    val all = try {
        context.getSystemService(AudioManager::class.java).microphones
    } catch (_: IOException) {
        emptyList()
    }
    return all.filter { it.location == MicrophoneInfo.LOCATION_MAINBODY }
        .joinToString("; ") { "${it.description} (id ${it.id})" }
        .ifEmpty { UNKNOWN }
}
