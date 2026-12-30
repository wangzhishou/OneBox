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

package com.wanbaohe.editexif.presentation

import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexJustifyContent
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.R as CommonR
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.ImagePickerList
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.R as CoreRes
import com.t8rin.imagetoolbox.core.resources.icons.AddPhotoAlt
import com.t8rin.imagetoolbox.core.resources.icons.Exif
import com.t8rin.imagetoolbox.core.resources.icons.ImageEdit
import com.t8rin.imagetoolbox.core.resources.icons.MiniEdit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAddCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteExif
import com.t8rin.imagetoolbox.core.resources.icons.line.LineEditExif
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFolder
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineZoomIn
import com.t8rin.imagetoolbox.core.utils.fileSize
import com.t8rin.imagetoolbox.core.utils.getString
import com.wanbaohe.core.ui.utils.content_pickers.Picker
import com.wanbaohe.core.ui.utils.content_pickers.rememberImagePicker
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.utils.helper.ImageUtils.localizedName
import com.wanbaohe.core.ui.utils.helper.ImageUtils.rememberFileSize
import com.wanbaohe.core.ui.utils.helper.ImageUtils.rememberHumanFileSize
import com.wanbaohe.core.ui.utils.helper.isPortraitOrientationAsState
import com.wanbaohe.core.ui.widget.controls.FormatExifWarning
import com.wanbaohe.core.ui.widget.dialogs.ExitWithoutSavingDialog
import com.wanbaohe.core.ui.widget.dialogs.LoadingDialog
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.export.rememberExportSaveLocationState
import com.wanbaohe.core.ui.widget.glass.GlassAssistChip
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassInputChip
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.image.AutoFilePicker
import com.wanbaohe.core.ui.widget.image.ImageNotPickedWidget
import com.wanbaohe.core.ui.widget.image.Picture
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.navigation.BottomNavItem
import com.wanbaohe.core.ui.widget.navigation.BottomNavigationBar
import com.wanbaohe.core.ui.widget.preferences.PreferenceItem
import com.wanbaohe.core.ui.widget.sheets.AddExifSheet
import com.wanbaohe.core.ui.widget.sheets.EditExifSheet
import com.wanbaohe.core.ui.widget.sheets.PickImageFromUrisSheet
import com.wanbaohe.core.ui.widget.sheets.ProcessImagesPreferenceSheet
import com.wanbaohe.core.ui.widget.sheets.ZoomModalSheet
import com.wanbaohe.core.ui.widget.system.OneBoxPillButton
import com.wanbaohe.core.ui.widget.utils.AutoContentBasedColors
import com.wanbaohe.editexif.presentation.screenLogic.EditExifComponent

