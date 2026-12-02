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

package com.wanbaohe.weightresize.presentation

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.common.R as CommonR
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.ImagePickerList
import com.shifenmiao.common.ui.ZoomableImagePreview
import com.shifenmiao.common.ui.rememberImmersiveModeState
import com.shifenmiao.common.ui.rememberSafeImageBitmap
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportCapabilities
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportCompressionControl
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportConfig
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportMetadataPolicy
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportSummary
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.R as CoreRes
import com.t8rin.imagetoolbox.core.resources.icons.AddPhotoAlt
import com.t8rin.imagetoolbox.core.resources.icons.ImageEdit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAlbum
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAspectRatio
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDownload
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowUp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTune
import com.t8rin.imagetoolbox.core.resources.icons.line.LineZoomIn
import com.wanbaohe.base.ui.button.PrimaryButton
import com.wanbaohe.core.ui.utils.content_pickers.Picker
import com.wanbaohe.core.ui.utils.content_pickers.rememberImagePicker
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.utils.helper.ImageUtils.rememberHumanFileSize
import com.wanbaohe.core.ui.utils.helper.isPortraitOrientationAsState
import com.wanbaohe.core.ui.widget.controls.SaveExifWidget
import com.wanbaohe.core.ui.widget.controls.selection.ScaleModeSelector
import com.wanbaohe.core.ui.widget.dialogs.ExitWithoutSavingDialog
import com.wanbaohe.core.ui.widget.dialogs.LoadingDialog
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
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.modifier.detectSwipes
import com.wanbaohe.core.ui.widget.other.BoxAnimatedVisibility
import com.wanbaohe.core.ui.widget.sheets.PickImageFromUrisSheet
import com.wanbaohe.core.ui.widget.sheets.ProcessImagesPreferenceSheet
import com.wanbaohe.core.ui.widget.sheets.ZoomModalSheet
import com.wanbaohe.core.ui.widget.utils.AutoContentBasedColors
import com.wanbaohe.weightresize.presentation.components.CompressControlPanel
import com.wanbaohe.weightresize.presentation.components.ImageFormatAlert
import com.wanbaohe.weightresize.presentation.screenLogic.WeightResizeComponent

private const val TAB_COMPRESS = "compress"
private const val TAB_MODE = "mode"
private const val TAB_IMAGES = "images"

