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
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * 可复用的模块化原生 Canvas 机器人组件（深浅色自适应无硬描边柔和 3D 渐变风格）。
 *
 * - 常规场景：传入 [motion]（`Idle` / `Streaming` / `Sleeping` / `Walking` / `Waving`）自动驱动骨骼动画。
 * - 高级程序化控制：传入 [poseModifier]，可在每帧绘制前覆写任意肢体角度（如单独抬左臂、迈右腿、眼球追踪）。
 */
@Composable
fun ModularRobotCanvas(
    motion: RobotMotion,
    modifier: Modifier = Modifier,
    colorScheme: ColorScheme = MaterialTheme.colorScheme,
    poseModifier: ((RobotPose) -> RobotPose)? = null,
) {
    val poseSampler = rememberRobotPoseSampler(motion = motion, colorScheme = colorScheme)

    Box(
        modifier = modifier.drawWithCache {
            val cache = createRobotDrawCache(size = size, colorScheme = colorScheme)

            onDrawBehind {
                val basePose = poseSampler.sample()
                val pose = poseModifier?.invoke(basePose) ?: basePose
                drawModularRobot(cache = cache, pose = pose)
            }
        },
    )
}

/** 预缓存的机器人几何路径与渐变画刷（仅在尺寸或主题变化时重建，每帧零分配） */
internal class RobotDrawCache(
    val s: Float,
    val cx: Float,
    val cy: Float,
    val palette: RobotPalette,
    val headPath: Path,
    val visorPath: Path,
    val visorHighlightPath: Path,
    val torsoPath: Path,
    val armPath: Path,
    val largeGearPath: Path,
    val smallGearPath: Path,
    val headBrush: Brush,
    val bodyBrush: Brush,
    val armBrush: Brush,
    val legBrush: Brush,
    val darkRimStroke: Stroke,
    val signalStroke: Stroke,
    val ringStroke: Stroke,
    val sparkleStroke: Stroke,
    val sleepEyeStroke: Stroke,
)

