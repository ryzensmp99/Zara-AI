package com.zaraai.assistant.ui.viewmodel

import android.app.Application
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zaraai.assistant.ZaraApplication
import com.zaraai.assistant.automation.PhoneAutomationManager
import com.zaraai.assistant.data.local.ChatMessageEntity
import com.zaraai.assistant.data.local.ChatThreadEntity
import com.zaraai.assistant.data.local.MemoryNoteEntity
import com.zaraai.assistant.data.remote.GeminiLiveClient
import com.zaraai.assistant.domain.model.AutomationOutcome
import com.zaraai.assistant.domain.model.CodeLanguage
import com.zaraai.assistant.domain.model.ConnectionTestState
import com.zaraai.assistant.domain.model.GeminiModelOption
import com.zaraai.assistant.domain.model.LanguageOption
import com.zaraai.assistant.domain.model.PersonalityMode
import com.zaraai.assistant.domain.model.UserPreferences
import com.zaraai.assistant.domain.model.VoiceEngineMode
import com.zaraai.assistant.domain.model.VoiceState
import com.zaraai.assistant.voice.VoiceEngineManager
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as ZaraApplication
    private val prefs = app.securePrefs
    private val dao = app.database.zaraDao()
    private val apiClient = app.geminiApiClient

    private val _preferences = MutableStateFlow(prefs.loadPreferences())
    val preferences: StateFlow<UserPreferences> = _preferences.asStateFlow()

    private val _hasApiKey = MutableStateFlow(prefs.getApiKey().isNotEmpty())
    val hasApiKey: StateFlow<Boolean> = _hasApiKey.asStateFlow()

    private val _maskedApiKey = MutableStateFlow(prefs.getMaskedApiKey())
    val maskedApiKey: StateFlow<String> = _maskedApiKey.asStateFlow()

    private val _connectionTestState = MutableStateFlow<ConnectionTestState>(ConnectionTestState.Idle)
    val connectionTestState: StateFlow<ConnectionTestState> = _connectionTestState.asStateFlow()

    private val _isOnline = MutableStateFlow(checkNetworkAvailable())
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val _voiceState = MutableStateFlow(VoiceState.IDLE)
    val voiceState: StateFlow<VoiceState> = _voiceState.asStateFlow()

    private val _audioLevel = MutableStateFlow(0f)
    val audioLevel: StateFlow<Float> = _audioLevel.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    private val _liveUserSubtitle = MutableStateFlow("")
    val liveUserSubtitle: StateFlow<String> = _liveUserSubtitle.asStateFlow()

    private val _liveZaraSubtitle = MutableStateFlow("Ready when you are. Ask anything or tap the orb to talk.")
    val liveZaraSubtitle: StateFlow<String> = _liveZaraSubtitle.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _currentThreadId = MutableStateFlow<Long>(0L)
    val currentThreadId: StateFlow<Long> = _currentThreadId.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _pendingCodePrompt = MutableStateFlow<Pair<String, CodeLanguage>?>(null)
    val pendingCodePrompt: StateFlow<Pair<String, CodeLanguage>?> = _pendingCodePrompt.asStateFlow()

    // Code Mode state
    private val _codeLanguage = MutableStateFlow(CodeLanguage.KOTLIN)
    val codeLanguage: StateFlow<CodeLanguage> = _codeLanguage.asStateFlow()

    private val _codePrompt = MutableStateFlow("")
    val codePrompt: StateFlow<String> = _codePrompt.asStateFlow()

    private val _generatedCode = MutableStateFlow("")
    val generatedCode: StateFlow<String> = _generatedCode.asStateFlow()

    private val _isGeneratingCode = MutableStateFlow(false)
    val isGeneratingCode: StateFlow<Boolean> = _isGeneratingCode.asStateFlow()

    private val _codeStatusMessage = MutableStateFlow<String?>(null)
    val codeStatusMessage: StateFlow<String?> = _codeStatusMessage.asStateFlow()

    val allThreads: StateFlow<List<ChatThreadEntity>> = _searchQuery
        .flatMapLatest { q ->
            if (q.isBlank()) dao.observeAllThreads() else dao.searchThreads(q.trim())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val currentMessages: StateFlow<List<ChatMessageEntity>> = _currentThreadId
        .flatMapLatest { id ->
            if (id <= 0L) {
                kotlinx.coroutines.flow.flowOf(emptyList())
            } else {
                dao.observeMessagesForThread(id)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val memoryNotes: StateFlow<List<MemoryNoteEntity>> = dao.observeMemoryNotes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val voiceManager: VoiceEngineManager
    private var liveClient: GeminiLiveClient? = null
    private var isLiveSessionActive = false
    private val liveReplyBuffer = StringBuilder()

    private val connectivityManager =
        application.getSystemService(ConnectivityManager::class.java)

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            _isOnline.value = true
        }

        override fun onLost(network: Network) {
            _isOnline.value = checkNetworkAvailable()
        }
    }

    init {
        voiceManager = VoiceEngineManager(
            context = application,
            onPartialSpeech = { partial ->
                _liveUserSubtitle.value = partial
            },
            onFinalSpeech = { text ->
                handleUserMessage(text)
            },
            onRmsLevel = { level ->
                _audioLevel.value = level
            },
            onSpeakingChanged = { speaking ->
                if (speaking) {
                    _voiceState.value = VoiceState.SPEAKING
                } else if (_voiceState.value == VoiceState.SPEAKING) {
                    _voiceState.value = VoiceState.IDLE
                }
            },
            onListeningChanged = { listening ->
                if (listening) {
                    _voiceState.value = VoiceState.LISTENING
                } else if (_voiceState.value == VoiceState.LISTENING) {
                    _voiceState.value = VoiceState.IDLE
                }
            },
            onError = { message ->
                _statusBanner.value = message
                if (_voiceState.value == VoiceState.LISTENING) {
                    _voiceState.value = VoiceState.IDLE
                }
            }
        )
        val p = _preferences.value
        voiceManager.applyTtsConfig(p.language, p.ttsPitch, p.ttsSpeed)

        try {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            connectivityManager?.registerNetworkCallback(request, networkCallback)
        } catch (_: Exception) {
        }
    }

    private fun checkNetworkAvailable(): Boolean {
        val cm = getApplication<Application>().getSystemService(ConnectivityManager::class.java)
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun consumePendingCodePrompt() {
        _pendingCodePrompt.value = null
    }

    fun toggleOrbSession() {
        if (_isMuted.value) {
            _isMuted.value = false
            liveClient?.setMuted(false)
        }
        when (_voiceState.value) {
            VoiceState.LISTENING, VoiceState.SPEAKING -> stopInteraction()
            VoiceState.THINKING -> stopInteraction()
            else -> {
                if (shouldUseGeminiLive()) {
                    startGeminiLiveSession()
                } else {
                    voiceManager.startListening(_preferences.value.language)
                }
            }
        }
    }

    private fun shouldUseGeminiLive(): Boolean {
        val p = _preferences.value
        return (p.voiceEngine == VoiceEngineMode.GEMINI_LIVE || p.model.isLiveModel) &&
            prefs.getApiKey().isNotEmpty() &&
            _isOnline.value
    }

    private fun startGeminiLiveSession() {
        viewModelScope.launch {
            val apiKey = prefs.getApiKey()
            if (apiKey.isEmpty()) {
                _statusBanner.value = "Add your Gemini API key in Settings to use Gemini Live."
                voiceManager.startListening(_preferences.value.language)
                return@launch
            }
            liveReplyBuffer.clear()
            _voiceState.value = VoiceState.LISTENING
            _statusBanner.value = "Connecting to Gemini Live..."

            val sysPrompt = buildSystemInstruction()
            val client = GeminiLiveClient(
                onConnected = {
                    isLiveSessionActive = true
                    _voiceState.value = VoiceState.LISTENING
                    _statusBanner.value = "Gemini Live connected"
                },
                onTextChunk = { chunk ->
                    liveReplyBuffer.append(chunk)
                    _liveZaraSubtitle.value = liveReplyBuffer.toString()
                },
                onAudioLevel = { level ->
                    _audioLevel.value = level
                },
                onSpeakingChanged = { speaking ->
                    _voiceState.value = if (speaking) VoiceState.SPEAKING else VoiceState.LISTENING
                },
                onError = { err ->
                    isLiveSessionActive = false
                    _voiceState.value = VoiceState.IDLE
                    _statusBanner.value = "Live mode unavailable ($err). Using Android Voice."
                },
                onClosed = {
                    isLiveSessionActive = false
                    if (_voiceState.value != VoiceState.IDLE) {
                        _voiceState.value = VoiceState.IDLE
                    }
                    _audioLevel.value = 0f
                }
            )
            liveClient = client
            client.setMuted(_isMuted.value)
            val liveModel = GeminiModelOption.FLASH_2_0_LIVE.modelId
            client.start(apiKey, liveModel, sysPrompt)
        }
    }

    fun toggleMute() {
        val next = !_isMuted.value
        _isMuted.value = next
        liveClient?.setMuted(next)
        if (next && _voiceState.value == VoiceState.LISTENING && !isLiveSessionActive) {
            voiceManager.stopListening()
        }
    }

    fun stopInteraction() {
        liveClient?.stop()
        liveClient = null
        isLiveSessionActive = false
        voiceManager.stopListening()
        voiceManager.stopSpeaking()
        _audioLevel.value = 0f
        _voiceState.value = VoiceState.IDLE
    }

    fun sendTextMessage(text: String) {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return
        if (isLiveSessionActive && liveClient != null) {
            _liveUserSubtitle.value = cleaned
            liveReplyBuffer.clear()
            liveClient?.sendTextPrompt(cleaned)
            return
        }
        handleUserMessage(cleaned)
    }

    fun triggerScreenRead() {
        handleUserMessage("read screen")
    }

    fun quickOpenApp(appName: String) {
        handleUserMessage("open $appName")
    }

    private fun handleUserMessage(input: String) {
        val text = input.trim()
        if (text.isEmpty()) return

        _liveUserSubtitle.value = text
        _statusBanner.value = null

        // Check phone automation commands first
        if (_preferences.value.automationEnabled) {
            when (val outcome = PhoneAutomationManager.parseAndHandleCommand(getApplication(), text)) {
                is AutomationOutcome.Completed -> {
                    respondLocally(text, outcome.speechReply)
                    return
                }
                is AutomationOutcome.OpenCodeMode -> {
                    _codeLanguage.value = outcome.language
                    _codePrompt.value = outcome.initialPrompt
                    _pendingCodePrompt.value = outcome.initialPrompt to outcome.language
                    respondLocally(text, "Opening Code Mode for ${outcome.language.label}.")
                    return
                }
                is AutomationOutcome.ReadScreenResult -> {
                    if (_preferences.value.screenReadAutoSummary && prefs.getApiKey().isNotEmpty() && _isOnline.value) {
                        val prompt = "Summarize what is visible on the user's phone screen right now in 2-4 crisp sentences:\n\n${outcome.screenText.take(3500)}"
                        queryGemini(displayUserText = text, modelPrompt = prompt)
                    } else {
                        val preview = outcome.screenText.lineSequence().take(8).joinToString(" | ")
                        respondLocally(text, "On screen: $preview")
                    }
                    return
                }
                AutomationOutcome.NotHandled -> Unit
            }
        }

        queryGemini(displayUserText = text, modelPrompt = text)
    }

    private fun respondLocally(userText: String, reply: String) {
        _liveZaraSubtitle.value = reply
        if (_preferences.value.autoSpeakReplies && !_isMuted.value) {
            voiceManager.speak(reply)
        }
        viewModelScope.launch {
            val threadId = ensureThread(userText)
            dao.insertMessage(ChatMessageEntity(threadId = threadId, role = "user", content = userText))
            dao.insertMessage(ChatMessageEntity(threadId = threadId, role = "assistant", content = reply))
            dao.touchThread(threadId, System.currentTimeMillis())
        }
    }

    private fun queryGemini(displayUserText: String, modelPrompt: String) {
        val apiKey = prefs.getApiKey()
        if (apiKey.isEmpty()) {
            val msg = "Please add your Gemini API key in Settings so I can reply intelligently."
            _liveZaraSubtitle.value = msg
            _voiceState.value = VoiceState.ERROR
            _statusBanner.value = msg
            return
        }
        if (!_isOnline.value) {
            val msg = "You appear to be offline. Connect to the internet to query Gemini."
            _liveZaraSubtitle.value = msg
            _voiceState.value = VoiceState.ERROR
            return
        }

        _voiceState.value = VoiceState.THINKING
        viewModelScope.launch {
            val threadId = ensureThread(displayUserText)
            val history = dao.getRecentMessages(threadId, 12).reversed()
            dao.insertMessage(ChatMessageEntity(threadId = threadId, role = "user", content = displayUserText))

            val systemPrompt = buildSystemInstruction()
            val modelId = if (_preferences.value.model.isLiveModel) {
                GeminiModelOption.FLASH_2_0.modelId
            } else {
                _preferences.value.model.modelId
            }

            val result = apiClient.generateReply(
                apiKey = apiKey,
                modelId = modelId,
                systemInstruction = systemPrompt,
                history = history,
                userPrompt = modelPrompt
            )

            result.onSuccess { reply ->
                _liveZaraSubtitle.value = reply
                dao.insertMessage(ChatMessageEntity(threadId = threadId, role = "assistant", content = reply))
                dao.touchThread(threadId, System.currentTimeMillis())
                if (_preferences.value.autoSpeakReplies && !_isMuted.value) {
                    voiceManager.speak(reply)
                } else {
                    _voiceState.value = VoiceState.IDLE
                }
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Could not get a response from Gemini."
                _liveZaraSubtitle.value = msg
                _voiceState.value = VoiceState.ERROR
                _statusBanner.value = msg
            }
        }
    }

    private suspend fun buildSystemInstruction(): String {
        val p = _preferences.value
        val notes = dao.getMemoryNotes()
        val memoryBlock = if (notes.isEmpty()) {
            ""
        } else {
            "\nSaved user memory:\n" + notes.joinToString("\n") { "- ${it.noteKey}: ${it.noteValue}" }
        }
        val nameBlock = if (p.userName.isNotBlank()) "\nThe user's name is ${p.userName}." else ""
        val wakeBlock = if (p.customWakeInstructions.isNotBlank()) "\nCustom user instructions: ${p.customWakeInstructions}" else ""

        return """
            You are Zara AI, a sleek, highly intelligent, natural voice assistant created by Musarof Hussain.
            Personality mode: ${p.personality.label}. ${p.personality.systemDirective}
            Language requirement: ${p.language.promptInstruction}
            Do not use emojis in responses. Keep voice answers crisp, clear, and conversational.$nameBlock$wakeBlock$memoryBlock
        """.trimIndent()
    }

    private suspend fun ensureThread(firstUserMessage: String): Long {
        val current = _currentThreadId.value
        if (current > 0L) return current
        val title = firstUserMessage.take(44).trim().ifBlank { "New Conversation" }
        val id = dao.insertThread(
            ChatThreadEntity(
                title = title,
                personality = _preferences.value.personality.label
            )
        )
        _currentThreadId.value = id
        return id
    }

    fun startNewChat() {
        _currentThreadId.value = 0L
        _liveUserSubtitle.value = ""
        _liveZaraSubtitle.value = "Started a fresh conversation. How can I help?"
        _voiceState.value = VoiceState.IDLE
    }

    fun loadThread(threadId: Long) {
        _currentThreadId.value = threadId
        viewModelScope.launch {
            val recent = dao.getRecentMessages(threadId, 2).reversed()
            val userMsg = recent.lastOrNull { it.role == "user" }?.content.orEmpty()
            val aiMsg = recent.lastOrNull { it.role == "assistant" }?.content.orEmpty()
            _liveUserSubtitle.value = userMsg
            _liveZaraSubtitle.value = aiMsg.ifBlank { "Loaded conversation." }
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun deleteThread(threadId: Long) {
        viewModelScope.launch {
            dao.deleteThread(threadId)
            if (_currentThreadId.value == threadId) {
                startNewChat()
            }
        }
    }

    fun clearAllThreads() {
        viewModelScope.launch {
            dao.deleteAllThreads()
            startNewChat()
        }
    }

    // Code Mode
    fun setCodeLanguage(lang: CodeLanguage) {
        _codeLanguage.value = lang
    }

    fun setCodePrompt(prompt: String) {
        _codePrompt.value = prompt
    }

    fun generateCodeSnippet() {
        val prompt = _codePrompt.value.trim()
        if (prompt.isEmpty()) {
            _codeStatusMessage.value = "Describe what you want to build first."
            return
        }
        val apiKey = prefs.getApiKey()
        if (apiKey.isEmpty()) {
            _codeStatusMessage.value = "Add your Gemini API key in Settings first."
            return
        }

        _isGeneratingCode.value = true
        _codeStatusMessage.value = null
        viewModelScope.launch {
            val result = apiClient.generateCode(
                apiKey = apiKey,
                modelId = _preferences.value.model.modelId,
                language = _codeLanguage.value,
                prompt = prompt
            )
            _isGeneratingCode.value = false
            result.onSuccess { code ->
                _generatedCode.value = code
                _codeStatusMessage.value = "Generated ${_codeLanguage.value.label} snippet."
                val threadId = ensureThread("Code: ${prompt.take(32)}")
                dao.insertMessage(ChatMessageEntity(threadId = threadId, role = "user", content = prompt))
                dao.insertMessage(
                    ChatMessageEntity(
                        threadId = threadId,
                        role = "assistant",
                        content = code,
                        codeLanguage = _codeLanguage.value.label
                    )
                )
            }.onFailure { err ->
                _codeStatusMessage.value = err.localizedMessage ?: "Code generation failed."
            }
        }
    }

    fun clearCodeStatus() {
        _codeStatusMessage.value = null
    }

    fun setCodeStatus(msg: String) {
        _codeStatusMessage.value = msg
    }

    // Settings & Memory
    fun saveApiKey(rawKey: String) {
        prefs.saveApiKey(rawKey)
        _hasApiKey.value = prefs.getApiKey().isNotEmpty()
        _maskedApiKey.value = prefs.getMaskedApiKey()
        _connectionTestState.value = ConnectionTestState.Idle
    }

    fun clearApiKey() {
        prefs.clearApiKey()
        _hasApiKey.value = false
        _maskedApiKey.value = ""
        _connectionTestState.value = ConnectionTestState.Idle
    }

    fun testGeminiConnection(overrideKey: String? = null) {
        val key = overrideKey?.trim()?.takeIf { it.isNotEmpty() } ?: prefs.getApiKey()
        _connectionTestState.value = ConnectionTestState.Testing
        viewModelScope.launch {
            val result = apiClient.testConnection(key, _preferences.value.model.modelId)
            _connectionTestState.value = result.fold(
                onSuccess = { ConnectionTestState.Success(it) },
                onFailure = { ConnectionTestState.Failure(it.localizedMessage ?: "Connection failed") }
            )
        }
    }

    fun updatePreferences(transform: (UserPreferences) -> UserPreferences) {
        val updated = transform(_preferences.value)
        _preferences.value = updated
        prefs.savePreferences(updated)
        voiceManager.applyTtsConfig(updated.language, updated.ttsPitch, updated.ttsSpeed)
    }

    fun testLocalVoice() {
        val p = _preferences.value
        val sample = when (p.language) {
            LanguageOption.HINDI -> "Namaste, main Zara AI hoon. Aapki madad ke liye taiyaar hoon."
            LanguageOption.HINGLISH -> "Hey! Main Zara AI hoon, aapki voice assistant. Ready to help."
            LanguageOption.BENGALI -> "Ami Zara AI. Apnake sahajyo korte prostut achi."
            LanguageOption.ENGLISH -> "Hello, I am Zara AI. Your voice assistant is online and ready."
        }
        voiceManager.speak(sample)
    }

    fun addMemoryNote(key: String, value: String) {
        val k = key.trim()
        val v = value.trim()
        if (k.isEmpty() || v.isEmpty()) return
        viewModelScope.launch {
            dao.upsertMemoryNote(MemoryNoteEntity(noteKey = k, noteValue = v))
        }
    }

    fun deleteMemoryNote(id: Long) {
        viewModelScope.launch {
            dao.deleteMemoryNote(id)
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopInteraction()
        voiceManager.release()
        try {
            connectivityManager?.unregisterNetworkCallback(networkCallback)
        } catch (_: Exception) {
        }
    }
}
