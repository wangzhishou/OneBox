/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file was newly written for OneBox and is not derived
 * from ImageToolbox source.
 *
 * Origin: OneBox original work
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.wanbaohe.scanqrcode.presentation.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.isActive

private fun computeCutoutRect(
    w: Float,
    h: Float,
    topPx: Float,
    bottomPx: Float,
    endPx: Float,
    density: Float,
): Rect {
    val minBand = 80f * density
    val bandHeight = (h - topPx - bottomPx).coerceAtLeast(minBand)
    val availableWidth = (w - endPx).coerceAtLeast(minBand)
    val side = minOf(availableWidth * 0.68f, bandHeight * 0.76f)
        .coerceIn(150f * density, 300f * density)
    val left = ((availableWidth - side) / 2f).coerceAtLeast(0f)
    val centerY = topPx + bandHeight / 2f
    val top = (centerY - side / 2f).coerceIn(0f, (h - side).coerceAtLeast(0f))
    return Rect(left, top, left + side, top + side)
}

@Composable
internal fun ScanViewfinderOverlay(
    isSeeking: Boolean,
    hitTrigger: Int,
    bottomReserve: Dp,
    topReserve: Dp,
    endReserve: Dp = 0.dp,
    modifier: Modifier = Modifier,
) {
    val accent = MaterialTheme.colorScheme.primary
    val beamPosition = remember { Animatable(0.5f) }
    val rippleProgress = remember { Animatable(1f) }
    var lastHandledHit by remember { mutableIntStateOf(hitTrigger) }

    val maskAlpha = animateFloatAsState(
        targetValue = if (isSeeking) 0.44f else 0.24f,
        animationSpec = tween(280),
        label = "scanMaskAlpha",
    )
    val frameAlpha = animateFloatAsState(
        targetValue = if (isSeeking) 1f else 0.55f,
        animationSpec = tween(280),
        label = "scanFrameAlpha",
    )
    val beamAlpha = animateFloatAsState(
        targetValue = if (isSeeking) 1f else 0f,
        animationSpec = tween(240),
        label = "scanBeamAlpha",
    )

    LaunchedEffect(isSeeking) {
        if (isSeeking) {
            while (isActive) {
                beamPosition.snapTo(0f)
                beamPosition.animateTo(1f, tween(durationMillis = 2100, easing = LinearEasing))
            }
        }
    }

    LaunchedEffect(hitTrigger) {
        if (hitTrigger != lastHandledHit) {
            lastHandledHit = hitTrigger
            rippleProgress.snapTo(0f)
            rippleProgress.animateTo(1f, tween(durationMillis = 380, easing = FastOutSlowInEasing))
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val topPx = topReserve.toPx()
        val bottomPx = bottomReserve.toPx()
        val endPx = endReserve.toPx()
        val rect = computeCutoutRect(w, h, topPx, bottomPx, endPx, density)
        val left = rect.left
        val right = rect.right
        val top = rect.top
        val bottom = rect.bottom
        val side = rect.width

        val maskColor = Color.Black.copy(alpha = maskAlpha.value)
        drawRect(color = maskColor, topLeft = Offset.Zero, size = Size(w, top.coerceAtLeast(0f)))
        if (bottom < h) {
            drawRect(
                color = maskColor,
                topLeft = Offset(0f, bottom),
                size = Size(w, (h - bottom).coerceAtLeast(0f)),
            )
        }
        if (left > 0f) {
            drawRect(
                color = maskColor,
                topLeft = Offset(0f, top),
                size = Size(left, (bottom - top).coerceAtLeast(0f)),
            )
        }
        if (right < w) {
            drawRect(
                color = maskColor,
                topLeft = Offset(right, top),
                size = Size((w - right).coerceAtLeast(0f), (bottom - top).coerceAtLeast(0f)),
            )
        }

        val currentFrameAlpha = frameAlpha.value
        val arm = 28.dp.toPx()
        val cr = 12.dp.toPx()

        val topLeftPath = Path().apply {
            moveTo(left, top + arm)
            lineTo(left, top + cr)
            quadraticTo(left, top, left + cr, top)
            lineTo(left + arm, top)
        }
        val topRightPath = Path().apply {
            moveTo(right - arm, top)
            lineTo(right - cr, top)
            quadraticTo(right, top, right, top + cr)
            lineTo(right, top + arm)
        }
        val bottomRightPath = Path().apply {
            moveTo(right, bottom - arm)
            lineTo(right, bottom - cr)
            quadraticTo(right, bottom, right - cr, bottom)
            lineTo(right - arm, bottom)
        }
        val bottomLeftPath = Path().apply {
            moveTo(left + arm, bottom)
            lineTo(left + cr, bottom)
            quadraticTo(left, bottom, left, bottom - cr)
            lineTo(left, bottom - arm)
        }
        val cornerPaths = listOf(topLeftPath, topRightPath, bottomRightPath, bottomLeftPath)
        val haloStroke = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
        val bracketStroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
        cornerPaths.forEach { p ->
            drawPath(path = p, color = Color.Black.copy(alpha = 0.28f * currentFrameAlpha), style = haloStroke)
        }
        cornerPaths.forEach { p ->
            drawPath(path = p, color = Color.White.copy(alpha = currentFrameAlpha), style = bracketStroke)
        }

        val currentBeamAlpha = beamAlpha.value
        if (currentBeamAlpha > 0.01f) {
            val beamY = top + side * (0.06f + 0.88f * beamPosition.value)
            val glowHeight = 46.dp.toPx()
            val glowInset = 18.dp.toPx()
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, accent.copy(alpha = 0.2f * currentBeamAlpha)),
                    startY = beamY - glowHeight,
                    endY = beamY,
                ),
                topLeft = Offset(left + glowInset, beamY - glowHeight),
                size = Size((right - left - glowInset * 2f).coerceAtLeast(0f), glowHeight),
                alpha = currentBeamAlpha,
            )
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        accent.copy(alpha = currentBeamAlpha),
                        accent.copy(alpha = currentBeamAlpha),
                        Color.Transparent,
                    ),
                    startX = left + 4.dp.toPx(),
                    endX = right - 4.dp.toPx(),
                ),
                start = Offset(left + 4.dp.toPx(), beamY),
                end = Offset(right - 4.dp.toPx(), beamY),
                strokeWidth = 2.4.dp.toPx(),
            )
            drawLine(
                color = Color.White.copy(alpha = 0.65f * currentBeamAlpha),
                start = Offset(left + side * 0.18f, beamY),
                end = Offset(right - side * 0.18f, beamY),
                strokeWidth = 0.9.dp.toPx(),
            )
        }

        val rp = rippleProgress.value
        if (rp < 1f) {
            val expand = 0.3f + 1.2f * rp
            val rippleSide = side * expand
            val origin = Offset(
                left + side * 0.5f * (1f - expand),
                top + side * 0.5f * (1f - expand),
            )
            drawRoundRect(
                color = accent.copy(alpha = (1f - rp) * 0.16f),
                topLeft = origin,
                size = Size(rippleSide, rippleSide),
                cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
            )
            drawRoundRect(
                color = accent,
                topLeft = origin,
                size = Size(rippleSide, rippleSide),
                cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
                style = Stroke(width = 2.dp.toPx()),
                alpha = (1f - rp) * 0.85f,
            )
        }
    }
}

