package com.ahmedabad.noisemeter.calibration

import com.ahmedabad.noisemeter.measurement.InputPath

enum class CalibrationMethod { CLASS_1_METER, CLASS_2_METER }

/**
 * One comparison of the phone with the reference meter, at one sound level.
 *
 * @property deviceDb the phone's LAeq without any earlier gain.
 */
data class CalibrationPoint(val referenceDb: Double, val deviceDb: Double) {
    /** Positive: the phone is less sensitive than the meter; negative: more. */
    val gainDb: Double get() = referenceDb - deviceDb
}

/**
 * Whether the phone reads loud and quiet sounds alike. A gain that changes with the level means that
 * automatic gain control or a limiter is still active, so no single gain fits every level.
 */
enum class Linearity {
    /** One level, or levels too close together to show anything. */
    NOT_CHECKED,
    LINEAR,
    NOT_LINEAR,
}

/**
 * Result of comparing this phone with a reference sound level meter, at one or more levels.
 *
 * @property points in the order they were measured; at least one.
 * @property inputPath the gain is only valid for the audio source it was measured with.
 */
data class Calibration(
    val method: CalibrationMethod,
    val points: List<CalibrationPoint>,
    val inputPath: InputPath,
    val epochMillis: Long,
) {
    init {
        require(points.isNotEmpty()) { "A calibration needs at least one level" }
    }

    /** Always added to levels: the mean of the levels' gains. */
    val gainDb: Double get() = points.meanGainDb

    val gainSpreadDb: Double get() = points.gainSpreadDb

    val levelRangeDb: Double get() = points.levelRangeDb

    val linearity: Linearity get() = points.linearity
}

/**
 * Gains may differ by this much and still count as one gain. A class 2 meter alone may be off by about
 * 1 dB, and two separate comparisons by more, so a smaller limit would fail good phones.
 */
const val MAX_GAIN_SPREAD_DB = 2.0

/** Levels closer than this say little about automatic gain control, which acts most on loud sound. */
const val MIN_LEVEL_RANGE_DB = 15.0

// The functions below need at least one point.

val List<CalibrationPoint>.meanGainDb: Double get() = map { it.gainDb }.average()

/** Largest minus smallest gain; 0 for one level. */
val List<CalibrationPoint>.gainSpreadDb: Double get() = maxOf { it.gainDb } - minOf { it.gainDb }

/** Loudest minus quietest meter reading. */
val List<CalibrationPoint>.levelRangeDb: Double get() = maxOf { it.referenceDb } - minOf { it.referenceDb }

val List<CalibrationPoint>.linearity: Linearity
    get() = when {
        // Judged on rounded values, so that it always agrees with the numbers on screen.
        roundTenth(gainSpreadDb) > MAX_GAIN_SPREAD_DB -> Linearity.NOT_LINEAR
        roundTenth(levelRangeDb) >= MIN_LEVEL_RANGE_DB -> Linearity.LINEAR
        else -> Linearity.NOT_CHECKED
    }

private fun roundTenth(value: Double) = Math.round(value * 10) / 10.0

private val PLAUSIBLE_REFERENCE_DB = 30.0..130.0

/** Parses a typed meter reading, accepting a decimal comma; null unless it is a plausible level. */
fun parseReferenceLevel(text: String): Double? =
    text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it in PLAUSIBLE_REFERENCE_DB }
