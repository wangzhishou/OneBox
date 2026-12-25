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

package com.wanbaohe.gradientmaker.presentation.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.wanbaohe.core.ui.utils.helper.toHex
import com.t8rin.imagetoolbox.core.resources.R as CoreRes
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun GradientColorRuler(
    stops: List<Pair<Float, Color>>,
    selectedIndex: Int,
    onSelectStop: (Int) -> Unit,
    onMoveStop: (Int, Float) -> Unit,
    onDragTick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (stops.isEmpty()) return
    val density = LocalDensity.current
    val insetPx = with(density) { 24.dp.toPx() }
    val barHeightPx = with(density) { 12.dp.toPx() }
    val baseRadiusPx = with(density) { 10.dp.toPx() }
    val selectedRadiusPx = with(density) { 13.dp.toPx() }
    val hitRadiusPx = with(density) { 28.dp.toPx() }
    val strokePx = with(density) { 1.dp.toPx() }

    val themePrimary = MaterialTheme.colorScheme.primary
    var widthPx by remember { mutableFloatStateOf(1f) }
    val pulse = remember { Animatable(1f) }
    val latestOnSelect by rememberUpdatedState(onSelectStop)
    val latestOnMove by rememberUpdatedState(onMoveStop)
    val latestOnTick by rememberUpdatedState(onDragTick)

    LaunchedEffect(selectedIndex) {
        pulse.snapTo(0f)
        pulse.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
    }

    val sortedIndexed = stops
        .mapIndexed { index, pair -> Triple(index, pair.first, pair.second) }
        .sortedBy { it.second }

    val latestSorted by rememberUpdatedState(sortedIndexed)

    SoundEffectOnInteraction(enabled = false) {
        BoxWithConstraints(
            modifier = modifier
                .fillMaxWidth()
                .height(54.dp)
                .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(stops.size) {
                    detectTapGestures { tap ->
                        findBead(latestSorted, widthPx, insetPx, tap.x, hitRadiusPx)?.let { triple ->
                            latestOnSelect(triple.first)
                        }
                    }
                }
                .pointerInput(stops.size) {
                    var draggingOrigIndex: Int? = null
                    var lastTickPos = 0f
                    detectDragGestures(
                        onDragStart = { start ->
                            val hit = findBead(latestSorted, widthPx, insetPx, start.x, hitRadiusPx)
                                ?: nearestBead(latestSorted, widthPx, insetPx, start.x)
                            draggingOrigIndex = hit?.first
                            lastTickPos = hit?.second ?: 0f
                            hit?.let { latestOnSelect(it.first) }
                        },
                        onDrag = { change, _ ->
                            val idx = draggingOrigIndex ?: return@detectDragGestures
                            change.consume()
                            val span = (widthPx - 2 * insetPx).coerceAtLeast(1f)
                            val pos = ((change.position.x - insetPx) / span).coerceIn(0.005f, 0.995f)
                            if (abs(pos - lastTickPos) >= 0.045f) {
                                lastTickPos = pos
                                latestOnTick()
                            }
                            latestOnMove(idx, pos)
                        },
                        onDragEnd = { draggingOrigIndex = null },
                        onDragCancel = { draggingOrigIndex = null },
                    )
                },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val barTop = (size.height - barHeightPx) / 2f
                val barLeft = insetPx * 0.55f
                val barWidth = (size.width - barLeft * 2f).coerceAtLeast(1f)
                val brushColors = sortedIndexed.map { it.third }.toTypedArray()
                val brush = if (brushColors.size >= 2) {
                    Brush.horizontalGradient(colorStops = Array(brushColors.size) { i ->
                        (sortedIndexed[i].second to brushColors[i])
                    })
                } else Brush.horizontalGradient(listOf(brushColors[0], brushColors[0]))

                drawRoundRect(
                    brush = brush,
                    topLeft = Offset(barLeft, barTop),
                    size = Size(barWidth, barHeightPx),
                    cornerRadius = CornerRadius(barHeightPx / 2f, barHeightPx / 2f),
                )
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.14f),
                    topLeft = Offset(barLeft, barTop),
                    size = Size(barWidth, barHeightPx),
                    cornerRadius = CornerRadius(barHeightPx / 2f, barHeightPx / 2f),
                    style = Stroke(width = strokePx),
                )

                val span = (size.width - 2 * insetPx).coerceAtLeast(1f)
                for (entry in sortedIndexed) {
                    val isSelected = entry.first == selectedIndex
                    val center = Offset(
                        x = insetPx + entry.second * span,
                        y = size.height / 2f,
                    )
                    if (!isSelected) {
                        drawCircle(
                            color = Color.Black.copy(alpha = 0.24f),
                            radius = baseRadiusPx + 2.5.dp.toPx(),
                            center = center + Offset(0f, 1.5f),
                        )
                        drawCircle(color = Color.White, radius = baseRadiusPx + 2.dp.toPx(), center = center)
                        drawCircle(color = entry.third, radius = baseRadiusPx, center = center)
                    }
                }

                sortedIndexed.firstOrNull { it.first == selectedIndex }?.let { sel ->
                    val center = Offset(
                        x = insetPx + sel.second * span,
                        y = size.height / 2f,
                    )
                    val haloProgress = pulse.value
                    drawCircle(
                        color = themePrimary.copy(alpha = (1f - haloProgress) * 0.45f + 0.08f),
                        radius = selectedRadiusPx + 5.dp.toPx() + (1f - haloProgress) * 10.dp.toPx(),
                        center = center,
                    )
                    drawCircle(
                        color = Color.Black.copy(alpha = 0.28f),
                        radius = selectedRadiusPx + 4.2.dp.toPx(),
                        center = center,
                    )
                    drawCircle(color = Color.White, radius = selectedRadiusPx + 3.dp.toPx(), center = center)
                    drawCircle(color = themePrimary, radius = selectedRadiusPx + 1.2.dp.toPx(), center = center)
                    drawCircle(color = sel.third, radius = selectedRadiusPx - 1.6.dp.toPx(), center = center)
                    drawCircle(
                        color = Color.White.copy(alpha = 0.55f),
                        radius = selectedRadiusPx * 0.26f,
                        center = center + Offset(-selectedRadiusPx * 0.28f, -selectedRadiusPx * 0.3f),
                    )
                }
            }

            sortedIndexed.forEachIndexed { displayOrder, entry ->
                val span = (widthPx - 2 * insetPx).coerceAtLeast(1f)
                val centerX = insetPx + entry.second * span
                val hex = entry.third.toHex()
                val percent = (entry.second * 100).roundToInt()
                val desc = stringResource(
                    CoreRes.string.ui_gradient_stage_stop_a11y,
                    displayOrder + 1,
                    percent,
                    hex,
                )
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = (centerX - with(density) { 16.dp.toPx() }).roundToInt(),
                                y = with(density) { 11.dp.toPx() }.roundToInt(),
                            )
                        }
                        .size(32.dp)
                        .semantics { contentDescription = desc },
                )
            }
        }
    }
}

private fun findBead(
    sortedIndexed: List<Triple<Int, Float, Color>>,
    widthPx: Float,
    insetPx: Float,
    tapX: Float,
    maxDistance: Float,
): Triple<Int, Float, Color>? {
    val span = (widthPx - 2 * insetPx).coerceAtLeast(1f)
    var best: Triple<Int, Float, Color>? = null
    var bestDist = maxDistance
    for (entry in sortedIndexed) {
        val x = insetPx + entry.second * span
        val d = abs(x - tapX)
        if (d <= bestDist) {
            bestDist = d
            best = entry
        }
    }
    return best
}

private fun nearestBead(
    sortedIndexed: List<Triple<Int, Float, Color>>,
    widthPx: Float,
    insetPx: Float,
    tapX: Float,
): Triple<Int, Float, Color>? = findBead(sortedIndexed, widthPx, insetPx, tapX, Float.MAX_VALUE)
