package com.zaraai.assistant.ui.viewmodel

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zaraai.assistant.ZaraApplication
import com.zaraai.assistant.automation.PhoneAutomationManager
import com.zaraai.assistant.data.local.ChatMessageEntity
import com.zaraai.assistant.data.local.ChatThreadEntity
import com.zaraai.assistant.data.local.MemoryNoteEntity
import com.zaraai.assistant.data.remote.GeminiLiveClient
import com.zaraai.assistant.domain.model.AutomationOutcome
import com.zaraai.assistant.domain.model.AvailableGeminiModel
import com.zaraai.assistant.domain.model.CodeLanguage
import com.zaraai.assistant.domain.model.ConnectionTestState
import com.zaraai.assistant.domain.model.FetchModelsState
import com.zaraai.assistant.domain.model.GeminiModelOption
import com.zaraai.assistant.domain.model.LanguageOption
import com.zaraai.assistant.domain.model.PersonalityMode
import com.zaraai.assistant.domain.model.UserPreferences
import com.zaraai.assistant.domain.model.VoiceEngineMode
import com.zaraai.assistant.domain.model.VoiceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as ZaraApplication
    private val securePrefs = app.securePrefs
    private val dao = app.database.zaraDao()
    private val geminiApi = app.geminiApiClient

    private val connectivityManager =
        application.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var ttsReady = false
    private var geminiLiveClient: GeminiLiveClient? = null
    private var liveSessionActive = false

    private val _preferences = MutableStateFlow(securePrefs.loadPreferences())
    val preferences: StateFlow<UserPreferences> = _preferences.asStateFlow()

    private val _apiKeyInput = MutableStateFlow(securePrefs.getApiKey())
    val apiKeyInput: StateFlow<String> = _apiKeyInput.asStateFlow()

    private val _hasApiKey = MutableStateFlow(securePrefs.getApiKey().isNotBlank())
    val hasApiKey: StateFlow<Boolean> = _hasApiKey.asStateFlow()

    private val _maskedApiKey = MutableStateFlow(securePrefs.getMaskedApiKey())
    val maskedApiKey: StateFlow<String> = _maskedApiKey.asStateFlow()

    private val _fetchedModels = MutableStateFlow(securePrefs.loadFetchedModels())
    val fetchedModels: StateFlow<List<AvailableGeminiModel>> = _fetchedModels.asStateFlow()

    private val _fetchModelsState = MutableStateFlow<FetchModelsState>(FetchModelsState.Idle)
    val fetchModelsState: StateFlow<FetchModelsState> = _fetchModelsState.asStateFlow()

    private val _connectionTestState = MutableStateFlow<ConnectionTestState>(ConnectionTestState.Idle)
    val connectionTestState: StateFlow<ConnectionTestState> = _connectionTestState.asStateFlow()

    private val _activeModelId = MutableStateFlow(_preferences.value.selectedModelId)
    val activeModelId: StateFlow<String> = _activeModelId.asStateFlow()

    private val _activeModelBadge = MutableStateFlow(
        GeminiModelOption.shortBadgeForId(
            _preferences.value.selectedModelId,
            _preferences.value.selectedModelName
        )
    )
    val activeModelBadge: StateFlow<String> = _activeModelBadge.asStateFlow()

    private val _lastFallbackNote = MutableStateFlow<String?>(null)
    val lastFallbackNote: StateFlow<String?> = _lastFallbackNote.asStateFlow()

    private val _isOnline = MutableStateFlow(checkNetworkOnline())
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val _voiceState = MutableStateFlow(VoiceState.IDLE)
    val voiceState: StateFlow<VoiceState> = _voiceState.asStateFlow()

    private val _audioLevel = MutableStateFlow(0f)
    val audioLevel: StateFlow<Float> = _audioLevel.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    private val _currentTranscript = MutableStateFlow("")
    val currentTranscript: StateFlow<String> = _currentTranscript.asStateFlow()

    private val _lastReply = MutableStateFlow(
        "Hello! I'm Zara. Tap the orb or type below to start."
    )
    val lastReply: StateFlow<String> = _lastReply.asStateFlow()

    private val _textInput = MutableStateFlow("")
    val textInput: StateFlow<String> = _textInput.asStateFlow()

    private val _activeThreadId = MutableStateFlow<Long?>(null)
    val activeThreadId: StateFlow<Long?> = _activeThreadId.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val allThreads: StateFlow<List<ChatThreadEntity>> = _searchQuery
        .flatMapLatest { query ->
            if (query.isBlank()) dao.observeAllThreads() else dao.searchThreads(query.trim())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val memoryNotes: StateFlow<List<MemoryNoteEntity>> = dao.observeMemoryNotes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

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

    private val _pendingCodePrompt = MutableStateFlow<String?>(null)
    val pendingCodePrompt: StateFlow<String?> = _pendingCodePrompt.asStateFlow()

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            _isOnline.value = true
        }

        override fun onLost(network: Network) {
            _isOnline.value = checkNetworkOnline()
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            _isOnline.value = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }
    }

    init {
        registerNetworkCallback()
        initTextToSpeech()
    }

    private fun checkNetworkOnline(): Boolean {
        val network = connectivityManager.activeNetwork ?: return false
        val caps = connectivityManager.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun registerNetworkCallback() {
        try {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            connectivityManager.registerNetworkCallback(request, networkCallback)
        } catch (_: Exception) {
            _isOnline.value = checkNetworkOnline()
        }
    }

    private fun initTextToSpeech() {
        textToSpeech = TextToSpeech(getApplication()) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) {
                applyTtsSettings()
                textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _voiceState.value = VoiceState.SPEAKING
                    }

                    override fun onDone(utteranceId: String?) {
                        if (_voiceState.value == VoiceState.SPEAKING) {
                            _voiceState.value = VoiceState.IDLE
                            _audioLevel.value = 0f
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        if (_voiceState.value == VoiceState.SPEAKING) {
                            _voiceState.value = VoiceState.IDLE
                            _audioLevel.value = 0f
                        }
                    }
                })
            }
        }
    }

    private fun applyTtsSettings() {
        val prefs = _preferences.value
        textToSpeech?.apply {
            setPitch(prefs.ttsPitch)
            setSpeechRate(prefs.ttsSpeed)
            val locale = Locale.forLanguageTag(prefs.language.localeTag)
            val res = setLanguage(locale)
            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                setLanguage(Locale.US)
            }
        }
    }

    private fun updateActiveModelDisplay(modelId: String, displayName: String? = null) {
        val cleanId = GeminiModelOption.normalizeId(modelId)
            .ifEmpty { GeminiModelOption.DEFAULT_MODEL_ID }
        val resolvedName = displayName
            ?: _fetchedModels.value.firstOrNull { it.modelId.equals(cleanId, ignoreCase = true) }?.displayName
            ?: GeminiModelOption.findExactById(cleanId)?.displayName
        _activeModelId.value = cleanId
        _activeModelBadge.value = GeminiModelOption.shortBadgeForId(cleanId, resolvedName)
    }

    fun clearFallbackNote() {
        _lastFallbackNote.value = null
    }

    // region API Key & Model Settings

    fun updateApiKeyInput(value: String) {
        _apiKeyInput.value = value
        if (_connectionTestState.value !is ConnectionTestState.Idle) {
            _connectionTestState.value = ConnectionTestState.Idle
        }
    }

    fun saveApiKey() {
        val trimmed = _apiKeyInput.value.trim()
        if (trimmed.isEmpty()) {
            _connectionTestState.value = ConnectionTestState.Error(
                "API key is empty. Please paste your Gemini API key before saving."
            )
            return
        }
        securePrefs.saveApiKey(trimmed)
        _apiKeyInput.value = trimmed
        _hasApiKey.value = true
        _maskedApiKey.value = securePrefs.getMaskedApiKey()
        _connectionTestState.value = ConnectionTestState.Idle
    }

    fun clearApiKey() {
        securePrefs.clearApiKey()
        _apiKeyInput.value = ""
        _hasApiKey.value = false
        _maskedApiKey.value = ""
        _connectionTestState.value = ConnectionTestState.Idle
        _fetchModelsState.value = FetchModelsState.Idle
    }

    private fun effectiveApiKey(): String {
        val typed = _apiKeyInput.value.trim()
        return if (typed.isNotEmpty()) typed else securePrefs.getApiKey()
    }

    fun selectModel(modelId: String, displayName: String? = null) {
        val cleanId = GeminiModelOption.normalizeId(modelId)
            .ifEmpty { GeminiModelOption.DEFAULT_MODEL_ID }
        val resolvedName = displayName?.takeIf { it.isNotBlank() }
            ?: _fetchedModels.value.firstOrNull { it.modelId.equals(cleanId, ignoreCase = true) }?.displayName
            ?: GeminiModelOption.findExactById(cleanId)?.displayName
            ?: cleanId
        updatePrefs { it.copy(selectedModelId = cleanId, selectedModelName = resolvedName) }
        updateActiveModelDisplay(cleanId, resolvedName)
        _lastFallbackNote.value = null
        _connectionTestState.value = ConnectionTestState.Idle
    }

    fun setAutoFallbackEnabled(enabled: Boolean) {
        updatePrefs { it.copy(autoFallbackEnabled = enabled) }
        if (!enabled) {
            _lastFallbackNote.value = null
        }
    }

    fun fetchAvailableModels() {
        val apiKey = effectiveApiKey()
        if (apiKey.isEmpty()) {
            _fetchModelsState.value = FetchModelsState.Error(
                "API key is empty. Enter your Gemini API key first to fetch available models."
            )
            return
        }
        // Keep unsaved typed key synchronized if user taps fetch right after pasting
        if (_apiKeyInput.value.trim().isNotEmpty() && _apiKeyInput.value.trim() != securePrefs.getApiKey()) {
            securePrefs.saveApiKey(apiKey)
            _hasApiKey.value = true
            _maskedApiKey.value = securePrefs.getMaskedApiKey()
        }

        _fetchModelsState.value = FetchModelsState.Loading
        viewModelScope.launch {
            val result = geminiApi.fetchAvailableModels(apiKey)
            result.onSuccess { models ->
                _fetchedModels.value = models
                securePrefs.saveFetchedModels(models)
                _fetchModelsState.value = FetchModelsState.Success(
                    count = models.size,
                    message = "Found ${models.size} models supporting generateContent. Tap any model below to select it."
                )
            }.onFailure { err ->
                _fetchModelsState.value = FetchModelsState.Error(
                    err.localizedMessage ?: "Could not fetch available models."
                )
            }
        }
    }

    fun testConnection() {
        val apiKey = effectiveApiKey()
        if (apiKey.isEmpty()) {
            _connectionTestState.value = ConnectionTestState.Error(
                "API key is empty. Please enter your Gemini API key first."
            )
            return
        }
        // Ensure typed key is saved before testing so Settings and Home Screen stay synced
        if (_apiKeyInput.value.trim().isNotEmpty() && _apiKeyInput.value.trim() != securePrefs.getApiKey()) {
            securePrefs.saveApiKey(apiKey)
            _hasApiKey.value = true
            _maskedApiKey.value = securePrefs.getMaskedApiKey()
        }

        val prefs = _preferences.value
        val targetModelId = prefs.selectedModelId
        _connectionTestState.value = ConnectionTestState.Testing

        viewModelScope.launch {
            val result = geminiApi.testConnection(
                apiKey = apiKey,
                modelId = targetModelId,
                fetchedModels = _fetchedModels.value,
                autoFallbackEnabled = prefs.autoFallbackEnabled
            )
            result.onSuccess { gen ->
                updateActiveModelDisplay(gen.modelUsed)
                if (gen.fallbackOccurred) {
                    _lastFallbackNote.value = gen.fallbackNote
                    _connectionTestState.value = ConnectionTestState.Success(
                        message = "Selected '${gen.requestedModel}' failed, auto-fallback connected via '${gen.modelUsed}' (v1beta generateContent).",
                        modelUsed = gen.modelUsed,
                        fallbackUsed = true
                    )
                } else {
                    _lastFallbackNote.value = null
                    _connectionTestState.value = ConnectionTestState.Success(
                        message = "Connected to '${gen.modelUsed}' via v1beta/models/${gen.modelUsed}:generateContent.",
                        modelUsed = gen.modelUsed,
                        fallbackUsed = false
                    )
                }
            }.onFailure { err ->
                _connectionTestState.value = ConnectionTestState.Error(
                    err.localizedMessage ?: "Connection test failed."
                )
            }
        }
    }

    // endregion

    // region Preferences

    private fun updatePrefs(transform: (UserPreferences) -> UserPreferences) {
        val updated = transform(_preferences.value)
        _preferences.value = updated
        securePrefs.savePreferences(updated)
        applyTtsSettings()
    }

    fun updatePersonality(mode: PersonalityMode) = updatePrefs { it.copy(personality = mode) }
    fun updateLanguage(language: LanguageOption) = updatePrefs { it.copy(language = language) }
    fun updateVoiceEngine(engine: VoiceEngineMode) = updatePrefs { it.copy(voiceEngine = engine) }
    fun updateTtsPitch(pitch: Float) = updatePrefs { it.copy(ttsPitch = pitch.coerceIn(0.6f, 1.5f)) }
    fun updateTtsSpeed(speed: Float) = updatePrefs { it.copy(ttsSpeed = speed.coerceIn(0.6f, 1.6f)) }
    fun setAutomationEnabled(enabled: Boolean) = updatePrefs { it.copy(automationEnabled = enabled) }
    fun setAutoSpeakReplies(enabled: Boolean) = updatePrefs { it.copy(autoSpeakReplies = enabled) }
    fun setScreenReadAutoSummary(enabled: Boolean) = updatePrefs { it.copy(screenReadAutoSummary = enabled) }
    fun updateUserName(name: String) = updatePrefs { it.copy(userName = name) }
    fun updateCustomWakeInstructions(instructions: String) = updatePrefs {
        it.copy(customWakeInstructions = instructions)
    }

    // endregion

    // region Chat, Voice & Automation

    fun updateTextInput(value: String) {
        _textInput.value = value
    }

    fun sendTextMessage() {
        val message = _textInput.value.trim()
        if (message.isEmpty()) return
        _textInput.value = ""
        processUserPrompt(message)
    }

    fun toggleVoiceOrb() {
        if (_preferences.value.voiceEngine == VoiceEngineMode.GEMINI_LIVE) {
            if (liveSessionActive) {
                stopGeminiLive()
            } else {
                startGeminiLive()
            }
            return
        }

        when (_voiceState.value) {
            VoiceState.LISTENING -> stopListening()
            VoiceState.SPEAKING -> {
                textToSpeech?.stop()
                _voiceState.value = VoiceState.IDLE
                _audioLevel.value = 0f
            }
            else -> startListening()
        }
    }

    fun stopVoiceOrSpeech() {
        stopGeminiLive()
        stopListening()
        textToSpeech?.stop()
        _audioLevel.value = 0f
        _voiceState.value = VoiceState.IDLE
    }

    fun toggleMute() {
        val next = !_isMuted.value
        _isMuted.value = next
        geminiLiveClient?.setMuted(next)
        if (next) {
            textToSpeech?.stop()
            if (_voiceState.value == VoiceState.SPEAKING) {
                _voiceState.value = VoiceState.IDLE
            }
        }
    }

    fun triggerReadScreen() {
        val context = getApplication<Application>()
        when (val outcome = PhoneAutomationManager.readScreen(context)) {
            is AutomationOutcome.ScreenRead -> {
                if (_preferences.value.screenReadAutoSummary && effectiveApiKey().isNotEmpty()) {
                    processUserPrompt(
                        userInput = "Summarize what is currently on my screen briefly:\n${outcome.screenText.take(2500)}",
                        skipAutomationCheck = true,
                        displayTranscript = "Read screen"
                    )
                } else {
                    _currentTranscript.value = "Read screen"
                    _lastReply.value = outcome.screenText.take(700)
                    speakIfEnabled(_lastReply.value)
                }
            }
            is AutomationOutcome.Completed -> {
                _currentTranscript.value = "Read screen"
                _lastReply.value = outcome.message
                speakIfEnabled(outcome.message)
            }
            else -> Unit
        }
    }

    private fun startListening() {
        val context = getApplication<Application>()
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            _lastReply.value = "Microphone permission is required for voice commands."
            _voiceState.value = VoiceState.ERROR
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _lastReply.value = "Speech recognition is unavailable on this device. Use the text box below."
            _voiceState.value = VoiceState.ERROR
            return
        }

        viewModelScope.launch(Dispatchers.Main) {
            textToSpeech?.stop()
            if (speechRecognizer == null) {
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                    setRecognitionListener(object : RecognitionListener {
                        override fun onReadyForSpeech(params: Bundle?) {
                            _voiceState.value = VoiceState.LISTENING
                            _currentTranscript.value = ""
                        }

                        override fun onBeginningOfSpeech() {
                            _voiceState.value = VoiceState.LISTENING
                        }

                        override fun onRmsChanged(rmsdB: Float) {
                            _audioLevel.value = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                        }

                        override fun onBufferReceived(buffer: ByteArray?) = Unit

                        override fun onEndOfSpeech() {
                            _audioLevel.value = 0f
                        }

                        override fun onError(error: Int) {
                            _audioLevel.value = 0f
                            if (_voiceState.value == VoiceState.LISTENING) {
                                _voiceState.value = VoiceState.IDLE
                            }
                        }

                        override fun onResults(results: Bundle?) {
                            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            val spoken = matches?.firstOrNull()?.trim().orEmpty()
                            _audioLevel.value = 0f
                            if (spoken.isNotEmpty()) {
                                processUserPrompt(spoken)
                            } else {
                                _voiceState.value = VoiceState.IDLE
                            }
                        }

                        override fun onPartialResults(partialResults: Bundle?) {
                            val partial = partialResults
                                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                                ?.firstOrNull()
                                .orEmpty()
                            if (partial.isNotBlank()) {
                                _currentTranscript.value = partial
                            }
                        }

                        override fun onEvent(eventType: Int, params: Bundle?) = Unit
                    })
                }
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, _preferences.value.language.localeTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            }
            speechRecognizer?.startListening(intent)
            _voiceState.value = VoiceState.LISTENING
        }
    }

    private fun stopListening() {
        viewModelScope.launch(Dispatchers.Main) {
            try {
                speechRecognizer?.stopListening()
                speechRecognizer?.cancel()
            } catch (_: Exception) {
                // Ignore cancel exceptions if recognizer was idle
            }
            _audioLevel.value = 0f
            if (_voiceState.value == VoiceState.LISTENING) {
                _voiceState.value = VoiceState.IDLE
            }
        }
    }

    private fun startGeminiLive() {
        val apiKey = effectiveApiKey()
        if (apiKey.isEmpty()) {
            _lastReply.value = "Add your Gemini API key in Settings before starting Gemini Live."
            _voiceState.value = VoiceState.ERROR
            return
        }
        stopListening()
        textToSpeech?.stop()

        val liveModel = GeminiModelOption.FLASH_2_0_LIVE.modelId
        updateActiveModelDisplay(liveModel, GeminiModelOption.FLASH_2_0_LIVE.displayName)
        _voiceState.value = VoiceState.THINKING

        geminiLiveClient = GeminiLiveClient(
            onConnected = {
                liveSessionActive = true
                _voiceState.value = VoiceState.LISTENING
            },
            onTextChunk = { chunk ->
                if (chunk.isNotBlank()) {
                    _lastReply.value = chunk
                }
            },
            onAudioLevel = { level ->
                _audioLevel.value = level.coerceIn(0f, 1f)
            },
            onSpeakingChanged = { speaking ->
                if (liveSessionActive) {
                    _voiceState.value = if (speaking) VoiceState.SPEAKING else VoiceState.LISTENING
                }
            },
            onError = { err ->
                Log.w(TAG, "Gemini Live error: $err")
                liveSessionActive = false
                _lastReply.value = err
                _voiceState.value = VoiceState.ERROR
                _audioLevel.value = 0f
                updateActiveModelDisplay(_preferences.value.selectedModelId)
            },
            onClosed = {
                liveSessionActive = false
                _audioLevel.value = 0f
                if (_voiceState.value != VoiceState.ERROR) {
                    _voiceState.value = VoiceState.IDLE
                }
                updateActiveModelDisplay(_preferences.value.selectedModelId)
            }
        ).also {
            it.setMuted(_isMuted.value)
            it.start(apiKey, liveModel, buildSystemInstruction(emptyList()))
        }
    }

    private fun stopGeminiLive() {
        liveSessionActive = false
        geminiLiveClient?.stop()
        geminiLiveClient = null
        updateActiveModelDisplay(_preferences.value.selectedModelId)
    }

    private fun processUserPrompt(
        userInput: String,
        skipAutomationCheck: Boolean = false,
        displayTranscript: String? = null
    ) {
        _currentTranscript.value = displayTranscript ?: userInput
        val prefs = _preferences.value

        if (!skipAutomationCheck && prefs.automationEnabled) {
            when (val outcome = PhoneAutomationManager.parseAndHandleCommand(getApplication(), userInput)) {
                is AutomationOutcome.Completed -> {
                    _lastReply.value = outcome.message
                    _voiceState.value = VoiceState.IDLE
                    speakIfEnabled(outcome.message)
                    saveExchange(userInput, outcome.message)
                    return
                }
                is AutomationOutcome.ScreenRead -> {
                    if (prefs.screenReadAutoSummary && effectiveApiKey().isNotEmpty()) {
                        processUserPrompt(
                            userInput = "Briefly summarize the content on this phone screen:\n${outcome.screenText.take(2500)}",
                            skipAutomationCheck = true,
                            displayTranscript = userInput
                        )
                    } else {
                        val text = outcome.screenText.take(700)
                        _lastReply.value = text
                        _voiceState.value = VoiceState.IDLE
                        speakIfEnabled(text)
                        saveExchange(userInput, text)
                    }
                    return
                }
                is AutomationOutcome.CodeModeRequested -> {
                    _codeLanguage.value = outcome.language
                    _codePrompt.value = outcome.prompt
                    _pendingCodePrompt.value = outcome.prompt
                    _voiceState.value = VoiceState.IDLE
                    return
                }
                AutomationOutcome.NotHandled -> Unit
            }
        }

        val apiKey = effectiveApiKey()
        if (apiKey.isEmpty()) {
            val msg = "No Gemini API key configured. Open Settings > Gemini API & Model to add your key."
            _lastReply.value = msg
            _voiceState.value = VoiceState.ERROR
            return
        }

        _voiceState.value = VoiceState.THINKING

        viewModelScope.launch {
            val threadId = ensureThreadId(displayTranscript ?: userInput)
            val history = dao.getRecentMessages(threadId, 12).reversed()
            val memories = dao.getMemoryNotes()
            val systemInstruction = buildSystemInstruction(memories)

            dao.insertMessage(
                ChatMessageEntity(
                    threadId = threadId,
                    role = "user",
                    content = displayTranscript ?: userInput
                )
            )
            dao.touchThread(threadId, System.currentTimeMillis())

            val result = geminiApi.generateReply(
                apiKey = apiKey,
                modelId = prefs.selectedModelId,
                systemInstruction = systemInstruction,
                history = history,
                userPrompt = userInput,
                fetchedModels = _fetchedModels.value,
                autoFallbackEnabled = prefs.autoFallbackEnabled
            )

            result.onSuccess { gen ->
                updateActiveModelDisplay(gen.modelUsed)
                _lastFallbackNote.value = if (gen.fallbackOccurred) gen.fallbackNote else null
                _lastReply.value = gen.text
                dao.insertMessage(
                    ChatMessageEntity(
                        threadId = threadId,
                        role = "assistant",
                        content = gen.text
                    )
                )
                dao.touchThread(threadId, System.currentTimeMillis())
                _voiceState.value = VoiceState.IDLE
                speakIfEnabled(gen.text)
            }.onFailure { err ->
                val errorText = err.localizedMessage ?: "Could not reach Gemini right now."
                Log.w(TAG, "Prompt failed: $errorText")
                _lastReply.value = errorText
                _voiceState.value = VoiceState.ERROR
            }
        }
    }

    private fun saveExchange(userText: String, replyText: String) {
        viewModelScope.launch {
            val threadId = ensureThreadId(userText)
            dao.insertMessage(
                ChatMessageEntity(threadId = threadId, role = "user", content = userText)
            )
            dao.insertMessage(
                ChatMessageEntity(threadId = threadId, role = "assistant", content = replyText)
            )
            dao.touchThread(threadId, System.currentTimeMillis())
        }
    }

    private suspend fun ensureThreadId(firstMessage: String): Long {
        _activeThreadId.value?.let { return it }
        val title = firstMessage.trim().take(42).ifBlank { "New Conversation" }
        val id = dao.insertThread(
            ChatThreadEntity(
                title = title,
                personality = _preferences.value.personality.label
            )
        )
        _activeThreadId.value = id
        return id
    }

    private fun buildSystemInstruction(memories: List<MemoryNoteEntity>): String {
        val prefs = _preferences.value
        return buildString {
            append("You are Zara, a helpful futuristic AI assistant created by Musarof Hussain. ")
            append(prefs.personality.systemDirective)
            append(" ")
            append(prefs.language.promptInstruction)
            if (prefs.userName.isNotBlank()) {
                append(" The user's name is ${prefs.userName.trim()}.")
            }
            if (prefs.customWakeInstructions.isNotBlank()) {
                append(" Custom instructions: ${prefs.customWakeInstructions.trim()}")
            }
            if (memories.isNotEmpty()) {
                append(" Remember these user facts: ")
                append(memories.take(10).joinToString("; ") { "${it.noteKey}: ${it.noteValue}" })
                append(".")
            }
        }
    }

    private fun speakIfEnabled(text: String) {
        if (!_preferences.value.autoSpeakReplies || _isMuted.value || !ttsReady) return
        val cleanText = text.replace(Regex("[*_`#]"), "").trim().take(800)
        if (cleanText.isEmpty()) return
        textToSpeech?.speak(
            cleanText,
            TextToSpeech.QUEUE_FLUSH,
            null,
            "zara_reply_${System.currentTimeMillis()}"
        )
    }

    // endregion

    // region Code Mode

    fun selectCodeLanguage(language: CodeLanguage) {
        _codeLanguage.value = language
        _codeStatusMessage.value = null
    }

    fun updateCodePrompt(prompt: String) {
        _codePrompt.value = prompt
    }

    fun setCodeStatusMessage(message: String?) {
        _codeStatusMessage.value = message
    }

    fun consumePendingCodePrompt() {
        _pendingCodePrompt.value = null
    }

    fun generateCode() {
        val prompt = _codePrompt.value.trim()
        if (prompt.isEmpty()) {
            _codeStatusMessage.value = "Enter what you want to build first."
            return
        }
        val apiKey = effectiveApiKey()
        if (apiKey.isEmpty()) {
            _codeStatusMessage.value = "Add your Gemini API key in Settings first."
            return
        }
        val prefs = _preferences.value
        _isGeneratingCode.value = true
        _codeStatusMessage.value = null

        viewModelScope.launch {
            val result = geminiApi.generateCode(
                apiKey = apiKey,
                modelId = prefs.selectedModelId,
                language = _codeLanguage.value,
                prompt = prompt,
                fetchedModels = _fetchedModels.value,
                autoFallbackEnabled = prefs.autoFallbackEnabled
            )
            _isGeneratingCode.value = false
            result.onSuccess { gen ->
                _generatedCode.value = gen.text
                updateActiveModelDisplay(gen.modelUsed)
                _lastFallbackNote.value = if (gen.fallbackOccurred) gen.fallbackNote else null
                _codeStatusMessage.value = if (gen.fallbackOccurred) {
                    "Generated using fallback model: ${gen.modelUsed}"
                } else {
                    "Generated using ${gen.modelUsed}"
                }
            }.onFailure { err ->
                _codeStatusMessage.value = err.localizedMessage ?: "Code generation failed."
            }
        }
    }

    // endregion

    // region History & Memory

    fun startNewThread() {
        _activeThreadId.value = null
        _currentTranscript.value = ""
        _lastReply.value = "New chat started. How can I help?"
        _voiceState.value = VoiceState.IDLE
    }

    fun loadThread(threadId: Long) {
        _activeThreadId.value = threadId
        viewModelScope.launch {
            val messages = dao.getRecentMessages(threadId, 2).reversed()
            val lastUser = messages.lastOrNull { it.role == "user" }?.content.orEmpty()
            val lastAssistant = messages.lastOrNull { it.role == "assistant" }?.content.orEmpty()
            if (lastUser.isNotBlank()) _currentTranscript.value = lastUser
            if (lastAssistant.isNotBlank()) _lastReply.value = lastAssistant
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun deleteThread(threadId: Long) {
        viewModelScope.launch {
            dao.deleteThread(threadId)
            if (_activeThreadId.value == threadId) {
                startNewThread()
            }
        }
    }

    fun deleteAllThreads() {
        viewModelScope.launch {
            dao.deleteAllThreads()
            startNewThread()
        }
    }

    fun addMemoryNote(key: String, value: String) {
        val cleanKey = key.trim()
        val cleanValue = value.trim()
        if (cleanKey.isEmpty() || cleanValue.isEmpty()) return
        viewModelScope.launch {
            dao.upsertMemoryNote(
                MemoryNoteEntity(
                    noteKey = cleanKey,
                    noteValue = cleanValue,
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

    // endregion

    override fun onCleared() {
        super.onCleared()
        try {
            connectivityManager.unregisterNetworkCallback(networkCallback)
        } catch (_: Exception) {
        }
        stopGeminiLive()
        speechRecognizer?.destroy()
        speechRecognizer = null
        textToSpeech?.stop()
        textToSpeech?.shutdown()
        textToSpeech = null
    }

    companion object {
        private const val TAG = "ZaraViewModel"
    }
}
