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
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.t8rin.modalsheet.PopupOverlayRoles
import com.shifenmiao.common.logic.AppComponent
import com.shifenmiao.common.robot.AssistantAvatarRegistry
import com.shifenmiao.common.robot.FloatingPhysicsBounds
import com.shifenmiao.common.robot.FloatingPhysicsConfig
import com.shifenmiao.common.robot.FloatingRobot
import com.shifenmiao.common.robot.RobotMotion
import com.shifenmiao.common.robot.rememberBubbleTipState
import com.shifenmiao.common.robot.runFloatingFlingPhysics
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.model.state.RobotState
import com.shifenmiao.storage.AppSharedStorage
import com.wanbaohe.common.robot.ASSISTANT_VISUAL_HEAD_TOP_FRACTION
import com.wanbaohe.common.robot.AnchoredKiteQuickMenuOverlay
import com.wanbaohe.common.robot.AnchoredSpeechBubbleOverlay
import com.wanbaohe.common.robot.AssistantKiteAction
import com.wanbaohe.common.robot.resolveKitesOnLeft
import com.wanbaohe.core.ui.utils.helper.AppToastHost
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
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val safeInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
    val safeTopPx = safeInsets.getTop(density).toFloat()
    val safeBottomPx = safeInsets.getBottom(density).toFloat()

    val bubbleTipState = rememberBubbleTipState()
    val streamingPlaceholder = stringResource(id = CoreR.string.robot_bubble_streaming)
    val hiddenToastMessage = stringResource(id = CoreR.string.robot_hidden_toast)

    var showQuickMenu by remember { mutableStateOf(false) }
    var extraBurstMotion by remember { mutableStateOf<RobotMotion?>(null) }
    var extraBurstToken by remember { mutableIntStateOf(0) }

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

    val openAiChat: () -> Unit = remember(appComponent) {
        {
            appComponent.showAIChat()
            AppSharedStorage.saveRobotClick()
        }
    }

    val activeBurstMotion = dragState.bounceMotion ?: extraBurstMotion
    val activeBurstToken = dragState.bounceToken + extraBurstToken

    // 用普通 Box + LocalWindowInfo 首帧同步获取容器尺寸，既避免 BoxWithConstraints 的 SubcomposeLayout 启动开销，
    // 又消除 onSizeChanged 滞后 1 帧导致的 (0, 0) 闪跳；初值对齐 windowContainerSize 可避免冷启首帧额外重组。
    val windowContainerSize = LocalWindowInfo.current.containerSize
    var containerSize by remember(windowContainerSize) { mutableStateOf(windowContainerSize) }
    val isReadyToShow = robotState.visible &&
        robotState.isInitialized &&
        robotState.hasComputedInitialPosition &&
        containerSize.width > 0 &&
        containerSize.height > 0

    Box(
        modifier = Modifier
            .fillMaxSize()
            .semantics { testTag = PopupOverlayRoles.AUTOMATION_IGNORE_SEMANTICS_TAG }
            .onSizeChanged { size ->
                if (size.width > 0 && size.height > 0 && containerSize != size) {
                    containerSize = size
                }
            },
    ) {
        // 直接在目标停靠位淡入淡出，彻底取消顶部飞入/飞出弹跳动画
        AnimatedVisibility(
            visible = isReadyToShow,
            enter = fadeIn(animationSpec = tween(160)),
            exit = fadeOut(animationSpec = tween(120)),
        ) {
            val animatedDockScale by animateFloatAsState(
                targetValue = if (isDraggingOrFlinging) 1f else robotState.scale.coerceIn(0.45f, 1.2f),
                animationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
                label = "robot_dock_scale",
            )
            val effectiveSize = robotState.size * animatedDockScale
            val effectiveSizePx = with(density) { effectiveSize.roundToPx() }.coerceAtLeast(1)
            val robotSize = IntSize(effectiveSizePx, effectiveSizePx)

            dragState.syncFrameMetrics(
                robotState = robotState,
                containerSize = containerSize,
                robotSize = robotSize,
                safeTopPx = safeTopPx,
                safeBottomPx = safeBottomPx,
            )

            Box(modifier = Modifier.fillMaxSize()) {
                val animatedOffset = dragState.animatedOffset(
                    robotState = robotState,
                    containerSize = containerSize,
                    robotSize = robotSize,
                    safeTopPx = safeTopPx,
                    safeBottomPx = safeBottomPx,
                    disableAnimation = false,
                )
                val kitesOnLeft = resolveKitesOnLeft(
                    containerWidth = containerSize.width,
                    anchorTopLeftX = animatedOffset.x,
                    anchorWidth = robotSize.width,
                )

                // 1. 「放风筝」漂浮快捷菜单浮层（自动散落屏幕空白处，带 AlertDialog 同款压暗遮罩）
                AnchoredKiteQuickMenuOverlay(
                    expanded = showQuickMenu,
                    containerSize = containerSize,
                    safeTopPx = safeTopPx,
                    safeBottomPx = safeBottomPx,
                    anchorTopLeft = animatedOffset,
                    anchorSize = robotSize,
                    onDismiss = { showQuickMenu = false },
                    onAction = { kiteAction ->
                        showQuickMenu = false
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        when (kiteAction) {
                            is AssistantKiteAction.Launch -> {
                                kiteAction.action.execute(
                                    onOpenAiChat = openAiChat,
                                    onNavigate = appComponent.onNavigate,
                                )
                            }
                            AssistantKiteAction.OpenAssistantHub -> {
                                appComponent.onNavigate(com.wanbaohe.core.ui.utils.navigation.Screen.DailyWhisper)
                            }
                            AssistantKiteAction.SwitchSkin -> {
                                AssistantAvatarRegistry.cycleNext()
                                extraBurstMotion = RobotMotion.HappyJump
                                extraBurstToken += 1
                            }
                            AssistantKiteAction.RateApp -> {
                                val failedUri = com.wanbaohe.core.ui.review.AppStoreReviewLauncher.openStore(
                                    context = context,
                                    flavor = com.shifenmiao.model.channel.FlavorType.fromName().flavorName,
                                )
                                if (failedUri != null) {
                                    scope.launch {
                                        AppToastHost.showToast(
                                            context.getString(
                                                com.t8rin.imagetoolbox.core.resources.R.string.cannot_open_uri,
                                                failedUri,
                                            )
                                        )
                                    }
                                }
                            }
                            AssistantKiteAction.Hide -> {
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
                    onRobotClick = {
                        if (showQuickMenu) {
                            showQuickMenu = false
                        } else {
                            openAiChat()
                        }
                    },
                    onLongPress = {
                        if (!isStreaming) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            showQuickMenu = !showQuickMenu
                        }
                    },
                    onCompletedBubbleClick = openAiChat,
                    effectiveSizeOverride = effectiveSize,
                    modifier = Modifier
                        .offset { animatedOffset }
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
                    containerSize = containerSize,
                    safeTopPx = safeTopPx,
                    safeBottomPx = safeBottomPx,
                    anchorTopLeft = animatedOffset,
                    anchorSize = robotSize,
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
    LaunchedEffect(robotState.offsetXPercent, robotState.offsetYPercent) {
        onRobotOffsetChanged(robotState)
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

    /** 最新帧同步快照（纯普通字段，组合期直接更新零延迟、零额外重组，供手势回调读取） */
    private var latestRobotState: RobotState = RobotState()
    private var latestContainerSize: IntSize = IntSize.Zero
    private var latestRobotSize: IntSize = IntSize.Zero
    private var latestSafeTopPx: Float = 0f
    private var latestSafeBottomPx: Float = 0f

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
    private var lastOffsetXPercent = Float.NaN
    private var lastOffsetYPercent = Float.NaN

    fun syncFrameMetrics(
        robotState: RobotState,
        containerSize: IntSize,
        robotSize: IntSize,
        safeTopPx: Float,
        safeBottomPx: Float,
    ) {
        latestRobotState = robotState
        latestContainerSize = containerSize
        latestRobotSize = robotSize
        latestSafeTopPx = safeTopPx
        latestSafeBottomPx = safeBottomPx
    }

    private fun dragSafeBounds(
        containerSize: IntSize = latestContainerSize,
        robotSize: IntSize = latestRobotSize,
        safeTopPx: Float = latestSafeTopPx,
        safeBottomPx: Float = latestSafeBottomPx,
    ): FloatingPhysicsBounds {
        val maxX = (containerSize.width - robotSize.width).toFloat().coerceAtLeast(0f)
        // 扣除机器人画布顶部的透明留白，允许视觉头顶贴近或微探顶部状态栏区域
        val minY = (safeTopPx - robotSize.height * ASSISTANT_VISUAL_HEAD_TOP_FRACTION).coerceAtLeast(0f)
        val maxY = (containerSize.height - safeBottomPx - robotSize.height).coerceAtLeast(minY)
        return FloatingPhysicsBounds(
            minX = 0f,
            maxX = maxX,
            minY = minY,
            maxY = maxY,
        )
    }

    private fun computeOffsetX(
        robotState: RobotState,
        containerSize: IntSize,
        robotSize: IntSize,
    ): Float {
        if (containerSize.width <= 0 || robotSize.width <= 0) return 0f
        val minX = -robotSize.width / 2f
        val maxX = containerSize.width - robotSize.width / 2f
        val range = maxX - minX
        val raw = (minX + range * robotState.offsetXPercent).coerceIn(minX, maxX)
        return if (robotState.hasBeenDragged) {
            raw.coerceIn(0f, (containerSize.width - robotSize.width).toFloat().coerceAtLeast(0f))
        } else {
            raw
        }
    }

    private fun computeOffsetY(
        robotState: RobotState,
        containerSize: IntSize,
        robotSize: IntSize,
        safeTopPx: Float,
        safeBottomPx: Float,
    ): Float {
        if (containerSize.height <= 0 || robotSize.height <= 0) return 0f
        val minY = -robotSize.height / 2f
        val maxY = containerSize.height - robotSize.height / 2f
        val range = maxY - minY
        val raw = (minY + range * robotState.offsetYPercent).coerceIn(minY, maxY)
        return if (robotState.hasBeenDragged) {
            val bounds = dragSafeBounds(containerSize, robotSize, safeTopPx, safeBottomPx)
            raw.coerceIn(bounds.minY, bounds.maxY)
        } else {
            raw
        }
    }

    @Composable
    fun animatedOffset(
        robotState: RobotState,
        containerSize: IntSize,
        robotSize: IntSize,
        safeTopPx: Float,
        safeBottomPx: Float,
        disableAnimation: Boolean,
    ): IntOffset {
        val offsetX = computeOffsetX(robotState, containerSize, robotSize)
        val offsetY = computeOffsetY(robotState, containerSize, robotSize, safeTopPx, safeBottomPx)

        if (isFlinging) {
            return IntOffset(physicsX.roundToInt(), physicsY.roundToInt())
        }
        val isDirectPositioning = robotState.isDragging || isFlinging || pendingDragEnd
        if (isDirectPositioning) {
            val bounds = dragSafeBounds(containerSize, robotSize, safeTopPx, safeBottomPx)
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
        if (disableAnimation || !robotState.hasBeenDragged) {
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

    fun updateSafeInsets(topPx: Float, bottomPx: Float) {
        latestSafeTopPx = topPx
        latestSafeBottomPx = bottomPx
    }

    fun onRobotOffsetChanged(state: RobotState) {
        latestRobotState = state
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
        val currentOffsetX = computeOffsetX(latestRobotState, latestContainerSize, latestRobotSize)
        val currentOffsetY = computeOffsetY(
            latestRobotState,
            latestContainerSize,
            latestRobotSize,
            latestSafeTopPx,
            latestSafeBottomPx,
        )
        if (isFlinging) {
            flingJob?.cancel()
            isFlinging = false
            dragOffsetX = physicsX - currentOffsetX
            dragOffsetY = physicsY - currentOffsetY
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
        val containerSize = latestContainerSize
        val robotSize = latestRobotSize
        if (containerSize.width <= 0 || containerSize.height <= 0 || robotSize.width <= 0 || robotSize.height <= 0) {
            resetDragMotion()
            onDragCancel.invoke()
            return
        }

        val currentOffsetX = computeOffsetX(latestRobotState, containerSize, robotSize)
        val currentOffsetY = computeOffsetY(
            latestRobotState,
            containerSize,
            robotSize,
            latestSafeTopPx,
            latestSafeBottomPx,
        )
        val bounds = dragSafeBounds(containerSize, robotSize, latestSafeTopPx, latestSafeBottomPx)
        val startX = (currentOffsetX + dragOffsetX).coerceIn(bounds.minX, bounds.maxX)
        val startY = (currentOffsetY + dragOffsetY).coerceIn(bounds.minY, bounds.maxY)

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
                    val settleContainer = latestContainerSize
                    val settleRobot = latestRobotSize
                    val minX = -settleRobot.width / 2f
                    val maxX = settleContainer.width - settleRobot.width / 2f
                    val xRange = (maxX - minX).takeIf { it > 0f } ?: 1f

                    val minY = -settleRobot.height / 2f
                    val maxY = settleContainer.height - settleRobot.height / 2f
                    val yRange = (maxY - minY).takeIf { it > 0f } ?: 1f

                    val percentX = ((finalX - minX) / xRange).coerceIn(0f, 1f)
                    val percentY = ((finalY - minY) / yRange).coerceIn(0f, 1f)

                    val baseOffsetX = computeOffsetX(latestRobotState, settleContainer, settleRobot)
                    val baseOffsetY = computeOffsetY(
                        latestRobotState,
                        settleContainer,
                        settleRobot,
                        latestSafeTopPx,
                        latestSafeBottomPx,
                    )
                    dragOffsetX = finalX - baseOffsetX
                    dragOffsetY = finalY - baseOffsetY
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
