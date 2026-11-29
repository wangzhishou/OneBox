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

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Choreographer
import android.view.Gravity
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.shifenmiao.common.robot.FloatingFlingStepResult
import com.shifenmiao.common.robot.FloatingFlingStepper
import com.shifenmiao.common.robot.FloatingPhysicsBounds
import com.shifenmiao.common.robot.FloatingPhysicsConfig
import com.shifenmiao.common.robot.RobotMotion
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.Close
import com.t8rin.imagetoolbox.core.resources.icons.Language
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMagic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineNote
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePrompt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineScanQrCode
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSchedule
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTheme
import com.t8rin.logger.Logger.makeLog
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.shifenmiao.core.R as CoreR
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem


private data class RadialQuickAction(
    val icon: ImageVector,
    val label: String,
    val isDestructive: Boolean = false,
    val onClick: () -> Unit,
)

/**
 * 悬浮窗专用 LifecycleOwner + SavedStateRegistryOwner。
 * 统一随 Service 生命周期推进并在 onDestroy 时切到 DESTROYED，避免 Compose 协程与 Recomposer 泄漏。
 */
private class OverlayLifecycleOwner : LifecycleOwner, SavedStateRegistryOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    fun onCreate() {
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    fun onDestroy() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
    }
}

/**
 * 跨所有 App 的系统级悬浮助手服务（SYSTEM_ALERT_WINDOW + specialUse 前台保活）。
 *
 * 直接复用 [ActiveAssistantAvatar] 与 [FloatingFlingStepper]：
 * - 通过 Choreographer 驱动物理惯性甩动与屏幕四边安全区（避开状态栏与导航栏）弹性反弹；
 * - 静止 5 秒自动贴边半隐藏“探头”偷看，点击或拖动立刻弹出完整形态；
 * - 单击直达 AI 对话，长按围绕机器人弹出径向快捷菜单（点外部自动收起）。
 */
class FloatingRobotService : Service() {
    private lateinit var windowManager: WindowManager
    private lateinit var robotView: View
    private lateinit var layoutParams: WindowManager.LayoutParams

    private val mainHandler = Handler(Looper.getMainLooper())
    private val physicsConfig = FloatingPhysicsConfig()
    private var overlayLifecycleOwner: OverlayLifecycleOwner? = null

    private var initialX = 0
    private var initialY = 0
    private var initialTouchX = 0f
    private var initialTouchY = 0f
    private var isMoving = false
    private var longPressTriggered = false
    private var velocityTracker: VelocityTracker? = null

    private var currentMotion by mutableStateOf<RobotMotion>(RobotMotion.Idle)
    private var showQuickMenu by mutableStateOf(false)
    private var isPeekedAtEdge by mutableStateOf(false)
    private var peekOnRightEdge = true

    /** 展开径向菜单前记录的机器人原始左上角坐标，收起时平滑还原 */
    private var collapsedOriginX: Int? = null
    private var collapsedOriginY: Int? = null

    private var flingFrameCallback: Choreographer.FrameCallback? = null
    private var longPressRunnable: Runnable? = null
    private var idlePeekRunnable: Runnable? = null
    private var burstResetRunnable: Runnable? = null

    companion object {
        const val EXTRA_QUICK_ACTION = "onebox_floating_robot_quick_action"
        const val ACTION_AI_CHAT = "ai_chat"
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
        private const val EXPANDED_SIZE_DP = 276
        private const val RADIAL_RADIUS_DP = 96f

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
        ensureNotificationChannel()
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
            return START_STICKY
        }

