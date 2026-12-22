package com.example.voice

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

/**
 * Streams 24kHz 16-bit PCM mono audio responses from Gemini Live API.
 * Supports immediate interruption (barge-in) when the user speaks over JARVIS.
 */
class AudioPlaybackManager(
    private val onAmplitude: (Float) -> Unit,
    private val onPlaybackIdle: () -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var audioTrack: AudioTrack? = null
    private var chunkChannel = Channel<ByteArray>(Channel.UNLIMITED)

    @Volatile
    private var running = false

    fun ensureStarted() {
        if (running) return
        val sampleRate = 24000
        val minBuffer = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4800)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuffer * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        audioTrack = track
        track.play()
        running = true

        val currentChannel = chunkChannel
        scope.launch {
            for (bytes in currentChannel) {
                if (!running) break
                val amp = AudioCaptureManager.computePcmRms(bytes, bytes.size)
                onAmplitude(amp)
                runCatching { track.write(bytes, 0, bytes.size) }
                if (currentChannel.isEmpty) {
                    onAmplitude(0f)
                    onPlaybackIdle()
                }
            }
        }
    }

    fun enqueuePcm24k(bytes: ByteArray) {
        if (!running) ensureStarted()
        chunkChannel.trySend(bytes)
    }

    fun interrupt() {
        runCatching {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.play()
        }
        // Drain pending queued chunks immediately
        while (chunkChannel.tryReceive().isSuccess) {
            // discard stale audio
        }
        onAmplitude(0f)
        onPlaybackIdle()
    }

    fun release() {
        running = false
        chunkChannel.close()
        chunkChannel = Channel(Channel.UNLIMITED)
        val track = audioTrack
        audioTrack = null
        if (track != null) {
            runCatching { track.stop() }
            runCatching { track.release() }
        }
        onAmplitude(0f)
    }
}
