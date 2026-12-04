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

package com.shifenmiao.common.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.shifenmiao.common.logic.AppComponent
import com.shifenmiao.common.robot.AssistantAvatarRegistry
import com.shifenmiao.common.robot.AssistantBubbleMessage
import com.shifenmiao.common.robot.ClipboardAssistantInspector
import com.shifenmiao.common.robot.FloatingPhysicsBounds
import com.shifenmiao.common.robot.FloatingPhysicsConfig
import com.shifenmiao.common.robot.FloatingRobot
import com.shifenmiao.common.robot.RobotMotion
import com.shifenmiao.common.robot.rememberBubbleTipState
import com.shifenmiao.common.robot.runFloatingFlingPhysics
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.model.ai.AIConversationEntryType
import com.shifenmiao.model.ai.Conversation
import com.shifenmiao.model.state.RobotState
import com.shifenmiao.storage.AppSharedStorage
import com.wanbaohe.common.robot.ASSISTANT_VISUAL_HEAD_TOP_FRACTION
import com.wanbaohe.common.robot.AnchoredKiteQuickMenuOverlay
import com.wanbaohe.common.robot.AnchoredSpeechBubbleOverlay
import com.wanbaohe.common.robot.AssistantQuickActionType
import com.wanbaohe.common.robot.resolveKitesOnLeft
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.navigation.Screen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
fun FloatingRobotDragController(
    appComponent: AppComponent,
    robotState: RobotState,
    isOutsideChatView: Boolean = false,
    streamingMessage: String? = null,
    onQuickMenuOpenChange: (Boolean) -> Unit = {},
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val safeInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
    val safeTopPx = safeInsets.getTop(density).toFloat()
    val safeBottomPx = safeInsets.getBottom(density).toFloat()

    val bubbleTipState = rememberBubbleTipState()
    val streamingPlaceholder = stringResource(id = CoreR.string.robot_bubble_streaming)
    val hiddenToastMessage = stringResource(id = CoreR.string.robot_hidden_toast)
    val clipboardEmptyToast = stringResource(id = CoreR.string.robot_clip_empty_toast)

    var showQuickMenu by remember { mutableStateOf(false) }
    var extraBurstMotion by remember { mutableStateOf<RobotMotion?>(null) }
    var extraBurstToken by remember { mutableIntStateOf(0) }
    var pendingClipboardBubble by remember { mutableStateOf<AssistantBubbleMessage?>(null) }
    var clipboardBubbleToken by remember { mutableIntStateOf(0) }

    val dragState = rememberRobotDragState(
        robotState = robotState,
        safeTopPx = safeTopPx,
        safeBottomPx = safeBottomPx,
        scope = scope,
        onDragStart = {
            showQuickMenu = false
            appComponent.setRobotIsDragging(true)
        },
        onSettlePosition = { percentX, percentY ->
            appComponent.setRobotOffsetPercent(percentX, percentY)
            appComponent.setRobotIsDragging(false)
            appComponent.setRobotHasBeenDragged(true)
        },
        onDragCancel = {
            appComponent.setRobotIsDragging(false)
        },
        haptic = haptic,
    )

    val isStreaming = streamingMessage != null
    val isDraggingOrFlinging = robotState.isDragging || dragState.isFlinging

    LaunchedEffect(isDraggingOrFlinging, isStreaming, robotState.visible) {
        if (isDraggingOrFlinging || isStreaming || !robotState.visible) {
            showQuickMenu = false
        }
    }

    LaunchedEffect(showQuickMenu, robotState.visible) {
        onQuickMenuOpenChange(showQuickMenu && robotState.visible)
    }

    DisposableEffect(Unit) {
        onDispose {
            onQuickMenuOpenChange(false)
        }
    }

    LaunchedEffect(clipboardBubbleToken) {
        if (clipboardBubbleToken > 0) {
            val msg = pendingClipboardBubble ?: return@LaunchedEffect
            bubbleTipState.showCustomMessage(msg)
        }
    }

    val openAiChatWithPrompt: (String) -> Unit = remember(appComponent) {
        { prompt ->
            appComponent.onNavigate(
                Screen.AITabChatScreen(
                    conversation = Conversation(
                        title = prompt.lineSequence().firstOrNull().orEmpty().take(24),
                        template = prompt,
                        entryType = AIConversationEntryType.ASSISTANT,
                    ),
                ),
            )
            AppSharedStorage.saveRobotClick()
        }
    }

    val openAiChat: () -> Unit = remember(appComponent) {
        {
            appComponent.showAIChat()
            AppSharedStorage.saveRobotClick()
        }
    }

    val activeBurstMotion = dragState.bounceMotion ?: extraBurstMotion
    val activeBurstToken = dragState.bounceToken + extraBurstToken

    AnimatedVisibility(
        visible = robotState.visible,
        enter = fadeIn(animationSpec = tween(300)) + slideInVertically(
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium,
            ),
            initialOffsetY = { -it },
        ),
        exit = fadeOut(animationSpec = tween(200)) + slideOutVertically(
            animationSpec = tween(200),
            targetOffsetY = { -it },
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { dragState.updateContainerSize(it) },
        ) {
            if (robotState.isInitialized && robotState.hasComputedInitialPosition) {
                val animatedOffset = dragState.animatedOffset(disableAnimation = false)
                val kitesOnLeft = resolveKitesOnLeft(
                    containerWidth = dragState.containerSize.width,
                    anchorTopLeftX = animatedOffset.x,
                    anchorWidth = dragState.robotSize.width,
                )

                // 1. 「放风筝」漂浮快捷菜单浮层（自动散落屏幕空白处，带 AlertDialog 同款压暗遮罩）
                AnchoredKiteQuickMenuOverlay(
                    expanded = showQuickMenu,
                    containerSize = dragState.containerSize,
                    safeTopPx = safeTopPx,
                    safeBottomPx = safeBottomPx,
                    anchorTopLeft = animatedOffset,
                    anchorSize = dragState.robotSize,
                    onDismiss = { showQuickMenu = false },
                    onAction = { actionType ->
                        showQuickMenu = false
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        when (actionType) {
                            AssistantQuickActionType.NOTE -> appComponent.onNavigate(Screen.CreateNote())
                            AssistantQuickActionType.TODO -> appComponent.onNavigate(Screen.MarkTodoRouter())
                            AssistantQuickActionType.SCAN -> appComponent.onNavigate(Screen.ScanCode)
                            AssistantQuickActionType.TRANSLATE -> appComponent.onNavigate(Screen.Translator())
                            AssistantQuickActionType.DAILY_WHISPER -> appComponent.onNavigate(Screen.DailyWhisper)
                            AssistantQuickActionType.CLIPBOARD -> {
                                val clipMsg = ClipboardAssistantInspector.inspectOnDoubleTap(
                                    onOpenAiChat = openAiChat,
                                    onOpenAiChatWithPrompt = openAiChatWithPrompt,
                                )
                                if (clipMsg != null) {
                                    extraBurstMotion = RobotMotion.HappyJump
                                    extraBurstToken += 1
                                    pendingClipboardBubble = clipMsg
                                    clipboardBubbleToken += 1
                                } else {
                                    scope.launch { AppToastHost.showToast(clipboardEmptyToast) }
                                }
                            }
                            AssistantQuickActionType.SWITCH_SKIN -> {
                                AssistantAvatarRegistry.cycleNext()
                                extraBurstMotion = RobotMotion.HappyJump
                                extraBurstToken += 1
                            }
                            AssistantQuickActionType.HIDE -> {
                                appComponent.dismissRobot()
                                scope.launch { AppToastHost.showToast(hiddenToastMessage) }
                            }
                        }
                    },
                )

                // 2. 纯净的悬浮助手本体（不含气泡占位高度，四边碰撞精准贴合安全区）
                FloatingRobot(
                    robotState = robotState,
                    isOutsideChatView = isOutsideChatView,
                    streamingMessage = streamingMessage,
                    isDragging = isDraggingOrFlinging,
                    dragDirectionX = dragState.dragDirectionX,
                    dragDirectionY = dragState.dragDirectionY,
                    dragSpeed = dragState.dragSpeed,
                    externalBurstMotion = activeBurstMotion,
                    externalBurstToken = activeBurstToken,
                    isQuickMenuOpen = showQuickMenu,
                    kitesOnLeft = kitesOnLeft,
                    bubbleTipState = bubbleTipState,
                    onLongPress = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        showQuickMenu = !showQuickMenu
                    },
                    onRobotClick = {
                        if (showQuickMenu) {
                            showQuickMenu = false
                        } else {
                            openAiChat()
                        }
                    },
                    modifier = Modifier
                        .offset { animatedOffset }
                        .onSizeChanged { dragState.updateRobotSize(it) }
                        .pointerInput(Unit) {
                            val velocityTracker = VelocityTracker()
                            var trackedPosition = Offset.Zero
                            detectDragGestures(
                                onDragStart = {
                                    velocityTracker.resetTracking()
                                    trackedPosition = Offset.Zero
                                    dragState.onDragStart()
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    trackedPosition += dragAmount
                                    velocityTracker.addPosition(
                                        timeMillis = change.uptimeMillis,
                                        position = trackedPosition,
                                    )
                                    dragState.onDrag(dragAmount)
                                },
                                onDragEnd = {
                                    val velocity = velocityTracker.calculateVelocity()
                                    dragState.onDragEnd(velocity.x, velocity.y)
                                },
                                onDragCancel = {
                                    velocityTracker.resetTracking()
                                    dragState.onDragCancel()
                                },
                            )
                        },
                )

                // 3. 四向自适应独立说话气泡浮层（不受机器人宽度限制，自动上下翻转防出屏）
                val bubbleText = when {
                    streamingMessage == null -> bubbleTipState.currentMessage
                    streamingMessage.isEmpty() -> streamingPlaceholder
                    else -> streamingMessage
                }
                val bubbleVisible = !showQuickMenu && !isDraggingOrFlinging && (isStreaming || bubbleTipState.isVisible)
                val bubbleOnClick = if (isStreaming) openAiChat else bubbleTipState.currentAction

                AnchoredSpeechBubbleOverlay(
                    visible = bubbleVisible,
                    text = bubbleText,
                    isStreaming = isStreaming,
                    containerSize = dragState.containerSize,
                    safeTopPx = safeTopPx,
                    safeBottomPx = safeBottomPx,
                    anchorTopLeft = animatedOffset,
                    anchorSize = dragState.robotSize,
                    onClick = bubbleOnClick,
                )
            }
        }
    }
}

