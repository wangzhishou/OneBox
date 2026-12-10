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

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.database.docconvert.entity.DocConvertTaskEntity
import com.shifenmiao.feature.document.domain.nextPollInSeconds
import com.shifenmiao.feature.ocr.document.R
import com.shifenmiao.model.ocr.OcrTaskStatus
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.Delete
import com.t8rin.imagetoolbox.core.resources.icons.Refresh
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDownload
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLink
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVisibility
import com.wanbaohe.core.ui.utils.helper.isPortraitOrientationAsState
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem

/**
 * 云端文档版面还原（Word / Excel）任务列表面板。
 */
@Composable
internal fun DocConvertTaskListTab(
    tasks: List<DocConvertTaskEntity>,
    isGridMode: Boolean,
    nowMillis: Long,
    downloadingTaskIds: Set<String>,
    onAddImage: () -> Unit,
    onAddImageOptions: () -> Unit,
    onAddPdf: () -> Unit,
    onOpen: (DocConvertTaskEntity) -> Unit,
    onSaveAs: (DocConvertTaskEntity, Boolean) -> Unit,
    onDeleteRequest: (DocConvertTaskEntity) -> Unit,
    onHttpDownload: (DocConvertTaskEntity, Boolean) -> Unit,
    onCopy: (DocConvertTaskEntity, Boolean) -> Unit,
    onRetry: (DocConvertTaskEntity) -> Unit,
    onDownloadWord: (DocConvertTaskEntity) -> Unit,
    onDownloadExcel: (DocConvertTaskEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isPortrait by isPortraitOrientationAsState()
    val columns = if (isGridMode && isPortrait) {
        GridCells.Fixed(2)
    } else {
        GridCells.Adaptive(280.dp)
    }

    LazyVerticalGrid(
        columns = columns,
        modifier = modifier
            .fillMaxSize()
            .animateContentSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = 16.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "doc_convert_add_card", contentType = "add_card") {
            AddTaskCard(
                onImageClick = onAddImage,
                onImageLongClick = onAddImageOptions,
                onPdfClick = onAddPdf,
                isGridMode = isGridMode,
                tipsText = stringResource(R.string.picker_tips),
                descriptionText = stringResource(R.string.doc_convert_empty_description),
            ) {
                if (tasks.isEmpty()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    EmptyStateView()
                }
            }
        }
        items(
            items = tasks,
            key = { it.taskId },
            contentType = { "doc_convert_task" },
        ) { task ->
            DocConvertTaskItem(
                modifier = Modifier
                    .heightIn(min = 220.dp, max = 280.dp)
                    .animateItem(
                        fadeInSpec = spring(dampingRatio = 0.8f, stiffness = 380f),
                        placementSpec = spring(dampingRatio = 0.8f, stiffness = 380f),
                        fadeOutSpec = spring(dampingRatio = 0.8f, stiffness = 380f),
                    ),
                isGridMode = isGridMode,
                task = task,
                nowMillis = nowMillis,
                isDownloading = downloadingTaskIds.contains(task.taskId),
                onOpen = { onOpen(task) },
                onSaveAs = { preferWord -> onSaveAs(task, preferWord) },
                onDelete = { onDeleteRequest(task) },
                onHttpDownload = { preferWord -> onHttpDownload(task, preferWord) },
                onCopy = { preferWord -> onCopy(task, preferWord) },
                onRetry = { onRetry(task) },
                onDownloadWord = { onDownloadWord(task) },
                onDownloadExcel = { onDownloadExcel(task) },
            )
        }
    }
}

