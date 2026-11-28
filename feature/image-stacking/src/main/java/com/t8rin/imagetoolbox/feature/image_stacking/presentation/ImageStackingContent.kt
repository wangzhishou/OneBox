/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2024 T8RIN (Malik Mukhametzyanov)
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file has been modified from the original ImageToolbox source.
 *
 * Origin: ImageToolbox derivative, modified
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.t8rin.imagetoolbox.feature.image_stacking.presentation

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.ImagePreviewBox
import com.shifenmiao.common.ui.ImageWorkspace
import com.shifenmiao.common.ui.ImageWorkspaceTab
import com.shifenmiao.common.ui.rememberImageWorkspaceState
import com.shifenmiao.common.ui.rememberImmersiveModeState
import com.shifenmiao.common.ui.rememberSafeImageBitmap
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportCapabilities
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportConfig
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportSummary
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.feature.image_stacking.R as StackingR
import com.t8rin.imagetoolbox.feature.image_stacking.domain.StackImage
import com.t8rin.imagetoolbox.feature.image_stacking.domain.StackingMode
import com.t8rin.imagetoolbox.feature.image_stacking.presentation.components.StackImageItem
import com.t8rin.imagetoolbox.feature.image_stacking.presentation.components.StackingParamsSelector
import com.t8rin.imagetoolbox.feature.image_stacking.presentation.components.StackingStartPreset
import com.t8rin.imagetoolbox.feature.image_stacking.presentation.components.StackingStartScreen
import com.t8rin.imagetoolbox.feature.image_stacking.presentation.screenLogic.ImageStackingComponent
import com.wanbaohe.core.ui.utils.content_pickers.Picker
import com.wanbaohe.core.ui.utils.content_pickers.rememberImagePicker
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.widget.buttons.ShareButton
import com.wanbaohe.core.ui.widget.buttons.ZoomButton
import com.wanbaohe.core.ui.widget.enhanced.EnhancedChip
import com.wanbaohe.core.ui.widget.enhanced.EnhancedLoadingIndicator
import com.wanbaohe.core.ui.widget.export.ImageExportSection
import com.wanbaohe.core.ui.widget.export.ImageExportSheet
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.image.Picture
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.preferences.PreferenceRowSwitch
import com.wanbaohe.core.ui.widget.sheets.ProcessImagesPreferenceSheet
import com.wanbaohe.core.ui.widget.sheets.ZoomModalSheet
import com.wanbaohe.core.ui.widget.utils.AutoContentBasedColors

