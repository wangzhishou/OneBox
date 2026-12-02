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
 *
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.wanbaohe.imagestitch.presentation

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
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
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.R as CoreRes
import com.t8rin.imagetoolbox.core.resources.icons.AddPhotoAlt
import com.t8rin.imagetoolbox.core.resources.icons.ImageEdit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAlbum
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGridOn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowUp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMagic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePaletteTools
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRestartAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTune
import com.t8rin.imagetoolbox.core.resources.icons.line.LineZoomIn
import com.wanbaohe.base.ui.button.PrimaryButton
import com.wanbaohe.core.ui.utils.content_pickers.Picker
import com.wanbaohe.core.ui.utils.content_pickers.rememberImagePicker
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.widget.controls.ImageReorderCarousel
import com.wanbaohe.core.ui.widget.controls.selection.ColorRowSelector
import com.wanbaohe.core.ui.widget.dialogs.ExitWithoutSavingDialog
import com.wanbaohe.core.ui.widget.dialogs.LoadingDialog
import com.wanbaohe.core.ui.widget.editor.CollapsibleFloatingBar
import com.wanbaohe.core.ui.widget.editor.EditorPagedPanel
import com.wanbaohe.core.ui.widget.editor.EditorPanelTab
import com.wanbaohe.core.ui.widget.editor.GlassEditorBottomChrome
import com.wanbaohe.core.ui.widget.editor.GlassEditorTab
import com.wanbaohe.core.ui.widget.enhanced.EnhancedChip
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.enhanced.EnhancedLoadingIndicator
import com.wanbaohe.core.ui.widget.enhanced.EnhancedSlider
import com.wanbaohe.core.ui.widget.export.ImageExportSection
import com.wanbaohe.core.ui.widget.export.ImageExportSheet
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTextButton
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.sheets.ProcessImagesPreferenceSheet
import com.wanbaohe.core.ui.widget.sheets.ZoomModalSheet
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.utils.AutoContentBasedColors
import com.wanbaohe.imagestitch.R as StitchR
import com.wanbaohe.imagestitch.domain.StitchAlignment
import com.wanbaohe.imagestitch.domain.StitchMode
import com.wanbaohe.imagestitch.presentation.components.ImageFadingEdgesSelector
import com.wanbaohe.imagestitch.presentation.components.ImageScaleSelector
import com.wanbaohe.imagestitch.presentation.components.StitchStartPreset
import com.wanbaohe.imagestitch.presentation.components.StitchStartScreen
import com.wanbaohe.imagestitch.presentation.screenLogic.ImageStitchingComponent
import kotlin.math.roundToInt

private const val TAB_LAYOUT = "layout"
private const val TAB_STYLE = "style"
private const val TAB_IMAGES = "images"

