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

package com.wanbaohe.pdftools.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.SystemClock
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeUp
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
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

object PaperFlipSound {
    private const val SAMPLE_RATE = 44100
    private const val VOICE_COUNT = 4
    private const val MIN_INTERVAL_MS = 80L
    private const val GAIN = 0.12f

    private val lock = Any()
    private var clients = 0
    private var voiceCursor = 0
    private var lastPlayMs = 0L
    private var workerScope: CoroutineScope? = null

    @Volatile
    private var voices: List<AudioTrack> = emptyList()

    var soundEnabled: Boolean by mutableStateOf(true)

    fun acquire() {
        val scope = synchronized(lock) {
            clients++
            if (voices.isNotEmpty() || workerScope != null) {
                null
            } else {
                CoroutineScope(SupervisorJob() + Dispatchers.Default).also { workerScope = it }
            }
        }
        scope?.launch { buildVoices(scope) }
    }

    fun release() {
        val poolToRelease: List<AudioTrack>
        synchronized(lock) {
            if (clients > 0) clients--
            if (clients > 0) return
            workerScope?.cancel()
            workerScope = null
            poolToRelease = voices
            voices = emptyList()
        }
        poolToRelease.forEach(::releaseTrack)
    }

    fun play() {
        if (!soundEnabled) return
        val now = SystemClock.elapsedRealtime()
        val track = synchronized(lock) {
            if (!soundEnabled || now - lastPlayMs < MIN_INTERVAL_MS) return
            val pool = voices
            if (pool.isEmpty()) return
            lastPlayMs = now
            val selected = pool[voiceCursor % pool.size]
            voiceCursor = (voiceCursor + 1) % pool.size
            selected
        }
        runAudioOp { track.setVolume(GAIN) }
        runAudioOp {
            if (track.playState != AudioTrack.PLAYSTATE_STOPPED) {
                track.stop()
            }
        }
        runAudioOp { track.setPlaybackHeadPosition(0) }
        runAudioOp { track.play() }
    }

    private fun buildVoices(scope: CoroutineScope) {
        val variants = listOf(
            synthesizeVariant(
                durationMs = 128,
                startFreq = 2300f,
                endFreq = 1350f,
                tapFreq = 185f,
                flutterHz = 42f,
                seed = 17L,
            ),
            synthesizeVariant(
                durationMs = 106,
                startFreq = 2850f,
                endFreq = 1700f,
                tapFreq = 160f,
                flutterHz = 53f,
                seed = 43L,
            ),
        )
        val built = mutableListOf<AudioTrack>()
        for (i in 0 until VOICE_COUNT) {
            if (!scope.isActive) {
                synchronized(lock) {
                    if (workerScope === scope) workerScope = null
                }
                built.forEach(::releaseTrack)
                return
            }
            val pcm = variants[i % variants.size]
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
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
            }.getOrNull()

            if (track != null && track.state == AudioTrack.STATE_INITIALIZED) {
                val ok = runCatching {
                    track.setVolume(GAIN)
                    track.write(pcm, 0, pcm.size) == pcm.size
                }.getOrDefault(false)
                if (ok) {
                    built.add(track)
                } else {
                    releaseTrack(track)
                }
            } else if (track != null) {
                releaseTrack(track)
            }
        }

        val keep = synchronized(lock) {
            if (built.isNotEmpty() && scope.isActive && clients > 0 && workerScope === scope) {
                voices = built
                true
            } else {
                if (workerScope === scope) workerScope = null
                false
            }
        }
        if (!keep) {
            built.forEach(::releaseTrack)
        }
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

    private fun synthesizeVariant(
        durationMs: Int,
        startFreq: Float,
        endFreq: Float,
        tapFreq: Float,
        flutterHz: Float,
        seed: Long,
    ): ShortArray {
        val count = SAMPLE_RATE * durationMs / 1000
        val random = Random(seed)
        val out = FloatArray(count)
        var low = 0f
        var band = 0f
        var peak = 0.001f

        for (i in 0 until count) {
            val t = i.toFloat() / SAMPLE_RATE
            val progress = i.toFloat() / count
            val freq = (startFreq + (endFreq - startFreq) * progress) / SAMPLE_RATE
            val f = (2f * sin(PI.toFloat() * freq)).coerceAtMost(0.95f)
            val noise = random.nextFloat() * 2f - 1f
            low += f * band
            val high = noise - low - 0.62f * band
            band += f * high

            val attackProgress = (t / 0.012f).coerceIn(0f, 1f)
            val attack = attackProgress * attackProgress * (3f - 2f * attackProgress)
            val body = sin(PI.toFloat() * progress).coerceAtLeast(0f)
            val envelope = attack * (body * body) * (1f + 0.2f * sin(2f * PI.toFloat() * flutterHz * t))

            val slideTap = if (t < 0.045f) {
                sin(2f * PI.toFloat() * tapFreq * t) * exp(-t / 0.009f) * 0.24f
            } else {
                0f
            }
            val settleOffset = t - durationMs / 1000f * 0.58f
            val settleTap = if (settleOffset in 0f..0.04f) {
                sin(2f * PI.toFloat() * (tapFreq * 0.85f) * settleOffset) * exp(-settleOffset / 0.007f) * 0.11f
            } else {
                0f
            }

            val value = band * envelope * 2.2f + slideTap + settleTap
            out[i] = value
            peak = maxOf(peak, abs(value))
        }

        val pcm = ShortArray(count)
        for (i in 0 until count) {
            pcm[i] = (out[i] / peak * 0.92f * Short.MAX_VALUE).toInt().toShort()
        }
        return pcm
    }
}

@Composable
fun PaperFlipSoundHost() {
    DisposableEffect(Unit) {
        PaperFlipSound.acquire()
        onDispose { PaperFlipSound.release() }
    }
}

@Composable
fun PaperFlipSoundToggleButton(modifier: Modifier = Modifier) {
    val soundEnabled = PaperFlipSound.soundEnabled
    GlassIconButton(
        onClick = {
            val next = !PaperFlipSound.soundEnabled
            PaperFlipSound.soundEnabled = next
            if (next) PaperFlipSound.play()
        },
        modifier = modifier,
    ) {
        Icon(
            imageVector = if (soundEnabled) {
                Icons.Outlined.LineVolumeUp
            } else {
                Icons.Outlined.LineVolumeOff
            },
            contentDescription = stringResource(R.string.ui_pdf_stage_paper_sound),
        )
    }
}
