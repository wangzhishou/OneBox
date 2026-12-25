/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file was newly written for OneBox and is not derived
 * from ImageToolbox source.
 *
 * Origin: OneBox original work
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 *
 * You may obtain a copy of the Apache License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.cipher.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

private const val SAMPLE_RATE = 44100
private const val VOICE_COUNT = 4
private const val RATCHET_THROTTLE_MS = 60L
private const val PEAK_GAIN = 0.2f

private enum class StageEffect { Ratchet, Success, Failure }

class CipherStageSound {

    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "CipherStageSound")
    }
    private val scope = CoroutineScope(SupervisorJob() + executor.asCoroutineDispatcher())

    @Volatile
    private var enabled: Boolean = true

    @Volatile
    private var released: Boolean = false

    private var pcmRatchet: ShortArray = ShortArray(0)
    private var pcmSuccess: ShortArray = ShortArray(0)
    private var pcmFailure: ShortArray = ShortArray(0)
    private var voices: Array<AudioTrack?> = arrayOfNulls(VOICE_COUNT)
    private var loadedBuffer: Array<ShortArray?> = arrayOfNulls(VOICE_COUNT)
    private var roundRobinIndex: Int = 0
    private var lastRatchetAtMs: Long = 0L
    private var pausedByLifecycle: Boolean = false

    init {
        scope.launch {
            val bank = withContext(Dispatchers.Default) {
                val rawRatchet = synthRatchet()
                val rawChord = synthChord()
                val rawFailure = synthFailure()
                val maxFrames = maxOf(rawRatchet.size, rawChord.size, rawFailure.size)
                Triple(
                    rawRatchet.copyOf(maxFrames),
                    rawChord.copyOf(maxFrames),
                    rawFailure.copyOf(maxFrames),
                )
            }
            if (released) return@launch
            pcmRatchet = bank.first
            pcmSuccess = bank.second
            pcmFailure = bank.third
            val frameBytes = maxOf(pcmRatchet.size, pcmSuccess.size, pcmFailure.size) * 2
            for (i in 0 until VOICE_COUNT) {
                if (released) break
                val track = buildStaticTrack(frameBytes)
                if (track != null) {
                    try {
                        val written = track.write(pcmRatchet, 0, pcmRatchet.size)
                        loadedBuffer[i] = if (written == pcmRatchet.size) pcmRatchet else null
                    } catch (_: Exception) {
                        loadedBuffer[i] = null
                    }
                }
                voices[i] = track
            }
        }
    }

    fun setEnabled(value: Boolean) {
        enabled = value
        if (!value) pauseAll()
    }

    fun setLifecycleActive(active: Boolean) {
        pausedByLifecycle = !active
        if (!active) pauseAll()
    }

    fun playRatchet() = play(StageEffect.Ratchet)

    fun playSuccess() = play(StageEffect.Success)

    fun playFailure() = play(StageEffect.Failure)

    fun pauseAll() {
        if (released) return
        scope.launch {
            voices.forEach { track ->
                try {
                    if (track != null && track.playState == AudioTrack.PLAYSTATE_PLAYING) track.pause()
                } catch (_: Exception) {
                }
            }
        }
    }

    fun release() {
        if (released) return
        released = true
        scope.launch {
            voices.forEach { track ->
                try {
                    track?.pause()
                    track?.release()
                } catch (_: Exception) {
                }
            }
            voices = arrayOfNulls(VOICE_COUNT)
            executor.shutdown()
            scope.cancel()
        }
    }

    private fun play(effect: StageEffect) {
        if (!enabled || released || pausedByLifecycle) return
        scope.launch {
            if (!enabled || released || pausedByLifecycle) return@launch
            val now = SystemClock.elapsedRealtime()
            if (effect == StageEffect.Ratchet) {
                if (now - lastRatchetAtMs < RATCHET_THROTTLE_MS) return@launch
                lastRatchetAtMs = now
            }
            val pcm = when (effect) {
                StageEffect.Ratchet -> pcmRatchet
                StageEffect.Success -> pcmSuccess
                StageEffect.Failure -> pcmFailure
            }
            if (pcm.isEmpty()) return@launch
            val index = pickVoiceIndex()
            val track = voices[index] ?: return@launch
            try {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.pause()
                track.stop()
                if (loadedBuffer[index] !== pcm) {
                    val written = track.write(pcm, 0, pcm.size)
                    loadedBuffer[index] = if (written == pcm.size) pcm else null
                }
                if (loadedBuffer[index] !== pcm) return@launch
                track.setPlaybackHeadPosition(0)
                track.play()
            } catch (_: Exception) {
                loadedBuffer[index] = null
            }
        }
    }

    private fun pickVoiceIndex(): Int {
        for (offset in 0 until VOICE_COUNT) {
            val idx = (roundRobinIndex + offset) % VOICE_COUNT
            val track = voices[idx]
            if (track == null || track.playState != AudioTrack.PLAYSTATE_PLAYING) {
                roundRobinIndex = (idx + 1) % VOICE_COUNT
                return idx
            }
        }
        val fallback = roundRobinIndex % VOICE_COUNT
        roundRobinIndex = (fallback + 1) % VOICE_COUNT
        return fallback
    }

    private fun buildStaticTrack(bufferBytes: Int): AudioTrack? = runCatching {
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .build()
            )
            .setBufferSizeInBytes(bufferBytes)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        if (track.state != AudioTrack.STATE_INITIALIZED) {
            track.release()
            null
        } else {
            track
        }
    }.getOrNull()

    private fun synthRatchet(): ShortArray {
        val length = (SAMPLE_RATE * 0.038f).toInt()
        val raw = FloatArray(length)
        val random = Random(20261225)
        var prevX = 0f
        for (i in 0 until length) {
            val t = i.toDouble() / SAMPLE_RATE
            val metal = (
                sin(2.0 * PI * 2950.0 * t) * 0.45 +
                    sin(2.0 * PI * 4420.0 * t) * 0.30 +
                    sin(2.0 * PI * 6180.0 * t) * 0.22
                ) * exp(-t * 105.0)
            val noise = ((random.nextFloat() * 2f - 1f).toDouble() * exp(-t * 260.0) * 0.9).toFloat()
            val mix = (metal.toFloat() + noise).let { highPass(it, prevX) }
            prevX = mix
            raw[i] = mix
        }
        applyEnvelope(raw, attackMs = 0.8f, releaseMs = 6f)
        return normalizeToPcm(raw, gain = 0.17f)
    }

    private fun synthChord(): ShortArray {
        val length = (SAMPLE_RATE * 0.42f).toInt()
        val raw = FloatArray(length)
        val voices = listOf(
            Triple(0.000, 880.0, 1.00),
            Triple(0.035, 1318.51, 0.85),
            Triple(0.070, 1760.0, 0.35),
        )
        for ((start, freq, weight) in voices) {
            val startSample = (start * SAMPLE_RATE).toInt()
            for (i in startSample until length) {
                val t = (i - startSample).toDouble() / SAMPLE_RATE
                val env = exp(-t * 9.5)
                val wave = sin(2.0 * PI * freq * t) + 0.16 * sin(2.0 * PI * freq * 2.0 * t)
                raw[i] += (wave * env * weight).toFloat()
            }
        }
        applyEnvelope(raw, attackMs = 4f, releaseMs = 32f)
        return normalizeToPcm(raw, gain = 0.18f)
    }

    private fun synthFailure(): ShortArray {
        val length = (SAMPLE_RATE * 0.24f).toInt()
        val raw = FloatArray(length)
        for (i in 0 until length) {
            val t = i.toDouble() / SAMPLE_RATE
            val (freq, localT) = if (t < 0.10) 196.0 to t else 155.56 to (t - 0.09)
            if (localT < 0) continue
            val env = exp(-localT * 18.0) * if (t >= 0.09) minOf(1.0, (t - 0.09) / 0.006) else 1.0
            val wave = sin(2.0 * PI * freq * localT) + 0.25 * sin(2.0 * PI * freq * 3.0 * localT)
            raw[i] = (wave * env).toFloat()
        }
        applyEnvelope(raw, attackMs = 5f, releaseMs = 20f)
        return normalizeToPcm(raw, gain = 0.15f)
    }

    private fun highPass(input: Float, prevOutput: Float): Float =
        input - prevOutput * 0.72f

    private fun applyEnvelope(raw: FloatArray, attackMs: Float, releaseMs: Float) {
        val attackSamples = (SAMPLE_RATE * attackMs / 1000f).toInt().coerceAtLeast(1)
        val releaseSamples = (SAMPLE_RATE * releaseMs / 1000f).toInt().coerceAtLeast(1)
        for (i in raw.indices) {
            val attackFactor = if (i < attackSamples) i.toFloat() / attackSamples else 1f
            val releaseFactor = if (i > raw.lastIndex - releaseSamples) {
                (raw.lastIndex - i).toFloat() / releaseSamples
            } else 1f
            raw[i] *= attackFactor.coerceIn(0f, 1f) * releaseFactor.coerceIn(0f, 1f)
        }
    }

    private fun normalizeToPcm(raw: FloatArray, gain: Float): ShortArray {
        var peak = 1e-6f
        for (v in raw) {
            val abs = kotlin.math.abs(v)
            if (abs > peak) peak = abs
        }
        val scale = (gain.coerceAtMost(PEAK_GAIN) * Short.MAX_VALUE) / peak
        return ShortArray(raw.size) { i ->
            (raw[i] * scale).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }
}

@Composable
fun rememberCipherStageSound(enabled: Boolean): CipherStageSound {
    val sound = remember { CipherStageSound() }
    LaunchedEffect(sound, enabled) { sound.setEnabled(enabled) }
    LifecycleResumeEffect(sound) {
        sound.setLifecycleActive(true)
        onPauseOrDispose { sound.setLifecycleActive(false) }
    }
    DisposableEffect(sound) {
        onDispose { sound.release() }
    }
    return sound
}