@Composable
fun ImageStackingContent(
    component: ImageStackingComponent
) {
    val showConfetti: () -> Unit = AppToastHost::showConfetti

    AutoContentBasedColors(component.previewBitmap)

    val workspaceState = rememberImageWorkspaceState(isPanelExpandedInitial = true)
    val immersiveModeState = rememberImmersiveModeState()

    val imagePicker = rememberImagePicker(onSuccess = component::updateUris)
    val addImagesImagePicker = rememberImagePicker(onSuccess = component::addUrisToEnd)

    var selectedStartPreset by rememberSaveable { mutableStateOf(StackingStartPreset.REMOVE_PASSERSBY) }
    var selectedFrameIndex by rememberSaveable { mutableIntStateOf(0) }
    var isComparingOriginal by remember { mutableStateOf(false) }
    var showZoomSheet by rememberSaveable { mutableStateOf(false) }
    var showExportSheet by rememberSaveable { mutableStateOf(false) }
    var saveLocationUri by rememberSaveable { mutableStateOf<String?>(null) }
    var editSheetData by remember { mutableStateOf(listOf<Uri>()) }

    val saveLocationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        saveLocationUri = uri?.toString() ?: saveLocationUri
    }

    val stackImages = component.stackImages
    val hasSelectedImages = stackImages.isNotEmpty()
    val safeSelectedIndex = selectedFrameIndex.coerceIn(0, (stackImages.lastIndex).coerceAtLeast(0))
    val canExport = stackImages.size >= 2 && !component.isSaving

    ZoomModalSheet(
        data = component.previewBitmap,
        visible = showZoomSheet,
        onDismiss = { showZoomSheet = false }
    )

    ProcessImagesPreferenceSheet(
        uris = editSheetData,
        visible = editSheetData.isNotEmpty(),
        onDismiss = { editSheetData = emptyList() },
        onNavigate = component.onNavigate
    )

    val exportConfig = ImageExportConfig(
        format = component.imageInfo.imageFormat,
        quality = component.imageInfo.quality.qualityValue,
    )

    ImageExportSheet(
        visible = showExportSheet,
        config = exportConfig,
        capabilities = ImageExportCapabilities(
            formats = ImageFormat.entries,
            supportsSaveLocation = true,
        ),
        summary = ImageExportSummary(
            itemCount = 1,
            width = component.stackingParams.size?.width ?: component.previewBitmap?.width,
            height = component.stackingParams.size?.height ?: component.previewBitmap?.height,
        ),
        estimateBitmap = component.previewBitmap,
        saveLocation = saveLocationUri?.let {
            Uri.parse(it).lastPathSegment?.substringAfterLast(':')
        },
        onChooseSaveLocation = { saveLocationLauncher.launch(null) },
        onConfigChange = component::updateExportConfig,
        onDismiss = { showExportSheet = false },
        onSave = {
            showExportSheet = false
            component.saveBitmaps(
                oneTimeSaveLocationUri = saveLocationUri,
                onComplete = component::parseSaveResult,
            )
        },
        onShare = {
            showExportSheet = false
            component.shareBitmap(showConfetti)
        },
        saveEnabled = canExport,
        shareEnabled = canExport,
        advancedContent = {
            ImageExportSection(title = stringResource(StackingR.string.stacking_canvas_size)) {
                StackingParamsSelector(
                    value = component.stackingParams,
                    onValueChange = component::updateParams,
                )
            }
        },
    )

    ImageWorkspace(
        title = stringResource(R.string.image_stacking),
        onGoBack = component.onGoBack,
        state = workspaceState,
        immersiveModeState = immersiveModeState,
        hasSelectedImages = hasSelectedImages,
        haveChanges = component.haveChanges,
        isSaving = component.isSaving,
        isImageLoading = false,
        done = component.done,
        left = stackImages.size,
        imageFormat = component.imageInfo.imageFormat,
        picker = Picker.Multiple,
        panelTabHeight = 230.dp,
        onPickImages = component::updateUris,
        onSave = { uri ->
            if (stackImages.size < 2) {
                AppToastHost.showToast(StackingR.string.stacking_need_more_images)
            } else if (uri != null) {
                component.saveBitmaps(
                    oneTimeSaveLocationUri = uri,
                    onComplete = component::parseSaveResult,
                )
            } else {
                showExportSheet = true
            }
        },
        onCancelSaving = component::cancelSaving,
        topBarActions = if (!hasSelectedImages) {
            null
        } else {
            {
                ShareButton(
                    enabled = canExport,
                    onShare = { component.shareBitmap(showConfetti) },
                    onCopy = { component.cacheCurrentImage(Clipboard::copy) },
                    onEdit = { component.cacheCurrentImage { editSheetData = listOf(it) } },
                )
                ZoomButton(
                    onClick = { showZoomSheet = true },
                    visible = component.previewBitmap != null,
                )
            }
        },
        emptyPlaceholder = {
            StackingStartScreen(
                selectedPreset = selectedStartPreset,
                onSelect = { selectedStartPreset = it },
                onStart = { preset ->
                    component.applyStartPreset(preset.mode, preset.autoAlign)
                    imagePicker.pickImage()
                },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 80.dp),
            )
        },
        canvas = { contentPadding ->
            val shownBitmap = if (isComparingOriginal && component.originalBaseBitmap != null) {
                component.originalBaseBitmap
            } else {
                component.previewBitmap
            }
            val safeBitmap = rememberSafeImageBitmap(shownBitmap)

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding)
                    .pointerInput(component.originalBaseBitmap) {
                        detectTapGestures(
                            onTap = { immersiveModeState.toggle() },
                            onPress = {
                                if (component.originalBaseBitmap != null && stackImages.size >= 2) {
                                    isComparingOriginal = true
                                    tryAwaitRelease()
                                    isComparingOriginal = false
                                }
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                ImagePreviewBox(
                    imageBitmap = safeBitmap,
                    isLoading = false,
                    onClick = { immersiveModeState.toggle() },
                    modifier = Modifier.fillMaxSize(),
                )

                if (component.isImageLoading) {
                    EnhancedLoadingIndicator()
                }

                // Hold-to-compare badge or single-image reminder
                if (stackImages.size == 1) {
                    GlassSurface(
                        style = GlassStyle.Medium,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(StackingR.string.stacking_need_more_images),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                            )
                            EnhancedChip(
                                selected = true,
                                onClick = addImagesImagePicker::pickImage,
                                selectedColor = MaterialTheme.colorScheme.primaryContainer,
                                label = { Text(stringResource(R.string.add_image)) },
                            )
                        }
                    }
                } else if (component.originalBaseBitmap != null) {
                    GlassSurface(
                        style = GlassStyle.Thin,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 6.dp),
                    ) {
                        Text(
                            text = if (isComparingOriginal) {
                                stringResource(StackingR.string.stacking_badge_original)
                            } else {
                                stringResource(StackingR.string.stacking_hold_compare)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isComparingOriginal) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            fontWeight = if (isComparingOriginal) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        },
        operationTabs = listOf(
            ImageWorkspaceTab(
                title = stringResource(StackingR.string.stacking_tab_mode),
                icon = Icons.Outlined.Tune,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        StackingMode.entries.forEach { mode ->
                            EnhancedChip(
                                selected = component.stackingParams.mode == mode,
                                onClick = { component.setStackingMode(mode) },
                                selectedColor = MaterialTheme.colorScheme.primaryContainer,
                                label = { Text(stringResource(mode.labelRes())) },
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = component.stackingParams.mode != StackingMode.CUSTOM_LAYERS,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically(),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            PreferenceRowSwitch(
                                title = stringResource(StackingR.string.stacking_auto_align),
                                subtitle = stringResource(StackingR.string.stacking_auto_align_sub),
                                checked = component.stackingParams.autoAlign,
                                onClick = component::toggleAutoAlign,
                                startIcon = Icons.Outlined.AutoFixHigh,
                                modifier = Modifier.fillMaxWidth(),
                                containerColor = Color.Unspecified,
                                shape = ShapeDefaults.extraLarge,
                            )
                            if (component.stackingParams.mode == StackingMode.REMOVE_PASSERSBY && stackImages.size == 2) {
                                Text(
                                    text = stringResource(StackingR.string.stacking_two_frame_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = component.stackingParams.mode == StackingMode.CUSTOM_LAYERS,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            EnhancedChip(
                                selected = false,
                                onClick = component::applyEqualAlphaToAll,
                                selectedColor = MaterialTheme.colorScheme.primaryContainer,
                                label = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.AutoAwesome,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(stringResource(StackingR.string.stacking_equal_opacity))
                                    }
                                },
                            )
                            val activeBlend = stackImages.getOrNull(safeSelectedIndex)?.blendingMode
                            if (activeBlend != null) {
                                EnhancedChip(
                                    selected = false,
                                    onClick = { component.applyBlendingModeToAll(activeBlend) },
                                    selectedColor = MaterialTheme.colorScheme.primaryContainer,
                                    label = {
                                        Text(stringResource(StackingR.string.stacking_apply_blend_all))
                                    },
                                )
                            }
                        }
                    }
                }
            },
            ImageWorkspaceTab(
                title = stringResource(StackingR.string.stacking_tab_images, stackImages.size),
                icon = Icons.Outlined.Collections,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Clean horizontal filmstrip modeled after Watermarking's ImageBatchPanel
                    val thumbSize = 76.dp
                    val thumbShape = ShapeDefaults.large
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        itemsIndexed(stackImages, key = { idx, item -> "${idx}_${item.uri}" }) { index, stackImage ->
                            val isSelected = index == safeSelectedIndex
                            Box(modifier = Modifier.size(thumbSize)) {
                                GlassCard(
                                    onClick = { selectedFrameIndex = index },
                                    modifier = Modifier
                                        .size(thumbSize)
                                        .then(
                                            if (isSelected) {
                                                Modifier.border(
                                                    2.dp,
                                                    MaterialTheme.colorScheme.primary,
                                                    thumbShape,
                                                )
                                            } else {
                                                Modifier
                                            }
                                        ),
                                    shape = thumbShape,
                                ) {
                                    Picture(
                                        model = stackImage.uri,
                                        contentDescription = stringResource(StackingR.string.stacking_frame_label, index + 1),
                                        modifier = Modifier.size(thumbSize),
                                        contentScale = ContentScale.Crop,
                                        shape = thumbShape,
                                        showTransparencyChecker = false,
                                        shimmerEnabled = false,
                                    )
                                }
                                // Accessible 40.dp hit area wrapping compact 24.dp glass remove badge
                                if (stackImages.size > 1) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(40.dp)
                                            .clickable { component.removeImageAt(index) },
                                        contentAlignment = Alignment.TopEnd,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .padding(2.dp)
                                                .size(24.dp)
                                                .glassBackground(
                                                    GlassStyle.Regular,
                                                    ShapeDefaults.circle,
                                                    MaterialTheme.colorScheme.surfaceContainer,
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Close,
                                                contentDescription = stringResource(R.string.remove),
                                                tint = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.size(15.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        item {
                            GlassCard(
                                onClick = addImagesImagePicker::pickImage,
                                modifier = Modifier.size(thumbSize),
                                shape = thumbShape,
                            ) {
                                Box(
                                    modifier = Modifier.size(thumbSize),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Add,
                                        contentDescription = stringResource(R.string.add_image),
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                            }
                        }
                    }

                    // Frame ordering & base-frame controls
                    if (stackImages.size > 1) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (safeSelectedIndex > 0) {
                                EnhancedChip(
                                    selected = false,
                                    onClick = {
                                        component.setAsBaseFrame(safeSelectedIndex)
                                        selectedFrameIndex = 0
                                    },
                                    selectedColor = MaterialTheme.colorScheme.primaryContainer,
                                    label = { Text(stringResource(StackingR.string.stacking_set_base)) },
                                )
                                EnhancedChip(
                                    selected = false,
                                    onClick = {
                                        val target = safeSelectedIndex - 1
                                        component.moveImage(safeSelectedIndex, target)
                                        selectedFrameIndex = target
                                    },
                                    selectedColor = MaterialTheme.colorScheme.primaryContainer,
                                    label = { Text(stringResource(StackingR.string.stacking_move_left)) },
                                )
                            }
                            if (safeSelectedIndex < stackImages.lastIndex) {
                                EnhancedChip(
                                    selected = false,
                                    onClick = {
                                        val target = safeSelectedIndex + 1
                                        component.moveImage(safeSelectedIndex, target)
                                        selectedFrameIndex = target
                                    },
                                    selectedColor = MaterialTheme.colorScheme.primaryContainer,
                                    label = { Text(stringResource(StackingR.string.stacking_move_right)) },
                                )
                            }
                        }
                    }

                    // Only expand per-frame controls for the single selected frame in Custom Layers mode
                    if (component.stackingParams.mode == StackingMode.CUSTOM_LAYERS) {
                        stackImages.getOrNull(safeSelectedIndex)?.let { selectedItem ->
                            StackImageItem(
                                backgroundColor = MaterialTheme.colorScheme.surface,
                                stackImage = selectedItem,
                                index = safeSelectedIndex,
                                onStackImageChange = { updated: StackImage ->
                                    component.updateStackImage(
                                        value = updated,
                                        index = safeSelectedIndex,
                                        onFailure = AppToastHost::showFailureToast
                                    )
                                },
                                isRemoveVisible = stackImages.size > 1,
                                onRemove = { component.removeImageAt(safeSelectedIndex) },
                                shape = ShapeDefaults.large,
                            )
                        }
                    }
                }
            },
        ),
    )
}

private fun StackingMode.labelRes(): Int = when (this) {
    StackingMode.REMOVE_PASSERSBY -> StackingR.string.stacking_mode_remove_passersby
    StackingMode.DENOISE_AVERAGE -> StackingR.string.stacking_mode_denoise
    StackingMode.LIGHT_TRAILS -> StackingR.string.stacking_mode_light_trails
    StackingMode.DARKEN -> StackingR.string.stacking_mode_darken
    StackingMode.CUSTOM_LAYERS -> StackingR.string.stacking_mode_custom
}
