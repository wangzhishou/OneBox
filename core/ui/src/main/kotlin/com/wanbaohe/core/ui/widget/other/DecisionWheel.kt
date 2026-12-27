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
 *
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.wanbaohe.core.ui.widget.other

import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePlay
import com.wanbaohe.com.color.ColorGenerator
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * 扇区角度区间（度，从 0° 起顺时针累积，总和 360°）。
 */
@Immutable
data class WheelSectorRange(
    val startOffsetDeg: Float,
    val sweepDeg: Float
) {
    val centerOffsetDeg: Float get() = startOffsetDeg + sweepDeg / 2f
}

/**
 * 根据选项权重计算每个扇区的角度区间。
 */
fun computeWheelSectorRanges(weights: List<Float>): List<WheelSectorRange> {
    if (weights.isEmpty()) return emptyList()
    val safeWeights = weights.map { it.coerceAtLeast(0f) }
    val total = safeWeights.sum()
    if (total <= 0f) {
        val equalSweep = 360f / weights.size
        return List(weights.size) { i -> WheelSectorRange(i * equalSweep, equalSweep) }
    }
    var cursor = 0f
    return safeWeights.mapIndexed { index, w ->
        val sweep = if (index == safeWeights.lastIndex) {
            (360f - cursor).coerceAtLeast(0f)
        } else {
            (w / total) * 360f
        }
        val range = WheelSectorRange(startOffsetDeg = cursor, sweepDeg = sweep)
        cursor += sweep
        range
    }
}

/** 给定归一化角度 [0, 360)，返回命中的扇区下标。 */
fun findWheelSectorIndex(ranges: List<WheelSectorRange>, normalizedAngle: Float): Int {
    if (ranges.isEmpty()) return -1
    val angle = ((normalizedAngle % 360f) + 360f) % 360f
    ranges.forEachIndexed { index, range ->
        if (angle >= range.startOffsetDeg && angle < range.startOffsetDeg + range.sweepDeg) {
            return index
        }
    }
    return ranges.lastIndex
}

private fun ellipsizeToWidth(label: String, paint: android.graphics.Paint, maxWidth: Float): String {
    if (maxWidth <= 0f || paint.measureText(label) <= maxWidth) return label
    val ellipsis = "…"
    val ellipsisWidth = paint.measureText(ellipsis)
    if (ellipsisWidth > maxWidth) return ellipsis
    var end = label.length
    while (end > 0 && paint.measureText(label, 0, end) + ellipsisWidth > maxWidth) {
        end--
    }
    return label.substring(0, end.coerceAtLeast(0)) + ellipsis
}

@Immutable
data class DecisionWheelItem(
    val label: String,
    val color: Color,
    val enabled: Boolean = true,
    val weight: Float = 1f
)

/**
 * 精工 2D 决策转盘绘制组件（用于弹窗、静态降级与低端 GPU 兜底）。
 *
 * 与 3D GLES 机芯保持同一套视觉语言：
 * - 100% 跟随当前 App 主题的双层拉丝金属感外环；
 * - 按真实加权扇区边界排布的立体金属销钉；
 * - HCT 柔釉扇区 + 极细刻槽分隔 + 径向向心排版文字；
 * - 被移除扇区低对比度灰阶 + 删除线语义清晰。
 */
