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

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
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
 * 权重 <= 0 的扇区回退为最小可见占比（或全部为 0 时等分），确保盘面与抽样逻辑一致。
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

/** 按像素宽度截断文案,超长补省略号,避免扇区标签互相压字。 */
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

/**
 * 转盘选项数据
 */
@Immutable
data class DecisionWheelItem(
    val label: String,
    val color: Color,
    /**
     * false 表示该选项已被"抽后移除"摘掉。
     *
     * 盘面上仍然保留它的扇区（去掉会改变扇区角度、把结果计算全打乱），但整个扇区置灰、
     * 文字加删除线 —— 只降饱和度的话用户根本分不清"颜色淡"和"已被抽走"。
     */
    val enabled: Boolean = true,
    /**
     * 扇区权重，用于按比例绘制扇区弧度，默认 1f（等分）。
     */
    val weight: Float = 1f
)

/**
 * 转盘 Canvas 绘制组件
 *
 * 采用扁平风格：不绘制扇区边框与外圈边框。
 *
 * @param items 转盘选项列表
 * @param rotation 当前旋转角度（度）
 * @param selectedIndex 当前选中/高亮的扇区索引
 * @param highlightAlpha 高亮叠加层的透明度
 * @param pulse 选中扇区的脉冲缩放值 [0, 1]
 * @param onSegmentClick 扇区点击回调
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
    val sectorRanges = remember(items) {
        computeWheelSectorRanges(items.map { it.weight })
    }
    val latestItems by rememberUpdatedState(items)
    val latestRanges by rememberUpdatedState(sectorRanges)
    val latestRotation by rememberUpdatedState(rotation)
    val latestOnSegmentClick by rememberUpdatedState(onSegmentClick)
    val labelPaint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = android.graphics.Paint.Align.CENTER
        }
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
                val radius = min(size.width, size.height) / 2f

                if (distance > radius) return@detectTapGestures

                var angle =
                    Math.toDegrees(kotlin.math.atan2(dy.toDouble(), dx.toDouble())).toFloat()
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

        val canvasSize = size.minDimension
        val radius = canvasSize / 2
        val center = Offset(size.width / 2, size.height / 2)

        // 被移除扇区的灰。用中性灰而不是"原色降饱和"：后者在浅色盘面上几乎看不出差别。
        val removedSectorColor = Color(0xFF9E9E9E)

        rotate(degrees = rotation, pivot = center) {
            items.forEachIndexed { index, item ->
                val range = sectorRanges[index]
                val startAngle = range.startOffsetDeg - 90f
                val sectorAngle = range.sweepDeg
                if (sectorAngle <= 0f) return@forEachIndexed

                // 被移除的扇区统一画成灰：颜色语义在这里比"保留原色降低饱和"清楚得多
                val backgroundColor = if (item.enabled) item.color else removedSectorColor
                val contentColor = ColorGenerator.contentColorFor(backgroundColor)

                val isSelected = selectedIndex == index
                val pulseScale = if (isSelected) 1f + 0.04f * pulse else 1f
                val localRadius = radius * pulseScale

                drawArc(
                    color = backgroundColor,
                    startAngle = startAngle,
                    sweepAngle = sectorAngle,
                    useCenter = true,
                    topLeft = Offset(
                        center.x - localRadius,
                        center.y - localRadius
                    ),
                    size = Size(localRadius * 2, localRadius * 2)
                )

                if (isSelected && highlightAlpha > 0f) {
                    drawArc(
                        color = contentColor.copy(alpha = highlightAlpha),
                        startAngle = startAngle,
                        sweepAngle = sectorAngle,
                        useCenter = true,
                        topLeft = Offset(center.x - localRadius, center.y - localRadius),
                        size = Size(localRadius * 2, localRadius * 2)
                    )
                }

                val textAngle = Math.toRadians((startAngle + sectorAngle / 2f).toDouble())
                val textRadius = radius * 0.65f
                val textX = center.x + textRadius * cos(textAngle).toFloat()
                val textY = center.y + textRadius * sin(textAngle).toFloat()

                drawContext.canvas.nativeCanvas.apply {
                    labelPaint.color = contentColor.copy(alpha = if (item.enabled) 1f else 0.62f).toArgb()
                    // 删除线是"这个已经出局了"最不需要解释的表达
                    labelPaint.isStrikeThruText = !item.enabled
                    // 先把字号收到扇区弧长里，仍放不下再省略，避免西语短语只剩一个词
                    val maxTextWidth = (sectorAngle / 360f * 2f * Math.PI * textRadius).toFloat() * 0.9f
                    var textSizePx = 40f
                    val minTextSize = 22f
                    labelPaint.textSize = textSizePx
                    if (maxTextWidth > 0f) {
                        while (textSizePx > minTextSize && labelPaint.measureText(item.label) > maxTextWidth) {
                            textSizePx -= 2f
                            labelPaint.textSize = textSizePx
                        }
                    }
                    val displayLabel = ellipsizeToWidth(item.label, labelPaint, maxTextWidth)
                    drawText(displayLabel, textX, textY + labelPaint.textSize * 0.35f, labelPaint)
                }
            }
        }
    }
}

/**
 * 转盘顶部指针指示器
 *
 * @param color 指针主体颜色
 * @param markerColor 指针顶部标记颜色
 */
