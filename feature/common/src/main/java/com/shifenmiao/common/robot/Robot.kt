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

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.StartOffsetType
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.core.R
import com.shifenmiao.model.state.RobotState
import com.shifenmiao.theme.AppTheme
import com.wanbaohe.base.ui.shapes.DownArrowBubbleShape
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import kotlinx.coroutines.delay
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem


/** 气泡区域固定高度（含下箭头），机器人出现/消失时布局不跳动 */
private val BUBBLE_AREA_HEIGHT = 56.dp

/** FloatingRobot 整体容器高度（气泡区 + 机器人主体），与 RobotController 定位共用单一真相源 */
internal val ROBOT_CONTAINER_HEIGHT = 152.dp

/** 气泡内最多显示的字符数，防止布局溢出 */
private const val BUBBLE_MAX_CHARS = 30

private enum class RobotVisualMode {
    Normal,
    Streaming,
    Sleeping,
}

@Composable
fun FloatingRobot(
    robotState: RobotState,
    onRobotClick: () -> Unit,
    modifier: Modifier = Modifier,
    isOutsideChatView: Boolean = false,
    /**
     * 流式输出时传入正在生成的文本片段，气泡将实时滚动显示它，覆盖默认轮播提示。
     * - null：恢复默认提示词/完成提示
     * - 空字符串：显示"AI 回答中…"占位符
     * - 非空字符串：截取末尾最多 [BUBBLE_MAX_CHARS] 字符展示
     */
    streamingMessage: String? = null,
    /** 拖动/甩动中自动切换至行走姿态，并随速度驱动身体前倾与眼球注视 */
    isDragging: Boolean = false,
    dragDirectionX: Float = 0f,
    dragDirectionY: Float = 0f,
    dragSpeed: Float = 1f,
    /** 外部事件（如撞击屏幕边缘反弹）触发的瞬时动作反馈 */
    externalBurstMotion: RobotMotion? = null,
    externalBurstToken: Int = 0,
    /** 长按快捷胶囊中的“每日物语”跳转回调 */
    onOpenDailyWhisper: (() -> Unit)? = null,
    /** 双击剪贴板感知后携带预填提示词进入 AI 对话 */
    onOpenAiChatWithPrompt: ((String) -> Unit)? = null,
    /** 长按快捷胶囊中的“收起”回调 */
    onHideRobot: (() -> Unit)? = null,
    /** 可热切换的角色皮肤渲染器，默认使用 [AssistantAvatarRegistry.activeRenderer] */
    avatarRenderer: AssistantAvatarRenderer = AssistantAvatarRegistry.activeRenderer,
) {
    val isStreaming = streamingMessage != null
    val isCharging by rememberBatteryChargingState()
    val bubbleTipState = rememberBubbleTipState()
    var wasStreaming by remember { mutableStateOf(false) }
    var visualMode by remember { mutableStateOf(RobotVisualMode.Normal) }
    var burstMotion by remember { mutableStateOf<RobotMotion?>(null) }
    var burstToken by remember { mutableIntStateOf(0) }
    var showQuickCapsule by remember { mutableStateOf(false) }
    var pendingDoubleTapBubble by remember { mutableStateOf<AssistantBubbleMessage?>(null) }
    var doubleTapBubbleToken by remember { mutableIntStateOf(0) }

    // 拖动或进入流式输出时自动收起快捷胶囊
    LaunchedEffect(isDragging, isStreaming) {
        if (isDragging || isStreaming) {
            showQuickCapsule = false
        }
    }

    // 接收外部瞬时动作（例如撞边反弹）
    LaunchedEffect(externalBurstToken) {
        if (externalBurstToken > 0 && externalBurstMotion != null) {
            burstMotion = externalBurstMotion
            burstToken += 1
        }
    }

    // 短促互动反馈计时器：撞边反弹（320ms）、单击招手（750ms）、双击开心跳跃（850ms）后自动恢复常态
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

    // 双击主动读取剪贴板后触发的气泡提示
    LaunchedEffect(doubleTapBubbleToken) {
        if (doubleTapBubbleToken > 0) {
            val msg = pendingDoubleTapBubble ?: return@LaunchedEffect
            bubbleTipState.showCustomMessage(msg)
        }
    }

    // 只要机器人显示在屏幕上且未处于流式/拖动，在任意位置都允许已注册的自定义气泡插件（如每日物语/天气问候）触发问候
    LaunchedEffect(robotState.visible, isStreaming, isDragging) {
        if (robotState.visible && !isStreaming && !isDragging) {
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

    // 空闲自主巡逻：只要显示在屏幕上且拖动停止后静止超过 14 秒，任意位置都会偶尔轻迈几步张望再走回原位
    var patrolOffsetXFraction by remember { mutableFloatStateOf(0f) }
    var patrolMotion by remember { mutableStateOf<RobotMotion?>(null) }
    LaunchedEffect(
        robotState.visible,
        isStreaming,
        isDragging,
        isCharging,
        visualMode,
        showQuickCapsule,
    ) {
        patrolOffsetXFraction = 0f
        patrolMotion = null
        if (!robotState.visible ||
            isStreaming ||
            isDragging ||
            isCharging ||
            showQuickCapsule ||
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
            bubbleTipState.showCompletedHint()
            visualMode = RobotVisualMode.Sleeping
        } else if (visualMode == RobotVisualMode.Streaming) {
            visualMode = RobotVisualMode.Normal
            if (finishedInChat) {
                burstMotion = RobotMotion.Waving
                burstToken += 1
            }
        }
    }

    // 用 remember 包裹 lambda，使 RobotBody 在流式输出期间能被 Compose 跳过重组
    val stableOnTap = remember(onRobotClick, bubbleTipState) {
        {
            if (showQuickCapsule) {
                showQuickCapsule = false
            } else {
                visualMode = RobotVisualMode.Normal
                burstMotion = RobotMotion.Waving
                burstToken += 1
                bubbleTipState.markUserClicked()
                onRobotClick()
            }
        }
    }
    val stableOnDoubleTap = remember(onRobotClick, onOpenAiChatWithPrompt) {
        {
            showQuickCapsule = false
            visualMode = RobotVisualMode.Normal
            burstMotion = RobotMotion.HappyJump
            burstToken += 1
            val clipMsg = ClipboardAssistantInspector.inspectOnDoubleTap(
                onOpenAiChat = onRobotClick,
                onOpenAiChatWithPrompt = onOpenAiChatWithPrompt,
            )
            if (clipMsg != null) {
                pendingDoubleTapBubble = clipMsg
                doubleTapBubbleToken += 1
            }
        }
    }
    val stableOnLongPress = remember {
        {
            showQuickCapsule = !showQuickCapsule
            burstMotion = RobotMotion.Waving
            burstToken += 1
        }
    }

    Box(
        modifier = modifier
            .height(ROBOT_CONTAINER_HEIGHT)
            .width(robotState.size),
        contentAlignment = Alignment.BottomCenter,
    ) {
        // ── ② 可换肤助手主体：与气泡独立，流式时被 Compose 跳过重组 ────
        RobotBody(
            robotState = robotState,
            visualMode = visualMode,
            burstMotion = burstMotion ?: patrolMotion,
            patrolOffsetXFraction = patrolOffsetXFraction,
            isCharging = isCharging,
            isDragging = isDragging,
            dragDirectionX = dragDirectionX,
            dragDirectionY = dragDirectionY,
            dragSpeed = dragSpeed,
            avatarRenderer = avatarRenderer,
            onTap = stableOnTap,
            onDoubleTap = stableOnDoubleTap,
            onLongPress = stableOnLongPress,
        )

        SleepIndicator(
            isVisible = visualMode == RobotVisualMode.Sleeping && !isDragging,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 28.dp, end = 6.dp),
        )

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(BUBBLE_AREA_HEIGHT),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top,
        ) {
            if (showQuickCapsule && !isStreaming) {
                // ── 长按快捷胶囊：一键换肤 / 进入每日物语 / 收起 ──────────────────
                BubbleContainer {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.robot_quick_switch_skin),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier
                                .clip(ThemeCorners(OneBoxDesignSystem.mediumRadius))
                                .clickable {
                                    AssistantAvatarRegistry.cycleNext()
                                    showQuickCapsule = false
                                    burstMotion = RobotMotion.HappyJump
                                    burstToken += 1
                                }
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                        )
                        if (onOpenDailyWhisper != null) {
                            Text(
                                text = stringResource(R.string.robot_quick_whisper_short),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clip(ThemeCorners(OneBoxDesignSystem.mediumRadius))
                                    .clickable {
                                        showQuickCapsule = false
                                        onOpenDailyWhisper()
                                    }
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                            )
                        }
                        if (onHideRobot != null) {
                            Text(
                                text = stringResource(R.string.robot_quick_hide),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier
                                    .clip(ThemeCorners(OneBoxDesignSystem.mediumRadius))
                                    .clickable {
                                        showQuickCapsule = false
                                        onHideRobot()
                                    }
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            } else {
                // ── ① 气泡区域：固定高度，浮在机器人上方 ──────────────────────
                FloatingRobotBubble(
                    streamingMessage = streamingMessage,
                    bubbleTipState = bubbleTipState,
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 气泡区：固定高度容器 + 滚动文字
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun FloatingRobotBubble(
    streamingMessage: String?,
    bubbleTipState: BubbleTipState,
) {
    val isStreaming = streamingMessage != null
    val streamingPlaceholder = stringResource(id = R.string.robot_bubble_streaming)
    val isVisible = if (isStreaming) true else bubbleTipState.isVisible
    val message = when {
        streamingMessage == null -> bubbleTipState.currentMessage
        streamingMessage.isEmpty() -> streamingPlaceholder
        streamingMessage.length <= BUBBLE_MAX_CHARS -> streamingMessage
        else -> "…${streamingMessage.takeLast(BUBBLE_MAX_CHARS - 1)}"
    }
    val bubbleClickAction = if (isStreaming) null else bubbleTipState.currentAction

    // 固定高度保证机器人位置不随气泡出现/消失而抖动
    AnimatedVisibility(
        visible = isVisible,
        enter = fadeIn(tween(200)) + slideInVertically(tween(200)) { -it / 2 },
        exit = fadeOut(tween(150)) + slideOutVertically(tween(150)) { -it / 2 },
    ) {
        BubbleContainer(onClick = bubbleClickAction) {
            if (isStreaming) {
                RollingText(text = message)
            } else {
                Text(
                    text = message,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/**
 * 滚动文字：每次 [text] 更新时，旧内容向上滑出、新内容从下方滑入，
 * 形成"字母翻页/滚动"视觉效果，适合 AI 流式输出场景。
 */
@Composable
private fun RollingText(text: String) {
    AnimatedContent(
        targetState = text,
        transitionSpec = {
            (fadeIn(tween(120)) + slideInVertically(tween(100)) { it / 2 })
                .togetherWith(fadeOut(tween(80)))
                .using(SizeTransform(clip = true))
        },
        label = "RollingText",
    ) { displayedText ->
        Text(
            text = displayedText,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

/** 气泡外壳：带下箭头的 glass 背景容器 */
@Composable
private fun BubbleContainer(
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .glassBackground(
                style = GlassStyle.Thick,
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = DownArrowBubbleShape(8.dp),
            )
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 可换肤助手主体：角色抽象见 AssistantAvatar.kt，骨骼见 RobotRig.kt，部件见 RobotParts.kt
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun RobotBody(
    robotState: RobotState,
    visualMode: RobotVisualMode,
    burstMotion: RobotMotion?,
    patrolOffsetXFraction: Float,
    isCharging: Boolean,
    isDragging: Boolean,
    dragDirectionX: Float,
    dragDirectionY: Float,
    dragSpeed: Float,
    avatarRenderer: AssistantAvatarRenderer,
    onTap: () -> Unit,
    onDoubleTap: () -> Unit,
    onLongPress: () -> Unit,
) {
    val motion = when {
        burstMotion is RobotMotion.Bounced -> burstMotion
        isDragging -> RobotMotion.Walking(
            direction = dragDirectionX,
            speed = dragSpeed,
            lookY = dragDirectionY,
        )
        burstMotion != null -> burstMotion
        visualMode == RobotVisualMode.Streaming -> RobotMotion.Streaming
        visualMode == RobotVisualMode.Sleeping -> RobotMotion.Sleeping
        isCharging -> RobotMotion.Charging
        else -> RobotMotion.Idle
    }

    Box(
        modifier = Modifier
            .size(robotState.size)
            .pointerInput(onTap, onDoubleTap, onLongPress) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = { onDoubleTap() },
                    onLongPress = { onLongPress() },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        ActiveAssistantAvatar(
            motion = motion,
            renderer = avatarRenderer,
            poseModifier = if (patrolOffsetXFraction != 0f && !isDragging) {
                { pose -> pose.copy(offsetXFraction = pose.offsetXFraction + patrolOffsetXFraction) }
            } else {
                null
            },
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

// ─────────────────────────────────────────────────────────────────────────────
// 保留给外部可单独调用的简单气泡（非流式场景复用）
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun AnimatedBubbleTip(message: String, isVisible: Boolean) {
    AnimatedVisibility(
        modifier = Modifier.padding(top = AppTheme.dimens.paddingNormal),
        visible = isVisible,
        enter = fadeIn() + slideInVertically { -40 },
        exit = fadeOut() + slideOutVertically { -40 },
    ) {
        BubbleContainer {
            Text(
                text = message,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
