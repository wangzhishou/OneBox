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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.rememberImmersiveModeState
import com.shifenmiao.core.R as AppR
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportCapabilities
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportSummary
import com.t8rin.imagetoolbox.core.domain.image.export.imageExportConfigOf
import com.t8rin.imagetoolbox.core.domain.image.export.toQuality
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.model.QrType
import com.t8rin.imagetoolbox.core.domain.utils.safeCast
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAutoFix
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBrush
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineError
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMarkupLayers
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePaletteTools
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRestartAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineText
import com.wanbaohe.core.ui.utils.content_pickers.rememberImagePicker
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.utils.helper.rememberBarcodeScanner
import com.wanbaohe.core.ui.utils.provider.LocalComponentActivity
import com.wanbaohe.core.ui.widget.dialogs.LoadingDialog
import com.wanbaohe.core.ui.widget.editor.GlassEditorBottomChrome
import com.wanbaohe.core.ui.widget.editor.GlassEditorTab
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.export.ImageExportSheet
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.other.InfoContainer
import com.wanbaohe.core.ui.widget.sheets.ProcessImagesPreferenceSheet
import com.wanbaohe.core.ui.widget.sheets.ZoomModalSheet
import com.wanbaohe.core.ui.widget.system.OnePrimaryButton
import com.wanbaohe.scanqrcode.presentation.components.QR_TEXT_LIMIT
import com.wanbaohe.scanqrcode.presentation.components.QrCodePreview
import com.wanbaohe.scanqrcode.presentation.components.QrContentPanel
import com.wanbaohe.scanqrcode.presentation.components.QrDecorPanel
import com.wanbaohe.scanqrcode.presentation.components.QrFloatingActions
import com.wanbaohe.scanqrcode.presentation.components.QrStudioLayout
import com.wanbaohe.scanqrcode.presentation.components.QrStylePanel
import com.wanbaohe.scanqrcode.presentation.components.QrTypeEditSheet
import com.wanbaohe.scanqrcode.presentation.components.rememberQrArtwork
import com.wanbaohe.scanqrcode.presentation.screenLogic.ScanQrCodeComponent
import kotlinx.coroutines.delay

private const val TAB_CONTENT = "content"
private const val TAB_STYLE = "style"
private const val TAB_DECOR = "decor"

