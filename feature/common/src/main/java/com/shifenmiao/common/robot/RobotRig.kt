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

import androidx.compose.animation.animateColor
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * 机器人高层运动/表情指令。
 * 后续扩展跑步、跳跃、拖动摇晃等动作只需新增分支并在 [RobotPoseSampler] 中合成骨骼姿态。
 */
sealed interface RobotMotion {
    /** 常态待机悬浮呼吸（右臂柔和微扬打招呼，贴近原版形象） */
    data object Idle : RobotMotion

    /** AI 流式输出思考状态 */
    data object Streaming : RobotMotion

    /** 休眠闭眼状态 */
    data object Sleeping : RobotMotion

    /**
     * 行走/拖动移动状态：自动展开双腿并驱动身体前倾、双臂/双腿交替摆动与眼球注视方向。
     * @param direction 水平移动方向，正数向右、负数向左（建议范围 -1f..1f）
     * @param speed 步频倍率（默认 1f）
     * @param lookY 垂直注视方向，正数向下、负数向上（建议范围 -1f..1f）
     */
    data class Walking(
        val direction: Float = 1f,
        val speed: Float = 1f,
        val lookY: Float = 0f,
    ) : RobotMotion

    /** 举起右臂大幅招手打招呼 */
    data object Waving : RobotMotion

    /** 开心蹦跳欢呼（双击反馈：向上弹跳 + 双臂高举 + 弯弯笑眼 ^ ^） */
    data object HappyJump : RobotMotion

    /** 撞击屏幕边缘反弹反馈（受惊歪头 + 双臂张开回弹） */
    data class Bounced(
        val impactDirectionX: Float = 0f,
        val impactDirectionY: Float = 0f,
    ) : RobotMotion

    /** 设备充电感知状态（翡翠绿充能眼睛脉冲 + 轻快呼吸光环） */
    data object Charging : RobotMotion
}

/**
 * 深浅色自适应机器人语义配色板。
 * 保证在深色模式下护目屏始终保持深邃玻璃质感、外壳有足够明度层次与微弱轮廓光、眼睛保持明亮发光。
 */
@Immutable
internal data class RobotPalette(
    val isDark: Boolean,
    val shellBase: Color,
    val shellAccent: Color,
    val earColor: Color,
    val visorBase: Color,
    val visorSheen: Color,
    val eyeIdle: Color,
    val eyeStreaming: Color,
    val eyeSleeping: Color,
    val collarColor: Color,
    val decorColor: Color,
    val signalColor: Color,
    val shadowColor: Color,
    val darkRimHighlight: Color,
)

internal fun resolveRobotPalette(colorScheme: ColorScheme): RobotPalette {
    val isDark = colorScheme.surface.luminance() < 0.5f
    return if (!isDark) {
        RobotPalette(
            isDark = false,
            shellBase = lerp(colorScheme.surfaceContainerLowest, colorScheme.surfaceContainer, 0.45f),
            shellAccent = colorScheme.primaryContainer,
            earColor = colorScheme.primaryContainer,
            visorBase = lerp(colorScheme.onSurface, Color(0xFF1F222A), 0.35f),
            visorSheen = Color.White.copy(alpha = 0.16f),
            eyeIdle = lerp(colorScheme.primaryContainer, Color.White, 0.18f),
            eyeStreaming = colorScheme.tertiaryContainer,
            eyeSleeping = colorScheme.outlineVariant,
            collarColor = colorScheme.outlineVariant.copy(alpha = 0.72f),
            decorColor = colorScheme.primaryContainer,
            signalColor = colorScheme.primary,
            shadowColor = colorScheme.outlineVariant.copy(alpha = 0.45f),
            darkRimHighlight = Color.Transparent,
        )
    } else {
        // 深色模式：外壳提亮至柔和冷瓷灰并融入主题色微光，护目屏维持深黑玻璃，眼睛使用高明度 primary/tertiary
        val liftedShell = lerp(colorScheme.surfaceContainerHighest, colorScheme.onSurface, 0.16f)
        val glowingAccent = lerp(colorScheme.primaryContainer, colorScheme.primary, 0.42f)
        RobotPalette(
            isDark = true,
            shellBase = liftedShell,
            shellAccent = glowingAccent,
            earColor = glowingAccent,
            visorBase = Color(0xFF0E1118),
            visorSheen = Color.White.copy(alpha = 0.13f),
            eyeIdle = colorScheme.primary,
            eyeStreaming = colorScheme.tertiary,
            eyeSleeping = colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
            collarColor = colorScheme.surfaceContainerLow.copy(alpha = 0.85f),
            decorColor = colorScheme.primary.copy(alpha = 0.82f),
            signalColor = colorScheme.primary,
            shadowColor = Color.Black.copy(alpha = 0.45f),
            darkRimHighlight = Color.White.copy(alpha = 0.14f),
        )
    }
}

