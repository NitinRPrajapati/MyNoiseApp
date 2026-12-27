package com.ahmedabad.noisemeter.measurement

import com.ahmedabad.noisemeter.R
import com.ahmedabad.noisemeter.acoustics.LeqSampler
import com.ahmedabad.noisemeter.acoustics.SamplingMode
import kotlin.math.abs

/** A sample this close to digital full scale is taken as clipped: the sound was louder than the input can take. */
private const val CLIP_LEVEL = 0.999f

/**
 * Feeds microphone audio into [session] until cancelled. Returns only if capture fails, with the
 * message to show. [onReading] and [onClipped] are called on a background thread. Clipping is only
 * reported; the levels are computed as before. [session] is told when capture ends, however it ends.
 */
suspend fun Microphone.captureInto(
    session: MeasurementSession,
    onClipped: () -> Unit = {},
    onReading: (LiveReading) -> Unit,
): Int {
    val sampler = LeqSampler(Microphone.SAMPLE_RATE, SamplingMode.FAST)
    var silenced = false
    return try {
        capture { chunk ->
            if (chunk.any { abs(it) >= CLIP_LEVEL }) onClipped()
            sampler.process(chunk) { block -> session.add(block)?.let(onReading) }
        }
        R.string.message_mic_failed
    } catch (_: MicrophoneSilencedException) {
        silenced = true
        R.string.message_mic_silent
    } catch (_: MicrophoneException) {
        R.string.message_mic_failed
    } catch (_: SecurityException) {
        R.string.message_permission_needed
    } finally {
        session.onCaptureEnded(silenced)
    }
}
