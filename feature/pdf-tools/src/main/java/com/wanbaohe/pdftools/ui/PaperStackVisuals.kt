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

package com.wanbaohe.pdftools.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.zIndex
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

@Composable
fun PaperStackHeroVisual(
    modifier: Modifier = Modifier,
    fanProgress: () -> Float = { 1f },
) {
    val colorScheme = MaterialTheme.colorScheme
    val paperShape = RoundedCornerShape(7.dp)
    val accentColors = listOf(
        colorScheme.secondaryContainer,
        colorScheme.tertiaryContainer,
        colorScheme.primaryContainer,
    )
    val accentStartColors = listOf(
        colorScheme.surfaceContainer,
        colorScheme.tertiaryContainer,
        colorScheme.primaryContainer,
    )
    val paperFront = colorScheme.surfaceContainerLow
    val paperBack = colorScheme.surfaceContainer
    val lineColor = colorScheme.outlineVariant
    val pillColor = colorScheme.primaryContainer
    val stampColor = colorScheme.secondaryContainer

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        val sheetHeight = maxHeight * 0.88f
        val sheetWidth = sheetHeight / 1.414f
        val sheetModifier = Modifier
            .size(width = sheetWidth, height = sheetHeight)
            .align(Alignment.Center)

        val configs = listOf(
            Triple(-11f, -24.dp.value, -10f),
            Triple(-4f, -9.dp.value, -4f),
            Triple(3f, 5.dp.value, 3f),
        )

        configs.forEachIndexed { index, (baseRot, baseDx, baseRotY) ->
            val tint = accentColors[index]
            val tintStart = accentStartColors[index]
            val rotDpX = baseDx
            Box(
                modifier = sheetModifier
                    .zIndex((index + 1).toFloat())
                    .graphicsLayer {
                        val fan = fanProgress()
                        cameraDistance = 14f * density
                        rotationZ = baseRot + (index - 1) * 6f * fan
                        rotationY = baseRotY * fan + (index - 1) * -5f * fan
                        translationX = (rotDpX + (index - 1) * 13f * fan) * density
                        translationY = ((index - 1.5f) * -3f * fan) * density
                    }
                    .shadow(elevation = (2 + index).dp, shape = paperShape, clip = false)
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val r = 7.dp.toPx()
                    drawRoundRect(
                        brush = Brush.linearGradient(listOf(tintStart, tint)),
                        cornerRadius = CornerRadius(r, r),
                    )
                    val padX = size.width * 0.14f
                    val lineH = size.height * 0.026f
                    drawRoundRect(
                        color = pillColor,
                        topLeft = Offset(padX, size.height * 0.14f),
                        size = Size(size.width * 0.38f, lineH * 1.8f),
                        cornerRadius = CornerRadius(lineH, lineH),
                    )
                    repeat(3) { line ->
                        drawRoundRect(
                            color = lineColor,
                            topLeft = Offset(padX, size.height * (0.28f + line * 0.085f)),
                            size = Size(size.width * (0.7f - line * 0.1f), lineH),
                            cornerRadius = CornerRadius(lineH / 2, lineH / 2),
                        )
                    }
                }
            }
        }

        Box(
            modifier = sheetModifier
                .zIndex(4f)
                .graphicsLayer {
                    val fan = fanProgress()
                    cameraDistance = 14f * density
                    rotationZ = 7f + 4f * fan
                    rotationY = -8f - 5f * fan
                    translationX = (10.dp.toPx()) + 8.dp.toPx() * fan
                    translationY = -3.dp.toPx() * fan
                }
                .shadow(elevation = 6.dp, shape = paperShape, clip = false)
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val r = 7.dp.toPx()
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(paperFront, paperBack)),
                    cornerRadius = CornerRadius(r, r),
                )
                val padX = size.width * 0.14f
                val lineH = size.height * 0.028f
                drawRoundRect(
                    color = pillColor,
                    topLeft = Offset(padX, size.height * 0.13f),
                    size = Size(size.width * 0.42f, lineH * 2.1f),
                    cornerRadius = CornerRadius(lineH, lineH),
                )
                repeat(4) { line ->
                    drawRoundRect(
                        color = lineColor,
                        topLeft = Offset(padX, size.height * (0.28f + line * 0.085f)),
                        size = Size(size.width * (0.72f - (line % 2) * 0.14f), lineH),
                        cornerRadius = CornerRadius(lineH / 2, lineH / 2),
                    )
                }
                drawRoundRect(
                    color = stampColor,
                    topLeft = Offset(padX, size.height * 0.7f),
                    size = Size(size.width * 0.24f, size.height * 0.1f),
                    cornerRadius = CornerRadius(lineH, lineH),
                )
            }
        }
    }
}

