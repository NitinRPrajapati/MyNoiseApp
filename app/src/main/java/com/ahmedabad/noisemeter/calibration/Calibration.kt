package com.ahmedabad.noisemeter.calibration

import com.ahmedabad.noisemeter.measurement.InputPath

enum class CalibrationMethod { CLASS_1_METER, CLASS_2_METER }

/**
 * Result of comparing this phone with a reference sound level meter.
 *
 * @property deviceDb the phone's LAeq without any earlier gain.
 * @property inputPath the gain is only valid for the audio source it was measured with.
 */
data class Calibration(
    val method: CalibrationMethod,
    val referenceDb: Double,
    val deviceDb: Double,
    val inputPath: InputPath,
    val epochMillis: Long,
) {
    /** Always added to levels. Positive: the phone is less sensitive than the meter; negative: more. */
    val gainDb: Double get() = referenceDb - deviceDb
}

private val PLAUSIBLE_REFERENCE_DB = 30.0..130.0

/** Parses a typed meter reading, accepting a decimal comma; null unless it is a plausible level. */
fun parseReferenceLevel(text: String): Double? =
    text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it in PLAUSIBLE_REFERENCE_DB }
