package com.ahmedabad.noisemeter.acoustics

import kotlin.math.pow

/** A base-10 1/3-octave band (IEC 61260-1). [nominalHz] is the label; filters use the exact values. */
data class ThirdOctaveBand(val nominalHz: Double, val centreHz: Double) {
    val lowHz: Double get() = centreHz * 10.0.pow(-0.05)
    val highHz: Double get() = centreHz * 10.0.pow(0.05)

    companion object {
        private val NOMINAL_HZ = doubleArrayOf(
            20.0, 25.0, 31.5, 40.0, 50.0, 63.0, 80.0, 100.0, 125.0, 160.0, 200.0,
            250.0, 315.0, 400.0, 500.0, 630.0, 800.0, 1000.0, 1250.0, 1600.0, 2000.0,
            2500.0, 3150.0, 4000.0, 5000.0, 6300.0, 8000.0, 10000.0, 12500.0, 16000.0, 20000.0,
        )

        /** The 31 bands from 20 Hz to 20 kHz. */
        val ALL: List<ThirdOctaveBand> = NOMINAL_HZ.mapIndexed { i, nominal ->
            ThirdOctaveBand(nominal, 1000.0 * 10.0.pow((i - 17) / 10.0))
        }

        /** Bands lying entirely below the Nyquist frequency; at 44.1 kHz this drops the 20 kHz band. */
        fun forSampleRate(sampleRate: Int): List<ThirdOctaveBand> =
            ALL.filter { it.highHz < sampleRate / 2.0 }
    }
}
