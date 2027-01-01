package com.zaraai.assistant.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.zaraai.assistant.domain.model.LanguageOption
import java.util.Locale
import java.util.UUID

class VoiceEngineManager(
    private val context: Context,
    private val onPartialSpeech: (String) -> Unit,
    private val onFinalSpeech: (String) -> Unit,
    private val onRmsLevel: (Float) -> Unit,
    private val onSpeakingChanged: (Boolean) -> Unit,
    private val onListeningChanged: (Boolean) -> Unit,
    private val onError: (String) -> Unit
) : TextToSpeech.OnInitListener {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = TextToSpeech(context.applicationContext, this)
    private var ttsReady = false
    private var currentLanguage: LanguageOption = LanguageOption.ENGLISH
    private var currentPitch: Float = 1.05f
    private var currentSpeed: Float = 1.0f

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            ttsReady = true
            applyTtsConfig(currentLanguage, currentPitch, currentSpeed)
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    mainHandler.post { onSpeakingChanged(true) }
                }

                override fun onDone(utteranceId: String?) {
                    mainHandler.post {
                        onSpeakingChanged(false)
                        onRmsLevel(0f)
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    mainHandler.post {
                        onSpeakingChanged(false)
                        onRmsLevel(0f)
                    }
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    mainHandler.post {
                        onSpeakingChanged(false)
                        onRmsLevel(0f)
                    }
                }
            })
        }
    }

    fun applyTtsConfig(language: LanguageOption, pitch: Float, speed: Float) {
        currentLanguage = language
        currentPitch = pitch.coerceIn(0.6f, 1.5f)
        currentSpeed = speed.coerceIn(0.6f, 1.6f)

        val engine = tts ?: return
        if (!ttsReady) return

        val locale = Locale.forLanguageTag(language.localeTag)
        val langResult = engine.setLanguage(locale)
        if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.setLanguage(Locale.US)
        }
        selectPreferredFemaleVoice(engine, locale)
        engine.setPitch(currentPitch)
        engine.setSpeechRate(currentSpeed)
    }

    private fun selectPreferredFemaleVoice(engine: TextToSpeech, targetLocale: Locale) {
        try {
            val voices = engine.voices ?: return
            val matching = voices.filter { voice ->
                val matchesLang = voice.locale.language.equals(targetLocale.language, ignoreCase = true)
                val notNetworkOnly = !voice.isNetworkConnectionRequired
                matchesLang && notNetworkOnly
            }
            val preferred = matching.firstOrNull { voice ->
                val name = voice.name.lowercase(Locale.ROOT)
                name.contains("female") || name.contains("sfg") || name.contains("iog") ||
                    name.contains("en-us-x-sfg") || name.contains("hi-in-x-hia") ||
                    name.contains("bn-in-x-bna") || name.contains("tpd")
            } ?: matching.firstOrNull()
            if (preferred != null) {
                engine.voice = preferred
            }
        } catch (_: Exception) {
        }
    }

    fun startListening(language: LanguageOption) {
        mainHandler.post {
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                onError("Speech recognition service is unavailable on this device.")
                return@post
            }
            stopSpeaking()
            destroyRecognizer()

            val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            speechRecognizer = recognizer
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    onListeningChanged(true)
                }

                override fun onBeginningOfSpeech() {
                    onListeningChanged(true)
                }

                override fun onRmsChanged(rmsdB: Float) {
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    onRmsLevel(normalized)
                }

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    onListeningChanged(false)
                    onRmsLevel(0f)
                }

                override fun onError(error: Int) {
                    onListeningChanged(false)
                    onRmsLevel(0f)
                    val message = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error"
                        SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Tap to speak again."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected."
                        SpeechRecognizer.ERROR_NETWORK -> "Network error during speech recognition."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
                        else -> "Voice input paused."
                    }
                    if (error != SpeechRecognizer.ERROR_CLIENT) {
                        onError(message)
                    }
                }

                override fun onResults(results: Bundle?) {
                    onListeningChanged(false)
                    onRmsLevel(0f)
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = matches?.firstOrNull()?.trim().orEmpty()
                    if (text.isNotEmpty()) {
                        onFinalSpeech(text)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = matches?.firstOrNull()?.trim().orEmpty()
                    if (text.isNotEmpty()) {
                        onPartialSpeech(text)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.localeTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            }
            try {
                recognizer.startListening(intent)
            } catch (e: Exception) {
                onListeningChanged(false)
                onError(e.localizedMessage ?: "Could not start listening.")
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            try {
                speechRecognizer?.stopListening()
                speechRecognizer?.cancel()
            } catch (_: Exception) {
            }
            destroyRecognizer()
            onListeningChanged(false)
            onRmsLevel(0f)
        }
    }

    fun speak(text: String) {
        mainHandler.post {
            val cleanText = text
                .replace(Regex("```[\\s\\S]*?```"), "Code snippet ready.")
                .replace(Regex("[*#`_~]"), "")
                .trim()
            if (cleanText.isEmpty() || !ttsReady) return@post
            applyTtsConfig(currentLanguage, currentPitch, currentSpeed)
            val utteranceId = UUID.randomUUID().toString()
            tts?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        }
    }

    fun stopSpeaking() {
        mainHandler.post {
            try {
                tts?.stop()
            } catch (_: Exception) {
            }
            onSpeakingChanged(false)
            onRmsLevel(0f)
        }
    }

    private fun destroyRecognizer() {
        try {
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }
        speechRecognizer = null
    }

    fun release() {
        stopListening()
        stopSpeaking()
        tts?.shutdown()
        tts = null
    }
}
