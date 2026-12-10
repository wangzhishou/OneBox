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
 */

package com.wanbaohe.document.component

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.arkivanov.decompose.ComponentContext
import com.shifenmiao.base.utils.ActionUtils
import com.shifenmiao.common.utils.BaseUtils
import com.shifenmiao.core.constants.UrlConstants
import com.shifenmiao.database.docconvert.entity.DocConvertTaskEntity
import com.shifenmiao.database.ocr.entity.PaddleOcrTaskEntity
import com.shifenmiao.feature.document.domain.OCR_TASK_POLL_INTERVAL_MS
import com.shifenmiao.feature.document.domain.computeRequiredPoints
import com.shifenmiao.feature.document.domain.shouldPoll
import com.shifenmiao.feature.document.repository.DocConvertRepository
import com.shifenmiao.feature.document.repository.PaddleOcrRepository
import com.shifenmiao.feature.ocr.document.R
import com.shifenmiao.model.ai.event.MainClickEvent
import com.shifenmiao.model.ai.event.MainClickEventFrom
import com.shifenmiao.model.ai.event.MainShowType
import com.shifenmiao.model.event.AppEventBus
import com.shifenmiao.model.ocr.OcrTaskStatus
import com.shifenmiao.model.user.event.VerifyContactEvent
import com.shifenmiao.network.downloader.DownloadState
import com.shifenmiao.network.downloader.ResumableFileDownloader
import com.shifenmiao.webview.HtmlMarkdownConverter
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.utils.fileProviderAuthority
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.content.ContentRouter
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.interfaces.document.DocToPdfBatchProgress
import com.wanbaohe.interfaces.document.DocToPdfFailure
import com.wanbaohe.interfaces.document.DocToPdfResult
import com.wanbaohe.interfaces.document.LocalDocToPdfService
import com.wanbaohe.network.GatewayHttpException
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import java.io.File

sealed interface DocumentConvertUiEvent {
    data class Toast(val message: String) : DocumentConvertUiEvent
}

data class LocalDocToPdfBatchState(
    val isConverting: Boolean = false,
    val currentIndex: Int = 0,
    val total: Int = 0,
    val currentFileName: String = "",
    val succeeded: List<DocToPdfResult> = emptyList(),
    val failed: List<DocToPdfFailure> = emptyList(),
) {
    val completedCount: Int get() = succeeded.size + failed.size
    val hasResults: Boolean get() = succeeded.isNotEmpty() || failed.isNotEmpty()
}

/**
 * 文档转换聚合组件：统一管理「云端 OCR 转文本」「云端转 Word/Excel」与「本机批量 Word 转 PDF」。
 *
 * 切换底部 Tab 时组件不销毁，正在进行的提交、轮询、下载与本机批量转换均保持连续。
 */
