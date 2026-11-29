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
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.DisposableEffect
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
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.ImagePreviewBox
import com.shifenmiao.common.ui.rememberImmersiveModeState
import com.shifenmiao.common.ui.rememberSafeImageBitmap
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportCapabilities
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportConfig
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportSummary
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCompare
import com.t8rin.imagetoolbox.feature.image_stacking.R as StackingR
import com.t8rin.imagetoolbox.feature.image_stacking.domain.StackImage
import com.t8rin.imagetoolbox.feature.image_stacking.domain.StackingMode
import com.t8rin.imagetoolbox.feature.image_stacking.presentation.components.StackImageItem
import com.t8rin.imagetoolbox.feature.image_stacking.presentation.components.StackingParamsSelector
import com.t8rin.imagetoolbox.feature.image_stacking.presentation.components.StackingStartPreset
import com.t8rin.imagetoolbox.feature.image_stacking.presentation.components.StackingStartScreen
import com.t8rin.imagetoolbox.feature.image_stacking.presentation.screenLogic.ImageStackingComponent
import com.wanbaohe.base.ui.button.ConfirmButton
import com.wanbaohe.core.ui.utils.content_pickers.Picker
import com.wanbaohe.core.ui.utils.content_pickers.rememberImagePicker
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.widget.buttons.ShareButton
import com.wanbaohe.core.ui.widget.buttons.ZoomButton
import com.wanbaohe.core.ui.widget.dialogs.ExitWithoutSavingDialog
import com.wanbaohe.core.ui.widget.dialogs.LoadingDialog
import com.wanbaohe.core.ui.widget.editor.GlassEditorBottomChrome
import com.wanbaohe.core.ui.widget.editor.GlassEditorTab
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
import com.wanbaohe.core.ui.widget.sheets.ProcessImagesPreferenceSheet
import com.wanbaohe.core.ui.widget.sheets.ZoomModalSheet
import com.wanbaohe.core.ui.widget.utils.AutoContentBasedColors
import kotlinx.coroutines.withTimeoutOrNull

private const val TAB_MODE = "mode"
private const val TAB_IMAGES = "images"

