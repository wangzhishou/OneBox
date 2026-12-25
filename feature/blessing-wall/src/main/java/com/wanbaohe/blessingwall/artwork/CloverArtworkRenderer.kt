/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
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
 * 精修翡翠琉璃「幸运四叶草」（去卡通笑脸，升级为温润翡翠心叶 + 细金叶脉 + 中心晨露玉珠）：
 * - 待机态：绕叶柄微风轻曳，晨露珍珠微光呼吸；
 * - 点击态：四片翡翠叶按相位波浪绽放、晨露高光脉冲、四周细金星芒轻旋。
 */
object CloverArtworkRenderer : BlessingArtworkRenderer {
    override val type: BlessingType = BlessingType.CLOVER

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
            idleDurationMs = 3600,
            tapDurationMs = 680,
        )

        Box(
            modifier = modifier.drawWithCache {
                val s = min(size.width * 0.96f, size.height * 0.62f)
                val cx = size.width * 0.50f
                val cy = size.height * 0.42f
                val isDark = colorScheme.surface.luminance() < 0.5f

                // 温润翡翠玉色渐变（取代高饱和荧光绿）
                val leafBrush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF9ED48E),
                        Color(0xFF6BB36B),
                        Color(0xFF458A52),
                    ),
                    center = Offset(0f, -s * 0.14f),
                    radius = s * 0.27f,
                )
                val leafEdgeGold = Color(0xFFD6B96E).copy(alpha = 0.72f)
                val veinGold = Color(0xFFF3E2AF).copy(alpha = 0.78f)
                val sheenWhite = Color(0xFFEBFBE3).copy(alpha = 0.52f)
                val stemBrush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF4F9359), Color(0xFF397244)),
                    startY = cy,
                    endY = cy + s * 0.34f,
                )
                val dewPearlBrush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFFFFFF), Color(0xFFEAF7E4), Color(0xFFBBDDB4)),
                    center = Offset(-s * 0.012f, -s * 0.014f),
                    radius = s * 0.055f,
                )
                val sparkleGold = Color(0xFFE6BE62)
                val shadowColor = if (isDark) {
                    Color.Black.copy(alpha = 0.34f)
                } else {
                    Color(0xFF3C6E47).copy(alpha = 0.14f)
                }

                val leafPath = buildJadeLeafPath(s)
                val veinPath = buildJadeVeinPath(s)
                val stemPath = Path().apply {
                    moveTo(cx, cy + s * 0.03f)
                    quadraticTo(cx + s * 0.025f, cy + s * 0.19f, cx - s * 0.055f, cy + s * 0.32f)
                }
                val leafBorder = Stroke(width = (s * 0.0075f).coerceAtLeast(1.3f))
                val veinStroke = Stroke(width = (s * 0.0055f).coerceAtLeast(1.1f), cap = StrokeCap.Round)
                val stemStroke = Stroke(width = (s * 0.018f).coerceAtLeast(3.2f), cap = StrokeCap.Round)
                val sparklePath = buildCloverStarPath(s * 0.036f)

                onDrawBehind {
                    val idle = sampler.idlePhase
                    val tap = sampler.tapProgress
                    val tapEnv = if (tap > 0f) sin(tap * PI).toFloat() else 0f

                    val stemBase = Offset(cx - s * 0.03f, cy + s * 0.31f)
                    val swayDeg = sin(idle) * 3.2f +
                        if (tap > 0f) sin(tap * PI * 2.0).toFloat() * 5.0f * tapEnv else 0f

                    // 静态缩略图或无 GLES 舞台时绘制圆形柔焦光龛（零方形裁切）
                    if (!useGlBackdrop) {
                        drawSanctuaryAlcove(
                            center = Offset(cx, cy),
                            radius = min(size.width, size.height) * 0.44f,
                            tint = Color(0xFF6BB36B),
                            isDark = isDark,
                            alphaScale = 0.85f + 0.15f * sin(idle),
                        )
                    }

                    // 底部轻投影
                    drawOval(
                        color = shadowColor,
                        topLeft = Offset(cx - s * 0.16f, cy + s * 0.335f),
                        size = Size(s * 0.30f, s * 0.044f),
                    )

                    // 细金四角星芒点缀
                    val starScale = (0.85f + 0.15f * sin(idle * 1.4f)) + tapEnv * 0.40f
                    translate(left = cx + s * 0.22f, top = cy + s * 0.22f) {
                        rotate(degrees = tap * 90f, pivot = Offset.Zero) {
                            scale(scale = starScale, pivot = Offset.Zero) {
                                drawPath(sparklePath, color = sparkleGold.copy(alpha = 0.80f + tapEnv * 0.20f))
                            }
                        }
                    }
                    translate(left = cx - s * 0.24f, top = cy - s * 0.20f) {
                        scale(scale = 0.58f * (0.88f + 0.12f * cos(idle * 1.3f)) + tapEnv * 0.25f, pivot = Offset.Zero) {
                            drawPath(sparklePath, color = sparkleGold.copy(alpha = 0.62f + tapEnv * 0.28f))
                        }
                    }

                    rotate(degrees = swayDeg, pivot = stemBase) {
                        drawPath(stemPath, brush = stemBrush, style = stemStroke)

                        val leafAngles = floatArrayOf(0f, 90f, 180f, 270f)
                        translate(left = cx, top = cy) {
                            leafAngles.forEachIndexed { index, baseAngle ->
                                val phase = if (tap > 0f) {
                                    ((tap * 1.45f) - index * 0.12f).coerceIn(0f, 1f)
                                } else {
                                    0f
                                }
                                val leafPop = sin(phase * PI).toFloat()
                                val leafScale = 1f + leafPop * 0.12f + sin(idle + index * 0.9f) * 0.012f
                                val leafTwist = leafPop * 5.5f

                                rotate(degrees = baseAngle + leafTwist, pivot = Offset.Zero) {
                                    scale(scale = leafScale, pivot = Offset.Zero) {
                                        drawPath(leafPath, brush = leafBrush)
                                        drawPath(leafPath, color = leafEdgeGold, style = leafBorder)
                                        drawPath(veinPath, color = veinGold, style = veinStroke)
                                        drawOval(
                                            color = sheenWhite,
                                            topLeft = Offset(-s * 0.088f, -s * 0.210f),
                                            size = Size(s * 0.024f, s * 0.048f),
                                        )
                                    }
                                }
                            }

                            // 中心镶金托底 + 晶莹晨露玉珠（取代卡通笑脸）
                            val pearlScale = 1f + tapEnv * 0.14f
                            scale(scale = pearlScale, pivot = Offset.Zero) {
                                drawCircle(
                                    color = sparkleGold.copy(alpha = 0.85f),
                                    radius = s * 0.050f,
                                    center = Offset.Zero,
                                )
                                drawCircle(
                                    brush = dewPearlBrush,
                                    radius = s * 0.040f,
                                    center = Offset.Zero,
                                )
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.92f),
                                    radius = s * 0.011f,
                                    center = Offset(-s * 0.013f, -s * 0.013f),
                                )
                            }
                        }
                    }
                }
            },
        )
    }
}

