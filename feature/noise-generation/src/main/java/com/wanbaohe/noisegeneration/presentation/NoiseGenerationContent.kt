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

package com.wanbaohe.noisegeneration.presentation

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.rememberImmersiveModeState
import com.smarttoolfactory.extendedcolors.util.roundToTwoDigits
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportCapabilities
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportConfig
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportSummary
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.image.model.ImageInfo
import com.t8rin.imagetoolbox.core.domain.image.model.Quality
import com.t8rin.imagetoolbox.core.domain.utils.roundTo
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.R as CoreRes
import com.t8rin.imagetoolbox.core.resources.icons.ImageEdit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAspectRatio
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCasino
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowUp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRampLeft
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSettingsEthernet
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTune
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWaves
import com.t8rin.imagetoolbox.core.resources.icons.line.LineZoomIn
import com.wanbaohe.base.ui.button.PrimaryButton
import com.wanbaohe.core.ui.utils.animation.animate
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.utils.state.derivedValueOf
import com.wanbaohe.core.ui.widget.controls.ResizeImageField
import com.wanbaohe.core.ui.widget.controls.selection.DataSelector
import com.wanbaohe.core.ui.widget.dialogs.LoadingDialog
import com.wanbaohe.core.ui.widget.editor.CollapsibleFloatingBar
import com.wanbaohe.core.ui.widget.editor.EditorPagedPanel
import com.wanbaohe.core.ui.widget.editor.EditorPanelTab
import com.wanbaohe.core.ui.widget.editor.GlassEditorBottomChrome
import com.wanbaohe.core.ui.widget.editor.GlassEditorTab
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.enhanced.EnhancedLoadingIndicator
import com.wanbaohe.core.ui.widget.enhanced.EnhancedSliderItem
import com.wanbaohe.core.ui.widget.export.ImageExportSheet
import com.wanbaohe.core.ui.widget.image.Picture
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.sheets.ProcessImagesPreferenceSheet
import com.wanbaohe.core.ui.widget.sheets.ZoomModalSheet
import com.wanbaohe.noisegeneration.domain.model.CellularDistanceFunction
import com.wanbaohe.noisegeneration.domain.model.CellularReturnType
import com.wanbaohe.noisegeneration.domain.model.DomainWarpType
import com.wanbaohe.noisegeneration.domain.model.FractalType
import com.wanbaohe.noisegeneration.domain.model.NoiseParams
import com.wanbaohe.noisegeneration.domain.model.NoiseType
import com.wanbaohe.noisegeneration.presentation.screenLogic.NoiseGenerationComponent
import kotlin.math.roundToInt
import kotlin.random.Random
import net.engawapg.lib.zoomable.rememberZoomState
import net.engawapg.lib.zoomable.zoomable

private const val TAB_NOISE = "noise"
private const val TAB_SIZE = "size"

