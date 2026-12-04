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

package com.wanbaohe.app.service

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.Choreographer
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.shifenmiao.common.robot.ActiveAssistantAvatar
import com.shifenmiao.common.robot.AssistantAvatarRegistry
import com.shifenmiao.common.robot.AssistantBubbleMessage
import com.shifenmiao.common.robot.ClipboardAssistantInspector
import com.shifenmiao.common.robot.FloatingFlingStepResult
import com.shifenmiao.common.robot.FloatingFlingStepper
import com.shifenmiao.common.robot.FloatingPhysicsBounds
import com.shifenmiao.common.robot.FloatingPhysicsConfig
import com.shifenmiao.common.robot.RobotMotion
import com.t8rin.imagetoolbox.core.settings.domain.model.SettingsState
import com.t8rin.imagetoolbox.core.settings.presentation.model.toUiState
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.t8rin.logger.Logger.makeLog
import com.wanbaohe.common.robot.ASSISTANT_STREAMING_HEAD_TOP_FRACTION
import com.wanbaohe.common.robot.ASSISTANT_VISUAL_BOTTOM_FRACTION
import com.wanbaohe.common.robot.ASSISTANT_VISUAL_HEAD_TOP_FRACTION
import com.wanbaohe.common.robot.AdaptiveSpeechBubble
import com.wanbaohe.common.robot.AssistantKiteQuickMenuStage
import com.wanbaohe.common.robot.AssistantLiveStatusBus
import com.wanbaohe.common.robot.AssistantQuickActionType
import com.wanbaohe.common.robot.kiteHoldingPoseModifier
import com.wanbaohe.common.robot.resolveKitesOnLeft
import com.wanbaohe.core.ui.widget.enhanced.OverlayScrimAlpha
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import com.shifenmiao.core.R as CoreR
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * 悬浮窗专用 LifecycleOwner + SavedStateRegistryOwner。
 * 支持在贴边休眠或熄屏时切到 STOPPED 暂停 Compose Recomposer 帧循环，唤醒时恢复 RESUMED，显著降低待机功耗。
 */
private class OverlayLifecycleOwner : LifecycleOwner, SavedStateRegistryOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    private var created = false
    private var destroyed = false
    private var paused = false

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    fun onCreate() {
        if (created || destroyed) return
        created = true
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    fun pauseRendering() {
        if (!created || destroyed || paused) return
        paused = true
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
    }

    fun resumeRendering() {
        if (!created || destroyed || !paused) return
        paused = false
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    fun onDestroy() {
        if (!created || destroyed) return
        destroyed = true
        if (!paused) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        }
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
    }
}

/**
 * 跨所有 App 的系统级悬浮助手服务（SYSTEM_ALERT_WINDOW + specialUse 前台保活）。
 *
 * 与应用内悬浮助手共享同一套视觉、手势与状态流：
 * - 复用 [AssistantKiteQuickMenuStage]（统一 8 键 Glass 放风筝漂浮菜单 + 全屏模糊遮罩 + 收起动画完成后缩窗防闪跳）；
 * - 独立悬浮气泡窗口复用 [AdaptiveSpeechBubble]（不挤占机器人窗口尺寸，四向自适应防出屏，实时订阅 [AssistantLiveStatusBus]）；
 * - 缓存屏幕安全尺寸、按 Choreographer 合批拖拽 IPC、支持平滑贴边半隐藏（首点探出、再点进对话）及熄屏/贴边严格停帧省电。
 */
class FloatingRobotService : Service() {
    private lateinit var windowManager: WindowManager
    private lateinit var robotView: View
    private lateinit var layoutParams: WindowManager.LayoutParams

    /** 独立的气泡悬浮窗，与机器人窗口解耦，避免气泡推挤机器人或越界 */
    private lateinit var bubbleView: View
    private lateinit var bubbleLayoutParams: WindowManager.LayoutParams
    private var bubbleMeasuredW = 0
    private var bubbleMeasuredH = 0
    private var bubbleArrowOnBottom by mutableStateOf(true)
    private var bubbleArrowXFraction by mutableFloatStateOf(0.5f)
    private var isDraggingOrFlinging by mutableStateOf(false)

    private val mainHandler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val physicsConfig = FloatingPhysicsConfig()
    private var overlayLifecycleOwner: OverlayLifecycleOwner? = null

    /** 缓存父窗口可用安全区尺寸与物理全屏/状态栏边距，仅在创建与旋屏时更新，避免 ACTION_MOVE 每帧查 WindowManager */
    private var cachedUsableW = 1
    private var cachedUsableH = 1
    private var cachedFullW = 1
    private var cachedFullH = 1
    private var cachedTopInsetPx = 0
    private var cachedBottomInsetPx = 0

    private var initialX = 0
    private var initialY = 0
    private var initialTouchX = 0f
    private var initialTouchY = 0f
    private var isMoving = false
    private var longPressTriggered = false
    private var tappedWhilePeeked = false
    private var velocityTracker: VelocityTracker? = null

    private var currentMotion by mutableStateOf<RobotMotion>(RobotMotion.Idle)
    private var showQuickMenu by mutableStateOf(false)
    private var menuWindowExpanded by mutableStateOf(false)
    private var menuScreenSize by mutableStateOf(IntSize.Zero)
    private var menuAnchorScreenOffset by mutableStateOf(IntOffset.Zero)
    private var menuSafeTopPx by mutableFloatStateOf(0f)
    private var menuSafeBottomPx by mutableFloatStateOf(0f)
    private var menuWindowBlurActive by mutableStateOf(false)
    private var isPeekedAtEdge by mutableStateOf(false)
    private var peekOnRightEdge = true
    private var isScreenInteractive = true

    /** 跨 App 气泡状态（承载剪贴板洞察 / AI 完成提示，AI 流式进度直接来自 AssistantLiveStatusBus） */
    private var overlayBubbleText by mutableStateOf<String?>(null)
    private var overlayBubbleAction by mutableStateOf<(() -> Unit)?>(null)
    private var bubbleDismissRunnable: Runnable? = null

    /** 展开径向菜单前记录的机器人原始左上角坐标，收起动画结束后平滑还原 */
    private var collapsedOriginX: Int? = null
    private var collapsedOriginY: Int? = null

