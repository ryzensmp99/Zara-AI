package com.zaraai.assistant.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zaraai.assistant.ZaraApplication
import com.zaraai.assistant.automation.PhoneAutomationManager
import com.zaraai.assistant.data.local.ChatMessageEntity
import com.zaraai.assistant.data.local.ChatThreadEntity
import com.zaraai.assistant.data.remote.ZaraServerClient
import com.zaraai.assistant.domain.model.AutomationOutcome
import com.zaraai.assistant.domain.model.ChatMessageUi
import com.zaraai.assistant.domain.model.ConnectionTestState
import com.zaraai.assistant.domain.model.UserPreferences
import com.zaraai.assistant.domain.model.VoiceState
import com.zaraai.assistant.domain.model.ZaraChatResponse
import com.zaraai.assistant.domain.model.ZaraVoiceOption
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class ZaraHudViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as ZaraApplication
    private val dao = app.database.zaraDao()
    private val prefsManager = app.securePrefs
    private val serverClient = app.zaraServerClient

    private val _preferences = MutableStateFlow(prefsManager.loadPreferences())
    val preferences: StateFlow<UserPreferences> = _preferences.asStateFlow()

    private val _connectionState = MutableStateFlow<ConnectionTestState>(ConnectionTestState.Idle)
    val connectionState: StateFlow<ConnectionTestState> = _connectionState.asStateFlow()

    private val _voiceState = MutableStateFlow(VoiceState.IDLE)
    val voiceState: StateFlow<VoiceState> = _voiceState.asStateFlow()

    private val _audioLevel = MutableStateFlow(0f)
    val audioLevel: StateFlow<Float> = _audioLevel.asStateFlow()

    private val _isThinking = MutableStateFlow(false)
    val isThinking: StateFlow<Boolean> = _isThinking.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _playingMessageId = MutableStateFlow<Long?>(null)
    val playingMessageId: StateFlow<Long?> = _playingMessageId.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _activeThreadId = MutableStateFlow<Long?>(null)
    val activeThreadId: StateFlow<Long?> = _activeThreadId.asStateFlow()

    private val _audioUrlsByMessageId = MutableStateFlow<Map<Long, String>>(emptyMap())

    private val _openCodeSignal = MutableStateFlow(false)
    val openCodeSignal: StateFlow<Boolean> = _openCodeSignal.asStateFlow()

    val messages: StateFlow<List<ChatMessageUi>> = _activeThreadId
        .flatMapLatest { threadId ->
            if (threadId == null) flowOf(emptyList())
            else dao.observeMessagesForThread(threadId)
        }
        .combine(_audioUrlsByMessageId) { entities, audioMap ->
            entities.map { entity ->
                ChatMessageUi(
                    id = entity.id,
                    threadId = entity.threadId,
                    role = entity.role,
                    content = entity.content,
                    codeLanguage = entity.codeLanguage,
                    audioUrl = audioMap[entity.id],
                    timestamp = entity.timestamp
                )
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private var mediaPlayer: MediaPlayer? = null
    private var speechRecognizer: SpeechRecognizer? = null

    init {
        checkServerHealth()
    }

    fun refreshPreferences() {
        _preferences.value = prefsManager.loadPreferences()
    }

    fun checkServerHealth(overrideUrl: String? = null) {
        val target = ZaraServerClient.normalizeBaseUrl(overrideUrl ?: _preferences.value.serverUrl)
        _connectionState.value = ConnectionTestState.Testing
        viewModelScope.launch {
            val result = serverClient.testConnection(target)
            result.onSuccess { health ->
                if (health.isOnline) {
                    _connectionState.value = ConnectionTestState.Connected("ONLINE")
                } else {
                    _connectionState.value = ConnectionTestState.Failed(
                        "Server responded with status: ${health.status}"
                    )
                }
            }.onFailure { err ->
                _connectionState.value = ConnectionTestState.Failed(
                    err.localizedMessage ?: "Could not connect to server"
                )
            }
        }
    }

    fun saveServerUrl(rawUrl: String): String {
        val clean = prefsManager.saveServerUrl(rawUrl)
        _preferences.value = _preferences.value.copy(serverUrl = clean)
        return clean
    }

    fun selectVoice(voice: ZaraVoiceOption) {
        prefsManager.saveSelectedVoice(voice)
        _preferences.value = _preferences.value.copy(selectedVoice = voice)
    }

    fun setAutoPlayVoice(enabled: Boolean) {
        val updated = _preferences.value.copy(autoSpeakReplies = enabled)
        prefsManager.savePreferences(updated)
        _preferences.value = updated
        if (!enabled) {
            stopPlayback()
        }
    }

    fun setAutomationEnabled(enabled: Boolean) {
        val updated = _preferences.value.copy(automationEnabled = enabled)
        prefsManager.savePreferences(updated)
        _preferences.value = updated
    }

    fun startNewChat() {
        stopPlayback()
        _activeThreadId.value = null
        _statusBanner.value = null
        if (_voiceState.value == VoiceState.ERROR) {
            _voiceState.value = VoiceState.IDLE
        }
    }

    fun loadThread(threadId: Long) {
        stopPlayback()
        _activeThreadId.value = threadId
        _statusBanner.value = null
    }

    fun clearAllHistory() {
        stopPlayback()
        viewModelScope.launch {
            dao.deleteAllThreads()
            _activeThreadId.value = null
            _audioUrlsByMessageId.value = emptyMap()
            _statusBanner.value = "Chat history cleared."
        }
    }

    fun dismissBanner() {
        _statusBanner.value = null
    }

    fun consumeOpenCodeSignal() {
        _openCodeSignal.value = false
    }

    fun sendMessage(rawText: String) {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty() || _isThinking.value) return

        stopPlayback()
        _statusBanner.value = null

        viewModelScope.launch {
            val threadId = ensureActiveThread(trimmed)
            dao.insertMessage(
                ChatMessageEntity(
                    threadId = threadId,
                    role = ROLE_USER,
                    content = trimmed
                )
            )
            dao.touchThread(threadId, System.currentTimeMillis())

            val currentPrefs = _preferences.value
            var promptToSend = trimmed

            if (currentPrefs.automationEnabled) {
                when (val outcome = PhoneAutomationManager.parseAndHandleCommand(app, trimmed)) {
                    is AutomationOutcome.Completed -> {
                        dao.insertMessage(
                            ChatMessageEntity(
                                threadId = threadId,
                                role = ROLE_ASSISTANT,
                                content = outcome.message
                            )
                        )
                        dao.touchThread(threadId, System.currentTimeMillis())
                        _voiceState.value = VoiceState.IDLE
                        return@launch
                    }
                    is AutomationOutcome.CodeModeRequested -> {
                        dao.insertMessage(
                            ChatMessageEntity(
                                threadId = threadId,
                                role = ROLE_ASSISTANT,
                                content = "Opening Code Mode for ${outcome.language.label}."
                            )
                        )
                        _voiceState.value = VoiceState.IDLE
                        _openCodeSignal.value = true
                        return@launch
                    }
                    is AutomationOutcome.ScreenRead -> {
                        promptToSend = "Summarize what is on my screen clearly and concisely:\n${outcome.screenText}"
                    }
                    AutomationOutcome.NotHandled -> Unit
                }
            }

            _isThinking.value = true
            _voiceState.value = VoiceState.THINKING

            val result = serverClient.sendChat(
                serverUrl = currentPrefs.serverUrl,
                prompt = promptToSend,
                voice = currentPrefs.selectedVoice.voiceId
            )

            result.onSuccess { response ->
                _connectionState.value = ConnectionTestState.Connected("ONLINE")
                val replyText = response.reply.ifBlank { "Response received." }
                val audioUrl = resolvePlayableAudioUrl(currentPrefs.serverUrl, response)
                val msgId = dao.insertMessage(
                    ChatMessageEntity(
                        threadId = threadId,
                        role = ROLE_ASSISTANT,
                        content = replyText
                    )
                )
                dao.touchThread(threadId, System.currentTimeMillis())

                if (!audioUrl.isNullOrBlank()) {
                    _audioUrlsByMessageId.value = _audioUrlsByMessageId.value + (msgId to audioUrl)
                }

                _isThinking.value = false

                if (currentPrefs.autoSpeakReplies && !audioUrl.isNullOrBlank()) {
                    playAudio(messageId = msgId, url = audioUrl)
                } else {
                    _voiceState.value = VoiceState.IDLE
                }
            }.onFailure { err ->
                _isThinking.value = false
                val reason = err.localizedMessage ?: "Unable to reach Zara server."
                _connectionState.value = ConnectionTestState.Failed(reason)
                dao.insertMessage(
                    ChatMessageEntity(
                        threadId = threadId,
                        role = ROLE_ASSISTANT,
                        content = "Connection issue: $reason"
                    )
                )
                dao.touchThread(threadId, System.currentTimeMillis())
                _voiceState.value = VoiceState.ERROR
            }
        }
    }

    fun playAudio(messageId: Long, url: String) {
        val trimmedUrl = url.trim()
        if (trimmedUrl.isEmpty()) return

        stopPlayback()
        _playingMessageId.value = messageId
        _isSpeaking.value = true
        _voiceState.value = VoiceState.SPEAKING
        _statusBanner.value = null

        try {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setDataSource(trimmedUrl)
                setOnPreparedListener { mp ->
                    if (mediaPlayer === mp) {
                        mp.start()
                        _isSpeaking.value = true
                        _voiceState.value = VoiceState.SPEAKING
                    }
                }
                setOnCompletionListener { mp ->
                    if (mediaPlayer === mp) {
                        releasePlayerInternal()
                    }
                }
                setOnErrorListener { mp, _, _ ->
                    if (mediaPlayer === mp) {
                        releasePlayerInternal()
                        _statusBanner.value = "Audio stream playback failed."
                    }
                    true
                }
                prepareAsync()
            }
            mediaPlayer = player
        } catch (e: Exception) {
            releasePlayerInternal()
            _statusBanner.value = "Could not play voice audio."
        }
    }

    fun stopPlayback() {
        if (mediaPlayer != null || _isSpeaking.value || _playingMessageId.value != null) {
            releasePlayerInternal()
        }
    }

    private fun releasePlayerInternal() {
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.reset()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
        _isSpeaking.value = false
        _playingMessageId.value = null
        if (!_isThinking.value && _voiceState.value == VoiceState.SPEAKING) {
            _voiceState.value = VoiceState.IDLE
        }
    }

    fun toggleVoiceListening() {
        if (_isSpeaking.value) {
            stopPlayback()
            return
        }
        if (_voiceState.value == VoiceState.LISTENING) {
            stopListening()
            return
        }
        startListening()
    }

    private fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(app)) {
            _statusBanner.value = "Speech recognition is unavailable on this device."
            _voiceState.value = VoiceState.ERROR
            return
        }

        stopPlayback()
        stopListening()

        try {
            val recognizer = SpeechRecognizer.createSpeechRecognizer(app)
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _voiceState.value = VoiceState.LISTENING
                    _statusBanner.value = null
                }

                override fun onBeginningOfSpeech() {
                    _voiceState.value = VoiceState.LISTENING
                }

                override fun onRmsChanged(rmsdB: Float) {
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    _audioLevel.value = normalized
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    _audioLevel.value = 0f
                    if (!_isThinking.value) {
                        _voiceState.value = VoiceState.IDLE
                    }
                }

                override fun onError(error: Int) {
                    _audioLevel.value = 0f
                    destroyRecognizerInternal()
                    if (!_isThinking.value && !_isSpeaking.value) {
                        _voiceState.value = VoiceState.IDLE
                    }
                }

                override fun onResults(results: Bundle?) {
                    _audioLevel.value = 0f
                    destroyRecognizerInternal()
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val spoken = matches?.firstOrNull()?.trim().orEmpty()
                    if (spoken.isNotEmpty()) {
                        sendMessage(spoken)
                    } else if (!_isThinking.value && !_isSpeaking.value) {
                        _voiceState.value = VoiceState.IDLE
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) = Unit
                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, _preferences.value.selectedVoice.languageTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            }
            speechRecognizer = recognizer
            _voiceState.value = VoiceState.LISTENING
            recognizer.startListening(intent)
        } catch (_: Exception) {
            destroyRecognizerInternal()
            _voiceState.value = VoiceState.ERROR
            _statusBanner.value = "Unable to start voice recognition."
        }
    }

    fun stopListening() {
        destroyRecognizerInternal()
        _audioLevel.value = 0f
        if (_voiceState.value == VoiceState.LISTENING) {
            _voiceState.value = VoiceState.IDLE
        }
    }

    private fun destroyRecognizerInternal() {
        try {
            speechRecognizer?.cancel()
        } catch (_: Exception) {
        }
        try {
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }
        speechRecognizer = null
    }

    private suspend fun ensureActiveThread(seedTitle: String): Long {
        val current = _activeThreadId.value
        if (current != null) return current

        val cleanTitle = seedTitle.replace(Regex("\\s+"), " ").trim().take(38).ifEmpty { "New Session" }
        val id = dao.insertThread(
            ChatThreadEntity(
                title = cleanTitle,
                personality = _preferences.value.personality.name
            )
        )
        _activeThreadId.value = id
        return id
    }

    private fun resolvePlayableAudioUrl(serverUrl: String, response: ZaraChatResponse): String? {
        val direct = response.resolvedAudioUrl?.trim().orEmpty()
        if (direct.isNotEmpty()) return direct

        val raw = response.rawAudioUrl?.trim().orEmpty()
        if (raw.isEmpty()) return null
        if (raw.startsWith("http://", ignoreCase = true) || raw.startsWith("https://", ignoreCase = true)) {
            return raw
        }
        val base = ZaraServerClient.normalizeBaseUrl(serverUrl)
        return if (raw.startsWith("/")) "$base$raw" else "$base/$raw"
    }

    override fun onCleared() {
        releasePlayerInternal()
        destroyRecognizerInternal()
        super.onCleared()
    }

    companion object {
        const val ROLE_USER = "user"
        const val ROLE_ASSISTANT = "assistant"
    }
}
