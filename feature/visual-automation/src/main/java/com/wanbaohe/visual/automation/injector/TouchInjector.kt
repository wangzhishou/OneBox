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

package com.wanbaohe.visual.automation.injector

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.core.view.children
import com.t8rin.modalsheet.PopupOverlayRoles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * 在 App 内部注入触摸事件，模拟用户点击、滑动、长按。
 *
 * 关键升级：
 * - **AI 壳层穿透派发**：按 Z 序查找 `decorView` 下最高层的非 AI 壳层子 View
 *   （跳过标记为 `AI_CHAT` / `AI_CONFIRMATION` / `AI_AUTOMATION_HUD` 的浮层，保留业务弹窗），
 *   整段手势锁定同一目标根视图并转换局部坐标，避免点到聊天面板或确认框；
 * - **触摸源标记**：为合成 `MotionEvent` 设置 `InputDevice.SOURCE_TOUCHSCREEN`，
 *   保证 Compose 与 WebView 按真实触屏手势处理；
 * - **视觉反馈指示器**：提供非拦截式红圈点击与起止滑动反馈，自带 `AI_AUTOMATION_HUD` 标记。
 */
object TouchInjector {

    /**
     * 单点点击指定窗口像素坐标。
     */
    suspend fun performClick(
        activity: Activity,
        x: Float,
        y: Float,
        showIndicator: Boolean = false,
    ) {
        withContext(Dispatchers.Main.immediate) {
            if (showIndicator) {
                showClickIndicator(activity, x, y)
            }
            val decorView = activity.window.decorView as ViewGroup
            val target = resolveDispatchTarget(decorView, x, y)
            val localX = x - target.x
            val localY = y - target.y
            val downTime = SystemClock.uptimeMillis()

            val downEvent = obtainTouchEvent(
                downTime = downTime,
                eventTime = downTime,
                action = MotionEvent.ACTION_DOWN,
                x = localX,
                y = localY,
            )
            target.dispatchTouchEvent(downEvent)

            delay(80)

            val upEvent = obtainTouchEvent(
                downTime = downTime,
                eventTime = downTime + 80,
                action = MotionEvent.ACTION_UP,
                x = localX,
                y = localY,
            )
            target.dispatchTouchEvent(upEvent)

            downEvent.recycle()
            upEvent.recycle()
        }
    }

    /**
     * 长按指定窗口像素坐标。
     */
    suspend fun performLongPress(
        activity: Activity,
        x: Float,
        y: Float,
        durationMs: Long = 800L,
        showIndicator: Boolean = false,
    ) {
        withContext(Dispatchers.Main.immediate) {
            if (showIndicator) {
                showClickIndicator(activity, x, y, durationMs = durationMs.coerceIn(400L, 1500L))
            }
            val decorView = activity.window.decorView as ViewGroup
            val target = resolveDispatchTarget(decorView, x, y)
            val localX = x - target.x
            val localY = y - target.y
            val downTime = SystemClock.uptimeMillis()

            val downEvent = obtainTouchEvent(
                downTime = downTime,
                eventTime = downTime,
                action = MotionEvent.ACTION_DOWN,
                x = localX,
                y = localY,
            )
            target.dispatchTouchEvent(downEvent)

            delay(durationMs)

            val upEvent = obtainTouchEvent(
                downTime = downTime,
                eventTime = downTime + durationMs,
                action = MotionEvent.ACTION_UP,
                x = localX,
                y = localY,
            )
            target.dispatchTouchEvent(upEvent)

            downEvent.recycle()
            upEvent.recycle()
        }
    }

    /**
     * 滑动操作（整段手势锁定起点命中的非 AI 壳层目标视图）。
     */
    suspend fun performSwipe(
        activity: Activity,
        fromX: Float,
        fromY: Float,
        toX: Float,
        toY: Float,
        durationMs: Long = 300L,
        showIndicator: Boolean = false,
    ) {
        withContext(Dispatchers.Main.immediate) {
            if (showIndicator) {
                showClickIndicator(activity, fromX, fromY, durationMs = 280L)
            }
            val decorView = activity.window.decorView as ViewGroup
            val target = resolveDispatchTarget(decorView, fromX, fromY)
            val startX = fromX - target.x
            val startY = fromY - target.y
            val endX = toX - target.x
            val endY = toY - target.y
            val downTime = SystemClock.uptimeMillis()
            val clampedDuration = durationMs.coerceIn(120L, 3000L)
            val steps = (clampedDuration / 16L).toInt().coerceIn(8, 60)
            val stepDelay = (clampedDuration / steps).coerceAtLeast(8L)

            val downEvent = obtainTouchEvent(
                downTime = downTime,
                eventTime = downTime,
                action = MotionEvent.ACTION_DOWN,
                x = startX,
                y = startY,
            )
            target.dispatchTouchEvent(downEvent)

            for (i in 1..steps) {
                val progress = i / steps.toFloat()
                val currentX = startX + (endX - startX) * progress
                val currentY = startY + (endY - startY) * progress
                val moveTime = downTime + i * stepDelay
                val moveEvent = obtainTouchEvent(
                    downTime = downTime,
                    eventTime = moveTime,
                    action = MotionEvent.ACTION_MOVE,
                    x = currentX,
                    y = currentY,
                )
                target.dispatchTouchEvent(moveEvent)
                moveEvent.recycle()
                delay(stepDelay)
            }

            val upEvent = obtainTouchEvent(
                downTime = downTime,
                eventTime = downTime + clampedDuration,
                action = MotionEvent.ACTION_UP,
                x = endX,
                y = endY,
            )
            target.dispatchTouchEvent(upEvent)

            downEvent.recycle()
            upEvent.recycle()

            if (showIndicator) {
                showClickIndicator(activity, toX, toY, durationMs = 280L)
            }
        }
    }

