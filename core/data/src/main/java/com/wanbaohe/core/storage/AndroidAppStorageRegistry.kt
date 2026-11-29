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

package com.wanbaohe.core.storage

import android.content.Context
import android.util.Log
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [AppStorageRegistry] 的 Android 平台实现。
 *
 * 设计要点：
 * - [dir] 纯路径解析，零迁移 IO，避免在主线程或构造函数引发 ANR。
 * - [prepare] 在 `ioDispatcher` 上按目录串行迁移（[Mutex] 互斥），幂等且仅在全部旧目录无异常
 *   且验证「旧目录已不存在或为空」后才标记完成。
 * - 回退复制严格走「写入 `.migrating.tmp` 临时文件 → flush + `fd.sync()` → 校验长度一致 →
 *   原子 `renameTo` 转正 → 校验目标完整后删除源文件」，任一步骤异常都会清理临时文件并保留源文件。
 */
@Singleton
internal class AndroidAppStorageRegistry @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dispatchersHolder: DispatchersHolder,
) : AppStorageRegistry {

    private val migrated = ConcurrentHashMap<StorageDirectory, Boolean>()
    private val mutexes = ConcurrentHashMap<StorageDirectory, Mutex>()

    override fun dir(directory: StorageDirectory, createIfMissing: Boolean): File {
        val target = resolveTargetDir(directory)
        if (createIfMissing && !target.exists()) {
            target.mkdirs()
        }
        return target
    }

    override suspend fun prepare(directory: StorageDirectory, createIfMissing: Boolean): File =
        withContext(dispatchersHolder.ioDispatcher) {
            val target = resolveTargetDir(directory)
            if (directory.legacyDirs.isNotEmpty() && migrated[directory] != true) {
                migrateLegacyDirsIfNeeded(directory, target)
            }
            if (createIfMissing && !target.exists()) {
                target.mkdirs()
            }
            target
        }

    override fun resolveExistingFile(directory: StorageDirectory, relativeChild: String): File? {
        val targetFile = File(resolveTargetDir(directory), relativeChild)
        if (targetFile.isFile) return targetFile
        if (directory.legacyDirs.isEmpty() || migrated[directory] == true) return null
        for (legacyRef in directory.legacyDirs) {
            val legacyFile = File(resolveLegacyDir(legacyRef), relativeChild)
            if (legacyFile.isFile) return legacyFile
        }
        return null
    }

    override suspend fun measureUsage(): StorageUsageBreakdown =
        withContext(dispatchersHolder.ioDispatcher) {
            val details = StorageDirectory.entries.map { directory ->
                val target = prepare(directory, createIfMissing = false)
                val (bytes, count) = measureDirectory(target)
                StorageDirectoryUsage(
                    directory = directory,
                    bytes = bytes,
                    fileCount = count,
                )
            }
            val byTier = StorageTier.entries.associateWith { tier ->
                details.asSequence()
                    .filter { it.directory.tier == tier }
                    .sumOf { it.bytes }
            }
            StorageUsageBreakdown(
                byTier = byTier,
                details = details,
                totalBytes = details.sumOf { it.bytes },
            )
        }

    override suspend fun clear(directory: StorageDirectory): Long =
        withContext(dispatchersHolder.ioDispatcher) {
            if (!directory.tier.isClearableByCleaner) return@withContext 0L
            val target = prepare(directory, createIfMissing = false)
            if (!target.exists()) return@withContext 0L
            val beforeBytes = measureDirectory(target).first
            target.listFiles()?.forEach { child ->
                runCatching { child.deleteRecursively() }
            }
            val afterBytes = measureDirectory(target).first
            (beforeBytes - afterBytes).coerceAtLeast(0L)
        }

    override suspend fun clearTier(tier: StorageTier): Long =
        withContext(dispatchersHolder.ioDispatcher) {
            if (!tier.isClearableByCleaner) return@withContext 0L
            var freed = 0L
            StorageDirectory.entries
                .filter { it.tier == tier }
                .forEach { directory ->
                    freed += clear(directory)
                }
            freed
        }

    private fun resolveTargetDir(directory: StorageDirectory): File {
        val root = when (directory.tier) {
            StorageTier.USER_DATA -> context.filesDir
            StorageTier.MODELS,
            StorageTier.RESOURCES -> context.noBackupFilesDir
            StorageTier.CACHE -> context.cacheDir
            StorageTier.WORKSPACE -> context.getExternalFilesDir(null) ?: context.filesDir
        }
        return File(root, directory.relativePath)
    }

    private fun resolveLegacyDir(ref: LegacyDirRef): File {
        val root = when (ref.root) {
            LegacyRoot.FILES_DIR -> context.filesDir
            LegacyRoot.CACHE_DIR -> context.cacheDir
        }
        return File(root, ref.relativePath)
    }

    private suspend fun migrateLegacyDirsIfNeeded(directory: StorageDirectory, target: File) {
        val mutex = mutexes.computeIfAbsent(directory) { Mutex() }
        mutex.withLock {
            if (migrated[directory] == true) return
            cleanupStaleStagingFiles(target)
            var allSucceeded = true
            for (legacyRef in directory.legacyDirs) {
                val legacy = resolveLegacyDir(legacyRef)
                if (!legacy.exists()) continue
                if (!legacy.isDirectory) {
                    allSucceeded = false
                    Log.w(TAG, "Legacy path is not a directory for ${directory.name}: ${legacy.path}")
                    continue
                }
                if (legacy.canonicalPath == target.canonicalPath) continue
                val movedAll = runCatching {
                    val fullyMoved = moveDirectoryContents(source = legacy, destination = target)
                    deleteIfEmptyRecursively(legacy)
                    fullyMoved
                }.onFailure { error ->
                    Log.w(TAG, "Legacy migration failed for ${directory.name}: ${legacy.path}", error)
                }.getOrDefault(false)

                val legacyCleared = !legacy.exists() || isDirectoryEmpty(legacy)
                if (!movedAll || !legacyCleared) {
                    allSucceeded = false
                }
            }
            // 仅当全部旧目录均无异常且旧目录已不存在或为空时，才关闭旧目录回退并标记完成
            if (allSucceeded) {
                migrated[directory] = true
            }
        }
    }

    /**
     * 递归迁移目录内容。返回 `true` 表示所有条目均成功迁走；若存在任意冲突保留或失败则返回 `false`。
     */
    private fun moveDirectoryContents(source: File, destination: File): Boolean {
        val children = source.listFiles()
            ?: throw IOException("Failed to list legacy directory: ${source.path}")
        if (children.isEmpty()) return true
        if (!destination.exists() && !destination.mkdirs()) {
            throw IOException("Failed to create migration target dir: ${destination.path}")
        }
        var allMoved = true
        for (child in children) {
            if (child.name.endsWith(MIGRATING_TMP_SUFFIX)) {
                if (!child.delete() && child.exists()) {
                    allMoved = false
                }
                continue
            }
            val targetChild = File(destination, child.name)
            if (child.isDirectory) {
                if (!targetChild.exists() && child.renameTo(targetChild)) {
                    continue
                }
                if (!moveDirectoryContents(child, targetChild)) {
                    allMoved = false
                }
                deleteIfEmptyRecursively(child)
                if (child.exists() && !isDirectoryEmpty(child)) {
                    allMoved = false
                }
            } else {
                if (!moveSingleFileSafely(sourceFile = child, targetFile = targetChild)) {
                    allMoved = false
                }
            }
        }
        return allMoved
    }

    /**
     * 安全迁移单个文件。返回 `true` 表示该文件已成功迁移并清理旧副本；返回 `false` 表示因冲突保留旧文件。
     *
     * 1. 若目标已存在且为 0 字节残骸，删残骸后继续迁移；若目标类型与长度与源文件一致，视为已迁完并校验删除旧副本；
     *    若目标存在但类型或长度不同，保留旧文件并返回 `false`（不标记整体迁移完成，保持可重试与只读兜底）。
     * 2. 目标不存在时优先 `renameTo`（同分区 O(1) 原子操作）。
     * 3. 退化拷贝时先写 `.migrating.tmp` 临时文件，`flush()` + `fd.sync()`（异常不吞），
     *    校验长度一致后原子 `renameTo` 转正，最后再次确认目标完整并校验源文件删除成功。
     */
    private fun moveSingleFileSafely(sourceFile: File, targetFile: File): Boolean {
        val expectedLength = sourceFile.length()
        if (targetFile.exists()) {
            when {
                targetFile.isFile && targetFile.length() == 0L && expectedLength > 0L -> {
                    if (!targetFile.delete() && targetFile.exists()) {
                        throw IOException("Failed to remove empty stub: ${targetFile.path}")
                    }
                }

                targetFile.isFile && targetFile.length() == expectedLength -> {
                    if (!sourceFile.delete() && sourceFile.exists()) {
                        throw IOException("Failed to delete duplicate legacy file: ${sourceFile.path}")
                    }
                    return true
                }

                else -> {
                    Log.w(
                        TAG,
                        "Skip deleting legacy file due to target mismatch: " +
                            "legacy=${sourceFile.path} ($expectedLength B), " +
                            "target=${targetFile.path} (${targetFile.length()} B)",
                    )
                    return false
                }
            }
        }

        if (sourceFile.renameTo(targetFile)) {
            return true
        }

        val parent = targetFile.parentFile
            ?: throw IOException("Target has no parent: ${targetFile.path}")
        val staging = File(parent, ".${targetFile.name}$MIGRATING_TMP_SUFFIX")
        if (staging.exists() && !staging.delete() && staging.exists()) {
            throw IOException("Failed to clear stale staging file: ${staging.path}")
        }
        try {
            sourceFile.inputStream().use { input ->
                staging.outputStream().use { output ->
                    input.copyTo(output)
                    output.flush()
                    output.fd.sync()
                }
            }
            if (!staging.isFile || staging.length() != expectedLength) {
                throw IOException(
                    "Incomplete staged copy: expected=$expectedLength actual=${staging.length()}",
                )
            }
            if (!staging.renameTo(targetFile)) {
                throw IOException("Failed to promote staged file to ${targetFile.path}")
            }
            if (!targetFile.isFile || targetFile.length() != expectedLength) {
                throw IOException("Target verification failed after promotion: ${targetFile.path}")
            }
            if (!sourceFile.delete() && sourceFile.exists()) {
                throw IOException("Failed to delete migrated legacy file: ${sourceFile.path}")
            }
            return true
        } catch (error: Throwable) {
            runCatching { staging.delete() }
            throw error
        }
    }

    private fun cleanupStaleStagingFiles(dir: File) {
        if (!dir.isDirectory) return
        runCatching {
            dir.walkTopDown().forEach { file ->
                if (file.isFile && file.name.endsWith(MIGRATING_TMP_SUFFIX)) {
                    file.delete()
                }
            }
        }
    }

    private fun isDirectoryEmpty(dir: File): Boolean {
        if (!dir.isDirectory) return false
        val list = dir.listFiles() ?: return false
        return list.isEmpty()
    }

    private fun deleteIfEmptyRecursively(dir: File) {
        if (!dir.isDirectory) return
        val remaining = dir.listFiles() ?: return
        if (remaining.isEmpty()) {
            dir.delete()
        }
    }

    private fun measureDirectory(dir: File): Pair<Long, Int> {
        if (!dir.exists()) return 0L to 0
        var totalBytes = 0L
        var fileCount = 0
        dir.walkTopDown().forEach { file ->
            if (file.isFile) {
                totalBytes += file.length()
                fileCount += 1
            }
        }
        return totalBytes to fileCount
    }

    private companion object {
        const val TAG = "AppStorageRegistry"
        const val MIGRATING_TMP_SUFFIX = ".migrating.tmp"
    }
}
