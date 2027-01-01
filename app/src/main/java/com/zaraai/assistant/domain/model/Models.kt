package com.zaraai.assistant.domain.model

import java.util.Locale

enum class PersonalityMode(
    val label: String,
    val description: String,
    val systemDirective: String
) {
    FRIENDLY(
        label = "Friendly",
        description = "Warm, encouraging, conversational helper",
        systemDirective = "Speak in a warm, natural, friendly tone. Keep answers concise, crisp, and helpful for voice conversation."
    ),
    COMPANION(
        label = "Companion",
        description = "Empathetic, thoughtful everyday partner",
        systemDirective = "Be supportive, calm, empathetic, and attentive like a trusted daily companion. Respond naturally without robotic phrasing."
    ),
    PROFESSIONAL(
        label = "Professional",
        description = "Focused, executive, high-precision style",
        systemDirective = "Communicate clearly, concisely, and professionally with structured reasoning and zero filler."
    ),
    DEVELOPER(
        label = "Developer",
        description = "Senior engineer focused on code and architecture",
        systemDirective = "Act as a senior software engineer. Give accurate, idiomatic technical guidance and clean, maintainable code."
    )
}

enum class GeminiModelOption(
    val modelId: String,
    val displayName: String,
    val badgeLabel: String,
    val isLiveModel: Boolean,
    val description: String
) {
    FLASH_2_5(
        modelId = "gemini-2.5-flash",
        displayName = "Gemini 2.5 Flash",
        badgeLabel = "2.5 Flash",
        isLiveModel = false,
        description = "Latest fast model with strong reasoning"
    ),
    PRO_2_5(
        modelId = "gemini-2.5-pro",
        displayName = "Gemini 2.5 Pro",
        badgeLabel = "2.5 Pro",
        isLiveModel = false,
        description = "Highest capability for complex reasoning and code"
    ),
    FLASH_2_0(
        modelId = "gemini-2.0-flash",
        displayName = "Gemini 2.0 Flash",
        badgeLabel = "2.0 Flash",
        isLiveModel = false,
        description = "Fast multimodal responses with low latency"
    ),
    FLASH_2_0_LITE(
        modelId = "gemini-2.0-flash-lite",
        displayName = "Gemini 2.0 Flash-Lite",
        badgeLabel = "2.0 Flash-Lite",
        isLiveModel = false,
        description = "Lightweight, ultra-fast, cost-efficient replies"
    ),
    FLASH_1_5(
        modelId = "gemini-1.5-flash",
        displayName = "Gemini 1.5 Flash",
        badgeLabel = "1.5 Flash",
        isLiveModel = false,
        description = "Reliable everyday reasoning and summaries"
    ),
    PRO_1_5(
        modelId = "gemini-1.5-pro",
        displayName = "Gemini 1.5 Pro",
        badgeLabel = "1.5 Pro",
        isLiveModel = false,
        description = "Deep analysis and longer context handling"
    ),
    FLASH_2_0_LIVE(
        modelId = "gemini-2.0-flash-exp",
        displayName = "Gemini Live (Real-Time Voice)",
        badgeLabel = "Gemini Live",
        isLiveModel = true,
        description = "Bidirectional WebSocket voice conversation"
    );

    companion object {
        const val DEFAULT_MODEL_ID = "gemini-2.5-flash"

        val PRESET_CHAT_MODELS: List<GeminiModelOption> = listOf(
            FLASH_2_5,
            PRO_2_5,
            FLASH_2_0,
            FLASH_2_0_LITE,
            FLASH_1_5,
            PRO_1_5
        )

        val DEFAULT_FALLBACK_PRIORITY: List<String> = listOf(
            "gemini-2.5-flash",
            "gemini-2.0-flash",
            "gemini-2.0-flash-lite",
            "gemini-1.5-flash"
        )

        fun normalizeId(id: String?): String {
            return id?.trim()?.removePrefix("models/")?.trim().orEmpty()
        }

        fun fromId(id: String?): GeminiModelOption {
            val clean = normalizeId(id)
            return entries.firstOrNull { it.modelId.equals(clean, ignoreCase = true) } ?: FLASH_2_5
        }

        fun findExactById(id: String?): GeminiModelOption? {
            val clean = normalizeId(id)
            if (clean.isEmpty()) return null
            return entries.firstOrNull { it.modelId.equals(clean, ignoreCase = true) }
        }

        fun shortBadgeForId(id: String, displayName: String? = null): String {
            val clean = normalizeId(id)
            if (clean.isEmpty()) return FLASH_2_5.badgeLabel
            findExactById(clean)?.let { return it.badgeLabel }

            val fromDisplay = displayName?.trim()?.takeIf { it.isNotEmpty() }
                ?.removePrefix("Gemini ")
                ?.removePrefix("gemini ")
            if (!fromDisplay.isNullOrBlank() && fromDisplay.length <= 22) {
                return fromDisplay
            }

            val compact = clean
                .removePrefix("gemini-")
                .split("-")
                .joinToString(" ") { token ->
                    if (token.all { it.isDigit() || it == '.' }) {
                        token
                    } else {
                        token.replaceFirstChar { ch ->
                            if (ch.isLowerCase()) ch.titlecase(Locale.ROOT) else ch.toString()
                        }
                    }
                }
            return if (compact.length > 22) compact.take(20) + "…" else compact
        }
    }
}

