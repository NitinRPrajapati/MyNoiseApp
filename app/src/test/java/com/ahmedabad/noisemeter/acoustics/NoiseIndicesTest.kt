package com.ahmedabad.noisemeter.acoustics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class NoiseIndicesTest {
    @Test
    fun laeq_isEnergyAverageNotArithmetic() {
        // (10^6 + 10^8) / 2 -> 77.03 dB, whereas the arithmetic mean is 70 dB.
        assertEquals(77.03, NoiseIndices.of(doubleArrayOf(60.0, 80.0)).laeq, 0.01)
    }

    @Test
    fun steadyNoise_hasNoClimate() {
        val r = NoiseIndices.of(DoubleArray(100) { 65.0 })
        assertEquals(65.0, r.laeq, 1e-9)
        assertEquals(0.0, r.noiseClimate, 1e-9)
        assertEquals(65.0, r.noisePollutionLevel, 1e-9)
        assertEquals(35.0, r.trafficNoiseIndex, 1e-9)
    }

    @Test
    fun percentilesAndDerivedIndices() {
        // 50, 51 ... 150, deliberately unsorted.
        val r = NoiseIndices.of(DoubleArray(101) { 150.0 - it })
        assertEquals(50.0, r.min, 1e-9)
        assertEquals(150.0, r.max, 1e-9)
        assertEquals(140.0, r.l10, 1e-9)
        assertEquals(100.0, r.l50, 1e-9)
        assertEquals(60.0, r.l90, 1e-9)
        assertEquals(80.0, r.noiseClimate, 1e-9)
        assertEquals(r.laeq + 80.0, r.noisePollutionLevel, 1e-9)
        assertEquals(350.0, r.trafficNoiseIndex, 1e-9)
    }

    @Test
    fun oneSecondLevels_energyAverageEachSecond() {
        val fast = DoubleArray(8) { 60.0 } + DoubleArray(8) { if (it < 4) 80.0 else 70.0 } + doubleArrayOf(50.0, 50.0)
        val seconds = NoiseIndices.oneSecondLevels(fast, 8)
        assertEquals(3, seconds.size)
        assertEquals(60.0, seconds[0], 1e-9)
        assertEquals(77.40, seconds[1], 0.01) // (10^8 + 10^7) / 2, not the arithmetic 75
        assertEquals(50.0, seconds[2], 1e-9) // the incomplete last second
        val slow = doubleArrayOf(55.0, 65.0)
        assertEquals(slow.toList(), NoiseIndices.oneSecondLevels(slow, 1).toList())
    }

    @Test
    fun noSamples_isRejected() {
        assertThrows(IllegalArgumentException::class.java) { NoiseIndices.of(DoubleArray(0)) }
    }
}
