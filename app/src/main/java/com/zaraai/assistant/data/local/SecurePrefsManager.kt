package com.zaraai.assistant.data.local

import android.content.Context
import android.content.SharedPreferences
import com.zaraai.assistant.data.remote.ZaraServerClient
import com.zaraai.assistant.domain.model.LanguageOption
import com.zaraai.assistant.domain.model.PersonalityMode
import com.zaraai.assistant.domain.model.UserPreferences
import com.zaraai.assistant.domain.model.ZaraVoiceOption

class SecurePrefsManager(context: Context) {

    private val settingsPrefs: SharedPreferences =
        context.getSharedPreferences(SETTINGS_PREFS_NAME, Context.MODE_PRIVATE)

    fun loadPreferences(): UserPreferences {
        val rawUrl = settingsPrefs.getString(KEY_SERVER_URL, ZaraServerClient.DEFAULT_SERVER_URL)
            .orEmpty()
        val cleanUrl = ZaraServerClient.normalizeBaseUrl(rawUrl)
        val voiceId = settingsPrefs.getString(KEY_VOICE_ID, ZaraVoiceOption.DEFAULT_VOICE_ID)
        val personalityName = settingsPrefs.getString(KEY_PERSONALITY, PersonalityMode.FRIENDLY.name)
        val languageName = settingsPrefs.getString(KEY_LANGUAGE, LanguageOption.HINGLISH.name)

        return UserPreferences(
            serverUrl = cleanUrl,
            selectedVoice = ZaraVoiceOption.fromVoiceId(voiceId),
            personality = PersonalityMode.entries.firstOrNull { it.name == personalityName }
                ?: PersonalityMode.FRIENDLY,
            language = LanguageOption.entries.firstOrNull { it.name == languageName }
                ?: LanguageOption.HINGLISH,
            automationEnabled = settingsPrefs.getBoolean(KEY_AUTOMATION_ENABLED, true),
            autoSpeakReplies = settingsPrefs.getBoolean(KEY_AUTO_SPEAK, true),
            screenReadAutoSummary = settingsPrefs.getBoolean(KEY_SCREEN_AUTO_SUMMARY, true),
            userName = settingsPrefs.getString(KEY_USER_NAME, "").orEmpty(),
            customWakeInstructions = settingsPrefs.getString(KEY_WAKE_INSTRUCTIONS, "").orEmpty()
        )
    }

    fun savePreferences(prefs: UserPreferences) {
        val cleanUrl = ZaraServerClient.normalizeBaseUrl(prefs.serverUrl)
        settingsPrefs.edit()
            .putString(KEY_SERVER_URL, cleanUrl)
            .putString(KEY_VOICE_ID, prefs.selectedVoice.voiceId)
            .putString(KEY_PERSONALITY, prefs.personality.name)
            .putString(KEY_LANGUAGE, prefs.language.name)
            .putBoolean(KEY_AUTOMATION_ENABLED, prefs.automationEnabled)
            .putBoolean(KEY_AUTO_SPEAK, prefs.autoSpeakReplies)
            .putBoolean(KEY_SCREEN_AUTO_SUMMARY, prefs.screenReadAutoSummary)
            .putString(KEY_USER_NAME, prefs.userName.trim())
            .putString(KEY_WAKE_INSTRUCTIONS, prefs.customWakeInstructions.trim())
            .apply()
    }

    fun saveServerUrl(url: String): String {
        val cleanUrl = ZaraServerClient.normalizeBaseUrl(url)
        settingsPrefs.edit().putString(KEY_SERVER_URL, cleanUrl).apply()
        return cleanUrl
    }

    fun saveSelectedVoice(voice: ZaraVoiceOption) {
        settingsPrefs.edit().putString(KEY_VOICE_ID, voice.voiceId).apply()
    }

    companion object {
        private const val SETTINGS_PREFS_NAME = "zara_server_settings"
        private const val KEY_SERVER_URL = "zara_server_url"
        private const val KEY_VOICE_ID = "zara_voice_id"
        private const val KEY_PERSONALITY = "personality"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_AUTOMATION_ENABLED = "automation_enabled"
        private const val KEY_AUTO_SPEAK = "auto_speak_replies"
        private const val KEY_SCREEN_AUTO_SUMMARY = "screen_read_auto_summary"
        private const val KEY_USER_NAME = "user_name"
        private const val KEY_WAKE_INSTRUCTIONS = "wake_instructions"
    }
}
