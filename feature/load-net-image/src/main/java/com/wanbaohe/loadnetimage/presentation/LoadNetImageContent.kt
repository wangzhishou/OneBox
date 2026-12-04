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

package com.wanbaohe.loadnetimage.presentation

import com.wanbaohe.core.ui.widget.glass.GlassIconButton

import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import com.shifenmiao.common.R as CommonR
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.rememberImmersiveModeState
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.R as CoreRes
import com.t8rin.imagetoolbox.core.resources.icons.ImageEdit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineContentPaste
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeselect
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDoneAll
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFolder
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowUp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLink
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTune
import com.t8rin.imagetoolbox.core.resources.icons.line.LineZoomIn
import com.wanbaohe.base.ui.button.PrimaryButton
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.widget.dialogs.LoadingDialog
import com.wanbaohe.core.ui.widget.dialogs.OneTimeSaveLocationSelectionDialog
import com.wanbaohe.core.ui.widget.editor.CollapsibleFloatingBar
import com.wanbaohe.core.ui.widget.editor.GlassEditorBottomChrome
import com.wanbaohe.core.ui.widget.editor.GlassEditorTab
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.image.ImageNotPickedWidget
import com.wanbaohe.core.ui.widget.image.ImagesPreviewWithSelection
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.sheets.ProcessImagesPreferenceSheet
import com.wanbaohe.core.ui.widget.sheets.ZoomModalSheet
import com.wanbaohe.core.ui.widget.utils.AutoContentBasedColors
import com.wanbaohe.loadnetimage.presentation.components.LoadNetImageUrlTextField
import com.wanbaohe.loadnetimage.presentation.components.ParsedImagePreview
import com.wanbaohe.loadnetimage.presentation.screenLogic.LoadNetImageComponent

private const val TAB_LINK = "link"
private const val ACTION_SELECT_TOGGLE = "select_toggle"
private const val ACTION_SAVE_LOCATION = "save_location"

