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

package com.wanbaohe.giftools.presentation

import android.net.Uri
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
import androidx.compose.ui.platform.LocalContext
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
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFrames
import com.t8rin.imagetoolbox.core.domain.model.MimeType
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.R as CoreRes
import com.t8rin.imagetoolbox.core.resources.icons.AddPhotoAlt
import com.t8rin.imagetoolbox.core.resources.icons.Gif
import com.t8rin.imagetoolbox.core.resources.icons.SelectAll
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAlbum
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFolder
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowUp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTune
import com.t8rin.imagetoolbox.core.utils.getString
import com.wanbaohe.base.ui.button.PrimaryButton
import com.wanbaohe.core.ui.utils.content_pickers.Picker
import com.wanbaohe.core.ui.utils.content_pickers.rememberFileCreator
import com.wanbaohe.core.ui.utils.content_pickers.rememberFilePicker
import com.wanbaohe.core.ui.utils.content_pickers.rememberImagePicker
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.isGif
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.controls.ImageReorderCarousel
import com.wanbaohe.core.ui.widget.controls.selection.QualitySelector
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
import com.wanbaohe.core.ui.widget.export.rememberExportSaveLocationState
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.image.Picture
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.giftools.presentation.components.GifParamsSelector
import com.wanbaohe.giftools.presentation.components.GifToolsImagePreview
import com.wanbaohe.giftools.presentation.components.GifToolsNoDataControls
import com.wanbaohe.giftools.presentation.screenLogic.GifToolsComponent

private const val TAB_FRAMES = "frames"
private const val TAB_PARAMS = "params"

