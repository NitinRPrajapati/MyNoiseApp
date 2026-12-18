package com.ahmedabad.noisemeter.assessment

import com.ahmedabad.noisemeter.calibration.Calibration
import com.ahmedabad.noisemeter.calibration.Linearity
import com.ahmedabad.noisemeter.measurement.SampleTag

enum class QualityFactor { CALIBRATION, GPS, SPEED, POSITION, DURATION }

/**
 * Everything that can be found about a factor, with the points it costs. The specification names the
 * factors but no weights, so these are the app's own choice. The names appear in exported files.
 */
enum class QualityFinding(val factor: QualityFactor, val pointsLost: Int) {
    CALIBRATED(QualityFactor.CALIBRATION, 0),
    CALIBRATION_OLD(QualityFactor.CALIBRATION, 1),
    CALIBRATION_NOT_LINEAR(QualityFactor.CALIBRATION, 2),
    NOT_CALIBRATED(QualityFactor.CALIBRATION, 4),

    GPS_GOOD(QualityFactor.GPS, 0),
    GPS_FAIR(QualityFactor.GPS, 1),
    GPS_INTERRUPTED(QualityFactor.GPS, 1),
    GPS_POOR(QualityFactor.GPS, 2),
    GPS_MISSING(QualityFactor.GPS, 3),

    SPEED_OK(QualityFactor.SPEED, 0),
    SPEED_UNKNOWN(QualityFactor.SPEED, 0), // no GPS, which already costs points
    SPEED_BRIEFLY_HIGH(QualityFactor.SPEED, 1),
    SPEED_OFTEN_HIGH(QualityFactor.SPEED, 2),
    SPEED_MOSTLY_HIGH(QualityFactor.SPEED, 3),

    POSITION_OK(QualityFactor.POSITION, 0),
    POSITION_UNKNOWN(QualityFactor.POSITION, 1),
    POSITION_SOMETIMES_WRONG(QualityFactor.POSITION, 1),
    POSITION_MOSTLY_WRONG(QualityFactor.POSITION, 2),

    DURATION_OK(QualityFactor.DURATION, 0),
    DURATION_SHORT(QualityFactor.DURATION, 1),
    DURATION_VERY_SHORT(QualityFactor.DURATION, 2),
}

enum class QualityRating { VERY_POOR, POOR, FAIR, GOOD, EXCELLENT }

/** @property findings exactly one for each [QualityFactor]. */
class Quality(val findings: List<QualityFinding>) {
    /** From 1 (very poor) to 10 (excellent). */
    val score: Int = (10 - findings.sumOf { it.pointsLost }).coerceAtLeast(1)

    val rating: QualityRating = QualityRating.entries[(score - 1) / 2]
}

private const val CALIBRATION_MAX_AGE_MILLIS = 365L * 24 * 60 * 60 * 1000

/** @param samples at least one. */
fun assessQuality(samples: List<SampleTag>, durationMillis: Long, calibration: Calibration?): Quality = Quality(
    listOf(
        calibrationFinding(calibration, samples.first().epochMillis),
        gpsFinding(samples),
        speedFinding(samples),
        positionFinding(samples),
        when {
            durationMillis >= 30_000 -> QualityFinding.DURATION_OK
            durationMillis >= 10_000 -> QualityFinding.DURATION_SHORT
            else -> QualityFinding.DURATION_VERY_SHORT
        },
    ),
)

private fun calibrationFinding(calibration: Calibration?, measuredMillis: Long) = when {
    calibration == null -> QualityFinding.NOT_CALIBRATED
    calibration.linearity == Linearity.NOT_LINEAR -> QualityFinding.CALIBRATION_NOT_LINEAR
    measuredMillis - calibration.epochMillis > CALIBRATION_MAX_AGE_MILLIS -> QualityFinding.CALIBRATION_OLD
    else -> QualityFinding.CALIBRATED
}

private fun gpsFinding(samples: List<SampleTag>): QualityFinding {
    val located = samples.count { it.fix != null }.toDouble() / samples.size
    val accuracies = samples.mapNotNull { it.fix?.accuracyM }.sorted()
    val median = if (accuracies.isEmpty()) Float.MAX_VALUE else accuracies[accuracies.size / 2]
    return when {
        located < 0.5 -> QualityFinding.GPS_MISSING
        median > 20 -> QualityFinding.GPS_POOR
        median > 10 -> QualityFinding.GPS_FAIR
        located < 0.9 -> QualityFinding.GPS_INTERRUPTED
        else -> QualityFinding.GPS_GOOD
    }
}

private fun speedFinding(samples: List<SampleTag>): QualityFinding {
    val known = samples.mapNotNull { it.fix }.filter { it.speedMps != null }
    if (known.isEmpty()) return QualityFinding.SPEED_UNKNOWN
    val high = known.count { it.isHighSpeed }.toDouble() / known.size
    return when {
        high > 0.5 -> QualityFinding.SPEED_MOSTLY_HIGH
        high > 0.1 -> QualityFinding.SPEED_OFTEN_HIGH
        high > 0.0 -> QualityFinding.SPEED_BRIEFLY_HIGH
        else -> QualityFinding.SPEED_OK
    }
}

private fun positionFinding(samples: List<SampleTag>): QualityFinding {
    val known = samples.mapNotNull { it.heldCorrectly }
    if (known.isEmpty()) return QualityFinding.POSITION_UNKNOWN
    val wrong = known.count { !it }.toDouble() / known.size
    return when {
        wrong > 0.5 -> QualityFinding.POSITION_MOSTLY_WRONG
        wrong > 0.05 -> QualityFinding.POSITION_SOMETIMES_WRONG
        else -> QualityFinding.POSITION_OK
    }
}