internal fun createRobotDrawCache(
    size: Size,
    colorScheme: ColorScheme,
): RobotDrawCache {
    val s = min(size.width, size.height)
    val cx = size.width * 0.5f
    val cy = size.height * 0.52f
    val palette = resolveRobotPalette(colorScheme)

    // 1. 半球穹顶式头盔路径（以头部中心为局部原点，便于随颈关节旋转）
    val headW = s * 0.53f
    val headH = s * 0.36f
    val headPath = buildDomeHeadPath(headW, headH)

    // 2. 护目屏路径与右半区弧形斜切玻璃反光路径（相对于头部中心）
    val visorW = headW * 0.78f
    val visorH = headH * 0.55f
    val visorTop = -visorH * 0.36f
    val visorRect = Rect(
        left = -visorW * 0.5f,
        top = visorTop,
        right = visorW * 0.5f,
        bottom = visorTop + visorH,
    )
    val visorPath = Path().apply {
        addRoundRect(RoundRect(visorRect, CornerRadius(visorH * 0.44f)))
    }
    val visorHighlightPath = Path().apply {
        moveTo(visorRect.left + visorW * 0.54f, visorRect.top - 2f)
        lineTo(visorRect.right + 2f, visorRect.top - 2f)
        lineTo(visorRect.right + 2f, visorRect.bottom + 2f)
        lineTo(visorRect.left + visorW * 0.36f, visorRect.bottom + 2f)
        quadraticTo(
            visorRect.left + visorW * 0.52f,
            visorRect.center.y,
            visorRect.left + visorW * 0.54f,
            visorRect.top - 2f,
        )
        close()
    }

    // 3. 倒蛋/杯形柔和躯干路径（以躯干顶部中心为原点）
    val bodyW = s * 0.305f
    val bodyH = s * 0.255f
    val torsoPath = buildCupTorsoPath(bodyW, bodyH)

    // 4. 流线型羽翼/水滴手臂路径（以肩关节为原点，自然垂向下方）
    val armW = s * 0.072f
    val armH = s * 0.195f
    val armPath = buildStreamlinedArmPath(armW, armH)

    // 5. 原版比例的小巧轻盈双齿轮
    val largeGearPath = buildGearPath(
        teeth = 8,
        outerRadius = s * 0.044f,
        innerRadius = s * 0.032f,
        holeRadius = s * 0.015f,
    )
    val smallGearPath = buildGearPath(
        teeth = 6,
        outerRadius = s * 0.030f,
        innerRadius = s * 0.022f,
        holeRadius = s * 0.010f,
    )

    // 6. 深浅色自适应无硬描边 3D 主题渐变
    val headBrush = Brush.linearGradient(
        0.0f to palette.shellBase,
        0.55f to palette.shellBase,
        1.0f to palette.shellAccent,
        start = Offset(-headW * 0.5f, -headH * 0.35f),
        end = Offset(headW * 0.5f, headH * 0.35f),
    )
    val bodyBrush = Brush.linearGradient(
        0.0f to palette.shellBase,
        0.52f to palette.shellAccent,
        1.0f to palette.shellBase,
        start = Offset(-bodyW * 0.5f, bodyH * 0.5f),
        end = Offset(bodyW * 0.5f, bodyH * 0.5f),
    )
    val armBrush = Brush.linearGradient(
        0.0f to palette.shellBase,
        0.58f to palette.shellBase,
        1.0f to palette.shellAccent,
        start = Offset(-armW * 0.5f, 0f),
        end = Offset(armW * 0.5f, armH),
    )
    val legBrush = Brush.linearGradient(
        colors = listOf(palette.shellBase, palette.shellAccent),
        start = Offset(0f, 0f),
        end = Offset(0f, s * 0.12f),
    )

    return RobotDrawCache(
        s = s,
        cx = cx,
        cy = cy,
        palette = palette,
        headPath = headPath,
        visorPath = visorPath,
        visorHighlightPath = visorHighlightPath,
        torsoPath = torsoPath,
        armPath = armPath,
        largeGearPath = largeGearPath,
        smallGearPath = smallGearPath,
        headBrush = headBrush,
        bodyBrush = bodyBrush,
        armBrush = armBrush,
        legBrush = legBrush,
        darkRimStroke = Stroke(width = (s * 0.009f).coerceAtLeast(1f)),
        signalStroke = Stroke(width = s * 0.016f, cap = StrokeCap.Round),
        ringStroke = Stroke(width = (s * 0.011f).coerceAtLeast(1.2f)),
        sparkleStroke = Stroke(width = (s * 0.011f).coerceAtLeast(1.2f), cap = StrokeCap.Round),
        sleepEyeStroke = Stroke(width = s * 0.022f, cap = StrokeCap.Round),
    )
}

