package com.ahmedabad.noisemeter.charts

import com.ahmedabad.noisemeter.acoustics.LevelSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChartDataTest {
    private fun samples(vararg db: Double) = db.map { LevelSample(it, doubleArrayOf(it - 10)) }

    @Test
    fun noSamples_giveNoChart() {
        assertNull(liveChart(emptyList(), 0, 125))
        assertNull(wholeChart(emptyList(), 125))
    }

    @Test
    fun liveChart_startsAtItsFirstSampleAndShowsTheLatestSpectrum() {
        val chart = liveChart(samples(60.0, 70.0), firstIndex = 80, sampleMillis = 125)!!
        assertEquals(10_000L, chart.startMillis)
        assertEquals(60.0, chart.spectrumDb.single(), 1e-9)
        assertFalse(chart.condensed)
    }

    @Test
    fun wholeChart_condensesWithoutLosingPeaks() {
        val chart = wholeChart(samples(60.0, 80.0, 50.0, 50.0, 40.0), sampleMillis = 1000, maxColumns = 3)!!
        assertEquals(3, chart.columns.size)
        assertEquals(2000L, chart.columnMillis)
        assertEquals(5000L, chart.spanMillis)
        assertEquals(77.03, chart.columns[0].leqDb, 0.01)
        assertEquals(60.0, chart.columns[0].minDb, 1e-9)
        assertEquals(80.0, chart.columns[0].maxDb, 1e-9)
        assertEquals(67.03, chart.columns[0].bandLeqDb.single(), 0.01)
        assertEquals(63.06, chart.spectrumDb.single(), 0.01)
        assertTrue(chart.condensed)
    }

    @Test
    fun wholeChart_keepsEverySampleWhenTheyFit() {
        val chart = wholeChart(samples(60.0, 80.0), sampleMillis = 125)!!
        assertEquals(listOf(60.0, 80.0), chart.columns.map { it.leqDb }.map { Math.round(it * 10) / 10.0 })
    }

    @Test
    fun levelAxis_enclosesTheLevelsWithAtLeastThirtyDb() {
        assertEquals(40..90, levelAxis(41.0, 83.0))
        val narrow = levelAxis(64.0, 64.2)
        assertEquals(30, narrow.last - narrow.first)
        assertTrue(64 in narrow)
    }

    @Test
    fun timeTicks_areRoundAndFew() {
        assertEquals(listOf(10_000L, 20_000L, 30_000L, 40_000L, 50_000L, 60_000L), timeTicks(3_000, 60_000))
        assertEquals(listOf(0L, 1000L, 2000L), timeTicks(0, 2_500))
        assertTrue(timeTicks(0, 100 * 3_600_000L).size in 2..7)
    }
}