@SuppressLint("StringFormatInvalid")
@Composable
fun ScanQrCodeContent(
    component: ScanQrCodeComponent,
) {
    val context = LocalComponentActivity.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val showConfetti: () -> Unit = AppToastHost::showConfetti
    val immersiveModeState = rememberImmersiveModeState()

    val params = component.params
    val artwork = rememberQrArtwork(params)
    val output = artwork.output
    var isNotScannable by remember(output) { mutableStateOf(false) }
    var requestInput by remember { mutableStateOf(false) }
    var sheetType by rememberSaveable { mutableStateOf<String?>(null) }

    var activeBottomTab by rememberSaveable { mutableStateOf<String?>(TAB_CONTENT) }
    var floatingBarExpanded by rememberSaveable { mutableStateOf(true) }
    var showMoreMenu by remember { mutableStateOf(false) }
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

    val dismissInputFocus: () -> Unit = {
        focusManager.clearFocus()
        keyboardController?.hide()
    }

    val paste: () -> Unit = {
        var pasted = false
        Clipboard.getText { text ->
            pasted = true
            component.updateParams(params.copy(content = QrType.Plain(text.take(QR_TEXT_LIMIT))))
            dismissInputFocus()
        }
        if (!pasted) AppToastHost.showFailureToast(AppR.string.clipboard_empty)
    }

    LaunchedEffect(output) {
        if (output != null) {
            delay(350)
            isNotScannable = !component.verifyScannability(output)
        }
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

    val bottomTabs = listOf(
        GlassEditorTab(
            id = TAB_CONTENT,
            label = stringResource(R.string.content),
            icon = CoreIcons.Outlined.LineText,
        ),
        GlassEditorTab(
            id = TAB_STYLE,
            label = stringResource(AppR.string.qr_studio_style),
            icon = CoreIcons.Outlined.LinePaletteTools,
        ),
        GlassEditorTab(
            id = TAB_DECOR,
            label = stringResource(AppR.string.qr_studio_decor),
            icon = CoreIcons.Outlined.LineMarkupLayers,
        ),
    )

    BaseScreen(
        modifier = Modifier.fillMaxSize(),
        consumeImeInsets = true,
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
                    if (output != null) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.share)) },
                            leadingIcon = {
                                Icon(CoreIcons.Outlined.LineShare, contentDescription = null)
                            },
                            onClick = {
                                showMoreMenu = false
                                dismissInputFocus()
                                component.shareBitmap(output, showConfetti)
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
                                component.cacheBitmap(output, Clipboard::copy)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.edit)) },
                            leadingIcon = {
                                Icon(CoreIcons.Outlined.LineBrush, contentDescription = null)
                            },
                            onClick = {
                                showMoreMenu = false
                                dismissInputFocus()
                                component.cacheBitmap(output) { editSheetData = listOf(it) }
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
        QrStudioLayout(
            visible = immersiveModeState.isUiVisible,
            onBackgroundClick = {
                dismissInputFocus()
                if (activeBottomTab != null) activeBottomTab = null else immersiveModeState.toggle()
            },
            tools = {
                QrFloatingActions(
                    expanded = floatingBarExpanded,
                    onExpandedChange = { floatingBarExpanded = it },
                    onScan = {
                        dismissInputFocus()
                        scanner.scan(contextActivity = context)
                    },
                    onGallery = {
                        dismissInputFocus()
                        analyzerImagePicker.pickImage()
                    },
                    onZoom = output?.let { image ->
                        {
                            dismissInputFocus()
                            zoomBitmap = image
                            showZoomSheet = true
                        }
                    },
                    onWarning = if (isNotScannable) ({
                        AppToastHost.showToast(
                            message = context.getString(R.string.code_may_be_not_scannable),
                            icon = CoreIcons.Outlined.LineError,
                        )
                    }) else null,
                )
            },
            preview = { modifier ->
                QrCodePreview(
                    artwork = artwork,
                    empty = params.content.raw.isEmpty(),
                    onInput = {
                        if (!immersiveModeState.isUiVisible) immersiveModeState.exitImmersive()
                        activeBottomTab = TAB_CONTENT
                        requestInput = true
                    },
                    onPaste = paste,
                    modifier = modifier,
                )
            },
        ) { panelHeight ->
            GlassEditorBottomChrome(
                tabs = bottomTabs,
                activeTabId = activeBottomTab,
                onTabClick = { tabId ->
                    dismissInputFocus()
                    activeBottomTab = if (activeBottomTab == tabId) null else tabId
                },
                maxPanelHeight = panelHeight,
                showCollapseAction = true,
                trailingAction = {
                    OnePrimaryButton(
                        text = stringResource(R.string.export),
                        enabled = output != null && !component.isSaving,
                        onClick = {
                            dismissInputFocus()
                            exportBitmap = output
                            showExportSheet = output != null
                        },
                        leadingIcon = CoreIcons.Outlined.LineSave,
                    )
                },
                panelContent = { tabId ->
                    when (tabId) {
                        TAB_CONTENT -> QrContentPanel(
                            component = component,
                            onPaste = paste,
                            requestFocus = requestInput,
                            onFocused = { requestInput = false },
                            onOpenEditSheet = { type ->
                                dismissInputFocus()
                                sheetType = when (type) {
                                    is QrType.Wifi -> "wifi"
                                    is QrType.Contact -> "contact"
                                    else -> "all"
                                }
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
        initialType = remember(sheetType) {
            when (sheetType) {
                "wifi" -> QrType.Wifi()
                "contact" -> QrType.Contact()
                else -> null
            }
        },
        onSave = { component.updateParams(params.copy(content = it)) },
        onDismiss = { sheetType = null },
        visible = sheetType != null,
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
        onDismiss = {
            showExportSheet = false
            exportBitmap = null
        },
        onSave = {
            val bitmap = exportBitmap ?: return@ImageExportSheet
            showExportSheet = false
            exportBitmap = null
            component.saveBitmap(
                bitmap = bitmap,
                oneTimeSaveLocationUri = saveLocationUri,
                onComplete = component::parseSaveResult,
            )
        },
        onShare = {
            val bitmap = exportBitmap ?: return@ImageExportSheet
            showExportSheet = false
            exportBitmap = null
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
        onDismiss = {
            showZoomSheet = false
            zoomBitmap = null
        },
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