@Composable
fun DecisionWheelCanvas(
    items: List<DecisionWheelItem>,
    rotation: Float,
    selectedIndex: Int? = null,
    highlightAlpha: Float = 0f,
    pulse: Float = 0f,
    onSegmentClick: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.surface.luminance() < 0.5f

    val sectorRanges = remember(items) {
        computeWheelSectorRanges(items.map { it.weight })
    }
    val harmonizedColors = remember(items, isDark) {
        items.map { ColorGenerator.harmonizeSectorForTheme(it.color, isDark) }
    }
    val latestItems by rememberUpdatedState(items)
    val latestRanges by rememberUpdatedState(sectorRanges)
    val latestRotation by rememberUpdatedState(rotation)
    val latestOnSegmentClick by rememberUpdatedState(onSegmentClick)

    val labelPaint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = android.graphics.Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
    }

    val bezelLight = if (isDark) {
        colorScheme.onSurface.copy(alpha = 0.24f)
    } else {
        colorScheme.surfaceContainerLowest
    }
    val bezelBase = colorScheme.surfaceContainerHigh
    val bezelShadow = if (isDark) {
        Color.Black.copy(alpha = 0.55f)
    } else {
        colorScheme.onSurface.copy(alpha = 0.18f)
    }
    val pegHighlight = if (isDark) {
        colorScheme.onSurface.copy(alpha = 0.88f)
    } else {
        colorScheme.surfaceContainerLowest
    }
    val pegBody = if (isDark) {
        colorScheme.primary.copy(alpha = 0.72f)
    } else {
        colorScheme.outline
    }
    val grooveColor = if (isDark) {
        Color.White.copy(alpha = 0.14f)
    } else {
        Color.Black.copy(alpha = 0.10f)
    }
    val removedSectorColor = if (isDark) {
        colorScheme.surfaceContainerHigh
    } else {
        colorScheme.surfaceVariant
    }

    Canvas(
        modifier = modifier.pointerInput(Unit) {
            detectTapGestures { tapOffset: Offset ->
                val currentItems = latestItems
                val currentRanges = latestRanges
                if (currentItems.isEmpty() || currentRanges.isEmpty()) return@detectTapGestures

                val center = Offset(size.width / 2f, size.height / 2f)
                val dx = tapOffset.x - center.x
                val dy = tapOffset.y - center.y
                val distance = sqrt(dx * dx + dy * dy)
                val radius = min(size.width, size.height) / 2f * 0.92f

                if (distance > radius || distance < radius * 0.22f) return@detectTapGestures

                var angle = Math.toDegrees(kotlin.math.atan2(dy.toDouble(), dx.toDouble())).toFloat()
                if (angle < 0f) angle += 360f

                val adjusted = (angle + 90f - (latestRotation % 360f) + 360f) % 360f
                val idx = findWheelSectorIndex(currentRanges, adjusted)
                if (idx in currentItems.indices) {
                    latestOnSegmentClick(idx)
                }
            }
        }
    ) {
        if (items.isEmpty() || sectorRanges.isEmpty()) return@Canvas

        // 1. Borderless, shadowless satin ceramic dial + radial text + rim pegs
        val canvasSize = size.minDimension
        val dialRadius = canvasSize * 0.495f
        val center = Offset(size.width / 2f, size.height / 2f)

        rotate(degrees = rotation, pivot = center) {
            items.forEachIndexed { index, item ->
                val range = sectorRanges[index]
                val startAngle = range.startOffsetDeg - 90f
                val sectorAngle = range.sweepDeg
                if (sectorAngle <= 0f) return@forEachIndexed

                val backgroundColor = if (item.enabled) harmonizedColors[index] else removedSectorColor
                val contentColor = ColorGenerator.contentColorFor(backgroundColor)
                val isSelected = selectedIndex == index
                val pulseScale = if (isSelected) 1f + 0.025f * pulse else 1f
                val localRadius = dialRadius * pulseScale

                drawArc(
                    color = backgroundColor.copy(alpha = if (item.enabled) 0.76f else 0.62f),
                    startAngle = startAngle,
                    sweepAngle = sectorAngle,
                    useCenter = true,
                    topLeft = Offset(center.x - localRadius, center.y - localRadius),
                    size = Size(localRadius * 2f, localRadius * 2f)
                )

                if (isSelected && highlightAlpha > 0f) {
                    drawArc(
                        color = colorScheme.primary.copy(alpha = highlightAlpha * 1.4f),
                        startAngle = startAngle,
                        sweepAngle = sectorAngle,
                        useCenter = true,
                        topLeft = Offset(center.x - localRadius, center.y - localRadius),
                        size = Size(localRadius * 2f, localRadius * 2f)
                    )
                }

                // Hairline engraved radial groove
                val startRad = Math.toRadians(startAngle.toDouble())
                drawLine(
                    color = grooveColor,
                    start = center,
                    end = Offset(
                        center.x + dialRadius * cos(startRad).toFloat(),
                        center.y + dialRadius * sin(startRad).toFloat()
                    ),
                    strokeWidth = 1.dp.toPx(),
                    cap = StrokeCap.Round
                )

                // Radial inward typography along sector bisector
                val midAngleDeg = startAngle + sectorAngle / 2f
                val worldMidDeg = ((midAngleDeg + rotation) % 360f + 360f) % 360f
                val flipText = worldMidDeg > 90f && worldMidDeg < 270f
                val textCenterRadius = dialRadius * 0.60f
                val radialSpan = dialRadius * 0.50f
                val arcThicknessAtMid = (sectorAngle / 360f * 2f * Math.PI * (dialRadius * 0.56f)).toFloat()

                drawContext.canvas.nativeCanvas.apply {
                    save()
                    translate(center.x, center.y)
                    rotate(midAngleDeg)
                    if (flipText) {
                        rotate(180f)
                    }

                    val targetPx = min(dialRadius * 0.135f, arcThicknessAtMid * 0.52f).coerceIn(20f, 40f)
                    labelPaint.textSize = targetPx
                    labelPaint.color = contentColor.copy(alpha = if (item.enabled) 0.94f else 0.52f).toArgb()
                    labelPaint.isStrikeThruText = !item.enabled

                    var px = targetPx
                    val minPx = 18f
                    while (px > minPx && labelPaint.measureText(item.label) > radialSpan) {
                        px -= 1.5f
                        labelPaint.textSize = px
                    }
                    val displayLabel = ellipsizeToWidth(item.label, labelPaint, radialSpan)
                    val fm = labelPaint.fontMetrics
                    val baselineOffset = -(fm.ascent + fm.descent) * 0.5f
                    val tx = if (flipText) -textCenterRadius else textCenterRadius
                    drawText(displayLabel, tx, baselineOffset, labelPaint)
                    restore()
                }
            }

            // Subtle metallic rim pegs at weighted sector boundaries (no shadows)
            val pegOrbit = dialRadius * 0.945f
            val pegRadius = (canvasSize * 0.011f).coerceIn(2.2f, 5.5f)
            sectorRanges.forEach { range ->
                val rad = Math.toRadians((range.startOffsetDeg - 90f).toDouble())
                val px = center.x + pegOrbit * cos(rad).toFloat()
                val py = center.y + pegOrbit * sin(rad).toFloat()
                drawCircle(
                    color = pegBody,
                    radius = pegRadius,
                    center = Offset(px, py)
                )
                drawCircle(
                    color = pegHighlight,
                    radius = pegRadius * 0.42f,
                    center = Offset(px - pegRadius * 0.22f, py - pegRadius * 0.22f)
                )
            }
        }
    }
}

