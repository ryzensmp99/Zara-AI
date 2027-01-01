package com.zaraai.assistant.domain.model

enum class ZaraVoiceOption(
    val voiceId: String,
    val label: String,
    val shortLabel: String,
    val languageTag: String
) {
    SWARA(
        voiceId = "hi-IN-SwaraNeural",
        label = "Female Hindi/Hinglish",
        shortLabel = "Swara",
        languageTag = "hi-IN"
    ),
    MADHUR(
        voiceId = "hi-IN-MadhurNeural",
        label = "Male Hindi/Hinglish",
        shortLabel = "Madhur",
        languageTag = "hi-IN"
    ),
    TANISHAA(
        voiceId = "bn-IN-TanishaaNeural",
        label = "Female Bengali",
        shortLabel = "Tanishaa",
        languageTag = "bn-IN"
    );

    companion object {
        const val DEFAULT_VOICE_ID = "hi-IN-SwaraNeural"

        fun fromVoiceId(id: String?): ZaraVoiceOption {
            val clean = id?.trim().orEmpty()
            return entries.firstOrNull { it.voiceId.equals(clean, ignoreCase = true) } ?: SWARA
        }
    }
}

enum class PersonalityMode(
    val label: String,
    val description: String,
    val systemDirective: String
) {
    FRIENDLY(
        label = "Friendly",
        description = "Warm, encouraging, conversational helper",
        systemDirective = "Warm, natural, friendly tone."
    ),
    COMPANION(
        label = "Companion",
        description = "Empathetic, thoughtful everyday partner",
        systemDirective = "Supportive, calm, empathetic tone."
    ),
    PROFESSIONAL(
        label = "Professional",
        description = "Focused, executive, high-precision style",
        systemDirective = "Clear, concise, professional tone."
    ),
    DEVELOPER(
        label = "Developer",
        description = "Senior engineer focused on code and architecture",
        systemDirective = "Senior engineer technical tone."
    )
}

enum class LanguageOption(
    val label: String,
    val speechLocaleTag: String
) {
    HINGLISH(label = "Hinglish", speechLocaleTag = "hi-IN"),
    HINDI(label = "Hindi", speechLocaleTag = "hi-IN"),
    BENGALI(label = "Bengali", speechLocaleTag = "bn-IN"),
    ENGLISH(label = "English", speechLocaleTag = "en-IN")
}

enum class CodeLanguage(
    val label: String,
    val extension: String,
    val mimeType: String
) {
    HTML(label = "HTML", extension = "html", mimeType = "text/html"),
    PYTHON(label = "Python", extension = "py", mimeType = "text/x-python"),
    KOTLIN(label = "Kotlin", extension = "kt", mimeType = "text/x-kotlin"),
    JAVA(label = "Java", extension = "java", mimeType = "text/x-java-source")
}

enum class VoiceState {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
    ERROR
}

data class ServerHealthResponse(
    val isOnline: Boolean,
    val status: String,
    val serviceName: String = ""
)

data class ZaraChatResponse(
    val reply: String,
    val rawAudioUrl: String?,
    val resolvedAudioUrl: String?
)

sealed class ConnectionTestState {
    data object Idle : ConnectionTestState()
    data object Testing : ConnectionTestState()
    data class Connected(val message: String = "Connected") : ConnectionTestState()
    data class Failed(val message: String) : ConnectionTestState()
}

sealed class AutomationOutcome {
    data object NotHandled : AutomationOutcome()
    data class Completed(val message: String) : AutomationOutcome()
    data class ScreenRead(val screenText: String) : AutomationOutcome()
    data class CodeModeRequested(
        val prompt: String,
        val language: CodeLanguage
    ) : AutomationOutcome()
}

data class UserPreferences(
    val serverUrl: String = "https://8000-agrirududv7df77ob4yf6i3434.instabox.tech",
    val selectedVoice: ZaraVoiceOption = ZaraVoiceOption.SWARA,
    val personality: PersonalityMode = PersonalityMode.FRIENDLY,
    val language: LanguageOption = LanguageOption.HINGLISH,
    val automationEnabled: Boolean = true,
    val autoSpeakReplies: Boolean = true,
    val screenReadAutoSummary: Boolean = true,
    val userName: String = "",
    val customWakeInstructions: String = ""
)

data class ChatMessageUi(
    val id: Long,
    val threadId: Long,
    val role: String,
    val content: String,
    val codeLanguage: String? = null,
    val audioUrl: String? = null,
    val timestamp: Long
)
