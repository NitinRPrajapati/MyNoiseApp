package com.ahmedabad.noisemeter.measurement

import com.ahmedabad.noisemeter.acoustics.LevelSample
import com.ahmedabad.noisemeter.acoustics.SamplingMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MeasurementSessionTest {
    private fun block(db: Double) = LevelSample(db, doubleArrayOf(db - 5))

    private fun MeasurementSession.addAll(count: Int, db: Double) = (1..count).mapNotNull { add(block(db)) }

    private fun warmedUp(mode: SamplingMode, offset: Double = 0.0) =
        MeasurementSession(mode, offset).apply { addAll(4, 200.0) }

    @Test
    fun warmUpBlocks_areIgnored() {
        val session = warmedUp(SamplingMode.FAST)
        assertNull(session.result())
        session.addAll(1, 60.0)
        assertEquals(60.0, session.result()!!.max, 1e-9)
    }

    @Test
    fun display_refreshesEveryHalfSecondInBothModes() {
        for (mode in SamplingMode.entries) {
            val readings = warmedUp(mode).addAll(16, 60.0)
            assertEquals(listOf(500L, 1000L, 1500L, 2000L), readings.map { it.elapsedMillis })
        }
    }

    @Test
    fun slowSamples_areEnergyAveragesOfOneSecond() {
        val session = warmedUp(SamplingMode.SLOW, offset = 10.0)
        session.addAll(4, 60.0)
        session.addAll(4, 80.0)
        val sample = session.samples.single().level
        assertEquals(87.03, sample.laeqDb, 0.01)
        assertEquals(82.03, sample.bandLeqDb.single(), 0.01)
    }

    @Test
    fun liveLeq_followsTheSelectedDuration_whileLaeqCoversEverything() {
        val fast = warmedUp(SamplingMode.FAST).run { addAll(8, 80.0); addAll(7, 80.0); addAll(1, 60.0) }.single()
        assertEquals(60.0, fast.leqDb, 1e-9)
        val slow = warmedUp(SamplingMode.SLOW).run { addAll(8, 80.0); addAll(8, 60.0) }.last()
        assertEquals(60.0, slow.leqDb, 1e-9)
        assertEquals(77.03, slow.laeqDb, 0.01)
    }

    @Test
    fun resuming_doesNotJoinSamplesAcrossThePause() {
        val session = warmedUp(SamplingMode.SLOW)
        session.addAll(7, 90.0)
        session.onCaptureRestarted()
        session.addAll(4, 200.0)
        session.addAll(8, 60.0)
        assertEquals(60.0, session.samples.single().level.laeqDb, 1e-9)
    }

    @Test
    fun eachSample_isTaggedWhenItCompletes() {
        var now = 0L
        val session = MeasurementSession(SamplingMode.FAST, 0.0) { SampleTag(++now, fix = null, headingDeg = 90) }
        session.addAll(4 + 3, 60.0)
        assertEquals(listOf(1L, 2L, 3L), session.samples.map { it.tag.epochMillis })
        assertEquals(90, session.samples.last().tag.headingDeg)
    }
}
