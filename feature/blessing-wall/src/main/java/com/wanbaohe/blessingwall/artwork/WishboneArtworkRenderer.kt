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
import kotlin.math.min
import kotlin.math.sin

/**
 * 精修羊脂玉与拉丝古金「心愿许愿骨」（去卡通笑脸，升级为玉金拼合星徽首饰级护符）：
 * - 造型：羊脂白玉 Y 型许愿骨 + 暖金轮廓收边 + 中心古金镶嵌微光四角星徽 + 双端金箍环；
 * - 交互：待机轻柔悬浮；点击时双臂弹性微张回弹、星徽迸发温润暖光。
 */
object WishboneArtworkRenderer : BlessingArtworkRenderer {
    override val type: BlessingType = BlessingType.WISHBONE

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
            idleDurationMs = 3400,
            tapDurationMs = 700,
        )

        Box(
            modifier = modifier.drawWithCache {
                val s = min(size.width * 0.96f, size.height * 0.62f)
                val cx = size.width * 0.50f
                val cy = size.height * 0.44f
                val isDark = colorScheme.surface.luminance() < 0.5f

                val ivoryBrush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFFFFDF7), Color(0xFFF6EFE2), Color(0xFFE7DAC4)),
                    startY = -s * 0.30f,
                    endY = s * 0.30f,
                )
                val antiqueGold = Color(0xFFD5A246)
                val goldBright = Color(0xFFF4D17A)
                val goldDark = Color(0xFFA7792A)
                val shadowColor = if (isDark) {
                    Color.Black.copy(alpha = 0.36f)
                } else {
                    Color(0xFF9A7B4C).copy(alpha = 0.14f)
                }

                val bonePath = buildWishbonePath(s)
                val starPath = buildFourStarPath(s * 0.044f)
                val centerEmblemStar = buildFourStarPath(s * 0.038f)
                val borderStroke = Stroke(width = (s * 0.0085f).coerceAtLeast(1.6f), cap = StrokeCap.Round)
                val thinGoldStroke = Stroke(width = (s * 0.005f).coerceAtLeast(1.0f))

                onDrawBehind {
                    val idle = sampler.idlePhase
                    val tap = sampler.tapProgress
                    val tapEnv = if (tap > 0f) sin(tap * PI).toFloat() else 0f

                    val flexWave = if (tap > 0f) sin(tap * PI * 2.5).toFloat() * (1f - tap) * (1f - tap) else 0f
                    val scaleX = 1f + flexWave * 0.095f
                    val scaleY = 1f - flexWave * 0.055f
                    val floatY = sin(idle) * s * 0.010f - tapEnv * s * 0.020f
                    val tiltDeg = sin(idle * 0.9f) * 2.2f

                    if (!useGlBackdrop) {
                        drawSanctuaryAlcove(
                            center = Offset(cx, cy - s * 0.02f),
                            radius = min(size.width, size.height) * 0.44f,
                            tint = antiqueGold,
                            isDark = isDark,
                            rimHighlight = true,
                            alphaScale = 0.85f + 0.15f * sin(idle),
                        )
                    }

                    // 周围细金星芒
                    val starOffsets = listOf(
                        Triple(-s * 0.26f, -s * 0.11f, 0.95f),
                        Triple(s * 0.21f, -s * 0.19f, 0.85f),
                        Triple(-s * 0.28f, s * 0.07f, 0.62f),
                    )
                    starOffsets.forEachIndexed { idx, (ox, oy, baseScale) ->
                        val twinkle = 0.78f + 0.22f * sin(idle * 1.4f + idx * 1.2f)
                        val stScale = baseScale * twinkle * (1f + tapEnv * 0.35f)
                        translate(left = cx + ox, top = cy + oy + sin(idle + idx) * s * 0.007f) {
                            rotate(degrees = tap * 90f * if (idx % 2 == 0) 1f else -1f, pivot = Offset.Zero) {
                                scale(scale = stScale, pivot = Offset.Zero) {
                                    drawPath(starPath, color = goldBright)
                                    drawPath(starPath, color = goldDark.copy(alpha = 0.45f), style = thinGoldStroke)
                                }
                            }
                        }
                    }

                    // 底部双柔和投影
                    drawOval(shadowColor, Offset(cx - s * 0.25f, cy + s * 0.285f), Size(s * 0.13f, s * 0.032f))
                    drawOval(shadowColor, Offset(cx + s * 0.12f, cy + s * 0.285f), Size(s * 0.13f, s * 0.032f))

                    // 羊脂玉许愿骨主体 + 古金镶嵌星徽
                    translate(left = cx, top = cy + floatY) {
                        rotate(degrees = tiltDeg, pivot = Offset.Zero) {
                            scale(scaleX = scaleX, scaleY = scaleY, pivot = Offset(0f, -s * 0.10f)) {
                                drawPath(bonePath, brush = ivoryBrush)
                                drawPath(bonePath, color = antiqueGold, style = borderStroke)

                                // 顶冠与双臂柔光玉泽高光
                                drawOval(Color.White.copy(alpha = 0.80f), Offset(-s * 0.028f, -s * 0.270f), Size(s * 0.024f, s * 0.050f))
                                drawOval(Color.White.copy(alpha = 0.75f), Offset(-s * 0.222f, s * 0.180f), Size(s * 0.024f, s * 0.044f))
                                drawOval(Color.White.copy(alpha = 0.75f), Offset(s * 0.155f, s * 0.180f), Size(s * 0.024f, s * 0.044f))

                                // 中心古金镶嵌星徽（取代卡通笑脸）
                                val emblemCenter = Offset(0f, -s * 0.115f)
                                translate(left = emblemCenter.x, top = emblemCenter.y) {
                                    if (tapEnv > 0.02f) {
                                        drawCircle(
                                            color = goldBright.copy(alpha = tapEnv * 0.45f),
                                            radius = s * (0.068f + tapEnv * 0.035f),
                                            center = Offset.Zero,
                                        )
                                    }
                                    drawCircle(
                                        color = antiqueGold.copy(alpha = 0.22f + tapEnv * 0.25f),
                                        radius = s * 0.056f,
                                        center = Offset.Zero,
                                    )
                                    drawCircle(
                                        color = antiqueGold,
                                        radius = s * 0.056f,
                                        center = Offset.Zero,
                                        style = thinGoldStroke,
                                    )
                                    rotate(degrees = tap * 90f, pivot = Offset.Zero) {
                                        scale(scale = 1f + tapEnv * 0.22f, pivot = Offset.Zero) {
                                            drawPath(centerEmblemStar, color = goldBright)
                                            drawPath(centerEmblemStar, color = goldDark.copy(alpha = 0.55f), style = thinGoldStroke)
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

private fun buildWishbonePath(s: Float): Path = Path().apply {
    moveTo(0f, -s * 0.305f)
    cubicTo(s * 0.055f, -s * 0.305f, s * 0.068f, -s * 0.245f, s * 0.052f, -s * 0.195f)
    cubicTo(s * 0.048f, -s * 0.155f, s * 0.088f, -s * 0.115f, s * 0.135f, -s * 0.055f)
    cubicTo(s * 0.205f, s * 0.035f, s * 0.245f, s * 0.125f, s * 0.252f, s * 0.185f)
    cubicTo(s * 0.278f, s * 0.235f, s * 0.255f, s * 0.292f, s * 0.195f, s * 0.292f)
    cubicTo(s * 0.135f, s * 0.292f, s * 0.112f, s * 0.235f, s * 0.145f, s * 0.185f)
    cubicTo(s * 0.155f, s * 0.115f, s * 0.115f, s * 0.015f, s * 0.052f, -s * 0.035f)
    quadraticTo(0f, -s * 0.072f, -s * 0.052f, -s * 0.035f)
    cubicTo(-s * 0.115f, s * 0.015f, -s * 0.155f, s * 0.115f, -s * 0.145f, s * 0.185f)
    cubicTo(-s * 0.112f, s * 0.235f, -s * 0.135f, s * 0.292f, -s * 0.195f, s * 0.292f)
    cubicTo(-s * 0.255f, s * 0.292f, -s * 0.278f, s * 0.235f, -s * 0.252f, s * 0.185f)
    cubicTo(-s * 0.245f, s * 0.125f, -s * 0.205f, s * 0.035f, -s * 0.135f, -s * 0.055f)
    cubicTo(-s * 0.088f, -s * 0.115f, -s * 0.048f, -s * 0.155f, -s * 0.052f, -s * 0.195f)
    cubicTo(-s * 0.068f, -s * 0.245f, -s * 0.055f, -s * 0.305f, 0f, -s * 0.305f)
    close()
}

private fun buildFourStarPath(r: Float): Path = Path().apply {
    val inner = r * 0.24f
    moveTo(0f, -r)
    quadraticTo(inner * 0.35f, -inner * 0.35f, r, 0f)
    quadraticTo(inner * 0.35f, inner * 0.35f, 0f, r)
    quadraticTo(-inner * 0.35f, inner * 0.35f, -r, 0f)
    quadraticTo(-inner * 0.35f, -inner * 0.35f, 0f, -r)
    close()
}
