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
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

/**
 * 端侧 ONNX 抠图模型下载状态。
 */
sealed interface OnnxCutoutModelState {
    data object NotDownloaded : OnnxCutoutModelState
    data class Downloading(val progress: Float?) : OnnxCutoutModelState
    data object Ready : OnnxCutoutModelState
    data class Failed(val message: String) : OnnxCutoutModelState
}

/**
 * 端侧 ONNX 人像/主体精抠模型（U²-Net-P，Apache-2.0，约 4.7 MB）本地存储与断点续传按需下载管理。
 * 不打入 APK（零包体积增量），复用 `core:network` 的 [ResumableFileDownloader]。
 * 下载地址优先读取 `R.array.markup_onnx_cutout_model_urls`，若未配置则自动沿用
 * `RemoteConfigStorage` 中与 PP-OCRv6 同目录的模型 CDN 基址（`<modelsDir>/u2netp.onnx`）。
 */
@Singleton
class OnnxCutoutModelStore @Inject constructor(
    @ApplicationContext private val context: Context,
    @Named("DefaultOkHttpClient") okHttpClient: OkHttpClient,
) {
    private val rootDir = File(context.filesDir, "cutout_models")
    private val modelFile = File(rootDir, MODEL_FILE_NAME)
    private val downloader = ResumableFileDownloader(okHttpClient)
    private val downloadMutex = Mutex()

    private val _state = MutableStateFlow<OnnxCutoutModelState>(
        if (isReady()) OnnxCutoutModelState.Ready else OnnxCutoutModelState.NotDownloaded
    )
    val state: StateFlow<OnnxCutoutModelState> = _state.asStateFlow()

    fun isReady(): Boolean = modelFile.isFile && modelFile.length() >= MIN_VALID_BYTES

    fun modelPath(): String = modelFile.absolutePath

    private fun resolveCandidateUrls(): List<String> {
        val configured = context.resources
            .getStringArray(R.array.markup_onnx_cutout_model_urls)
            .filter(String::isNotBlank)
        val remoteBase = RemoteConfigStorage.getRemoteConfig()
            .ocrModelPackUrl
            ?.takeIf(String::isNotBlank)
            ?.substringBeforeLast('/', missingDelimiterValue = "")
            ?.takeIf(String::isNotBlank)
            ?.let { "$it/$MODEL_FILE_NAME" }
        return buildList {
            addAll(configured)
            if (remoteBase != null && remoteBase !in this) add(remoteBase)
        }
    }

    suspend fun ensureDownloaded(
        urls: List<String> = resolveCandidateUrls(),
    ): Result<File> = downloadMutex.withLock {
        if (isReady()) {
            _state.value = OnnxCutoutModelState.Ready
            return@withLock Result.success(modelFile)
        }
        if (urls.isEmpty()) {
            val message = "Cutout model URL is not configured"
            _state.value = OnnxCutoutModelState.Failed(message)
            return@withLock Result.failure(IllegalStateException(message))
        }
        _state.value = OnnxCutoutModelState.Downloading(progress = null)
        var lastError: Throwable? = null
        for (url in urls) {
            var downloadedFile: File? = null
            try {
                downloader.download(url = url, destinationFile = modelFile).collect { state ->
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
                if (downloadedFile != null && isReady()) {
                    _state.value = OnnxCutoutModelState.Ready
                    return@withLock Result.success(modelFile)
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

    companion object {
        const val MODEL_FILE_NAME = "u2netp.onnx"
        private const val MIN_VALID_BYTES = 4_000_000L
    }
}
