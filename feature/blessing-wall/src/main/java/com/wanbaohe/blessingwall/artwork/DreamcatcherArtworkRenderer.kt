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
 * 精修古金紫晶「好梦捕梦网」（去卡通紫球笑脸，升级为紫水晶月石核心 + 细金曼陀罗梦网 + 渐层羽饰）：
 * - 待机态：5 条挂饰按独立相位随微风摇曳；
 * - 点击态：圆环微晃、紫晶核心流光脉动、5 条挂饰产生连锁惯性轻摆。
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
        val useGlBackdrop = LocalBlessingUseGlBackdrop.current
        val sampler = rememberBlessingMotionSampler(
            interactionTrigger = interactionTrigger,
            interactive = interactive,
            idleDurationMs = 3800,
            tapDurationMs = 820,
        )

        Box(
            modifier = modifier.drawWithCache {
                val s = min(size.width * 0.96f, size.height * 0.62f)
                val cx = size.width * 0.50f
                val cy = size.height * 0.35f
                val isDark = colorScheme.surface.luminance() < 0.5f

                val hoopGold = Color(0xFFD5A95E)
                val hoopOutline = Color(0xFF8C6B4B)
                val hoopLavender = Color(0xFFA286CA)
                val webGold = Color(0xFFD8B88A).copy(alpha = 0.82f)
                val beadRose = Color(0xFFE397AC)
                val beadMist = Color(0xFF8AB8D4)
                val starGold = Color(0xFFF3CF72)

                val moonstoneBrush = Brush.radialGradient(
                    colors = listOf(Color(0xFFF6EEFF), Color(0xFFC1A6E8), Color(0xFF7D5FA8)),
                    center = Offset(-s * 0.015f, -s * 0.015f),
                    radius = s * 0.060f,
                )
                val featherPurpleBrush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFCBB2EC), Color(0xFF9C7BC8), Color(0xFFEBB6C8)),
                    startY = 0f,
                    endY = s * 0.25f,
                )
                val featherRoseBrush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFF7CBD6), Color(0xFFDFA0B4)),
                    startY = 0f,
                    endY = s * 0.21f,
                )

                val hoopR = s * 0.185f
                val hoopStroke = Stroke(width = (s * 0.020f).coerceAtLeast(3.8f))
                val innerHoopStroke = Stroke(width = (s * 0.006f).coerceAtLeast(1.2f))
                val webStroke = Stroke(width = (s * 0.0048f).coerceAtLeast(1.0f))
                val stringStroke = Stroke(width = (s * 0.0050f).coerceAtLeast(1.1f), cap = StrokeCap.Round)
                val featherPath = buildFeatherPath(s)
                val facetDiamond = Path().apply {
                    val r = s * 0.032f
                    moveTo(0f, -r)
                    lineTo(r * 0.65f, 0f)
                    lineTo(0f, r)
                    lineTo(-r * 0.65f, 0f)
                    close()
                }

                onDrawBehind {
                    val idle = sampler.idlePhase
                    val tap = sampler.tapProgress
                    val tapEnv = if (tap > 0f) sin(tap * PI).toFloat() else 0f

                    val topAnchor = Offset(cx, cy - hoopR - s * 0.085f)
                    val ringSway = sin(idle) * 2.2f +
                        if (tap > 0f) sin(tap * PI * 2.5).toFloat() * 6.5f * (1f - tap * 0.25f) else 0f

                    if (!useGlBackdrop) {
                        drawSanctuaryAlcove(
                            center = Offset(cx, cy + s * 0.06f),
                            radius = min(size.width, size.height) * 0.44f,
                            tint = hoopLavender,
                            isDark = isDark,
                            alphaScale = 0.85f + 0.15f * sin(idle),
                        )
                    }

                    rotate(degrees = ringSway, pivot = topAnchor) {
                        translate(left = cx, top = cy) {
                            drawLine(hoopOutline, Offset(0f, -hoopR - s * 0.085f), Offset(0f, -hoopR), stringStroke.width)
                            drawCircle(beadRose, radius = s * 0.013f, center = Offset(0f, -hoopR - s * 0.052f))
                            drawCircle(hoopGold, radius = s * 0.014f, center = Offset(0f, -hoopR - s * 0.025f))

                            // 5 条独立相位摇曳挂饰
                            val hangings = listOf(
                                Triple(-hoopR * 0.84f, hoopR * 0.52f, 0.0f),
                                Triple(-hoopR * 0.48f, hoopR * 0.88f, 0.9f),
                                Triple(0f, hoopR * 1.00f, 1.8f),
                                Triple(hoopR * 0.48f, hoopR * 0.88f, 2.7f),
                                Triple(hoopR * 0.84f, hoopR * 0.52f, 3.6f),
                            )
                            hangings.forEachIndexed { idx, (hx, hy, phaseOff) ->
                                val swing = sin(idle + phaseOff) * 5.8f +
                                    if (tap > 0f) sin(tap * PI * 3.0 - idx * 0.45).toFloat() * 15f * (1f - tap * 0.22f) else 0f
                                rotate(degrees = swing, pivot = Offset(hx, hy)) {
                                    when (idx) {
                                        0, 2, 4 -> {
                                            val fScale = if (idx == 2) 1.06f else 0.86f
                                            drawLine(webGold, Offset(hx, hy), Offset(hx, hy + s * 0.072f), stringStroke.width)
                                            drawCircle(if (idx == 2) hoopLavender else beadRose, radius = s * 0.014f, center = Offset(hx, hy + s * 0.032f))
                                            drawCircle(beadMist, radius = s * 0.011f, center = Offset(hx, hy + s * 0.058f))
                                            translate(left = hx, top = hy + s * 0.070f) {
                                                scale(scale = fScale, pivot = Offset.Zero) {
                                                    drawPath(featherPath, brush = featherPurpleBrush)
                                                    drawLine(
                                                        color = Color.White.copy(alpha = 0.62f),
                                                        start = Offset.Zero,
                                                        end = Offset(0f, s * 0.21f),
                                                        strokeWidth = (s * 0.0045f).coerceAtLeast(1f),
                                                        cap = StrokeCap.Round,
                                                    )
                                                }
                                            }
                                        }
                                        1 -> {
                                            drawLine(webGold, Offset(hx, hy), Offset(hx, hy + s * 0.078f), stringStroke.width)
                                            drawCircle(beadMist, radius = s * 0.012f, center = Offset(hx, hy + s * 0.038f))
                                            drawCircle(hoopGold, radius = s * 0.012f, center = Offset(hx, hy + s * 0.064f))
                                            translate(left = hx, top = hy + s * 0.074f) {
                                                scale(scale = 0.80f, pivot = Offset.Zero) {
                                                    drawPath(featherPath, brush = featherRoseBrush)
                                                }
                                            }
                                        }
                                        3 -> {
                                            val len = s * 0.185f
                                            drawLine(webGold, Offset(hx, hy), Offset(hx, hy + len), stringStroke.width)
                                            drawCircle(beadRose, radius = s * 0.013f, center = Offset(hx, hy + len * 0.26f))
                                            drawCircle(starGold, radius = s * 0.011f, center = Offset(hx, hy + len * 0.58f))
                                            translate(left = hx, top = hy + len + s * 0.018f) {
                                                scale(scale = 0.72f, pivot = Offset.Zero) {
                                                    drawPath(facetDiamond, color = hoopLavender)
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // 双层曼陀罗编织星网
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
                                    color = if (i % 2 == 0) beadRose else beadMist,
                                    radius = s * 0.008f,
                                    center = Offset(cos(a1).toFloat() * hoopR * 0.64f, sin(a1).toFloat() * hoopR * 0.64f),
                                )
                            }

                            // 丁香紫镶古金双色圆环
                            drawCircle(color = hoopLavender, radius = hoopR, center = Offset.Zero, style = hoopStroke)
                            drawCircle(color = hoopGold, radius = hoopR + s * 0.010f, center = Offset.Zero, style = innerHoopStroke)

                            // 细弯月饰
                            translate(left = hoopR * 0.86f, top = hoopR * 0.30f) {
                                drawArc(starGold, 42f, 220f, true, Offset(-s * 0.026f, -s * 0.026f), Size(s * 0.052f, s * 0.052f))
                            }

                            // 中心紫水晶月石核心（取代卡通笑脸）
                            val coreScale = 1f + tapEnv * 0.14f
                            scale(scale = coreScale, pivot = Offset.Zero) {
                                if (tapEnv > 0.02f) {
                                    drawCircle(
                                        color = Color(0xFFDCC8FA).copy(alpha = tapEnv * 0.45f),
                                        radius = s * (0.068f + tapEnv * 0.025f),
                                        center = Offset.Zero,
                                    )
                                }
                                drawCircle(brush = moonstoneBrush, radius = s * 0.048f, center = Offset.Zero)
                                drawCircle(color = hoopGold, radius = s * 0.048f, center = Offset.Zero, style = innerHoopStroke)
                                drawPath(facetDiamond, color = Color.White.copy(alpha = 0.28f + tapEnv * 0.24f))
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.85f),
                                    radius = s * 0.011f,
                                    center = Offset(-s * 0.016f, -s * 0.016f),
                                )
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
    cubicTo(-s * 0.052f, s * 0.045f, -s * 0.064f, s * 0.160f, 0f, s * 0.245f)
    cubicTo(s * 0.064f, s * 0.160f, s * 0.052f, s * 0.045f, 0f, 0f)
    close()
}
