/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.wanbaohe.markuplayers.data.image

import android.content.Context
import com.shifenmiao.model.remote.LocalCutoutModel
import com.shifenmiao.model.remote.LocalCutoutModelSpec
import com.shifenmiao.network.downloader.BackgroundDownloadRequest
import com.shifenmiao.network.downloader.BackgroundDownloadService
import com.shifenmiao.network.downloader.BackgroundDownloadState
import com.shifenmiao.network.downloader.DOWNLOAD_METADATA_SUFFIX
import com.shifenmiao.storage.RemoteConfigStorage
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.core.storage.AppStorageRegistry
import com.wanbaohe.core.storage.StorageDirectory
import com.wanbaohe.markuplayers.R
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

sealed interface OnnxCutoutModelState {
    data object NotDownloaded : OnnxCutoutModelState
    data class Downloading(val progress: Float?) : OnnxCutoutModelState
    data object Ready : OnnxCutoutModelState
    data class Failed(val message: String) : OnnxCutoutModelState
}

@Singleton
class OnnxCutoutModelStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val backgroundDownloadService: BackgroundDownloadService,
    dispatchersHolder: DispatchersHolder,
    private val storageRegistry: AppStorageRegistry,
) {
    private val rootDir: File
        get() = storageRegistry.dir(StorageDirectory.CUTOUT_MODELS)
    private val scope = CoroutineScope(SupervisorJob() + dispatchersHolder.ioDispatcher)
    private val ioDispatcher = dispatchersHolder.ioDispatcher
    private val downloadMutex = Mutex()

    @Volatile
    private var verifiedInProcessKey: String? = null

    private val _state = MutableStateFlow<OnnxCutoutModelState>(
        if (isReady()) OnnxCutoutModelState.Ready else OnnxCutoutModelState.NotDownloaded
    )
    val state: StateFlow<OnnxCutoutModelState> = _state.asStateFlow()

    init {
        scope.launch { validateInstalledModel(showFailure = false) }
        scope.launch {
            backgroundDownloadService.downloads
                .map { states -> states[LocalCutoutModel.downloadId(resolveSpec().fileName)] }
                .distinctUntilChanged()
                .collect(::syncDownloadState)
        }
    }

    private fun resolveSpec(): LocalCutoutModelSpec =
        LocalCutoutModel.resolve(RemoteConfigStorage.getRemoteConfig().litertCutoutModel)

    private fun activeModelFile(fileName: String = resolveSpec().fileName): File =
        storageRegistry.resolveExistingFile(StorageDirectory.CUTOUT_MODELS, fileName)
            ?: File(rootDir, fileName)

    private fun sha256MarkerFile(fileName: String): File = File(rootDir, "$fileName$SHA256_MARKER_SUFFIX")

    private fun readVerificationMarker(fileName: String): String? =
        runCatching {
            val marker = storageRegistry.resolveExistingFile(
                StorageDirectory.CUTOUT_MODELS,
                "$fileName$SHA256_MARKER_SUFFIX",
            ) ?: sha256MarkerFile(fileName)
            marker.takeIf { it.isFile }?.readText()?.trim()
        }.getOrNull()

    private fun writeVerificationMarker(file: File, digest: String) {
        runCatching {
            rootDir.mkdirs()
            sha256MarkerFile(file.name).writeText(cacheKey(file, digest))
        }
    }

    private fun cacheKey(file: File, expectedSha256: String): String =
        "${file.name}:$expectedSha256:${file.length()}:${file.lastModified()}"

    private fun hasValidVerificationMarker(
        fileName: String,
        key: String,
        expectedSha256: String,
    ): Boolean {
        val marker = readVerificationMarker(fileName)
        return marker == key || marker?.lowercase() == expectedSha256
    }

    fun isReady(): Boolean {
        val spec = resolveSpec()
        val file = activeModelFile(spec.fileName)
        if (!file.isFile || file.length() < spec.minBytes) return false
        val expectedSha = spec.sha256 ?: return true
        val key = cacheKey(file, expectedSha)
        return verifiedInProcessKey == key || hasValidVerificationMarker(spec.fileName, key, expectedSha)
    }

    fun modelPath(): String = activeModelFile().absolutePath

    suspend fun ensureDownloaded(): Result<File> = withContext(ioDispatcher) {
        downloadMutex.withLock {
            val preparedDir = storageRegistry.prepare(StorageDirectory.CUTOUT_MODELS)
            val spec = resolveSpec()
            migrateLegacyModel(spec.fileName)
            cleanupLegacyModels(spec.fileName)
            val targetFile = File(preparedDir, spec.fileName)
            verifyTargetFile(targetFile, spec)?.let { validFile ->
                _state.value = OnnxCutoutModelState.Ready
                return@withLock Result.success(validFile)
            }

            _state.value = OnnxCutoutModelState.Downloading(progress = null)
            val request = BackgroundDownloadRequest(
                id = LocalCutoutModel.downloadId(spec.fileName),
                url = spec.downloadUrl,
                destination = targetFile,
                title = context.getString(R.string.markup_local_cutout_title),
            )
            try {
                val downloadedFile = backgroundDownloadService.await(request).getOrThrow()
                val validFile = verifyTargetFile(downloadedFile, spec)
                if (validFile != null) {
                    cleanupLegacyModels(spec.fileName)
                    _state.value = OnnxCutoutModelState.Ready
                    Result.success(validFile)
                } else {
                    val error = IllegalStateException("Cutout model validation failed")
                    backgroundDownloadService.reportFailure(request.id, error)
                    _state.value = OnnxCutoutModelState.Failed(error.message.orEmpty())
                    Result.failure(error)
                }
            } catch (cancelled: CancellationException) {
                val running = backgroundDownloadService.downloads.value[request.id]
                    as? BackgroundDownloadState.Running
                _state.value = when {
                    running != null -> OnnxCutoutModelState.Downloading(running.progress)
                    isReady() -> OnnxCutoutModelState.Ready
                    else -> OnnxCutoutModelState.NotDownloaded
                }
                throw cancelled
            } catch (error: Exception) {
                val message = error.message ?: "Model download failed"
                _state.value = OnnxCutoutModelState.Failed(message)
                Result.failure(error)
            }
        }
    }

    private suspend fun syncDownloadState(download: BackgroundDownloadState?) {
        when (download) {
            is BackgroundDownloadState.Running -> {
                _state.value = OnnxCutoutModelState.Downloading(download.progress)
            }

            is BackgroundDownloadState.Success -> {
                validateInstalledModel(showFailure = true)
            }

            is BackgroundDownloadState.Failed -> {
                _state.value = OnnxCutoutModelState.Failed(
                    download.cause.message ?: "Model download failed"
                )
            }

            null -> {
                if (!isReady() && _state.value != OnnxCutoutModelState.NotDownloaded) {
                    _state.value = OnnxCutoutModelState.NotDownloaded
                }
            }
        }
    }

    private suspend fun validateInstalledModel(showFailure: Boolean) = downloadMutex.withLock {
        val spec = resolveSpec()
        val preparedDir = storageRegistry.prepare(StorageDirectory.CUTOUT_MODELS)
        migrateLegacyModel(spec.fileName)
        cleanupLegacyModels(spec.fileName)
        val validFile = verifyTargetFile(File(preparedDir, spec.fileName), spec)
        when {
            validFile != null -> _state.value = OnnxCutoutModelState.Ready
            showFailure -> {
                val error = IllegalStateException("Cutout model validation failed")
                backgroundDownloadService.reportFailure(LocalCutoutModel.downloadId(spec.fileName), error)
                _state.value = OnnxCutoutModelState.Failed(error.message.orEmpty())
            }
            _state.value !is OnnxCutoutModelState.Downloading -> {
                _state.value = OnnxCutoutModelState.NotDownloaded
            }
        }
    }

    private fun verifyTargetFile(file: File, spec: LocalCutoutModelSpec): File? {
        if (!file.isFile) return null
        if (file.length() < spec.minBytes) {
            file.delete()
            sha256MarkerFile(spec.fileName).delete()
            File(rootDir, "${spec.fileName}$DOWNLOAD_METADATA_SUFFIX").delete()
            verifiedInProcessKey = null
            return null
        }
        val expectedSha = spec.sha256 ?: return file
        val key = cacheKey(file, expectedSha)
        val valid = verifiedInProcessKey == key ||
            hasValidVerificationMarker(spec.fileName, key, expectedSha) ||
            sha256(file) == expectedSha
        if (!valid) {
            file.delete()
            sha256MarkerFile(spec.fileName).delete()
            File(rootDir, "${spec.fileName}$PART_SUFFIX").delete()
            File(rootDir, "${spec.fileName}$DOWNLOAD_METADATA_SUFFIX").delete()
            verifiedInProcessKey = null
            return null
        }
        verifiedInProcessKey = key
        writeVerificationMarker(file, expectedSha)
        return file
    }

    private fun migrateLegacyModel(keepFileName: String) {
        if (keepFileName != LocalCutoutModel.FILE_NAME) return
        listOf("", PART_SUFFIX, SHA256_MARKER_SUFFIX, DOWNLOAD_METADATA_SUFFIX).forEach { suffix ->
            moveLegacyFile(
                source = File(rootDir, "$LEGACY_MODEL_FILE_NAME$suffix"),
                target = File(rootDir, "$keepFileName$suffix"),
            )
        }
    }

    private fun moveLegacyFile(source: File, target: File) {
        if (!source.isFile || target.exists()) return
        runCatching {
            if (!source.renameTo(target)) {
                val pending = File(target.absolutePath + MIGRATION_SUFFIX)
                source.copyTo(pending, overwrite = true)
                if (!pending.renameTo(target)) throw IllegalStateException("Cannot migrate model file")
                source.delete()
            }
        }
    }

    private fun cleanupLegacyModels(keepFileName: String) {
        val keepNames = setOf(
            keepFileName,
            "$keepFileName$PART_SUFFIX",
            "$keepFileName$SHA256_MARKER_SUFFIX",
            "$keepFileName$DOWNLOAD_METADATA_SUFFIX",
            "$keepFileName$DOWNLOAD_METADATA_SUFFIX.tmp",
        )
        runCatching {
            rootDir.listFiles()?.forEach { child ->
                if (child.isFile && child.name !in keepNames) {
                    child.delete()
                }
            }
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(HASH_BUFFER_SIZE)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString(separator = "") { byte ->
            "%02x".format(byte.toInt() and 0xFF)
        }
    }

    private companion object {
        const val HASH_BUFFER_SIZE = 8_192
        const val PART_SUFFIX = ".part"
        const val SHA256_MARKER_SUFFIX = ".sha256"
        const val MIGRATION_SUFFIX = ".migrating"
        const val LEGACY_MODEL_FILE_NAME = "u2net_fp16.tflite"
    }
}
