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
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.wanbaohe.scanqrcode.presentation

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.rememberImmersiveModeState
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportCapabilities
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportSummary
import com.t8rin.imagetoolbox.core.domain.image.export.imageExportConfigOf
import com.t8rin.imagetoolbox.core.domain.image.export.toQuality
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.utils.safeCast
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.ImageEdit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAutoFix
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineError
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImage
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImageSearch
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowUp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePaletteTools
import com.t8rin.imagetoolbox.core.resources.icons.line.LineQrScanner
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRestartAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineText
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTune
import com.t8rin.imagetoolbox.core.resources.icons.line.LineZoomIn
import com.wanbaohe.base.ui.button.PrimaryButton
import com.wanbaohe.core.ui.utils.capturable.rememberCaptureController
import com.wanbaohe.core.ui.utils.content_pickers.rememberImagePicker
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.utils.helper.rememberBarcodeScanner
import com.wanbaohe.core.ui.utils.provider.LocalComponentActivity
import com.wanbaohe.core.ui.widget.dialogs.LoadingDialog
import com.wanbaohe.core.ui.widget.editor.CollapsibleFloatingBar
import com.wanbaohe.core.ui.widget.editor.GlassEditorBottomChrome
import com.wanbaohe.core.ui.widget.editor.GlassEditorTab
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.export.ImageExportSheet
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.other.InfoContainer
import com.wanbaohe.core.ui.widget.other.renderAsQr
import com.wanbaohe.core.ui.widget.sheets.ProcessImagesPreferenceSheet
import com.wanbaohe.core.ui.widget.sheets.ZoomModalSheet
import com.wanbaohe.scanqrcode.presentation.components.QrCodePreview
import com.wanbaohe.scanqrcode.presentation.components.QrContentPanel
import com.wanbaohe.scanqrcode.presentation.components.QrDecorPanel
import com.wanbaohe.scanqrcode.presentation.components.QrStylePanel
import com.wanbaohe.scanqrcode.presentation.components.QrTypeEditSheet
import com.wanbaohe.scanqrcode.presentation.screenLogic.ScanQrCodeComponent
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val TAB_CONTENT = "content"
private const val TAB_STYLE = "style"
private const val TAB_DECOR = "decor"

