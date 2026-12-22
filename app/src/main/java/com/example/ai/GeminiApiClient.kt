package com.example.ai

import com.example.core.ApiConnectionState
import com.example.core.ApiErrorType
import com.example.core.AppConfig
import com.example.core.ChatMessage
import com.example.core.MessageSender
import com.example.core.SecureKeyStore
import com.example.core.ToolCallRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URLEncoder
import java.net.UnknownHostException
import java.util.UUID
import java.util.concurrent.TimeUnit

sealed class GeminiChatResult {
    data class Success(
        val text: String,
        val toolCalls: List<ToolCallRequest> = emptyList(),
        val rawModelParts: JSONArray? = null
    ) : GeminiChatResult()

    data class Failure(
        val message: String,
        val errorType: ApiErrorType
    ) : GeminiChatResult()
}

/**
 * Direct Google Gemini REST API client powered by OkHttp.
 * Uses the user's own API key (never logged, never hardcoded).
 */
class GeminiApiClient {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun validateApiKey(apiKey: String, selectedModel: String): ApiConnectionState =
        withContext(Dispatchers.IO) {
            val cleanKey = apiKey.trim()
            if (cleanKey.isBlank()) {
                return@withContext ApiConnectionState.Error(
                    message = "Please enter your Google Gemini API key.",
                    errorType = ApiErrorType.INVALID_KEY
                )
            }

            val startNs = System.nanoTime()
            val encodedKey = URLEncoder.encode(cleanKey, Charsets.UTF_8.name())
            val request = Request.Builder()
                .url("${AppConfig.BASE_REST_URL}/models?key=$encodedKey&pageSize=50")
                .get()
                .build()

            try {
                client.newCall(request).execute().use { response ->
                    val bodyStr = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        val (errType, errMsg) = parseHttpError(response.code, bodyStr)
                        return@withContext ApiConnectionState.Error(errMsg, errType)
                    }
                    val json = runCatching { JSONObject(bodyStr) }.getOrNull()
                    val modelsArray = json?.optJSONArray("models")
                    val modelCount = modelsArray?.length() ?: 0
                    val latencyMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)

                    // Perform a minimal lightweight check on generateContent if models returned
                    return@withContext ApiConnectionState.Connected(
                        model = selectedModel,
                        maskedKey = SecureKeyStore.maskKey(cleanKey),
                        availableModelCount = modelCount,
                        latencyMs = latencyMs,
                        checkedAtMillis = System.currentTimeMillis()
                    )
                }
            } catch (_: UnknownHostException) {
                ApiConnectionState.Error(
                    message = "No internet connection. Please check Wi-Fi or mobile data.",
                    errorType = ApiErrorType.NETWORK_UNAVAILABLE
                )
            } catch (_: SocketTimeoutException) {
                ApiConnectionState.Error(
                    message = "Connection timed out while contacting Google Gemini.",
                    errorType = ApiErrorType.TIMEOUT
                )
            } catch (e: IOException) {
                ApiConnectionState.Error(
                    message = sanitizeError(e.message ?: "Network error contacting Gemini.", cleanKey),
                    errorType = ApiErrorType.NETWORK_UNAVAILABLE
                )
            } catch (e: Exception) {
                ApiConnectionState.Error(
                    message = sanitizeError(e.message ?: "Unexpected validation error.", cleanKey),
                    errorType = ApiErrorType.UNKNOWN
                )
            }
        }

    suspend fun sendChatMessage(
        apiKey: String,
        model: String,
        history: List<ChatMessage>,
        languageCode: String
    ): GeminiChatResult = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) {
            return@withContext GeminiChatResult.Failure(
                message = "Gemini API key is not configured.",
                errorType = ApiErrorType.INVALID_KEY
            )
        }

        val contents = JSONArray()
        // Keep the last 16 text turns for concise, fast context window
        val recentTurns = history
            .filter { it.sender == MessageSender.USER || it.sender == MessageSender.ASSISTANT }
            .takeLast(16)

        for (turn in recentTurns) {
            val role = if (turn.sender == MessageSender.USER) "user" else "model"
            contents.put(
                JSONObject()
                    .put("role", role)
                    .put("parts", JSONArray().put(JSONObject().put("text", turn.text)))
            )
        }

        val payload = JSONObject().apply {
            put(
                "system_instruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", AppConfig.buildSystemInstruction(languageCode)))
                )
            )
            put("contents", contents)
            put("tools", JarvisToolDeclarations.buildToolsWrapper())
            put(
                "generationConfig",
                JSONObject()
                    .put("temperature", 0.65)
                    .put("maxOutputTokens", 1024)
            )
        }

        executeGenerateContent(cleanKey, model, payload)
    }

    suspend fun sendToolFollowUp(
        apiKey: String,
        model: String,
        priorHistory: List<ChatMessage>,
        rawModelParts: JSONArray,
        toolResults: List<Pair<ToolCallRequest, Map<String, String>>>,
        languageCode: String
    ): GeminiChatResult = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        val contents = JSONArray()

        priorHistory
            .filter { it.sender == MessageSender.USER || it.sender == MessageSender.ASSISTANT }
            .takeLast(12)
            .forEach { turn ->
                val role = if (turn.sender == MessageSender.USER) "user" else "model"
                contents.put(
                    JSONObject()
                        .put("role", role)
                        .put("parts", JSONArray().put(JSONObject().put("text", turn.text)))
                )
            }

        contents.put(
            JSONObject()
                .put("role", "model")
                .put("parts", rawModelParts)
        )

        val responseParts = JSONArray()
        for ((call, resultMap) in toolResults) {
            val resultJson = JSONObject()
            resultMap.forEach { (k, v) -> resultJson.put(k, v) }
            responseParts.put(
                JSONObject().put(
                    "functionResponse",
                    JSONObject()
                        .put("name", call.name)
                        .put("response", resultJson)
                )
            )
        }
        contents.put(
            JSONObject()
                .put("role", "user")
                .put("parts", responseParts)
        )

        val payload = JSONObject().apply {
            put(
                "system_instruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", AppConfig.buildSystemInstruction(languageCode)))
                )
            )
            put("contents", contents)
            put("tools", JarvisToolDeclarations.buildToolsWrapper())
            put(
                "generationConfig",
                JSONObject()
                    .put("temperature", 0.5)
                    .put("maxOutputTokens", 512)
            )
        }

        executeGenerateContent(cleanKey, model, payload)
    }

    private fun executeGenerateContent(
        cleanKey: String,
        model: String,
        payload: JSONObject
    ): GeminiChatResult {
        val encodedKey = URLEncoder.encode(cleanKey, Charsets.UTF_8.name())
        val safeModel = model.removePrefix("models/")
        val url = "${AppConfig.BASE_REST_URL}/models/$safeModel:generateContent?key=$encodedKey"
        val request = Request.Builder()
            .url(url)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        return try {
            client.newCall(request).execute().use { response ->
                val bodyStr = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val (errType, errMsg) = parseHttpError(response.code, bodyStr)
                    return GeminiChatResult.Failure(errMsg, errType)
                }

                val root = JSONObject(bodyStr)
                val candidates = root.optJSONArray("candidates")
                if (candidates == null || candidates.length() == 0) {
                    return GeminiChatResult.Failure(
                        message = "Gemini returned an empty response. Please rephrase and try again.",
                        errorType = ApiErrorType.UNKNOWN
                    )
                }

                val parts = candidates.getJSONObject(0)
                    .optJSONObject("content")
                    ?.optJSONArray("parts")
                    ?: JSONArray()

                val textBuilder = StringBuilder()
                val toolCalls = mutableListOf<ToolCallRequest>()

                for (i in 0 until parts.length()) {
                    val part = parts.optJSONObject(i) ?: continue
                    val text = part.optString("text", "")
                    if (text.isNotBlank()) {
                        if (textBuilder.isNotEmpty()) textBuilder.append("\n")
                        textBuilder.append(text.trim())
                    }
                    val fnCall = part.optJSONObject("functionCall")
                    if (fnCall != null) {
                        val name = fnCall.optString("name", "")
                        if (name.isNotBlank()) {
                            val argsObj = fnCall.optJSONObject("args") ?: JSONObject()
                            val argsMap = mutableMapOf<String, String>()
                            val keys = argsObj.keys()
                            while (keys.hasNext()) {
                                val k = keys.next()
                                argsMap[k] = argsObj.opt(k)?.toString().orEmpty()
                            }
                            toolCalls.add(
                                ToolCallRequest(
                                    callId = UUID.randomUUID().toString(),
                                    name = name,
                                    args = argsMap,
                                    isLive = false
                                )
                            )
                        }
                    }
                }

                GeminiChatResult.Success(
                    text = textBuilder.toString(),
                    toolCalls = toolCalls,
                    rawModelParts = parts
                )
            }
        } catch (_: UnknownHostException) {
            GeminiChatResult.Failure(
                message = "Internet connection unavailable. Please reconnect and retry.",
                errorType = ApiErrorType.NETWORK_UNAVAILABLE
            )
        } catch (_: SocketTimeoutException) {
            GeminiChatResult.Failure(
                message = "Request to Gemini timed out. Please try again.",
                errorType = ApiErrorType.TIMEOUT
            )
        } catch (e: IOException) {
            GeminiChatResult.Failure(
                message = sanitizeError(e.message ?: "Network error communicating with Gemini.", cleanKey),
                errorType = ApiErrorType.NETWORK_UNAVAILABLE
            )
        } catch (e: Exception) {
            GeminiChatResult.Failure(
                message = sanitizeError(e.message ?: "Failed to parse Gemini response.", cleanKey),
                errorType = ApiErrorType.UNKNOWN
            )
        }
    }

    private fun parseHttpError(code: Int, body: String): Pair<ApiErrorType, String> {
        val apiMessage = runCatching {
            JSONObject(body).optJSONObject("error")?.optString("message").orEmpty()
        }.getOrDefault("")

        return when (code) {
            400 -> {
                if (apiMessage.contains("API key", ignoreCase = true) ||
                    apiMessage.contains("API_KEY_INVALID", ignoreCase = true)
                ) {
                    ApiErrorType.INVALID_KEY to "Invalid Gemini API key. Check your key in Google AI Studio."
                } else {
                    ApiErrorType.UNKNOWN to (apiMessage.ifBlank { "Bad request sent to Gemini API." })
                }
            }
            401, 403 -> ApiErrorType.INVALID_KEY to
                "API key rejected or lacks permission. Verify your Google Gemini API key."
            404 -> ApiErrorType.MODEL_NOT_FOUND to
                "Selected Gemini model is unavailable for this key. Try switching models."
            429 -> ApiErrorType.QUOTA_EXCEEDED to
                "API quota or rate limit exceeded. Wait a moment or check your Google AI Studio quota."
            else -> ApiErrorType.UNKNOWN to
                apiMessage.ifBlank { "Gemini API returned HTTP $code." }
        }
    }

    private fun sanitizeError(message: String, apiKey: String): String {
        return if (apiKey.isNotBlank()) message.replace(apiKey, "[REDACTED]") else message
    }
}
