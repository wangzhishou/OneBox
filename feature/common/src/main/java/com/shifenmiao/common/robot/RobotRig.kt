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
     * 行走状态：自动展开双腿并驱动身体前倾、双臂/双腿交替摆动与眼球注视方向。
     * @param direction 移动方向，正数向右、负数向左（建议范围 -1f..1f）
     * @param speed 步频倍率（默认 1f）
     */
    data class Walking(
        val direction: Float = 1f,
        val speed: Float = 1f,
    ) : RobotMotion

    /** 举起右臂大幅招手打招呼 */
    data object Waving : RobotMotion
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
    private val walkDirection: State<Float>,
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
        val dir = walkDirection.value.coerceIn(-1f, 1f)

        // 1. 身体起伏与前倾：悬浮正弦呼吸 + 行走双倍频迈步弹跳
        val hoverAmp = 0.026f * (1f - 0.55f * sleeping) + 0.006f * streaming
        val hoverY = sin(phase) * hoverAmp + 0.018f * sleeping
        val walkBounceY = -abs(sin(walkP)) * 0.026f
        val offsetYFraction = hoverY * (1f - walking) + walkBounceY * walking
        val bodyTiltDeg = dir * 7.5f * walking

        // 2. 头部柔和歪头与自然眨眼
        val baseHeadTilt = cos(phase) * (3.2f * (1f - 0.65f * sleeping) + 1.8f * streaming)
        val headTiltDeg = baseHeadTilt * (1f - waving) + (6f + sin(phase * 2f) * 3f) * waving - dir * 3f * walking

        val blinkScaleY = when {
            blinkT < 0.94f -> 1f
            blinkT < 0.97f -> 1f - ((blinkT - 0.94f) / 0.03f) * 0.88f
            else -> 0.12f + ((blinkT - 0.97f) / 0.03f) * 0.88f
        }

        // 3. 左右双臂（绕肩关节独立控制）
        // Idle 时还原原版标志性姿态：左臂优雅微垂，右臂微扬轻摆；Sleeping 时双臂自然垂落休息
        val idleLeftArm = 6f + sin(phase) * (5f + 7f * streaming) * (1f - 0.7f * sleeping)
        val idleRightArm = -142f + sin(phase * 2f) * (7f + 10f * streaming)
        val sleepRightArm = -10f - sin(phase) * 2f
        val restingRightArm = idleRightArm * (1f - sleeping) + sleepRightArm * sleeping

        val walkArmSwing = sin(walkP) * 26f * walking
        val leftArmAngle = idleLeftArm * (1f - walking) + (6f + walkArmSwing) * walking
        val baseRightArm = restingRightArm * (1f - walking) + (-6f + walkArmSwing) * walking
        val wavingRightArm = -146f + sin(phase * 3f) * 22f
        val rightArmAngle = baseRightArm * (1f - waving) + wavingRightArm * waving

        // 4. 左右双腿（绕髋关节交替摆动 + 抬腿）
        val leftLegAngle = -sin(walkP) * 24f * walking
        val rightLegAngle = sin(walkP) * 24f * walking
        val leftLegLift = max(0f, cos(walkP)) * 0.022f * walking
        val rightLegLift = max(0f, -cos(walkP)) * 0.022f * walking

        // 5. 底部投影随高度反向微缩
        val shadowScale = 1f - (offsetYFraction / 0.08f).coerceIn(-0.2f, 0.25f) * 0.35f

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
            eyeLookXFraction = dir * 0.14f * walking,
            eyeLookYFraction = 0f,
            eyeColor = eyeTint,
            eyeGlowAlpha = streaming,
            sleepEyeAlpha = sleeping,
            signalWaveProgress = waveT,
            signalAlpha = streaming,
            largeGearDeg = gearDeg,
            smallGearDeg = -gearDeg * (8f / 6f),
            decorAlpha = (0.85f - 0.30f * sleeping + 0.12f * streaming) * (1f - 0.35f * walking),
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

    val walkSpeed = (motion as? RobotMotion.Walking)?.speed?.coerceIn(0.4f, 3f) ?: 1f
    val walkCycleMillis = (680f / walkSpeed).toInt().coerceAtLeast(220)
    val walkPhase = transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = walkCycleMillis, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "robotWalk",
    )

    val gearDurationMillis = when (motion) {
        RobotMotion.Streaming -> 1500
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

    val signalWave = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "robotSignal",
    )

    val targetEyeColor = when (motion) {
        RobotMotion.Streaming -> colorScheme.tertiary
        RobotMotion.Sleeping -> colorScheme.outlineVariant
        RobotMotion.Idle, is RobotMotion.Walking, RobotMotion.Waving -> colorScheme.primaryContainer
    }
    val eyePulseDuration = when (motion) {
        RobotMotion.Sleeping -> 1400
        RobotMotion.Streaming -> 480
        else -> 900
    }
    val eyeColor = transition.animateColor(
        initialValue = colorScheme.primaryContainer,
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
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
        label = "walkingBlend",
    )
    val wavingBlend = animateFloatAsState(
        targetValue = if (motion == RobotMotion.Waving) 1f else 0f,
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
        label = "wavingBlend",
    )
    val walkDirection = animateFloatAsState(
        targetValue = (motion as? RobotMotion.Walking)?.direction?.coerceIn(-1f, 1f) ?: 0f,
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
        label = "walkDirection",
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
        walkDirection,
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
            walkDirection = walkDirection,
        )
    }
}
