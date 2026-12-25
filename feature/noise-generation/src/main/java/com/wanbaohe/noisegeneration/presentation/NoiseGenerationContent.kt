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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.rememberImmersiveModeState
import com.shifenmiao.theme.AppTheme
import com.shifenmiao.theme.AppWidthMode
import com.smarttoolfactory.extendedcolors.util.roundToTwoDigits
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportCapabilities
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportSummary
import com.t8rin.imagetoolbox.core.domain.image.export.imageExportConfigOf
import com.t8rin.imagetoolbox.core.domain.image.export.toQuality
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.image.model.ImageInfo
import com.t8rin.imagetoolbox.core.domain.image.model.Quality
import com.t8rin.imagetoolbox.core.domain.utils.roundTo
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.R as CoreRes
import com.t8rin.imagetoolbox.core.resources.icons.ImageEdit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAir
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAspectRatio
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCasino
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRampLeft
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRestartAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSettingsEthernet
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeUp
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
import com.wanbaohe.core.ui.widget.editor.EditorPagedPanel
import com.wanbaohe.core.ui.widget.editor.EditorPanelTab
import com.wanbaohe.core.ui.widget.editor.GlassEditorBottomChrome
import com.wanbaohe.core.ui.widget.editor.GlassEditorTab
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.enhanced.EnhancedLoadingIndicator
import com.wanbaohe.core.ui.widget.enhanced.EnhancedSliderItem
import com.wanbaohe.core.ui.widget.export.ImageExportSheet
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassSegmentedButtonRow
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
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
import com.wanbaohe.noisegeneration.domain.model.RotationType3D
import com.wanbaohe.noisegeneration.presentation.screenLogic.NoiseGenerationComponent
import com.wanbaohe.noisegeneration.presentation.stage.NoiseStageCameraState
import com.wanbaohe.noisegeneration.presentation.stage.NoiseStageSound
import com.wanbaohe.noisegeneration.presentation.stage.NoiseTerrainStage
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
    var sidePanelTab by rememberSaveable { mutableStateOf(TAB_NOISE) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showExportSheet by rememberSaveable { mutableStateOf(false) }
    var saveLocationUri by rememberSaveable { mutableStateOf<String?>(null) }
    var editSheetData by remember { mutableStateOf<List<Uri>>(emptyList()) }

    var is3DRequested by rememberSaveable { mutableStateOf(true) }
    var is3DAvailable by remember { mutableStateOf(true) }
    val is3D = is3DRequested && is3DAvailable

    var soundEnabled by rememberSaveable { mutableStateOf(true) }
    var windEnabled by rememberSaveable { mutableStateOf(false) }

    val sound = remember { NoiseStageSound() }
    DisposableEffect(sound) {
        onDispose { sound.close() }
    }

    var isSideLayoutNow by remember { mutableStateOf(false) }

    val saveLocationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        saveLocationUri = uri?.toString() ?: saveLocationUri
    }

    val onBack: () -> Unit = {
        if (!isSideLayoutNow && activeBottomTab != null) {
            activeBottomTab = null
        } else {
            component.onGoBack()
        }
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

    val saveAction: @Composable () -> Unit = {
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
    }

    BaseScreen(
        modifier = Modifier.fillMaxSize(),
        title = stringResource(CoreRes.string.noise_generation),
        onGoBack = onBack,
        showNavigationBarsPadding = false,
        consumeImeInsets = true,
        isShowDefaultActions = false,
        immersiveModeState = immersiveModeState,
        actions = {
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
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            val uiProfile = AppTheme.uiProfile
            val isSideLayout = maxWidth >= 840.dp ||
                uiProfile.widthMode == AppWidthMode.Expanded ||
                (maxWidth >= 560.dp && maxHeight < 520.dp)
            SideEffect { isSideLayoutNow = isSideLayout }
            val sidePanelWidth = if (maxWidth >= 840.dp || uiProfile.widthMode == AppWidthMode.Expanded) {
                380.dp
            } else {
                336.dp
            }

            if (isSideLayout) {
                NoiseSideBySideLayout(
                    component = component,
                    is3D = is3D,
                    is3DAvailable = is3DAvailable,
                    sound = sound,
                    soundEnabled = soundEnabled,
                    windEnabled = windEnabled,
                    panelTab = sidePanelTab,
                    onPanelTabChange = { sidePanelTab = it },
                    panelWidth = sidePanelWidth,
                    uiVisible = immersiveModeState.isUiVisible,
                    saveAction = saveAction,
                    onModeChange = { want3D ->
                        if (want3D) is3DRequested = true else is3DRequested = false
                        if (soundEnabled) sound.playPluck(if (want3D) 0 else 1)
                    },
                    onToggleSound = { soundEnabled = !soundEnabled },
                    onToggleWind = { windEnabled = !windEnabled },
                    onEngineUnavailable = {
                        is3DAvailable = false
                        is3DRequested = false
                    },
                    onStageTap = {
                        immersiveModeState.toggle()
                    },
                    onNoiseTypeSound = { type ->
                        if (soundEnabled) sound.playPluck(type.ordinal)
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                NoisePortraitLayout(
                    component = component,
                    is3D = is3D,
                    is3DAvailable = is3DAvailable,
                    sound = sound,
                    soundEnabled = soundEnabled,
                    windEnabled = windEnabled,
                    bottomTabs = bottomTabs,
                    activeBottomTab = activeBottomTab,
                    onActiveBottomTabChange = { activeBottomTab = it },
                    uiVisible = immersiveModeState.isUiVisible,
                    saveAction = saveAction,
                    onModeChange = { want3D ->
                        is3DRequested = want3D
                        if (soundEnabled) sound.playPluck(if (want3D) 0 else 1)
                    },
                    onToggleSound = { soundEnabled = !soundEnabled },
                    onToggleWind = { windEnabled = !windEnabled },
                    onEngineUnavailable = {
                        is3DAvailable = false
                        is3DRequested = false
                    },
                    onStageTap = {
                        if (activeBottomTab != null) {
                            activeBottomTab = null
                        } else {
                            immersiveModeState.toggle()
                        }
                    },
                    onNoiseTypeSound = { type ->
                        if (soundEnabled) sound.playPluck(type.ordinal)
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }

    val exportConfig = imageExportConfigOf(
        format = component.imageFormat,
        quality = component.quality,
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
            val newQuality = updated.toQuality()
            if (newQuality != component.quality) {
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
private fun NoisePortraitLayout(
    component: NoiseGenerationComponent,
    is3D: Boolean,
    is3DAvailable: Boolean,
    sound: NoiseStageSound,
    soundEnabled: Boolean,
    windEnabled: Boolean,
    bottomTabs: List<GlassEditorTab>,
    activeBottomTab: String?,
    onActiveBottomTabChange: (String?) -> Unit,
    uiVisible: Boolean,
    saveAction: @Composable () -> Unit,
    onModeChange: (Boolean) -> Unit,
    onToggleSound: () -> Unit,
    onToggleWind: () -> Unit,
    onEngineUnavailable: () -> Unit,
    onStageTap: () -> Unit,
    onNoiseTypeSound: (NoiseType) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        NoiseStageArea(
            component = component,
            is3D = is3D,
            is3DAvailable = is3DAvailable,
            sound = sound,
            soundEnabled = soundEnabled,
            windEnabled = windEnabled,
            uiVisible = uiVisible,
            onModeChange = onModeChange,
            onToggleSound = onToggleSound,
            onToggleWind = onToggleWind,
            onEngineUnavailable = onEngineUnavailable,
            onStageTap = onStageTap,
            onOpenSize = { onActiveBottomTabChange(TAB_SIZE) },
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        )
        AnimatedVisibility(visible = uiVisible) {
            GlassEditorBottomChrome(
                tabs = bottomTabs,
                activeTabId = activeBottomTab,
                onTabClick = { tabId ->
                    onActiveBottomTabChange(if (activeBottomTab == tabId) null else tabId)
                },
                maxPanelHeight = 272.dp,
                navigationBarsPadding = true,
                trailingAction = saveAction,
                panelContent = { tabId ->
                    when (tabId) {
                        TAB_NOISE -> NoiseParamsPanel(
                            value = component.noiseParams,
                            onValueChange = component::updateParams,
                            onNoiseTypeSelected = onNoiseTypeSound,
                            soundEnabled = soundEnabled,
                        )
                        TAB_SIZE -> NoiseSizePanel(component = component)
                    }
                },
            )
        }
    }
}

@Composable
private fun NoiseSideBySideLayout(
    component: NoiseGenerationComponent,
    is3D: Boolean,
    is3DAvailable: Boolean,
    sound: NoiseStageSound,
    soundEnabled: Boolean,
    windEnabled: Boolean,
    panelTab: String,
    onPanelTabChange: (String) -> Unit,
    panelWidth: Dp,
    uiVisible: Boolean,
    saveAction: @Composable () -> Unit,
    onModeChange: (Boolean) -> Unit,
    onToggleSound: () -> Unit,
    onToggleWind: () -> Unit,
    onEngineUnavailable: () -> Unit,
    onStageTap: () -> Unit,
    onNoiseTypeSound: (NoiseType) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier) {
        NoiseStageArea(
            component = component,
            is3D = is3D,
            is3DAvailable = is3DAvailable,
            sound = sound,
            soundEnabled = soundEnabled,
            windEnabled = windEnabled,
            uiVisible = uiVisible,
            onModeChange = onModeChange,
            onToggleSound = onToggleSound,
            onToggleWind = onToggleWind,
            onEngineUnavailable = onEngineUnavailable,
            onStageTap = onStageTap,
            onOpenSize = { onPanelTabChange(TAB_SIZE) },
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        )

        if (uiVisible) {
            GlassSurface(
                modifier = Modifier
                    .width(panelWidth)
                    .fillMaxHeight()
                    .padding(start = 4.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
                style = GlassStyle.Regular,
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainer,
                borderWidth = 0.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    GlassSegmentedButtonRow(
                        options = listOf(TAB_NOISE, TAB_SIZE),
                        selectedOption = panelTab,
                        onOptionSelected = onPanelTabChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = { tabId ->
                            Text(
                                text = stringResource(
                                    if (tabId == TAB_NOISE) CoreRes.string.noise_type else CoreRes.string.just_size
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        },
                        buttonHeight = 34.dp,
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                    ) {
                        when (panelTab) {
                            TAB_NOISE -> NoiseParamsPanel(
                                value = component.noiseParams,
                                onValueChange = component::updateParams,
                                onNoiseTypeSelected = onNoiseTypeSound,
                                soundEnabled = soundEnabled,
                                modifier = Modifier.fillMaxSize(),
                            )
                            else -> Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState()),
                            ) {
                                NoiseSizePanel(component = component)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(top = 6.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        saveAction()
                    }
                }
            }
        }
    }
}

@Composable
private fun NoiseStageArea(
    component: NoiseGenerationComponent,
    is3D: Boolean,
    is3DAvailable: Boolean,
    sound: NoiseStageSound,
    soundEnabled: Boolean,
    windEnabled: Boolean,
    uiVisible: Boolean,
    onModeChange: (Boolean) -> Unit,
    onToggleSound: () -> Unit,
    onToggleWind: () -> Unit,
    onEngineUnavailable: () -> Unit,
    onStageTap: () -> Unit,
    onOpenSize: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cameraState = remember { NoiseStageCameraState() }
    var resetSignal by remember { mutableIntStateOf(0) }
    var showZoomSheet by rememberSaveable { mutableStateOf(false) }

    Box(modifier = modifier) {
        if (is3D) {
            NoiseTerrainStage(
                component = component,
                cameraState = cameraState,
                resetSignal = resetSignal,
                sound = sound,
                soundEnabled = soundEnabled,
                windEnabled = windEnabled,
                onEngineUnavailable = onEngineUnavailable,
                onStageTap = onStageTap,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onStageTap,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Picture(
                    model = component.previewBitmap,
                    modifier = Modifier
                        .padding(horizontal = 20.dp, vertical = 44.dp)
                        .zoomable(rememberZoomState())
                        .aspectRatio(component.noiseSize.safeAspectRatio.animate()),
                    shape = MaterialTheme.shapes.medium,
                    contentScale = ContentScale.FillBounds,
                )
                if (component.isImageLoading) {
                    EnhancedLoadingIndicator()
                }
            }
        }

        if (uiVisible) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (is3DAvailable) {
                    SoundEffectOnInteraction(enabled = soundEnabled) {
                        GlassSegmentedButtonRow(
                            options = listOf(true, false),
                            selectedOption = is3D,
                            onOptionSelected = { selected -> if (selected != is3D) onModeChange(selected) },
                            label = { mode3D ->
                                Text(
                                    text = stringResource(
                                        if (mode3D) CoreRes.string.ui_noise_stage_3d else CoreRes.string.ui_noise_stage_2d
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            },
                            hugContent = true,
                            buttonHeight = 30.dp,
                            rowShape = ShapeDefaults.circle,
                            buttonShape = ShapeDefaults.circle,
                            rowStyle = GlassStyle.Regular,
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                if (is3D) {
                    GlassIconButton(
                        onClick = { resetSignal += 1 },
                        modifier = Modifier.size(38.dp),
                        style = GlassStyle.Regular,
                        glassBorderWidth = 0.dp,
                    ) {
                        Icon(
                            imageVector = CoreIcons.Outlined.LineRestartAlt,
                            contentDescription = stringResource(CoreRes.string.ui_noise_stage_reset_view),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    GlassIconButton(
                        onClick = onToggleWind,
                        enabled = soundEnabled,
                        modifier = Modifier.size(38.dp),
                        colors = androidx.compose.material3.IconButtonDefaults.iconButtonColors(
                            containerColor = if (windEnabled && soundEnabled) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            },
                            contentColor = if (windEnabled && soundEnabled) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                        style = GlassStyle.Regular,
                        glassBorderWidth = 0.dp,
                    ) {
                        Icon(
                            imageVector = CoreIcons.Outlined.LineAir,
                            contentDescription = stringResource(CoreRes.string.ui_noise_stage_wind),
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }

                GlassIconButton(
                    onClick = onToggleSound,
                    modifier = Modifier.size(38.dp),
                    style = GlassStyle.Regular,
                    glassBorderWidth = 0.dp,
                ) {
                    Icon(
                        imageVector = if (soundEnabled) CoreIcons.Outlined.LineVolumeUp else CoreIcons.Outlined.LineVolumeOff,
                        contentDescription = stringResource(CoreRes.string.ui_noise_stage_sound),
                        tint = if (soundEnabled) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(19.dp),
                    )
                }
            }

            GlassSurface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp),
                style = GlassStyle.Regular,
                shape = ShapeDefaults.circle,
                borderWidth = 0.dp,
            ) {
                Row(
                    modifier = Modifier.padding(start = 6.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(ShapeDefaults.circle)
                            .background(MaterialTheme.colorScheme.secondaryContainer)
                            .clickable { onOpenSize() }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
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
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            imageVector = CoreIcons.Outlined.LineCasino,
                            contentDescription = stringResource(CoreRes.string.seed),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    if (!is3D && component.previewBitmap != null) {
                        EnhancedIconButton(
                            onClick = { showZoomSheet = true },
                            modifier = Modifier.size(36.dp),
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
    }

    ZoomModalSheet(
        data = component.previewBitmap,
        visible = showZoomSheet,
        onDismiss = { showZoomSheet = false },
    )
}

@Composable
private fun NoiseParamsPanel(
    value: NoiseParams,
    onValueChange: (NoiseParams) -> Unit,
    onNoiseTypeSelected: (NoiseType) -> Unit,
    soundEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val basicLabel = stringResource(CoreRes.string.properties)
    val fractalLabel = stringResource(CoreRes.string.fractal_type)
    val detailsLabel = stringResource(CoreRes.string.ui_noise_stage_details)
    val subTabs = remember(basicLabel, fractalLabel, detailsLabel) {
        listOf(
            EditorPanelTab(id = "basic", label = basicLabel),
            EditorPanelTab(id = "fractal", label = fractalLabel),
            EditorPanelTab(id = "details", label = detailsLabel),
        )
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val spanCount = when {
            maxWidth >= 620.dp -> 4
            maxWidth >= 450.dp -> 3
            else -> 2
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
                        SoundEffectOnInteraction(enabled = soundEnabled) {
                            DataSelector(
                                value = value.noiseType,
                                onValueChange = {
                                    onValueChange(value.copy(noiseType = it))
                                    onNoiseTypeSelected(it)
                                },
                                entries = NoiseType.entries,
                                title = stringResource(CoreRes.string.noise_type),
                                titleIcon = null,
                                itemContentText = { it.name },
                                spanCount = spanCount,
                                containerColor = Color.Unspecified,
                            )
                        }
                        EnhancedSliderItem(
                            value = value.frequency,
                            icon = CoreIcons.Outlined.LineWaves,
                            title = stringResource(CoreRes.string.frequency),
                            valueRange = -0.5f..0.5f,
                            internalStateTransformation = { it.roundTo(3) },
                            onValueChange = { onValueChange(value.copy(frequency = it)) },
                            shape = ShapeDefaults.extraLarge,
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
                            value = value.fractalOctaves,
                            title = stringResource(CoreRes.string.octaves),
                            valueRange = 1f..5f,
                            steps = 3,
                            internalStateTransformation = { it.roundToInt() },
                            onValueChange = { onValueChange(value.copy(fractalOctaves = it.toInt())) },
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
                            spanCount = spanCount,
                            containerColor = Color.Unspecified,
                        )
                        AnimatedVisibility(value.fractalType != FractalType.None) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    }

                    else -> {
                        AnimatedVisibility(value.noiseType == NoiseType.Cellular) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                DataSelector(
                                    value = value.cellularDistanceFunction,
                                    onValueChange = { onValueChange(value.copy(cellularDistanceFunction = it)) },
                                    entries = CellularDistanceFunction.entries,
                                    title = stringResource(CoreRes.string.distance_function),
                                    titleIcon = null,
                                    itemContentText = { it.name },
                                    spanCount = spanCount,
                                    containerColor = Color.Unspecified,
                                )
                                DataSelector(
                                    value = value.cellularReturnType,
                                    onValueChange = { onValueChange(value.copy(cellularReturnType = it)) },
                                    entries = CellularReturnType.entries,
                                    title = stringResource(CoreRes.string.return_type),
                                    titleIcon = null,
                                    itemContentText = { it.name },
                                    spanCount = spanCount,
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
                        DataSelector(
                            value = value.rotationType3D,
                            onValueChange = { onValueChange(value.copy(rotationType3D = it)) },
                            entries = RotationType3D.entries,
                            title = stringResource(CoreRes.string.rotation_type),
                            titleIcon = null,
                            itemContentText = { it.name },
                            spanCount = spanCount,
                            containerColor = Color.Unspecified,
                        )
                        DataSelector(
                            value = value.domainWarpType,
                            onValueChange = { onValueChange(value.copy(domainWarpType = it)) },
                            entries = DomainWarpType.entries,
                            title = stringResource(CoreRes.string.domain_warp),
                            titleIcon = null,
                            itemContentText = { it.name },
                            spanCount = spanCount,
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