@Composable
private fun rememberRobotDragState(
    robotState: RobotState,
    safeTopPx: Float,
    safeBottomPx: Float,
    scope: CoroutineScope,
    onDragStart: () -> Unit,
    onSettlePosition: (Float, Float) -> Unit,
    onDragCancel: () -> Unit,
    haptic: HapticFeedback,
) = remember(scope) {
    RobotDragState(
        scope = scope,
        onDragStart = onDragStart,
        onSettlePosition = onSettlePosition,
        onDragCancel = onDragCancel,
        haptic = haptic,
    )
}.apply {
    LaunchedEffect(robotState) {
        updateRobotState(robotState)
    }
    LaunchedEffect(safeTopPx, safeBottomPx) {
        updateSafeInsets(safeTopPx, safeBottomPx)
    }
}

private class RobotDragState(
    private val scope: CoroutineScope,
    private val onDragStart: () -> Unit,
    private val onSettlePosition: (Float, Float) -> Unit,
    private val onDragCancel: () -> Unit,
    private val haptic: HapticFeedback,
) {
    private val physicsConfig = FloatingPhysicsConfig()
    private var flingJob: Job? = null

    private var currentRobotState by mutableStateOf(RobotState())

    var containerSize by mutableStateOf(IntSize.Zero)
        private set

    var robotSize by mutableStateOf(IntSize.Zero)
        private set

    private var safeTopPx by mutableFloatStateOf(0f)
    private var safeBottomPx by mutableFloatStateOf(0f)

    private var dragOffsetX by mutableFloatStateOf(0f)
    private var dragOffsetY by mutableFloatStateOf(0f)

    /** 惯性甩动进行中标记：此时直接按物理引擎逐帧坐标渲染 */
    var isFlinging by mutableStateOf(false)
        private set

    private var physicsX by mutableFloatStateOf(0f)
    private var physicsY by mutableFloatStateOf(0f)

    /** 低通滤波后的拖动/滑行方向与步频，驱动机器人走路前倾与眼球注视 */
    private var smoothedDx = 0f
    private var smoothedDy = 0f

    var dragDirectionX by mutableFloatStateOf(0f)
        private set
    var dragDirectionY by mutableFloatStateOf(0f)
        private set
    var dragSpeed by mutableFloatStateOf(1f)
        private set

    /** 撞击四边安全区反弹时向机器人派发受惊回弹动作 */
    var bounceMotion by mutableStateOf<RobotMotion?>(null)
        private set
    var bounceToken by mutableIntStateOf(0)
        private set

    private var pendingDragEnd by mutableStateOf(false)
    private var lastOffsetXPercent by mutableFloatStateOf(Float.NaN)
    private var lastOffsetYPercent by mutableFloatStateOf(Float.NaN)

    private val isDirectPositioning by derivedStateOf {
        currentRobotState.isDragging || isFlinging || pendingDragEnd
    }

    private fun dragSafeBounds(): FloatingPhysicsBounds {
        val maxX = (containerSize.width - robotSize.width).toFloat().coerceAtLeast(0f)
        // 扣除机器人画布顶部的透明留白，允许视觉头顶贴近或微探顶部状态栏区域
        val minY = (safeTopPx - robotSize.height * ASSISTANT_VISUAL_HEAD_TOP_FRACTION).coerceAtLeast(0f)
        val maxY = (containerSize.height - safeBottomPx - robotSize.height).toFloat().coerceAtLeast(minY)
        return FloatingPhysicsBounds(
            minX = 0f,
            maxX = maxX,
            minY = minY,
            maxY = maxY,
        )
    }

    private val offsetX by derivedStateOf {
        if (containerSize.width > 0 && robotSize.width > 0) {
            val minX = -robotSize.width / 2f
            val maxX = containerSize.width - robotSize.width / 2f
            val range = maxX - minX
            val raw = (minX + range * currentRobotState.offsetXPercent).coerceIn(minX, maxX)
            if (currentRobotState.hasBeenDragged) {
                raw.coerceIn(0f, (containerSize.width - robotSize.width).toFloat().coerceAtLeast(0f))
            } else {
                raw
            }
        } else 0f
    }

    private val offsetY by derivedStateOf {
        if (containerSize.height > 0 && robotSize.height > 0) {
            val minY = -robotSize.height / 2f
            val maxY = containerSize.height - robotSize.height / 2f
            val range = maxY - minY
            val raw = (minY + range * currentRobotState.offsetYPercent).coerceIn(minY, maxY)
            if (currentRobotState.hasBeenDragged) {
                val bounds = dragSafeBounds()
                raw.coerceIn(bounds.minY, bounds.maxY)
            } else {
                raw
            }
        } else 0f
    }

    @Composable
    fun animatedOffset(disableAnimation: Boolean): IntOffset {
        if (isFlinging) {
            return IntOffset(physicsX.roundToInt(), physicsY.roundToInt())
        }
        if (isDirectPositioning) {
            val bounds = dragSafeBounds()
            val clampedX = if (containerSize.width > 0 && robotSize.width > 0) {
                (offsetX + dragOffsetX).coerceIn(bounds.minX, bounds.maxX)
            } else {
                offsetX + dragOffsetX
            }
            val clampedY = if (containerSize.height > 0 && robotSize.height > 0) {
                (offsetY + dragOffsetY).coerceIn(bounds.minY, bounds.maxY)
            } else {
                offsetY + dragOffsetY
            }
            return IntOffset(clampedX.roundToInt(), clampedY.roundToInt())
        }
        if (disableAnimation) {
            return IntOffset(offsetX.roundToInt(), offsetY.roundToInt())
        }

        if (!currentRobotState.hasBeenDragged) {
            return IntOffset(offsetX.roundToInt(), offsetY.roundToInt())
        }
        val x by animateFloatAsState(
            targetValue = offsetX,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium,
            ),
            label = "offsetX",
        )
        val y by animateFloatAsState(
            targetValue = offsetY,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium,
            ),
            label = "offsetY",
        )
        return IntOffset(x.roundToInt(), y.roundToInt())
    }

    fun updateContainerSize(size: IntSize) {
        containerSize = size
    }

    fun updateRobotSize(size: IntSize) {
        robotSize = size
    }

    fun updateSafeInsets(topPx: Float, bottomPx: Float) {
        safeTopPx = topPx
        safeBottomPx = bottomPx
    }

    fun updateRobotState(state: RobotState) {
        currentRobotState = state

        if (pendingDragEnd) {
            val xChanged = lastOffsetXPercent.isNaN() || lastOffsetXPercent != state.offsetXPercent
            val yChanged = lastOffsetYPercent.isNaN() || lastOffsetYPercent != state.offsetYPercent
            if (xChanged || yChanged) {
                pendingDragEnd = false
                dragOffsetX = 0f
                dragOffsetY = 0f
            }
        }
        lastOffsetXPercent = state.offsetXPercent
        lastOffsetYPercent = state.offsetYPercent
    }

    fun onDragStart() {
        if (isFlinging) {
            flingJob?.cancel()
            isFlinging = false
            dragOffsetX = physicsX - offsetX
            dragOffsetY = physicsY - offsetY
        } else {
            dragOffsetX = 0f
            dragOffsetY = 0f
        }
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        onDragStart.invoke()
        pendingDragEnd = false
        resetDragMotion()
    }

    fun onDrag(dragAmount: Offset) {
        dragOffsetX += dragAmount.x
        dragOffsetY += dragAmount.y

        smoothedDx = smoothedDx * 0.65f + dragAmount.x * 0.35f
        smoothedDy = smoothedDy * 0.65f + dragAmount.y * 0.35f
        dragDirectionX = (smoothedDx / 16f).coerceIn(-1f, 1f)
        dragDirectionY = (smoothedDy / 16f).coerceIn(-1f, 1f)
        dragSpeed = (0.95f + hypot(smoothedDx, smoothedDy) / 22f).coerceIn(0.9f, 2.2f)
    }

    fun onDragEnd(velocityX: Float, velocityY: Float) {
        if (containerSize.width <= 0 || containerSize.height <= 0 || robotSize.width <= 0 || robotSize.height <= 0) {
            resetDragMotion()
            onDragCancel.invoke()
            return
        }

        val bounds = dragSafeBounds()
        val startX = (offsetX + dragOffsetX).coerceIn(bounds.minX, bounds.maxX)
        val startY = (offsetY + dragOffsetY).coerceIn(bounds.minY, bounds.maxY)

        physicsX = startX
        physicsY = startY
        isFlinging = true

        flingJob?.cancel()
        flingJob = scope.launch {
            runFloatingFlingPhysics(
                startX = startX,
                startY = startY,
                initialVx = velocityX,
                initialVy = velocityY,
                bounds = bounds,
                config = physicsConfig,
                onStep = { x, y, vx, vy ->
                    physicsX = x
                    physicsY = y
                    dragDirectionX = (vx / 900f).coerceIn(-1f, 1f)
                    dragDirectionY = (vy / 900f).coerceIn(-1f, 1f)
                    dragSpeed = (1.0f + hypot(vx, vy) / 1400f).coerceIn(0.95f, 2.4f)
                },
                onBounce = { impactDirX, impactDirY ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    bounceMotion = RobotMotion.Bounced(
                        impactDirectionX = impactDirX,
                        impactDirectionY = impactDirY,
                    )
                    bounceToken += 1
                },
                onSettle = { finalX, finalY ->
                    val minX = -robotSize.width / 2f
                    val maxX = containerSize.width - robotSize.width / 2f
                    val xRange = (maxX - minX).takeIf { it > 0f } ?: 1f

                    val minY = -robotSize.height / 2f
                    val maxY = containerSize.height - robotSize.height / 2f
                    val yRange = (maxY - minY).takeIf { it > 0f } ?: 1f

                    val percentX = ((finalX - minX) / xRange).coerceIn(0f, 1f)
                    val percentY = ((finalY - minY) / yRange).coerceIn(0f, 1f)

                    dragOffsetX = finalX - offsetX
                    dragOffsetY = finalY - offsetY
                    isFlinging = false
                    pendingDragEnd = true
                    resetDragMotion()
                    onSettlePosition(percentX, percentY)
                },
            )
        }
    }

    fun onDragCancel() {
        flingJob?.cancel()
        isFlinging = false
        onDragCancel.invoke()
        pendingDragEnd = false
        dragOffsetX = 0f
        dragOffsetY = 0f
        resetDragMotion()
    }

    private fun resetDragMotion() {
        smoothedDx = 0f
        smoothedDy = 0f
        dragDirectionX = 0f
        dragDirectionY = 0f
        dragSpeed = 1f
    }
}
