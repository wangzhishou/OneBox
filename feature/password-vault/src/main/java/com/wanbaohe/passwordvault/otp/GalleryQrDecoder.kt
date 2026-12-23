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
 *
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.wanbaohe.passwordvault.otp

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import com.t8rin.imagetoolbox.core.domain.content.safeOpenInputStream
import io.github.g00fy2.quickie.extensions.readQrCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/**
 * 从系统相册图片 URI 解码二维码原始内容（供密码本“从相册导入 2FA 二维码”使用）。
 */
object GalleryQrDecoder {

    suspend fun decodeFromUri(context: Context, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            val bitmap = runCatching { loadSoftwareBitmap(context, uri) }.getOrNull()
                ?: return@withContext Result.failure(IllegalArgumentException("Unable to decode image"))

            try {
                withContext(Dispatchers.Default) {
                    suspendCancellableCoroutine { continuation ->
                        bitmap.readQrCode(
                            barcodeFormats = IntArray(0),
                            onSuccess = { content ->
                                val raw = content.rawValue
                                    ?: content.rawBytes?.toString(Charsets.UTF_8)
                                    ?: ""
                                if (raw.isNotBlank()) {
                                    continuation.resume(Result.success(raw))
                                } else {
                                    continuation.resume(Result.failure(IllegalStateException("Empty QR code")))
                                }
                            },
                            onFailure = { err ->
                                continuation.resume(Result.failure(err))
                            },
                        )
                    }
                }
            } finally {
                if (!bitmap.isRecycled) {
                    bitmap.recycle()
                }
            }
        }

    private fun loadSoftwareBitmap(context: Context, uri: Uri): Bitmap? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val maxDim = maxOf(info.size.width, info.size.height)
                if (maxDim > MAX_IMAGE_DIMENSION) {
                    val scale = MAX_IMAGE_DIMENSION.toFloat() / maxDim.toFloat()
                    decoder.setTargetSize(
                        (info.size.width * scale).toInt().coerceAtLeast(1),
                        (info.size.height * scale).toInt().coerceAtLeast(1),
                    )
                }
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.safeOpenInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            var sampleSize = 1
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
            while (maxDim / sampleSize > MAX_IMAGE_DIMENSION) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            context.contentResolver.safeOpenInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            }
        }
    }

    private const val MAX_IMAGE_DIMENSION = 2048
}
