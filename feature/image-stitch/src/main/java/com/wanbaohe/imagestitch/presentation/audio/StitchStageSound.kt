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

package com.wanbaohe.imagestitch.presentation.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

enum class StitchSoundCue {
    SEAM_TICK,
    PAPER_FLIP,
    PAPER_DROP,
    EXPORT_SUCCESS,
}

object StitchStageSound {
    private const val SAMPLE_RATE = 44100
    private const val MAX_DURATION_MS = 520
    private const val BUFFER_SAMPLES = SAMPLE_RATE * MAX_DURATION_MS / 1000
    private const val VOICES_PER_CUE = 2
    private const val GAIN = 0.32f

    private val lock = Any()
    private val cursors = IntArray(StitchSoundCue.entries.size)
    private val lastPlayMs = LongArray(StitchSoundCue.entries.size)
    private var clients = 0
    private var workerScope: CoroutineScope? = null

    @Volatile
    private var tracks: Map<StitchSoundCue, List<AudioTrack>> = emptyMap()

    private val _soundEnabled = mutableStateOf(true)
    var soundEnabled: Boolean
        get() = _soundEnabled.value
        set(value) {
            _soundEnabled.value = value
            if (!value) stopAll()
        }

    fun acquire() {
        val scope = synchronized(lock) {
            clients++
            if (workerScope != null) {
                null
            } else {
                CoroutineScope(SupervisorJob() + Dispatchers.Default).also { workerScope = it }
            }
        }
        scope?.launch { buildTracks(scope) }
    }

    fun release() {
        val toRelease: List<AudioTrack>
        synchronized(lock) {
            if (clients > 0) clients--
            if (clients > 0) return
            workerScope?.cancel()
            workerScope = null
            toRelease = tracks.values.flatten()
            tracks = emptyMap()
        }
        toRelease.forEach(::releaseTrack)
    }

    fun stopAll() {
        val snapshot = tracks.values.flatten()
        snapshot.forEach { track ->
            runAudioOp {
                if (track.playState != AudioTrack.PLAYSTATE_STOPPED) track.stop()
            }
            runAudioOp { track.setPlaybackHeadPosition(0) }
        }
    }

    fun play(cue: StitchSoundCue) {
        if (!soundEnabled) return
        val now = SystemClock.elapsedRealtime()
        val minGap = if (cue == StitchSoundCue.SEAM_TICK) 55L else 90L
        val track = synchronized(lock) {
            if (!soundEnabled || now - lastPlayMs[cue.ordinal] < minGap) return
            val pool = tracks[cue].orEmpty()
            if (pool.isEmpty()) return
            lastPlayMs[cue.ordinal] = now
            val idx = cursors[cue.ordinal] % pool.size
            cursors[cue.ordinal] = (cursors[cue.ordinal] + 1) % Int.MAX_VALUE
            pool[idx]
        }
        runAudioOp { track.setVolume(GAIN) }
        runAudioOp {
            if (track.playState != AudioTrack.PLAYSTATE_STOPPED) track.stop()
        }
        runAudioOp { track.setPlaybackHeadPosition(0) }
        runAudioOp { track.play() }
    }

    private fun buildTracks(scope: CoroutineScope) {
        val pcmMap = mapOf(
            StitchSoundCue.SEAM_TICK to padPcm(synthesizeSeamTick()),
            StitchSoundCue.PAPER_FLIP to padPcm(synthesizePaperFlip()),
            StitchSoundCue.PAPER_DROP to padPcm(synthesizePaperDrop()),
            StitchSoundCue.EXPORT_SUCCESS to padPcm(synthesizeExportChord()),
        )
        val built = mutableMapOf<StitchSoundCue, List<AudioTrack>>()
        for ((cue, pcm) in pcmMap) {
            val list = mutableListOf<AudioTrack>()
            for (i in 0 until VOICES_PER_CUE) {
                if (!scope.isActive) {
                    list.forEach(::releaseTrack)
                    built.values.flatten().forEach(::releaseTrack)
                    return
                }
                val track = runCatching {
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
                        .setBufferSizeInBytes(BUFFER_SAMPLES * 2)
                        .setTransferMode(AudioTrack.MODE_STATIC)
                        .build()
                }.getOrNull()

                if (track != null) {
                    val written = runCatching {
                        track.write(pcm, 0, pcm.size)
                    }.getOrDefault(-1)
                    if (written == pcm.size && track.state == AudioTrack.STATE_INITIALIZED) {
                        list.add(track)
                    } else {
                        releaseTrack(track)
                    }
                }
            }
            if (list.isNotEmpty()) built[cue] = list
        }

        val keep = synchronized(lock) {
            if (built.isNotEmpty() && scope.isActive && clients > 0 && workerScope === scope) {
                tracks = built
                true
            } else {
                if (workerScope === scope) workerScope = null
                false
            }
        }
        if (!keep) built.values.flatten().forEach(::releaseTrack)
    }

