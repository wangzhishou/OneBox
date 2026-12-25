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

package com.wanbaohe.gradientmaker.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.rememberTextFieldState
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.R as CoreRes
import com.t8rin.imagetoolbox.core.resources.icons.AddPhotoAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAddCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAlbum
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCasino
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClear
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCompare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteForever
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMeshGradients
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePickColor
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRestartAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShuffle
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVisibility
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVisibilityOff
import com.wanbaohe.core.ui.theme.inverseByLuma
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.utils.helper.toHex
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.color_picker.ColorPickerSheet
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.gradientmaker.R
import com.wanbaohe.gradientmaker.domain.GradientType
import com.wanbaohe.gradientmaker.presentation.audio.GradientStageSound
import com.wanbaohe.gradientmaker.presentation.screenLogic.GradientMakerComponent
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
internal fun GradientStylePanel(
    component: GradientMakerComponent,
    sound: GradientStageSound,
) {
    SoundEffectOnInteraction(enabled = false) {
        if (component.isMeshMode) {
            MeshStyleSection(component, sound)
        } else {
            StandardStyleSection(component, sound)
        }
    }
}

@Composable
private fun StandardStyleSection(component: GradientMakerComponent, sound: GradientStageSound) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        when (component.gradientType) {
            GradientType.Linear -> {
                LabeledGlassSlider(
                    label = stringResource(CoreRes.string.angle),
                    valueText = "${component.angle.roundToInt()}°",
                    value = component.angle,
                    valueRange = 0f..360f,
                    onValueChange = { component.updateLinearAngle((it * 2f).roundToInt() / 2f) },
                    onTick = sound::playTick,
                )
            }

            GradientType.Radial -> {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    if (maxWidth >= 340.dp) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CenterSliderX(component, sound, Modifier.weight(1f))
                            CenterSliderY(component, sound, Modifier.weight(1f))
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            CenterSliderX(component, sound, Modifier.fillMaxWidth())
                            CenterSliderY(component, sound, Modifier.fillMaxWidth())
                        }
                    }
                }
                LabeledGlassSlider(
                    label = stringResource(CoreRes.string.radius),
                    valueText = "${(component.radiusFriction * 100).roundToInt()}%",
                    value = component.radiusFriction,
                    valueRange = 0.05f..1f,
                    onValueChange = { r -> component.setRadialProperties(component.centerFriction, r) },
                    onTick = sound::playTick,
                )
            }

            GradientType.Sweep -> {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    if (maxWidth >= 340.dp) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CenterSliderX(component, sound, Modifier.weight(1f))
                            CenterSliderY(component, sound, Modifier.weight(1f))
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            CenterSliderX(component, sound, Modifier.fillMaxWidth())
                            CenterSliderY(component, sound, Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }

        Text(
            text = stringResource(R.string.gm_subtab_tile),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlexBox(
            config = { wrap(FlexWrap.Wrap) },
            modifier = Modifier.fillMaxWidth(),
        ) {
            val tileModes = remember { listOf(TileMode.Clamp, TileMode.Repeated, TileMode.Mirror, TileMode.Decal) }
            tileModes.forEach { mode ->
                Box(modifier = Modifier.padding(end = 6.dp, bottom = 4.dp)) {
                    GlassFilterChip(
                        selected = component.tileMode == mode,
                        onClick = { component.setTileMode(mode) },
                        label = { Text(mode.translatedName(), maxLines = 1, style = MaterialTheme.typography.labelMedium) },
                        style = GlassStyle.Thin,
                    )
                }
            }
        }
    }
}

@Composable
private fun CenterSliderX(component: GradientMakerComponent, sound: GradientStageSound, modifier: Modifier) {
    LabeledGlassSlider(
        label = stringResource(CoreRes.string.center_x),
        valueText = "${(component.centerFriction.x * 100).roundToInt()}%",
        value = component.centerFriction.x,
        valueRange = 0f..1f,
        onValueChange = { x -> component.setRadialProperties(Offset(x, component.centerFriction.y), component.radiusFriction) },
        onTick = sound::playTick,
        modifier = modifier,
    )
}