/**
 * 机器人全骨骼与表情姿态快照（所有位移均以画布短边 `s` 为归一化比例，适配任意尺寸）。
 * 每个部位参数相互独立，可直接通过 `poseModifier` 程序化覆写任意关节角度。
 */
@Immutable
data class RobotPose(
    val offsetXFraction: Float = 0f,
    val offsetYFraction: Float = 0f,
    val bodyTiltDeg: Float = 0f,
    val headTiltDeg: Float = 0f,
    /** 左臂绕肩关节旋转角（0° 垂直向下，正值向外摆） */
    val leftArmAngleDeg: Float = 6f,
    /** 右臂绕肩关节旋转角（0° 垂直向下，负值向上抬起） */
    val rightArmAngleDeg: Float = -142f,
    val leftLegAngleDeg: Float = 0f,
    val rightLegAngleDeg: Float = 0f,
    val leftLegLiftFraction: Float = 0f,
    val rightLegLiftFraction: Float = 0f,
    /** 0f = 悬浮无腿形态，1f = 展开双腿行走形态 */
    val legsBlend: Float = 0f,
    val eyeOpenness: Float = 1f,
    val eyeLookXFraction: Float = 0f,
    val eyeLookYFraction: Float = 0f,
    val eyeColor: Color = Color.Unspecified,
    val eyeGlowAlpha: Float = 0f,
    val sleepEyeAlpha: Float = 0f,
    val happyEyeAlpha: Float = 0f,
    val signalWaveProgress: Float = 0f,
    val signalAlpha: Float = 0f,
    val largeGearDeg: Float = 0f,
    val smallGearDeg: Float = 0f,
    val decorAlpha: Float = 0.85f,
    val sparklePhase: Float = 0f,
    val shadowScale: Float = 1f,
)

/**
 * 骨骼姿态采样器：内部持有动画 [State]，仅在 Canvas `onDrawBehind` 绘制阶段调用 [sample]，
 * 保证 60/120fps 运行时零 Compose 重组。
 */
