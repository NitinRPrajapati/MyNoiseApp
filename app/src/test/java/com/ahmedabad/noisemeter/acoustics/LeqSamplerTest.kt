package com.ahmedabad.noisemeter.acoustics

import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LeqSamplerTest {
    private val rate = 48_000

    /** Sine with an RMS of 0.1, i.e. an unweighted level of -20 dB. */
    private fun tone(hz: Double, seconds: Int, sampleRate: Int = rate) =
        FloatArray(seconds * sampleRate) { (0.1 * sqrt(2.0) * sin(2 * PI * hz * it / sampleRate)).toFloat() }

    private fun run(signal: FloatArray, mode: SamplingMode, sampleRate: Int = rate, chunk: Int = signal.size): List<LevelSample> {
        val out = mutableListOf<LevelSample>()
        val sampler = LeqSampler(sampleRate, mode)
        var i = 0
        while (i < signal.size) {
            val end = minOf(i + chunk, signal.size)
            val part = signal.copyOfRange(i, end)
            sampler.process(part) { out += it }
            i = end
        }
        return out
    }

    /** Last second of a three-second tone, after the filters have settled. */
    private fun settled(hz: Double) = run(tone(hz, 3), SamplingMode.SLOW).last()

    @Test
    fun aWeighting_matchesStandardTable() {
        val expected = mapOf(
            31.5 to -39.4, 63.0 to -26.2, 125.0 to -16.1, 250.0 to -8.6, 500.0 to -3.2,
            1000.0 to 0.0, 2000.0 to 1.2, 4000.0 to 1.0, 8000.0 to -1.1,
        )
        for ((nominal, weight) in expected) {
            val hz = ThirdOctaveBand.ALL.first { it.nominalHz == nominal }.centreHz
            assertEquals("$nominal Hz", -20 + weight, settled(hz).laeqDb, 0.6)
        }
    }

    @Test
    fun toneAtBandCentre_readsTrueLevelOnlyInThatBand() {
        for ((i, band) in ThirdOctaveBand.ALL.withIndex()) {
            val levels = settled(band.centreHz).bandLeqDb
            assertEquals("${band.nominalHz} Hz", -20.0, levels[i], 0.1)
            for (j in levels.indices) {
                // Bilinear warping near Nyquist widens the 20 kHz band's lower skirt (12.2 dB in theory).
                val rejection = if (ThirdOctaveBand.ALL[j].nominalHz == 20000.0) 12 else 15
                if (j != i) assertTrue("${band.nominalHz} Hz leaks into band $j", levels[j] < -20 - rejection)
            }
        }
    }

    @Test
    fun toneAtBandEdge_isThreeDbDown() {
        val index = ThirdOctaveBand.ALL.indexOfFirst { it.nominalHz == 1000.0 }
        val band = ThirdOctaveBand.ALL[index]
        assertEquals(-23.0, settled(band.lowHz).bandLeqDb[index], 0.1)
        assertEquals(-23.0, settled(band.highHz).bandLeqDb[index], 0.1)
    }

    @Test
    fun chunkSize_doesNotChangeResults() {
        val signal = tone(440.0, 1)
        val whole = run(signal, SamplingMode.FAST)
        val chunked = run(signal, SamplingMode.FAST, chunk = 777)
        assertEquals(8, whole.size)
        assertEquals(whole.map { it.laeqDb }, chunked.map { it.laeqDb })
    }

    @Test
    fun fractionalIntervals_doNotDrift() {
        val samples = run(tone(1000.0, 10, 44_100), SamplingMode.FAST, 44_100)
        assertEquals(80, samples.size)
        assertEquals(30, samples.first().bandLeqDb.size)
    }

    @Test
    fun silence_givesFiniteLevels() {
        val sample = run(FloatArray(rate), SamplingMode.SLOW).single()
        assertEquals(-200.0, sample.laeqDb, 1e-9)
    }
}