        val (usableWidth, _) = usableParentSizePx()
        val bounds = currentPhysicsBounds()
        layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            baseWindowFlags(),
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (usableWidth * 0.72f).roundToInt().coerceIn(bounds.minX.roundToInt(), bounds.maxX.roundToInt())
            y = (48 * resources.displayMetrics.density).roundToInt()
                .coerceIn(bounds.minY.roundToInt(), bounds.maxY.roundToInt())
        }

        val container = FrameLayout(this)
        val lifecycleOwner = OverlayLifecycleOwner().also { it.onCreate() }
        overlayLifecycleOwner = lifecycleOwner

        container.setViewTreeLifecycleOwner(lifecycleOwner)
        container.setViewTreeSavedStateRegistryOwner(lifecycleOwner)

        val composeView = ComposeView(this).apply {
            setContent {
                val colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()
                MaterialTheme(colorScheme = colorScheme) {
                    FloatingRobotOverlayContent(
                        motion = currentMotion,
                        menuExpanded = showQuickMenu,
                        onDismissMenu = {
                            setQuickMenuVisible(false)
                            scheduleIdlePeek()
                        },
                        onQuickAction = { actionKey ->
                            setQuickMenuVisible(false)
                            triggerBurstMotion(RobotMotion.HappyJump, 700L)
                            launchOneBoxAction(actionKey)
                            scheduleIdlePeek()
                        },
                        onSwitchSkin = {
                            AssistantAvatarRegistry.cycleNext()
                            triggerBurstMotion(RobotMotion.HappyJump, 800L)
                            setQuickMenuVisible(false)
                            scheduleIdlePeek()
                        },
                        onCloseOverlay = {
                            setQuickMenuVisible(false)
                            stopSelf()
                        },
                    )
                }
            }
        }

        container.addView(composeView)
        container.setOnTouchListener(createTouchListener())
        robotView = container

        val added = runCatching {
            windowManager.addView(robotView, layoutParams)
        }.isSuccess
        if (!added) {
            stopSelf()
            return START_NOT_STICKY
        }

        _isRunning.value = true
        animateEntry()
        scheduleIdlePeek()

        return START_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (!::robotView.isInitialized) return
        // 先取消进行中的惯性运动，防止旧边界 stepper 下一帧覆盖旋屏后的新坐标
        cancelFling()
        currentMotion = RobotMotion.Idle
        if (showQuickMenu) {
            setQuickMenuVisible(false)
        }
        clampPositionToScreen()
        if (isPeekedAtEdge) {
            applyEdgePeekPosition()
        } else {
            scheduleIdlePeek()
        }
    }

    private fun baseWindowFlags(): Int =
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS

    /**
     * 计算 TYPE_APPLICATION_OVERLAY 父窗口的可用宽高（已扣除系统栏与刘海 inset）。
     * 未设 FLAG_LAYOUT_IN_SCREEN 时，LayoutParams.x/y 以父窗口左上角 (safeLeft, safeTop) 为原点，
     * 统一在父窗口坐标系内计算 [0, usableWidth - viewW] × [0, usableHeight - viewH] 即可严格贴合安全区。
     */
    private fun usableParentSizePx(): Pair<Int, Int> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val metrics = windowManager.currentWindowMetrics
            val bounds = metrics.bounds
            val insets = metrics.windowInsets.getInsetsIgnoringVisibility(
                WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout(),
            )
            val usableW = (bounds.width() - insets.left - insets.right).coerceAtLeast(1)
            val usableH = (bounds.height() - insets.top - insets.bottom).coerceAtLeast(1)
            return usableW to usableH
        }
        val dm = resources.displayMetrics
        val statusRes = resources.getIdentifier("status_bar_height", "dimen", "android")
        val navRes = resources.getIdentifier("navigation_bar_height", "dimen", "android")
        val top = if (statusRes > 0) resources.getDimensionPixelSize(statusRes) else 0
        val bottom = if (navRes > 0) resources.getDimensionPixelSize(navRes) else 0
        val usableH = (dm.heightPixels - top - bottom).coerceAtLeast(1)
        return dm.widthPixels to usableH
    }

    private fun currentPhysicsBounds(): FloatingPhysicsBounds {
        val (usableW, usableH) = usableParentSizePx()
        val density = resources.displayMetrics.density
        val viewW = (COLLAPSED_SIZE_DP * density).roundToInt()
        val viewH = (COLLAPSED_SIZE_DP * density).roundToInt()
        return FloatingPhysicsBounds(
            minX = 0f,
            maxX = (usableW - viewW).toFloat().coerceAtLeast(0f),
            minY = 0f,
            maxY = (usableH - viewH).toFloat().coerceAtLeast(0f),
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

    @Composable
    private fun FloatingRobotOverlayContent(
        motion: RobotMotion,
        menuExpanded: Boolean,
        onDismissMenu: () -> Unit,
        onQuickAction: (String) -> Unit,
        onSwitchSkin: () -> Unit,
        onCloseOverlay: () -> Unit,
    ) {
        val noteLabel = stringResource(CoreR.string.nav_notebook)
        val todoLabel = stringResource(CoreR.string.nav_todo_list)
        val scanLabel = stringResource(CoreR.string.nav_new_qr_code)
        val promptLabel = stringResource(CoreR.string.prompt_create)
        val translateLabel = stringResource(CoreR.string.translator)
        val whisperLabel = stringResource(CoreR.string.robot_quick_daily_whisper)
        val switchSkinLabel = stringResource(CoreR.string.robot_quick_switch_skin)
        val hideLabel = stringResource(CoreR.string.robot_quick_hide)

        val actions = remember(
            noteLabel,
            todoLabel,
            scanLabel,
            promptLabel,
            translateLabel,
            whisperLabel,
            switchSkinLabel,
            hideLabel,
        ) {
            listOf(
                RadialQuickAction(
                    icon = Icons.Outlined.LineNote,
                    label = noteLabel,
                    onClick = { onQuickAction(ACTION_NOTE) },
                ),
                RadialQuickAction(
                    icon = Icons.Outlined.LineSchedule,
                    label = todoLabel,
                    onClick = { onQuickAction(ACTION_TODO) },
                ),
                RadialQuickAction(
                    icon = Icons.Outlined.LineScanQrCode,
                    label = scanLabel,
                    onClick = { onQuickAction(ACTION_SCAN) },
                ),
                RadialQuickAction(
                    icon = Icons.Outlined.LinePrompt,
                    label = promptLabel,
                    onClick = { onQuickAction(ACTION_PROMPT) },
                ),
                RadialQuickAction(
                    icon = Icons.Rounded.Language,
                    label = translateLabel,
                    onClick = { onQuickAction(ACTION_TRANSLATE) },
                ),
                RadialQuickAction(
                    icon = Icons.Outlined.LineMagic,
                    label = whisperLabel,
                    onClick = { onQuickAction(ACTION_DAILY_WHISPER) },
                ),
                RadialQuickAction(
                    icon = Icons.Outlined.LineTheme,
                    label = switchSkinLabel,
                    onClick = onSwitchSkin,
                ),
                RadialQuickAction(
                    icon = Icons.Rounded.Close,
                    label = hideLabel,
                    isDestructive = true,
                    onClick = onCloseOverlay,
                ),
            )
        }

        val expandProgress by animateFloatAsState(
            targetValue = if (menuExpanded) 1f else 0f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
            label = "radial_menu_expand",
        )

        val density = LocalDensity.current
        val radiusPx = with(density) { RADIAL_RADIUS_DP.dp.toPx() }
        val containerSize = if (menuExpanded || expandProgress > 0.02f) {
            EXPANDED_SIZE_DP.dp
        } else {
            COLLAPSED_SIZE_DP.dp
        }

        Box(
            modifier = Modifier.size(containerSize),
            contentAlignment = Alignment.Center,
        ) {
            if (menuExpanded) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onDismissMenu,
                        ),
                )
            }

            if (expandProgress > 0.02f) {
                val count = actions.size
                actions.forEachIndexed { index, item ->
                    val angleRad = (-90.0 + index * (360.0 / count)) * PI / 180.0
                    val offsetX = (cos(angleRad) * radiusPx * expandProgress).roundToInt()
                    val offsetY = (sin(angleRad) * radiusPx * expandProgress).roundToInt()
                    RadialActionBubble(
                        action = item,
                        progress = expandProgress,
                        modifier = Modifier.offset { IntOffset(offsetX, offsetY) },
                    )
                }
            }

            ActiveAssistantAvatar(
                motion = motion,
                modifier = Modifier.size(COLLAPSED_SIZE_DP.dp),
            )
        }
    }

    @Composable
    private fun RadialActionBubble(
        action: RadialQuickAction,
        progress: Float,
        modifier: Modifier = Modifier,
    ) {
        val bgColor: Color = if (action.isDestructive) {
            MaterialTheme.colorScheme.errorContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        }
        val contentColor: Color = if (action.isDestructive) {
            MaterialTheme.colorScheme.onErrorContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        }
        val borderColor = MaterialTheme.colorScheme.outlineVariant

        Column(
            modifier = modifier
                .scale(0.55f + 0.45f * progress)
                .alpha(progress.coerceIn(0f, 1f))
                .clip(ThemeCorners(OneBoxDesignSystem.mediumRadius))
                .clickable(onClick = action.onClick)
                .padding(2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .shadow(4.dp, CircleShape, clip = false)
                    .clip(CircleShape)
                    .background(bgColor)
                    .border(0.8.dp, borderColor, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = action.icon,
                    contentDescription = action.label,
                    modifier = Modifier.size(20.dp),
                    tint = contentColor,
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = action.label,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .clip(ThemeCorners(OneBoxDesignSystem.mediumRadius))
                    .background(bgColor)
                    .padding(horizontal = 5.dp, vertical = 1.dp),
            )
        }
    }

    /**
     * 切换径向菜单显隐时，同步调整悬浮窗坐标与外部点击监听，保证菜单完全落在系统栏安全区内。
     */
    private fun setQuickMenuVisible(visible: Boolean) {
        if (showQuickMenu == visible) return
        val (usableW, usableH) = usableParentSizePx()
        val density = resources.displayMetrics.density
        val collapsedPx = (COLLAPSED_SIZE_DP * density).roundToInt()
        val expandedPx = (EXPANDED_SIZE_DP * density).roundToInt()
        val halfDelta = (expandedPx - collapsedPx) / 2
        val marginPx = (8 * density).roundToInt()

        if (visible) {
            if (isPeekedAtEdge) {
                unpeekFromEdge()
            }
            collapsedOriginX = layoutParams.x
            collapsedOriginY = layoutParams.y
            val maxX = (usableW - expandedPx - marginPx).coerceAtLeast(marginPx)
            val maxY = (usableH - expandedPx - marginPx).coerceAtLeast(marginPx)
            layoutParams.x = (layoutParams.x - halfDelta).coerceIn(marginPx, maxX)
            layoutParams.y = (layoutParams.y - halfDelta).coerceIn(marginPx, maxY)
            layoutParams.flags = baseWindowFlags() or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
            showQuickMenu = true
            safeUpdateWindowLayout()
        } else {
            val bounds = currentPhysicsBounds()
            val targetX = collapsedOriginX ?: (layoutParams.x + halfDelta)
            val targetY = collapsedOriginY ?: (layoutParams.y + halfDelta)
            collapsedOriginX = null
            collapsedOriginY = null
            layoutParams.x = targetX.coerceIn(bounds.minX.roundToInt(), bounds.maxX.roundToInt())
            layoutParams.y = targetY.coerceIn(bounds.minY.roundToInt(), bounds.maxY.roundToInt())
            layoutParams.flags = baseWindowFlags()
            showQuickMenu = false
            safeUpdateWindowLayout()
        }
    }

    private fun createTouchListener(): View.OnTouchListener = View.OnTouchListener { _, event ->
        if (event.actionMasked == MotionEvent.ACTION_OUTSIDE) {
            if (showQuickMenu) {
                setQuickMenuVisible(false)
                scheduleIdlePeek()
            }
            return@OnTouchListener false
        }

        if (showQuickMenu && event.actionMasked == MotionEvent.ACTION_DOWN) {
            cancelIdlePeek()
            return@OnTouchListener false
        }

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                cancelFling()
                cancelIdlePeek()
                cancelLongPress()

                if (isPeekedAtEdge) {
                    unpeekFromEdge()
                }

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
                        setQuickMenuVisible(!showQuickMenu)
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
                    cancelLongPress()
                    if (showQuickMenu) {
                        setQuickMenuVisible(false)
                        initialX = layoutParams.x
                        initialY = layoutParams.y
                        initialTouchX = event.rawX
                        initialTouchY = event.rawY
                    }
                }

                if (isMoving) {
                    val bounds = currentPhysicsBounds()
                    layoutParams.x = (initialX + (event.rawX - initialTouchX).roundToInt())
                        .coerceIn(bounds.minX.roundToInt(), bounds.maxX.roundToInt())
                    layoutParams.y = (initialY + (event.rawY - initialTouchY).roundToInt())
                        .coerceIn(bounds.minY.roundToInt(), bounds.maxY.roundToInt())
                    safeUpdateWindowLayout()
                    currentMotion = RobotMotion.Walking(
                        direction = ((event.rawX - initialTouchX) / 60f).coerceIn(-1f, 1f),
                        speed = 1.2f,
                        lookY = ((event.rawY - initialTouchY) / 60f).coerceIn(-1f, 1f),
                    )
                }
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                cancelLongPress()
                velocityTracker?.addMovement(event)
                velocityTracker?.computeCurrentVelocity(1000, physicsConfig.maxSpeedPx)
                val vx = velocityTracker?.xVelocity ?: 0f
                val vy = velocityTracker?.yVelocity ?: 0f
                velocityTracker?.recycle()
                velocityTracker = null

                if (isMoving) {
                    startWindowFling(vx, vy)
                } else if (longPressTriggered) {
                    if (!showQuickMenu) {
                        scheduleIdlePeek()
                    }
                } else if (event.actionMasked == MotionEvent.ACTION_UP) {
                    if (showQuickMenu) {
                        setQuickMenuVisible(false)
                        scheduleIdlePeek()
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
        true
    }

    private fun startWindowFling(initialVx: Float, initialVy: Float) {
        cancelFling()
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
                currentMotion = RobotMotion.Idle
                scheduleIdlePeek()
                return
            }
            else -> Unit
        }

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
                        currentMotion = RobotMotion.Idle
                        scheduleIdlePeek()
                    }
                    is FloatingFlingStepResult.Running -> {
                        layoutParams.x = result.x.roundToInt()
                        layoutParams.y = result.y.roundToInt()
                        safeUpdateWindowLayout()

                        if (result.bounceDirX != 0f || result.bounceDirY != 0f) {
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

    /** 静止 5 秒后自动贴近左右边缘并半隐藏“探头”偷看，不遮挡其他 App 内容 */
    private fun scheduleIdlePeek() {
        cancelIdlePeek()
        idlePeekRunnable = Runnable {
            if (!::robotView.isInitialized || showQuickMenu) return@Runnable
            val (usableW, _) = usableParentSizePx()
            val viewW = (COLLAPSED_SIZE_DP * resources.displayMetrics.density).roundToInt()
            val centerX = layoutParams.x + viewW / 2f
            peekOnRightEdge = centerX >= usableW / 2f
            applyEdgePeekPosition()
            isPeekedAtEdge = true
            currentMotion = RobotMotion.Walking(
                direction = if (peekOnRightEdge) -0.7f else 0.7f,
                speed = 0.01f,
            )
            mainHandler.postDelayed({
                if (isPeekedAtEdge) currentMotion = RobotMotion.Idle
            }, 300L)
        }
        mainHandler.postDelayed(idlePeekRunnable!!, IDLE_PEEK_DELAY_MS)
    }

    private fun applyEdgePeekPosition() {
        val (usableW, _) = usableParentSizePx()
        val viewW = (COLLAPSED_SIZE_DP * resources.displayMetrics.density).roundToInt()
        layoutParams.x = if (peekOnRightEdge) {
            (usableW - viewW * 0.48f).roundToInt()
        } else {
            (-viewW * 0.52f).roundToInt()
        }
        safeUpdateWindowLayout()
    }

    private fun clampPositionToScreen() {
        val bounds = currentPhysicsBounds()
        layoutParams.x = layoutParams.x.coerceIn(bounds.minX.roundToInt(), bounds.maxX.roundToInt())
        layoutParams.y = layoutParams.y.coerceIn(bounds.minY.roundToInt(), bounds.maxY.roundToInt())
        safeUpdateWindowLayout()
    }

    private fun unpeekFromEdge() {
        val bounds = currentPhysicsBounds()
        layoutParams.x = if (peekOnRightEdge) {
            bounds.maxX.roundToInt()
        } else {
            bounds.minX.roundToInt()
        }
        isPeekedAtEdge = false
        safeUpdateWindowLayout()
    }

    private fun triggerBurstMotion(motion: RobotMotion, durationMs: Long) {
        burstResetRunnable?.let { mainHandler.removeCallbacks(it) }
        currentMotion = motion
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

    private fun safeUpdateWindowLayout() {
        if (::robotView.isInitialized && robotView.isAttachedToWindow) {
            runCatching { windowManager.updateViewLayout(robotView, layoutParams) }
        }
    }

    private fun cancelFling() {
        flingFrameCallback?.let { Choreographer.getInstance().removeFrameCallback(it) }
        flingFrameCallback = null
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
        cancelFling()
        cancelLongPress()
        cancelIdlePeek()
        burstResetRunnable?.let { mainHandler.removeCallbacks(it) }
        velocityTracker?.recycle()
        velocityTracker = null
        _isRunning.value = false
        overlayLifecycleOwner?.onDestroy()
        overlayLifecycleOwner = null
        if (::robotView.isInitialized && robotView.isAttachedToWindow) {
            runCatching { windowManager.removeView(robotView) }
        }
        runCatching {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
        super.onDestroy()
    }
}
