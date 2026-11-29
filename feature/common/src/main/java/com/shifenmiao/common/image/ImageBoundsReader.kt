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

package com.shifenmiao.common.image

import android.content.Context
import android.graphics.BitmapFactory
import android.media.ExifInterface
import androidx.core.net.toUri
import com.t8rin.imagetoolbox.core.domain.model.IntegerSize

/**
 * 轻量读取图片原始分辨率（仅解析文件头与 EXIF 旋转方向，不分配任何像素内存），
 * 用于在预览降采样链路下仍向导出面板准确汇报真实输出尺寸。
 */
object ImageBoundsReader {

    fun readOriginalSize(context: Context, uriString: String): IntegerSize? {
        if (uriString.isBlank()) return null
        return runCatching {
            val uri = uriString.toUri()
            val options = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, options)
            }
            val rawW = options.outWidth
            val rawH = options.outHeight
            if (rawW <= 0 || rawH <= 0) return@runCatching null

            val orientation = runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                }
            }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL

            val swapped = orientation == ExifInterface.ORIENTATION_ROTATE_90 ||
                orientation == ExifInterface.ORIENTATION_ROTATE_270 ||
                orientation == ExifInterface.ORIENTATION_TRANSPOSE ||
                orientation == ExifInterface.ORIENTATION_TRANSVERSE

            if (swapped) IntegerSize(rawH, rawW) else IntegerSize(rawW, rawH)
        }.getOrNull()
    }
}
