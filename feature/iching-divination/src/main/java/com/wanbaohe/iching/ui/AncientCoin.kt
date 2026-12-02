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

package com.wanbaohe.iching.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 三枚古铜钱的经卦纹样：乾（☰）、坤（☷）、离（☲） */
enum class CoinEmblem(val lines: List<Boolean>) {
    QIAN(listOf(true, true, true)),
    KUN(listOf(false, false, false)),
    LI(listOf(true, false, true)),
}

/**
 * 轻量自绘古铜钱（方孔圆钱）：
 * 替代原先 274 KB 的重型自动矢量化路径，具备金属层次、方孔倒角、
 * 正面八卦爻纹（字面 = 3）与背面水波暗纹（背面 = 2），在任意主题下均保持清晰辨识度。
 */
@Composable
fun AncientCoin(
    isFront: Boolean,
    emblem: CoinEmblem,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val onPrimaryContainer = MaterialTheme.colorScheme.onPrimaryContainer
    val surfaceContainerHighest = MaterialTheme.colorScheme.surfaceContainerHighest
    val tertiaryContainer = MaterialTheme.colorScheme.tertiaryContainer

    // 柔和古铜/温润金调：与主题容器色融合，保持高质感又不突兀
    val rimLight = remember(primaryContainer, tertiaryContainer) {
        lerp(primaryContainer, Color(0xFFE7C582), 0.55f)
    }
    val rimDark = remember(onPrimaryContainer) {
        lerp(onPrimaryContainer, Color(0xFF7B5724), 0.55f)
    }
    val faceCenter = remember(primaryContainer, surfaceContainerHighest, isFront) {
        val base = if (isFront) Color(0xFFD5A95E) else Color(0xFFA98752)
        lerp(primaryContainer, base, 0.58f)
    }
    val faceEdge = remember(onPrimaryContainer, isFront) {
        val base = if (isFront) Color(0xFF8C6429) else Color(0xFF6B512B)
        lerp(onPrimaryContainer, base, 0.52f)
    }
    val glyphColor = remember(onPrimaryContainer, isFront) {
        val base = if (isFront) Color(0xFF3E280D) else Color(0xFF47331A)
        lerp(onPrimaryContainer, base, 0.45f)
    }
    val holeBackground = MaterialTheme.colorScheme.surfaceContainerLow

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val r = w / 2f
        val center = Offset(r, r)

        // 1. 外缘金属渐变环
        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(rimLight, faceCenter, rimDark),
                start = Offset(0f, 0f),
                end = Offset(w, w),
            ),
            radius = r,
            center = center,
        )

        // 2. 内凹钱面（正面偏暖亮、背面偏沉稳古铜）
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(faceCenter, faceEdge),
                center = Offset(r * 0.78f, r * 0.72f),
                radius = r * 1.05f,
            ),
            radius = r * 0.87f,
            center = center,
        )

        // 3. 外郭细边高光
        drawCircle(
            color = rimLight.copy(alpha = 0.65f),
            radius = r * 0.87f,
            center = center,
            style = Stroke(width = w * 0.022f),
        )

        // 4. 正面经卦纹 / 背面水波纹
        if (isFront) {
            drawFrontTrigramMarkings(
                emblem = emblem,
                center = center,
                radius = r,
                glyphColor = glyphColor,
                highlightColor = rimLight.copy(alpha = 0.45f),
            )
        } else {
            drawBackRippleMarkings(
                center = center,
                radius = r,
                glyphColor = glyphColor.copy(alpha = 0.72f),
            )
        }

        // 5. 居中方孔 + 内郭凸边
        val holeSize = w * 0.27f
        val holeHalf = holeSize / 2f
        val rimPad = w * 0.036f
        drawRoundRect(
            color = rimDark.copy(alpha = 0.8f),
            topLeft = Offset(r - holeHalf - rimPad, r - holeHalf - rimPad),
            size = Size(holeSize + rimPad * 2f, holeSize + rimPad * 2f),
            cornerRadius = CornerRadius(w * 0.035f, w * 0.035f),
            style = Stroke(width = w * 0.028f),
        )
        drawRoundRect(
            color = holeBackground,
            topLeft = Offset(r - holeHalf, r - holeHalf),
            size = Size(holeSize, holeSize),
            cornerRadius = CornerRadius(w * 0.022f, w * 0.022f),
        )
    }
}

