package com.ahmedabad.noisemeter.acoustics

import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow

/** Keeps digital silence finite (-200 dB), so it never becomes -Infinity in statistics or exports. */
private const val MIN_ENERGY = 1e-20

fun energyToDb(meanSquare: Double): Double = 10.0 * log10(max(meanSquare, MIN_ENERGY))

fun dbToEnergy(db: Double): Double = 10.0.pow(db / 10.0)

/** Energy-equivalent level (Leq) of levels that each cover the same duration. */
fun energyAverage(levelsDb: DoubleArray): Double {
    require(levelsDb.isNotEmpty()) { "At least one level is required" }
    return energyToDb(levelsDb.sumOf(::dbToEnergy) / levelsDb.size)
}