@Composable
fun PaperFanGlyph(
    modifier: Modifier = Modifier,
) {
    val backColor = MaterialTheme.colorScheme.secondaryContainer
    val midColor = MaterialTheme.colorScheme.primaryContainer
    val frontColor = MaterialTheme.colorScheme.surfaceContainerLow
    val lineColor = MaterialTheme.colorScheme.outlineVariant

    Canvas(modifier = modifier) {
        val w = size.width * 0.56f
        val h = size.height * 0.86f
        val pivot = Offset(size.width / 2f, size.height * 0.96f)
        val radius = CornerRadius(w * 0.12f, w * 0.12f)

        listOf(-19f to backColor, 0f to midColor, 19f to frontColor).forEach { (angle, color) ->
            rotate(degrees = angle, pivot = pivot) {
                val topLeft = Offset(pivot.x - w / 2f, pivot.y - h)
                drawRoundRect(
                    color = color,
                    topLeft = topLeft,
                    size = Size(w, h),
                    cornerRadius = radius,
                )
            }
        }
        rotate(degrees = 19f, pivot = pivot) {
            val padX = w * 0.18f
            val barH = h * 0.055f
            repeat(3) { idx ->
                drawRoundRect(
                    color = lineColor,
                    topLeft = Offset(pivot.x - w / 2f + padX, pivot.y - h * (0.82f - idx * 0.13f)),
                    size = Size(w * (0.62f - idx * 0.1f), barH),
                    cornerRadius = CornerRadius(barH / 2, barH / 2),
                )
            }
        }
    }
}

@Composable
fun PaperFanBackdrop(
    pageIndex: Int,
    modifier: Modifier = Modifier,
) {
    val backColor = MaterialTheme.colorScheme.secondaryContainer
    val midColor = MaterialTheme.colorScheme.primaryContainer
    val phase = ((pageIndex % 3) - 1) * 1.3f
    val angleA by animateFloatAsState(
        targetValue = -4.8f + phase,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 320f),
        label = "paperBackdropAngleA",
    )
    val angleB by animateFloatAsState(
        targetValue = 4.2f + phase * 0.7f,
        animationSpec = spring(dampingRatio = 0.76f, stiffness = 300f),
        label = "paperBackdropAngleB",
    )

    Canvas(modifier = modifier) {
        val inset = size.width * 0.012f
        val sheetW = size.width - inset * 2
        val sheetH = size.height - inset * 2
        val topLeft = Offset(inset, inset)
        val r = CornerRadius(size.width * 0.035f, size.width * 0.035f)
        translate(left = 0f, top = -inset * 0.6f) {
            rotate(degrees = angleA, pivot = center) {
                drawRoundRect(
                    color = backColor,
                    topLeft = topLeft,
                    size = Size(sheetW, sheetH),
                    cornerRadius = r,
                )
            }
            rotate(degrees = angleB, pivot = center) {
                drawRoundRect(
                    color = midColor,
                    topLeft = topLeft,
                    size = Size(sheetW, sheetH),
                    cornerRadius = r,
                )
            }
        }
    }
}
