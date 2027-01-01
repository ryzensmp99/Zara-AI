package com.zaraai.assistant.data.remote

import com.zaraai.assistant.domain.model.ServerHealthResponse
import com.zaraai.assistant.domain.model.ZaraChatResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class ZaraServerClient {

    private val healthClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(12, TimeUnit.SECONDS)
        .build()

    private val chatClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun testConnection(serverUrl: String): Result<ServerHealthResponse> =
        withContext(Dispatchers.IO) {
            val base = normalizeBaseUrl(serverUrl)
            try {
                val request = Request.Builder()
                    .url("$base/")
                    .get()
                    .build()

                healthClient.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty().trim()
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(
                            IOException("Server returned HTTP ${response.code}")
                        )
                    }

                    val parsed = runCatching { JSONObject(body) }.getOrNull()
                    val status = parsed?.optString("status", "").orEmpty().trim()
                    val serviceName = parsed?.optString("service", "")
                        ?.ifBlank { parsed.optString("name", "") }
                        .orEmpty()
                        .trim()
                    val isOnline = status.equals("online", ignoreCase = true)

                    Result.success(
                        ServerHealthResponse(
                            isOnline = isOnline,
                            status = status.ifEmpty { "unknown" },
                            serviceName = serviceName
                        )
                    )
                }
            } catch (e: Exception) {
                Result.failure(
                    IOException(e.localizedMessage ?: "Could not reach Zara Server.")
                )
            }
        }

    suspend fun sendChat(
        serverUrl: String,
        prompt: String,
        voice: String
    ): Result<ZaraChatResponse> = withContext(Dispatchers.IO) {
        val base = normalizeBaseUrl(serverUrl)
        val trimmedPrompt = prompt.trim()
        if (trimmedPrompt.isEmpty()) {
            return@withContext Result.failure(
                IllegalArgumentException("Message cannot be empty.")
            )
        }

        try {
            val payload = JSONObject().apply {
                put("prompt", trimmedPrompt)
                put("voice", voice.trim())
            }
            val requestBody = payload.toString().toRequestBody(jsonMediaType)
            val request = Request.Builder()
                .url("$base/chat")
                .post(requestBody)
                .header("Content-Type", "application/json")
                .build()

            chatClient.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty().trim()
                if (!response.isSuccessful) {
                    val detail = runCatching {
                        JSONObject(rawBody).optString("detail", "")
                    }.getOrDefault("").ifBlank {
                        runCatching {
                            JSONObject(rawBody).optString("error", "")
                        }.getOrDefault("")
                    }
                    val message = if (detail.isNotBlank()) {
                        "Server error (${response.code}): $detail"
                    } else {
                        "Server error (HTTP ${response.code})"
                    }
                    return@withContext Result.failure(IOException(message))
                }

                val root = JSONObject(rawBody)
                val reply = root.optString("reply", "").trim()
                if (reply.isEmpty()) {
                    return@withContext Result.failure(
                        IOException("Server returned an empty reply.")
                    )
                }
                val rawAudioUrl = root.optString("audio_url", "").trim().ifEmpty { null }
                val resolvedAudioUrl = resolveAudioUrl(base, rawAudioUrl)

                Result.success(
                    ZaraChatResponse(
                        reply = reply,
                        rawAudioUrl = rawAudioUrl,
                        resolvedAudioUrl = resolvedAudioUrl
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(
                IOException(e.localizedMessage ?: "Failed to communicate with Zara Server.")
            )
        }
    }

    companion object {
        const val DEFAULT_SERVER_URL = "https://8000-agrirududv7df77ob4yf6i3434.instabox.tech"

        fun normalizeBaseUrl(rawUrl: String): String {
            val trimmed = rawUrl.trim().trimEnd('/')
            if (trimmed.isEmpty()) return DEFAULT_SERVER_URL
            val withScheme = if (
                trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
            ) {
                trimmed
            } else {
                "https://$trimmed"
            }
            return withScheme.trimEnd('/')
        }

        fun resolveAudioUrl(baseUrl: String, audioUrl: String?): String? {
            val clean = audioUrl?.trim().orEmpty()
            if (clean.isEmpty()) return null
            if (clean.startsWith("http://", ignoreCase = true) ||
                clean.startsWith("https://", ignoreCase = true)
            ) {
                return clean
            }
            val base = normalizeBaseUrl(baseUrl)
            return if (clean.startsWith("/")) {
                "$base$clean"
            } else {
                "$base/$clean"
            }
        }
    }
}
