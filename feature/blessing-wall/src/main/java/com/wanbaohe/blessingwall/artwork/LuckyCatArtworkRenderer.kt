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
import androidx.compose.ui.geometry.Rect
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
 * 纯程序化 Canvas 自绘「招财猫」全屏背景原型：
 * - 造型：参考招财猫原图与 SVG 的圆润三花比例（奶白软阴影身躯、左橘右咖三花耳与额斑、朱红项圈金铃铛、怀抱大判金币）。
 * - 精准动作单元：
 *   - 招财前爪绕肩关节独立大幅连摆（待机温柔微摆，点击欢快连招 2 次）；
 *   - 猫头随招手节奏轻歪、弯弯笑眼更上扬、腮红提亮；
 *   - 金铃铛独立高频叮当摇摆；
 *   - 怀里大判金币斜向扫过亮金流光 + 底座 Q 弹微压回弹 + 全屏暖金双波纹扩散。
 */
object LuckyCatArtworkRenderer : BlessingArtworkRenderer {
    override val type: BlessingType = BlessingType.LUCKY_CAT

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
            idleDurationMs = 3100,
            tapDurationMs = 760,
        )

        Box(
            modifier = modifier.drawWithCache {
                val s = min(size.width * 1.04f, size.height * 0.64f)
                val cx = size.width * 0.50f
                val cy = size.height * 0.44f
                val isDark = colorScheme.surface.luminance() < 0.5f

                val ambientGlowBrush = Brush.radialGradient(
                    colors = listOf(
                        if (isDark) Color(0xFFFFCA4F).copy(alpha = 0.22f) else Color(0xFFFFD873).copy(alpha = 0.28f),
                        if (isDark) Color(0xFFF39C38).copy(alpha = 0.08f) else Color(0xFFFFEAB3).copy(alpha = 0.12f),
                        Color.Transparent,
                    ),
                    center = Offset(cx, cy - s * 0.02f),
                    radius = maxOf(size.width, size.height) * 0.55f,
                )
                val furBrush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFFFFDF8), Color(0xFFFDF6E9), Color(0xFFF2E6D2)),
                    startY = -s * 0.34f,
                    endY = s * 0.34f,
                )
                val softShade = Color(0xFFEDE0CC)
                val orangePatch = Color(0xFFF3A23B)
                val brownPatch = Color(0xFF5D3A22)
                val innerEarPink = Color(0xFFE86A50)
                val collarRed = Color(0xFFD92323)
                val bellGoldBrush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFFEA8A), Color(0xFFF7BE32), Color(0xFFD49218)),
                    center = Offset(-s * 0.012f, -s * 0.012f),
                    radius = s * 0.06f,
                )
                val coinBrush = Brush.linearGradient(
                    colors = listOf(Color(0xFFFFE06B), Color(0xFFF7BC2F), Color(0xFFE39E1A)),
                    start = Offset(-s * 0.10f, -s * 0.14f),
                    end = Offset(s * 0.10f, s * 0.14f),
                )
                val inkColor = Color(0xFF281F1B)
                val blushColor = Color(0xFFFFA89B)
                val pawLineColor = Color(0xFFD62F27)
                val rippleColor = if (isDark) Color(0xFFFFD66B) else Color(0xFFF2AA24)
                val shadowColor = if (isDark) {
                    Color.Black.copy(alpha = 0.40f)
                } else {
                    Color(0xFF967B5A).copy(alpha = 0.15f)
                }
                val outlineColor = if (isDark) {
                    Color.White.copy(alpha = 0.14f)
                } else {
                    Color(0xFFD5C4AD).copy(alpha = 0.45f)
                }

                val leftEarPath = buildEarPath(s, isLeft = true)
                val rightEarPath = buildEarPath(s, isLeft = false)
                val leftInnerEar = buildEarPath(s * 0.62f, isLeft = true)
                val rightInnerEar = buildEarPath(s * 0.62f, isLeft = false)
                val bodyPath = buildCatBodyPath(s)
                val headPath = buildCatHeadPath(s)
                val coinPath = Path().apply {
                    addOval(Rect(-s * 0.105f, -s * 0.145f, s * 0.105f, s * 0.145f))
                }

                val eyeStroke = Stroke(width = (s * 0.014f).coerceAtLeast(2.4f), cap = StrokeCap.Round)
                val mouthStroke = Stroke(width = (s * 0.011f).coerceAtLeast(2f), cap = StrokeCap.Round)
                val whiskerStroke = Stroke(width = (s * 0.006f).coerceAtLeast(1.3f), cap = StrokeCap.Round)
                val pawStroke = Stroke(width = (s * 0.0085f).coerceAtLeast(1.7f), cap = StrokeCap.Round)
                val outlineStroke = Stroke(width = (s * 0.005f).coerceAtLeast(1f))
                val coinBorderStroke = Stroke(width = (s * 0.0085f).coerceAtLeast(1.8f))
                val rippleStroke = Stroke(width = (s * 0.008f).coerceAtLeast(2f))

                onDrawBehind {
                    val idle = sampler.idlePhase
                    val tap = sampler.tapProgress
                    val tapEnv = if (tap > 0f) sin(tap * PI).toFloat() else 0f

                    // Q 弹微压回弹 + 轻快上浮
                    val squashWave = if (tap > 0f) sin(tap * PI * 2.0).toFloat() * (1f - tap) * (1f - tap) else 0f
                    val scaleX = 1f + squashWave * 0.055f
                    val scaleY = 1f - squashWave * 0.055f
                    val bounceY = -tapEnv * s * 0.022f + sin(idle) * s * 0.008f
                    val headTiltDeg = sin(idle * 0.8f) * 2.2f +
                        if (tap > 0f) sin(tap * PI * 2.0).toFloat() * 5.5f * tapEnv else 0f

                    // 招财爪绕肩关节独立招手（待机轻摆，点击连摆 2 次）
                    val idlePawDeg = sin(idle) * 7f
                    val tapPawDeg = if (tap > 0f) sin(tap * PI * 4.0).toFloat() * 28f * (1f - tap * 0.2f) else 0f
                    val beckonPawDeg = -8f + idlePawDeg + tapPawDeg

                    // 铃铛高频反向摇摆
                    val bellSwingDeg = sin(idle + 0.6f) * 5f +
                        if (tap > 0f) -sin(tap * PI * 5.0).toFloat() * 20f * (1f - tap * 0.2f) else 0f

                    // 1. 全屏氛围光晕
                    drawRect(brush = ambientGlowBrush, alpha = 0.85f + 0.15f * sin(idle) + tapEnv * 0.18f)

                    // 2. 点击扩散全屏暖金双波纹
                    if (tap > 0f) {
                        repeat(2) { idx ->
                            val phase = (tap * 1.25f - idx * 0.22f).coerceIn(0f, 1f)
                            if (phase > 0f && phase < 1f) {
                                val alpha = (1f - phase) * (1f - phase) * 0.52f
                                drawCircle(
                                    color = rippleColor.copy(alpha = alpha),
                                    radius = s * (0.24f + phase * 0.56f),
                                    center = Offset(cx, cy - s * 0.02f),
                                    style = rippleStroke,
                                )
                            }
                        }
                    }

                    // 3. 底部投影
                    val shadowScale = 1f - tapEnv * 0.07f + squashWave * 0.04f
                    drawOval(
                        color = shadowColor,
                        topLeft = Offset(cx - s * 0.28f * shadowScale, cy + s * 0.305f),
                        size = Size(s * 0.56f * shadowScale, s * 0.064f * shadowScale),
                    )

                    val basePivot = Offset(0f, s * 0.30f)
                    translate(left = cx, top = cy + bounceY) {
                        scale(scaleX = scaleX, scaleY = scaleY, pivot = basePivot) {
                            // 4. 左侧高举招财爪（绕肩关节独立招手，与身躯柔和衔接）
                            val shoulder = Offset(-s * 0.17f, s * 0.045f)
                            rotate(degrees = beckonPawDeg, pivot = shoulder) {
                                drawBeckonPaw(
                                    shoulder = shoulder,
                                    s = s,
                                    furBrush = furBrush,
                                    softShade = softShade,
                                    outlineColor = outlineColor,
                                    outlineStroke = outlineStroke,
                                    pawLineColor = pawLineColor,
                                    pawStroke = pawStroke,
                                )
                            }

                            // 5. 圆润身躯与三花斑块
                            drawPath(bodyPath, brush = furBrush)
                            clipPath(bodyPath) {
                                // 底部柔和体积阴影
                                drawOval(
                                    color = softShade.copy(alpha = 0.7f),
                                    topLeft = Offset(-s * 0.24f, s * 0.22f),
                                    size = Size(s * 0.48f, s * 0.14f),
                                )
                                // 左下橘+咖斑点
                                drawOval(
                                    color = orangePatch,
                                    topLeft = Offset(-s * 0.255f, s * 0.075f),
                                    size = Size(s * 0.135f, s * 0.165f),
                                )
                                drawOval(
                                    color = brownPatch,
                                    topLeft = Offset(-s * 0.235f, s * 0.115f),
                                    size = Size(s * 0.068f, s * 0.088f),
                                )
                                // 右侧橘+咖斑点
                                drawOval(
                                    color = orangePatch,
                                    topLeft = Offset(s * 0.155f, s * 0.015f),
                                    size = Size(s * 0.11f, s * 0.11f),
                                )
                                drawOval(
                                    color = brownPatch,
                                    topLeft = Offset(s * 0.165f, s * 0.115f),
                                    size = Size(s * 0.11f, s * 0.13f),
                                )
                            }
                            drawPath(bodyPath, color = outlineColor, style = outlineStroke)

                            // 6. 底部双脚与红爪纹
                            drawCatFeet(
                                s = s,
                                furBrush = furBrush,
                                outlineColor = outlineColor,
                                outlineStroke = outlineStroke,
                                pawLineColor = pawLineColor,
                                pawStroke = pawStroke,
                            )

                            // 7. 怀抱金色大判金币（点击脉冲 + 斜向流光扫描）
                            val coinCenter = Offset(s * 0.048f, s * 0.172f)
                            translate(left = coinCenter.x, top = coinCenter.y) {
                                scale(scale = 1f + tapEnv * 0.05f, pivot = Offset.Zero) {
                                    rotate(degrees = 15f, pivot = Offset.Zero) {
                                        drawPath(coinPath, brush = coinBrush)
                                        clipPath(coinPath) {
                                            drawOval(
                                                color = Color(0xFFD18A10).copy(alpha = 0.58f),
                                                topLeft = Offset(-s * 0.080f, -s * 0.118f),
                                                size = Size(s * 0.160f, s * 0.236f),
                                                style = coinBorderStroke,
                                            )
                                            drawCoinEmblem(s = s, color = Color(0xFF9C5D08))

                                            if (tap > 0.04f && tap < 0.88f) {
                                                val sweep = ((tap - 0.04f) / 0.84f) * 2f - 1f
                                                rotate(degrees = -26f, pivot = Offset.Zero) {
                                                    drawRect(
                                                        color = Color.White.copy(alpha = 0.55f * tapEnv),
                                                        topLeft = Offset(sweep * s * 0.20f - s * 0.028f, -s * 0.20f),
                                                        size = Size(s * 0.056f, s * 0.40f),
                                                    )
                                                }
                                            }
                                        }
                                        drawPath(coinPath, color = Color(0xFFD18A10), style = coinBorderStroke)
                                    }
                                }
                            }

                            // 8. 托住金币的右侧小爪
                            translate(left = s * 0.148f, top = s * 0.072f) {
                                rotate(degrees = 30f, pivot = Offset.Zero) {
                                    drawOval(
                                        brush = furBrush,
                                        topLeft = Offset(-s * 0.058f, -s * 0.044f),
                                        size = Size(s * 0.116f, s * 0.088f),
                                    )
                                    drawOval(
                                        color = outlineColor,
                                        topLeft = Offset(-s * 0.058f, -s * 0.044f),
                                        size = Size(s * 0.116f, s * 0.088f),
                                        style = outlineStroke,
                                    )
                                    repeat(3) { i ->
                                        val x = -s * 0.026f + i * s * 0.024f
                                        drawLine(
                                            color = pawLineColor,
                                            start = Offset(x, -s * 0.005f),
                                            end = Offset(x - s * 0.008f, s * 0.030f),
                                            strokeWidth = pawStroke.width,
                                            cap = StrokeCap.Round,
                                        )
                                    }
                                }
                            }

                            // 9. 朱红色项圈 + 独立高频摇摆金铃铛
                            val collarPath = Path().apply {
                                moveTo(-s * 0.168f, -s * 0.042f)
                                quadraticTo(0f, s * 0.036f, s * 0.168f, -s * 0.042f)
                                lineTo(s * 0.178f, -s * 0.004f)
                                quadraticTo(0f, s * 0.075f, -s * 0.178f, -s * 0.004f)
                                close()
                            }
                            drawPath(collarPath, color = collarRed)
                            val bellAnchor = Offset(0f, s * 0.022f)
                            rotate(degrees = bellSwingDeg, pivot = bellAnchor) {
                                translate(left = bellAnchor.x, top = bellAnchor.y + s * 0.028f) {
                                    drawCircle(brush = bellGoldBrush, radius = s * 0.044f, center = Offset.Zero)
                                    drawLine(
                                        color = Color(0xFFB3740C),
                                        start = Offset(-s * 0.040f, s * 0.006f),
                                        end = Offset(s * 0.040f, s * 0.006f),
                                        strokeWidth = (s * 0.0075f).coerceAtLeast(1.5f),
                                        cap = StrokeCap.Round,
                                    )
                                    drawCircle(color = Color(0xFF5D3A22), radius = s * 0.0095f, center = Offset(0f, s * 0.021f))
                                    drawCircle(color = Color.White.copy(alpha = 0.78f), radius = s * 0.012f, center = Offset(-s * 0.015f, -s * 0.016f))
                                }
                            }

                            // 10. 猫头（绕颈部枢纽轻歪，带三花双耳、弯月笑眼、粉腮红与胡须）
                            val neckPivot = Offset(0f, -s * 0.032f)
                            rotate(degrees = headTiltDeg, pivot = neckPivot) {
                                translate(top = -s * 0.168f) {
                                    drawPath(leftEarPath, color = orangePatch)
                                    drawPath(rightEarPath, color = brownPatch)
                                    translate(left = -s * 0.048f, top = -s * 0.052f) {
                                        drawPath(leftInnerEar, color = innerEarPink)
                                    }
                                    translate(left = s * 0.048f, top = -s * 0.052f) {
                                        drawPath(rightInnerEar, color = innerEarPink)
                                    }

                                    drawPath(headPath, brush = furBrush)
                                    clipPath(headPath) {
                                        // 脸颊下缘柔和弧形阴影
                                        drawOval(
                                            color = softShade.copy(alpha = 0.55f),
                                            topLeft = Offset(-s * 0.23f, s * 0.095f),
                                            size = Size(s * 0.46f, s * 0.10f),
                                        )
                                        drawOval(
                                            color = orangePatch,
                                            topLeft = Offset(-s * 0.255f, -s * 0.205f),
                                            size = Size(s * 0.215f, s * 0.165f),
                                        )
                                        drawOval(
                                            color = brownPatch,
                                            topLeft = Offset(s * 0.03f, -s * 0.205f),
                                            size = Size(s * 0.235f, s * 0.165f),
                                        )
                                    }
                                    drawPath(headPath, color = outlineColor, style = outlineStroke)

                                    // 腮红
                                    val blushAlpha = 0.34f + tapEnv * 0.26f
                                    drawOval(
                                        color = blushColor.copy(alpha = blushAlpha),
                                        topLeft = Offset(-s * 0.160f, s * 0.020f),
                                        size = Size(s * 0.072f, s * 0.044f),
                                    )
                                    drawOval(
                                        color = blushColor.copy(alpha = blushAlpha),
                                        topLeft = Offset(s * 0.088f, s * 0.020f),
                                        size = Size(s * 0.072f, s * 0.044f),
                                    )

                                    // 弯月笑眼（待机眨眼微动，点击更欢快上扬）
                                    val eyeLift = -tapEnv * s * 0.014f
                                    val eyeArcH = s * (0.046f * sampler.blinkOpenness + tapEnv * 0.014f)
                                    val eyeArcW = s * 0.072f
                                    drawArc(
                                        color = inkColor,
                                        startAngle = 200f,
                                        sweepAngle = 140f,
                                        useCenter = false,
                                        topLeft = Offset(-s * 0.116f - eyeArcW * 0.5f, -s * 0.018f + eyeLift),
                                        size = Size(eyeArcW, eyeArcH),
                                        style = eyeStroke,
                                    )
                                    drawArc(
                                        color = inkColor,
                                        startAngle = 200f,
                                        sweepAngle = 140f,
                                        useCenter = false,
                                        topLeft = Offset(s * 0.116f - eyeArcW * 0.5f, -s * 0.018f + eyeLift),
                                        size = Size(eyeArcW, eyeArcH),
                                        style = eyeStroke,
                                    )

                                    // 粉红小鼻 + ω 微笑嘴
                                    drawOval(
                                        color = innerEarPink,
                                        topLeft = Offset(-s * 0.018f, s * 0.016f),
                                        size = Size(s * 0.036f, s * 0.023f),
                                    )
                                    val mw = s * 0.048f
                                    val my = s * 0.030f
                                    drawArc(inkColor, 12f, 156f, false, Offset(-mw, my), Size(mw, mw * 0.72f), style = mouthStroke)
                                    drawArc(inkColor, 12f, 156f, false, Offset(0f, my), Size(mw, mw * 0.72f), style = mouthStroke)

                                    // 左右三根胡须
                                    val whiskerColor = inkColor.copy(alpha = 0.78f)
                                    drawLine(whiskerColor, Offset(-s * 0.135f, s * 0.024f), Offset(-s * 0.228f, s * 0.014f), whiskerStroke.width, StrokeCap.Round)
                                    drawLine(whiskerColor, Offset(-s * 0.138f, s * 0.045f), Offset(-s * 0.224f, s * 0.048f), whiskerStroke.width, StrokeCap.Round)
                                    drawLine(whiskerColor, Offset(-s * 0.132f, s * 0.066f), Offset(-s * 0.210f, s * 0.088f), whiskerStroke.width, StrokeCap.Round)
                                    drawLine(whiskerColor, Offset(s * 0.135f, s * 0.024f), Offset(s * 0.228f, s * 0.014f), whiskerStroke.width, StrokeCap.Round)
                                    drawLine(whiskerColor, Offset(s * 0.138f, s * 0.045f), Offset(s * 0.224f, s * 0.048f), whiskerStroke.width, StrokeCap.Round)
                                    drawLine(whiskerColor, Offset(s * 0.132f, s * 0.066f), Offset(s * 0.210f, s * 0.088f), whiskerStroke.width, StrokeCap.Round)
                                }
                            }
                        }
                    }
                }
            },
        )
    }
}