@Composable
private fun CenterSliderY(component: GradientMakerComponent, sound: GradientStageSound, modifier: Modifier) {
    LabeledGlassSlider(
        label = stringResource(CoreRes.string.center_y),
        valueText = "${(component.centerFriction.y * 100).roundToInt()}%",
        value = component.centerFriction.y,
        valueRange = 0f..1f,
        onValueChange = { y -> component.setRadialProperties(Offset(component.centerFriction.x, y), component.radiusFriction) },
        onTick = sound::playTick,
        modifier = modifier,
    )
}

@Composable
private fun MeshStyleSection(component: GradientMakerComponent, sound: GradientStageSound) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        ) {
            Text(
                text = stringResource(CoreRes.string.grid_size),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            (2..6).forEach { size ->
                GlassFilterChip(
                    selected = component.meshGradientState.gridSize == size,
                    onClick = { component.setMeshGridSize(size); sound.playTick() },
                    label = { Text("${size}×${size}", style = MaterialTheme.typography.labelMedium) },
                    style = GlassStyle.Thin,
                )
            }
        }
        LabeledGlassSlider(
            label = stringResource(CoreRes.string.resolution),
            valueText = component.meshResolutionX.toString(),
            value = component.meshResolutionX.toFloat(),
            valueRange = 1f..64f,
            onValueChange = { component.setResolution(it) },
            onTick = sound::playTick,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        ) {
            GlassFilterChip(
                selected = false,
                onClick = { component.resetMeshGrid(); sound.playRemoveStop() },
                label = { Text(stringResource(R.string.gm_reset_grid), maxLines = 1, style = MaterialTheme.typography.labelMedium) },
                leadingIcon = { Icon(CoreIcons.Outlined.LineRestartAlt, contentDescription = null, modifier = Modifier.size(15.dp)) },
                style = GlassStyle.Thin,
            )
            GlassFilterChip(
                selected = false,
                onClick = { component.randomizeMeshNodes(); sound.playAddStop() },
                label = { Text(stringResource(R.string.gm_randomize_nodes), maxLines = 1, style = MaterialTheme.typography.labelMedium) },
                leadingIcon = { Icon(CoreIcons.Outlined.LineShuffle, contentDescription = null, modifier = Modifier.size(15.dp)) },
                style = GlassStyle.Thin,
            )
            GlassFilterChip(
                selected = !component.showMeshHandles,
                onClick = { component.toggleMeshHandles(); sound.playToggleUi() },
                label = {
                    Text(
                        stringResource(if (component.showMeshHandles) R.string.gm_hide_handles else R.string.gm_show_handles),
                        maxLines = 1,
                        style = MaterialTheme.typography.labelMedium,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = if (component.showMeshHandles) CoreIcons.Outlined.LineVisibilityOff else CoreIcons.Outlined.LineVisibility,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                    )
                },
                style = GlassStyle.Thin,
            )
        }
    }
}

@Composable
internal fun GradientColorsPanel(
    component: GradientMakerComponent,
    sound: GradientStageSound,
) {
    if (component.isMeshMode) {
        MeshColorSection(component, sound)
    } else {
        StandardColorSection(component, sound)
    }
}

