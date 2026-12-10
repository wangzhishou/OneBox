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

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexJustifyContent
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.AddImagePickingDialogWithPicker
import com.shifenmiao.common.ui.rememberAddImagePickerState
import com.shifenmiao.feature.document.ui.UploadValidationResult
import com.shifenmiao.feature.document.ui.bytesToDisplay
import com.shifenmiao.feature.ocr.document.R
import com.shifenmiao.model.ocr.OcrTaskStatus
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.domain.model.MimeType
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.CheckCircle
import com.t8rin.imagetoolbox.core.resources.icons.Delete
import com.t8rin.imagetoolbox.core.resources.icons.Refresh
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDateRange
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHistory
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImage
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePdf
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWarning
import com.t8rin.imagetoolbox.core.utils.appContext
import com.wanbaohe.core.ui.utils.content_pickers.Picker
import com.wanbaohe.core.ui.utils.content_pickers.rememberFilePicker
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.enhanced.EnhancedButton
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.glassBackground
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val taskDateFormatter = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat =
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
}

internal fun formatTaskTimestamp(timestamp: Long): String {
    return taskDateFormatter.get()?.format(Date(timestamp)).orEmpty()
}

internal class DocumentUploadPicker(
    val pickImage: () -> Unit,
    val showImageOptions: () -> Unit,
    val pickPdf: () -> Unit,
)

/**
 * 统一的图片 / PDF 选文件与上传校验器，消除两个云端 Tab 重复的校验与错误提示代码。
 */
@Composable
internal fun rememberDocumentUploadPicker(
    validate: (Context, Uri, Boolean) -> UploadValidationResult,
    onValidated: (uri: Uri, isPdf: Boolean, fileSizeBytes: Long) -> Unit,
): DocumentUploadPicker {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    fun handlePicked(uri: Uri, isPdf: Boolean) {
        scope.launch {
            val validation = withContext(Dispatchers.IO) {
                validate(context, uri, isPdf)
            }
            when (validation) {
                is UploadValidationResult.Ok -> {
                    onValidated(uri, isPdf, validation.fileSizeBytes)
                }

                is UploadValidationResult.TooLarge -> AppToastHost.showToast(
                    appContext.getString(
                        R.string.ocr_upload_file_too_large,
                        bytesToDisplay(validation.maxBytes),
                        bytesToDisplay(validation.actualBytes),
                    )
                )

                is UploadValidationResult.InvalidImageDimensions -> {
                    if (!isPdf) {
                        AppToastHost.showToast(
                            appContext.getString(
                                R.string.ocr_upload_image_invalid_dimensions,
                                validation.width,
                                validation.height,
                                validation.minShortSidePx,
                                validation.maxLongSidePx,
                            )
                        )
                    }
                }

                UploadValidationResult.UnableToReadFileSize -> AppToastHost.showToast(
                    appContext.getString(R.string.ocr_upload_unable_read_file_size)
                )

                UploadValidationResult.UnableToReadImageDimensions -> AppToastHost.showToast(
                    appContext.getString(R.string.ocr_upload_unable_read_image_dimensions)
                )
            }
        }
    }

    val pdfPicker = rememberFilePicker(
        mimeType = MimeType.Pdf,
        onSuccess = { uri: Uri -> handlePicked(uri, isPdf = true) },
    )

    val onImagesPicked: (List<Uri>) -> Unit = { uris ->
        uris.firstOrNull()?.let { uri -> handlePicked(uri, isPdf = false) }
    }

    val addImageState = rememberAddImagePickerState(
        picker = Picker.Single,
        onImagesPicked = onImagesPicked,
    )

    AddImagePickingDialogWithPicker(
        visible = addImageState.showDialog,
        onDismiss = addImageState.onDismissDialog,
        picker = Picker.Single,
        onImagesPicked = onImagesPicked,
    )

    return remember(addImageState, pdfPicker) {
        DocumentUploadPicker(
            pickImage = addImageState.pickImage,
            showImageOptions = addImageState.onShowDialog,
            pickPdf = { pdfPicker.pickFile() },
        )
    }
}

/**
 * 云端任务卡片通用骨架：封装状态色、头部图标与文件大小、标题与任务 ID、轮询倒计时与错误提示。
 */
