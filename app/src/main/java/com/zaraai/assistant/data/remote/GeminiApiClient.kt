package com.zaraai.assistant.data.remote

import android.util.Log
import com.zaraai.assistant.data.local.ChatMessageEntity
import com.zaraai.assistant.domain.model.AvailableGeminiModel
import com.zaraai.assistant.domain.model.CodeLanguage
import com.zaraai.assistant.domain.model.GeminiGenerationResult
import com.zaraai.assistant.domain.model.GeminiModelOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit

class GeminiApiClient {

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    fun buildGenerateContentUrl(modelId: String, apiKey: String): String {
        val cleanModel = GeminiModelOption.normalizeId(modelId)
            .ifEmpty { GeminiModelOption.DEFAULT_MODEL_ID }
        val encodedKey = URLEncoder.encode(apiKey.trim(), "UTF-8")
        return "$BASE_URL/models/$cleanModel:generateContent?key=$encodedKey"
    }

    private fun buildModelsListUrl(apiKey: String, pageToken: String? = null): String {
        val encodedKey = URLEncoder.encode(apiKey.trim(), "UTF-8")
        return if (pageToken.isNullOrBlank()) {
            "$BASE_URL/models?key=$encodedKey"
        } else {
            val encodedToken = URLEncoder.encode(pageToken, "UTF-8")
            "$BASE_URL/models?key=$encodedKey&pageToken=$encodedToken"
        }
    }

    suspend fun fetchAvailableModels(apiKey: String): Result<List<AvailableGeminiModel>> =
        withContext(Dispatchers.IO) {
            val trimmedKey = apiKey.trim()
            if (trimmedKey.isEmpty()) {
                return@withContext Result.failure(
                    IllegalArgumentException("API key is empty. Enter your Gemini API key from Google AI Studio first.")
                )
            }

            val collected = LinkedHashMap<String, AvailableGeminiModel>()
            var pageToken: String? = null
            var pagesFetched = 0

            try {
                while (pagesFetched < 3) {
                    val url = buildModelsListUrl(trimmedKey, pageToken)
                    val request = Request.Builder().url(url).get().build()

                    httpClient.newCall(request).execute().use { response ->
                        val body = response.body?.string().orEmpty()
                        if (!response.isSuccessful) {
                            val errorMsg = formatApiError(response.code, body, trimmedKey, null)
                            return@withContext Result.failure(Exception(errorMsg))
                        }

                        val root = JSONObject(body)
                        val modelsArray = root.optJSONArray("models") ?: JSONArray()
                        for (i in 0 until modelsArray.length()) {
                            val item = modelsArray.optJSONObject(i) ?: continue
                            val methods = item.optJSONArray("supportedGenerationMethods") ?: JSONArray()
                            var supportsGenerateContent = false
                            for (m in 0 until methods.length()) {
                                if (methods.optString(m) == "generateContent") {
                                    supportsGenerateContent = true
                                    break
                                }
                            }
                            if (!supportsGenerateContent) continue

                            val rawName = item.optString("name", "")
                            val cleanId = GeminiModelOption.normalizeId(rawName)
                            if (cleanId.isEmpty()) continue

                            val displayName = item.optString("displayName", cleanId).ifBlank { cleanId }
                            collected[cleanId] = AvailableGeminiModel(
                                modelId = cleanId,
                                displayName = displayName,
                                description = item.optString("description", ""),
                                inputTokenLimit = item.optInt("inputTokenLimit", 0),
                                outputTokenLimit = item.optInt("outputTokenLimit", 0)
                            )
                        }

                        val nextToken = root.optString("nextPageToken", "")
                        pageToken = nextToken.takeIf { it.isNotBlank() }
                        pagesFetched++
                        if (pageToken == null) break
                    }
                }

                val sorted = collected.values.sortedWith(
                    compareBy<AvailableGeminiModel> { modelSortRank(it.modelId) }
                        .thenBy { it.modelId.lowercase(Locale.ROOT) }
                )

                if (sorted.isEmpty()) {
                    Result.failure(Exception("No models supporting generateContent were returned for this API key."))
                } else {
                    Result.success(sorted)
                }
            } catch (e: Exception) {
                val cleanErr = sanitizeMessage(e.localizedMessage ?: "Network error while fetching models.", trimmedKey)
                Result.failure(Exception(cleanErr))
            }
        }

    suspend fun testConnection(
        apiKey: String,
        modelId: String,
        fetchedModels: List<AvailableGeminiModel> = emptyList(),
        autoFallbackEnabled: Boolean = true
    ): Result<GeminiGenerationResult> = withContext(Dispatchers.IO) {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty()) {
            return@withContext Result.failure(
                IllegalArgumentException("API key is empty. Please enter your Gemini API key and tap Save.")
            )
        }

