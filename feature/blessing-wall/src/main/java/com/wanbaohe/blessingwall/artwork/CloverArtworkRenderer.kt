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
 * 原生 Canvas 自绘「四叶草」原型：
 * - 造型：4 片独立心形嫩绿叶片（带渐层、柔和边线、叶脉、晶莹高光弧）+ 弧形叶柄 + 中心萌系笑脸 + 四角星芒。
 * - 交互：待机随风轻柔摇曳与眨眼；点击时 4 片叶子按相位依次波浪弹跳绽放、开心笑眼、周围金色星芒旋转闪耀。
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
        val sampler = rememberBlessingMotionSampler(
            interactionTrigger = interactionTrigger,
            interactive = interactive,
            idleDurationMs = 3600,
            tapDurationMs = 680,
        )

        Box(
            modifier = modifier.drawWithCache {
                val s = min(size.width * 1.04f, size.height * 0.64f)
                val cx = size.width * 0.50f
                val cy = size.height * 0.39f
                val isDark = colorScheme.surface.luminance() < 0.5f

                val ambientGlowBrush = Brush.radialGradient(
                    colors = listOf(
                        if (isDark) Color(0xFF7BC845).copy(alpha = 0.18f) else Color(0xFFB7E87A).copy(alpha = 0.25f),
                        Color.Transparent,
                    ),
                    center = Offset(cx, cy),
                    radius = maxOf(size.width, size.height) * 0.55f,
                )

                val leafBrush = Brush.radialGradient(
                    colors = listOf(Color(0xFFA6DC68), Color(0xFF83C548), Color(0xFF66AC34)),
                    center = Offset(0f, -s * 0.14f),
                    radius = s * 0.25f,
                )
                val leafStrokeColor = Color(0xFF539627)
                val veinColor = Color(0xFFC8EC98).copy(alpha = 0.78f)
                val highlightColor = Color(0xFFDDF7B8).copy(alpha = 0.72f)
                val stemColor = Color(0xFF62A832)
                val eyeInk = Color(0xFF33261E)
                val blushColor = Color(0xFFF39382)
                val sparkleGold = Color(0xFFF9C846)
                val dotGreen = Color(0xFFA3D265)
                val shadowColor = if (isDark) {
                    Color.Black.copy(alpha = 0.36f)
                } else {
                    Color(0xFF6B9E38).copy(alpha = 0.16f)
                }

                val leafPath = buildHeartLeafPath(s)
                val veinPath = buildLeafVeinPath(s)
                val leafBorder = Stroke(width = (s * 0.011f).coerceAtLeast(2f))
                val veinStroke = Stroke(width = (s * 0.008f).coerceAtLeast(1.6f), cap = StrokeCap.Round)
                val stemStroke = Stroke(width = (s * 0.022f).coerceAtLeast(4f), cap = StrokeCap.Round)
                val faceStroke = Stroke(width = (s * 0.011f).coerceAtLeast(2f), cap = StrokeCap.Round)
                val sparklePath = buildFourPointStarPath(s * 0.044f)

                onDrawBehind {
                    val idle = sampler.idlePhase
                    val tap = sampler.tapProgress
                    val tapEnvelope = if (tap > 0f) sin(tap * PI).toFloat() else 0f

                    // 整株四叶草绕底部叶柄微幅摇曳
                    val stemBase = Offset(cx - s * 0.03f, cy + s * 0.31f)
                    val swayDeg = sin(idle) * 3.8f +
                        if (tap > 0f) sin(tap * PI * 2.0).toFloat() * 5.5f * tapEnvelope else 0f

                    // 0. 全屏柔和嫩绿氛围光晕
                    drawRect(brush = ambientGlowBrush, alpha = 0.85f + 0.15f * sin(idle))

                    // 1. 底部投影
                    drawOval(
                        color = shadowColor,
                        topLeft = Offset(cx - s * 0.18f, cy + s * 0.335f),
                        size = Size(s * 0.34f, s * 0.052f),
                    )

                    // 2. 周围呼吸小光点与金色四角星芒
                    val starTwinkle = 0.65f + 0.35f * sin(idle * 1.5f)
                    val starScale = (0.85f + 0.15f * starTwinkle) + tapEnvelope * 0.45f
                    val starRot = tap * 90f
                    translate(left = cx + s * 0.22f, top = cy + s * 0.25f) {
                        rotate(degrees = starRot, pivot = Offset.Zero) {
                            scale(scale = starScale, pivot = Offset.Zero) {
                                drawPath(sparklePath, color = sparkleGold.copy(alpha = 0.85f + tapEnvelope * 0.15f))
                            }
                        }
                    }
                    drawCircle(
                        color = dotGreen.copy(alpha = 0.55f + 0.35f * sin(idle)),
                        radius = s * 0.011f,
                        center = Offset(cx + s * 0.07f, cy - s * 0.31f),
                    )
                    drawCircle(
                        color = dotGreen.copy(alpha = 0.50f + 0.35f * cos(idle * 1.3f)),
                        radius = s * 0.010f,
                        center = Offset(cx + s * 0.33f, cy - s * 0.12f),
                    )
                    drawCircle(
                        color = dotGreen.copy(alpha = 0.55f + 0.35f * sin(idle + 1.1f)),
                        radius = s * 0.013f,
                        center = Offset(cx + s * 0.29f, cy + s * 0.19f),
                    )

                    rotate(degrees = swayDeg, pivot = stemBase) {
                        // 3. 弧形叶柄
                        val stemPath = Path().apply {
                            moveTo(cx, cy + s * 0.02f)
                            quadraticTo(cx + s * 0.02f, cy + s * 0.19f, cx - s * 0.06f, cy + s * 0.32f)
                        }
                        drawPath(stemPath, color = stemColor, style = stemStroke)

                        // 4. 四片心形叶子（顺时针分别位于 0°、90°、180°、270°，点击时按相位逐片弹跳绽放）
                        val leafAngles = floatArrayOf(0f, 90f, 180f, 270f)
                        translate(left = cx, top = cy) {
                            leafAngles.forEachIndexed { index, baseAngle ->
                                val phase = if (tap > 0f) {
                                    ((tap * 1.45f) - index * 0.12f).coerceIn(0f, 1f)
                                } else {
                                    0f
                                }
                                val leafPop = sin(phase * PI).toFloat()
                                val leafScale = 1f + leafPop * 0.13f + sin(idle + index * 0.9f) * 0.014f
                                val leafTwist = leafPop * 6f

                                rotate(degrees = baseAngle + leafTwist, pivot = Offset.Zero) {
                                    scale(scale = leafScale, pivot = Offset.Zero) {
                                        drawPath(leafPath, brush = leafBrush)
                                        drawPath(leafPath, color = leafStrokeColor, style = leafBorder)
                                        drawPath(veinPath, color = veinColor, style = veinStroke)
                                        // 叶片外缘晶莹小高光点
                                        drawOval(
                                            color = highlightColor,
                                            topLeft = Offset(-s * 0.095f, -s * 0.215f),
                                            size = Size(s * 0.028f, s * 0.050f),
                                        )
                                    }
                                }
                            }

                            // 5. 中心萌系小脸（待机眨眼，点击切换开心笑眼 ^ ^）
                            drawCloverFace(
                                s = s,
                                eyeOpenness = sampler.blinkOpenness,
                                happyBlend = tapEnvelope,
                                eyeInk = eyeInk,
                                blushColor = blushColor,
                                faceStroke = faceStroke,
                            )
                        }
                    }
                }
            },
        )
    }
}

