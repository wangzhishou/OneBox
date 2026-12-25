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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.rememberImmersiveModeState
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportCapabilities
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportConfig
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportSummary
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.saving.model.SaveResult
import com.t8rin.imagetoolbox.core.domain.utils.humanFileSize
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.R as CoreR
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAutoFix
import com.t8rin.imagetoolbox.core.resources.icons.line.LineError
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandLess
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFullscreen
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFullscreenExit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLabel
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePix
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRotateRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSwapHoriz
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTune
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeUp
import com.t8rin.imagetoolbox.core.utils.getString
import com.t8rin.imagetoolbox.feature.compare.R as CompareR
import com.t8rin.imagetoolbox.feature.compare.presentation.audio.CompareCue
import com.t8rin.imagetoolbox.feature.compare.presentation.audio.CompareStageSound
import com.t8rin.imagetoolbox.feature.compare.presentation.components.CompareStageCanvas
import com.t8rin.imagetoolbox.feature.compare.presentation.components.CompareStartScreen
import com.t8rin.imagetoolbox.feature.compare.presentation.components.CompareType
import com.t8rin.imagetoolbox.feature.compare.presentation.components.ComparisonType
import com.t8rin.imagetoolbox.feature.compare.presentation.components.model.CompareEntry
import com.t8rin.imagetoolbox.feature.compare.presentation.components.model.CompareFileMeta
import com.t8rin.imagetoolbox.feature.compare.presentation.components.model.rememberCompareFileMeta
import com.t8rin.imagetoolbox.feature.compare.presentation.screenLogic.CompareAlignStatus
import com.t8rin.imagetoolbox.feature.compare.presentation.screenLogic.CompareComponent
import com.wanbaohe.core.ui.utils.content_pickers.Picker
import com.wanbaohe.core.ui.utils.content_pickers.rememberImagePicker
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.widget.controls.selection.ColorRowSelector
import com.wanbaohe.core.ui.widget.controls.selection.DataSelector
import com.wanbaohe.core.ui.widget.dialogs.LoadingDialog
import com.wanbaohe.core.ui.widget.enhanced.EnhancedButton
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.enhanced.EnhancedSlider
import com.wanbaohe.core.ui.widget.export.ImageExportSheet
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassSegmentedButtonRow
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun CompareContent(
    component: CompareComponent
) {
    val sound = remember { CompareStageSound() }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, sound) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> sound.setActive(true)
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> sound.setActive(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            sound.release()
        }
    }

    val onLoadFailure = {
        sound.play(CompareCue.Error)
        AppToastHost.showToast(
            getString(R.string.something_went_wrong),
            CoreIcons.Outlined.LineError,
        )
    }

    LaunchedEffect(component.alignStatus) {
        if (component.alignStatus == CompareAlignStatus.Failed) {
            sound.play(CompareCue.Error)
            AppToastHost.showToast(
                message = getString(CompareR.string.compare_align_failed),
                icon = CoreIcons.Outlined.LineError,
            )
        }
    }

    LaunchedEffect(component.compareType) {
        if (component.compareType != CompareType.Tap) component.setHoldShowSecond(false)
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
    var isPanelExpanded by rememberSaveable { mutableStateOf(true) }
    var showExportSheet by rememberSaveable { mutableStateOf(false) }
    var showDiffTuneSheet by rememberSaveable { mutableStateOf(false) }
    var saveLocationUri by rememberSaveable { mutableStateOf<String?>(null) }
    val immersiveModeState = rememberImmersiveModeState()
    val showConfetti: () -> Unit = AppToastHost::showConfetti

    val saveLocationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        saveLocationUri = uri?.toString() ?: saveLocationUri
    }

    val handleHoldChange: (Boolean) -> Unit = { holding ->
        component.setHoldShowSecond(holding)
        sound.play(CompareCue.Hold)
    }

    val bitmapPair = component.bitmapData
    val showStartScreen = bitmapPair == null

    LaunchedEffect(
        showExportSheet,
        bitmapPair,
        component.compareType,
        component.compareProgress,
        component.tapShowSecond,
        component.holdShowSecond,
        component.lensPosition,
        component.lensZoom,
    ) {
        if (showExportSheet) component.prepareExportPreview() else component.clearExportPreview()
    }

    BaseScreen(
        title = {
            Text(
                text = stringResource(R.string.compare),
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        onGoBack = {
            if (!showStartScreen && isPanelExpanded) {
                isPanelExpanded = false
            } else {
                component.onGoBack()
            }
        },
        showNavigationBarsPadding = false,
        immersiveModeState = immersiveModeState,
        actions = null,
        content = {
            if (showStartScreen) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    CompareStartScreen(
                        slotAUri = component.slotAUri,
                        slotBUri = component.slotBUri,
                        onPickSlotA = singlePickerA::pickImage,
                        onPickSlotB = singlePickerB::pickImage,
                        onPickPair = pairPicker::pickImage,
                    )
                    if (component.isImageLoading) {
                        GlassSurface(
                            style = GlassStyle.Regular,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(52.dp),
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                            }
                        }
                    }
                }
            } else if (bitmapPair != null) {
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .navigationBarsPadding(),
                ) {
                    val isLandscape = maxWidth > maxHeight
                    val isPadLandscape = isLandscape && maxHeight >= 600.dp

                    val compactLandscape = isLandscape && !isPadLandscape
                    LaunchedEffect(compactLandscape) {
                        if (compactLandscape) isPanelExpanded = false
                    }
                    val stageCanvas: @Composable (Modifier, androidx.compose.ui.unit.Dp, androidx.compose.ui.unit.Dp) -> Unit = { stageModifier, topIns, botIns ->
                        CompareStageCanvas(
                            compareType = component.compareType,
                            bitmapPair = bitmapPair,
                            pixelByPixelCompareState = component.pixelByPixelCompareState,
                            compareProgress = component.compareProgress,
                            onCompareProgressChange = component::setCompareProgress,
                            isPortrait = !isLandscape,
                            isLabelsEnabled = isLabelsEnabled,
                            createPixelByPixelTransformation = component::createPixelByPixelTransformation,
                            tapShowSecond = component.tapShowSecond,
                            holdShowSecond = component.holdShowSecond,
                            onToggleTapImage = component::toggleTapImage,
                            onHoldShowSecondChange = handleHoldChange,
                            lensPosition = component.lensPosition,
                            onLensPositionChange = component::setLensPosition,
                            lensZoom = component.lensZoom,
                            sound = sound,
                            modifier = stageModifier,
                            topInset = topIns,
                            bottomInset = botIns,
                        )
                    }

                    val onSelectMode: (CompareType) -> Unit = { type ->
                        if (type == component.compareType) {
                            isPanelExpanded = !isPanelExpanded
                        } else {
                            component.setCompareType(type)
                            sound.play(CompareCue.Switch)
                        }
                    }

                    when {
                        isPadLandscape -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    if (immersiveModeState.isUiVisible) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            CompareDataCapsule(
                                                entryA = bitmapPair.first,
                                                entryB = bitmapPair.second,
                                                compact = false,
                                                isLoading = component.isImageLoading && !component.isSaving,
                                                modifier = Modifier.weight(1f),
                                            )
                                            QuickStageActions(
                                                component = component,
                                                sound = sound,
                                                isLabelsEnabled = isLabelsEnabled,
                                                onToggleLabels = { isLabelsEnabled = !isLabelsEnabled },
                                                onImmersive = {
                                                    sound.play(CompareCue.Switch)
                                                    immersiveModeState.enterImmersive()
                                                },
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth(),
                                    ) {
                                        stageCanvas(Modifier.fillMaxSize(), 0.dp, 0.dp)
                                        ImmersiveExitPill(
                                            visible = immersiveModeState.isImmersive,
                                            onExit = { immersiveModeState.exitImmersive() },
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .padding(bottom = 8.dp),
                                        )
                                    }
                                }

                                if (immersiveModeState.isUiVisible) {
                                    GlassSurface(
                                        style = GlassStyle.Thin,
                                        shape = RoundedCornerShape(26.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        modifier = Modifier
                                            .width(334.dp)
                                            .fillMaxHeight(),
                                    ) {
                                        Column(modifier = Modifier.fillMaxSize()) {
                                            Text(
                                                text = stringResource(CoreR.string.ui_compare_stage_group_modes),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 8.dp),
                                            )
                                            Column(
                                                modifier = Modifier.padding(horizontal = 12.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                CompareType.entries.chunked(2).forEach { rowTypes ->
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    ) {
                                                        rowTypes.forEach { type ->
                                                            ModeChip(
                                                                type = type,
                                                                selected = type == component.compareType,
                                                                onClick = { onSelectMode(type) },
                                                                modifier = Modifier.weight(1f),
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                            Spacer(Modifier.height(10.dp))
                                            Text(
                                                text = stringResource(CoreR.string.ui_compare_stage_group_adjust),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(start = 16.dp, bottom = 4.dp),
                                            )
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .verticalScroll(rememberScrollState())
                                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                CompareContextControls(
                                                    component = component,
                                                    sound = sound,
                                                    onHoldChange = handleHoldChange,
                                                    vertical = true,
                                                )
                                                CompareUtilityChips(
                                                    component = component,
                                                    sound = sound,
                                                    onReplaceA = singlePickerA::pickImage,
                                                    onReplaceB = singlePickerB::pickImage,
                                                    onPickPair = pairPicker::pickImage,
                                                    onOpenDiffTune = { showDiffTuneSheet = true },
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(12.dp),
                                            ) {
                                                ExportActionButton(
                                                    enabled = !component.isImageLoading,
                                                    onClick = { showExportSheet = true },
                                                    modifier = Modifier.fillMaxWidth(),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        isLandscape -> {
                            Box(modifier = Modifier.fillMaxSize()) {
                                stageCanvas(
                                    Modifier.fillMaxSize(),
                                    46.dp,
                                    if (isPanelExpanded && immersiveModeState.isUiVisible) 158.dp else 60.dp,
                                )
                                if (immersiveModeState.isUiVisible) {
                                    Row(
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        CompareDataCapsule(
                                            entryA = bitmapPair.first,
                                            entryB = bitmapPair.second,
                                            compact = true,
                                            isLoading = component.isImageLoading && !component.isSaving,
                                        )
                                        Spacer(Modifier.weight(1f))
                                        QuickStageActions(
                                            component = component,
                                            sound = sound,
                                            isLabelsEnabled = isLabelsEnabled,
                                            compact = true,
                                            onToggleLabels = { isLabelsEnabled = !isLabelsEnabled },
                                            onImmersive = {
                                                sound.play(CompareCue.Switch)
                                                immersiveModeState.enterImmersive()
                                            },
                                        )
                                    }
                                    Column(
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .fillMaxWidth(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        if (isPanelExpanded) {
                                            GlassSurface(
                                                style = GlassStyle.Regular,
                                                shape = RoundedCornerShape(20.dp),
                                                color = MaterialTheme.colorScheme.surfaceContainer,
                                                modifier = Modifier
                                                    .widthIn(max = 640.dp)
                                                    .fillMaxWidth(0.86f),
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                                ) {
                                                    CompareContextControls(
                                                        component = component,
                                                        sound = sound,
                                                        onHoldChange = handleHoldChange,
                                                        vertical = false,
                                                    )
                                                    CompareUtilityChips(
                                                        component = component,
                                                        sound = sound,
                                                        onReplaceA = singlePickerA::pickImage,
                                                        onReplaceB = singlePickerB::pickImage,
                                                        onPickPair = pairPicker::pickImage,
                                                        onOpenDiffTune = { showDiffTuneSheet = true },
                                                    )
                                                }
                                            }
                                        }
                                        GlassSurface(
                                            style = GlassStyle.Regular,
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.surfaceContainer,
                                            modifier = Modifier
                                                .widthIn(max = 880.dp)
                                                .fillMaxWidth(0.92f),
                                        ) {
                                            SoundEffectOnInteraction(enabled = false) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .horizontalScroll(rememberScrollState()),
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    ) {
                                                        CompareType.entries.forEach { type ->
                                                            ModeChip(
                                                                type = type,
                                                                selected = type == component.compareType,
                                                                onClick = { onSelectMode(type) },
                                                            )
                                                        }
                                                    }
                                                    GlassIconButton(
                                                        onClick = { isPanelExpanded = !isPanelExpanded },
                                                        style = GlassStyle.Regular,
                                                        modifier = Modifier.size(34.dp),
                                                    ) {
                                                        Icon(
                                                            imageVector = if (isPanelExpanded) CoreIcons.Outlined.LineExpandLess else CoreIcons.Outlined.LineExpandMore,
                                                            contentDescription = stringResource(
                                                                if (isPanelExpanded) CoreR.string.ui_compare_stage_params_collapse
                                                                else CoreR.string.ui_compare_stage_params_expand
                                                            ),
                                                            modifier = Modifier.size(18.dp),
                                                        )
                                                    }
                                                    ExportActionButton(
                                                        enabled = !component.isImageLoading,
                                                        onClick = { showExportSheet = true },
                                                        compact = true,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                ImmersiveExitPill(
                                    visible = immersiveModeState.isImmersive,
                                    onExit = { immersiveModeState.exitImmersive() },
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = 8.dp),
                                )
                            }
                        }

                        else -> {
                            Column(modifier = Modifier.fillMaxSize()) {
                                if (immersiveModeState.isUiVisible) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 2.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        CompareDataCapsule(
                                            entryA = bitmapPair.first,
                                            entryB = bitmapPair.second,
                                            compact = false,
                                            isLoading = component.isImageLoading && !component.isSaving,
                                            modifier = Modifier.weight(1f),
                                        )
                                        SoundEffectOnInteraction(enabled = false) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                SoundMuteButton(sound = sound)
                                                GlassIconButton(
                                                    onClick = {
                                                        sound.play(CompareCue.Switch)
                                                        immersiveModeState.enterImmersive()
                                                    },
                                                    style = GlassStyle.Regular,
                                                    modifier = Modifier.size(40.dp),
                                                ) {
                                                    Icon(
                                                        imageVector = CoreIcons.Outlined.LineFullscreen,
                                                        contentDescription = stringResource(CompareR.string.compare_immersive),
                                                        modifier = Modifier.size(20.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                ) {
                                    stageCanvas(Modifier.fillMaxSize(), 0.dp, 0.dp)
                                    ImmersiveExitPill(
                                        visible = immersiveModeState.isImmersive,
                                        onExit = { immersiveModeState.exitImmersive() },
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .padding(bottom = 6.dp),
                                    )
                                }

                                if (immersiveModeState.isUiVisible) {
                                    GlassSurface(
                                        style = GlassStyle.Regular,
                                        shape = RoundedCornerShape(26.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 4.dp),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            SoundEffectOnInteraction(enabled = false) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .horizontalScroll(rememberScrollState()),
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    ) {
                                                        CompareType.entries.forEach { type ->
                                                            ModeChip(
                                                                type = type,
                                                                selected = type == component.compareType,
                                                                onClick = { onSelectMode(type) },
                                                            )
                                                        }
                                                    }
                                                    GlassIconButton(
                                                        onClick = { isPanelExpanded = !isPanelExpanded },
                                                        style = GlassStyle.Regular,
                                                        modifier = Modifier.size(36.dp),
                                                    ) {
                                                        Icon(
                                                            imageVector = if (isPanelExpanded) CoreIcons.Outlined.LineExpandLess else CoreIcons.Outlined.LineExpandMore,
                                                            contentDescription = stringResource(
                                                                if (isPanelExpanded) CoreR.string.ui_compare_stage_params_collapse
                                                                else CoreR.string.ui_compare_stage_params_expand
                                                            ),
                                                            modifier = Modifier.size(20.dp),
                                                        )
                                                    }
                                                }
                                            }

                                            if (isPanelExpanded) {
                                                CompareContextControls(
                                                    component = component,
                                                    sound = sound,
                                                    onHoldChange = handleHoldChange,
                                                    vertical = false,
                                                )
                                                CompareUtilityChips(
                                                    component = component,
                                                    sound = sound,
                                                    onReplaceA = singlePickerA::pickImage,
                                                    onReplaceB = singlePickerB::pickImage,
                                                    onPickPair = pairPicker::pickImage,
                                                    onOpenDiffTune = { showDiffTuneSheet = true },
                                                )
                                            }

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                StageQuickIcon(
                                                    onClick = {
                                                        sound.play(CompareCue.Tick)
                                                        component.swap()
                                                    },
                                                    icon = CoreIcons.Outlined.LineSwapHoriz,
                                                    contentDescription = stringResource(CompareR.string.swap_images),
                                                )
                                                StageQuickIcon(
                                                    onClick = {
                                                        sound.play(CompareCue.Switch)
                                                        component.rotate()
                                                    },
                                                    icon = CoreIcons.Outlined.LineRotateRight,
                                                    contentDescription = stringResource(CompareR.string.rotate_images),
                                                )
                                                if (component.compareType != CompareType.PixelByPixel) {
                                                    StageQuickIcon(
                                                        onClick = {
                                                            sound.play(CompareCue.Tick)
                                                            isLabelsEnabled = !isLabelsEnabled
                                                        },
                                                        icon = CoreIcons.Outlined.LineLabel,
                                                        contentDescription = stringResource(CompareR.string.toggle_image_labels),
                                                        active = isLabelsEnabled,
                                                    )
                                                }
                                                Spacer(Modifier.weight(1f))
                                                ExportActionButton(
                                                    enabled = !component.isImageLoading,
                                                    onClick = { showExportSheet = true },
                                                    compact = true,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    )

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
                .navigationBarsPadding()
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
                titleIcon = CoreIcons.Outlined.LinePix,
                spanCount = 1,
                shape = ShapeDefaults.bottom,
                itemContentText = { it.name },
                containerColor = Color.Unspecified
            )
        }
    }

    val exportDims = remember(
        bitmapPair,
        component.compareType,
        component.tapShowSecond,
        component.holdShowSecond,
        component.lensPosition,
        component.lensZoom,
    ) {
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
        estimateBitmap = component.exportPreviewBitmap,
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
                onComplete = { result ->
                    if (result is SaveResult.Success) sound.play(CompareCue.Success)
                    else sound.play(CompareCue.Error)
                    component.parseSaveResult(result)
                },
            )
        },
        onShare = {
            showExportSheet = false
            component.shareBitmap(
                imageFormat = component.exportFormat,
                onComplete = {
                    showConfetti()
                    sound.play(CompareCue.Success)
                },
            )
        },
        saveEnabled = bitmapPair != null && !component.isImageLoading,
        shareEnabled = bitmapPair != null && !component.isImageLoading,
    )

    LoadingDialog(
        visible = component.isSaving,
        onCancelLoading = component::cancelSaving,
    )
}

@Composable
private fun ModeChip(
    type: CompareType,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassFilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = stringResource(type.modeShortLabel()),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
            )
        },
        leadingIcon = {
            Icon(
                imageVector = type.icon,
                contentDescription = null,
                modifier = Modifier.size(15.dp),
            )
        },
        style = if (selected) GlassStyle.Regular else GlassStyle.Thin,
        modifier = modifier.height(36.dp),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
    )
}

private fun CompareType.modeShortLabel(): Int = when (this) {
    CompareType.Slide -> CompareR.string.compare_mode_slide
    CompareType.Lens -> CoreR.string.ui_compare_stage_mode_lens
    CompareType.Tap -> CoreR.string.ui_compare_stage_mode_ab
    CompareType.SideBySide -> CompareR.string.compare_mode_side_by_side
    CompareType.Transparency -> CompareR.string.compare_mode_transparency
    CompareType.PixelByPixel -> CompareR.string.compare_mode_diff
}

@Composable
private fun ExportActionButton(
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    GlassButton(
        onClick = onClick,
        enabled = enabled,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        contentPadding = PaddingValues(horizontal = if (compact) 10.dp else 14.dp, vertical = 6.dp),
        modifier = modifier.height(38.dp),
    ) {
        Icon(
            imageVector = CoreIcons.Outlined.LineSave,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = stringResource(R.string.export),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.padding(start = 5.dp),
        )
    }
}

@Composable
private fun SoundMuteButton(sound: CompareStageSound) {
    val enabled = sound.soundEnabled
    SoundEffectOnInteraction(enabled = false) {
        GlassIconButton(
            onClick = { sound.setEnabled(!enabled) },
            style = GlassStyle.Regular,
            modifier = Modifier.size(40.dp),
        ) {
            Icon(
                imageVector = if (enabled) CoreIcons.Outlined.LineVolumeUp else CoreIcons.Outlined.LineVolumeOff,
                contentDescription = stringResource(
                    if (enabled) CoreR.string.ui_compare_stage_sound_on
                    else CoreR.string.ui_compare_stage_sound_muted
                ),
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

@Composable
private fun QuickStageActions(
    component: CompareComponent,
    sound: CompareStageSound,
    isLabelsEnabled: Boolean,
    compact: Boolean = false,
    onToggleLabels: () -> Unit,
    onImmersive: () -> Unit,
) {
    SoundEffectOnInteraction(enabled = false) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SoundMuteButton(sound = sound)
            StageQuickIcon(
                onClick = {
                    sound.play(CompareCue.Tick)
                    component.swap()
                },
                icon = CoreIcons.Outlined.LineSwapHoriz,
                contentDescription = stringResource(CompareR.string.swap_images),
            )
            StageQuickIcon(
                onClick = {
                    sound.play(CompareCue.Switch)
                    component.rotate()
                },
                icon = CoreIcons.Outlined.LineRotateRight,
                contentDescription = stringResource(CompareR.string.rotate_images),
            )
            if (!compact && component.compareType != CompareType.PixelByPixel) {
                StageQuickIcon(
                    onClick = {
                        sound.play(CompareCue.Tick)
                        onToggleLabels()
                    },
                    icon = CoreIcons.Outlined.LineLabel,
                    contentDescription = stringResource(CompareR.string.toggle_image_labels),
                    active = isLabelsEnabled,
                )
            }
            StageQuickIcon(
                onClick = onImmersive,
                icon = CoreIcons.Outlined.LineFullscreen,
                contentDescription = stringResource(CompareR.string.compare_immersive),
            )
        }
    }
}

@Composable
private fun StageQuickIcon(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String,
    active: Boolean = false,
) {
    SoundEffectOnInteraction(enabled = false) {
        GlassIconButton(
            onClick = onClick,
            style = if (active) GlassStyle.Regular else GlassStyle.Thin,
            colors = IconButtonDefaults.iconButtonColors(
                containerColor = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                contentColor = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            ),
            modifier = Modifier.size(36.dp),
        ) {
            Icon(imageVector = icon, contentDescription = contentDescription, modifier = Modifier.size(19.dp))
        }
    }
}

@Composable
private fun ImmersiveExitPill(
    visible: Boolean,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!visible) return
    GlassSurface(
        onClick = onExit,
        style = GlassStyle.Medium,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = CoreIcons.Outlined.LineFullscreenExit,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(CoreR.string.ui_compare_stage_exit_immersive),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun CompareDataCapsule(
    entryA: CompareEntry?,
    entryB: CompareEntry?,
    compact: Boolean,
    isLoading: Boolean,
    modifier: Modifier = Modifier,
) {
    if (entryA == null || entryB == null) return
    val metaA = rememberCompareFileMeta(entryA)
    val metaB = rememberCompareFileMeta(entryB)

    GlassSurface(
        style = GlassStyle.Thin,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CompareMetaColumn(badge = "A", entry = entryA, meta = metaA, compact = compact)
            CompareMetaColumn(badge = "B", entry = entryB, meta = metaB, compact = compact)
            val badgeText = computeSizeBadge(metaA, metaB)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 1.8.dp)
                }
                if (badgeText != null) {
                    GlassSurface(
                        style = GlassStyle.Regular,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompareMetaColumn(
    badge: String,
    entry: CompareEntry,
    meta: CompareFileMeta?,
    compact: Boolean,
) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            if (!compact) {
                Text(
                    text = "${meta?.width ?: entry.image.width}×${meta?.height ?: entry.image.height}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
            } else {
                Text(
                    text = meta?.let { humanFileSize(it.sizeBytes) } ?: "…",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
            }
        }
        if (!compact) {
            val detail = when {
                meta != null && meta.sizeBytes > 0L -> "${meta.format} · ${humanFileSize(meta.sizeBytes)}"
                else -> meta?.format ?: ""
            }
            if (detail.isNotBlank()) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun computeSizeBadge(metaA: CompareFileMeta?, metaB: CompareFileMeta?): String? {
    val a = metaA?.sizeBytes ?: 0L
    val b = metaB?.sizeBytes ?: 0L
    if (a <= 0L || b <= 0L) return null
    val diff = a - b
    if (diff == 0L) return stringResource(CoreR.string.ui_compare_stage_size_same)
    val pct = abs(diff) * 100.0 / a.toDouble()
    val pctText = remember(pct) { String.format(Locale.getDefault(), "%.1f%%", pct) }
    return if (diff > 0L) {
        stringResource(CoreR.string.ui_compare_stage_saves_percent, pctText)
    } else {
        stringResource(CoreR.string.ui_compare_stage_delta_plus, pctText)
    }
}

@Composable
private fun CompareContextControls(
    component: CompareComponent,
    sound: CompareStageSound,
    onHoldChange: (Boolean) -> Unit,
    vertical: Boolean,
) {
    val type = component.compareType
    val hasSlider = type == CompareType.Slide || type == CompareType.Transparency || type == CompareType.PixelByPixel
    val sliderLabel = when (type) {
        CompareType.Slide -> stringResource(CompareR.string.compare_param_position, component.compareProgress.roundToInt())
        CompareType.Transparency -> stringResource(CompareR.string.compare_param_opacity, component.compareProgress.roundToInt())
        CompareType.PixelByPixel -> stringResource(CompareR.string.compare_param_sensitivity, component.compareProgress.roundToInt())
        else -> ""
    }

    if (hasSlider) {
        if (vertical) {
            Text(
                text = sliderLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            EnhancedSlider(
                value = component.compareProgress,
                onValueChange = component::setCompareProgress,
                valueRange = 0f..100f,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = sliderLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                EnhancedSlider(
                    value = component.compareProgress,
                    onValueChange = component::setCompareProgress,
                    valueRange = 0f..100f,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    } else if (type == CompareType.Lens) {
        val options = remember { listOf(2, 4) }
        val selected = component.lensZoom.roundToInt().coerceIn(2, 4)
        SoundEffectOnInteraction(enabled = false) {
            GlassSegmentedButtonRow(
                options = options,
                selectedOption = selected,
                onOptionSelected = {
                    component.setLensZoom(it.toFloat())
                    sound.play(CompareCue.Tick)
                },
                label = { value ->
                    Text(
                        text = stringResource(CoreR.string.ui_compare_stage_zoom_factor, value),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                },
                buttonHeight = 34.dp,
                rowStyle = GlassStyle.Regular,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    } else if (type == CompareType.Tap) {
        val holding = component.holdShowSecond
        SoundEffectOnInteraction(enabled = false) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlassSurface(
                        style = if (holding) GlassStyle.Medium else GlassStyle.Regular,
                        shape = RoundedCornerShape(14.dp),
                        color = if (holding) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .pointerInput(Unit) {
                                    detectTapGestures(
                                        onPress = {
                                            onHoldChange(true)
                                            try {
                                                tryAwaitRelease()
                                            } finally {
                                                onHoldChange(false)
                                            }
                                        },
                                    )
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                        ) {
                            Text(
                                text = stringResource(
                                    if (holding) CoreR.string.ui_compare_stage_release_for_b
                                    else CoreR.string.ui_compare_stage_hold_for_b
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (holding) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                            )
                        }
                    }
                    GlassFilterChip(
                        selected = component.tapShowSecond,
                        onClick = {
                            component.toggleTapImage()
                            sound.play(CompareCue.Tick)
                        },
                        label = {
                            Text(
                                text = stringResource(CoreR.string.ui_compare_stage_toggle_ab),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                            )
                        },
                        style = GlassStyle.Regular,
                        modifier = Modifier.height(36.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    )
                }
                Text(
                    text = stringResource(CoreR.string.ui_compare_stage_tap_hold_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CompareUtilityChips(
    component: CompareComponent,
    sound: CompareStageSound,
    onReplaceA: () -> Unit,
    onReplaceB: () -> Unit,
    onPickPair: () -> Unit,
    onOpenDiffTune: () -> Unit,
) {
    SoundEffectOnInteraction(enabled = false) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (component.compareType == CompareType.PixelByPixel) {
                GlassFilterChip(
                    selected = false,
                    onClick = onOpenDiffTune,
                    label = { Text(stringResource(R.string.settings), style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                    leadingIcon = {
                        Icon(CoreIcons.Outlined.LineTune, contentDescription = null, modifier = Modifier.size(14.dp))
                    },
                    style = GlassStyle.Thin,
                    modifier = Modifier.height(32.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                )
            }
            GlassFilterChip(
                selected = component.autoAlignEnabled,
                onClick = {
                    sound.play(CompareCue.Tick)
                    component.toggleAutoAlign(!component.autoAlignEnabled)
                },
                label = {
                    Text(
                        text = when (component.alignStatus) {
                            CompareAlignStatus.Aligning -> stringResource(CompareR.string.compare_aligning)
                            CompareAlignStatus.Aligned -> if (component.autoAlignEnabled) {
                                stringResource(CompareR.string.compare_aligned)
                            } else {
                                stringResource(CompareR.string.compare_auto_align)
                            }
                            else -> stringResource(CompareR.string.compare_auto_align)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                    )
                },
                leadingIcon = {
                    if (component.alignStatus == CompareAlignStatus.Aligning) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            imageVector = CoreIcons.Outlined.LineAutoFix,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                },
                style = GlassStyle.Thin,
                modifier = Modifier.height(32.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
            )
            GlassFilterChip(
                selected = false,
                onClick = onReplaceA,
                label = { Text(stringResource(CompareR.string.compare_replace_a), style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                style = GlassStyle.Thin,
                modifier = Modifier.height(32.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
            )
            GlassFilterChip(
                selected = false,
                onClick = onReplaceB,
                label = { Text(stringResource(CompareR.string.compare_replace_b), style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                style = GlassStyle.Thin,
                modifier = Modifier.height(32.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
            )
            GlassFilterChip(
                selected = false,
                onClick = onPickPair,
                label = { Text(stringResource(CompareR.string.compare_pick_pair), style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                style = GlassStyle.Thin,
                modifier = Modifier.height(32.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
            )
        }
    }
}