    private fun padPcm(source: ShortArray): ShortArray {
        if (source.size >= BUFFER_SAMPLES) return source.copyOf(BUFFER_SAMPLES)
        return ShortArray(BUFFER_SAMPLES).also { source.copyInto(it) }
    }

    private fun synthesizeSeamTick(): ShortArray {
        val n = SAMPLE_RATE * 45 / 1000
        val out = FloatArray(n)
        for (i in 0 until n) {
            val t = i.toFloat() / SAMPLE_RATE
            val env = (1f - exp(-t / 0.0015f)) * exp(-t / 0.011f)
            out[i] = (sin(2f * PI.toFloat() * 1760f * t) * 0.7f +
                sin(2f * PI.toFloat() * 2640f * t) * 0.3f) * env
        }
        return normalize(out)
    }

    private fun synthesizePaperFlip(): ShortArray {
        val n = SAMPLE_RATE * 135 / 1000
        val random = Random(77L)
        val out = FloatArray(n)
        var low = 0f
        var band = 0f
        for (i in 0 until n) {
            val t = i.toFloat() / SAMPLE_RATE
            val p = i.toFloat() / n
            val f = (2f * sin(PI.toFloat() * (2400f - 900f * p) / SAMPLE_RATE)).coerceAtMost(0.9f)
            val noise = random.nextFloat() * 2f - 1f
            low += f * band
            val high = noise - low - 0.58f * band
            band += f * high
            val attack = (t / 0.014f).coerceIn(0f, 1f)
            val body = sin(PI.toFloat() * p)
            val env = attack * body * body
            out[i] = band * env * 2.4f + sin(2f * PI.toFloat() * 165f * t) * exp(-t / 0.012f) * 0.16f
        }
        return normalize(out)
    }

    private fun synthesizePaperDrop(): ShortArray {
        val n = SAMPLE_RATE * 150 / 1000
        val random = Random(91L)
        val out = FloatArray(n)
        var low = 0f
        var band = 0f
        var phase = 0f
        for (i in 0 until n) {
            val t = i.toFloat() / SAMPLE_RATE
            val freq = 210f * exp(-t / 0.035f) + 115f
            phase += 2f * PI.toFloat() * freq / SAMPLE_RATE
            val thud = sin(phase) * exp(-t / 0.028f) * (1f - exp(-t / 0.001f)) * 0.65f
            val f = (2f * sin(PI.toFloat() * 1500f / SAMPLE_RATE)).coerceAtMost(0.8f)
            val noise = random.nextFloat() * 2f - 1f
            low += f * band
            val high = noise - low - 0.6f * band
            band += f * high
            val rustle = band * exp(-t / 0.045f) * 1.4f
            out[i] = thud + rustle
        }
        return normalize(out)
    }

    private fun synthesizeExportChord(): ShortArray {
        val n = SAMPLE_RATE * 480 / 1000
        val notes = listOf(
            Triple(523.25f, 0.000f, 0.30f),
            Triple(659.25f, 0.075f, 0.26f),
            Triple(783.99f, 0.150f, 0.25f),
            Triple(1046.50f, 0.230f, 0.20f),
        )
        val out = FloatArray(n)
        for (i in 0 until n) {
            val t = i.toFloat() / SAMPLE_RATE
            var v = 0f
            for ((freq, start, amp) in notes) {
                val local = t - start
                if (local >= 0f) {
                    val env = (1f - exp(-local / 0.006f)) * exp(-local / 0.145f)
                    v += amp * env * (
                        sin(2f * PI.toFloat() * freq * local) * 0.78f +
                            sin(2f * PI.toFloat() * freq * 2f * local) * 0.16f +
                            sin(2f * PI.toFloat() * freq * 3f * local) * 0.06f
                        )
                }
            }
            out[i] = v
        }
        return normalize(out)
    }

    private fun normalize(raw: FloatArray): ShortArray {
        var peak = 0.0001f
        for (v in raw) peak = maxOf(peak, abs(v))
        val out = ShortArray(raw.size)
        for (i in raw.indices) {
            out[i] = (raw[i] / peak * 0.9f * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private inline fun runAudioOp(block: () -> Unit) {
        try {
            block()
        } catch (_: Exception) {
        }
    }

    private fun releaseTrack(track: AudioTrack) {
        runAudioOp {
            if (track.state == AudioTrack.STATE_INITIALIZED && track.playState != AudioTrack.PLAYSTATE_STOPPED) {
                track.stop()
            }
        }
        runAudioOp { track.release() }
    }
}
