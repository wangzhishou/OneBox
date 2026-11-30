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
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * 纯程序化 Canvas 自绘「捕梦网」全屏背景：
 * - 造型：丁香紫编织圆环、几何梦网与彩色串珠、中心萌系紫球笑脸、左上金星与右下弯月、3 根紫粉羽毛 + 2 串水晶珠链。
 * - 精准动作单元：
 *   - 底部 5 条挂饰（3 根羽毛 + 2 串水晶链）按独立相位随微风物理摇曳；
 *   - 点击时整体轻晃、中心萌脸切换开心笑眼、5 条羽毛与水晶链产生连锁惯性大摆动 + 全屏星梦光环扩散。
 */
object DreamcatcherArtworkRenderer : BlessingArtworkRenderer {
    override val type: BlessingType = BlessingType.DREAMCATCHER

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
            idleDurationMs = 3800,
            tapDurationMs = 820,
        )

        Box(
            modifier = modifier.drawWithCache {
                val s = min(size.width * 1.02f, size.height * 0.64f)
                val cx = size.width * 0.50f
                val cy = size.height * 0.34f
                val isDark = colorScheme.surface.luminance() < 0.5f

                val ambientGlowBrush = Brush.radialGradient(
                    colors = listOf(
                        if (isDark) Color(0xFFB38BE8).copy(alpha = 0.24f) else Color(0xFFD9C2F7).copy(alpha = 0.32f),
                        if (isDark) Color(0xFFF3A2BD).copy(alpha = 0.10f) else Color(0xFFFFDCE8).copy(alpha = 0.16f),
                        Color.Transparent,
                    ),
                    center = Offset(cx, cy + s * 0.08f),
                    radius = maxOf(size.width, size.height) * 0.56f,
                )
                val hoopPurple = Color(0xFFB594DA)
                val hoopOutline = Color(0xFF755794)
                val webGold = Color(0xFFD8B894)
                val beadPink = Color(0xFFF59AB0)
                val beadSky = Color(0xFF8ECAE6)
                val starGold = Color(0xFFF9D56E)
                val eyeInk = Color(0xFF3E2949)

                val featherPurpleBrush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFCBB0EC), Color(0xFFA782D6), Color(0xFFF5B7C8)),
                    startY = 0f,
                    endY = s * 0.26f,
                )
                val featherPinkBrush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFFFC5D3), Color(0xFFF59BB2)),
                    startY = 0f,
                    endY = s * 0.22f,
                )

                val hoopR = s * 0.185f
                val hoopStroke = Stroke(width = (s * 0.024f).coerceAtLeast(4.5f))
                val webStroke = Stroke(width = (s * 0.005f).coerceAtLeast(1.1f))
                val stringStroke = Stroke(width = (s * 0.0055f).coerceAtLeast(1.2f), cap = StrokeCap.Round)
                val faceStroke = Stroke(width = (s * 0.008f).coerceAtLeast(1.6f), cap = StrokeCap.Round)
                val rippleStroke = Stroke(width = (s * 0.008f).coerceAtLeast(1.8f))
                val featherPath = buildFeatherPath(s)

                onDrawBehind {
                    val idle = sampler.idlePhase
                    val tap = sampler.tapProgress
                    val tapEnv = if (tap > 0f) sin(tap * PI).toFloat() else 0f

                    val topAnchor = Offset(cx, cy - hoopR - s * 0.085f)
                    val ringSway = sin(idle) * 2.5f +
                        if (tap > 0f) sin(tap * PI * 2.5).toFloat() * 7f * (1f - tap * 0.25f) else 0f

                    // 1. 全屏紫粉梦境氛围底晕
                    drawRect(brush = ambientGlowBrush, alpha = 0.85f + 0.15f * sin(idle) + tapEnv * 0.22f)

                    // 2. 点击从网心扩散双层星梦光环
                    if (tap > 0f) {
                        repeat(2) { idx ->
                            val phase = (tap * 1.25f - idx * 0.20f).coerceIn(0f, 1f)
                            if (phase > 0f && phase < 1f) {
                                val alpha = (1f - phase) * (1f - phase) * 0.56f
                                drawCircle(
                                    color = if (idx == 0) hoopPurple.copy(alpha = alpha) else starGold.copy(alpha = alpha),
                                    radius = s * (0.14f + phase * 0.62f),
                                    center = Offset(cx, cy),
                                    style = rippleStroke,
                                )
                            }
                        }
                    }

                    rotate(degrees = ringSway, pivot = topAnchor) {
                        translate(left = cx, top = cy) {
                            // 顶部挂绳与彩珠
                            drawLine(hoopOutline, Offset(0f, -hoopR - s * 0.085f), Offset(0f, -hoopR), stringStroke.width)
                            drawCircle(beadPink, radius = s * 0.015f, center = Offset(0f, -hoopR - s * 0.052f))
                            drawCircle(hoopPurple, radius = s * 0.016f, center = Offset(0f, -hoopR - s * 0.025f))

                            // 3. 底部 5 条独立相位摇曳的羽毛与水晶链
                            val hangings = listOf(
                                Triple(-hoopR * 0.84f, hoopR * 0.52f, 0.0f),
                                Triple(-hoopR * 0.48f, hoopR * 0.88f, 0.9f),
                                Triple(0f, hoopR * 1.00f, 1.8f),
                                Triple(hoopR * 0.48f, hoopR * 0.88f, 2.7f),
                                Triple(hoopR * 0.84f, hoopR * 0.52f, 3.6f),
                            )
                            hangings.forEachIndexed { idx, (hx, hy, phaseOff) ->
                                val swing = sin(idle + phaseOff) * 6.5f +
                                    if (tap > 0f) sin(tap * PI * 3.0 - idx * 0.45).toFloat() * 17f * (1f - tap * 0.22f) else 0f
                                rotate(degrees = swing, pivot = Offset(hx, hy)) {
                                    when (idx) {
                                        0, 2, 4 -> {
                                            val fScale = if (idx == 2) 1.08f else 0.88f
                                            drawLine(webGold, Offset(hx, hy), Offset(hx, hy + s * 0.075f), stringStroke.width)
                                            drawCircle(if (idx == 2) hoopPurple else beadPink, radius = s * 0.015f, center = Offset(hx, hy + s * 0.032f))
                                            drawCircle(beadSky, radius = s * 0.012f, center = Offset(hx, hy + s * 0.058f))
                                            translate(left = hx, top = hy + s * 0.072f) {
                                                scale(scale = fScale, pivot = Offset.Zero) {
                                                    drawPath(featherPath, brush = featherPurpleBrush)
                                                    drawLine(
                                                        color = Color.White.copy(alpha = 0.65f),
                                                        start = Offset.Zero,
                                                        end = Offset(0f, s * 0.22f),
                                                        strokeWidth = (s * 0.005f).coerceAtLeast(1.1f),
                                                        cap = StrokeCap.Round,
                                                    )
                                                }
                                            }
                                        }
                                        1 -> {
                                            drawLine(webGold, Offset(hx, hy), Offset(hx, hy + s * 0.080f), stringStroke.width)
                                            drawCircle(beadSky, radius = s * 0.013f, center = Offset(hx, hy + s * 0.038f))
                                            drawCircle(hoopPurple, radius = s * 0.013f, center = Offset(hx, hy + s * 0.065f))
                                            translate(left = hx, top = hy + s * 0.076f) {
                                                scale(scale = 0.82f, pivot = Offset.Zero) {
                                                    drawPath(featherPath, brush = featherPinkBrush)
                                                }
                                            }
                                        }
                                        3 -> {
                                            val len = s * 0.19f
                                            drawLine(webGold, Offset(hx, hy), Offset(hx, hy + len), stringStroke.width)
                                            drawCircle(beadPink, radius = s * 0.014f, center = Offset(hx, hy + len * 0.25f))
                                            drawCircle(starGold, radius = s * 0.012f, center = Offset(hx, hy + len * 0.58f))
                                            val cyCrystal = hy + len + s * 0.018f
                                            val cr = s * 0.024f
                                            val crystal = Path().apply {
                                                moveTo(hx, cyCrystal - cr)
                                                lineTo(hx + cr * 0.65f, cyCrystal)
                                                lineTo(hx, cyCrystal + cr)
                                                lineTo(hx - cr * 0.65f, cyCrystal)
                                                close()
                                            }
                                            drawPath(crystal, color = hoopPurple)
                                        }
                                    }
                                }
                            }

                            // 4. 编织星网（8 对称花瓣弧线 + 彩珠节点）
                            repeat(8) { i ->
                                val a1 = (i * 45.0) * PI / 180.0
                                val a2 = ((i + 1) * 45.0) * PI / 180.0
                                val p1 = Offset(cos(a1).toFloat() * hoopR * 0.92f, sin(a1).toFloat() * hoopR * 0.92f)
                                val p2 = Offset(cos(a2).toFloat() * hoopR * 0.92f, sin(a2).toFloat() * hoopR * 0.92f)
                                val mid = Offset(
                                    cos((a1 + a2) * 0.5).toFloat() * hoopR * 0.42f,
                                    sin((a1 + a2) * 0.5).toFloat() * hoopR * 0.42f,
                                )
                                val web = Path().apply {
                                    moveTo(p1.x, p1.y)
                                    quadraticTo(mid.x, mid.y, p2.x, p2.y)
                                }
                                drawPath(web, color = webGold, style = webStroke)
                                drawCircle(
                                    color = if (i % 2 == 0) beadPink else beadSky,
                                    radius = s * 0.0085f,
                                    center = Offset(cos(a1).toFloat() * hoopR * 0.64f, sin(a1).toFloat() * hoopR * 0.64f),
                                )
                            }

                            // 5. 丁香紫编织圆环
                            drawCircle(color = hoopPurple, radius = hoopR, center = Offset.Zero, style = hoopStroke)
                            drawCircle(
                                color = hoopOutline.copy(alpha = 0.45f),
                                radius = hoopR + s * 0.012f,
                                center = Offset.Zero,
                                style = Stroke(width = (s * 0.004f).coerceAtLeast(1f)),
                            )

                            // 左上小金星 & 右下小弯月装饰
                            translate(left = -hoopR * 0.68f, top = -hoopR * 0.72f) {
                                scale(scale = 1f + tapEnv * 0.25f, pivot = Offset.Zero) {
                                    drawCircle(starGold, radius = s * 0.028f, center = Offset.Zero)
                                    drawCircle(Color.White.copy(alpha = 0.5f), radius = s * 0.009f, center = Offset(-s * 0.007f, -s * 0.007f))
                                }
                            }
                            translate(left = hoopR * 0.88f, top = hoopR * 0.34f) {
                                drawArc(starGold, 40f, 220f, true, Offset(-s * 0.030f, -s * 0.030f), Size(s * 0.060f, s * 0.060f))
                            }

                            // 6. 中心萌系紫球笑脸（待机眨眼，点击变开心笑眼并闪耀）
                            val coreScale = 1f + tapEnv * 0.14f
                            scale(scale = coreScale, pivot = Offset.Zero) {
                                drawCircle(color = Color(0xFFCBB0EC), radius = s * 0.048f, center = Offset.Zero)
                                drawCircle(color = hoopOutline.copy(alpha = 0.65f), radius = s * 0.048f, center = Offset.Zero, style = Stroke(width = (s * 0.005f).coerceAtLeast(1.1f)))
                                drawOval(beadPink.copy(alpha = 0.55f), Offset(-s * 0.032f, s * 0.006f), Size(s * 0.018f, s * 0.010f))
                                drawOval(beadPink.copy(alpha = 0.55f), Offset(s * 0.014f, s * 0.006f), Size(s * 0.018f, s * 0.010f))
                                if (tapEnv > 0.30f) {
                                    drawArc(eyeInk, 195f, 150f, false, Offset(-s * 0.026f, -s * 0.012f), Size(s * 0.020f, s * 0.014f), style = faceStroke)
                                    drawArc(eyeInk, 195f, 150f, false, Offset(s * 0.006f, -s * 0.012f), Size(s * 0.020f, s * 0.014f), style = faceStroke)
                                } else {
                                    val ry = s * 0.009f * sampler.blinkOpenness.coerceIn(0.15f, 1f)
                                    drawOval(eyeInk, Offset(-s * 0.024f, -ry), Size(s * 0.018f, ry * 2f))
                                    drawOval(eyeInk, Offset(s * 0.006f, -ry), Size(s * 0.018f, ry * 2f))
                                }
                                drawArc(eyeInk, 15f, 150f, false, Offset(-s * 0.010f, s * 0.004f), Size(s * 0.020f, s * 0.014f), style = faceStroke)
                            }
                        }
                    }
                }
            },
        )
    }
}

private fun buildFeatherPath(s: Float): Path = Path().apply {
    moveTo(0f, 0f)
    cubicTo(-s * 0.055f, s * 0.045f, -s * 0.068f, s * 0.165f, 0f, s * 0.255f)
    cubicTo(s * 0.068f, s * 0.165f, s * 0.055f, s * 0.045f, 0f, 0f)
    close()
}
