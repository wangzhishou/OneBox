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

package com.wanbaohe.singleedit.presentation

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.ZoomableImagePreview
import com.shifenmiao.common.ui.rememberImmersiveModeState
import com.shifenmiao.common.ui.rememberSafeImageBitmap
import com.t8rin.imagetoolbox.core.data.utils.fileSize
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportCapabilities
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportConfig
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportSummary
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.image.model.Preset
import com.t8rin.imagetoolbox.core.domain.image.model.Quality
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.R as CoreRes
import com.t8rin.imagetoolbox.core.resources.icons.AddPhotoAlt
import com.t8rin.imagetoolbox.core.resources.icons.ImageEdit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAspectRatio
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCompare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowUp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRestartAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTune
import com.t8rin.imagetoolbox.core.resources.icons.line.LineZoomIn
import com.t8rin.imagetoolbox.feature.compare.presentation.components.CompareSheet
import com.wanbaohe.base.ui.button.PrimaryButton
import com.wanbaohe.core.ui.utils.content_pickers.rememberImagePicker
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.utils.helper.ImageUtils.rememberHumanFileSize
import com.wanbaohe.core.ui.utils.helper.isPortraitOrientationAsState
import com.wanbaohe.core.ui.widget.buttons.ShowOriginalButton
import com.wanbaohe.core.ui.widget.controls.ImageExtraTransformBar
import com.wanbaohe.core.ui.widget.controls.ImageTransformBar
import com.wanbaohe.core.ui.widget.controls.ResizeImageField
import com.wanbaohe.core.ui.widget.controls.resize_group.ResizeTypeSelector
import com.wanbaohe.core.ui.widget.controls.selection.PresetSelector
import com.wanbaohe.core.ui.widget.controls.selection.ScaleModeSelector
import com.wanbaohe.core.ui.widget.dialogs.ExitWithoutSavingDialog
import com.wanbaohe.core.ui.widget.dialogs.LoadingDialog
import com.wanbaohe.core.ui.widget.dialogs.ResetDialog
import com.wanbaohe.core.ui.widget.editor.CollapsibleFloatingBar
import com.wanbaohe.core.ui.widget.editor.EditorPagedPanel
import com.wanbaohe.core.ui.widget.editor.EditorPanelTab
import com.wanbaohe.core.ui.widget.editor.GlassEditorBottomChrome
import com.wanbaohe.core.ui.widget.editor.GlassEditorTab
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.export.ImageExportSheet
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.image.AutoFilePicker
import com.wanbaohe.core.ui.widget.image.ImageNotPickedWidget
import com.wanbaohe.core.ui.widget.other.BoxAnimatedVisibility
import com.wanbaohe.core.ui.widget.sheets.EditExifSheet
import com.wanbaohe.core.ui.widget.sheets.ProcessImagesPreferenceSheet
import com.wanbaohe.core.ui.widget.sheets.ZoomModalSheet
import com.wanbaohe.core.ui.widget.utils.AutoContentBasedColors
import com.wanbaohe.singleedit.presentation.components.CropEditOption
import com.wanbaohe.singleedit.presentation.components.DrawEditOption
import com.wanbaohe.singleedit.presentation.components.FilterEditOption
import com.wanbaohe.singleedit.presentation.components.ToneCurvesEditOption
import com.wanbaohe.singleedit.presentation.screenLogic.SingleEditComponent

private const val TAB_RESIZE = "resize"
private const val TAB_EDIT = "edit"

