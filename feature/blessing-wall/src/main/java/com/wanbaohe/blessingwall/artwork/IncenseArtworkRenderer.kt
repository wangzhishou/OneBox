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
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import com.wanbaohe.blessingwall.model.BlessingType
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * 纯程序化 Canvas 自绘「上香」全屏背景：
 * - 造型：古铜莲花纹双耳香炉、乳白香灰、三柱敬香与红金香火头、三缕连续飘荡的袅袅青烟。
 * - 精准动作单元：
 *   - 待机态：三缕青烟沿独立相位正弦曲线持续袅袅上升，香火头微光呼吸；
 *   - 点击态：三柱香火头同步明亮闪烁、青烟波浪加速升腾扩散、香炉金色莲花纹亮起暖光并扩散全屏涟漪。
 */
object IncenseArtworkRenderer : BlessingArtworkRenderer {
    override val type: BlessingType = BlessingType.INCENSE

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
            tapDurationMs = 760,
        )

        Box(
            modifier = modifier.drawWithCache {
                val s = min(size.width * 0.98f, size.height * 0.62f)
                val cx = size.width * 0.50f
                val cy = size.height * 0.46f
                val isDark = colorScheme.surface.luminance() < 0.5f
                val burnerBrush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFB56E2A), Color(0xFF96561D), Color(0xFF7B4314)),
                    startY = s * 0.08f,
                    endY = s * 0.30f,
                )
                val rimGold = Color(0xFFF2AE43)
                val ashCream = Color(0xFFF6E7CE)
                val stickWood = Color(0xFFB47835)
                val stickFoot = Color(0xFFF0A938)
                val emberRed = Color(0xFFC93725)
                val flameGold = Color(0xFFFFC13B)
                val smokeColor = if (isDark) Color(0xFFF7E9D6) else Color(0xFFE7D3B8)
                val shadowColor = if (isDark) Color.Black.copy(alpha = 0.42f) else Color(0xFF8C6239).copy(alpha = 0.16f)

                val earStroke = Stroke(width = (s * 0.030f).coerceAtLeast(5f), cap = StrokeCap.Round)
                val lotusStroke = Stroke(width = (s * 0.0085f).coerceAtLeast(1.8f), cap = StrokeCap.Round)
                val smokeStroke = Stroke(width = (s * 0.015f).coerceAtLeast(2.8f), cap = StrokeCap.Round)
                val rippleStroke = Stroke(width = (s * 0.008f).coerceAtLeast(1.8f))

                onDrawBehind {
                    val idle = sampler.idlePhase
                    val tap = sampler.tapProgress
                    val tapEnv = if (tap > 0f) sin(tap * PI).toFloat() else 0f

                    // 1. 静态缩略图或无 GLES 舞台时绘制圆形柔焦光龛
                    if (!useGlBackdrop) {
                        drawSanctuaryAlcove(
                            center = Offset(cx, cy - s * 0.04f),
                            radius = min(size.width, size.height) * 0.44f,
                            tint = Color(0xFFC89B5B),
                            isDark = isDark,
                            alphaScale = 0.85f + 0.15f * sin(idle) + tapEnv * 0.18f,
                        )
                    }

                    // 2. 无 GLES 舞台时由 Canvas 补绘涟漪
                    if (!useGlBackdrop && tap > 0f) {
                        repeat(2) { idx ->
                            val phase = (tap * 1.25f - idx * 0.22f).coerceIn(0f, 1f)
                            if (phase > 0f && phase < 1f) {
                                val alpha = (1f - phase) * (1f - phase) * 0.52f
                                drawCircle(
                                    color = flameGold.copy(alpha = alpha),
                                    radius = s * (0.16f + phase * 0.56f),
                                    center = Offset(cx, cy - s * 0.14f),
                                    style = rippleStroke,
                                )
                            }
                        }
                    }

                    // 3. 底部投影
                    drawOval(
                        color = shadowColor,
                        topLeft = Offset(cx - s * 0.24f, cy + s * 0.295f),
                        size = Size(s * 0.48f, s * 0.056f),
                    )

                    translate(left = cx, top = cy) {
                        // 4. 香炉双足与双耳
                        listOf(-s * 0.13f, s * 0.13f).forEach { lx ->
                            rotate(degrees = if (lx < 0f) 24f else -24f, pivot = Offset(lx, s * 0.26f)) {
                                drawRoundRect(
                                    color = Color(0xFF7D4516),
                                    topLeft = Offset(lx - s * 0.026f, s * 0.225f),
                                    size = Size(s * 0.052f, s * 0.080f),
                                    cornerRadius = CornerRadius(s * 0.026f),
                                )
                            }
                        }
                        listOf(-1f, 1f).forEach { sign ->
                            val ear = Path().apply {
                                moveTo(sign * s * 0.18f, s * 0.185f)
                                cubicTo(sign * s * 0.255f, s * 0.195f, sign * s * 0.255f, s * 0.115f, sign * s * 0.235f, s * 0.095f)
                            }
                            drawPath(ear, color = Color(0xFF9F5D22), style = earStroke)
                            drawCircle(Color(0xFF9F5D22), radius = s * 0.022f, center = Offset(sign * s * 0.238f, s * 0.092f))
                        }

                        // 5. 香炉炉身、金边炉口与香灰
                        drawOval(
                            brush = burnerBrush,
                            topLeft = Offset(-s * 0.205f, s * 0.070f),
                            size = Size(s * 0.410f, s * 0.225f),
                        )
                        drawOval(
                            color = rimGold,
                            topLeft = Offset(-s * 0.182f, s * 0.048f),
                            size = Size(s * 0.364f, s * 0.088f),
                        )
                        drawOval(
                            color = ashCream,
                            topLeft = Offset(-s * 0.158f, s * 0.064f),
                            size = Size(s * 0.316f, s * 0.058f),
                        )

                        // 炉身金色莲花纹（点击泛起柔光）
                        drawBurnerLotus(
                            cx = 0f,
                            cy = s * 0.222f,
                            s = s,
                            color = rimGold.copy(alpha = 0.85f + tapEnv * 0.15f),
                            stroke = lotusStroke,
                        )

                        // 6. 三柱敬香 + 闪烁火点 + 实时飘荡的袅袅青烟
                        val stickXs = floatArrayOf(-s * 0.088f, 0f, s * 0.088f)
                        val stickTopY = -s * 0.185f
                        val stickBottomY = s * 0.098f
                        val stickW = s * 0.020f

                        stickXs.forEachIndexed { idx, sx ->
                            // 袅袅青烟（多段平滑贝塞尔正弦波，随 idle 连续流动、tap 时升腾加速）
                            val phaseShift = idle + idx * 1.4f + tap * 4.5f
                            val smokeH = s * (0.155f + tapEnv * 0.055f)
                            val smokeBaseY = stickTopY - s * 0.032f
                            val amp = s * (0.014f + tapEnv * 0.008f)
                            val w1 = sin(phaseShift) * amp
                            val w2 = sin(phaseShift + 2.1f) * amp
                            val w3 = sin(phaseShift + 4.2f) * amp * 0.85f
                            val smokePath = Path().apply {
                                moveTo(sx, smokeBaseY)
                                cubicTo(
                                    sx + w1, smokeBaseY - smokeH * 0.33f,
                                    sx - w2, smokeBaseY - smokeH * 0.66f,
                                    sx + w3, smokeBaseY - smokeH,
                                )
                            }
                            drawPath(
                                path = smokePath,
                                color = smokeColor.copy(alpha = (0.55f + 0.18f * sin(phaseShift) + tapEnv * 0.25f).coerceIn(0f, 0.95f)),
                                style = smokeStroke,
                            )

                            // 香脚与香身
                            drawRoundRect(
                                color = stickFoot,
                                topLeft = Offset(sx - stickW * 0.42f, stickBottomY - s * 0.034f),
                                size = Size(stickW * 0.84f, s * 0.036f),
                                cornerRadius = CornerRadius(stickW * 0.4f),
                            )
                            drawRoundRect(
                                color = stickWood,
                                topLeft = Offset(sx - stickW * 0.5f, stickTopY),
                                size = Size(stickW, stickBottomY - stickTopY - s * 0.028f),
                                cornerRadius = CornerRadius(stickW * 0.3f),
                            )

                            // 红火头与金色火苗（呼吸微闪 + 点击爆发暖光）
                            drawRoundRect(
                                color = emberRed,
                                topLeft = Offset(sx - stickW * 0.5f, stickTopY),
                                size = Size(stickW, s * 0.018f),
                                cornerRadius = CornerRadius(stickW * 0.3f),
                            )
                            val flameScale = 0.88f + 0.14f * sin(idle * 2.5f + idx) + tapEnv * 0.55f
                            drawCircle(
                                color = flameGold.copy(alpha = 0.26f + tapEnv * 0.42f),
                                radius = s * 0.026f * flameScale,
                                center = Offset(sx, stickTopY - s * 0.006f),
                            )
                            drawOval(
                                color = flameGold,
                                topLeft = Offset(sx - s * 0.007f * flameScale, stickTopY - s * 0.022f * flameScale),
                                size = Size(s * 0.014f * flameScale, s * 0.024f * flameScale),
                            )
                        }
                    }
                }
            },
        )
    }
}

private fun DrawScope.drawBurnerLotus(
    cx: Float,
    cy: Float,
    s: Float,
    color: Color,
    stroke: Stroke,
) {
    val petal = Path().apply {
        moveTo(0f, 0f)
        cubicTo(-s * 0.024f, -s * 0.018f, -s * 0.022f, -s * 0.052f, 0f, -s * 0.070f)
        cubicTo(s * 0.022f, -s * 0.052f, s * 0.024f, -s * 0.018f, 0f, 0f)
        close()
    }
    translate(left = cx, top = cy) {
        listOf(-62f, -32f, 0f, 32f, 62f).forEach { deg ->
            rotate(degrees = deg, pivot = Offset.Zero) {
                drawPath(petal, color = color, style = stroke)
            }
        }
    }
}
