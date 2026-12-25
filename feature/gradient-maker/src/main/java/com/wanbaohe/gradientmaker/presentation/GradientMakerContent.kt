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

package com.wanbaohe.gradientmaker.presentation

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.rememberImmersiveModeState
import com.t8rin.imagetoolbox.core.domain.saving.model.SaveResult
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.R as CoreRes
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAddCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAspectRatio
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCheckCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCompare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteForever
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDevices
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFullscreen
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMeshGradients
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePaletteTools
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePickColor
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRestartAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStyle
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTune
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeUp
import com.wanbaohe.core.ui.utils.content_pickers.Picker
import com.wanbaohe.core.ui.utils.content_pickers.rememberImagePicker
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.utils.helper.isPortraitOrientationAsState
import com.wanbaohe.core.ui.utils.helper.toHex
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.color_picker.ColorPickerSheet
import com.wanbaohe.core.ui.widget.dialogs.ExitWithoutSavingDialog
import com.wanbaohe.core.ui.widget.dialogs.LoadingDialog
import com.wanbaohe.core.ui.widget.editor.GlassEditorBottomChrome
import com.wanbaohe.core.ui.widget.editor.GlassEditorTab
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.sheets.PickImageFromUrisSheet
import com.wanbaohe.core.ui.widget.sheets.ProcessImagesPreferenceSheet
import com.wanbaohe.gradientmaker.R
import com.wanbaohe.gradientmaker.domain.GradientType
import com.wanbaohe.gradientmaker.presentation.audio.GradientStageSound
import com.wanbaohe.gradientmaker.presentation.components.DEVICE_FRAME_OFF
import com.wanbaohe.gradientmaker.presentation.components.DEVICE_FRAME_PAD
import com.wanbaohe.gradientmaker.presentation.components.DEVICE_FRAME_PHONE
import com.wanbaohe.gradientmaker.presentation.components.GradientCanvasStage
import com.wanbaohe.gradientmaker.presentation.components.GradientColorRuler
import com.wanbaohe.gradientmaker.presentation.components.GradientCompareSheet
import com.wanbaohe.gradientmaker.presentation.components.GradientExportSheet
import com.wanbaohe.gradientmaker.presentation.components.GradientMakerAppColorSchemeHandler
import com.wanbaohe.gradientmaker.presentation.components.GradientPreset
import com.wanbaohe.gradientmaker.presentation.components.GradientColorsPanel
import com.wanbaohe.gradientmaker.presentation.components.GradientCanvasPanel
import com.wanbaohe.gradientmaker.presentation.components.GradientPresetsPanel
import com.wanbaohe.gradientmaker.presentation.components.GradientStylePanel
import com.wanbaohe.gradientmaker.presentation.screenLogic.GradientMakerComponent
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private const val TAB_STYLE = "style"
private const val TAB_COLORS = "colors"
private const val TAB_PRESETS = "presets"
private const val TAB_CANVAS = "canvas"

