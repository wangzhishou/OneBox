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

package com.wanbaohe.poem.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.wanbaohe.engine.android.EngineController
import com.wanbaohe.poem.model.PoemMood
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * 诗词 OpenGL ES 3.0 舞台（`poem_ink_stage`）Kotlin ↔ C++ 协议桥。
 */
internal object PoemStageProtocol {
    const val GAME_ID = "poem_ink_stage"

    const val CMD_SET_MOOD = 256
    const val CMD_SET_THEME = 257
    const val CMD_SET_INTERACTION = 258
    const val CMD_SET_PLAYBACK = 259
    const val CMD_TRIGGER_RIPPLE = 260
    const val CMD_TRIGGER_SEAL_STAMP = 261
    const val CMD_UPLOAD_XUAN_TEXTURE = 262
    const val CMD_UPLOAD_INK_ATLAS = 263
    const val CMD_PLAY_GUQIN_NOTE = 264

    private const val ASSET_XUAN_PAPER = "poem/poem_xuan_paper_tile.webp"
    private const val ASSET_INK_ATLAS = "poem/poem_ink_stamps_atlas.webp"

    fun sendMood(controller: EngineController, mood: PoemMood, playChime: Boolean) {
        val buf = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
        buf.putInt(mood.nativeId)
        buf.putFloat(if (playChime) 1f else 0f)
        controller.dispatchPayload(CMD_SET_MOOD, buf.array())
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

    fun sendInteraction(
        controller: EngineController,
        tiltX: Float,
        tiltY: Float,
        scrollProgress: Float,
        pagerOffset: Float,
        heroCenterX: Float,
        heroCenterY: Float,
        heroRadius: Float,
    ) {
        val buf = ByteBuffer.allocate(28).order(ByteOrder.LITTLE_ENDIAN)
        buf.putFloat(tiltX)
        buf.putFloat(tiltY)
        buf.putFloat(scrollProgress)
        buf.putFloat(pagerOffset)
        buf.putFloat(heroCenterX)
        buf.putFloat(heroCenterY)
        buf.putFloat(heroRadius)
        controller.dispatchPayload(CMD_SET_INTERACTION, buf.array())
    }

    fun sendPlayback(
        controller: EngineController,
        reciteActive: Boolean,
        audioEnabled: Boolean,
        staticMode: Boolean,
    ) {
        val buf = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN)
        buf.putFloat(if (reciteActive) 1f else 0f)
        buf.putFloat(if (audioEnabled) 1f else 0f)
        buf.putFloat(if (staticMode) 1f else 0f)
        controller.dispatchPayload(CMD_SET_PLAYBACK, buf.array())
    }

    fun triggerRipple(controller: EngineController, normX: Float, normYFromBottom: Float, strength: Float = 1f) {
        val buf = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN)
        buf.putFloat(normX)
        buf.putFloat(normYFromBottom)
        buf.putFloat(strength)
        controller.dispatchPayload(CMD_TRIGGER_RIPPLE, buf.array())
    }

    fun triggerSealStamp(controller: EngineController, normX: Float, normYFromBottom: Float, favorited: Boolean) {
        val buf = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN)
        buf.putFloat(normX)
        buf.putFloat(normYFromBottom)
        buf.putFloat(if (favorited) 1f else 0f)
        controller.dispatchPayload(CMD_TRIGGER_SEAL_STAMP, buf.array())
    }

    fun playGuqinNote(
        controller: EngineController,
        normX: Float,
        normYFromBottom: Float,
        pitchIndex: Int,
        isPing: Boolean,
        isRhyme: Boolean,
    ) {
        val buf = ByteBuffer.allocate(20).order(ByteOrder.LITTLE_ENDIAN)
        buf.putFloat(normX.coerceIn(0.05f, 0.95f))
        buf.putFloat(normYFromBottom.coerceIn(0.05f, 0.95f))
        buf.putFloat(pitchIndex.coerceIn(0, 5).toFloat())
        buf.putFloat(if (isPing) 1f else 0f)
        buf.putFloat(if (isRhyme) 1f else 0f)
        controller.dispatchPayload(CMD_PLAY_GUQIN_NOTE, buf.array())
    }

    /** 在 IO 线程一次性解码 2 张微 WebP 为 R8 字节流上传至 OpenGL ES 3.0，失败自动回落纯数学噪声 */
    fun uploadMicroTextures(context: Context, controller: EngineController) {
        decodeAssetToR8Payload(context, ASSET_XUAN_PAPER)?.let {
            controller.dispatchPayload(CMD_UPLOAD_XUAN_TEXTURE, it)
        }
        decodeAssetToR8Payload(context, ASSET_INK_ATLAS)?.let {
            controller.dispatchPayload(CMD_UPLOAD_INK_ATLAS, it)
        }
    }

    private fun decodeAssetToR8Payload(context: Context, assetPath: String): ByteArray? = runCatching {
        val opts = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inScaled = false
        }
        val bitmap = context.assets.open(assetPath).use { BitmapFactory.decodeStream(it, null, opts) }
            ?: return@runCatching null
        try {
            val w = bitmap.width
            val h = bitmap.height
            val pixels = IntArray(w * h)
            bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
            val payload = ByteArray(8 + w * h)
            ByteBuffer.wrap(payload, 0, 8).order(ByteOrder.LITTLE_ENDIAN).apply {
                putInt(w)
                putInt(h)
            }
            for (i in pixels.indices) {
                val argb = pixels[i]
                // Single-channel grayscale luminance extraction
                val r = (argb ushr 16) and 0xFF
                val g = (argb ushr 8) and 0xFF
                val b = argb and 0xFF
                payload[8 + i] = ((r * 77 + g * 150 + b * 29) ushr 8).toByte()
            }
            payload
        } finally {
            bitmap.recycle()
        }
    }.getOrNull()
}
