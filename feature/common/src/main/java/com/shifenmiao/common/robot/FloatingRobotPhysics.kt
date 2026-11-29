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
    /** 撞击屏幕四边安全区时的弹性恢复系数（0..1） */
    val bounceRestitution: Float = 0.68f,
    /** 启动惯性甩动的最低合速度（px/s） */
    val minFlingSpeedPx: Float = 220f,
    /** 判定静止的最低合速度（px/s） */
    val stopSpeedPx: Float = 45f,
    /** 最大初速度上限，防止极端快速滑动穿透（px/s） */
    val maxSpeedPx: Float = 4800f,
)

/** 物理边界矩形（左上角坐标安全范围，避开系统状态栏与导航栏） */
data class FloatingPhysicsBounds(
    val minX: Float,
    val maxX: Float,
    val minY: Float,
    val maxY: Float,
)

/** 单帧物理步进结果，供 Compose `withFrameNanos` 与 Service `Choreographer` 共用 */
sealed interface FloatingFlingStepResult {
    data class Running(
        val x: Float,
        val y: Float,
        val vx: Float,
        val vy: Float,
        val bounceDirX: Float,
        val bounceDirY: Float,
    ) : FloatingFlingStepResult

    data class Settled(
        val finalX: Float,
        val finalY: Float,
    ) : FloatingFlingStepResult
}

/**
 * 帧无关的 2D 惯性甩动与四边安全区弹性碰撞步进器。
 * App 内 Compose 与跨 App `FloatingRobotService` 共用同一套物理状态机，避免双份实现与手感漂移。
 */
class FloatingFlingStepper(
    startX: Float,
    startY: Float,
    initialVx: Float,
    initialVy: Float,
    private val bounds: FloatingPhysicsBounds,
    private val config: FloatingPhysicsConfig = FloatingPhysicsConfig(),
) {
    var x: Float = startX
        private set
    var y: Float = startY
        private set
    var vx: Float
        private set
    var vy: Float
        private set

    init {
        val rawSpeed = hypot(initialVx, initialVy)
        val speedScale = if (rawSpeed > config.maxSpeedPx && rawSpeed > 0f) {
            config.maxSpeedPx / rawSpeed
        } else {
            1f
        }
        vx = initialVx * speedScale
        vy = initialVy * speedScale
    }

    /** 校验初始状态是否无需进入帧循环（速度低于阈值直接夹紧落定） */
    fun checkImmediateOutcome(): FloatingFlingStepResult? {
        if (hypot(vx, vy) < config.minFlingSpeedPx) {
            x = x.coerceIn(bounds.minX, bounds.maxX)
            y = y.coerceIn(bounds.minY, bounds.maxY)
            vx = 0f
            vy = 0f
            return FloatingFlingStepResult.Settled(x, y)
        }
        return null
    }

    /** 按帧间隔 [dtSeconds] 推进一步物理模拟 */
    fun step(dtSeconds: Float): FloatingFlingStepResult {
        val dt = dtSeconds.coerceIn(0.001f, 0.033f)

        x += vx * dt
        y += vy * dt

        val decay = exp(-config.linearDamping * dt)
        vx *= decay
        vy *= decay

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

        if (y < bounds.minY) {
            y = bounds.minY
            if (vy < 0f) {
                vy = -vy * config.bounceRestitution
                bounceDirY = -1f
            }
        } else if (y > bounds.maxY) {
            y = bounds.maxY
            if (vy > 0f) {
                vy = -vy * config.bounceRestitution
                bounceDirY = 1f
            }
        }

        if (hypot(vx, vy) < config.stopSpeedPx && abs(vx) < config.stopSpeedPx && abs(vy) < config.stopSpeedPx) {
            x = x.coerceIn(bounds.minX, bounds.maxX)
            y = y.coerceIn(bounds.minY, bounds.maxY)
            return FloatingFlingStepResult.Settled(x, y)
        }

        return FloatingFlingStepResult.Running(
            x = x,
            y = y,
            vx = vx,
            vy = vy,
            bounceDirX = bounceDirX,
            bounceDirY = bounceDirY,
        )
    }
}

/**
 * 执行一轮基于帧时间步长的 2D 惯性甩动模拟：
 * - 撞到上/下/左/右安全区边缘时弹性反弹，并通过 [onBounce] 通知外层触发震动与受惊/回弹表情；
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
    onSettle: (finalX: Float, finalY: Float) -> Unit,
) {
    val stepper = FloatingFlingStepper(
        startX = startX,
        startY = startY,
        initialVx = initialVx,
        initialVy = initialVy,
        bounds = bounds,
        config = config,
    )

    when (val immediate = stepper.checkImmediateOutcome()) {
        is FloatingFlingStepResult.Settled -> {
            onStep(immediate.finalX, immediate.finalY, 0f, 0f)
            onSettle(immediate.finalX, immediate.finalY)
            return
        }
        else -> Unit
    }

    var lastFrameNanos = 0L
    while (true) {
        val frameNanos = withFrameNanos { it }
        if (lastFrameNanos == 0L) {
            lastFrameNanos = frameNanos
            continue
        }
        val dt = (frameNanos - lastFrameNanos) / 1_000_000_000f
        lastFrameNanos = frameNanos

        when (val result = stepper.step(dt)) {
            is FloatingFlingStepResult.Settled -> {
                onStep(result.finalX, result.finalY, 0f, 0f)
                onSettle(result.finalX, result.finalY)
                return
            }
            is FloatingFlingStepResult.Running -> {
                if (result.bounceDirX != 0f || result.bounceDirY != 0f) {
                    onBounce(result.bounceDirX, result.bounceDirY)
                }
                onStep(result.x, result.y, result.vx, result.vy)
            }
        }
    }
}
