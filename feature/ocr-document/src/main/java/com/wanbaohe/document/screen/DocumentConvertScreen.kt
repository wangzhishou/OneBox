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

package com.wanbaohe.document.screen

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import com.shifenmiao.base.utils.ActionUtils
import com.shifenmiao.base.utils.FileUtils
import com.shifenmiao.common.handle.LocalUrlNavigator
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.core.constants.Constants.FILE_POINTS_CONSUME_NUM
import com.shifenmiao.database.docconvert.entity.DocConvertTaskEntity
import com.shifenmiao.database.ocr.entity.PaddleOcrTaskEntity
import com.shifenmiao.feature.document.ui.validateDocConvertUpload
import com.shifenmiao.feature.document.ui.validateOcrUpload
import com.shifenmiao.feature.ocr.document.R
import com.shifenmiao.model.ai.event.MainClickEvent
import com.shifenmiao.model.ai.event.MainClickEventFrom
import com.shifenmiao.model.ai.event.MainShowType
import com.shifenmiao.model.event.AppEventBus
import com.shifenmiao.model.ocr.OcrTaskStatus
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFeatures
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFormatConversion
import com.t8rin.imagetoolbox.core.resources.icons.line.LineOcrDocument
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePdf
import com.t8rin.imagetoolbox.core.resources.icons.line.LineViewList
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.dialogs.LoadingDialog
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.navigation.BottomNavItem
import com.wanbaohe.core.ui.widget.navigation.BottomNavigationBar
import com.wanbaohe.document.component.DocumentConvertComponent
import com.wanbaohe.document.component.DocumentConvertTab
import com.wanbaohe.document.component.DocumentConvertUiEvent
import kotlinx.coroutines.delay
import java.io.File

private val LOCAL_DOC_TO_PDF_MIME_TYPES = arrayOf(
    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
    "application/msword",
    "application/vnd.oasis.opendocument.text",
    "application/rtf",
    "text/rtf",
    "text/markdown",
    "text/plain",
)

private sealed interface DeleteTarget {
    val fileName: String

    data class Ocr(val task: PaddleOcrTaskEntity) : DeleteTarget {
        override val fileName: String get() = task.fileName
    }

    data class DocConvert(val task: DocConvertTaskEntity) : DeleteTarget {
        override val fileName: String get() = task.fileName
    }
}

/**
 * 文档转换聚合页：底部三栏切换「转文本」「转 Word」「转 PDF」。
 */
