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
        val reference = preferences.getString(REFERENCE_DB, null)?.toDoubleOrNull()
        val device = preferences.getString(DEVICE_DB, null)?.toDoubleOrNull()
        if (method == null || reference == null || device == null) return null
        return Calibration(method, reference, device, inputPath, preferences.getLong(TIME, 0))
    }

    fun save(calibration: Calibration) = preferences.edit {
        putString(METHOD, calibration.method.name)
        putString(REFERENCE_DB, calibration.referenceDb.toString())
        putString(DEVICE_DB, calibration.deviceDb.toString())
        putString(INPUT_PATH, calibration.inputPath.name)
        putLong(TIME, calibration.epochMillis)
    }

    private companion object {
        const val METHOD = "method"
        const val REFERENCE_DB = "reference_db"
        const val DEVICE_DB = "device_db"
        const val INPUT_PATH = "input_path"
        const val TIME = "time"
    }
}
