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

package com.wanbaohe.boardgame.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/** 拖动开始时只查询一次合法走法。摆棋没有走法限制。 */
class BoardDrag<P> private constructor(val from: P, val targets: Set<P>) {
    companion object {
        fun <P> start(from: P, legalTargets: ((P) -> Set<P>)?): BoardDrag<P>? {
            val targets = legalTargets?.invoke(from)
            if (targets != null && targets.isEmpty()) return null
            return BoardDrag(from, targets.orEmpty())
        }
    }
}

/** 只在操作变化时播放一次，进度在提示层绘制时读取。 */
class BoardCueMotion internal constructor(private val progress: () -> Float) {
    val turn: Float get() = progress()
    val hint: Float get() = 1f - kotlin.math.abs(2f * turn - 1f)
    val glow: Float get() = 1f - turn
}

@Composable
fun rememberBoardCueMotion(move: Any?, selection: Any?): BoardCueMotion {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(move, selection) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(620))
    }
    return remember { BoardCueMotion { progress.value } }
}

/** 双弧为选中，四段短弧为可吃。支持 2.5D/3D 椭圆透视投影，线条收在格内，边路也能看全。 */
fun DrawScope.drawBoardFocus(
    center: Offset,
    radius: Float,
    color: Color,
    turn: Float,
    capture: Boolean = false,
    radiusY: Float = radius,
) {
    val width = minOf(2.6.dp.toPx(), minOf(radius, radiusY) * .18f).coerceAtLeast(1.2.dp.toPx())
    val rx = (radius - width / 2f).coerceAtLeast(1f)
    val ry = (radiusY - width / 2f).coerceAtLeast(1f)
    val bounds = Size(2f * rx, 2f * ry)
    val origin = Offset(center.x - rx, center.y - ry)
    val stroke = Stroke(width, cap = StrokeCap.Round)
    val sweep = if (capture) 48f else 135f
    repeat(if (capture) 4 else 2) {
        val angle = if (capture) 21f + 90f * it else 22.5f + 180f * it - 110f * (1f - turn)
        drawArc(color, angle, sweep, false, origin, bounds, style = stroke)
    }
}

/**
 * 候选落点:实心点用容器色,外圈用对应的 on 色,短暂脉动（支持 2.5D/3D 椭圆透视投影）。
 */
fun DrawScope.drawPulsingDot(
    center: Offset,
    baseRadius: Float,
    color: Color,
    hint: Float,
    minAlpha: Float = 0.74f,
    maxAlpha: Float = 1f,
    edgeColor: Color = Color.Unspecified,
    edgeWidth: Float = 0f,
    baseRadiusY: Float = baseRadius,
) {
    val phase = hint.coerceIn(0f, 1f)
    val scale = 0.92f + 0.08f * phase
    val rx = (baseRadius * scale).coerceAtLeast(1f)
    val ry = (baseRadiusY * scale).coerceAtLeast(1f)
    val alpha = minAlpha + (maxAlpha - minAlpha) * phase
    val topLeft = Offset(center.x - rx, center.y - ry)
    val ovalSize = Size(rx * 2f, ry * 2f)
    drawOval(
        color = color.copy(alpha = alpha),
        topLeft = topLeft,
        size = ovalSize,
    )
    if (edgeColor != Color.Unspecified && edgeWidth > 0f) {
        drawOval(
            color = edgeColor.copy(alpha = 0.75f + 0.25f * phase),
            topLeft = topLeft,
            size = ovalSize,
            style = Stroke(width = edgeWidth),
        )
    }
}

/**
 * 贴着棋子外侧的一圈细线,跟着 [glow] 轻微呼吸（支持 2.5D/3D 椭圆透视投影）。
 * 线心在棋子半径之外,不会盖住棋面。
 */
fun DrawScope.drawMoveHalo(
    center: Offset,
    radius: Float,
    color: Color,
    glow: Float,
    strokeWidth: Float,
    strong: Boolean,
    radiusY: Float = radius,
) {
    val phase = glow.coerceIn(0f, 1f)
    val stroke = if (strong) strokeWidth else strokeWidth * 0.8f
    val gap = stroke * (0.15f + phase * 1.4f)
    val ratioY = if (radius > 1e-3f) (radiusY / radius).coerceIn(0.35f, 1.2f) else 1f
    val rx = radius + gap + stroke / 2f
    val ry = radiusY + (gap + stroke / 2f) * ratioY
    drawOval(
        color = color.copy(alpha = if (strong) 0.72f + 0.28f * phase else 0.42f + 0.18f * phase),
        topLeft = Offset(center.x - rx, center.y - ry),
        size = Size(rx * 2f, ry * 2f),
        style = Stroke(width = stroke),
    )
}
