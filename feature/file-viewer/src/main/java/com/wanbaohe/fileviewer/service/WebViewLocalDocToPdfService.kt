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

package com.wanbaohe.fileviewer.service

import android.content.Context
import android.net.Uri
import android.util.Log
import android.view.View
import android.webkit.WebView
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.database.activity.ActivityLogRecorder
import com.shifenmiao.model.activity.ActivityCategory
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.core.storage.AppStorageRegistry
import com.wanbaohe.core.storage.StorageDirectory
import com.wanbaohe.fileviewer.data.ViewerPageListener
import com.wanbaohe.fileviewer.data.ViewerRequest
import com.wanbaohe.fileviewer.data.ViewerWebHost
import com.wanbaohe.fileviewer.domain.DocumentSource
import com.wanbaohe.fileviewer.domain.ViewerFormat
import com.wanbaohe.interfaces.document.DocToPdfBatchProgress
import com.wanbaohe.interfaces.document.DocToPdfFailure
import com.wanbaohe.interfaces.document.DocToPdfResult
import com.wanbaohe.interfaces.document.LocalDocToPdfService
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 基于本地离线 [ViewerWebHost] + 静默 [android.print.SilentPdfPrinter] 的文档转 PDF 实现。
 *
 * - 支持单文件与串行批量转换：批量时复用同一个离屏 [WebView]，通过 MessageChannel 事件驱动
 *   等待渲染完成，避免主线程轮询与系统打印弹窗。
 * - 默认落盘至已登记的 [StorageDirectory.SHARE_STAGING]（分享导出暂存），纳入存储空间清理统一管理，并记录 [ActivityLogRecorder]。
 */
