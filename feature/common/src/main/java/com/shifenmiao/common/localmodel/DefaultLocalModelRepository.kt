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

package com.shifenmiao.common.localmodel

import android.content.Context
import android.net.Uri
import android.os.StatFs
import android.provider.OpenableColumns
import com.shifenmiao.model.channel.OnDeviceAiCapabilities
import com.shifenmiao.model.remote.LocalCutoutModel
import com.shifenmiao.model.remote.LocalTranslationModel
import com.wanbaohe.model.remote.LocalAsrModel
import com.shifenmiao.network.downloader.BackgroundDownloadRequest
import com.shifenmiao.network.downloader.BackgroundDownloadService
import com.shifenmiao.network.downloader.BackgroundDownloadState
import com.shifenmiao.network.downloader.DOWNLOAD_METADATA_SUFFIX
import com.shifenmiao.storage.RemoteConfigStorage
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.common.localmodel.LocalLlmDevicePolicy
import com.wanbaohe.core.storage.AppStorageRegistry
import com.wanbaohe.core.storage.StorageDirectory
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Singleton
class DefaultLocalModelRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val backgroundDownloadService: BackgroundDownloadService,
    private val dispatchersHolder: DispatchersHolder,
    private val storageRegistry: AppStorageRegistry,
) : LocalModelRepository {
    private val capabilities = OnDeviceAiCapabilities.fromFlavor()
    private val scope = CoroutineScope(SupervisorJob() + dispatchersHolder.ioDispatcher)
    private val _deletedModelEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    override val deletedModelEvents: Flow<String> = _deletedModelEvents.asSharedFlow()
    private val _installedModelsChanged = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
    override val installedModelsChanged: Flow<Unit> = _installedModelsChanged.asSharedFlow()

    init {
        if (capabilities.isLocalModelManagementSupported) {
            scope.launch {
                var previousModelStates: Map<String, BackgroundDownloadState> = emptyMap()
                backgroundDownloadService.downloads.collect { states ->
                    val currentModelStates = states.filterKeys { it.startsWith(MODEL_DOWNLOAD_PREFIX) }
                    val hasNewSuccess = currentModelStates.any { (id, state) ->
                        state is BackgroundDownloadState.Success &&
                            previousModelStates[id] !is BackgroundDownloadState.Success
                    }
                    previousModelStates = currentModelStates
                    if (hasNewSuccess) {
                        _installedModelsChanged.tryEmit(Unit)
                    }
                }
            }
        }
    }

    override val downloads: Flow<Map<String, LocalModelDownloadState>> =
        backgroundDownloadService.downloads.map { states ->
            if (!capabilities.isLocalModelManagementSupported) {
                emptyMap()
            } else {
                states.mapNotNull { (id, state) ->
                    if (!id.startsWith(MODEL_DOWNLOAD_PREFIX)) return@mapNotNull null
                    val download = when (state) {
                        is BackgroundDownloadState.Running -> LocalModelDownloadState.Running(
                            progress = state.progress,
                        )

                        is BackgroundDownloadState.Success -> LocalModelDownloadState.Success
                        is BackgroundDownloadState.Failed -> LocalModelDownloadState.Failed
                    }
                    state.request.destination.name to download
                }.toMap()
            }
        }

    override suspend fun listInstalledModels(): List<LocalModelFileInfo> =
        withContext(dispatchersHolder.ioDispatcher) {
            if (!capabilities.isLocalModelManagementSupported) return@withContext emptyList()
            val llmDir = storageRegistry.prepare(StorageDirectory.LLM_MODELS)
            val cutoutDir = storageRegistry.prepare(StorageDirectory.CUTOUT_MODELS)
            val llmModels = llmDir.listFiles()
                ?.filter { it.isFile && it.extension.equals(MODEL_EXTENSION, ignoreCase = true) }
                .orEmpty()
            val cutoutModels = cutoutDir.listFiles()
                ?.filter { it.isFile && it.extension.equals(CUTOUT_MODEL_EXTENSION, ignoreCase = true) }
                .orEmpty()
            (llmModels + cutoutModels)
                .sortedBy { it.name.lowercase() }
                .mapNotNull { it.toFileInfo() }
        }

    override fun findInstalledModel(modelName: String): LocalModelFileInfo? {
        if (!capabilities.isLocalModelManagementSupported) return null
        if (modelName.contains('/') || modelName.contains('\\')) return null
        // 快路径：精确匹配小写扩展名
        storageRegistry
            .resolveExistingFile(StorageDirectory.LLM_MODELS, "$modelName.$MODEL_EXTENSION")
            ?.toFileInfo()
            ?.let { return it }
        // 兼容历史或外部放入的大小写混合扩展名/文件名
        val dir = storageRegistry.dir(StorageDirectory.LLM_MODELS)
        return dir.listFiles()
            ?.firstOrNull { file ->
                file.isFile &&
                    file.extension.equals(MODEL_EXTENSION, ignoreCase = true) &&
                    file.nameWithoutExtension.equals(modelName, ignoreCase = true)
            }
            ?.toFileInfo()
    }

    override fun startDownload(fileName: String, defaultUrl: String, title: String) {
        if (!capabilities.isLocalModelManagementSupported) return
        val targetDir = modelDirectory(fileName).apply { mkdirs() }
        backgroundDownloadService.start(
            BackgroundDownloadRequest(
                id = modelDownloadId(fileName),
                url = resolveDownloadUrl(fileName, defaultUrl),
                destination = File(targetDir, fileName),
                title = title,
            )
        )
    }

    override fun cancelDownload(fileName: String) {
        backgroundDownloadService.cancel(modelDownloadId(fileName))
    }

    override suspend fun importModel(uri: Uri, overwrite: Boolean): LocalModelImportResult =
        withContext(dispatchersHolder.ioDispatcher) {
            if (!capabilities.isLocalModelManagementSupported) {
                return@withContext LocalModelImportResult.Failed
            }
            var tempFile: File? = null
            var backupFile: File? = null
            try {
                val dir = storageRegistry.prepare(StorageDirectory.LLM_MODELS)
                val (rawFileName, declaredSize) = resolveFileMeta(uri)
                if (rawFileName.isNullOrBlank()) {
                    return@withContext LocalModelImportResult.Failed
                }
                if (!rawFileName.endsWith(".$MODEL_EXTENSION", ignoreCase = true)) {
                    return@withContext LocalModelImportResult.InvalidFormat(rawFileName)
                }
                // 统一规范化扩展名为小写 .litertlm，避免大小写混用导致运行时查找不到模型
                val fileName = "${rawFileName.substringBeforeLast('.')}.$MODEL_EXTENSION"
                val destination = File(dir, fileName)
                if (destination.exists() && !overwrite) {
                    return@withContext LocalModelImportResult.AlreadyExists(fileName)
                }
                if (declaredSize != null && declaredSize > 0L && !hasEnoughSpace(dir, declaredSize)) {
                    return@withContext LocalModelImportResult.InsufficientSpace
                }
                val input = context.contentResolver.openInputStream(uri)
                    ?: return@withContext LocalModelImportResult.Failed
                val tmp = File(dir, "$fileName.importing.tmp")
                tempFile = tmp
                tmp.delete()
                input.use { source ->
                    tmp.outputStream().use { target -> source.copyTo(target) }
                }
                if (!tmp.isFile || tmp.length() <= 0L) {
                    tmp.delete()
                    return@withContext LocalModelImportResult.Failed
                }
                // 覆盖替换采用备份 + 原子重命名 + 失败回滚，避免 rename 失败时旧模型丢失
                if (destination.exists()) {
                    val backup = File(dir, "$fileName.backup.tmp")
                    backup.delete()
                    if (!destination.renameTo(backup)) {
                        tmp.delete()
                        return@withContext LocalModelImportResult.Failed
                    }
                    backupFile = backup
                }
                if (!tmp.renameTo(destination)) {
                    backupFile?.let { backup ->
                        if (backup.exists()) backup.renameTo(destination)
                    }
                    backupFile = null
                    tmp.delete()
                    return@withContext LocalModelImportResult.Failed
                }
                tempFile = null
                backupFile?.delete()
                backupFile = null
                File(destination.absolutePath + DOWNLOAD_METADATA_SUFFIX).delete()
                val info = destination.toFileInfo()
                    ?: return@withContext LocalModelImportResult.Failed
                _installedModelsChanged.tryEmit(Unit)
                LocalModelImportResult.Success(info)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                LocalModelImportResult.Failed
            } finally {
                tempFile?.delete()
                // 若异常发生在备份后但未恢复前，尝试回滚旧文件
                backupFile?.let { backup ->
                    if (backup.exists()) {
                        val originalName = backup.name.removeSuffix(".backup.tmp")
                        val dest = File(backup.parentFile, originalName)
                        if (!dest.exists()) backup.renameTo(dest)
                    }
                }
            }
        }

    override suspend fun deleteModel(fileName: String): Boolean =
        withContext(dispatchersHolder.ioDispatcher) {
            if (!capabilities.isLocalModelManagementSupported) return@withContext false
            // 先取消并等待同模型的在途下载退出，避免删完后后台协程继续写入或把 .part 转正
            backgroundDownloadService.cancelAndJoin(modelDownloadId(fileName))
            val deleted = deleteModelFilesInternal(fileName)
            if (deleted) {
                _installedModelsChanged.tryEmit(Unit)
            }
            deleted
        }

    override suspend fun deleteModelsInDirectory(directory: StorageDirectory): List<String> =
        withContext(dispatchersHolder.ioDispatcher) {
            if (directory != StorageDirectory.LLM_MODELS && directory != StorageDirectory.CUTOUT_MODELS) {
                return@withContext emptyList()
            }
            val dir = storageRegistry.prepare(directory, createIfMissing = false)
            // 删除期间暂停该目录的新下载注册，并取消等待所有在途下载退出，防止删除竞态或 .part 转正
            val deletedFileNames = backgroundDownloadService.withDirectoryDownloadsPaused(dir) {
                if (!dir.isDirectory) return@withDirectoryDownloadsPaused emptyList()
                val targetExt = if (directory == StorageDirectory.CUTOUT_MODELS) {
                    CUTOUT_MODEL_EXTENSION
                } else {
                    MODEL_EXTENSION
                }
                val deleted = mutableListOf<String>()
                dir.listFiles()
                    ?.filter { it.isFile && it.extension.equals(targetExt, ignoreCase = true) }
                    ?.forEach { file ->
                        if (deleteModelFilesInternal(file.name)) {
                            deleted += file.name
                        }
                    }
                // 在同一目录暂停窗口内顺带清掉残留 .part / 临时文件，避免解锁后与新下载产生竞态
                storageRegistry.clear(directory)
                deleted
            }
            if (deletedFileNames.isNotEmpty()) {
                _installedModelsChanged.tryEmit(Unit)
            }
            deletedFileNames
        }

    private suspend fun deleteModelFilesInternal(fileName: String): Boolean {
        val dir = storageRegistry.prepare(storageDirectory(fileName))
        val deleted = File(dir, fileName).delete()
        File(dir, "$fileName.part").delete()
        File(dir, "$fileName.importing.tmp").delete()
        File(dir, "$fileName.backup.tmp").delete()
        File(dir, "$fileName.sha256").delete()
        File(dir, "$fileName$DOWNLOAD_METADATA_SUFFIX").delete()
        File(dir, "$fileName$DOWNLOAD_METADATA_SUFFIX.tmp").delete()
        backgroundDownloadService.clear(modelDownloadId(fileName))
        if (deleted && fileName.endsWith(".$MODEL_EXTENSION", ignoreCase = true)) {
            clearInferenceCaches(fileName)
            _deletedModelEvents.tryEmit(fileName.substringBeforeLast('.'))
        }
        return deleted
    }

    private fun resolveDownloadUrl(fileName: String, defaultUrl: String): String {
        val config = RemoteConfigStorage.getRemoteConfig()
        val configuredUrl = when (fileName) {
            "gemma3-1b-it-int4.litertlm" -> config.localChatGemma3ModelUrl
            "Qwen3-0.6B.litertlm" -> config.localChatQwen3ModelUrl
            LocalTranslationModel.FILE_NAME -> config.localTranslationModelV3Url
            LocalTranslationModel.LEGACY_FILE_NAME -> config.localTranslationModelUrl
            LocalAsrModel.FILE_NAME -> config.localAsrModelUrl
            LocalAsrModel.LEGACY_FILE_NAME -> config.localAsrLegacyModelUrl
            else -> if (fileName.endsWith(".$CUTOUT_MODEL_EXTENSION")) {
                LocalCutoutModel.resolve(config.litertCutoutModel).downloadUrl
            } else {
                null
            }
        }
        return configuredUrl?.takeIf { it.isNotBlank() } ?: defaultUrl
    }

    private suspend fun clearInferenceCaches(fileName: String) {
        val baseCacheDir = storageRegistry.prepare(StorageDirectory.LLM_INFERENCE_CACHE, createIfMissing = false)
        // 清理新结构：按 (backend, modelKey) 隔离的子目录
        listOf(true, false).forEach { isGpu ->
            val modelDir = LocalLlmDevicePolicy.modelBackendCacheDir(baseCacheDir, fileName, isGpu)
            if (modelDir.exists()) {
                try {
                    modelDir.deleteRecursively()
                } catch (_: Exception) {
                }
            }
        }
        // 兼容清理旧扁平缓存（根目录、backend 子目录及旧 cacheDir 下的 ${fileName}_*）
        val legacyDirs = listOf(
            baseCacheDir,
            File(baseCacheDir, LocalLlmDevicePolicy.CACHE_SUBDIR_GPU),
            File(baseCacheDir, LocalLlmDevicePolicy.CACHE_SUBDIR_CPU),
            context.cacheDir,
        )
        legacyDirs.forEach { dir ->
            dir.listFiles { file -> file.name.startsWith("${fileName}_") }
                ?.forEach { file ->
                    try {
                        file.deleteRecursively()
                    } catch (_: Exception) {
                    }
                }
        }
    }

    private fun resolveFileMeta(uri: Uri): Pair<String?, Long?> {
        var displayName: String? = null
        var size: Long? = null
        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null,
            )?.use { cursor ->
                if (!cursor.moveToFirst()) return@use
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex >= 0) displayName = cursor.getString(nameIndex)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) size = cursor.getLong(sizeIndex)
            }
        }
        val cleanName = (displayName ?: uri.lastPathSegment)
            ?.substringAfterLast('/')
            ?.substringAfterLast('\\')
            ?.takeIf { it.isNotBlank() }
        return cleanName to size
    }

    private fun hasEnoughSpace(dir: File, requiredBytes: Long): Boolean {
        val available = runCatching { StatFs(dir.absolutePath).availableBytes }.getOrNull() ?: return true
        val safetyMargin = maxOf(requiredBytes / 10L, 16L * 1024 * 1024)
        return available >= requiredBytes + safetyMargin
    }

    private fun File.toFileInfo(): LocalModelFileInfo? =
        takeIf { it.isFile }?.let {
            LocalModelFileInfo(
                fileName = it.name,
                sizeBytes = it.length(),
                path = it.absolutePath,
            )
        }

    private fun storageDirectory(fileName: String): StorageDirectory =
        if (fileName.endsWith(".$CUTOUT_MODEL_EXTENSION", ignoreCase = true)) {
            StorageDirectory.CUTOUT_MODELS
        } else {
            StorageDirectory.LLM_MODELS
        }

    private fun modelDirectory(fileName: String): File = storageRegistry.dir(storageDirectory(fileName))

    private fun modelDownloadId(fileName: String) =
        if (fileName.endsWith(".$CUTOUT_MODEL_EXTENSION", ignoreCase = true)) {
            LocalCutoutModel.downloadId(fileName)
        } else {
            "$MODEL_DOWNLOAD_PREFIX$fileName"
        }

    private companion object {
        const val MODEL_DOWNLOAD_PREFIX = "local-model:"
        const val MODEL_EXTENSION = "litertlm"
        const val CUTOUT_MODEL_EXTENSION = "tflite"
    }
}