@Composable
fun EditExifContent(
    component: EditExifComponent,
) {
    var selectedTab by rememberSaveable { mutableStateOf(component.initialTab) }

    when (selectedTab) {
        ExifToolsTab.EDIT -> AutoContentBasedColors(component.uri)
        ExifToolsTab.DELETE -> AutoContentBasedColors(component.deleteBitmap)
    }

    val editImagePicker = rememberImagePicker(onSuccess = component::setUri)
    val pickEditImage = editImagePicker::pickImage

    val deleteImagePicker = rememberImagePicker(picker = Picker.Multiple) { uris: List<Uri> ->
        component.updateDeleteUris(
            uris = uris,
            onFailure = AppToastHost::showFailureToast,
        )
    }
    val pickDeleteImages = deleteImagePicker::pickImage

    AutoFilePicker(
        onAutoPick = {
            when (component.initialTab) {
                ExifToolsTab.EDIT -> pickEditImage()
                ExifToolsTab.DELETE -> pickDeleteImages()
            }
        },
        isPickedAlready = component.initialUri != null || !component.initialUris.isNullOrEmpty(),
    )

    var showMoreMenu by remember { mutableStateOf(false) }
    var showZoomSheet by rememberSaveable { mutableStateOf(false) }
    var showEditExifDialog by rememberSaveable { mutableStateOf(false) }
    var showExifSelection by rememberSaveable { mutableStateOf(false) }
    var showPickImageFromUrisSheet by rememberSaveable { mutableStateOf(false) }
    var showExitDialog by rememberSaveable { mutableStateOf(false) }
    var editSheetData by remember { mutableStateOf<List<Uri>>(emptyList()) }
    val saveLocation = rememberExportSaveLocationState()

    val hasEditImage = component.uri != Uri.EMPTY
    val deleteUris = component.deleteUris.orEmpty()
    val hasDeleteData = deleteUris.isNotEmpty()
    val hasActiveData = when (selectedTab) {
        ExifToolsTab.EDIT -> hasEditImage
        ExifToolsTab.DELETE -> hasDeleteData
    }
    val isExportEnabled = hasActiveData && !component.isSaving

    val onBack: () -> Unit = {
        val shouldWarn = (hasEditImage || hasDeleteData) && component.haveChanges
        if (shouldWarn) {
            showExitDialog = true
        } else {
            component.onGoBack()
        }
    }

    val keyboardBottomPadding = with(LocalDensity.current) {
        WindowInsets.ime.getBottom(this).toDp()
    }

    val titleRes = when (selectedTab) {
        ExifToolsTab.EDIT -> CoreRes.string.edit_exif_screen
        ExifToolsTab.DELETE -> CoreRes.string.delete_exif
    }

    BaseScreen(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = keyboardBottomPadding),
        title = stringResource(titleRes),
        onGoBack = onBack,
        showNavigationBarsPadding = false,
        isShowDefaultActions = false,
        actions = {
            if (hasActiveData) {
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
                        val canShareOrCopy = when (selectedTab) {
                            ExifToolsTab.EDIT -> true
                            ExifToolsTab.DELETE -> component.deletePreviewBitmap != null
                        }
                        if (canShareOrCopy) {
                            DropdownMenuItem(
                                text = { Text(stringResource(CoreRes.string.share)) },
                                leadingIcon = {
                                    Icon(CoreIcons.Outlined.LineShare, contentDescription = null)
                                },
                                enabled = isExportEnabled,
                                onClick = {
                                    showMoreMenu = false
                                    when (selectedTab) {
                                        ExifToolsTab.EDIT -> component.shareBitmap(AppToastHost::showConfetti)
                                        ExifToolsTab.DELETE -> component.shareDeleteBitmaps(AppToastHost::showConfetti)
                                    }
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
                                    when (selectedTab) {
                                        ExifToolsTab.EDIT -> component.cacheCurrentImage(Clipboard::copy)
                                        ExifToolsTab.DELETE -> component.cacheCurrentDeleteImage(Clipboard::copy)
                                    }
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
                                    when (selectedTab) {
                                        ExifToolsTab.EDIT -> component.cacheCurrentImage {
                                            editSheetData = listOf(it)
                                        }

                                        ExifToolsTab.DELETE -> component.cacheDeleteImages {
                                            editSheetData = it
                                        }
                                    }
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(CoreRes.string.folder)) },
                            leadingIcon = {
                                Icon(CoreIcons.Outlined.LineFolder, contentDescription = null)
                            },
                            onClick = {
                                showMoreMenu = false
                                saveLocation.choose()
                            },
                        )
                    }
                }
            }
        },
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                modifier = Modifier.weight(1f),
                label = "exif_tools_tab",
            ) { tab ->
                when (tab) {
                    ExifToolsTab.EDIT -> EditExifTabContent(
                        component = component,
                        hasImage = hasEditImage,
                        isExportEnabled = hasEditImage && !component.isSaving,
                        onPickImage = pickEditImage,
                        onOpenZoom = { showZoomSheet = true },
                        onOpenEditExif = { showEditExifDialog = true },
                        onSave = {
                            component.saveBitmap(
                                oneTimeSaveLocationUri = saveLocation.uri,
                                onComplete = component::parseSaveResult,
                            )
                        },
                    )

                    ExifToolsTab.DELETE -> DeleteExifTabContent(
                        component = component,
                        uris = deleteUris,
                        isExportEnabled = hasDeleteData && !component.isSaving,
                        onPickImages = pickDeleteImages,
                        onOpenZoom = { showZoomSheet = true },
                        onOpenPickFromUris = { showPickImageFromUrisSheet = true },
                        onOpenTagSelection = { showExifSelection = true },
                        onSave = {
                            component.saveDeleteBitmaps(
                                oneTimeSaveLocationUri = saveLocation.uri,
                                onResult = component::parseSaveResults,
                            )
                        },
                    )
                }
            }

            ExifToolsBottomBar(
                currentTab = selectedTab,
                onSelect = {
                    component.carrySelectionTo(it)
                    selectedTab = it
                },
            )
        }
    }

    ZoomModalSheet(
        data = when (selectedTab) {
            ExifToolsTab.EDIT -> component.uri
            ExifToolsTab.DELETE -> component.deletePreviewBitmap
        },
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

    AddExifSheet(
        visible = showExifSelection,
        onDismiss = { showExifSelection = it },
        selectedTags = component.selectedDeleteTags,
        onTagSelected = component::addDeleteTag,
        isTagsRemovable = true,
        presentTags = component.currentDeleteTags,
    )

    val isPortrait by isPortraitOrientationAsState()
    PickImageFromUrisSheet(
        visible = showPickImageFromUrisSheet,
        onDismiss = { showPickImageFromUrisSheet = false },
        uris = component.deleteUris,
        selectedUri = component.selectedDeleteUri,
        onUriPicked = { uri ->
            component.updateSelectedDeleteUri(
                uri = uri,
                onFailure = AppToastHost::showFailureToast,
            )
        },
        onUriRemoved = { uri ->
            component.updateDeleteUrisSilently(removedUri = uri)
        },
        columns = if (isPortrait) 2 else 4,
    )

    ExitWithoutSavingDialog(
        onExit = component.onGoBack,
        onDismiss = { showExitDialog = false },
        visible = showExitDialog,
        title = stringResource(CoreRes.string.unsaved_changes),
    )

    if (selectedTab == ExifToolsTab.DELETE) {
        LoadingDialog(
            visible = component.isSaving,
            done = component.done,
            left = component.deleteUris?.size ?: 1,
            onCancelLoading = component::cancelSaving,
        )
    } else {
        LoadingDialog(
            visible = component.isSaving,
            onCancelLoading = component::cancelSaving,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditExifTabContent(
    component: EditExifComponent,
    hasImage: Boolean,
    isExportEnabled: Boolean,
    onPickImage: () -> Unit,
    onOpenZoom: () -> Unit,
    onOpenEditExif: () -> Unit,
    onSave: () -> Unit,
) {
    if (!hasImage) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (!component.isImageLoading) {
                ImageNotPickedWidget(onPickImage = onPickImage)
            }
        }
        return
    }

    val fileSize = rememberFileSize(component.uri)
    val humanSize = rememberHumanFileSize(fileSize)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.spaceSmall),
    ) {
        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            style = GlassStyle.Regular,
            shape = ShapeDefaults.extraLarge,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Picture(
                    model = component.uri,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(ShapeDefaults.small)
                        .clickable(onClick = onOpenZoom),
                    shape = ShapeDefaults.small,
                    contentScale = ContentScale.Crop,
                    isLoadingFromDifferentPlace = component.isImageLoading,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = component.imageFormat.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (fileSize > 0) {
                        Text(
                            text = humanSize,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                EnhancedIconButton(onClick = onOpenZoom) {
                    Icon(
                        imageVector = CoreIcons.Outlined.LineZoomIn,
                        contentDescription = stringResource(CoreRes.string.zoom),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                EnhancedIconButton(onClick = onPickImage) {
                    Icon(
                        imageVector = CoreIcons.Outlined.AddPhotoAlt,
                        contentDescription = stringResource(CoreRes.string.pick_image_alt),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        PreferenceItem(
            onClick = onOpenEditExif,
            modifier = Modifier.fillMaxWidth(),
            title = stringResource(CoreRes.string.edit_exif),
            subtitle = stringResource(CoreRes.string.edit_exif_tag),
            shape = ShapeDefaults.extraLarge,
            enabled = component.imageFormat.canWriteExif,
            onDisabledClick = {
                AppToastHost.showToast(
                    getString(CoreRes.string.image_exif_warning, component.imageFormat.title)
                )
            },
            startIcon = CoreIcons.Rounded.Exif,
            endIcon = CoreIcons.Rounded.MiniEdit,
        )

        FormatExifWarning(component.imageFormat)

        FlexBox(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            config = {
                wrap(FlexWrap.Wrap)
                justifyContent(FlexJustifyContent.End)
            },
        ) {
            OneBoxPillButton(
                text = stringResource(CoreRes.string.save),
                enabled = isExportEnabled,
                onClick = onSave,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                leadingIcon = {
                    Icon(
                        imageVector = CoreIcons.Outlined.LineSave,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.width(16.dp),
                    )
                },
            )
        }

        Spacer(Modifier.height(8.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DeleteExifTabContent(
    component: EditExifComponent,
    uris: List<Uri>,
    isExportEnabled: Boolean,
    onPickImages: () -> Unit,
    onOpenZoom: () -> Unit,
    onOpenPickFromUris: () -> Unit,
    onOpenTagSelection: () -> Unit,
    onSave: () -> Unit,
) {
    if (uris.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            ImageNotPickedWidget(onPickImage = onPickImages)
        }
        return
    }

    val context = LocalContext.current
    val imageListState = rememberLazyListState()
    val currentImageIndex = remember(uris, component.selectedDeleteUri) {
        uris.indexOf(component.selectedDeleteUri).takeIf { it >= 0 } ?: 0
    }
    val fileSize = rememberFileSize(component.selectedDeleteUri)
    val humanSize = rememberHumanFileSize(fileSize)
    val totalSize = remember(uris) { uris.sumOf { it.fileSize() ?: 0L } }
    val humanTotalSize = rememberHumanFileSize(totalSize)
    val sizeText = when {
        uris.size > 1 && totalSize > 0 ->
            "${stringResource(CoreRes.string.total_image_size, humanTotalSize)} · " +
                stringResource(CoreRes.string.current_image_size, humanSize)

        fileSize > 0 -> humanSize
        else -> null
    }

    val selectedTags = component.selectedDeleteTags

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.spaceSmall),
    ) {
        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            style = GlassStyle.Regular,
            shape = ShapeDefaults.extraLarge,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Picture(
                        model = component.selectedDeleteUri ?: component.deletePreviewBitmap,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(ShapeDefaults.small)
                            .clickable(onClick = onOpenZoom),
                        shape = ShapeDefaults.small,
                        contentScale = ContentScale.Crop,
                        isLoadingFromDifferentPlace = component.isImageLoading,
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(
                                CommonR.string.common_selected_images_count,
                                uris.size,
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (sizeText != null) {
                            Text(
                                text = sizeText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (component.deleteBitmap != null) {
                        EnhancedIconButton(onClick = onOpenZoom) {
                            Icon(
                                imageVector = CoreIcons.Outlined.LineZoomIn,
                                contentDescription = stringResource(CoreRes.string.zoom),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    EnhancedIconButton(onClick = onPickImages) {
                        Icon(
                            imageVector = CoreIcons.Outlined.AddPhotoAlt,
                            contentDescription = stringResource(CoreRes.string.pick_image_alt),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (uris.size > 1) {
                    ImagePickerList(
                        selectedUris = uris,
                        currentIndex = currentImageIndex,
                        onImageSelected = { index ->
                            uris.getOrNull(index)?.let { uri ->
                                component.updateSelectedDeleteUri(
                                    uri = uri,
                                    onFailure = AppToastHost::showFailureToast,
                                )
                            }
                        },
                        onAddClick = onPickImages,
                        onAddLongClick = onOpenPickFromUris,
                        onRemoveClick = { uri ->
                            component.updateDeleteUrisSilently(removedUri = uri)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(72.dp),
                        listState = imageListState,
                    )
                }
            }
        }

        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            style = GlassStyle.Regular,
            shape = ShapeDefaults.extraLarge,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = CoreIcons.Rounded.Exif,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = if (selectedTags.isEmpty()) {
                            stringResource(CoreRes.string.tags_to_remove)
                        } else {
                            "${stringResource(CoreRes.string.tags_to_remove)} (${selectedTags.size})"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    if (selectedTags.isNotEmpty()) {
                        GlassAssistChip(
                            onClick = component::clearDeleteTags,
                            label = {
                                Text(
                                    text = stringResource(CoreRes.string.clear),
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            },
                            style = GlassStyle.Thin,
                        )
                    }
                    EnhancedIconButton(onClick = onOpenTagSelection) {
                        Icon(
                            imageVector = CoreIcons.Rounded.MiniEdit,
                            contentDescription = stringResource(CoreRes.string.edit),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                FlexBox(
                    modifier = Modifier.fillMaxWidth(),
                    config = {
                        wrap(FlexWrap.Wrap)
                        columnGap(8.dp)
                        rowGap(8.dp)
                    },
                ) {
                    if (selectedTags.isEmpty()) {
                        GlassInputChip(
                            selected = true,
                            onClick = onOpenTagSelection,
                            label = {
                                Text(
                                    text = stringResource(CoreRes.string.all),
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            },
                            style = GlassStyle.Thin,
                        )
                    } else {
                        selectedTags.forEach { tag ->
                            GlassInputChip(
                                selected = true,
                                onClick = { component.addDeleteTag(tag) },
                                label = {
                                    Text(
                                        text = tag.localizedName(context),
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                },
                                trailingIcon = {
                                    Icon(
                                        imageVector = CoreIcons.Outlined.LineClose,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                    )
                                },
                                style = GlassStyle.Thin,
                            )
                        }
                    }

                    GlassAssistChip(
                        onClick = onOpenTagSelection,
                        label = {
                            Text(
                                text = stringResource(CoreRes.string.add_tag),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = CoreIcons.Outlined.LineAddCircleOutline,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        style = GlassStyle.Thin,
                    )
                }
            }
        }

        FlexBox(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            config = {
                wrap(FlexWrap.Wrap)
                justifyContent(FlexJustifyContent.End)
            },
        ) {
            OneBoxPillButton(
                text = stringResource(CoreRes.string.save),
                enabled = isExportEnabled,
                onClick = onSave,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                leadingIcon = {
                    Icon(
                        imageVector = CoreIcons.Outlined.LineSave,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.width(16.dp),
                    )
                },
            )
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun ExifToolsBottomBar(
    currentTab: ExifToolsTab,
    onSelect: (ExifToolsTab) -> Unit,
) {
    val items = listOf(
        BottomNavItem(
            id = ExifToolsTab.EDIT.name,
            label = stringResource(CoreRes.string.edit_exif_screen),
            icon = CoreIcons.Outlined.LineEditExif,
        ),
        BottomNavItem(
            id = ExifToolsTab.DELETE.name,
            label = stringResource(CoreRes.string.delete_exif),
            icon = CoreIcons.Outlined.LineDeleteExif,
        ),
    )
    BottomNavigationBar(
        items = items,
        selectedItemId = currentTab.name,
        onItemClick = { item ->
            runCatching { ExifToolsTab.valueOf(item.id) }.getOrNull()?.let(onSelect)
        },
        modifier = Modifier.fillMaxWidth(),
    )
}