@Composable
fun GifToolsContent(
    component: GifToolsComponent,
) {
    val context = LocalContext.current
    val showConfetti: () -> Unit = AppToastHost::showConfetti

    val imagePicker = rememberImagePicker(picker = Picker.Multiple, onSuccess = component::setImageUris)
    val addImagesToGifPicker = rememberImagePicker(picker = Picker.Multiple, onSuccess = component::addImageToUris)

    val pickSingleGifLauncher = rememberFilePicker(
        mimeType = MimeType.Gif,
        onSuccess = { uri: Uri ->
            if (uri.isGif(context)) {
                component.setGifUri(uri)
            } else {
                AppToastHost.showToast(
                    message = getString(CoreRes.string.select_gif_image_to_start),
                    icon = CoreIcons.Rounded.Gif,
                )
            }
        },
    )

    val pickMultipleGifToWebpLauncher = rememberFilePicker(
        mimeType = MimeType.Gif,
        onSuccess = { list: List<Uri> ->
            val uris = list.filter { it.isGif(context) }
            if (uris.isEmpty()) {
                AppToastHost.showToast(
                    message = getString(CoreRes.string.select_gif_image_to_start),
                    icon = CoreIcons.Rounded.Gif,
                )
            } else {
                component.setType(Screen.GifTools.Type.GifToWebp(uris))
            }
        },
    )

    val addGifsToWebpLauncher = rememberFilePicker(
        mimeType = MimeType.Gif,
        onSuccess = { list: List<Uri> ->
            val uris = list.filter { it.isGif(context) }
            if (uris.isEmpty()) {
                AppToastHost.showToast(
                    message = getString(CoreRes.string.select_gif_image_to_start),
                    icon = CoreIcons.Rounded.Gif,
                )
            } else {
                component.setType(
                    Screen.GifTools.Type.GifToWebp(
                        (component.type as? Screen.GifTools.Type.GifToWebp)?.gifUris
                            ?.plus(uris)?.distinct()
                    )
                )
            }
        },
    )

    val saveGifLauncher = rememberFileCreator(
        mimeType = MimeType.Gif,
        onSuccess = { uri ->
            component.saveGifTo(
                uri = uri,
                onResult = component::parseSaveResult,
            )
        },
    )

    val immersiveModeState = rememberImmersiveModeState()
    var activeBottomTab by rememberSaveable(component.type?.let { it::class.simpleName }) {
        mutableStateOf<String?>(
            when (component.type) {
                is Screen.GifTools.Type.ImageToGif -> TAB_PARAMS
                is Screen.GifTools.Type.GifToWebp -> TAB_PARAMS
                else -> null
            }
        )
    }
    var floatingBarExpanded by rememberSaveable { mutableStateOf(true) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showExitDialog by rememberSaveable { mutableStateOf(false) }
    var showExportSheet by rememberSaveable { mutableStateOf(false) }
    val saveLocation = rememberExportSaveLocationState()

    val type = component.type
    val hasData = type != null
    val isExportEnabled = hasData && component.canSave && !component.isSaving && !component.isLoading

    val pickSource: () -> Unit = {
        when (type) {
            is Screen.GifTools.Type.GifToImage -> pickSingleGifLauncher.pickFile()
            is Screen.GifTools.Type.GifToWebp -> pickMultipleGifToWebpLauncher.pickFile()
            else -> imagePicker.pickImage()
        }
    }

    val saveBitmaps: (String?) -> Unit = { locationUri ->
        component.saveBitmaps(
            oneTimeSaveLocationUri = locationUri,
            onGifSaveResult = saveGifLauncher::make,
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
        null -> stringResource(CoreRes.string.gif_tools)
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
                                component.performSharing(showConfetti)
                            },
                        )
                        if (type is Screen.GifTools.Type.GifToWebp) {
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
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                GifToolsNoDataControls(
                    onClickType = { selected ->
                        when (selected) {
                            is Screen.GifTools.Type.GifToImage -> pickSingleGifLauncher.pickFile()
                            is Screen.GifTools.Type.GifToWebp -> pickMultipleGifToWebpLauncher.pickFile()
                            is Screen.GifTools.Type.ImageToGif -> imagePicker.pickImage()
                        }
                    },
                )
            }
        } else {
            val pagesSize by remember(component.gifFrames, component.convertedImageUris) {
                derivedStateOf {
                    component.gifFrames.getFramePositions(component.convertedImageUris.size).size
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
                    is Screen.GifTools.Type.ImageToGif -> {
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
                    else -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = 56.dp, bottom = 12.dp, start = 16.dp, end = 16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            GifToolsImagePreview(
                                component = component,
                                onAddGifsToWebp = addGifsToWebpLauncher::pickFile,
                            )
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
                        if (type is Screen.GifTools.Type.ImageToGif) {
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

                        if (type is Screen.GifTools.Type.GifToImage) {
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
                is Screen.GifTools.Type.ImageToGif -> listOf(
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
                is Screen.GifTools.Type.GifToWebp -> listOf(
                    GlassEditorTab(
                        id = TAB_PARAMS,
                        label = stringResource(CoreRes.string.quality),
                        icon = CoreIcons.Outlined.LineTune,
                    ),
                )
                is Screen.GifTools.Type.GifToImage -> emptyList()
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
                                if (type is Screen.GifTools.Type.GifToImage) {
                                    showExportSheet = true
                                } else {
                                    saveBitmaps(saveLocation.uri)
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
                        when (type) {
                            is Screen.GifTools.Type.ImageToGif -> when (tabId) {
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
                                            onNeedToAddImage = addImagesToGifPicker::pickImage,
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
                                            GifParamsSelector(
                                                value = component.params,
                                                onValueChange = component::updateParams,
                                            )
                                        }
                                    }
                                }
                            }
                            is Screen.GifTools.Type.GifToWebp -> {
                                val label = stringResource(CoreRes.string.quality)
                                EditorPagedPanel(
                                    tabs = remember(label) {
                                        listOf(EditorPanelTab(id = TAB_PARAMS, label = label))
                                    },
                                    userScrollEnabled = false,
                                ) {
                                    QualitySelector(
                                        imageFormat = ImageFormat.Jpg,
                                        quality = component.webpQuality,
                                        onQualityChange = component::setWebpQuality,
                                    )
                                }
                            }
                            is Screen.GifTools.Type.GifToImage -> Unit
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
            formats = ImageFormat.entries,
            supportsSaveLocation = true,
            respectOverwriteLock = true,
        ),
        summary = ImageExportSummary(
            itemCount = component.gifFrames.getFramePositions(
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
            component.performSharing(showConfetti)
        },
        saveEnabled = !component.isSaving && component.canSave,
        shareEnabled = !component.isSaving && component.canSave,
    )

    LoadingDialog(
        visible = component.isSaving,
        done = component.done,
        left = component.left,
        onCancelLoading = component::cancelSaving,
    )

    ExitWithoutSavingDialog(
        onExit = component::resetState,
        onDismiss = { showExitDialog = false },
        visible = showExitDialog,
    )
}

private val GifToolsComponent.canSave: Boolean
    get() = (gifFrames == ImageFrames.All)
        .or(type is Screen.GifTools.Type.ImageToGif)
        .or((gifFrames as? ImageFrames.ManualSelection)?.framePositions?.isNotEmpty() == true)
