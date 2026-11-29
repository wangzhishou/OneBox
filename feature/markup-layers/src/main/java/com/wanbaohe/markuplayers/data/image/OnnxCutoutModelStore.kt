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

package com.wanbaohe.markuplayers.data.image

import android.content.Context
import com.shifenmiao.network.downloader.DownloadState
import com.shifenmiao.network.downloader.ResumableFileDownloader
import com.shifenmiao.storage.RemoteConfigStorage
import com.wanbaohe.core.storage.AppStorageRegistry
import com.wanbaohe.core.storage.StorageDirectory
import com.wanbaohe.markuplayers.R
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.OkHttpClient
import java.io.File
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

/**
 * 端侧抠图模型下载状态。
 */
sealed interface OnnxCutoutModelState {
    data object NotDownloaded : OnnxCutoutModelState
    data class Downloading(val progress: Float?) : OnnxCutoutModelState
    data object Ready : OnnxCutoutModelState
    data class Failed(val message: String) : OnnxCutoutModelState
}

/**
 * 端侧 LiteRT 人像/主体精抠模型本地存储与断点续传按需下载管理。
 * 不打入 APK（零包体积增量），复用 `core:network` 的 [ResumableFileDownloader]。
 *
 * 下载配置优先读取 `RemoteConfig.litertCutoutModel`（支持动态下发 version / url / sha256 / minBytes），
 * 未下发时依次回退至 `R.array.markup_onnx_cutout_model_urls` 与 OCR 模型 CDN 同目录。
 */
