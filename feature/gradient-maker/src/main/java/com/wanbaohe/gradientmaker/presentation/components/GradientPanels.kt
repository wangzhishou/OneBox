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
 *
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.wanbaohe.gradientmaker.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.R as CoreRes
import com.t8rin.imagetoolbox.core.resources.icons.AddPhotoAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAddCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAlbum
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCasino
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClear
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteForever
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMeshGradients
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePickColor
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRestartAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShuffle
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVisibility
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVisibilityOff
import com.wanbaohe.core.ui.theme.inverseByLuma
import com.wanbaohe.core.ui.utils.helper.ImageUtils.restrict
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.color_picker.ColorPickerSheet
import com.wanbaohe.core.ui.widget.editor.EditorPagedPanel
import com.wanbaohe.core.ui.widget.editor.EditorPanelTab
import com.wanbaohe.core.ui.widget.enhanced.EnhancedChip
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.enhanced.EnhancedSlider
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassSegmentedButtonRow
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.gradientmaker.R
import com.wanbaohe.gradientmaker.domain.GradientType
import com.wanbaohe.gradientmaker.presentation.screenLogic.GradientMakerComponent
import kotlin.math.roundToInt

/**
 * 底部「样式」面板：
 * - 标准模式：分页 0「方向」（Linear/Radial/Sweep + 角度/中心/半径单向滑杆）、分页 1「平铺」；
 * - 网格模式：分页 0「网格」（密度 2x2~6x6 + 平滑分辨率）、分页 1「节点」（重置 / 随机节点 / 隐藏手柄）。
 * 面板不固定死高度，由各子页内容自适应并随 Tab 切换平滑伸缩。
 */
@Composable
internal fun GradientStylePanel(
    component: GradientMakerComponent,
) {
    if (component.isMeshMode) {
        val tabs = listOf(
            EditorPanelTab("mesh_grid", stringResource(R.string.gm_subtab_grid)),
            EditorPanelTab("mesh_nodes", stringResource(R.string.gm_subtab_nodes)),
        )
        EditorPagedPanel(
            tabs = tabs,
            userScrollEnabled = false,
        ) { page ->
            when (page) {
                0 -> MeshGridPage(component)
                else -> MeshNodesPage(component)
            }
        }
    } else {
        val tabs = listOf(
            EditorPanelTab("direction", stringResource(R.string.gm_subtab_direction)),
            EditorPanelTab("tile", stringResource(R.string.gm_subtab_tile)),
        )
        EditorPagedPanel(
            tabs = tabs,
            userScrollEnabled = false,
        ) { page ->
            when (page) {
                0 -> StandardDirectionPage(component)
                else -> StandardTileModePage(component)
            }
        }
    }
}

