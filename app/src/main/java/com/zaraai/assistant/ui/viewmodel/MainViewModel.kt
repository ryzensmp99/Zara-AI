package com.zaraai.assistant.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zaraai.assistant.ZaraApplication
import com.zaraai.assistant.automation.PhoneAutomationManager
import com.zaraai.assistant.data.local.ChatMessageEntity
import com.zaraai.assistant.data.local.ChatThreadEntity
import com.zaraai.assistant.data.local.MemoryNoteEntity
import com.zaraai.assistant.data.remote.ZaraServerClient
import com.zaraai.assistant.domain.model.AutomationOutcome
import com.zaraai.assistant.domain.model.ChatMessageUi
import com.zaraai.assistant.domain.model.CodeLanguage
import com.zaraai.assistant.domain.model.ConnectionTestState
import com.zaraai.assistant.domain.model.PersonalityMode
import com.zaraai.assistant.domain.model.UserPreferences
import com.zaraai.assistant.domain.model.VoiceState
import com.zaraai.assistant.domain.model.ZaraVoiceOption
import com.zaraai.assistant.voice.VoiceInputManager
import com.zaraai.assistant.voice.ZaraAudioPlayer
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
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as ZaraApplication
    private val prefsManager = app.securePrefs
    private val dao = app.database.zaraDao()
    private val serverClient = app.zaraServerClient

    private val _preferences = MutableStateFlow(prefsManager.loadPreferences())
    val preferences: StateFlow<UserPreferences> = _preferences.asStateFlow()

    private val _connectionTestState = MutableStateFlow<ConnectionTestState>(ConnectionTestState.Idle)
    val connectionTestState: StateFlow<ConnectionTestState> = _connectionTestState.asStateFlow()

    private val _isServerConnected = MutableStateFlow(false)
    val isServerConnected: StateFlow<Boolean> = _isServerConnected.asStateFlow()

    private val _voiceState = MutableStateFlow(VoiceState.IDLE)
    val voiceState: StateFlow<VoiceState> = _voiceState.asStateFlow()

    private val _audioLevel = MutableStateFlow(0f)
    val audioLevel: StateFlow<Float> = _audioLevel.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    private val _statusText = MutableStateFlow("Tap orb to speak")
    val statusText: StateFlow<String> = _statusText.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _currentThreadId = MutableStateFlow<Long?>(null)
    val currentThreadId: StateFlow<Long?> = _currentThreadId.asStateFlow()

    private val _messageAudioUrls = MutableStateFlow<Map<Long, String>>(emptyMap())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val allThreads: StateFlow<List<ChatThreadEntity>> = _searchQuery
        .flatMapLatest { query ->
            if (query.isBlank()) dao.observeAllThreads() else dao.searchThreads(query.trim())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val messages: StateFlow<List<ChatMessageUi>> = combine(
        _currentThreadId.flatMapLatest { threadId ->
            if (threadId == null) flowOf(emptyList()) else dao.observeMessagesForThread(threadId)
        },
        _messageAudioUrls
    ) { entities, audioMap ->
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
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val memoryNotes: StateFlow<List<MemoryNoteEntity>> = dao.observeMemoryNotes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _pendingCodePrompt = MutableStateFlow<String?>(null)
    val pendingCodePrompt: StateFlow<String?> = _pendingCodePrompt.asStateFlow()

    private val _codeLanguage = MutableStateFlow(CodeLanguage.HTML)
    val codeLanguage: StateFlow<CodeLanguage> = _codeLanguage.asStateFlow()

    private val _codePrompt = MutableStateFlow("")
    val codePrompt: StateFlow<String> = _codePrompt.asStateFlow()

    private val _generatedCode = MutableStateFlow("")
    val generatedCode: StateFlow<String> = _generatedCode.asStateFlow()

    private val _isGeneratingCode = MutableStateFlow(false)
    val isGeneratingCode: StateFlow<Boolean> = _isGeneratingCode.asStateFlow()

    private val _codeStatusMessage = MutableStateFlow<String?>(null)
    val codeStatusMessage: StateFlow<String?> = _codeStatusMessage.asStateFlow()

    private val audioPlayer = ZaraAudioPlayer(
        onStarted = {
            _voiceState.value = VoiceState.SPEAKING
            _statusText.value = "Speaking..."
            _audioLevel.value = 0.65f
        },
        onCompleted = {
            if (_voiceState.value == VoiceState.SPEAKING) {
                _voiceState.value = VoiceState.IDLE
                _statusText.value = "Tap orb to speak"
            }
            _audioLevel.value = 0f
        },
        onError = { err ->
            _voiceState.value = VoiceState.IDLE
            _statusText.value = err
            _audioLevel.value = 0f
        }
    )

    private val voiceInputManager = VoiceInputManager(
        context = application.applicationContext,
        onReady = {
            _voiceState.value = VoiceState.LISTENING
            _statusText.value = "Listening..."
            _partialTranscript.value = ""
        },
        onPartialResult = { partial ->
            _partialTranscript.value = partial
        },
        onFinalResult = { finalText ->
            _partialTranscript.value = ""
            _voiceState.value = VoiceState.IDLE
            sendMessage(finalText)
        },
        onRmsLevel = { level ->
            _audioLevel.value = level
        },
        onError = { err ->
            _partialTranscript.value = ""
            _voiceState.value = VoiceState.ERROR
            _statusText.value = err
        },
        onEnded = {
            _partialTranscript.value = ""
            if (_voiceState.value == VoiceState.LISTENING) {
                _voiceState.value = VoiceState.IDLE
                _statusText.value = "Tap orb to speak"
            }
        }
    )

    init {
        checkServerHealthSilently()
    }

    private fun checkServerHealthSilently() {
        viewModelScope.launch {
            val url = _preferences.value.serverUrl
            val result = serverClient.testConnection(url)
            result.onSuccess { health ->
                _isServerConnected.value = health.isOnline
                if (health.isOnline) {
                    _connectionTestState.value = ConnectionTestState.Connected("Connected")
                }
            }.onFailure {
                _isServerConnected.value = false
            }
        }
    }

    fun saveServerUrl(rawUrl: String): String {
        val cleaned = prefsManager.saveServerUrl(rawUrl)
        _preferences.value = _preferences.value.copy(serverUrl = cleaned)
        return cleaned
    }

    fun testServerConnection(overrideUrl: String? = null) {
        val urlToTest = ZaraServerClient.normalizeBaseUrl(overrideUrl ?: _preferences.value.serverUrl)
        _connectionTestState.value = ConnectionTestState.Testing
        viewModelScope.launch {
            val result = serverClient.testConnection(urlToTest)
            result.onSuccess { health ->
                if (health.isOnline) {
                    _isServerConnected.value = true
                    _connectionTestState.value = ConnectionTestState.Connected("Connected")
                } else {
                    _isServerConnected.value = false
                    _connectionTestState.value = ConnectionTestState.Failed(
                        "Server status: ${health.status}"
                    )
                }
            }.onFailure { err ->
                _isServerConnected.value = false
                _connectionTestState.value = ConnectionTestState.Failed(
                    err.localizedMessage ?: "Could not connect to Zara Server."
                )
            }
        }
    }

    fun updateVoice(voice: ZaraVoiceOption) {
        prefsManager.saveSelectedVoice(voice)
        _preferences.value = _preferences.value.copy(selectedVoice = voice)
    }

    fun updateAutoSpeak(enabled: Boolean) {
        val updated = _preferences.value.copy(autoSpeakReplies = enabled)
        prefsManager.savePreferences(updated)
        _preferences.value = updated
    }

    fun updatePersonality(mode: PersonalityMode) {
        val updated = _preferences.value.copy(personality = mode)
        prefsManager.savePreferences(updated)
        _preferences.value = updated
    }

    fun updateUserName(name: String) {
        val updated = _preferences.value.copy(userName = name)
        prefsManager.savePreferences(updated)
        _preferences.value = updated
    }

    fun toggleVoiceInput() {
        if (voiceInputManager.isListening()) {
            voiceInputManager.stopListening()
            _voiceState.value = VoiceState.IDLE
            _statusText.value = "Tap orb to speak"
        } else {
            audioPlayer.stop()
            _isMuted.value = false
            val localeTag = _preferences.value.selectedVoice.languageTag
            voiceInputManager.startListening(localeTag)
        }
    }

    fun stopSpeaking() {
        audioPlayer.stop()
        _voiceState.value = VoiceState.IDLE
        _statusText.value = "Tap orb to speak"
        _audioLevel.value = 0f
    }

    fun replayAudio(audioUrl: String) {
        audioPlayer.playUrl(audioUrl)
    }

    fun startNewChat() {
        audioPlayer.stop()
        _currentThreadId.value = null
        _statusText.value = "Tap orb to speak"
        _voiceState.value = VoiceState.IDLE
    }

    fun loadThread(threadId: Long) {
        audioPlayer.stop()
        _currentThreadId.value = threadId
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun deleteThread(threadId: Long) {
        viewModelScope.launch {
            dao.deleteThread(threadId)
            if (_currentThreadId.value == threadId) {
                _currentThreadId.value = null
            }
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            dao.deleteAllThreads()
            _currentThreadId.value = null
            _messageAudioUrls.value = emptyMap()
        }
    }

    fun saveMemoryNote(key: String, value: String) {
        viewModelScope.launch {
            dao.upsertMemoryNote(
                MemoryNoteEntity(
                    noteKey = key.trim(),
                    noteValue = value.trim(),
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun deleteMemoryNote(id: Long) {
        viewModelScope.launch {
            dao.deleteMemoryNote(id)
        }
    }

    fun consumePendingCodePrompt() {
        _pendingCodePrompt.value = null
    }

    fun updateCodeLanguage(language: CodeLanguage) {
        _codeLanguage.value = language
    }

    fun updateCodePrompt(prompt: String) {
        _codePrompt.value = prompt
    }

    fun setCodeStatus(message: String?) {
        _codeStatusMessage.value = message
    }

    fun sendMessage(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty()) return

        audioPlayer.stop()
        viewModelScope.launch {
            val threadId = ensureThread(text)
            dao.insertMessage(
                ChatMessageEntity(
                    threadId = threadId,
                    role = "user",
                    content = text
                )
            )
            dao.touchThread(threadId, System.currentTimeMillis())

            val automationOutcome = if (_preferences.value.automationEnabled) {
                PhoneAutomationManager.parseAndHandleCommand(app, text)
            } else {
                AutomationOutcome.NotHandled
            }

            when (automationOutcome) {
                is AutomationOutcome.CodeModeRequested -> {
                    _codeLanguage.value = automationOutcome.language
                    _codePrompt.value = automationOutcome.prompt
                    _pendingCodePrompt.value = automationOutcome.prompt
                    dao.insertMessage(
                        ChatMessageEntity(
                            threadId = threadId,
                            role = "assistant",
                            content = "Opening Code Mode for ${automationOutcome.language.label}."
                        )
                    )
                    _voiceState.value = VoiceState.IDLE
                    _statusText.value = "Tap orb to speak"
                }
                is AutomationOutcome.Completed -> {
                    dao.insertMessage(
                        ChatMessageEntity(
                            threadId = threadId,
                            role = "assistant",
                            content = automationOutcome.message
                        )
                    )
                    _voiceState.value = VoiceState.IDLE
                    _statusText.value = "Tap orb to speak"
                }
                is AutomationOutcome.ScreenRead -> {
                    val summaryPrompt = "Summarize the visible text on my Android screen clearly:\n${automationOutcome.screenText}"
                    requestServerReply(threadId, summaryPrompt)
                }
                is AutomationOutcome.NotHandled -> {
                    requestServerReply(threadId, text)
                }
            }
        }
    }

    private suspend fun requestServerReply(threadId: Long, promptToSend: String) {
        val prefs = _preferences.value
        _voiceState.value = VoiceState.THINKING
        _statusText.value = "Thinking..."

        val result = serverClient.sendChat(
            serverUrl = prefs.serverUrl,
            prompt = promptToSend,
            voice = prefs.selectedVoice.voiceId
        )

        result.onSuccess { response ->
            _isServerConnected.value = true
            val messageId = dao.insertMessage(
                ChatMessageEntity(
                    threadId = threadId,
                    role = "assistant",
                    content = response.reply
                )
            )
            dao.touchThread(threadId, System.currentTimeMillis())

            val audioUrl = response.resolvedAudioUrl
            if (!audioUrl.isNullOrBlank()) {
                _messageAudioUrls.value = _messageAudioUrls.value + (messageId to audioUrl)
            }

            if (prefs.autoSpeakReplies && !audioUrl.isNullOrBlank()) {
                audioPlayer.playUrl(audioUrl)
            } else {
                _voiceState.value = VoiceState.IDLE
                _statusText.value = "Tap orb to speak"
            }
        }.onFailure { err ->
            _isServerConnected.value = false
            val errorText = err.localizedMessage ?: "Unable to reach Zara Server."
            dao.insertMessage(
                ChatMessageEntity(
                    threadId = threadId,
                    role = "assistant",
                    content = "Connection issue: $errorText"
                )
            )
            dao.touchThread(threadId, System.currentTimeMillis())
            _voiceState.value = VoiceState.ERROR
            _statusText.value = errorText
        }
    }

    fun generateCode() {
        val prompt = _codePrompt.value.trim()
        if (prompt.isEmpty() || _isGeneratingCode.value) return

        val language = _codeLanguage.value
        val prefs = _preferences.value
        _isGeneratingCode.value = true
        _codeStatusMessage.value = null

        viewModelScope.launch {
            val structuredPrompt = "Write clean, complete, runnable ${language.label} code for: $prompt. Return only the code inside a fenced code block."
            val result = serverClient.sendChat(
                serverUrl = prefs.serverUrl,
                prompt = structuredPrompt,
                voice = prefs.selectedVoice.voiceId
            )

            result.onSuccess { response ->
                _isServerConnected.value = true
                _generatedCode.value = extractCodeBlock(response.reply)
                _codeStatusMessage.value = "Generated ${language.label} code successfully."
            }.onFailure { err ->
                _codeStatusMessage.value = "Error: ${err.localizedMessage ?: "Could not generate code."}"
            }
            _isGeneratingCode.value = false
        }
    }

    private suspend fun ensureThread(firstMessage: String): Long {
        val existing = _currentThreadId.value
        if (existing != null) return existing
        val title = firstMessage.replace(Regex("\\s+"), " ").trim().take(40).ifEmpty { "New Chat" }
        val id = dao.insertThread(
            ChatThreadEntity(
                title = title,
                personality = _preferences.value.personality.label
            )
        )
        _currentThreadId.value = id
        return id
    }

    private fun extractCodeBlock(text: String): String {
        val fenceRegex = Regex("```(?:[a-zA-Z0-9_+-]+)?\\s*\\n([\\s\\S]*?)```")
        val match = fenceRegex.find(text)
        return if (match != null) {
            match.groupValues[1].trim()
        } else {
            text.trim()
        }
    }

    override fun onCleared() {
        audioPlayer.release()
        voiceInputManager.destroy()
        super.onCleared()
    }
}
