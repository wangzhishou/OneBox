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

package com.wanbaohe.resizeconvert.presentation

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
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
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportMetadataPolicy
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportSummary
import com.t8rin.imagetoolbox.core.domain.image.export.imageExportConfigOf
import com.t8rin.imagetoolbox.core.domain.image.export.toQuality
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.image.model.Preset
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.R as CoreRes
import com.t8rin.imagetoolbox.core.resources.icons.AddPhotoAlt
import com.t8rin.imagetoolbox.core.resources.icons.ImageEdit
import com.t8rin.imagetoolbox.core.resources.icons.ImageReset
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAspectRatio
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCompare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDownload
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowUp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRotateRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTune
import com.t8rin.imagetoolbox.core.resources.icons.line.LineZoomIn
import com.t8rin.imagetoolbox.feature.compare.presentation.components.CompareSheet
import com.wanbaohe.base.ui.button.PrimaryButton
import com.wanbaohe.core.ui.utils.content_pickers.Picker
import com.wanbaohe.core.ui.utils.content_pickers.rememberImagePicker
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.utils.helper.ImageUtils.rememberHumanFileSize
import com.wanbaohe.core.ui.utils.helper.isPortraitOrientationAsState
import com.wanbaohe.core.ui.widget.buttons.ShowOriginalButton
import com.wanbaohe.core.ui.widget.controls.ImageTransformBar
import com.wanbaohe.core.ui.widget.controls.ResizeImageField
import com.wanbaohe.core.ui.widget.controls.resize_group.ResizeTypeSelector
import com.wanbaohe.core.ui.widget.controls.selection.PresetSelector
import com.wanbaohe.core.ui.widget.controls.selection.ScaleModeHelpButton
import com.wanbaohe.core.ui.widget.controls.selection.ScaleModeSelector
import com.wanbaohe.core.ui.widget.controls.selection.rememberScaleModeHelpState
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
import com.wanbaohe.core.ui.widget.export.rememberExportSaveLocationState
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.image.AutoFilePicker
import com.wanbaohe.core.ui.widget.image.ImageNotPickedWidget
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.modifier.detectSwipes
import com.wanbaohe.core.ui.widget.other.BoxAnimatedVisibility
import com.wanbaohe.core.ui.widget.sheets.EditExifSheet
import com.wanbaohe.core.ui.widget.sheets.PickImageFromUrisSheet
import com.wanbaohe.core.ui.widget.sheets.ProcessImagesPreferenceSheet
import com.wanbaohe.core.ui.widget.sheets.ZoomModalSheet
import com.wanbaohe.core.ui.widget.utils.AutoContentBasedColors
import com.wanbaohe.resizeconvert.presentation.screenLogic.ResizeAndConvertComponent

private const val TAB_SIZE = "size"
private const val TAB_TRANSFORM = "transform"
private const val TAB_SCALE = "scale"

