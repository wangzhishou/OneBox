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

package com.t8rin.imagetoolbox.feature.compare.presentation

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.rememberImmersiveModeState
import com.t8rin.dynamic.theme.LocalDynamicThemeState
import com.t8rin.dynamic.theme.extractPrimaryColor
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportCapabilities
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportConfig
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportSummary
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.line.LineError
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLabel
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePix
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRotateRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSwapHoriz
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.t8rin.imagetoolbox.core.utils.getString
import com.t8rin.imagetoolbox.feature.compare.R as CompareR
import com.t8rin.imagetoolbox.feature.compare.presentation.components.CompareScreenContentImpl
import com.t8rin.imagetoolbox.feature.compare.presentation.components.CompareStartScreen
import com.t8rin.imagetoolbox.feature.compare.presentation.components.CompareType
import com.t8rin.imagetoolbox.feature.compare.presentation.components.ComparisonType
import com.t8rin.imagetoolbox.feature.compare.presentation.components.model.ifNotEmpty
import com.t8rin.imagetoolbox.feature.compare.presentation.screenLogic.CompareAlignStatus
import com.t8rin.imagetoolbox.feature.compare.presentation.screenLogic.CompareComponent
import com.wanbaohe.base.ui.button.ConfirmButton
import com.wanbaohe.core.ui.theme.blend
import com.wanbaohe.core.ui.utils.content_pickers.Picker
import com.wanbaohe.core.ui.utils.content_pickers.rememberImagePicker
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.isPortraitOrientationAsState
import com.wanbaohe.core.ui.widget.controls.selection.ColorRowSelector
import com.wanbaohe.core.ui.widget.controls.selection.DataSelector
import com.wanbaohe.core.ui.widget.dialogs.LoadingDialog
import com.wanbaohe.core.ui.widget.editor.EditorToolLabel
import com.wanbaohe.core.ui.widget.enhanced.EnhancedButton
import com.wanbaohe.core.ui.widget.enhanced.EnhancedChip
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.enhanced.EnhancedSlider
import com.wanbaohe.core.ui.widget.export.ImageExportSheet
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.glassDense
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import kotlinx.coroutines.delay
import net.engawapg.lib.zoomable.ZoomableDefaults.defaultZoomOnDoubleTap
import net.engawapg.lib.zoomable.rememberZoomState
import net.engawapg.lib.zoomable.zoomable
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun CompareContent(
    component: CompareComponent
) {
    val settingsState = LocalSettingsState.current
    val themeState = LocalDynamicThemeState.current
    val allowChangeColor = settingsState.allowChangeColorByImage
    val showConfetti: () -> Unit = AppToastHost::showConfetti
    val immersiveModeState = rememberImmersiveModeState()
    val isPortrait by isPortraitOrientationAsState()

    val onLoadFailure = {
        AppToastHost.showToast(
            getString(R.string.something_went_wrong),
            com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineError
        )
    }

    LaunchedEffect(component.bitmapData) {
        component.bitmapData?.ifNotEmpty { before, after ->
            if (allowChangeColor) {
                delay(100L.milliseconds)
                themeState.updateColor(
                    after.image.extractPrimaryColor()
                        .blend(before.image.extractPrimaryColor(), 0.5f)
                )
            }
        }
    }

    LaunchedEffect(component.alignStatus) {
        if (component.alignStatus == CompareAlignStatus.Failed) {
            AppToastHost.showToast(
                message = getString(CompareR.string.compare_align_failed),
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineError
            )
        }
    }

    val pairPicker = rememberImagePicker(picker = Picker.Multiple) { uris: List<Uri> ->
        component.handlePickedUris(uris, onFailure = onLoadFailure)
    }
    val singlePickerA = rememberImagePicker { uri: Uri ->
        component.updateFirstUri(uri, onFailure = onLoadFailure)
    }
    val singlePickerB = rememberImagePicker { uri: Uri ->
        component.updateSecondUri(uri, onFailure = onLoadFailure)
    }

    var isLabelsEnabled by rememberSaveable { mutableStateOf(true) }
    var showExportSheet by rememberSaveable { mutableStateOf(false) }
    var showDiffTuneSheet by rememberSaveable { mutableStateOf(false) }
    var saveLocationUri by rememberSaveable { mutableStateOf<String?>(null) }

    val saveLocationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        saveLocationUri = uri?.toString() ?: saveLocationUri
    }

    val bitmapPair = component.bitmapData
    val showStartScreen = bitmapPair == null

    BaseScreen(
        title = {
            Text(
                text = if (showStartScreen) {
                    stringResource(R.string.compare)
                } else {
                    stringResource(component.compareType.title)
                }
            )
        },
        onGoBack = component.onGoBack,
        backgroundImage = {
            Spacer(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface))
        },
        supportGlassEffect = false,
        showNavigationBarsPadding = false,
        immersiveModeState = immersiveModeState,
        actions = if (showStartScreen) {
            null
        } else {
            {
                EnhancedIconButton(onClick = component::swap) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSwapHoriz,
                        contentDescription = stringResource(CompareR.string.swap_images)
                    )
                }
                EnhancedIconButton(onClick = component::rotate) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRotateRight,
                        contentDescription = stringResource(CompareR.string.rotate_images)
                    )
                }
                if (component.compareType != CompareType.PixelByPixel) {
                    EnhancedIconButton(
                        onClick = { isLabelsEnabled = !isLabelsEnabled },
                        containerColor = if (isLabelsEnabled) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            Color.Transparent
                        }
                    ) {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLabel,
                            contentDescription = stringResource(CompareR.string.toggle_image_labels)
                        )
                    }
                }
                EnhancedIconButton(onClick = { immersiveModeState.enterImmersive() }) {
                    Icon(
                        imageVector = Icons.Outlined.Fullscreen,
                        contentDescription = stringResource(CompareR.string.compare_immersive)
                    )
                }
            }
        },
        content = {
            if (showStartScreen) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    CompareStartScreen(
                        slotAUri = component.slotAUri,
                        slotBUri = component.slotBUri,
                        onPickSlotA = singlePickerA::pickImage,
                        onPickSlotB = singlePickerB::pickImage,
                        onPickPair = pairPicker::pickImage,
                    )
                }
            } else {
                val zoomEnabled = component.compareType != CompareType.SideBySide
                val zoomState = rememberZoomState(30f, key = component.compareType)
                val zoomModifier = Modifier
                    .clipToBounds()
                    .zoomable(
                        zoomState = zoomState,
                        onDoubleTap = {
                            if (zoomEnabled) {
                                zoomState.defaultZoomOnDoubleTap(it)
                            }
                        },
                        enableOneFingerZoom = zoomEnabled,
                        zoomEnabled = zoomEnabled
                    )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    // Main preview canvas
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(zoomModifier),
                            contentAlignment = Alignment.Center,
                        ) {
                            CompareScreenContentImpl(
                                compareType = component.compareType,
                                bitmapPair = bitmapPair,
                                compareProgress = component.compareProgress,
                                onCompareProgressChange = component::setCompareProgress,
                                isPortrait = isPortrait,
                                isLabelsEnabled = isLabelsEnabled,
                                pixelByPixelCompareState = component.pixelByPixelCompareState,
                                createPixelByPixelTransformation = component::createPixelByPixelTransformation,
                                tapShowSecond = component.tapShowSecond,
                                onToggleTapImage = component::toggleTapImage,
                            )
                        }

                        // Subtle hint for Tap mode
                        if (component.compareType == CompareType.Tap && immersiveModeState.isUiVisible) {
                            GlassSurface(
                                style = GlassStyle.Thin,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 8.dp),
                            ) {
                                Text(
                                    text = stringResource(CompareR.string.compare_tap_hint),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }

                    // Context Parameter Capsule + Fixed Glass Bottom Bar (never jumps!)
                    AnimatedVisibility(visible = immersiveModeState.isUiVisible) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            CompareContextCapsule(
                                compareType = component.compareType,
                                compareProgress = component.compareProgress,
                                onProgressChange = component::setCompareProgress,
                                autoAlignEnabled = component.autoAlignEnabled,
                                alignStatus = component.alignStatus,
                                onToggleAutoAlign = component::toggleAutoAlign,
                                onReplaceA = singlePickerA::pickImage,
                                onReplaceB = singlePickerB::pickImage,
                                onOpenDiffTune = { showDiffTuneSheet = true },
                            )
                            CompareFixedBottomBar(
                                selectedType = component.compareType,
                                onSelectType = component::setCompareType,
                                onExportClick = { showExportSheet = true },
                            )
                        }
                    }
                }
            }
        }
    )

    // Diff tune sheet (color & comparison algorithm)
    EnhancedModalBottomSheet(
        visible = showDiffTuneSheet,
        onDismiss = { showDiffTuneSheet = it },
        title = stringResource(CompareType.PixelByPixel.title),
        confirmButton = {
            EnhancedButton(onClick = { showDiffTuneSheet = false }) {
                Text(stringResource(R.string.close))
            }
        }
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(12.dp)
        ) {
            ColorRowSelector(
                value = component.pixelByPixelCompareState.highlightColor,
                onValueChange = {
                    component.updatePixelByPixelCompareState(
                        component.pixelByPixelCompareState.copy(highlightColor = it)
                    )
                },
                allowAlpha = false,
                title = stringResource(R.string.highlight_color)
            )
            Spacer(Modifier.height(8.dp))
            DataSelector(
                value = component.pixelByPixelCompareState.comparisonType,
                onValueChange = {
                    component.updatePixelByPixelCompareState(
                        component.pixelByPixelCompareState.copy(comparisonType = it)
                    )
                },
                entries = ComparisonType.entries,
                title = stringResource(R.string.pixel_comparison_type),
                titleIcon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePix,
                spanCount = 1,
                shape = ShapeDefaults.bottom,
                itemContentText = { it.name },
                containerColor = Color.Unspecified
            )
        }
    }

    // Unified ImageExportSheet replacing CompareShareSheet
    val previewForExport = remember(
        bitmapPair,
        showExportSheet,
        component.compareType,
        component.compareProgress,
        component.tapShowSecond,
    ) {
        if (showExportSheet) component.getImagePreview() else null
    }
    val exportDims = remember(bitmapPair, component.compareType, component.tapShowSecond) {
        component.getExportDimensions()
    }
    ImageExportSheet(
        visible = showExportSheet,
        config = ImageExportConfig(
            format = component.exportFormat,
            quality = component.exportQuality,
        ),
        capabilities = ImageExportCapabilities(
            formats = ImageFormat.entries,
            supportsSaveLocation = true,
        ),
        summary = ImageExportSummary(
            itemCount = 1,
            width = exportDims?.first,
            height = exportDims?.second,
        ),
        estimateBitmap = previewForExport,
        saveLocation = saveLocationUri?.let {
            Uri.parse(it).lastPathSegment?.substringAfterLast(':')
        },
        onChooseSaveLocation = { saveLocationLauncher.launch(null) },
        onConfigChange = component::updateExportConfig,
        onDismiss = { showExportSheet = false },
        onSave = {
            showExportSheet = false
            component.saveBitmap(
                imageFormat = component.exportFormat,
                oneTimeSaveLocationUri = saveLocationUri,
                onComplete = component::parseSaveResult,
            )
        },
        onShare = {
            showExportSheet = false
            component.shareBitmap(
                imageFormat = component.exportFormat,
                onComplete = showConfetti,
            )
        },
        saveEnabled = bitmapPair != null && !component.isImageLoading,
        shareEnabled = bitmapPair != null && !component.isImageLoading,
    )

    LoadingDialog(
        visible = component.isImageLoading,
        onCancelLoading = component::cancelSaving
    )
}

