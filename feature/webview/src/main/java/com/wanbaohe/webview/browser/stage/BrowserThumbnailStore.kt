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
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.webview.browser.stage

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.util.LruCache
import android.webkit.WebView
import com.wanbaohe.core.storage.AppStorageRegistry
import com.wanbaohe.core.storage.StorageDirectory
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 轻量标签页缩略图缓存：仅截取当前 WebView 可视区域并缩至 `256×384`，
 * 内存 LRU 保留近 12 张，磁盘统一落 [StorageDirectory.BROWSER_TAB_THUMBS] (`CACHE` 分区)。
 */
@Singleton
class BrowserThumbnailStore @Inject constructor(
    private val storageRegistry: AppStorageRegistry,
) {
    private val memoryCache = LruCache<String, Bitmap>(MAX_MEMORY_ENTRIES)

    @Volatile
    private var revisionCounter = 0L

    val revision: Long get() = revisionCounter

    fun get(tabId: String): Bitmap? {
        val mem = memoryCache.get(tabId)
        if (mem != null && !mem.isRecycled) return mem
        val file = thumbFile(tabId)
        if (!file.exists()) return null
        val decoded = runCatching {
            BitmapFactory.decodeFile(
                file.absolutePath,
                BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 },
            )
        }.getOrNull() ?: return null
        memoryCache.put(tabId, decoded)
        return decoded
    }

    /**
     * 在主线程快速绘制当前可见视口到低分辨率缩略图（耗时 < 4ms），随后在 IO 线程落盘。
     */
    fun captureViewportOnMain(webView: WebView): Bitmap? {
        val w = webView.width
        val h = webView.height
        if (w <= 0 || h <= 0) return null
        return runCatching {
            val scale = (THUMB_W.toFloat() / w.toFloat()).coerceAtMost(1f)
            val bmp = Bitmap.createBitmap(THUMB_W, THUMB_H, Bitmap.Config.RGB_565)
            val canvas = Canvas(bmp)
            canvas.scale(scale, scale)
            canvas.translate(-webView.scrollX.toFloat(), -webView.scrollY.toFloat())
            webView.draw(canvas)
            bmp
        }.getOrNull()
    }

    suspend fun save(tabId: String, bitmap: Bitmap, ioDispatcher: CoroutineContext) {
        memoryCache.put(tabId, bitmap)
        revisionCounter++
        withContext(ioDispatcher) {
            runCatching {
                val dir = storageRegistry.dir(StorageDirectory.BROWSER_TAB_THUMBS)
                if (!dir.exists()) dir.mkdirs()
                val file = File(dir, "$tabId.jpg")
                FileOutputStream(file).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 78, out)
                }
            }
        }
    }

    fun remove(tabId: String) {
        memoryCache.remove(tabId)
        revisionCounter++
        try {
            thumbFile(tabId).delete()
        } catch (_: Throwable) {
        }
    }

    fun retainOnly(activeTabIds: Set<String>) {
        val dir = storageRegistry.dir(StorageDirectory.BROWSER_TAB_THUMBS)
        if (!dir.exists()) return
        try {
            dir.listFiles()?.forEach { file ->
                val id = file.nameWithoutExtension
                if (id !in activeTabIds) {
                    memoryCache.remove(id)
                    file.delete()
                }
            }
        } catch (_: Throwable) {
        }
    }

    private fun thumbFile(tabId: String): File =
        File(storageRegistry.dir(StorageDirectory.BROWSER_TAB_THUMBS), "$tabId.jpg")

    companion object {
        const val THUMB_W = 360
        const val THUMB_H = 540
        private const val MAX_MEMORY_ENTRIES = 12
    }
}