@Composable
fun DocumentConvertScreen(
    component: DocumentConvertComponent,
) {
    val ocrTasks by component.ocrTasks.collectAsState()
    val docConvertTasks by component.docConvertTasks.collectAsState()
    val isSubmitting by component.isSubmitting.collectAsState()
    val downloadingOcrIds by component.downloadingOcrTaskIds.collectAsState()
    val downloadingDocIds by component.downloadingDocTaskIds.collectAsState()
    val localBatchState by component.localBatchState.collectAsState()

    val context = LocalContext.current
    val localUrlNavigator = LocalUrlNavigator.current

    var selectedTab by rememberSaveable { mutableStateOf(component.initialTab) }
    var isGridMode by rememberSaveable { mutableStateOf(false) }
    var selectedOcrForSave by remember { mutableStateOf<PaddleOcrTaskEntity?>(null) }
    var selectedDocForSave by remember { mutableStateOf<Pair<DocConvertTaskEntity, Boolean>?>(null) }
    var pendingDelete by remember { mutableStateOf<DeleteTarget?>(null) }

    // 仅在当前可见云端 Tab 存在轮询中任务时运行每秒倒计时，避免空转重组
    val hasActivePollingOnCurrentTab by remember(selectedTab, ocrTasks, docConvertTasks) {
        derivedStateOf {
            when (selectedTab) {
                DocumentConvertTab.TO_TEXT -> ocrTasks.any {
                    it.status == OcrTaskStatus.PENDING.value || it.status == OcrTaskStatus.PROCESSING.value
                }

                DocumentConvertTab.TO_WORD -> docConvertTasks.any {
                    it.status == OcrTaskStatus.PENDING.value || it.status == OcrTaskStatus.PROCESSING.value
                }

                DocumentConvertTab.TO_PDF -> false
            }
        }
    }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(hasActivePollingOnCurrentTab) {
        nowMillis = System.currentTimeMillis()
        while (hasActivePollingOnCurrentTab) {
            delay(1000)
            nowMillis = System.currentTimeMillis()
        }
    }

    LaunchedEffect(component) {
        component.startPendingPolling(context)
    }
    DisposableEffect(component) {
        onDispose { component.stopPendingPolling() }
    }
    LaunchedEffect(component) {
        component.uiEvents.collect { event ->
            when (event) {
                is DocumentConvertUiEvent.Toast -> AppToastHost.showToast(event.message)
            }
        }
    }

    fun ensureLoginAndPoints(source: String, block: () -> Unit) {
        ActionUtils.ensureLoginAndCheckPoints(
            source = source,
            point = FILE_POINTS_CONSUME_NUM,
            onPointsFailure = {
                AppEventBus.emit(
                    MainClickEvent(
                        from = MainClickEventFrom.OCR_TASK_LIST,
                        type = MainShowType.BUY_COFFEE,
                    )
                )
            },
            onSuccess = block,
        )
    }

    val saveMarkdownLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown"),
    ) { destinationUri ->
        val path = selectedOcrForSave?.localPath ?: return@rememberLauncherForActivityResult
        if (destinationUri != null) {
            copyFileToUri(context, path, destinationUri)
        }
    }

    val saveOfficeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*"),
    ) { destinationUri ->
        val (task, preferWord) = selectedDocForSave ?: return@rememberLauncherForActivityResult
        val path = if (preferWord) task.localWordPath else task.localExcelPath
        if (destinationUri != null && !path.isNullOrBlank()) {
            copyFileToUri(context, path, destinationUri)
        }
    }

    val localWordPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            component.startLocalBatchConvert(context, uris)
        }
    }

    val ocrUploadPicker = rememberDocumentUploadPicker(
        validate = ::validateOcrUpload,
        onValidated = { uri, _, fileSizeBytes ->
            component.submitOcrTask(
                context = context,
                fileUri = uri,
                fileSizeBytes = fileSizeBytes,
            )
        },
    )

    val docUploadPicker = rememberDocumentUploadPicker(
        validate = ::validateDocConvertUpload,
        onValidated = { uri, isPdf, fileSizeBytes ->
            component.submitDocConvertTask(
                context = context,
                fileUri = uri,
                isPdf = isPdf,
                fileSizeBytes = fileSizeBytes,
            )
        },
    )

    val titleRes = when (selectedTab) {
        DocumentConvertTab.TO_TEXT -> R.string.ocr_document_task_list
        DocumentConvertTab.TO_WORD -> R.string.doc_convert_task_list
        DocumentConvertTab.TO_PDF -> R.string.local_doc_to_pdf_title
    }

    BaseScreen(
        title = stringResource(titleRes),
        onGoBack = component.onGoBack,
        showNavigationBarsPadding = false,
        actions = {
            if (selectedTab != DocumentConvertTab.TO_PDF) {
                GlassIconButton(onClick = { isGridMode = !isGridMode }) {
                    Icon(
                        imageVector = if (isGridMode) {
                            Icons.Outlined.LineViewList
                        } else {
                            Icons.Outlined.LineFeatures
                        },
                        contentDescription = stringResource(R.string.switch_layout),
                    )
                }
            }
        },
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                modifier = Modifier.weight(1f),
                label = "document_convert_tab",
            ) { tab ->
                when (tab) {
                    DocumentConvertTab.TO_TEXT -> OcrTaskListTab(
                        tasks = ocrTasks,
                        isGridMode = isGridMode,
                        nowMillis = nowMillis,
                        downloadingTaskIds = downloadingOcrIds,
                        onAddImage = { ensureLoginAndPoints("ocr_document", ocrUploadPicker.pickImage) },
                        onAddImageOptions = { ensureLoginAndPoints("ocr_document", ocrUploadPicker.showImageOptions) },
                        onAddPdf = { ensureLoginAndPoints("ocr_document", ocrUploadPicker.pickPdf) },
                        onOpen = { task ->
                            task.localPath?.let { path ->
                                localUrlNavigator.navigate(
                                    Screen.MarkdownEditor(
                                        initialUri = FileUtils.normalizeEditorUri(File(path).toUri())
                                    )
                                )
                            } ?: component.downloadOcrMarkdown(context, task)
                        },
                        onSaveAs = { task ->
                            selectedOcrForSave = task
                            saveMarkdownLauncher.launch("${task.fileName}.md")
                        },
                        onDeleteRequest = { task -> pendingDelete = DeleteTarget.Ocr(task) },
                        onHttpDownload = { task -> component.openOcrHttpDownload(context, task) },
                        onCopy = { task -> component.copyOcrRemoteUrl(context, task) },
                        onRetry = { task -> component.downloadOcrMarkdown(context, task) },
                    )

                    DocumentConvertTab.TO_WORD -> DocConvertTaskListTab(
                        tasks = docConvertTasks,
                        isGridMode = isGridMode,
                        nowMillis = nowMillis,
                        downloadingTaskIds = downloadingDocIds,
                        onAddImage = { ensureLoginAndPoints("doc_convert", docUploadPicker.pickImage) },
                        onAddImageOptions = { ensureLoginAndPoints("doc_convert", docUploadPicker.showImageOptions) },
                        onAddPdf = { ensureLoginAndPoints("doc_convert", docUploadPicker.pickPdf) },
                        onOpen = { task ->
                            val localPath = task.localWordPath ?: task.localExcelPath
                            if (!localPath.isNullOrBlank()) {
                                component.openLocalOfficeFile(context, localPath)
                            } else {
                                component.downloadDocConvertDefault(context, task)
                            }
                        },
                        onSaveAs = { task, preferWord ->
                            selectedDocForSave = task to preferWord
                            val ext = if (preferWord) "docx" else "xlsx"
                            saveOfficeLauncher.launch("${task.fileName}.$ext")
                        },
                        onDeleteRequest = { task -> pendingDelete = DeleteTarget.DocConvert(task) },
                        onHttpDownload = { task, preferWord ->
                            component.openDocHttpDownload(context, task, preferWord)
                        },
                        onCopy = { task, preferWord ->
                            component.copyDocRemoteUrl(context, task, preferWord)
                        },
                        onRetry = { task -> component.downloadDocConvertDefault(context, task) },
                        onDownloadWord = { task -> component.downloadDocWord(context, task) },
                        onDownloadExcel = { task -> component.downloadDocExcel(context, task) },
                    )

                    DocumentConvertTab.TO_PDF -> LocalDocToPdfBatchPanel(
                        state = localBatchState,
                        onPickFiles = { localWordPicker.launch(LOCAL_DOC_TO_PDF_MIME_TYPES) },
                        onCancel = { component.cancelLocalBatchConvert(context) },
                        onClearResults = component::clearLocalBatchResults,
                        onOpenPdf = { path -> component.openLocalPdf(context, path) },
                        onSharePdf = { path -> component.shareLocalPdf(context, path) },
                    )
                }
            }

            DocumentConvertBottomBar(
                currentTab = selectedTab,
                onSelect = { selectedTab = it },
            )
        }
    }

    LoadingDialog(
        visible = isSubmitting,
        isForSaving = false,
        onCancelLoading = { component.cancelSubmitting(context) },
    ) {
        GlassSurface(
            modifier = Modifier
                .padding(
                    vertical = AppTheme.dimens.spaceNormal,
                    horizontal = AppTheme.dimens.paddingNormal,
                )
                .wrapContentHeight(),
            style = GlassStyle.Regular,
            shape = MaterialTheme.shapes.medium,
        ) {
            Text(
                text = stringResource(R.string.submit_loading),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    DeleteConfirmationDialog(
        visible = pendingDelete != null,
        fileName = pendingDelete?.fileName.orEmpty(),
        onDismiss = { pendingDelete = null },
        onConfirm = {
            when (val target = pendingDelete) {
                is DeleteTarget.Ocr -> component.deleteOcrTask(target.task)
                is DeleteTarget.DocConvert -> component.deleteDocConvertTask(target.task)
                null -> Unit
            }
            pendingDelete = null
        },
    )
}

@Composable
private fun DocumentConvertBottomBar(
    currentTab: DocumentConvertTab,
    onSelect: (DocumentConvertTab) -> Unit,
) {
    val items = listOf(
        BottomNavItem(
            id = DocumentConvertTab.TO_TEXT.name,
            label = stringResource(R.string.doc_hub_tab_to_text),
            icon = Icons.Outlined.LineOcrDocument,
        ),
        BottomNavItem(
            id = DocumentConvertTab.TO_WORD.name,
            label = stringResource(R.string.doc_hub_tab_to_word),
            icon = Icons.Outlined.LineFormatConversion,
        ),
        BottomNavItem(
            id = DocumentConvertTab.TO_PDF.name,
            label = stringResource(R.string.doc_hub_tab_to_pdf),
            icon = Icons.Outlined.LinePdf,
        ),
    )
    BottomNavigationBar(
        items = items,
        selectedItemId = currentTab.name,
        onItemClick = { item ->
            runCatching { DocumentConvertTab.valueOf(item.id) }.getOrNull()?.let(onSelect)
        },
        modifier = Modifier.fillMaxWidth(),
    )
}

private fun copyFileToUri(
    context: android.content.Context,
    sourcePath: String,
    destinationUri: android.net.Uri,
) {
    val sourceFile = File(sourcePath)
    if (!sourceFile.exists()) return
    try {
        context.contentResolver.openOutputStream(destinationUri)?.use { output ->
            sourceFile.inputStream().use { input ->
                input.copyTo(output)
            }
        }
    } catch (_: Throwable) {
        // 忽略导出 IO 异常
    }
}
