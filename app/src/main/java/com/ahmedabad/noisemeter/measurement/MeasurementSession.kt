package com.ahmedabad.noisemeter.measurement

import com.ahmedabad.noisemeter.acoustics.LevelSample
import com.ahmedabad.noisemeter.acoustics.NoiseIndices
import com.ahmedabad.noisemeter.acoustics.SamplingMode
import com.ahmedabad.noisemeter.acoustics.dbToEnergy
import com.ahmedabad.noisemeter.acoustics.energyAverage
import com.ahmedabad.noisemeter.acoustics.energyToDb
import com.ahmedabad.noisemeter.location.GeoFix

/** What the screen shows while measuring, refreshed every 0.5 s. */
data class LiveReading(val leqDb: Double, val laeqDb: Double, val elapsedMillis: Long)

/** When, where and how the phone was held for a sample; null where that was unknown. */
data class SampleTag(
    val epochMillis: Long,
    val fix: GeoFix? = null,
    val headingDeg: Int? = null,
    val heldCorrectly: Boolean? = null,
)

class RecordedSample(val level: LevelSample, val tag: SampleTag)

/**
 * Accumulates one measurement from 0.125 s blocks, whichever [mode] is chosen: slow samples are the
 * energy average of eight blocks. That lets the display refresh every 0.5 s in both modes, with slow
 * showing a sliding one-second Leq. [offsetDb] is added to every level.
 *
 * [currentTag] is read on the capture thread as each sample completes.
 *
 * Synchronized because blocks arrive on the capture thread while the UI reads results.
 */
class MeasurementSession(
    private val mode: SamplingMode,
    private val offsetDb: Double,
    private val currentTag: () -> SampleTag = { SampleTag(System.currentTimeMillis()) },
) {
    private val blocksPerSample = mode.durationMillis / BLOCK_MILLIS
    private val recorded = mutableListOf<RecordedSample>()
    private val window = ArrayDeque<LevelSample>()
    private var pendingBlocks = 0
    private var warmUpBlocks = WARM_UP_BLOCKS
    private var blockCount = 0L
    private var energySum = 0.0

    /** Samples from this index on belong to the capture in progress. */
    private var captureStart = 0

    /** Lowest completed sample so far; null before the first. */
    var minDb: Double? = null
        @Synchronized get
        private set

    /** Highest completed sample so far; null before the first. */
    var maxDb: Double? = null
        @Synchronized get
        private set

    /** Recorded samples at the chosen sampling duration, offset included. */
    val samples: List<RecordedSample> @Synchronized get() = recorded.toList()

    /**
     * Recorded samples from index [first], without those that [onCaptureEnded] could still discard.
     * What has been returned once is therefore never taken back.
     */
    @Synchronized
    fun settledSamplesFrom(first: Int): List<RecordedSample> =
        recorded.subList(0, recorded.size - unsettledSamples()).drop(first)

    /** The last [count] samples at most, and the index of the first of them. */
    @Synchronized
    fun recent(count: Int): IndexedValue<List<LevelSample>> =
        IndexedValue(maxOf(0, recorded.size - count), recorded.takeLast(count).map { it.level })

    /**
     * Call whenever capture ends or is interrupted, before the next block. An incomplete sample is dropped, so that
     * none spans the gap. If the microphone went silent ([silenced]), the samples touching the last
     * 0.5 s are dropped too: they may hold its cut-off, which would pass for a very quiet moment.
     */
    @Synchronized
    fun onCaptureEnded(silenced: Boolean) {
        if (silenced) repeat(unsettledSamples()) { recorded.removeAt(recorded.lastIndex) }
        captureStart = recorded.size
        window.clear()
        pendingBlocks = 0
        warmUpBlocks = WARM_UP_BLOCKS
        // From the samples that are left, so that the live values agree with result().
        blockCount = recorded.size.toLong() * blocksPerSample
        energySum = recorded.sumOf { dbToEnergy(it.level.laeqDb) } * blocksPerSample
        minDb = recorded.minOfOrNull { it.level.laeqDb }
        maxDb = recorded.maxOfOrNull { it.level.laeqDb }
    }

    /** How many of the latest samples touch the last [CUT_OFF_BLOCKS] of the capture in progress. */
    private fun unsettledSamples(): Int {
        val blocks = maxOf(0, CUT_OFF_BLOCKS - pendingBlocks)
        return minOf((blocks + blocksPerSample - 1) / blocksPerSample, recorded.size - captureStart)
    }

    /** The reading to show while capture is stopped; null before the first complete sample. */
    @Synchronized
    fun pausedReading(): LiveReading? {
        val last = recorded.lastOrNull() ?: return null
        return LiveReading(last.level.laeqDb, energyToDb(energySum / blockCount), blockCount * BLOCK_MILLIS)
    }

    /** Adds a 0.125 s block; returns a reading when the display is due for a refresh. */
    @Synchronized
    fun add(block: LevelSample): LiveReading? {
        // Microphone start-up clicks and filter settling would distort the minimum and maximum.
        if (warmUpBlocks > 0) {
            warmUpBlocks--
            return null
        }
        window.addLast(block.plus(offsetDb))
        if (window.size > blocksPerSample) window.removeFirst()

        blockCount++
        energySum += dbToEnergy(window.last().laeqDb)

        if (++pendingBlocks == blocksPerSample) {
            val level = average(window)
            recorded += RecordedSample(level, currentTag())
            minDb = minOf(minDb ?: level.laeqDb, level.laeqDb)
            maxDb = maxOf(maxDb ?: level.laeqDb, level.laeqDb)
            pendingBlocks = 0
        }
        if (blockCount % BLOCKS_PER_REFRESH != 0L) return null
        return LiveReading(
            leqDb = energyAverage(DoubleArray(window.size) { window[it].laeqDb }),
            laeqDb = energyToDb(energySum / blockCount),
            elapsedMillis = blockCount * BLOCK_MILLIS,
        )
    }

    /** Null if the measurement ended before a single sample was complete. */
    @Synchronized
    fun result(): NoiseIndices? =
        if (recorded.isEmpty()) null else NoiseIndices.of(DoubleArray(recorded.size) { recorded[it].level.laeqDb })

    private companion object {
        val BLOCK_MILLIS = SamplingMode.FAST.durationMillis
        const val BLOCKS_PER_REFRESH = 4
        const val WARM_UP_BLOCKS = 4
        const val CUT_OFF_BLOCKS = 4
    }
}

private fun LevelSample.plus(offsetDb: Double) =
    LevelSample(laeqDb + offsetDb, DoubleArray(bandLeqDb.size) { bandLeqDb[it] + offsetDb })

private fun average(blocks: List<LevelSample>) = LevelSample(
    laeqDb = energyAverage(DoubleArray(blocks.size) { blocks[it].laeqDb }),
    bandLeqDb = DoubleArray(blocks.first().bandLeqDb.size) { band ->
        energyAverage(DoubleArray(blocks.size) { blocks[it].bandLeqDb[band] })
    },
)
