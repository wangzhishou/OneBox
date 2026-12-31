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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.StartOffsetType
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.core.R
import com.shifenmiao.model.state.RobotState
import com.shifenmiao.theme.AppTheme
import com.wanbaohe.common.robot.AdaptiveSpeechBubble
import com.wanbaohe.common.robot.kiteHoldingPoseModifier
import kotlinx.coroutines.delay

private enum class RobotVisualMode {
    Normal,
    Streaming,
    Sleeping,
}

/**
 * 纯净的悬浮助手本体组件：
 * - 尺寸严格等于 `robotState.size`（彻底剥离气泡占位高度，避免顶部提前反弹）；
 * - 去掉 `onDoubleTap` 监听，单击 0ms 响应直达 AI 聊天浮层，长按展开「放风筝」快捷菜单；
 * - 说话气泡与「放风筝」快捷菜单由外层 [com.shifenmiao.common.components.FloatingRobotDragController] 作为独立浮层锚定渲染。
 */
@Composable
fun FloatingRobot(
    robotState: RobotState,
    onRobotClick: () -> Unit,
    modifier: Modifier = Modifier,
    isOutsideChatView: Boolean = false,
    streamingMessage: String? = null,
    isDragging: Boolean = false,
    dragDirectionX: Float = 0f,
    dragDirectionY: Float = 0f,
    dragSpeed: Float = 1f,
    externalBurstMotion: RobotMotion? = null,
    externalBurstToken: Int = 0,
    isQuickMenuOpen: Boolean = false,
    kitesOnLeft: Boolean = true,
    bubbleTipState: BubbleTipState = rememberBubbleTipState(),
    onLongPress: () -> Unit = {},
    onCompletedBubbleClick: () -> Unit = onRobotClick,
    effectiveSizeOverride: Dp? = null,
    avatarRenderer: AssistantAvatarRenderer = AssistantAvatarRegistry.activeRenderer,
) {
    val isStreaming = streamingMessage != null
    val isCharging by rememberBatteryChargingState()
    var wasStreaming by remember { mutableStateOf(false) }
    var visualMode by remember { mutableStateOf(RobotVisualMode.Normal) }
    var burstMotion by remember { mutableStateOf<RobotMotion?>(null) }
    var burstToken by remember { mutableIntStateOf(0) }

    // 接收外部瞬时动作（例如撞边反弹、换肤欢呼、径向菜单触发）
    LaunchedEffect(externalBurstToken) {
        if (externalBurstToken > 0 && externalBurstMotion != null) {
            burstMotion = externalBurstMotion
            burstToken += 1
        }
    }

    // 短促互动反馈计时器：撞边反弹（320ms）、招手（750ms）、开心跳跃（850ms）后自动恢复常态
    LaunchedEffect(burstToken) {
        val activeBurst = burstMotion ?: return@LaunchedEffect
        val durationMs = when (activeBurst) {
            RobotMotion.HappyJump -> 850L
            is RobotMotion.Bounced -> 320L
            else -> 750L
        }
        delay(durationMs)
        burstMotion = null
    }

    // 只要机器人显示在屏幕上且未处于流式/拖动/菜单展开，在任意位置都允许已注册的自定义气泡插件（如每日物语）触发问候
    LaunchedEffect(robotState.visible, isStreaming, isDragging, isQuickMenuOpen) {
        if (robotState.visible && !isStreaming && !isDragging && !isQuickMenuOpen) {
            val customTip = AssistantTipRegistry.nextMessage(
                AssistantTipContext(
                    isAtDefaultPosition = !robotState.hasBeenDragged,
                    isOutsideChatView = isOutsideChatView,
                )
            )
            if (customTip != null) {
                customTip.motion?.let {
                    burstMotion = it
                    burstToken += 1
                }
                bubbleTipState.showCustomMessage(customTip)
            }
        }
    }

    // 空闲自主巡逻：仅在用户拖出全屏自由漫游后触发，停靠在首页右上角时保持静谧稳重不乱走
    var patrolOffsetXFraction by remember { mutableFloatStateOf(0f) }
    var patrolMotion by remember { mutableStateOf<RobotMotion?>(null) }
    LaunchedEffect(
        robotState.visible,
        robotState.hasBeenDragged,
        isStreaming,
        isDragging,
        isCharging,
        visualMode,
        isQuickMenuOpen,
    ) {
        patrolOffsetXFraction = 0f
        patrolMotion = null
        if (!robotState.visible ||
            !robotState.hasBeenDragged ||
            isStreaming ||
            isDragging ||
            isCharging ||
            isQuickMenuOpen ||
            visualMode != RobotVisualMode.Normal
        ) {
            return@LaunchedEffect
        }
        while (true) {
            delay(14_000L)
            patrolMotion = RobotMotion.Walking(direction = -0.8f, speed = 0.85f)
            for (step in 1..16) {
                patrolOffsetXFraction = -0.14f * (step / 16f)
                delay(45L)
            }
            patrolMotion = RobotMotion.Idle
            delay(900L)
            patrolMotion = RobotMotion.Walking(direction = 0.8f, speed = 0.85f)
            for (step in 16 downTo 0) {
                patrolOffsetXFraction = -0.14f * (step / 16f)
                delay(45L)
            }
            patrolOffsetXFraction = 0f
            patrolMotion = null
        }
    }

    LaunchedEffect(isStreaming, isOutsideChatView, bubbleTipState) {
        if (isStreaming) {
            wasStreaming = true
            visualMode = RobotVisualMode.Streaming
            return@LaunchedEffect
        }

        if (!isOutsideChatView) {
            visualMode = RobotVisualMode.Normal
        }

        val hasJustFinishedStreaming = wasStreaming && isOutsideChatView
        val finishedInChat = wasStreaming && !isOutsideChatView
        wasStreaming = false

        if (hasJustFinishedStreaming) {
            bubbleTipState.showCompletedHint(onClick = onCompletedBubbleClick)
            visualMode = RobotVisualMode.Sleeping
        } else if (visualMode == RobotVisualMode.Streaming) {
            visualMode = RobotVisualMode.Normal
            if (finishedInChat) {
                burstMotion = RobotMotion.Waving
                burstToken += 1
            }
        }
    }

    // 不绑定 onDoubleTap，确保单击 0ms 立即响应直达 AI 聊天，长按展开快捷菜单
    val stableOnTap = remember(onRobotClick, bubbleTipState) {
        {
            visualMode = RobotVisualMode.Normal
            burstMotion = RobotMotion.Waving
            burstToken += 1
            bubbleTipState.markUserClicked()
            onRobotClick()
        }
    }
    val stableOnLongPress = remember(onLongPress, bubbleTipState) {
        {
            visualMode = RobotVisualMode.Normal
            burstMotion = RobotMotion.Waving
            burstToken += 1
            bubbleTipState.markUserClicked()
            onLongPress()
        }
    }

    // 停靠态按槽位尺寸等比缩放外框与触摸热区，既不误抢下方抽屉/邻近按钮点击，拖离瞬间又能以中心锚点零跳变恢复全尺寸
    val effectiveSize = effectiveSizeOverride ?: run {
        val animatedDockScale by animateFloatAsState(
            targetValue = if (isDragging) 1f else robotState.scale.coerceIn(0.45f, 1.2f),
            animationSpec = spring(
                dampingRatio = 0.78f,
                stiffness = Spring.StiffnessMediumLow,
            ),
            label = "robot_dock_scale",
        )
        robotState.size * animatedDockScale
    }

    Box(
        modifier = modifier.size(effectiveSize),
        contentAlignment = Alignment.Center,
    ) {
        RobotBody(
            visualMode = visualMode,
            burstMotion = burstMotion ?: patrolMotion,
            patrolOffsetXFraction = patrolOffsetXFraction,
            isQuickMenuOpen = isQuickMenuOpen,
            kitesOnLeft = kitesOnLeft,
            isCharging = isCharging,
            isDragging = isDragging,
            dragDirectionX = dragDirectionX,
            dragDirectionY = dragDirectionY,
            dragSpeed = dragSpeed,
            avatarRenderer = avatarRenderer,
            onTap = stableOnTap,
            onLongPress = stableOnLongPress,
        )

        SleepIndicator(
            isVisible = visualMode == RobotVisualMode.Sleeping && !isDragging,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 4.dp, end = 4.dp),
        )
    }
}

