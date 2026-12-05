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

package com.wanbaohe.deleteexif.presentation

import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.derivedStateOf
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
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFolder
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineZoomIn
import com.t8rin.imagetoolbox.core.utils.getString
import com.wanbaohe.base.ui.button.PrimaryButton
import com.wanbaohe.core.ui.utils.content_pickers.Picker
import com.wanbaohe.core.ui.utils.content_pickers.rememberImagePicker
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.utils.helper.ImageUtils.localizedName
import com.wanbaohe.core.ui.utils.helper.ImageUtils.rememberFileSize
import com.wanbaohe.core.ui.utils.helper.ImageUtils.rememberHumanFileSize
import com.wanbaohe.core.ui.utils.helper.isPortraitOrientationAsState
import com.wanbaohe.core.ui.widget.dialogs.ExitWithoutSavingDialog
import com.wanbaohe.core.ui.widget.dialogs.LoadingDialog
import com.wanbaohe.core.ui.widget.editor.GlassEditorBottomChrome
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.export.rememberExportSaveLocationState
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.image.AutoFilePicker
import com.wanbaohe.core.ui.widget.image.ImageNotPickedWidget
import com.wanbaohe.core.ui.widget.image.Picture
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.preferences.PreferenceItem
import com.wanbaohe.core.ui.widget.sheets.AddExifSheet
import com.wanbaohe.core.ui.widget.sheets.PickImageFromUrisSheet
import com.wanbaohe.core.ui.widget.sheets.ProcessImagesPreferenceSheet
import com.wanbaohe.core.ui.widget.sheets.ZoomModalSheet
import com.wanbaohe.core.ui.widget.utils.AutoContentBasedColors
import com.wanbaohe.deleteexif.presentation.screenLogic.DeleteExifComponent

@Composable
fun DeleteExifContent(
    component: DeleteExifComponent,
) {
    val context = LocalContext.current
    val showConfetti: () -> Unit = AppToastHost::showConfetti

    AutoContentBasedColors(component.bitmap)

    val imagePicker = rememberImagePicker(picker = Picker.Multiple) { uris: List<Uri> ->
        component.updateUris(
            uris = uris,
            onFailure = AppToastHost::showFailureToast,
        )
    }
    val pickImage = imagePicker::pickImage

    AutoFilePicker(
        onAutoPick = pickImage,
        isPickedAlready = !component.initialUris.isNullOrEmpty(),
    )

    val imageListState = rememberLazyListState()
    var showMoreMenu by remember { mutableStateOf(false) }
    var showExitDialog by rememberSaveable { mutableStateOf(false) }
    var showPickImageFromUrisSheet by rememberSaveable { mutableStateOf(false) }
    var showZoomSheet by rememberSaveable { mutableStateOf(false) }
    var showExifSelection by rememberSaveable { mutableStateOf(false) }
    var editSheetData by remember { mutableStateOf<List<Uri>>(emptyList()) }
    val saveLocation = rememberExportSaveLocationState()

    val uris = component.uris.orEmpty()
    val hasData = uris.isNotEmpty()
    val isExportEnabled = hasData && !component.isSaving
    val currentImageIndex = remember(uris, component.selectedUri) {
        uris.indexOf(component.selectedUri).takeIf { it >= 0 } ?: 0
    }
    val fileSize = rememberFileSize(component.selectedUri)
    val humanSize = rememberHumanFileSize(fileSize)

    val onBack: () -> Unit = {
        if (hasData) {
            showExitDialog = true
        } else {
            component.onGoBack()
        }
    }

    val keyboardBottomPadding = with(LocalDensity.current) {
        WindowInsets.ime.getBottom(this).toDp()
    }

    BaseScreen(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = keyboardBottomPadding),
        title = stringResource(CoreRes.string.delete_exif),
        onGoBack = onBack,
        showNavigationBarsPadding = false,
        isShowDefaultActions = false,
        actions = {
            if (hasData) {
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
                        if (component.previewBitmap != null) {
                            DropdownMenuItem(
                                text = { Text(stringResource(CoreRes.string.share)) },
                                leadingIcon = {
                                    Icon(CoreIcons.Outlined.LineShare, contentDescription = null)
                                },
                                enabled = isExportEnabled,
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
        if (!hasData) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(20.dp),
                contentAlignment = Alignment.Center,
            ) {
                ImageNotPickedWidget(onPickImage = pickImage)
            }
        } else {
            val selectedTags = component.selectedTags
            val subtitle by remember(selectedTags) {
                derivedStateOf {
                    if (selectedTags.isEmpty()) getString(CoreRes.string.all)
                    else selectedTags.joinToString(", ") { it.localizedName(context) }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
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
                                model = component.selectedUri ?: component.previewBitmap,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(ShapeDefaults.small)
                                    .clickable { showZoomSheet = true },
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
                                if (fileSize > 0) {
                                    Text(
                                        text = humanSize,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            if (component.bitmap != null) {
                                EnhancedIconButton(onClick = { showZoomSheet = true }) {
                                    Icon(
                                        imageVector = CoreIcons.Outlined.LineZoomIn,
                                        contentDescription = stringResource(CoreRes.string.zoom),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            EnhancedIconButton(onClick = pickImage) {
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
                                        component.updateSelectedUri(
                                            uri = uri,
                                            onFailure = AppToastHost::showFailureToast,
                                        )
                                    }
                                },
                                onAddClick = pickImage,
                                onAddLongClick = { showPickImageFromUrisSheet = true },
                                onRemoveClick = { uri ->
                                    component.updateUrisSilently(removedUri = uri)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(72.dp),
                                listState = imageListState,
                            )
                        }
                    }
                }

                PreferenceItem(
                    onClick = { showExifSelection = true },
                    modifier = Modifier.fillMaxWidth(),
                    title = stringResource(CoreRes.string.tags_to_remove),
                    subtitle = subtitle,
                    shape = ShapeDefaults.extraLarge,
                    startIcon = CoreIcons.Rounded.Exif,
                    endIcon = CoreIcons.Rounded.MiniEdit,
                )

                Spacer(Modifier.height(8.dp))
            }

            GlassEditorBottomChrome(
                tabs = emptyList(),
                activeTabId = null,
                onTabClick = {},
                trailingAction = {
                    PrimaryButton(
                        text = stringResource(CoreRes.string.save),
                        enable = isExportEnabled,
                        onClick = {
                            component.saveBitmaps(
                                oneTimeSaveLocationUri = saveLocation.uri,
                                onResult = component::parseSaveResults,
                            )
                        },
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
                panelContent = {},
            )
        }
    }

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

    AddExifSheet(
        visible = showExifSelection,
        onDismiss = { showExifSelection = it },
        selectedTags = component.selectedTags,
        onTagSelected = component::addTag,
        isTagsRemovable = true,
    )

    val isPortrait by isPortraitOrientationAsState()
    PickImageFromUrisSheet(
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
