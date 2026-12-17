package com.ahmedabad.noisemeter.location

import kotlin.math.atan2
import kotlin.math.roundToInt

/** The measurement protocol's limit; samples taken faster than this are tagged as high-speed. */
const val SPEED_LIMIT_KMH = 5.0

/** One GPS position in WGS 84. Values the receiver did not report are null. */
data class GeoFix(
    val latitude: Double,
    val longitude: Double,
    val accuracyM: Float?,
    val speedMps: Float?,
    val altitudeM: Double?,
    val timeMillis: Long,
) {
    val speedKmh: Double? get() = speedMps?.let { it * 3.6 }
    val isHighSpeed: Boolean get() = speedKmh.let { it != null && it > SPEED_LIMIT_KMH }
}

/**
 * Compass direction the phone points to, 0-359 degrees clockwise from true north.
 *
 * Uses the direction midway between the top edge and the back camera. Its horizontal part is the
 * same whether the phone lies flat or stands upright, where the top edge alone would be undefined.
 *
 * @param rotation 3x3 row-major matrix from SensorManager.getRotationMatrixFromVector.
 */
fun headingDegrees(rotation: FloatArray, declinationDeg: Float = 0f): Int {
    val east = rotation[1] - rotation[2]
    val north = rotation[4] - rotation[5]
    val degrees = Math.toDegrees(atan2(east.toDouble(), north.toDouble())) + declinationDeg
    return degrees.roundToInt().mod(360)
}

/**
 * False if the phone is face down or upside down, as in a pocket or on a table, where the microphone
 * at its lower edge may be covered. Takes the same matrix as [headingDegrees].
 */
fun isHeldCorrectly(rotation: FloatArray): Boolean {
    val topEdgeUp = rotation[7] // sine of the top edge's angle above the horizon
    val screenUp = rotation[8] // the same for the direction the screen faces
    return topEdgeUp > -0.35f && screenUp > -0.35f // about 20 degrees of tolerance
}

/** A point drawn on the map: the Leq heard where a GPS fix was taken. */
data class TrackPoint(val fix: GeoFix, val leqDb: Double)

/** Adds a point unless there is no fix or the latest fix is already on the track. */
fun List<TrackPoint>.extendedWith(fix: GeoFix?, leqDb: Double): List<TrackPoint> =
    if (fix == null || fix == lastOrNull()?.fix) this else this + TrackPoint(fix, leqDb)