private fun DrawScope.drawFrontTrigramMarkings(
    emblem: CoinEmblem,
    center: Offset,
    radius: Float,
    glyphColor: Color,
    highlightColor: Color,
) {
    val barWidth = radius * 0.54f
    val barStroke = radius * 0.068f
    val yPositions = listOf(center.y - radius * 0.62f, center.y - radius * 0.50f, center.y - radius * 0.38f)

    // 上方经卦三爻（自上而下绘制）
    emblem.lines.forEachIndexed { idx, isYang ->
        val y = yPositions[idx]
        drawTrigramBar(center.x, y, barWidth, barStroke, isYang, glyphColor)
    }

    // 下方对称经卦三爻
    val bottomYs = listOf(center.y + radius * 0.38f, center.y + radius * 0.50f, center.y + radius * 0.62f)
    emblem.lines.forEachIndexed { idx, isYang ->
        val y = bottomYs[idx]
        drawTrigramBar(center.x, y, barWidth, barStroke, isYang, glyphColor)
    }

    // 左右星点装饰（正面独有特征，便于瞬间辨认）
    val dotR = radius * 0.055f
    drawCircle(color = glyphColor, radius = dotR, center = Offset(center.x - radius * 0.56f, center.y))
    drawCircle(color = glyphColor, radius = dotR, center = Offset(center.x + radius * 0.56f, center.y))
    drawCircle(color = highlightColor, radius = dotR * 0.45f, center = Offset(center.x - radius * 0.56f, center.y - dotR * 0.25f))
    drawCircle(color = highlightColor, radius = dotR * 0.45f, center = Offset(center.x + radius * 0.56f, center.y - dotR * 0.25f))
}