@Composable
fun WeightResizeContent(
    component: WeightResizeComponent,
) {
    val showConfetti: () -> Unit = AppToastHost::showConfetti

    AutoContentBasedColors(component.bitmap)

    val imagePicker = rememberImagePicker(picker = Picker.Multiple) { uris: List<Uri> ->
        component.updateUris(uris = uris, onFailure = AppToastHost::showFailureToast)
    }

    AutoFilePicker(
        onAutoPick = imagePicker::pickImage,
        isPickedAlready = !component.initialUris.isNullOrEmpty(),
    )

    val immersiveModeState = rememberImmersiveModeState()
    val safeImageBitmap = rememberSafeImageBitmap(component.previewBitmap)
    val imageListState = rememberLazyListState()

    var activeBottomTab by rememberSaveable { mutableStateOf<String?>(TAB_COMPRESS) }
    var floatingBarExpanded by rememberSaveable { mutableStateOf(true) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showExportSheet by rememberSaveable { mutableStateOf(false) }
    var showZoomSheet by rememberSaveable { mutableStateOf(false) }
    var showPickImageFromUrisSheet by rememberSaveable { mutableStateOf(false) }
    var showExitDialog by rememberSaveable { mutableStateOf(false) }
    var saveLocationUri by rememberSaveable { mutableStateOf<String?>(null) }
    var editSheetData by remember { mutableStateOf<List<Uri>>(emptyList()) }

    val saveLocationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        saveLocationUri = uri?.toString() ?: saveLocationUri
    }

    val uris = component.uris.orEmpty()
    val hasImage = component.bitmap != null
    val currentImageIndex = remember(uris, component.selectedUri) {
        uris.indexOf(component.selectedUri).takeIf { it >= 0 } ?: 0
    }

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
            id = TAB_COMPRESS,
            label = stringResource(CoreRes.string.compression_type),
            icon = CoreIcons.Outlined.LineTune,
        ),
        GlassEditorTab(
            id = TAB_MODE,
            label = stringResource(CoreRes.string.scale_mode),
            icon = CoreIcons.Outlined.LineAspectRatio,
        ),
        GlassEditorTab(
            id = TAB_IMAGES,
            label = if (uris.isNotEmpty()) {
                stringResource(CommonR.string.common_selected_images_count, uris.size)
            } else {
                stringResource(CommonR.string.common_selected_images)
            },
            icon = CoreIcons.Outlined.LineAlbum,
        ),
    )

    BaseScreen(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = keyboardBottomPadding),
        title = stringResource(CoreRes.string.by_bytes_resize),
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
                            enabled = component.canSave,
                            onClick = {
                                showMoreMenu = false
                                component.shareBitmaps(showConfetti)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(CoreRes.string.copy)) },
                            leadingIcon = {
                                Icon(CoreIcons.Outlined.LineCopy, contentDescription = null)
                            },
                            enabled = component.canSave,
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
                            enabled = component.canSave,
                            onClick = {
                                showMoreMenu = false
                                component.cacheImages { editSheetData = it }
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
                    visible = component.imageSize > 0 && immersiveModeState.isUiVisible,
                    enter = fadeIn() + slideInVertically { it / 2 },
                    exit = fadeOut() + slideOutVertically { it / 2 },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp),
                ) {
                    FileSizeChip(
                        imageSize = component.imageSize,
                        isLoading = component.isImageLoading,
                    )
                }
            }

            AnimatedVisibility(visible = immersiveModeState.isUiVisible) {
                GlassEditorBottomChrome(
                    tabs = bottomTabs,
                    activeTabId = activeBottomTab,
                    onTabClick = { tabId ->
                        activeBottomTab = if (activeBottomTab == tabId) null else tabId
                    },
                    maxPanelHeight = 250.dp,
                    trailingAction = {
                        PrimaryButton(
                            text = stringResource(CoreRes.string.save),
                            enable = component.canSave && !component.isSaving,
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
                            TAB_COMPRESS -> WeightCompressPanel(component = component)
                            TAB_MODE -> WeightModePanel(component = component)
                            TAB_IMAGES -> WeightImagesPanel(
                                uris = uris,
                                currentImageIndex = currentImageIndex,
                                listState = imageListState,
                                onSelectImage = { index ->
                                    uris.getOrNull(index)?.let { uri ->
                                        component.updateSelectedUri(
                                            uri = uri,
                                            onFailure = AppToastHost::showFailureToast,
                                        )
                                    }
                                },
                                onPickImages = imagePicker::pickImage,
                                onRemoveImage = { uri ->
                                    component.updateUrisSilently(removedUri = uri)
                                },
                            )
                        }
                    },
                )
            }
        }
    }

    val supportedFormats = remember {
        ImageFormat.entries.filterNot { it is ImageFormat.Png.Lossy }
    }
    val exportConfig = ImageExportConfig(
        format = component.imageFormat,
        compressionControl = ImageExportCompressionControl.TargetFileSize,
        maxFileSizeBytes = component.maxBytes.takeIf { it > 0L },
        metadataPolicy = if (component.keepExif) {
            ImageExportMetadataPolicy.KeepAll
        } else {
            ImageExportMetadataPolicy.RemoveAll
        },
    )

    ImageExportSheet(
        visible = showExportSheet,
        config = exportConfig,
        capabilities = ImageExportCapabilities(
            formats = supportedFormats,
            supportsSaveLocation = true,
            metadataPolicies = listOf(
                ImageExportMetadataPolicy.RemoveAll,
                ImageExportMetadataPolicy.KeepAll,
            ),
        ),
        summary = ImageExportSummary(
            itemCount = uris.size.coerceAtLeast(1),
            width = component.bitmap?.width?.takeIf { uris.size == 1 },
            height = component.bitmap?.height?.takeIf { uris.size == 1 },
            sourceSizeBytes = component.imageSize.takeIf { it > 0 && uris.size == 1 },
        ),
        saveLocation = saveLocationUri?.let {
            Uri.parse(it).lastPathSegment?.substringAfterLast(':')
        },
        onChooseSaveLocation = { saveLocationLauncher.launch(null) },
        onConfigChange = { updated ->
            if (updated.format != component.imageFormat) {
                component.setImageFormat(updated.format)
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
                oneTimeSaveLocationUri = saveLocationUri,
                onResult = component::parseSaveResults,
            )
        },
        onShare = {
            showExportSheet = false
            component.shareBitmaps(showConfetti)
        },
        saveEnabled = component.canSave && !component.isSaving,
        shareEnabled = component.canSave && !component.isSaving,
        content = if (!component.imageFormat.canChangeCompressionValue) {
            {
                ImageFormatAlert(
                    format = component.imageFormat,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        } else {
            null
        },
    )

    ZoomModalSheet(
        data = component.previewBitmap,
        visible = showZoomSheet,
        onDismiss = { showZoomSheet = false },
    )

    val isPortrait by isPortraitOrientationAsState()
    PickImageFromUrisSheet(
        transformations = emptyList(),
        visible = showPickImageFromUrisSheet,
        onDismiss = { showPickImageFromUrisSheet = false },
        uris = uris,
        selectedUri = component.selectedUri,
        onUriPicked = { uri ->
            component.updateSelectedUri(uri = uri, onFailure = AppToastHost::showFailureToast)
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
}

@Composable
private fun WeightCompressPanel(
    component: WeightResizeComponent,
) {
    val tabLabel = stringResource(CoreRes.string.compression_type)
    EditorPagedPanel(
        tabs = remember(tabLabel) { listOf(EditorPanelTab(id = TAB_COMPRESS, label = tabLabel)) },
        userScrollEnabled = false,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AnimatedVisibility(visible = !component.imageFormat.canChangeCompressionValue) {
                ImageFormatAlert(
                    format = component.imageFormat,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            CompressControlPanel(
                enabled = component.bitmap != null,
                maxBytes = component.maxBytes,
                presetSelected = component.presetSelected,
                onMaxBytesChange = component::updateMaxBytes,
                onPresetChange = component::selectPreset,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun WeightModePanel(
    component: WeightResizeComponent,
) {
    val scaleLabel = stringResource(CoreRes.string.scale_mode)
    val settingsLabel = stringResource(CoreRes.string.settings)
    val subTabs = remember(scaleLabel, settingsLabel) {
        listOf(
            EditorPanelTab(id = "scale", label = scaleLabel),
            EditorPanelTab(id = "settings", label = settingsLabel),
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
                0 -> ScaleModeSelector(
                    modifier = Modifier.fillMaxWidth(),
                    value = component.imageScaleMode,
                    onValueChange = component::setImageScaleMode,
                    title = {},
                )
                else -> SaveExifWidget(
                    modifier = Modifier.fillMaxWidth(),
                    imageFormat = component.imageFormat,
                    checked = component.keepExif,
                    onCheckedChange = component::setKeepExif,
                )
            }
        }
    }
}

@Composable
private fun WeightImagesPanel(
    uris: List<Uri>,
    currentImageIndex: Int,
    listState: LazyListState,
    onSelectImage: (Int) -> Unit,
    onPickImages: () -> Unit,
    onRemoveImage: (Uri) -> Unit,
) {
    val tabLabel = if (uris.isNotEmpty()) {
        stringResource(CommonR.string.common_selected_images_count, uris.size)
    } else {
        stringResource(CommonR.string.common_selected_images)
    }
    EditorPagedPanel(
        tabs = remember(tabLabel) { listOf(EditorPanelTab(id = TAB_IMAGES, label = tabLabel)) },
        userScrollEnabled = false,
    ) {
        ImagePickerList(
            selectedUris = uris,
            currentIndex = currentImageIndex,
            onImageSelected = onSelectImage,
            onAddClick = onPickImages,
            onAddLongClick = onPickImages,
            onRemoveClick = onRemoveImage,
            modifier = Modifier
                .fillMaxWidth()
                .height(80.dp),
            listState = listState,
        )
    }
}

@Composable
private fun FileSizeChip(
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