private fun DrawScope.drawBeckonPaw(
    shoulder: Offset,
    s: Float,
    furBrush: Brush,
    softShade: Color,
    outlineColor: Color,
    outlineStroke: Stroke,
    pawLineColor: Color,
    pawStroke: Stroke,
) {
    val armW = s * 0.098f
    val armH = s * 0.220f
    translate(left = shoulder.x, top = shoulder.y) {
        drawRoundRect(
            brush = furBrush,
            topLeft = Offset(-armW * 0.96f, -armH),
            size = Size(armW, armH + s * 0.045f),
            cornerRadius = CornerRadius(armW * 0.5f),
        )
        // 掌底浅阴影增加圆润厚度
        drawOval(
            color = softShade.copy(alpha = 0.65f),
            topLeft = Offset(-armW * 0.92f, -armH + s * 0.056f),
            size = Size(armW * 0.92f, s * 0.026f),
        )
        drawRoundRect(
            color = outlineColor,
            topLeft = Offset(-armW * 0.96f, -armH),
            size = Size(armW, armH + s * 0.045f),
            cornerRadius = CornerRadius(armW * 0.5f),
            style = outlineStroke,
        )
        val pawCenterX = -armW * 0.46f
        val pawTopY = -armH + s * 0.020f
        repeat(3) { i ->
            val dx = (i - 1) * s * 0.023f
            drawLine(
                color = pawLineColor,
                start = Offset(pawCenterX + dx, pawTopY),
                end = Offset(pawCenterX + dx, pawTopY + s * 0.034f),
                strokeWidth = pawStroke.width,
                cap = StrokeCap.Round,
            )
        }
    }
}

