package com.ahmedabad.noisemeter.measurement

import com.ahmedabad.noisemeter.R
import com.ahmedabad.noisemeter.acoustics.LeqSampler
import com.ahmedabad.noisemeter.acoustics.SamplingMode

/**
 * Feeds microphone audio into [session] until cancelled. Returns only if capture fails, with the
 * message to show. [onReading] is called on a background thread.
 */
suspend fun Microphone.captureInto(session: MeasurementSession, onReading: (LiveReading) -> Unit): Int {
    val sampler = LeqSampler(Microphone.SAMPLE_RATE, SamplingMode.FAST)
    return try {
        capture { chunk -> sampler.process(chunk) { block -> session.add(block)?.let(onReading) } }
        R.string.message_mic_failed
    } catch (_: MicrophoneSilencedException) {
        R.string.message_mic_silent
    } catch (_: MicrophoneException) {
        R.string.message_mic_failed
    } catch (_: SecurityException) {
        R.string.message_permission_needed
    }
}