@Composable
private fun StandardDirectionPage(component: GradientMakerComponent) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        GlassSegmentedButtonRow(
            options = GradientType.entries,
            selectedOption = component.gradientType,
            onOptionSelected = component::setGradientType,
            label = { type ->
                Text(
                    text = type.translatedName(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            },
            buttonHeight = 36.dp,
            modifier = Modifier.fillMaxWidth(),
        )

        when (component.gradientType) {
            GradientType.Linear -> {
                CompactLabeledSlider(
                    label = stringResource(CoreRes.string.angle),
                    valueText = "${component.angle.roundToInt()}°",
                    value = component.angle,
                    valueRange = 0f..360f,
                    onValueChange = { component.updateLinearAngle(it.roundToInt().toFloat()) },
                )
            }

            GradientType.Radial -> {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    CompactLabeledSlider(
                        label = "X",
                        valueText = "${(component.centerFriction.x * 100).roundToInt()}%",
                        value = component.centerFriction.x,
                        valueRange = 0f..1f,
                        onValueChange = { x ->
                            component.setRadialProperties(
                                center = Offset(x, component.centerFriction.y),
                                radius = component.radiusFriction,
                            )
                        },
                        modifier = Modifier.weight(1f),
                    )
                    CompactLabeledSlider(
                        label = "Y",
                        valueText = "${(component.centerFriction.y * 100).roundToInt()}%",
                        value = component.centerFriction.y,
                        valueRange = 0f..1f,
                        onValueChange = { y ->
                            component.setRadialProperties(
                                center = Offset(component.centerFriction.x, y),
                                radius = component.radiusFriction,
                            )
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                CompactLabeledSlider(
                    label = stringResource(CoreRes.string.radius),
                    valueText = "${(component.radiusFriction * 100).roundToInt()}%",
                    value = component.radiusFriction,
                    valueRange = 0.05f..1f,
                    onValueChange = { radius ->
                        component.setRadialProperties(
                            center = component.centerFriction,
                            radius = radius,
                        )
                    },
                )
            }

            GradientType.Sweep -> {
                CompactLabeledSlider(
                    label = stringResource(CoreRes.string.center_x),
                    valueText = "${(component.centerFriction.x * 100).roundToInt()}%",
                    value = component.centerFriction.x,
                    valueRange = 0f..1f,
                    onValueChange = { x ->
                        component.setRadialProperties(
                            center = Offset(x, component.centerFriction.y),
                            radius = component.radiusFriction,
                        )
                    },
                )
                CompactLabeledSlider(
                    label = stringResource(CoreRes.string.center_y),
                    valueText = "${(component.centerFriction.y * 100).roundToInt()}%",
                    value = component.centerFriction.y,
                    valueRange = 0f..1f,
                    onValueChange = { y ->
                        component.setRadialProperties(
                            center = Offset(component.centerFriction.x, y),
                            radius = component.radiusFriction,
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun StandardTileModePage(component: GradientMakerComponent) {
    val tileModes = remember {
        listOf(TileMode.Clamp, TileMode.Repeated, TileMode.Mirror, TileMode.Decal)
    }
    GlassSegmentedButtonRow(
        options = tileModes,
        selectedOption = component.tileMode,
        onOptionSelected = component::setTileMode,
        label = { mode ->
            Text(
                text = mode.translatedName(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        },
        buttonHeight = 38.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    )
}

@Composable
private fun MeshGridPage(component: GradientMakerComponent) {
    val gridSize = component.meshGradientState.gridSize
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
                EnhancedChip(
                    selected = gridSize == size,
                    onClick = { component.setMeshGridSize(size) },
                    selectedColor = MaterialTheme.colorScheme.primaryContainer,
                    label = { Text("${size}×${size}") },
                )
            }
        }
        CompactLabeledSlider(
            label = stringResource(CoreRes.string.resolution),
            valueText = component.meshResolutionX.toString(),
            value = component.meshResolutionX.toFloat(),
            valueRange = 1f..64f,
            onValueChange = component::setResolution,
        )
    }
}

@Composable
private fun MeshNodesPage(component: GradientMakerComponent) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 4.dp),
    ) {
        EnhancedChip(
            selected = false,
            onClick = component::resetMeshGrid,
            selectedColor = MaterialTheme.colorScheme.primaryContainer,
            label = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(CoreIcons.Outlined.LineRestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(stringResource(R.string.gm_reset_grid))
                }
            },
        )
        EnhancedChip(
            selected = false,
            onClick = component::randomizeMeshNodes,
            selectedColor = MaterialTheme.colorScheme.primaryContainer,
            label = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(CoreIcons.Outlined.LineShuffle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(stringResource(R.string.gm_randomize_nodes))
                }
            },
        )
        EnhancedChip(
            selected = !component.showMeshHandles,
            onClick = component::toggleMeshHandles,
            selectedColor = MaterialTheme.colorScheme.primaryContainer,
            label = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = if (component.showMeshHandles) {
                            CoreIcons.Outlined.LineVisibilityOff
                        } else {
                            CoreIcons.Outlined.LineVisibility
                        },
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        stringResource(
                            if (component.showMeshHandles) R.string.gm_hide_handles else R.string.gm_show_handles
                        )
                    )
                }
            },
        )
    }
}

