package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.accessibility.JarvisAccessibilityService
import com.example.ai.GeminiApiClient
import com.example.ai.GeminiChatResult
import com.example.ai.GeminiLiveClient
import com.example.ai.GeminiLiveListener
import com.example.core.ActionExecutionResult
import com.example.core.ActionStatus
import com.example.core.ApiConnectionState
import com.example.core.AppConfig
import com.example.core.AppScreen
import com.example.core.AssistantState
import com.example.core.ChatMessage
import com.example.core.InitializationProgress
import com.example.core.JarvisSettings
import com.example.core.MessageSender
import com.example.core.PendingConfirmation
import com.example.core.PreferencesRepository
import com.example.core.SecureKeyStore
import com.example.core.ServiceSnapshot
import com.example.core.ToolCallRequest
import com.example.data.ConversationRepository
import com.example.data.JarvisDatabase
import com.example.devicecontrol.DeviceActionExecutor
import com.example.permissions.PermissionHelper
import com.example.permissions.PermissionStatusSnapshot
import com.example.service.JarvisForegroundService
import com.example.service.ServiceStateBus
import com.example.voice.AudioCaptureManager
import com.example.voice.AudioPlaybackManager
import com.example.voice.TtsManager
import com.example.wakeword.WakeWordDetector
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import java.util.UUID

data class PendingRestToolBatch(
    val priorHistory: List<ChatMessage>,
    val rawModelParts: JSONArray,
    val remaining: MutableList<ToolCallRequest>,
    val completed: MutableList<Pair<ToolCallRequest, Map<String, String>>>
)

class JarvisViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val keyStore = SecureKeyStore(appContext)
    private val prefsRepo = PreferencesRepository(appContext)
    private val db = JarvisDatabase.getInstance(appContext)
    private val conversationRepo = ConversationRepository(db.conversationDao())
    private val geminiApi = GeminiApiClient()
    private val actionExecutor = DeviceActionExecutor(appContext)

    private val _currentScreen = MutableStateFlow(AppScreen.SPLASH)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    private val _initProgress = MutableStateFlow(
        InitializationProgress("INITIALIZING SYSTEM...", 0.1f, false)
    )
    val initProgress: StateFlow<InitializationProgress> = _initProgress.asStateFlow()

    private val _settings = MutableStateFlow(prefsRepo.loadSettings())
    val settings: StateFlow<JarvisSettings> = _settings.asStateFlow()

    private val _apiState = MutableStateFlow<ApiConnectionState>(ApiConnectionState.NotConfigured)
    val apiState: StateFlow<ApiConnectionState> = _apiState.asStateFlow()

    private val _assistantState = MutableStateFlow(AssistantState.IDLE)
    val assistantState: StateFlow<AssistantState> = _assistantState.asStateFlow()

    private val _audioAmplitude = MutableStateFlow(0f)
    val audioAmplitude: StateFlow<Float> = _audioAmplitude.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    private val _liveTranscript = MutableStateFlow("")
    val liveTranscript: StateFlow<String> = _liveTranscript.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _errorBanner = MutableStateFlow<String?>(null)
    val errorBanner: StateFlow<String?> = _errorBanner.asStateFlow()

    private val _isSendingChat = MutableStateFlow(false)
    val isSendingChat: StateFlow<Boolean> = _isSendingChat.asStateFlow()

    private val _pendingConfirmation = MutableStateFlow<PendingConfirmation?>(null)
    val pendingConfirmation: StateFlow<PendingConfirmation?> = _pendingConfirmation.asStateFlow()

    private val _permissions = MutableStateFlow(PermissionHelper.snapshot(appContext))
    val permissions: StateFlow<PermissionStatusSnapshot> = _permissions.asStateFlow()

    private val _isBackgroundRunning = MutableStateFlow(false)
    val isBackgroundRunning: StateFlow<Boolean> = _isBackgroundRunning.asStateFlow()

    private val _sessionMessages = MutableStateFlow<List<ChatMessage>>(emptyList())

    val persistedMessages: StateFlow<List<ChatMessage>> = conversationRepo.messages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val messages: StateFlow<List<ChatMessage>> = kotlinx.coroutines.flow.combine(
        _settings,
        persistedMessages,
        _sessionMessages
    ) { currentSettings, persisted, session ->
        if (currentSettings.saveHistory) persisted else session
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val serviceState: StateFlow<ServiceSnapshot> = ServiceStateBus.state

    private var pendingRestBatch: PendingRestToolBatch? = null
    private var liveOutputBuffer = StringBuilder()
    private var liveInputBuffer = StringBuilder()

    private val audioCapture = AudioCaptureManager()
    private val audioPlayback: AudioPlaybackManager = AudioPlaybackManager(
        onAmplitude = { amp ->
            if (_assistantState.value == AssistantState.SPEAKING) {
                _audioAmplitude.value = amp
            }
        },
        onPlaybackIdle = {
            if (_assistantState.value == AssistantState.SPEAKING && liveClient.isConnected()) {
                _assistantState.value = AssistantState.LISTENING
                _audioAmplitude.value = 0f
            }
        }
    )

    private val ttsManager = TtsManager(appContext) { speaking ->
        if (!liveClient.isConnected()) {
            _assistantState.value = if (speaking) {
                AssistantState.SPEAKING
            } else if (_isBackgroundRunning.value && _settings.value.wakeWordEnabled) {
                AssistantState.WAKE_LISTENING
            } else {
                AssistantState.IDLE
            }
            if (!speaking) _audioAmplitude.value = 0f
        }
    }

    private val wakeDetector = WakeWordDetector(
        context = appContext,
        onWakeWordDetected = { heard, remainder ->
            viewModelScope.launch {
                _statusBanner.value = "Wake phrase detected: \"$heard\""
                startLiveVoiceSession(initialCommand = remainder)
            }
        },
        onStatusUpdate = { status ->
            if (_assistantState.value == AssistantState.WAKE_LISTENING) {
                _liveTranscript.value = status
                JarvisForegroundService.updateStatus(appContext, status, isPaused = false)
            }
        },
        onError = { err ->
            _errorBanner.value = err
            if (_assistantState.value == AssistantState.WAKE_LISTENING) {
                _assistantState.value = AssistantState.ERROR
            }
        }
    )

    private val liveClient: GeminiLiveClient = GeminiLiveClient(object : GeminiLiveListener {
        override fun onLiveReady() {
            viewModelScope.launch {
                _assistantState.value = AssistantState.LISTENING
                _errorBanner.value = null
                _statusBanner.value = "Gemini Live connected"
                JarvisForegroundService.updateStatus(appContext, "Live voice active", isPaused = false)
                audioPlayback.ensureStarted()

                val startedMic = audioCapture.start(
                    onAudioChunk = { chunk -> liveClient.sendPcmAudioChunk(chunk) },
                    onAmplitude = { amp ->
                        if (_assistantState.value == AssistantState.LISTENING) {
                            _audioAmplitude.value = amp
                        }
                    },
                    onError = { micErr ->
                        viewModelScope.launch {
                            _errorBanner.value = micErr
                            stopAssistant()
                        }
                    }
                )
                if (!startedMic) {
                    liveClient.disconnect("Microphone unavailable")
                    _assistantState.value = AssistantState.ERROR
                }
            }
        }

        override fun onAudioChunkReceived(pcm24kBytes: ByteArray) {
            _assistantState.value = AssistantState.SPEAKING
            audioPlayback.enqueuePcm24k(pcm24kBytes)
        }

        override fun onInputTranscript(text: String) {
            liveInputBuffer.append(text)
            _liveTranscript.value = liveInputBuffer.toString().trim()
        }

        override fun onOutputTranscript(text: String) {
            liveOutputBuffer.append(text)
            _liveTranscript.value = liveOutputBuffer.toString().trim()
        }

        override fun onInterrupted() {
            audioPlayback.interrupt()
            liveOutputBuffer.clear()
            _assistantState.value = AssistantState.LISTENING
        }

        override fun onTurnComplete() {
            val userText = liveInputBuffer.toString().trim()
            val aiText = liveOutputBuffer.toString().trim()
            liveInputBuffer.clear()
            liveOutputBuffer.clear()
            viewModelScope.launch {
                if (userText.isNotBlank()) recordMessage(MessageSender.USER, userText)
                if (aiText.isNotBlank()) recordMessage(MessageSender.ASSISTANT, aiText)
            }
        }

        override fun onToolCall(calls: List<ToolCallRequest>) {
            viewModelScope.launch {
                calls.forEach { call -> processSingleToolCall(call) }
            }
        }

        override fun onLiveClosed(reason: String) {
            viewModelScope.launch {
                audioCapture.stop()
                _audioAmplitude.value = 0f
                if (_isBackgroundRunning.value && _settings.value.wakeWordEnabled &&
                    PermissionHelper.hasMicrophonePermission(appContext)
                ) {
                    _assistantState.value = AssistantState.WAKE_LISTENING
                    startWakeWordLoop()
                } else if (_assistantState.value != AssistantState.ERROR &&
                    _assistantState.value != AssistantState.PAUSED
                ) {
                    _assistantState.value = AssistantState.IDLE
                }
            }
        }

        override fun onLiveError(errorMessage: String) {
            viewModelScope.launch {
                audioCapture.stop()
                _audioAmplitude.value = 0f
                _errorBanner.value = errorMessage
                _assistantState.value = AssistantState.ERROR
                JarvisForegroundService.updateStatus(appContext, "Connection error", isPaused = false)
            }
        }
    })

    init {
        configureTtsFromSettings(_settings.value)
        observeServiceCommands()
        observeAccessibilityConnection()
        runRealInitialization()
    }

    private fun observeServiceCommands() {
        viewModelScope.launch {
            ServiceStateBus.commands.collect { cmd ->
                when (cmd) {
                    JarvisForegroundService.ACTION_PAUSE -> pauseAssistantInternal()
                    JarvisForegroundService.ACTION_RESUME -> resumeAssistantInternal()
                    JarvisForegroundService.ACTION_STOP -> stopAssistantInternal(stopService = false)
                }
            }
        }
    }

    private fun observeAccessibilityConnection() {
        viewModelScope.launch {
            JarvisAccessibilityService.isConnected.collect {
                refreshPermissions()
            }
        }
    }

    private fun runRealInitialization() {
        viewModelScope.launch {
            _initProgress.value = InitializationProgress("INITIALIZING SYSTEM...", 0.22f)
            delay(280)

            _initProgress.value = InitializationProgress("LOADING SECURE KEYSTORE...", 0.48f)
            val savedKey = keyStore.getApiKey()
            val loadedSettings = prefsRepo.loadSettings()
            _settings.value = loadedSettings
            configureTtsFromSettings(loadedSettings)
            refreshPermissions()
            delay(260)

            _initProgress.value = InitializationProgress("READYING LOCAL STORAGE...", 0.68f)
            runCatching { conversationRepo.getMessageCount() }
            delay(220)

            if (!savedKey.isNullOrBlank()) {
                _initProgress.value = InitializationProgress("CONNECTING TO GEMINI...", 0.85f)
                val result = geminiApi.validateApiKey(savedKey, loadedSettings.chatModel)
                _apiState.value = result
                _initProgress.value = InitializationProgress("SYSTEM READY", 1.0f, complete = true)
                delay(420)
                _currentScreen.value = if (result is ApiConnectionState.Connected) {
                    AppScreen.DASHBOARD
                } else {
                    AppScreen.API_SETUP
                }
            } else {
                _apiState.value = ApiConnectionState.NotConfigured
                _initProgress.value = InitializationProgress("API KEY REQUIRED", 1.0f, complete = true)
                delay(420)
                _currentScreen.value = AppScreen.API_SETUP
            }
        }
    }

    fun navigateTo(screen: AppScreen) {
        _errorBanner.value = null
        refreshPermissions()
        _currentScreen.value = screen
    }

    fun refreshPermissions() {
        _permissions.value = PermissionHelper.snapshot(appContext)
    }

    fun dismissError() {
        _errorBanner.value = null
        if (_assistantState.value == AssistantState.ERROR) {
            _assistantState.value = AssistantState.IDLE
        }
    }

    fun dismissStatus() {
        _statusBanner.value = null
    }

    // ---- API Key Configuration ----

    fun connectAndSaveApiKey(rawKey: String, onSuccessNavigate: Boolean = true) {
        val clean = rawKey.trim()
        viewModelScope.launch {
            _apiState.value = ApiConnectionState.Validating
            _errorBanner.value = null
            val result = geminiApi.validateApiKey(clean, _settings.value.chatModel)
            _apiState.value = result
            if (result is ApiConnectionState.Connected) {
                keyStore.saveApiKey(clean)
                _statusBanner.value = "Connected to Gemini (${result.latencyMs} ms)"
                if (onSuccessNavigate) {
                    _currentScreen.value = AppScreen.DASHBOARD
                }
            }
        }
    }

    fun testSavedConnection() {
        val saved = keyStore.getApiKey()
        if (saved.isNullOrBlank()) {
            _apiState.value = ApiConnectionState.NotConfigured
            return
        }
        connectAndSaveApiKey(saved, onSuccessNavigate = false)
    }

    fun removeApiKey() {
        stopAssistant()
        keyStore.clearApiKey()
        _apiState.value = ApiConnectionState.NotConfigured
        _statusBanner.value = "API key removed from Android Keystore"
        _currentScreen.value = AppScreen.API_SETUP
    }

    fun getMaskedKeyHint(): String? = keyStore.getMaskedKeyHint()

    // ---- Settings ----

    fun updateSettings(transform: (JarvisSettings) -> JarvisSettings) {
        val updated = transform(_settings.value)
        _settings.value = updated
        prefsRepo.saveSettings(updated)
        configureTtsFromSettings(updated)

        val currentApi = _apiState.value
        if (currentApi is ApiConnectionState.Connected && currentApi.model != updated.chatModel) {
            _apiState.value = currentApi.copy(model = updated.chatModel)
        }
    }

    private fun configureTtsFromSettings(s: JarvisSettings) {
        val langTag = AppConfig.AVAILABLE_LANGUAGES.firstOrNull { it.code == s.languageCode }?.bcp47
            ?: "en-IN"
        ttsManager.configure(langTag, s.speechSpeed)
    }

    // ---- Voice / Live / Wake-Word ----

    fun togglePrimaryAssistant() {
        when (_assistantState.value) {
            AssistantState.IDLE, AssistantState.ERROR -> {
                if (!keyStore.hasApiKey()) {
                    _currentScreen.value = AppScreen.API_SETUP
                    return
                }
                if (!PermissionHelper.hasMicrophonePermission(appContext)) {
                    _errorBanner.value = "Microphone permission is required for voice conversations."
                    return
                }
                startLiveVoiceSession()
            }
            AssistantState.PAUSED -> resumeAssistantInternal()
            AssistantState.LISTENING,
            AssistantState.SPEAKING,
            AssistantState.CONNECTING,
            AssistantState.WAKE_LISTENING,
            AssistantState.PROCESSING -> {
                stopAssistant()
            }
        }
    }

    fun startLiveVoiceSession(initialCommand: String = "") {
        val apiKey = keyStore.getApiKey()
        if (apiKey.isNullOrBlank()) {
            _errorBanner.value = "Please configure your Gemini API key first."
            _currentScreen.value = AppScreen.API_SETUP
            return
        }
        if (!PermissionHelper.hasMicrophonePermission(appContext)) {
            _errorBanner.value = "Microphone permission denied. Grant permission to talk to JARVIS."
            return
        }

        wakeDetector.stop()
        ttsManager.stop()
        audioPlayback.interrupt()
        liveInputBuffer.clear()
        liveOutputBuffer.clear()
        _errorBanner.value = null
        _assistantState.value = AssistantState.CONNECTING
        _liveTranscript.value = "Connecting to Gemini Live..."

        if (_isBackgroundRunning.value) {
            JarvisForegroundService.updateStatus(appContext, "Connecting to Gemini Live...")
        } else {
            JarvisForegroundService.start(appContext, "Connecting to Gemini Live...")
            _isBackgroundRunning.value = true
        }

        val s = _settings.value
        liveClient.connect(
            apiKey = apiKey,
            model = s.liveModel,
            voiceName = s.selectedVoice,
            languageCode = s.languageCode
        )

        if (initialCommand.isNotBlank()) {
            viewModelScope.launch {
                delay(1400)
                if (liveClient.isConnected()) {
                    liveClient.sendTextPrompt(initialCommand)
                }
            }
        }
    }

    fun toggleBackgroundWakeListening(enable: Boolean) {
        if (enable) {
            if (!PermissionHelper.hasMicrophonePermission(appContext)) {
                _errorBanner.value = "Grant Microphone permission before enabling wake-word listening."
                return
            }
            if (!wakeDetector.isAvailable()) {
                _errorBanner.value = "System SpeechRecognizer is unavailable on this device."
                return
            }
            updateSettings { it.copy(wakeWordEnabled = true) }
            _isBackgroundRunning.value = true
            JarvisForegroundService.start(
                appContext,
                "Listening for \"${_settings.value.wakeWordPhrase}\""
            )
            startWakeWordLoop()
        } else {
            updateSettings { it.copy(wakeWordEnabled = false) }
            stopAssistant()
        }
    }

    private fun startWakeWordLoop() {
        val s = _settings.value
        val bcp47 = AppConfig.AVAILABLE_LANGUAGES.firstOrNull { it.code == s.languageCode }?.bcp47
            ?: "en-IN"
        _assistantState.value = AssistantState.WAKE_LISTENING
        _liveTranscript.value = "Say \"${s.wakeWordPhrase}\""
        wakeDetector.start(s.wakeWordPhrase, bcp47)
    }

    fun toggleMute() {
        val next = !_isMuted.value
        _isMuted.value = next
        audioCapture.setMuted(next)
        if (next) _audioAmplitude.value = 0f
        _statusBanner.value = if (next) "Microphone muted" else "Microphone unmuted"
    }

    fun pauseOrResumeAssistant() {
        if (_assistantState.value == AssistantState.PAUSED) {
            resumeAssistantInternal()
        } else if (_assistantState.value != AssistantState.IDLE) {
            pauseAssistantInternal()
        }
    }

    private fun pauseAssistantInternal() {
        wakeDetector.stop()
        audioCapture.stop()
        audioPlayback.interrupt()
        ttsManager.stop()
        _audioAmplitude.value = 0f
        _assistantState.value = AssistantState.PAUSED
        JarvisForegroundService.updateStatus(appContext, "Paused — tap Resume", isPaused = true)
    }

    private fun resumeAssistantInternal() {
        if (_settings.value.wakeWordEnabled && _isBackgroundRunning.value) {
            startWakeWordLoop()
            JarvisForegroundService.updateStatus(
                appContext,
                "Listening for \"${_settings.value.wakeWordPhrase}\"",
                isPaused = false
            )
        } else {
            startLiveVoiceSession()
        }
    }

    fun stopAssistant() {
        stopAssistantInternal(stopService = true)
    }

    private fun stopAssistantInternal(stopService: Boolean) {
        wakeDetector.stop()
        audioCapture.stop()
        audioPlayback.interrupt()
        ttsManager.stop()
        liveClient.disconnect("Stopped by user")
        _audioAmplitude.value = 0f
        _isMuted.value = false
        _assistantState.value = AssistantState.IDLE
        _liveTranscript.value = ""
        if (stopService && _isBackgroundRunning.value) {
            _isBackgroundRunning.value = false
            JarvisForegroundService.stop(appContext)
        } else if (!stopService) {
            _isBackgroundRunning.value = false
        }
    }

    fun interruptSpeaking() {
        audioPlayback.interrupt()
        ttsManager.stop()
        _audioAmplitude.value = 0f
        if (liveClient.isConnected()) {
            _assistantState.value = AssistantState.LISTENING
        } else {
            _assistantState.value = AssistantState.IDLE
        }
    }

    // ---- Chat & Function Calling ----

    fun sendTextMessage(rawText: String) {
        val text = rawText.trim()
        if (text.isBlank()) return
        val apiKey = keyStore.getApiKey()
        if (apiKey.isNullOrBlank()) {
            _errorBanner.value = "Please enter and connect your Gemini API key first."
            _currentScreen.value = AppScreen.API_SETUP
            return
        }

        viewModelScope.launch {
            _errorBanner.value = null
            _isSendingChat.value = true
            _assistantState.value = AssistantState.PROCESSING

            val userMsg = ChatMessage(sender = MessageSender.USER, text = text)
            recordMessage(userMsg.sender, userMsg.text)

            val historySnapshot = (if (_settings.value.saveHistory) persistedMessages.value else _sessionMessages.value) + userMsg
            val response = geminiApi.sendChatMessage(
                apiKey = apiKey,
                model = _settings.value.chatModel,
                history = historySnapshot,
                languageCode = _settings.value.languageCode
            )

            when (response) {
                is GeminiChatResult.Failure -> {
                    _isSendingChat.value = false
                    _assistantState.value = AssistantState.ERROR
                    _errorBanner.value = response.message
                }
                is GeminiChatResult.Success -> {
                    if (response.toolCalls.isEmpty()) {
                        _isSendingChat.value = false
                        val reply = response.text.ifBlank { "I didn't receive a response. Please try again." }
                        recordMessage(MessageSender.ASSISTANT, reply)
                        if (_settings.value.ttsEnabled && !liveClient.isConnected()) {
                            ttsManager.speak(reply)
                        } else {
                            _assistantState.value = AssistantState.IDLE
                        }
                    } else {
                        val rawParts = response.rawModelParts ?: JSONArray()
                        pendingRestBatch = PendingRestToolBatch(
                            priorHistory = historySnapshot,
                            rawModelParts = rawParts,
                            remaining = response.toolCalls.toMutableList(),
                            completed = mutableListOf()
                        )
                        if (response.text.isNotBlank()) {
                            recordMessage(MessageSender.ASSISTANT, response.text)
                        }
                        advanceRestToolBatch()
                    }
                }
            }
        }
    }

    private fun advanceRestToolBatch() {
        val batch = pendingRestBatch ?: run {
            _isSendingChat.value = false
            _assistantState.value = AssistantState.IDLE
            return
        }
        if (batch.remaining.isEmpty()) {
            finishRestToolBatch(batch)
            return
        }
        val next = batch.remaining.removeAt(0)
        processSingleToolCall(next)
    }

    private fun finishRestToolBatch(batch: PendingRestToolBatch) {
        pendingRestBatch = null
        val apiKey = keyStore.getApiKey() ?: run {
            _isSendingChat.value = false
            _assistantState.value = AssistantState.IDLE
            return
        }
        viewModelScope.launch {
            val followUp = geminiApi.sendToolFollowUp(
                apiKey = apiKey,
                model = _settings.value.chatModel,
                priorHistory = batch.priorHistory,
                rawModelParts = batch.rawModelParts,
                toolResults = batch.completed,
                languageCode = _settings.value.languageCode
            )
            _isSendingChat.value = false
            when (followUp) {
                is GeminiChatResult.Success -> {
                    val reply = followUp.text.ifBlank { "Done." }
                    recordMessage(MessageSender.ASSISTANT, reply)
                    if (_settings.value.ttsEnabled && !liveClient.isConnected()) {
                        ttsManager.speak(reply)
                    } else {
                        _assistantState.value = AssistantState.IDLE
                    }
                }
                is GeminiChatResult.Failure -> {
                    _assistantState.value = AssistantState.IDLE
                    _errorBanner.value = followUp.message
                }
            }
        }
    }

    private fun processSingleToolCall(call: ToolCallRequest) {
        val confirmation = actionExecutor.requiresConfirmation(call)
        if (confirmation != null) {
            _pendingConfirmation.value = confirmation
            return
        }
        executeValidatedCallAndReport(call)
    }

    fun confirmPendingAction() {
        val pending = _pendingConfirmation.value ?: return
        _pendingConfirmation.value = null
        executeValidatedCallAndReport(pending.request)
    }

    fun cancelPendingAction() {
        val pending = _pendingConfirmation.value ?: return
        _pendingConfirmation.value = null
        val cancelled = ActionExecutionResult(
            status = ActionStatus.FAILED,
            message = "Action cancelled by user."
        )
        handleToolResult(pending.request, cancelled)
    }

    fun executeQuickAction(name: String, args: Map<String, String> = emptyMap()) {
        val call = ToolCallRequest(
            callId = UUID.randomUUID().toString(),
            name = name,
            args = args,
            isLive = false
        )
        processSingleToolCall(call)
    }

    private fun executeValidatedCallAndReport(call: ToolCallRequest) {
        val result = actionExecutor.execute(call)
        handleToolResult(call, result)
    }

    private fun handleToolResult(call: ToolCallRequest, result: ActionExecutionResult) {
        _statusBanner.value = result.message
        viewModelScope.launch {
            recordMessage(
                sender = MessageSender.SYSTEM_ACTION,
                text = result.message,
                actionName = call.name,
                actionStatus = result.status
            )
        }
        val payloadMap = mapOf(
            "status" to result.status.name,
            "message" to result.message
        )
        if (call.isLive) {
            liveClient.sendToolResponse(call.callId, call.name, payloadMap)
        } else {
            val batch = pendingRestBatch
            if (batch != null) {
                batch.completed.add(call to payloadMap)
                advanceRestToolBatch()
            } else if (_settings.value.ttsEnabled) {
                ttsManager.speak(result.message)
            }
        }
    }

    private suspend fun recordMessage(
        sender: MessageSender,
        text: String,
        actionName: String? = null,
        actionStatus: ActionStatus? = null
    ) {
        val msg = ChatMessage(
            sender = sender,
            text = text,
            actionName = actionName,
            actionStatus = actionStatus,
            timestampMillis = System.currentTimeMillis()
        )
        if (_settings.value.saveHistory) {
            conversationRepo.addMessage(msg)
        } else {
            _sessionMessages.value = _sessionMessages.value + msg
        }
    }

    fun clearConversationHistory() {
        viewModelScope.launch {
            conversationRepo.clearHistory()
            _sessionMessages.value = emptyList()
            _statusBanner.value = "Local conversation history cleared."
        }
    }

    override fun onCleared() {
        wakeDetector.stop()
        audioCapture.stop()
        audioPlayback.release()
        ttsManager.shutdown()
        liveClient.disconnect("ViewModel cleared")
        super.onCleared()
    }
}
