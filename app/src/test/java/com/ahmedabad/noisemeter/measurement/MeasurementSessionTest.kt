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
        session.onCaptureEnded(silenced = false)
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

    private fun assertAgreesWithResult(session: MeasurementSession) {
        val result = session.result()!!
        val reading = session.pausedReading()!!
        assertEquals(result.laeq, reading.laeqDb, 1e-9)
        assertEquals(result.min, session.minDb!!, 1e-9)
        assertEquals(result.max, session.maxDb!!, 1e-9)
    }

    @Test
    fun paused_showsTheSamplesSinceTheLastRefresh() {
        val session = warmedUp(SamplingMode.FAST)
        session.addAll(4, 60.0) // refreshed here
        session.addAll(1, 30.0)
        session.addAll(1, 80.0)
        session.onCaptureEnded(silenced = false)
        assertEquals(6, session.samples.size)
        assertEquals(30.0, session.minDb!!, 1e-9)
        assertEquals(80.0, session.maxDb!!, 1e-9)
        assertEquals(750L, session.pausedReading()!!.elapsedMillis)
        assertAgreesWithResult(session)
    }

    @Test
    fun paused_leavesOutAnIncompleteSlowSample() {
        val session = warmedUp(SamplingMode.SLOW)
        session.addAll(8, 60.0)
        session.addAll(5, 90.0)
        session.onCaptureEnded(silenced = false)
        assertEquals(1000L, session.pausedReading()!!.elapsedMillis)
        assertAgreesWithResult(session)
    }

    @Test
    fun silencedMicrophone_losesTheLastHalfSecond() {
        val session = warmedUp(SamplingMode.FAST)
        session.addAll(10, 60.0)
        session.addAll(3, 50.0)
        session.addAll(1, 8.1)
        session.onCaptureEnded(silenced = true)
        assertEquals(10, session.samples.size)
        assertEquals(60.0, session.minDb!!, 1e-9)
        assertAgreesWithResult(session)
    }

    @Test
    fun silencedMicrophone_losesASlowSampleOnlyIfItReachesTheLastHalfSecond() {
        for ((extraBlocks, kept) in listOf(0 to 1, 3 to 1, 4 to 2, 7 to 2)) {
            val session = warmedUp(SamplingMode.SLOW)
            session.addAll(16 + extraBlocks, 60.0)
            session.onCaptureEnded(silenced = true)
            assertEquals("$extraBlocks blocks after the last sample", kept, session.samples.size)
        }
    }

    @Test
    fun silencedMicrophone_keepsSamplesFromBeforeAnEarlierPause() {
        val session = warmedUp(SamplingMode.FAST)
        session.addAll(5, 60.0)
        session.onCaptureEnded(silenced = false)
        session.addAll(4, 200.0) // warm-up
        session.addAll(2, 10.0)
        session.onCaptureEnded(silenced = true)
        session.onCaptureEnded(silenced = true) // resumed, but no sound came back
        assertEquals(5, session.samples.size)
        assertAgreesWithResult(session)
    }

    @Test
    fun silencedMicrophone_mayLeaveNothing() {
        val session = warmedUp(SamplingMode.FAST)
        session.addAll(3, 10.0)
        session.onCaptureEnded(silenced = true)
        assertNull(session.result())
        assertNull(session.pausedReading())
        assertNull(session.minDb)
        assertNull(session.maxDb)
    }

    @Test
    fun resumed_continuesFromThePausedValues() {
        val session = warmedUp(SamplingMode.FAST)
        session.addAll(8, 60.0)
        session.addAll(4, 5.0)
        session.onCaptureEnded(silenced = true)
        session.addAll(4, 200.0) // warm-up
        val reading = session.addAll(4, 70.0).single()
        assertEquals(1500L, reading.elapsedMillis)
        assertEquals(session.result()!!.laeq, reading.laeqDb, 1e-9)
        assertEquals(60.0, session.minDb!!, 1e-9)
    }

    /** The journal only appends, so it must never be given a sample that is discarded later. */
    @Test
    fun settledSamples_areExactlyThoseThatRemain() {
        for (mode in SamplingMode.entries) for (silenced in listOf(false, true)) for (blocks in 1..30) {
            val session = MeasurementSession(mode, 0.0)
            val journal = mutableListOf<RecordedSample>()
            repeat(2) { // the second time after a pause
                repeat(4 + blocks) {
                    session.add(block(60.0))
                    journal += session.settledSamplesFrom(journal.size)
                }
                session.onCaptureEnded(silenced)
                journal += session.settledSamplesFrom(journal.size)
                assertEquals("$mode, silenced $silenced, $blocks blocks", session.samples, journal)
            }
        }
    }
}
