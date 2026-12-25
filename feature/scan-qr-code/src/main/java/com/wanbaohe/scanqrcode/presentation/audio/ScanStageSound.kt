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
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.wanbaohe.scanqrcode.presentation.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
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

private const val SAMPLE_RATE = 44100
private const val PEAK_GAIN = 0.2f
private val VOICE_EFFECTS = listOf(
    ScanSoundEffect.Tick,
    ScanSoundEffect.Tick,
    ScanSoundEffect.Hit,
    ScanSoundEffect.Hit,
    ScanSoundEffect.Error,
)

enum class ScanSoundEffect { Tick, Hit, Error }

class ScanStageSound {

    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "ScanStageSound")
    }
    private val scope = CoroutineScope(SupervisorJob() + executor.asCoroutineDispatcher())

    @Volatile
    private var enabled: Boolean = true

    @Volatile
    private var released: Boolean = false

    private var pcmTick: ShortArray = ShortArray(0)
    private var pcmHit: ShortArray = ShortArray(0)
    private var pcmError: ShortArray = ShortArray(0)
    private val voices: Array<AudioTrack?> = arrayOfNulls(VOICE_EFFECTS.size)
    private var stealIndex: Int = 0

    init {
        scope.launch {
            val bank = withContext(Dispatchers.Default) {
                val tick = synthTick()
                val hit = synthHit()
                val error = synthError()
                val maxFrames = maxOf(tick.size, hit.size, error.size)
                Triple(tick.copyOf(maxFrames), hit.copyOf(maxFrames), error.copyOf(maxFrames))
            }
            if (released) return@launch
            pcmTick = bank.first
            pcmHit = bank.second
            pcmError = bank.third
            val bufferBytes = bank.second.size * 2
            for (i in VOICE_EFFECTS.indices) {
                if (released) break
                val pcm = pcmFor(VOICE_EFFECTS[i])
                voices[i] = buildLoadedStaticTrack(pcm, bufferBytes)
            }
        }
    }

    fun setEnabled(value: Boolean) {
        enabled = value
        if (!value) pauseAll()
    }

    fun setLifecycleActive(active: Boolean) {
        if (!active) pauseAll()
    }

    fun playTick() = play(ScanSoundEffect.Tick)

    fun playHit() = play(ScanSoundEffect.Hit)

    fun playError() = play(ScanSoundEffect.Error)

    fun pauseAll() {
        if (released) return
        scope.launch {
            voices.forEach { track ->
                runCatching {
                    if (track != null && track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                        track.pause()
                    }
                }
            }
        }
    }

    fun release() {
        if (released) return
        released = true
        scope.launch {
            voices.forEach { track ->
                runCatching {
                    track?.pause()
                    track?.release()
                }
            }
            executor.shutdown()
            scope.cancel()
        }
    }

    private fun play(effect: ScanSoundEffect) {
        if (!enabled || released) return
        scope.launch {
            if (!enabled || released) return@launch
            val candidates = VOICE_EFFECTS.indices.filter { VOICE_EFFECTS[it] == effect }
            val idle = candidates.firstOrNull { idx ->
                runCatching { voices[idx]?.playState != AudioTrack.PLAYSTATE_PLAYING }.getOrDefault(true)
            }
            val target = idle ?: candidates[stealIndex++ % candidates.size]
            val track = voices[target] ?: return@launch
            runCatching {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.pause()
                track.stop()
                track.setPlaybackHeadPosition(0)
                track.play()
            }
        }
    }

    private fun pcmFor(effect: ScanSoundEffect): ShortArray = when (effect) {
        ScanSoundEffect.Tick -> pcmTick
        ScanSoundEffect.Hit -> pcmHit
        ScanSoundEffect.Error -> pcmError
    }

    private fun buildLoadedStaticTrack(pcm: ShortArray, bufferBytes: Int): AudioTrack? = runCatching {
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
        val written = track.write(pcm, 0, pcm.size)
        if (written != pcm.size || track.state != AudioTrack.STATE_INITIALIZED) {
            track.release()
            null
        } else {
            track
        }
    }.getOrNull()

    private fun synthTick(): ShortArray {
        val length = (SAMPLE_RATE * 0.055f).toInt()
        val raw = FloatArray(length) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            val env = exp(-t * 75.0)
            (sin(2.0 * PI * 1760.0 * t) + 0.22 * sin(2.0 * PI * 3520.0 * t)).toFloat() * env.toFloat()
        }
        applyEnvelope(raw, attackMs = 1.5f, releaseMs = 8f)
        return normalizeToPcm(raw, gain = 0.12f)
    }

    private fun synthHit(): ShortArray {
        val length = (SAMPLE_RATE * 0.36f).toInt()
        val raw = FloatArray(length)
        val partials = listOf(
            Triple(0.000, 1046.50, 1.00),
            Triple(0.028, 1318.51, 0.85),
            Triple(0.056, 1567.98, 0.75),
        )
        for ((start, freq, weight) in partials) {
            val startSample = (start * SAMPLE_RATE).toInt()
            for (i in startSample until length) {
                val t = (i - startSample).toDouble() / SAMPLE_RATE
                val env = exp(-t * 11.5)
                val wave = sin(2.0 * PI * freq * t) + 0.12 * sin(2.0 * PI * freq * 2.0 * t)
                raw[i] += (wave * env * weight).toFloat()
            }
        }
        applyEnvelope(raw, attackMs = 2.5f, releaseMs = 36f)
        return normalizeToPcm(raw, gain = 0.2f)
    }

    private fun synthError(): ShortArray {
        val length = (SAMPLE_RATE * 0.22f).toInt()
        val raw = FloatArray(length) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            val freq = if (t < 0.09) 246.94 else 196.0
            val localT = if (t < 0.09) t else t - 0.09
            val env = exp(-localT * 15.0)
            (sin(2.0 * PI * freq * localT) + 0.18 * sin(2.0 * PI * freq * 2.0 * localT)).toFloat() * env.toFloat()
        }
        applyEnvelope(raw, attackMs = 4f, releaseMs = 24f)
        return normalizeToPcm(raw, gain = 0.15f)
    }

    private fun applyEnvelope(raw: FloatArray, attackMs: Float, releaseMs: Float) {
        val attackSamples = (SAMPLE_RATE * attackMs / 1000f).toInt().coerceAtLeast(1)
        val releaseSamples = (SAMPLE_RATE * releaseMs / 1000f).toInt().coerceAtLeast(1)
        for (i in raw.indices) {
            val attackFactor = if (i < attackSamples) i.toFloat() / attackSamples else 1f
            val releaseFactor = if (i > raw.lastIndex - releaseSamples) {
                (raw.lastIndex - i).toFloat() / releaseSamples
            } else {
                1f
            }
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
fun rememberScanStageSound(enabled: Boolean): ScanStageSound {
    val sound = remember { ScanStageSound() }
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