@Composable
fun SingleEditContent(
    component: SingleEditComponent,
) {
    val context = LocalContext.current
    val showConfetti: () -> Unit = AppToastHost::showConfetti
    val immersiveModeState = rememberImmersiveModeState()

    AutoContentBasedColors(component.bitmap)

    var activeBottomTab by rememberSaveable { mutableStateOf<String?>(TAB_RESIZE) }
    var floatingBarExpanded by rememberSaveable { mutableStateOf(true) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showExportSheet by rememberSaveable { mutableStateOf(false) }
    var showResetDialog by rememberSaveable { mutableStateOf(false) }
    var showOriginal by rememberSaveable { mutableStateOf(false) }
    var showExitDialog by rememberSaveable { mutableStateOf(false) }
    var showZoomSheet by rememberSaveable { mutableStateOf(false) }
    var showCompareSheet by rememberSaveable { mutableStateOf(false) }
    var showEditExifDialog by rememberSaveable { mutableStateOf(false) }
    var saveLocationUri by rememberSaveable { mutableStateOf<String?>(null) }
    var editSheetData by remember { mutableStateOf<List<Uri>>(emptyList()) }

    var showCropper by rememberSaveable { mutableStateOf(false) }
    var showFiltering by rememberSaveable { mutableStateOf(false) }
    var showDrawing by rememberSaveable { mutableStateOf(false) }
    var showApplyCurves by rememberSaveable { mutableStateOf(false) }

    val saveLocationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        saveLocationUri = uri?.toString() ?: saveLocationUri
    }

    val imageInfo = component.imageInfo
    val imagePicker = rememberImagePicker(onSuccess = component::setUri)
    val pickImage = imagePicker::pickImage

    AutoFilePicker(
        onAutoPick = pickImage,
        isPickedAlready = component.initialUri != null,
    )

    val isPortrait by isPortraitOrientationAsState()
    val hasImage = component.bitmap != null
    val displayedBitmap = if (showOriginal) component.initialBitmap else component.previewBitmap
    val safeImageBitmap = rememberSafeImageBitmap(displayedBitmap ?: component.bitmap)

    val originalSize = remember(component.uri) { component.uri.fileSize(context) ?: 0L }
    val compressedSize = imageInfo.sizeInBytes.toLong()

    val onBack: () -> Unit = {
        when {
            hasImage && activeBottomTab != null -> activeBottomTab = null
            hasImage && component.haveChanges -> showExitDialog = true
            else -> component.onGoBack()
        }
    }

    val keyboardBottomPadding = with(LocalDensity.current) {
        WindowInsets.ime.getBottom(this).toDp()
    }

    val bottomTabs = listOf(
        GlassEditorTab(
            id = TAB_RESIZE,
            label = stringResource(CoreRes.string.just_size),
            icon = CoreIcons.Outlined.LineAspectRatio,
        ),
        GlassEditorTab(
            id = TAB_EDIT,
            label = stringResource(CoreRes.string.edit),
            icon = CoreIcons.Outlined.LineTune,
        ),
    )

    BaseScreen(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = keyboardBottomPadding),
        title = stringResource(CoreRes.string.single_edit),
        onGoBack = onBack,
        showNavigationBarsPadding = false,
        isShowDefaultActions = false,
        immersiveModeState = immersiveModeState,
        actions = {
            if (hasImage) {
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
                            onClick = {
                                showMoreMenu = false
                                component.cacheCurrentImage { uri ->
                                    editSheetData = listOf(uri)
                                }
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(CoreRes.string.reset_image)) },
                            leadingIcon = {
                                Icon(CoreIcons.Outlined.LineRestartAlt, contentDescription = null)
                            },
                            onClick = {
                                showMoreMenu = false
                                showResetDialog = true
                            },
                        )
                    }
                }
            }
        },
    ) {
        if (!hasImage) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(20.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (!component.isImageLoading) {
                    ImageNotPickedWidget(onPickImage = pickImage)
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                ZoomableImagePreview(
                    imageBitmap = safeImageBitmap,
                    isLoading = component.isImageLoading,
                    isImmersive = immersiveModeState.isImmersive,
                    contentPadding = PaddingValues(0.dp),
                    onTap = {
                        if (activeBottomTab != null) {
                            activeBottomTab = null
                        } else {
                            immersiveModeState.toggle()
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )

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
                        ShowOriginalButton(
                            canShow = component.canShow(),
                            onStateChange = { showOriginal = it },
                        )

                        if (component.previewBitmap != null && component.shouldShowPreview) {
                            EnhancedIconButton(
                                onClick = { showCompareSheet = true },
                                modifier = Modifier.size(38.dp),
                            ) {
                                Icon(
                                    imageVector = CoreIcons.Outlined.LineCompare,
                                    contentDescription = stringResource(CoreRes.string.compare),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }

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
                            onClick = pickImage,
                            modifier = Modifier.size(38.dp),
                        ) {
                            Icon(
                                imageVector = CoreIcons.Outlined.AddPhotoAlt,
                                contentDescription = stringResource(CoreRes.string.pick_image_alt),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                BoxAnimatedVisibility(
                    visible = compressedSize > 0L && immersiveModeState.isUiVisible && !showOriginal,
                    enter = fadeIn() + slideInVertically { it / 2 },
                    exit = fadeOut() + slideOutVertically { it / 2 },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp),
                ) {
                    SingleEditSizeChip(
                        originalSize = originalSize,
                        compressedSize = compressedSize,
                    )
                }
            }

            AnimatedVisibility(visible = immersiveModeState.isUiVisible) {
                GlassEditorBottomChrome(
                    tabs = bottomTabs,
                    activeTabId = activeBottomTab,
                    panelVisible = activeBottomTab != null && !showOriginal,
                    onTabClick = { tabId ->
                        activeBottomTab = if (activeBottomTab == tabId) null else tabId
                    },
                    maxPanelHeight = 260.dp,
                    trailingAction = {
                        PrimaryButton(
                            text = stringResource(CoreRes.string.save),
                            enable = !component.isSaving,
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
                            TAB_RESIZE -> SingleEditResizePanel(component = component)
                            TAB_EDIT -> SingleEditTransformPanel(
                                component = component,
                                onEditExif = { showEditExifDialog = true },
                                onCrop = { showCropper = true },
                                onFilter = { showFiltering = true },
                                onDraw = { showDrawing = true },
                                onApplyCurves = { showApplyCurves = true },
                            )
                        }
                    },
                )
            }
        }
    }

    val exportConfig = ImageExportConfig(
        format = imageInfo.imageFormat,
        quality = imageInfo.quality.qualityValue,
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
            width = imageInfo.width.takeIf { it > 0 } ?: component.originalSize?.width,
            height = imageInfo.height.takeIf { it > 0 } ?: component.originalSize?.height,
            sourceSizeBytes = originalSize.takeIf { it > 0L },
        ),
        estimateBitmap = component.previewBitmap,
        saveLocation = saveLocationUri?.let {
            Uri.parse(it).lastPathSegment?.substringAfterLast(':')
        },
        onChooseSaveLocation = { saveLocationLauncher.launch(null) },
        onConfigChange = { updated ->
            if (updated.format != imageInfo.imageFormat) {
                component.setImageFormat(updated.format)
            }
            val currentQuality = imageInfo.quality
            val newQuality = when {
                updated.format is ImageFormat.Png.Lossy && currentQuality is Quality.PngLossy -> {
                    currentQuality.copy(compressionLevel = updated.quality)
                }
                (updated.format is ImageFormat.Tif || updated.format is ImageFormat.Tiff) &&
                    currentQuality is Quality.Tiff -> {
                    currentQuality.copy(compressionScheme = updated.quality)
                }
                else -> Quality.Base(updated.quality)
            }.coerceIn(updated.format)
            if (newQuality != currentQuality) {
                component.setQuality(newQuality)
            }
        },
        onDismiss = { showExportSheet = false },
        onSave = {
            showExportSheet = false
            component.saveBitmap(
                oneTimeSaveLocationUri = saveLocationUri,
                onComplete = component::parseSaveResult,
            )
        },
        onShare = {
            showExportSheet = false
            component.shareBitmap(showConfetti)
        },
        saveEnabled = !component.isSaving,
        shareEnabled = !component.isSaving,
    )

    CompareSheet(
        data = component.initialBitmap to component.previewBitmap,
        visible = showCompareSheet,
        onDismiss = { showCompareSheet = false },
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

    EditExifSheet(
        visible = showEditExifDialog,
        onDismiss = { showEditExifDialog = false },
        exif = component.exif,
        onClearExif = component::clearExif,
        onUpdateTag = component::updateExifByTag,
        onRemoveTag = component::removeExifTag,
    )

    ResetDialog(
        visible = showResetDialog,
        onDismiss = { showResetDialog = false },
        onReset = { component.resetValues(true) },
    )

    ExitWithoutSavingDialog(
        onExit = component.onGoBack,
        onDismiss = { showExitDialog = false },
        visible = showExitDialog,
    )

    LoadingDialog(
        visible = component.isSaving,
        onCancelLoading = component::cancelSaving,
    )

    CropEditOption(
        visible = showCropper,
        onDismiss = { showCropper = false },
        useScaffold = isPortrait,
        bitmap = component.previewBitmap,
        onGetBitmap = component::updateBitmapAfterEditing,
        cropProperties = component.cropProperties,
        setCropAspectRatio = component::setCropAspectRatio,
        setCropMask = component::setCropMask,
        selectedAspectRatio = component.selectedAspectRatio,
        loadImage = component::loadImage,
    )

    FilterEditOption(
        visible = showFiltering,
        onDismiss = {
            showFiltering = false
            component.clearFilterList()
        },
        useScaffold = isPortrait,
        bitmap = component.previewBitmap,
        onGetBitmap = { component.updateBitmapAfterEditing(it, true) },
        onRequestMappingFilters = component::mapFilters,
        filterList = component.filterList,
        updateOrder = component::updateOrder,
        updateFilter = component::updateFilter,
        removeAt = component::removeFilterAtIndex,
        addFilter = component::addFilter,
        filterTemplateCreationSheetComponent = component.filterTemplateCreationSheetComponent,
        addFilterSheetComponent = component.addFiltersSheetComponent,
    )

    DrawEditOption(
        addFiltersSheetComponent = component.addFiltersSheetComponent,
        filterTemplateCreationSheetComponent = component.filterTemplateCreationSheetComponent,
        onRequestFiltering = component::filter,
        visible = showDrawing,
        onDismiss = {
            showDrawing = false
            component.clearDrawing()
        },
        useScaffold = isPortrait,
        bitmap = component.previewBitmap,
        onGetBitmap = {
            component.updateBitmapAfterEditing(it, true)
            component.clearDrawing()
        },
        undo = component::undoDraw,
        redo = component::redoDraw,
        paths = component.drawPaths,
        lastPaths = component.drawLastPaths,
        undonePaths = component.drawUndonePaths,
        addPath = component::addPathToDrawList,
        drawMode = component.drawMode,
        onUpdateDrawMode = component::updateDrawMode,
        drawPathMode = component.drawPathMode,
        onUpdateDrawPathMode = component::updateDrawPathMode,
        drawLineStyle = component.drawLineStyle,
        onUpdateDrawLineStyle = component::updateDrawLineStyle,
        helperGridParams = component.helperGridParams,
        onUpdateHelperGridParams = component::updateHelperGridParams,
    )

    ToneCurvesEditOption(
        visible = showApplyCurves,
        onDismiss = { showApplyCurves = false },
        useScaffold = isPortrait,
        bitmap = component.previewBitmap,
        editorState = component.imageCurvesEditorState,
        onResetState = component::resetImageCurvesEditorState,
        onGetBitmap = { component.updateBitmapAfterEditing(it, true) },
    )
}

@Composable
private fun SingleEditResizePanel(
    component: SingleEditComponent,
) {
    val sizeLabel = stringResource(CoreRes.string.just_size)
    val typeLabel = stringResource(CoreRes.string.resize_type)
    val scaleModeLabel = stringResource(CoreRes.string.scale_mode)
    val subTabs = remember(sizeLabel, typeLabel, scaleModeLabel) {
        listOf(
            EditorPanelTab(id = "size", label = sizeLabel),
            EditorPanelTab(id = "type", label = typeLabel),
            EditorPanelTab(id = "scale_mode", label = scaleModeLabel),
        )
    }

    EditorPagedPanel(
        tabs = subTabs,
        userScrollEnabled = false,
    ) { page ->
        when (page) {
            0 -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PresetSelector(
                        value = component.presetSelected,
                        includeTelegramOption = true,
                        includeAspectRatioOption = true,
                        onValueChange = component::setPreset,
                    )
                    ResizeImageField(
                        imageInfo = component.imageInfo,
                        originalSize = component.originalSize,
                        onHeightChange = component::updateHeight,
                        onWidthChange = component::updateWidth,
                        showWarning = component.showWarning,
                    )
                }
            }

            1 -> {
                ResizeTypeSelector(
                    enabled = component.bitmap != null,
                    value = component.imageInfo.resizeType,
                    onValueChange = component::setResizeType,
                    showHeader = false,
                )
            }

            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ScaleModeSelector(
                        value = component.imageInfo.imageScaleMode,
                        onValueChange = component::setImageScaleMode,
                        title = {},
                    )
                }
            }
        }
    }
}

