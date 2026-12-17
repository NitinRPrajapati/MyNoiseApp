package com.ahmedabad.noisemeter.acoustics

enum class SamplingMode(val durationMillis: Int) {
    FAST(125),
    SLOW(1000),
}

/**
 * Levels for one sampling interval, in dB relative to a mean square of 1.0 (not dB SPL until a
 * device offset and calibration correction are added).
 *
 * @property laeqDb A-weighted Leq.
 * @property bandLeqDb unweighted Leq per band, in the order of [LeqSampler.bands].
 */
class LevelSample(val laeqDb: Double, val bandLeqDb: DoubleArray)

/**
 * Turns a continuous mono stream into consecutive short-Leq samples. Filters run without
 * interruption across intervals, and input chunks may be any size. Not thread-safe.
 */
class LeqSampler(private val sampleRate: Int, private val mode: SamplingMode) {
    val bands: List<ThirdOctaveBand> = ThirdOctaveBand.forSampleRate(sampleRate)

    private val aWeighting = aWeightingFilter(sampleRate)
    private val bandFilters =
        Array(bands.size) { bandPassFilter(bands[it].lowHz, bands[it].highHz, sampleRate) }

    private var weightedSum = 0.0
    private val bandSums = DoubleArray(bands.size)
    private var position = 0L
    private var intervalIndex = 0L
    private var intervalStart = 0L
    private var intervalEnd = endOfInterval(0)

    /** Processes the first [count] values of [samples] (range -1..1), emitting each completed interval. */
    fun process(samples: FloatArray, count: Int = samples.size, onSample: (LevelSample) -> Unit) {
        for (i in 0 until count) {
            val x = samples[i].toDouble()
            val weighted = aWeighting.process(x)
            weightedSum += weighted * weighted
            for (b in bandFilters.indices) {
                val y = bandFilters[b].process(x)
                bandSums[b] += y * y
            }
            if (++position == intervalEnd) onSample(finishInterval())
        }
    }

    private fun finishInterval(): LevelSample {
        val n = (intervalEnd - intervalStart).toDouble()
        val result = LevelSample(
            laeqDb = energyToDb(weightedSum / n),
            bandLeqDb = DoubleArray(bandSums.size) { energyToDb(bandSums[it] / n) },
        )
        weightedSum = 0.0
        bandSums.fill(0.0)
        intervalStart = intervalEnd
        intervalEnd = endOfInterval(++intervalIndex)
        return result
    }

    // Derived from the index so a fractional interval (5512.5 samples at 44.1 kHz) never drifts.
    private fun endOfInterval(index: Long): Long =
        (index + 1) * sampleRate * mode.durationMillis / 1000
}