@Composable
private fun StandardColorSection(component: GradientMakerComponent, sound: GradientStageSound) {
    val stops = component.colorStops
    val selectedIndex = component.selectedColorStopIndex.coerceIn(0, (stops.size - 1).coerceAtLeast(0))
    val currentStop = stops.getOrNull(selectedIndex)
    var showFullPicker by rememberSaveable { mutableStateOf(false) }
    val hex = currentStop?.second?.toHex().orEmpty()

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        if (currentStop != null) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val rowContent: @Composable () -> Unit = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .then(if (maxWidth < 340.dp) Modifier.fillMaxWidth() else Modifier)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(currentStop.second)
                        )
                        Text(
                            text = hex,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            modifier = Modifier.weight(1f),
                        )
                        GlassIconButton(onClick = {
                            Clipboard.copy(hex)
                            sound.playStopColor(currentStop.second)
                        }, modifier = Modifier.size(32.dp)) {
                            Icon(CoreIcons.Outlined.LineCopy, contentDescription = stringResource(CoreRes.string.ui_gradient_stage_copy_color, hex), modifier = Modifier.size(16.dp))
                        }
                        GlassIconButton(onClick = { showFullPicker = true }, modifier = Modifier.size(32.dp)) {
                            Icon(CoreIcons.Outlined.LinePickColor, contentDescription = stringResource(CoreRes.string.ui_gradient_stage_edit_color), modifier = Modifier.size(16.dp))
                        }
                        GlassIconButton(
                            onClick = {
                                val idx = component.addColorStopInLargestGap()
                                if (idx >= 0) sound.playAddStop()
                            },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(CoreIcons.Outlined.LineAddCircleOutline, contentDescription = stringResource(CoreRes.string.ui_gradient_stage_add_stop), modifier = Modifier.size(17.dp))
                        }
                        GlassIconButton(
                            onClick = {
                                if (stops.size > 2) {
                                    component.removeColorStop(selectedIndex)
                                    sound.playRemoveStop()
                                }
                            },
                            enabled = stops.size > 2,
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(CoreIcons.Outlined.LineDeleteForever, contentDescription = stringResource(CoreRes.string.delete), modifier = Modifier.size(16.dp))
                        }
                    }
                }
                if (maxWidth < 340.dp) {
                    GlassSurface(style = GlassStyle.Thin, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                        Box(modifier = Modifier.fillMaxWidth()) { rowContent() }
                    }
                } else {
                    GlassSurface(style = GlassStyle.Thin, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                        Box(modifier = Modifier.fillMaxWidth()) { rowContent() }
                    }
                }
            }

            LabeledGlassSlider(
                label = stringResource(R.string.gm_stop_position),
                valueText = "${(currentStop.first * 100).roundToInt()}%",
                value = currentStop.first,
                valueRange = 0f..1f,
                onValueChange = { pos -> component.updateColorStop(selectedIndex, pos to currentStop.second) },
                onTick = sound::playTick,
            )

            QuickSwatchRow(
                selectedColor = currentStop.second,
                onColorPicked = { color ->
                    component.updateColorStop(selectedIndex, currentStop.first to color)
                    sound.playStopColor(color)
                },
                onOpenFullPicker = { showFullPicker = true },
            )
        }

        if (currentStop != null) {
            ColorPickerSheet(
                visible = showFullPicker,
                onDismiss = { showFullPicker = false },
                color = currentStop.second,
                onColorSelected = { color ->
                    component.updateColorStop(selectedIndex, currentStop.first to color)
                },
                allowAlpha = true,
            )
        }
    }
}

@Composable
private fun MeshColorSection(component: GradientMakerComponent, sound: GradientStageSound) {
    val (row, col) = component.selectedMeshNode
    val currentColor = component.selectedMeshColor
    var showFullPicker by rememberSaveable { mutableStateOf(false) }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(currentColor)
                    .clickable { showFullPicker = true }
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.gm_selected_node, row + 1, col + 1),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = currentColor.toHex(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            GlassTonalButton(onClick = { showFullPicker = true }, style = GlassStyle.Thin) {
                Icon(CoreIcons.Outlined.LinePickColor, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(stringResource(CoreRes.string.color), modifier = Modifier.padding(start = 6.dp), style = MaterialTheme.typography.labelLarge)
            }
        }

        QuickSwatchRow(
            selectedColor = currentColor,
            onColorPicked = {
                component.updateSelectedMeshNodeColor(it)
                sound.playStopColor(it)
            },
            onOpenFullPicker = { showFullPicker = true },
        )
    }

    ColorPickerSheet(
        visible = showFullPicker,
        onDismiss = { showFullPicker = false },
        color = currentColor,
        onColorSelected = component::updateSelectedMeshNodeColor,
        allowAlpha = true,
    )
}