private fun DrawScope.drawCatFeet(
    s: Float,
    furBrush: Brush,
    outlineColor: Color,
    outlineStroke: Stroke,
    pawLineColor: Color,
    pawStroke: Stroke,
) {
    val footW = s * 0.130f
    val footH = s * 0.070f
    val footY = s * 0.244f
    listOf(-s * 0.135f, s * 0.135f).forEach { fx ->
        drawRoundRect(
            brush = furBrush,
            topLeft = Offset(fx - footW * 0.5f, footY),
            size = Size(footW, footH),
            cornerRadius = CornerRadius(footH * 0.5f),
        )
        drawRoundRect(
            color = outlineColor,
            topLeft = Offset(fx - footW * 0.5f, footY),
            size = Size(footW, footH),
            cornerRadius = CornerRadius(footH * 0.5f),
            style = outlineStroke,
        )
        repeat(3) { i ->
            val dx = (i - 1) * s * 0.027f
            drawLine(
                color = pawLineColor,
                start = Offset(fx + dx, footY + s * 0.030f),
                end = Offset(fx + dx, footY + footH - s * 0.008f),
                strokeWidth = pawStroke.width,
                cap = StrokeCap.Round,
            )
        }
    }
}

private fun DrawScope.drawCoinEmblem(s: Float, color: Color) {
    val stroke = Stroke(width = (s * 0.0095f).coerceAtLeast(1.9f), cap = StrokeCap.Round)
    val r = s * 0.034f
    val diamond = Path().apply {
        moveTo(0f, -r)
        lineTo(r, 0f)
        lineTo(0f, r)
        lineTo(-r, 0f)
        close()
    }
    drawPath(diamond, color = color, style = stroke)
    drawLine(color, Offset(-s * 0.038f, -s * 0.070f), Offset(s * 0.038f, -s * 0.070f), stroke.width, StrokeCap.Round)
    drawLine(color, Offset(-s * 0.038f, s * 0.070f), Offset(s * 0.038f, s * 0.070f), stroke.width, StrokeCap.Round)
}

private fun buildCatBodyPath(s: Float): Path = Path().apply {
    moveTo(-s * 0.172f, -s * 0.032f)
    cubicTo(-s * 0.245f, s * 0.06f, -s * 0.255f, s * 0.25f, -s * 0.165f, s * 0.302f)
    quadraticTo(0f, s * 0.324f, s * 0.165f, s * 0.302f)
    cubicTo(s * 0.255f, s * 0.25f, s * 0.245f, s * 0.06f, s * 0.172f, -s * 0.032f)
    close()
}

private fun buildCatHeadPath(s: Float): Path = Path().apply {
    addOval(Rect(-s * 0.225f, -s * 0.168f, s * 0.225f, s * 0.168f))
}

private fun buildEarPath(s: Float, isLeft: Boolean): Path = Path().apply {
    val sign = if (isLeft) -1f else 1f
    moveTo(sign * s * 0.056f, -s * 0.112f)
    quadraticTo(sign * s * 0.168f, -s * 0.270f, sign * s * 0.205f, -s * 0.244f)
    quadraticTo(sign * s * 0.230f, -s * 0.214f, sign * s * 0.198f, -s * 0.056f)
    close()
}
