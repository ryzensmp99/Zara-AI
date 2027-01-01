package com.zaraai.assistant.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.zaraai.assistant.domain.model.GeminiModelOption
import com.zaraai.assistant.domain.model.LanguageOption
import com.zaraai.assistant.domain.model.PersonalityMode
import com.zaraai.assistant.domain.model.UserPreferences
import com.zaraai.assistant.domain.model.VoiceEngineMode

class SecurePrefsManager(context: Context) {

    private val securePrefs: SharedPreferences = createSecurePrefs(context)
    private val settingsPrefs: SharedPreferences =
        context.getSharedPreferences(SETTINGS_PREFS_NAME, Context.MODE_PRIVATE)

    private fun createSecurePrefs(context: Context): SharedPreferences {
        return try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                SECURE_PREFS_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (_: Exception) {
            context.getSharedPreferences(SECURE_PREFS_NAME, Context.MODE_PRIVATE)
        }
    }

    fun getApiKey(): String = securePrefs.getString(KEY_GEMINI_API, "")?.trim().orEmpty()

    fun saveApiKey(apiKey: String) {
        securePrefs.edit().putString(KEY_GEMINI_API, apiKey.trim()).apply()
    }

    fun clearApiKey() {
        securePrefs.edit().remove(KEY_GEMINI_API).apply()
    }

    fun getMaskedApiKey(): String {
        val key = getApiKey()
        if (key.isEmpty()) return ""
        if (key.length <= 8) return "*" .repeat(key.length)
        return "${key.take(4)}${"*".repeat((key.length - 8).coerceAtLeast(4))}${key.takeLast(4)}"
    }

    fun loadPreferences(): UserPreferences {
        val modelId = settingsPrefs.getString(KEY_MODEL_ID, GeminiModelOption.FLASH_2_0.modelId)
        val personalityName = settingsPrefs.getString(KEY_PERSONALITY, PersonalityMode.FRIENDLY.name)
        val languageName = settingsPrefs.getString(KEY_LANGUAGE, LanguageOption.ENGLISH.name)
        val engineName = settingsPrefs.getString(KEY_VOICE_ENGINE, VoiceEngineMode.LOCAL_TTS.name)

        return UserPreferences(
            model = GeminiModelOption.fromId(modelId),
            personality = PersonalityMode.entries.firstOrNull { it.name == personalityName }
                ?: PersonalityMode.FRIENDLY,
            language = LanguageOption.entries.firstOrNull { it.name == languageName }
                ?: LanguageOption.ENGLISH,
            voiceEngine = VoiceEngineMode.entries.firstOrNull { it.name == engineName }
                ?: VoiceEngineMode.LOCAL_TTS,
            ttsPitch = settingsPrefs.getFloat(KEY_TTS_PITCH, 1.05f).coerceIn(0.6f, 1.5f),
            ttsSpeed = settingsPrefs.getFloat(KEY_TTS_SPEED, 1.0f).coerceIn(0.6f, 1.6f),
            automationEnabled = settingsPrefs.getBoolean(KEY_AUTOMATION_ENABLED, true),
            autoSpeakReplies = settingsPrefs.getBoolean(KEY_AUTO_SPEAK, true),
            screenReadAutoSummary = settingsPrefs.getBoolean(KEY_SCREEN_AUTO_SUMMARY, true),
            userName = settingsPrefs.getString(KEY_USER_NAME, "").orEmpty(),
            customWakeInstructions = settingsPrefs.getString(KEY_WAKE_INSTRUCTIONS, "").orEmpty()
        )
    }

    fun savePreferences(prefs: UserPreferences) {
        settingsPrefs.edit()
            .putString(KEY_MODEL_ID, prefs.model.modelId)
            .putString(KEY_PERSONALITY, prefs.personality.name)
            .putString(KEY_LANGUAGE, prefs.language.name)
            .putString(KEY_VOICE_ENGINE, prefs.voiceEngine.name)
            .putFloat(KEY_TTS_PITCH, prefs.ttsPitch)
            .putFloat(KEY_TTS_SPEED, prefs.ttsSpeed)
            .putBoolean(KEY_AUTOMATION_ENABLED, prefs.automationEnabled)
            .putBoolean(KEY_AUTO_SPEAK, prefs.autoSpeakReplies)
            .putBoolean(KEY_SCREEN_AUTO_SUMMARY, prefs.screenReadAutoSummary)
            .putString(KEY_USER_NAME, prefs.userName.trim())
            .putString(KEY_WAKE_INSTRUCTIONS, prefs.customWakeInstructions.trim())
            .apply()
    }

    companion object {
        private const val SECURE_PREFS_NAME = "zara_secure_prefs"
        private const val SETTINGS_PREFS_NAME = "zara_settings_prefs"

        private const val KEY_GEMINI_API = "gemini_api_key"
        private const val KEY_MODEL_ID = "model_id"
        private const val KEY_PERSONALITY = "personality"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_VOICE_ENGINE = "voice_engine"
        private const val KEY_TTS_PITCH = "tts_pitch"
        private const val KEY_TTS_SPEED = "tts_speed"
        private const val KEY_AUTOMATION_ENABLED = "automation_enabled"
        private const val KEY_AUTO_SPEAK = "auto_speak_replies"
        private const val KEY_SCREEN_AUTO_SUMMARY = "screen_read_auto_summary"
        private const val KEY_USER_NAME = "user_name"
        private const val KEY_WAKE_INSTRUCTIONS = "wake_instructions"
    }
}