@Composable
fun ImageStitchingContent(
    component: ImageStitchingComponent,
) {
    val showConfetti: () -> Unit = AppToastHost::showConfetti

    AutoContentBasedColors(component.previewBitmap)

    val immersiveModeState = rememberImmersiveModeState()

    val imagePicker = rememberImagePicker(picker = Picker.Multiple, onSuccess = component::updateUris)
    val addImagesImagePicker = rememberImagePicker(picker = Picker.Multiple, onSuccess = component::addUrisToEnd)

    var selectedStartPreset by rememberSaveable { mutableStateOf(StitchStartPreset.LONG_SCREENSHOT) }
    var activeBottomTab by rememberSaveable { mutableStateOf<String?>(TAB_LAYOUT) }
    var floatingBarExpanded by rememberSaveable { mutableStateOf(true) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showZoomSheet by rememberSaveable { mutableStateOf(false) }
    var showExportSheet by rememberSaveable { mutableStateOf(false) }
    var showExitDialog by rememberSaveable { mutableStateOf(false) }
    var saveLocationUri by rememberSaveable { mutableStateOf<String?>(null) }
    var editSheetData by remember { mutableStateOf<List<Uri>>(emptyList()) }

    val saveLocationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        saveLocationUri = uri?.toString() ?: saveLocationUri
    }

    val uris = component.uris.orEmpty()
    val hasSelectedImages = uris.isNotEmpty()
    val canExport = uris.size >= 2 && !component.isSaving

    val onBack: () -> Unit = {
        when {
            hasSelectedImages && activeBottomTab != null -> activeBottomTab = null
            hasSelectedImages && component.haveChanges -> showExitDialog = true
            else -> component.onGoBack()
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
        left = uris.size,
        onCancelLoading = component::cancelSaving,
    )

    ZoomModalSheet(
        data = component.previewBitmap,
        visible = showZoomSheet,
        onDismiss = { showZoomSheet = false },
    )

    ProcessImagesPreferenceSheet(
        uris = editSheetData,
        visible = editSheetData.isNotEmpty(),
        onDismiss = { editSheetData = emptyList() },
        onNavigate = component.onNavigate,
    )

    val exportConfig = ImageExportConfig(
        format = component.imageInfo.imageFormat,
        quality = component.imageInfo.quality.qualityValue,
    )
    val scaledWidth = (component.imageSize.width * component.imageScale).roundToInt().takeIf { it > 0 }
    val scaledHeight = (component.imageSize.height * component.imageScale).roundToInt().takeIf { it > 0 }

    ImageExportSheet(
        visible = showExportSheet,
        config = exportConfig,
        capabilities = ImageExportCapabilities(
            formats = ImageFormat.entries,
            supportsSaveLocation = true,
        ),
        summary = ImageExportSummary(
            itemCount = 1,
            width = scaledWidth,
            height = scaledHeight,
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
        content = {
            ImageExportSection(title = stringResource(StitchR.string.stitch_export_scale)) {
                ImageScaleSelector(
                    modifier = Modifier.fillMaxWidth(),
                    value = component.imageScale,
                    onValueChange = component::updateImageScale,
                    approximateImageSize = component.imageSize,
                )
            }
        },
    )

    val bottomTabs = listOf(
        GlassEditorTab(
            id = TAB_LAYOUT,
            label = stringResource(StitchR.string.stitch_tab_layout),
            icon = CoreIcons.Outlined.LineGridOn,
        ),
        GlassEditorTab(
            id = TAB_STYLE,
            label = stringResource(StitchR.string.stitch_tab_style),
            icon = CoreIcons.Outlined.LinePaletteTools,
        ),
        GlassEditorTab(
            id = TAB_IMAGES,
            label = stringResource(StitchR.string.stitch_tab_images, uris.size),
            icon = CoreIcons.Outlined.LineAlbum,
        ),
    )

    BaseScreen(
        title = { Text(stringResource(CoreRes.string.image_stitching)) },
        onGoBack = onBack,
        showNavigationBarsPadding = false,
        immersiveModeState = immersiveModeState,
        actions = if (!hasSelectedImages) {
            null
        } else {
            {
                Box {
                    EnhancedIconButton(onClick = { showMoreMenu = true }) {
                        Icon(
                            imageVector = CoreIcons.Outlined.LineMore,
                            contentDescription = stringResource(CoreRes.string.edit),
                        )
                    }
                    EnhancedDropdownMenu(
                        expanded = showMoreMenu,
                        onDismissRequest = { showMoreMenu = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(CoreRes.string.share)) },
                            leadingIcon = {
                                Icon(CoreIcons.Outlined.LineShare, contentDescription = null)
                            },
                            enabled = canExport,
                            onClick = {
                                showMoreMenu = false
                                component.shareBitmap(showConfetti)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(CoreRes.string.copy)) },
                            leadingIcon = {
                                Icon(CoreIcons.Outlined.LineCopy, contentDescription = null)
                            },
                            enabled = canExport,
                            onClick = {
                                showMoreMenu = false
                                component.cacheCurrentImage(Clipboard::copy)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(CoreRes.string.edit)) },
                            leadingIcon = {
                                Icon(CoreIcons.Outlined.ImageEdit, contentDescription = null)
                            },
                            enabled = canExport,
                            onClick = {
                                showMoreMenu = false
                                component.cacheCurrentImage { editSheetData = listOf(it) }
                            },
                        )
                    }
                }
            }
        },
        content = {
            if (!hasSelectedImages) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    StitchStartScreen(
                        selectedPreset = selectedStartPreset,
                        onSelect = { selectedStartPreset = it },
                        onStart = { preset ->
                            component.applyStartPreset(preset.mode, preset.autoDedup)
                            imagePicker.pickImage()
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            } else {
                val safeBitmap = rememberSafeImageBitmap(component.previewBitmap)
                val isLongVertical = component.combiningParams.stitchMode == StitchMode.Vertical &&
                    safeBitmap != null &&
                    safeBitmap.height > safeBitmap.width * 1.4f
                val showDedupBanner = component.hasMatchingWidths &&
                    !component.combiningParams.autoDedupOverlap &&
                    !component.dismissedDedupBanner &&
                    uris.size >= 2

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    AnimatedVisibility(
                        visible = (showDedupBanner || uris.size == 1) && immersiveModeState.isUiVisible,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically(),
                    ) {
                        GlassSurface(
                            style = GlassStyle.Medium,
                            shape = ThemeCorners(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                        ) {
                            if (uris.size == 1) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = stringResource(StitchR.string.stitch_need_more_images),
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f),
                                    )
                                    EnhancedChip(
                                        selected = true,
                                        onClick = addImagesImagePicker::pickImage,
                                        selectedColor = MaterialTheme.colorScheme.primaryContainer,
                                        label = { Text(stringResource(CoreRes.string.add_image)) },
                                    )
                                }
                            } else {
                                Row(
                                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = CoreIcons.Outlined.LineMagic,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = stringResource(StitchR.string.stitch_dedup_banner),
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f),
                                    )
                                    EnhancedChip(
                                        selected = true,
                                        onClick = { component.toggleAutoDedupOverlap(true) },
                                        selectedColor = MaterialTheme.colorScheme.primaryContainer,
                                        label = { Text(stringResource(StitchR.string.stitch_dedup_banner_action)) },
                                    )
                                    EnhancedIconButton(onClick = component::dismissDedupBanner) {
                                        Icon(
                                            imageVector = CoreIcons.Outlined.LineClose,
                                            contentDescription = stringResource(CoreRes.string.close),
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 预览画布 + 右上可折叠悬浮条
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        val onCanvasTap = {
                            if (activeBottomTab != null) {
                                activeBottomTab = null
                            } else {
                                immersiveModeState.toggle()
                            }
                        }
                        if (isLongVertical && safeBitmap != null) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = onCanvasTap,
                                    )
                                    .padding(horizontal = 20.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Image(
                                    bitmap = safeBitmap,
                                    contentDescription = null,
                                    contentScale = ContentScale.FillWidth,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(ThemeCorners(OneBoxDesignSystem.mediumRadius)),
                                )
                            }
                        } else {
                            ImagePreviewBox(
                                imageBitmap = safeBitmap,
                                isLoading = false,
                                onClick = onCanvasTap,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }

                        if (component.isImageLoading) {
                            EnhancedLoadingIndicator()
                        }

                        if (immersiveModeState.isUiVisible) {
                            CollapsibleFloatingBar(
                                expanded = floatingBarExpanded,
                                onExpandedChange = { floatingBarExpanded = it },
                                expandContentDescription = stringResource(CoreRes.string.edit),
                                collapseContentDescription = stringResource(CoreRes.string.close),
                                collapsedIcon = CoreIcons.Outlined.LineTune,
                                collapseIcon = CoreIcons.Outlined.LineKeyboardArrowUp,
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = 8.dp),
                            ) {
                                if (component.previewBitmap != null) {
                                    EnhancedIconButton(
                                        onClick = { showZoomSheet = true },
                                        modifier = Modifier.size(38.dp),
                                    ) {
                                        Icon(
                                            imageVector = CoreIcons.Outlined.LineZoomIn,
                                            contentDescription = stringResource(CoreRes.string.zoom),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                                EnhancedIconButton(
                                    onClick = addImagesImagePicker::pickImage,
                                    modifier = Modifier.size(38.dp),
                                ) {
                                    Icon(
                                        imageVector = CoreIcons.Outlined.AddPhotoAlt,
                                        contentDescription = stringResource(CoreRes.string.add_image),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }

                    // 底部通栏 Glass 操作区
                    AnimatedVisibility(visible = immersiveModeState.isUiVisible) {
                        GlassEditorBottomChrome(
                            tabs = bottomTabs,
                            activeTabId = activeBottomTab,
                            onTabClick = { tabId ->
                                activeBottomTab = if (activeBottomTab == tabId) null else tabId
                            },
                            maxPanelHeight = 260.dp,
                            trailingAction = {
                                PrimaryButton(
                                    text = stringResource(CoreRes.string.save),
                                    enable = canExport,
                                    onClick = { showExportSheet = true },
                                    icon = {
                                        Icon(
                                            imageVector = CoreIcons.Outlined.LineSave,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.width(16.dp),
                                        )
                                    },
                                )
                            },
                            panelContent = { tabId ->
                                when (tabId) {
                                    TAB_LAYOUT -> StitchLayoutPanel(component = component, uris = uris)
                                    TAB_STYLE -> StitchStylePanel(component = component)
                                    TAB_IMAGES -> {
                                        val imagesTabLabel = stringResource(StitchR.string.stitch_tab_images, uris.size)
                                        EditorPagedPanel(
                                            tabs = remember(imagesTabLabel) {
                                                listOf(EditorPanelTab(id = TAB_IMAGES, label = imagesTabLabel))
                                            },
                                            userScrollEnabled = false,
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .verticalScroll(rememberScrollState()),
                                            ) {
                                                ImageReorderCarousel(
                                                    images = component.uris,
                                                    onReorder = component::updateUris,
                                                    onNeedToAddImage = addImagesImagePicker::pickImage,
                                                    onNeedToRemoveImageAt = component::removeImageAt,
                                                    onNavigate = component.onNavigate,
                                                )
                                            }
                                        }
                                    }
                                }
                            },
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun StitchLayoutPanel(
    component: ImageStitchingComponent,
    uris: List<Uri>,
) {
    val mode = component.combiningParams.stitchMode
    val tabLabel = stringResource(StitchR.string.stitch_tab_layout)
    EditorPagedPanel(
        tabs = remember(tabLabel) { listOf(EditorPanelTab(id = TAB_LAYOUT, label = tabLabel)) },
        userScrollEnabled = false,
    ) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EnhancedChip(
                selected = mode == StitchMode.Vertical,
                onClick = { component.setStitchMode(StitchMode.Vertical) },
                selectedColor = MaterialTheme.colorScheme.primaryContainer,
                label = { Text(stringResource(CoreRes.string.vertical)) },
            )
            EnhancedChip(
                selected = mode == StitchMode.Horizontal,
                onClick = { component.setStitchMode(StitchMode.Horizontal) },
                selectedColor = MaterialTheme.colorScheme.primaryContainer,
                label = { Text(stringResource(CoreRes.string.horizontal)) },
            )
            EnhancedChip(
                selected = mode is StitchMode.Grid.Vertical,
                onClick = { component.setStitchMode(StitchMode.Grid.Vertical()) },
                selectedColor = MaterialTheme.colorScheme.primaryContainer,
                label = { Text(stringResource(CoreRes.string.vertical_grid)) },
            )
            EnhancedChip(
                selected = mode is StitchMode.Grid.Horizontal,
                onClick = { component.setStitchMode(StitchMode.Grid.Horizontal()) },
                selectedColor = MaterialTheme.colorScheme.primaryContainer,
                label = { Text(stringResource(CoreRes.string.horizontal_grid)) },
            )
            if (mode == StitchMode.Vertical && uris.size >= 2) {
                EnhancedChip(
                    selected = component.combiningParams.autoDedupOverlap,
                    onClick = { component.toggleAutoDedupOverlap(!component.combiningParams.autoDedupOverlap) },
                    selectedColor = MaterialTheme.colorScheme.primaryContainer,
                    label = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = CoreIcons.Outlined.LineMagic,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(stringResource(StitchR.string.stitch_auto_dedup))
                        }
                    },
                )
            }
        }

        AnimatedVisibility(
            visible = mode is StitchMode.Grid.Horizontal || mode is StitchMode.Grid.Vertical,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            val currentCount = mode.gridCellsCount()
            val countLabel = if (mode is StitchMode.Grid.Horizontal) {
                stringResource(CoreRes.string.rows_count)
            } else {
                stringResource(CoreRes.string.columns_count)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = countLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                (2..6).forEach { count ->
                    EnhancedChip(
                        selected = currentCount == count,
                        onClick = {
                            val updated = if (mode is StitchMode.Grid.Horizontal) {
                                StitchMode.Grid.Horizontal(count)
                            } else {
                                StitchMode.Grid.Vertical(count)
                            }
                            component.setStitchMode(updated)
                        },
                        selectedColor = MaterialTheme.colorScheme.primaryContainer,
                        label = { Text(count.toString()) },
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = mode == StitchMode.Vertical && component.combiningParams.autoDedupOverlap && uris.size >= 2,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            SeamAdjustmentsCard(
                seamCount = uris.size - 1,
                adjustments = component.combiningParams.seamAdjustments,
                onAdjust = component::updateSeamAdjustment,
                onReset = component::resetSeamAdjustments,
            )
        }
    }
    }
}

@Composable
private fun StitchStylePanel(
    component: ImageStitchingComponent,
) {
    val tabLabel = stringResource(StitchR.string.stitch_tab_style)
    EditorPagedPanel(
        tabs = remember(tabLabel) { listOf(EditorPanelTab(id = TAB_STYLE, label = tabLabel)) },
        userScrollEnabled = false,
    ) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EnhancedChip(
                selected = component.combiningParams.scaleSmallImagesToLarge,
                onClick = {
                    component.toggleScaleSmallImagesToLarge(!component.combiningParams.scaleSmallImagesToLarge)
                },
                selectedColor = MaterialTheme.colorScheme.primaryContainer,
                label = { Text(stringResource(CoreRes.string.scale_small_images_to_large)) },
            )
            if (!component.combiningParams.scaleSmallImagesToLarge) {
                StitchAlignment.entries.forEach { align ->
                    val alignRes = when (align) {
                        StitchAlignment.Start -> CoreRes.string.start
                        StitchAlignment.Center -> CoreRes.string.center
                        StitchAlignment.End -> CoreRes.string.end
                    }
                    EnhancedChip(
                        selected = component.combiningParams.alignment == align,
                        onClick = { component.setStitchAlignment(align) },
                        selectedColor = MaterialTheme.colorScheme.primaryContainer,
                        label = { Text(stringResource(alignRes)) },
                    )
                }
            }
        }

        if (!component.combiningParams.autoDedupOverlap) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(CoreRes.string.spacing),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                EnhancedSlider(
                    value = component.combiningParams.spacing.toFloat(),
                    onValueChange = { component.updateImageSpacing(it.roundToInt()) },
                    valueRange = -256f..256f,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "${component.combiningParams.spacing}px",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            AnimatedVisibility(
                visible = component.combiningParams.spacing < 0,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                ImageFadingEdgesSelector(
                    value = component.combiningParams.fadingEdgesMode,
                    onValueChange = component::setFadingEdgesMode,
                )
            }
        }

        ColorRowSelector(
            value = Color(component.combiningParams.backgroundColor),
            onValueChange = { component.updateBackgroundSelector(it.toArgb()) },
        )
    }
    }
}

@Composable
private fun SeamAdjustmentsCard(
    seamCount: Int,
    adjustments: List<Int>,
    onAdjust: (Int, Int) -> Unit,
    onReset: () -> Unit,
) {
    GlassSurface(
        style = GlassStyle.Thin,
        shape = ShapeDefaults.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (adjustments.any { it != 0 }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlassTextButton(onClick = onReset) {
                        Icon(
                            imageVector = CoreIcons.Outlined.LineRestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(StitchR.string.stitch_seam_reset),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
            for (i in 0 until seamCount) {
                val delta = adjustments.getOrNull(i) ?: 0
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(StitchR.string.stitch_seam_title, i + 1),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = if (delta >= 0) "+${delta}px" else "${delta}px",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    EnhancedSlider(
                        value = delta.toFloat(),
                        onValueChange = { onAdjust(i, it.roundToInt()) },
                        valueRange = -160f..160f,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