@Composable
fun ResizeAndConvertContent(
    component: ResizeAndConvertComponent,
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val showConfetti: () -> Unit = AppToastHost::showConfetti

    AutoContentBasedColors(component.bitmap)

    val imagePicker = rememberImagePicker(picker = Picker.Multiple) { uris: List<Uri> ->
        component.updateUris(
            uris = uris,
            onFailure = AppToastHost::showFailureToast,
        )
    }

    AutoFilePicker(
        onAutoPick = imagePicker::pickImage,
        isPickedAlready = !component.initialUris.isNullOrEmpty(),
    )

    val immersiveModeState = rememberImmersiveModeState()
    var showOriginal by rememberSaveable { mutableStateOf(false) }
    val displayBitmap = if (showOriginal) component.bitmap else (component.previewBitmap ?: component.bitmap)
    val safeImageBitmap = rememberSafeImageBitmap(displayBitmap)

    var activeBottomTab by rememberSaveable { mutableStateOf<String?>(TAB_SIZE) }
    var floatingBarExpanded by rememberSaveable { mutableStateOf(true) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showResetDialog by rememberSaveable { mutableStateOf(false) }
    var showPickImageFromUrisSheet by rememberSaveable { mutableStateOf(false) }
    var showEditExifDialog by rememberSaveable { mutableStateOf(false) }
    var showExitDialog by rememberSaveable { mutableStateOf(false) }
    var showZoomSheet by rememberSaveable { mutableStateOf(false) }
    var showCompareSheet by rememberSaveable { mutableStateOf(false) }
    var showExportSheet by rememberSaveable { mutableStateOf(false) }
    var editSheetData by remember { mutableStateOf<List<Uri>>(emptyList()) }
    val saveLocation = rememberExportSaveLocationState()

    val uris = component.uris.orEmpty()
    val hasImage = component.bitmap != null
    val isExportEnabled = hasImage && !component.isSaving
    val currentImageIndex = remember(uris, component.selectedUri) {
        uris.indexOf(component.selectedUri).takeIf { it >= 0 } ?: 0
    }

    val collapsePanel: () -> Unit = {
        keyboardController?.hide()
        activeBottomTab = null
    }

    val onBack: () -> Unit = {
        when {
            hasImage && activeBottomTab != null -> collapsePanel()
            hasImage && component.haveChanges -> showExitDialog = true
            else -> component.onGoBack()
        }
    }

    val keyboardBottomPadding = with(LocalDensity.current) {
        WindowInsets.ime.getBottom(this).toDp()
    }

    val bottomTabs = listOf(
        GlassEditorTab(
            id = TAB_SIZE,
            label = stringResource(CoreRes.string.just_size),
            icon = CoreIcons.Outlined.LineAspectRatio,
        ),
        GlassEditorTab(
            id = TAB_TRANSFORM,
            label = stringResource(CoreRes.string.transformations),
            icon = CoreIcons.Outlined.LineRotateRight,
        ),
        GlassEditorTab(
            id = TAB_SCALE,
            label = stringResource(CoreRes.string.scale_mode),
            icon = CoreIcons.Outlined.LineTune,
        ),
    )

    BaseScreen(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = keyboardBottomPadding),
        title = stringResource(CoreRes.string.resize_and_convert),
        onGoBack = onBack,
        showNavigationBarsPadding = false,
        isShowDefaultActions = false,
        immersiveModeState = immersiveModeState,
        actions = {
            if (hasImage) {
                Box {
                    GlassIconButton(onClick = { showMoreMenu = true }) {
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
                            enabled = isExportEnabled,
                            onClick = {
                                showMoreMenu = false
                                component.performSharing(showConfetti)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(CoreRes.string.copy)) },
                            leadingIcon = {
                                Icon(CoreIcons.Outlined.LineCopy, contentDescription = null)
                            },
                            enabled = isExportEnabled,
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
                            enabled = isExportEnabled,
                            onClick = {
                                showMoreMenu = false
                                component.cacheImages { editSheetData = it }
                            },
                        )
                        if (component.previewBitmap != null && component.shouldShowPreview) {
                            DropdownMenuItem(
                                text = { Text(stringResource(CoreRes.string.compare)) },
                                leadingIcon = {
                                    Icon(CoreIcons.Outlined.LineCompare, contentDescription = null)
                                },
                                onClick = {
                                    showMoreMenu = false
                                    showCompareSheet = true
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(CoreRes.string.reset_image)) },
                            leadingIcon = {
                                Icon(CoreIcons.Rounded.ImageReset, contentDescription = null)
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
                    ImageNotPickedWidget(onPickImage = imagePicker::pickImage)
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .detectSwipes(
                        onSwipeRight = component::selectLeftUri,
                        onSwipeLeft = component::selectRightUri,
                    ),
            ) {
                ZoomableImagePreview(
                    imageBitmap = safeImageBitmap,
                    isLoading = component.isImageLoading,
                    isImmersive = immersiveModeState.isImmersive,
                    contentPadding = PaddingValues(0.dp),
                    onTap = {
                        if (activeBottomTab != null) {
                            collapsePanel()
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
                        if (uris.size > 1) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .padding(start = 6.dp)
                                    .clip(ShapeDefaults.circle)
                                    .background(MaterialTheme.colorScheme.secondaryContainer)
                                    .clickable { showPickImageFromUrisSheet = true }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = "${currentImageIndex + 1}/${uris.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                        }

                        ShowOriginalButton(
                            canShow = component.canShow(),
                            onStateChange = { showOriginal = it },
                        )

                        if (component.previewBitmap != null && component.shouldShowPreview) {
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
                            onClick = imagePicker::pickImage,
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
                    visible = component.imageInfo.sizeInBytes > 0 && immersiveModeState.isUiVisible,
                    enter = fadeIn() + slideInVertically { it / 2 },
                    exit = fadeOut() + slideOutVertically { it / 2 },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp),
                ) {
                    ResizeFileSizeChip(
                        imageSize = component.imageInfo.sizeInBytes.toLong(),
                        isLoading = component.isImageLoading,
                    )
                }
            }

            AnimatedVisibility(visible = immersiveModeState.isUiVisible) {
                GlassEditorBottomChrome(
                    tabs = bottomTabs,
                    activeTabId = activeBottomTab,
                    onTabClick = { tabId ->
                        if (activeBottomTab == tabId) {
                            collapsePanel()
                        } else {
                            activeBottomTab = tabId
                        }
                    },
                    maxPanelHeight = 260.dp,
                    trailingAction = {
                        PrimaryButton(
                            text = stringResource(CoreRes.string.save),
                            enable = isExportEnabled,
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
                            TAB_SIZE -> ResizeSizePanel(component = component)
                            TAB_TRANSFORM -> ResizeTransformPanel(
                                component = component,
                                onEditExif = { showEditExifDialog = true },
                                onResetExifDialog = { showEditExifDialog = false },
                            )
                            TAB_SCALE -> ResizeScalePanel(component = component)
                        }
                    },
                )
            }
        }
    }

    val exportItemCount = uris.size.coerceAtLeast(1)
    val exportConfig = imageExportConfigOf(
        format = component.imageInfo.imageFormat,
        quality = component.imageInfo.quality,
        keepExif = component.keepExif,
    )
    ImageExportSheet(
        visible = showExportSheet,
        config = exportConfig,
        capabilities = ImageExportCapabilities(
            formats = ImageFormat.entries,
            supportsSaveLocation = true,
            metadataPolicies = if (exportItemCount > 1) {
                listOf(
                    ImageExportMetadataPolicy.RemoveAll,
                    ImageExportMetadataPolicy.KeepAll,
                )
            } else {
                emptyList()
            },
            respectOverwriteLock = true,
        ),
        summary = ImageExportSummary(
            itemCount = exportItemCount,
            width = (component.imageInfo.width.takeIf { it > 0 } ?: component.originalSize?.width)
                .takeIf { exportItemCount == 1 },
            height = (component.imageInfo.height.takeIf { it > 0 } ?: component.originalSize?.height)
                .takeIf { exportItemCount == 1 },
            sourceSizeBytes = component.selectedUri?.fileSize(context)?.takeIf { exportItemCount == 1 },
        ),
        estimateBitmap = component.previewBitmap.takeIf { exportItemCount == 1 },
        saveLocation = saveLocation.displayName,
        onChooseSaveLocation = saveLocation.choose,
        onConfigChange = { updated ->
            if (updated.format != component.imageInfo.imageFormat) {
                component.setImageFormat(updated.format)
            }
            val nextQuality = updated.toQuality()
            if (nextQuality != component.imageInfo.quality) {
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
            component.saveBitmaps(
                oneTimeSaveLocationUri = saveLocation.uri,
                onComplete = component::parseSaveResults,
            )
        },
        onShare = {
            showExportSheet = false
            component.performSharing(showConfetti)
        },
        saveEnabled = isExportEnabled,
        shareEnabled = isExportEnabled,
    )

    CompareSheet(
        data = component.bitmap to component.previewBitmap,
        visible = showCompareSheet,
        onDismiss = { showCompareSheet = false },
    )

    ZoomModalSheet(
        data = component.previewBitmap,
        visible = showZoomSheet,
        onDismiss = { showZoomSheet = false },
    )

    ResetDialog(
        visible = showResetDialog,
        onDismiss = { showResetDialog = false },
        onReset = component::resetValues,
    )

    val transformations by remember(component.imageInfo, component.presetSelected) {
        derivedStateOf(component::getTransformations)
    }

    val isPortrait by isPortraitOrientationAsState()
    PickImageFromUrisSheet(
        transformations = transformations,
        visible = showPickImageFromUrisSheet,
        onDismiss = { showPickImageFromUrisSheet = false },
        uris = component.uris,
        selectedUri = component.selectedUri,
        onUriPicked = { uri ->
            component.updateSelectedUri(
                uri = uri,
                onFailure = AppToastHost::showFailureToast,
            )
        },
        onUriRemoved = { uri ->
            component.updateUrisSilently(removedUri = uri)
        },
        columns = if (isPortrait) 2 else 4,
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

    ExitWithoutSavingDialog(
        onExit = component.onGoBack,
        onDismiss = { showExitDialog = false },
        visible = showExitDialog,
    )

    LoadingDialog(
        visible = component.isSaving,
        done = component.done,
        left = component.uris?.size ?: 1,
        onCancelLoading = component::cancelSaving,
    )
}

@Composable
private fun ResizeSizePanel(
    component: ResizeAndConvertComponent,
) {
    val sizeLabel = stringResource(CoreRes.string.just_size)
    val presetLabel = stringResource(CoreRes.string.presets)
    val subTabs = remember(sizeLabel, presetLabel) {
        listOf(
            EditorPanelTab(id = "dimensions", label = sizeLabel),
            EditorPanelTab(id = "presets", label = presetLabel),
        )
    }
    EditorPagedPanel(
        tabs = subTabs,
        userScrollEnabled = false,
    ) { page ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when (page) {
                0 -> ResizeImageField(
                    imageInfo = component.imageInfo,
                    originalSize = component.originalSize,
                    onHeightChange = component::updateHeight,
                    onWidthChange = component::updateWidth,
                    showWarning = component.showWarning,
                )
                else -> PresetSelector(
                    value = component.presetSelected,
                    includeTelegramOption = true,
                    includeAspectRatioOption = true,
                    onValueChange = component::updatePreset,
                )
            }
        }
    }
}

@Composable
private fun ResizeTransformPanel(
    component: ResizeAndConvertComponent,
    onEditExif: () -> Unit,
    onResetExifDialog: () -> Unit,
) {
    val tabLabel = stringResource(CoreRes.string.transformations)
    val preset = component.presetSelected
    val oneUri = component.uris?.size == 1
    LaunchedEffect(oneUri) {
        if (!oneUri) {
            onResetExifDialog()
            component.updateExif(null)
        }
    }
    EditorPagedPanel(
        tabs = remember(tabLabel) { listOf(EditorPanelTab(id = TAB_TRANSFORM, label = tabLabel)) },
        userScrollEnabled = false,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (oneUri) {
                ImageTransformBar(
                    onEditExif = onEditExif,
                    onRotateLeft = component::rotateLeft,
                    onFlip = component::flip,
                    imageFormat = component.imageInfo.imageFormat,
                    onRotateRight = component::rotateRight,
                    canRotate = !(preset is Preset.AspectRatio && preset.ratio != 1f),
                )
            } else {
                ImageTransformBar(
                    onRotateLeft = component::rotateLeft,
                    onFlip = component::flip,
                    onRotateRight = component::rotateRight,
                    canRotate = !(preset is Preset.AspectRatio && preset.ratio != 1f),
                )
            }
        }
    }
}

@Composable
private fun ResizeScalePanel(
    component: ResizeAndConvertComponent,
) {
    val resizeTypeLabel = stringResource(CoreRes.string.resize_type)
    val scaleModeLabel = stringResource(CoreRes.string.scale_mode)
    val subTabs = remember(resizeTypeLabel, scaleModeLabel) {
        listOf(
            EditorPanelTab(id = "resize_type", label = resizeTypeLabel),
            EditorPanelTab(id = "scale_mode", label = scaleModeLabel),
        )
    }
    val helpState = rememberScaleModeHelpState()
    EditorPagedPanel(
        tabs = subTabs,
        userScrollEnabled = false,
        trailingHeaderContent = { ScaleModeHelpButton(state = helpState) },
    ) { page ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when (page) {
                0 -> ResizeTypeSelector(
                    enabled = component.bitmap != null,
                    value = component.imageInfo.resizeType,
                    onValueChange = component::setResizeType,
                )
                else -> ScaleModeSelector(
                    modifier = Modifier.fillMaxWidth(),
                    value = component.imageInfo.imageScaleMode,
                    onValueChange = component::setImageScaleMode,
                    flatInPanel = true,
                    helpState = helpState,
                    title = {},
                )
            }
        }
    }
}

@Composable
private fun ResizeFileSizeChip(
    imageSize: Long,
    isLoading: Boolean,
    modifier: Modifier = Modifier,
) {
    val humanSize = rememberHumanFileSize(imageSize)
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
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(12.dp),
                    strokeWidth = 1.5.dp,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            } else {
                Icon(
                    imageVector = CoreIcons.Outlined.LineDownload,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            Text(
                text = if (isLoading) stringResource(CoreRes.string.loading) else humanSize,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}
