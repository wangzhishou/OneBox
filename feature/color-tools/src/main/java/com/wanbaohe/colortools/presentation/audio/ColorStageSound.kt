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

package com.wanbaohe.colortools.presentation.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import android.graphics.Color as AndroidColor

internal class ColorStageSound {
    private val lock = Any()
    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "ColorStageAudio")
    }
    private val voices = arrayOfNulls<AudioTrack>(VOICE_COUNT)

    @Volatile
    private var enabled = true

    @Volatile
    private var active = true

    @Volatile
    private var released = false

    private var nextVoice = 0
    private var samples: Array<ShortArray>? = null

    init {
        executor.execute {
            val generated = Array(PITCH_COUNT) { index -> synthesizePluck(pitchForScaleIndex(index)) }
            synchronized(lock) {
                if (!released) samples = generated
            }
        }
    }

    fun setEnabled(value: Boolean) {
        enabled = value
        if (!value) stopVoicesLocked()
    }

    fun setActive(value: Boolean) {
        active = value
        if (!value) stopVoicesLocked()
    }

    fun playColor(color: Color) {
        if (!enabled || !active || released) return
        val hsv = FloatArray(3)
        AndroidColor.colorToHSV(color.toArgb(), hsv)
        playPentatonicChord(intArrayOf(pitchIndexForHue(hsv[0])))
    }

    fun playHarmony(colors: List<Color>, clickedIndex: Int = 0) {
        if (!enabled || !active || released || colors.isEmpty()) return
        val anchorHue = FloatArray(3).also { hsv ->
            AndroidColor.colorToHSV(colors[clickedIndex.coerceIn(colors.indices)].toArgb(), hsv)
        }[0]
        val root = pitchIndexForHue(anchorHue)
        val degrees = if (colors.size == 2) CHORD_TWO else CHORD_THREE
        val indices = IntArray(degrees.size) { (root + degrees[it]) % PITCH_COUNT }
        playPentatonicChord(indices)
    }

    private fun playPentatonicChord(indices: IntArray) {
        executor.execute {
            synchronized(lock) {
                if (released || !enabled || !active) return@execute
                val generated = samples ?: return@execute
                val readySlots = ArrayList<Int>(MAX_CHORD_VOICES)
                for (pitchIndex in indices.take(MAX_CHORD_VOICES)) {
                    val voiceSlot = nextVoice
                    nextVoice = (nextVoice + 1) % VOICE_COUNT
                    if (prepareVoiceLocked(voiceSlot, generated[pitchIndex.coerceIn(0 until PITCH_COUNT)])) {
                        readySlots.add(voiceSlot)
                    }
                }
                for (slot in readySlots) {
                    val track = voices[slot] ?: continue
                    try {
                        track.play()
                    } catch (_: RuntimeException) {
                        if (voices[slot] === track) releaseVoiceLocked(slot)
                    }
                }
            }
        }
    }

    private fun prepareVoiceLocked(slot: Int, pcm: ShortArray): Boolean {
        releaseVoiceLocked(slot)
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
        }.getOrNull() ?: return false

        val prepared = runCatching {
            if (track.state != AudioTrack.STATE_INITIALIZED) return@runCatching false
            val written = track.write(pcm, 0, pcm.size)
            if (written <= 0) return@runCatching false
            track.setVolume(DEFAULT_VOLUME)
            track.setPlaybackPositionUpdateListener(object : AudioTrack.OnPlaybackPositionUpdateListener {
                override fun onMarkerReached(player: AudioTrack) {
                    ignoreAudioFailure {
                        executor.execute {
                            synchronized(lock) {
                                if (!released && voices[slot] === player) releaseVoiceLocked(slot)
                            }
                        }
                    }
                }

                override fun onPeriodicNotification(player: AudioTrack) = Unit
            })
            track.setNotificationMarkerPosition(pcm.size)
            true
        }.getOrDefault(false)

        if (prepared && !released && enabled && active) {
            voices[slot] = track
            return true
        }
        ignoreAudioFailure { track.release() }
        return false
    }

    private fun ignoreAudioFailure(action: () -> Unit) {
        try {
            action()
        } catch (_: RuntimeException) {
        }
    }

    private fun stopVoicesLocked() {
        synchronized(lock) {
            if (released) return
            for (slot in voices.indices) releaseVoiceLocked(slot)
        }
    }

    private fun releaseVoiceLocked(slot: Int) {
        val track = voices[slot] ?: return
        voices[slot] = null
        ignoreAudioFailure { track.setPlaybackPositionUpdateListener(null) }
        ignoreAudioFailure { track.stop() }
        ignoreAudioFailure { track.release() }
    }

    fun release() {
        synchronized(lock) {
            if (released) return
            released = true
            enabled = false
            active = false
            for (slot in voices.indices) releaseVoiceLocked(slot)
        }
        executor.shutdown()
    }

    private fun pitchIndexForHue(hue: Float): Int {
        val normalized = ((hue % 360f) + 360f) % 360f
        return (normalized / 360f * PITCH_COUNT).toInt().coerceIn(0, PITCH_COUNT - 1)
    }

    private fun pitchForScaleIndex(index: Int): Double {
        val octave = index / PENTATONIC_OFFSETS.size
        val degree = index % PENTATONIC_OFFSETS.size
        val midi = BASE_MIDI + octave * 12 + PENTATONIC_OFFSETS[degree]
        return 440.0 * (midi - 69).toDouble().let { 2.0.pow(it / 12.0) }
    }

    private fun synthesizePluck(frequencyHz: Double): ShortArray {
        val sampleCount = (SAMPLE_RATE * DURATION_SECONDS).toInt()
        val attackSamples = (SAMPLE_RATE * 0.004).toInt()
        val pcm = ShortArray(sampleCount)
        val omega = 2.0 * PI * frequencyHz / SAMPLE_RATE
        for (i in 0 until sampleCount) {
            val t = i.toDouble() / SAMPLE_RATE
            val envelope = if (i < attackSamples) {
                val progress = i.toDouble() / attackSamples
                sin(progress * PI * 0.5)
            } else {
                1.0
            }
            val tailFade = ((sampleCount - 1 - i).toDouble() / (SAMPLE_RATE * 0.025)).coerceIn(0.0, 1.0)
            val body = sin(omega * i) * exp(-t * 15.0)
            val second = sin(2.0 * omega * i + 0.18) * 0.26 * exp(-t * 31.0)
            val third = sin(3.0 * omega * i + 0.35) * 0.11 * exp(-t * 48.0)
            val value = (body + second + third) * envelope * tailFade * 0.68
            pcm[i] = (value.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return pcm
    }

    companion object {
        private const val SAMPLE_RATE = 44100
        private const val VOICE_COUNT = 4
        private const val MAX_CHORD_VOICES = 3
        private const val PITCH_COUNT = 15
        private const val BASE_MIDI = 48
        private const val DEFAULT_VOLUME = 0.17f
        private const val DURATION_SECONDS = 0.24
        private val PENTATONIC_OFFSETS = intArrayOf(0, 2, 4, 6, 9)
        private val CHORD_TWO = intArrayOf(0, 2)
        private val CHORD_THREE = intArrayOf(0, 2, 4)
    }
}
