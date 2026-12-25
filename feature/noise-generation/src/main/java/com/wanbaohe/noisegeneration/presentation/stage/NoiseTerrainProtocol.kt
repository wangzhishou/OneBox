/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.noisegeneration.presentation.stage

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.wanbaohe.engine.android.EngineController
import java.nio.ByteBuffer
import java.nio.ByteOrder

internal object NoiseTerrainProtocol {
    const val GAME_ID = "noise_terrain_stage"
    const val GRID_SIZE = 128
    const val DEFAULT_YAW = 0.58f
    const val DEFAULT_PITCH = 0.62f
    const val DEFAULT_ZOOM = 1.0f

    const val MIN_PITCH = 0.20f
    const val MAX_PITCH = 1.32f
    const val MIN_ZOOM = 0.70f
    const val MAX_ZOOM = 1.75f

    private const val CMD_UPLOAD_HEIGHTS = 256
    private const val CMD_SET_CAMERA = 257
    private const val CMD_SET_THEME = 258
    private const val CMD_SET_VIEWPORT = 259

    fun sendHeights(controller: EngineController, heights: ByteArray) {
        if (heights.size != GRID_SIZE * GRID_SIZE) return
        val buf = ByteBuffer.allocate(8 + heights.size).order(ByteOrder.LITTLE_ENDIAN)
        buf.putInt(GRID_SIZE)
        buf.putInt(GRID_SIZE)
        buf.put(heights)
        controller.dispatchPayload(CMD_UPLOAD_HEIGHTS, buf.array())
    }

    fun sendCamera(
        controller: EngineController,
        yaw: Float,
        pitch: Float,
        zoom: Float,
    ) {
        if (!yaw.isFinite() || !pitch.isFinite() || !zoom.isFinite()) return
        val buf = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN)
        buf.putFloat(yaw)
        buf.putFloat(pitch.coerceIn(MIN_PITCH, MAX_PITCH))
        buf.putFloat(zoom.coerceIn(MIN_ZOOM, MAX_ZOOM))
        controller.dispatchPayload(CMD_SET_CAMERA, buf.array())
    }

    fun sendViewport(
        controller: EngineController,
        aspect: Float,
        safeTopFrac: Float,
        safeBottomFrac: Float,
    ) {
        if (!aspect.isFinite() || aspect <= 0f) return
        if (!safeTopFrac.isFinite() || !safeBottomFrac.isFinite()) return
        val buf = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN)
        buf.putFloat(aspect)
        buf.putFloat(safeTopFrac.coerceIn(0f, 0.38f))
        buf.putFloat(safeBottomFrac.coerceIn(0f, 0.38f))
        controller.dispatchPayload(CMD_SET_VIEWPORT, buf.array())
    }

    fun sendTheme(controller: EngineController, scheme: ColorScheme) {
        val isDark = scheme.surface.luminance() < 0.5f
        val buf = ByteBuffer.allocate(64).order(ByteOrder.LITTLE_ENDIAN)
        fun putRgb(c: Color) {
            buf.putFloat(c.red)
            buf.putFloat(c.green)
            buf.putFloat(c.blue)
        }
        putRgb(scheme.primary)
        putRgb(scheme.secondary)
        putRgb(scheme.tertiary)
        putRgb(scheme.surface)
        putRgb(scheme.onSurface)
        buf.putFloat(if (isDark) 1f else 0f)
        controller.dispatchPayload(CMD_SET_THEME, buf.array())
    }
}