@Composable
fun DecisionWheelPointer(
    color: Color,
    markerColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .size(40.dp, 60.dp)
    ) {
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(size.width / 2, size.height)
            lineTo(0f, 0f)
            lineTo(size.width, 0f)
            close()
        }
        drawPath(
            path = path,
            color = color
        )

        val r = size.minDimension * 0.14f
        drawCircle(
            color = markerColor,
            radius = r,
            center = Offset(size.width / 2f, r * 1.4f)
        )
    }
}

/**
 * 转盘中心旋转按钮
 *
 * @param onClick 点击回调
 * @param containerColor 按钮背景色
 * @param contentColor 图标/内容色
 */
@Composable
fun DecisionWheelSpinButton(
    onClick: () -> Unit,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(containerColor)
            .clickable(
                onClick = onClick,
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Outlined.LinePlay,
            contentDescription = stringResource(R.string.start),
            tint = contentColor,
            modifier = Modifier.size(40.dp)
        )
    }
}

/**
 * 完整的决策转盘组件，内置旋转动画和结果计算。
 *
 * 适合弹窗或即插即用的场景。如需更精细控制旋转过程，
 * 请使用 [DecisionWheelCanvas] + [DecisionWheelPointer] + [DecisionWheelSpinButton] 组合。
 *
 * @param items 转盘选项列表（至少2项）
 * @param onItemSelected 旋转停止后回调，参数为选中的选项
 * @param modifier Modifier
 * @param onSpinningStateChanged 旋转状态变化回调，true=开始旋转，false=旋转结束
 * @param spinDurationMillis 旋转动画时长（毫秒），默认 4000
 * @param spinSpeedMultiplier 旋转速度倍率，默认 1.0（影响圈数）
 * @param pointerColor 顶部指针颜色，默认由第一个选项颜色自动推导
 * @param centerButtonColor 中心按钮颜色，默认由第一个选项颜色自动推导
 * @param enabled 是否启用交互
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

    // 颜色推导
    val firstItemColor = items.firstOrNull()?.color ?: MaterialTheme.colorScheme.primaryContainer
    val (derivedPointerColor, derivedCenterColor) = remember(firstItemColor) {
        ColorGenerator.splitComplementaryPair(firstItemColor)
    }
    val actualPointerColor = pointerColor ?: derivedPointerColor
    val actualCenterColor = centerButtonColor ?: derivedCenterColor
    val pointerContentColor = remember(actualPointerColor) {
        ColorGenerator.contentColorFor(actualPointerColor)
    }
    val centerContentColor = remember(actualCenterColor) {
        ColorGenerator.contentColorFor(actualCenterColor)
    }

    Box(
        modifier = modifier
            .fillMaxWidth(0.8f)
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
                .offset(y = (-8).dp)
        )

        if (!isAnimating && enabled) {
            DecisionWheelSpinButton(
                onClick = {
                    if (!isAnimating) {
                        isAnimating = true
                        onSpinningStateChanged?.invoke(true)
                        val baseRotations =
                            (Random.nextInt(5, 9) * 360f) * spinSpeedMultiplier
                        val randomAngle = Random.nextFloat() * 360f
                        targetRotation = rotation + baseRotations + randomAngle
                    }
                },
                containerColor = actualCenterColor,
                contentColor = centerContentColor,
                modifier = Modifier.size(80.dp)
            )
        }
    }
}