private fun buildJadeLeafPath(s: Float): Path = Path().apply {
    moveTo(0f, 0f)
    cubicTo(-s * 0.135f, -s * 0.055f, -s * 0.185f, -s * 0.215f, -s * 0.082f, -s * 0.260f)
    cubicTo(-s * 0.032f, -s * 0.280f, -s * 0.005f, -s * 0.242f, 0f, -s * 0.212f)
    cubicTo(s * 0.005f, -s * 0.242f, s * 0.032f, -s * 0.280f, s * 0.082f, -s * 0.260f)
    cubicTo(s * 0.185f, -s * 0.215f, s * 0.135f, -s * 0.055f, 0f, 0f)
    close()
}

private fun buildJadeVeinPath(s: Float): Path = Path().apply {
    moveTo(0f, -s * 0.032f)
    lineTo(0f, -s * 0.172f)
    moveTo(0f, -s * 0.105f)
    lineTo(-s * 0.044f, -s * 0.152f)
    moveTo(0f, -s * 0.105f)
    lineTo(s * 0.044f, -s * 0.152f)
}

private fun buildCloverStarPath(r: Float): Path = Path().apply {
    val inner = r * 0.24f
    moveTo(0f, -r)
    quadraticTo(inner * 0.35f, -inner * 0.35f, r, 0f)
    quadraticTo(inner * 0.35f, inner * 0.35f, 0f, r)
    quadraticTo(-inner * 0.35f, inner * 0.35f, -r, 0f)
    quadraticTo(-inner * 0.35f, -inner * 0.35f, 0f, -r)
    close()
}
