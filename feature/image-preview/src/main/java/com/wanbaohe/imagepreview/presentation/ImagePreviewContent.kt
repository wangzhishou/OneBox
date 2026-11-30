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

package com.wanbaohe.imagepreview.presentation

import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.R as CommonR
import com.shifenmiao.common.ui.BaseScreen
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFrames
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.R as CoreRes
import com.t8rin.imagetoolbox.core.resources.icons.AddPhotoAlt
import com.t8rin.imagetoolbox.core.resources.icons.ImageEdit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeselect
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDoneAll
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFolder
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImageSearch
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.wanbaohe.base.ui.button.PrimaryButton
import com.wanbaohe.core.ui.utils.content_pickers.Picker
import com.wanbaohe.core.ui.utils.content_pickers.rememberFolderPicker
import com.wanbaohe.core.ui.utils.content_pickers.rememberImagePicker
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.sortedByType
import com.wanbaohe.core.ui.widget.controls.SortButton
import com.wanbaohe.core.ui.widget.dialogs.ExitBackHandler
import com.wanbaohe.core.ui.widget.dialogs.ExitWithoutSavingDialog
import com.wanbaohe.core.ui.widget.dialogs.LoadingDialog
import com.wanbaohe.core.ui.widget.dialogs.OneTimeImagePickingDialog
import com.wanbaohe.core.ui.widget.editor.GlassEditorBottomChrome
import com.wanbaohe.core.ui.widget.editor.GlassEditorTab
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.image.ImageNotPickedWidget
import com.wanbaohe.core.ui.widget.image.ImagePreviewGrid
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.sheets.ProcessImagesPreferenceSheet
import com.wanbaohe.imagepreview.presentation.screenLogic.ImagePreviewComponent

private const val ACTION_FOLDER = "folder"
private const val ACTION_PICK_SOURCE = "pick_source"
private const val ACTION_SELECT_ALL = "select_all"
private const val ACTION_SHARE = "share"

