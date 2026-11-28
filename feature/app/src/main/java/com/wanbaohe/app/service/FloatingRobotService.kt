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

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.WindowManager
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import androidx.annotation.RequiresApi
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.shifenmiao.core.R as CoreR
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

private data class RadialQuickAction(
    val icon: ImageVector,
    val label: String,
    val isDestructive: Boolean = false,
    val onClick: () -> Unit,
)

/**
 * 跨所有 App 的系统级悬浮助手服务（SYSTEM_ALERT_WINDOW）。
 *
 * 直接复用 [ActiveAssistantAvatar] 与 [FloatingPhysicsConfig]：
 * - 支持自由拖拽 + 真实甩动惯性 + 左/右/下边缘弹性反弹 + 向上甩出顶部收起关闭；
 * - 静止 5 秒自动贴边半隐藏“探头”偷看，点击或拖动立刻弹出完整形态；
 * - 单击直达 AI 对话，长按围绕机器人弹出径向快捷菜单（笔记、待办、扫一扫、提示词、翻译、AI 物语、换肤、收起）。
 */
class FloatingRobotService : Service() {
    private lateinit var windowManager: WindowManager
    private lateinit var robotView: View
    private lateinit var layoutParams: WindowManager.LayoutParams

    private val mainHandler = Handler(Looper.getMainLooper())
    private val physicsConfig = FloatingPhysicsConfig()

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

    private var flingRunnable: Runnable? = null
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

        private const val COLLAPSED_SIZE_DP = 104
        private const val EXPANDED_SIZE_DP = 276
        private const val RADIAL_RADIUS_DP = 96f

        private const val IDLE_PEEK_DELAY_MS = 5_000L
        private const val LONG_PRESS_TIMEOUT_MS = 450L
        private const val MOVE_SLOP_PX = 12f

        private var isShowing = false

        fun hasOverlayPermission(context: Context): Boolean = Settings.canDrawOverlays(context)

