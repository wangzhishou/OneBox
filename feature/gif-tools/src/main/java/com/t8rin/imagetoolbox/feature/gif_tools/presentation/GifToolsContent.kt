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

package com.t8rin.imagetoolbox.feature.gif_tools.presentation

import android.net.Uri
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material.icons.Icons
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFrames
import com.t8rin.imagetoolbox.core.domain.model.MimeType
import com.t8rin.imagetoolbox.core.resources.R
import com.wanbaohe.core.ui.utils.content_pickers.Picker
import com.wanbaohe.core.ui.utils.content_pickers.rememberFileCreator
import com.wanbaohe.core.ui.utils.content_pickers.rememberFilePicker
import com.wanbaohe.core.ui.utils.content_pickers.rememberImagePicker
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.isGif
import com.wanbaohe.core.ui.utils.helper.isPortraitOrientationAsState
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.AdaptiveLayoutScreen
import com.wanbaohe.core.ui.widget.buttons.BottomButtonsBlock
import com.wanbaohe.core.ui.widget.buttons.ShareButton
import com.wanbaohe.core.ui.widget.dialogs.ExitWithoutSavingDialog
import com.wanbaohe.core.ui.widget.dialogs.LoadingDialog
import com.wanbaohe.core.ui.widget.dialogs.OneTimeImagePickingDialog
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportCapabilities
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportSummary
import com.t8rin.imagetoolbox.core.domain.image.export.imageExportConfigOf
import com.t8rin.imagetoolbox.core.domain.image.export.toQuality
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.wanbaohe.core.ui.widget.dialogs.OneTimeSaveLocationSelectionDialog
import com.wanbaohe.core.ui.widget.export.ImageExportSheet
import com.wanbaohe.core.ui.widget.export.rememberExportSaveLocationState
import com.wanbaohe.core.ui.widget.text.TopAppBarTitle
import com.t8rin.imagetoolbox.core.utils.getString
import com.t8rin.imagetoolbox.feature.gif_tools.presentation.components.GifToolsControls
import com.t8rin.imagetoolbox.feature.gif_tools.presentation.components.GifToolsImagePreview
import com.t8rin.imagetoolbox.feature.gif_tools.presentation.components.GifToolsNoDataControls
import com.t8rin.imagetoolbox.feature.gif_tools.presentation.components.GifToolsTopAppBarActions
import com.t8rin.imagetoolbox.feature.gif_tools.presentation.screenLogic.GifToolsComponent
import com.t8rin.imagetoolbox.core.resources.icons.Gif