@Composable
fun ImagePreviewContent(
    component: ImagePreviewComponent,
) {
    var showExitDialog by rememberSaveable { mutableStateOf(false) }
    val onBack: () -> Unit = {
        if (component.uris.isNullOrEmpty()) component.onGoBack()
        else showExitDialog = true
    }

    val initialShowImagePreviewDialog = !component.initialUris.isNullOrEmpty()
    val showConfetti: () -> Unit = AppToastHost::showConfetti

    val imagePicker = rememberImagePicker(picker = Picker.Multiple, onSuccess = component::updateUris)
    val pickImage = imagePicker::pickImage
    val isLoadingImages = component.isImageLoading

    var previousFolder by rememberSaveable { mutableStateOf<Uri?>(null) }
    val openDirectoryLauncher = rememberFolderPicker(
        onSuccess = { uri ->
            previousFolder = uri
            component.updateUrisFromTree(uri)
        }
    )

    val selectedUris by remember(component.uris, component.imageFrames) {
        derivedStateOf { component.getSelectedUris() ?: emptyList() }
    }
    var wantToEdit by rememberSaveable(selectedUris.isNotEmpty()) { mutableStateOf(false) }
    var showOneTimeImagePickingDialog by rememberSaveable { mutableStateOf(false) }
    var gridInvalidations by remember { mutableIntStateOf(0) }

    LaunchedEffect(component.uris) {
        gridInvalidations++
    }

    val totalCount = component.uris.orEmpty().size
    val hasImages = totalCount > 0
    val hasSelection = selectedUris.isNotEmpty()
    val isAllSelected = hasImages && selectedUris.size == totalCount

    val bottomTabs = if (hasSelection) {
        listOf(
            GlassEditorTab(
                id = ACTION_SELECT_ALL,
                label = if (isAllSelected) {
                    stringResource(CommonR.string.data_sync_deselect_all)
                } else {
                    stringResource(CommonR.string.data_sync_select_all)
                },
                icon = if (isAllSelected) {
                    CoreIcons.Outlined.LineDeselect
                } else {
                    CoreIcons.Outlined.LineDoneAll
                },
            ),
            GlassEditorTab(
                id = ACTION_SHARE,
                label = stringResource(CoreRes.string.share),
                icon = CoreIcons.Outlined.LineShare,
            ),
        )
    } else {
        listOf(
            GlassEditorTab(
                id = ACTION_FOLDER,
                label = stringResource(CoreRes.string.folder),
                icon = CoreIcons.Outlined.LineFolder,
            ),
            GlassEditorTab(
                id = ACTION_PICK_SOURCE,
                label = stringResource(CoreRes.string.image_preview),
                icon = CoreIcons.Outlined.LineImageSearch,
            ),
        )
    }

    BaseScreen(
        title = if (hasImages) {
            "${stringResource(CoreRes.string.image_preview)} ($totalCount)"
        } else {
            stringResource(CoreRes.string.image_preview)
        },
        onGoBack = onBack,
        background = {
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surface)
            )
        },
        supportGlassEffect = false,
        showNavigationBarsPadding = false,
        isShowDefaultActions = false,
        actions = {
            if (hasImages) {
                val context = LocalContext.current
                AnimatedVisibility(visible = hasSelection) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .clip(ShapeDefaults.circle)
                            .background(MaterialTheme.colorScheme.secondaryContainer)
                            .clickable {
                                component.updateImageFrames(ImageFrames.ManualSelection(emptyList()))
                            }
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = selectedUris.size.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        Icon(
                            imageVector = CoreIcons.Outlined.LineClose,
                            contentDescription = stringResource(CoreRes.string.close),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
                if (!hasSelection) {
                    SortButton(
                        modifier = Modifier.size(40.dp),
                        iconSize = 22.dp,
                        containerColor = Color.Transparent,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        onSortTypeSelected = { sortType ->
                            component.asyncUpdateUris(
                                onFinish = { gridInvalidations++ },
                                action = {
                                    it.orEmpty().sortedByType(
                                        sortType = sortType,
                                        context = context,
                                    )
                                },
                            )
                        },
                    )
                }
            }
        },
    ) {
        // 最大化图片网格预览舞台
        AnimatedContent(
            targetState = hasImages || isLoadingImages,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "imagePreviewStage",
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) { canShowGrid ->
            if (canShowGrid) {
                Crossfade(
                    targetState = gridInvalidations,
                    label = "imagePreviewGridCrossfade",
                ) { keyValue ->
                    key(keyValue) {
                        ImagePreviewGrid(
                            data = component.uris,
                            onAddImages = component::updateUris,
                            onShareImage = {
                                component.shareImages(
                                    uriList = listOf(it),
                                    onComplete = showConfetti,
                                )
                            },
                            onRemove = component::removeUri,
                            initialShowImagePreviewDialog = initialShowImagePreviewDialog,
                            onNavigate = component.onNavigate,
                            imageFrames = component.imageFrames,
                            onFrameSelectionChange = component::updateImageFrames,
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    ImageNotPickedWidget(onPickImage = pickImage)
                }
            }
        }

        // 统一底部通栏 Glass 操作条（替代悬浮双 FAB，零遮挡图片网格）
        GlassEditorBottomChrome(
            tabs = bottomTabs,
            activeTabId = null,
            onTabClick = { tabId ->
                when (tabId) {
                    ACTION_FOLDER -> openDirectoryLauncher.pickFolder(previousFolder)
                    ACTION_PICK_SOURCE -> showOneTimeImagePickingDialog = true
                    ACTION_SELECT_ALL -> {
                        if (isAllSelected) {
                            component.updateImageFrames(ImageFrames.ManualSelection(emptyList()))
                        } else {
                            component.updateImageFrames(ImageFrames.All)
                        }
                    }
                    ACTION_SHARE -> {
                        component.shareImages(
                            uriList = null,
                            onComplete = showConfetti,
                        )
                    }
                }
            },
            trailingAction = {
                if (hasSelection) {
                    PrimaryButton(
                        text = stringResource(CoreRes.string.edit),
                        onClick = { wantToEdit = true },
                        icon = {
                            Icon(
                                imageVector = CoreIcons.Outlined.ImageEdit,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.width(16.dp),
                            )
                        },
                    )
                } else {
                    PrimaryButton(
                        text = stringResource(CoreRes.string.pick_image_alt),
                        onClick = pickImage,
                        icon = {
                            Icon(
                                imageVector = CoreIcons.Outlined.AddPhotoAlt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.width(16.dp),
                            )
                        },
                    )
                }
            },
        )
    }

    OneTimeImagePickingDialog(
        onDismiss = { showOneTimeImagePickingDialog = false },
        picker = Picker.Multiple,
        imagePicker = imagePicker,
        visible = showOneTimeImagePickingDialog,
    )

    ProcessImagesPreferenceSheet(
        uris = selectedUris,
        visible = wantToEdit,
        onDismiss = { wantToEdit = false },
        onNavigate = component.onNavigate,
    )

    ExitBackHandler(
        enabled = hasImages,
        onBack = onBack,
    )

    LoadingDialog(
        visible = isLoadingImages,
        onCancelLoading = component::cancelImageLoading,
        isForSaving = false,
    )

    ExitWithoutSavingDialog(
        onExit = component.onGoBack,
        onDismiss = { showExitDialog = false },
        visible = showExitDialog,
        title = stringResource(id = CoreRes.string.image_preview),
        text = stringResource(id = CoreRes.string.preview_closing),
        icon = CoreIcons.Outlined.LineImageSearch,
    )
}