    private var flingFrameCallback: Choreographer.FrameCallback? = null
    private var dragFrameCallback: Choreographer.FrameCallback? = null
    private var pendingDragX: Int? = null
    private var pendingDragY: Int? = null
    private var peekAnimator: ValueAnimator? = null
    private var longPressRunnable: Runnable? = null
    private var idlePeekRunnable: Runnable? = null
    private var burstResetRunnable: Runnable? = null
    private var lastCompletionToken = 0

    private val screenStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    isScreenInteractive = false
                    updateRenderingPowerState()
                }
                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> {
                    isScreenInteractive = true
                    updateRenderingPowerState()
                }
            }
        }
    }

    companion object {
        const val EXTRA_QUICK_ACTION = "onebox_floating_robot_quick_action"
        const val EXTRA_CLIPBOARD_PROMPT = "onebox_floating_robot_clipboard_prompt"
        const val ACTION_AI_CHAT = "ai_chat"
        const val ACTION_AI_CHAT_WITH_PROMPT = "ai_chat_with_prompt"
        const val ACTION_NOTE = "note"
        const val ACTION_TODO = "todo"
        const val ACTION_SCAN = "scan"
        const val ACTION_PROMPT = "prompt"
        const val ACTION_TRANSLATE = "translate"
        const val ACTION_DAILY_WHISPER = "daily_whisper"

        private const val ACTION_CLOSE_SERVICE = "com.wanbaohe.app.action.CLOSE_FLOATING_ROBOT"
        private const val CHANNEL_ID = "floating_robot_channel"
        private const val NOTIFICATION_ID = 2048

        private const val COLLAPSED_SIZE_DP = 104
        private const val IDLE_PEEK_DELAY_MS = 5_000L
        private const val LONG_PRESS_TIMEOUT_MS = 450L
        private const val MOVE_SLOP_PX = 12f

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        @Volatile
        private var pendingEnableAfterPermission: Boolean = false

        /** 运行时检测当前渠道是否保留了悬浮窗服务（Google Play 渠道经 Manifest 裁剪返回 false） */
        fun isOverlaySupported(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
            val serviceIntent = Intent(context, FloatingRobotService::class.java)
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.resolveService(
                    serviceIntent,
                    PackageManager.ResolveInfoFlags.of(0),
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.resolveService(serviceIntent, 0)
            }
            return resolved != null
        }

        fun hasOverlayPermission(context: Context): Boolean = Settings.canDrawOverlays(context)

        fun canShowAiProgressOverlay(context: Context): Boolean =
            isOverlaySupported(context) && hasOverlayPermission(context)

        /** 引导用户前往系统悬浮窗权限设置页 */
        fun requestOverlayPermission(context: Context) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}"),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
        }

        fun setFloatingRobotEnabled(context: Context, enabled: Boolean): Boolean {
            if (!isOverlaySupported(context)) return false
            val intent = Intent(context, FloatingRobotService::class.java)
            if (!enabled) {
                pendingEnableAfterPermission = false
                context.stopService(intent)
                _isRunning.value = false
                return false
            }
            if (!hasOverlayPermission(context)) {
                pendingEnableAfterPermission = true
                makeLog { "Missing overlay permission, opening system settings" }
                requestOverlayPermission(context)
                return false
            }
            pendingEnableAfterPermission = false
            return startServiceSafely(context, intent)
        }

        /** AI 聊天退后台时，若已有悬浮窗权限则优先拉起悬浮窗展示进度（不弹权限页） */
        fun ensureRunningForAiProgress(context: Context): Boolean {
            if (!canShowAiProgressOverlay(context)) return false
            if (_isRunning.value) return true
            return startServiceSafely(context, Intent(context, FloatingRobotService::class.java))
        }

        /** 授权页返回 ON_RESUME 时调用：若已拿到悬浮窗权限则自动拉起服务 */
        fun resumePendingEnableIfGranted(context: Context): Boolean {
            if (!pendingEnableAfterPermission || !isOverlaySupported(context)) return false
            if (!hasOverlayPermission(context)) return false
            pendingEnableAfterPermission = false
            return startServiceSafely(context, Intent(context, FloatingRobotService::class.java))
        }

        private fun startServiceSafely(context: Context, intent: Intent): Boolean {
            return runCatching {
                ContextCompat.startForegroundService(context, intent)
                true
            }.getOrElse {
                makeLog { "Failed to start FloatingRobotService: ${it.message}" }
                _isRunning.value = false
                false
            }
        }

        fun toggleFloatingRobot(context: Context) {
            setFloatingRobotEnabled(context, !_isRunning.value)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        isScreenInteractive = (getSystemService(POWER_SERVICE) as? PowerManager)?.isInteractive ?: true
        refreshUsableParentSizeCache()
        ensureNotificationChannel()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        runCatching { registerReceiver(screenStateReceiver, filter) }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        makeLog { "FloatingRobotService onStartCommand" }
        if (intent?.action == ACTION_CLOSE_SERVICE) {
            stopSelf()
            return START_NOT_STICKY
        }

        startForegroundSafely()

        if (!hasOverlayPermission(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (::robotView.isInitialized) {
            _isRunning.value = true
            updateRenderingPowerState()
            return START_STICKY
        }

        refreshUsableParentSizeCache()
        val bounds = currentPhysicsBounds()
        val overlayWindowType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType,
            baseWindowFlags(),
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (cachedUsableW * 0.72f).roundToInt().coerceIn(bounds.minX.roundToInt(), bounds.maxX.roundToInt())
            y = (48 * resources.displayMetrics.density).roundToInt()
                .coerceIn(bounds.minY.roundToInt(), bounds.maxY.roundToInt())
        }

        bubbleLayoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType,
            baseWindowFlags(),
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = layoutParams.x
            y = layoutParams.y
        }

        val lifecycleOwner = OverlayLifecycleOwner().also { it.onCreate() }
        overlayLifecycleOwner = lifecycleOwner

        val container = FrameLayout(this).apply {
            setViewTreeLifecycleOwner(lifecycleOwner)
            setViewTreeSavedStateRegistryOwner(lifecycleOwner)
        }
        val robotComposeView = ComposeView(this).apply {
            setContent {
                OverlayThemeHost {
                    val liveStatus by AssistantLiveStatusBus.status.collectAsState()
                    val isStreaming = liveStatus.isActiveOutsideChat
                    val effectiveMotion = if (isStreaming && currentMotion == RobotMotion.Idle) {
                        RobotMotion.Streaming
                    } else {
                        currentMotion
                    }
                    FloatingRobotBodyOrMenu(
                        motion = effectiveMotion,
                        menuExpanded = showQuickMenu,
                        windowExpandedForMenu = menuWindowExpanded,
                        onDismissMenu = { requestCloseQuickMenu() },
                        onCollapseMenuFinished = { finalizeQuickMenuCollapse() },
                        onAction = { actionType -> handleQuickAction(actionType) },
                    )
                }
            }
        }
        container.addView(robotComposeView)
        container.setOnTouchListener(createTouchListener())
        robotView = container

        val bubbleContainer = FrameLayout(this).apply {
            setViewTreeLifecycleOwner(lifecycleOwner)
            setViewTreeSavedStateRegistryOwner(lifecycleOwner)
            visibility = View.GONE
        }
        val bubbleComposeView = ComposeView(this).apply {
            setContent {
                OverlayThemeHost {
                    val liveStatus by AssistantLiveStatusBus.status.collectAsState()
                    val streamingPlaceholder = stringResource(CoreR.string.robot_bubble_streaming)
                    val isStreaming = liveStatus.isActiveOutsideChat
                    val streamingBubbleText = when {
                        !isStreaming -> null
                        liveStatus.streamingMessage.isNullOrBlank() -> streamingPlaceholder
                        else -> liveStatus.streamingMessage
                    }
                    val activeText = streamingBubbleText ?: overlayBubbleText
                    val shouldShow = !menuWindowExpanded && !isDraggingOrFlinging && !activeText.isNullOrBlank()
                    val activeClick: (() -> Unit)? = if (isStreaming) {
                        { launchOneBoxAction(ACTION_AI_CHAT) }
                    } else {
                        overlayBubbleAction
                    }

                    if (shouldShow && activeText != null) {
                        AdaptiveSpeechBubble(
                            text = activeText,
                            isStreaming = isStreaming,
                            arrowOnBottom = bubbleArrowOnBottom,
                            arrowCenterXFraction = bubbleArrowXFraction,
                            maxWidth = 228.dp,
                            onClick = activeClick,
                            modifier = Modifier.onSizeChanged { size ->
                                if (size.width != bubbleMeasuredW || size.height != bubbleMeasuredH) {
                                    bubbleMeasuredW = size.width
                                    bubbleMeasuredH = size.height
                                    updateBubbleWindowLayout()
                                }
                            },
                        )
                    }
                }
            }
        }
        bubbleContainer.addView(bubbleComposeView)
        bubbleView = bubbleContainer

        val addedRobot = runCatching { windowManager.addView(robotView, layoutParams) }.isSuccess
        if (!addedRobot) {
            stopSelf()
            return START_NOT_STICKY
        }
        runCatching { windowManager.addView(bubbleView, bubbleLayoutParams) }

        _isRunning.value = true
        observeLiveAiStatus()
        animateEntry()
        updateBubbleWindowVisibilityAndPosition()
        scheduleIdlePeek()

        return START_STICKY
    }

    /**
     * 为系统悬浮窗提供完整主题与 [LocalSettingsState] 宿主，
     * 确保 Glass 组件和 `ThemeCorners` 跨 App 渲染时绝不抛出 `UiSettingsState not present`。
     */
    @Composable
    private fun OverlayThemeHost(content: @Composable () -> Unit) {
        val syncedScheme by AssistantLiveStatusBus.activeColorScheme.collectAsState()
        val syncedSettings by AssistantLiveStatusBus.activeSettingsState.collectAsState()
        val fallbackScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()
        val effectiveSettings = syncedSettings ?: SettingsState.Default.toUiState()

        CompositionLocalProvider(LocalSettingsState provides effectiveSettings) {
            MaterialTheme(colorScheme = syncedScheme ?: fallbackScheme) {
                content()
            }
        }
    }

    @Composable
    private fun FloatingRobotBodyOrMenu(
        motion: RobotMotion,
        menuExpanded: Boolean,
        windowExpandedForMenu: Boolean,
        onDismissMenu: () -> Unit,
        onCollapseMenuFinished: () -> Unit,
        onAction: (AssistantQuickActionType) -> Unit,
    ) {
        if (windowExpandedForMenu) {
            val density = LocalDensity.current
            val robotPx = with(density) { COLLAPSED_SIZE_DP.dp.roundToPx() }
            val anchorSize = IntSize(robotPx, robotPx)
            val kitesOnLeft = resolveKitesOnLeft(
                containerWidth = menuScreenSize.width,
                anchorTopLeftX = menuAnchorScreenOffset.x,
                anchorWidth = robotPx,
            )
            val kitePoseBlend by animateFloatAsState(
                targetValue = if (menuExpanded) 1f else 0f,
                animationSpec = tween(durationMillis = 220),
                label = "overlay_kite_pose_blend",
            )
            val poseMod = remember(kitesOnLeft, kitePoseBlend) {
                if (kitePoseBlend > 0.01f) kiteHoldingPoseModifier(kitesOnLeft, kitePoseBlend) else null
            }

            AssistantKiteQuickMenuStage(
                expanded = menuExpanded,
                containerSize = menuScreenSize,
                safeTopPx = menuSafeTopPx,
                safeBottomPx = menuSafeBottomPx,
                anchorTopLeft = menuAnchorScreenOffset,
                anchorSize = anchorSize,
                targetScrimAlpha = if (menuWindowBlurActive) OverlayScrimAlpha else 0.5f,
                onAction = onAction,
                onDismiss = onDismissMenu,
                onCollapseFinished = onCollapseMenuFinished,
                robotOverlayContent = {
                    Box(
                        modifier = Modifier
                            .offset { menuAnchorScreenOffset }
                            .size(COLLAPSED_SIZE_DP.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onDismissMenu,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        ActiveAssistantAvatar(
                            motion = motion,
                            poseModifier = poseMod,
                            modifier = Modifier.size(COLLAPSED_SIZE_DP.dp),
                        )
                    }
                },
            )
        } else {
            Box(
                modifier = Modifier.size(COLLAPSED_SIZE_DP.dp),
                contentAlignment = Alignment.Center,
            ) {
                ActiveAssistantAvatar(
                    motion = motion,
                    modifier = Modifier.size(COLLAPSED_SIZE_DP.dp),
                )
            }
        }
    }

    private fun observeLiveAiStatus() {
        lastCompletionToken = AssistantLiveStatusBus.status.value.completionToken
        serviceScope.launch {
            AssistantLiveStatusBus.status.collect { status ->
                if (status.isActiveOutsideChat) {
                    cancelIdlePeek()
                    if (isPeekedAtEdge) {
                        unpeekFromEdge(animated = isScreenInteractive)
                    }
                    if (showQuickMenu) {
                        requestCloseQuickMenu()
                    }
                    updateBubbleWindowVisibilityAndPosition()
                    updateRenderingPowerState()
                } else if (status.completionToken > lastCompletionToken) {
                    lastCompletionToken = status.completionToken
                    if (isPeekedAtEdge) {
                        unpeekFromEdge(animated = isScreenInteractive)
                    }
                    triggerBurstMotion(RobotMotion.Waving, 800L)
                    showOverlayBubble(
                        text = getString(CoreR.string.robot_bubble_completed),
                        durationMs = 3000L,
                        onClick = { launchOneBoxAction(ACTION_AI_CHAT) },
                    )
                } else {
                    updateBubbleWindowVisibilityAndPosition()
                    if (!showQuickMenu && !isMoving && overlayBubbleText == null) {
                        scheduleIdlePeek()
                    }
                    updateRenderingPowerState()
                }
            }
        }
    }

    private fun handleQuickAction(actionType: AssistantQuickActionType) {
        performHaptic(HapticFeedbackConstants.CLOCK_TICK)
        requestCloseQuickMenu()
        when (actionType) {
            AssistantQuickActionType.NOTE -> {
                triggerBurstMotion(RobotMotion.HappyJump, 700L)
                launchOneBoxAction(ACTION_NOTE)
            }
            AssistantQuickActionType.TODO -> {
                triggerBurstMotion(RobotMotion.HappyJump, 700L)
                launchOneBoxAction(ACTION_TODO)
            }
            AssistantQuickActionType.SCAN -> {
                triggerBurstMotion(RobotMotion.HappyJump, 700L)
                launchOneBoxAction(ACTION_SCAN)
            }
            AssistantQuickActionType.TRANSLATE -> {
                triggerBurstMotion(RobotMotion.HappyJump, 700L)
                launchOneBoxAction(ACTION_TRANSLATE)
            }
            AssistantQuickActionType.DAILY_WHISPER -> {
                triggerBurstMotion(RobotMotion.HappyJump, 700L)
                launchOneBoxAction(ACTION_DAILY_WHISPER)
            }
            AssistantQuickActionType.CLIPBOARD -> {
                val clipMsg: AssistantBubbleMessage? = ClipboardAssistantInspector.inspectOnDoubleTap(
                    onOpenAiChat = { launchOneBoxAction(ACTION_AI_CHAT) },
                    onOpenAiChatWithPrompt = { prompt -> launchOneBoxWithPrompt(prompt) },
                )
                if (clipMsg != null) {
                    triggerBurstMotion(RobotMotion.HappyJump, 800L)
                    showOverlayBubble(
                        text = clipMsg.text,
                        durationMs = clipMsg.durationMillis,
                        onClick = clipMsg.onClick,
                    )
                } else {
                    showOverlayBubble(
                        text = getString(CoreR.string.robot_clip_empty_toast),
                        durationMs = 2400L,
                        onClick = null,
                    )
                }
            }
            AssistantQuickActionType.SWITCH_SKIN -> {
                AssistantAvatarRegistry.cycleNext()
                triggerBurstMotion(RobotMotion.HappyJump, 800L)
            }
            AssistantQuickActionType.HIDE -> {
                stopSelf()
            }
        }
    }

    private fun showOverlayBubble(
        text: String,
        durationMs: Long,
        onClick: (() -> Unit)?,
    ) {
        cancelIdlePeek()
        bubbleDismissRunnable?.let { mainHandler.removeCallbacks(it) }
        overlayBubbleText = text
        overlayBubbleAction = onClick
        updateBubbleWindowVisibilityAndPosition()
        updateRenderingPowerState()
        val dismiss = Runnable {
            overlayBubbleText = null
            overlayBubbleAction = null
            updateBubbleWindowVisibilityAndPosition()
            if (!AssistantLiveStatusBus.status.value.isActiveOutsideChat && !showQuickMenu && !isMoving) {
                scheduleIdlePeek()
            }
            updateRenderingPowerState()
        }
        bubbleDismissRunnable = dismiss
        mainHandler.postDelayed(dismiss, durationMs.coerceAtLeast(1800L))
    }

    /** 独立气泡窗口四向自适应定位：不挤压机器人、贴顶自动翻转下方、贴边夹紧且箭头指向机器人中心 */
    private fun updateBubbleWindowVisibilityAndPosition() {
        if (!::bubbleView.isInitialized) return
        val hasBubble = AssistantLiveStatusBus.status.value.isActiveOutsideChat || !overlayBubbleText.isNullOrBlank()
        val visible = hasBubble && !menuWindowExpanded && !isDraggingOrFlinging
        bubbleView.visibility = if (visible) View.VISIBLE else View.GONE
        if (visible) {
            updateBubbleWindowLayout()
        }
    }

    private fun updateBubbleWindowLayout() {
        if (!::bubbleView.isInitialized || !bubbleView.isAttachedToWindow || bubbleView.visibility != View.VISIBLE) {
            return
        }
        val density = resources.displayMetrics.density
        val robotPx = (COLLAPSED_SIZE_DP * density).roundToInt()
        val edgeMarginPx = (10 * density).roundToInt()
        val gapPx = (2 * density).roundToInt()

        val estW = if (bubbleMeasuredW > 0) bubbleMeasuredW else (180 * density).roundToInt()
        val estH = if (bubbleMeasuredH > 0) bubbleMeasuredH else (52 * density).roundToInt()

        val robotCenterX = this@FloatingRobotService.layoutParams.x + robotPx / 2f
        val maxBubbleX = (cachedUsableW - estW - edgeMarginPx).coerceAtLeast(edgeMarginPx)
        val bubbleX = (robotCenterX - estW / 2f).roundToInt().coerceIn(edgeMarginPx, maxBubbleX)

        val isStreaming = AssistantLiveStatusBus.status.value.isActiveOutsideChat
        val headTopFraction = if (isStreaming) {
            ASSISTANT_STREAMING_HEAD_TOP_FRACTION
        } else {
            ASSISTANT_VISUAL_HEAD_TOP_FRACTION
        }
        val visualHeadTopY = this@FloatingRobotService.layoutParams.y + (robotPx * headTopFraction).roundToInt()
        val visualBottomY = this@FloatingRobotService.layoutParams.y + (robotPx * ASSISTANT_VISUAL_BOTTOM_FRACTION).roundToInt()

        // 允许头顶气泡探入顶部状态栏区域（负向 Y 坐标），仅触及屏幕物理顶边时才向下翻转
        val minBubbleTopY = -cachedTopInsetPx + (4 * density).roundToInt()
        val aboveY = visualHeadTopY - estH - gapPx
        val placeAbove = aboveY >= minBubbleTopY
        val maxBubbleY = (cachedUsableH - estH - 4).coerceAtLeast(minBubbleTopY)
        val bubbleY = if (placeAbove) {
            aboveY.coerceIn(minBubbleTopY, maxBubbleY)
        } else {
            (visualBottomY + gapPx).coerceIn(4, maxBubbleY)
        }

        bubbleArrowOnBottom = placeAbove
        bubbleArrowXFraction = if (estW > 0) {
            ((robotCenterX - bubbleX) / estW.toFloat()).coerceIn(0.14f, 0.86f)
        } else {
            0.5f
        }

        bubbleLayoutParams.x = bubbleX
        bubbleLayoutParams.y = bubbleY
        runCatching { windowManager.updateViewLayout(bubbleView, bubbleLayoutParams) }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (!::robotView.isInitialized) return
        cancelFling()
        cancelPeekAnimation()
        refreshUsableParentSizeCache()
        isDraggingOrFlinging = false
        currentMotion = RobotMotion.Idle
        if (showQuickMenu || menuWindowExpanded) {
            showQuickMenu = false
            finalizeQuickMenuCollapse()
        }
        clampPositionToScreen()
        if (isPeekedAtEdge) {
            applyEdgePeekPosition(animated = false)
        } else {
            updateBubbleWindowVisibilityAndPosition()
            scheduleIdlePeek()
        }
    }

    private fun baseWindowFlags(): Int =
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS

    private fun refreshUsableParentSizeCache() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val metrics = windowManager.currentWindowMetrics
            val bounds = metrics.bounds
            val insets = metrics.windowInsets.getInsetsIgnoringVisibility(
                WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout(),
            )
            cachedFullW = bounds.width().coerceAtLeast(1)
            cachedFullH = bounds.height().coerceAtLeast(1)
            cachedTopInsetPx = insets.top
            cachedBottomInsetPx = insets.bottom
            cachedUsableW = (bounds.width() - insets.left - insets.right).coerceAtLeast(1)
            cachedUsableH = (bounds.height() - insets.top - insets.bottom).coerceAtLeast(1)
            return
        }
        val dm = resources.displayMetrics
        val statusRes = resources.getIdentifier("status_bar_height", "dimen", "android")
        val navRes = resources.getIdentifier("navigation_bar_height", "dimen", "android")
        val top = if (statusRes > 0) resources.getDimensionPixelSize(statusRes) else 0
        val bottom = if (navRes > 0) resources.getDimensionPixelSize(navRes) else 0
        cachedTopInsetPx = top
        cachedBottomInsetPx = bottom
        cachedUsableW = dm.widthPixels.coerceAtLeast(1)
        cachedUsableH = (dm.heightPixels - top - bottom).coerceAtLeast(1)
        cachedFullW = dm.widthPixels.coerceAtLeast(1)
        cachedFullH = dm.heightPixels.coerceAtLeast(1)
    }

    private fun currentPhysicsBounds(): FloatingPhysicsBounds {
        val density = resources.displayMetrics.density
        val viewW = (COLLAPSED_SIZE_DP * density).roundToInt()
        val viewH = (COLLAPSED_SIZE_DP * density).roundToInt()
        val minTopY = (-viewH * ASSISTANT_VISUAL_HEAD_TOP_FRACTION)
            .coerceAtLeast(-cachedTopInsetPx.toFloat())
        return FloatingPhysicsBounds(
            minX = 0f,
            maxX = (cachedUsableW - viewW).toFloat().coerceAtLeast(0f),
            minY = minTopY,
            maxY = (cachedUsableH - viewH).toFloat().coerceAtLeast(minTopY),
        )
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(CoreR.string.floating_robot_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun startForegroundSafely() {
        val notification = buildForegroundNotification()
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        runCatching {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
        }.onFailure {
            makeLog { "FloatingRobotService startForeground failed: ${it.message}" }
        }
    }

    private fun buildForegroundNotification(): Notification {
        val openPendingIntent = packageManager
            .getLaunchIntentForPackage(packageName)
            ?.apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            ?.let { launchIntent ->
                PendingIntent.getActivity(
                    this,
                    0,
                    launchIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
            }

        val closeIntent = Intent(this, FloatingRobotService::class.java).apply {
            action = ACTION_CLOSE_SERVICE
        }
        val closePendingIntent = PendingIntent.getService(
            this,
            1,
            closeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(CoreR.drawable.ic_launcher_foreground)
            .setContentTitle(getString(CoreR.string.floating_robot_notification_title))
            .setContentText(getString(CoreR.string.floating_robot_notification_text))
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openPendingIntent)
            .addAction(
                0,
                getString(CoreR.string.floating_robot_notification_close),
                closePendingIntent,
            )
            .build()
    }

    /** 展开全屏「放风筝」快捷菜单：同步切换全屏窗口、Android 12+ 跨窗口背景模糊并对齐屏幕绝对坐标 */
    private fun openQuickMenu() {
        if (showQuickMenu) return
        cancelIdlePeek()
        cancelPeekAnimation()

        if (isPeekedAtEdge) {
            unpeekFromEdge(animated = false)
        }
        refreshUsableParentSizeCache()
        collapsedOriginX = layoutParams.x
        collapsedOriginY = layoutParams.y

        val screenLoc = IntArray(2)
        robotView.getLocationOnScreen(screenLoc)
        menuAnchorScreenOffset = IntOffset(screenLoc[0], screenLoc[1])
        menuScreenSize = IntSize(cachedFullW, cachedFullH)
        menuSafeTopPx = cachedTopInsetPx.toFloat()
        menuSafeBottomPx = cachedBottomInsetPx.toFloat()

        val density = resources.displayMetrics.density
        var expandedFlags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH

        val glassEnabled = AssistantLiveStatusBus.activeSettingsState.value?.isGlassAlphaEnabled != false
        val crossBlurSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            glassEnabled &&
            windowManager.isCrossWindowBlurEnabled
        if (crossBlurSupported) {
            expandedFlags = expandedFlags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
            layoutParams.blurBehindRadius = (8 * density).roundToInt()
        }
        menuWindowBlurActive = crossBlurSupported

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            layoutParams.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            layoutParams.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }

        layoutParams.x = 0
        layoutParams.y = 0
        layoutParams.width = cachedFullW
        layoutParams.height = cachedFullH
        layoutParams.flags = expandedFlags
        menuWindowExpanded = true
        showQuickMenu = true
        safeUpdateWindowLayout()
        updateBubbleWindowVisibilityAndPosition()
        updateRenderingPowerState()
    }

    /** 先触发菜单收起动画并卸下背景模糊，等风筝收线归零后由 [finalizeQuickMenuCollapse] 缩回小窗坐标 */
    private fun requestCloseQuickMenu() {
        if (!showQuickMenu) return
        showQuickMenu = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && menuWindowBlurActive) {
            layoutParams.blurBehindRadius = 0
            layoutParams.flags = layoutParams.flags and WindowManager.LayoutParams.FLAG_BLUR_BEHIND.inv()
            safeUpdateWindowLayout()
        }
    }

    private fun finalizeQuickMenuCollapse() {
        if (!menuWindowExpanded || showQuickMenu) return
        val bounds = currentPhysicsBounds()
        val targetX = collapsedOriginX ?: 0
        val targetY = collapsedOriginY ?: 0
        collapsedOriginX = null
        collapsedOriginY = null

        layoutParams.width = WindowManager.LayoutParams.WRAP_CONTENT
        layoutParams.height = WindowManager.LayoutParams.WRAP_CONTENT
        layoutParams.x = targetX.coerceIn(bounds.minX.roundToInt(), bounds.maxX.roundToInt())
        layoutParams.y = targetY.coerceIn(bounds.minY.roundToInt(), bounds.maxY.roundToInt())
        layoutParams.flags = baseWindowFlags()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            layoutParams.blurBehindRadius = 0
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            layoutParams.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT
        }
        menuWindowBlurActive = false
        menuWindowExpanded = false
        safeUpdateWindowLayout()
        updateBubbleWindowVisibilityAndPosition()
        if (!AssistantLiveStatusBus.status.value.isActiveOutsideChat && overlayBubbleText == null) {
            scheduleIdlePeek()
        }
        updateRenderingPowerState()
    }

    private fun createTouchListener(): View.OnTouchListener = View.OnTouchListener { _, event ->
        if (event.actionMasked == MotionEvent.ACTION_OUTSIDE) {
            if (showQuickMenu) {
                requestCloseQuickMenu()
            }
            return@OnTouchListener false
        }

        if (menuWindowExpanded) {
            if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                cancelIdlePeek()
            }
            return@OnTouchListener false
        }

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                cancelFling()
                cancelIdlePeek()
                cancelLongPress()
                cancelPeekAnimation()

                tappedWhilePeeked = isPeekedAtEdge
                if (isPeekedAtEdge) {
                    unpeekFromEdge(animated = true)
                }
                updateRenderingPowerState()

                initialX = layoutParams.x
                initialY = layoutParams.y
                initialTouchX = event.rawX
                initialTouchY = event.rawY
                isMoving = false
                longPressTriggered = false

                velocityTracker?.recycle()
                velocityTracker = VelocityTracker.obtain().apply { addMovement(event) }

                longPressRunnable = Runnable {
                    if (!isMoving) {
                        longPressTriggered = true
                        performHaptic(HapticFeedbackConstants.LONG_PRESS)
                        if (showQuickMenu) requestCloseQuickMenu() else openQuickMenu()
                        triggerBurstMotion(RobotMotion.Waving, 650L)
                    }
                }
                mainHandler.postDelayed(longPressRunnable!!, LONG_PRESS_TIMEOUT_MS)
            }

            MotionEvent.ACTION_MOVE -> {
                velocityTracker?.addMovement(event)
                val deltaX = event.rawX - initialTouchX
                val deltaY = event.rawY - initialTouchY

                if (!isMoving && (abs(deltaX) > MOVE_SLOP_PX || abs(deltaY) > MOVE_SLOP_PX)) {
                    isMoving = true
                    isDraggingOrFlinging = true
                    tappedWhilePeeked = false
                    cancelLongPress()
                    cancelPeekAnimation()
                    updateBubbleWindowVisibilityAndPosition()
                    if (showQuickMenu || menuWindowExpanded) {
                        showQuickMenu = false
                        finalizeQuickMenuCollapse()
                        initialX = layoutParams.x
                        initialY = layoutParams.y
                        initialTouchX = event.rawX
                        initialTouchY = event.rawY
                    }
                }

                if (isMoving) {
                    val bounds = currentPhysicsBounds()
                    val targetX = (initialX + (event.rawX - initialTouchX).roundToInt())
                        .coerceIn(bounds.minX.roundToInt(), bounds.maxX.roundToInt())
                    val targetY = (initialY + (event.rawY - initialTouchY).roundToInt())
                        .coerceIn(bounds.minY.roundToInt(), bounds.maxY.roundToInt())
                    scheduleBatchedDragUpdate(targetX, targetY)
                    currentMotion = RobotMotion.Walking(
                        direction = ((event.rawX - initialTouchX) / 60f).coerceIn(-1f, 1f),
                        speed = 1.2f,
                        lookY = ((event.rawY - initialTouchY) / 60f).coerceIn(-1f, 1f),
                    )
                }
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                cancelLongPress()
                flushPendingDragUpdate()
                velocityTracker?.addMovement(event)
                velocityTracker?.computeCurrentVelocity(1000, physicsConfig.maxSpeedPx)
                val vx = velocityTracker?.xVelocity ?: 0f
                val vy = velocityTracker?.yVelocity ?: 0f
                velocityTracker?.recycle()
                velocityTracker = null

                if (isMoving) {
                    isMoving = false
                    startWindowFling(vx, vy)
                } else {
                    if (isDraggingOrFlinging) {
                        isDraggingOrFlinging = false
                        updateBubbleWindowVisibilityAndPosition()
                    }
                    if (longPressTriggered) {
                        if (!showQuickMenu) {
                            scheduleIdlePeek()
                        }
                    } else if (event.actionMasked == MotionEvent.ACTION_UP) {
                        if (tappedWhilePeeked) {
                            // 半隐藏态首次点击只做“探出唤醒”，不强行切回万宝盒
                            tappedWhilePeeked = false
                            triggerBurstMotion(RobotMotion.Waving, 600L)
                            scheduleIdlePeek()
                        } else if (showQuickMenu) {
                            requestCloseQuickMenu()
                        } else {
                            triggerBurstMotion(RobotMotion.Waving, 700L)
                            launchOneBoxAction(ACTION_AI_CHAT)
                            scheduleIdlePeek()
                        }
                    } else {
                        scheduleIdlePeek()
                    }
                }
            }
        }
        true
    }

    /** 将高频 ACTION_MOVE 触摸事件按 VSYNC 帧率合批，避免每事件都触发跨进程 WindowManager IPC */
    private fun scheduleBatchedDragUpdate(targetX: Int, targetY: Int) {
        pendingDragX = targetX
        pendingDragY = targetY
        if (dragFrameCallback != null) return
        val callback = Choreographer.FrameCallback {
            dragFrameCallback = null
            flushPendingDragUpdate()
        }
        dragFrameCallback = callback
        Choreographer.getInstance().postFrameCallback(callback)
    }

    private fun flushPendingDragUpdate() {
        val x = pendingDragX
        val y = pendingDragY
        pendingDragX = null
        pendingDragY = null
        if (x != null && y != null) {
            layoutParams.x = x
            layoutParams.y = y
            safeUpdateWindowLayout()
        }
    }

    private fun startWindowFling(initialVx: Float, initialVy: Float) {
        cancelFling(restoreBubble = false)
        val bounds = currentPhysicsBounds()

        val stepper = FloatingFlingStepper(
            startX = layoutParams.x.toFloat(),
            startY = layoutParams.y.toFloat(),
            initialVx = initialVx,
            initialVy = initialVy,
            bounds = bounds,
            config = physicsConfig,
        )

        when (val immediate = stepper.checkImmediateOutcome()) {
            is FloatingFlingStepResult.Settled -> {
                layoutParams.x = immediate.finalX.roundToInt()
                layoutParams.y = immediate.finalY.roundToInt()
                safeUpdateWindowLayout()
                isDraggingOrFlinging = false
                currentMotion = RobotMotion.Idle
                updateBubbleWindowVisibilityAndPosition()
                scheduleIdlePeek()
                return
            }
            else -> Unit
        }

        isDraggingOrFlinging = true
        var lastFrameNanos = 0L
        val callback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (flingFrameCallback !== this) return
                if (lastFrameNanos == 0L) {
                    lastFrameNanos = frameTimeNanos
                    Choreographer.getInstance().postFrameCallback(this)
                    return
                }
                val dt = (frameTimeNanos - lastFrameNanos) / 1_000_000_000f
                lastFrameNanos = frameTimeNanos

                when (val result = stepper.step(dt)) {
                    is FloatingFlingStepResult.Settled -> {
                        flingFrameCallback = null
                        layoutParams.x = result.finalX.roundToInt()
                        layoutParams.y = result.finalY.roundToInt()
                        safeUpdateWindowLayout()
                        isDraggingOrFlinging = false
                        currentMotion = RobotMotion.Idle
                        updateBubbleWindowVisibilityAndPosition()
                        scheduleIdlePeek()
                    }
                    is FloatingFlingStepResult.Running -> {
                        layoutParams.x = result.x.roundToInt()
                        layoutParams.y = result.y.roundToInt()
                        safeUpdateWindowLayout()

                        if (result.bounceDirX != 0f || result.bounceDirY != 0f) {
                            performHaptic(HapticFeedbackConstants.CLOCK_TICK)
                            triggerBurstMotion(
                                RobotMotion.Bounced(result.bounceDirX, result.bounceDirY),
                                320L,
                            )
                        } else {
                            currentMotion = RobotMotion.Walking(
                                direction = (result.vx / 900f).coerceIn(-1f, 1f),
                                speed = (1.0f + hypot(result.vx, result.vy) / 1400f).coerceIn(0.95f, 2.2f),
                                lookY = (result.vy / 900f).coerceIn(-1f, 1f),
                            )
                        }
                        Choreographer.getInstance().postFrameCallback(this)
                    }
                }
            }
        }
        flingFrameCallback = callback
        Choreographer.getInstance().postFrameCallback(callback)
    }

    /** 静止 5 秒后平滑贴近左右边缘半隐藏“探头”，落定后暂停 Compose 帧循环省电 */
    private fun scheduleIdlePeek() {
        cancelIdlePeek()
        if (AssistantLiveStatusBus.status.value.isActiveOutsideChat || overlayBubbleText != null) return
        idlePeekRunnable = Runnable {
            if (!::robotView.isInitialized ||
                showQuickMenu ||
                menuWindowExpanded ||
                AssistantLiveStatusBus.status.value.isActiveOutsideChat ||
                overlayBubbleText != null
            ) {
                return@Runnable
            }
            val viewW = (COLLAPSED_SIZE_DP * resources.displayMetrics.density).roundToInt()
            val centerX = layoutParams.x + viewW / 2f
            peekOnRightEdge = centerX >= cachedUsableW / 2f
            isPeekedAtEdge = true
            applyEdgePeekPosition(animated = isScreenInteractive)
            currentMotion = RobotMotion.Idle
        }
        mainHandler.postDelayed(idlePeekRunnable!!, IDLE_PEEK_DELAY_MS)
    }

    private fun applyEdgePeekPosition(animated: Boolean) {
        val viewW = (COLLAPSED_SIZE_DP * resources.displayMetrics.density).roundToInt()
        val targetX = if (peekOnRightEdge) {
            (cachedUsableW - viewW * 0.48f).roundToInt()
        } else {
            (-viewW * 0.52f).roundToInt()
        }
        animateWindowX(targetX, animated) {
            updateRenderingPowerState()
        }
    }

    private fun clampPositionToScreen() {
        val bounds = currentPhysicsBounds()
        layoutParams.x = layoutParams.x.coerceIn(bounds.minX.roundToInt(), bounds.maxX.roundToInt())
        layoutParams.y = layoutParams.y.coerceIn(bounds.minY.roundToInt(), bounds.maxY.roundToInt())
        safeUpdateWindowLayout()
    }

    private fun unpeekFromEdge(animated: Boolean) {
        val bounds = currentPhysicsBounds()
        val targetX = if (peekOnRightEdge) {
            bounds.maxX.roundToInt()
        } else {
            bounds.minX.roundToInt()
        }
        isPeekedAtEdge = false
        updateRenderingPowerState()
        animateWindowX(targetX, animated) {
            updateBubbleWindowVisibilityAndPosition()
        }
    }

    private fun animateWindowX(targetX: Int, animated: Boolean, onEnd: (() -> Unit)?) {
        cancelPeekAnimation()
        if (!animated || layoutParams.x == targetX) {
            layoutParams.x = targetX
            safeUpdateWindowLayout()
            onEnd?.invoke()
            return
        }
        peekAnimator = ValueAnimator.ofInt(layoutParams.x, targetX).apply {
            duration = 240L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                layoutParams.x = anim.animatedValue as Int
                safeUpdateWindowLayout()
                updateBubbleWindowLayout()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    onEnd?.invoke()
                }
            })
            start()
        }
    }

    /** 严格遵循熄屏优先原则：熄屏期间绝不恢复渲染；亮屏且贴边无活跃内容时暂停 Recomposer 省电 */
    private fun updateRenderingPowerState() {
        if (!isScreenInteractive) {
            overlayLifecycleOwner?.pauseRendering()
            return
        }
        val hasActiveContent = AssistantLiveStatusBus.status.value.isActiveOutsideChat ||
            overlayBubbleText != null ||
            showQuickMenu ||
            menuWindowExpanded
        val shouldPause = isPeekedAtEdge && !hasActiveContent
        if (shouldPause) {
            overlayLifecycleOwner?.pauseRendering()
        } else {
            overlayLifecycleOwner?.resumeRendering()
        }
    }

    private fun performHaptic(feedbackConstant: Int) {
        if (::robotView.isInitialized) {
            runCatching { robotView.performHapticFeedback(feedbackConstant) }
        }
    }

    private fun triggerBurstMotion(motion: RobotMotion, durationMs: Long) {
        burstResetRunnable?.let { mainHandler.removeCallbacks(it) }
        currentMotion = motion
        updateRenderingPowerState()
        val reset = Runnable { currentMotion = RobotMotion.Idle }
        burstResetRunnable = reset
        mainHandler.postDelayed(reset, durationMs)
    }

    /** 通过 Intent 携带快捷动作参数拉起万宝盒并直达指定模块 */
    private fun launchOneBoxAction(actionKey: String) {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(EXTRA_QUICK_ACTION, actionKey)
        }
        if (launchIntent != null) {
            startActivity(launchIntent)
        }
    }

    private fun launchOneBoxWithPrompt(prompt: String) {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(EXTRA_QUICK_ACTION, ACTION_AI_CHAT_WITH_PROMPT)
            putExtra(EXTRA_CLIPBOARD_PROMPT, prompt)
        }
        if (launchIntent != null) {
            startActivity(launchIntent)
        }
    }

    private fun safeUpdateWindowLayout() {
        if (::robotView.isInitialized && robotView.isAttachedToWindow) {
            runCatching { windowManager.updateViewLayout(robotView, layoutParams) }
        }
    }

    private fun cancelFling(restoreBubble: Boolean = true) {
        val hadFling = flingFrameCallback != null
        flingFrameCallback?.let { Choreographer.getInstance().removeFrameCallback(it) }
        flingFrameCallback = null
        if (hadFling && !isMoving) {
            isDraggingOrFlinging = false
            currentMotion = RobotMotion.Idle
            if (restoreBubble) {
                updateBubbleWindowVisibilityAndPosition()
            }
        }
    }

    private fun cancelDragBatch() {
        dragFrameCallback?.let { Choreographer.getInstance().removeFrameCallback(it) }
        dragFrameCallback = null
        pendingDragX = null
        pendingDragY = null
    }

    private fun cancelPeekAnimation() {
        peekAnimator?.cancel()
        peekAnimator = null
    }

    private fun cancelLongPress() {
        longPressRunnable?.let { mainHandler.removeCallbacks(it) }
        longPressRunnable = null
    }

    private fun cancelIdlePeek() {
        idlePeekRunnable?.let { mainHandler.removeCallbacks(it) }
        idlePeekRunnable = null
    }

    private fun animateEntry() {
        robotView.alpha = 0f
        robotView.scaleX = 0.6f
        robotView.scaleY = 0.6f
        robotView.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(420)
            .setInterpolator(OvershootInterpolator(1.4f))
            .start()
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(screenStateReceiver) }
        serviceScope.cancel()
        cancelFling(restoreBubble = false)
        cancelDragBatch()
        cancelPeekAnimation()
        cancelLongPress()
        cancelIdlePeek()
        burstResetRunnable?.let { mainHandler.removeCallbacks(it) }
        bubbleDismissRunnable?.let { mainHandler.removeCallbacks(it) }
        velocityTracker?.recycle()
        velocityTracker = null
        _isRunning.value = false
        overlayLifecycleOwner?.onDestroy()
        overlayLifecycleOwner = null
        if (::bubbleView.isInitialized && bubbleView.isAttachedToWindow) {
            runCatching { windowManager.removeView(bubbleView) }
        }
        if (::robotView.isInitialized && robotView.isAttachedToWindow) {
            runCatching { windowManager.removeView(robotView) }
        }
        runCatching {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
        super.onDestroy()
    }
}