@Composable
fun ImageStackingContent(
    component: ImageStackingComponent
) {
    val showConfetti: () -> Unit = AppToastHost::showConfetti

    AutoContentBasedColors(component.previewBitmap)

    val immersiveModeState = rememberImmersiveModeState()

    val imagePicker = rememberImagePicker(picker = Picker.Multiple, onSuccess = component::updateUris)
    val addImagesImagePicker = rememberImagePicker(picker = Picker.Multiple, onSuccess = component::addUrisToEnd)

    var selectedStartPreset by rememberSaveable { mutableStateOf(StackingStartPreset.REMOVE_PASSERSBY) }
    var activeBottomTab by rememberSaveable { mutableStateOf<String?>(TAB_MODE) }
    var selectedFrameIndex by rememberSaveable { mutableIntStateOf(0) }
    var isComparingOriginal by remember { mutableStateOf(false) }
    var showZoomSheet by rememberSaveable { mutableStateOf(false) }
    var showExportSheet by rememberSaveable { mutableStateOf(false) }
    var showExitDialog by rememberSaveable { mutableStateOf(false) }
    var saveLocationUri by rememberSaveable { mutableStateOf<String?>(null) }
    var editSheetData by remember { mutableStateOf(listOf<Uri>()) }

    DisposableEffect(Unit) {
        onDispose { isComparingOriginal = false }
    }

    val saveLocationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        saveLocationUri = uri?.toString() ?: saveLocationUri
    }

    val stackImages = component.stackImages
    val hasSelectedImages = stackImages.isNotEmpty()
    val safeSelectedIndex = selectedFrameIndex.coerceIn(0, (stackImages.lastIndex).coerceAtLeast(0))
    val canExport = stackImages.size >= 2 && !component.isSaving

    val onBack: () -> Unit = {
        if (hasSelectedImages && component.haveChanges) {
            showExitDialog = true
        } else {
            component.onGoBack()
        }
    }

    ExitWithoutSavingDialog(
        onExit = component.onGoBack,
        onDismiss = { showExitDialog = false },
        visible = showExitDialog,
    )

    LoadingDialog(
        visible = component.isSaving,
        done = component.done,
        left = stackImages.size,
        onCancelLoading = component::cancelSaving,
    )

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
            width = component.stackingParams.size?.width
                ?: component.baseOriginalSize?.width
                ?: component.previewBitmap?.width,
            height = component.stackingParams.size?.height
                ?: component.baseOriginalSize?.height
                ?: component.previewBitmap?.height,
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

    val bottomTabs = listOf(
        GlassEditorTab(
            id = TAB_MODE,
            label = stringResource(StackingR.string.stacking_tab_mode),
            icon = Icons.Outlined.Tune,
        ),
        GlassEditorTab(
            id = TAB_IMAGES,
            label = stringResource(StackingR.string.stacking_tab_images, stackImages.size),
            icon = Icons.Outlined.Collections,
        ),
    )

    BaseScreen(
        title = { Text(stringResource(R.string.image_stacking)) },
        onGoBack = onBack,
        backgroundImage = {
            Spacer(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface))
        },
        supportGlassEffect = false,
        showNavigationBarsPadding = false,
        immersiveModeState = immersiveModeState,
        actions = if (!hasSelectedImages) {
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
        content = {
            if (!hasSelectedImages) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    StackingStartScreen(
                        selectedPreset = selectedStartPreset,
                        onSelect = { selectedStartPreset = it },
                        onStart = { preset ->
                            component.applyStartPreset(preset.mode, preset.autoAlign)
                            imagePicker.pickImage()
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            } else {
                val shownBitmap = if (isComparingOriginal && component.originalBaseBitmap != null) {
                    component.originalBaseBitmap
                } else {
                    component.previewBitmap
                }
                val safeBitmap = rememberSafeImageBitmap(shownBitmap)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    // 非遮挡式顶部单图提示条，不再盖在照片预览上
                    AnimatedVisibility(
                        visible = stackImages.size == 1 && immersiveModeState.isUiVisible,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically(),
                    ) {
                        GlassSurface(
                            style = GlassStyle.Medium,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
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
                    }

                    // 画布区：单击仅切换全屏沉浸；原图对比解耦至顶部独立胶囊，消除手势冲突
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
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

                        if (stackImages.size >= 2 && component.originalBaseBitmap != null && immersiveModeState.isUiVisible) {
                            StackingCompareCapsule(
                                isComparing = isComparingOriginal,
                                onComparingChange = { isComparingOriginal = it },
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = 8.dp),
                            )
                        }
                    }

                    // 底部通栏 Glass 操作区（无左右留白、无折叠箭头，点击 Tab 互斥显隐面板）
                    AnimatedVisibility(visible = immersiveModeState.isUiVisible) {
                        GlassEditorBottomChrome(
                            tabs = bottomTabs,
                            activeTabId = activeBottomTab,
                            onTabClick = { tabId ->
                                activeBottomTab = if (activeBottomTab == tabId) null else tabId
                            },
                            maxPanelHeight = 168.dp,
                            trailingAction = {
                                ConfirmButton(
                                    text = stringResource(R.string.save),
                                    enabled = !component.isSaving,
                                    onClick = {
                                        if (stackImages.size < 2) {
                                            AppToastHost.showToast(StackingR.string.stacking_need_more_images)
                                        } else {
                                            showExportSheet = true
                                        }
                                    },
                                )
                            },
                            panelContent = { tabId ->
                                when (tabId) {
                                    TAB_MODE -> StackingModePanel(
                                        component = component,
                                        stackImages = stackImages,
                                        safeSelectedIndex = safeSelectedIndex,
                                    )
                                    TAB_IMAGES -> StackingImagesPanel(
                                        component = component,
                                        stackImages = stackImages,
                                        safeSelectedIndex = safeSelectedIndex,
                                        onSelectIndex = { selectedFrameIndex = it },
                                        onAddImages = addImagesImagePicker::pickImage,
                                    )
                                }
                            },
                        )
                    }
                }
            }
        },
    )
}

/**
 * 独立的「按住/点击对比原图」胶囊（参考图片创作 CompareButton），与画布点击全屏彻底解耦。
 */