@Singleton
class WebViewLocalDocToPdfService @Inject constructor(
    @ApplicationContext private val context: Context,
    private val source: DocumentSource,
    private val storageRegistry: AppStorageRegistry,
    private val activityLogRecorder: ActivityLogRecorder,
    private val dispatchers: DispatchersHolder,
) : LocalDocToPdfService {

    private val conversionMutex = Mutex()

    override fun isSupportedExtension(extension: String): Boolean {
        val clean = extension.trim().removePrefix(".").lowercase()
        if (clean.isEmpty()) return false
        return ViewerFormat.fromExtension(clean).supportsPdfExport
    }

    override suspend fun convertToPdf(
        sourceUri: String,
        outputFileName: String?,
        outputDir: File?,
        actorType: String,
    ): Result<DocToPdfResult> = conversionMutex.withLock {
        val webView = createOffscreenWebView()
        try {
            convertSingleOnWebView(
                webView = webView,
                sourceUriString = sourceUri,
                customOutputFileName = outputFileName,
                outputDir = outputDir,
                actorType = actorType,
            )
        } finally {
            destroyWebView(webView)
        }
    }

    override fun convertBatchToPdf(
        sourceUris: List<String>,
        outputDir: File?,
        actorType: String,
    ): Flow<DocToPdfBatchProgress> = flow {
        val total = sourceUris.size
        if (total == 0) {
            emit(DocToPdfBatchProgress.Completed(emptyList(), emptyList()))
            return@flow
        }

        val succeeded = mutableListOf<DocToPdfResult>()
        val failed = mutableListOf<DocToPdfFailure>()

        conversionMutex.withLock {
            val webView = createOffscreenWebView()
            try {
                sourceUris.forEachIndexed { index, uriString ->
                    val displayName = resolveDisplayName(uriString)
                    emit(
                        DocToPdfBatchProgress.Converting(
                            index = index,
                            total = total,
                            fileName = displayName,
                        )
                    )

                    val result = convertSingleOnWebView(
                        webView = webView,
                        sourceUriString = uriString,
                        customOutputFileName = null,
                        outputDir = outputDir,
                        actorType = actorType,
                    )

                    result.onSuccess { doc ->
                        succeeded += doc
                        emit(
                            DocToPdfBatchProgress.ItemCompleted(
                                index = index,
                                total = total,
                                result = doc,
                            )
                        )
                    }.onFailure { error ->
                        if (error is CancellationException) throw error
                        val failure = DocToPdfFailure(
                            sourceUri = uriString,
                            fileName = displayName,
                            errorMessage = error.message.orEmpty().ifBlank { "Conversion failed" },
                        )
                        failed += failure
                        emit(
                            DocToPdfBatchProgress.ItemFailed(
                                index = index,
                                total = total,
                                failure = failure,
                            )
                        )
                    }
                }
            } finally {
                destroyWebView(webView)
            }
        }

        emit(DocToPdfBatchProgress.Completed(succeeded = succeeded, failed = failed))
    }

    /**
     * 解析默认导出目录与去重后的目标 PDF 文件路径（供本 Service 与 FileViewerComponent 共用）。
     */
    internal fun resolveOutputFile(
        sourceDisplayName: String,
        customOutputFileName: String? = null,
        outputDir: File? = null,
    ): File {
        val targetDir = (outputDir ?: storageRegistry.dir(StorageDirectory.SHARE_STAGING))
            .apply { mkdirs() }
        val baseName = (customOutputFileName?.takeIf { it.isNotBlank() } ?: sourceDisplayName)
            .substringAfterLast('/')
            .substringBeforeLast('.')
            .ifBlank { "document_${System.currentTimeMillis()}" }
            .replace(INVALID_FILENAME_CHARS, "_")
        return uniqueFile(targetDir, "$baseName.pdf")
    }

    /**
     * 统一写入文件转换活动日志，日志异常不阻断主流程。
     */
    internal suspend fun recordExportLog(
        result: DocToPdfResult,
        actorType: String,
        screenRoute: String = "",
    ) {
        try {
            val payload = JSONObject().apply {
                put("fileUri", result.outputFileUri)
                put("fileName", result.fileName)
                put("savePath", File(result.outputFilePath).parent.orEmpty())
                put("sourceUri", result.sourceUri)
                put("actorType", actorType)
            }.toString()
            activityLogRecorder.record(
                category = ActivityCategory.FILE_CONVERT,
                title = result.fileName,
                appTitle = context.getString(CoreR.string.file_viewer_title),
                description = context.getString(CoreR.string.doc_to_pdf_activity_desc, result.fileName),
                screenRoute = screenRoute,
                payload = payload,
                thumbnailUri = result.outputFileUri.ifEmpty { null },
                dedupKey = "doc_to_pdf_${System.currentTimeMillis()}_${result.fileName.hashCode()}",
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            Log.w(TAG, "Could not record doc-to-pdf activity log", error)
        }
    }

    private suspend fun convertSingleOnWebView(
        webView: WebView,
        sourceUriString: String,
        customOutputFileName: String?,
        outputDir: File?,
        actorType: String,
    ): Result<DocToPdfResult> {
        val uri = runCatching { Uri.parse(sourceUriString) }.getOrNull()
            ?: return Result.failure(IllegalArgumentException("Invalid URI: $sourceUriString"))

        val prepared = withContext(dispatchers.ioDispatcher) {
            val name = source.displayName(uri) ?: uri.lastPathSegment ?: "document"
            val ext = name.substringAfterLast('.', "").lowercase()
            val format = ViewerFormat.fromExtension(ext)
            if (!format.supportsPdfExport) {
                return@withContext Result.failure<PreparedDocument>(
                    IllegalArgumentException("Unsupported format for PDF export: .$ext"),
                )
            }
            val readable = source.open(uri)?.use { true } ?: false
            if (!readable) {
                return@withContext Result.failure<PreparedDocument>(
                    IOException("Cannot open source document: $name"),
                )
            }
            val length = source.length(uri)
            if (ViewerFormat.loadsWholeFile(format) && length > MAX_INLINE_BYTES) {
                return@withContext Result.failure<PreparedDocument>(
                    IllegalArgumentException("Document too large for offline conversion ($length bytes)"),
                )
            }
            val outputFile = resolveOutputFile(
                sourceDisplayName = name,
                customOutputFileName = customOutputFileName,
                outputDir = outputDir,
            )
            Result.success(
                PreparedDocument(
                    request = ViewerRequest(
                        uri = uri,
                        page = format.page,
                        webViewFloor = format.webViewFloor,
                        extension = ext,
                        displayName = name,
                        length = length,
                        nightMode = false,
                        forceDark = false,
                    ),
                    outputFile = outputFile,
                )
            )
        }.getOrElse { return Result.failure(it) }

        val renderReady = CompletableDeferred<Unit>()
        lateinit var host: ViewerWebHost
        host = ViewerWebHost(
            source = source,
            listener = object : ViewerPageListener {
                override fun onPortOpened() {
                    // 触发 find.js 立即回报一次当前状态，覆盖渲染早于握手完成的场景
                    host.clearFind()
                }

                override fun onSearchCount(at: Int, total: Int, done: Boolean) {
                    if (done && !renderReady.isCompleted) {
                        renderReady.complete(Unit)
                    }
                }

                override fun onRenderProcessGone(didCrash: Boolean) {
                    if (!renderReady.isCompleted) {
                        renderReady.completeExceptionally(
                            IllegalStateException("WebView renderer exited (didCrash=$didCrash)"),
                        )
                    }
                }
            },
        )

        return try {
            Log.d(TAG, "Start convert: ${prepared.request.displayName} (${prepared.request.page})")
            withContext(Dispatchers.Main.immediate) {
                host.attach(webView, prepared.request, forceReload = true)
            }

            withTimeout(RENDER_TIMEOUT_MS) {
                renderReady.await()
            }
            Log.d(TAG, "Render ready: ${prepared.request.displayName}")

            val statusError = host.queryStatusError()
            if (statusError != null) {
                return Result.failure(IOException(statusError))
            }

            // 等待一帧确保 @page 尺寸样式与最终排版落定
            host.awaitNextFrame(webView)

            val jobName = prepared.outputFile.nameWithoutExtension
            val pdfFile = withTimeout(EXPORT_TIMEOUT_MS) {
                host.exportPdf(
                    outputFile = prepared.outputFile,
                    jobName = jobName,
                )
            }.getOrThrow()
            Log.d(TAG, "Export finished: ${pdfFile.name} (${pdfFile.length()} bytes)")

            val docResult = DocToPdfResult(
                sourceUri = sourceUriString,
                outputFilePath = pdfFile.absolutePath,
                outputFileUri = Uri.fromFile(pdfFile).toString(),
                fileName = pdfFile.name,
                sizeBytes = pdfFile.length(),
            )
            recordExportLog(docResult, actorType = actorType)
            Result.success(docResult)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            runCatching { if (prepared.outputFile.exists() && prepared.outputFile.length() == 0L) prepared.outputFile.delete() }
            Result.failure(error)
        } finally {
            withContext(Dispatchers.Main.immediate) {
                host.release()
            }
        }
    }

    private suspend fun resolveDisplayName(uriString: String): String = withContext(dispatchers.ioDispatcher) {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return@withContext uriString
        source.displayName(uri) ?: uri.lastPathSegment ?: uriString
    }

    private suspend fun createOffscreenWebView(): WebView = withContext(Dispatchers.Main.immediate) {
        WebView(context).apply {
            val widthSpec = View.MeasureSpec.makeMeasureSpec(OFFSCREEN_WIDTH_PX, View.MeasureSpec.EXACTLY)
            val heightSpec = View.MeasureSpec.makeMeasureSpec(OFFSCREEN_HEIGHT_PX, View.MeasureSpec.EXACTLY)
            measure(widthSpec, heightSpec)
            layout(0, 0, OFFSCREEN_WIDTH_PX, OFFSCREEN_HEIGHT_PX)
        }
    }

    private suspend fun destroyWebView(webView: WebView) {
        withContext(Dispatchers.Main.immediate) {
            runCatching {
                webView.stopLoading()
                webView.loadUrl("about:blank")
                webView.clearHistory()
                webView.removeAllViews()
                webView.destroy()
            }
        }
    }

    private fun uniqueFile(dir: File, fileName: String): File {
        val candidate = File(dir, fileName)
        if (!candidate.exists()) return candidate
        val dot = fileName.lastIndexOf('.')
        val (base, ext) = if (dot > 0) fileName.substring(0, dot) to fileName.substring(dot) else fileName to ""
        var index = 1
        while (true) {
            val attempt = File(dir, "${base}_$index$ext")
            if (!attempt.exists()) return attempt
            index += 1
        }
    }

    private data class PreparedDocument(
        val request: ViewerRequest,
        val outputFile: File,
    )

    private companion object {
        const val TAG = "LocalDocToPdf"
        const val OFFSCREEN_WIDTH_PX = 1080
        const val OFFSCREEN_HEIGHT_PX = 1528
        const val RENDER_TIMEOUT_MS = 60_000L
        const val EXPORT_TIMEOUT_MS = 60_000L
        const val MAX_INLINE_BYTES = 64L * 1024 * 1024
        val INVALID_FILENAME_CHARS = Regex("""[\\/:*?"<>|]""")
    }
}
