/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.voicestudio.component

import android.content.Context
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class Playback(val playing: Boolean = false, val position: Long = 0, val duration: Long = 0, val path: String? = null)

class StudioPlayer @Inject constructor(@ApplicationContext private val context: Context) {
    val state = MutableStateFlow(Playback())
    private var player: ExoPlayer? = null
    private var ticker: Job? = null
    private var onErrorCallback: (() -> Unit)? = null
    private var activeScope: CoroutineScope? = null

    /** 当前装载的音频(正式作品或试听) */
    var path: String? = null
        private set

    fun play(scope: CoroutineScope, path: String, onError: () -> Unit, autoPlay: Boolean = true) {
        ticker?.cancel()
        this.path = path
        this.onErrorCallback = onError
        this.activeScope = scope
        val engine = player ?: ExoPlayer.Builder(context).build().also { created ->
            created.setAudioAttributes(AudioAttributes.Builder().setContentType(C.AUDIO_CONTENT_TYPE_SPEECH).build(), true)
            created.setHandleAudioBecomingNoisy(true)
            created.addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    if (created !== player) return
                    ticker?.cancel()
                    refresh()
                    if (isPlaying) ticker = activeScope?.launch {
                        while (isActive) {
                            delay(300)
                            refresh()
                        }
                    }
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (created === player) refresh()
                }

                override fun onPlayerError(error: PlaybackException) {
                    if (created !== player) return
                    val callback = onErrorCallback
                    release()
                    callback?.invoke()
                }
            })
            player = created
        }
        engine.setMediaItem(MediaItem.fromUri(Uri.fromFile(File(path))))
        engine.prepare()
        if (autoPlay) engine.play() else engine.pause()
        refresh()
    }

    private fun refresh() {
        player?.let { state.value = Playback(it.isPlaying, it.currentPosition, it.duration.coerceAtLeast(0), path) }
    }

    fun prepareIfNeeded(scope: CoroutineScope, path: String, onError: () -> Unit) {
        if (player == null) play(scope, path, onError, autoPlay = false)
    }

    fun toggle(): Boolean {
        val engine = player ?: return false
        if (engine.isPlaying) engine.pause() else {
            if (engine.playbackState == Player.STATE_ENDED) engine.seekTo(0)
            engine.play()
        }
        return true
    }

    fun seek(ms: Long) {
        player?.seekTo(ms)
        refresh()
    }

    fun release() {
        ticker?.cancel()
        val old = player
        player = null
        path = null
        onErrorCallback = null
        activeScope = null
        old?.release()
        state.value = Playback()
    }
}