@Composable
internal fun DocumentTaskCardShell(
    headerIcon: ImageVector,
    status: String,
    fileName: String,
    taskId: String,
    fileSizeBytes: Long,
    createdAt: Long,
    pollInSeconds: Int?,
    errorMsg: String?,
    isGridMode: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    extraMetadata: @Composable ColumnScope.() -> Unit = {},
    actions: @Composable () -> Unit,
) {
    val containerColor = when (status) {
        OcrTaskStatus.SUCCESS.value -> MaterialTheme.colorScheme.primaryContainer
        OcrTaskStatus.FAILED.value -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val contentColor = when (status) {
        OcrTaskStatus.SUCCESS.value -> MaterialTheme.colorScheme.onPrimaryContainer
        OcrTaskStatus.FAILED.value -> MaterialTheme.colorScheme.onErrorContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    GlassCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(AppTheme.dimens.spaceLarge),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = headerIcon,
                        contentDescription = null,
                        modifier = Modifier.size(if (isGridMode) 20.dp else 28.dp),
                    )
                    if (fileSizeBytes > 0) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = bytesToDisplay(fileSizeBytes),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                StatusChip(status = status, isGridMode = isGridMode)
            }

            Spacer(modifier = Modifier.weight(1f))

            Column(
                modifier = Modifier.padding(vertical = AppTheme.dimens.spaceSmall),
                verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.spaceSmall),
            ) {
                Text(
                    text = fileName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.task_id_prefix, taskId),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                extraMetadata()
            }

            Spacer(modifier = Modifier.weight(1f))
            Spacer(modifier = Modifier.height(AppTheme.dimens.spaceSmall))

            FlexBox(
                modifier = Modifier.fillMaxWidth(),
                config = {
                    wrap(FlexWrap.Wrap)
                    justifyContent(FlexJustifyContent.SpaceBetween)
                },
            ) {
                TaskMetaInfo(
                    createdAt = createdAt,
                    pollInSeconds = pollInSeconds,
                    status = status,
                    errorMsg = errorMsg,
                )
                actions()
            }
        }
    }
}

