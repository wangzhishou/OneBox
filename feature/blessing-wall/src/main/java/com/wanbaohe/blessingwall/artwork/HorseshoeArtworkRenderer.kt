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

package com.wanbaohe.blessingwall.artwork

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import com.wanbaohe.blessingwall.model.BlessingType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * 纯程序化 Canvas 自绘「幸运马蹄铁」全屏背景：
 * - 造型：暖金立体 U 型马蹄铁（两端加厚蹄掌、对称钉孔凹槽）、三朵嫩绿四叶草点缀与金色星芒。
 * - 精准动作单元：
 *   - 待机态：柔和悬浮呼吸 + 晶莹星芒闪烁；
 *   - 点击态：马蹄铁轻快跃起左右摇摆 + 三朵四叶草依次弹跳绽放 + 亮金高光脉冲与全屏幸运光环扩散。
 */
object HorseshoeArtworkRenderer : BlessingArtworkRenderer {
    override val type: BlessingType = BlessingType.HORSESHOE

    @Composable
    override fun Render(
        interactionTrigger: Int,
        modifier: Modifier,
        colorScheme: ColorScheme,
        interactive: Boolean,
    ) {
        val sampler = rememberBlessingMotionSampler(
            interactionTrigger = interactionTrigger,
            interactive = interactive,
            idleDurationMs = 3400,
            tapDurationMs = 740,
        )

        Box(
            modifier = modifier.drawWithCache {
                val s = min(size.width * 1.04f, size.height * 0.64f)
                val cx = size.width * 0.50f
                val cy = size.height * 0.44f
                val isDark = colorScheme.surface.luminance() < 0.5f

                val ambientGlowBrush = Brush.radialGradient(
                    colors = listOf(
                        if (isDark) Color(0xFFFFCF4D).copy(alpha = 0.24f) else Color(0xFFFFDE7A).copy(alpha = 0.32f),
                        if (isDark) Color(0xFF7EC845).copy(alpha = 0.08f) else Color(0xFFE3F5C8).copy(alpha = 0.14f),
                        Color.Transparent,
                    ),
                    center = Offset(cx, cy),
                    radius = maxOf(size.width, size.height) * 0.55f,
                )
                val goldBrush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFFFE577), Color(0xFFFACA47), Color(0xFFE9A825)),
                    startY = -s * 0.28f,
                    endY = s * 0.30f,
                )
                val goldEdge = Color(0xFFD69216)
                val grooveGold = Color(0xFFD3921B).copy(alpha = 0.65f)
                val holeWhite = if (isDark) colorScheme.surface else Color(0xFFFFFDF7)
                val cloverGreen = Color(0xFF83C447)
                val cloverDark = Color(0xFF5A9A2B)
                val shadowColor = if (isDark) Color.Black.copy(alpha = 0.38f) else Color(0xFF9E7B2E).copy(alpha = 0.16f)

                val uRadius = s * 0.235f
                val uWidth = s * 0.095f
                val uStrokeOuter = Stroke(width = uWidth + s * 0.016f, cap = StrokeCap.Butt)
                val uStrokeMain = Stroke(width = uWidth, cap = StrokeCap.Butt)
                val grooveStroke = Stroke(width = s * 0.032f, cap = StrokeCap.Round)
                val rippleStroke = Stroke(width = (s * 0.0085f).coerceAtLeast(1.8f))
                val sparklePath = buildSparklePath(s * 0.036f)

