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

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.unit.dp
import com.wanbaohe.piano.model.KeyLabelMode
import com.wanbaohe.piano.model.PianoTheory

/**
 * Tactile, sculpted, multi-touch electronic piano manual rendered on a single [Canvas].
 *
 * Key craft decisions:
 * - Wrapped in [SoundEffectOnInteraction] (enabled = false) so Android never plays tap clicks over notes.
 * - True 10-finger multi-touch + smooth glissando sliding between keys via [pointerInput].
 * - Vertical touch velocity: striking lower on a key produces a fuller, brighter attack.
 * - 100% theme-adaptive Material 3 tonal shading (no harsh #FFFFFF / #000000 flat rectangles).
 * - Refined key depth: subtle fallboard shadow, chamfered black-key top face, pressed glow crest.
 */
@Composable
fun PianoKeybed(
    startOctave: Int,
    octaveCount: Int,
    labelMode: KeyLabelMode,
    activeMidis: Set<Int>,
    guidedMidis: Set<Int>,
    onNoteOn: (midi: Int, velocity: Float) -> Unit,
    onNoteOff: (midi: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val isLight = scheme.surface.luminance() > 0.5f

    // All colors derived organically from MaterialTheme.colorScheme
    val whiteBaseTop = if (isLight) {
        lerp(scheme.surfaceContainerLowest, scheme.surface, 0.25f)
    } else {
        lerp(scheme.surfaceContainerHighest, scheme.onSurface, 0.14f)
    }
    val whiteBaseBottom = if (isLight) {
        lerp(scheme.surfaceContainerLow, scheme.surfaceContainer, 0.45f)
    } else {
        lerp(scheme.surfaceContainerHigh, scheme.onSurface, 0.06f)
    }
    val whitePressedTop = lerp(whiteBaseTop, scheme.primaryContainer, 0.62f)
    val whitePressedBottom = lerp(scheme.primaryContainer, scheme.primary, 0.18f)
    val whiteGuidedTop = lerp(whiteBaseTop, scheme.tertiaryContainer, 0.52f)
    val whiteGuidedBottom = lerp(whiteBaseBottom, scheme.tertiaryContainer, 0.72f)

    // Black key sculpted obsidian/espresso derived from theme tone (never pure flat black)
    val blackBodyTop = if (isLight) {
        lerp(scheme.onSurface, scheme.surfaceTint, 0.14f)
    } else {
        lerp(scheme.surfaceContainerLowest, scheme.surface, 0.35f)
    }
    val blackBodyBottom = if (isLight) {
        lerp(scheme.onSurface, Color.Black, 0.35f)
    } else {
        lerp(scheme.surfaceContainerLowest, Color.Black, 0.55f)
    }
    val blackFaceTop = if (isLight) {
        lerp(blackBodyTop, Color.White, 0.14f)
    } else {
        lerp(scheme.surfaceContainer, scheme.surfaceTint, 0.16f)
    }
    val blackFaceBottom = lerp(blackBodyTop, blackBodyBottom, 0.5f)
    val blackPressedColor = lerp(scheme.primary, scheme.primaryContainer, 0.28f)
    val blackGuidedColor = lerp(scheme.tertiary, scheme.tertiaryContainer, 0.28f)

    val dividerColor = scheme.outlineVariant.copy(alpha = if (isLight) 0.42f else 0.30f)
    val fallboardShadowTop = scheme.scrim.copy(alpha = if (isLight) 0.18f else 0.42f)
    val labelWhiteColor = if (isLight) {
        scheme.onSurfaceVariant.copy(alpha = 0.72f)
    } else {
        scheme.onSurface.copy(alpha = 0.72f)
    }
    val labelWhiteActiveColor = scheme.onPrimaryContainer
    val labelBlackColor = if (isLight) {
        scheme.surface.copy(alpha = 0.72f)
    } else {
        scheme.onSurfaceVariant.copy(alpha = 0.78f)
    }
    val glowAccent = scheme.primary
    val guidedAccent = scheme.tertiary

    val startMidi = (startOctave + 1) * 12 // C of startOctave
    val endMidiInclusive = (startMidi + octaveCount * 12).coerceAtMost(PianoTheory.MAX_MIDI)
    val whiteMidis = remember(startMidi, endMidiInclusive) {
        PianoTheory.whiteKeysInRange(startMidi, endMidiInclusive)
    }
    val whiteCount = whiteMidis.size.coerceAtLeast(1)

    val currentOnNoteOn by rememberUpdatedState(onNoteOn)
    val currentOnNoteOff by rememberUpdatedState(onNoteOff)

    // Pre-allocated pointerId->midi map for zero-churn multi-touch tracking
    val pointerMidis = remember(startMidi, endMidiInclusive) { HashMap<Long, Int>(12) }

    // Reusable native Paint for crisp etched key labels
    val whiteLabelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
    }
    val blackLabelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
    }

    // Track last laid-out dimensions for accurate hit-testing
    val layoutSize = remember { floatArrayOf(1f, 1f) }

    fun hitTestMidi(x: Float, y: Float): Int? {
        val w = layoutSize[0]
        val h = layoutSize[1]
        if (w <= 1f || h <= 1f || x < 0f || x > w || y < 0f || y > h) return null
        val whiteW = w / whiteCount
        val blackH = h * BLACK_HEIGHT_RATIO
        val blackW = whiteW * BLACK_WIDTH_RATIO

        // Black keys sit on top — test them first
        if (y <= blackH) {
            for (i in 0 until whiteMidis.lastIndex) {
                val sharpMidi = whiteMidis[i] + 1
                if (sharpMidi <= endMidiInclusive && PianoTheory.isBlackKey(sharpMidi)) {
                    val centerX = (i + 1) * whiteW
                    val left = centerX - blackW * 0.56f
                    val right = centerX + blackW * 0.56f
                    if (x in left..right) return sharpMidi
                }
            }
        }
        val idx = (x / whiteW).toInt().coerceIn(0, whiteMidis.lastIndex)
        return whiteMidis[idx]
    }

    fun velocityFromY(y: Float): Float {
        val h = layoutSize[1].coerceAtLeast(1f)
        val norm = (y / h).coerceIn(0f, 1f)
        return 0.44f + norm * 0.52f
    }

    val hostView = LocalView.current

    SoundEffectOnInteraction(enabled = false) {
        Canvas(
            modifier = modifier
                .fillMaxSize()
                .systemGestureExclusion()
                .pointerInput(startMidi, endMidiInclusive) {
                    val activePointerIds = HashSet<Long>(12)
                    val stalePointerIds = ArrayList<Long>(8)
                    try {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                activePointerIds.clear()

                                for (change in event.changes) {
                                    val pId = change.id.value
                                    val isPressed = change.pressed
                                    val wasPressed = change.previousPressed

                                    if (isPressed) {
                                        activePointerIds.add(pId)
                                        val pos = change.position
                                        val newMidi = hitTestMidi(pos.x, pos.y)
                                        val oldMidi = pointerMidis[pId]

                                        if (!wasPressed) {
                                            // Fresh touch down (including rapid second tap): clear any stale mapping first
                                            if (oldMidi != null && oldMidi != newMidi &&
                                                pointerMidis.count { it.key != pId && it.value == oldMidi } == 0
                                            ) {
                                                currentOnNoteOff(oldMidi)
                                            }
                                            if (newMidi != null) {
                                                pointerMidis[pId] = newMidi
                                                currentOnNoteOn(newMidi, velocityFromY(pos.y))
                                            } else {
                                                pointerMidis.remove(pId)
                                            }
                                        } else if (newMidi != oldMidi) {
                                            // Glissando slide across keys
                                            if (oldMidi != null &&
                                                pointerMidis.count { it.key != pId && it.value == oldMidi } == 0
                                            ) {
                                                currentOnNoteOff(oldMidi)
                                            }
                                            if (newMidi != null) {
                                                pointerMidis[pId] = newMidi
                                                currentOnNoteOn(newMidi, velocityFromY(pos.y))
                                            } else {
                                                pointerMidis.remove(pId)
                                            }
                                        }
                                        change.consume()
                                    } else {
                                        val oldMidi = pointerMidis.remove(pId)
                                        if (oldMidi != null && !pointerMidis.containsValue(oldMidi)) {
                                            currentOnNoteOff(oldMidi)
                                        }
                                        if (wasPressed) {
                                            change.consume()
                                        }
                                    }
                                }

                                // Prevent parent ViewGroups (scroll/drawer/back-swipe) from intercepting 3+ finger touches
                                hostView.parent?.requestDisallowInterceptTouchEvent(activePointerIds.isNotEmpty())

                                // Prune any pointer IDs missing from the event to prevent ghost stuck keys
                                if (pointerMidis.isNotEmpty()) {
                                    stalePointerIds.clear()
                                    for (trackedId in pointerMidis.keys) {
                                        if (trackedId !in activePointerIds) {
                                            stalePointerIds.add(trackedId)
                                        }
                                    }
                                    for (staleId in stalePointerIds) {
                                        val oldMidi = pointerMidis.remove(staleId)
                                        if (oldMidi != null && !pointerMidis.containsValue(oldMidi)) {
                                            currentOnNoteOff(oldMidi)
                                        }
                                    }
                                }
                            }
                        }
                    } finally {
                        hostView.parent?.requestDisallowInterceptTouchEvent(false)
                    }
                }
        ) {
            val w = size.width
            val h = size.height
            layoutSize[0] = w
            layoutSize[1] = h

            val whiteW = w / whiteCount
            val gap = (whiteW * 0.032f).coerceIn(1.2f, 2.8f)
            val cornerR = (whiteW * 0.14f).coerceIn(5.dp.toPx(), 11.dp.toPx())
            val blackH = h * BLACK_HEIGHT_RATIO
            val blackW = whiteW * BLACK_WIDTH_RATIO
            val blackR = (blackW * 0.18f).coerceIn(3.5.dp.toPx(), 7.dp.toPx())
            val bevelPx = (blackW * 0.11f).coerceIn(2.dp.toPx(), 4.5.dp.toPx())

            // 1. White keys with tonal gradient, hairline spacing & depressed inset
            for (i in whiteMidis.indices) {
                val midi = whiteMidis[i]
                val isPressed = midi in activeMidis
                val isGuided = midi in guidedMidis
                val left = i * whiteW + gap * 0.5f
                val keyW = whiteW - gap
                val pressInsetY = if (isPressed) 3.dp.toPx() else 0f
                val keyH = h - pressInsetY

                val brush = when {
                    isPressed -> Brush.verticalGradient(
                        colors = listOf(whitePressedTop, whitePressedBottom),
                        startY = 0f,
                        endY = keyH,
                    )
                    isGuided -> Brush.verticalGradient(
                        colors = listOf(whiteGuidedTop, whiteGuidedBottom),
                        startY = 0f,
                        endY = keyH,
                    )
                    else -> Brush.verticalGradient(
                        colors = listOf(whiteBaseTop, whiteBaseBottom),
                        startY = 0f,
                        endY = keyH,
                    )
                }

                // Bottom edge thickness lip for tactile depth when unpressed
                if (!isPressed) {
                    drawRoundRect(
                        color = dividerColor.copy(alpha = if (isLight) 0.55f else 0.45f),
                        topLeft = Offset(left, 2.dp.toPx()),
                        size = Size(keyW, h - 2.dp.toPx()),
                        cornerRadius = CornerRadius(cornerR, cornerR),
                    )
                }

                drawRoundRect(
                    brush = brush,
                    topLeft = Offset(left, pressInsetY * 0.45f),
                    size = Size(keyW, keyH - (if (isPressed) 1.dp.toPx() else 3.5.dp.toPx())),
                    cornerRadius = CornerRadius(cornerR, cornerR),
                )

                // Hairline key contour
                drawRoundRect(
                    color = if (isPressed) glowAccent.copy(alpha = 0.48f) else dividerColor,
                    topLeft = Offset(left, pressInsetY * 0.45f),
                    size = Size(keyW, keyH - (if (isPressed) 1.dp.toPx() else 3.5.dp.toPx())),
                    cornerRadius = CornerRadius(cornerR, cornerR),
                    style = Stroke(width = if (isPressed) 1.5f else 0.9f),
                )

                // Luminous indicator dot at bottom of pressed or guided key
                if (isPressed || isGuided) {
                    val dotY = h - 28.dp.toPx()
                    drawCircle(
                        color = (if (isPressed) glowAccent else guidedAccent).copy(alpha = 0.85f),
                        radius = (whiteW * 0.085f).coerceIn(3.dp.toPx(), 4.5.dp.toPx()),
                        center = Offset(left + keyW * 0.5f, dotY),
                    )
                }

                // Optional subtle etched label
                if (labelMode != KeyLabelMode.OFF) {
                    val label = PianoTheory.keyLabel(midi, labelMode)
                    val isC = ((midi % 12) + 12) % 12 == 0
                    val textSizePx = (whiteW * 0.27f).coerceIn(9.dp.toPx(), 13.dp.toPx())
                    whiteLabelPaint.textSize = if (isC && labelMode == KeyLabelMode.NOTE) textSizePx * 1.04f else textSizePx
                    whiteLabelPaint.color = when {
                        isPressed -> labelWhiteActiveColor.toArgb()
                        isC -> scheme.onSurface.copy(alpha = 0.88f).toArgb()
                        else -> labelWhiteColor.toArgb()
                    }
                    whiteLabelPaint.isFakeBoldText = isC && labelMode == KeyLabelMode.NOTE
                    drawContext.canvas.nativeCanvas.drawText(
                        label,
                        left + keyW * 0.5f,
                        h - 11.dp.toPx(),
                        whiteLabelPaint,
                    )
                }
            }

            // 2. Soft fallboard shadow across top edge of the entire manual
            val shadowH = (h * 0.085f).coerceIn(8.dp.toPx(), 18.dp.toPx())
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(fallboardShadowTop, Color.Transparent),
                    startY = 0f,
                    endY = shadowH,
                ),
                topLeft = Offset.Zero,
                size = Size(w, shadowH),
            )

            // 3. Sculpted 3D beveled black keys floating above white keys
            for (i in 0 until whiteMidis.lastIndex) {
                val sharpMidi = whiteMidis[i] + 1
                if (sharpMidi > endMidiInclusive || !PianoTheory.isBlackKey(sharpMidi)) continue
                val isPressed = sharpMidi in activeMidis
                val isGuided = sharpMidi in guidedMidis

                val centerX = (i + 1) * whiteW
                val left = centerX - blackW * 0.5f
                val pressDrop = if (isPressed) 2.5.dp.toPx() else 0f
                val keyH = blackH - (if (isPressed) 1.5.dp.toPx() else 0f)

                // Ambient cast shadow beneath black key
                drawRoundRect(
                    color = scheme.scrim.copy(alpha = if (isLight) 0.24f else 0.50f),
                    topLeft = Offset(left - 1.5.dp.toPx(), 2.dp.toPx()),
                    size = Size(blackW + 3.dp.toPx(), keyH + (if (isPressed) 2.dp.toPx() else 5.dp.toPx())),
                    cornerRadius = CornerRadius(blackR + 1f, blackR + 1f),
                )

                // Outer key body
                drawRoundRect(
                    brush = when {
                        isPressed -> Brush.verticalGradient(
                            colors = listOf(blackPressedColor, lerp(blackPressedColor, blackBodyBottom, 0.45f)),
                            startY = pressDrop,
                            endY = keyH,
                        )
                        isGuided -> Brush.verticalGradient(
                            colors = listOf(blackGuidedColor, lerp(blackGuidedColor, blackBodyBottom, 0.45f)),
                            startY = pressDrop,
                            endY = keyH,
                        )
                        else -> Brush.verticalGradient(
                            colors = listOf(blackBodyTop, blackBodyBottom),
                            startY = 0f,
                            endY = keyH,
                        )
                    },
                    topLeft = Offset(left, pressDrop * 0.35f),
                    size = Size(blackW, keyH),
                    cornerRadius = CornerRadius(blackR, blackR),
                )

                // Raised chamfered top striking face
                val faceBottomMargin = if (isPressed) 3.dp.toPx() else 7.dp.toPx()
                val faceW = (blackW - bevelPx * 2f).coerceAtLeast(4f)
                val faceH = (keyH - faceBottomMargin - pressDrop * 0.4f).coerceAtLeast(8f)
                drawRoundRect(
                    brush = if (isPressed) {
                        Brush.verticalGradient(
                            colors = listOf(
                                lerp(blackPressedColor, Color.White, 0.14f),
                                blackPressedColor,
                            ),
                            startY = pressDrop * 0.4f,
                            endY = faceH,
                        )
                    } else if (isGuided) {
                        Brush.verticalGradient(
                            colors = listOf(
                                lerp(blackGuidedColor, Color.White, 0.12f),
                                blackGuidedColor,
                            ),
                            startY = 0f,
                            endY = faceH,
                        )
                    } else {
                        Brush.verticalGradient(
                            colors = listOf(blackFaceTop, blackFaceBottom),
                            startY = 0f,
                            endY = faceH,
                        )
                    },
                    topLeft = Offset(left + bevelPx, pressDrop * 0.4f),
                    size = Size(faceW, faceH),
                    cornerRadius = CornerRadius(blackR * 0.72f, blackR * 0.72f),
                )

                // Subtle top specular crest line
                drawLine(
                    color = Color.White.copy(alpha = if (isPressed) 0.38f else 0.16f),
                    start = Offset(left + bevelPx + 2f, pressDrop * 0.4f + faceH - 2f),
                    end = Offset(left + bevelPx + faceW - 2f, pressDrop * 0.4f + faceH - 2f),
                    strokeWidth = 1.2f,
                )

                // Minimal sharp label if solfege or note mode & wide enough
                if (labelMode == KeyLabelMode.NUMBER && blackW >= 24.dp.toPx()) {
                    blackLabelPaint.textSize = (blackW * 0.34f).coerceIn(8.dp.toPx(), 10.5.dp.toPx())
                    blackLabelPaint.color = labelBlackColor.toArgb()
                    drawContext.canvas.nativeCanvas.drawText(
                        PianoTheory.keyLabel(sharpMidi, labelMode),
                        centerX,
                        faceH - 6.dp.toPx(),
                        blackLabelPaint,
                    )
                }
            }
        }
    }
}

private const val BLACK_HEIGHT_RATIO = 0.60f
private const val BLACK_WIDTH_RATIO = 0.62f