@Composable
fun LoadNetImageContent(
    component: LoadNetImageComponent,
) {
    val showConfetti: () -> Unit = AppToastHost::showConfetti

    AutoContentBasedColors(component.bitmap)
    val immersiveModeState = rememberImmersiveModeState()
    val keyboardBottomPadding = with(LocalDensity.current) {
        WindowInsets.ime.getBottom(this).toDp()
    }

    var activeBottomTab by rememberSaveable { mutableStateOf<String?>(TAB_LINK) }
    var floatingBarExpanded by rememberSaveable { mutableStateOf(true) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showZoomSheet by rememberSaveable { mutableStateOf(false) }
    var showFolderSelectionDialog by rememberSaveable { mutableStateOf(false) }
    var editSheetData by remember { mutableStateOf<List<Uri>>(emptyList()) }

    val selectedCount by remember(component.parsedImages, component.imageFrames) {
        derivedStateOf {
            component.imageFrames.getFramePositions(component.parsedImages.size).size
        }
    }
    val hasParsedImages = component.parsedImages.isNotEmpty()
    val hasMultipleImages = component.parsedImages.size > 1
    val isAllSelected = hasParsedImages && selectedCount == component.parsedImages.size
    val canSave = hasParsedImages && selectedCount > 0 && !component.isSaving

    val saveBitmaps: (String?) -> Unit = { location ->
        component.saveBitmaps(
            oneTimeSaveLocationUri = location,
            onResult = component::parseSaveResults,
        )
    }

    val bottomTabs = buildList {
        add(
            GlassEditorTab(
                id = TAB_LINK,
                label = stringResource(CoreRes.string.image_link),
                icon = CoreIcons.Outlined.LineLink,
            )
        )
        if (hasMultipleImages) {
            add(
                GlassEditorTab(
                    id = ACTION_SELECT_TOGGLE,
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
                )
            )
        }
        if (hasParsedImages) {
            add(
                GlassEditorTab(
                    id = ACTION_SAVE_LOCATION,
                    label = stringResource(CoreRes.string.folder),
                    icon = CoreIcons.Outlined.LineFolder,
                )
            )
        }
    }

    BaseScreen(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = keyboardBottomPadding),
        title = stringResource(CoreRes.string.load_image_from_net),
        onGoBack = {
            if (activeBottomTab != null) {
                activeBottomTab = null
            } else {
                component.onGoBack()
            }
        },
        showNavigationBarsPadding = false,
        isShowDefaultActions = false,
        immersiveModeState = immersiveModeState,
        actions = {
            if (hasParsedImages) {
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
                            enabled = canSave,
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
                            enabled = canSave,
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
                            enabled = canSave,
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
        // 大画布可视化预览舞台
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {
                        if (activeBottomTab != null && component.targetUrl.isNotEmpty()) {
                            activeBottomTab = null
                        } else if (component.targetUrl.isNotEmpty()) {
                            immersiveModeState.toggle()
                        }
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                targetState = when {
                    component.targetUrl.isEmpty() -> 0
                    hasMultipleImages -> 2
                    else -> 1
                },
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "loadNetImageStage",
                modifier = Modifier.fillMaxSize(),
            ) { stage ->
                when (stage) {
                    0 -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            ImageNotPickedWidget(
                                onPickImage = {
                                    Clipboard.getText {
                                        component.updateTargetUrl(newUrl = it)
                                    }
                                },
                                text = stringResource(CoreRes.string.type_image_link),
                            )
                        }
                    }
                    2 -> {
                        ImagesPreviewWithSelection(
                            imageUris = component.parsedImages,
                            imageFrames = component.imageFrames,
                            onFrameSelectionChange = component::updateImageFrames,
                            isPortrait = true,
                            isLoadingImages = component.isImageLoading,
                            contentScale = ContentScale.Fit,
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 56.dp,
                                bottom = 12.dp,
                            ),
                            modifier = Modifier.fillMaxSize(),
                            showExtension = false,
                        )
                    }
                    else -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            ParsedImagePreview(component)
                        }
                    }
                }
            }

            if (component.targetUrl.isNotEmpty() && immersiveModeState.isUiVisible) {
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
                    if (hasMultipleImages) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .padding(start = 6.dp)
                                .clip(ShapeDefaults.circle)
                                .background(MaterialTheme.colorScheme.secondaryContainer)
                                .clickable {
                                    if (isAllSelected) component.clearImagesSelection()
                                    else component.selectAllImages()
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = "$selectedCount/${component.parsedImages.size}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                    if (!hasMultipleImages && component.bitmap != null) {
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
                        onClick = {
                            Clipboard.getText { component.updateTargetUrl(it) }
                        },
                        modifier = Modifier.size(38.dp),
                    ) {
                        Icon(
                            imageVector = CoreIcons.Outlined.LineContentPaste,
                            contentDescription = stringResource(CoreRes.string.type_image_link),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    EnhancedIconButton(
                        onClick = { component.updateTargetUrl("") },
                        modifier = Modifier.size(38.dp),
                    ) {
                        Icon(
                            imageVector = CoreIcons.Outlined.LineClose,
                            contentDescription = stringResource(CoreRes.string.cancel),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        // 底部通栏 Glass 控制栏
        AnimatedVisibility(visible = immersiveModeState.isUiVisible) {
            GlassEditorBottomChrome(
                tabs = bottomTabs,
                activeTabId = activeBottomTab,
                onTabClick = { tabId ->
                    when (tabId) {
                        TAB_LINK -> activeBottomTab = if (activeBottomTab == TAB_LINK) null else TAB_LINK
                        ACTION_SELECT_TOGGLE -> {
                            if (isAllSelected) component.clearImagesSelection()
                            else component.selectAllImages()
                        }
                        ACTION_SAVE_LOCATION -> showFolderSelectionDialog = true
                    }
                },
                maxPanelHeight = 200.dp,
                trailingAction = {
                    PrimaryButton(
                        text = stringResource(CoreRes.string.save),
                        enable = canSave,
                        onClick = { saveBitmaps(null) },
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
                    if (tabId == TAB_LINK) {
                        LoadNetImageUrlTextField(component = component)
                    }
                },
            )
        }
    }

    ZoomModalSheet(
        data = component.bitmap,
        visible = showZoomSheet,
        onDismiss = { showZoomSheet = false },
    )

    OneTimeSaveLocationSelectionDialog(
        visible = showFolderSelectionDialog,
        onDismiss = { showFolderSelectionDialog = false },
        onSaveRequest = saveBitmaps,
        formatForFilenameSelection = component.getFormatForFilenameSelection(),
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
}
