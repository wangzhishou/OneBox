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
 */

package com.wanbaohe.blessingwall.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.wanbaohe.blessingwall.model.BlessingType
import com.wanbaohe.engine.android.EngineController
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * 祈福墙 OpenGL ES 3.0 2.5D 静室光影舞台（`blessing_sanctuary_stage`）Kotlin ↔ C++ 协议桥。
 */
internal object BlessingStageProtocol {
    const val GAME_ID = "blessing_sanctuary_stage"

    private const val CMD_SET_ARCHETYPE = 300
    private const val CMD_SET_THEME = 301
    private const val CMD_SET_STAGE_STATE = 302
    private const val CMD_TRIGGER_RIPPLE = 303
    private const val CMD_SET_PLAYBACK = 304
    private const val CMD_ORBIT_DELTA = 305

    /** 0..7 = 纯代码 3D SDF 器物雕塑；-1 = 原生 SVG 矢量人物主题（观音/财神/天使/丘比特）。 */
    fun artifact3DIdFor(type: BlessingType): Int = when (type) {
        BlessingType.WOODEN_FISH -> 0
        BlessingType.INCENSE -> 1
        BlessingType.LUCKY_CAT -> 2
        BlessingType.HAMSA -> 3
        BlessingType.CLOVER -> 4
        BlessingType.DREAMCATCHER -> 5
        BlessingType.WISHBONE -> 6
        BlessingType.HORSESHOE -> 7
        BlessingType.GUANYIN,
        BlessingType.WEALTH_GOD,
        BlessingType.ANGEL,
        BlessingType.CUPID,
        -> -1
    }

    fun is3DArtifact(type: BlessingType): Boolean = artifact3DIdFor(type) >= 0

    /** 0=ZenWood, 1=SacredHalo, 2=IncenseFlow, 3=StarryVeil */
    fun archetypeFor(type: BlessingType): Int = when (type) {
        BlessingType.WOODEN_FISH, BlessingType.LUCKY_CAT -> 0
        BlessingType.GUANYIN, BlessingType.WEALTH_GOD, BlessingType.HAMSA -> 1
        BlessingType.INCENSE -> 2
        BlessingType.ANGEL, BlessingType.CUPID, BlessingType.CLOVER,
        BlessingType.DREAMCATCHER, BlessingType.WISHBONE, BlessingType.HORSESHOE -> 3
    }

    /** 主题专属温润光色锚点（经着色器 clampLuma 与 MaterialTheme 调和，保证浅深色对比稳定）。 */
    fun auraAccentFor(type: BlessingType): Color = when (type) {
        BlessingType.WOODEN_FISH -> Color(0xFFD99A44)
        BlessingType.WEALTH_GOD -> Color(0xFFE5A93B)
        BlessingType.GUANYIN -> Color(0xFFE6BE78)
        BlessingType.INCENSE -> Color(0xFFC89B5B)
        BlessingType.HAMSA -> Color(0xFF4B94C4)
        BlessingType.CUPID -> Color(0xFFE07C95)
        BlessingType.CLOVER -> Color(0xFF5FA86B)
        BlessingType.ANGEL -> Color(0xFFE3C279)
        BlessingType.LUCKY_CAT -> Color(0xFFE29B47)
        BlessingType.DREAMCATCHER -> Color(0xFF9A7EC8)
        BlessingType.WISHBONE -> Color(0xFFDCA957)
        BlessingType.HORSESHOE -> Color(0xFFD9A343)
    }

    fun sendArchetype(controller: EngineController, type: BlessingType) {
        val accent = auraAccentFor(type)
        val buf = ByteBuffer.allocate(20).order(ByteOrder.LITTLE_ENDIAN)
        buf.putInt(archetypeFor(type))
        buf.putFloat(accent.red)
        buf.putFloat(accent.green)
        buf.putFloat(accent.blue)
        buf.putInt(artifact3DIdFor(type))
        controller.dispatchPayload(CMD_SET_ARCHETYPE, buf.array())
    }

    fun sendOrbitDelta(controller: EngineController, deltaYawRad: Float, deltaPitchRad: Float) {
        val buf = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
        buf.putFloat(deltaYawRad)
        buf.putFloat(deltaPitchRad)
        controller.dispatchPayload(CMD_ORBIT_DELTA, buf.array())
    }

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
        ritualProgress: Float,
    ) {
        val buf = ByteBuffer.allocate(20).order(ByteOrder.LITTLE_ENDIAN)
        buf.putFloat(heroCenterX)
        buf.putFloat(heroCenterYFromBottom)
        buf.putFloat(heroRadius)
        buf.putFloat(chargeLevel.coerceIn(0f, 1f))
        buf.putFloat(ritualProgress.coerceIn(0f, 1f))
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
        buf.putFloat(strength)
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
}