@Composable
internal fun StandbyLensBackdrop(
    modifier: Modifier = Modifier,
    isCameraPlaceholder: Boolean = true,
) {
    val accent = MaterialTheme.colorScheme.primary
    Canvas(modifier = modifier.fillMaxSize()) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val base = minOf(size.width, size.height)
        val rings = listOf(0.86f, 0.72f, 0.56f, 0.42f)
        rings.forEachIndexed { index, fraction ->
            drawCircle(
                color = accent,
                radius = base * fraction * 0.5f,
                center = center,
                style = Stroke(width = if (index % 2 == 0) 1.5.dp.toPx() else 1.dp.toPx()),
                alpha = if (isCameraPlaceholder) 0.13f - index * 0.02f else 0.09f,
            )
        }
        val outerR = base * 0.43f
        val tick = 12.dp.toPx()
        drawLine(accent, Offset(center.x - outerR - tick, center.y), Offset(center.x - outerR + tick * 0.4f, center.y), 1.2.dp.toPx(), alpha = 0.18f)
        drawLine(accent, Offset(center.x + outerR - tick * 0.4f, center.y), Offset(center.x + outerR + tick, center.y), 1.2.dp.toPx(), alpha = 0.18f)
        drawLine(accent, Offset(center.x, center.y - outerR - tick), Offset(center.x, center.y - outerR + tick * 0.4f), 1.2.dp.toPx(), alpha = 0.18f)
        drawLine(accent, Offset(center.x, center.y + outerR - tick * 0.4f), Offset(center.x, center.y + outerR + tick), 1.2.dp.toPx(), alpha = 0.18f)
    }
}
