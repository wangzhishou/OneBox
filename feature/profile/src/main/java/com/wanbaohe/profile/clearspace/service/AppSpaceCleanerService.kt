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

package com.wanbaohe.profile.clearspace.service

import android.content.Context
import android.os.Environment
import android.os.StatFs
import com.shifenmiao.webview.di.WebViewEntryPoint
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.core.storage.AppStorageRegistry
import com.wanbaohe.core.storage.StorageDirectory
import com.wanbaohe.core.storage.StorageTier
import com.wanbaohe.profile.clearspace.model.AppStorageSnapshot
import com.wanbaohe.profile.clearspace.model.DeviceStorageInfo
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 本应用存储空间统计与清理服务。
 *
 * 零权限读取设备存储空间（`StatFs`），并基于 [AppStorageRegistry] 统计各分区体积、
 * 执行按目录/按分区安全清理以及 WebView/系统缓存清理。
 */
@Singleton
class AppSpaceCleanerService @Inject constructor(
    @ApplicationContext private val context: Context,
    private val storageRegistry: AppStorageRegistry,
    private val dispatchersHolder: DispatchersHolder,
) {

    suspend fun measureSnapshot(): AppStorageSnapshot = withContext(dispatchersHolder.ioDispatcher) {
        val device = measureDeviceStorage()
        val breakdown = storageRegistry.measureUsage()
        val registeredCacheBytes = breakdown.byTier[StorageTier.CACHE] ?: 0L
        val totalSystemCacheBytes = measureSystemCacheRoots()
        val extraCache = (totalSystemCacheBytes - registeredCacheBytes).coerceAtLeast(0L)
        AppStorageSnapshot(
            device = device,
            breakdown = breakdown,
            extraSystemCacheBytes = extraCache,
        )
    }

    suspend fun clearDirectory(directory: StorageDirectory): Long =
        storageRegistry.clear(directory)

    suspend fun clearTier(tier: StorageTier): Long =
        storageRegistry.clearTier(tier)

    /**
     * 清理全部可回收缓存：
     * - [AppStorageRegistry] 中的 `StorageTier.CACHE`（TTS、日志、图片缓存、分享暂存、临时目录）
     * - WebView 资源缓存
     * - 系统 `cacheDir` / `codeCacheDir` / `externalCacheDirs` 其余残余
     *
     * 绝不触碰 `USER_DATA`（含聊天记录、搜索历史、收藏、配置等）、`MODELS`、`RESOURCES` 与 `WORKSPACE`。
     */
    suspend fun clearAllCaches(): Long = withContext(dispatchersHolder.ioDispatcher) {
        val beforeBytes = measureSystemCacheRoots()
        runCatching {
            EntryPointAccessors.fromApplication(
                context = context.applicationContext,
                entryPoint = WebViewEntryPoint::class.java,
            ).webResourceEngine().cache.clear()
        }
        storageRegistry.clearTier(StorageTier.CACHE)
        clearUnregisteredCacheFiles()
        val afterBytes = measureSystemCacheRoots()
        (beforeBytes - afterBytes).coerceAtLeast(0L)
    }

    private fun measureDeviceStorage(): DeviceStorageInfo = runCatching {
        val stat = StatFs(Environment.getDataDirectory().path)
        val total = stat.totalBytes
        val available = stat.availableBytes
        DeviceStorageInfo(
            totalBytes = total,
            availableBytes = available,
            usedBytes = (total - available).coerceAtLeast(0L),
        )
    }.getOrDefault(DeviceStorageInfo(0L, 0L, 0L))

    private fun systemCacheRoots(): List<File> = buildList {
        context.cacheDir?.let(::add)
        context.codeCacheDir?.let(::add)
        context.externalCacheDirs?.filterNotNull()?.forEach(::add)
    }.distinctBy { runCatching { it.canonicalPath }.getOrDefault(it.absolutePath) }

    private fun measureSystemCacheRoots(): Long {
        var total = 0L
        systemCacheRoots().forEach { root ->
            total += measureDir(root)
        }
        return total
    }

    private fun clearUnregisteredCacheFiles() {
        systemCacheRoots().forEach { root ->
            root.listFiles()?.forEach { child ->
                runCatching { child.deleteRecursively() }
            }
        }
    }

    private fun measureDir(dir: File): Long {
        if (!dir.exists()) return 0L
        var bytes = 0L
        dir.walkTopDown().forEach { file ->
            if (file.isFile) bytes += file.length()
        }
        return bytes
    }
}
