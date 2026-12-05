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

package com.wanbaohe.apngtools.presentation

import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.rememberImmersiveModeState
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportCapabilities
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportSummary
import com.t8rin.imagetoolbox.core.domain.image.export.imageExportConfigOf
import com.t8rin.imagetoolbox.core.domain.image.export.toQuality
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.image.model.alphaContainedEntries
import com.t8rin.imagetoolbox.core.domain.model.MimeType
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.R as CoreRes
import com.t8rin.imagetoolbox.core.resources.icons.AddPhotoAlt
import com.t8rin.imagetoolbox.core.resources.icons.Apng
import com.t8rin.imagetoolbox.core.resources.icons.ImageEdit
import com.t8rin.imagetoolbox.core.resources.icons.SelectAll
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAlbum
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowUp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTune
import com.wanbaohe.apngtools.presentation.components.ApngParamsSelector
import com.wanbaohe.apngtools.presentation.screenLogic.ApngToolsComponent
import com.wanbaohe.base.ui.button.PrimaryButton
import com.wanbaohe.core.ui.utils.content_pickers.Picker
import com.wanbaohe.core.ui.utils.content_pickers.rememberFileCreator
import com.wanbaohe.core.ui.utils.content_pickers.rememberFilePicker
import com.wanbaohe.core.ui.utils.content_pickers.rememberImagePicker
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.isApng
import com.wanbaohe.core.ui.utils.helper.isPortraitOrientationAsState
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.utils.provider.LocalComponentActivity
import com.wanbaohe.core.ui.widget.controls.ImageReorderCarousel
import com.wanbaohe.core.ui.widget.dialogs.ExitWithoutSavingDialog
import com.wanbaohe.core.ui.widget.dialogs.LoadingDialog
import com.wanbaohe.core.ui.widget.editor.CollapsibleFloatingBar
import com.wanbaohe.core.ui.widget.editor.EditorPagedPanel
import com.wanbaohe.core.ui.widget.editor.EditorPanelTab
import com.wanbaohe.core.ui.widget.editor.GlassEditorBottomChrome
import com.wanbaohe.core.ui.widget.editor.GlassEditorTab
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.enhanced.EnhancedLoadingIndicator
import com.wanbaohe.core.ui.widget.export.ImageExportSheet
import com.wanbaohe.core.ui.widget.export.rememberExportSaveLocationState
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.image.ImagesPreviewWithSelection
import com.wanbaohe.core.ui.widget.image.Picture
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.preferences.TypeSelectionGrid
import com.wanbaohe.core.ui.widget.preferences.TypeSelectionItem
import com.wanbaohe.core.ui.widget.sheets.ProcessImagesPreferenceSheet

private const val TAB_FRAMES = "frames"
private const val TAB_PARAMS = "params"

