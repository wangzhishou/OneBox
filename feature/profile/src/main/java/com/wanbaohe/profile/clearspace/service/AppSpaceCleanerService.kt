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
import com.shifenmiao.network.downloader.BackgroundDownloadService
import com.shifenmiao.webview.di.WebViewEntryPoint
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.common.localmodel.LocalModelDeletionCoordinator
import com.wanbaohe.core.storage.AppStorageRegistry
import com.wanbaohe.core.storage.StorageDirectory
import com.wanbaohe.core.storage.StorageTier
import com.wanbaohe.profile.clearspace.model.AppStorageSnapshot
import com.wanbaohe.profile.clearspace.model.CacheBucket
import com.wanbaohe.profile.clearspace.model.CacheBucketKind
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
 * 把未登记的系统缓存按顶层目录拆开，执行按目录/按分区安全清理以及 WebView/系统缓存清理。
 */
@Singleton
class AppSpaceCleanerService @Inject constructor(
    @ApplicationContext private val context: Context,
    private val storageRegistry: AppStorageRegistry,
    private val localModelDeletionCoordinator: LocalModelDeletionCoordinator,
    private val backgroundDownloadService: BackgroundDownloadService,
    private val dispatchersHolder: DispatchersHolder,
) {

    suspend fun measureSnapshot(): AppStorageSnapshot = withContext(dispatchersHolder.ioDispatcher) {
        val device = measureDeviceStorage()
        val breakdown = storageRegistry.measureUsage()
        AppStorageSnapshot(
            device = device,
            breakdown = breakdown,
            cacheBuckets = measureUnregisteredBuckets(),
        )
    }

    /** 已登记目录的物理位置。不存在时返回 null，调用方不要建空目录。 */
    fun browsableDirectory(directory: StorageDirectory): File? {
        val file = storageRegistry.dir(directory, createIfMissing = false)
        return file.takeIf { it.isDirectory }
    }

    /**
     * 未登记缓存块对应的可浏览目录。
     * 散落文件没有独立文件夹，打开其所在的缓存根，方便在文件浏览器里看到这些文件。
     */
    fun browsableBucket(bucket: CacheBucket): File? {
        val file = File(bucket.absolutePath)
        if (!isUnderCacheRoots(file)) return null
        val target = if (file.isDirectory) file else file.parentFile ?: return null
        return target.takeIf { it.isDirectory && isUnderCacheRoots(it) }
    }

    suspend fun clearDirectory(directory: StorageDirectory): Long = withContext(dispatchersHolder.ioDispatcher) {
        if (directory == StorageDirectory.POETRY_DATA) {
            val target = storageRegistry.dir(directory, createIfMissing = false)
            return@withContext backgroundDownloadService.withDirectoryDownloadsPaused(target) {
                storageRegistry.clear(directory)
            }
        }
        if (directory != StorageDirectory.LLM_MODELS && directory != StorageDirectory.CUTOUT_MODELS) {
            return@withContext storageRegistry.clear(directory)
        }
        val target = storageRegistry.prepare(directory, createIfMissing = false)
        val beforeBytes = measureDir(target)
        // 先走共享 LocalModelDeletionCoordinator：取消并等待在途下载退出、删除模型与推理缓存、
        // 清理 Room 聊天模型记录并回退默认/快速/互聊槽位，最后扫尾残留临时文件
        runCatching { localModelDeletionCoordinator.deleteModelsInDirectory(directory) }
        storageRegistry.clear(directory)
        val afterBytes = measureDir(target)
        (beforeBytes - afterBytes).coerceAtLeast(0L)
    }

    suspend fun clearTier(tier: StorageTier): Long = withContext(dispatchersHolder.ioDispatcher) {
        if (tier != StorageTier.MODELS && tier != StorageTier.RESOURCES) {
            return@withContext storageRegistry.clearTier(tier)
        }
        var freed = 0L
        StorageDirectory.entries
            .filter { it.tier == tier }
            .forEach { directory -> freed += clearDirectory(directory) }
        freed
    }

    /**
     * 只清一块未登记缓存。路径必须落在本应用缓存根下，且不能碰到已登记目录。
     */
    suspend fun clearCacheBucket(bucket: CacheBucket): Long = withContext(dispatchersHolder.ioDispatcher) {
        val target = File(bucket.absolutePath)
        if (!isUnderCacheRoots(target)) return@withContext 0L
        val before = bucketBytes(bucket)
        if (bucket.kind == CacheBucketKind.WEBVIEW && bucket.absolutePath.endsWith("webview_cache")) {
            runCatching {
                EntryPointAccessors.fromApplication(
                    context = context.applicationContext,
                    entryPoint = WebViewEntryPoint::class.java,
                ).webResourceEngine().cache.clear()
            }
        }
        when (bucket.kind) {
            CacheBucketKind.LOOSE_FILES -> deleteLooseFiles(target)
            CacheBucketKind.CODE_CACHE -> deleteChildren(target)
            else -> {
                if (!isDirectContentCacheChild(target)) return@withContext 0L
                if (overlapsRegisteredCache(canonical(target))) return@withContext 0L
                runCatching { target.deleteRecursively() }
            }
        }
        (before - bucketBytes(bucket)).coerceAtLeast(0L)
    }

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

    private fun measureUnregisteredBuckets(): List<CacheBucket> {
        val registered = registeredCachePaths()
        val buckets = mutableListOf<CacheBucket>()
        contentCacheRoots().forEach { root ->
            val rootPath = canonical(root)
            val loose = mutableListOf<File>()
            root.listFiles().orEmpty().forEach { child ->
                val childPath = canonical(child)
                if (overlapsRegisteredCache(childPath, registered)) return@forEach
                if (child.isDirectory) {
                    val usage = measureTree(child)
                    if (usage.bytes <= 0L) return@forEach
                    val kind = kindFor(child.name)
                    buckets += CacheBucket(
                        id = childPath,
                        absolutePath = childPath,
                        kind = kind,
                        rawName = if (kind == CacheBucketKind.OTHER) child.name else null,
                        bytes = usage.bytes,
                        fileCount = usage.fileCount,
                    )
                } else if (child.isFile && child.length() > 0L) {
                    loose += child
                }
            }
            if (loose.isNotEmpty()) {
                val bytes = loose.sumOf { it.length() }
                buckets += CacheBucket(
                    id = LOOSE_ID_PREFIX + rootPath,
                    absolutePath = rootPath,
                    kind = CacheBucketKind.LOOSE_FILES,
                    rawName = null,
                    bytes = bytes,
                    fileCount = loose.size,
                )
            }
        }
        context.codeCacheDir?.let { code ->
            val usage = measureTree(code)
            if (usage.bytes > 0L) {
                val path = canonical(code)
                buckets += CacheBucket(
                    id = path,
                    absolutePath = path,
                    kind = CacheBucketKind.CODE_CACHE,
                    rawName = null,
                    bytes = usage.bytes,
                    fileCount = usage.fileCount,
                )
            }
        }
        return buckets.sortedByDescending { it.bytes }
    }

    private fun bucketBytes(bucket: CacheBucket): Long {
        val file = File(bucket.absolutePath)
        return when (bucket.kind) {
            CacheBucketKind.LOOSE_FILES -> looseFiles(file).sumOf { it.length() }
            else -> measureTree(file).bytes
        }
    }

    private fun deleteLooseFiles(root: File) {
        if (!isContentCacheRoot(root)) return
        looseFiles(root).forEach { file ->
            runCatching { file.delete() }
        }
    }

    private fun deleteChildren(dir: File) {
        if (canonical(dir) != context.codeCacheDir?.let(::canonical)) return
        dir.listFiles()?.forEach { child ->
            runCatching { child.deleteRecursively() }
        }
    }

    private fun looseFiles(root: File): List<File> {
        if (!root.isDirectory) return emptyList()
        val registered = registeredCachePaths()
        return root.listFiles().orEmpty().filter { child ->
            child.isFile && child.length() > 0L && !overlapsRegisteredCache(canonical(child), registered)
        }
    }

    private fun kindFor(name: String): CacheBucketKind {
        val normalized = name.lowercase()
        return when {
            normalized == "coil" ||
                normalized == "image_cache" ||
                normalized == "image_manager_disk_cache" -> CacheBucketKind.COIL

            normalized == "webview_cache" ||
                normalized == "webview" ||
                "chromium" in normalized -> CacheBucketKind.WEBVIEW

            normalized == "http_cache" || normalized == "okhttp" -> CacheBucketKind.HTTP
            normalized == "image_compressed" -> CacheBucketKind.IMAGE_COMPRESSED
            normalized == "camera-watermark" -> CacheBucketKind.CAMERA_WATERMARK
            normalized == "ui_automation_screenshots" -> CacheBucketKind.UI_AUTOMATION
            else -> CacheBucketKind.OTHER
        }
    }

    private fun contentCacheRoots(): List<File> = buildList {
        context.cacheDir?.let(::add)
        context.externalCacheDirs?.filterNotNull()?.forEach(::add)
    }.distinctBy(::canonical)

    private fun registeredCachePaths(): Set<String> =
        StorageDirectory.entries
            .filter { it.tier == StorageTier.CACHE }
            .map { canonical(storageRegistry.dir(it, createIfMissing = false)) }
            .toSet()

    private fun isContentCacheRoot(file: File): Boolean =
        canonical(file) in contentCacheRoots().map(::canonical).toSet()

    private fun isDirectContentCacheChild(file: File): Boolean {
        val parent = file.parentFile ?: return false
        return isContentCacheRoot(parent)
    }

    private fun isUnderCacheRoots(file: File): Boolean {
        val path = canonical(file)
        return systemCacheRoots().any { root ->
            val rootPath = canonical(root)
            path == rootPath || path.startsWith("$rootPath/")
        }
    }

    private fun overlapsRegisteredCache(
        path: String,
        registered: Set<String> = registeredCachePaths(),
    ): Boolean = registered.any { reg -> path == reg || path.startsWith("$reg/") }

    private fun canonical(file: File): String =
        runCatching { file.canonicalPath }.getOrDefault(file.absolutePath)

    private fun measureTree(dir: File): TreeUsage {
        if (!dir.exists()) return TreeUsage(0L, 0)
        if (dir.isFile) return TreeUsage(dir.length(), 1)
        var bytes = 0L
        var count = 0
        dir.walkTopDown().forEach { file ->
            if (file.isFile) {
                bytes += file.length()
                count++
            }
        }
        return TreeUsage(bytes, count)
    }

    private fun measureDir(dir: File): Long = measureTree(dir).bytes

    private data class TreeUsage(val bytes: Long, val fileCount: Int)

    private companion object {
        const val LOOSE_ID_PREFIX = "loose:"
    }
}