@Composable
private fun RobotBody(
    visualMode: RobotVisualMode,
    burstMotion: RobotMotion?,
    patrolOffsetXFraction: Float,
    isQuickMenuOpen: Boolean,
    kitesOnLeft: Boolean,
    isCharging: Boolean,
    isDragging: Boolean,
    dragDirectionX: Float,
    dragDirectionY: Float,
    dragSpeed: Float,
    avatarRenderer: AssistantAvatarRenderer,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
) {
    val kitePoseProgress by animateFloatAsState(
        targetValue = if (isQuickMenuOpen && !isDragging) 1f else 0f,
        animationSpec = tween(durationMillis = 240),
        label = "robot_kite_pose_blend",
    )

    val motion = when {
        burstMotion is RobotMotion.Bounced -> burstMotion
        isDragging -> RobotMotion.Walking(
            direction = dragDirectionX,
            speed = dragSpeed,
            lookY = dragDirectionY,
        )
        burstMotion != null && !isQuickMenuOpen -> burstMotion
        visualMode == RobotVisualMode.Streaming -> RobotMotion.Streaming
        visualMode == RobotVisualMode.Sleeping && !isQuickMenuOpen -> RobotMotion.Sleeping
        isCharging -> RobotMotion.Charging
        else -> RobotMotion.Idle
    }

    val combinedPoseModifier: ((RobotPose) -> RobotPose)? = remember(
        patrolOffsetXFraction,
        isDragging,
        kitesOnLeft,
        kitePoseProgress,
    ) {
        val hasPatrol = patrolOffsetXFraction != 0f && !isDragging
        val hasKitePose = kitePoseProgress > 0.01f
        if (!hasPatrol && !hasKitePose) {
            null
        } else {
            val kiteMod = if (hasKitePose) kiteHoldingPoseModifier(kitesOnLeft, kitePoseProgress) else null
            { basePose ->
                val p1 = if (hasPatrol) {
                    basePose.copy(offsetXFraction = basePose.offsetXFraction + patrolOffsetXFraction)
                } else {
                    basePose
                }
                kiteMod?.invoke(p1) ?: p1
            }
        }
    }

    val latestOnTap by rememberUpdatedState(onTap)
    val latestOnLongPress by rememberUpdatedState(onLongPress)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { latestOnTap() },
                    onLongPress = { latestOnLongPress() },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        ActiveAssistantAvatar(
            motion = motion,
            renderer = avatarRenderer,
            poseModifier = combinedPoseModifier,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun SleepIndicator(
    isVisible: Boolean,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        modifier = modifier,
        visible = isVisible,
        enter = fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 3 },
        exit = fadeOut(tween(180)),
    ) {
        val transition = rememberInfiniteTransition(label = "robotSleepIndicator")
        val sleepLetter = stringResource(id = R.string.robot_sleep_indicator_letter)

        Box(
            modifier = Modifier
                .width(44.dp)
                .height(36.dp),
        ) {
            repeat(3) { index ->
                val animatedAlpha by transition.animateFloat(
                    initialValue = 0.3f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(1500, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse,
                        initialStartOffset = StartOffset(
                            offsetMillis = index * 180,
                            offsetType = StartOffsetType.FastForward,
                        ),
                    ),
                    label = "sleepAlpha$index",
                )
                val translateY by transition.animateFloat(
                    initialValue = 6f,
                    targetValue = -8f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(1500, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse,
                        initialStartOffset = StartOffset(
                            offsetMillis = index * 180,
                            offsetType = StartOffsetType.FastForward,
                        ),
                    ),
                    label = "sleepTranslate$index",
                )

                Text(
                    text = sleepLetter,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = (18 + index * 2).sp,
                    ),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = (index * 10).dp, bottom = (index * 6).dp)
                        .graphicsLayer {
                            alpha = animatedAlpha
                            translationY = translateY
                        },
                )
            }
        }
    }
}

@Composable
fun AnimatedBubbleTip(message: String, isVisible: Boolean) {
    AnimatedVisibility(
        modifier = Modifier.padding(top = AppTheme.dimens.paddingNormal),
        visible = isVisible,
        enter = fadeIn() + slideInVertically { -40 },
        exit = fadeOut() + slideOutVertically { -40 },
    ) {
        AdaptiveSpeechBubble(
            text = message,
            isStreaming = false,
            arrowSide = com.wanbaohe.common.robot.SpeechBubbleArrowSide.Bottom,
        )
    }
}