class RobotPoseSampler internal constructor(
    private val bobPhase: State<Float>,
    private val walkPhase: State<Float>,
    private val gearRotation: State<Float>,
    private val blinkCycle: State<Float>,
    private val signalWave: State<Float>,
    private val eyeColor: State<Color>,
    private val streamingBlend: State<Float>,
    private val sleepingBlend: State<Float>,
    private val walkingBlend: State<Float>,
    private val wavingBlend: State<Float>,
    private val happyJumpBlend: State<Float>,
    private val bouncedBlend: State<Float>,
    private val bounceDirX: State<Float>,
    private val bounceDirY: State<Float>,
    private val walkDirection: State<Float>,
    private val walkLookY: State<Float>,
) {
    fun sample(): RobotPose {
        val phase = bobPhase.value
        val walkP = walkPhase.value
        val gearDeg = gearRotation.value
        val blinkT = blinkCycle.value
        val waveT = signalWave.value
        val eyeTint = eyeColor.value

        val streaming = streamingBlend.value
        val sleeping = sleepingBlend.value
        val walking = walkingBlend.value
        val waving = wavingBlend.value
        val happyJump = happyJumpBlend.value
        val bounced = bouncedBlend.value
        val bDirX = bounceDirX.value.coerceIn(-1f, 1f)
        val bDirY = bounceDirY.value.coerceIn(-1f, 1f)
        val dirX = walkDirection.value.coerceIn(-1f, 1f)
        val dirY = walkLookY.value.coerceIn(-1f, 1f)

        // 1. 身体起伏与前倾：悬浮正弦呼吸 + 行走迈步弹跳 + 开心跳跃 + 撞边回弹
        val hoverAmp = 0.026f * (1f - 0.55f * sleeping) + 0.006f * streaming
        val hoverY = sin(phase) * hoverAmp + 0.018f * sleeping
        val walkBounceY = -abs(sin(walkP)) * 0.026f
        val happyJumpY = -abs(sin(walkP * 1.15f)) * 0.095f
        val bounceLiftY = -bDirY * 0.045f * bounced
        val baseY = hoverY * (1f - walking) + walkBounceY * walking
        val offsetYFraction = baseY * (1f - happyJump) + happyJumpY * happyJump + bounceLiftY
        val bodyTiltDeg = dirX * 9.5f * walking + sin(walkP * 1.15f) * 5f * happyJump - bDirX * 14f * bounced

        // 2. 头部柔和歪头与自然眨眼
        val baseHeadTilt = cos(phase) * (3.2f * (1f - 0.65f * sleeping) + 1.8f * streaming)
        val headTiltDeg = baseHeadTilt * (1f - waving) * (1f - happyJump) +
            (6f + sin(phase * 2f) * 3f) * waving +
            (sin(walkP * 1.15f) * 8f) * happyJump -
            dirX * 3.5f * walking +
            bDirX * 10f * bounced

        val blinkScaleY = when {
            blinkT < 0.94f -> 1f
            blinkT < 0.97f -> 1f - ((blinkT - 0.94f) / 0.03f) * 0.88f
            else -> 0.12f + ((blinkT - 0.97f) / 0.03f) * 0.88f
        }

        // 3. 左右双臂（绕肩关节独立控制）
        val idleLeftArm = 6f + sin(phase) * (5f + 7f * streaming) * (1f - 0.7f * sleeping)
        val idleRightArm = -142f + sin(phase * 2f) * (7f + 10f * streaming)
        val sleepRightArm = -10f - sin(phase) * 2f
        val restingRightArm = idleRightArm * (1f - sleeping) + sleepRightArm * sleeping

        val walkArmSwing = sin(walkP) * 28f * walking
        val baseLeftArm = idleLeftArm * (1f - walking) + (8f + walkArmSwing) * walking
        val baseRightArm = restingRightArm * (1f - walking) + (-8f + walkArmSwing) * walking
        val wavingRightArm = -148f + sin(phase * 4.5f) * 24f
        val cheerLeftArm = 148f + sin(walkP * 2f) * 14f
        val cheerRightArm = -148f - sin(walkP * 2f) * 14f

        val leftArmAngle = (baseLeftArm * (1f - happyJump) + cheerLeftArm * happyJump) * (1f - bounced) + 64f * bounced
        val rightArmAngle = ((baseRightArm * (1f - waving) + wavingRightArm * waving) * (1f - happyJump) +
            cheerRightArm * happyJump) * (1f - bounced) - 64f * bounced

        // 4. 左右双腿（绕髋关节交替摆动 + 抬腿）
        val leftLegAngle = -sin(walkP) * 26f * walking
        val rightLegAngle = sin(walkP) * 26f * walking
        val leftLegLift = max(0f, cos(walkP)) * 0.022f * walking
        val rightLegLift = max(0f, -cos(walkP)) * 0.022f * walking

        // 5. 底部投影随高度反向微缩
        val shadowScale = (1f - (offsetYFraction / 0.08f).coerceIn(-0.45f, 0.25f) * 0.35f).coerceIn(0.65f, 1.15f)

        return RobotPose(
            offsetXFraction = 0f,
            offsetYFraction = offsetYFraction,
            bodyTiltDeg = bodyTiltDeg,
            headTiltDeg = headTiltDeg,
            leftArmAngleDeg = leftArmAngle,
            rightArmAngleDeg = rightArmAngle,
            leftLegAngleDeg = leftLegAngle,
            rightLegAngleDeg = rightLegAngle,
            leftLegLiftFraction = leftLegLift,
            rightLegLiftFraction = rightLegLift,
            legsBlend = walking,
            eyeOpenness = blinkScaleY,
            eyeLookXFraction = dirX * 0.16f * walking,
            eyeLookYFraction = dirY * 0.14f * walking,
            eyeColor = eyeTint,
            eyeGlowAlpha = max(streaming, happyJump * 0.65f),
            sleepEyeAlpha = sleeping,
            happyEyeAlpha = happyJump,
            signalWaveProgress = waveT,
            signalAlpha = streaming,
            largeGearDeg = gearDeg,
            smallGearDeg = -gearDeg * (8f / 6f),
            decorAlpha = (0.85f - 0.30f * sleeping + 0.12f * streaming + 0.15f * happyJump)
                .coerceAtMost(1f) * (1f - 0.35f * walking),
            sparklePhase = phase,
            shadowScale = shadowScale,
        )
    }
}