/**
 * 底部「颜色」面板：
 * - 标准模式：分页 0「色标」（横向色标胶囊 + 位置滑杆 + 快捷色板/完整取色器）、分页 1「预设」；
 * - 网格模式：分页 0「节点色」（当前选中节点信息 + 快捷色板 + 完整取色器）、分页 1「预设」。
 */
@Composable
internal fun GradientColorsPanel(
    component: GradientMakerComponent,
) {
    val firstTabLabel = if (component.isMeshMode) {
        stringResource(R.string.gm_subtab_node_color)
    } else {
        stringResource(R.string.gm_subtab_color_stops)
    }
    val tabs = listOf(
        EditorPanelTab("stops", firstTabLabel),
        EditorPanelTab("presets", stringResource(R.string.gm_subtab_presets)),
    )

    EditorPagedPanel(
        tabs = tabs,
        userScrollEnabled = false,
    ) { page ->
        when (page) {
            0 -> if (component.isMeshMode) {
                MeshNodeColorPage(component)
            } else {
                StandardColorStopsPage(component)
            }

            else -> GradientPresetsPage(component)
        }
    }
}

@Composable
private fun StandardColorStopsPage(component: GradientMakerComponent) {
    val stops = component.colorStops
    val selectedIndex = component.selectedColorStopIndex.coerceIn(0, (stops.size - 1).coerceAtLeast(0))
    val currentStop = stops.getOrNull(selectedIndex)
    var showFullPicker by rememberSaveable { mutableStateOf(false) }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(end = 4.dp),
                modifier = Modifier.weight(1f),
            ) {
                itemsIndexed(
                    items = stops,
                    key = { index, _ -> "stop_$index" },
                    contentType = { _, _ -> "color_stop_capsule" },
                ) { index, (pos, color) ->
                    val isSelected = index == selectedIndex
                    val bgColor = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    }
                    val textColor = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .height(34.dp)
                            .clip(ShapeDefaults.circle)
                            .background(bgColor)
                            .clickable { component.selectColorStop(index) }
                            .padding(start = 6.dp, end = 10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(ShapeDefaults.circle)
                                .background(color)
                        )
                        Text(
                            text = "${(pos * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = textColor,
                        )
                    }
                }
            }
            EnhancedIconButton(
                onClick = {
                    val newPos = if (stops.size >= 2) {
                        ((stops.last().first + stops[stops.lastIndex - 1].first) / 2f).coerceIn(0.1f, 0.9f)
                    } else 1f
                    component.addColorStop(newPos to randomHarmoniousColor())
                },
                modifier = Modifier.size(34.dp),
            ) {
                Icon(
                    imageVector = CoreIcons.Outlined.LineAddCircleOutline,
                    contentDescription = stringResource(CoreRes.string.add_color),
                    modifier = Modifier.size(18.dp),
                )
            }
            if (stops.size > 2) {
                EnhancedIconButton(
                    onClick = { component.removeColorStop(selectedIndex) },
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        imageVector = CoreIcons.Outlined.LineDeleteForever,
                        contentDescription = stringResource(CoreRes.string.delete),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        if (currentStop != null) {
            CompactLabeledSlider(
                label = stringResource(R.string.gm_stop_position),
                valueText = "${(currentStop.first * 100).roundToInt()}%",
                value = currentStop.first,
                valueRange = 0f..1f,
                onValueChange = { pos ->
                    component.updateColorStop(selectedIndex, pos to currentStop.second)
                },
            )

            QuickSwatchRow(
                selectedColor = currentStop.second,
                onColorPicked = { color ->
                    component.updateColorStop(selectedIndex, currentStop.first to color)
                },
                onOpenFullPicker = { showFullPicker = true },
            )
        }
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

@Composable
private fun MeshNodeColorPage(component: GradientMakerComponent) {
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
                    .size(28.dp)
                    .clip(ShapeDefaults.circle)
                    .background(currentColor)
                    .clickable { showFullPicker = true }
            )
            Text(
                text = stringResource(R.string.gm_selected_node, row + 1, col + 1),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            EnhancedChip(
                selected = false,
                onClick = { showFullPicker = true },
                selectedColor = MaterialTheme.colorScheme.primaryContainer,
                label = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(CoreIcons.Outlined.LinePickColor, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(stringResource(CoreRes.string.color))
                    }
                },
            )
        }

        QuickSwatchRow(
            selectedColor = currentColor,
            onColorPicked = component::updateSelectedMeshNodeColor,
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
                .size(34.dp)
                .clip(ShapeDefaults.circle)
                .background(MaterialTheme.colorScheme.secondaryContainer)
                .clickable(onClick = onOpenFullPicker),
        ) {
            Icon(
                imageVector = CoreIcons.Outlined.LinePickColor,
                contentDescription = stringResource(CoreRes.string.color),
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(18.dp),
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
                        .clip(ShapeDefaults.circle)
                        .background(swatch)
                        .clickable { onColorPicked(swatch) },
                ) {
                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(ShapeDefaults.circle)
                                .background(swatch.inverseByLuma())
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GradientPresetsPage(component: GradientMakerComponent) {
    val presets = if (component.isMeshMode) MeshGradientPresets else StandardGradientPresets
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(
                items = presets,
                key = { it.id },
                contentType = { "gradient_preset" },
            ) { preset ->
                val previewColors = if (preset.colors.size >= 2) preset.colors.take(4) else listOf(Color.Gray, Color.DarkGray)
                Box(
                    modifier = Modifier
                        .size(width = 56.dp, height = 56.dp)
                        .clip(ShapeDefaults.default)
                        .background(Brush.linearGradient(previewColors))
                        .clickable {
                            if (component.isMeshMode) {
                                component.applyMeshPreset(preset)
                            } else {
                                component.applyGradientPreset(preset)
                            }
                        }
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        ) {
            EnhancedChip(
                selected = false,
                onClick = component::randomizePalette,
                selectedColor = MaterialTheme.colorScheme.primaryContainer,
                label = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(CoreIcons.Outlined.LineCasino, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(stringResource(R.string.gm_randomize))
                    }
                },
            )
            EnhancedChip(
                selected = false,
                onClick = { component.onNavigate(Screen.MeshGradients) },
                selectedColor = MaterialTheme.colorScheme.primaryContainer,
                label = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(CoreIcons.Outlined.LineMeshGradients, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(stringResource(R.string.gm_online_collection))
                    }
                },
            )
        }
    }
}

/**
 * 底部「画布」面板：
 * - 纯画布状态：分页 0「尺寸」（宽高输入 + 1:1 / 3:4 / 9:16 / 16:9 比例预设）、分页 1「叠图」（一键选图进入叠图）；
 * - 叠图状态：分页 0「叠图」（渐变透明度滑杆 + 更换/增删/管理底图 + 移除底图）。
 */
@Composable
internal fun GradientCanvasPanel(
    component: GradientMakerComponent,
    onPickImages: () -> Unit,
    onAddImages: () -> Unit,
    onOpenImageManager: () -> Unit,
) {
    if (component.hasOverlayImage) {
        val tabs = listOf(
            EditorPanelTab("overlay", stringResource(R.string.gm_subtab_overlay)),
        )
        EditorPagedPanel(
            tabs = tabs,
            userScrollEnabled = false,
        ) {
            OverlayCanvasPage(
                component = component,
                onPickImages = onPickImages,
                onAddImages = onAddImages,
                onOpenImageManager = onOpenImageManager,
            )
        }
    } else {
        val tabs = listOf(
            EditorPanelTab("size", stringResource(R.string.gm_subtab_size)),
            EditorPanelTab("overlay", stringResource(R.string.gm_subtab_overlay)),
        )
        EditorPagedPanel(
            tabs = tabs,
            userScrollEnabled = false,
        ) { page ->
            when (page) {
                0 -> PureCanvasSizePage(component)
                else -> PickOverlayEmptyPage(onPickImages = onPickImages)
            }
        }
    }
}

@Composable
private fun PureCanvasSizePage(component: GradientMakerComponent) {
    val size = component.gradientSize
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        ) {
            CanvasAspectRatioPresets.forEach { preset ->
                val isSelected = size.width == preset.size.width && size.height == preset.size.height
                EnhancedChip(
                    selected = isSelected,
                    onClick = { component.updateGradientSize(preset.size) },
                    selectedColor = MaterialTheme.colorScheme.primaryContainer,
                    label = { Text(preset.label) },
                )
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            GlassOutlinedTextField(
                value = size.width.takeIf { it > 0 }?.toString().orEmpty(),
                onValueChange = { text ->
                    component.updateWidth(text.restrict(8192).toIntOrNull() ?: 0)
                },
                label = { Text(stringResource(CoreRes.string.width, "")) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "×",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            GlassOutlinedTextField(
                value = size.height.takeIf { it > 0 }?.toString().orEmpty(),
                onValueChange = { text ->
                    component.updateHeight(text.restrict(8192).toIntOrNull() ?: 0)
                },
                label = { Text(stringResource(CoreRes.string.height, "")) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun PickOverlayEmptyPage(
    onPickImages: () -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        EnhancedChip(
            selected = true,
            onClick = onPickImages,
            selectedColor = MaterialTheme.colorScheme.primaryContainer,
            label = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(CoreIcons.Outlined.AddPhotoAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.gm_pick_overlay_image))
                }
            },
        )
    }
}

@Composable
private fun OverlayCanvasPage(
    component: GradientMakerComponent,
    onPickImages: () -> Unit,
    onAddImages: () -> Unit,
    onOpenImageManager: () -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        CompactLabeledSlider(
            label = stringResource(CoreRes.string.alpha),
            valueText = "${(component.gradientAlpha * 100).roundToInt()}%",
            value = component.gradientAlpha,
            valueRange = 0f..1f,
            onValueChange = component::updateGradientAlpha,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        ) {
            EnhancedChip(
                selected = false,
                onClick = onPickImages,
                selectedColor = MaterialTheme.colorScheme.primaryContainer,
                label = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(CoreIcons.Outlined.AddPhotoAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(stringResource(R.string.gm_replace_image))
                    }
                },
            )
            EnhancedChip(
                selected = false,
                onClick = onAddImages,
                selectedColor = MaterialTheme.colorScheme.primaryContainer,
                label = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(CoreIcons.Outlined.LineAddCircleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(stringResource(CoreRes.string.add_image))
                    }
                },
            )
            if (component.uris.size > 1) {
                EnhancedChip(
                    selected = false,
                    onClick = onOpenImageManager,
                    selectedColor = MaterialTheme.colorScheme.primaryContainer,
                    label = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(CoreIcons.Outlined.LineAlbum, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text("${component.uris.indexOf(component.selectedUri) + 1}/${component.uris.size}")
                        }
                    },
                )
            }
            EnhancedChip(
                selected = false,
                onClick = component::clearOverlayImages,
                selectedColor = MaterialTheme.colorScheme.errorContainer,
                label = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(CoreIcons.Outlined.LineClear, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(stringResource(R.string.gm_remove_overlay))
                    }
                },
            )
        }
    }
}

@Composable
private fun CompactLabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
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
        )
        EnhancedSlider(
            value = value.coerceIn(valueRange),
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = valueText,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
        )
    }
}

@Composable
private fun GradientType.translatedName(): String = when (this) {
    GradientType.Linear -> stringResource(CoreRes.string.gradient_type_linear)
    GradientType.Radial -> stringResource(CoreRes.string.gradient_type_radial)
    GradientType.Sweep -> stringResource(CoreRes.string.gradient_type_sweep)
}

@Composable
private fun TileMode.translatedName(): String = when (this) {
    TileMode.Repeated -> stringResource(CoreRes.string.tile_mode_repeated)
    TileMode.Mirror -> stringResource(CoreRes.string.tile_mode_mirror)
    TileMode.Decal -> stringResource(CoreRes.string.tile_mode_decal)
    else -> stringResource(CoreRes.string.tile_mode_clamp)
}
