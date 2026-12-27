package com.ahmedabad.noisemeter.measurement

import com.ahmedabad.noisemeter.acoustics.SamplingMode
import kotlin.math.PI
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Feeds a steady 1 kHz tone, so any sample below its level comes from a cut-off. */
class SessionFeedTest {
    private val chunkSize = Microphone.SAMPLE_RATE / 10
    private val session = MeasurementSession(SamplingMode.FAST, 100.0)
    private val feed = SessionFeed(session) {}

    /** A chunk of the tone, silent outside [sound]. */
    private fun tone(sound: IntRange = 0 until chunkSize) = FloatArray(chunkSize) {
        if (it in sound) (0.1 * sin(2 * PI * 1000 * (it + 0.5) / Microphone.SAMPLE_RATE)).toFloat() else 0f
    }

    private fun addTone(chunks: Int) = repeat(chunks) { feed.add(tone()) }

    private fun addSilence(chunks: Int) = repeat(chunks) { feed.add(FloatArray(chunkSize)) }

    private fun MeasurementSession.assertOnlyTone(message: String) {
        val result = result()!!
        assertTrue("$message: ${result.min} to ${result.max}", result.max - result.min < 0.1)
    }

    @Test
    fun stoppingDuringSilence_leavesNoTraceOfTheCutOff() {
        // 20 to 24 chunks: every position of the cut-off within the 0.125 s blocks.
        for (chunks in 20..24) for (cutAt in listOf(1, 100, 1200, 2400, 4700)) {
            val session = MeasurementSession(SamplingMode.FAST, 100.0)
            val feed = SessionFeed(session) {}
            repeat(chunks) { feed.add(tone()) }
            feed.add(tone(0 until cutAt))
            feed.add(FloatArray(chunkSize)) // Stop is pressed now, long before the microphone counts as blocked
            session.assertOnlyTone("$chunks chunks, cut at $cutAt")
        }
    }

    @Test
    fun soundReturningAfterAShortSilence_leavesNoTraceOfTheGap() {
        addTone(20)
        feed.add(tone(0 until 300))
        addSilence(5)
        val before = session.samples.size
        feed.add(tone(4500 until chunkSize))
        addTone(20)
        assertTrue(session.samples.size > before)
        session.assertOnlyTone("after the gap")
    }

    @Test
    fun oneSecondOfSilence_endsTheCapture() {
        addTone(20)
        addSilence(9)
        assertThrows(MicrophoneSilencedException::class.java) { addSilence(1) }
    }

    @Test
    fun silenceIsOnlyCountedInARow() {
        repeat(3) {
            addSilence(9)
            addTone(1)
        }
    }

    @Test
    fun continuousSilence_discardsSamplesOnlyOnce() {
        addTone(20) // 2 s: 16 blocks, of which 4 are warm-up and 4 are discarded
        addSilence(1)
        assertEquals(8, session.samples.size)
        addSilence(8)
        assertEquals(8, session.samples.size)
    }

    @Test
    fun silenceFromTheStart_recordsNothing() {
        addSilence(9)
        assertNull(session.result())
    }
}
