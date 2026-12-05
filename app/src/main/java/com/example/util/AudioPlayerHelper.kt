package com.example.util

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Clean AndroidX Media3 (ExoPlayer) audio player helper.
 * Provides observable StateFlows for playing state, duration, and millisecond-level progress.
 */
class AudioPlayerHelper(private val context: Context) {

    private var exoPlayer: ExoPlayer? = null
    private val mainScope = CoroutineScope(Dispatchers.Main)
    private var progressJob: Job? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _currentPlayingUrl = MutableStateFlow<String?>(null)
    val currentPlayingUrl: StateFlow<String?> = _currentPlayingUrl.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _currentPositionMs = MutableStateFlow(0L)
    val currentPositionMs: StateFlow<Long> = _currentPositionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _isBuffering = MutableStateFlow(false)
    val isBuffering: StateFlow<Boolean> = _isBuffering.asStateFlow()

    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            when (playbackState) {
                Player.STATE_BUFFERING -> {
                    _isBuffering.value = true
                }
                Player.STATE_READY -> {
                    _isBuffering.value = false
                    val playerDuration = exoPlayer?.duration ?: 0L
                    if (playerDuration > 0L) {
                        _durationMs.value = playerDuration
                    }
                }
                Player.STATE_ENDED -> {
                    _isBuffering.value = false
                    _isPlaying.value = false
                    _currentPositionMs.value = 0L
                    stopProgressTracking()
                    exoPlayer?.seekTo(0)
                }
                Player.STATE_IDLE -> {
                    _isBuffering.value = false
                }
            }
        }

        override fun onIsPlayingChanged(playing: Boolean) {
            _isPlaying.value = playing
            if (playing) {
                startProgressTracking()
            } else {
                stopProgressTracking()
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            Log.e(TAG, "ExoPlayer playback error: ${error.errorCodeName}", error)
            _isPlaying.value = false
            _isBuffering.value = false
            stopProgressTracking()
        }
    }

    private fun getOrCreatePlayer(): ExoPlayer {
        val existing = exoPlayer
        if (existing != null) return existing

        val newPlayer = ExoPlayer.Builder(context.applicationContext).build().apply {
            addListener(playerListener)
            playWhenReady = true
        }
        exoPlayer = newPlayer
        return newPlayer
    }

    /**
     * Plays a remote audio URL.
     * If the URL is already active but paused, resumes playback.
     * If a new URL is provided, resets and loads the new MediaItem.
     */
    fun play(url: String) {
        if (url.isBlank()) return

        mainHandler.post {
            val player = getOrCreatePlayer()

            if (_currentPlayingUrl.value == url) {
                if (!player.isPlaying) {
                    player.play()
                }
                return@post
            }

            // New audio track
            _currentPlayingUrl.value = url
            _currentPositionMs.value = 0L
            _durationMs.value = 0L
            _isBuffering.value = true

            // Resolve effective playback URI (supports remote HTTPS, local file://, and inline data:audio/mp4;base64)
            val effectiveUri = if (url.startsWith("data:audio") || url.startsWith("base64:")) {
                try {
                    val base64Part = if (url.contains(",")) url.substringAfter(",") else url.substringAfter("base64:")
                    val audioBytes = android.util.Base64.decode(base64Part, android.util.Base64.DEFAULT)
                    val cacheFile = java.io.File(context.cacheDir, "cached_audio_${kotlin.math.abs(url.hashCode())}.m4a")
                    if (!cacheFile.exists() || cacheFile.length() == 0L) {
                        cacheFile.writeBytes(audioBytes)
                    }
                    Uri.fromFile(cacheFile)
                } catch (e: Exception) {
                    Log.w(TAG, "Failed decoding inline audio data: ${e.message}")
                    Uri.parse(url)
                }
            } else {
                Uri.parse(url)
            }

            val mediaItem = MediaItem.fromUri(effectiveUri)
            player.setMediaItem(mediaItem)
            player.prepare()
            player.play()
        }
    }

    /**
     * Pauses the currently playing audio.
     */
    fun pause() {
        mainHandler.post {
            exoPlayer?.pause()
            _isPlaying.value = false
            stopProgressTracking()
        }
    }

    /**
     * Toggles between play and pause for the given URL.
     */
    fun togglePlayPause(url: String) {
        if (_currentPlayingUrl.value == url && _isPlaying.value) {
            pause()
        } else {
            play(url)
        }
    }

    /**
     * Seeks playback to a specific timestamp in milliseconds.
     */
    fun seekTo(positionMs: Long) {
        mainHandler.post {
            exoPlayer?.seekTo(positionMs)
            _currentPositionMs.value = positionMs
        }
    }

    /**
     * Stops playback and resets state.
     */
    fun stop() {
        mainHandler.post {
            stopProgressTracking()
            exoPlayer?.stop()
            _isPlaying.value = false
            _isBuffering.value = false
            _currentPlayingUrl.value = null
            _currentPositionMs.value = 0L
            _durationMs.value = 0L
        }
    }

    /**
     * Releases ExoPlayer resources completely.
     */
    fun release() {
        mainHandler.post {
            stopProgressTracking()
            exoPlayer?.removeListener(playerListener)
            exoPlayer?.release()
            exoPlayer = null
            _isPlaying.value = false
            _isBuffering.value = false
            _currentPlayingUrl.value = null
            _currentPositionMs.value = 0L
            _durationMs.value = 0L
        }
    }

    private fun startProgressTracking() {
        stopProgressTracking()
        progressJob = mainScope.launch {
            while (isActive) {
                val player = exoPlayer
                if (player != null && player.isPlaying) {
                    _currentPositionMs.value = player.currentPosition
                    val dur = player.duration
                    if (dur > 0L) {
                        _durationMs.value = dur
                    }
                }
                delay(100L)
            }
        }
    }

    private fun stopProgressTracking() {
        progressJob?.cancel()
        progressJob = null
    }

    companion object {
        private const val TAG = "AudioPlayerHelper"
    }
}
