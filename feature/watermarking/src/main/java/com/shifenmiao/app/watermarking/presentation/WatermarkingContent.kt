/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2024 T8RIN (Malik Mukhametzyanov)
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file has been modified from the original ImageToolbox source.
 */

package com.shifenmiao.app.watermarking.presentation

import com.wanbaohe.core.ui.utils.helper.SaveSuccessNotifier
import android.Manifest
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.shifenmiao.app.watermarking.domain.model.WatermarkContent
import com.shifenmiao.app.watermarking.domain.model.WatermarkKind
import com.shifenmiao.app.watermarking.domain.model.usesDeviceLocation
import com.shifenmiao.app.watermarking.domain.model.watermarkCanvasLayout
import com.shifenmiao.app.watermarking.domain.preset.BuiltinWatermarkPresets
import com.shifenmiao.app.watermarking.domain.preset.WatermarkPreset
import com.shifenmiao.app.watermarking.presentation.canvas.WatermarkCanvas
import com.shifenmiao.app.watermarking.presentation.components.WatermarkBottomBar
import com.shifenmiao.app.watermarking.presentation.components.WatermarkPanelHost
import com.shifenmiao.app.watermarking.presentation.panels.WatermarkExportAdvancedOptions
import com.shifenmiao.app.watermarking.presentation.screenLogic.WatermarkingComponent
import com.shifenmiao.app.watermarking.presentation.start.WatermarkStartScreen
import com.shifenmiao.app.watermarking.presentation.start.WatermarkStartTemplate
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.rememberImmersiveModeState
import com.shifenmiao.model.event.PermissionRequest
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportCapabilities
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportConfig
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportMetadataPolicy
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportSummary
import com.t8rin.imagetoolbox.core.domain.image.export.imageExportConfigOf
import com.t8rin.imagetoolbox.core.domain.image.export.toQuality
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.filters.presentation.model.UiFilter
import com.t8rin.imagetoolbox.core.filters.presentation.widget.addFilters.AddFiltersSheet
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFullscreen
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRestartAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSingleEdit
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSimpleSettingsInteractor
import com.t8rin.imagetoolbox.core.utils.fileSize
import com.wanbaohe.core.ui.utils.content_pickers.rememberImagePicker
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.utils.helper.ContextUtils.requestPermissions
import com.wanbaohe.core.ui.utils.helper.toModel
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.utils.provider.LocalComponentActivity
import com.wanbaohe.core.ui.widget.dialogs.ExitWithoutSavingDialog
import com.wanbaohe.core.ui.widget.dialogs.LoadingDialog
import com.wanbaohe.core.ui.widget.dialogs.ResetDialog
import com.wanbaohe.core.ui.widget.enhanced.EditorPreviewBlurScope
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.export.ImageExportSection
import com.wanbaohe.core.ui.widget.export.ImageExportSheet
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassSegmentedButtonRow
import com.wanbaohe.core.ui.widget.image.AutoFilePicker
import com.wanbaohe.core.ui.widget.sheets.ProcessImagesPreferenceSheet
import com.wanbaohe.core.ui.widget.utils.AutoContentBasedColors
import com.wanbaohe.watermark.template.domain.WatermarkCreatorPreferences
import kotlinx.coroutines.launch

