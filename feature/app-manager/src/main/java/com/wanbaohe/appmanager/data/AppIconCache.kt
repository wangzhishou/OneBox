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

package com.wanbaohe.appmanager.data

import android.content.Context
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 有界应用图标内存缓存（固定 128px 缩略尺寸），避免滚动时主线程解码 Drawable 引发掉帧或内存暴涨。
 */
@Singleton
class AppIconCache @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dispatchers: DispatchersHolder,
) {
    private val cache = LruCache<String, ImageBitmap>(MAX_CACHED_ICONS)

    fun peek(packageName: String): ImageBitmap? = cache.get(packageName)

    suspend fun load(packageName: String): ImageBitmap? {
        cache.get(packageName)?.let { return it }
        return withContext(dispatchers.ioDispatcher) {
            cache.get(packageName)?.let { return@withContext it }
            runCatching {
                val drawable = context.packageManager.getApplicationIcon(packageName)
                val bitmap = drawable.toBitmap(
                    width = ICON_PX,
                    height = ICON_PX,
                )
                bitmap.asImageBitmap().also { cache.put(packageName, it) }
            }.getOrNull()
        }
    }

    fun clear() {
        cache.evictAll()
    }

    private companion object {
        const val MAX_CACHED_ICONS = 200
        const val ICON_PX = 128
    }
}
