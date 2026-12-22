package com.example.ai

import android.util.Base64
import com.example.core.AppConfig
import com.example.core.ToolCallRequest
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

interface GeminiLiveListener {
    fun onLiveReady()
    fun onAudioChunkReceived(pcm24kBytes: ByteArray)
    fun onInputTranscript(text: String)
    fun onOutputTranscript(text: String)
    fun onInterrupted()
    fun onTurnComplete()
    fun onToolCall(calls: List<ToolCallRequest>)
    fun onLiveClosed(reason: String)
    fun onLiveError(errorMessage: String)
}

/**
 * Real-time bidirectional WebSocket client for Google Gemini Live API (BidiGenerateContent).
 * Streams 16kHz PCM mono mic input and receives 24kHz PCM voice audio, transcripts, interruptions,
 * and structured Android tool calls.
 */
class GeminiLiveClient(private val listener: GeminiLiveListener) {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS) // keep alive for live stream
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var webSocket: WebSocket? = null

    @Volatile
    private var activeKey: String = ""

    @Volatile
    private var setupComplete: Boolean = false

    fun isConnected(): Boolean = webSocket != null && setupComplete

    fun connect(
        apiKey: String,
        model: String,
        voiceName: String,
        languageCode: String
    ) {
        disconnect("Restarting session")
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) {
            listener.onLiveError("Gemini API key is missing.")
            return
        }
        activeKey = cleanKey
        setupComplete = false

        val encodedKey = URLEncoder.encode(cleanKey, Charsets.UTF_8.name())
        val wsUrl = "${AppConfig.BASE_LIVE_WS_URL}?key=$encodedKey"
        val request = Request.Builder().url(wsUrl).build()

        val modelPath = if (model.startsWith("models/")) model else "models/$model"

        webSocket = client.newWebSocket(
            request,
            object : WebSocketListener() {
                override fun onOpen(ws: WebSocket, response: Response) {
                    val setupPayload = JSONObject().put(
                        "setup",
                        JSONObject().apply {
                            put("model", modelPath)
                            put(
                                "generationConfig",
                                JSONObject().apply {
                                    put("responseModalities", JSONArray().put("AUDIO"))
                                    put(
                                        "speechConfig",
                                        JSONObject().put(
                                            "voiceConfig",
                                            JSONObject().put(
                                                "prebuiltVoiceConfig",
                                                JSONObject().put("voiceName", voiceName)
                                            )
                                        )
                                    )
                                }
                            )
                            put(
                                "systemInstruction",
                                JSONObject().put(
                                    "parts",
                                    JSONArray().put(
                                        JSONObject().put("text", AppConfig.buildSystemInstruction(languageCode))
                                    )
                                )
                            )
                            put("tools", JarvisToolDeclarations.buildToolsWrapper())
                            put("inputAudioTranscription", JSONObject())
                            put("outputAudioTranscription", JSONObject())
                        }
                    )
                    ws.send(setupPayload.toString())
                }

                override fun onMessage(ws: WebSocket, text: String) {
                    handleIncomingJson(text)
                }

                override fun onClosing(ws: WebSocket, code: Int, reason: String) {
                    ws.close(code, reason)
                }

                override fun onClosed(ws: WebSocket, code: Int, reason: String) {
                    setupComplete = false
                    webSocket = null
                    listener.onLiveClosed(sanitize(reason.ifBlank { "Session closed ($code)" }))
                }

                override fun onFailure(ws: WebSocket, t: Throwable, response: Response?) {
                    setupComplete = false
                    webSocket = null
                    val code = response?.code
                    val msg = when (code) {
                        401, 403 -> "Gemini Live rejected the API key. Check your key and model access."
                        404 -> "Selected Live model is not available. Switch models in Settings."
                        429 -> "Gemini Live quota exceeded. Please try again later."
                        else -> sanitize(t.message ?: "Gemini Live connection failed.")
                    }
                    listener.onLiveError(msg)
                }
            }
        )
    }

    fun sendPcmAudioChunk(pcm16kBytes: ByteArray) {
        val ws = webSocket ?: return
        if (!setupComplete || pcm16kBytes.isEmpty()) return

        val base64 = Base64.encodeToString(pcm16kBytes, Base64.NO_WRAP)
        val payload = JSONObject().put(
            "realtimeInput",
            JSONObject().put(
                "mediaChunks",
                JSONArray().put(
                    JSONObject()
                        .put("mimeType", "audio/pcm;rate=16000")
                        .put("data", base64)
                )
            )
        )
        ws.send(payload.toString())
    }

    fun sendTextPrompt(text: String) {
        val ws = webSocket ?: return
        if (!setupComplete || text.isBlank()) return

        val payload = JSONObject().put(
            "clientContent",
            JSONObject()
                .put(
                    "turns",
                    JSONArray().put(
                        JSONObject()
                            .put("role", "user")
                            .put("parts", JSONArray().put(JSONObject().put("text", text)))
                    )
                )
                .put("turnComplete", true)
        )
        ws.send(payload.toString())
    }

    fun sendToolResponse(callId: String, functionName: String, result: Map<String, String>) {
        val ws = webSocket ?: return
        val resultJson = JSONObject()
        result.forEach { (k, v) -> resultJson.put(k, v) }

        val responseObj = JSONObject().apply {
            if (callId.isNotBlank()) put("id", callId)
            put("name", functionName)
            put("response", resultJson)
        }
        val payload = JSONObject().put(
            "toolResponse",
            JSONObject().put("functionResponses", JSONArray().put(responseObj))
        )
        ws.send(payload.toString())
    }

    fun disconnect(reason: String = "User stopped session") {
        setupComplete = false
        val current = webSocket
        webSocket = null
        current?.close(1000, reason)
    }

    private fun handleIncomingJson(raw: String) {
        val json = runCatching { JSONObject(raw) }.getOrNull() ?: return

        if (json.has("setupComplete")) {
            setupComplete = true
            listener.onLiveReady()
            return
        }

        val serverContent = json.optJSONObject("serverContent")
        if (serverContent != null) {
            if (serverContent.optBoolean("interrupted", false)) {
                listener.onInterrupted()
            }

            serverContent.optJSONObject("inputTranscription")
                ?.optString("text", "")
                ?.takeIf { it.isNotBlank() }
                ?.let { listener.onInputTranscript(it) }

            serverContent.optJSONObject("outputTranscription")
                ?.optString("text", "")
                ?.takeIf { it.isNotBlank() }
                ?.let { listener.onOutputTranscript(it) }

            val modelTurn = serverContent.optJSONObject("modelTurn")
            val parts = modelTurn?.optJSONArray("parts")
            if (parts != null) {
                for (i in 0 until parts.length()) {
                    val part = parts.optJSONObject(i) ?: continue
                    val inlineData = part.optJSONObject("inlineData")
                    if (inlineData != null) {
                        val mime = inlineData.optString("mimeType", "")
                        val data = inlineData.optString("data", "")
                        if (mime.startsWith("audio/pcm") && data.isNotBlank()) {
                            val bytes = runCatching {
                                Base64.decode(data, Base64.DEFAULT)
                            }.getOrNull()
                            if (bytes != null && bytes.isNotEmpty()) {
                                listener.onAudioChunkReceived(bytes)
                            }
                        }
                    }
                    val text = part.optString("text", "")
                    if (text.isNotBlank()) {
                        listener.onOutputTranscript(text)
                    }
                }
            }

            if (serverContent.optBoolean("turnComplete", false)) {
                listener.onTurnComplete()
            }
        }

        val toolCall = json.optJSONObject("toolCall")
        val functionCalls = toolCall?.optJSONArray("functionCalls")
        if (functionCalls != null && functionCalls.length() > 0) {
            val parsed = mutableListOf<ToolCallRequest>()
            for (i in 0 until functionCalls.length()) {
                val fn = functionCalls.optJSONObject(i) ?: continue
                val name = fn.optString("name", "")
                val id = fn.optString("id", "")
                val argsObj = fn.optJSONObject("args") ?: JSONObject()
                val argsMap = mutableMapOf<String, String>()
                val keys = argsObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    argsMap[k] = argsObj.opt(k)?.toString().orEmpty()
                }
                if (name.isNotBlank()) {
                    parsed.add(
                        ToolCallRequest(
                            callId = id,
                            name = name,
                            args = argsMap,
                            isLive = true
                        )
                    )
                }
            }
            if (parsed.isNotEmpty()) {
                listener.onToolCall(parsed)
            }
        }
    }

    private fun sanitize(msg: String): String {
        return if (activeKey.isNotBlank()) msg.replace(activeKey, "[REDACTED]") else msg
    }
}
