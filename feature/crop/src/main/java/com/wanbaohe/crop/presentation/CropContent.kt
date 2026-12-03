/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2024 T8RIN (Malik Mukhametzyanov)
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: ImageToolbox derivative, modified
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package com.wanbaohe.crop.presentation

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.BaseScreen
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportCapabilities
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportMetadataPolicy
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportSummary
import com.t8rin.imagetoolbox.core.domain.image.export.imageExportConfigOf
import com.t8rin.imagetoolbox.core.domain.image.export.toQuality
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.image.model.alphaContainedEntries
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.AddPhotoAlt
import com.t8rin.imagetoolbox.core.resources.icons.ImageReset
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTune
import com.wanbaohe.core.crop.model.CropMaskSpec
import com.wanbaohe.core.crop.ui.CropEditorExtraTab
import com.wanbaohe.core.crop.ui.CropPanelButton
import com.wanbaohe.core.crop.ui.UnifiedCropEditor
import com.wanbaohe.core.ui.utils.content_pickers.Picker
import com.wanbaohe.core.ui.utils.content_pickers.rememberImagePicker
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.widget.buttons.ShareButton
import com.wanbaohe.core.ui.widget.dialogs.ExitWithoutSavingDialog
import com.wanbaohe.core.ui.widget.dialogs.LoadingDialog
import com.wanbaohe.core.ui.widget.dialogs.OneTimeImagePickingDialog
import com.wanbaohe.core.ui.widget.dialogs.ResetDialog
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.export.ImageExportSheet
import com.wanbaohe.core.ui.widget.export.rememberExportSaveLocationState
import com.wanbaohe.core.ui.widget.image.AutoFilePicker
import com.wanbaohe.core.ui.widget.image.ImageNotPickedWidget
import com.wanbaohe.core.ui.widget.sheets.ProcessImagesPreferenceSheet
import com.wanbaohe.core.ui.widget.utils.AutoContentBasedColors
import com.wanbaohe.crop.presentation.screenLogic.CropComponent

