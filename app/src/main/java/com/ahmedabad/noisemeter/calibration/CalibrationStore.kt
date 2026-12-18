package com.ahmedabad.noisemeter.calibration

import android.content.Context
import androidx.core.content.edit
import com.ahmedabad.noisemeter.measurement.InputPath

/**
 * Keeps the latest calibration. The preferences file is excluded from backup and device transfer
 * (res/xml), because a gain is only valid on the phone it was measured with.
 */
class CalibrationStore(context: Context) {
    private val preferences = context.getSharedPreferences("calibration", Context.MODE_PRIVATE)

    /** Null if there is no calibration, or it was made with a different audio source. */
    fun load(inputPath: InputPath): Calibration? {
        if (preferences.getString(INPUT_PATH, null) != inputPath.name) return null
        val method = CalibrationMethod.entries.find { it.name == preferences.getString(METHOD, null) }
        val points = preferences.getString(POINTS, null)?.let(::decodePoints) ?: legacyPoint()
        if (method == null || points.isNullOrEmpty()) return null
        return Calibration(method, points, inputPath, preferences.getLong(TIME, 0))
    }

    fun save(calibration: Calibration) = preferences.edit {
        putString(METHOD, calibration.method.name)
        putString(POINTS, encodePoints(calibration.points))
        remove(REFERENCE_DB)
        remove(DEVICE_DB)
        putString(INPUT_PATH, calibration.inputPath.name)
        putLong(TIME, calibration.epochMillis)
    }

    /** Calibrations saved before several levels were possible. */
    private fun legacyPoint(): List<CalibrationPoint>? {
        val reference = preferences.getString(REFERENCE_DB, null)?.toDoubleOrNull()
        val device = preferences.getString(DEVICE_DB, null)?.toDoubleOrNull()
        return if (reference == null || device == null) null else listOf(CalibrationPoint(reference, device))
    }

    private companion object {
        const val METHOD = "method"
        const val POINTS = "points"
        const val REFERENCE_DB = "reference_db"
        const val DEVICE_DB = "device_db"
        const val INPUT_PATH = "input_path"
        const val TIME = "time"
    }
}

/** "reference:device;reference:device", with Double.toString, which ignores the locale. */
internal fun encodePoints(points: List<CalibrationPoint>): String =
    points.joinToString(";") { "${it.referenceDb}:${it.deviceDb}" }

/** Null if any part cannot be read. */
internal fun decodePoints(text: String): List<CalibrationPoint>? = text.split(';').map { part ->
    val values = part.split(':').map { it.toDoubleOrNull() ?: return null }
    if (values.size != 2) return null
    CalibrationPoint(values[0], values[1])
}