@Composable
private fun DocConvertTaskItem(
    isGridMode: Boolean,
    task: DocConvertTaskEntity,
    nowMillis: Long,
    isDownloading: Boolean,
    onOpen: () -> Unit,
    onSaveAs: (Boolean) -> Unit,
    onDelete: () -> Unit,
    onHttpDownload: (Boolean) -> Unit,
    onCopy: (Boolean) -> Unit,
    onRetry: () -> Unit,
    onDownloadWord: () -> Unit,
    onDownloadExcel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pollInSeconds = if (
        task.status == OcrTaskStatus.PENDING.value || task.status == OcrTaskStatus.PROCESSING.value
    ) {
        nextPollInSeconds(task.updatedAt, nowMillis)
    } else {
        null
    }

    DocumentTaskCardShell(
        headerIcon = Icons.Outlined.LineDownload,
        status = task.status,
        fileName = task.fileName,
        taskId = task.taskId,
        fileSizeBytes = task.fileSizeBytes,
        createdAt = task.createdAt,
        pollInSeconds = pollInSeconds,
        errorMsg = task.errorMsg,
        isGridMode = isGridMode,
        onClick = onOpen,
        modifier = modifier,
        extraMetadata = {
            if (task.status == OcrTaskStatus.SUCCESS.value) {
                val wordLabel = stringResource(R.string.doc_convert_word)
                val excelLabel = stringResource(R.string.doc_convert_excel)
                val types = buildList {
                    if (!task.wordUrl.isNullOrBlank()) add(wordLabel)
                    if (!task.excelUrl.isNullOrBlank()) add(excelLabel)
                    if (isEmpty()) {
                        if (!task.localWordPath.isNullOrBlank()) add(wordLabel)
                        if (!task.localExcelPath.isNullOrBlank()) add(excelLabel)
                    }
                }.joinToString(" / ")
                if (types.isNotBlank()) {
                    Text(
                        text = stringResource(R.string.doc_convert_file_type, types),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
    ) {
        val actionSize = if (isGridMode) 24.dp else 36.dp
        val hasWord = !task.wordUrl.isNullOrBlank()
        val hasExcel = !task.excelUrl.isNullOrBlank()
        val wordDownloaded = !task.localWordPath.isNullOrBlank()
        val excelDownloaded = !task.localExcelPath.isNullOrBlank()
        val anyDownloaded = wordDownloaded || excelDownloaded
        val primaryIsWord = when {
            wordDownloaded -> true
            excelDownloaded -> false
            hasWord -> true
            else -> false
        }

        Row(
            modifier = Modifier
                .padding(top = 16.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (task.status == OcrTaskStatus.SUCCESS.value) {
                if (anyDownloaded) {
                    IconButton(
                        modifier = Modifier.size(actionSize),
                        onClick = { onHttpDownload(primaryIsWord) },
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineDownload,
                            contentDescription = stringResource(com.t8rin.imagetoolbox.core.resources.R.string.download),
                        )
                    }
                    IconButton(
                        modifier = Modifier.size(actionSize),
                        onClick = { onSaveAs(primaryIsWord) },
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineSave,
                            contentDescription = stringResource(R.string.save_as),
                        )
                    }
                    IconButton(modifier = Modifier.size(actionSize), onClick = onOpen) {
                        Icon(
                            imageVector = Icons.Outlined.LineVisibility,
                            contentDescription = stringResource(R.string.preview_markdown),
                        )
                    }

                    if (hasWord && hasExcel) {
                        val otherIsWord = !primaryIsWord
                        val otherDownloaded = if (otherIsWord) wordDownloaded else excelDownloaded
                        if (!otherDownloaded) {
                            AssistChip(
                                shape = OneBoxDesignSystem.chipShape,
                                onClick = if (otherIsWord) onDownloadWord else onDownloadExcel,
                                enabled = !isDownloading,
                                label = {
                                    Text(
                                        if (otherIsWord) {
                                            stringResource(R.string.doc_convert_word)
                                        } else {
                                            stringResource(R.string.doc_convert_excel)
                                        }
                                    )
                                },
                            )
                        }
                    }
                } else {
                    AssistChip(
                        border = null,
                        onClick = onOpen,
                        shape = MaterialTheme.shapes.medium,
                        enabled = !isDownloading,
                        colors = AppTheme.colors.assistChipColors(),
                        label = {
                            Text(
                                if (isDownloading) {
                                    stringResource(R.string.ocr_downloading)
                                } else {
                                    stringResource(R.string.ocr_download_to_local)
                                }
                            )
                        },
                    )
                    if (hasWord && hasExcel) {
                        AssistChip(
                            shape = OneBoxDesignSystem.chipShape,
                            onClick = if (primaryIsWord) onDownloadExcel else onDownloadWord,
                            enabled = !isDownloading,
                            label = {
                                Text(
                                    if (primaryIsWord) {
                                        stringResource(R.string.doc_convert_excel)
                                    } else {
                                        stringResource(R.string.doc_convert_word)
                                    }
                                )
                            },
                        )
                    }
                    IconButton(
                        modifier = Modifier.size(actionSize),
                        onClick = { onCopy(primaryIsWord) },
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineLink,
                            contentDescription = stringResource(R.string.copy),
                        )
                    }
                }
            } else if (task.status == OcrTaskStatus.FAILED.value) {
                IconButton(modifier = Modifier.size(actionSize), onClick = onRetry) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = stringResource(R.string.retry),
                    )
                }
            }

            IconButton(modifier = Modifier.size(actionSize), onClick = onDelete) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = stringResource(R.string.delete),
                )
            }
        }
    }
}
