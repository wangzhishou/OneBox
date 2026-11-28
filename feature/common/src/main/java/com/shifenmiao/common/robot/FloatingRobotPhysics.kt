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

import androidx.compose.runtime.withFrameNanos
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot

/**
 * 悬浮助手物理甩动与边界碰撞配置。
 * 纯 Kotlin 物理步进逻辑，不依赖 Activity/AppComponent，可在 App 内与全局悬浮窗 Service 复用。
 */
data class FloatingPhysicsConfig(
    /** 空气阻力系数（越大停得越快） */
    val linearDamping: Float = 2.6f,
    /** 撞击左/右/下边缘时的弹性恢复系数（0..1） */
    val bounceRestitution: Float = 0.68f,
    /** 启动惯性甩动的最低合速度（px/s） */
    val minFlingSpeedPx: Float = 220f,
    /** 判定静止的最低合速度（px/s） */
    val stopSpeedPx: Float = 45f,
    /** 最大初速度上限，防止极端快速滑动穿透（px/s） */
    val maxSpeedPx: Float = 4800f,
    /** 顶部收起触发阈值：Y 小于 `-robotHeight * topDismissThresholdRatio` 时视为甩出顶部收起 */
    val topDismissThresholdRatio: Float = 0.36f,
)

/** 物理边界矩形（左上角坐标范围） */
data class FloatingPhysicsBounds(
    val minX: Float,
    val maxX: Float,
    val maxY: Float,
    val topDismissY: Float,
    val topExitY: Float,
)

/**
 * 执行一轮基于帧时间步长的 2D 惯性甩动模拟：
 * - 撞到左/右/下边缘时弹性反弹，并通过 [onBounce] 通知外层触发震动与受惊/回弹表情；
 * - 飞出顶部 [FloatingPhysicsBounds.topDismissY] 时平滑滑出屏幕并回调 [onDismissToTop] 收起助手；
 * - 速度衰减至静止后回调 [onSettle] 落定最终坐标。
 */
suspend fun runFloatingFlingPhysics(
    startX: Float,
    startY: Float,
    initialVx: Float,
    initialVy: Float,
    bounds: FloatingPhysicsBounds,
    config: FloatingPhysicsConfig = FloatingPhysicsConfig(),
    onStep: (x: Float, y: Float, vx: Float, vy: Float) -> Unit,
    onBounce: (impactDirX: Float, impactDirY: Float) -> Unit,
    onDismissToTop: () -> Unit,
    onSettle: (finalX: Float, finalY: Float) -> Unit,
) {
    var x = startX
    var y = startY

    // 限制极端初速度
    val rawSpeed = hypot(initialVx, initialVy)
    val speedScale = if (rawSpeed > config.maxSpeedPx && rawSpeed > 0f) {
        config.maxSpeedPx / rawSpeed
    } else {
        1f
    }
    var vx = initialVx * speedScale
    var vy = initialVy * speedScale

    // 松手瞬间已位于顶部收起区且没有明显向下拉回，直接收起
    if (y <= bounds.topDismissY && vy <= 180f) {
        onDismissToTop()
        return
    }

    // 速度不足甩动阈值，直接落定在左/右/下边界内
    if (hypot(vx, vy) < config.minFlingSpeedPx) {
        val clampedX = x.coerceIn(bounds.minX, bounds.maxX)
        val clampedY = y.coerceAtMost(bounds.maxY)
        onStep(clampedX, clampedY, 0f, 0f)
        onSettle(clampedX, clampedY)
        return
    }

    var lastFrameNanos = 0L
    while (true) {
        val frameNanos = withFrameNanos { it }
        if (lastFrameNanos == 0L) {
            lastFrameNanos = frameNanos
            continue
        }
        val dt = ((frameNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.033f)
        lastFrameNanos = frameNanos

        x += vx * dt
        y += vy * dt

        // 指数阻尼减速
        val decay = exp(-config.linearDamping * dt)
        vx *= decay
        vy *= decay

        // 1. 顶部越界检测：甩到屏幕上方直接飞出并收起隐藏
        if (y <= bounds.topDismissY && vy < 0f) {
            // 补一小段滑出动画让收起更丝滑
            while (y > bounds.topExitY) {
                val exitNanos = withFrameNanos { it }
                val exitDt = ((exitNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.033f)
                lastFrameNanos = exitNanos
                val exitVy = vy.coerceAtMost(-1200f)
                y += exitVy * exitDt
                onStep(x.coerceIn(bounds.minX, bounds.maxX), y, 0f, exitVy)
            }
            onDismissToTop()
            return
        }

        // 2. 左/右/下边缘碰撞弹性反弹
        var bounceDirX = 0f
        var bounceDirY = 0f

        if (x < bounds.minX) {
            x = bounds.minX
            if (vx < 0f) {
                vx = -vx * config.bounceRestitution
                bounceDirX = -1f
            }
        } else if (x > bounds.maxX) {
            x = bounds.maxX
            if (vx > 0f) {
                vx = -vx * config.bounceRestitution
                bounceDirX = 1f
            }
        }

        if (y > bounds.maxY) {
            y = bounds.maxY
            if (vy > 0f) {
                vy = -vy * config.bounceRestitution
                bounceDirY = 1f
            }
        }

        if (bounceDirX != 0f || bounceDirY != 0f) {
            onBounce(bounceDirX, bounceDirY)
        }

        onStep(x, y, vx, vy)

        if (hypot(vx, vy) < config.stopSpeedPx && abs(vx) < config.stopSpeedPx) {
            onSettle(x.coerceIn(bounds.minX, bounds.maxX), y.coerceAtMost(bounds.maxY))
            return
        }
    }
}
