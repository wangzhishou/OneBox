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

package com.wanbaohe.decisionwheel.ui

import androidx.compose.ui.graphics.Color
import com.wanbaohe.engine.android.EngineController
import java.nio.ByteBuffer
import java.nio.ByteOrder

internal object DecisionWheelStageProtocol {
    const val GAME_ID = "decision_wheel_stage"

    private const val CMD_SET_THEME = 321
    private const val CMD_SET_LAYOUT = 322
    private const val CMD_SET_PEGS = 323
    private const val CMD_START_SPIN = 324
    private const val CMD_DRAG_DELTA = 325
    private const val CMD_SET_HUB_PRESS = 326
    private const val CMD_SET_HIGHLIGHT = 327
    private const val CMD_SET_TILT = 328
    private const val CMD_SET_PLAYBACK = 329
    private const val CMD_UPLOAD_DIAL_TEXTURE = 330
    private const val CMD_SNAP_ANGLE = 331
    private const val CMD_ORBIT_DELTA = 332

    fun sendTheme(
        controller: EngineController,
        primary: Color,
        secondary: Color,
        tertiary: Color,
        surface: Color,
        onSurface: Color,
        isDark: Boolean,
    ) {
        val buf = ByteBuffer.allocate(64).order(ByteOrder.LITTLE_ENDIAN)
        fun putRgb(c: Color) {
            buf.putFloat(c.red)
            buf.putFloat(c.green)
            buf.putFloat(c.blue)
        }
        putRgb(primary)
        putRgb(secondary)
        putRgb(tertiary)
        putRgb(surface)
        putRgb(onSurface)
        buf.putFloat(if (isDark) 1f else 0f)
        controller.dispatchPayload(CMD_SET_THEME, buf.array())
    }

    fun sendLayout(
        controller: EngineController,
        heroCenterX: Float,
        heroCenterYFromBottom: Float,
        heroScale: Float,
        pitchRad: Float = 0.36f,
        yawRad: Float = 0f,
        depthFactor: Float = 0.55f,
    ) {
        val buf = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
            .putFloat(heroCenterX)
            .putFloat(heroCenterYFromBottom)
            .putFloat(heroScale)
            .putFloat(pitchRad)
            .putFloat(yawRad)
            .putFloat(depthFactor)
        controller.dispatch(CMD_SET_LAYOUT, buf.array())
    }

    fun sendPegs(
        controller: EngineController,
        pegAnglesDeg: List<Float>,
    ) {
        val capped = pegAnglesDeg.take(32)
        val buf = ByteBuffer.allocate(4 + capped.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        buf.putInt(capped.size)
        capped.forEach { buf.putFloat(it) }
        controller.dispatchPayload(CMD_SET_PEGS, buf.array())
    }

    fun sendStartSpin(
        controller: EngineController,
        targetAngleDeg: Float,
        durationSec: Float,
        winnerIndex: Int,
        winnerStartDeg: Float,
        winnerSweepDeg: Float,
        boostFactor: Float = 0f,
    ) {
        val buf = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
            .putFloat(targetAngleDeg)
            .putFloat(durationSec)
            .putFloat(winnerIndex.toFloat())
            .putFloat(winnerStartDeg)
            .putFloat(winnerSweepDeg)
            .putFloat(boostFactor)
        controller.dispatch(CMD_START_SPIN, buf.array())
    }

    fun sendDragDelta(
        controller: EngineController,
        deltaDeg: Float,
        isDragging: Boolean,
    ) {
        val buf = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
            .putFloat(deltaDeg)
            .putFloat(if (isDragging) 1f else 0f)
        controller.dispatch(CMD_DRAG_DELTA, buf.array())
    }

    fun sendHubPress(controller: EngineController, pressDepth: Float) {
        val buf = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN)
            .putFloat(pressDepth.coerceIn(0f, 1f))
        controller.dispatch(CMD_SET_HUB_PRESS, buf.array())
    }

    fun sendHighlight(
        controller: EngineController,
        hasHighlight: Boolean,
        startDeg: Float,
        sweepDeg: Float,
    ) {
        val buf = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN)
            .putFloat(if (hasHighlight) 1f else 0f)
            .putFloat(startDeg)
            .putFloat(sweepDeg)
        controller.dispatch(CMD_SET_HIGHLIGHT, buf.array())
    }

    fun sendTilt(controller: EngineController, tiltX: Float, tiltY: Float) {
        val buf = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
            .putFloat(tiltX)
            .putFloat(tiltY)
        controller.dispatch(CMD_SET_TILT, buf.array())
    }

    fun sendPlayback(controller: EngineController, staticMode: Boolean, paused: Boolean) {
        val buf = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
            .putFloat(if (staticMode) 1f else 0f)
            .putFloat(if (paused) 1f else 0f)
        controller.dispatch(CMD_SET_PLAYBACK, buf.array())
    }

    fun uploadDialTexture(controller: EngineController, rgbaPayload: ByteArray) {
        controller.dispatchPayload(CMD_UPLOAD_DIAL_TEXTURE, rgbaPayload)
    }

    fun sendSnapAngle(controller: EngineController, angleDeg: Float, clearHighlight: Boolean) {
        val buf = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
            .putFloat(angleDeg)
            .putFloat(if (clearHighlight) 1f else 0f)
        controller.dispatch(CMD_SNAP_ANGLE, buf.array())
    }

    fun sendOrbitDelta(controller: EngineController, deltaYawRad: Float, deltaPitchRad: Float) {
        val buf = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
            .putFloat(deltaYawRad)
            .putFloat(deltaPitchRad)
        controller.dispatch(CMD_ORBIT_DELTA, buf.array())
    }
}
