/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2026 T8RIN (Malik Mukhametzyanov)
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: ImageToolbox derivative, modified
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.asciiart.presentation.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

internal class AsciiStageSound {
    private enum class Effect { Tick, Lens, Success, Error }

    private val executor = Executors.newSingleThreadExecutor { r -> Thread(r, "AsciiStageSound") }
    private val tracks = arrayOfNulls<AudioTrack>(VOICE_COUNT)
    private val loadedEffect = arrayOfNulls<Effect>(VOICE_COUNT)
    private var pcmTick: ShortArray = ShortArray(0)
    private var pcmLens: ShortArray = ShortArray(0)
    private var pcmSuccess: ShortArray = ShortArray(0)
    private var pcmError: ShortArray = ShortArray(0)
    private var roundRobin = 0
    private var lastTickAt = 0L
    private var lastLensAt = 0L

    @Volatile
    private var enabled = true

    @Volatile
    private var active = true

    @Volatile
    private var released = false

    init {
        enqueue {
            val rawTick = synthPluck(1174.66, 0.075f, decay = 38.0)
            val rawLens = synthBell(doubleArrayOf(1318.51, 1975.53), doubleArrayOf(0.65, 0.35), 0.30f)
            val rawSuccess = synthArpeggio(longArrayOf(0, 48, 96), doubleArrayOf(880.0, 1108.73, 1318.51), 0.44f)
            val rawError = synthBell(doubleArrayOf(261.63, 196.0), doubleArrayOf(0.6, 0.5), 0.26f)
            val frames = maxOf(SAMPLE_FRAMES, rawSuccess.size, rawLens.size, rawTick.size, rawError.size)
            pcmTick = rawTick.copyOf(frames)
            pcmLens = rawLens.copyOf(frames)
            pcmSuccess = rawSuccess.copyOf(frames)
            pcmError = rawError.copyOf(frames)
            frameCount = frames
            for (i in 0 until VOICE_COUNT) {
                if (released) return@enqueue
                val track = buildTrack(pcmTick)
                tracks[i] = track
                loadedEffect[i] = if (track != null) Effect.Tick else null
            }
        }
    }

    private var frameCount = SAMPLE_FRAMES

    fun setEnabled(value: Boolean) {
        enabled = value
        if (!value) enqueue { stopAll() }
    }

    fun setLifecycleActive(value: Boolean) {
        active = value
        if (!value) enqueue { stopAll() }
    }

    fun playTick() = play(Effect.Tick, THROTTLE_TICK_MS)
    fun playLens() = play(Effect.Lens, THROTTLE_LENS_MS)
    fun playSuccess() = play(Effect.Success, 80L)
    fun playError() = play(Effect.Error, 120L)

    fun release() {
        if (released) return
        released = true
        enqueue {
            stopAll()
            for (i in tracks.indices) {
                try {
                    tracks[i]?.release()
                } catch (_: RuntimeException) {
                }
                tracks[i] = null
            }
            executor.shutdown()
        }
    }

    private fun canPlay() = enabled && active && !released

