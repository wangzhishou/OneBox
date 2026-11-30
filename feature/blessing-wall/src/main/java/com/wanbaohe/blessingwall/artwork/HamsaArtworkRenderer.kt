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
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import com.wanbaohe.blessingwall.model.BlessingType
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * 纯程序化 Canvas 自绘「法蒂玛之手」全屏背景：
 * - 造型：奶白金边对称五指护身手掌、花草彩绘点缀、掌心深蓝守护之眼与金色莲纹、底部 5 串琉璃珠流苏与粉色花坠。
 * - 精准动作单元：
 *   - 掌心守护之眼待机自然眨眼，点击时虹膜星光脉冲、莲纹光晕绽放；
 *   - 底部 5 串彩珠流苏按独立相位轻柔摆动，点击时产生连锁波浪摇曳。
 */
object HamsaArtworkRenderer : BlessingArtworkRenderer {
    override val type: BlessingType = BlessingType.HAMSA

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
            idleDurationMs = 3600,
            tapDurationMs = 760,
        )

        Box(
            modifier = modifier.drawWithCache {
                val s = min(size.width * 1.04f, size.height * 0.64f)
                val cx = size.width * 0.50f
                val cy = size.height * 0.42f
                val isDark = colorScheme.surface.luminance() < 0.5f

                val ambientGlowBrush = Brush.radialGradient(
                    colors = listOf(
                        if (isDark) Color(0xFF4BA3D9).copy(alpha = 0.22f) else Color(0xFF8FD0F5).copy(alpha = 0.26f),
                        if (isDark) Color(0xFFE6BA58).copy(alpha = 0.10f) else Color(0xFFFFE5B2).copy(alpha = 0.14f),
                        Color.Transparent,
                    ),
                    center = Offset(cx, cy),
                    radius = maxOf(size.width, size.height) * 0.55f,
                )
                val ivoryBrush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFFFFDF7), Color(0xFFFDF6E8), Color(0xFFF4EBD8)),
                    startY = -s * 0.34f,
                    endY = s * 0.26f,
                )
                val goldTrim = Color(0xFFDDAE47)
                val deepBlue = Color(0xFF1D4D8B)
                val skyBlue = Color(0xFF6AB8DF)
                val pupilNavy = Color(0xFF0E2B48)
                val coralPink = Color(0xFFF08794)
                val tealLeaf = Color(0xFF53A39C)

                val handPath = buildHamsaHandPath(s)
                val eyeOutlinePath = buildEyeOutlinePath(s)
                val goldStroke = Stroke(width = (s * 0.015f).coerceAtLeast(2.8f), cap = StrokeCap.Round)
                val eyeBorderStroke = Stroke(width = (s * 0.011f).coerceAtLeast(2.2f), cap = StrokeCap.Round)
                val stringStroke = Stroke(width = (s * 0.005f).coerceAtLeast(1.2f), cap = StrokeCap.Round)
                val rippleStroke = Stroke(width = (s * 0.0085f).coerceAtLeast(1.8f))

                onDrawBehind {
                    val idle = sampler.idlePhase
                    val tap = sampler.tapProgress
                    val tapEnv = if (tap > 0f) sin(tap * PI).toFloat() else 0f

                    val floatY = sin(idle) * s * 0.008f - tapEnv * s * 0.016f
                    val handScale = 1f + tapEnv * 0.045f

                    // 1. 全屏蔚蓝与暖金交融光晕
                    drawRect(brush = ambientGlowBrush, alpha = 0.85f + 0.15f * sin(idle) + tapEnv * 0.22f)

                    // 2. 点击从掌心之眼向外扩散双层守护光环
                    if (tap > 0f) {
                        repeat(2) { idx ->
                            val phase = (tap * 1.25f - idx * 0.20f).coerceIn(0f, 1f)
                            if (phase > 0f && phase < 1f) {
                                val alpha = (1f - phase) * (1f - phase) * 0.58f
                                drawCircle(
                                    color = if (idx == 0) skyBlue.copy(alpha = alpha) else goldTrim.copy(alpha = alpha),
                                    radius = s * (0.14f + phase * 0.62f),
                                    center = Offset(cx, cy + s * 0.04f),
                                    style = rippleStroke,
                                )
                            }
                        }
                    }

                    translate(left = cx, top = cy + floatY) {
                        // 3. 底部 5 串彩色琉璃珠流苏与中央粉色莲坠（每串独立相位物理摆动）
                        val tasselConfigs = listOf(
                            Triple(-s * 0.21f, s * 0.135f, 0.0f),
                            Triple(-s * 0.145f, s * 0.195f, 0.8f),
                            Triple(0f, s * 0.225f, 1.6f),
                            Triple(s * 0.145f, s * 0.195f, 2.4f),
                            Triple(s * 0.21f, s * 0.135f, 3.2f),
                        )
                        tasselConfigs.forEachIndexed { idx, (tx, ty, phaseOffset) ->
                            val swing = sin(idle + phaseOffset) * 5.5f +
                                if (tap > 0f) sin(tap * PI * 3.0 - idx * 0.5).toFloat() * 14f * (1f - tap * 0.25f) else 0f
                            rotate(degrees = swing, pivot = Offset(tx, ty)) {
                                if (idx == 2) {
                                    // 中央粉色莲花圆坠
                                    drawLine(goldTrim, Offset(tx, ty), Offset(tx, ty + s * 0.065f), stringStroke.width)
                                    val medallionCenter = Offset(tx, ty + s * 0.110f)
                                    drawCircle(goldTrim, radius = s * 0.048f, center = medallionCenter)
                                    drawCircle(coralPink, radius = s * 0.040f, center = medallionCenter)
                                    repeat(6) { p ->
                                        rotate(degrees = p * 60f, pivot = medallionCenter) {
                                            drawOval(
                                                color = Color.White.copy(alpha = 0.92f),
                                                topLeft = Offset(medallionCenter.x - s * 0.008f, medallionCenter.y - s * 0.030f),
                                                size = Size(s * 0.016f, s * 0.026f),
                                            )
                                        }
                                    }
                                    drawCircle(goldTrim, radius = s * 0.008f, center = medallionCenter)
                                } else {
                                    val len = if (idx == 0 || idx == 4) s * 0.14f else s * 0.155f
                                    drawLine(goldTrim, Offset(tx, ty), Offset(tx, ty + len), stringStroke.width)
                                    drawCircle(coralPink, radius = s * 0.012f, center = Offset(tx, ty + len * 0.34f))
                                    drawCircle(if (idx % 2 == 0) deepBlue else tealLeaf, radius = s * 0.013f, center = Offset(tx, ty + len * 0.62f))
                                    // 底部金色菱形坠
                                    val dy = ty + len + s * 0.015f
                                    val r = s * 0.020f
                                    val diamond = Path().apply {
                                        moveTo(tx, dy - r)
                                        lineTo(tx + r * 0.72f, dy)
                                        lineTo(tx, dy + r)
                                        lineTo(tx - r * 0.72f, dy)
                                        close()
                                    }
                                    drawPath(diamond, color = goldTrim)
                                }
                            }
                        }

                        // 4. 对称手掌主体 + 金色外框 + 传统花纹点缀
                        scale(scale = handScale, pivot = Offset(0f, s * 0.04f)) {
                            drawPath(handPath, brush = ivoryBrush)
                            drawPath(handPath, color = goldTrim, style = goldStroke)

                            // 三指顶部小花与蓝叶点缀
                            drawTinyFlower(Offset(0f, -s * 0.255f), s * 0.030f, coralPink, goldTrim)
                            drawTinyFlower(Offset(-s * 0.118f, -s * 0.198f), s * 0.020f, deepBlue, goldTrim)
                            drawTinyFlower(Offset(s * 0.118f, -s * 0.198f), s * 0.020f, deepBlue, goldTrim)
                            drawTinyFlower(Offset(-s * 0.192f, -s * 0.015f), s * 0.020f, coralPink, goldTrim)
                            drawTinyFlower(Offset(s * 0.192f, -s * 0.015f), s * 0.020f, coralPink, goldTrim)

                            // 中指菱形宝石
                            val gem = Path().apply {
                                moveTo(0f, -s * 0.195f)
                                lineTo(s * 0.018f, -s * 0.165f)
                                lineTo(0f, -s * 0.135f)
                                lineTo(-s * 0.018f, -s * 0.165f)
                                close()
                            }
                            drawPath(gem, color = deepBlue)

                            // 掌心守护之眼（外圈金色莲纹 + 自然眨眼 + 点击星芒脉冲）
                            val eyeCenter = Offset(0f, s * 0.045f)
                            translate(left = eyeCenter.x, top = eyeCenter.y) {
                                // 外圈 8 片金色莲瓣光环
                                repeat(8) { i ->
                                    rotate(degrees = i * 45f + tapEnv * 15f, pivot = Offset.Zero) {
                                        drawOval(
                                            color = goldTrim.copy(alpha = 0.45f + tapEnv * 0.35f),
                                            topLeft = Offset(-s * 0.020f, -s * 0.105f),
                                            size = Size(s * 0.040f, s * 0.048f),
                                        )
                                    }
                                }

                                // 眼睑垂直眨眼缩放
                                val blinkY = (sampler.blinkOpenness + tapEnv * 0.15f).coerceIn(0.14f, 1.08f)
                                scale(scaleX = 1f, scaleY = blinkY, pivot = Offset.Zero) {
                                    drawPath(eyeOutlinePath, color = Color.White)
                                    clipPath(eyeOutlinePath) {
                                        drawCircle(color = skyBlue, radius = s * 0.056f * (1f + tapEnv * 0.08f), center = Offset.Zero)
                                        drawCircle(color = pupilNavy, radius = s * 0.034f, center = Offset.Zero)
                                        drawCircle(color = Color.White, radius = s * 0.012f, center = Offset(s * 0.018f, -s * 0.016f))
                                        if (tapEnv > 0.08f) {
                                            drawCircle(
                                                color = Color(0xFFB3E8FF).copy(alpha = tapEnv * 0.45f),
                                                radius = s * 0.052f,
                                                center = Offset.Zero,
                                                style = Stroke(width = s * 0.008f),
                                            )
                                        }
                                    }
                                    drawPath(eyeOutlinePath, color = deepBlue, style = eyeBorderStroke)
                                }
                            }
                        }
                    }
                }
            },
        )
    }
}