/**
 * 精工 12 点拨片指针（支持物理偏折角度 [deflectionDeg]）。
 */
@Composable
fun DecisionWheelPointer(
    color: Color = MaterialTheme.colorScheme.primary,
    markerColor: Color = MaterialTheme.colorScheme.onPrimary,
    deflectionDeg: Float = 0f,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val pivotRing = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainerHighest
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
    }

    Canvas(
        modifier = modifier
            .size(34.dp, 46.dp)
            .graphicsLayer {
                rotationZ = deflectionDeg
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.22f)
            }
    ) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f

        // Clean borderless, shadowless faceted needle
        val leftFacet = Path().apply {
            moveTo(cx, h * 0.92f)
            lineTo(w * 0.20f, h * 0.22f)
            lineTo(cx, h * 0.04f)
            close()
        }
        val rightFacet = Path().apply {
            moveTo(cx, h * 0.92f)
            lineTo(w * 0.80f, h * 0.22f)
            lineTo(cx, h * 0.04f)
            close()
        }
        drawPath(path = leftFacet, color = color)
        drawPath(path = rightFacet, color = ColorGenerator.changeM3HCT(color, tone = -6f))

        val pivotCenter = Offset(cx, h * 0.24f)
        drawCircle(color = pivotRing, radius = w * 0.17f, center = pivotCenter)
        drawCircle(color = markerColor.copy(alpha = 0.9f), radius = w * 0.08f, center = pivotCenter)
    }
}

/**
 * 精工常驻中心旋钮轴盖（旋转时保持可见、不留中心缝）。
 */
