package com.ahmedabad.noisemeter.measurement

import android.Manifest
import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AudioEffect
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import androidx.annotation.RequiresPermission
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * How audio reaches the app. [nominalOffsetDb] converts digital level to an estimated dB SPL, from the
 * sensitivity the Android Compatibility Definition specifies for each source:
 * 94 dB SPL -> RMS 520 of 32768 when unprocessed, 90 dB SPL -> RMS 2500 for voice recognition.
 * Real phones deviate by several dB, so this does not replace calibration.
 */
enum class InputPath(val audioSource: Int, val nominalOffsetDb: Double) {
    UNPROCESSED(MediaRecorder.AudioSource.UNPROCESSED, 130.0),
    VOICE_RECOGNITION(MediaRecorder.AudioSource.VOICE_RECOGNITION, 112.4),
}

class MicrophoneException(message: String, cause: Throwable? = null) : IOException(message, cause)

/** Only digital zeros are arriving: the mic is blocked by a privacy switch or used by another app. */
class MicrophoneSilencedException : IOException("Microphone delivers only silence")

/**
 * Captures the built-in microphone with as little processing as the device allows.
 *
 * @param inputPath one of [availableInputPaths]; each needs its own calibration.
 */
class Microphone(context: Context, val inputPath: InputPath) {
    private val audioManager = context.getSystemService(AudioManager::class.java)

    /**
     * Records until cancelled, calling [onChunk] on a background thread. The array is reused between
     * calls. Chunks of pure digital silence are never real sound, so they are withheld.
     */
    @RequiresPermission(Manifest.permission.RECORD_AUDIO)
    suspend fun capture(onChunk: (FloatArray) -> Unit): Unit = withContext(Dispatchers.Default) {
        val record = open()
        val effects = disableEffects(record.audioSessionId)
        try {
            record.startRecording()
            if (record.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                throw MicrophoneException("Recording did not start")
            }
            val chunk = FloatArray(SAMPLE_RATE / CHUNKS_PER_SECOND)
            var silentChunks = 0
            while (true) {
                ensureActive()
                val read = record.read(chunk, 0, chunk.size, AudioRecord.READ_BLOCKING)
                if (read != chunk.size) throw MicrophoneException("Read returned $read")
                if (chunk.all { it == 0f }) {
                    if (++silentChunks >= MAX_SILENT_CHUNKS) throw MicrophoneSilencedException()
                } else {
                    silentChunks = 0
                    onChunk(chunk)
                }
            }
        } finally {
            effects.forEach { it.release() }
            record.release()
        }
    }

    @RequiresPermission(Manifest.permission.RECORD_AUDIO)
    private fun open(): AudioRecord {
        val record = try {
            AudioRecord.Builder()
                .setAudioSource(inputPath.audioSource)
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                        .build(),
                )
                // Two seconds, so a briefly busy CPU does not lose audio.
                .setBufferSizeInBytes(2 * SAMPLE_RATE * Float.SIZE_BYTES)
                .build()
        } catch (e: UnsupportedOperationException) {
            throw MicrophoneException("Microphone could not be opened", e)
        }
        // Stay on the phone's own mic even when a headset is connected.
        audioManager.getDevices(AudioManager.GET_DEVICES_INPUTS)
            .firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_MIC }
            ?.let(record::setPreferredDevice)
        return record
    }

    /** Switches off platform processing. The effects must stay alive for as long as recording does. */
    private fun disableEffects(sessionId: Int): List<AudioEffect> = listOfNotNull(
        if (NoiseSuppressor.isAvailable()) NoiseSuppressor.create(sessionId) else null,
        if (AutomaticGainControl.isAvailable()) AutomaticGainControl.create(sessionId) else null,
        if (AcousticEchoCanceler.isAvailable()) AcousticEchoCanceler.create(sessionId) else null,
    ).onEach { it.enabled = false }

    companion object {
        const val SAMPLE_RATE = 48_000

        /** The sources this phone offers, best first: UNPROCESSED only where the phone declares it. */
        fun availableInputPaths(context: Context): List<InputPath> {
            val audioManager = context.getSystemService(AudioManager::class.java)
            val unprocessed = audioManager.getProperty(AudioManager.PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED) == "true"
            return if (unprocessed) InputPath.entries else listOf(InputPath.VOICE_RECOGNITION)
        }

        /** [preferred] if this phone offers it, otherwise the best source it has. */
        fun resolveInputPath(context: Context, preferred: InputPath?): InputPath =
            availableInputPaths(context).let { available -> preferred?.takeIf { it in available } ?: available.first() }
        private const val CHUNKS_PER_SECOND = 10
        private const val MAX_SILENT_CHUNKS = 10
    }
}