/** 按层级顺序组装绘制各个独立身体部件 */
internal fun DrawScope.drawModularRobot(
    cache: RobotDrawCache,
    pose: RobotPose,
) {
    // 1. 底部悬浮投影（留出原版同款轻盈悬浮间距）
    drawRobotShadow(cache = cache, pose = pose)

    // 2. 周围轻盈装饰（左上/右下小齿轮 + 微小星光与空心环）
    drawRobotAmbientDecor(cache = cache, pose = pose)

    // 3. 机器人主体骨骼树（根节点位移 + 整体前倾）
    val rootOffsetX = cache.s * pose.offsetXFraction
    val rootOffsetY = cache.s * pose.offsetYFraction
    val hipPivot = Offset(cache.cx, cache.cy + cache.s * 0.18f)

    translate(left = rootOffsetX, top = rootOffsetY) {
        rotate(degrees = pose.bodyTiltDeg, pivot = hipPivot) {
            // 3.1 下肢模块（悬浮态隐藏，Walking/拖动时平滑展开双腿）
            drawRobotLegs(cache = cache, pose = pose)

            // 3.2 左臂模块（绕左肩关节旋转）
            drawRobotArm(cache = cache, isLeft = true, angleDeg = pose.leftArmAngleDeg)

            // 3.3 身体躯干模块（杯形躯干 + 顶部凹陷椭圆领口）
            drawRobotTorso(cache = cache)

            // 3.4 头部模块（耳麦 + 穹顶头盔 + 双色斜切护目屏 + 细胶囊双眼 + 流式信号弧）
            drawRobotHead(cache = cache, pose = pose)

            // 3.5 右臂模块（画在头部前层，贴近原版右臂微扬轻贴脸颊的层次感）
            drawRobotArm(cache = cache, isLeft = false, angleDeg = pose.rightArmAngleDeg)
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 独立部件 1：底部悬浮投影
// ─────────────────────────────────────────────────────────────────────────────

internal fun DrawScope.drawRobotShadow(
    cache: RobotDrawCache,
    pose: RobotPose,
) {
    val s = cache.s
    val factor = pose.shadowScale
    val shadowW = s * 0.27f * factor
    val shadowH = s * 0.044f * factor
    drawOval(
        color = cache.palette.shadowColor.copy(alpha = cache.palette.shadowColor.alpha * factor),
        topLeft = Offset(
            x = cache.cx + s * pose.offsetXFraction - shadowW * 0.5f,
            y = cache.cy + s * 0.365f - shadowH * 0.5f,
        ),
        size = Size(shadowW, shadowH),
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// 独立部件 2：周围轻盈装饰（小齿轮 + 星光 + 小空心圆环，还原原版氛围）
// ─────────────────────────────────────────────────────────────────────────────

internal fun DrawScope.drawRobotAmbientDecor(
    cache: RobotDrawCache,
    pose: RobotPose,
) {
    if (pose.decorAlpha <= 0.01f) return
    val s = cache.s
    val tint = cache.palette.decorColor
    val twinkleA = 0.55f + 0.45f * sin(pose.sparklePhase)
    val twinkleB = 0.55f + 0.45f * cos(pose.sparklePhase * 1.3f)

    // 左上小齿轮
    translate(left = cache.cx - s * 0.31f, top = cache.cy - s * 0.32f) {
        rotate(degrees = pose.largeGearDeg, pivot = Offset.Zero) {
            drawPath(cache.largeGearPath, color = tint.copy(alpha = pose.decorAlpha * 0.92f))
        }
    }

    // 右中偏下小齿轮
    translate(left = cache.cx + s * 0.39f, top = cache.cy - s * 0.01f) {
        rotate(degrees = pose.smallGearDeg, pivot = Offset.Zero) {
            drawPath(cache.smallGearPath, color = tint.copy(alpha = pose.decorAlpha * 0.85f))
        }
    }

    // 左侧小空心圆环
    drawCircle(
        color = tint.copy(alpha = pose.decorAlpha * 0.85f * twinkleA),
        radius = s * 0.018f,
        center = Offset(cache.cx - s * 0.385f, cache.cy - s * 0.11f),
        style = cache.ringStroke,
    )

    // 四角微星光（左上、左下、右下）
    drawTinySparkle(
        center = Offset(cache.cx - s * 0.28f, cache.cy - s * 0.19f),
        radius = s * 0.016f,
        color = tint.copy(alpha = pose.decorAlpha * 0.8f * twinkleB),
        stroke = cache.sparkleStroke,
    )
    drawTinySparkle(
        center = Offset(cache.cx - s * 0.35f, cache.cy + s * 0.07f),
        radius = s * 0.014f,
        color = tint.copy(alpha = pose.decorAlpha * 0.72f * twinkleA),
        stroke = cache.sparkleStroke,
    )
    drawTinySparkle(
        center = Offset(cache.cx + s * 0.32f, cache.cy + s * 0.17f),
        radius = s * 0.016f,
        color = tint.copy(alpha = pose.decorAlpha * 0.78f * twinkleB),
        stroke = cache.sparkleStroke,
    )
}

private fun DrawScope.drawTinySparkle(
    center: Offset,
    radius: Float,
    color: Color,
    stroke: Stroke,
) {
    drawLine(
        color = color,
        start = Offset(center.x - radius, center.y),
        end = Offset(center.x + radius, center.y),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = color,
        start = Offset(center.x, center.y - radius),
        end = Offset(center.x, center.y + radius),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round,
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// 独立部件 3：下肢（悬浮态隐藏，Walking/拖动时从躯干底部平滑展开双腿）
// ─────────────────────────────────────────────────────────────────────────────

internal fun DrawScope.drawRobotLegs(
    cache: RobotDrawCache,
    pose: RobotPose,
) {
    val legsBlend = pose.legsBlend.coerceIn(0f, 1f)
    if (legsBlend <= 0.01f) return

    val s = cache.s
    val legW = s * 0.070f
    val legH = s * (0.045f + 0.075f * legsBlend)
    val hipY = cache.cy + s * 0.225f
    val hipSpacing = s * 0.068f

    drawSingleLeg(
        cache = cache,
        hipX = cache.cx - hipSpacing,
        hipY = hipY - s * pose.leftLegLiftFraction,
        legW = legW,
        legH = legH,
        angleDeg = pose.leftLegAngleDeg,
        alpha = legsBlend,
    )
    drawSingleLeg(
        cache = cache,
        hipX = cache.cx + hipSpacing,
        hipY = hipY - s * pose.rightLegLiftFraction,
        legW = legW,
        legH = legH,
        angleDeg = pose.rightLegAngleDeg,
        alpha = legsBlend,
    )
}

private fun DrawScope.drawSingleLeg(
    cache: RobotDrawCache,
    hipX: Float,
    hipY: Float,
    legW: Float,
    legH: Float,
    angleDeg: Float,
    alpha: Float,
) {
    translate(left = hipX, top = hipY) {
        rotate(degrees = angleDeg, pivot = Offset.Zero) {
            drawRoundRect(
                brush = cache.legBrush,
                topLeft = Offset(-legW * 0.5f, 0f),
                size = Size(legW, legH),
                cornerRadius = CornerRadius(legW * 0.5f),
                alpha = alpha,
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 独立部件 4：手臂（左右复用，绕肩关节旋转，无描边流线型造型）
// ─────────────────────────────────────────────────────────────────────────────

internal fun DrawScope.drawRobotArm(
    cache: RobotDrawCache,
    isLeft: Boolean,
    angleDeg: Float,
) {
    val s = cache.s
    val shoulderX = if (isLeft) cache.cx - s * 0.215f else cache.cx + s * 0.215f
    val shoulderY = cache.cy + s * 0.095f

    translate(left = shoulderX, top = shoulderY) {
        rotate(degrees = angleDeg, pivot = Offset.Zero) {
            drawPath(
                path = cache.armPath,
                brush = cache.armBrush,
            )
            if (cache.palette.isDark) {
                drawPath(
                    path = cache.armPath,
                    color = cache.palette.darkRimHighlight,
                    style = cache.darkRimStroke,
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 独立部件 5：身体躯干（杯形柔和躯干 + 顶部凹陷椭圆领口）
// ─────────────────────────────────────────────────────────────────────────────

internal fun DrawScope.drawRobotTorso(
    cache: RobotDrawCache,
) {
    val s = cache.s
    val bodyTopY = cache.cy + s * 0.052f

    translate(left = cache.cx, top = bodyTopY) {
        drawPath(
            path = cache.torsoPath,
            brush = cache.bodyBrush,
        )
        if (cache.palette.isDark) {
            drawPath(
                path = cache.torsoPath,
                color = cache.palette.darkRimHighlight,
                style = cache.darkRimStroke,
            )
        }

        // 顶部凹陷椭圆领口
        val collarW = s * 0.215f
        val collarH = s * 0.054f
        drawOval(
            color = cache.palette.collarColor,
            topLeft = Offset(-collarW * 0.5f, -collarH * 0.35f),
            size = Size(collarW, collarH),
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 独立部件 6：头部（耳麦 + 穹顶头盔 + 双色斜切护目屏 + 细胶囊双眼 + 流式信号弧）
// ─────────────────────────────────────────────────────────────────────────────

internal fun DrawScope.drawRobotHead(
    cache: RobotDrawCache,
    pose: RobotPose,
) {
    val s = cache.s
    val neckPivot = Offset(cache.cx, cache.cy + s * 0.045f)
    val headCenter = Offset(cache.cx, cache.cy - s * 0.135f)
    val headW = s * 0.53f
    val headH = s * 0.36f

    rotate(degrees = pose.headTiltDeg, pivot = neckPivot) {
        translate(left = headCenter.x, top = headCenter.y) {
            // 流式输出时在头顶上方扩散柔和双环信号弧
            if (pose.signalAlpha > 0.02f) {
                drawHeadSignalArcs(cache = cache, headH = headH, pose = pose)
            }

            // 左右柔和半椭圆耳麦
            drawRobotEars(cache = cache, headW = headW, headH = headH)

            // 半球穹顶头盔外壳（深色模式附加极细微边缘反光提亮轮廓）
            drawPath(
                path = cache.headPath,
                brush = cache.headBrush,
            )
            if (cache.palette.isDark) {
                drawPath(
                    path = cache.headPath,
                    color = cache.palette.darkRimHighlight,
                    style = cache.darkRimStroke,
                )
            }

            // 护目屏（深黑玻璃底 + 右半区弧形斜切反光）
            drawRobotVisor(cache = cache)

            // 双眼（修长竖直胶囊眼 / 流式发光 / 睡眠闭眼弧线）
            drawRobotEyes(cache = cache, headW = headW, headH = headH, pose = pose)
        }
    }
}

private fun DrawScope.drawHeadSignalArcs(
    cache: RobotDrawCache,
    headH: Float,
    pose: RobotPose,
) {
    val s = cache.s
    val originY = -headH * 0.54f
    repeat(2) { index ->
        val progress = (pose.signalWaveProgress + index * 0.5f) % 1f
        val r = s * (0.06f + 0.09f * progress)
        val alpha = (1f - progress) * 0.72f * pose.signalAlpha
        if (alpha > 0.02f) {
            drawArc(
                color = cache.palette.signalColor.copy(alpha = alpha),
                startAngle = 225f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(-r, originY - r),
                size = Size(r * 2f, r * 2f),
                style = cache.signalStroke,
            )
        }
    }
}

private fun DrawScope.drawRobotEars(
    cache: RobotDrawCache,
    headW: Float,
    headH: Float,
) {
    val earW = headW * 0.21f
    val earH = headH * 0.38f
    val earY = headH * 0.06f
    drawOval(
        color = cache.palette.earColor,
        topLeft = Offset(-headW * 0.5f - earW * 0.45f, earY - earH * 0.5f),
        size = Size(earW, earH),
    )
    drawOval(
        color = cache.palette.earColor,
        topLeft = Offset(headW * 0.5f - earW * 0.55f, earY - earH * 0.5f),
        size = Size(earW, earH),
    )
}

private fun DrawScope.drawRobotVisor(
    cache: RobotDrawCache,
) {
    drawPath(
        path = cache.visorPath,
        color = cache.palette.visorBase,
    )
    clipPath(cache.visorPath) {
        drawPath(
            path = cache.visorHighlightPath,
            color = cache.palette.visorSheen,
        )
    }
}

private fun DrawScope.drawRobotEyes(
    cache: RobotDrawCache,
    headW: Float,
    headH: Float,
    pose: RobotPose,
) {
    val s = cache.s
    val visorW = headW * 0.78f
    val visorH = headH * 0.55f
    val eyeTint = if (pose.eyeColor == Color.Unspecified) cache.palette.eyeIdle else pose.eyeColor
    val eyeOffsetX = visorW * 0.26f
    val lookX = visorW * pose.eyeLookXFraction
    val lookY = visorH * pose.eyeLookYFraction
    val eyeCenterY = visorH * 0.14f + lookY
    val leftEyeCenter = Offset(-eyeOffsetX + lookX, eyeCenterY)
    val rightEyeCenter = Offset(eyeOffsetX + lookX, eyeCenterY)

    // 睁眼（原版同款修长竖直胶囊眼）
    val closedBlend = maxOf(pose.sleepEyeAlpha, pose.happyEyeAlpha)
    val openAlpha = (1f - closedBlend * 1.4f).coerceIn(0f, 1f)
    if (openAlpha > 0.01f) {
        val eyeW = s * 0.036f
        val eyeH = s * 0.102f * pose.eyeOpenness.coerceIn(0.12f, 1f)
        // 深色模式下给眼睛加一层极柔和的微光晕，流式输出时明显增强
        val baseGlow = if (cache.palette.isDark) 0.14f else 0f
        val glowAlpha = (baseGlow + 0.26f * pose.eyeGlowAlpha) * openAlpha
        if (glowAlpha > 0.02f) {
            val glowR = s * (0.052f + 0.014f * pose.eyeGlowAlpha * sin(pose.signalWaveProgress * PI.toFloat()))
            drawCircle(
                color = eyeTint.copy(alpha = glowAlpha),
                radius = glowR,
                center = leftEyeCenter,
            )
            drawCircle(
                color = eyeTint.copy(alpha = glowAlpha),
                radius = glowR,
                center = rightEyeCenter,
            )
        }
        drawRoundRect(
            color = eyeTint.copy(alpha = openAlpha),
            topLeft = Offset(leftEyeCenter.x - eyeW * 0.5f, leftEyeCenter.y - eyeH * 0.5f),
            size = Size(eyeW, eyeH),
            cornerRadius = CornerRadius(eyeW * 0.5f),
        )
        drawRoundRect(
            color = eyeTint.copy(alpha = openAlpha),
            topLeft = Offset(rightEyeCenter.x - eyeW * 0.5f, rightEyeCenter.y - eyeH * 0.5f),
            size = Size(eyeW, eyeH),
            cornerRadius = CornerRadius(eyeW * 0.5f),
        )
    }

    // 开心笑眼弧线（^ ^，双击跳跃欢呼反馈）
    if (pose.happyEyeAlpha > 0.05f) {
        val arcW = s * 0.072f
        val arcH = s * 0.048f
        val happyColor = eyeTint.copy(alpha = pose.happyEyeAlpha)
        drawArc(
            color = happyColor,
            startAngle = 195f,
            sweepAngle = 150f,
            useCenter = false,
            topLeft = Offset(leftEyeCenter.x - arcW * 0.5f, leftEyeCenter.y - arcH * 0.35f),
            size = Size(arcW, arcH),
            style = cache.sleepEyeStroke,
        )
        drawArc(
            color = happyColor,
            startAngle = 195f,
            sweepAngle = 150f,
            useCenter = false,
            topLeft = Offset(rightEyeCenter.x - arcW * 0.5f, rightEyeCenter.y - arcH * 0.35f),
            size = Size(arcW, arcH),
            style = cache.sleepEyeStroke,
        )
    }

    // 睡眠闭眼弧线（u u）
    if (pose.sleepEyeAlpha > 0.05f) {
        val arcW = s * 0.072f
        val arcH = s * 0.044f
        val sleepColor = eyeTint.copy(alpha = pose.sleepEyeAlpha)
        drawArc(
            color = sleepColor,
            startAngle = 15f,
            sweepAngle = 150f,
            useCenter = false,
            topLeft = Offset(leftEyeCenter.x - arcW * 0.5f, leftEyeCenter.y - arcH * 0.35f),
            size = Size(arcW, arcH),
            style = cache.sleepEyeStroke,
        )
        drawArc(
            color = sleepColor,
            startAngle = 15f,
            sweepAngle = 150f,
            useCenter = false,
            topLeft = Offset(rightEyeCenter.x - arcW * 0.5f, rightEyeCenter.y - arcH * 0.35f),
            size = Size(arcW, arcH),
            style = cache.sleepEyeStroke,
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 几何路径生成器（仅在 drawWithCache 中调用一次）
// ─────────────────────────────────────────────────────────────────────────────

/** 半球穹顶式圆润头盔轮廓（局部原点位于头部视觉中心） */
private fun buildDomeHeadPath(w: Float, h: Float): Path = Path().apply {
    val hw = w * 0.5f
    val hh = h * 0.5f
    moveTo(-hw * 0.68f, hh)
    quadraticTo(0f, hh * 1.08f, hw * 0.68f, hh)
    cubicTo(hw * 0.98f, hh, hw, hh * 0.52f, hw, hh * 0.08f)
    cubicTo(hw, -hh * 0.68f, hw * 0.56f, -hh, 0f, -hh)
    cubicTo(-hw * 0.56f, -hh, -hw, -hh * 0.68f, -hw, hh * 0.08f)
    cubicTo(-hw, hh * 0.52f, -hw * 0.98f, hh, -hw * 0.68f, hh)
    close()
}

/** 倒蛋/圆润杯形躯干轮廓（局部原点位于躯干顶部中心） */
private fun buildCupTorsoPath(w: Float, h: Float): Path = Path().apply {
    val hw = w * 0.5f
    moveTo(-hw * 0.72f, 0f)
    quadraticTo(0f, -h * 0.12f, hw * 0.72f, 0f)
    cubicTo(hw * 1.05f, h * 0.14f, hw * 1.02f, h * 0.72f, hw * 0.42f, h * 0.95f)
    quadraticTo(0f, h * 1.06f, -hw * 0.42f, h * 0.95f)
    cubicTo(-hw * 1.02f, h * 0.72f, -hw * 1.05f, h * 0.14f, -hw * 0.72f, 0f)
    close()
}

/** 流线型微弯水滴手臂轮廓（局部原点位于肩关节，自然向下延伸） */
private fun buildStreamlinedArmPath(w: Float, h: Float): Path = Path().apply {
    val hw = w * 0.5f
    moveTo(0f, -w * 0.35f)
    cubicTo(hw * 1.15f, -w * 0.25f, hw * 1.1f, h * 0.55f, hw * 0.68f, h * 0.92f)
    quadraticTo(0f, h * 1.05f, -hw * 0.68f, h * 0.92f)
    cubicTo(-hw * 1.1f, h * 0.55f, -hw * 1.15f, -w * 0.25f, 0f, -w * 0.35f)
    close()
}

/** 预构建居中齿轮路径（含中心镂空孔，默认 NonZero 规则下反向子路径自动镂空） */
private fun buildGearPath(
    teeth: Int,
    outerRadius: Float,
    innerRadius: Float,
    holeRadius: Float,
): Path = Path().apply {
    val step = (2.0 * PI) / teeth
    for (i in 0 until teeth) {
        val a0 = i * step
        val a1 = a0 + step * 0.22
        val a2 = a0 + step * 0.32
        val a3 = a0 + step * 0.68
        val a4 = a0 + step * 0.78
        val x0 = (cos(a0) * innerRadius).toFloat()
        val y0 = (sin(a0) * innerRadius).toFloat()
        if (i == 0) moveTo(x0, y0) else lineTo(x0, y0)
        lineTo((cos(a1) * innerRadius).toFloat(), (sin(a1) * innerRadius).toFloat())
        lineTo((cos(a2) * outerRadius).toFloat(), (sin(a2) * outerRadius).toFloat())
        lineTo((cos(a3) * outerRadius).toFloat(), (sin(a3) * outerRadius).toFloat())
        lineTo((cos(a4) * innerRadius).toFloat(), (sin(a4) * innerRadius).toFloat())
    }
    close()
    val segments = 16
    for (i in segments downTo 0) {
        val a = (2.0 * PI * i) / segments
        val hx = (cos(a) * holeRadius).toFloat()
        val hy = (sin(a) * holeRadius).toFloat()
        if (i == segments) moveTo(hx, hy) else lineTo(hx, hy)
    }
    close()
}