@Composable
private fun CompareContextCapsule(
    compareType: CompareType,
    compareProgress: Float,
    onProgressChange: (Float) -> Unit,
    autoAlignEnabled: Boolean,
    alignStatus: CompareAlignStatus,
    onToggleAutoAlign: (Boolean) -> Unit,
    onReplaceA: () -> Unit,
    onReplaceB: () -> Unit,
    onOpenDiffTune: () -> Unit,
) {
    val hasSlider = compareType == CompareType.Slide ||
        compareType == CompareType.Transparency ||
        compareType == CompareType.PixelByPixel

    GlassSurface(
        style = GlassStyle.Medium,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // Top action chips: Auto-align + Replace A + Replace B (+ Diff settings)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EnhancedChip(
                    selected = autoAlignEnabled,
                    onClick = { onToggleAutoAlign(!autoAlignEnabled) },
                    selectedColor = MaterialTheme.colorScheme.primaryContainer,
                    label = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (alignStatus == CompareAlignStatus.Aligning) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.AutoFixHigh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            Text(
                                text = when (alignStatus) {
                                    CompareAlignStatus.Aligning -> stringResource(CompareR.string.compare_aligning)
                                    CompareAlignStatus.Aligned -> if (autoAlignEnabled) {
                                        stringResource(CompareR.string.compare_aligned)
                                    } else {
                                        stringResource(CompareR.string.compare_auto_align)
                                    }
                                    else -> stringResource(CompareR.string.compare_auto_align)
                                },
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                )
                EnhancedChip(
                    selected = false,
                    onClick = onReplaceA,
                    selectedColor = MaterialTheme.colorScheme.primaryContainer,
                    label = {
                        Text(
                            text = stringResource(CompareR.string.compare_replace_a),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                )
                EnhancedChip(
                    selected = false,
                    onClick = onReplaceB,
                    selectedColor = MaterialTheme.colorScheme.primaryContainer,
                    label = {
                        Text(
                            text = stringResource(CompareR.string.compare_replace_b),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                )
                if (compareType == CompareType.PixelByPixel) {
                    EnhancedChip(
                        selected = false,
                        onClick = onOpenDiffTune,
                        selectedColor = MaterialTheme.colorScheme.primaryContainer,
                        label = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Tune,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = stringResource(R.string.settings),
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                    )
                }
            }

            // Labeled contextual slider
            if (hasSlider) {
                val labelText = when (compareType) {
                    CompareType.Slide -> stringResource(
                        CompareR.string.compare_param_position,
                        compareProgress.roundToInt(),
                    )
                    CompareType.Transparency -> stringResource(
                        CompareR.string.compare_param_opacity,
                        compareProgress.roundToInt(),
                    )
                    CompareType.PixelByPixel -> stringResource(
                        CompareR.string.compare_param_sensitivity,
                        compareProgress.roundToInt(),
                    )
                    else -> ""
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = labelText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    EnhancedSlider(
                        value = compareProgress,
                        onValueChange = onProgressChange,
                        valueRange = 0f..100f,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun CompareFixedBottomBar(
    selectedType: CompareType,
    onSelectType: (CompareType) -> Unit,
    onExportClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glassDense(shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            .navigationBarsPadding()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            CompareType.entries.forEach { type ->
                val selected = type == selectedType
                val label = stringResource(type.shortLabelRes())
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .size(width = 52.dp, height = 52.dp)
                        .clip(ShapeDefaults.default)
                        .background(
                            if (selected) MaterialTheme.colorScheme.primaryContainer
                            else Color.Transparent
                        )
                        .clickable { onSelectType(type) }
                        .padding(2.dp),
                ) {
                    Icon(
                        imageVector = type.icon,
                        contentDescription = label,
                        tint = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(20.dp),
                    )
                    EditorToolLabel(
                        text = label,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        }
        Spacer(Modifier.width(4.dp))
        ConfirmButton(
            text = stringResource(R.string.export),
            onClick = onExportClick,
        )
    }
}

private fun CompareType.shortLabelRes(): Int = when (this) {
    CompareType.Slide -> CompareR.string.compare_mode_slide
    CompareType.SideBySide -> CompareR.string.compare_mode_side_by_side
    CompareType.Tap -> CompareR.string.compare_mode_tap
    CompareType.Transparency -> CompareR.string.compare_mode_transparency
    CompareType.PixelByPixel -> CompareR.string.compare_mode_diff
}