@Composable
fun NoiseGenerationContent(
    component: NoiseGenerationComponent,
) {
    val showConfetti: () -> Unit = AppToastHost::showConfetti
    val immersiveModeState = rememberImmersiveModeState()

    var activeBottomTab by rememberSaveable { mutableStateOf<String?>(TAB_NOISE) }
    var floatingBarExpanded by rememberSaveable { mutableStateOf(true) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showExportSheet by rememberSaveable { mutableStateOf(false) }
    var showZoomSheet by rememberSaveable { mutableStateOf(false) }
    var saveLocationUri by rememberSaveable { mutableStateOf<String?>(null) }
    var editSheetData by remember { mutableStateOf<List<Uri>>(emptyList()) }

    val saveLocationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        saveLocationUri = uri?.toString() ?: saveLocationUri
    }

    val onBack: () -> Unit = {
        if (activeBottomTab != null) {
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
            id = TAB_NOISE,
            label = stringResource(CoreRes.string.noise_type),
            icon = CoreIcons.Outlined.LineWaves,
        ),
        GlassEditorTab(
            id = TAB_SIZE,
            label = stringResource(CoreRes.string.just_size),
            icon = CoreIcons.Outlined.LineAspectRatio,
        ),
    )

    BaseScreen(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = keyboardBottomPadding),
        title = stringResource(CoreRes.string.noise_generation),
        onGoBack = onBack,
        showNavigationBarsPadding = false,
        isShowDefaultActions = false,
        immersiveModeState = immersiveModeState,
        actions = {
            Box {
                EnhancedIconButton(onClick = { showMoreMenu = true }) {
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
                        onClick = {
                            showMoreMenu = false
                            component.shareNoise(showConfetti)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(CoreRes.string.copy)) },
                        leadingIcon = {
                            Icon(CoreIcons.Outlined.LineCopy, contentDescription = null)
                        },
                        onClick = {
                            showMoreMenu = false
                            component.cacheCurrentNoise(Clipboard::copy)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(CoreRes.string.edit)) },
                        leadingIcon = {
                            Icon(CoreIcons.Outlined.ImageEdit, contentDescription = null)
                        },
                        onClick = {
                            showMoreMenu = false
                            component.cacheCurrentNoise { editSheetData = listOf(it) }
                        },
                    )
                }
            }
        },
    ) {
        Box(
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
            Picture(
                model = component.previewBitmap,
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .zoomable(rememberZoomState())
                    .aspectRatio(component.noiseSize.safeAspectRatio.animate()),
                shape = MaterialTheme.shapes.medium,
                contentScale = ContentScale.FillBounds,
            )

            if (component.isImageLoading) {
                EnhancedLoadingIndicator()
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .padding(start = 6.dp)
                            .clip(ShapeDefaults.circle)
                            .background(MaterialTheme.colorScheme.secondaryContainer)
                            .clickable { activeBottomTab = TAB_SIZE }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "${component.noiseSize.width}×${component.noiseSize.height}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }

                    EnhancedIconButton(
                        onClick = {
                            component.updateParams(
                                component.noiseParams.copy(seed = Random.nextInt(-10000, 10001))
                            )
                        },
                        modifier = Modifier.size(38.dp),
                    ) {
                        Icon(
                            imageVector = CoreIcons.Outlined.LineCasino,
                            contentDescription = stringResource(CoreRes.string.seed),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    if (component.previewBitmap != null) {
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
                }
            }
        }

        AnimatedVisibility(visible = immersiveModeState.isUiVisible) {
            GlassEditorBottomChrome(
                tabs = bottomTabs,
                activeTabId = activeBottomTab,
                onTabClick = { tabId ->
                    activeBottomTab = if (activeBottomTab == tabId) null else tabId
                },
                maxPanelHeight = 250.dp,
                trailingAction = {
                    PrimaryButton(
                        text = stringResource(CoreRes.string.save),
                        enable = !component.isSaving,
                        onClick = { showExportSheet = true },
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
                        TAB_NOISE -> NoiseParamsPanel(
                            value = component.noiseParams,
                            onValueChange = component::updateParams,
                        )
                        TAB_SIZE -> NoiseSizePanel(component = component)
                    }
                },
            )
        }
    }

    val exportConfig = ImageExportConfig(
        format = component.imageFormat,
        quality = component.quality.qualityValue,
    )

    ImageExportSheet(
        visible = showExportSheet,
        config = exportConfig,
        capabilities = ImageExportCapabilities(
            formats = ImageFormat.entries,
            supportsSaveLocation = true,
        ),
        summary = ImageExportSummary(
            itemCount = 1,
            width = component.noiseSize.width,
            height = component.noiseSize.height,
        ),
        estimateBitmap = component.previewBitmap,
        saveLocation = saveLocationUri?.let {
            Uri.parse(it).lastPathSegment?.substringAfterLast(':')
        },
        onChooseSaveLocation = { saveLocationLauncher.launch(null) },
        onConfigChange = { updated ->
            if (updated.format != component.imageFormat) {
                component.setImageFormat(updated.format)
            }
            val currentQuality = component.quality
            val newQuality = when {
                updated.format is ImageFormat.Png.Lossy && currentQuality is Quality.PngLossy -> {
                    currentQuality.copy(compressionLevel = updated.quality)
                }
                (updated.format is ImageFormat.Tif || updated.format is ImageFormat.Tiff) &&
                    currentQuality is Quality.Tiff -> {
                    currentQuality.copy(compressionScheme = updated.quality)
                }
                else -> Quality.Base(updated.quality)
            }.coerceIn(updated.format)
            if (newQuality != currentQuality) {
                component.setQuality(newQuality)
            }
        },
        onDismiss = { showExportSheet = false },
        onSave = {
            showExportSheet = false
            component.saveNoise(
                oneTimeSaveLocationUri = saveLocationUri,
                onComplete = component::parseSaveResult,
            )
        },
        onShare = {
            showExportSheet = false
            component.shareNoise(showConfetti)
        },
        saveEnabled = !component.isSaving,
        shareEnabled = !component.isSaving,
    )

    ZoomModalSheet(
        data = component.previewBitmap,
        visible = showZoomSheet,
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

@Composable
private fun NoiseParamsPanel(
    value: NoiseParams,
    onValueChange: (NoiseParams) -> Unit,
) {
    val basicLabel = stringResource(CoreRes.string.properties)
    val fractalLabel = stringResource(CoreRes.string.fractal_type)
    val warpLabel = stringResource(CoreRes.string.domain_warp)
    val subTabs = remember(basicLabel, fractalLabel, warpLabel) {
        listOf(
            EditorPanelTab(id = "basic", label = basicLabel),
            EditorPanelTab(id = "fractal", label = fractalLabel),
            EditorPanelTab(id = "warp", label = warpLabel),
        )
    }

    EditorPagedPanel(
        tabs = subTabs,
        userScrollEnabled = false,
    ) { page ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when (page) {
                0 -> {
                    DataSelector(
                        value = value.noiseType,
                        onValueChange = { onValueChange(value.copy(noiseType = it)) },
                        entries = NoiseType.entries,
                        title = stringResource(CoreRes.string.noise_type),
                        titleIcon = null,
                        itemContentText = { it.name },
                        spanCount = 2,
                        containerColor = Color.Unspecified,
                    )
                    EnhancedSliderItem(
                        value = value.seed,
                        icon = CoreIcons.Outlined.LineSettingsEthernet,
                        title = stringResource(CoreRes.string.seed),
                        valueRange = -10000f..10000f,
                        internalStateTransformation = { it.roundToInt() },
                        onValueChange = { onValueChange(value.copy(seed = it.toInt())) },
                        shape = ShapeDefaults.extraLarge,
                    )
                    EnhancedSliderItem(
                        value = value.frequency,
                        icon = CoreIcons.Outlined.LineWaves,
                        title = stringResource(CoreRes.string.frequency),
                        valueRange = -0.5f..0.5f,
                        internalStateTransformation = { it.roundTo(3) },
                        onValueChange = { onValueChange(value.copy(frequency = it)) },
                        shape = ShapeDefaults.extraLarge,
                    )
                }

                1 -> {
                    DataSelector(
                        value = value.fractalType,
                        onValueChange = { onValueChange(value.copy(fractalType = it)) },
                        entries = FractalType.entries,
                        title = stringResource(CoreRes.string.fractal_type),
                        titleIcon = null,
                        itemContentText = { it.name },
                        spanCount = 2,
                        containerColor = Color.Unspecified,
                    )
                    AnimatedVisibility(value.fractalType != FractalType.None) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            EnhancedSliderItem(
                                value = value.fractalOctaves,
                                title = stringResource(CoreRes.string.octaves),
                                valueRange = 1f..5f,
                                steps = 3,
                                internalStateTransformation = { it.roundToInt() },
                                onValueChange = { onValueChange(value.copy(fractalOctaves = it.toInt())) },
                                shape = ShapeDefaults.extraLarge,
                            )
                            EnhancedSliderItem(
                                value = value.fractalLacunarity,
                                title = stringResource(CoreRes.string.lacunarity),
                                valueRange = -50f..50f,
                                internalStateTransformation = { it.roundToTwoDigits() },
                                onValueChange = { onValueChange(value.copy(fractalLacunarity = it)) },
                                shape = ShapeDefaults.extraLarge,
                            )
                            EnhancedSliderItem(
                                value = value.fractalGain,
                                title = stringResource(CoreRes.string.gain),
                                valueRange = -10f..10f,
                                internalStateTransformation = { it.roundToTwoDigits() },
                                onValueChange = { onValueChange(value.copy(fractalGain = it)) },
                                shape = ShapeDefaults.extraLarge,
                            )
                            EnhancedSliderItem(
                                value = value.fractalWeightedStrength,
                                title = stringResource(CoreRes.string.weighted_strength),
                                valueRange = -3f..3f,
                                internalStateTransformation = { it.roundToTwoDigits() },
                                onValueChange = { onValueChange(value.copy(fractalWeightedStrength = it)) },
                                shape = ShapeDefaults.extraLarge,
                            )
                            AnimatedVisibility(value.fractalType == FractalType.PingPong) {
                                EnhancedSliderItem(
                                    value = value.fractalPingPongStrength,
                                    title = stringResource(CoreRes.string.ping_pong_strength),
                                    valueRange = 0f..20f,
                                    internalStateTransformation = { it.roundToTwoDigits() },
                                    onValueChange = { onValueChange(value.copy(fractalPingPongStrength = it)) },
                                    shape = ShapeDefaults.extraLarge,
                                )
                            }
                        }
                    }
                    AnimatedVisibility(value.noiseType == NoiseType.Cellular) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            DataSelector(
                                value = value.cellularDistanceFunction,
                                onValueChange = { onValueChange(value.copy(cellularDistanceFunction = it)) },
                                entries = CellularDistanceFunction.entries,
                                title = stringResource(CoreRes.string.distance_function),
                                titleIcon = null,
                                itemContentText = { it.name },
                                spanCount = 2,
                                containerColor = Color.Unspecified,
                            )
                            DataSelector(
                                value = value.cellularReturnType,
                                onValueChange = { onValueChange(value.copy(cellularReturnType = it)) },
                                entries = CellularReturnType.entries,
                                title = stringResource(CoreRes.string.return_type),
                                titleIcon = null,
                                itemContentText = { it.name },
                                spanCount = 2,
                                containerColor = Color.Unspecified,
                            )
                            EnhancedSliderItem(
                                value = value.cellularJitter,
                                title = stringResource(CoreRes.string.jitter),
                                valueRange = -10f..10f,
                                internalStateTransformation = { it.roundToTwoDigits() },
                                onValueChange = { onValueChange(value.copy(cellularJitter = it)) },
                                shape = ShapeDefaults.extraLarge,
                            )
                        }
                    }
                }

                else -> {
                    DataSelector(
                        value = value.domainWarpType,
                        onValueChange = { onValueChange(value.copy(domainWarpType = it)) },
                        entries = DomainWarpType.entries,
                        title = stringResource(CoreRes.string.domain_warp),
                        titleIcon = null,
                        itemContentText = { it.name },
                        spanCount = 2,
                        containerColor = Color.Unspecified,
                    )
                    EnhancedSliderItem(
                        value = value.domainWarpAmp,
                        icon = CoreIcons.Outlined.LineRampLeft,
                        title = stringResource(CoreRes.string.amplitude),
                        valueRange = -2000f..2000f,
                        internalStateTransformation = { it.roundToTwoDigits() },
                        onValueChange = { onValueChange(value.copy(domainWarpAmp = it)) },
                        shape = ShapeDefaults.extraLarge,
                    )
                    Spacer(Modifier.height(2.dp))
                }
            }
        }
    }
}

@Composable
private fun NoiseSizePanel(
    component: NoiseGenerationComponent,
) {
    val tabLabel = stringResource(CoreRes.string.just_size)
    EditorPagedPanel(
        tabs = remember(tabLabel) { listOf(EditorPanelTab(id = TAB_SIZE, label = tabLabel)) },
        userScrollEnabled = false,
    ) {
        ResizeImageField(
            imageInfo = derivedValueOf(component.noiseSize) {
                ImageInfo(component.noiseSize.width, component.noiseSize.height)
            },
            originalSize = null,
            onWidthChange = component::setNoiseWidth,
            onHeightChange = component::setNoiseHeight,
        )
    }
}
