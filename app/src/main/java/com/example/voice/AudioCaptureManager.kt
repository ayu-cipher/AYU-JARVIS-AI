package com.example.voice

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.sqrt

/**
 * Captures 16kHz 16-bit PCM mono microphone frames in memory for Gemini Live sessions.
 * Never persists audio to storage.
 */
class AudioCaptureManager {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var captureJob: Job? = null
    private var audioRecord: AudioRecord? = null

    @Volatile
    private var muted: Boolean = false

    @SuppressLint("MissingPermission")
    fun start(
        onAudioChunk: (ByteArray) -> Unit,
        onAmplitude: (Float) -> Unit,
        onError: (String) -> Unit
    ): Boolean {
        stop()

        val sampleRate = 16000
        val channelConfig = AudioFormat.CHANNEL_IN_MONO
        val encoding = AudioFormat.ENCODING_PCM_16BIT
        val minBuf = AudioRecord.getMinBufferSize(sampleRate, channelConfig, encoding)
        if (minBuf <= 0) {
            onError("Microphone buffer initialization failed on this device.")
            return false
        }
        val bufferSize = maxOf(minBuf * 2, 3200) // ~100ms chunks at 16kHz mono 16-bit

        val recorder = try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                sampleRate,
                channelConfig,
                encoding,
                bufferSize
            )
        } catch (_: SecurityException) {
            onError("Microphone permission is required to start listening.")
            return false
        } catch (e: Exception) {
            onError(e.message ?: "Unable to initialize microphone hardware.")
            return false
        }

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            onError("Microphone is currently busy or unavailable.")
            return false
        }

        audioRecord = recorder
        muted = false
        try {
            recorder.startRecording()
        } catch (e: Exception) {
            recorder.release()
            audioRecord = null
            onError(e.message ?: "Could not start microphone recording.")
            return false
        }

        captureJob = scope.launch {
            val readBuffer = ByteArray(3200)
            while (isActive) {
                val count = recorder.read(readBuffer, 0, readBuffer.size)
                if (count > 0) {
                    if (muted) {
                        onAmplitude(0f)
                        continue
                    }
                    val chunk = readBuffer.copyOf(count)
                    onAmplitude(computePcmRms(chunk, count))
                    onAudioChunk(chunk)
                } else if (count < 0) {
                    onError("Microphone stream interrupted (code $count).")
                    break
                }
            }
        }
        return true
    }

    fun setMuted(isMuted: Boolean) {
        muted = isMuted
    }

    fun isMuted(): Boolean = muted

    fun stop() {
        captureJob?.cancel()
        captureJob = null
        val rec = audioRecord
        audioRecord = null
        if (rec != null) {
            runCatching { rec.stop() }
            runCatching { rec.release() }
        }
    }

    companion object {
        fun computePcmRms(bytes: ByteArray, length: Int): Float {
            val sampleCount = length / 2
            if (sampleCount <= 0) return 0f
            var sumSq = 0.0
            var i = 0
            while (i + 1 < length) {
                val low = bytes[i].toInt() and 0xFF
                val high = bytes[i + 1].toInt()
                val sample = ((high shl 8) or low).toShort().toDouble()
                sumSq += sample * sample
                i += 2
            }
            val rms = sqrt(sumSq / sampleCount)
            return (rms / 12000.0).toFloat().coerceIn(0f, 1f)
        }
    }
}