data class AvailableGeminiModel(
    val modelId: String,
    val displayName: String,
    val description: String = "",
    val inputTokenLimit: Int = 0,
    val outputTokenLimit: Int = 0
)

data class GeminiGenerationResult(
    val text: String,
    val modelUsed: String,
    val requestedModel: String,
    val fallbackOccurred: Boolean,
    val fallbackNote: String? = null
)

enum class LanguageOption(
    val label: String,
    val localeTag: String,
    val promptInstruction: String
) {
    ENGLISH(
        label = "English",
        localeTag = "en-US",
        promptInstruction = "Respond naturally in clear English."
    ),
    HINGLISH(
        label = "Hinglish",
        localeTag = "en-IN",
        promptInstruction = "Respond naturally in Hinglish (blend of Hindi and English written in Latin script)."
    ),
    HINDI(
        label = "Hindi",
        localeTag = "hi-IN",
        promptInstruction = "Respond naturally in clear Hindi (Devanagari script)."
    ),
    BENGALI(
        label = "Bengali",
        localeTag = "bn-IN",
        promptInstruction = "Respond naturally in clear Bengali."
    )
}

enum class VoiceEngineMode(val label: String, val description: String) {
    GEMINI_LIVE(
        label = "Gemini Live",
        description = "Real-time bidirectional voice stream via WebSocket"
    ),
    LOCAL_TTS(
        label = "Android Voice (TTS)",
        description = "SpeechRecognizer input with tuned device TTS output"
    )
}

enum class VoiceState(val statusLabel: String) {
    IDLE("Tap orb to speak"),
    LISTENING("Listening..."),
    THINKING("Thinking..."),
    SPEAKING("Speaking..."),
    ERROR("Check connection or key")
}

enum class CodeLanguage(
    val label: String,
    val extension: String,
    val mimeType: String
) {
    HTML("HTML", "html", "text/html"),
    PYTHON("Python", "py", "text/x-python"),
    KOTLIN("Kotlin", "kt", "text/x-kotlin"),
    JAVA("Java", "java", "text/x-java-source")
}

data class UserPreferences(
    val selectedModelId: String = GeminiModelOption.DEFAULT_MODEL_ID,
    val selectedModelName: String = GeminiModelOption.FLASH_2_5.displayName,
    val autoFallbackEnabled: Boolean = true,
    val personality: PersonalityMode = PersonalityMode.FRIENDLY,
    val language: LanguageOption = LanguageOption.ENGLISH,
    val voiceEngine: VoiceEngineMode = VoiceEngineMode.LOCAL_TTS,
    val ttsPitch: Float = 1.05f,
    val ttsSpeed: Float = 1.0f,
    val automationEnabled: Boolean = true,
    val autoSpeakReplies: Boolean = true,
    val screenReadAutoSummary: Boolean = true,
    val userName: String = "",
    val customWakeInstructions: String = ""
) {
    val model: GeminiModelOption
        get() = GeminiModelOption.fromId(selectedModelId)
}

sealed class ConnectionTestState {
    data object Idle : ConnectionTestState()
    data object Testing : ConnectionTestState()
    data class Success(
        val message: String,
        val modelUsed: String,
        val fallbackUsed: Boolean = false
    ) : ConnectionTestState()
    data class Error(val message: String) : ConnectionTestState()
}

sealed class FetchModelsState {
    data object Idle : FetchModelsState()
    data object Loading : FetchModelsState()
    data class Success(val count: Int, val message: String) : FetchModelsState()
    data class Error(val message: String) : FetchModelsState()
}

sealed class AutomationOutcome {
    data object NotHandled : AutomationOutcome()
    data class Completed(val message: String) : AutomationOutcome()
    data class ScreenRead(val screenText: String) : AutomationOutcome()
    data class CodeModeRequested(val language: CodeLanguage, val prompt: String) : AutomationOutcome()
}