@Composable
private fun StackingCompareCapsule(
    isComparing: Boolean,
    onComparingChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val containerColor = if (isComparing) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val contentColor = if (isComparing) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .glassBackground(
                style = GlassStyle.Regular,
                shape = ShapeDefaults.circle,
                color = containerColor,
            )
            .pointerInput(isComparing) {
                detectTapGestures(
                    onPress = {
                        val wasComparing = isComparing
                        onComparingChange(true)
                        val quickTap = withTimeoutOrNull(
                            viewConfiguration.longPressTimeoutMillis
                        ) { tryAwaitRelease() } != null
                        if (quickTap) {
                            if (wasComparing) onComparingChange(false)
                        } else {
                            tryAwaitRelease()
                            onComparingChange(false)
                        }
                    },
                )
            }
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Icon(
            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCompare,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = if (isComparing) {
                stringResource(StackingR.string.stacking_badge_original)
            } else {
                stringResource(StackingR.string.stacking_hold_compare)
            },
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            fontWeight = if (isComparing) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Composable
private fun StackingModePanel(
    component: ImageStackingComponent,
    stackImages: List<StackImage>,
    safeSelectedIndex: Int,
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

        // 紧凑横向辅助操作条：将「手持自动对齐」折叠为横向 Chip，大幅释放上方所见即所得预览区域
        AnimatedVisibility(
            visible = component.stackingParams.mode != StackingMode.CUSTOM_LAYERS,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EnhancedChip(
                    selected = component.stackingParams.autoAlign,
                    onClick = { component.toggleAutoAlign(!component.stackingParams.autoAlign) },
                    selectedColor = MaterialTheme.colorScheme.primaryContainer,
                    label = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoFixHigh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(stringResource(StackingR.string.stacking_auto_align))
                        }
                    },
                )
                if (component.stackingParams.mode == StackingMode.REMOVE_PASSERSBY && stackImages.size == 2) {
                    Text(
                        text = stringResource(StackingR.string.stacking_two_frame_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
}

@Composable
private fun StackingImagesPanel(
    component: ImageStackingComponent,
    stackImages: List<StackImage>,
    safeSelectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    onAddImages: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val thumbSize = 56.dp
        val thumbShape = ShapeDefaults.large
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(
                items = stackImages,
                key = { _, item -> item.uri },
                contentType = { _, _ -> "stack_thumb" },
            ) { index, stackImage ->
                val isSelected = index == safeSelectedIndex
                Box(modifier = Modifier.size(thumbSize)) {
                    GlassCard(
                        onClick = { onSelectIndex(index) },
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
            item(key = "add_stack_image", contentType = "add_button") {
                GlassCard(
                    onClick = onAddImages,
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
                            onSelectIndex(0)
                        },
                        selectedColor = MaterialTheme.colorScheme.primaryContainer,
                        label = { Text(stringResource(StackingR.string.stacking_set_base)) },
                    )
                    EnhancedChip(
                        selected = false,
                        onClick = {
                            val target = safeSelectedIndex - 1
                            component.moveImage(safeSelectedIndex, target)
                            onSelectIndex(target)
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
                            onSelectIndex(target)
                        },
                        selectedColor = MaterialTheme.colorScheme.primaryContainer,
                        label = { Text(stringResource(StackingR.string.stacking_move_right)) },
                    )
                }
            }
        }

        if (component.stackingParams.mode == StackingMode.CUSTOM_LAYERS) {
            stackImages.getOrNull(safeSelectedIndex)?.let { selectedItem ->
                StackImageItem(
                    backgroundColor = Color.Unspecified,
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
}

private fun StackingMode.labelRes(): Int = when (this) {
    StackingMode.REMOVE_PASSERSBY -> StackingR.string.stacking_mode_remove_passersby
    StackingMode.DENOISE_AVERAGE -> StackingR.string.stacking_mode_denoise
    StackingMode.LIGHT_TRAILS -> StackingR.string.stacking_mode_light_trails
    StackingMode.DARKEN -> StackingR.string.stacking_mode_darken
    StackingMode.CUSTOM_LAYERS -> StackingR.string.stacking_mode_custom
}
