/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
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

package com.wanbaohe.gradientmaker.presentation.audio

import android.graphics.Color as AndroidColor
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.SystemClock
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

internal class GradientStageSound {
    private val executor = ThreadPoolExecutor(
        1,
        1,
        0L,
        TimeUnit.MILLISECONDS,
        LinkedBlockingQueue<Runnable>()
    )

    private val tracks = arrayOfNulls<AudioTrack>(VOICE_COUNT)
    private val busyUntilMs = LongArray(VOICE_COUNT)
    private var voiceCursor = 0
    private var bank: Array<ShortArray>? = null

    @Volatile
    private var enabled = true

    @Volatile
    private var active = true

    @Volatile
    private var released = false

    @Volatile
    private var lastTickMs = 0L

    init {
        executor.execute {
            if (released) return@execute
            val built = Array(BANK_SIZE) { ShortArray(SAMPLE_FRAMES) }
            for (i in 0 until PENTATONIC_PITCHES) {
                built[i] = synthesizePluck(pitchForScaleIndex(i))
            }
            built[INDEX_TICK] = synthesizeTick()
            built[INDEX_ADD] = synthesizeSequence(listOf(659.25 to 0.0, 987.77 to 0.045), decay = 11.0, gain = 0.42f)
            built[INDEX_REMOVE] = synthesizeSequence(listOf(329.63 to 0.0, 246.94 to 0.045), decay = 13.0, gain = 0.38f)
            built[INDEX_LINEAR] = synthesizeSequence(listOf(523.25 to 0.0, 698.46 to 0.018), decay = 9.0, gain = 0.36f)
            built[INDEX_RADIAL] = synthesizeSequence(listOf(523.25 to 0.0, 880.0 to 0.018), decay = 9.0, gain = 0.36f)
            built[INDEX_SWEEP] = synthesizeSequence(listOf(523.25 to 0.0, 659.25 to 0.02, 783.99 to 0.04), decay = 8.0, gain = 0.32f)
            built[INDEX_MESH] = synthesizeSequence(listOf(523.25 to 0.0, 698.46 to 0.03, 783.99 to 0.06), decay = 7.5, gain = 0.32f)
            built[INDEX_PRESET] = synthesizeSequence(
                listOf(523.25 to 0.0, 659.25 to 0.045, 783.99 to 0.09, 987.77 to 0.135, 1174.66 to 0.18),
                decay = 6.5,
                gain = 0.30f,
            )
            built[INDEX_SUCCESS] = synthesizeSequence(
                listOf(392.0 to 0.0, 523.25 to 0.06, 659.25 to 0.12, 783.99 to 0.18),
                decay = 6.0,
                gain = 0.36f,
            )
            built[INDEX_IMMERSIVE] = synthesizeSequence(listOf(587.33 to 0.0, 880.0 to 0.05), decay = 7.0, gain = 0.24f)
            bank = built
            for (slot in 0 until VOICE_COUNT) {
                tracks[slot] = buildPersistentTrack(built[INDEX_IMMERSIVE])
            }
            if (released) releaseAllTracksOnAudioThread()
        }
    }

    fun setEnabled(value: Boolean) {
        enabled = value
        if (!value) enqueueStopAllVoices()
    }

    fun setActive(value: Boolean) {
        active = value
        if (!value) enqueueStopAllVoices()
    }

    fun playStopColor(color: Color) {
        if (!canPlay()) return
        val hsv = FloatArray(3)
        AndroidColor.colorToHSV(color.toArgb(), hsv)
        val pitch = (hsv[0] / 360f * PENTATONIC_PITCHES).toInt().coerceIn(0, PENTATONIC_PITCHES - 1)
        enqueuePlay(pitch, BUSY_PLUCK_MS, staleLimitMs = 180L)
    }

    fun playTick() {
        if (!canPlay()) return
        val now = SystemClock.uptimeMillis()
        if (now - lastTickMs < TICK_MIN_INTERVAL_MS) return
        lastTickMs = now
        enqueuePlay(INDEX_TICK, BUSY_TICK_MS, staleLimitMs = 90L)
    }

    fun playAddStop() = enqueuePlay(INDEX_ADD, BUSY_SHORT_MS, staleLimitMs = 250L)
    fun playRemoveStop() = enqueuePlay(INDEX_REMOVE, BUSY_SHORT_MS, staleLimitMs = 250L)
    fun playPreset() = enqueuePlay(INDEX_PRESET, BUSY_CHORD_MS, staleLimitMs = 400L)
    fun playExportSuccess() = enqueuePlay(INDEX_SUCCESS, BUSY_CHORD_MS, staleLimitMs = 1500L)
    fun playToggleUi() = enqueuePlay(INDEX_IMMERSIVE, BUSY_SHORT_MS, staleLimitMs = 300L)

