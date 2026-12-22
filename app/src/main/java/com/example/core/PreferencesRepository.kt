package com.example.core

import android.content.Context
import android.content.SharedPreferences

data class JarvisSettings(
    val chatModel: String = AppConfig.DEFAULT_CHAT_MODEL,
    val liveModel: String = AppConfig.DEFAULT_LIVE_MODEL,
    val selectedVoice: String = AppConfig.AVAILABLE_VOICES.first().id,
    val speechSpeed: Float = 1.0f,
    val ttsEnabled: Boolean = true,
    val wakeWordPhrase: String = AppConfig.DEFAULT_WAKE_WORD,
    val wakeWordEnabled: Boolean = false,
    val languageCode: String = "auto",
    val saveHistory: Boolean = true,
    val useLiveMode: Boolean = true
)

class PreferencesRepository(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadSettings(): JarvisSettings = JarvisSettings(
        chatModel = prefs.getString(KEY_CHAT_MODEL, AppConfig.DEFAULT_CHAT_MODEL)
            ?: AppConfig.DEFAULT_CHAT_MODEL,
        liveModel = prefs.getString(KEY_LIVE_MODEL, AppConfig.DEFAULT_LIVE_MODEL)
            ?: AppConfig.DEFAULT_LIVE_MODEL,
        selectedVoice = prefs.getString(KEY_VOICE, AppConfig.AVAILABLE_VOICES.first().id)
            ?: AppConfig.AVAILABLE_VOICES.first().id,
        speechSpeed = prefs.getFloat(KEY_SPEECH_SPEED, 1.0f).coerceIn(0.6f, 1.8f),
        ttsEnabled = prefs.getBoolean(KEY_TTS_ENABLED, true),
        wakeWordPhrase = prefs.getString(KEY_WAKE_WORD, AppConfig.DEFAULT_WAKE_WORD)
            ?.takeIf { it.isNotBlank() } ?: AppConfig.DEFAULT_WAKE_WORD,
        wakeWordEnabled = prefs.getBoolean(KEY_WAKE_WORD_ENABLED, false),
        languageCode = prefs.getString(KEY_LANGUAGE, "auto") ?: "auto",
        saveHistory = prefs.getBoolean(KEY_SAVE_HISTORY, true),
        useLiveMode = prefs.getBoolean(KEY_USE_LIVE_MODE, true)
    )

    fun saveSettings(settings: JarvisSettings) {
        prefs.edit()
            .putString(KEY_CHAT_MODEL, settings.chatModel)
            .putString(KEY_LIVE_MODEL, settings.liveModel)
            .putString(KEY_VOICE, settings.selectedVoice)
            .putFloat(KEY_SPEECH_SPEED, settings.speechSpeed.coerceIn(0.6f, 1.8f))
            .putBoolean(KEY_TTS_ENABLED, settings.ttsEnabled)
            .putString(KEY_WAKE_WORD, settings.wakeWordPhrase.trim().ifBlank { AppConfig.DEFAULT_WAKE_WORD })
            .putBoolean(KEY_WAKE_WORD_ENABLED, settings.wakeWordEnabled)
            .putString(KEY_LANGUAGE, settings.languageCode)
            .putBoolean(KEY_SAVE_HISTORY, settings.saveHistory)
            .putBoolean(KEY_USE_LIVE_MODE, settings.useLiveMode)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "jarvis_app_settings"
        private const val KEY_CHAT_MODEL = "chat_model"
        private const val KEY_LIVE_MODEL = "live_model"
        private const val KEY_VOICE = "selected_voice"
        private const val KEY_SPEECH_SPEED = "speech_speed"
        private const val KEY_TTS_ENABLED = "tts_enabled"
        private const val KEY_WAKE_WORD = "wake_word_phrase"
        private const val KEY_WAKE_WORD_ENABLED = "wake_word_enabled"
        private const val KEY_LANGUAGE = "language_code"
        private const val KEY_SAVE_HISTORY = "save_history"
        private const val KEY_USE_LIVE_MODE = "use_live_mode"
    }
}