@Composable
fun WatermarkingContent(
    component: WatermarkingComponent,
) {
    AutoContentBasedColors(model = component.selectedUri)
    val imagePicker = rememberImagePicker { uris: List<Uri> ->
        component.setUris(
            uris = (component.uris + uris).distinct(),
            onFailure = AppToastHost::showFailureToast,
        )
    }
    AutoFilePicker(
        onAutoPick = imagePicker::pickImage,
        isPickedAlready = component.uris.isNotEmpty(),
    )
    val immersiveModeState = rememberImmersiveModeState()
    val activity = LocalComponentActivity.current
    var activePanel by rememberSaveable { mutableStateOf<WatermarkPanel?>(null) }
    var showExport by rememberSaveable { mutableStateOf(false) }
    var onlyCurrent by rememberSaveable { mutableStateOf(false) }
    var showExitDialog by rememberSaveable { mutableStateOf(false) }
    var showResetDialog by rememberSaveable { mutableStateOf(false) }
    var showMoreMenu by rememberSaveable { mutableStateOf(false) }
    var saveLocationUri by rememberSaveable { mutableStateOf<String?>(null) }
    var isComparing by rememberSaveable { mutableStateOf(false) }
    var editSheetData by remember { mutableStateOf(listOf<Uri>()) }
    var showFullFilterSheet by rememberSaveable { mutableStateOf(false) }
    var selectedStartPresetId by rememberSaveable {
        mutableStateOf(
            component.activePresetId ?: component.recentTemplateId ?: WatermarkStartTemplate.LEICA.presetId,
        )
    }
    var userTouchedStartPreset by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(component.recentTemplateId) {
        val recent = component.recentTemplateId
        if (!userTouchedStartPreset && component.activePresetId == null && recent != null) {
            selectedStartPresetId = if (recent == WatermarkCreatorPreferences.PRESET_BLANK) {
                null
            } else {
                recent
            }
        }
    }
    var editTextAfterPick by rememberSaveable { mutableStateOf(false) }
    val saveLocationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        saveLocationUri = uri?.toString() ?: saveLocationUri
    }
    val settingsState = LocalSettingsState.current
    val settingsInteractor = LocalSimpleSettingsInteractor.current
    val settingsScope = rememberCoroutineScope()
    val showGuide = component.uris.isEmpty()
    val displayBitmap = component.displayBitmap
    val quickFilters = remember { UiFilter.sortedGroupedEntries.firstOrNull().orEmpty() }
    val isToolRailVisible = activePanel == WatermarkPanel.TOOLS
    val dockPanelVisible = activePanel != null &&
        activePanel != WatermarkPanel.TOOLS &&
        !isComparing &&
        displayBitmap != null
    val exportConfig = imageExportConfigOf(
        format = component.imageFormat,
        quality = component.quality,
    ).copy(
        metadataPolicy = when {
            !component.keepExif -> ImageExportMetadataPolicy.RemoveAll
            component.stripLocationMetadata -> ImageExportMetadataPolicy.KeepWithoutLocation
            else -> ImageExportMetadataPolicy.KeepAll
        },
    )
    val exportItemCount = if (onlyCurrent || component.privacy.isActive) 1 else component.uris.size
    val exportBitmap = displayBitmap
    val exportLayout = exportBitmap?.let {
        watermarkCanvasLayout(it.width, it.height, component.document.frame, component.document.mount)
    }
    val hiddenWatermarkBlocked = component.document.hiddenWatermark.enabled &&
        !component.imageFormat.keepsHiddenWatermark()
    val defaultText = stringResource(R.string.watermark_default_text)
    val defaultStamp = stringResource(R.string.watermark_default_stamp)
    val warnIfHiddenWillBeLost = {
        if (component.document.hiddenWatermark.enabled && !component.imageFormat.keepsHiddenWatermark()) {
            AppToastHost.showToast(R.string.watermark_hidden_lossy_warning)
        }
    }
    val onPresetApplied = { preset: WatermarkPreset ->
        if (preset.id == com.wanbaohe.watermark.template.domain.BuiltinTemplateId.PRIVACY_REDACTION.id) {
            activePanel = WatermarkPanel.PRIVACY
        } else if (preset.id == BuiltinWatermarkPresets.PHOTO_MOUNT) {
            activePanel = WatermarkPanel.MOUNT
        } else {
            val needsLogo = preset.document.elements.any { element ->
                val image = element.content as? WatermarkContent.Image
                image != null && image.imageData.isBlank()
            }
            activePanel = if (needsLogo) WatermarkPanel.PROPERTIES else null
        }
    }
    val requestLocation = {
        activity.requestPermissions(
            permissions = arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ),
            permissionRequest = PermissionRequest.LOCATION,
            onSuccess = component::refreshDynamicData,
            onFailed = { AppToastHost.showFailureToast(R.string.watermark_location_permission_required) },
        )
    }
    val startFromTemplate: (WatermarkPreset?) -> Unit = { preset ->
        component.rememberRecentTemplate(preset?.id ?: WatermarkCreatorPreferences.PRESET_BLANK)
        editTextAfterPick = preset?.id == BuiltinWatermarkPresets.DOCUMENT_USE ||
            (preset?.id == BuiltinWatermarkPresets.SIGNATURE && component.lastSignature.isBlank())
        if (preset != null) component.applyPreset(preset) else component.applyBlankDocument()
        if (preset?.document?.usesDeviceLocation() == true) requestLocation()
        if (preset != null) onPresetApplied(preset) else activePanel = null
        imagePicker.pickImage()
    }
    LaunchedEffect(component.selectedUri) {
        isComparing = false
        if (editTextAfterPick && component.selectedUri != Uri.EMPTY) {
            activePanel = WatermarkPanel.PROPERTIES
            editTextAfterPick = false
        }
    }
    var handoffOpened by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(component.activePresetId) {
        if (component.fromCapture && !handoffOpened && component.activePresetId != null) {
            handoffOpened = true
            when (component.activePresetId) {
                BuiltinWatermarkPresets.DOCUMENT_USE -> activePanel = WatermarkPanel.PROPERTIES
                BuiltinWatermarkPresets.PHOTO_MOUNT -> activePanel = WatermarkPanel.MOUNT
            }
        }
    }
    LaunchedEffect(component.privacy.isActive) {
        if (!component.privacy.isActive && activePanel == WatermarkPanel.PRIVACY) {
            activePanel = WatermarkPanel.PRESETS
        }
    }

    EditorPreviewBlurScope {
        BaseScreen(
            modifier = Modifier.fillMaxSize(),
            title = {
                Column {
                    Text(stringResource(R.string.watermarking))
                    if (component.document.hiddenWatermark.enabled) {
                        Text(
                            text = stringResource(R.string.watermark_hidden_enabled),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            onGoBack = {
                when {
                    activePanel != null -> activePanel = null
                    immersiveModeState.isImmersive -> immersiveModeState.exitImmersive()
                    component.haveChanges -> showExitDialog = true
                    else -> component.onGoBack()
                }
            },
            showNavigationBarsPadding = false,
            consumeImeInsets = true,
            immersiveModeState = immersiveModeState,
            actions = if (showGuide) {
                null
            } else {
                {
                    Box {
                        GlassIconButton(onClick = { showMoreMenu = true }) {
                            Icon(
                                imageVector = Icons.Outlined.LineMore,
                                contentDescription = stringResource(R.string.options),
                            )
                        }
                        EnhancedDropdownMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false },
                        ) {
                            val hasImage = component.internalBitmap != null
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.share)) },
                                leadingIcon = { Icon(Icons.Outlined.LineShare, contentDescription = null) },
                                enabled = hasImage,
                                onClick = {
                                    showMoreMenu = false
                                    warnIfHiddenWillBeLost()
                                    component.shareBitmaps(onComplete = {})
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.copy)) },
                                leadingIcon = { Icon(Icons.Outlined.LineCopy, contentDescription = null) },
                                enabled = hasImage,
                                onClick = {
                                    showMoreMenu = false
                                    warnIfHiddenWillBeLost()
                                    component.cacheCurrentImage(Clipboard::copy)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.edit)) },
                                leadingIcon = { Icon(Icons.Outlined.LineSingleEdit, contentDescription = null) },
                                enabled = hasImage,
                                onClick = {
                                    showMoreMenu = false
                                    component.cacheImages { editSheetData = it }
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.watermark_immersive)) },
                                leadingIcon = { Icon(Icons.Outlined.LineFullscreen, contentDescription = null) },
                                enabled = hasImage,
                                onClick = {
                                    showMoreMenu = false
                                    activePanel = null
                                    immersiveModeState.enterImmersive()
                                },
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        stringResource(
                                            if (component.activePresetId == null) R.string.reset
                                            else R.string.watermark_restore_preset,
                                        ),
                                    )
                                },
                                leadingIcon = { Icon(Icons.Outlined.LineRestartAlt, contentDescription = null) },
                                enabled = hasImage,
                                onClick = {
                                    showMoreMenu = false
                                    showResetDialog = true
                                },
                            )
                        }
                    }
                }
            },
            content = {
                if (showGuide) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        WatermarkStartScreen(
                            selectedPresetId = selectedStartPresetId,
                            onSelect = {
                                userTouchedStartPreset = true
                                selectedStartPresetId = it
                                component.rememberRecentTemplate(it ?: WatermarkCreatorPreferences.PRESET_BLANK)
                            },
                            customPresets = component.customPresets,
                            lastSignature = component.lastSignature,
                            onStart = startFromTemplate,
                            onOpenCamera = {
                                component.onNavigate(
                                    Screen.CameraWatermark(
                                        presetId = selectedStartPresetId ?: WatermarkCreatorPreferences.PRESET_BLANK,
                                    ),
                                )
                            },
                        )
                    }
                } else {
                    WatermarkCanvas(
                        bitmap = displayBitmap,
                        frame = component.document.frame,
                        mount = component.document.mount,
                        resolvedElements = component.resolvedElements,
                        selectedElementId = component.selectedElementId,
                        isLoading = component.isImageLoading ||
                            (component.isResolving && component.resolvedElements.isEmpty()) ||
                            component.privacy.analysisState.isRunning,
                        isComparing = isComparing,
                        isToolRailVisible = isToolRailVisible,
                        canUndo = component.canUndo,
                        canRedo = component.canRedo,
                        resetEnabled = component.internalBitmap != null,
                        resetDescriptionRes = if (component.activePresetId == null) {
                            R.string.reset_image
                        } else {
                            R.string.watermark_restore_preset
                        },
                        onReset = { showResetDialog = true },
                        immersiveModeState = immersiveModeState,
                        onCompareChange = { isComparing = it },
                        onUndo = component::undo,
                        onRedo = component::redo,
                        onSelectElement = component::selectElement,
                        onTransformStart = component::beginCompoundEdit,
                        onTransformChange = { id, transform ->
                            component.updateElement(id, recordHistory = false) { it.copy(transform = transform) }
                        },
                        onTransformEnd = { id, transform ->
                            component.updateElement(id, recordHistory = false) { it.copy(transform = transform) }
                            component.endCompoundEdit()
                        },
                        onDeleteElement = { id ->
                            component.selectElement(id)
                            component.removeSelectedElement()
                        },
                        onEditElement = { activePanel = WatermarkPanel.PROPERTIES },
                        onAddElement = { kind ->
                            val label = when (kind) {
                                WatermarkKind.TEXT -> defaultText
                                WatermarkKind.STAMP -> defaultStamp
                                else -> ""
                            }
                            component.addElement(kind, label)
                            activePanel = WatermarkPanel.PROPERTIES
                            if (kind == WatermarkKind.WEATHER) requestLocation()
                        },
                        onBlankTap = {
                            when {
                                activePanel != null -> activePanel = null
                                immersiveModeState.isImmersive -> immersiveModeState.exitImmersive()
                                component.selectedElementId != null -> component.selectElement(null)
                                component.privacy.selectedRegionId != null -> component.privacy.selectRegion(null)
                                else -> immersiveModeState.enterImmersive()
                            }
                        },
                        imageIndex = component.uris.indexOf(component.selectedUri) + 1,
                        imageCount = component.uris.size,
                        onPreviousImage = component::selectLeftUri,
                        onNextImage = component::selectRightUri,
                        hasElements = component.document.elements.isNotEmpty(),
                        hiddenOnly = component.document.hiddenWatermark.enabled &&
                            component.document.elements.none { it.transform.visible },
                        privacyDocument = if (component.privacy.isActive) {
                            component.privacy.document
                        } else null,
                        selectedPrivacyRegionId = component.privacy.selectedRegionId,
                        isPrivacyDrawing = component.privacy.isDrawing,
                        onSelectPrivacyRegion = component.privacy::selectRegion,
                        onPrivacyBoundsChange = component.privacy::updateRegionBounds,
                        onDeletePrivacyRegion = component.privacy::deleteRegion,
                        onAddPrivacyRegion = component.privacy::addRegion,
                        createPrivacyPreview = component.privacy::renderPreview,
                        createVisuals = { width, height, bandHeight ->
                            component.createPreviewVisuals(width, height, bandHeight)
                        },
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )
                    AnimatedVisibility(visible = immersiveModeState.isUiVisible) {
                        WatermarkBottomBar(
                            activePanel = activePanel,
                            isPrivacyActive = component.privacy.isActive,
                            panelVisible = dockPanelVisible,
                            onPanelClick = { panel ->
                                activePanel = if (activePanel == panel) null else panel
                            },
                            onExportClick = { showExport = true },
                            panelContent = { panel ->
                                WatermarkPanelHost(
                                    panel = panel,
                                    component = component,
                                    quickFilters = quickFilters,
                                    onOpenFullFilterCatalog = { showFullFilterSheet = true },
                                    onPresetApplied = onPresetApplied,
                                    onRequestLocation = requestLocation,
                                    onPickImages = imagePicker::pickImage,
                                )
                            },
                        )
                    }
                }
            },
        )

        val onFullFilterPicked: (UiFilter<*>) -> Unit = { filter ->
            component.addFilter(filter)
            showFullFilterSheet = false
        }
        AddFiltersSheet(
            component = component.addFiltersSheetComponent,
            filterTemplateCreationSheetComponent = component.filterTemplateCreationSheetComponent,
            visible = showFullFilterSheet,
            onDismiss = { showFullFilterSheet = false },
            previewBitmap = displayBitmap,
            onFilterPicked = onFullFilterPicked,
            onFilterPickedWithParams = onFullFilterPicked,
            canAddTemplates = false,
        )
        ImageExportSheet(
            visible = showExport,
            config = exportConfig,
            capabilities = ImageExportCapabilities(
                formats = ImageFormat.entries,
                supportsSaveLocation = true,
                supportsBackgroundColor = component.document.mount == null && exportBitmap?.hasAlpha() == true,
                metadataPolicies = ImageExportMetadataPolicy.entries,
                respectOverwriteLock = true,
            ),
            summary = ImageExportSummary(
                itemCount = exportItemCount,
                width = exportLayout?.width,
                height = exportLayout?.height,
                sourceSizeBytes = component.selectedUri.fileSize(),
            ),
            estimateBitmap = exportBitmap,
            saveLocation = saveLocationUri?.let {
                Uri.parse(it).lastPathSegment?.substringAfterLast(':')
            },
            onChooseSaveLocation = { saveLocationLauncher.launch(null) },
            onConfigChange = component::updateImageExportConfig,
            onDismiss = { showExport = false },
            onSave = {
                showExport = false
                component.saveBitmaps(
                    oneTimeSaveLocationUri = saveLocationUri,
                    onlyCurrent = onlyCurrent,
                    onResult = { SaveSuccessNotifier.notifyAll(it, celebrate = false) },
                )
            },
            onShare = {
                showExport = false
                component.shareBitmaps(
                    onlyCurrent = onlyCurrent,
                    onComplete = {},
                )
            },
            saveEnabled = component.uris.isNotEmpty() && !component.isSaving,
            shareEnabled = component.uris.isNotEmpty() && !component.isSaving,
            blockingMessage = if (hiddenWatermarkBlocked) {
                stringResource(R.string.watermark_hidden_lossy_warning)
            } else {
                null
            },
            onFixBlocking = if (hiddenWatermarkBlocked) {
                { component.setImageFormat(ImageFormat.Png.Lossless) }
            } else {
                null
            },
            backgroundColor = settingsState.backgroundForNoAlphaImageFormats,
            onBackgroundColorChange = { color ->
                settingsScope.launch {
                    settingsInteractor.setBackgroundColorForNoAlphaFormats(color.toModel())
                }
            },
            content = {
                if (component.uris.size > 1 && !component.privacy.isActive) {
                    ImageExportSection(
                        title = stringResource(R.string.image_export_items, exportItemCount)
                    ) {
                        GlassSegmentedButtonRow(
                            options = listOf(true, false),
                            selectedOption = onlyCurrent,
                            onOptionSelected = { onlyCurrent = it },
                            label = { current ->
                                Text(
                                    stringResource(
                                        if (current) R.string.watermark_current_image
                                        else R.string.watermark_all_images
                                    )
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            },
            advancedContent = {
                WatermarkExportAdvancedOptions(
                    currentHiddenWatermark = component.currentHiddenWatermark,
                    hiddenWatermark = component.document.hiddenWatermark,
                    supportsHiddenWatermark = component.document.elements.any {
                        it.content is WatermarkContent.Text || it.content is WatermarkContent.Image
                    },
                    onHiddenWatermarkChange = component::updateHiddenWatermark,
                    onHiddenRejected = {
                        AppToastHost.showFailureToast(R.string.watermark_hidden_needs_content)
                    },
                )
            },
        )

        ProcessImagesPreferenceSheet(
            uris = editSheetData,
            visible = editSheetData.isNotEmpty(),
            onDismiss = { editSheetData = emptyList() },
            onNavigate = component.onNavigate,
        )
        ResetDialog(
            visible = showResetDialog,
            onDismiss = { showResetDialog = false },
            title = stringResource(
                if (component.activePresetId == null) R.string.watermark_reset_title
                else R.string.watermark_restore_preset_title
            ),
            text = stringResource(
                if (component.activePresetId == null) R.string.watermark_reset_sub
                else R.string.watermark_restore_preset_sub
            ),
            confirmText = stringResource(
                if (component.activePresetId == null) R.string.reset
                else R.string.watermark_restore_preset
            ),
            onReset = component::resetDocument,
        )
        LoadingDialog(
            visible = component.isSaving,
            done = component.done,
            left = component.left,
            onCancelLoading = component::cancelSaving,
        )
        ExitWithoutSavingDialog(
            onExit = component.onGoBack,
            onDismiss = { showExitDialog = false },
            visible = showExitDialog,
        )
    }
}

private fun WatermarkingComponent.updateImageExportConfig(config: ImageExportConfig) {
    if (imageFormat != config.format) setImageFormat(config.format)
    val updatedQuality = config.toQuality()
    if (quality != updatedQuality) setQuality(updatedQuality)

    val keepExif = config.metadataPolicy != ImageExportMetadataPolicy.RemoveAll
    val stripLocation = config.metadataPolicy == ImageExportMetadataPolicy.KeepWithoutLocation
    if (this.keepExif != keepExif) toggleKeepExif(keepExif)
    if (stripLocationMetadata != stripLocation) toggleStripLocationMetadata(stripLocation)
}