    fun playGradientType(index: Int) {
        val target = when (index) {
            0 -> INDEX_LINEAR
            1 -> INDEX_RADIAL
            else -> INDEX_SWEEP
        }
        enqueuePlay(target, BUSY_SHORT_MS, staleLimitMs = 250L)
    }

    fun playMeshToggle(mesh: Boolean) {
        enqueuePlay(if (mesh) INDEX_MESH else INDEX_LINEAR, BUSY_SHORT_MS, staleLimitMs = 250L)
    }

    fun release() {
        if (released) return
        released = true
        enabled = false
        active = false
        try {
            executor.execute { releaseAllTracksOnAudioThread() }
            executor.shutdown()
        } catch (_: RejectedExecutionException) {
        }
    }

    private fun canPlay(): Boolean = enabled && active && !released

    private fun enqueueStopAllVoices() {
        if (released) return
        try {
            executor.execute { stopAllVoicesOnAudioThread() }
        } catch (_: RejectedExecutionException) {
        }
    }

    private fun enqueuePlay(bankIndex: Int, busyMs: Long, staleLimitMs: Long) {
        if (!canPlay()) return
        if (executor.queue.size >= MAX_PENDING_TASKS) return
        val submittedAt = SystemClock.uptimeMillis()
        try {
            executor.execute {
                if (!canPlay()) return@execute
                if (SystemClock.uptimeMillis() - submittedAt > staleLimitMs) return@execute
                val pcm = bank?.getOrNull(bankIndex) ?: return@execute
                val slot = findFreeSlot()
                if (prepareVoice(slot, pcm)) {
                    val track = tracks[slot] ?: return@execute
                    try {
                        track.play()
                        busyUntilMs[slot] = SystemClock.uptimeMillis() + busyMs
                    } catch (_: RuntimeException) {
                        busyUntilMs[slot] = 0L
                        stopVoice(slot)
                    }
                }
            }
        } catch (_: RejectedExecutionException) {
        }
    }

    private fun findFreeSlot(): Int {
        val now = SystemClock.uptimeMillis()
        for (i in 0 until VOICE_COUNT) {
            val idx = (voiceCursor + i) % VOICE_COUNT
            if (busyUntilMs[idx] <= now) {
                voiceCursor = (idx + 1) % VOICE_COUNT
                return idx
            }
        }
        val idx = voiceCursor
        voiceCursor = (voiceCursor + 1) % VOICE_COUNT
        return idx
    }

