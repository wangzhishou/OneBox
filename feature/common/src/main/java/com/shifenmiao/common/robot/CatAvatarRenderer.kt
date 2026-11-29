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

package com.shifenmiao.common.robot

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
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * 第二套原生 Canvas 可换肤角色：「星月小猫」助手。
 *
 * 复用同一套 [RobotMotion] / [RobotPose] 骨骼状态与 [RobotPalette] 深浅色语义色板，
 * 证明皮肤渲染器与拖拽物理、气泡插件、全局悬浮窗彻底解耦。
 */
object CatAvatarRenderer : AssistantAvatarRenderer {
    override val id: String = "onebox_cat_star"
    override val displayNameRes: Int = com.shifenmiao.core.R.string.avatar_name_cat

    @Composable
    override fun Render(
        motion: RobotMotion,
        modifier: Modifier,
        colorScheme: ColorScheme,
        poseModifier: ((RobotPose) -> RobotPose)?,
    ) {
        val poseSampler = rememberRobotPoseSampler(motion = motion, colorScheme = colorScheme)

        Box(
            modifier = modifier.drawWithCache {
                val s = min(size.width, size.height)
                val cx = size.width * 0.5f
                val cy = size.height * 0.54f
                val palette = resolveRobotPalette(colorScheme)

                val headBrush = Brush.linearGradient(
                    0.0f to palette.shellBase,
                    0.58f to palette.shellBase,
                    1.0f to palette.shellAccent,
                    start = Offset(-s * 0.25f, -s * 0.20f),
                    end = Offset(s * 0.25f, s * 0.20f),
                )
                val bodyBrush = Brush.linearGradient(
                    0.0f to palette.shellBase,
                    0.52f to palette.shellAccent,
                    1.0f to palette.shellBase,
                    start = Offset(-s * 0.16f, 0f),
                    end = Offset(s * 0.16f, s * 0.24f),
                )
                val pawBrush = Brush.linearGradient(
                    colors = listOf(palette.shellBase, palette.shellAccent),
                    start = Offset(0f, 0f),
                    end = Offset(0f, s * 0.14f),
                )

                val leftEarPath = buildCatEarPath(s, isLeft = true)
                val rightEarPath = buildCatEarPath(s, isLeft = false)
                val leftInnerEarPath = buildCatEarPath(s * 0.60f, isLeft = true)
                val rightInnerEarPath = buildCatEarPath(s * 0.60f, isLeft = false)
                val tailStroke = Stroke(width = s * 0.048f, cap = StrokeCap.Round)
                val whiskerStroke = Stroke(width = (s * 0.012f).coerceAtLeast(1.3f), cap = StrokeCap.Round)
                val eyeArcStroke = Stroke(width = s * 0.022f, cap = StrokeCap.Round)
                val darkRimStroke = Stroke(width = (s * 0.009f).coerceAtLeast(1f))
                val signalStroke = Stroke(width = s * 0.016f, cap = StrokeCap.Round)

                onDrawBehind {
                    val basePose = poseSampler.sample()
                    val pose = poseModifier?.invoke(basePose) ?: basePose
                    val rootX = s * pose.offsetXFraction
                    val rootY = s * pose.offsetYFraction
                    val hipPivot = Offset(cx, cy + s * 0.16f)

                    // 1. 底部投影
                    val shadowW = s * 0.28f * pose.shadowScale
                    val shadowH = s * 0.044f * pose.shadowScale
                    drawOval(
                        color = palette.shadowColor.copy(alpha = palette.shadowColor.alpha * pose.shadowScale),
                        topLeft = Offset(cx + rootX - shadowW * 0.5f, cy + s * 0.355f - shadowH * 0.5f),
                        size = Size(shadowW, shadowH),
                    )

                    translate(left = rootX, top = rootY) {
                        rotate(degrees = pose.bodyTiltDeg, pivot = hipPivot) {
                            // 2. 摇摆小尾巴
                            drawCatTail(
                                cx = cx,
                                cy = cy,
                                s = s,
                                phase = pose.sparklePhase,
                                color = palette.shellAccent,
                                stroke = tailStroke,
                            )

                            // 3. 走路时伸出的后爪
                            if (pose.legsBlend > 0.01f) {
                                val pawW = s * 0.068f
                                val pawH = s * (0.04f + 0.068f * pose.legsBlend)
                                val hipY = cy + s * 0.21f
                                drawCatFoot(cx - s * 0.065f, hipY - s * pose.leftLegLiftFraction, pawW, pawH, pose.leftLegAngleDeg, pose.legsBlend, pawBrush)
                                drawCatFoot(cx + s * 0.065f, hipY - s * pose.rightLegLiftFraction, pawW, pawH, pose.rightLegAngleDeg, pose.legsBlend, pawBrush)
                            }

                            // 4. 左前爪
                            drawCatArm(cx - s * 0.185f, cy + s * 0.095f, s, pose.leftArmAngleDeg, pawBrush)

                            // 5. 圆润身躯 + 浅色小肚皮
                            val bodyW = s * 0.30f
                            val bodyH = s * 0.24f
                            val bodyTop = cy + s * 0.045f
                            drawRoundRect(
                                brush = bodyBrush,
                                topLeft = Offset(cx - bodyW * 0.5f, bodyTop),
                                size = Size(bodyW, bodyH),
                                cornerRadius = CornerRadius(bodyW * 0.48f),
                            )
                            drawOval(
                                color = palette.shellBase.copy(alpha = 0.72f),
                                topLeft = Offset(cx - bodyW * 0.28f, bodyTop + bodyH * 0.26f),
                                size = Size(bodyW * 0.56f, bodyH * 0.56f),
                            )

                            // 6. 猫头（耳 + 脸 + 胡须 + 眼 + 鼻嘴 + 思考信号弧）
                            val headCenter = Offset(cx, cy - s * 0.115f)
                            rotate(degrees = pose.headTiltDeg, pivot = Offset(cx, bodyTop)) {
                                translate(left = headCenter.x, top = headCenter.y) {
                                    // 流式信号弧
                                    if (pose.signalAlpha > 0.02f) {
                                        repeat(2) { index ->
                                            val progress = (pose.signalWaveProgress + index * 0.5f) % 1f
                                            val r = s * (0.07f + 0.09f * progress)
                                            val alpha = (1f - progress) * 0.72f * pose.signalAlpha
                                            if (alpha > 0.02f) {
                                                drawArc(
                                                    color = palette.signalColor.copy(alpha = alpha),
                                                    startAngle = 225f,
                                                    sweepAngle = 90f,
                                                    useCenter = false,
                                                    topLeft = Offset(-r, -s * 0.24f - r),
                                                    size = Size(r * 2f, r * 2f),
                                                    style = signalStroke,
                                                )
                                            }
                                        }
                                    }

                                    // 双耳与内耳
                                    drawPath(leftEarPath, brush = headBrush)
                                    drawPath(rightEarPath, brush = headBrush)
                                    translate(left = -s * 0.058f, top = -s * 0.068f) {
                                        drawPath(leftInnerEarPath, color = palette.eyeStreaming.copy(alpha = 0.55f))
                                    }
                                    translate(left = s * 0.058f, top = -s * 0.068f) {
                                        drawPath(rightInnerEarPath, color = palette.eyeStreaming.copy(alpha = 0.55f))
                                    }

                                    // 圆润猫脸
                                    val headW = s * 0.48f
                                    val headH = s * 0.36f
                                    drawOval(
                                        brush = headBrush,
                                        topLeft = Offset(-headW * 0.5f, -headH * 0.5f),
                                        size = Size(headW, headH),
                                    )
                                    if (palette.isDark) {
                                        drawOval(
                                            color = palette.darkRimHighlight,
                                            topLeft = Offset(-headW * 0.5f, -headH * 0.5f),
                                            size = Size(headW, headH),
                                            style = darkRimStroke,
                                        )
                                    }

                                    // 腮红
                                    val blushColor = palette.eyeStreaming.copy(alpha = 0.30f)
                                    drawOval(
                                        color = blushColor,
                                        topLeft = Offset(-headW * 0.36f, headH * 0.07f),
                                        size = Size(s * 0.075f, s * 0.042f),
                                    )
                                    drawOval(
                                        color = blushColor,
                                        topLeft = Offset(headW * 0.36f - s * 0.075f, headH * 0.07f),
                                        size = Size(s * 0.075f, s * 0.042f),
                                    )

                                    // 眼睛（支持凝视、眨眼、开心笑眼 ^ ^、睡眠 u u）
                                    val lookX = headW * 0.45f * pose.eyeLookXFraction
                                    val lookY = headH * 0.40f * pose.eyeLookYFraction
                                    val leftEye = Offset(-headW * 0.21f + lookX, -headH * 0.03f + lookY)
                                    val rightEye = Offset(headW * 0.21f + lookX, -headH * 0.03f + lookY)
                                    val eyeInk = palette.visorBase
                                    val closedBlend = maxOf(pose.sleepEyeAlpha, pose.happyEyeAlpha)
                                    val openAlpha = (1f - closedBlend * 1.4f).coerceIn(0f, 1f)
                                    if (openAlpha > 0.01f) {
                                        val ew = s * 0.044f
                                        val eh = s * 0.068f * pose.eyeOpenness.coerceIn(0.14f, 1f)
                                        drawRoundRect(
                                            color = eyeInk.copy(alpha = openAlpha),
                                            topLeft = Offset(leftEye.x - ew * 0.5f, leftEye.y - eh * 0.5f),
                                            size = Size(ew, eh),
                                            cornerRadius = CornerRadius(ew * 0.5f),
                                        )
                                        drawRoundRect(
                                            color = eyeInk.copy(alpha = openAlpha),
                                            topLeft = Offset(rightEye.x - ew * 0.5f, rightEye.y - eh * 0.5f),
                                            size = Size(ew, eh),
                                            cornerRadius = CornerRadius(ew * 0.5f),
                                        )
                                        // 瞳孔高光小点
                                        if (pose.eyeOpenness > 0.5f) {
                                            val hlR = s * 0.011f
                                            drawCircle(Color.White.copy(alpha = 0.9f * openAlpha), hlR, Offset(leftEye.x - ew * 0.16f, leftEye.y - eh * 0.20f))
                                            drawCircle(Color.White.copy(alpha = 0.9f * openAlpha), hlR, Offset(rightEye.x - ew * 0.16f, rightEye.y - eh * 0.20f))
                                        }
                                    }
                                    if (pose.happyEyeAlpha > 0.05f) {
                                        val aw = s * 0.068f
                                        val ah = s * 0.044f
                                        val c = eyeInk.copy(alpha = pose.happyEyeAlpha)
                                        drawArc(c, 195f, 150f, false, Offset(leftEye.x - aw * 0.5f, leftEye.y - ah * 0.35f), Size(aw, ah), style = eyeArcStroke)
                                        drawArc(c, 195f, 150f, false, Offset(rightEye.x - aw * 0.5f, rightEye.y - ah * 0.35f), Size(aw, ah), style = eyeArcStroke)
                                    }
                                    if (pose.sleepEyeAlpha > 0.05f) {
                                        val aw = s * 0.068f
                                        val ah = s * 0.042f
                                        val c = eyeInk.copy(alpha = pose.sleepEyeAlpha * 0.7f)
                                        drawArc(c, 15f, 150f, false, Offset(leftEye.x - aw * 0.5f, leftEye.y - ah * 0.35f), Size(aw, ah), style = eyeArcStroke)
                                        drawArc(c, 15f, 150f, false, Offset(rightEye.x - aw * 0.5f, rightEye.y - ah * 0.35f), Size(aw, ah), style = eyeArcStroke)
                                    }

                                    // 小鼻子与可爱 ω 嘴
                                    drawOval(
                                        color = palette.eyeStreaming.copy(alpha = 0.85f),
                                        topLeft = Offset(-s * 0.016f, headH * 0.08f),
                                        size = Size(s * 0.032f, s * 0.022f),
                                    )
                                    val mouthY = headH * 0.14f
                                    val mw = s * 0.036f
                                    drawArc(eyeInk.copy(alpha = 0.72f), 10f, 160f, false, Offset(-mw, mouthY), Size(mw, mw * 0.75f), style = whiskerStroke)
                                    drawArc(eyeInk.copy(alpha = 0.72f), 10f, 160f, false, Offset(0f, mouthY), Size(mw, mw * 0.75f), style = whiskerStroke)

                                    // 左右小胡须
                                    val wColor = eyeInk.copy(alpha = 0.32f)
                                    drawLine(wColor, Offset(-headW * 0.42f, headH * 0.02f), Offset(-headW * 0.56f, -headH * 0.02f), whiskerStroke.width, StrokeCap.Round)
                                    drawLine(wColor, Offset(-headW * 0.42f, headH * 0.12f), Offset(-headW * 0.55f, headH * 0.16f), whiskerStroke.width, StrokeCap.Round)
                                    drawLine(wColor, Offset(headW * 0.42f, headH * 0.02f), Offset(headW * 0.56f, -headH * 0.02f), whiskerStroke.width, StrokeCap.Round)
                                    drawLine(wColor, Offset(headW * 0.42f, headH * 0.12f), Offset(headW * 0.55f, headH * 0.16f), whiskerStroke.width, StrokeCap.Round)
                                }
                            }

                            // 7. 右前爪（招财猫式微扬在脸侧）
                            drawCatArm(cx + s * 0.185f, cy + s * 0.095f, s, pose.rightArmAngleDeg, pawBrush)
                        }
                    }
                }
            },
        )
    }
}

