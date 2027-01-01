package com.zaraai.assistant.data.remote

import com.zaraai.assistant.data.local.ChatMessageEntity
import com.zaraai.assistant.domain.model.CodeLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class GeminiApiClient {

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun testConnection(apiKey: String, modelId: String): Result<String> = withContext(Dispatchers.IO) {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Please enter a Gemini API key first."))
        }

        val targetModel = if (modelId.isBlank()) DEFAULT_MODEL else modelId
        val url = "$BASE_URL/models/$targetModel?key=$trimmedKey"
        val request = Request.Builder().url(url).get().build()

        try {
            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    val json = JSONObject(body)
                    val displayName = json.optString("displayName", targetModel)
                    Result.success("Connected to $displayName")
                } else {
                    val msg = parseApiError(response.code, body)
                    Result.failure(Exception(msg))
                }
            }
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Network error while testing connection."))
        }
    }

    suspend fun generateReply(
        apiKey: String,
        modelId: String,
        systemInstruction: String,
        history: List<ChatMessageEntity>,
        userPrompt: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty()) {
            return@withContext Result.failure(
                IllegalStateException("No Gemini API key configured. Add it in Settings.")
            )
        }

        val effectiveModel = if (modelId.isBlank()) DEFAULT_MODEL else modelId
        val url = "$BASE_URL/models/$effectiveModel:generateContent?key=$trimmedKey"

        val contentsArray = JSONArray()
        history.takeLast(12).forEach { msg ->
            if (msg.role == "user" || msg.role == "assistant") {
                val geminiRole = if (msg.role == "assistant") "model" else "user"
                val item = JSONObject()
                    .put("role", geminiRole)
                    .put("parts", JSONArray().put(JSONObject().put("text", msg.content)))
                contentsArray.put(item)
            }
        }

        val currentMsg = JSONObject()
            .put("role", "user")
            .put("parts", JSONArray().put(JSONObject().put("text", userPrompt)))
        contentsArray.put(currentMsg)

        val payload = JSONObject()
            .put(
                "systemInstruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemInstruction)))
            )
            .put("contents", contentsArray)
            .put(
                "generationConfig",
                JSONObject()
                    .put("temperature", 0.7)
                    .put("maxOutputTokens", 900)
            )

        val request = Request.Builder()
            .url(url)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        try {
            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(Exception(parseApiError(response.code, body)))
                }
                val text = extractCandidateText(body)
                if (text.isBlank()) {
                    Result.failure(Exception("Gemini returned an empty response."))
                } else {
                    Result.success(text.trim())
                }
            }
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Unable to reach Gemini API."))
        }
    }

    suspend fun generateCode(
        apiKey: String,
        modelId: String,
        language: CodeLanguage,
        prompt: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty()) {
            return@withContext Result.failure(
                IllegalStateException("No Gemini API key configured. Add it in Settings.")
            )
        }

        val effectiveModel = if (modelId.contains("exp")) DEFAULT_MODEL else modelId
        val systemPrompt = """
            You are Zara AI in Developer Code Mode. Generate clean, complete, production-ready ${language.label} code.
            Return ONLY the raw code with no markdown triple-backtick fences and no conversational preamble.
        """.trimIndent()

        val raw = generateReply(
            apiKey = trimmedKey,
            modelId = effectiveModel,
            systemInstruction = systemPrompt,
            history = emptyList(),
            userPrompt = "Create ${language.label} code for: $prompt"
        )
        raw.map { stripMarkdownFences(it) }
    }

    private fun extractCandidateText(body: String): String {
        val json = JSONObject(body)
        val candidates = json.optJSONArray("candidates") ?: return ""
        if (candidates.length() == 0) return ""
        val content = candidates.getJSONObject(0).optJSONObject("content") ?: return ""
        val parts = content.optJSONArray("parts") ?: return ""
        val builder = StringBuilder()
        for (i in 0 until parts.length()) {
            val partText = parts.optJSONObject(i)?.optString("text").orEmpty()
            if (partText.isNotEmpty()) {
                builder.append(partText)
            }
        }
        return builder.toString()
    }

    private fun parseApiError(code: Int, body: String): String {
        val detail = try {
            JSONObject(body).optJSONObject("error")?.optString("message").orEmpty()
        } catch (_: Exception) {
            ""
        }
        return when (code) {
            400 -> if (detail.isNotBlank()) "Invalid request: $detail" else "Invalid API request."
            401, 403 -> "API key rejected or lacks permission. Check Settings."
            404 -> "Selected model is unavailable for this API key."
            429 -> "Rate limit reached. Please wait a moment and try again."
            else -> if (detail.isNotBlank()) "API error ($code): $detail" else "API error ($code)"
        }
    }

    private fun stripMarkdownFences(input: String): String {
        var text = input.trim()
        if (text.startsWith("```")) {
            val firstNewline = text.indexOf('\n')
            if (firstNewline != -1) {
                text = text.substring(firstNewline + 1)
            }
        }
        if (text.endsWith("```")) {
            text = text.removeSuffix("```")
        }
        return text.trim()
    }

    companion object {
        private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta"
        private const val DEFAULT_MODEL = "gemini-2.0-flash"
    }
}