        val payload = JSONObject()
            .put(
                "contents",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", JSONArray().put(JSONObject().put("text", "Reply with OK")))
                )
            )
            .put(
                "generationConfig",
                JSONObject()
                    .put("temperature", 0.0)
                    .put("maxOutputTokens", 16)
            )

        executeWithFallback(
            apiKey = trimmedKey,
            requestedModelId = modelId,
            payload = payload,
            fetchedModels = fetchedModels,
            autoFallbackEnabled = autoFallbackEnabled,
            operationLabel = "testConnection"
        )
    }

    suspend fun generateReply(
        apiKey: String,
        modelId: String,
        systemInstruction: String,
        history: List<ChatMessageEntity>,
        userPrompt: String,
        fetchedModels: List<AvailableGeminiModel> = emptyList(),
        autoFallbackEnabled: Boolean = true
    ): Result<GeminiGenerationResult> = withContext(Dispatchers.IO) {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty()) {
            return@withContext Result.failure(
                IllegalStateException("No Gemini API key configured. Please add your key in Settings.")
            )
        }

        val contentsArray = JSONArray()
        history.takeLast(12).forEach { msg ->
            if (msg.role == "user" || msg.role == "assistant") {
                val geminiRole = if (msg.role == "assistant") "model" else "user"
                contentsArray.put(
                    JSONObject()
                        .put("role", geminiRole)
                        .put("parts", JSONArray().put(JSONObject().put("text", msg.content)))
                )
            }
        }

        contentsArray.put(
            JSONObject()
                .put("role", "user")
                .put("parts", JSONArray().put(JSONObject().put("text", userPrompt)))
        )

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
                    .put("maxOutputTokens", 1024)
            )

        executeWithFallback(
            apiKey = trimmedKey,
            requestedModelId = modelId,
            payload = payload,
            fetchedModels = fetchedModels,
            autoFallbackEnabled = autoFallbackEnabled,
            operationLabel = "generateReply"
        )
    }

    suspend fun generateCode(
        apiKey: String,
        modelId: String,
        language: CodeLanguage,
        prompt: String,
        fetchedModels: List<AvailableGeminiModel> = emptyList(),
        autoFallbackEnabled: Boolean = true
    ): Result<GeminiGenerationResult> = withContext(Dispatchers.IO) {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty()) {
            return@withContext Result.failure(
                IllegalStateException("No Gemini API key configured. Please add your key in Settings.")
            )
        }

        val systemPrompt = """
            You are an expert software engineer writing clean, production-ready ${language.label} code.
            Return ONLY the runnable ${language.label} source code with brief inline comments where helpful.
            Do not wrap with explanatory prose before or after the code.
        """.trimIndent()

        val payload = JSONObject()
            .put(
                "systemInstruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt)))
            )
            .put(
                "contents",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", JSONArray().put(JSONObject().put("text", prompt)))
                )
            )
            .put(
                "generationConfig",
                JSONObject()
                    .put("temperature", 0.3)
                    .put("maxOutputTokens", 2048)
            )

        val result = executeWithFallback(
            apiKey = trimmedKey,
            requestedModelId = modelId,
            payload = payload,
            fetchedModels = fetchedModels,
            autoFallbackEnabled = autoFallbackEnabled,
            operationLabel = "generateCode"
        )

        result.map { gen ->
            gen.copy(text = stripMarkdownCodeFences(gen.text))
        }
    }

    private fun executeWithFallback(
        apiKey: String,
        requestedModelId: String,
        payload: JSONObject,
        fetchedModels: List<AvailableGeminiModel>,
        autoFallbackEnabled: Boolean,
        operationLabel: String
    ): Result<GeminiGenerationResult> {
        val primaryModel = GeminiModelOption.normalizeId(requestedModelId)
            .ifEmpty { GeminiModelOption.DEFAULT_MODEL_ID }
        val candidates = buildFallbackChain(primaryModel, fetchedModels, autoFallbackEnabled)
        val requestBodyString = payload.toString()
        var lastErrorMessage = "Failed to connect to Gemini API."
        var failedReasonForPrimary: String? = null

        for ((index, candidateModel) in candidates.withIndex()) {
            val url = buildGenerateContentUrl(candidateModel, apiKey)
            val request = Request.Builder()
                .url(url)
                .post(requestBodyString.toRequestBody(jsonMediaType))
                .build()

            try {
                httpClient.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (response.isSuccessful) {
                        val text = extractCandidateText(body)
                        if (text.isNotBlank()) {
                            val fallbackOccurred = index > 0
                            val note = if (fallbackOccurred) {
                                "Switched from $primaryModel to $candidateModel (${failedReasonForPrimary ?: "model fallback"})"
                            } else {
                                null
                            }
                            if (fallbackOccurred) {
                                Log.i(TAG, "[$operationLabel] $note")
                            }
                            return Result.success(
                                GeminiGenerationResult(
                                    text = text.trim(),
                                    modelUsed = candidateModel,
                                    requestedModel = primaryModel,
                                    fallbackOccurred = fallbackOccurred,
                                    fallbackNote = note
                                )
                            )
                        } else {
                            lastErrorMessage = "Model '$candidateModel' returned an empty response."
                            Log.w(TAG, "[$operationLabel] Empty response from $candidateModel")
                            if (!autoFallbackEnabled || index == candidates.lastIndex) {
                                return Result.failure(Exception(lastErrorMessage))
                            }
                            if (index == 0) {
                                failedReasonForPrimary = "empty response"
                            }
                        }
                    } else {
                        val httpCode = response.code
                        val apiKeyInvalid = isApiKeyInvalidError(httpCode, body)
                        val errorMsg = formatApiError(httpCode, body, apiKey, candidateModel)
                        lastErrorMessage = errorMsg

                        if (apiKeyInvalid) {
                            Log.w(TAG, "[$operationLabel] Invalid API key detected (HTTP $httpCode). Stopping retries.")
                            return Result.failure(Exception(errorMsg))
                        }

                        val canFallback = autoFallbackEnabled &&
                            index < candidates.lastIndex &&
                            isFallbackEligible(httpCode, body)

                        if (canFallback) {
                            val reason = shortHttpReason(httpCode)
                            if (index == 0) {
                                failedReasonForPrimary = reason
                            }
                            val nextModel = candidates[index + 1]
                            Log.w(
                                TAG,
                                "[$operationLabel] Model '$candidateModel' failed (HTTP $httpCode: $reason). Falling back to '$nextModel'."
                            )
                        } else {
                            return Result.failure(Exception(errorMsg))
                        }
                    }
                }
            } catch (e: Exception) {
                val sanitized = sanitizeMessage(
                    e.localizedMessage ?: "Network error while calling Gemini API.",
                    apiKey
                )
                lastErrorMessage = sanitized
                Log.w(TAG, "[$operationLabel] Network error on '$candidateModel': $sanitized")
                return Result.failure(Exception(sanitized))
            }
        }

        return Result.failure(
            Exception("All candidate models failed. Last error: $lastErrorMessage")
        )
    }

    fun buildFallbackChain(
        selectedModelId: String,
        fetchedModels: List<AvailableGeminiModel>,
        autoFallbackEnabled: Boolean
    ): List<String> {
        val primary = GeminiModelOption.normalizeId(selectedModelId)
            .ifEmpty { GeminiModelOption.DEFAULT_MODEL_ID }
        if (!autoFallbackEnabled) {
            return listOf(primary)
        }

        val ordered = LinkedHashSet<String>()
        ordered.add(primary)

        // Prefer user's fetched generateContent-compatible Gemini chat models first
        fetchedModels
            .map { GeminiModelOption.normalizeId(it.modelId) }
            .filter { it.isNotEmpty() && isSuitableChatFallback(it) }
            .sortedBy { modelSortRank(it) }
            .forEach { ordered.add(it) }

        // Then append default priority order
        GeminiModelOption.DEFAULT_FALLBACK_PRIORITY.forEach { ordered.add(it) }

        // Cap total fallback attempts to avoid excessively slow failure loops
        return ordered.take(MAX_FALLBACK_ATTEMPTS)
    }

    private fun isSuitableChatFallback(modelId: String): Boolean {
        val lower = modelId.lowercase(Locale.ROOT)
        if (!lower.contains("gemini")) return false
        val excludedTokens = listOf(
            "embedding",
            "imagen",
            "veo",
            "aqa",
            "bison",
            "tts",
            "native-audio",
            "dialog",
            "transcribe",
            "robotics",
            "computer-use",
            "deep-research"
        )
        return excludedTokens.none { lower.contains(it) }
    }

    private fun modelSortRank(modelId: String): Int {
        val lower = modelId.lowercase(Locale.ROOT)
        return when (lower) {
            "gemini-2.5-flash" -> 1
            "gemini-2.0-flash" -> 2
            "gemini-2.0-flash-lite" -> 3
            "gemini-1.5-flash" -> 4
            "gemini-2.5-pro" -> 5
            "gemini-1.5-pro" -> 6
            else -> when {
                lower.startsWith("gemini-2.5-flash") -> 10
                lower.startsWith("gemini-2.0-flash") -> 11
                lower.startsWith("gemini-1.5-flash") -> 12
                lower.startsWith("gemini-2.5-pro") -> 13
                lower.startsWith("gemini-1.5-pro") -> 14
                lower.startsWith("gemini-") -> 20
                else -> 50
            }
        }
    }

    private fun isApiKeyInvalidError(httpCode: Int, body: String): Boolean {
        if (httpCode == 401) return true
        val lower = body.lowercase(Locale.ROOT)
        return lower.contains("api_key_invalid") ||
            lower.contains("api key not valid") ||
            lower.contains("api key expired") ||
            lower.contains("api key is missing") ||
            lower.contains("missing api key") ||
            lower.contains("unauthenticated") ||
            (httpCode == 403 && lower.contains("api key") && !lower.contains("model"))
    }

    private fun isFallbackEligible(httpCode: Int, body: String): Boolean {
        if (isApiKeyInvalidError(httpCode, body)) return false
        if (httpCode == 404 || httpCode == 429 || httpCode == 403) return true
        if (httpCode == 400) {
            val lower = body.lowercase(Locale.ROOT)
            return lower.contains("model") ||
                lower.contains("not found") ||
                lower.contains("not supported") ||
                lower.contains("unavailable") ||
                lower.contains("deprecated") ||
                lower.contains("does not exist") ||
                lower.contains("generatecontent")
        }
        return false
    }

    private fun shortHttpReason(httpCode: Int): String {
        return when (httpCode) {
            404 -> "HTTP 404 model unavailable"
            403 -> "HTTP 403 access denied"
            429 -> "HTTP 429 rate limit/quota"
            400 -> "HTTP 400 model unsupported"
            else -> "HTTP $httpCode"
        }
    }

    private fun formatApiError(httpCode: Int, body: String, apiKey: String, modelId: String?): String {
        val serverMessage = extractErrorMessage(body)
        val cleanServerMsg = sanitizeMessage(serverMessage, apiKey)

        if (isApiKeyInvalidError(httpCode, body)) {
            return "Invalid Gemini API key. Please check your key from Google AI Studio and save it again."
        }

        val modelLabel = modelId?.let { "'$it'" } ?: "selected model"
        return when (httpCode) {
            404 -> "Model $modelLabel is unavailable or not found for this API key (HTTP 404). Try Fetch Available Models or enable Auto-Fallback."
            403 -> "Access denied for $modelLabel (HTTP 403). ${cleanServerMsg.ifBlank { "Check your API key permissions or billing tier." }}"
            429 -> "Quota or rate limit reached for $modelLabel (HTTP 429). ${cleanServerMsg.ifBlank { "Try another model or enable Auto-Fallback." }}"
            400 -> {
                if (cleanServerMsg.isNotBlank()) {
                    "Request rejected for $modelLabel (HTTP 400): $cleanServerMsg"
                } else {
                    "Request rejected for $modelLabel (HTTP 400). Try selecting a different model."
                }
            }
            else -> {
                if (cleanServerMsg.isNotBlank()) {
                    "Gemini error (HTTP $httpCode): $cleanServerMsg"
                } else {
                    "Gemini API request failed (HTTP $httpCode)."
                }
            }
        }
    }

    private fun extractErrorMessage(body: String): String {
        return try {
            val json = JSONObject(body)
            json.optJSONObject("error")?.optString("message", "")?.trim().orEmpty()
        } catch (_: Exception) {
            ""
        }
    }

    private fun extractCandidateText(body: String): String {
        return try {
            val json = JSONObject(body)
            val candidates = json.optJSONArray("candidates") ?: return ""
            if (candidates.length() == 0) return ""
            val parts = candidates.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?: return ""
            val builder = StringBuilder()
            for (i in 0 until parts.length()) {
                val text = parts.optJSONObject(i)?.optString("text", "").orEmpty()
                if (text.isNotEmpty()) {
                    if (builder.isNotEmpty()) builder.append("\n")
                    builder.append(text)
                }
            }
            builder.toString()
        } catch (_: Exception) {
            ""
        }
    }

    private fun stripMarkdownCodeFences(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("```")) return trimmed
        val firstNewLine = trimmed.indexOf('\n')
        if (firstNewLine == -1) return trimmed
        val withoutStart = trimmed.substring(firstNewLine + 1)
        val closingFence = withoutStart.lastIndexOf("```")
        return if (closingFence >= 0) {
            withoutStart.substring(0, closingFence).trim()
        } else {
            withoutStart.trim()
        }
    }

    private fun sanitizeMessage(message: String, apiKey: String): String {
        var result = message
        if (apiKey.isNotBlank()) {
            result = result.replace(apiKey, "[REDACTED]")
        }
        result = result.replace(Regex("key=[^&\\s]+"), "key=[REDACTED]")
        return result.trim()
    }

    companion object {
        private const val TAG = "ZaraGemini"
        private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta"
        private const val MAX_FALLBACK_ATTEMPTS = 6
    }
}
