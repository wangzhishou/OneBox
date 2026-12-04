/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.draw.presentation

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.rememberImmersiveModeState
import com.shifenmiao.core.R as CoreR
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportCapabilities
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportMetadataPolicy
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportSummary
import com.t8rin.imagetoolbox.core.domain.image.export.imageExportConfigOf
import com.t8rin.imagetoolbox.core.domain.image.export.toQuality
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R as ResR
import com.t8rin.imagetoolbox.core.resources.icons.BackgroundColor
import com.t8rin.imagetoolbox.core.resources.icons.ContentCopy
import com.t8rin.imagetoolbox.core.resources.icons.DeleteSweep
import com.t8rin.imagetoolbox.core.resources.icons.Fullscreen
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAspectRatio
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBrush
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronLeft
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSingleEdit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePaletteTools
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRectangle
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.utils.getString
import com.t8rin.imagetoolbox.feature.pick_color.presentation.components.PickColorFromImageSheet
import com.wanbaohe.base.ui.button.CancelButton
import com.wanbaohe.base.ui.button.ConfirmButton
import com.wanbaohe.base.ui.button.PrimaryButton
import com.wanbaohe.core.ui.utils.content_pickers.ImagePickerMode
import com.wanbaohe.core.ui.utils.content_pickers.rememberImagePicker
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.utils.helper.rememberClipboardImageReader
import com.wanbaohe.core.ui.widget.dialogs.ExitWithoutSavingDialog
import com.wanbaohe.core.ui.widget.dialogs.LoadingDialog
import com.wanbaohe.core.ui.widget.editor.GlassEditorBottomChrome
import com.wanbaohe.core.ui.widget.editor.GlassEditorTab
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.export.ImageExportSheet
import com.wanbaohe.core.ui.widget.export.rememberExportSaveLocationState
import com.wanbaohe.core.ui.widget.other.DrawLockScreenOrientation
import com.wanbaohe.core.ui.widget.sheets.ProcessImagesPreferenceSheet
import com.wanbaohe.draw.domain.DrawCanvasSource
import com.wanbaohe.draw.presentation.canvas.DrawWorkbenchCanvas
import com.wanbaohe.draw.presentation.panels.DrawBrushPanel
import com.wanbaohe.draw.presentation.panels.DrawCanvasPanel
import com.wanbaohe.draw.presentation.panels.DrawColorPanel
import com.wanbaohe.draw.presentation.panels.DrawCustomCanvasSizeSheet
import com.wanbaohe.draw.presentation.panels.DrawShapePanel
import com.wanbaohe.draw.presentation.screenLogic.DrawComponent

private const val TAB_BRUSH = "brush"
private const val TAB_COLOR = "color"
private const val TAB_SHAPE = "shape"
private const val TAB_CANVAS = "canvas"

/**
 * Draw（画板）主工作台界面：
 * - 一进入即呈现可立即落笔的画布（无前置二选一页面与参数表单）；
 * - 顶栏、画布缩放/浮动工具竖栏与底部 [GlassEditorBottomChrome] 4 Tab 全面对齐「图片创作」。
 */