    private fun prepareVoice(slot: Int, pcm: ShortArray): Boolean {
        val track = tracks[slot] ?: return false
        stopVoice(slot)
        if (!canPlay() || track.state == AudioTrack.STATE_UNINITIALIZED) return false
        return try {
            val written = track.write(pcm, 0, SAMPLE_FRAMES)
            if (written != SAMPLE_FRAMES || !canPlay()) return false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                runCatching { track.reloadStaticData() }
            }
            runCatching { track.setPlaybackHeadPosition(0) }
            track.state == AudioTrack.STATE_INITIALIZED && canPlay()
        } catch (_: RuntimeException) {
            false
        }
    }

    private fun buildPersistentTrack(initialPcm: ShortArray): AudioTrack? {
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
                .setBufferSizeInBytes(SAMPLE_FRAMES * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
        } catch (_: RuntimeException) {
            return null
        }
        val ready = try {
            track.state != AudioTrack.STATE_UNINITIALIZED &&
                track.write(initialPcm, 0, SAMPLE_FRAMES) == SAMPLE_FRAMES &&
                track.state == AudioTrack.STATE_INITIALIZED
        } catch (_: RuntimeException) {
            false
        }
        if (ready) return track
        try {
            track.release()
        } catch (_: RuntimeException) {
        }
        return null
    }

    private fun stopAllVoicesOnAudioThread() {
        for (slot in 0 until VOICE_COUNT) stopVoice(slot)
    }

    private fun stopVoice(slot: Int) {
        busyUntilMs[slot] = 0L
        try {
            tracks[slot]?.stop()
        } catch (_: RuntimeException) {
        }
    }

    private fun releaseAllTracksOnAudioThread() {
        for (slot in 0 until VOICE_COUNT) {
            stopVoice(slot)
            val track = tracks[slot] ?: continue
            tracks[slot] = null
            try {
                track.release()
            } catch (_: RuntimeException) {
            }
        }
        busyUntilMs.fill(0L)
    }

    private fun pitchForScaleIndex(index: Int): Double {
        val octave = index / PENTATONIC_OFFSETS.size
        val degree = index % PENTATONIC_OFFSETS.size
        val midi = BASE_MIDI + octave * 12 + PENTATONIC_OFFSETS[degree]
        return 440.0 * 2.0.pow((midi - 69).toDouble() / 12.0)
    }

    private fun synthesizePluck(frequencyHz: Double): ShortArray {
        val pcm = ShortArray(SAMPLE_FRAMES)
        val attackSamples = (SAMPLE_RATE * 0.004).toInt()
        val omega = 2.0 * PI * frequencyHz / SAMPLE_RATE
        for (i in 0 until SAMPLE_FRAMES) {
            val t = i.toDouble() / SAMPLE_RATE
            val env = if (i < attackSamples) sin(i.toDouble() / attackSamples * PI * 0.5) else 1.0
            val fade = ((SAMPLE_FRAMES - 1 - i).toDouble() / (SAMPLE_RATE * 0.03)).coerceIn(0.0, 1.0)
            val body = sin(omega * i) * exp(-t * 13.0)
            val harmonic = sin(2.0 * omega * i + 0.2) * 0.22 * exp(-t * 28.0)
            val air = sin(3.0 * omega * i) * 0.08 * exp(-t * 45.0)
            pcm[i] = ((body + harmonic + air) * env * fade * 0.5).coerceIn(-1.0, 1.0)
                .let { (it * Short.MAX_VALUE).toInt().toShort() }
        }
        return pcm
    }

    private fun synthesizeSequence(
        notes: List<Pair<Double, Double>>,
        decay: Double,
        gain: Float,
    ): ShortArray {
        val pcm = ShortArray(SAMPLE_FRAMES)
        val attack = (SAMPLE_RATE * 0.005).toInt()
        for (i in 0 until SAMPLE_FRAMES) {
            var sum = 0.0
            val t = i.toDouble() / SAMPLE_RATE
            for ((freq, startSec) in notes) {
                val localT = t - startSec
                if (localT <= 0.0) continue
                val idx = (localT * SAMPLE_RATE).toInt()
                val env = if (idx < attack) sin(idx.toDouble() / attack * PI * 0.5) else 1.0
                val decayEnv = exp(-localT * decay) * env
                sum += (sin(2.0 * PI * freq * localT) * 0.8 + sin(4.0 * PI * freq * localT) * 0.16 * exp(-localT * 20.0)) * decayEnv
            }
            val fade = ((SAMPLE_FRAMES - 1 - i).toDouble() / (SAMPLE_RATE * 0.04)).coerceIn(0.0, 1.0)
            pcm[i] = (sum * gain * fade).coerceIn(-1.0, 1.0).let { (it * Short.MAX_VALUE).toInt().toShort() }
        }
        return pcm
    }

    private fun synthesizeTick(): ShortArray {
        val pcm = ShortArray(SAMPLE_FRAMES)
        val duration = (SAMPLE_RATE * 0.028).toInt()
        for (i in 0 until duration) {
            val t = i.toDouble() / SAMPLE_RATE
            val env = exp(-t * 150.0)
            val v = (sin(2.0 * PI * 2350.0 * t) * 0.7 + sin(2.0 * PI * 3520.0 * t) * 0.3) * env * 0.24
            pcm[i] = (v.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return pcm
    }

    companion object {
        private const val SAMPLE_RATE = 44100
        private const val SAMPLE_FRAMES = 22050
        private const val VOICE_COUNT = 8
        private const val PENTATONIC_PITCHES = 15

        private const val INDEX_TICK = 15
        private const val INDEX_ADD = 16
        private const val INDEX_REMOVE = 17
        private const val INDEX_LINEAR = 18
        private const val INDEX_RADIAL = 19
        private const val INDEX_SWEEP = 20
        private const val INDEX_MESH = 21
        private const val INDEX_PRESET = 22
        private const val INDEX_SUCCESS = 23
        private const val INDEX_IMMERSIVE = 24
        private const val BANK_SIZE = 25

        private const val BUSY_TICK_MS = 70L
        private const val BUSY_PLUCK_MS = 260L
        private const val BUSY_SHORT_MS = 380L
        private const val BUSY_CHORD_MS = 520L
        private const val TICK_MIN_INTERVAL_MS = 50L
        private const val MAX_PENDING_TASKS = 12
        private const val BASE_MIDI = 60
        private val PENTATONIC_OFFSETS = intArrayOf(0, 2, 4, 7, 9)
    }
}