private fun DrawScope.drawCloverFace(
    s: Float,
    eyeOpenness: Float,
    happyBlend: Float,
    eyeInk: Color,
    blushColor: Color,
    faceStroke: Stroke,
) {
    val eyeX = s * 0.072f
    val eyeY = -s * 0.008f

    // 粉色腮红
    val blushAlpha = 0.62f + happyBlend * 0.28f
    drawOval(
        color = blushColor.copy(alpha = blushAlpha),
        topLeft = Offset(-eyeX - s * 0.036f, eyeY + s * 0.026f),
        size = Size(s * 0.044f, s * 0.024f),
    )
    drawOval(
        color = blushColor.copy(alpha = blushAlpha),
        topLeft = Offset(eyeX - s * 0.008f, eyeY + s * 0.026f),
        size = Size(s * 0.044f, s * 0.024f),
    )

    if (happyBlend > 0.35f) {
        // 开心弯弯笑眼
        val arcW = s * 0.046f
        val arcH = s * 0.032f
        val alpha = ((happyBlend - 0.35f) / 0.65f).coerceIn(0f, 1f)
        drawArc(
            color = eyeInk.copy(alpha = alpha),
            startAngle = 195f,
            sweepAngle = 150f,
            useCenter = false,
            topLeft = Offset(-eyeX - arcW * 0.5f, eyeY - arcH * 0.45f),
            size = Size(arcW, arcH),
            style = faceStroke,
        )
        drawArc(
            color = eyeInk.copy(alpha = alpha),
            startAngle = 195f,
            sweepAngle = 150f,
            useCenter = false,
            topLeft = Offset(eyeX - arcW * 0.5f, eyeY - arcH * 0.45f),
            size = Size(arcW, arcH),
            style = faceStroke,
        )
    } else {
        // 水灵圆眼 + 双高光点
        val rX = s * 0.024f
        val rY = s * 0.024f * eyeOpenness.coerceIn(0.15f, 1f)
        listOf(-eyeX, eyeX).forEach { ex ->
            drawOval(
                color = eyeInk,
                topLeft = Offset(ex - rX, eyeY - rY),
                size = Size(rX * 2f, rY * 2f),
            )
            if (eyeOpenness > 0.5f) {
                drawCircle(Color.White, radius = s * 0.0085f, center = Offset(ex - s * 0.007f, eyeY - s * 0.008f))
                drawCircle(Color.White.copy(alpha = 0.85f), radius = s * 0.0042f, center = Offset(ex + s * 0.007f, eyeY + s * 0.006f))
            }
        }
    }

    // 微笑小嘴
    val mouthW = s * 0.044f
    val mouthH = s * (0.030f + happyBlend * 0.010f)
    drawArc(
        color = eyeInk,
        startAngle = 18f,
        sweepAngle = 144f,
        useCenter = false,
        topLeft = Offset(-mouthW * 0.5f, eyeY + s * 0.002f),
        size = Size(mouthW, mouthH),
        style = faceStroke,
    )
}

