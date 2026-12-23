package com.cyberai.app.data

import com.cyberai.app.model.ChatMessage
import com.cyberai.app.model.RateLimitException
import com.cyberai.app.model.ResponseMode
import com.cyberai.app.model.SessionExpiredException
import com.cyberai.app.model.SkillLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.ConnectionSpec
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

interface AiChatGateway {
    suspend fun ask(
        messages: List<ChatMessage>,
        accessToken: String,
        mode: ResponseMode = ResponseMode.AUTO,
        skillLevel: SkillLevel = SkillLevel.INTERMEDIATE,
        onPartialToken: (String) -> Unit = {}
    ): String
}

class CloudflareChatRepository : AiChatGateway {
    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectionSpecs(listOf(ConnectionSpec.MODERN_TLS, ConnectionSpec.COMPATIBLE_TLS))
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .apply {
                AppConfig.buildWorkerCertificatePinner()?.let { certificatePinner(it) }
            }
            .build()
    }

    override suspend fun ask(
        messages: List<ChatMessage>,
        accessToken: String,
        mode: ResponseMode,
        skillLevel: SkillLevel,
        onPartialToken: (String) -> Unit
    ): String = withContext(Dispatchers.IO) {
        val workerBaseUrl = AppConfig.requireWorkerUrl()
        require(accessToken.isNotBlank()) { "Missing user session access token." }

        val array = JSONArray()
        messages.forEach { message ->
            array.put(
                JSONObject()
                    .put("role", message.role.wireValue)
                    .put("content", message.content)
            )
        }

        val payload = JSONObject()
            .put("mode", mode.wireValue)
            .put("skill_level", skillLevel.wireValue)
            .put("stream", true)
            .put("messages", array)
            .toString()

        val request = Request.Builder()
            .url("$workerBaseUrl/v1/chat")
            .header("Authorization", "Bearer $accessToken")
            .header("Accept", "text/event-stream, application/json")
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        val call = client.newCall(request)
        suspendCancellableCoroutine { continuation ->
            continuation.invokeOnCancellation {
                call.cancel()
            }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (continuation.isCancelled) return
                    continuation.resumeWithException(
                        IllegalStateException(
                            "Network error while contacting Cyber AI server: ${e.message ?: "connection failed"}",
                            e
                        )
                    )
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use { res ->
                        if (continuation.isCancelled) return
                        if (res.code == 401) {
                            continuation.resumeWithException(
                                SessionExpiredException("Session expired or unauthorized (401). Please sign in again.")
                            )
                            return
                        }
                        if (res.code == 429) {
                            val retryAfterSeconds = res.header("Retry-After")?.trim()?.toIntOrNull()
                            val waitHint = if (retryAfterSeconds != null) " Wait ${retryAfterSeconds}s and retry." else ""
                            continuation.resumeWithException(
                                RateLimitException(
                                    retryAfterSeconds = retryAfterSeconds,
                                    message = "Rate limit reached (429).$waitHint"
                                )
                            )
                            return
                        }

                        val contentType = res.header("Content-Type").orEmpty()
                        if (!res.isSuccessful) {
                            val raw = res.body?.string().orEmpty()
                            val serverDetail = runCatching {
                                JSONObject(raw).optString("details")
                                    .ifBlank { JSONObject(raw).optString("error") }
                            }.getOrNull().orEmpty().ifBlank { raw.take(250) }
                            continuation.resumeWithException(
                                IllegalStateException("Server error ${res.code}: $serverDetail")
                            )
                            return
                        }

                        if (contentType.contains("text/event-stream", ignoreCase = true)) {
                            val bodySource = res.body?.source()
                            if (bodySource == null) {
                                continuation.resumeWithException(
                                    IllegalStateException("Empty streaming response from Cyber AI server.")
                                )
                                return
                            }
                            val accumulated = StringBuilder()
                            try {
                                while (!bodySource.exhausted()) {
                                    if (continuation.isCancelled) return
                                    val line = bodySource.readUtf8Line() ?: break
                                    if (!line.startsWith("data:")) continue
                                    val data = line.removePrefix("data:").trim()
                                    if (data.isEmpty() || data == "[DONE]") continue
                                    val delta = extractDeltaToken(data)
                                    if (delta.isNotEmpty()) {
                                        accumulated.append(delta)
                                        onPartialToken(accumulated.toString())
                                    }
                                }
                                val finalAnswer = accumulated.toString().trim()
                                if (finalAnswer.isBlank()) {
                                    continuation.resumeWithException(
                                        IllegalStateException("The AI server returned an empty stream.")
                                    )
                                    return
                                }
                                continuation.resume(finalAnswer)
                            } catch (streamEx: Exception) {
                                if (!continuation.isCancelled) {
                                    continuation.resumeWithException(
                                        IllegalStateException("Stream interrupted: ${streamEx.message ?: "read error"}", streamEx)
                                    )
                                }
                            }
                            return
                        }

                        val raw = res.body?.string().orEmpty()
                        val answer = runCatching { JSONObject(raw).optString("answer") }
                            .getOrNull()
                            .orEmpty()
                            .trim()
                        if (answer.isBlank()) {
                            continuation.resumeWithException(
                                IllegalStateException("The AI server returned an empty answer.")
                            )
                            return
                        }
                        continuation.resume(answer)
                    }
                }
            })
        }
    }

    private fun extractDeltaToken(jsonLine: String): String {
        return runCatching {
            val obj = JSONObject(jsonLine)
            val direct = obj.optString("response")
            if (direct.isNotEmpty()) return@runCatching direct
            val choices = obj.optJSONArray("choices")
            if (choices != null && choices.length() > 0) {
                val delta = choices.optJSONObject(0)?.optJSONObject("delta")
                val content = delta?.optString("content").orEmpty()
                if (content.isNotEmpty()) return@runCatching content
            }
            obj.optString("output_text")
        }.getOrDefault("")
    }
}