@Composable
fun GradientMakerContent(
    component: GradientMakerComponent,
) {
    GradientMakerAppColorSchemeHandler(component)

    val sound = remember { GradientStageSound() }
    var soundEnabled by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(soundEnabled) { sound.setEnabled(soundEnabled) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(sound, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> sound.setActive(true)
                Lifecycle.Event.ON_STOP -> sound.setActive(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            sound.release()
        }
    }

    val immersiveModeState = rememberImmersiveModeState()
    var activeBottomTab by rememberSaveable { mutableStateOf<String?>(null) }
    var landscapeSection by rememberSaveable { mutableStateOf(TAB_STYLE) }
    var deviceFrameMode by rememberSaveable { mutableIntStateOf(DEVICE_FRAME_OFF) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showExportSheet by rememberSaveable { mutableStateOf(false) }
    var showCompareSheet by rememberSaveable { mutableStateOf(false) }
    var showExitDialog by rememberSaveable { mutableStateOf(false) }
    var showPickImageFromUrisSheet by rememberSaveable { mutableStateOf(false) }
    var showQuickColorPicker by rememberSaveable { mutableStateOf(false) }
    var editSheetData by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var transitionFromBrush by remember { mutableStateOf<ShaderBrush?>(null) }
    var transitionKey by remember { mutableIntStateOf(0) }

    val replaceImagePicker = rememberImagePicker(picker = Picker.Multiple) { uris: List<Uri> ->
        component.setUris(uris)
    }
    val addImagePicker = rememberImagePicker(picker = Picker.Multiple) { uris: List<Uri> ->
        component.addUris(uris)
    }

    val applyStandardPreset: (GradientPreset) -> Unit = { preset ->
        val from = component.brush
        component.applyGradientPreset(preset)
        if (from != null) {
            transitionFromBrush = from
            transitionKey++
        }
        sound.playPreset()
    }

    val applyPreset: (GradientPreset) -> Unit = { preset ->
        if (component.isMeshMode) {
            component.applyMeshPreset(preset)
            sound.playPreset()
        } else {
            applyStandardPreset(preset)
        }
    }

    val randomizeWithTransition: () -> Unit = {
        val from = if (component.isMeshMode) null else component.brush
        component.randomizePalette()
        if (!component.isMeshMode && from != null) {
            transitionFromBrush = from
            transitionKey++
        }
        sound.playPreset()
    }

    val insertStopAtPoint: (Offset, Float) -> Unit = { point, fraction ->
        val color = component.sampleColorAtPoint(point)
        component.insertColorStop(fraction, color)
        sound.playAddStop()
    }

    val insertStopAtGap: () -> Unit = {
        val idx = component.addColorStopInLargestGap()
        if (idx >= 0) sound.playAddStop()
    }

    val handleBack: () -> Unit = {
        when {
            activeBottomTab != null -> activeBottomTab = null
            component.haveChanges -> showExitDialog = true
            else -> component.onGoBack()
        }
    }

    val bottomTabs = listOf(
        GlassEditorTab(TAB_STYLE, stringResource(R.string.gm_tab_style), CoreIcons.Outlined.LineTune),
        GlassEditorTab(TAB_COLORS, stringResource(R.string.gm_tab_colors), CoreIcons.Outlined.LinePaletteTools),
        GlassEditorTab(TAB_PRESETS, stringResource(CoreRes.string.presets), CoreIcons.Outlined.LineStyle),
        GlassEditorTab(TAB_CANVAS, stringResource(R.string.gm_tab_canvas), CoreIcons.Outlined.LineAspectRatio),
    )

    val exportEnabled = !component.isSaving && (component.isMeshMode || component.brush != null)
    val onExportClick: () -> Unit = {
        showExportSheet = true
        sound.playToggleUi()
    }

    val exportActionContent: @Composable () -> Unit = {
        GlassTonalButton(
            onClick = onExportClick,
            enabled = exportEnabled,
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            style = GlassStyle.Medium,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Icon(CoreIcons.Outlined.LineSave, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Text(
                text = stringResource(R.string.gm_export_action),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }

    val isImeVisible = WindowInsets.isImeVisible
    val isPortrait by isPortraitOrientationAsState()

    BaseScreen(
        modifier = Modifier.fillMaxSize(),
        onGoBack = handleBack,
        title = {
            Text(
                text = stringResource(
                    if (component.isMeshMode) CoreRes.string.mesh_gradients else CoreRes.string.gradient_maker
                ),
                style = MaterialTheme.typography.titleLargeEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        },
        showNavigationBarsPadding = false,
        consumeImeInsets = true,
        isShowDefaultActions = false,
        immersiveModeState = immersiveModeState,
        actions = {
            GlassIconButton(onClick = { component.onNavigate(Screen.ThemeSettings) }) {
                Icon(
                    imageVector = CoreIcons.Outlined.LinePaletteTools,
                    contentDescription = stringResource(CoreRes.string.ui_gradient_stage_theme_settings),
                )
            }
            Box {
                GlassIconButton(onClick = { showMoreMenu = true }) {
                    Icon(
                        imageVector = CoreIcons.Outlined.LineMore,
                        contentDescription = stringResource(R.string.gm_more_options),
                    )
                }
                EnhancedDropdownMenu(
                    expanded = showMoreMenu,
                    onDismissRequest = { showMoreMenu = false },
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.gm_online_collection)) },
                        leadingIcon = { Icon(CoreIcons.Outlined.LineMeshGradients, contentDescription = null) },
                        onClick = {
                            showMoreMenu = false
                            component.onNavigate(Screen.MeshGradients)
                        },
                    )
                    if (component.hasOverlayImage) {
                        DropdownMenuItem(
                            text = { Text(stringResource(CoreRes.string.compare)) },
                            leadingIcon = { Icon(CoreIcons.Outlined.LineCompare, contentDescription = null) },
                            onClick = {
                                showMoreMenu = false
                                showCompareSheet = true
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(stringResource(CoreRes.string.reset)) },
                        leadingIcon = { Icon(CoreIcons.Outlined.LineRestartAlt, contentDescription = null) },
                        onClick = {
                            showMoreMenu = false
                            component.resetState()
                            sound.playRemoveStop()
                        },
                    )
                }
            }
        },
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val wideLandscape = maxWidth >= 640.dp && maxWidth > maxHeight

            val topControls: @Composable () -> Unit = {
                StageTopSafetyBar(
                    component = component,
                    soundEnabled = soundEnabled,
                    deviceFrameMode = deviceFrameMode,
                    onSoundToggle = {
                        soundEnabled = !soundEnabled
                        if (soundEnabled) sound.playToggleUi()
                    },
                    onDeviceFrameCycle = {
                        deviceFrameMode = when (deviceFrameMode) {
                            DEVICE_FRAME_OFF -> DEVICE_FRAME_PHONE
                            DEVICE_FRAME_PHONE -> DEVICE_FRAME_PAD
                            else -> DEVICE_FRAME_OFF
                        }
                        sound.playToggleUi()
                    },
                    onResetTransform = {
                        component.resetTransform()
                        sound.playToggleUi()
                    },
                    onImmersiveEnter = {
                        activeBottomTab = null
                        immersiveModeState.enterImmersive()
                        sound.playToggleUi()
                    },
                    onToggleMesh = {
                        component.setMeshMode(!component.isMeshMode)
                        sound.playMeshToggle(component.isMeshMode)
                    },
                    onSelectType = { type ->
                        if (component.isMeshMode) component.setMeshMode(false)
                        component.setGradientType(type)
                        sound.playGradientType(type.ordinal)
                    },
                )
            }

            val stageField: @Composable (Modifier) -> Unit = { stageModifier ->
                GradientCanvasStage(
                    component = component,
                    deviceFrameMode = deviceFrameMode,
                    transitionFromBrush = transitionFromBrush,
                    transitionKey = transitionKey,
                    onCanvasEmptyTap = {
                        when {
                            !immersiveModeState.isUiVisible -> {
                                immersiveModeState.exitImmersive()
                                sound.playToggleUi()
                            }
                            activeBottomTab != null -> activeBottomTab = null
                            else -> {
                                immersiveModeState.enterImmersive()
                                sound.playToggleUi()
                            }
                        }
                    },
                    onAngleDragTick = sound::playTick,
                    onInsertStopAt = insertStopAtPoint,
                    modifier = stageModifier,
                )
            }

            if (wideLandscape) {
                val sidebarWidth = when {
                    maxWidth >= 1000.dp -> 340.dp
                    maxWidth >= 760.dp -> 310.dp
                    else -> 280.dp
                }
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding()
                        .padding(bottom = 4.dp),
                ) {
                    Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        if (immersiveModeState.isUiVisible && !isImeVisible) {
                            topControls()
                        }
                        stageField(Modifier.weight(1f).fillMaxWidth())
                        if (immersiveModeState.isUiVisible && !isImeVisible) {
                            if (!component.isMeshMode) {
                                GradientColorRuler(
                                    stops = component.colorStops,
                                    selectedIndex = component.selectedColorStopIndex,
                                    onSelectStop = { idx ->
                                        component.selectColorStop(idx)
                                        component.colorStops.getOrNull(idx)?.second?.let(sound::playStopColor)
                                    },
                                    onMoveStop = { idx, pos ->
                                        component.colorStops.getOrNull(idx)?.let { (_, c) ->
                                            component.updateColorStop(idx, pos to c)
                                        }
                                    },
                                    onDragTick = sound::playTick,
                                    modifier = Modifier.padding(horizontal = 18.dp),
                                )
                            }
                            GradientHexSafetyBar(
                                component = component,
                                sound = sound,
                                onOpenColorPicker = { showQuickColorPicker = true },
                                onAddStop = insertStopAtGap,
                                compact = true,
                            )
                        }
                    }

                    if (immersiveModeState.isUiVisible) {
                        Spacer(Modifier.width(8.dp))
                        GlassSurface(
                            style = GlassStyle.Thin,
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier
                                .width(sidebarWidth)
                                .fillMaxHeight(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                            ) {
                                if (!isImeVisible) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                    ) {
                                        bottomTabs.forEach { tab ->
                                            GlassFilterChip(
                                                selected = landscapeSection == tab.id,
                                                onClick = { landscapeSection = tab.id },
                                                label = {
                                                    Text(
                                                        text = tab.label,
                                                        maxLines = 1,
                                                        style = MaterialTheme.typography.labelMedium,
                                                    )
                                                },
                                                style = GlassStyle.Thin,
                                            )
                                        }
                                    }
                                }

                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .verticalScroll(rememberScrollState())
                                        .padding(top = 8.dp),
                                ) {
                                    when (landscapeSection) {
                                        TAB_STYLE -> GradientStylePanel(component, sound)
                                        TAB_COLORS -> GradientColorsPanel(component, sound)
                                        TAB_PRESETS -> GradientPresetsPanel(
                                            component = component,
                                            onPresetSelected = applyPreset,
                                            onRandomize = randomizeWithTransition,
                                        )
                                        TAB_CANVAS -> GradientCanvasPanel(
                                            component = component,
                                            onPickImages = replaceImagePicker::pickImage,
                                            onAddImages = addImagePicker::pickImage,
                                            onOpenImageManager = { showPickImageFromUrisSheet = true },
                                            onShowCompare = { showCompareSheet = true },
                                            sound = sound,
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                ) {
                                    exportActionContent()
                                }
                            }
                        }
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    if (immersiveModeState.isUiVisible && !isImeVisible) {
                        topControls()
                    }

                    stageField(Modifier.weight(1f).fillMaxWidth())

                    if (immersiveModeState.isUiVisible && !isImeVisible && !component.isMeshMode) {
                        GradientColorRuler(
                            stops = component.colorStops,
                            selectedIndex = component.selectedColorStopIndex,
                            onSelectStop = { idx ->
                                component.selectColorStop(idx)
                                component.colorStops.getOrNull(idx)?.second?.let(sound::playStopColor)
                            },
                            onMoveStop = { idx, pos ->
                                component.colorStops.getOrNull(idx)?.let { (_, c) ->
                                    component.updateColorStop(idx, pos to c)
                                }
                            },
                            onDragTick = sound::playTick,
                            modifier = Modifier.padding(horizontal = 18.dp),
                        )
                    }

                    if (immersiveModeState.isUiVisible && !isImeVisible) {
                        GradientHexSafetyBar(
                            component = component,
                            sound = sound,
                            onOpenColorPicker = { showQuickColorPicker = true },
                            onAddStop = insertStopAtGap,
                        )
                    }

                    if (immersiveModeState.isUiVisible) {
                        GlassEditorBottomChrome(
                            tabs = bottomTabs,
                            activeTabId = activeBottomTab,
                            onTabClick = { tabId ->
                                activeBottomTab = if (activeBottomTab == tabId) null else tabId
                                sound.playToggleUi()
                            },
                            trailingAction = exportActionContent,
                            maxPanelHeight = 236.dp,
                            panelVisible = activeBottomTab != null && !component.showOriginal,
                            panelContent = { tabId ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .verticalScroll(rememberScrollState()),
                                ) {
                                    when (tabId) {
                                        TAB_STYLE -> GradientStylePanel(component, sound)
                                        TAB_COLORS -> GradientColorsPanel(component, sound)
                                        TAB_PRESETS -> GradientPresetsPanel(
                                            component = component,
                                            onPresetSelected = applyPreset,
                                            onRandomize = randomizeWithTransition,
                                        )
                                        TAB_CANVAS -> GradientCanvasPanel(
                                            component = component,
                                            onPickImages = replaceImagePicker::pickImage,
                                            onAddImages = addImagePicker::pickImage,
                                            onOpenImageManager = { showPickImageFromUrisSheet = true },
                                            onShowCompare = { showCompareSheet = true },
                                            sound = sound,
                                        )
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    GradientExportSheet(
        visible = showExportSheet,
        component = component,
        onDismiss = { showExportSheet = false },
        onSave = { oneTimeLocation ->
            component.saveBitmaps(
                oneTimeSaveLocationUri = oneTimeLocation,
                onStandaloneGradientSaveResult = { result ->
                    if (result is SaveResult.Success) sound.playExportSuccess()
                    component.parseSaveResult(result)
                },
                onResult = { results ->
                    if (results.any { it is SaveResult.Success }) sound.playExportSuccess()
                    component.parseSaveResults(results)
                },
            )
        },
        onShare = { component.shareBitmaps(com.wanbaohe.core.ui.utils.helper.AppToastHost::showConfetti) },
        onCopy = { component.cacheCurrentImage(Clipboard::copy) },
        onContinueEdit = {
            component.cacheImages { cached -> editSheetData = cached }
        },
    )

    GradientCompareSheet(
        visible = showCompareSheet,
        component = component,
        onDismiss = { showCompareSheet = false },
    )

    ProcessImagesPreferenceSheet(
        uris = editSheetData,
        visible = editSheetData.isNotEmpty(),
        onDismiss = { editSheetData = emptyList() },
        onNavigate = component.onNavigate,
    )

    val transformations by remember(
        component.brush,
        component.isMeshMode,
        component.meshPoints,
        component.meshResolutionX,
        component.meshResolutionY,
        component.gradientAlpha,
    ) {
        androidx.compose.runtime.derivedStateOf {
            listOf(component.getGradientTransformation())
        }
    }

    if (showPickImageFromUrisSheet && component.uris.size >= 2) {
        PickImageFromUrisSheet(
            transformations = transformations,
            visible = showPickImageFromUrisSheet,
            onDismiss = { showPickImageFromUrisSheet = false },
            uris = component.uris,
            selectedUri = component.selectedUri,
            onUriPicked = component::updateSelectedUri,
            onUriRemoved = component::updateUrisSilently,
            columns = if (isPortrait) 2 else 4,
        )
    }

    val quickStop = component.colorStops.getOrNull(
        component.selectedColorStopIndex.coerceIn(0, (component.colorStops.size - 1).coerceAtLeast(0))
    )
    if (!component.isMeshMode && quickStop != null) {
        ColorPickerSheet(
            visible = showQuickColorPicker,
            onDismiss = { showQuickColorPicker = false },
            color = quickStop.second,
            onColorSelected = { color ->
                component.updateColorStop(component.selectedColorStopIndex, quickStop.first to color)
            },
            allowAlpha = true,
        )
    }

    LoadingDialog(
        visible = component.isSaving || component.isImageLoading,
        done = component.done,
        left = component.left,
        onCancelLoading = component::cancelSaving,
        canCancel = component.isSaving,
    )

    ExitWithoutSavingDialog(
        onExit = component.onGoBack,
        onDismiss = { showExitDialog = false },
        visible = showExitDialog,
    )
}

@Composable
private fun StageTopSafetyBar(
    component: GradientMakerComponent,
    soundEnabled: Boolean,
    deviceFrameMode: Int,
    onSoundToggle: () -> Unit,
    onDeviceFrameCycle: () -> Unit,
    onResetTransform: () -> Unit,
    onImmersiveEnter: () -> Unit,
    onToggleMesh: () -> Unit,
    onSelectType: (GradientType) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 2.dp),
    ) {
        GlassSurface(
            style = GlassStyle.Thin,
            shape = CircleShape,
            modifier = Modifier.wrapContentWidth(),
        ) {
            SoundEffectOnInteraction(enabled = false) {
                Row(
                    modifier = Modifier
                        .wrapContentWidth()
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    val types = listOf(GradientType.Linear, GradientType.Radial, GradientType.Sweep)
                    types.forEach { type ->
                        val selected = !component.isMeshMode && component.gradientType == type
                        Text(
                            text = when (type) {
                                GradientType.Linear -> stringResource(CoreRes.string.gradient_type_linear)
                                GradientType.Radial -> stringResource(CoreRes.string.gradient_type_radial)
                                GradientType.Sweep -> stringResource(CoreRes.string.gradient_type_sweep)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (selected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primaryContainer
                                    else Color.Transparent
                                )
                                .clickable { onSelectType(type) }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }

        Spacer(Modifier.weight(1f))

        GlassIconButton(onClick = onToggleMesh, modifier = Modifier.size(34.dp)) {
            Icon(
                imageVector = CoreIcons.Outlined.LineMeshGradients,
                contentDescription = stringResource(
                    if (component.isMeshMode) R.string.gm_switch_to_standard else R.string.gm_switch_to_mesh
                ),
                tint = if (component.isMeshMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(17.dp),
            )
        }
        val frameLabel = when (deviceFrameMode) {
            DEVICE_FRAME_PHONE -> stringResource(CoreRes.string.ui_gradient_stage_frame_phone)
            DEVICE_FRAME_PAD -> stringResource(CoreRes.string.ui_gradient_stage_frame_pad)
            else -> stringResource(CoreRes.string.ui_gradient_stage_frame_off)
        }
        GlassIconButton(onClick = onDeviceFrameCycle, modifier = Modifier.size(34.dp)) {
            Icon(
                imageVector = CoreIcons.Outlined.LineDevices,
                contentDescription = stringResource(CoreRes.string.ui_gradient_stage_device_frame, frameLabel),
                tint = if (deviceFrameMode != DEVICE_FRAME_OFF) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(17.dp),
            )
        }
        GlassIconButton(onClick = onSoundToggle, modifier = Modifier.size(34.dp)) {
            Icon(
                imageVector = if (soundEnabled) CoreIcons.Outlined.LineVolumeUp else CoreIcons.Outlined.LineVolumeOff,
                contentDescription = stringResource(
                    if (soundEnabled) CoreRes.string.ui_gradient_stage_sound_on else CoreRes.string.ui_gradient_stage_sound_off
                ),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(17.dp),
            )
        }
        GlassIconButton(onClick = onResetTransform, modifier = Modifier.size(34.dp)) {
            Icon(
                imageVector = CoreIcons.Outlined.LineRestartAlt,
                contentDescription = stringResource(CoreRes.string.ui_gradient_stage_reset_transform),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(17.dp),
            )
        }
        GlassIconButton(onClick = onImmersiveEnter, modifier = Modifier.size(34.dp)) {
            Icon(
                imageVector = CoreIcons.Outlined.LineFullscreen,
                contentDescription = stringResource(CoreRes.string.ui_gradient_stage_immersive_enter),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(17.dp),
            )
        }
    }
}

@Composable
private fun GradientHexSafetyBar(
    component: GradientMakerComponent,
    sound: GradientStageSound,
    onOpenColorPicker: () -> Unit,
    onAddStop: () -> Unit,
    compact: Boolean = false,
) {
    val stops = component.colorStops
    if (stops.isEmpty()) return
    val selected = stops.getOrNull(component.selectedColorStopIndex.coerceIn(0, stops.lastIndex)) ?: stops.first()
    val hex = selected.second.toHex()
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1200L)
            copied = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 40.dp else 44.dp)
            .padding(horizontal = 16.dp),
    ) {
        GlassSurface(
            onClick = {
                Clipboard.copy(hex)
                sound.playStopColor(selected.second)
                copied = true
            },
            style = GlassStyle.Thin,
            shape = CircleShape,
            color = Color.Transparent,
            modifier = Modifier.align(Alignment.Center),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.padding(horizontal = 13.dp, vertical = 5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(selected.second)
                )
                Text(
                    text = hex,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                Icon(
                    imageVector = if (copied) CoreIcons.Outlined.LineCheckCircleOutline else CoreIcons.Outlined.LineCopy,
                    contentDescription = stringResource(CoreRes.string.ui_gradient_stage_copy_color, hex),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(15.dp),
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier.align(Alignment.CenterEnd),
        ) {
            GlassIconButton(onClick = onOpenColorPicker, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = CoreIcons.Outlined.LinePickColor,
                    contentDescription = stringResource(CoreRes.string.ui_gradient_stage_edit_color),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
            GlassIconButton(onClick = onAddStop, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = CoreIcons.Outlined.LineAddCircleOutline,
                    contentDescription = stringResource(CoreRes.string.ui_gradient_stage_add_stop),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(17.dp),
                )
            }
        }
    }
}