@SuppressLint("StringFormatInvalid")
@Composable
fun ScanQrCodeContent(
    component: ScanQrCodeComponent,
) {
    val context = LocalComponentActivity.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val showConfetti: () -> Unit = AppToastHost::showConfetti
    val immersiveModeState = rememberImmersiveModeState()

    val params = component.params
    val hasContent = params.content.raw.isNotEmpty()
    val isNotScannable = hasContent && component.mayBeNotScannable
    val isExportEnabled = hasContent && component.isSaveEnabled

    var activeBottomTab by rememberSaveable { mutableStateOf<String?>(TAB_CONTENT) }
    var floatingBarExpanded by rememberSaveable { mutableStateOf(true) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showEditField by rememberSaveable { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }
    var showZoomSheet by remember { mutableStateOf(false) }
    var saveLocationUri by rememberSaveable { mutableStateOf<String?>(null) }
    var exportBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var zoomBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var editSheetData by remember { mutableStateOf<List<Uri>>(emptyList()) }

    val saveLocationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        saveLocationUri = uri?.toString() ?: saveLocationUri
    }

    val scanner = rememberBarcodeScanner {
        component.updateParams(params = params.copy(content = it))
    }

    val analyzerImagePicker = rememberImagePicker { uri: Uri ->
        component.readBarcodeFromImage(
            image = uri,
            onFailure = {
                AppToastHost.showFailureToast(
                    Throwable(context.getString(R.string.no_barcode_found), it)
                )
            }
        )
    }

    val captureController = rememberCaptureController()

    val dismissInputFocus: () -> Unit = {
        focusManager.clearFocus()
        keyboardController?.hide()
    }

    val captureCurrentBitmap: (onCaptured: (Bitmap) -> Unit) -> Unit = { onCaptured ->
        scope.launch {
            runCatching { captureController.bitmap() }
                .onSuccess(onCaptured)
                .onFailure(AppToastHost::showFailureToast)
        }
    }

    LaunchedEffect(params.content, params.type, params.qrParams) {
        if (params.content.raw.isEmpty()) return@LaunchedEffect
        delay(500)
        component.verifyScannability(
            image = params.qrParams.renderAsQr(
                content = params.content.raw,
                type = params.type,
            )
        )
    }

    LaunchedEffect(params.content) {
        component.processFilterTemplateFromQrContent(
            onSuccess = { filterName, filtersCount ->
                AppToastHost.showToast(
                    message = context.getString(
                        R.string.added_filter_template,
                        filterName,
                        filtersCount,
                    ),
                    icon = CoreIcons.Outlined.LineAutoFix,
                )
            }
        )
    }

    val handleBack: () -> Unit = {
        if (activeBottomTab != null) {
            dismissInputFocus()
            activeBottomTab = null
        } else {
            component.onGoBack()
        }
    }

    val keyboardBottomPadding = with(LocalDensity.current) {
        WindowInsets.ime.getBottom(this).toDp()
    }

    val bottomTabs = listOf(
        GlassEditorTab(
            id = TAB_CONTENT,
            label = stringResource(R.string.content),
            icon = CoreIcons.Outlined.LineText,
        ),
        GlassEditorTab(
            id = TAB_STYLE,
            label = stringResource(R.string.code_customization),
            icon = CoreIcons.Outlined.LinePaletteTools,
        ),
        GlassEditorTab(
            id = TAB_DECOR,
            label = stringResource(R.string.logo),
            icon = CoreIcons.Outlined.LineImage,
        ),
    )

    BaseScreen(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = keyboardBottomPadding),
        title = stringResource(R.string.qr_code_generator),
        onGoBack = handleBack,
        showNavigationBarsPadding = false,
        isShowDefaultActions = false,
        immersiveModeState = immersiveModeState,
        actions = {
            Box {
                GlassIconButton(onClick = { showMoreMenu = true }) {
                    Icon(
                        imageVector = CoreIcons.Outlined.LineMore,
                        contentDescription = stringResource(R.string.options),
                    )
                }
                EnhancedDropdownMenu(
                    expanded = showMoreMenu,
                    onDismissRequest = { showMoreMenu = false },
                ) {
                    if (isExportEnabled) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.share)) },
                            leadingIcon = {
                                Icon(CoreIcons.Outlined.LineShare, contentDescription = null)
                            },
                            onClick = {
                                showMoreMenu = false
                                dismissInputFocus()
                                captureCurrentBitmap { bitmap ->
                                    component.shareBitmap(bitmap, showConfetti)
                                }
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.copy)) },
                            leadingIcon = {
                                Icon(CoreIcons.Outlined.LineCopy, contentDescription = null)
                            },
                            onClick = {
                                showMoreMenu = false
                                dismissInputFocus()
                                captureCurrentBitmap { bitmap ->
                                    component.cacheBitmap(bitmap, Clipboard::copy)
                                }
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.edit)) },
                            leadingIcon = {
                                Icon(CoreIcons.Outlined.ImageEdit, contentDescription = null)
                            },
                            onClick = {
                                showMoreMenu = false
                                dismissInputFocus()
                                captureCurrentBitmap { bitmap ->
                                    component.cacheBitmap(bitmap) { uri ->
                                        editSheetData = listOf(uri)
                                    }
                                }
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.reset)) },
                        leadingIcon = {
                            Icon(CoreIcons.Outlined.LineRestartAlt, contentDescription = null)
                        },
                        onClick = {
                            showMoreMenu = false
                            dismissInputFocus()
                            component.resetParams()
                        },
                    )
                }
            }
        },
    ) {
        // 全画布二维码预览舞台 + 顶部可折叠悬浮工具条
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {
                        dismissInputFocus()
                        if (activeBottomTab != null) {
                            activeBottomTab = null
                        } else {
                            immersiveModeState.toggle()
                        }
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            QrCodePreview(
                captureController = captureController,
                params = params,
                onStartScan = {
                    dismissInputFocus()
                    scanner.scan(contextActivity = context)
                },
                modifier = Modifier.fillMaxSize(),
            )

            if (immersiveModeState.isUiVisible) {
                CollapsibleFloatingBar(
                    expanded = floatingBarExpanded,
                    onExpandedChange = { floatingBarExpanded = it },
                    expandContentDescription = stringResource(R.string.options),
                    collapseContentDescription = stringResource(R.string.close),
                    collapsedIcon = CoreIcons.Outlined.LineTune,
                    collapseIcon = CoreIcons.Outlined.LineKeyboardArrowUp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp),
                ) {
                    EnhancedIconButton(
                        onClick = {
                            dismissInputFocus()
                            scanner.scan(contextActivity = context)
                        },
                        modifier = Modifier.size(38.dp),
                    ) {
                        Icon(
                            imageVector = CoreIcons.Outlined.LineQrScanner,
                            contentDescription = stringResource(R.string.start_scanning),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    EnhancedIconButton(
                        onClick = {
                            dismissInputFocus()
                            analyzerImagePicker.pickImage()
                        },
                        modifier = Modifier.size(38.dp),
                    ) {
                        Icon(
                            imageVector = CoreIcons.Outlined.LineImageSearch,
                            contentDescription = stringResource(R.string.pick_image),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    if (isExportEnabled) {
                        EnhancedIconButton(
                            onClick = {
                                dismissInputFocus()
                                captureCurrentBitmap { bitmap ->
                                    zoomBitmap = bitmap
                                    showZoomSheet = true
                                }
                            },
                            modifier = Modifier.size(38.dp),
                        ) {
                            Icon(
                                imageVector = CoreIcons.Outlined.LineZoomIn,
                                contentDescription = stringResource(R.string.zoom),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    if (isNotScannable) {
                        EnhancedIconButton(
                            onClick = {
                                AppToastHost.showToast(
                                    message = context.getString(R.string.code_may_be_not_scannable),
                                    icon = CoreIcons.Outlined.LineError,
                                )
                            },
                            modifier = Modifier.size(38.dp),
                        ) {
                            Icon(
                                imageVector = CoreIcons.Outlined.LineError,
                                contentDescription = stringResource(R.string.code_may_be_not_scannable),
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }

        // 底部可折叠 Glass 控制面板 + 右侧导出按钮
        AnimatedVisibility(visible = immersiveModeState.isUiVisible) {
            GlassEditorBottomChrome(
                tabs = bottomTabs,
                activeTabId = activeBottomTab,
                onTabClick = { tabId ->
                    dismissInputFocus()
                    activeBottomTab = if (activeBottomTab == tabId) null else tabId
                },
                maxPanelHeight = 260.dp,
                showCollapseAction = true,
                trailingAction = {
                    PrimaryButton(
                        text = stringResource(R.string.export),
                        enable = isExportEnabled && !component.isSaving,
                        onClick = {
                            dismissInputFocus()
                            captureCurrentBitmap { bitmap ->
                                exportBitmap = bitmap
                                showExportSheet = true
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
                    when (tabId) {
                        TAB_CONTENT -> QrContentPanel(
                            component = component,
                            onOpenEditSheet = {
                                dismissInputFocus()
                                showEditField = true
                            },
                        )

                        TAB_STYLE -> QrStylePanel(component = component)

                        TAB_DECOR -> QrDecorPanel(component = component)
                    }
                },
            )
        }
    }

    QrTypeEditSheet(
        qrType = params.content.safeCast(),
        onSave = { component.updateParams(params.copy(content = it)) },
        onDismiss = { showEditField = false },
        visible = showEditField,
    )

    val exportConfig = imageExportConfigOf(
        format = component.imageFormat,
        quality = component.quality,
    )

    ImageExportSheet(
        visible = showExportSheet && exportBitmap != null,
        config = exportConfig,
        capabilities = ImageExportCapabilities(
            formats = ImageFormat.entries,
            supportsSaveLocation = true,
        ),
        summary = ImageExportSummary(
            itemCount = 1,
            width = exportBitmap?.width,
            height = exportBitmap?.height,
        ),
        estimateBitmap = exportBitmap,
        saveLocation = saveLocationUri?.let {
            Uri.parse(it).lastPathSegment?.substringAfterLast(':')
        },
        onChooseSaveLocation = { saveLocationLauncher.launch(null) },
        onConfigChange = { updated ->
            if (updated.format != component.imageFormat) {
                component.setImageFormat(updated.format)
            }
            val newQuality = updated.toQuality()
            if (newQuality != component.quality) {
                component.setQuality(newQuality)
            }
        },
        onDismiss = { showExportSheet = false },
        onSave = {
            val bitmap = exportBitmap ?: return@ImageExportSheet
            showExportSheet = false
            component.saveBitmap(
                bitmap = bitmap,
                oneTimeSaveLocationUri = saveLocationUri,
                onComplete = component::parseSaveResult,
            )
        },
        onShare = {
            val bitmap = exportBitmap ?: return@ImageExportSheet
            showExportSheet = false
            component.shareBitmap(bitmap, showConfetti)
        },
        saveEnabled = exportBitmap != null && !component.isSaving,
        shareEnabled = exportBitmap != null && !component.isSaving,
        content = if (isNotScannable) {
            {
                InfoContainer(
                    text = stringResource(R.string.code_may_be_not_scannable),
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    icon = CoreIcons.Outlined.LineError,
                )
            }
        } else null,
    )

    ZoomModalSheet(
        data = zoomBitmap,
        visible = showZoomSheet && zoomBitmap != null,
        onDismiss = { showZoomSheet = false },
    )

    ProcessImagesPreferenceSheet(
        uris = editSheetData,
        visible = editSheetData.isNotEmpty(),
        onDismiss = { editSheetData = emptyList() },
        onNavigate = component.onNavigate,
    )

    LoadingDialog(
        visible = component.isSaving,
        onCancelLoading = component::cancelSaving,
    )
}