@Composable
fun GifToolsContent(
    component: GifToolsComponent
) {
    val context = LocalContext.current

    val showConfetti: () -> Unit = AppToastHost::showConfetti

    val imagePicker = rememberImagePicker(onSuccess = component::setImageUris)

    val pickSingleGifLauncher = rememberFilePicker(
        mimeType = MimeType.Gif,
        onSuccess = { uri: Uri ->
            if (uri.isGif(context)) {
                component.setGifUri(uri)
            } else {
                AppToastHost.showToast(
                    message = getString(R.string.select_gif_image_to_start),
                    icon = com.t8rin.imagetoolbox.core.resources.Icons.Rounded.Gif
                )
            }
        }
    )

    val pickMultipleGifToWebpLauncher = rememberFilePicker(
        mimeType = MimeType.Gif,
        onSuccess = { list: List<Uri> ->
            list.filter {
                it.isGif(context)
            }.let { uris ->
                if (uris.isEmpty()) {
                    AppToastHost.showToast(
                        message = getString(R.string.select_gif_image_to_start),
                        icon = com.t8rin.imagetoolbox.core.resources.Icons.Rounded.Gif
                    )
                } else {
                    component.setType(
                        Screen.GifTools.Type.GifToWebp(uris)
                    )
                }
            }
        }
    )

    val addGifsToWebpLauncher = rememberFilePicker(
        mimeType = MimeType.Gif,
        onSuccess = { list: List<Uri> ->
            list.filter {
                it.isGif(context)
            }.let { uris ->
                if (uris.isEmpty()) {
                    AppToastHost.showToast(
                        message = getString(R.string.select_gif_image_to_start),
                        icon = com.t8rin.imagetoolbox.core.resources.Icons.Rounded.Gif
                    )
                } else {
                    component.setType(
                        Screen.GifTools.Type.GifToWebp(
                            (component.type as? Screen.GifTools.Type.GifToWebp)?.gifUris?.plus(uris)
                                ?.distinct()
                        )
                    )
                }
            }
        }
    )

    val saveGifLauncher = rememberFileCreator(
        mimeType = MimeType.Gif,
        onSuccess = { uri ->
            component.saveGifTo(
                uri = uri,
                onResult = component::parseSaveResult
            )
        }
    )

    var showExitDialog by rememberSaveable { mutableStateOf(false) }

    val onBack = {
        if (component.haveChanges) showExitDialog = true
        else component.onGoBack()
    }

    val isPortrait by isPortraitOrientationAsState()

    AdaptiveLayoutScreen(
        shouldDisableBackHandler = !component.haveChanges,
        title = {
            TopAppBarTitle(
                title = when (val type = component.type) {
                    null -> stringResource(R.string.gif_tools)
                    else -> stringResource(type.title)
                },
                input = component.type,
                isLoading = component.isLoading,
                size = null
            )
        },
        onGoBack = onBack,
        topAppBarPersistentActions = {
            GifToolsTopAppBarActions(component)
        },
        actions = {
            ShareButton(
                enabled = !component.isLoading && component.type != null,
                onShare = {
                    component.performSharing(showConfetti)
                }
            )
        },
        imagePreview = {
            GifToolsImagePreview(
                component = component,
                onAddGifsToWebp = addGifsToWebpLauncher::pickFile
            )
        },
        placeImagePreview = component.type !is Screen.GifTools.Type.ImageToGif,
        showImagePreviewAsStickyHeader = false,
        autoClearFocus = false,
        controls = {
            GifToolsControls(component)
        },
        contentPadding = animateDpAsState(
            if (component.type == null) AppTheme.dimens.spaceSmall
            else AppTheme.dimens.spaceLarge
        ).value,
        buttons = { urls ->
            val saveBitmaps: (oneTimeSaveLocationUri: String?) -> Unit = {
                component.saveBitmaps(
                    oneTimeSaveLocationUri = it,
                    onGifSaveResult = saveGifLauncher::make,
                    onResult = component::parseSaveResults
                )
            }
            var showFolderSelectionDialog by rememberSaveable {
                mutableStateOf(false)
            }
            var showExportSheet by rememberSaveable {
                mutableStateOf(false)
            }
            val saveLocation = rememberExportSaveLocationState()
            var showOneTimeImagePickingDialog by rememberSaveable {
                mutableStateOf(false)
            }

            BottomButtonsBlock(
                isNoData = component.type == null,
                onSecondaryButtonClick = {
                    when (component.type) {
                        is Screen.GifTools.Type.GifToImage -> pickSingleGifLauncher.pickFile()
                        is Screen.GifTools.Type.GifToWebp -> pickMultipleGifToWebpLauncher.pickFile()
                        else -> imagePicker.pickImage()
                    }
                },
                isPrimaryButtonVisible = component.canSave,
                onPrimaryButtonClick = {
                    if (component.type is Screen.GifTools.Type.GifToImage) {
                        showExportSheet = true
                    } else {
                        saveBitmaps(null)
                    }
                },
                onPrimaryButtonLongClick = {
                    when (component.type) {
                        is Screen.GifTools.Type.GifToImage -> showExportSheet = true
                        is Screen.GifTools.Type.ImageToGif -> saveBitmaps(null)
                        else -> showFolderSelectionDialog = true
                    }
                },
                actions = {
                    if (isPortrait) urls()
                },
                showNullDataButtonAsContainer = true,
                onSecondaryButtonLongClick = if (component.type is Screen.GifTools.Type.ImageToGif || component.type == null) {
                    {
                        showOneTimeImagePickingDialog = true
                    }
                } else null
            )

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

            OneTimeSaveLocationSelectionDialog(
                visible = showFolderSelectionDialog,
                onDismiss = { showFolderSelectionDialog = false },
                onSaveRequest = saveBitmaps
            )
            OneTimeImagePickingDialog(
                onDismiss = { showOneTimeImagePickingDialog = false },
                picker = Picker.Multiple,
                imagePicker = imagePicker,
                visible = showOneTimeImagePickingDialog
            )
        },
        insetsForNoData = WindowInsets(0),
        noDataControls = {
            GifToolsNoDataControls(
                onClickType = { type ->
                    when (type) {
                        is Screen.GifTools.Type.GifToImage -> pickSingleGifLauncher.pickFile()
                        is Screen.GifTools.Type.GifToWebp -> pickMultipleGifToWebpLauncher.pickFile()
                        is Screen.GifTools.Type.ImageToGif -> imagePicker.pickImage()
                    }
                }
            )
        },
        canShowScreenData = component.type != null
    )

    LoadingDialog(
        visible = component.isSaving,
        done = component.done,
        left = component.left,
        onCancelLoading = component::cancelSaving
    )

    ExitWithoutSavingDialog(
        onExit = component::resetState,
        onDismiss = { showExitDialog = false },
        visible = showExitDialog
    )
}

private val GifToolsComponent.canSave: Boolean
    get() = (gifFrames == ImageFrames.All)
        .or(type is Screen.GifTools.Type.ImageToGif)
        .or((gifFrames as? ImageFrames.ManualSelection)?.framePositions?.isNotEmpty() == true)