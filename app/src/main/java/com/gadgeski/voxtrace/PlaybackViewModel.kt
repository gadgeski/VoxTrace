package com.gadgeski.voxtrace

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

data class PlaybackState(
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val playing: Boolean = false,
    val seekable: Boolean = false,
    val buffering: Boolean = false,
    val failed: Boolean = false,
)

class PlaybackViewModel(application: Application) : AndroidViewModel(application) {
    private val mutableState = MutableStateFlow(PlaybackState())
    val state = mutableState.asStateFlow()
    private var player: ExoPlayer? = null
    private var selection: MediaFile? = null
    private var ticker: Job? = null

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            if (player !== this@PlaybackViewModel.player) return
            update(player)
            if (!player.isPlaying) {
                ticker?.cancel()
                ticker = null
            } else if (ticker == null) {
                ticker = viewModelScope.launch {
                    while (player.isPlaying) {
                        delay(200.milliseconds)
                        update(player)
                    }
                }
            }
        }
    }

    fun load(file: MediaFile) {
        // A new import, even of the same URI, starts at zero. Rotation retains the instance.
        if (selection !== file) {
            release()
            selection = file
            mutableState.value = PlaybackState(durationMs = file.durationMs ?: 0)
        }
        if (player != null) return
        val engine = ExoPlayer.Builder(getApplication())
            .setAudioAttributes(AudioAttributes.DEFAULT, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
        player = engine
        engine.trackSelectionParameters = engine.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .build()
        engine.addListener(listener)
        engine.setMediaItem(MediaItem.fromUri(file.uri), state.value.positionMs)
        engine.prepare()
        update(engine)
    }

    private fun update(engine: Player) {
        val duration = engine.duration.takeIf { it > 0 } ?: state.value.durationMs
        val ended = engine.playbackState == Player.STATE_ENDED
        val missingAudio = engine.playbackState == Player.STATE_READY &&
            !engine.currentTracks.isTypeSelected(C.TRACK_TYPE_AUDIO)
        mutableState.value = PlaybackState(
            positionMs = if (ended && duration > 0) duration else engine.currentPosition.coerceAtLeast(0),
            durationMs = duration,
            playing = engine.playWhenReady && !ended && engine.playerError == null && !missingAudio,
            seekable = engine.isCurrentMediaItemSeekable && duration > 0 && !missingAudio,
            buffering = engine.playbackState == Player.STATE_BUFFERING,
            failed = engine.playerError != null || missingAudio,
        )
    }

    fun toggle() {
        val engine = player ?: return
        when {
            state.value.failed -> {
                release()
                selection?.let(::load)
                player?.play()
            }
            state.value.playing -> engine.pause()
            else -> {
                if (engine.playbackState == Player.STATE_ENDED ||
                    (state.value.durationMs > 0 && state.value.positionMs >= state.value.durationMs)
                ) engine.seekTo(0)
                engine.play()
            }
        }
    }

    fun seek(positionMs: Long) {
        val current = state.value
        if (!current.seekable || current.failed) return
        player?.apply {
            if (playbackState == Player.STATE_ENDED) pause()
            seekTo(positionMs.coerceIn(0, current.durationMs))
            update(this)
        }
    }

    fun pause() {
        player?.pause()
    }

    fun release() {
        val engine = player ?: return
        ticker?.cancel()
        ticker = null
        engine.removeListener(listener)
        engine.pause()
        update(engine)
        engine.release()
        player = null
    }

    override fun onCleared() = release()
}
