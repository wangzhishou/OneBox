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
import kotlin.math.min
import kotlin.math.sin

/**
 * 纯程序化 Canvas 自绘「守护天使」全屏背景：
 * - 造型：金色悬浮光环、柔金卷发、洁白对称大羽翼、白金边祈祷长袍、双手合十。
 * - 精准动作单元：
 *   - 待机态：轻盈悬浮 + 左右大羽翼温柔慢拍 + 头顶金色光环呼吸微浮；
 *   - 点击态：双翼大幅度优雅展翅 + 头顶光环明亮脉冲扩大 + 切换温暖弯弯笑眼 + 全屏圣洁柔光扩散。
 */
object AngelArtworkRenderer : BlessingArtworkRenderer {
    override val type: BlessingType = BlessingType.ANGEL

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
            tapDurationMs = 780,
        )

        Box(
            modifier = modifier.drawWithCache {
                val s = min(size.width * 1.04f, size.height * 0.64f)
                val cx = size.width * 0.50f
                val cy = size.height * 0.44f
                val isDark = colorScheme.surface.luminance() < 0.5f

                val ambientGlowBrush = Brush.radialGradient(
                    colors = listOf(
                        if (isDark) Color(0xFFFFDF8E).copy(alpha = 0.22f) else Color(0xFFFFEBB8).copy(alpha = 0.34f),
                        if (isDark) Color(0xFF9AC8FF).copy(alpha = 0.10f) else Color(0xFFEAF4FF).copy(alpha = 0.16f),
                        Color.Transparent,
                    ),
                    center = Offset(cx, cy - s * 0.06f),
                    radius = maxOf(size.width, size.height) * 0.56f,
                )
                val wingBrush = Brush.linearGradient(
                    colors = listOf(Color(0xFFFFFFFF), Color(0xFFF4F1EB)),
                    start = Offset(-s * 0.34f, -s * 0.20f),
                    end = Offset(0f, s * 0.08f),
                )
                val wingOutline = if (isDark) Color.White.copy(alpha = 0.20f) else Color(0xFFE0D8CC)
                val robeBrush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFFFFFFF), Color(0xFFF7F4EE), Color(0xFFECE6DC)),
                    startY = 0f,
                    endY = s * 0.28f,
                )
                val hairBrush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFFDF9B), Color(0xFFF3C372), Color(0xFFDEA24D)),
                    center = Offset(0f, -s * 0.18f),
                    radius = s * 0.22f,
                )
                val skinBrush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFFFE9D6), Color(0xFFFCD6B8)),
                    startY = -s * 0.16f,
                    endY = s * 0.02f,
                )
                val haloGold = Color(0xFFF6CA5B)
                val eyeBrown = Color(0xFF543222)

                val leftWingPath = buildAngelWingPath(s)
                val robePath = buildAngelRobePath(s)
                val wingStroke = Stroke(width = (s * 0.006f).coerceAtLeast(1.2f))
                val haloStroke = Stroke(width = (s * 0.015f).coerceAtLeast(3f))
                val goldTrimStroke = Stroke(width = (s * 0.0085f).coerceAtLeast(1.8f), cap = StrokeCap.Round)
                val faceStroke = Stroke(width = (s * 0.0085f).coerceAtLeast(1.8f), cap = StrokeCap.Round)
                val rippleStroke = Stroke(width = (s * 0.008f).coerceAtLeast(1.8f))

                onDrawBehind {
                    val idle = sampler.idlePhase
                    val tap = sampler.tapProgress
                    val tapEnv = if (tap > 0f) sin(tap * PI).toFloat() else 0f

                    val floatY = sin(idle) * s * 0.012f - tapEnv * s * 0.022f
                    val wingAngle = sin(idle * 1.4f) * 6.5f +
                        if (tap > 0f) sin(tap * PI * 2.0).toFloat() * 18f * (1f - tap * 0.2f) else 0f
                    val haloFloatY = -sin(idle + 0.5f) * s * 0.008f - tapEnv * s * 0.014f

                    // 1. 全屏圣洁柔光底晕
                    drawRect(brush = ambientGlowBrush, alpha = 0.85f + 0.15f * sin(idle) + tapEnv * 0.22f)

                    // 2. 点击扩散全屏暖金守护光环
                    if (tap > 0f) {
                        repeat(2) { idx ->
                            val phase = (tap * 1.25f - idx * 0.22f).coerceIn(0f, 1f)
                            if (phase > 0f && phase < 1f) {
                                val alpha = (1f - phase) * (1f - phase) * 0.55f
                                drawCircle(
                                    color = haloGold.copy(alpha = alpha),
                                    radius = s * (0.18f + phase * 0.62f),
                                    center = Offset(cx, cy - s * 0.06f),
                                    style = rippleStroke,
                                )
                            }
                        }
                    }

                    translate(left = cx, top = cy + floatY) {
                        // 3. 左右洁白大羽翼（绕背部双肩独立展开扇动）
                        val leftPivot = Offset(-s * 0.055f, s * 0.02f)
                        val rightPivot = Offset(s * 0.055f, s * 0.02f)
                        rotate(degrees = -wingAngle, pivot = leftPivot) {
                            translate(left = leftPivot.x, top = leftPivot.y) {
                                drawPath(leftWingPath, brush = wingBrush)
                                drawPath(leftWingPath, color = wingOutline, style = wingStroke)
                            }
                        }
                        rotate(degrees = wingAngle, pivot = rightPivot) {
                            translate(left = rightPivot.x, top = rightPivot.y) {
                                scale(scaleX = -1f, scaleY = 1f, pivot = Offset.Zero) {
                                    drawPath(leftWingPath, brush = wingBrush)
                                    drawPath(leftWingPath, color = wingOutline, style = wingStroke)
                                }
                            }
                        }

                        // 4. 露出白袍下的小双脚
                        drawOval(brush = skinBrush, topLeft = Offset(-s * 0.052f, s * 0.225f), size = Size(s * 0.044f, s * 0.056f))
                        drawOval(brush = skinBrush, topLeft = Offset(s * 0.008f, s * 0.225f), size = Size(s * 0.044f, s * 0.056f))

                        // 5. 白金边祈祷长袍
                        drawPath(robePath, brush = robeBrush)
                        drawPath(robePath, color = wingOutline, style = wingStroke)
                        // 领口与袖口金边
                        drawArc(haloGold, 15f, 150f, false, Offset(-s * 0.045f, -s * 0.022f), Size(s * 0.090f, s * 0.044f), style = goldTrimStroke)

                        // 6. 合十祈祷的双手（点击微微轻抬）
                        translate(top = -tapEnv * s * 0.012f) {
                            drawOval(brush = skinBrush, topLeft = Offset(-s * 0.024f, s * 0.002f), size = Size(s * 0.026f, s * 0.070f))
                            drawOval(brush = skinBrush, topLeft = Offset(-s * 0.002f, s * 0.002f), size = Size(s * 0.026f, s * 0.070f))
                            drawLine(Color(0xFFE0B392), Offset(0f, s * 0.008f), Offset(0f, s * 0.068f), strokeWidth = (s * 0.004f).coerceAtLeast(1f))
                        }

                        // 7. 头部（浅金柔卷发 + 灵动圆眼/祈福笑眼）
                        translate(top = -s * 0.125f) {
                            // 后层卷发
                            drawOval(brush = hairBrush, topLeft = Offset(-s * 0.142f, -s * 0.118f), size = Size(s * 0.284f, s * 0.215f))
                            drawCircle(brush = hairBrush, radius = s * 0.052f, center = Offset(-s * 0.122f, s * 0.032f))
                            drawCircle(brush = hairBrush, radius = s * 0.052f, center = Offset(s * 0.122f, s * 0.032f))

                            // 圆润小脸
                            drawOval(brush = skinBrush, topLeft = Offset(-s * 0.096f, -s * 0.064f), size = Size(s * 0.192f, s * 0.165f))
                            // 柔顺金刘海
                            val bangs = Path().apply {
                                moveTo(-s * 0.105f, -s * 0.02f)
                                cubicTo(-s * 0.095f, -s * 0.11f, s * 0.095f, -s * 0.11f, s * 0.105f, -s * 0.02f)
                                quadraticTo(s * 0.04f, -s * 0.055f, 0f, -s * 0.035f)
                                quadraticTo(-s * 0.045f, -s * 0.055f, -s * 0.105f, -s * 0.02f)
                                close()
                            }
                            drawPath(bangs, brush = hairBrush)

                            // 腮红
                            drawOval(Color(0xFFFF9A9E).copy(alpha = 0.28f + tapEnv * 0.24f), Offset(-s * 0.072f, s * 0.032f), Size(s * 0.038f, s * 0.022f))
                            drawOval(Color(0xFFFF9A9E).copy(alpha = 0.28f + tapEnv * 0.24f), Offset(s * 0.034f, s * 0.032f), Size(s * 0.038f, s * 0.022f))

                            // 双眼（待机自然眨眼，点击温柔笑眼）
                            val ex = s * 0.044f
                            val ey = s * 0.015f
                            if (tapEnv > 0.30f) {
                                val alpha = ((tapEnv - 0.30f) / 0.70f).coerceIn(0f, 1f)
                                drawArc(eyeBrown.copy(alpha = alpha), 195f, 150f, false, Offset(-ex - s * 0.018f, ey - s * 0.010f), Size(s * 0.036f, s * 0.024f), style = faceStroke)
                                drawArc(eyeBrown.copy(alpha = alpha), 195f, 150f, false, Offset(ex - s * 0.018f, ey - s * 0.010f), Size(s * 0.036f, s * 0.024f), style = faceStroke)
                            } else {
                                val r = s * 0.017f
                                val ry = r * sampler.blinkOpenness.coerceIn(0.14f, 1f)
                                listOf(-ex, ex).forEach { x ->
                                    drawOval(eyeBrown, Offset(x - r, ey - ry), Size(r * 2f, ry * 2f))
                                    if (sampler.blinkOpenness > 0.5f) {
                                        drawCircle(Color.White, radius = s * 0.0055f, center = Offset(x - s * 0.005f, ey - s * 0.006f))
                                    }
                                }
                            }
                            // 微笑小嘴
                            drawArc(eyeBrown, 20f, 140f, false, Offset(-s * 0.016f, s * 0.042f), Size(s * 0.032f, s * 0.018f), style = faceStroke)

                            // 8. 头顶悬浮金色光环（脉冲放大与柔光）
                            val haloScale = 1f + tapEnv * 0.14f
                            translate(top = -s * 0.145f + haloFloatY) {
                                scale(scale = haloScale, pivot = Offset.Zero) {
                                    drawOval(
                                        color = haloGold.copy(alpha = 0.25f + tapEnv * 0.35f),
                                        topLeft = Offset(-s * 0.105f, -s * 0.026f),
                                        size = Size(s * 0.210f, s * 0.052f),
                                    )
                                    drawOval(
                                        color = haloGold,
                                        topLeft = Offset(-s * 0.092f, -s * 0.020f),
                                        size = Size(s * 0.184f, s * 0.040f),
                                        style = haloStroke,
                                    )
                                }
                            }
                        }
                    }
                }
            },
        )
    }
}

private fun buildAngelWingPath(s: Float): Path = Path().apply {
    moveTo(0f, 0f)
    cubicTo(-s * 0.10f, -s * 0.08f, -s * 0.22f, -s * 0.22f, -s * 0.30f, -s * 0.25f)
    cubicTo(-s * 0.33f, -s * 0.15f, -s * 0.29f, -s * 0.04f, -s * 0.22f, s * 0.03f)
    cubicTo(-s * 0.16f, s * 0.08f, -s * 0.08f, s * 0.09f, 0f, s * 0.055f)
    close()
}

private fun buildAngelRobePath(s: Float): Path = Path().apply {
    moveTo(-s * 0.065f, -s * 0.015f)
    lineTo(s * 0.065f, -s * 0.015f)
    cubicTo(s * 0.115f, s * 0.05f, s * 0.135f, s * 0.16f, s * 0.115f, s * 0.235f)
    quadraticTo(0f, s * 0.265f, -s * 0.135f, s * 0.220f)
    cubicTo(-s * 0.165f, s * 0.175f, -s * 0.110f, s * 0.07f, -s * 0.065f, -s * 0.015f)
    close()
}