private fun DrawScope.drawTrigramBar(
    cx: Float,
    y: Float,
    width: Float,
    strokeWidth: Float,
    isYang: Boolean,
    color: Color,
) {
    val half = width / 2f
    if (isYang) {
        drawLine(
            color = color,
            start = Offset(cx - half, y),
            end = Offset(cx + half, y),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )
    } else {
        val gapHalf = width * 0.13f
        drawLine(
            color = color,
            start = Offset(cx - half, y),
            end = Offset(cx - gapHalf, y),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(cx + gapHalf, y),
            end = Offset(cx + half, y),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawBackRippleMarkings(
    center: Offset,
    radius: Float,
    glyphColor: Color,
) {
    val stroke = Stroke(width = radius * 0.052f, cap = StrokeCap.Round)
    // 同心水波弧：上下左右四组轻弧
    val radii = listOf(radius * 0.54f, radius * 0.68f)
    val startAngles = listOf(-120f, 60f, -30f, 150f)
    radii.forEach { arcR ->
        val topLeft = Offset(center.x - arcR, center.y - arcR)
        val arcSize = Size(arcR * 2f, arcR * 2f)
        startAngles.forEach { start ->
            drawArc(
                color = glyphColor,
                startAngle = start,
                sweepAngle = 56f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = stroke,
            )
        }
    }
}

/** 静止三枚铜钱一排（起卦首页展示） */
@Composable
fun StaticCoinTripleRow(
    coinSize: Dp,
    spacing: Dp,
    modifier: Modifier = Modifier,
) {
    val emblems = remember { CoinEmblem.entries }
    BoxWithConstraints(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val fittedSize = ((maxWidth - spacing * 2) / 3).coerceAtMost(coinSize)
        Row(horizontalArrangement = Arrangement.spacedBy(spacing, Alignment.CenterHorizontally)) {
            emblems.forEach { emblem ->
                AncientCoin(isFront = true, emblem = emblem, size = fittedSize)
            }
        }
    }
}

/**
 * 真实 3D 物理抛币舞台：
 * - 三枚铜钱按 [durationMs] 自适应错峰起跳与飞行时长，保证单摇与一键成卦均完整落桌弹跳；
 * - 飞行期在 `graphicsLayer` 内直接读取 `Animatable` 进度（零重组跑满高刷帧率）；
 * - 翻转越过 90° 时实时切换正/反面，落地瞬间精确停在 [pendingCoins] 真实正反并伴随阻尼弹跳、动态阴影与触觉反馈。
 */
@Composable
fun TossingCoinStage(
    pendingCoins: List<Boolean>,
    tossId: Int,
    durationMs: Long = 920L,
    coinSize: Dp = 92.dp,
    spacing: Dp = 20.dp,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val emblems = remember { CoinEmblem.entries }
    val p0 = remember(tossId) { Animatable(0f) }
    val p1 = remember(tossId) { Animatable(0f) }
    val p2 = remember(tossId) { Animatable(0f) }
    val progresses = remember(tossId) { listOf(p0, p1, p2) }

    val staggerStepMs = if (durationMs < 700L) 45L else 60L
    val flightDurationMs = (durationMs - staggerStepMs * 2 - 40L).coerceAtLeast(240L).toInt()

    // 每枚铜钱错峰参数：半圈数确保偶数=正面、奇数=背面，严格落到 pendingCoins[i]
    val specs = remember(tossId, pendingCoins, staggerStepMs) {
        val baseHalfTurns = listOf(6, 8, 6)
        val peakDps = listOf(108f, 128f, 114f)
        val wobbleDegs = listOf(-14f, 10f, 16f)
        val staggerMs = listOf(0L, staggerStepMs, staggerStepMs * 2)
        List(3) { i ->
            val targetFront = pendingCoins.getOrElse(i) { true }
            val halfTurns = baseHalfTurns[i] + if (targetFront) 0 else 1
            CoinTossSpec(
                totalRotationX = halfTurns * 180f,
                peakHeightDp = peakDps[i],
                wobbleZ = wobbleDegs[i],
                staggerMs = staggerMs[i],
            )
        }
    }

    LaunchedEffect(tossId, flightDurationMs) {
        progresses.forEachIndexed { index, anim ->
            launch {
                val spec = specs[index]
                if (spec.staggerMs > 0L) delay(spec.staggerMs)
                anim.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = flightDurationMs, easing = LinearEasing),
                )
                // 铜钱落桌瞬间轻震反馈
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }

    val shadowColor = MaterialTheme.colorScheme.onSurface

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth().height(coinSize + 148.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        val fittedSize = ((maxWidth - spacing * 2) / 3).coerceAtMost(coinSize)
        Row(
            horizontalArrangement = Arrangement.spacedBy(spacing, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.Bottom,
        ) {
            emblems.forEachIndexed { index, emblem ->
                val anim = progresses[index]
                val spec = specs[index]
                val isFrontNow by remember(tossId, index) {
                    derivedStateOf {
                        val deg = coinRotationX(anim.value, spec.totalRotationX)
                        cos(deg * PI / 180.0) >= 0.0
                    }
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AncientCoin(
                        isFront = isFrontNow,
                        emblem = emblem,
                        size = fittedSize,
                        modifier = Modifier.graphicsLayer {
                            val t = anim.value
                            val heightDp = coinHeightDp(t, spec.peakHeightDp)
                            val degX = coinRotationX(t, spec.totalRotationX)
                            cameraDistance = 12f * density
                            translationY = -heightDp.dp.toPx()
                            rotationX = degX
                            rotationZ = spec.wobbleZ * sin(t * PI.toFloat()) * (1f - t)
                            // 腾空略微放大营造靠近镜头纵深感
                            val scale = 1f + (heightDp / spec.peakHeightDp) * 0.10f
                            scaleX = scale
                            scaleY = scale
                        },
                    )
                    // 地面动态投影：腾空越高压得越浅越窄，落地瞬间收实
                    Canvas(
                        modifier = Modifier
                            .width(fittedSize * 0.78f)
                            .height(12.dp)
                            .graphicsLayer {
                                val t = anim.value
                                val ratio = (coinHeightDp(t, spec.peakHeightDp) / spec.peakHeightDp).coerceIn(0f, 1f)
                                val scale = 1f - ratio * 0.42f
                                scaleX = scale
                                scaleY = scale
                                alpha = 0.28f - ratio * 0.16f
                            },
                    ) {
                        drawOval(color = shadowColor)
                    }
                }
            }
        }
    }
}

private data class CoinTossSpec(
    val totalRotationX: Float,
    val peakHeightDp: Float,
    val wobbleZ: Float,
    val staggerMs: Long,
)

/** 分段抛物线 + 两段阻尼弹跳高度曲线（单位 dp） */
private fun coinHeightDp(t: Float, peakDp: Float): Float = when {
    t <= 0.70f -> {
        val u = t / 0.70f
        4f * peakDp * u * (1f - u)
    }
    t <= 0.88f -> {
        val u = (t - 0.70f) / 0.18f
        4f * (peakDp * 0.18f) * u * (1f - u)
    }
    else -> {
        val u = ((t - 0.88f) / 0.12f).coerceIn(0f, 1f)
        4f * (peakDp * 0.05f) * u * (1f - u)
    }
}

/** 空中高速翻转，首次触桌后缓慢收正 */
private fun coinRotationX(t: Float, totalDeg: Float): Float {
    val ease = 1f - (1f - t) * (1f - t) * (1f - t)
    val clamped = if (t >= 0.96f) 1f else ease
    return totalDeg * clamped
}