@Composable
fun DecisionWheelSpinButton(
    onClick: () -> Unit,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    isSpinning: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.surface.luminance() < 0.5f
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && !isSpinning) 0.91f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "hub_press_scale"
    )

    val rimOuter = if (isDark) colorScheme.onSurface.copy(alpha = 0.26f) else colorScheme.surfaceContainerLowest
    val rimShadow = Color.Black.copy(alpha = if (isDark) 0.48f else 0.18f)

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(CircleShape)
            .clickable(
                enabled = !isSpinning,
                onClick = onClick,
                indication = null,
                interactionSource = interactionSource
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = size.minDimension * 0.5f
            val center = Offset(size.width * 0.5f, size.height * 0.5f)
            drawCircle(
                color = containerColor,
                radius = r,
                center = center
            )
            drawCircle(
                color = colorScheme.primary.copy(alpha = if (isSpinning) 0.45f else 0.22f),
                radius = r * 0.82f,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )
        }
        if (!isSpinning) {
            Icon(
                imageVector = Icons.Outlined.LinePlay,
                contentDescription = stringResource(R.string.start),
                tint = contentColor,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

/**
 * 完整的即插即用决策转盘组件（用于 [DecisionWheelDialog] 等轻量弹窗场景）。
 */
@Composable
fun DecisionWheel(
    items: List<DecisionWheelItem>,
    onItemSelected: (DecisionWheelItem) -> Unit,
    modifier: Modifier = Modifier,
    onSpinningStateChanged: ((Boolean) -> Unit)? = null,
    spinDurationMillis: Int = 4000,
    spinSpeedMultiplier: Float = 1f,
    pointerColor: Color? = null,
    centerButtonColor: Color? = null,
    enabled: Boolean = true
) {
    if (items.size < 2) return

    var isAnimating by remember { mutableStateOf(false) }
    var targetRotation by remember { mutableFloatStateOf(0f) }

    val customEasing = CubicBezierEasing(0.33f, 0.0f, 0.2f, 1.0f)
    val rotationAnim = remember { Animatable(0f) }
    val latestIsAnimating by rememberUpdatedState(isAnimating)
    val latestItems by rememberUpdatedState(items)

    LaunchedEffect(targetRotation) {
        val from = rotationAnim.value
        if (from == targetRotation) return@LaunchedEffect

        rotationAnim.animateTo(
            targetValue = targetRotation,
            animationSpec = tween(
                durationMillis = spinDurationMillis,
                easing = customEasing
            )
        )

        if (latestIsAnimating) {
            isAnimating = false
            onSpinningStateChanged?.invoke(false)

            val currentItems = latestItems
            if (currentItems.isNotEmpty()) {
                val ranges = computeWheelSectorRanges(currentItems.map { it.weight })
                val normalizedRotation = ((360f - (targetRotation % 360f)) % 360f)
                val selectedIndex = findWheelSectorIndex(ranges, normalizedRotation)
                if (selectedIndex in currentItems.indices) {
                    onItemSelected(currentItems[selectedIndex])
                }
            }
        }
    }

    val rotation = rotationAnim.value
    val colorScheme = MaterialTheme.colorScheme
    val actualPointerColor = pointerColor ?: colorScheme.primary
    val actualCenterColor = centerButtonColor ?: colorScheme.surfaceContainerHigh
    val pointerContentColor = colorScheme.onPrimary
    val centerContentColor = colorScheme.onSurface

    Box(
        modifier = modifier
            .fillMaxWidth(0.84f)
            .widthIn(max = 420.dp)
            .aspectRatio(1f),
        contentAlignment = Alignment.Center
    ) {
        DecisionWheelCanvas(
            items = items,
            rotation = rotation,
            modifier = Modifier.fillMaxSize()
        )

        DecisionWheelPointer(
            color = actualPointerColor,
            markerColor = pointerContentColor,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-6).dp)
        )

        DecisionWheelSpinButton(
            onClick = {
                if (!isAnimating && enabled) {
                    isAnimating = true
                    onSpinningStateChanged?.invoke(true)
                    val baseRotations = (Random.nextInt(5, 9) * 360f) * spinSpeedMultiplier
                    val randomAngle = Random.nextFloat() * 360f
                    targetRotation = rotation + baseRotations + randomAngle
                }
            },
            containerColor = actualCenterColor,
            contentColor = centerContentColor,
            isSpinning = isAnimating || !enabled,
            modifier = Modifier.size(68.dp)
        )
    }
}