@Composable
private fun TaskMetaInfo(
    createdAt: Long,
    pollInSeconds: Int?,
    status: String,
    errorMsg: String?,
) {
    val formattedDate = remember(createdAt) { formatTaskTimestamp(createdAt) }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Outlined.LineDateRange,
                contentDescription = null,
                modifier = Modifier.size(AppTheme.dimens.iconSmallSize),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.width(AppTheme.dimens.spaceExtraSmall))
            Text(
                text = formattedDate,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (pollInSeconds != null) {
            Spacer(modifier = Modifier.height(AppTheme.dimens.spaceSmall))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.LineHistory,
                    contentDescription = null,
                    modifier = Modifier.size(AppTheme.dimens.iconSmallSize),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.width(AppTheme.dimens.spaceExtraSmall))
                Text(
                    text = stringResource(R.string.next_poll_in_seconds, pollInSeconds),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (!errorMsg.isNullOrEmpty() && status != OcrTaskStatus.SUCCESS.value) {
            Spacer(modifier = Modifier.height(AppTheme.dimens.spaceSmall))
            GlassSurface(
                modifier = Modifier.padding(vertical = AppTheme.dimens.spaceSmall),
                style = GlassStyle.Thin,
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.errorContainer,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineWarning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(AppTheme.dimens.iconSmallSize),
                    )
                    Spacer(modifier = Modifier.width(AppTheme.dimens.spaceSmall))
                    Text(
                        text = errorMsg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
internal fun AddTaskCard(
    isGridMode: Boolean,
    onImageClick: () -> Unit,
    onImageLongClick: () -> Unit,
    onPdfClick: () -> Unit,
    tipsText: String,
    descriptionText: String,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    val buttonSize = if (isGridMode) 60.dp else 80.dp
    val iconSize = if (isGridMode) 16.dp else 32.dp
    val shape = MaterialTheme.shapes.medium
    GlassCard(
        modifier = Modifier
            .heightIn(min = 220.dp, max = 280.dp)
            .fillMaxWidth(),
        shape = shape,
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .verticalScroll(state = rememberScrollState())
                .padding(16.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Spacer(modifier = Modifier.height(16.dp))
            FlexBox(
                config = {
                    wrap(FlexWrap.Wrap)
                    justifyContent(FlexJustifyContent.SpaceBetween)
                },
            ) {
                Box(
                    modifier = Modifier.flex {
                        grow(1f)
                        basis(0f)
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(buttonSize)
                            .glassBackground(
                                style = GlassStyle.Thin,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = shape,
                            )
                            .clip(shape)
                            .combinedClickable(
                                onClick = onImageClick,
                                onLongClick = onImageLongClick,
                            )
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LineImage,
                                contentDescription = stringResource(R.string.image),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(iconSize),
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.image),
                                style = if (isGridMode) {
                                    MaterialTheme.typography.titleSmall
                                } else {
                                    MaterialTheme.typography.titleMedium
                                },
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.flex {
                        grow(1f)
                        basis(0f)
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .size(buttonSize)
                            .glassBackground(
                                style = GlassStyle.Thin,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = shape,
                            )
                            .clip(shape)
                            .clickable(onClick = onPdfClick),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LinePdf,
                            contentDescription = stringResource(R.string.pdf),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(iconSize),
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.pdf),
                            style = if (isGridMode) {
                                MaterialTheme.typography.titleSmall
                            } else {
                                MaterialTheme.typography.titleMedium
                            },
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = tipsText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = descriptionText,
                style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.outline,
            )
            content()
        }
    }
}

@Composable
internal fun EmptyStateView() {
    Spacer(modifier = Modifier.height(16.dp))
    Text(
        text = stringResource(R.string.empty_state_title),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
internal fun StatusChip(status: String, isGridMode: Boolean) {
    val containerColor = when (status) {
        OcrTaskStatus.SUCCESS.value -> MaterialTheme.colorScheme.secondaryContainer
        OcrTaskStatus.FAILED.value -> MaterialTheme.colorScheme.errorContainer
        OcrTaskStatus.PROCESSING.value -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val contentColor = when (status) {
        OcrTaskStatus.SUCCESS.value -> MaterialTheme.colorScheme.onSecondaryContainer
        OcrTaskStatus.FAILED.value -> MaterialTheme.colorScheme.onErrorContainer
        OcrTaskStatus.PROCESSING.value -> MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val icon = when (status) {
        OcrTaskStatus.SUCCESS.value -> Icons.Outlined.CheckCircle
        OcrTaskStatus.FAILED.value -> Icons.Outlined.LineWarning
        OcrTaskStatus.PROCESSING.value -> Icons.Outlined.Refresh
        else -> Icons.Outlined.LineHistory
    }
    val label = when (status) {
        OcrTaskStatus.SUCCESS.value -> stringResource(R.string.status_success)
        OcrTaskStatus.FAILED.value -> stringResource(R.string.status_failed)
        OcrTaskStatus.PROCESSING.value -> stringResource(R.string.status_processing)
        else -> stringResource(R.string.status_pending)
    }

    AssistChip(
        modifier = Modifier.height(if (isGridMode) 24.dp else 32.dp),
        onClick = {},
        label = { Text(label) },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = contentColor,
            )
        },
        colors = AssistChipDefaults.assistChipColors(
            containerColor = containerColor,
            labelColor = contentColor,
        ),
        border = null,
        shape = MaterialTheme.shapes.medium,
    )
}

@Composable
internal fun DeleteConfirmationDialog(
    visible: Boolean,
    fileName: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    EnhancedAlertDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Outlined.Delete,
                contentDescription = null,
            )
        },
        title = { Text(stringResource(R.string.delete_task)) },
        text = {
            Text(
                text = stringResource(R.string.delete_task_confirmation, fileName),
                textAlign = TextAlign.Center,
            )
        },
        confirmButton = {
            EnhancedButton(
                onClick = onConfirm,
                containerColor = MaterialTheme.colorScheme.errorContainer,
            ) {
                Text(stringResource(R.string.delete))
            }
        },
        dismissButton = {
            EnhancedButton(
                onClick = onDismiss,
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
            ) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}