@Composable
fun CropContent(component: CropComponent) {
    val imagePicker = rememberImagePicker { uri: Uri ->
        component.setUri(uri = uri, onFailure = AppToastHost::showFailureToast)
    }
    AutoFilePicker(onAutoPick = imagePicker::pickImage, isPickedAlready = component.initialUri != null)
    AutoContentBasedColors(component.bitmap)

    var showExitDialog by rememberSaveable { mutableStateOf(false) }
    var showResetDialog by rememberSaveable { mutableStateOf(false) }
    var showExportSheet by rememberSaveable { mutableStateOf(false) }
    var showImagePickingDialog by rememberSaveable { mutableStateOf(false) }
    var alphaMaskSelected by remember { mutableStateOf(false) }
    var editSheetData by remember { mutableStateOf(listOf<Uri>()) }
    val saveLocation = rememberExportSaveLocationState()
    val source = component.bitmap
    val onBack = {
        if (component.isBitmapChanged) showExitDialog = true else component.onGoBack()
    }

    if (source == null) {
        BaseScreen(title = stringResource(R.string.crop), onGoBack = component.onGoBack) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                if (!component.isImageLoading) {
                    ImageNotPickedWidget(onPickImage = imagePicker::pickImage)
                }
            }
        }
    } else {
        UnifiedCropEditor(
            bitmap = source,
            previewBitmap = component.previewBitmap ?: source,
            imageCropService = component.imageCropService,
            onCancel = onBack,
            onConfirmBitmap = component::updateBitmap,
            onSessionSpecChange = { alphaMaskSelected = it.mask != CropMaskSpec.Rect },
            topBarActions = {
                ShareButton(
                    enabled = true,
                    onShare = { component.shareBitmap(AppToastHost::showConfetti) },
                    onEdit = {
                        component.cacheCurrentImage { uri -> editSheetData = listOf(uri) }
                    },
                    onCopy = { component.cacheCurrentImage(Clipboard::copy) },
                )
            },
            bottomTrailingAction = {
                EnhancedIconButton(
                    onClick = { showExportSheet = true },
                    enabled = component.isBitmapChanged,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineSave,
                        contentDescription = stringResource(R.string.save),
                    )
                }
            },
            extraTabs = listOf(
                CropEditorExtraTab(
                    id = "properties",
                    label = stringResource(R.string.properties),
                    icon = Icons.Outlined.LineTune,
                ) {
                    CropPropertiesPanel(
                        onPickImage = imagePicker::pickImage,
                        onPickImageLong = { showImagePickingDialog = true },
                        onReset = { showResetDialog = true },
                        resetEnabled = component.isBitmapChanged,
                    )
                },
            ),
        )
    }

    val exportConfig = imageExportConfigOf(
        format = component.imageFormat,
        quality = component.quality,
        keepExif = component.keepExif,
    )
    ImageExportSheet(
        visible = showExportSheet,
        config = exportConfig,
        capabilities = ImageExportCapabilities(
            formats = if (alphaMaskSelected) ImageFormat.alphaContainedEntries else ImageFormat.entries,
            supportsSaveLocation = true,
            metadataPolicies = listOf(
                ImageExportMetadataPolicy.RemoveAll,
                ImageExportMetadataPolicy.KeepAll,
            ),
            respectOverwriteLock = true,
        ),
        summary = ImageExportSummary(
            itemCount = 1,
            width = source?.width,
            height = source?.height,
        ),
        estimateBitmap = component.previewBitmap ?: source,
        saveLocation = saveLocation.displayName,
        onChooseSaveLocation = saveLocation.choose,
        onConfigChange = { updated ->
            if (updated.format != component.imageFormat) {
                component.setImageFormat(updated.format)
            }
            val nextQuality = updated.toQuality()
            if (nextQuality != component.quality) {
                component.setQuality(nextQuality)
            }
            val keepExif = updated.metadataPolicy == ImageExportMetadataPolicy.KeepAll
            if (keepExif != component.keepExif) {
                component.setKeepExif(keepExif)
            }
        },
        onDismiss = { showExportSheet = false },
        onSave = {
            showExportSheet = false
            component.saveBitmap(
                oneTimeSaveLocationUri = saveLocation.uri,
                onComplete = component::parseSaveResult,
            )
        },
        onShare = {
            showExportSheet = false
            component.shareBitmap(AppToastHost::showConfetti)
        },
        saveEnabled = !component.isSaving,
        shareEnabled = !component.isSaving,
    )

    ProcessImagesPreferenceSheet(
        uris = editSheetData,
        visible = editSheetData.isNotEmpty(),
        onDismiss = { editSheetData = emptyList() },
        onNavigate = component.onNavigate,
    )
    ResetDialog(
        visible = showResetDialog,
        onDismiss = { showResetDialog = false },
        onReset = component::resetBitmap,
    )
    ExitWithoutSavingDialog(
        onExit = component.onGoBack,
        onDismiss = { showExitDialog = false },
        visible = showExitDialog,
    )
    OneTimeImagePickingDialog(
        onDismiss = { showImagePickingDialog = false },
        picker = Picker.Single,
        imagePicker = imagePicker,
        visible = showImagePickingDialog,
    )
    LoadingDialog(
        visible = component.isSaving || component.isImageLoading,
        onCancelLoading = component::cancelSaving,
        canCancel = component.isSaving,
    )
}

@Composable
private fun CropPropertiesPanel(
    onPickImage: () -> Unit,
    onPickImageLong: () -> Unit,
    onReset: () -> Unit,
    resetEnabled: Boolean,
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item(key = "pick", contentType = "property_action") {
            CropPanelButton(
                icon = Icons.Rounded.AddPhotoAlt,
                label = stringResource(R.string.add_image),
                onLongClick = onPickImageLong,
                onClick = onPickImage,
            )
        }
        item(key = "reset", contentType = "property_action") {
            if (resetEnabled) {
                CropPanelButton(
                    icon = Icons.Rounded.ImageReset,
                    label = stringResource(R.string.reset_image),
                    onClick = onReset,
                )
            }
        }
    }
}
