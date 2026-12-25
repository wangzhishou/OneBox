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

package com.wanbaohe.piano.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.wanbaohe.piano.audio.PianoAudioEngine
import com.wanbaohe.piano.model.PianoTimbre
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Binary payload encoder for the C++ OpenGL ES 3.0 `piano_stage` 3D scene.
 */
internal object PianoStageProtocol {
    const val SCENE_ID = "piano_stage"
    const val VISIBLE_SLOTS = 25
    const val WAVE_SAMPLES = 32

    const val CMD_SET_THEME = 256
    const val CMD_SET_CONFIG = 257
    const val CMD_SET_AUDIO_FRAME = 258
    const val CMD_TRIGGER_STRIKE = 259

    fun encodeTheme(scheme: ColorScheme): ByteArray {
        val isDark = if (scheme.surface.luminance() < 0.5f) 1f else 0f
        fun ByteBuffer.putRgb(c: Color): ByteBuffer = putFloat(c.red).putFloat(c.green).putFloat(c.blue)
        return ByteBuffer.allocate(64).order(ByteOrder.LITTLE_ENDIAN)
            .putRgb(scheme.primary)
            .putRgb(scheme.secondary)
            .putRgb(scheme.tertiary)
            .putRgb(scheme.surface)
            .putRgb(scheme.onSurface)
            .putFloat(isDark)
            .array()
    }

    fun encodeConfig(
        timbre: PianoTimbre,
        sustainEnabled: Boolean,
        reverbAmount: Float,
        stageBottom: Float,
        visibleSemitones: Int,
    ): ByteArray = ByteBuffer.allocate(20).order(ByteOrder.LITTLE_ENDIAN)
        .putInt(timbre.ordinal)
        .putFloat(if (sustainEnabled) 1f else 0f)
        .putFloat((reverbAmount / 0.75f).coerceIn(0f, 1f))
        .putFloat(stageBottom.coerceIn(0.12f, 0.85f))
        .putFloat(visibleSemitones.coerceIn(12, 25).toFloat())
        .array()

    fun encodeStrike(slotIndex: Int, velocity: Float): ByteArray =
        ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(slotIndex.coerceIn(0, VISIBLE_SLOTS - 1))
            .putFloat(velocity.coerceIn(0.15f, 1f))
            .array()

    fun encodeAudioFrame(
        audioEngine: PianoAudioEngine,
        startMidi: Int,
        visibleSemitones: Int,
        scratch: ByteArray,
    ): ByteArray {
        val buf = ByteBuffer.wrap(scratch).order(ByteOrder.LITTLE_ENDIAN)
        buf.putFloat(audioEngine.waveformPeak.coerceIn(0f, 1f))

        val energy = audioEngine.noteEnergy
        val span = visibleSemitones.coerceIn(1, VISIBLE_SLOTS)
        for (i in 0 until VISIBLE_SLOTS) {
            val v = if (i < span) {
                val midi = startMidi + i
                if (midi in energy.indices) energy[midi].coerceIn(0f, 1f) else 0f
            } else {
                0f
            }
            buf.putFloat(v)
        }

        val wave = audioEngine.waveformBuffer
        val stride = (wave.size / WAVE_SAMPLES).coerceAtLeast(1)
        for (i in 0 until WAVE_SAMPLES) {
            val idx = (i * stride).coerceAtMost(wave.lastIndex)
            buf.putFloat(wave[idx].coerceIn(-1f, 1f))
        }
        return scratch
    }

    const val AUDIO_FRAME_BYTES = 4 + (VISIBLE_SLOTS + WAVE_SAMPLES) * 4
}
