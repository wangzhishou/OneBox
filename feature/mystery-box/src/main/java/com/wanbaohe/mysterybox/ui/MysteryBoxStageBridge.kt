package com.wanbaohe.mysterybox.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.wanbaohe.engine.android.EngineController
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Kotlin <-> C++ protocol bridge for the Mystery Box 3D stage (`mystery_box_stage`).
 */
internal object MysteryBoxStageProtocol {
    const val GAME_ID = "mystery_box_stage"

    private const val CMD_SET_THEME = 301
    private const val CMD_SET_STAGE_STATE = 302
    private const val CMD_TRIGGER_RIPPLE = 303
    private const val CMD_SET_PLAYBACK = 304
    private const val CMD_ORBIT_DELTA = 305
    private const val CMD_TRIGGER_OPEN_BURST = 306

    fun sendTheme(controller: EngineController, scheme: ColorScheme) {
        val isDark = scheme.surface.luminance() < 0.5f
        val buf = ByteBuffer.allocate(52).order(ByteOrder.LITTLE_ENDIAN)
        fun putRgb(c: Color) {
            buf.putFloat(c.red)
            buf.putFloat(c.green)
            buf.putFloat(c.blue)
        }
        putRgb(scheme.primary)
        putRgb(scheme.secondary)
        putRgb(scheme.tertiary)
        putRgb(scheme.surface)
        buf.putFloat(if (isDark) 1f else 0f)
        controller.dispatchPayload(CMD_SET_THEME, buf.array())
    }

    fun sendStageState(
        controller: EngineController,
        heroCenterX: Float,
        heroCenterYFromBottom: Float,
        heroRadius: Float,
        chargeLevel: Float,
        lidOpenTarget: Float,
        rewardGlow: Float,
    ) {
        val buf = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
        buf.putFloat(heroCenterX)
        buf.putFloat(heroCenterYFromBottom)
        buf.putFloat(heroRadius)
        buf.putFloat(chargeLevel.coerceIn(0f, 1f))
        buf.putFloat(lidOpenTarget.coerceIn(0f, 1f))
        buf.putFloat(rewardGlow.coerceIn(0f, 1f))
        controller.dispatchPayload(CMD_SET_STAGE_STATE, buf.array())
    }

    fun triggerRipple(
        controller: EngineController,
        normX: Float,
        normYFromBottom: Float,
        strength: Float = 1.0f,
    ) {
        val buf = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN)
        buf.putFloat(normX.coerceIn(0.02f, 0.98f))
        buf.putFloat(normYFromBottom.coerceIn(0.02f, 0.98f))
        buf.putFloat(strength.coerceIn(0.1f, 2.0f))
        controller.dispatchPayload(CMD_TRIGGER_RIPPLE, buf.array())
    }

    fun sendPlayback(
        controller: EngineController,
        staticMode: Boolean,
        paused: Boolean,
    ) {
        val buf = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
        buf.putFloat(if (staticMode) 1f else 0f)
        buf.putFloat(if (paused) 1f else 0f)
        controller.dispatchPayload(CMD_SET_PLAYBACK, buf.array())
    }

    fun sendOrbitDelta(
        controller: EngineController,
        deltaYawRad: Float,
        deltaPitchRad: Float,
    ) {
        val buf = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
        buf.putFloat(deltaYawRad)
        buf.putFloat(deltaPitchRad)
        controller.dispatchPayload(CMD_ORBIT_DELTA, buf.array())
    }

    fun triggerOpenBurst(
        controller: EngineController,
        rewardGlow: Float,
    ) {
        val buf = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN)
        buf.putFloat(rewardGlow.coerceIn(0f, 1f))
        controller.dispatchPayload(CMD_TRIGGER_OPEN_BURST, buf.array())
    }
}