                onDrawBehind {
                    val idle = sampler.idlePhase
                    val tap = sampler.tapProgress
                    val tapEnv = if (tap > 0f) sin(tap * PI).toFloat() else 0f

                    val floatY = sin(idle) * s * 0.011f - tapEnv * s * 0.028f
                    val rockDeg = sin(idle * 0.9f) * 2.8f +
                        if (tap > 0f) sin(tap * PI * 3.0).toFloat() * 11f * (1f - tap * 0.25f) else 0f
                    val uScale = 1f + tapEnv * 0.06f

                    // 1. 全屏暖金氛围光晕
                    drawRect(brush = ambientGlowBrush, alpha = 0.85f + 0.15f * sin(idle) + tapEnv * 0.22f)

                    // 2. 点击扩散全屏幸运金环
                    if (tap > 0f) {
                        repeat(2) { idx ->
                            val phase = (tap * 1.25f - idx * 0.20f).coerceIn(0f, 1f)
                            if (phase > 0f && phase < 1f) {
                                val alpha = (1f - phase) * (1f - phase) * 0.58f
                                drawCircle(
                                    color = Color(0xFFFFD54F).copy(alpha = alpha),
                                    radius = s * (0.20f + phase * 0.58f),
                                    center = Offset(cx, cy),
                                    style = rippleStroke,
                                )
                            }
                        }
                    }

                    // 3. 底部投影
                    drawOval(
                        color = shadowColor,
                        topLeft = Offset(cx - s * 0.22f, cy + s * 0.315f),
                        size = Size(s * 0.44f, s * 0.052f),
                    )

                    translate(left = cx, top = cy + floatY) {
                        rotate(degrees = rockDeg, pivot = Offset.Zero) {
                            scale(scale = uScale, pivot = Offset.Zero) {
                                // 4. 金色 U 型马蹄铁主体（起点 -48° 扫过 276° 形成经典开口向上 U 弧）
                                val arcTopLeft = Offset(-uRadius, -uRadius)
                                val arcSize = Size(uRadius * 2f, uRadius * 2f)
                                drawArc(
                                    color = goldEdge,
                                    startAngle = -48f,
                                    sweepAngle = 276f,
                                    useCenter = false,
                                    topLeft = arcTopLeft,
                                    size = arcSize,
                                    style = uStrokeOuter,
                                )
                                drawArc(
                                    brush = goldBrush,
                                    startAngle = -48f,
                                    sweepAngle = 276f,
                                    useCenter = false,
                                    topLeft = arcTopLeft,
                                    size = arcSize,
                                    style = uStrokeMain,
                                )

                                // 左右内凹槽与对称铆钉圆孔
                                drawArc(grooveGold, 152f, 52f, false, arcTopLeft, arcSize, style = grooveStroke)
                                drawArc(grooveGold, -24f, 52f, false, arcTopLeft, arcSize, style = grooveStroke)
                                listOf(160f, 180f, 200f, -20f, 0f, 20f).forEach { deg ->
                                    val rad = deg * PI / 180.0
                                    val hx = cos(rad).toFloat() * uRadius
                                    val hy = sin(rad).toFloat() * uRadius
                                    drawCircle(color = holeWhite, radius = s * 0.013f, center = Offset(hx, hy))
                                }

                                // 顶部两端加厚蹄掌
                                listOf(-48f, 228f).forEach { deg ->
                                    val rad = deg * PI / 180.0
                                    val tip = Offset(cos(rad).toFloat() * uRadius, sin(rad).toFloat() * uRadius)
                                    val rot = if (deg < 0f) -26f else 26f
                                    translate(left = tip.x, top = tip.y) {
                                        rotate(degrees = rot, pivot = Offset.Zero) {
                                            drawRoundRect(
                                                color = goldEdge,
                                                topLeft = Offset(-s * 0.068f, -s * 0.032f),
                                                size = Size(s * 0.136f, s * 0.064f),
                                                cornerRadius = CornerRadius(s * 0.024f),
                                            )
                                            drawRoundRect(
                                                brush = goldBrush,
                                                topLeft = Offset(-s * 0.062f, -s * 0.026f),
                                                size = Size(s * 0.124f, s * 0.052f),
                                                cornerRadius = CornerRadius(s * 0.020f),
                                            )
                                        }
                                    }
                                }

                                // 5. 三朵装饰小四叶草（点击按左 -> 底 -> 右依次波浪弹跳！）
                                val cloverPositions = listOf(
                                    Offset(-uRadius * 0.94f, uRadius * 0.34f),
                                    Offset(0f, uRadius * 0.98f),
                                    Offset(uRadius * 0.94f, uRadius * 0.34f),
                                )
                                cloverPositions.forEachIndexed { idx, pos ->
                                    val phase = if (tap > 0f) ((tap * 1.4f) - idx * 0.14f).coerceIn(0f, 1f) else 0f
                                    val pop = sin(phase * PI).toFloat()
                                    val cScale = 1f + pop * 0.32f
                                    val baseR = if (idx == 1) s * 0.044f else s * 0.036f
                                    translate(left = pos.x, top = pos.y) {
                                        scale(scale = cScale, pivot = Offset.Zero) {
                                            drawMiniClover(baseR, cloverGreen, cloverDark)
                                        }
                                    }
                                }

                                // 6. 晶莹白色星芒闪光（随点击旋转闪耀）
                                listOf(
                                    Offset(uRadius * 0.84f, -uRadius * 0.56f),
                                    Offset(-uRadius * 0.80f, uRadius * 0.15f),
                                ).forEachIndexed { idx, pos ->
                                    val twinkle = 0.72f + 0.28f * sin(idle * 1.6f + idx * 1.5f)
                                    translate(left = pos.x, top = pos.y) {
                                        rotate(degrees = tap * 90f, pivot = Offset.Zero) {
                                            scale(scale = twinkle * (1f + tapEnv * 0.45f), pivot = Offset.Zero) {
                                                drawPath(sparklePath, color = Color.White.copy(alpha = 0.92f))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
        )
    }
}

private fun DrawScope.drawMiniClover(r: Float, fill: Color, stroke: Color) {
    repeat(4) { i ->
        rotate(degrees = i * 90f + 45f, pivot = Offset.Zero) {
            drawCircle(color = stroke, radius = r * 0.46f, center = Offset(0f, -r * 0.46f))
            drawCircle(color = fill, radius = r * 0.40f, center = Offset(0f, -r * 0.46f))
        }
    }
    drawCircle(color = stroke, radius = r * 0.14f, center = Offset.Zero)
}

private fun buildSparklePath(r: Float): Path = Path().apply {
    val inner = r * 0.26f
    moveTo(0f, -r)
    quadraticTo(inner * 0.4f, -inner * 0.4f, r, 0f)
    quadraticTo(inner * 0.4f, inner * 0.4f, 0f, r)
    quadraticTo(-inner * 0.4f, inner * 0.4f, -r, 0f)
    quadraticTo(-inner * 0.4f, -inner * 0.4f, 0f, -r)
    close()
}
