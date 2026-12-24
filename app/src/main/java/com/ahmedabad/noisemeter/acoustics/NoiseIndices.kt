package com.ahmedabad.noisemeter.acoustics

import kotlin.math.ceil
import kotlin.math.floor

/** Whole-measurement results, all in dB(A). */
data class NoiseIndices(
    val laeq: Double,
    val min: Double,
    val max: Double,
    val l10: Double,
    val l50: Double,
    val l90: Double,
) {
    /** NC = L10 - L90. */
    val noiseClimate: Double get() = l10 - l90

    /** LNP = LAeq + (L10 - L90). */
    val noisePollutionLevel: Double get() = laeq + noiseClimate

    /** TNI = 4(L10 - L90) + L90 - 30. */
    val trafficNoiseIndex: Double get() = 4 * noiseClimate + l90 - 30

    companion object {
        /** Computes the indices from calibrated LAeq samples that each cover the same duration. */
        fun of(laeqSamples: DoubleArray): NoiseIndices {
            require(laeqSamples.isNotEmpty()) { "At least one sample is required" }
            val sorted = laeqSamples.sortedArray()
            return NoiseIndices(
                laeq = energyAverage(sorted),
                min = sorted.first(),
                max = sorted.last(),
                l10 = exceededLevel(sorted, 10),
                l50 = exceededLevel(sorted, 50),
                l90 = exceededLevel(sorted, 90),
            )
        }

        /**
         * One LAeq per second from samples of [samplesPerSecond] each, energy-averaged in order; a last,
         * incomplete second is averaged over the samples it has. Samples never span a pause, but one
         * second may join the samples on either side of a pause.
         */
        fun oneSecondLevels(laeqSamples: DoubleArray, samplesPerSecond: Int): DoubleArray {
            require(samplesPerSecond >= 1) { "At least one sample per second is required" }
            if (samplesPerSecond == 1) return laeqSamples.copyOf()
            return DoubleArray((laeqSamples.size + samplesPerSecond - 1) / samplesPerSecond) { second ->
                val from = second * samplesPerSecond
                energyAverage(laeqSamples.copyOfRange(from, minOf(from + samplesPerSecond, laeqSamples.size)))
            }
        }

        /** Level exceeded for [percent] % of the time, interpolating between neighbouring samples. */
        private fun exceededLevel(ascending: DoubleArray, percent: Int): Double {
            val rank = (ascending.size - 1) * (100 - percent) / 100.0
            val below = ascending[floor(rank).toInt()]
            val above = ascending[ceil(rank).toInt()]
            return below + (above - below) * (rank - floor(rank))
        }
    }
}
