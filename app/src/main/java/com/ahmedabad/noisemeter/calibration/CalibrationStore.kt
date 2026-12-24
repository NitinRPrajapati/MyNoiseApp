package com.ahmedabad.noisemeter.calibration

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.ahmedabad.noisemeter.measurement.InputPath

/**
 * Keeps the latest calibration of each input path, because a gain is only valid for the audio source
 * it was measured with. The preferences file is excluded from backup and device transfer (res/xml),
 * because a gain is only valid on the phone it was measured with.
 */
class CalibrationStore(private val preferences: SharedPreferences) {
    constructor(context: Context) : this(context.getSharedPreferences("calibration", Context.MODE_PRIVATE))

    init {
        migrateSingleCalibration()
    }

    /** Null if there is no calibration for [inputPath]. */
    fun load(inputPath: InputPath): Calibration? {
        val prefix = inputPath.name + "."
        val method = CalibrationMethod.entries.find { it.name == preferences.getString(prefix + METHOD, null) }
        val points = preferences.getString(prefix + POINTS, null)?.let(::decodePoints)
        if (method == null || points.isNullOrEmpty()) return null
        return Calibration(method, points, inputPath, preferences.getLong(prefix + TIME, 0))
    }

    fun loadAll(): Map<InputPath, Calibration> =
        InputPath.entries.mapNotNull { path -> load(path)?.let { path to it } }.toMap()

    /** Replaces the calibration of the same input path; those of other paths are kept. */
    fun save(calibration: Calibration) = preferences.edit {
        val prefix = calibration.inputPath.name + "."
        putString(prefix + METHOD, calibration.method.name)
        putString(prefix + POINTS, encodePoints(calibration.points))
        putLong(prefix + TIME, calibration.epochMillis)
    }

    /**
     * Before calibrations were kept per input path, one was stored without a prefix, tagged with its
     * path; before several levels were possible, it held a single reference_db and device_db.
     * Moves such a calibration under its path's prefix, unless that path already has one.
     */
    private fun migrateSingleCalibration() {
        val path = InputPath.entries.find { it.name == preferences.getString(INPUT_PATH, null) } ?: return
        val method = preferences.getString(METHOD, null)
        val points = preferences.getString(POINTS, null) ?: legacyPoint()?.let(::encodePoints)
        val prefix = path.name + "."
        val keep = method != null && points != null && !preferences.contains(prefix + POINTS)
        preferences.edit {
            if (keep) {
                putString(prefix + METHOD, method)
                putString(prefix + POINTS, points)
                putLong(prefix + TIME, preferences.getLong(TIME, 0))
            }
            for (key in listOf(INPUT_PATH, METHOD, POINTS, TIME, REFERENCE_DB, DEVICE_DB)) remove(key)
        }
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
        const val TIME = "time"

        // Keys of the single calibration kept before there was one per input path.
        const val INPUT_PATH = "input_path"
        const val REFERENCE_DB = "reference_db"
        const val DEVICE_DB = "device_db"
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
