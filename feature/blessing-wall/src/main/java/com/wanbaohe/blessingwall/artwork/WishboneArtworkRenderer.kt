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
 * 纯程序化 Canvas 自绘「许愿骨」全屏背景：
 * - 造型：象牙白圆润 Y 型许愿骨（柔和暖棕描边与晶莹高光）、中心萌系微笑小脸、四周悬浮金色星芒。
 * - 精准动作单元：
 *   - 待机态：柔和悬浮呼吸 + 自然眨眼 + 四周金色星芒呼吸闪烁；
 *   - 点击态：左右两骨臂弹性外张蓄力回弹 + 切换开心弯弯笑眼 + 顶端迸发金色星芒脉冲与全屏暖金波纹。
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
        val sampler = rememberBlessingMotionSampler(
            interactionTrigger = interactionTrigger,
            interactive = interactive,
            idleDurationMs = 3400,
            tapDurationMs = 700,
        )

        Box(
            modifier = modifier.drawWithCache {
                val s = min(size.width * 1.04f, size.height * 0.64f)
                val cx = size.width * 0.50f
                val cy = size.height * 0.44f
                val isDark = colorScheme.surface.luminance() < 0.5f

                val ambientGlowBrush = Brush.radialGradient(
                    colors = listOf(
                        if (isDark) Color(0xFFFFD873).copy(alpha = 0.22f) else Color(0xFFFFE7A8).copy(alpha = 0.30f),
                        Color.Transparent,
                    ),
                    center = Offset(cx, cy - s * 0.04f),
                    radius = maxOf(size.width, size.height) * 0.55f,
                )
                val ivoryBrush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFFFFFFF), Color(0xFFFDF8EE), Color(0xFFF3ECE0)),
                    startY = -s * 0.30f,
                    endY = s * 0.30f,
                )
                val outlineBrown = Color(0xFF9E7B56)
                val eyeInk = Color(0xFF3A2419)
                val blushPink = Color(0xFFF49593)
                val starGold = Color(0xFFFAC94E)
                val starStroke = Color(0xFFE6A526)
                val shadowColor = if (isDark) Color.Black.copy(alpha = 0.36f) else Color(0xFF9E7B56).copy(alpha = 0.14f)

                val bonePath = buildWishbonePath(s)
                val starPath = buildFourStarPath(s * 0.042f)
                val borderStroke = Stroke(width = (s * 0.009f).coerceAtLeast(1.8f), cap = StrokeCap.Round)
                val faceStroke = Stroke(width = (s * 0.010f).coerceAtLeast(2f), cap = StrokeCap.Round)
                val rippleStroke = Stroke(width = (s * 0.008f).coerceAtLeast(1.8f))

                onDrawBehind {
                    val idle = sampler.idlePhase
                    val tap = sampler.tapProgress
                    val tapEnv = if (tap > 0f) sin(tap * PI).toFloat() else 0f

                    // 点击弹性微张回弹
                    val flexWave = if (tap > 0f) sin(tap * PI * 2.5).toFloat() * (1f - tap) * (1f - tap) else 0f
                    val scaleX = 1f + flexWave * 0.10f
                    val scaleY = 1f - flexWave * 0.06f
                    val floatY = sin(idle) * s * 0.011f - tapEnv * s * 0.022f
                    val tiltDeg = sin(idle * 0.9f) * 2.6f

                    // 1. 全屏暖金氛围光晕
                    drawRect(brush = ambientGlowBrush, alpha = 0.85f + 0.15f * sin(idle) + tapEnv * 0.22f)

                    // 2. 点击扩散全屏暖金星愿光环
                    if (tap > 0f) {
                        repeat(2) { idx ->
                            val phase = (tap * 1.25f - idx * 0.20f).coerceIn(0f, 1f)
                            if (phase > 0f && phase < 1f) {
                                val alpha = (1f - phase) * (1f - phase) * 0.56f
                                drawCircle(
                                    color = starGold.copy(alpha = alpha),
                                    radius = s * (0.16f + phase * 0.60f),
                                    center = Offset(cx, cy - s * 0.08f),
                                    style = rippleStroke,
                                )
                            }
                        }
                    }

                    // 3. 周围金色星芒（待机闪烁，点击放大旋转）
                    val starOffsets = listOf(
                        Triple(-s * 0.27f, -s * 0.10f, 1.0f),
                        Triple(-s * 0.19f, -s * 0.24f, 0.55f),
                        Triple(s * 0.18f, -s * 0.20f, 0.92f),
                        Triple(-s * 0.30f, s * 0.08f, 0.80f),
                    )
                    starOffsets.forEachIndexed { idx, (ox, oy, baseScale) ->
                        val twinkle = 0.78f + 0.22f * sin(idle * 1.4f + idx * 1.2f)
                        val stScale = baseScale * twinkle * (1f + tapEnv * 0.38f)
                        translate(left = cx + ox, top = cy + oy + sin(idle + idx) * s * 0.008f) {
                            rotate(degrees = tap * 90f * if (idx % 2 == 0) 1f else -1f, pivot = Offset.Zero) {
                                scale(scale = stScale, pivot = Offset.Zero) {
                                    drawPath(starPath, color = starGold)
                                    drawPath(starPath, color = starStroke, style = Stroke(width = (s * 0.004f).coerceAtLeast(1f)))
                                }
                            }
                        }
                    }

                    // 4. 底部柔和双投影
                    drawOval(shadowColor, Offset(cx - s * 0.26f, cy + s * 0.285f), Size(s * 0.14f, s * 0.036f))
                    drawOval(shadowColor, Offset(cx + s * 0.12f, cy + s * 0.285f), Size(s * 0.14f, s * 0.036f))

                    // 5. 象牙白许愿骨主体（弹性拉伸回弹 + 晶莹高光 + 中心萌脸）
                    translate(left = cx, top = cy + floatY) {
                        rotate(degrees = tiltDeg, pivot = Offset.Zero) {
                            scale(scaleX = scaleX, scaleY = scaleY, pivot = Offset(0f, -s * 0.10f)) {
                                drawPath(bonePath, brush = ivoryBrush)
                                drawPath(bonePath, color = outlineBrown, style = borderStroke)

                                // 顶部与双端高光点
                                drawOval(Color.White.copy(alpha = 0.85f), Offset(-s * 0.032f, -s * 0.275f), Size(s * 0.028f, s * 0.055f))
                                drawOval(Color.White.copy(alpha = 0.80f), Offset(-s * 0.230f, s * 0.180f), Size(s * 0.026f, s * 0.048f))
                                drawOval(Color.White.copy(alpha = 0.80f), Offset(s * 0.155f, s * 0.180f), Size(s * 0.026f, s * 0.048f))

                                // 中心萌系小脸
                                val eyeX = s * 0.042f
                                val eyeY = -s * 0.115f
                                drawOval(blushPink.copy(alpha = 0.55f + tapEnv * 0.30f), Offset(-eyeX - s * 0.028f, eyeY + s * 0.018f), Size(s * 0.036f, s * 0.018f))
                                drawOval(blushPink.copy(alpha = 0.55f + tapEnv * 0.30f), Offset(eyeX - s * 0.008f, eyeY + s * 0.018f), Size(s * 0.036f, s * 0.018f))

                                if (tapEnv > 0.30f) {
                                    val alpha = ((tapEnv - 0.30f) / 0.70f).coerceIn(0f, 1f)
                                    drawArc(eyeInk.copy(alpha = alpha), 195f, 150f, false, Offset(-eyeX - s * 0.018f, eyeY - s * 0.012f), Size(s * 0.036f, s * 0.024f), style = faceStroke)
                                    drawArc(eyeInk.copy(alpha = alpha), 195f, 150f, false, Offset(eyeX - s * 0.018f, eyeY - s * 0.012f), Size(s * 0.036f, s * 0.024f), style = faceStroke)
                                } else {
                                    val r = s * 0.018f
                                    val ry = r * sampler.blinkOpenness.coerceIn(0.15f, 1f)
                                    listOf(-eyeX, eyeX).forEach { ex ->
                                        drawOval(eyeInk, Offset(ex - r, eyeY - ry), Size(r * 2f, ry * 2f))
                                        if (sampler.blinkOpenness > 0.5f) {
                                            drawCircle(Color.White, radius = s * 0.006f, center = Offset(ex - s * 0.005f, eyeY - s * 0.006f))
                                        }
                                    }
                                }
                                drawArc(eyeInk, 15f, 150f, false, Offset(-s * 0.018f, eyeY + s * 0.004f), Size(s * 0.036f, s * 0.024f), style = faceStroke)
                            }
                        }
                    }
                }
            },
        )
    }
}

private fun buildWishbonePath(s: Float): Path = Path().apply {
    // Y 型圆润许愿骨闭合轮廓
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
    val inner = r * 0.28f
    moveTo(0f, -r)
    quadraticTo(inner * 0.4f, -inner * 0.4f, r, 0f)
    quadraticTo(inner * 0.4f, inner * 0.4f, 0f, r)
    quadraticTo(-inner * 0.4f, inner * 0.4f, -r, 0f)
    quadraticTo(-inner * 0.4f, -inner * 0.4f, 0f, -r)
    close()
}
