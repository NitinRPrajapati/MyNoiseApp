package com.ahmedabad.noisemeter.charts

import com.ahmedabad.noisemeter.acoustics.LevelSample
import com.ahmedabad.noisemeter.acoustics.energyAverage
import kotlin.math.ceil
import kotlin.math.floor

/** Width of the live time axis. */
const val LIVE_SPAN_MILLIS = 60_000

/** Enough for a minute of fast samples; more could not be told apart on a phone screen. */
const val MAX_COLUMNS = 480

/** One step along the time axis: one sample, or several when a long measurement is condensed. */
class ChartColumn(val leqDb: Double, val minDb: Double, val maxDb: Double, val bandLeqDb: DoubleArray)

/**
 * What the charts draw. Times count measured time only, so pauses take no space.
 *
 * @property startMillis time at the left edge.
 * @property spanMillis width of the time axis; live data may not fill it yet.
 * @property spectrumDb the latest sample's bands while live, or their Leq over a whole measurement.
 */
class ChartData(
    val columns: List<ChartColumn>,
    val startMillis: Long,
    val columnMillis: Long,
    val spanMillis: Long,
    val spectrumDb: DoubleArray,
    val whole: Boolean,
) {
    /** True if columns hide detail, so their lowest and highest levels must be shown too. */
    val condensed: Boolean get() = columns.any { it.minDb != it.maxDb }
}

/** The last minute, where [samples] start at sample number [firstIndex] of the measurement. */
fun liveChart(samples: List<LevelSample>, firstIndex: Int, sampleMillis: Int): ChartData? {
    if (samples.isEmpty()) return null
    return ChartData(
        columns = samples.map { ChartColumn(it.laeqDb, it.laeqDb, it.laeqDb, it.bandLeqDb) },
        startMillis = firstIndex.toLong() * sampleMillis,
        columnMillis = sampleMillis.toLong(),
        spanMillis = LIVE_SPAN_MILLIS.toLong(),
        spectrumDb = samples.last().bandLeqDb,
        whole = false,
    )
}

/** A complete measurement, condensed to at most [maxColumns] columns. */
fun wholeChart(samples: List<LevelSample>, sampleMillis: Int, maxColumns: Int = MAX_COLUMNS): ChartData? {
    if (samples.isEmpty()) return null
    val perColumn = (samples.size + maxColumns - 1) / maxColumns
    return ChartData(
        columns = samples.chunked(perColumn) { group ->
            ChartColumn(
                leqDb = energyAverage(DoubleArray(group.size) { group[it].laeqDb }),
                minDb = group.minOf { it.laeqDb },
                maxDb = group.maxOf { it.laeqDb },
                bandLeqDb = bandAverages(group),
            )
        },
        startMillis = 0,
        columnMillis = perColumn.toLong() * sampleMillis,
        spanMillis = samples.size.toLong() * sampleMillis,
        spectrumDb = bandAverages(samples),
        whole = true,
    )
}

private fun bandAverages(samples: List<LevelSample>) = DoubleArray(samples.first().bandLeqDb.size) { band ->
    energyAverage(DoubleArray(samples.size) { samples[it].bandLeqDb[band] })
}

/** Whole tens enclosing the levels, at least 30 dB apart so that small changes do not look dramatic. */
fun levelAxis(minDb: Double, maxDb: Double): IntRange {
    var low = floor(minDb / 10).toInt() * 10
    var high = ceil(maxDb / 10).toInt() * 10
    while (high - low < 30) {
        if (high - maxDb <= minDb - low) high += 10 else low -= 10
    }
    return low..high
}

/** Multiples of a round interval within the time axis, at most seven. */
fun timeTicks(startMillis: Long, spanMillis: Long): List<Long> {
    val step = TICK_SECONDS.map { it * 1000L }.firstOrNull { spanMillis / it < 7 } ?: (spanMillis / 6)
    val first = (startMillis + step - 1) / step * step
    return (first..startMillis + spanMillis step step).toList()
}

private val TICK_SECONDS = listOf(1, 2, 5, 10, 15, 30, 60, 120, 300, 600, 900, 1800, 3600, 7200)