        /** 引导用户前往系统悬浮窗权限设置页 */
        fun requestOverlayPermission(context: Context) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}"),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }

        @RequiresApi(Build.VERSION_CODES.M)
        fun toggleFloatingRobot(context: Context) {
            makeLog { "Attempting to toggle floating robot, current state: $isShowing" }
            val intent = Intent(context, FloatingRobotService::class.java)
            if (isShowing) {
                context.stopService(intent)
                isShowing = false
                return
            }
            if (!hasOverlayPermission(context)) {
                makeLog { "Missing overlay permission, opening system settings" }
                requestOverlayPermission(context)
                return
            }
            context.startService(intent)
            isShowing = true
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
    }

    @RequiresApi(Build.VERSION_CODES.O)
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        makeLog { "FloatingRobotService onStartCommand" }
        if (intent == null) return START_NOT_STICKY
        if (::robotView.isInitialized) return START_STICKY

        val screenWidth = resources.displayMetrics.widthPixels
        layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (screenWidth * 0.72f).roundToInt()
            y = 220
        }

        val container = FrameLayout(this)

        val lifecycleOwner = object : LifecycleOwner {
            private val lifecycleRegistry = LifecycleRegistry(this)
            init {
                lifecycleRegistry.currentState = Lifecycle.State.RESUMED
            }
            override val lifecycle: Lifecycle get() = lifecycleRegistry
        }

        val stateRegistryOwner = object : SavedStateRegistryOwner {
            private val lifecycleRegistry = LifecycleRegistry(this)
            private val controller = SavedStateRegistryController.create(this)
            override val savedStateRegistry: SavedStateRegistry = controller.savedStateRegistry
            override val lifecycle: Lifecycle = lifecycleRegistry
            init {
                controller.performRestore(null)
                lifecycleRegistry.currentState = Lifecycle.State.RESUMED
            }
        }

        container.setViewTreeLifecycleOwner(lifecycleOwner)
        container.setViewTreeSavedStateRegistryOwner(stateRegistryOwner)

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

        windowManager.addView(robotView, layoutParams)
        animateEntry()
        scheduleIdlePeek()

        return START_STICKY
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

        val actions = remember(noteLabel, todoLabel, scanLabel, promptLabel, translateLabel) {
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
                    label = "AI物语",
                    onClick = { onQuickAction(ACTION_DAILY_WHISPER) },
                ),
                RadialQuickAction(
                    icon = Icons.Outlined.LineTheme,
                    label = "换肤",
                    onClick = onSwitchSkin,
                ),
                RadialQuickAction(
                    icon = Icons.Rounded.Close,
                    label = "收起",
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
                // 点击菜单空白处即可收起径向菜单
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

            // 围绕机器人 360° 均匀分布的 8 个径向快捷气泡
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

            // 中心机器人本体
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
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.96f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f)
        }
        val contentColor: Color = if (action.isDestructive) {
            MaterialTheme.colorScheme.onErrorContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        }
        val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

        Column(
            modifier = modifier
                .scale(0.55f + 0.45f * progress)
                .alpha(progress.coerceIn(0f, 1f))
                .clip(RoundedCornerShape(14.dp))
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
                    .clip(RoundedCornerShape(6.dp))
                    .background(bgColor.copy(alpha = 0.88f))
                    .padding(horizontal = 5.dp, vertical = 1.dp),
            )
        }
    }

    /**
     * 切换径向菜单显隐时，同步调整悬浮窗坐标以保持机器人居中且不让 8 个快捷气泡超出屏幕边缘。
     */
    private fun setQuickMenuVisible(visible: Boolean) {
        if (showQuickMenu == visible) return
        val dm = resources.displayMetrics
        val collapsedPx = (COLLAPSED_SIZE_DP * dm.density).roundToInt()
        val expandedPx = (EXPANDED_SIZE_DP * dm.density).roundToInt()
        val halfDelta = (expandedPx - collapsedPx) / 2
        val marginPx = (8 * dm.density).roundToInt()
        val topMarginPx = (36 * dm.density).roundToInt()

        if (visible) {
            if (isPeekedAtEdge) {
                unpeekFromEdge()
            }
            collapsedOriginX = layoutParams.x
            collapsedOriginY = layoutParams.y
            val maxX = (dm.widthPixels - expandedPx - marginPx).coerceAtLeast(marginPx)
            val maxY = (dm.heightPixels - expandedPx - marginPx).coerceAtLeast(topMarginPx)
            layoutParams.x = (layoutParams.x - halfDelta).coerceIn(marginPx, maxX)
            layoutParams.y = (layoutParams.y - halfDelta).coerceIn(topMarginPx, maxY)
            showQuickMenu = true
            safeUpdateWindowLayout()
        } else {
            val targetX = collapsedOriginX ?: (layoutParams.x + halfDelta)
            val targetY = collapsedOriginY ?: (layoutParams.y + halfDelta)
            collapsedOriginX = null
            collapsedOriginY = null
            val maxX = (dm.widthPixels - collapsedPx).coerceAtLeast(0)
            val maxY = (dm.heightPixels - collapsedPx).coerceAtLeast(0)
            layoutParams.x = targetX.coerceIn(0, maxX)
            layoutParams.y = targetY.coerceIn(0, maxY)
            showQuickMenu = false
            safeUpdateWindowLayout()
        }
    }

    private fun createTouchListener(): View.OnTouchListener = View.OnTouchListener { _, event ->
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
                    layoutParams.x = initialX + (event.rawX - initialTouchX).roundToInt()
                    layoutParams.y = initialY + (event.rawY - initialTouchY).roundToInt()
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
                    // 刚刚通过本次长按切换了径向菜单状态，抬手时不重复触发收起或单击
                    if (!showQuickMenu) {
                        scheduleIdlePeek()
                    }
                } else if (event.actionMasked == MotionEvent.ACTION_UP) {
                    if (showQuickMenu) {
                        // 菜单展开时点击中心机器人直接收起菜单
                        setQuickMenuVisible(false)
                        scheduleIdlePeek()
                    } else {
                        // 单击：招手并直达万宝盒 AI 对话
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
        val dm = resources.displayMetrics
        val viewW = (COLLAPSED_SIZE_DP * dm.density).roundToInt()
        val viewH = (COLLAPSED_SIZE_DP * dm.density).roundToInt()
        val minX = 0f
        val maxX = (dm.widthPixels - viewW).toFloat().coerceAtLeast(0f)
        val maxY = (dm.heightPixels - viewH).toFloat().coerceAtLeast(0f)
        val topDismissY = -viewH * physicsConfig.topDismissThresholdRatio

        var x = layoutParams.x.toFloat()
        var y = layoutParams.y.toFloat()
        var vx = initialVx
        var vy = initialVy

        if (y <= topDismissY && vy <= 180f) {
            stopSelf()
            return
        }

        if (hypot(vx, vy) < physicsConfig.minFlingSpeedPx) {
            layoutParams.x = x.coerceIn(minX, maxX).roundToInt()
            layoutParams.y = y.coerceIn(0f, maxY).roundToInt()
            safeUpdateWindowLayout()
            currentMotion = RobotMotion.Idle
            scheduleIdlePeek()
            return
        }

        var lastTimeNs = System.nanoTime()
        val stepper = object : Runnable {
            override fun run() {
                val now = System.nanoTime()
                val dt = ((now - lastTimeNs) / 1_000_000_000f).coerceIn(0.004f, 0.033f)
                lastTimeNs = now

                x += vx * dt
                y += vy * dt
                val decay = exp(-physicsConfig.linearDamping * dt)
                vx *= decay
                vy *= decay

                // 甩出顶部屏幕外 -> 自动收起关闭悬浮窗
                if (y <= topDismissY && vy < 0f) {
                    stopSelf()
                    return
                }

                var bounceX = 0f
                var bounceY = 0f
                if (x < minX) {
                    x = minX
                    if (vx < 0f) {
                        vx = -vx * physicsConfig.bounceRestitution
                        bounceX = -1f
                    }
                } else if (x > maxX) {
                    x = maxX
                    if (vx > 0f) {
                        vx = -vx * physicsConfig.bounceRestitution
                        bounceX = 1f
                    }
                }
                if (y > maxY) {
                    y = maxY
                    if (vy > 0f) {
                        vy = -vy * physicsConfig.bounceRestitution
                        bounceY = 1f
                    }
                }

                layoutParams.x = x.roundToInt()
                layoutParams.y = y.roundToInt()
                safeUpdateWindowLayout()

                if (bounceX != 0f || bounceY != 0f) {
                    triggerBurstMotion(RobotMotion.Bounced(bounceX, bounceY), 320L)
                } else {
                    currentMotion = RobotMotion.Walking(
                        direction = (vx / 900f).coerceIn(-1f, 1f),
                        speed = (1.0f + hypot(vx, vy) / 1400f).coerceIn(0.95f, 2.2f),
                        lookY = (vy / 900f).coerceIn(-1f, 1f),
                    )
                }

                if (hypot(vx, vy) < physicsConfig.stopSpeedPx) {
                    currentMotion = RobotMotion.Idle
                    scheduleIdlePeek()
                    return
                }
                mainHandler.postDelayed(this, 16L)
            }
        }
        flingRunnable = stepper
        mainHandler.post(stepper)
    }

    /** 静止 5 秒后自动贴近左右边缘并半隐藏“探头”偷看，不遮挡其他 App 内容 */
    private fun scheduleIdlePeek() {
        cancelIdlePeek()
        idlePeekRunnable = Runnable {
            if (!::robotView.isInitialized || showQuickMenu) return@Runnable
            val dm = resources.displayMetrics
            val viewW = (COLLAPSED_SIZE_DP * dm.density).roundToInt()
            val centerX = layoutParams.x + viewW / 2f
            peekOnRightEdge = centerX >= dm.widthPixels / 2f
            val targetX = if (peekOnRightEdge) {
                (dm.widthPixels - viewW * 0.48f).roundToInt()
            } else {
                (-viewW * 0.52f).roundToInt()
            }
            layoutParams.x = targetX
            safeUpdateWindowLayout()
            isPeekedAtEdge = true
            // 贴边探头时眼睛朝向屏幕中央偷看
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

    private fun unpeekFromEdge() {
        val dm = resources.displayMetrics
        val viewW = (COLLAPSED_SIZE_DP * dm.density).roundToInt()
        layoutParams.x = if (peekOnRightEdge) {
            (dm.widthPixels - viewW).coerceAtLeast(0)
        } else {
            0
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
        flingRunnable?.let { mainHandler.removeCallbacks(it) }
        flingRunnable = null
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
        isShowing = false
        if (::robotView.isInitialized && robotView.isAttachedToWindow) {
            windowManager.removeView(robotView)
        }
        super.onDestroy()
    }
}