private fun DrawScope.drawTinyFlower(center: Offset, radius: Float, petalColor: Color, coreColor: Color) {
    repeat(5) { i ->
        rotate(degrees = i * 72f, pivot = center) {
            drawCircle(color = petalColor, radius = radius * 0.48f, center = Offset(center.x, center.y - radius * 0.55f))
        }
    }
    drawCircle(color = coreColor, radius = radius * 0.35f, center = center)
}

private fun buildHamsaHandPath(s: Float): Path = Path().apply {
    // 对称五指法蒂玛之手轮廓（中指居中最高，左右食指/无名指对称，左右拇指外展）
    moveTo(-s * 0.068f, -s * 0.255f)
    // 中指顶
    cubicTo(-s * 0.068f, -s * 0.345f, s * 0.068f, -s * 0.345f, s * 0.068f, -s * 0.255f)
    lineTo(s * 0.068f, -s * 0.145f)
    // 右侧指
    lineTo(s * 0.068f, -s * 0.205f)
    cubicTo(s * 0.068f, -s * 0.285f, s * 0.168f, -s * 0.285f, s * 0.168f, -s * 0.205f)
    lineTo(s * 0.168f, -s * 0.065f)
    // 右拇指外展
    cubicTo(s * 0.215f, -s * 0.105f, s * 0.285f, -s * 0.075f, s * 0.290f, -s * 0.030f)
    cubicTo(s * 0.245f, s * 0.005f, s * 0.235f, s * 0.085f, s * 0.200f, s * 0.145f)
    // 掌底圆弧
    cubicTo(s * 0.155f, s * 0.215f, s * 0.075f, s * 0.235f, 0f, s * 0.235f)
    cubicTo(-s * 0.075f, s * 0.235f, -s * 0.155f, s * 0.215f, -s * 0.200f, s * 0.145f)
    // 左拇指外展
    cubicTo(-s * 0.235f, s * 0.085f, -s * 0.245f, s * 0.005f, -s * 0.290f, -s * 0.030f)
    cubicTo(-s * 0.285f, -s * 0.075f, -s * 0.215f, -s * 0.105f, -s * 0.168f, -s * 0.065f)
    // 左侧指
    lineTo(-s * 0.168f, -s * 0.205f)
    cubicTo(-s * 0.168f, -s * 0.285f, -s * 0.068f, -s * 0.285f, -s * 0.068f, -s * 0.205f)
    lineTo(-s * 0.068f, -s * 0.145f)
    close()
}

private fun buildEyeOutlinePath(s: Float): Path = Path().apply {
    moveTo(-s * 0.115f, 0f)
    quadraticTo(0f, -s * 0.088f, s * 0.115f, 0f)
    quadraticTo(0f, s * 0.088f, -s * 0.115f, 0f)
    close()
}