    /**
     * 在屏幕上绘制非拦截式的点击涟漪指示圆环（自带 `AI_AUTOMATION_HUD` 标记，不入截图也不吞点击）。
     */
    fun showClickIndicator(
        activity: Activity,
        x: Float,
        y: Float,
        durationMs: Long = 420L,
    ) {
        val decorView = activity.window.decorView as? ViewGroup ?: return
        val density = activity.resources.displayMetrics.density
        val size = (38 * density).toInt()
        val indicator = View(activity).apply {
            isClickable = false
            isFocusable = false
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            PopupOverlayRoles.tagView(this, PopupOverlayRoles.AI_AUTOMATION_HUD)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(96, 255, 82, 82))
                setStroke((2.5f * density).toInt().coerceAtLeast(2), Color.argb(230, 255, 82, 82))
            }
            layoutParams = FrameLayout.LayoutParams(size, size)
            this.x = x - size / 2f
            this.y = y - size / 2f
            alpha = 0.9f
            elevation = 999f
        }

        decorView.addView(indicator)
        indicator.animate()
            .alpha(0f)
            .scaleX(1.85f)
            .scaleY(1.85f)
            .setDuration(durationMs)
            .withEndAction {
                runCatching { decorView.removeView(indicator) }
            }
            .start()
    }

    /**
     * 按 Z 顺序从顶到底查找命中 `(x, y)` 的第一个可见非 AI 壳层子 View。
     * 若无直接命中的子 View，回退到最高层的非 AI 壳层子 View 或 `decorView` 本身。
     */
    internal fun resolveDispatchTarget(decorView: ViewGroup, x: Float, y: Float): View {
        val nonAiChildren = decorView.children
            .filter { child ->
                child.visibility == View.VISIBLE &&
                    child.alpha > 0.01f &&
                    !PopupOverlayRoles.isAiShellOverlay(child) &&
                    child.id != android.R.id.statusBarBackground &&
                    child.id != android.R.id.navigationBarBackground
            }
            .sortedByDescending { it.z }
            .toList()

        val hit = nonAiChildren.firstOrNull { child ->
            val left = child.x
            val top = child.y
            x >= left && x <= left + child.width && y >= top && y <= top + child.height
        }
        return hit ?: nonAiChildren.firstOrNull() ?: decorView
    }

    /**
     * 根据窗口坐标查找非 AI 壳层下的目标 View（供输入焦点兜底与调试）。
     */
    fun findViewAt(activity: Activity, x: Float, y: Float): View? {
        val decorView = activity.window.decorView as? ViewGroup ?: return null
        val targetRoot = resolveDispatchTarget(decorView, x, y)
        return findViewAtRecursive(targetRoot, x.toInt(), y.toInt())
    }

    private fun obtainTouchEvent(
        downTime: Long,
        eventTime: Long,
        action: Int,
        x: Float,
        y: Float,
    ): MotionEvent = MotionEvent.obtain(downTime, eventTime, action, x, y, 0).apply {
        source = InputDevice.SOURCE_TOUCHSCREEN
    }

    private fun findViewAtRecursive(view: View, x: Int, y: Int): View? {
        if (view.visibility != View.VISIBLE || PopupOverlayRoles.isAiShellOverlay(view)) return null
        val location = IntArray(2)
        view.getLocationInWindow(location)
        val left = location[0]
        val top = location[1]
        val right = left + view.width
        val bottom = top + view.height

        if (x in left..right && y in top..bottom) {
            if (view is ViewGroup) {
                for (i in view.childCount - 1 downTo 0) {
                    val child = view.getChildAt(i)
                    val found = findViewAtRecursive(child, x, y)
                    if (found != null) return found
                }
            }
            return view
        }
        return null
    }
}
