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
    val feed = SessionFeed(session, onReading)
    var silenced = false
    return try {
        capture { chunk ->
            if (chunk.any { abs(it) >= CLIP_LEVEL }) onClipped()
            feed.add(chunk)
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

/**
 * Turns the 0.1 s chunks of one capture into blocks for [session].
 *
 * A chunk of pure digital silence is never real sound, so it is withheld and ends what came before it:
 * the chunks at either edge may be partly silent and would pass for a very quiet moment. This happens at
 * the first silent chunk, so that it also holds if the user stops, or the sound returns, before
 * [MAX_SILENT_CHUNKS] in a row show that the microphone is blocked.
 */
internal class SessionFeed(
    private val session: MeasurementSession,
    private val onReading: (LiveReading) -> Unit,
) {
    private var sampler = LeqSampler(Microphone.SAMPLE_RATE, SamplingMode.FAST)
    private var silentChunks = 0

    fun add(chunk: FloatArray) {
        if (chunk.any { it != 0f }) {
            silentChunks = 0
            sampler.process(chunk) { block -> session.add(block)?.let(onReading) }
            return
        }
        if (++silentChunks == 1) {
            session.onCaptureEnded(silenced = true)
            sampler = LeqSampler(Microphone.SAMPLE_RATE, SamplingMode.FAST) // without the sound before the gap
        }
        if (silentChunks >= MAX_SILENT_CHUNKS) throw MicrophoneSilencedException()
    }

    private companion object {
        const val MAX_SILENT_CHUNKS = 10
    }
}
