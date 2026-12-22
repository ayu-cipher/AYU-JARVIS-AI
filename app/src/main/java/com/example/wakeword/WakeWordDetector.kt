package com.example.wakeword

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import java.util.Locale

/**
 * Local wake-word phrase detector powered by Android SpeechRecognizer.
 * Does NOT stream continuous background audio to Gemini servers.
 * Only notifies onWakeWordDetected when the user's configured activation phrase is heard.
 */
class WakeWordDetector(
    private val context: Context,
    private val onWakeWordDetected: (heardPhrase: String, remainderCommand: String) -> Unit,
    private val onStatusUpdate: (String) -> Unit,
    private val onError: (String) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null

    @Volatile
    private var active = false

    @Volatile
    private var wakePhrase: String = "Hello AYU Jarvis"

    @Volatile
    private var languageTag: String = "en-IN"

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun start(phrase: String, languageBcp47: String) {
        wakePhrase = phrase.trim().ifBlank { "Hello AYU Jarvis" }
        languageTag = languageBcp47
        if (!isAvailable()) {
            onError("On-device/system speech recognition is unavailable on this device.")
            return
        }
        active = true
        mainHandler.post { createAndStartListening() }
    }

    fun stop() {
        active = false
        mainHandler.removeCallbacksAndMessages(null)
        mainHandler.post {
            runCatching { recognizer?.stopListening() }
            runCatching { recognizer?.cancel() }
            runCatching { recognizer?.destroy() }
            recognizer = null
        }
    }

    private fun createAndStartListening() {
        if (!active) return
        runCatching { recognizer?.destroy() }
        recognizer = null

        val instance = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
            ) {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            } else {
                SpeechRecognizer.createSpeechRecognizer(context)
            }
        } catch (_: Exception) {
            SpeechRecognizer.createSpeechRecognizer(context)
        }

        instance.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                onStatusUpdate("Listening for \"$wakePhrase\"")
            }

            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit

            override fun onError(error: Int) {
                if (!active) return
                when (error) {
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                        active = false
                        onError("Microphone permission denied.")
                    }
                    SpeechRecognizer.ERROR_AUDIO -> {
                        scheduleRestart(1200L)
                    }
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                        scheduleRestart(450L)
                    }
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                        scheduleRestart(1400L)
                    }
                    else -> {
                        scheduleRestart(1600L)
                    }
                }
            }

            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                handleMatches(matches)
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                handleMatches(matches, isPartial = true)
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })

        recognizer = instance

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag.ifBlank { Locale.getDefault().toLanguageTag() })
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        }

        runCatching { instance.startListening(intent) }.onFailure {
            scheduleRestart(1500L)
        }
    }

    private fun handleMatches(matches: List<String>?, isPartial: Boolean = false) {
        if (!active) return
        if (!matches.isNullOrEmpty()) {
            for (candidate in matches) {
                val match = matchWakePhrase(candidate, wakePhrase)
                if (match != null) {
                    active = false
                    mainHandler.removeCallbacksAndMessages(null)
                    runCatching { recognizer?.destroy() }
                    recognizer = null
                    onWakeWordDetected(candidate, match)
                    return
                }
            }
        }
        if (!isPartial) {
            scheduleRestart(400L)
        }
    }

    private fun scheduleRestart(delayMs: Long) {
        mainHandler.removeCallbacksAndMessages(null)
        mainHandler.postDelayed({
            if (active) createAndStartListening()
        }, delayMs)
    }

    companion object {
        /**
         * Normalizes spoken text and checks for the user's configured wake phrase.
         * Returns the trailing command text after the wake phrase, or null if no match.
         */
        fun matchWakePhrase(spoken: String, configuredPhrase: String): String? {
            val cleanSpoken = spoken.lowercase(Locale.ROOT)
                .replace(Regex("[^a-z0-9\\s]"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            val cleanPhrase = configuredPhrase.lowercase(Locale.ROOT)
                .replace(Regex("[^a-z0-9\\s]"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()

            if (cleanPhrase.isBlank() || cleanSpoken.isBlank()) return null

            val directIdx = cleanSpoken.indexOf(cleanPhrase)
            if (directIdx >= 0) {
                return cleanSpoken.substring(directIdx + cleanPhrase.length).trim()
            }

            // Friendly phonetic alias check for common speech-to-text variants of "AYU"
            val normalizedSpoken = cleanSpoken
                .replace("i you", "ayu")
                .replace("are you", "ayu")
                .replace("hey ", "hello ")
            val normalizedPhrase = cleanPhrase
                .replace("hey ", "hello ")
            val aliasIdx = normalizedSpoken.indexOf(normalizedPhrase)
            if (aliasIdx >= 0) {
                return normalizedSpoken.substring(aliasIdx + normalizedPhrase.length).trim()
            }

            return null
        }
    }
}