class DocumentConvertComponent @AssistedInject constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val initialTab: DocumentConvertTab,
    @Assisted val onGoBack: () -> Unit,
    @Assisted val onNavigate: (Screen) -> Unit,
    private val ocrRepository: PaddleOcrRepository,
    private val docConvertRepository: DocConvertRepository,
    private val localDocToPdfService: LocalDocToPdfService,
    private val contentRouter: ContentRouter,
    dispatchersHolder: DispatchersHolder,
) : BaseComponent(dispatchersHolder, componentContext) {

    private sealed interface DownloadRequest {
        val queueKey: String

        data class OcrMarkdown(val taskId: String) : DownloadRequest {
            override val queueKey: String get() = "ocr:$taskId"
        }

        data class DocWord(val taskId: String) : DownloadRequest {
            override val queueKey: String get() = "doc:$taskId:word"
        }

        data class DocExcel(val taskId: String) : DownloadRequest {
            override val queueKey: String get() = "doc:$taskId:excel"
        }
    }

    val ocrTasks: StateFlow<List<PaddleOcrTaskEntity>> = ocrRepository.getAllTasksFromDb()
        .stateIn(componentScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val docConvertTasks: StateFlow<List<DocConvertTaskEntity>> = docConvertRepository.getAllTasksFromDb()
        .stateIn(componentScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _downloadingOcrTaskIds = MutableStateFlow<Set<String>>(emptySet())
    val downloadingOcrTaskIds: StateFlow<Set<String>> = _downloadingOcrTaskIds.asStateFlow()

    private val _downloadingDocTaskIds = MutableStateFlow<Set<String>>(emptySet())
    val downloadingDocTaskIds: StateFlow<Set<String>> = _downloadingDocTaskIds.asStateFlow()

    private val _localBatchState = MutableStateFlow(LocalDocToPdfBatchState())
    val localBatchState: StateFlow<LocalDocToPdfBatchState> = _localBatchState.asStateFlow()

    private val _uiEvents = MutableSharedFlow<DocumentConvertUiEvent>(extraBufferCapacity = 8)
    val uiEvents = _uiEvents.asSharedFlow()

    private var appContext: Context? = null
    private var pendingPollingJob: Job? = null
    private var downloadWorkerJob: Job? = null
    private var submitJob: Job? = null
    private var localBatchJob: Job? = null

    private val downloadQueue = Channel<DownloadRequest>(capacity = Channel.BUFFERED)
    private val queuedDownloadKeys = MutableStateFlow<Set<String>>(emptySet())
    private val downloader = ResumableFileDownloader()

    private fun accessToken(): String = UrlConstants.ACCESS_TOKEN

    fun startPendingPolling(context: Context) {
        appContext = context.applicationContext
        if (downloadWorkerJob == null) startDownloadWorker()
        if (pendingPollingJob != null) return

        // 已完成但尚未缓存到本地的任务自动入队下载
        ocrTasks.value
            .asSequence()
            .filter { it.status == OcrTaskStatus.SUCCESS.value && it.localPath.isNullOrBlank() }
            .forEach { enqueueDownload(DownloadRequest.OcrMarkdown(it.taskId)) }

        docConvertTasks.value
            .asSequence()
            .filter {
                it.status == OcrTaskStatus.SUCCESS.value &&
                    it.localWordPath.isNullOrBlank() &&
                    it.localExcelPath.isNullOrBlank()
            }
            .forEach { enqueueDocDownloadsForTaskId(it.taskId) }

        pendingPollingJob = componentScope.launch {
            while (isActive) {
                val token = accessToken()
                if (token.isBlank()) {
                    delay(1000)
                    continue
                }

                val now = System.currentTimeMillis()
                val activeOcr = ocrTasks.value.filter { it.status.isPollingStatus() }
                val activeDoc = docConvertTasks.value.filter { it.status.isPollingStatus() }

                if (activeOcr.isEmpty() && activeDoc.isEmpty()) {
                    delay(1000)
                    continue
                }

                val nextDueAt = buildList {
                    activeOcr.minOfOrNull { it.updatedAt + OCR_TASK_POLL_INTERVAL_MS }?.let(::add)
                    activeDoc.minOfOrNull { it.updatedAt + OCR_TASK_POLL_INTERVAL_MS }?.let(::add)
                }.minOrNull() ?: (now + 1000)

                val waitMs = maxOf(0L, nextDueAt - now)
                if (waitMs > 0L) {
                    delay(minOf(1000L, waitMs))
                    continue
                }

                val dueOcr = activeOcr
                    .asSequence()
                    .filter { shouldPoll(it.updatedAt, now) }
                    .minByOrNull { it.updatedAt }
                val dueDoc = activeDoc
                    .asSequence()
                    .filter { shouldPoll(it.updatedAt, now) }
                    .minByOrNull { it.updatedAt }

                if (dueOcr == null && dueDoc == null) {
                    delay(200)
                    continue
                }

                // 优先轮询最早到期的任务
                val pollOcr = when {
                    dueOcr != null && dueDoc != null -> dueOcr.updatedAt <= dueDoc.updatedAt
                    dueOcr != null -> true
                    else -> false
                }

                if (pollOcr && dueOcr != null) {
                    ocrRepository.touchTaskUpdatedAt(dueOcr.taskId, System.currentTimeMillis())
                    ocrRepository.syncTaskStatus(token, dueOcr.taskId)
                        .onSuccess { result ->
                            if (result.status == OcrTaskStatus.SUCCESS.value) {
                                enqueueDownload(DownloadRequest.OcrMarkdown(dueOcr.taskId))
                            }
                        }
                        .onFailure { ocrRepository.setTaskPollError(dueOcr.taskId, it.message) }
                } else if (dueDoc != null) {
                    docConvertRepository.touchTaskUpdatedAt(dueDoc.taskId, System.currentTimeMillis())
                    docConvertRepository.syncTaskStatus(token, dueDoc.taskId)
                        .onSuccess { result ->
                            if (result.retCode == 3) {
                                enqueueDocDownloadsForTaskId(dueDoc.taskId)
                            }
                        }
                        .onFailure { docConvertRepository.setTaskPollError(dueDoc.taskId, it.message) }
                }
            }
        }
    }

    fun stopPendingPolling() {
        pendingPollingJob?.cancel()
        pendingPollingJob = null
        downloadWorkerJob?.cancel()
        downloadWorkerJob = null
    }

    fun cancelSubmitting(context: Context) {
        submitJob?.cancel()
        submitJob = null
        _isSubmitting.value = false
        emitToast(context.getString(R.string.ocr_cancelled))
    }

    // ==================== 云端 OCR 转文本 ====================

    fun submitOcrTask(
        context: Context,
        fileUri: Uri,
        fileSizeBytes: Long = 0,
    ) {
        submitCloudTask(
            context = context,
            fileUri = fileUri,
            fileSizeBytes = fileSizeBytes,
            source = "ocr_document",
        ) { token, stream, fileName, resolvedSize ->
            ocrRepository.submitFileDetailed(token, stream, fileName, null).map { taskId ->
                ocrRepository.insertTask(
                    PaddleOcrTaskEntity(
                        taskId = taskId,
                        fileName = fileName,
                        fileSizeBytes = resolvedSize,
                        sourcePath = fileUri.toString(),
                        status = OcrTaskStatus.PENDING.value,
                    )
                )
            }
        }
    }

    fun downloadOcrMarkdown(context: Context, task: PaddleOcrTaskEntity) {
        appContext = context.applicationContext
        if (downloadWorkerJob == null) startDownloadWorker()
        enqueueDownload(DownloadRequest.OcrMarkdown(task.taskId))
    }

    fun openOcrHttpDownload(context: Context, task: PaddleOcrTaskEntity) {
        val url = task.parseResultUrl ?: return
        openExternalUrl(context, url)
    }

    fun copyOcrRemoteUrl(context: Context, task: PaddleOcrTaskEntity) {
        val url = task.markdownUrl?.takeIf { it.isNotBlank() } ?: return
        copyToClipboard(context, task.fileName, url)
    }

    fun deleteOcrTask(task: PaddleOcrTaskEntity) {
        componentScope.launch {
            deleteQuietly(task.localPath)
            deleteQuietly(task.rawDownloadedPath)
            ocrRepository.deleteTask(task)
        }
    }

    // ==================== 云端文档转 Word / Excel ====================

    fun submitDocConvertTask(
        context: Context,
        fileUri: Uri,
        isPdf: Boolean,
        fileSizeBytes: Long = 0,
    ) {
        submitCloudTask(
            context = context,
            fileUri = fileUri,
            fileSizeBytes = fileSizeBytes,
            source = "doc_convert",
        ) { token, stream, fileName, resolvedSize ->
            docConvertRepository.submitFile(token, stream, fileName, isPdf).map { taskId ->
                docConvertRepository.insertTask(
                    DocConvertTaskEntity(
                        taskId = taskId,
                        fileName = fileName,
                        fileSizeBytes = resolvedSize,
                        sourcePath = fileUri.toString(),
                        status = OcrTaskStatus.PENDING.value,
                    )
                )
            }
        }
    }

    fun downloadDocConvertDefault(context: Context, task: DocConvertTaskEntity) {
        appContext = context.applicationContext
        if (downloadWorkerJob == null) startDownloadWorker()
        enqueueDocDownloadsForTaskId(task.taskId)
    }

    fun downloadDocWord(context: Context, task: DocConvertTaskEntity) {
        appContext = context.applicationContext
        if (downloadWorkerJob == null) startDownloadWorker()
        enqueueDownload(DownloadRequest.DocWord(task.taskId))
    }

    fun downloadDocExcel(context: Context, task: DocConvertTaskEntity) {
        appContext = context.applicationContext
        if (downloadWorkerJob == null) startDownloadWorker()
        enqueueDownload(DownloadRequest.DocExcel(task.taskId))
    }

    fun openDocHttpDownload(context: Context, task: DocConvertTaskEntity, preferWord: Boolean) {
        val url = normalizeDownloadUrl(if (preferWord) task.wordUrl else task.excelUrl) ?: return
        openExternalUrl(context, url)
    }

    fun copyDocRemoteUrl(context: Context, task: DocConvertTaskEntity, preferWord: Boolean) {
        val url = normalizeDownloadUrl(if (preferWord) task.wordUrl else task.excelUrl) ?: return
        copyToClipboard(context, task.fileName, url)
    }

    fun deleteDocConvertTask(task: DocConvertTaskEntity) {
        componentScope.launch {
            deleteQuietly(task.localWordPath)
            deleteQuietly(task.localExcelPath)
            docConvertRepository.deleteTask(task)
        }
    }

    fun openLocalOfficeFile(context: Context, filePath: String) {
        val file = File(filePath)
        if (!file.exists()) return
        val uri = FileProvider.getUriForFile(context, context.fileProviderAuthority, file)
        val mimeType = when {
            filePath.endsWith(".docx", ignoreCase = true) ->
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            filePath.endsWith(".xlsx", ignoreCase = true) ->
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            else -> "*/*"
        }
        val pm = context.packageManager
        fun buildIntent(type: String) = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, type)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        val typedIntent = buildIntent(mimeType)
        val fallbackIntent = buildIntent("*/*")
        val targetIntent = when {
            typedIntent.resolveActivity(pm) != null -> typedIntent
            fallbackIntent.resolveActivity(pm) != null -> fallbackIntent
            else -> null
        }

        if (targetIntent == null) {
            ActionUtils.showError(context.getString(R.string.doc_convert_no_viewer))
            return
        }

        try {
            context.startActivity(Intent.createChooser(targetIntent, null))
        } catch (_: ActivityNotFoundException) {
            ActionUtils.showError(context.getString(R.string.doc_convert_no_viewer))
        }
    }

    // ==================== 本机离线批量 Word 转 PDF ====================

    /** 启动本机离线批量 Word/文档 转 PDF（免登录、免积分、静默落盘）。 */
    fun startLocalBatchConvert(context: Context, uris: List<Uri>) {
        if (uris.isEmpty()) return
        localBatchJob?.cancel()
        _localBatchState.value = LocalDocToPdfBatchState(
            isConverting = true,
            currentIndex = 0,
            total = uris.size,
        )
        localBatchJob = componentScope.launch {
            try {
                localDocToPdfService.convertBatchToPdf(
                    sourceUris = uris.map { it.toString() },
                    actorType = "USER",
                ).collect { progress ->
                    when (progress) {
                        is DocToPdfBatchProgress.Converting -> {
                            _localBatchState.update {
                                it.copy(
                                    isConverting = true,
                                    currentIndex = progress.index + 1,
                                    total = progress.total,
                                    currentFileName = progress.fileName,
                                )
                            }
                        }

                        is DocToPdfBatchProgress.ItemCompleted -> {
                            _localBatchState.update { it.copy(succeeded = it.succeeded + progress.result) }
                        }

                        is DocToPdfBatchProgress.ItemFailed -> {
                            _localBatchState.update { it.copy(failed = it.failed + progress.failure) }
                        }

                        is DocToPdfBatchProgress.Completed -> {
                            _localBatchState.update {
                                it.copy(
                                    isConverting = false,
                                    succeeded = progress.succeeded,
                                    failed = progress.failed,
                                )
                            }
                            emitToast(
                                context.getString(
                                    R.string.local_doc_to_pdf_batch_done,
                                    progress.succeeded.size,
                                    progress.failed.size,
                                )
                            )
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                _localBatchState.update { it.copy(isConverting = false) }
                throw cancelled
            } catch (error: Throwable) {
                _localBatchState.update { it.copy(isConverting = false) }
                emitToast(
                    error.message.orEmpty().ifBlank {
                        context.getString(R.string.ocr_submit_failed_unknown)
                    }
                )
            }
        }
    }

    fun cancelLocalBatchConvert(context: Context) {
        localBatchJob?.cancel()
        localBatchJob = null
        _localBatchState.update { it.copy(isConverting = false) }
        emitToast(context.getString(R.string.ocr_cancelled))
    }

    fun clearLocalBatchResults() {
        if (_localBatchState.value.isConverting) return
        _localBatchState.value = LocalDocToPdfBatchState()
    }

    fun openLocalPdf(context: Context, filePath: String) {
        val file = File(filePath)
        if (!file.exists()) return
        val uri = runCatching {
            FileProvider.getUriForFile(context, context.fileProviderAuthority, file)
        }.getOrElse { Uri.fromFile(file) }
        val handled = contentRouter.route(
            uri = uri,
            context = context,
            onNavigate = onNavigate,
            mimeTypeHint = "application/pdf",
        )
        if (!handled) {
            ActionUtils.showError(context.getString(R.string.doc_convert_no_viewer))
        }
    }

    fun shareLocalPdf(context: Context, filePath: String) {
        val file = File(filePath)
        if (!file.exists()) return
        try {
            val uri = FileProvider.getUriForFile(context, context.fileProviderAuthority, file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(
                Intent.createChooser(intent, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Throwable) {
            // 忽略无分享目标或 URI 授权异常
        }
    }

    // ==================== 内部公共提交 / 下载 / 工具方法 ====================

    private fun submitCloudTask(
        context: Context,
        fileUri: Uri,
        fileSizeBytes: Long,
        source: String,
        onUpload: suspend (
            token: String,
            stream: java.io.InputStream,
            fileName: String,
            resolvedSize: Long,
        ) -> Result<Unit>,
    ) {
        val token = accessToken()
        if (token.isBlank()) {
            emitToast(context.getString(R.string.ocr_submit_missing_token))
            return
        }

        val resolvedSize = resolveFileSizeBytes(context, fileUri, fileSizeBytes)
        val requiredPoints = computeRequiredPoints(resolvedSize)

        ActionUtils.checkPointsAndDo(
            point = requiredPoints,
            onFailure = {
                AppEventBus.emit(
                    MainClickEvent(
                        from = MainClickEventFrom.OCR_TASK_LIST,
                        type = MainShowType.BUY_COFFEE,
                    )
                )
            }
        ) {
            _isSubmitting.value = true
            submitJob?.cancel()
            submitJob = componentScope.launch {
                try {
                    val fileName = getFileName(context, fileUri) ?: "unknown_${System.currentTimeMillis()}"
                    val inputStream = context.contentResolver.openInputStream(fileUri)
                        ?: run {
                            emitToast(context.getString(R.string.ocr_submit_open_file_failed))
                            return@launch
                        }

                    inputStream.use { stream ->
                        onUpload(token, stream, fileName, resolvedSize)
                            .onSuccess {
                                BaseUtils.consumePoints(
                                    degree = requiredPoints,
                                    source = source,
                                )
                                emitToast(
                                    context.getString(
                                        R.string.ocr_submit_success,
                                        fileName,
                                        requiredPoints,
                                    )
                                )
                            }
                            .onFailure { error ->
                                handleSubmitFailure(context, error, source)
                            }
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (e: Throwable) {
                    handleSubmitFailure(context, e, source)
                } finally {
                    _isSubmitting.value = false
                }
            }
        }
    }

    private fun handleSubmitFailure(context: Context, error: Throwable, source: String) {
        if (error is GatewayHttpException) {
            when {
                error.error.isContactVerificationRequired -> {
                    AppEventBus.emit(VerifyContactEvent(source = source))
                    return
                }
                error.error.isPointsInsufficient -> {
                    AppEventBus.emit(
                        MainClickEvent(
                            from = MainClickEventFrom.OCR_TASK_LIST,
                            type = MainShowType.BUY_COFFEE,
                        )
                    )
                    return
                }
            }
        }
        val msg = error.message?.takeIf { it.isNotBlank() }
            ?: context.getString(R.string.ocr_submit_failed_unknown)
        emitToast(context.getString(R.string.ocr_submit_failed, msg))
    }

    private fun startDownloadWorker() {
        downloadWorkerJob = componentScope.launch {
            while (isActive) {
                val request = downloadQueue.receive()
                queuedDownloadKeys.update { it - request.queueKey }
                val ctx = appContext ?: continue
                when (request) {
                    is DownloadRequest.OcrMarkdown -> processOcrDownload(ctx, request.taskId)
                    is DownloadRequest.DocWord -> processDocDownload(ctx, request.taskId, isWord = true)
                    is DownloadRequest.DocExcel -> processDocDownload(ctx, request.taskId, isWord = false)
                }
            }
        }
    }

    private suspend fun processOcrDownload(ctx: Context, taskId: String) {
        val entity = ocrRepository.getTaskByTaskId(taskId) ?: return
        val url = entity.markdownUrl ?: return
        if (!entity.localPath.isNullOrBlank()) return

        _downloadingOcrTaskIds.update { it + taskId }
        val rawFile = File(ctx.cacheDir, "${entity.fileName}_${taskId}_raw.md")
        val convertedFile = File(ctx.cacheDir, "${entity.fileName}_${taskId}.md")
        try {
            downloader.download(url, rawFile).collect { state ->
                when (state) {
                    is DownloadState.Progress -> Unit
                    is DownloadState.Success -> {
                        val raw = runCatching { state.file.readText() }.getOrDefault("")
                        val converted = runCatching {
                            HtmlMarkdownConverter.convertHtmlTablesToGfm(raw)
                        }.getOrElse { raw }
                        try {
                            convertedFile.writeText(converted)
                        } catch (_: Throwable) {
                            // 写入失败时保留原始文件，继续更新任务记录
                        }

                        ocrRepository.updateRawDownloadedPath(taskId, rawFile.absolutePath)
                        ocrRepository.updateLocalPath(taskId, convertedFile.absolutePath)
                        emitToast(ctx.getString(R.string.ocr_markdown_downloaded))
                    }

                    is DownloadState.Failed -> {
                        val msg = state.throwable.message?.takeIf { it.isNotBlank() }
                            ?: ctx.getString(R.string.ocr_download_failed_unknown)
                        emitToast(ctx.getString(R.string.ocr_task_download_failed, msg))
                    }
                }
            }
        } finally {
            _downloadingOcrTaskIds.update { it - taskId }
        }
    }

    private suspend fun processDocDownload(ctx: Context, taskId: String, isWord: Boolean) {
        val entity = docConvertRepository.getTaskByTaskId(taskId) ?: return
        val url = normalizeDownloadUrl(if (isWord) entity.wordUrl else entity.excelUrl) ?: return
        val alreadyDownloaded = if (isWord) {
            !entity.localWordPath.isNullOrBlank()
        } else {
            !entity.localExcelPath.isNullOrBlank()
        }
        if (alreadyDownloaded) return

        _downloadingDocTaskIds.update { it + taskId }
        val ext = if (isWord) "docx" else "xlsx"
        val outputFile = File(ctx.cacheDir, "${entity.fileName}_${entity.taskId}.$ext")
        try {
            downloader.download(url, outputFile).collect { state ->
                when (state) {
                    is DownloadState.Progress -> Unit
                    is DownloadState.Success -> {
                        if (isWord) {
                            docConvertRepository.updateLocalWordPath(taskId, state.file.absolutePath)
                        } else {
                            docConvertRepository.updateLocalExcelPath(taskId, state.file.absolutePath)
                        }
                        emitToast(ctx.getString(R.string.doc_convert_file_downloaded))
                    }

                    is DownloadState.Failed -> {
                        val msg = state.throwable.message?.takeIf { it.isNotBlank() }
                            ?: ctx.getString(R.string.ocr_download_failed_unknown)
                        emitToast(ctx.getString(R.string.ocr_task_download_failed, msg))
                    }
                }
            }
        } finally {
            _downloadingDocTaskIds.update { it - taskId }
        }
    }

    private fun enqueueDocDownloadsForTaskId(taskId: String) {
        componentScope.launch {
            val entity = docConvertRepository.getTaskByTaskId(taskId) ?: return@launch
            if (entity.status != OcrTaskStatus.SUCCESS.value) return@launch

            normalizeDownloadUrl(entity.wordUrl)
                ?.takeIf { entity.localWordPath.isNullOrBlank() }
                ?.let { enqueueDownload(DownloadRequest.DocWord(taskId)) }

            normalizeDownloadUrl(entity.excelUrl)
                ?.takeIf { entity.localExcelPath.isNullOrBlank() }
                ?.let { enqueueDownload(DownloadRequest.DocExcel(taskId)) }
        }
    }

    private fun enqueueDownload(request: DownloadRequest) {
        val key = request.queueKey
        if (queuedDownloadKeys.value.contains(key)) return
        queuedDownloadKeys.update { it + key }
        val result = downloadQueue.trySend(request)
        if (result.isFailure) {
            queuedDownloadKeys.update { it - key }
        }
    }

    private fun openExternalUrl(context: Context, url: String) {
        try {
            ActionUtils.openWebBrowser(context, url)
        } catch (e: Exception) {
            val msg = e.message?.takeIf { it.isNotBlank() }
                ?: context.getString(R.string.ocr_share_failed_unknown)
            emitToast(context.getString(R.string.ocr_task_download_failed, msg))
        }
    }

    private fun copyToClipboard(context: Context, label: String, text: String) {
        try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
            emitToast(context.getString(R.string.copied_to_clipboard))
        } catch (_: Throwable) {
            // 忽略剪贴板异常
        }
    }

    private fun deleteQuietly(path: String?) {
        if (path.isNullOrBlank()) return
        try {
            File(path).delete()
        } catch (_: Throwable) {
            // 忽略本地缓存删除异常
        }
    }

    private fun emitToast(message: String) {
        _uiEvents.tryEmit(DocumentConvertUiEvent.Toast(message))
    }

    private fun String.isPollingStatus(): Boolean =
        this == OcrTaskStatus.PENDING.value || this == OcrTaskStatus.PROCESSING.value

    private fun normalizeDownloadUrl(raw: String?): String? {
        val value = raw?.trim().orEmpty()
        if (value.isBlank()) return null
        if (value.startsWith("http://", ignoreCase = true) || value.startsWith("https://", ignoreCase = true)) {
            return value
        }
        if (value.startsWith("//")) return "https:$value"
        if (value.startsWith("/")) return "https://aip.baidubce.com$value"
        if (value.contains('.') && !value.contains("://")) return "https://$value"
        return null
    }

    private fun getFileName(context: Context, uri: Uri): String? {
        if (uri.scheme == "content") {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index >= 0) {
                        cursor.getString(index)?.takeIf { it.isNotBlank() }?.let { return it }
                    }
                }
            }
        }
        val path = uri.path ?: return null
        val cut = path.lastIndexOf('/')
        return if (cut != -1) path.substring(cut + 1) else path
    }

    private fun resolveFileSizeBytes(context: Context, uri: Uri, fallback: Long): Long {
        if (fallback > 0) return fallback
        if (uri.scheme != "content") return 0
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (index >= 0) {
                    val size = cursor.getLong(index)
                    if (size > 0) return size
                }
            }
        }
        return 0
    }

    @AssistedFactory
    interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            initialTab: DocumentConvertTab,
            onGoBack: () -> Unit,
            onNavigate: (Screen) -> Unit,
        ): DocumentConvertComponent
    }
}
