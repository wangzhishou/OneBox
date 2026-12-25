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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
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
 * Tactile, optically sculpted, multi-touch electronic piano manual on a single [Canvas].
 *
 * Craft highlights:
 * - Zero-idle-cost on-demand physics spring loop: animates key travel depth & fallboard whisper glow
 *   only while keys are depressed or rebounding, sleeping cleanly at 0fps when settled.
 * - Real mechanical depth cues: depressed white keys cast lateral seam shadows onto adjacent keys;
 *   black keys compress their 3D lower bevel and shift their top specular ridge under touch.
 * - Felt fallboard rail along the top edge with theme-adaptive sustain radiance & per-key strike flare.
 * - Full-mode black-key labeling (Note / Solfege / Number) adapted automatically to key width.
 */
@Composable
fun PianoKeybed(
    startOctave: Int,
    octaveCount: Int,
    labelMode: KeyLabelMode,
    activeMidis: Set<Int>,
    guidedMidis: Set<Int>,
    sustainEnabled: Boolean,
    onNoteOn: (midi: Int, velocity: Float, isSlide: Boolean) -> Unit,
    onNoteOff: (midi: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val isLight = scheme.surface.luminance() > 0.5f

    // Material 3 tonal palette (never flat pure white or harsh pure black)
    val whiteBaseTop = if (isLight) {
        lerp(scheme.surfaceContainerLowest, scheme.surface, 0.22f)
    } else {
        lerp(scheme.surfaceContainerHighest, scheme.onSurface, 0.16f)
    }
    val whiteBaseBottom = if (isLight) {
        lerp(scheme.surfaceContainerLow, scheme.surfaceContainer, 0.42f)
    } else {
        lerp(scheme.surfaceContainerHigh, scheme.onSurface, 0.06f)
    }
    val whitePressedTop = lerp(whiteBaseTop, scheme.primaryContainer, 0.66f)
    val whitePressedBottom = lerp(scheme.primaryContainer, scheme.primary, 0.20f)
    val whiteGuidedTop = lerp(whiteBaseTop, scheme.tertiaryContainer, 0.52f)
    val whiteGuidedBottom = lerp(whiteBaseBottom, scheme.tertiaryContainer, 0.72f)

    // Sculpted obsidian black keys derived from theme tone
    val blackBodyTop = if (isLight) {
        lerp(scheme.onSurface, scheme.surfaceTint, 0.16f)
    } else {
        lerp(scheme.surfaceContainerLowest, scheme.surface, 0.30f)
    }
    val blackBodyBottom = if (isLight) {
        lerp(scheme.onSurface, Color.Black, 0.36f)
    } else {
        lerp(scheme.surfaceContainerLowest, Color.Black, 0.60f)
    }
    val blackFaceTop = if (isLight) {
        lerp(blackBodyTop, Color.White, 0.16f)
    } else {
        lerp(scheme.surfaceContainer, scheme.surfaceTint, 0.18f)
    }
    val blackFaceBottom = lerp(blackBodyTop, blackBodyBottom, 0.52f)
    val blackPressedColor = lerp(scheme.primary, scheme.primaryContainer, 0.26f)
    val blackGuidedColor = lerp(scheme.tertiary, scheme.tertiaryContainer, 0.28f)

    val dividerColor = scheme.outlineVariant.copy(alpha = if (isLight) 0.44f else 0.32f)
    val fallboardShadowTop = scheme.scrim.copy(alpha = if (isLight) 0.22f else 0.48f)
    val feltRailColor = if (sustainEnabled) {
        lerp(scheme.tertiary, scheme.primary, 0.35f)
    } else {
        lerp(scheme.tertiary, scheme.onSurface, 0.42f).copy(alpha = if (isLight) 0.58f else 0.48f)
    }
    val labelWhiteColor = if (isLight) {
        scheme.onSurfaceVariant.copy(alpha = 0.72f)
    } else {
        scheme.onSurface.copy(alpha = 0.72f)
    }
    val labelWhiteActiveColor = scheme.onPrimaryContainer
    val labelBlackColor = if (isLight) {
        scheme.surface.copy(alpha = 0.78f)
    } else {
        scheme.onSurfaceVariant.copy(alpha = 0.84f)
    }
    val glowAccent = scheme.primary
    val guidedAccent = scheme.tertiary

    val startMidi = (startOctave + 1) * 12
    val endMidiInclusive = (startMidi + octaveCount * 12).coerceAtMost(PianoTheory.MAX_MIDI)
    val whiteMidis = remember(startMidi, endMidiInclusive) {
        PianoTheory.whiteKeysInRange(startMidi, endMidiInclusive)
    }
    val whiteCount = whiteMidis.size.coerceAtLeast(1)

    val currentOnNoteOn by rememberUpdatedState(onNoteOn)
    val currentOnNoteOff by rememberUpdatedState(onNoteOff)
    val currentActiveMidis by rememberUpdatedState(activeMidis)

    val pointerMidis = remember(startMidi, endMidiInclusive) { HashMap<Long, Int>(12) }

    // Per-MIDI smooth physical key travel (0..1) and luminous fallboard flare (0..1)
    val keyDepth = remember { FloatArray(128) }
    val keyFlare = remember { FloatArray(128) }
    var animTick by remember { mutableIntStateOf(0) }

    // On-demand spring loop: wakes on activeMidis changes, stops completely once all keys settle
    LaunchedEffect(activeMidis, startMidi, endMidiInclusive) {
        var lastNanos = 0L
        while (true) {
            var anyMoving = false
            withFrameNanos { nanos ->
                val dt = if (lastNanos == 0L) 0.016f else ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastNanos = nanos
                val active = currentActiveMidis
                val downLerp = (dt * 38f).coerceAtMost(1f)
                val upLerp = (dt * 15f).coerceAtMost(1f)
                val flareDecay = (dt * 6.5f).coerceAtMost(1f)

                for (m in startMidi..endMidiInclusive) {
                    val isDown = m in active
                    val target = if (isDown) 1f else 0f
                    val cur = keyDepth[m]
                    val next = cur + (target - cur) * (if (isDown) downLerp else upLerp)
                    val snapped = if (!isDown && next < 0.004f) 0f else if (isDown && next > 0.996f) 1f else next
                    if (snapped != cur) {
                        keyDepth[m] = snapped
                        anyMoving = true
                    } else if (isDown && snapped < 1f) {
                        anyMoving = true
                    }

                    val curFlare = keyFlare[m]
                    val nextFlare = if (isDown) {
                        maxOf(curFlare, 0.92f)
                    } else {
                        (curFlare - flareDecay).coerceAtLeast(0f)
                    }
                    if (nextFlare != curFlare) {
                        keyFlare[m] = nextFlare
                        anyMoving = true
                    }
                    if (!isDown && (snapped > 0f || nextFlare > 0f)) {
                        anyMoving = true
                    }
                }
                animTick++
            }
            if (!anyMoving && currentActiveMidis.none { it in startMidi..endMidiInclusive }) {
                break
            }
        }
    }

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

    val layoutSize = remember { floatArrayOf(1f, 1f) }

    fun hitTestMidi(x: Float, y: Float): Int? {
        val w = layoutSize[0]
        val h = layoutSize[1]
        if (w <= 1f || h <= 1f || x < 0f || x > w || y < 0f || y > h) return null
        val whiteW = w / whiteCount
        val blackH = h * BLACK_HEIGHT_RATIO
        val blackW = whiteW * BLACK_WIDTH_RATIO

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
        return 0.42f + norm * 0.54f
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
                                            if (oldMidi != null && oldMidi != newMidi &&
                                                pointerMidis.count { it.key != pId && it.value == oldMidi } == 0
                                            ) {
                                                currentOnNoteOff(oldMidi)
                                            }
                                            if (newMidi != null) {
                                                pointerMidis[pId] = newMidi
                                                currentOnNoteOn(newMidi, velocityFromY(pos.y), false)
                                            } else {
                                                pointerMidis.remove(pId)
                                            }
                                        } else if (newMidi != oldMidi) {
                                            if (oldMidi != null &&
                                                pointerMidis.count { it.key != pId && it.value == oldMidi } == 0
                                            ) {
                                                currentOnNoteOff(oldMidi)
                                            }
                                            if (newMidi != null) {
                                                pointerMidis[pId] = newMidi
                                                currentOnNoteOn(newMidi, velocityFromY(pos.y), true)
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

                                hostView.parent?.requestDisallowInterceptTouchEvent(activePointerIds.isNotEmpty())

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
            // Read animTick to subscribe draw pass cleanly to spring frames
            @Suppress("UNUSED_VARIABLE")
            val frame = animTick

            val w = size.width
            val h = size.height
            layoutSize[0] = w
            layoutSize[1] = h

            val railH = 3.5.dp.toPx()
            val keyTopY = railH
            val keyAreaH = (h - keyTopY).coerceAtLeast(1f)
            val whiteW = w / whiteCount
            val gap = (whiteW * 0.030f).coerceIn(1.2f, 2.6f)
            val cornerR = (whiteW * 0.13f).coerceIn(4.5.dp.toPx(), 10.dp.toPx())
            val blackH = keyAreaH * BLACK_HEIGHT_RATIO
            val blackW = whiteW * BLACK_WIDTH_RATIO
            val blackR = (blackW * 0.18f).coerceIn(3.5.dp.toPx(), 7.dp.toPx())
            val bevelPx = (blackW * 0.11f).coerceIn(2.dp.toPx(), 4.5.dp.toPx())

            // 1. White keys with spring-interpolated depth, adjacent-key lateral shadows & lip
            for (i in whiteMidis.indices) {
                val midi = whiteMidis[i]
                val depth = keyDepth[midi]
                val flare = keyFlare[midi]
                val isGuided = midi in guidedMidis
                val left = i * whiteW + gap * 0.5f
                val keyW = whiteW - gap
                val pressInsetY = depth * 3.5.dp.toPx()
                val bottomLip = (1f - depth) * 3.5.dp.toPx() + 0.8.dp.toPx()
                val topY = keyTopY + pressInsetY * 0.35f
                val bodyH = (keyAreaH - bottomLip - pressInsetY * 0.35f).coerceAtLeast(1f)

                // Recessed front edge thickness lip
                if (depth < 0.92f) {
                    drawRoundRect(
                        color = dividerColor.copy(alpha = (1f - depth) * (if (isLight) 0.58f else 0.46f)),
                        topLeft = Offset(left, keyTopY + 2.dp.toPx()),
                        size = Size(keyW, keyAreaH - 2.dp.toPx()),
                        cornerRadius = CornerRadius(cornerR, cornerR),
                    )
                }

                val topCol = when {
                    depth > 0.02f -> lerp(whiteBaseTop, whitePressedTop, depth)
                    isGuided -> whiteGuidedTop
                    else -> whiteBaseTop
                }
                val botCol = when {
                    depth > 0.02f -> lerp(whiteBaseBottom, whitePressedBottom, depth)
                    isGuided -> whiteGuidedBottom
                    else -> whiteBaseBottom
                }
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(topCol, botCol),
                        startY = topY,
                        endY = topY + bodyH,
                    ),
                    topLeft = Offset(left, topY),
                    size = Size(keyW, bodyH),
                    cornerRadius = CornerRadius(cornerR, cornerR),
                )

                // Dynamic lateral side-wall shadow cast by neighboring depressed white keys
                val leftNeighborDepth = if (i > 0) keyDepth[whiteMidis[i - 1]] else 0f
                val rightNeighborDepth = if (i < whiteMidis.lastIndex) keyDepth[whiteMidis[i + 1]] else 0f
                val shadowW = (whiteW * 0.14f).coerceIn(3.dp.toPx(), 6.dp.toPx())
                if (leftNeighborDepth > depth + 0.05f) {
                    val sAlpha = (leftNeighborDepth - depth) * (if (isLight) 0.18f else 0.34f)
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(scheme.scrim.copy(alpha = sAlpha), Color.Transparent),
                            startX = left,
                            endX = left + shadowW,
                        ),
                        topLeft = Offset(left, topY),
                        size = Size(shadowW, bodyH - cornerR * 0.5f),
                    )
                }
                if (rightNeighborDepth > depth + 0.05f) {
                    val sAlpha = (rightNeighborDepth - depth) * (if (isLight) 0.18f else 0.34f)
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, scheme.scrim.copy(alpha = sAlpha)),
                            startX = left + keyW - shadowW,
                            endX = left + keyW,
                        ),
                        topLeft = Offset(left + keyW - shadowW, topY),
                        size = Size(shadowW, bodyH - cornerR * 0.5f),
                    )
                }

                // Hairline contour
                drawRoundRect(
                    color = if (depth > 0.08f) {
                        lerp(dividerColor, glowAccent.copy(alpha = 0.55f), depth)
                    } else {
                        dividerColor
                    },
                    topLeft = Offset(left, topY),
                    size = Size(keyW, bodyH),
                    cornerRadius = CornerRadius(cornerR, cornerR),
                    style = Stroke(width = if (depth > 0.15f) 1.4f else 0.85f),
                )

                // Whisper flare rising from fallboard slot on strike
                if (flare > 0.02f) {
                    val flareH = (keyAreaH * 0.16f).coerceIn(14.dp.toPx(), 32.dp.toPx())
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                glowAccent.copy(alpha = flare * (if (isLight) 0.32f else 0.44f)),
                                Color.Transparent,
                            ),
                            startY = keyTopY,
                            endY = keyTopY + flareH,
                        ),
                        topLeft = Offset(left, keyTopY),
                        size = Size(keyW, flareH),
                    )
                }

                // Luminous indicator dot at bottom of pressed or guided key
                if (depth > 0.15f || isGuided) {
                    val dotY = h - 25.dp.toPx()
                    val dotColor = if (depth > 0.15f) {
                        glowAccent.copy(alpha = (0.35f + depth * 0.55f).coerceAtMost(0.9f))
                    } else {
                        guidedAccent.copy(alpha = 0.85f)
                    }
                    drawCircle(
                        color = dotColor,
                        radius = (whiteW * 0.082f).coerceIn(2.8.dp.toPx(), 4.2.dp.toPx()),
                        center = Offset(left + keyW * 0.5f, dotY),
                    )
                }

                // Crisp etched key label
                if (labelMode != KeyLabelMode.OFF) {
                    val label = PianoTheory.keyLabel(midi, labelMode)
                    val isC = ((midi % 12) + 12) % 12 == 0
                    val textSizePx = (whiteW * 0.26f).coerceIn(9.dp.toPx(), 12.5.dp.toPx())
                    whiteLabelPaint.textSize = if (isC && labelMode == KeyLabelMode.NOTE) textSizePx * 1.05f else textSizePx
                    whiteLabelPaint.color = when {
                        depth > 0.35f -> labelWhiteActiveColor.toArgb()
                        isC -> scheme.onSurface.copy(alpha = 0.90f).toArgb()
                        else -> labelWhiteColor.toArgb()
                    }
                    whiteLabelPaint.isFakeBoldText = isC && labelMode == KeyLabelMode.NOTE
                    drawContext.canvas.nativeCanvas.drawText(
                        label,
                        left + keyW * 0.5f,
                        h - 10.dp.toPx() + pressInsetY * 0.25f,
                        whiteLabelPaint,
                    )
                }
            }

            // 2. Soft fallboard shadow + precision felt rail across top edge
            val shadowH = (keyAreaH * 0.085f).coerceIn(8.dp.toPx(), 18.dp.toPx())
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(fallboardShadowTop, Color.Transparent),
                    startY = keyTopY,
                    endY = keyTopY + shadowH,
                ),
                topLeft = Offset(0f, keyTopY),
                size = Size(w, shadowH),
            )
            // Felt strip housing
            drawRect(
                color = scheme.scrim.copy(alpha = if (isLight) 0.12f else 0.42f),
                topLeft = Offset.Zero,
                size = Size(w, railH),
            )
            drawRect(
                color = feltRailColor,
                topLeft = Offset(0f, railH * 0.42f),
                size = Size(w, 1.5.dp.toPx()),
            )

            // 3. Sculpted 3D beveled black keys floating over white keys
            for (i in 0 until whiteMidis.lastIndex) {
                val sharpMidi = whiteMidis[i] + 1
                if (sharpMidi > endMidiInclusive || !PianoTheory.isBlackKey(sharpMidi)) continue
                val depth = keyDepth[sharpMidi]
                val isGuided = sharpMidi in guidedMidis

                val centerX = (i + 1) * whiteW
                val left = centerX - blackW * 0.5f
                val pressDrop = depth * 2.5.dp.toPx()
                val keyH = blackH - depth * 1.5.dp.toPx()

                // Ambient cast shadow beneath black key (tightens as key depresses)
                val shadowPad = (1f - depth) * 3.5.dp.toPx() + 1.8.dp.toPx()
                drawRoundRect(
                    color = scheme.scrim.copy(alpha = (if (isLight) 0.24f else 0.52f) * (1f - depth * 0.28f)),
                    topLeft = Offset(left - 1.5.dp.toPx(), keyTopY + 1.5.dp.toPx()),
                    size = Size(blackW + 3.dp.toPx(), keyH + shadowPad),
                    cornerRadius = CornerRadius(blackR + 1f, blackR + 1f),
                )

                val outerTop = when {
                    depth > 0.02f -> lerp(blackBodyTop, blackPressedColor, depth)
                    isGuided -> blackGuidedColor
                    else -> blackBodyTop
                }
                val outerBot = when {
                    depth > 0.02f -> lerp(blackBodyBottom, lerp(blackPressedColor, blackBodyBottom, 0.45f), depth)
                    isGuided -> lerp(blackGuidedColor, blackBodyBottom, 0.45f)
                    else -> blackBodyBottom
                }
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(outerTop, outerBot),
                        startY = keyTopY + pressDrop,
                        endY = keyTopY + keyH,
                    ),
                    topLeft = Offset(left, keyTopY + pressDrop * 0.35f),
                    size = Size(blackW, keyH),
                    cornerRadius = CornerRadius(blackR, blackR),
                )

                // Chamfered raised striking face compresses smoothly on press
                val faceBottomMargin = (7.dp.toPx() - depth * 4.2.dp.toPx()).coerceAtLeast(2.6.dp.toPx())
                val faceW = (blackW - bevelPx * 2f).coerceAtLeast(4f)
                val faceH = (keyH - faceBottomMargin - pressDrop * 0.35f).coerceAtLeast(8f)
                val faceTopY = keyTopY + pressDrop * 0.35f

                val faceTopCol = when {
                    depth > 0.02f -> lerp(blackFaceTop, lerp(blackPressedColor, Color.White, 0.16f), depth)
                    isGuided -> lerp(blackGuidedColor, Color.White, 0.14f)
                    else -> blackFaceTop
                }
                val faceBotCol = when {
                    depth > 0.02f -> lerp(blackFaceBottom, blackPressedColor, depth)
                    isGuided -> blackGuidedColor
                    else -> blackFaceBottom
                }
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(faceTopCol, faceBotCol),
                        startY = faceTopY,
                        endY = faceTopY + faceH,
                    ),
                    topLeft = Offset(left + bevelPx, faceTopY),
                    size = Size(faceW, faceH),
                    cornerRadius = CornerRadius(blackR * 0.72f, blackR * 0.72f),
                )

                // Specular ridge along lower lip of raised face
                drawLine(
                    color = Color.White.copy(alpha = 0.16f + depth * 0.24f),
                    start = Offset(left + bevelPx + 2f, faceTopY + faceH - 2f),
                    end = Offset(left + bevelPx + faceW - 2f, faceTopY + faceH - 2f),
                    strokeWidth = 1.2f,
                )

                // Adaptive black-key labels for Note / Solfege / Number modes
                if (labelMode != KeyLabelMode.OFF && blackW >= 18.dp.toPx()) {
                    val rawLabel = PianoTheory.keyLabel(sharpMidi, labelMode)
                    val displayLabel = if (labelMode == KeyLabelMode.SOLFEGE && blackW < 28.dp.toPx()) {
                        PianoTheory.keyLabel(sharpMidi, KeyLabelMode.NOTE)
                    } else {
                        rawLabel
                    }
                    blackLabelPaint.textSize = (blackW * 0.32f).coerceIn(7.5.dp.toPx(), 10.dp.toPx())
                    blackLabelPaint.color = if (depth > 0.35f) {
                        scheme.onPrimary.toArgb()
                    } else {
                        labelBlackColor.toArgb()
                    }
                    drawContext.canvas.nativeCanvas.drawText(
                        displayLabel,
                        centerX,
                        faceTopY + faceH - 6.dp.toPx(),
                        blackLabelPaint,
                    )
                }
            }
        }
    }
}

private const val BLACK_HEIGHT_RATIO = 0.58f
private const val BLACK_WIDTH_RATIO = 0.61f