@Composable
fun DrawContent(
    component: DrawComponent,
) {
    val immersiveModeState = rememberImmersiveModeState()
    var activeBottomTab by rememberSaveable { mutableStateOf<String?>(null) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showExportSheet by rememberSaveable { mutableStateOf(false) }
    var showPickColorSheet by rememberSaveable { mutableStateOf(false) }
    var showCustomSizeSheet by rememberSaveable { mutableStateOf(false) }
    var showClearDialog by rememberSaveable { mutableStateOf(false) }
    var showExitDialog by rememberSaveable { mutableStateOf(false) }
    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }
    var editSheetData by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var estimatePreviewBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val snapshotProviderRef = remember { arrayOf<(() -> Bitmap?)?>(null) }
    val saveLocation = rememberExportSaveLocationState()
    val readClipboardImages = rememberClipboardImageReader()

    val requestImportImage: (Uri) -> Unit = { uri ->
        if (component.elements.isEmpty()) {
            component.importImage(uri = uri, keepStrokes = false)
        } else {
            pendingImportUri = uri
        }
    }

    val galleryPicker = rememberImagePicker(onSuccess = requestImportImage)
    val cameraPicker = rememberImagePicker(
        mode = ImagePickerMode.CameraCapture,
        onSuccess = { uris -> uris.firstOrNull()?.let(requestImportImage) },
    )

    val openEyedropper: (Bitmap?) -> Unit = { providedSnapshot ->
        val snapshot = providedSnapshot ?: snapshotProviderRef[0]?.invoke()
        component.setColorPickerPreview(snapshot)
        showPickColorSheet = true
    }

    val handleBack: () -> Unit = {
        when {
            immersiveModeState.isImmersive -> immersiveModeState.exitImmersive()
            activeBottomTab != null -> activeBottomTab = null
            component.haveChanges -> showExitDialog = true
            else -> component.onGoBack()
        }
    }

    val bottomTabs = listOf(
        GlassEditorTab(
            id = TAB_BRUSH,
            label = stringResource(CoreR.string.draw_tab_brush),
            icon = Icons.Outlined.LineBrush,
        ),
        GlassEditorTab(
            id = TAB_COLOR,
            label = stringResource(ResR.string.color),
            icon = Icons.Outlined.LinePaletteTools,
        ),
        GlassEditorTab(
            id = TAB_SHAPE,
            label = stringResource(CoreR.string.draw_tab_shape),
            icon = Icons.Outlined.LineRectangle,
        ),
        GlassEditorTab(
            id = TAB_CANVAS,
            label = stringResource(CoreR.string.draw_tab_canvas),
            icon = Icons.Outlined.LineAspectRatio,
        ),
    )

    val keyboardBottomPadding = with(LocalDensity.current) {
        WindowInsets.ime.getBottom(this).toDp()
    }
    val source = component.canvasSource

    BaseScreen(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = keyboardBottomPadding),
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(ResR.string.draw),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${source.width} × ${source.height}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        },
        onGoBack = handleBack,
        navigationIcon = {
            EnhancedIconButton(onClick = handleBack) {
                Icon(
                    imageVector = Icons.Outlined.LineChevronLeft,
                    contentDescription = stringResource(CoreR.string.back_button),
                )
            }
        },
        backgroundImage = {
            val workspaceColor = if (component.workspaceDarkBg) {
                MaterialTheme.colorScheme.surfaceContainerLowest
            } else {
                MaterialTheme.colorScheme.surface
            }
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .background(workspaceColor)
            )
        },
        actions = {
            EnhancedIconButton(
                onClick = { showClearDialog = true },
                enabled = component.canClear,
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteSweep,
                    contentDescription = stringResource(ResR.string.clear),
                )
            }
            Box {
                EnhancedIconButton(onClick = { showMoreMenu = true }) {
                    Icon(
                        imageVector = Icons.Outlined.LineMore,
                        contentDescription = stringResource(CoreR.string.draw_more_options),
                    )
                }
                EnhancedDropdownMenu(
                    expanded = showMoreMenu,
                    onDismissRequest = { showMoreMenu = false },
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(CoreR.string.draw_menu_immersive)) },
                        leadingIcon = { Icon(Icons.Outlined.Fullscreen, contentDescription = null) },
                        onClick = {
                            showMoreMenu = false
                            activeBottomTab = null
                            immersiveModeState.enterImmersive()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(CoreR.string.draw_menu_toggle_backdrop)) },
                        leadingIcon = { Icon(Icons.Outlined.BackgroundColor, contentDescription = null) },
                        onClick = {
                            showMoreMenu = false
                            component.toggleWorkspaceDarkBg()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(ResR.string.share)) },
                        leadingIcon = { Icon(Icons.Outlined.LineShare, contentDescription = null) },
                        onClick = {
                            showMoreMenu = false
                            component.shareBitmap(AppToastHost::showConfetti)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(ResR.string.copy)) },
                        leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                        onClick = {
                            showMoreMenu = false
                            component.cacheCurrentImage(Clipboard::copy)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(ResR.string.edit)) },
                        leadingIcon = { Icon(Icons.Outlined.LineSingleEdit, contentDescription = null) },
                        onClick = {
                            showMoreMenu = false
                            component.cacheCurrentImage { uri ->
                                editSheetData = listOf(uri)
                            }
                        },
                    )
                }
            }
        },
        supportGlassEffect = false,
        isShowDefaultActions = false,
        showNavigationBarsPadding = false,
        immersiveModeState = immersiveModeState,
        content = {
            DrawWorkbenchCanvas(
                component = component,
                immersiveModeState = immersiveModeState,
                onOpenEyedropper = openEyedropper,
                onRegisterSnapshotProvider = { provider -> snapshotProviderRef[0] = provider },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )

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
                            text = stringResource(ResR.string.save),
                            enable = !component.isSaving,
                            onClick = {
                                estimatePreviewBitmap = snapshotProviderRef[0]?.invoke()
                                showExportSheet = true
                            },
                            icon = {
                                Icon(
                                    imageVector = Icons.Outlined.LineSave,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.width(16.dp),
                                )
                            },
                        )
                    },
                    panelContent = { tabId ->
                        when (tabId) {
                            TAB_BRUSH -> DrawBrushPanel(component = component)
                            TAB_COLOR -> DrawColorPanel(
                                component = component,
                                onOpenEyedropper = { openEyedropper(null) },
                            )

                            TAB_SHAPE -> DrawShapePanel(component = component)
                            TAB_CANVAS -> DrawCanvasPanel(
                                component = component,
                                onPickFromGallery = galleryPicker::pickImage,
                                onCaptureFromCamera = cameraPicker::pickImage,
                                onPasteFromClipboard = {
                                    val uri = readClipboardImages().firstOrNull()
                                    if (uri != null) {
                                        requestImportImage(uri)
                                    } else {
                                        AppToastHost.showFailureToast(
                                            getString(ResR.string.clipboard_paste_invalid_empty)
                                        )
                                    }
                                },
                                onOpenCustomSize = { showCustomSizeSheet = true },
                            )
                        }
                    },
                )
            }
        },
    )

    val isImageSource = source is DrawCanvasSource.Image
    val exportConfig = imageExportConfigOf(
        format = component.imageFormat,
        quality = component.quality,
        keepExif = component.saveExif,
    )
    ImageExportSheet(
        visible = showExportSheet,
        config = exportConfig,
        capabilities = ImageExportCapabilities(
            formats = ImageFormat.entries,
            supportsSaveLocation = true,
            metadataPolicies = if (isImageSource) {
                listOf(
                    ImageExportMetadataPolicy.RemoveAll,
                    ImageExportMetadataPolicy.KeepAll,
                )
            } else {
                emptyList()
            },
            respectOverwriteLock = isImageSource,
        ),
        summary = ImageExportSummary(
            itemCount = 1,
            width = source.width,
            height = source.height,
        ),
        estimateBitmap = estimatePreviewBitmap,
        saveLocation = saveLocation.displayName,
        onChooseSaveLocation = saveLocation.choose,
        onConfigChange = { updated ->
            if (updated.format != component.imageFormat) {
                component.setImageFormat(updated.format)
            }
            val nextQuality = updated.toQuality()
            if (nextQuality != component.quality) {
                component.setQuality(nextQuality)
            }
            val saveExif = updated.metadataPolicy == ImageExportMetadataPolicy.KeepAll
            if (saveExif != component.saveExif) {
                component.setSaveExif(saveExif)
            }
        },
        onDismiss = {
            showExportSheet = false
            estimatePreviewBitmap = null
        },
        onSave = {
            showExportSheet = false
            estimatePreviewBitmap = null
            component.saveBitmap(
                oneTimeSaveLocationUri = saveLocation.uri,
                onComplete = component::parseSaveResult,
            )
        },
        onShare = {
            showExportSheet = false
            estimatePreviewBitmap = null
            component.shareBitmap(AppToastHost::showConfetti)
        },
        saveEnabled = !component.isSaving,
        shareEnabled = !component.isSaving,
    )

    PickColorFromImageSheet(
        visible = showPickColorSheet,
        onDismiss = {
            showPickColorSheet = false
            component.clearColorPickerPreview()
        },
        bitmap = component.colorPickerBitmap,
        onColorChange = component::updateDrawColor,
        color = component.drawColor,
        onApplyColor = component::updateDrawColor,
    )

    DrawCustomCanvasSizeSheet(
        visible = showCustomSizeSheet,
        component = component,
        onDismiss = { showCustomSizeSheet = false },
    )

    ProcessImagesPreferenceSheet(
        uris = editSheetData,
        visible = editSheetData.isNotEmpty(),
        onDismiss = { editSheetData = emptyList() },
        onNavigate = component.onNavigate,
    )

    // 已有笔迹时导入新图：显式让用户决定保留笔迹或清空重绘，杜绝静默丢作品
    val targetImportUri = pendingImportUri
    EnhancedAlertDialog(
        visible = targetImportUri != null,
        onDismissRequest = { pendingImportUri = null },
        title = { Text(stringResource(CoreR.string.draw_import_confirm_title)) },
        text = { Text(stringResource(CoreR.string.draw_import_confirm_message)) },
        dismissButton = {
            CancelButton(
                text = stringResource(CoreR.string.draw_import_clear_strokes),
                onClick = {
                    val uri = targetImportUri ?: return@CancelButton
                    pendingImportUri = null
                    component.importImage(uri = uri, keepStrokes = false)
                },
            )
        },
        confirmButton = {
            ConfirmButton(
                text = stringResource(CoreR.string.draw_import_keep_strokes),
                onClick = {
                    val uri = targetImportUri ?: return@ConfirmButton
                    pendingImportUri = null
                    component.importImage(uri = uri, keepStrokes = true)
                },
            )
        },
    )

    EnhancedAlertDialog(
        visible = showClearDialog,
        onDismissRequest = { showClearDialog = false },
        title = { Text(stringResource(ResR.string.clear)) },
        text = { Text(stringResource(CoreR.string.draw_clear_confirm_message)) },
        dismissButton = {
            CancelButton(
                text = stringResource(ResR.string.cancel),
                onClick = { showClearDialog = false },
            )
        },
        confirmButton = {
            ConfirmButton(
                text = stringResource(ResR.string.clear),
                onClick = {
                    showClearDialog = false
                    component.clearDrawing()
                },
            )
        },
    )

    LoadingDialog(
        visible = component.isSaving || component.isImageLoading,
        onCancelLoading = component::cancelSaving,
        canCancel = component.isSaving,
    )

    ExitWithoutSavingDialog(
        onExit = component.onGoBack,
        onDismiss = { showExitDialog = false },
        visible = showExitDialog,
    )

    DrawLockScreenOrientation()
}
