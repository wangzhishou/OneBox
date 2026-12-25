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
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.isActive

private fun computeCutoutRect(w: Float, h: Float, topPx: Float, bottomPx: Float, density: Float): Rect {
    val minBand = 80f * density
    val bandHeight = (h - topPx - bottomPx).coerceAtLeast(minBand)
    val side = minOf(w - 44f * density, bandHeight * 0.74f).coerceIn(110f * density, 330f * density)
    val centerY = topPx + (h - bottomPx - topPx).coerceAtLeast(minBand) / 2f
    val left = (w - side) / 2f
    val top = centerY - side / 2f
    return Rect(left, top, left + side, top + side)
}

@Composable
internal fun ScanViewfinderOverlay(
    isSeeking: Boolean,
    hitTrigger: Int,
    bottomReserve: Dp,
    topReserve: Dp,
    modifier: Modifier = Modifier,
) {
    val accent = MaterialTheme.colorScheme.primary
    val density = LocalDensity.current
    val beamPosition = remember { Animatable(0.5f) }
    val rippleProgress = remember { Animatable(1f) }
    var lastHandledHit by remember { mutableIntStateOf(hitTrigger) }

    LaunchedEffect(isSeeking) {
        if (isSeeking) {
            while (isActive) {
                beamPosition.snapTo(0f)
                beamPosition.animateTo(1f, tween(durationMillis = 2000, easing = LinearEasing))
            }
        }
    }

    LaunchedEffect(hitTrigger) {
        if (hitTrigger != lastHandledHit) {
            lastHandledHit = hitTrigger
            rippleProgress.snapTo(0f)
            rippleProgress.animateTo(1f, tween(durationMillis = 300, easing = FastOutSlowInEasing))
        }
    }

    BoxWithConstraints(modifier = modifier) {
        val topPx = with(density) { topReserve.toPx() }
        val bottomPx = with(density) { bottomReserve.toPx() }
        val d = density.density

        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val rect = computeCutoutRect(w, h, topPx, bottomPx, d)
            val left = rect.left
            val right = rect.right
            val top = rect.top
            val bottom = rect.bottom
            val side = rect.width

            val maskColor = Color.Black.copy(alpha = 0.22f)
            drawRect(color = maskColor, topLeft = Offset.Zero, size = Size(w, top.coerceAtLeast(0f)))
            if (bottom < h) {
                drawRect(color = maskColor, topLeft = Offset(0f, bottom), size = Size(w, h - bottom))
            }
            drawRect(color = maskColor, topLeft = Offset(0f, top), size = Size(left.coerceAtLeast(0f), bottom - top))
            if (right < w) {
                drawRect(color = maskColor, topLeft = Offset(right, top), size = Size(w - right, bottom - top))
            }

            val bracketStroke = Stroke(
                width = 3.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            )
            val arm = 26.dp.toPx()
            val cr = 10.dp.toPx()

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
            listOf(topLeftPath, topRightPath, bottomRightPath, bottomLeftPath).forEach { p ->
                drawPath(path = p, color = accent, style = bracketStroke)
            }

            val centerY = (top + bottom) / 2f
            val reticleHalf = 6.dp.toPx()
            drawLine(
                color = accent,
                start = Offset(w / 2f - reticleHalf, centerY),
                end = Offset(w / 2f + reticleHalf, centerY),
                strokeWidth = 2.dp.toPx(),
            )
            drawLine(
                color = accent,
                start = Offset(w / 2f, centerY - reticleHalf),
                end = Offset(w / 2f, centerY + reticleHalf),
                strokeWidth = 2.dp.toPx(),
            )

            val beamY = top + side * (0.08f + 0.84f * beamPosition.value)
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, accent, Color.Transparent),
                    startX = left + 8.dp.toPx(),
                    endX = right - 8.dp.toPx(),
                ),
                start = Offset(left + 8.dp.toPx(), beamY),
                end = Offset(right - 8.dp.toPx(), beamY),
                strokeWidth = if (isSeeking) 2.5.dp.toPx() else 1.5.dp.toPx(),
                alpha = if (isSeeking) 0.9f else 0.3f,
            )

            val rp = rippleProgress.value
            if (rp < 1f) {
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(
                        left + side * 0.5f * (1f - (0.3f + 1.2f * rp)),
                        top + side * 0.5f * (1f - (0.3f + 1.2f * rp)),
                    ),
                    size = Size(side * (0.3f + 1.2f * rp), side * (0.3f + 1.2f * rp)),
                    cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
                    style = Stroke(width = 2.dp.toPx()),
                    alpha = (1f - rp) * 0.85f,
                )
            }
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
                alpha = if (isCameraPlaceholder) 0.11f - index * 0.018f else 0.08f,
            )
        }
        val outerR = base * 0.43f
        val tick = 12.dp.toPx()
        drawLine(accent, Offset(center.x - outerR - tick, center.y), Offset(center.x - outerR + tick * 0.4f, center.y), 1.2.dp.toPx(), alpha = 0.16f)
        drawLine(accent, Offset(center.x + outerR - tick * 0.4f, center.y), Offset(center.x + outerR + tick, center.y), 1.2.dp.toPx(), alpha = 0.16f)
        drawLine(accent, Offset(center.x, center.y - outerR - tick), Offset(center.x, center.y - outerR + tick * 0.4f), 1.2.dp.toPx(), alpha = 0.16f)
        drawLine(accent, Offset(center.x, center.y + outerR - tick * 0.4f), Offset(center.x, center.y + outerR + tick), 1.2.dp.toPx(), alpha = 0.16f)
    }
}
