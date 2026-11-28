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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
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
import com.t8rin.logger.Logger.makeLog
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * 跨所有 App 的系统级悬浮助手服务（SYSTEM_ALERT_WINDOW）。
 *
 * 直接复用 [ActiveAssistantAvatar] 与 [FloatingPhysicsConfig]：
 * - 支持自由拖拽 + 真实甩动惯性 + 左/右/下边缘弹性反弹 + 向上甩出顶部收起关闭；
 * - 静止 5 秒自动贴边半隐藏“探头”偷看，点击或拖动立刻弹出完整形态；
 * - 单击唤醒万宝盒，长按弹出快捷胶囊（切换角色皮肤 / 收起悬浮窗）。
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
    private var velocityTracker: VelocityTracker? = null

    private var currentMotion by mutableStateOf<RobotMotion>(RobotMotion.Idle)
    private var showQuickCapsule by mutableStateOf(false)
    private var isPeekedAtEdge by mutableStateOf(false)
    private var peekOnRightEdge = true

    private var flingRunnable: Runnable? = null
    private var longPressRunnable: Runnable? = null
    private var idlePeekRunnable: Runnable? = null
    private var burstResetRunnable: Runnable? = null

    companion object {
        private const val IDLE_PEEK_DELAY_MS = 5_000L
        private const val LONG_PRESS_TIMEOUT_MS = 480L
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
                MaterialTheme {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        AnimatedVisibility(
                            visible = showQuickCapsule,
                            enter = fadeIn(),
                            exit = fadeOut(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .padding(bottom = 4.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.94f))
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "换肤",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            AssistantAvatarRegistry.cycleNext()
                                            triggerBurstMotion(RobotMotion.HappyJump, 800L)
                                            showQuickCapsule = false
                                            scheduleIdlePeek()
                                        }
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                                Text(
                                    text = "收起",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            showQuickCapsule = false
                                            stopSelf()
                                        }
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }

                        ActiveAssistantAvatar(
                            motion = currentMotion,
                            modifier = Modifier.size(104.dp),
                        )
                    }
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

                velocityTracker?.recycle()
                velocityTracker = VelocityTracker.obtain().apply { addMovement(event) }

                longPressRunnable = Runnable {
                    if (!isMoving) {
                        showQuickCapsule = !showQuickCapsule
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
                    showQuickCapsule = false
                    cancelLongPress()
                }

                if (isMoving) {
                    layoutParams.x = initialX + deltaX.roundToInt()
                    layoutParams.y = initialY + deltaY.roundToInt()
                    safeUpdateWindowLayout()
                    currentMotion = RobotMotion.Walking(
                        direction = (deltaX / 60f).coerceIn(-1f, 1f),
                        speed = 1.2f,
                        lookY = (deltaY / 60f).coerceIn(-1f, 1f),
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
                } else if (event.actionMasked == MotionEvent.ACTION_UP && !showQuickCapsule) {
                    // 单击：招手并唤醒万宝盒主界面
                    triggerBurstMotion(RobotMotion.Waving, 700L)
                    launchOneBoxApp()
                    scheduleIdlePeek()
                } else {
                    scheduleIdlePeek()
                }
            }
        }
        true
    }

    private fun startWindowFling(initialVx: Float, initialVy: Float) {
        val dm = resources.displayMetrics
        val viewW = robotView.width.takeIf { it > 0 } ?: 280
        val viewH = robotView.height.takeIf { it > 0 } ?: 280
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
            if (!::robotView.isInitialized || showQuickCapsule) return@Runnable
            val screenWidth = resources.displayMetrics.widthPixels
            val viewW = robotView.width.takeIf { it > 0 } ?: 280
            val centerX = layoutParams.x + viewW / 2f
            peekOnRightEdge = centerX >= screenWidth / 2f
            val targetX = if (peekOnRightEdge) {
                (screenWidth - viewW * 0.48f).roundToInt()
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
        val screenWidth = resources.displayMetrics.widthPixels
        val viewW = robotView.width.takeIf { it > 0 } ?: 280
        layoutParams.x = if (peekOnRightEdge) {
            (screenWidth - viewW).coerceAtLeast(0)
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

    private fun launchOneBoxApp() {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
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