    private fun play(effect: Effect, throttleMs: Long) {
        if (!canPlay()) return
        enqueue {
            if (!canPlay()) return@enqueue
            val now = SystemClock.uptimeMillis()
            if (effect == Effect.Tick) {
                if (now - lastTickAt < throttleMs) return@enqueue
                lastTickAt = now
            } else if (effect == Effect.Lens) {
                if (now - lastLensAt < throttleMs) return@enqueue
                lastLensAt = now
            }
            val pcm = when (effect) {
                Effect.Tick -> pcmTick
                Effect.Lens -> pcmLens
                Effect.Success -> pcmSuccess
                Effect.Error -> pcmError
            }
            if (pcm.isEmpty()) return@enqueue
            val idx = pickTrack()
            val track = tracks[idx] ?: return@enqueue
            try {
                if (track.state != AudioTrack.STATE_INITIALIZED) return@enqueue
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.pause()
                }
                track.stop()
                if (loadedEffect[idx] != effect || track.playbackHeadPosition != 0) {
                    resetHead(track)
                    val written = track.write(pcm, 0, pcm.size)
                    if (written != pcm.size) return@enqueue
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        runCatching { track.reloadStaticData() }
                    }
                    loadedEffect[idx] = effect
                }
                resetHead(track)
                if (canPlay()) track.play()
            } catch (_: RuntimeException) {
                loadedEffect[idx] = null
            }
        }
    }

    private fun pickTrack(): Int {
        for (offset in 0 until VOICE_COUNT) {
            val idx = (roundRobin + offset) % VOICE_COUNT
            val t = tracks[idx]
            if (t != null && t.playState != AudioTrack.PLAYSTATE_PLAYING) {
                roundRobin = (idx + 1) % VOICE_COUNT
                return idx
            }
        }
        val chosen = roundRobin % VOICE_COUNT
        roundRobin = (chosen + 1) % VOICE_COUNT
        return chosen
    }

    private fun resetHead(track: AudioTrack) {
        runCatching { track.setPlaybackHeadPosition(0) }
    }

    private fun stopAll() {
        for (track in tracks) {
            try {
                if (track != null && track.playState != AudioTrack.PLAYSTATE_STOPPED) track.stop()
            } catch (_: RuntimeException) {
            }
        }
    }

    private fun enqueue(block: () -> Unit) {
        if (executor.isShutdown) return
        try {
            executor.execute(block)
        } catch (_: RejectedExecutionException) {
        }
    }

    private fun buildTrack(initialPcm: ShortArray): AudioTrack? {
        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(initialPcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
        } catch (_: RuntimeException) {
            return null
        }
        val ok = try {
            track.state != AudioTrack.STATE_UNINITIALIZED &&
                track.write(initialPcm, 0, initialPcm.size) == initialPcm.size &&
                track.state == AudioTrack.STATE_INITIALIZED
        } catch (_: RuntimeException) {
            false
        }
        if (ok) {
            runCatching { track.setVolume(0.2f) }
            return track
        }
        runCatching { track.release() }
        return null
    }

    private fun synthPluck(freq: Double, durationS: Float, decay: Double): ShortArray {
        val n = (SAMPLE_RATE * durationS).toInt()
        val raw = FloatArray(n) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            val env = exp(-t * decay)
            ((sin(2 * PI * freq * t) * 0.85 + sin(4 * PI * freq * t) * 0.15) * env).toFloat()
        }
        return toPcm(raw, attackMs = 1.5f, releaseMs = 8f)
    }

    private fun synthBell(freqs: DoubleArray, weights: DoubleArray, durationS: Float): ShortArray {
        val n = (SAMPLE_RATE * durationS).toInt()
        val raw = FloatArray(n)
        for (k in freqs.indices) {
            val w = weights.getOrElse(k) { 0.5 }
            val start = (k * 0.022 * SAMPLE_RATE).toInt().coerceAtMost(n - 1)
            for (i in start until n) {
                val t = (i - start).toDouble() / SAMPLE_RATE
                raw[i] += (sin(2 * PI * freqs[k] * t) * w * exp(-t * 13.0)).toFloat()
            }
        }
        return toPcm(raw, attackMs = 3f, releaseMs = 24f)
    }

    private fun synthArpeggio(offsetsMs: LongArray, freqs: DoubleArray, durationS: Float): ShortArray {
        val n = (SAMPLE_RATE * durationS).toInt()
        val raw = FloatArray(n)
        for (k in freqs.indices) {
            val start = (offsetsMs[k].toDouble() / 1000.0 * SAMPLE_RATE).toInt().coerceAtMost(n - 1)
            for (i in start until n) {
                val t = (i - start).toDouble() / SAMPLE_RATE
                val wave = sin(2 * PI * freqs[k] * t) + 0.18 * sin(4 * PI * freqs[k] * t)
                raw[i] += (wave * exp(-t * 10.5) * 0.55).toFloat()
            }
        }
        return toPcm(raw, attackMs = 4f, releaseMs = 35f)
    }

    private fun toPcm(raw: FloatArray, attackMs: Float, releaseMs: Float): ShortArray {
        val attack = (SAMPLE_RATE * attackMs / 1000f).toInt().coerceAtLeast(1)
        val release = (SAMPLE_RATE * releaseMs / 1000f).toInt().coerceAtLeast(1)
        for (i in raw.indices) {
            val a = if (i < attack) i.toFloat() / attack else 1f
            val r = if (i > raw.lastIndex - release) (raw.lastIndex - i).toFloat() / release else 1f
            raw[i] *= a.coerceIn(0f, 1f) * r.coerceIn(0f, 1f)
        }
        return ShortArray(raw.size) { i ->
            (raw[i].coerceIn(-1f, 1f) * Short.MAX_VALUE * GAIN).toInt().toShort()
        }
    }

    companion object {
        private const val SAMPLE_RATE = 44100
        private const val SAMPLE_FRAMES = 20000
        private const val VOICE_COUNT = 4
        private const val GAIN = 0.22f
        private const val THROTTLE_TICK_MS = 65L
        private const val THROTTLE_LENS_MS = 220L
    }
}

@Composable
internal fun rememberAsciiStageSound(enabled: Boolean): AsciiStageSound {
    val sound = remember { AsciiStageSound() }
    LaunchedEffect(sound, enabled) { sound.setEnabled(enabled) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, sound) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START, Lifecycle.Event.ON_RESUME -> sound.setLifecycleActive(true)
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> sound.setLifecycleActive(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            sound.setLifecycleActive(false)
        }
    }
    DisposableEffect(sound) {
        onDispose { sound.release() }
    }
    return sound
}