@Composable
fun rememberRobotPoseSampler(
    motion: RobotMotion,
    colorScheme: ColorScheme,
): RobotPoseSampler {
    val palette = remember(colorScheme) { resolveRobotPalette(colorScheme) }
    val transition = rememberInfiniteTransition(label = "modularRobotLoop")

    val bobPhase = transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "robotBob",
    )

    val isWalkingOrJumping = motion is RobotMotion.Walking || motion == RobotMotion.HappyJump
    val walkPhase = if (isWalkingOrJumping) {
        // 使用稳定步频周期，避免拖拽速度连续变化时反复重建无限动画
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 520, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "robotWalk",
        )
    } else {
        remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    }

    val gearDurationMillis = when (motion) {
        RobotMotion.Streaming, RobotMotion.HappyJump, is RobotMotion.Bounced -> 1500
        RobotMotion.Charging -> 2000
        RobotMotion.Sleeping -> 9000
        is RobotMotion.Walking -> 2200
        RobotMotion.Idle, RobotMotion.Waving -> 3600
    }
    val gearRotation = transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = gearDurationMillis, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "robotGear",
    )

    val blinkCycle = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "robotBlink",
    )

    val signalWave = if (motion == RobotMotion.Streaming) {
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "robotSignal",
        )
    } else {
        remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    }

    val chargingEmerald = Color(0xFF4ADE80)
    val targetEyeColor = when (motion) {
        RobotMotion.Streaming, RobotMotion.HappyJump, is RobotMotion.Bounced -> palette.eyeStreaming
        RobotMotion.Charging -> chargingEmerald
        RobotMotion.Sleeping -> palette.eyeSleeping
        RobotMotion.Idle, is RobotMotion.Walking, RobotMotion.Waving -> palette.eyeIdle
    }
    val eyePulseDuration = when (motion) {
        RobotMotion.Sleeping -> 1400
        RobotMotion.Charging -> 1050
        RobotMotion.Streaming, RobotMotion.HappyJump, is RobotMotion.Bounced -> 480
        else -> 900
    }
    val eyeColor = transition.animateColor(
        initialValue = palette.eyeIdle,
        targetValue = targetEyeColor,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = eyePulseDuration, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "robotEyeColor",
    )

    val streamingBlend = animateFloatAsState(
        targetValue = if (motion == RobotMotion.Streaming) 1f else 0f,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "streamingBlend",
    )
    val sleepingBlend = animateFloatAsState(
        targetValue = if (motion == RobotMotion.Sleeping) 1f else 0f,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "sleepingBlend",
    )
    val walkingBlend = animateFloatAsState(
        targetValue = if (motion is RobotMotion.Walking) 1f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "walkingBlend",
    )
    val wavingBlend = animateFloatAsState(
        targetValue = if (motion == RobotMotion.Waving) 1f else 0f,
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
        label = "wavingBlend",
    )
    val happyJumpBlend = animateFloatAsState(
        targetValue = if (motion == RobotMotion.HappyJump) 1f else 0f,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "happyJumpBlend",
    )
    val bouncedBlend = animateFloatAsState(
        targetValue = if (motion is RobotMotion.Bounced) 1f else 0f,
        animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing),
        label = "bouncedBlend",
    )
    val bounceDirX = animateFloatAsState(
        targetValue = (motion as? RobotMotion.Bounced)?.impactDirectionX?.coerceIn(-1f, 1f) ?: 0f,
        animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing),
        label = "bounceDirX",
    )
    val bounceDirY = animateFloatAsState(
        targetValue = (motion as? RobotMotion.Bounced)?.impactDirectionY?.coerceIn(-1f, 1f) ?: 0f,
        animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing),
        label = "bounceDirY",
    )
    val walkDirection = animateFloatAsState(
        targetValue = (motion as? RobotMotion.Walking)?.direction?.coerceIn(-1f, 1f) ?: 0f,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "walkDirection",
    )
    val walkLookY = animateFloatAsState(
        targetValue = (motion as? RobotMotion.Walking)?.lookY?.coerceIn(-1f, 1f) ?: 0f,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "walkLookY",
    )

    return remember(
        bobPhase,
        walkPhase,
        gearRotation,
        blinkCycle,
        signalWave,
        eyeColor,
        streamingBlend,
        sleepingBlend,
        walkingBlend,
        wavingBlend,
        happyJumpBlend,
        bouncedBlend,
        bounceDirX,
        bounceDirY,
        walkDirection,
        walkLookY,
    ) {
        RobotPoseSampler(
            bobPhase = bobPhase,
            walkPhase = walkPhase,
            gearRotation = gearRotation,
            blinkCycle = blinkCycle,
            signalWave = signalWave,
            eyeColor = eyeColor,
            streamingBlend = streamingBlend,
            sleepingBlend = sleepingBlend,
            walkingBlend = walkingBlend,
            wavingBlend = wavingBlend,
            happyJumpBlend = happyJumpBlend,
            bouncedBlend = bouncedBlend,
            bounceDirX = bounceDirX,
            bounceDirY = bounceDirY,
            walkDirection = walkDirection,
            walkLookY = walkLookY,
        )
    }
}
