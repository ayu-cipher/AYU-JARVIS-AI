package com.example.core

/**
 * Core domain models, states, and structured Android action types for JARVIS AI.
 */
enum class AssistantState {
    IDLE,
    CONNECTING,
    WAKE_LISTENING,
    LISTENING,
    PROCESSING,
    SPEAKING,
    PAUSED,
    ERROR
}

sealed class ApiConnectionState {
    data object NotConfigured : ApiConnectionState()
    data object Validating : ApiConnectionState()
    data class Connected(
        val model: String,
        val maskedKey: String,
        val availableModelCount: Int = 0,
        val latencyMs: Long = 0L,
        val checkedAtMillis: Long = System.currentTimeMillis()
    ) : ApiConnectionState()

    data class Error(
        val message: String,
        val errorType: ApiErrorType = ApiErrorType.UNKNOWN
    ) : ApiConnectionState()
}

enum class ApiErrorType {
    INVALID_KEY,
    QUOTA_EXCEEDED,
    NETWORK_UNAVAILABLE,
    TIMEOUT,
    MODEL_NOT_FOUND,
    UNKNOWN
}

enum class AppScreen(val route: String) {
    SPLASH("splash"),
    API_SETUP("api_setup"),
    DASHBOARD("dashboard"),
    CHAT("chat"),
    SETTINGS("settings")
}

enum class MessageSender {
    USER,
    ASSISTANT,
    SYSTEM_ACTION
}

data class ChatMessage(
    val id: Long = 0L,
    val sender: MessageSender,
    val text: String,
    val actionName: String? = null,
    val actionStatus: ActionStatus? = null,
    val timestampMillis: Long = System.currentTimeMillis()
)

enum class ActionStatus {
    SUCCESS,
    NEEDS_CONFIRMATION,
    PERMISSION_REQUIRED,
    UNSUPPORTED,
    FAILED
}

data class ToolCallRequest(
    val callId: String,
    val name: String,
    val args: Map<String, String>,
    val isLive: Boolean = false
)

data class PendingConfirmation(
    val request: ToolCallRequest,
    val title: String,
    val description: String,
    val confirmLabel: String = "Confirm"
)

data class ActionExecutionResult(
    val status: ActionStatus,
    val message: String,
    val details: String? = null
)

data class InitializationProgress(
    val stepLabel: String,
    val progress: Float,
    val complete: Boolean = false
)

data class ServiceSnapshot(
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val isMuted: Boolean = false,
    val statusText: String = "Offline"
)
