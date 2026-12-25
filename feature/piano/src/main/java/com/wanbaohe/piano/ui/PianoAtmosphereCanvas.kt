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

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import com.wanbaohe.piano.audio.PianoAudioEngine
import kotlin.math.PI
import kotlin.math.sin

/**
 * Lightweight 2D fallback harmonic resonance canvas used when the OpenGL ES 3.0 3D stage
 * is disabled by preference or unavailable.
 *
 * Runs an on-demand frame loop keyed on [activeMidis]: sleeps at 0fps when no notes or
 * reverb tails are sounding, eliminating idle battery drain.
 */
@Composable
fun PianoAtmosphereCanvas(
    audioEngine: PianoAudioEngine,
    activeMidis: Set<Int>,
    modifier: Modifier = Modifier,
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val currentActive by rememberUpdatedState(activeMidis)

    var frameNanos by remember { mutableLongStateOf(0L) }
    LaunchedEffect(audioEngine, activeMidis) {
        var quietFrames = 0
        while (true) {
            withFrameNanos { nanos ->
                frameNanos = nanos
            }
            val sounding = currentActive.isNotEmpty() || audioEngine.waveformPeak > 0.004f
            if (sounding) {
                quietFrames = 0
            } else {
                quietFrames++
                if (quietFrames > 45) break
            }
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val energyArr = audioEngine.noteEnergy
        val peak = audioEngine.waveformPeak.coerceIn(0f, 1f)
        @Suppress("UNUSED_VARIABLE")
        val tick = frameNanos

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primary.copy(alpha = 0.08f + peak * 0.11f),
                    Color.Transparent,
                ),
                center = Offset(w * 0.5f, h * 0.22f),
                radius = w * (0.58f + peak * 0.14f),
            ),
            radius = w * (0.58f + peak * 0.14f),
            center = Offset(w * 0.5f, h * 0.22f),
        )

        val minMidi = 36
        val span = 60f
        for (m in minMidi..96) {
            val e = energyArr[m]
            if (e < 0.02f) continue
            val xNorm = ((m - minMidi) / span).coerceIn(0f, 1f)
            val cx = w * (0.06f + 0.88f * xNorm)
            val cy = h * (0.24f - (e * 0.04f))
            val tint = when (m % 3) {
                0 -> primary
                1 -> secondary
                else -> tertiary
            }
            val radius = (36f + e * 135f) * (w / 420f).coerceIn(0.75f, 1.4f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        tint.copy(alpha = (e * 0.22f).coerceAtMost(0.26f)),
                        tint.copy(alpha = (e * 0.06f).coerceAtMost(0.08f)),
                        Color.Transparent,
                    ),
                    center = Offset(cx, cy),
                    radius = radius,
                ),
                radius = radius,
                center = Offset(cx, cy),
            )
            drawCircle(
                color = tint.copy(alpha = (e * 0.28f).coerceAtMost(0.32f)),
                radius = radius * (0.48f + (1f - e) * 0.35f),
                center = Offset(cx, cy),
                style = Stroke(width = 1.2f),
            )
        }
    }
}

/**
 * Minimal real-time oscilloscope reading from the synthesizer's lock-free ring buffer.
 * Zero idle redraws once audio output settles.
 */
@Composable
fun PianoWaveformScope(
    audioEngine: PianoAudioEngine,
    activeMidis: Set<Int>,
    modifier: Modifier = Modifier,
) {
    val primary = MaterialTheme.colorScheme.primary
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val path = remember { Path() }
    val currentActive by rememberUpdatedState(activeMidis)
    var frameNanos by remember { mutableLongStateOf(0L) }

    LaunchedEffect(audioEngine, activeMidis) {
        var quietFrames = 0
        while (true) {
            withFrameNanos { nanos ->
                frameNanos = nanos
            }
            if (currentActive.isNotEmpty() || audioEngine.waveformPeak > 0.005f) {
                quietFrames = 0
            } else {
                quietFrames++
                if (quietFrames > 30) break
            }
        }
    }

    Canvas(modifier = modifier) {
        @Suppress("UNUSED_VARIABLE")
        val tick = frameNanos
        val w = size.width
        val h = size.height
        val midY = h * 0.5f
        val samples = audioEngine.waveformBuffer
        val count = samples.size
        val peak = audioEngine.waveformPeak.coerceIn(0f, 1f)

        path.reset()
        val stepX = w / (count - 1).coerceAtLeast(1)
        val amp = h * 0.44f

        for (i in 0 until count) {
            val x = i * stepX
            val norm = i.toFloat() / (count - 1).coerceAtLeast(1)
            val window = sin(norm * PI).toFloat()
            val y = if (peak > 0.008f) {
                midY - samples[i] * amp * (0.55f + window * 0.65f)
            } else {
                midY
            }
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }

        drawPath(
            path = path,
            color = if (peak > 0.01f) {
                primary.copy(alpha = (0.48f + peak * 0.48f).coerceAtMost(0.95f))
            } else {
                onSurfaceVariant.copy(alpha = 0.24f)
            },
            style = Stroke(width = if (peak > 0.01f) 2.0f else 1.1f, cap = StrokeCap.Round),
        )
    }
}
