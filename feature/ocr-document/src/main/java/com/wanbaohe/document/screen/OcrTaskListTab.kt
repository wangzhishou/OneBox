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
import androidx.compose.ui.unit.dp
import com.shifenmiao.database.ocr.entity.PaddleOcrTaskEntity
import com.shifenmiao.feature.document.domain.nextPollInSeconds
import com.shifenmiao.feature.document.util.DocumentConstants
import com.shifenmiao.feature.ocr.document.R
import com.shifenmiao.model.ocr.OcrTaskStatus
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.ContentCopy
import com.t8rin.imagetoolbox.core.resources.icons.Delete
import com.t8rin.imagetoolbox.core.resources.icons.Refresh
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDescription
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDownload
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVisibility
import com.wanbaohe.core.ui.utils.helper.isPortraitOrientationAsState

/**
 * 云端 OCR 转文本（Markdown）任务列表面板。
 */
@Composable
internal fun OcrTaskListTab(
    tasks: List<PaddleOcrTaskEntity>,
    isGridMode: Boolean,
    nowMillis: Long,
    downloadingTaskIds: Set<String>,
    onAddImage: () -> Unit,
    onAddImageOptions: () -> Unit,
    onAddPdf: () -> Unit,
    onOpen: (PaddleOcrTaskEntity) -> Unit,
    onSaveAs: (PaddleOcrTaskEntity) -> Unit,
    onDeleteRequest: (PaddleOcrTaskEntity) -> Unit,
    onHttpDownload: (PaddleOcrTaskEntity) -> Unit,
    onCopy: (PaddleOcrTaskEntity) -> Unit,
    onRetry: (PaddleOcrTaskEntity) -> Unit,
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
            start = AppTheme.dimens.spaceLarge,
            end = AppTheme.dimens.spaceLarge,
            top = AppTheme.dimens.spaceSmall,
            bottom = AppTheme.dimens.spaceLarge,
        ),
        horizontalArrangement = Arrangement.spacedBy(AppTheme.dimens.spaceLarge),
        verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.spaceLarge),
    ) {
        item(key = "ocr_add_card", contentType = "add_card") {
            AddTaskCard(
                onImageClick = onAddImage,
                onImageLongClick = onAddImageOptions,
                onPdfClick = onAddPdf,
                isGridMode = isGridMode,
                tipsText = stringResource(R.string.picker_tips),
                descriptionText = stringResource(R.string.empty_state_description2),
            ) {
                if (tasks.isEmpty()) {
                    Spacer(modifier = Modifier.height(AppTheme.dimens.spaceLarge))
                    EmptyStateView()
                }
            }
        }
        items(
            items = tasks,
            key = { it.taskId },
            contentType = { "ocr_task" },
        ) { task ->
            OcrTaskItem(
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
                onSaveAs = { onSaveAs(task) },
                onDelete = { onDeleteRequest(task) },
                onHttpDownload = { onHttpDownload(task) },
                onCopy = { onCopy(task) },
                onRetry = { onRetry(task) },
            )
        }
    }
}

@Composable
private fun OcrTaskItem(
    isGridMode: Boolean,
    task: PaddleOcrTaskEntity,
    nowMillis: Long,
    isDownloading: Boolean,
    onOpen: () -> Unit,
    onSaveAs: () -> Unit,
    onDelete: () -> Unit,
    onHttpDownload: () -> Unit,
    onCopy: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pollInSeconds = if (
        task.status == OcrTaskStatus.PENDING.value || task.status == OcrTaskStatus.PROCESSING.value
    ) {
        nextPollInSeconds(task.updatedAt, nowMillis)
    } else {
        null
    }
    val showCopyRemoteUrl = task.status == OcrTaskStatus.SUCCESS.value &&
        !task.markdownUrl.isNullOrBlank() &&
        nowMillis - task.createdAt <= DocumentConstants.REMOTE_MARKDOWN_URL_TTL_MS

    DocumentTaskCardShell(
        headerIcon = Icons.Outlined.LineDescription,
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
    ) {
        val actionSize = if (isGridMode) 24.dp else 36.dp
        Row(
            modifier = Modifier
                .padding(top = AppTheme.dimens.spaceLarge)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AppTheme.dimens.spaceSmall, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (task.status == OcrTaskStatus.SUCCESS.value) {
                if (!task.localPath.isNullOrBlank()) {
                    IconButton(modifier = Modifier.size(actionSize), onClick = onHttpDownload) {
                        Icon(
                            imageVector = Icons.Outlined.LineDownload,
                            contentDescription = stringResource(com.t8rin.imagetoolbox.core.resources.R.string.download),
                        )
                    }
                    IconButton(modifier = Modifier.size(actionSize), onClick = onSaveAs) {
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
                } else {
                    AssistChip(
                        border = null,
                        onClick = onOpen,
                        enabled = !isDownloading,
                        shape = MaterialTheme.shapes.medium,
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
                    if (showCopyRemoteUrl) {
                        IconButton(modifier = Modifier.size(actionSize), onClick = onCopy) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = stringResource(R.string.copy),
                            )
                        }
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
