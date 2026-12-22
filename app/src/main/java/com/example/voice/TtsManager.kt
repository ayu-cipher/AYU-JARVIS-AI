package com.example.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import java.util.UUID

/**
 * Android TextToSpeech manager for speaking REST-mode Gemini responses and confirmations.
 */
class TtsManager(
    context: Context,
    private val onSpeakingChanged: (Boolean) -> Unit
) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = TextToSpeech(context.applicationContext, this)
    private var ready: Boolean = false
    private var currentSpeed: Float = 1.0f
    private var currentLanguageTag: String = "en-IN"

    override fun onInit(status: Int) {
        ready = status == TextToSpeech.SUCCESS
        if (ready) {
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    onSpeakingChanged(true)
                }

                override fun onDone(utteranceId: String?) {
                    onSpeakingChanged(false)
                }

                @Deprecated("Deprecated in API 21")
                override fun onError(utteranceId: String?) {
                    onSpeakingChanged(false)
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    onSpeakingChanged(false)
                }
            })
            applyLanguage(currentLanguageTag)
            tts?.setSpeechRate(currentSpeed)
        }
    }

    fun configure(languageTag: String, speed: Float) {
        currentLanguageTag = languageTag
        currentSpeed = speed.coerceIn(0.6f, 1.8f)
        if (ready) {
            applyLanguage(currentLanguageTag)
            tts?.setSpeechRate(currentSpeed)
        }
    }

    fun speak(text: String) {
        if (!ready || text.isBlank()) return
        val sanitized = text.replace(Regex("[*_#`]"), "").trim()
        tts?.speak(sanitized, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
    }

    fun stop() {
        runCatching { tts?.stop() }
        onSpeakingChanged(false)
    }

    fun shutdown() {
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        ready = false
    }

    private fun applyLanguage(tag: String) {
        val locale = Locale.forLanguageTag(tag)
        val result = tts?.setLanguage(locale)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            tts?.setLanguage(Locale.ENGLISH)
        }
    }
}