@Composable
fun ApngToolsContent(
    component: ApngToolsComponent,
) {
    val context = LocalComponentActivity.current
    val isPortrait by isPortraitOrientationAsState()

    val imagePicker = rememberImagePicker(picker = Picker.Multiple, onSuccess = component::setImageUris)
    val addImagesPicker = rememberImagePicker(picker = Picker.Multiple, onSuccess = component::addImageToUris)

    val pickSingleApngLauncher = rememberFilePicker(
        mimeType = MimeType.Png,
        onSuccess = { uri: Uri ->
            if (uri.isApng(context)) {
                component.setApngUri(uri)
            } else {
                AppToastHost.showToast(
                    message = context.getString(CoreRes.string.select_apng_image_to_start),
                    icon = CoreIcons.Rounded.Apng,
                )
            }
        },
    )

    val saveApngLauncher = rememberFileCreator(
        mimeType = MimeType.Apng,
        onSuccess = { uri ->
            component.saveApngTo(
                uri = uri,
                onResult = component::parseFileSaveResult,
            )
        },
    )

    val immersiveModeState = rememberImmersiveModeState()
    var activeBottomTab by rememberSaveable(component.type?.let { it::class.simpleName }) {
        mutableStateOf<String?>(
            if (component.type is Screen.ApngTools.Type.ImageToApng) TAB_PARAMS else null
        )
    }
    var floatingBarExpanded by rememberSaveable { mutableStateOf(true) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showExitDialog by rememberSaveable { mutableStateOf(false) }
    var showExportSheet by rememberSaveable { mutableStateOf(false) }
    var editSheetData by remember { mutableStateOf<List<Uri>>(emptyList()) }
    val saveLocation = rememberExportSaveLocationState()

    val type = component.type
    val hasData = type != null
    val isExportEnabled = hasData && component.canSave && !component.isSaving && !component.isLoading

    val pickSource: () -> Unit = {
        when (type) {
            is Screen.ApngTools.Type.ApngToImage -> pickSingleApngLauncher.pickFile()
            else -> imagePicker.pickImage()
        }
    }

    val saveBitmaps: (String?) -> Unit = { locationUri ->
        component.saveBitmaps(
            oneTimeSaveLocationUri = locationUri,
            onApngSaveResult = saveApngLauncher::make,
            onResult = component::parseSaveResults,
        )
    }

    val onBack: () -> Unit = {
        when {
            hasData && activeBottomTab != null -> activeBottomTab = null
            hasData && component.haveChanges -> showExitDialog = true
            else -> component.onGoBack()
        }
    }

    val keyboardBottomPadding = with(LocalDensity.current) {
        WindowInsets.ime.getBottom(this).toDp()
    }

    val screenTitle = when (type) {
        null -> stringResource(CoreRes.string.apng_tools)
        else -> stringResource(type.title)
    }

    BaseScreen(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = keyboardBottomPadding),
        title = screenTitle,
        onGoBack = onBack,
        showNavigationBarsPadding = false,
        isShowDefaultActions = false,
        immersiveModeState = immersiveModeState,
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
                        DropdownMenuItem(
                            text = { Text(stringResource(CoreRes.string.share)) },
                            leadingIcon = {
                                Icon(CoreIcons.Outlined.LineShare, contentDescription = null)
                            },
                            enabled = !component.isLoading,
                            onClick = {
                                showMoreMenu = false
                                component.performSharing(AppToastHost::showConfetti)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(CoreRes.string.edit)) },
                            leadingIcon = {
                                Icon(CoreIcons.Outlined.ImageEdit, contentDescription = null)
                            },
                            enabled = !component.isLoading,
                            onClick = {
                                showMoreMenu = false
                                component.cacheImages { editSheetData = it }
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(CoreRes.string.pick_image_alt)) },
                            leadingIcon = {
                                Icon(CoreIcons.Outlined.AddPhotoAlt, contentDescription = null)
                            },
                            onClick = {
                                showMoreMenu = false
                                pickSource()
                            },
                        )
                    }
                }
            }
        },
    ) {
        if (type == null) {
            val imageToApng = Screen.ApngTools.Type.ImageToApng()
            val apngToImage = Screen.ApngTools.Type.ApngToImage()
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                TypeSelectionGrid(
                    items = listOf(
                        TypeSelectionItem(imageToApng.title, imageToApng.subtitle, imageToApng.icon),
                        TypeSelectionItem(apngToImage.title, apngToImage.subtitle, apngToImage.icon),
                    ),
                    onClick = { index ->
                        when (index) {
                            0 -> imagePicker.pickImage()
                            1 -> pickSingleApngLauncher.pickFile()
                        }
                    },
                )
            }
        } else {
            val pagesSize by remember(component.imageFrames, component.convertedImageUris) {
                derivedStateOf {
                    component.imageFrames.getFramePositions(component.convertedImageUris.size).size
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            if (activeBottomTab != null) {
                                activeBottomTab = null
                            } else {
                                immersiveModeState.toggle()
                            }
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                when (type) {
                    is Screen.ApngTools.Type.ImageToApng -> {
                        val previewUri = type.imageUris?.firstOrNull()
                        val maxSide = minOf(maxWidth - 48.dp, maxHeight - 88.dp).coerceAtLeast(120.dp)
                        if (previewUri != null) {
                            Picture(
                                model = previewUri,
                                modifier = Modifier.size(maxSide),
                                shape = MaterialTheme.shapes.medium,
                                contentScale = ContentScale.Fit,
                            )
                        }
                    }
                    is Screen.ApngTools.Type.ApngToImage -> {
                        AnimatedContent(targetState = component.isLoading) { loading ->
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(top = 56.dp, bottom = 12.dp, start = 16.dp, end = 16.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (loading) {
                                    EnhancedLoadingIndicator()
                                } else {
                                    ImagesPreviewWithSelection(
                                        imageUris = component.convertedImageUris,
                                        imageFrames = component.imageFrames,
                                        onFrameSelectionChange = component::updateApngFrames,
                                        isPortrait = isPortrait,
                                        isLoadingImages = component.isLoadingApngImages,
                                    )
                                }
                            }
                        }
                    }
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
                        if (type is Screen.ApngTools.Type.ImageToApng) {
                            val count = type.imageUris?.size ?: 0
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .padding(start = 6.dp)
                                    .clip(ShapeDefaults.circle)
                                    .background(MaterialTheme.colorScheme.secondaryContainer)
                                    .clickable { activeBottomTab = TAB_FRAMES }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = "$count",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                        }

                        if (type is Screen.ApngTools.Type.ApngToImage) {
                            if (pagesSize != component.convertedImageUris.size) {
                                EnhancedIconButton(
                                    onClick = component::selectAllConvertedImages,
                                    modifier = Modifier.size(38.dp),
                                ) {
                                    Icon(
                                        imageVector = CoreIcons.Outlined.SelectAll,
                                        contentDescription = stringResource(CoreRes.string.all),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            if (pagesSize > 0) {
                                EnhancedIconButton(
                                    onClick = component::clearConvertedImagesSelection,
                                    modifier = Modifier.size(38.dp),
                                ) {
                                    Icon(
                                        imageVector = CoreIcons.Outlined.LineClose,
                                        contentDescription = stringResource(CoreRes.string.close),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }

                        EnhancedIconButton(
                            onClick = pickSource,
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
            }

            val bottomTabs = when (type) {
                is Screen.ApngTools.Type.ImageToApng -> listOf(
                    GlassEditorTab(
                        id = TAB_FRAMES,
                        label = stringResource(CoreRes.string.images_order),
                        icon = CoreIcons.Outlined.LineAlbum,
                    ),
                    GlassEditorTab(
                        id = TAB_PARAMS,
                        label = stringResource(CoreRes.string.params),
                        icon = CoreIcons.Outlined.LineTune,
                    ),
                )
                is Screen.ApngTools.Type.ApngToImage -> emptyList()
            }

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
                            enable = isExportEnabled,
                            onClick = {
                                if (type is Screen.ApngTools.Type.ApngToImage) {
                                    showExportSheet = true
                                } else {
                                    saveBitmaps(null)
                                }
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
                    panelContent = { tabId ->
                        if (type is Screen.ApngTools.Type.ImageToApng) {
                            when (tabId) {
                                TAB_FRAMES -> {
                                    val label = stringResource(CoreRes.string.images_order)
                                    EditorPagedPanel(
                                        tabs = remember(label) {
                                            listOf(EditorPanelTab(id = TAB_FRAMES, label = label))
                                        },
                                        userScrollEnabled = false,
                                    ) {
                                        ImageReorderCarousel(
                                            images = type.imageUris,
                                            onReorder = component::reorderImageUris,
                                            onNeedToAddImage = addImagesPicker::pickImage,
                                            onNeedToRemoveImageAt = component::removeImageAt,
                                            onNavigate = component.onNavigate,
                                        )
                                    }
                                }
                                TAB_PARAMS -> {
                                    val label = stringResource(CoreRes.string.params)
                                    EditorPagedPanel(
                                        tabs = remember(label) {
                                            listOf(EditorPanelTab(id = TAB_PARAMS, label = label))
                                        },
                                        userScrollEnabled = false,
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .verticalScroll(rememberScrollState()),
                                        ) {
                                            ApngParamsSelector(
                                                value = component.params,
                                                onValueChange = component::updateParams,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    },
                )
            }
        }
    }

    ImageExportSheet(
        visible = showExportSheet,
        config = imageExportConfigOf(
            format = component.imageFormat,
            quality = component.params.quality,
        ),
        capabilities = ImageExportCapabilities(
            formats = ImageFormat.alphaContainedEntries,
            supportsSaveLocation = true,
            respectOverwriteLock = true,
        ),
        summary = ImageExportSummary(
            itemCount = component.imageFrames.getFramePositions(
                component.convertedImageUris.size
            ).size.coerceAtLeast(1),
        ),
        saveLocation = saveLocation.displayName,
        onChooseSaveLocation = saveLocation.choose,
        onConfigChange = { updated ->
            if (updated.format != component.imageFormat) {
                component.setImageFormat(updated.format)
            }
            val nextQuality = updated.toQuality()
            if (nextQuality != component.params.quality) {
                component.setQuality(nextQuality)
            }
        },
        onDismiss = { showExportSheet = false },
        onSave = {
            showExportSheet = false
            saveBitmaps(saveLocation.uri)
        },
        onShare = {
            showExportSheet = false
            component.performSharing(AppToastHost::showConfetti)
        },
        saveEnabled = !component.isSaving && component.canSave,
        shareEnabled = !component.isSaving && component.canSave,
    )

    ProcessImagesPreferenceSheet(
        uris = editSheetData,
        visible = editSheetData.isNotEmpty(),
        onDismiss = { editSheetData = emptyList() },
        onNavigate = component.onNavigate,
    )

    LoadingDialog(
        visible = component.isSaving,
        done = component.done,
        left = component.left,
        onCancelLoading = component::cancelSaving,
    )

    ExitWithoutSavingDialog(
        onExit = component::clearAll,
        onDismiss = { showExitDialog = false },
        visible = showExitDialog,
    )
}
