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

package com.wanbaohe.textcard.data.render

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Shader
import androidx.annotation.DrawableRes
import java.util.concurrent.ConcurrentHashMap

/**
 * 本地微纹理（256×256 / 128×128，总计 32 KB）解码与 [BitmapShader] 缓存。
 * 预览与导出共用同一份缓存，避免重复解码，显存占用 < 300 KB。
 */
internal object PaperTextureBitmaps {

    private val bitmaps = ConcurrentHashMap<Int, Bitmap>()
    private val shaders = ConcurrentHashMap<Int, BitmapShader>()

    fun shader(context: Context, @DrawableRes resId: Int): BitmapShader? {
        shaders[resId]?.let { return it }
        val bitmap = decode(context.applicationContext, resId) ?: return null
        return shaders.computeIfAbsent(resId) {
            BitmapShader(bitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        }
    }

    private fun decode(context: Context, @DrawableRes resId: Int): Bitmap? {
        bitmaps[resId]?.let { if (!it.isRecycled) return it }
        val options = BitmapFactory.Options().apply {
            inScaled = false
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = runCatching {
            BitmapFactory.decodeResource(context.resources, resId, options)
        }.getOrNull() ?: return null
        bitmaps[resId] = decoded
        return decoded
    }
}