/** 单片心形四叶草叶（叶尖位于局部原点 (0,0)，向上展开） */
private fun buildHeartLeafPath(s: Float): Path = Path().apply {
    moveTo(0f, 0f)
    cubicTo(-s * 0.14f, -s * 0.06f, -s * 0.19f, -s * 0.22f, -s * 0.085f, -s * 0.265f)
    cubicTo(-s * 0.035f, -s * 0.285f, -s * 0.005f, -s * 0.245f, 0f, -s * 0.215f)
    cubicTo(s * 0.005f, -s * 0.245f, s * 0.035f, -s * 0.285f, s * 0.085f, -s * 0.265f)
    cubicTo(s * 0.19f, -s * 0.22f, s * 0.14f, -s * 0.06f, 0f, 0f)
    close()
}

private fun buildLeafVeinPath(s: Float): Path = Path().apply {
    moveTo(0f, -s * 0.025f)
    lineTo(0f, -s * 0.175f)
    moveTo(0f, -s * 0.105f)
    lineTo(-s * 0.048f, -s * 0.155f)
    moveTo(0f, -s * 0.105f)
    lineTo(s * 0.048f, -s * 0.155f)
}

private fun buildFourPointStarPath(r: Float): Path = Path().apply {
    val inner = r * 0.28f
    moveTo(0f, -r)
    quadraticTo(inner * 0.4f, -inner * 0.4f, r, 0f)
    quadraticTo(inner * 0.4f, inner * 0.4f, 0f, r)
    quadraticTo(-inner * 0.4f, inner * 0.4f, -r, 0f)
    quadraticTo(-inner * 0.4f, -inner * 0.4f, 0f, -r)
    close()
}