@Composable
private fun SingleEditTransformPanel(
    component: SingleEditComponent,
    onEditExif: () -> Unit,
    onCrop: () -> Unit,
    onFilter: () -> Unit,
    onDraw: () -> Unit,
    onApplyCurves: () -> Unit,
) {
    val tabLabel = stringResource(CoreRes.string.edit)
    val preset = component.presetSelected

    EditorPagedPanel(
        tabs = remember(tabLabel) { listOf(EditorPanelTab(id = TAB_EDIT, label = tabLabel)) },
        userScrollEnabled = false,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ImageTransformBar(
                onEditExif = onEditExif,
                imageFormat = component.imageInfo.imageFormat,
                onRotateLeft = component::rotateBitmapLeft,
                onFlip = component::flipImage,
                onRotateRight = component::rotateBitmapRight,
                canRotate = !(preset is Preset.AspectRatio && preset.ratio != 1f),
            )
            ImageExtraTransformBar(
                onCrop = onCrop,
                onFilter = onFilter,
                onDraw = onDraw,
                onApplyCurves = onApplyCurves,
            )
        }
    }
}

@Composable
private fun SingleEditSizeChip(
    originalSize: Long,
    compressedSize: Long,
    modifier: Modifier = Modifier,
) {
    val originalHuman = rememberHumanFileSize(originalSize)
    val compressedHuman = rememberHumanFileSize(compressedSize)
    val text = if (originalSize > 0L) "$originalHuman → $compressedHuman" else compressedHuman

    GlassSurface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        style = GlassStyle.Thin,
        color = MaterialTheme.colorScheme.secondaryContainer,
        borderWidth = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}
