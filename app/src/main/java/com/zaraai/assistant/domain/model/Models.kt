package com.zaraai.assistant.domain.model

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
    FLASH_2_0(
        modelId = "gemini-2.0-flash",
        displayName = "Gemini 2.0 Flash",
        badgeLabel = "2.0 Flash",
        isLiveModel = false,
        description = "Fast multimodal responses with low latency"
    ),
    FLASH_1_5(
        modelId = "gemini-1.5-flash",
        displayName = "Gemini 1.5 Flash",
        badgeLabel = "1.5 Flash",
        isLiveModel = false,
        description = "Reliable everyday reasoning and summaries"
    ),
    FLASH_2_0_LIVE(
        modelId = "gemini-2.0-flash-exp",
        displayName = "Gemini Live (Real-Time Voice)",
        badgeLabel = "Gemini Live",
        isLiveModel = true,
        description = "Bidirectional WebSocket voice conversation"
    );

    companion object {
        fun fromId(id: String?): GeminiModelOption =
            entries.firstOrNull { it.modelId == id } ?: FLASH_2_0
    }
}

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
    val model: GeminiModelOption = GeminiModelOption.FLASH_2_0,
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
)

sealed class ConnectionTestState {
    data object Idle : ConnectionTestState()
    data object Testing : ConnectionTestState()
    data class Success(val message: String) : ConnectionTestState()
    data class Failure(val message: String) : ConnectionTestState()
}

data class PermissionItemStatus(
    val title: String,
    val description: String,
    val granted: Boolean,
    val required: Boolean = true
)

sealed class AutomationOutcome {
    data object NotHandled : AutomationOutcome()
    data class Completed(val speechReply: String) : AutomationOutcome()
    data class ReadScreenResult(val screenText: String) : AutomationOutcome()
    data class OpenCodeMode(val initialPrompt: String, val language: CodeLanguage) : AutomationOutcome()
}