@Composable
private fun QuickSwatchRow(
    selectedColor: Color,
    onColorPicked: (Color) -> Unit,
    onOpenFullPicker: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.secondaryContainer)
                .clickable(onClick = onOpenFullPicker),
        ) {
            Icon(
                imageVector = CoreIcons.Outlined.LinePickColor,
                contentDescription = stringResource(CoreRes.string.color),
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(17.dp),
            )
        }
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f),
        ) {
            items(
                items = QuickColorSwatches,
                key = { it.value.toLong() },
                contentType = { "quick_swatch" },
            ) { swatch ->
                val isSelected = swatch == selectedColor
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(swatch)
                        .clickable { onColorPicked(swatch) },
                ) {
                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(swatch.inverseByLuma())
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun GradientPresetsPanel(
    component: GradientMakerComponent,
    onPresetSelected: (GradientPreset) -> Unit,
    onRandomize: () -> Unit,
) {
    val presets = if (component.isMeshMode) MeshGradientPresets else StandardGradientPresets
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        ) {
            GlassFilterChip(
                selected = false,
                onClick = {
                    selectedId = null
                    onRandomize()
                },
                label = { Text(stringResource(R.string.gm_randomize), maxLines = 1, style = MaterialTheme.typography.labelMedium) },
                leadingIcon = { Icon(CoreIcons.Outlined.LineCasino, contentDescription = null, modifier = Modifier.size(15.dp)) },
                style = GlassStyle.Thin,
            )
            GlassFilterChip(
                selected = false,
                onClick = { component.onNavigate(Screen.MeshGradients) },
                label = { Text(stringResource(R.string.gm_online_collection), maxLines = 1, style = MaterialTheme.typography.labelMedium) },
                leadingIcon = { Icon(CoreIcons.Outlined.LineMeshGradients, contentDescription = null, modifier = Modifier.size(15.dp)) },
                style = GlassStyle.Thin,
            )
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(end = 6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(
                items = presets,
                key = { it.id },
                contentType = { "named_gradient_preset" },
            ) { preset ->
                PresetGlassCard(
                    preset = preset,
                    selected = selectedId == preset.id,
                    onClick = {
                        selectedId = preset.id
                        onPresetSelected(preset)
                    },
                    modifier = Modifier.width(112.dp),
                )
            }
        }
    }
}

@Composable
private fun PresetGlassCard(
    preset: GradientPreset,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val previewColors = preset.colors.take(4).ifEmpty { listOf(Color.Gray, Color.DarkGray) }
    GlassSurface(
        onClick = onClick,
        style = if (selected) GlassStyle.Medium else GlassStyle.Thin,
        color = Color.Transparent,
        shape = RoundedCornerShape(18.dp),
        borderWidth = if (selected) 1.4.dp else 0.8.dp,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(7.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.linearGradient(previewColors))
            )
            Text(
                text = stringResource(presetNameRes(preset.id)),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

internal fun presetNameRes(id: String): Int = when (id) {
    "aurora" -> CoreRes.string.ui_gradient_stage_preset_aurora
    "sunset" -> CoreRes.string.ui_gradient_stage_preset_sunset
    "mint" -> CoreRes.string.ui_gradient_stage_preset_mint
    "peach" -> CoreRes.string.ui_gradient_stage_preset_peach
    "midnight" -> CoreRes.string.ui_gradient_stage_preset_midnight
    "rose" -> CoreRes.string.ui_gradient_stage_preset_rose
    "forest" -> CoreRes.string.ui_gradient_stage_preset_forest
    "lavender" -> CoreRes.string.ui_gradient_stage_preset_lavender
    "ocean" -> CoreRes.string.ui_gradient_stage_preset_ocean
    "amber" -> CoreRes.string.ui_gradient_stage_preset_amber
    "mesh_dream" -> CoreRes.string.ui_gradient_stage_preset_mesh_dream
    "mesh_sunset" -> CoreRes.string.ui_gradient_stage_preset_mesh_sunset
    "mesh_aurora" -> CoreRes.string.ui_gradient_stage_preset_mesh_aurora
    "mesh_pastel" -> CoreRes.string.ui_gradient_stage_preset_mesh_pastel
    "mesh_cyber" -> CoreRes.string.ui_gradient_stage_preset_mesh_cyber
    "mesh_citrus" -> CoreRes.string.ui_gradient_stage_preset_mesh_citrus
    else -> CoreRes.string.ui_gradient_stage_preset_aurora
}

@Composable
internal fun GradientCanvasPanel(
    component: GradientMakerComponent,
    onPickImages: () -> Unit,
    onAddImages: () -> Unit,
    onOpenImageManager: () -> Unit,
    onShowCompare: () -> Unit,
    sound: GradientStageSound,
) {
    val size = component.gradientSize
    val widthState = rememberTextFieldState(initialText = size.width.takeIf { it > 0 }?.toString().orEmpty())
    val heightState = rememberTextFieldState(initialText = size.height.takeIf { it > 0 }?.toString().orEmpty())
    val widthBring = remember { BringIntoViewRequester() }
    val heightBring = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        snapshotFlow { widthState.text.toString() }
            .drop(1)
            .collect { text ->
                val v = text.filter(Char::isDigit).toIntOrNull()
                if (v != null && v in 1..8192 && v != component.gradientSize.width) {
                    component.updateWidth(v)
                }
            }
    }
    LaunchedEffect(Unit) {
        snapshotFlow { heightState.text.toString() }
            .drop(1)
            .collect { text ->
                val v = text.filter(Char::isDigit).toIntOrNull()
                if (v != null && v in 1..8192 && v != component.gradientSize.height) {
                    component.updateHeight(v)
                }
            }
    }
    LaunchedEffect(size.width) {
        if (widthState.text.toString().toIntOrNull() != size.width) {
            widthState.edit { replace(0, length, size.width.toString()) }
        }
    }
    LaunchedEffect(size.height) {
        if (heightState.text.toString().toIntOrNull() != size.height) {
            heightState.edit { replace(0, length, size.height.toString()) }
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        if (!component.hasOverlayImage) {
            Text(
                text = stringResource(CoreRes.string.ui_gradient_stage_export_size),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlexBox(
                config = { wrap(FlexWrap.Wrap) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                CanvasAspectRatioPresets.forEach { preset ->
                    val isSelected = size.width == preset.size.width && size.height == preset.size.height
                    Box(modifier = Modifier.padding(end = 6.dp, bottom = 4.dp)) {
                        GlassFilterChip(
                            selected = isSelected,
                            onClick = {
                                component.updateGradientSize(preset.size)
                                sound.playTick()
                            },
                            label = { Text(preset.label, maxLines = 1, style = MaterialTheme.typography.labelMedium) },
                            style = GlassStyle.Thin,
                        )
                    }
                }
            }

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                if (maxWidth >= 320.dp) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        DimensionField(widthState, widthBring, scope, stringResource(CoreRes.string.ui_gradient_stage_width), Modifier.weight(1f))
                        Text("×", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.titleMedium)
                        DimensionField(heightState, heightBring, scope, stringResource(CoreRes.string.ui_gradient_stage_height), Modifier.weight(1f))
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        DimensionField(widthState, widthBring, scope, stringResource(CoreRes.string.ui_gradient_stage_width), Modifier.fillMaxWidth())
                        DimensionField(heightState, heightBring, scope, stringResource(CoreRes.string.ui_gradient_stage_height), Modifier.fillMaxWidth())
                    }
                }
            }
        }

        if (component.hasOverlayImage) {
            SoundEffectOnInteraction(enabled = false) {
                LabeledGlassSlider(
                    label = stringResource(CoreRes.string.alpha),
                    valueText = "${(component.gradientAlpha * 100).roundToInt()}%",
                    value = component.gradientAlpha,
                    valueRange = 0f..1f,
                    onValueChange = component::updateGradientAlpha,
                    onTick = sound::playTick,
                )
            }
        }

        FlexBox(
            config = { wrap(FlexWrap.Wrap) },
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (!component.hasOverlayImage) {
                Box(modifier = Modifier.padding(end = 6.dp, bottom = 4.dp)) {
                    GlassFilterChip(
                        selected = false,
                        onClick = onPickImages,
                        label = { Text(stringResource(R.string.gm_pick_overlay_image), maxLines = 1, style = MaterialTheme.typography.labelMedium) },
                        leadingIcon = { Icon(CoreIcons.Outlined.AddPhotoAlt, contentDescription = null, modifier = Modifier.size(15.dp)) },
                        style = GlassStyle.Thin,
                    )
                }
            } else {
                Box(modifier = Modifier.padding(end = 6.dp, bottom = 4.dp)) {
                    GlassFilterChip(
                        selected = false,
                        onClick = onPickImages,
                        label = { Text(stringResource(R.string.gm_replace_image), maxLines = 1, style = MaterialTheme.typography.labelMedium) },
                        leadingIcon = { Icon(CoreIcons.Outlined.AddPhotoAlt, contentDescription = null, modifier = Modifier.size(15.dp)) },
                        style = GlassStyle.Thin,
                    )
                }
                Box(modifier = Modifier.padding(end = 6.dp, bottom = 4.dp)) {
                    GlassFilterChip(
                        selected = false,
                        onClick = onAddImages,
                        label = { Text(stringResource(CoreRes.string.add_image), maxLines = 1, style = MaterialTheme.typography.labelMedium) },
                        leadingIcon = { Icon(CoreIcons.Outlined.LineAddCircleOutline, contentDescription = null, modifier = Modifier.size(15.dp)) },
                        style = GlassStyle.Thin,
                    )
                }
                Box(modifier = Modifier.padding(end = 6.dp, bottom = 4.dp)) {
                    GlassFilterChip(
                        selected = false,
                        onClick = {
                            onShowCompare()
                            sound.playToggleUi()
                        },
                        label = { Text(stringResource(CoreRes.string.compare), maxLines = 1, style = MaterialTheme.typography.labelMedium) },
                        leadingIcon = { Icon(CoreIcons.Outlined.LineCompare, contentDescription = null, modifier = Modifier.size(15.dp)) },
                        style = GlassStyle.Thin,
                    )
                }
                if (component.uris.size >= 2) {
                    Box(modifier = Modifier.padding(end = 6.dp, bottom = 4.dp)) {
                        GlassFilterChip(
                            selected = false,
                            onClick = onOpenImageManager,
                            label = { Text("${component.uris.indexOf(component.selectedUri) + 1}/${component.uris.size}", style = MaterialTheme.typography.labelMedium) },
                            leadingIcon = { Icon(CoreIcons.Outlined.LineAlbum, contentDescription = stringResource(R.string.gm_more_options), modifier = Modifier.size(15.dp)) },
                            style = GlassStyle.Thin,
                        )
                    }
                }
                Box(modifier = Modifier.padding(end = 6.dp, bottom = 4.dp)) {
                    GlassFilterChip(
                        selected = false,
                        onClick = { component.clearOverlayImages(); sound.playRemoveStop() },
                        label = { Text(stringResource(R.string.gm_remove_overlay), maxLines = 1, style = MaterialTheme.typography.labelMedium) },
                        leadingIcon = { Icon(CoreIcons.Outlined.LineClear, contentDescription = null, modifier = Modifier.size(15.dp)) },
                        style = GlassStyle.Thin,
                    )
                }
            }
        }
    }
}

@Composable
private fun DimensionField(
    state: TextFieldState,
    bring: BringIntoViewRequester,
    scope: kotlinx.coroutines.CoroutineScope,
    label: String,
    modifier: Modifier = Modifier,
) {
    GlassOutlinedTextField(
        state = state,
        label = { Text(label, maxLines = 1) },
        lineLimits = TextFieldLineLimits.SingleLine,
        inputTransformation = InputTransformation.maxLengthTrim(4),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier
            .bringIntoViewRequester(bring)
            .onFocusChanged { focus ->
                if (focus.isFocused) {
                    scope.launch { bring.bringIntoView() }
                }
            },
    )
}

@Composable
private fun LabeledGlassSlider(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    onTick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        com.wanbaohe.core.ui.widget.enhanced.EnhancedSlider(
            value = value.coerceIn(valueRange),
            onValueChange = {
                onValueChange(it)
                onTick()
            },
            valueRange = valueRange,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = valueText,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
        )
    }
}

@Composable
private fun TileMode.translatedName(): String = when (this) {
    TileMode.Repeated -> stringResource(CoreRes.string.tile_mode_repeated)
    TileMode.Mirror -> stringResource(CoreRes.string.tile_mode_mirror)
    TileMode.Decal -> stringResource(CoreRes.string.tile_mode_decal)
    else -> stringResource(CoreRes.string.tile_mode_clamp)
}
