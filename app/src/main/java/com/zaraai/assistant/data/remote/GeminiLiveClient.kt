package com.zaraai.assistant.data.remote

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.util.Base64
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.math.sqrt

class GeminiLiveClient(
    private val onConnected: () -> Unit,
    private val onTextChunk: (String) -> Unit,
    private val onAudioLevel: (Float) -> Unit,
    private val onSpeakingChanged: (Boolean) -> Unit,
    private val onError: (String) -> Unit,
    private val onClosed: () -> Unit
) {

    private val client = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .connectTimeout(15, TimeUnit.SECONDS)
        .build()

    private var scope: CoroutineScope? = null
    private var webSocket: WebSocket? = null
    private var audioRecord: AudioRecord? = null
    private var audioTrack: AudioTrack? = null
    private var recordJob: Job? = null

    @Volatile
    private var isMuted: Boolean = false

    @Volatile
    private var active: Boolean = false

    fun setMuted(muted: Boolean) {
        isMuted = muted
    }

    fun start(apiKey: String, modelId: String, systemInstruction: String) {
        stop()
        if (apiKey.isBlank()) {
            onError("Gemini API key missing for Live mode.")
            return
        }
        active = true
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        val wsUrl = "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1alpha.GenerativeService.BidiGenerateContent?key=${apiKey.trim()}"
        val request = Request.Builder().url(wsUrl).build()

        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                val resolvedModel = if (modelId.startsWith("models/")) modelId else "models/$modelId"
                val setup = JSONObject().put(
                    "setup",
                    JSONObject()
                        .put("model", resolvedModel)
                        .put(
                            "generationConfig",
                            JSONObject()
                                .put("responseModalities", JSONArray().put("AUDIO"))
                                .put(
                                    "speechConfig",
                                    JSONObject().put(
                                        "voiceConfig",
                                        JSONObject().put(
                                            "prebuiltVoiceConfig",
                                            JSONObject().put("voiceName", "Aoede")
                                        )
                                    )
                                )
                        )
                        .put(
                            "systemInstruction",
                            JSONObject().put(
                                "parts",
                                JSONArray().put(JSONObject().put("text", systemInstruction))
                            )
                        )
                )
                webSocket.send(setup.toString())
                initAudioTrack()
                startMicStreaming()
                onConnected()
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleServerMessage(text)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (active) {
                    onError(t.localizedMessage ?: "Gemini Live connection failed.")
                }
                stopInternal(notifyClosed = true)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                stopInternal(notifyClosed = true)
            }
        })
    }

    fun sendTextPrompt(text: String) {
        val ws = webSocket ?: return
        val payload = JSONObject().put(
            "clientContent",
            JSONObject()
                .put(
                    "turns",
                    JSONArray().put(
                        JSONObject()
                            .put("role", "user")
                            .put("parts", JSONArray().put(JSONObject().put("text", text)))
                    )
                )
                .put("turnComplete", true)
        )
        ws.send(payload.toString())
    }

    private fun handleServerMessage(raw: String) {
        try {
            val root = JSONObject(raw)
            val serverContent = root.optJSONObject("serverContent") ?: return
            if (serverContent.optBoolean("interrupted", false)) {
                onSpeakingChanged(false)
            }
            val modelTurn = serverContent.optJSONObject("modelTurn")
            val parts = modelTurn?.optJSONArray("parts")
            if (parts != null) {
                for (i in 0 until parts.length()) {
                    val part = parts.optJSONObject(i) ?: continue
                    val text = part.optString("text", "")
                    if (text.isNotEmpty()) {
                        onTextChunk(text)
                    }
                    val inlineData = part.optJSONObject("inlineData")
                    if (inlineData != null) {
                        val mimeType = inlineData.optString("mimeType", "")
                        if (mimeType.startsWith("audio/pcm")) {
                            val base64Audio = inlineData.optString("data", "")
                            if (base64Audio.isNotEmpty()) {
                                onSpeakingChanged(true)
                                playPcmChunk(Base64.decode(base64Audio, Base64.DEFAULT))
                            }
                        }
                    }
                }
            }
            val outputTranscription = serverContent.optJSONObject("outputTranscription")
            val transcript = outputTranscription?.optString("text", "").orEmpty()
            if (transcript.isNotEmpty()) {
                onTextChunk(transcript)
            }
            if (serverContent.optBoolean("turnComplete", false)) {
                onSpeakingChanged(false)
                onAudioLevel(0f)
            }
        } catch (_: Exception) {
            // Ignore malformed keepalive frames
        }
    }

    private fun initAudioTrack() {
        val sampleRate = 24000
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf.coerceAtLeast(4096))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        track.play()
        audioTrack = track
    }

    private fun playPcmChunk(pcmBytes: ByteArray) {
        try {
            audioTrack?.write(pcmBytes, 0, pcmBytes.size)
            onAudioLevel(computePcmLevel(pcmBytes))
        } catch (_: Exception) {
        }
    }

    @SuppressLint("MissingPermission")
    private fun startMicStreaming() {
        val sampleRate = 16000
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        val bufSize = minBuf.coerceAtLeast(3200)
        val recorder = try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufSize
            )
        } catch (_: Exception) {
            onError("Microphone unavailable for Live stream.")
            return
        }

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            onError("Failed to initialize microphone recorder.")
            return
        }

        audioRecord = recorder
        recorder.startRecording()

        recordJob = scope?.launch {
            val buffer = ByteArray(bufSize)
            while (isActive && active) {
                val read = recorder.read(buffer, 0, buffer.size)
                if (read > 0 && !isMuted) {
                    val chunk = buffer.copyOf(read)
                    onAudioLevel(computePcmLevel(chunk))
                    val base64 = Base64.encodeToString(chunk, Base64.NO_WRAP)
                    val msg = JSONObject().put(
                        "realtimeInput",
                        JSONObject().put(
                            "mediaChunks",
                            JSONArray().put(
                                JSONObject()
                                    .put("mimeType", "audio/pcm;rate=16000")
                                    .put("data", base64)
                            )
                        )
                    )
                    webSocket?.send(msg.toString())
                }
            }
        }
    }

    private fun computePcmLevel(pcmBytes: ByteArray): Float {
        if (pcmBytes.size < 2) return 0f
        var sum = 0.0
        val samples = pcmBytes.size / 2
        var i = 0
        while (i + 1 < pcmBytes.size) {
            val low = pcmBytes[i].toInt() and 0xFF
            val high = pcmBytes[i + 1].toInt()
            val sample = (high shl 8) or low
            val signed = sample.toShort().toDouble()
            sum += signed * signed
            i += 2
        }
        val rms = sqrt(sum / samples)
        return (rms / 8500.0).toFloat().coerceIn(0f, 1f)
    }

    fun stop() {
        stopInternal(notifyClosed = false)
    }

    private fun stopInternal(notifyClosed: Boolean) {
        active = false
        recordJob?.cancel()
        recordJob = null

        try {
            audioRecord?.stop()
        } catch (_: Exception) {
        }
        try {
            audioRecord?.release()
        } catch (_: Exception) {
        }
        audioRecord = null

        try {
            audioTrack?.stop()
        } catch (_: Exception) {
        }
        try {
            audioTrack?.release()
        } catch (_: Exception) {
        }
        audioTrack = null

        try {
            webSocket?.close(1000, "Session closed")
        } catch (_: Exception) {
        }
        webSocket = null

        scope?.cancel()
        scope = null

        if (notifyClosed) {
            onClosed()
        }
    }
}
