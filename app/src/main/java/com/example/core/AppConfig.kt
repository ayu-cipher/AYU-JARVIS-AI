package com.example.core

/**
 * Centralized application configuration for JARVIS AI by AYU CIPHER.
 * Update social links, default models, voices, and assistant identity here.
 */
object AppConfig {
    const val APP_TITLE = "JARVIS AI"
    const val DEVELOPER_NAME = "AYU CIPHER"
    const val BRAND_LABEL = "MADE BY AYU"
    const val AI_ENGINE_LABEL = "Google Gemini"

    // Configurable social links
    const val YOUTUBE_CHANNEL_URL = "https://www.youtube.com/@Ayucipher"
    const val YOUTUBE_IS_PLACEHOLDER = false
    const val INSTAGRAM_PROFILE_URL = "https://www.instagram.com/ayu_cipher/"
    const val INSTAGRAM_IS_PLACEHOLDER = false
    const val TELEGRAM_COMMUNITY_URL = "https://t.me/ayu_cipher"

    const val DEFAULT_WAKE_WORD = "Hello AYU Jarvis"

    const val DEFAULT_CHAT_MODEL = "gemini-2.5-flash"
    const val DEFAULT_LIVE_MODEL = "gemini-2.5-flash-native-audio-preview-09-2025"

    val AVAILABLE_CHAT_MODELS = listOf(
        ModelOption("gemini-2.5-flash", "Gemini 2.5 Flash", "Fast multimodal reasoning & tool calling"),
        ModelOption("gemini-2.5-pro", "Gemini 2.5 Pro", "Deep reasoning for complex questions"),
        ModelOption("gemini-2.0-flash", "Gemini 2.0 Flash", "Low-latency general assistant model")
    )

    val AVAILABLE_LIVE_MODELS = listOf(
        ModelOption(
            "gemini-2.5-flash-native-audio-preview-09-2025",
            "Gemini 2.5 Native Audio",
            "Real-time natural voice via Gemini Live"
        ),
        ModelOption(
            "gemini-2.0-flash-live-001",
            "Gemini 2.0 Flash Live",
            "Bidirectional audio streaming session"
        )
    )

    val AVAILABLE_VOICES = listOf(
        VoiceOption("Charon", "Charon", "Deep, calm & composed"),
        VoiceOption("Puck", "Puck", "Bright & conversational"),
        VoiceOption("Kore", "Kore", "Clear & crisp"),
        VoiceOption("Fenrir", "Fenrir", "Warm & resonant"),
        VoiceOption("Aoede", "Aoede", "Smooth & expressive")
    )

    val AVAILABLE_LANGUAGES = listOf(
        LanguageOption("auto", "Auto (EN / HI / Hinglish)", "en-IN"),
        LanguageOption("en", "English", "en-US"),
        LanguageOption("hi", "Hindi (हिंदी)", "hi-IN"),
        LanguageOption("hinglish", "Hinglish", "en-IN")
    )

    const val BASE_REST_URL = "https://generativelanguage.googleapis.com/v1beta"
    const val BASE_LIVE_WS_URL =
        "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent"

    fun buildSystemInstruction(languageCode: String): String {
        val languageDirective = when (languageCode) {
            "hi" -> "Respond primarily in natural conversational Hindi (Devanagari or Hinglish if easier to speak clearly)."
            "en" -> "Respond primarily in crisp, natural English."
            "hinglish" -> "Respond naturally in friendly Hinglish (Hindi + English mix written in Latin script)."
            else -> "Detect the user's language automatically and respond naturally in English, Hindi, or Hinglish."
        }
        return """
            You are JARVIS, an advanced personal AI assistant created by AYU CIPHER.
            You are intelligent, polite, efficient, and proactive.
            You communicate naturally, understand Hindi, English, and Hinglish, and help the user with everyday tasks.
            You are powered by Google Gemini.
            $languageDirective
            Voice behavior:
            - Keep answers short and natural for simple commands (e.g., "Yes, how can I help you?", "Certainly.", "Done. YouTube is now open.").
            - Provide detailed explanations only when asked.
            - Avoid robotic repetition and handle interruptions gracefully.
            - Use the provided Android tool functions whenever the user asks to open apps, search YouTube, check battery, read date/time, check connectivity, adjust volume, toggle flashlight, open system settings, set alarms/reminders, read device info, or navigate (back/home/recents).
            - Never claim an action succeeded until the tool returns a success status. If a tool fails or is unsupported/disabled, explain honestly.
            - Never invent fake system states or suggest executing arbitrary shell commands.
        """.trimIndent()
    }
}

data class ModelOption(val id: String, val label: String, val description: String)
data class VoiceOption(val id: String, val label: String, val style: String)
data class LanguageOption(val code: String, val label: String, val bcp47: String)
