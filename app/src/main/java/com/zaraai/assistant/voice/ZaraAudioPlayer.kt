package com.zaraai.assistant.voice

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper

class ZaraAudioPlayer(
    private val onStarted: () -> Unit,
    private val onCompleted: () -> Unit,
    private val onError: (String) -> Unit
) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var mediaPlayer: MediaPlayer? = null

    @Volatile
    private var playing: Boolean = false

    fun isPlaying(): Boolean = playing

    fun playUrl(url: String) {
        val cleanUrl = url.trim()
        if (cleanUrl.isEmpty()) {
            mainHandler.post { onCompleted() }
            return
        }
        mainHandler.post {
            releasePlayerInternal()
            try {
                val player = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    setDataSource(cleanUrl)
                    setOnPreparedListener { mp ->
                        if (mediaPlayer === mp) {
                            playing = true
                            mp.start()
                            onStarted()
                        }
                    }
                    setOnCompletionListener { mp ->
                        if (mediaPlayer === mp) {
                            playing = false
                            releasePlayerInternal()
                            onCompleted()
                        }
                    }
                    setOnErrorListener { mp, what, extra ->
                        if (mediaPlayer === mp) {
                            playing = false
                            releasePlayerInternal()
                            onError("Audio playback failed ($what/$extra).")
                        }
                        true
                    }
                    prepareAsync()
                }
                mediaPlayer = player
            } catch (e: Exception) {
                playing = false
                releasePlayerInternal()
                onError(e.localizedMessage ?: "Unable to stream Zara voice audio.")
            }
        }
    }

    fun stop() {
        mainHandler.post {
            playing = false
            releasePlayerInternal()
            onCompleted()
        }
    }

    fun release() {
        mainHandler.post {
            playing = false
            releasePlayerInternal()
        }
    }

    private fun releasePlayerInternal() {
        val existing = mediaPlayer
        mediaPlayer = null
        if (existing != null) {
            runCatching {
                if (existing.isPlaying) {
                    existing.stop()
                }
            }
            runCatching { existing.reset() }
            runCatching { existing.release() }
        }
    }
}