private fun DrawScope.drawCatTail(
    cx: Float,
    cy: Float,
    s: Float,
    phase: Float,
    color: Color,
    stroke: Stroke,
) {
    val sway = sin(phase * 1.8f) * s * 0.055f
    val path = Path().apply {
        moveTo(cx + s * 0.11f, cy + s * 0.22f)
        cubicTo(
            cx + s * 0.28f,
            cy + s * 0.22f,
            cx + s * 0.33f + sway,
            cy + s * 0.06f,
            cx + s * 0.26f + sway,
            cy - s * 0.02f,
        )
    }
    drawPath(path = path, color = color, style = stroke)
}

private fun DrawScope.drawCatArm(
    shoulderX: Float,
    shoulderY: Float,
    s: Float,
    angleDeg: Float,
    brush: Brush,
) {
    val armW = s * 0.068f
    val armH = s * 0.155f
    translate(left = shoulderX, top = shoulderY) {
        rotate(degrees = angleDeg, pivot = Offset.Zero) {
            drawRoundRect(
                brush = brush,
                topLeft = Offset(-armW * 0.5f, -armW * 0.2f),
                size = Size(armW, armH),
                cornerRadius = CornerRadius(armW * 0.5f),
            )
        }
    }
}

private fun DrawScope.drawCatFoot(
    hipX: Float,
    hipY: Float,
    w: Float,
    h: Float,
    angleDeg: Float,
    alpha: Float,
    brush: Brush,
) {
    translate(left = hipX, top = hipY) {
        rotate(degrees = angleDeg, pivot = Offset.Zero) {
            drawRoundRect(
                brush = brush,
                topLeft = Offset(-w * 0.5f, 0f),
                size = Size(w, h),
                cornerRadius = CornerRadius(w * 0.5f),
                alpha = alpha,
            )
        }
    }
}

private fun buildCatEarPath(s: Float, isLeft: Boolean): Path = Path().apply {
    val sign = if (isLeft) -1f else 1f
    moveTo(sign * s * 0.055f, -s * 0.135f)
    quadraticTo(sign * s * 0.165f, -s * 0.275f, sign * s * 0.205f, -s * 0.255f)
    quadraticTo(sign * s * 0.235f, -s * 0.235f, sign * s * 0.205f, -s * 0.075f)
    close()
}
