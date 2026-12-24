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
 * Subtle, theme-adaptive atmospheric resonance canvas sitting behind the piano stage.
 *
 * Renders delicate breathing harmonic aura rings linked to active MIDI notes (pitch maps
 * horizontally across the stage) so every chord illuminates the screen in the user's
 * current Material 3 theme palette without heavy borders or visual clutter.
 */
@Composable
fun PianoAtmosphereCanvas(
    audioEngine: PianoAudioEngine,
    modifier: Modifier = Modifier,
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary

    var frameNanos by remember { mutableLongStateOf(0L) }
    LaunchedEffect(audioEngine) {
        while (true) {
            withFrameNanos { nanos ->
                frameNanos = nanos
            }
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val t = (frameNanos / 1_000_000_000.0).toFloat()
        val energyArr = audioEngine.noteEnergy

        // Subtle ambient breathing glow in center even when idle
        val idleBreath = (0.5f + 0.5f * sin(t * 0.7f)) * 0.035f
        val peak = audioEngine.waveformPeak.coerceIn(0f, 1f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primary.copy(alpha = 0.055f + idleBreath + peak * 0.08f),
                    Color.Transparent,
                ),
                center = Offset(w * 0.5f, h * 0.24f),
                radius = w * (0.62f + peak * 0.14f),
            ),
            radius = w * (0.62f + peak * 0.14f),
            center = Offset(w * 0.5f, h * 0.24f),
        )

        // Per-note harmonic halo arcs across the resonance stage
        val minMidi = 36
        val span = 60f
        for (m in minMidi..96) {
            val e = energyArr[m]
            if (e < 0.02f) continue
            val xNorm = ((m - minMidi) / span).coerceIn(0f, 1f)
            val cx = w * (0.06f + 0.88f * xNorm)
            val cy = h * (0.28f - (e * 0.04f))
            val tint = when (m % 3) {
                0 -> primary
                1 -> secondary
                else -> tertiary
            }
            val radius = (36f + e * 140f) * (w / 420f).coerceIn(0.75f, 1.4f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        tint.copy(alpha = (e * 0.20f).coerceAtMost(0.24f)),
                        tint.copy(alpha = (e * 0.06f).coerceAtMost(0.08f)),
                        Color.Transparent,
                    ),
                    center = Offset(cx, cy),
                    radius = radius,
                ),
                radius = radius,
                center = Offset(cx, cy),
            )
            // Delicate concentric acoustic ring
            drawCircle(
                color = tint.copy(alpha = (e * 0.26f).coerceAtMost(0.30f)),
                radius = radius * (0.48f + (1f - e) * 0.35f),
                center = Offset(cx, cy),
                style = Stroke(width = 1.2f),
            )
        }
    }
}

/**
 * Minimal real-time oscilloscope reading directly from the synthesizer's lock-free ring buffer.
 * Zero allocations on the draw path.
 */
@Composable
fun PianoWaveformScope(
    audioEngine: PianoAudioEngine,
    modifier: Modifier = Modifier,
) {
    val primary = MaterialTheme.colorScheme.primary
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val path = remember { Path() }
    var frameNanos by remember { mutableLongStateOf(0L) }

    LaunchedEffect(audioEngine) {
        while (true) {
            withFrameNanos { nanos ->
                frameNanos = nanos
            }
        }
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val midY = h * 0.5f
        val samples = audioEngine.waveformBuffer
        val count = samples.size
        val peak = audioEngine.waveformPeak.coerceIn(0f, 1f)
        val t = (frameNanos / 1_000_000_000.0).toFloat()

        path.reset()
        val stepX = w / (count - 1).coerceAtLeast(1)
        val amp = h * 0.42f

        for (i in 0 until count) {
            val x = i * stepX
            val norm = i.toFloat() / (count - 1).coerceAtLeast(1)
            val window = sin(norm * PI).toFloat()
            val y = if (peak > 0.008f) {
                midY - samples[i] * amp * (0.55f + window * 0.65f)
            } else {
                // Calm living baseline wave when idle
                midY + sin(norm * PI * 3.0 + t * 1.4).toFloat() * (h * 0.06f) * window
            }
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }

        drawPath(
            path = path,
            color = if (peak > 0.01f) {
                primary.copy(alpha = (0.45f + peak * 0.5f).coerceAtMost(0.95f))
            } else {
                onSurfaceVariant.copy(alpha = 0.28f)
            },
            style = Stroke(width = if (peak > 0.01f) 2.2f else 1.4f, cap = StrokeCap.Round),
        )
    }
}