@Singleton
class OnnxCutoutModelStore @Inject constructor(
    @ApplicationContext private val context: Context,
    @Named("DefaultOkHttpClient") okHttpClient: OkHttpClient,
    private val storageRegistry: AppStorageRegistry,
) {
    private val rootDir: File
        get() = storageRegistry.dir(StorageDirectory.CUTOUT_MODELS)
    private val downloader = ResumableFileDownloader(okHttpClient)
    private val downloadMutex = Mutex()

    @Volatile
    private var verifiedInProcessKey: String? = null

    private val _state = MutableStateFlow<OnnxCutoutModelState>(
        if (isReady()) OnnxCutoutModelState.Ready else OnnxCutoutModelState.NotDownloaded
    )
    val state: StateFlow<OnnxCutoutModelState> = _state.asStateFlow()

    private fun resolveSpec(): ResolvedCutoutSpec {
        val remote = RemoteConfigStorage.getRemoteConfig()
        val cutout = remote.litertCutoutModel
        val fileName = cutout?.version
            ?.takeIf(String::isNotBlank)
            ?.let { version -> if (version.endsWith(".tflite")) version else "$version.tflite" }
            ?: DEFAULT_MODEL_FILE_NAME
        val minBytes = cutout?.minBytes?.takeIf { it > 0L } ?: DEFAULT_MIN_VALID_BYTES
        val sha256 = cutout?.sha256?.takeIf(String::isNotBlank)?.lowercase()
        val urls = buildList {
            cutout?.url?.takeIf(String::isNotBlank)?.let(::add)
            context.resources
                .getStringArray(R.array.markup_onnx_cutout_model_urls)
                .filter(String::isNotBlank)
                .forEach { if (it !in this) add(it) }
            val fallbackBase = remote.litertOcrModel?.url
                ?.takeIf(String::isNotBlank)
                ?: remote.ocrModelPackUrl?.takeIf(String::isNotBlank)
            fallbackBase
                ?.substringBeforeLast('/', missingDelimiterValue = "")
                ?.takeIf(String::isNotBlank)
                ?.let { "$it/$fileName" }
                ?.let { if (it !in this) add(it) }
        }
        return ResolvedCutoutSpec(
            fileName = fileName,
            urls = urls,
            sha256 = sha256,
            minBytes = minBytes,
        )
    }

    private fun activeFileName(): String = resolveSpec().fileName

    private fun activeModelFile(fileName: String = activeFileName()): File =
        storageRegistry.resolveExistingFile(StorageDirectory.CUTOUT_MODELS, fileName)
            ?: File(rootDir, fileName)

    private fun sha256MarkerFile(fileName: String): File = File(rootDir, "$fileName$SHA256_MARKER_SUFFIX")

    private fun readVerifiedSha256(fileName: String): String? =
        runCatching {
            val marker = storageRegistry.resolveExistingFile(
                StorageDirectory.CUTOUT_MODELS,
                "$fileName$SHA256_MARKER_SUFFIX",
            ) ?: sha256MarkerFile(fileName)
            marker.takeIf { it.isFile }?.readText()?.trim()?.lowercase()
        }.getOrNull()

    private fun writeVerifiedSha256(fileName: String, digest: String) {
        runCatching {
            rootDir.mkdirs()
            sha256MarkerFile(fileName).writeText(digest.lowercase())
        }
    }

    private fun cacheKey(file: File, expectedSha256: String): String =
        "${file.name}:$expectedSha256:${file.length()}:${file.lastModified()}"

    fun isReady(): Boolean {
        val spec = resolveSpec()
        val file = activeModelFile(spec.fileName)
        if (!file.isFile || file.length() < spec.minBytes) return false
        val expectedSha = spec.sha256 ?: return true
        return readVerifiedSha256(spec.fileName) == expectedSha
    }

    fun modelPath(): String = activeModelFile().absolutePath

    suspend fun ensureDownloaded(
        urls: List<String>? = null,
    ): Result<File> = downloadMutex.withLock {
        val preparedDir = storageRegistry.prepare(StorageDirectory.CUTOUT_MODELS)
        val spec = resolveSpec()
        cleanupLegacyModels(spec.fileName)
        val targetFile = File(preparedDir, spec.fileName)
        if (targetFile.isFile && targetFile.length() >= spec.minBytes) {
            val expectedSha = spec.sha256
            if (expectedSha == null) {
                _state.value = OnnxCutoutModelState.Ready
                return@withLock Result.success(targetFile)
            }
            val key = cacheKey(targetFile, expectedSha)
            val valid = verifiedInProcessKey == key || sha256(targetFile) == expectedSha
            if (valid) {
                verifiedInProcessKey = key
                writeVerifiedSha256(spec.fileName, expectedSha)
                _state.value = OnnxCutoutModelState.Ready
                return@withLock Result.success(targetFile)
            }
            // 已落盘文件损坏或远端 sha256 已更新：清理失效文件与标记后重新下载
            targetFile.delete()
            sha256MarkerFile(spec.fileName).delete()
            File(rootDir, "${spec.fileName}$PART_SUFFIX").delete()
            verifiedInProcessKey = null
        }

        val candidateUrls = urls ?: spec.urls
        if (candidateUrls.isEmpty()) {
            val message = "Cutout model URL is not configured"
            _state.value = OnnxCutoutModelState.Failed(message)
            return@withLock Result.failure(IllegalStateException(message))
        }
        _state.value = OnnxCutoutModelState.Downloading(progress = null)
        var lastError: Throwable? = null
        for (url in candidateUrls) {
            var downloadedFile: File? = null
            try {
                downloader.download(url = url, destinationFile = targetFile).collect { state ->
                    when (state) {
                        is DownloadState.Progress -> {
                            val progress = state.totalBytes?.takeIf { it > 0L }?.let { total ->
                                (state.downloadedBytes.toFloat() / total).coerceIn(0f, 1f)
                            }
                            _state.value = OnnxCutoutModelState.Downloading(progress)
                        }

                        is DownloadState.Success -> {
                            downloadedFile = state.file
                        }

                        is DownloadState.Failed -> {
                            lastError = state.throwable
                        }
                    }
                }
                if (downloadedFile != null && targetFile.isFile && targetFile.length() >= spec.minBytes) {
                    val expectedSha = spec.sha256
                    if (expectedSha != null) {
                        val actualSha = sha256(targetFile)
                        if (actualSha != expectedSha) {
                            targetFile.delete()
                            sha256MarkerFile(spec.fileName).delete()
                            verifiedInProcessKey = null
                            lastError = IllegalStateException("Cutout model checksum mismatch")
                            continue
                        }
                        verifiedInProcessKey = cacheKey(targetFile, expectedSha)
                        writeVerifiedSha256(spec.fileName, expectedSha)
                    }
                    cleanupLegacyModels(spec.fileName)
                    _state.value = OnnxCutoutModelState.Ready
                    return@withLock Result.success(targetFile)
                }
            } catch (cancelled: CancellationException) {
                _state.value = if (isReady()) {
                    OnnxCutoutModelState.Ready
                } else {
                    OnnxCutoutModelState.NotDownloaded
                }
                throw cancelled
            } catch (error: Exception) {
                lastError = error
            }
        }
        val message = lastError?.message ?: "Model download failed"
        _state.value = OnnxCutoutModelState.Failed(message)
        Result.failure(lastError ?: IllegalStateException(message))
    }

    private fun cleanupLegacyModels(keepFileName: String) {
        // 保留当前目标模型及其断点续传 .part 文件与 .sha256 校验标记
        val keepNames = setOf(
            keepFileName,
            "$keepFileName$PART_SUFFIX",
            "$keepFileName$SHA256_MARKER_SUFFIX",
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

    private data class ResolvedCutoutSpec(
        val fileName: String,
        val urls: List<String>,
        val sha256: String?,
        val minBytes: Long,
    )

    companion object {
        const val DEFAULT_MODEL_FILE_NAME = "u2net_fp16.tflite"
        private const val DEFAULT_MIN_VALID_BYTES = 4_000_000L
        private const val HASH_BUFFER_SIZE = 8_192
        private const val PART_SUFFIX = ".part"
        private const val SHA256_MARKER_SUFFIX = ".sha256"
    }
}
