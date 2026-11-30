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

package com.wanbaohe.markuplayers.presentation.components

import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons as MaterialIcons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.GroupWork
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Merge
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.Add
import com.t8rin.imagetoolbox.core.resources.icons.ContentCopy
import com.t8rin.imagetoolbox.core.resources.icons.Delete
import com.t8rin.imagetoolbox.core.resources.icons.Visibility
import com.t8rin.imagetoolbox.core.resources.icons.VisibilityOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDragHandle
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLinkOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLock
import com.t8rin.imagetoolbox.core.resources.icons.line.LineUnlock
import com.wanbaohe.base.ui.button.CancelButton
import com.wanbaohe.base.ui.button.ConfirmButton
import com.wanbaohe.core.ui.utils.content_pickers.rememberImagePicker
import com.wanbaohe.core.ui.widget.editor.EditorPagedPanel
import com.wanbaohe.core.ui.widget.editor.EditorPanelTab
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.enhanced.EnhancedSlider
import com.wanbaohe.core.ui.widget.enhanced.longPress
import com.wanbaohe.core.ui.widget.enhanced.press
import com.wanbaohe.core.ui.widget.glass.GlassCheckbox
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassScrollEffectScope
import com.wanbaohe.core.ui.widget.image.Picture
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.modifier.container
import com.wanbaohe.core.ui.widget.modifier.transparencyChecker
import com.wanbaohe.markuplayers.R
import com.wanbaohe.markuplayers.domain.model.LayerBlendMode
import com.wanbaohe.markuplayers.domain.model.LayerType
import com.wanbaohe.markuplayers.domain.model.MarkupLayer
import com.wanbaohe.markuplayers.presentation.screenLogic.MarkupLayersComponent
import kotlin.math.roundToInt
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/**
 * 手机端非模态图层底栏（挂载于 GlassEditorBottomChrome，无暗色蒙层）：
 * 采用 [EditorPagedPanel] 分为「图层」与「属性」两页：
 * - 图层页：单行紧凑图层列表（显隐与锁定并排同行，行高约 48dp）+ 顶部「+」新增入口 + 底部紧凑横向操作条；
 * - 属性页：当前选中图层的紧凑属性面板（名称/混合模式同行、不透明度、对齐/翻转、像素微调同行、缩放/旋转），
 *   调参时上方画布实时可见且无遮罩变暗。
 */
@Composable
internal fun LayersDockPanel(
    component: MarkupLayersComponent,
    onAddText: () -> Unit,
    onAddSticker: () -> Unit,
    onAddImage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val layersTabLabel = stringResource(R.string.markup_tool_layers)
    val propertiesTabLabel = stringResource(R.string.markup_layer_tab_properties)
    val tabs = remember(layersTabLabel, propertiesTabLabel) {
        listOf(
            EditorPanelTab(id = "layers", label = layersTabLabel),
            EditorPanelTab(id = "properties", label = propertiesTabLabel),
        )
    }
    var addMenuVisible by rememberSaveable { mutableStateOf(false) }

    EditorPagedPanel(
        tabs = tabs,
        pageHeight = 204.dp,
        modifier = modifier,
        trailingHeaderContent = {
            Box {
                EnhancedIconButton(
                    onClick = { addMenuVisible = true },
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = stringResource(R.string.markup_add_layer),
                        modifier = Modifier.size(18.dp),
                    )
                }
                AddLayerDropdownMenu(
                    expanded = addMenuVisible,
                    onDismiss = { addMenuVisible = false },
                    onAddText = onAddText,
                    onAddSticker = onAddSticker,
                    onAddImage = onAddImage,
                )
            }
        },
    ) { page ->
        when (page) {
            0 -> {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    LayerReorderList(
                        component = component,
                        maxHeight = 152.dp,
                        horizontalPadding = 0.dp,
                        modifier = Modifier.weight(1f),
                    )
                    CompactLayerQuickBar(component = component)
                }
            }

            else -> {
                val selected = component.selectedLayer
                if (selected != null) {
                    CompactLayerPropertiesContent(
                        component = component,
                        layer = selected,
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                    )
                } else {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.markup_target_background),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

/** Wide-layout expanded modal sheet; reuses the compact single-row layer items and properties. */
@Composable
internal fun LayersSheet(
    visible: Boolean,
    component: MarkupLayersComponent,
    onDismiss: () -> Unit,
    onAddText: () -> Unit,
    onAddSticker: () -> Unit,
    onAddImage: () -> Unit,
) {
    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = { onDismiss() },
        title = stringResource(R.string.markup_tool_layers),
        onClose = onDismiss,
        endContent = {
            var addMenuVisible by rememberSaveable { mutableStateOf(false) }
            Box {
                EnhancedIconButton(onClick = { addMenuVisible = true }) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = stringResource(R.string.markup_add_layer)
                    )
                }
                AddLayerDropdownMenu(
                    expanded = addMenuVisible,
                    onDismiss = { addMenuVisible = false },
                    onAddText = onAddText,
                    onAddSticker = onAddSticker,
                    onAddImage = onAddImage
                )
            }
        },
        sheetContent = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (component.layers.isEmpty()) {
                    Text(
                        text = stringResource(R.string.markup_layers_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
                LayerReorderList(
                    component = component,
                    maxHeight = 240.dp,
                    horizontalPadding = 16.dp,
                )
                component.selectedLayer?.let { layer ->
                    SelectedLayerProperties(component = component, layer = layer)
                }
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    CompactLayerQuickBar(component = component)
                }
            }
        }
    )
}

/** 可拖拽排序列表的条目:普通图层或背景层(背景不在最底层时随列表移动) */
internal sealed interface LayerListEntry {
    val key: String

    data class LayerEntry(val layer: MarkupLayer) : LayerListEntry {
        override val key: String get() = layer.id
    }

    data object BackgroundEntry : LayerListEntry {
        override val key: String get() = "__background__"
    }
}

/** 松手提交:拆出图层新 z 序 + 背景位置(背景之后的条目数 = 渲染在背景下的图层数) */
internal fun commitLayerReorder(
    component: MarkupLayersComponent,
    displayList: List<LayerListEntry>,
) {
    val newLayers = displayList
        .filterIsInstance<LayerListEntry.LayerEntry>()
        .map { it.layer }
        .asReversed()
    val backgroundIndex = displayList.indexOfFirst { it is LayerListEntry.BackgroundEntry }
    val newBaseOrder = (displayList.size - 1 - backgroundIndex).coerceAtLeast(0)
    component.reorderLayersAndBase(newLayers, newBaseOrder)
}

/** 可拖拽排序的紧凑图层列表,显示倒序(顶层在上),松手时一次性提交新 z 序 */
@Composable
private fun LayerReorderList(
    component: MarkupLayersComponent,
    maxHeight: Dp,
    horizontalPadding: Dp,
    modifier: Modifier = Modifier,
) {
    val layers = component.layers
    val baseOrder = component.baseOrder.coerceIn(0, layers.size)
    var displayList by remember(layers, baseOrder) {
        mutableStateOf(
            buildList<LayerListEntry> {
                layers.asReversed().forEach { add(LayerListEntry.LayerEntry(it)) }
                add(layers.size - baseOrder, LayerListEntry.BackgroundEntry)
            }
        )
    }
    val listState = rememberLazyListState()
    val haptics = LocalHapticFeedback.current
    val reorderState = rememberReorderableLazyListState(
        lazyListState = listState,
        onMove = { from, to ->
            haptics.press()
            displayList = displayList.toMutableList().apply {
                add(to.index, removeAt(from.index))
            }
        }
    )
    GlassScrollEffectScope(isScrolling = listState.isScrollInProgress) {
        LazyColumn(
            state = listState,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = modifier
                .fillMaxWidth()
                .heightIn(max = maxHeight)
                .padding(horizontal = horizontalPadding)
        ) {
            itemsIndexed(
                items = displayList,
                key = { _, entry -> entry.key },
                contentType = { _, entry ->
                    when (entry) {
                        is LayerListEntry.LayerEntry -> "layer_row"
                        LayerListEntry.BackgroundEntry -> "background_row"
                    }
                }
            ) { _, entry ->
                ReorderableItem(
                    state = reorderState,
                    key = entry.key
                ) { isDragging ->
                    val dragHandleModifier = Modifier.longPressDraggableHandle(
                        onDragStarted = { haptics.longPress() },
                        onDragStopped = { commitLayerReorder(component, displayList) }
                    )
                    when (entry) {
                        is LayerListEntry.LayerEntry -> {
                            val layer = entry.layer
                            LayerRow(
                                layer = layer,
                                layers = layers,
                                isSelected = layer.id in component.selectedLayerIds,
                                isDragging = isDragging,
                                dragHandleModifier = dragHandleModifier,
                                onSelect = {
                                    if (!layer.transform.locked) component.selectLayer(layer.id)
                                },
                                onToggleSelection = { component.toggleLayerSelection(layer.id) },
                                onToggleVisible = { component.toggleLayerVisible(layer.id) },
                                onToggleLocked = { component.toggleLayerLocked(layer.id) },
                            )
                        }

                        LayerListEntry.BackgroundEntry -> BackgroundTargetRow(
                            component = component,
                            isDragging = isDragging,
                            dragHandleModifier = dragHandleModifier
                        )
                    }
                }
            }
        }
    }
}

/** 紧凑背景层行:单行高度与普通图层对齐 */
@Composable
private fun BackgroundTargetRow(
    component: MarkupLayersComponent,
    isDragging: Boolean,
    dragHandleModifier: Modifier,
) {
    val isTarget = component.selectedLayerId == null
    val visible = component.baseVisible
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .scale(animateFloatAsState(if (isDragging) 1.02f else 1f).value)
            .container(
                shape = ShapeDefaults.default,
                color = if (isTarget) {
                    MaterialTheme.colorScheme.primaryContainer
                } else MaterialTheme.colorScheme.surfaceContainerLow,
                resultPadding = 0.dp
            )
            .clickable { component.selectLayer(null) }
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        Picture(
            model = component.displayBitmap,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(34.dp)
                .clip(ShapeDefaults.small)
                .transparencyChecker()
                .graphicsLayer { alpha = if (visible) 1f else 0.4f }
        )
        Text(
            text = stringResource(R.string.markup_layer_background),
            style = MaterialTheme.typography.bodySmall,
            color = if (isTarget) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp)
        )
        LayerIconButton(
            icon = if (visible) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
            contentDescription = stringResource(R.string.markup_layer_toggle_visible),
            onClick = component::toggleBaseVisible,
            buttonWidth = 40.dp,
            buttonHeight = 48.dp,
            iconSize = 18.dp,
        )
        LayerIconButton(
            icon = Icons.Outlined.Delete,
            contentDescription = stringResource(R.string.studio_layers_delete),
            onClick = component::removeBaseBackground,
            buttonWidth = 40.dp,
            buttonHeight = 48.dp,
            iconSize = 18.dp,
        )
        Box(
            modifier = dragHandleModifier.size(width = 40.dp, height = 48.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.LineDragHandle,
                contentDescription = stringResource(R.string.markup_drag_reorder),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/** 单行紧凑图层项：勾选 + 缩略图 + 名称 + 显隐与锁定并排同行 + 拖拽手柄 */
@Composable
private fun LayerRow(
    layer: MarkupLayer,
    layers: List<MarkupLayer>,
    isSelected: Boolean,
    isDragging: Boolean,
    dragHandleModifier: Modifier,
    onSelect: () -> Unit,
    onToggleSelection: () -> Unit,
    onToggleVisible: () -> Unit,
    onToggleLocked: () -> Unit,
) {
    val locked = layer.transform.locked
    val displayName = layerDisplayName(layer, layers)
    val selectDescription = stringResource(R.string.studio_layer_select, displayName)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .scale(animateFloatAsState(if (isDragging) 1.02f else 1f).value)
            .container(
                shape = ShapeDefaults.default,
                color = if (isSelected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else MaterialTheme.colorScheme.surfaceContainerLow,
                resultPadding = 0.dp
            )
            .clickable(enabled = !locked, onClick = onSelect)
            .padding(horizontal = 4.dp, vertical = 4.dp)
    ) {
        GlassCheckbox(
            checked = isSelected,
            enabled = !locked,
            onCheckedChange = { onToggleSelection() },
            modifier = Modifier
                .size(width = 40.dp, height = 48.dp)
                .semantics { contentDescription = selectDescription }
        )
        LayerThumbnail(
            layer = layer,
            size = 34.dp,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Text(
            text = displayName,
            style = MaterialTheme.typography.bodySmall,
            color = if (isSelected) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 4.dp)
        )
        LayerStateToggles(
            visible = layer.transform.visible,
            locked = locked,
            onToggleVisible = onToggleVisible,
            onToggleLocked = onToggleLocked
        )
        Box(
            modifier = dragHandleModifier.size(width = 40.dp, height = 48.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.LineDragHandle,
                contentDescription = stringResource(R.string.markup_drag_reorder),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/** 显隐与锁定水平并排在同一行，避免撑高图层条目 */
@Composable
private fun LayerStateToggles(
    visible: Boolean,
    locked: Boolean,
    onToggleVisible: () -> Unit,
    onToggleLocked: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        LayerIconButton(
            icon = if (visible) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
            contentDescription = stringResource(R.string.markup_layer_toggle_visible),
            onClick = onToggleVisible,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            buttonWidth = 40.dp,
            buttonHeight = 48.dp,
            iconSize = 18.dp,
        )
        LayerIconButton(
            icon = if (locked) Icons.Outlined.LineLock else Icons.Outlined.LineUnlock,
            contentDescription = stringResource(R.string.markup_layer_toggle_lock),
            onClick = onToggleLocked,
            tint = if (locked) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else MaterialTheme.colorScheme.onSurfaceVariant,
            buttonWidth = 40.dp,
            buttonHeight = 48.dp,
            iconSize = 18.dp,
        )
    }
}

/** 紧凑混合模式选择胶囊 */
@Composable
private fun BlendModeDropdown(
    current: LayerBlendMode,
    enabled: Boolean,
    onChange: (LayerBlendMode) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(ShapeDefaults.small)
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .clickable(enabled = enabled) { expanded = true }
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Text(
                text = blendModeName(current),
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
            )
            Icon(
                imageVector = Icons.Outlined.LineExpandMore,
                contentDescription = stringResource(R.string.markup_layer_blend_mode),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp)
            )
        }
        EnhancedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            LayerBlendMode.entries.forEach { mode ->
                DropdownMenuItem(
                    text = { Text(blendModeName(mode)) },
                    onClick = {
                        expanded = false
                        onChange(mode)
                    }
                )
            }
        }
    }
}

@Composable
private fun blendModeName(mode: LayerBlendMode): String = when (mode) {
    LayerBlendMode.Normal -> stringResource(R.string.markup_blend_normal)
    LayerBlendMode.Multiply -> stringResource(R.string.studio_blend_multiply)
    LayerBlendMode.Screen -> stringResource(R.string.studio_blend_screen)
    LayerBlendMode.Overlay -> stringResource(R.string.studio_blend_overlay)
    LayerBlendMode.Darken -> stringResource(R.string.studio_blend_darken)
    LayerBlendMode.Lighten -> stringResource(R.string.studio_blend_lighten)
}

/** 合并后的单行横向图层快捷操作条（复制/删除/编组/解组/向下合并/上移/下移） */
@Composable
private fun CompactLayerQuickBar(component: MarkupLayersComponent) {
    val layers = component.layers
    val selectedList = layers.filter { it.id in component.selectedLayerIds }
    val editable = selectedList.filterNot { it.transform.locked }
    val selectedIndex = layers.indexOfFirst { it.id == component.selectedLayerId }
    val primary = layers.getOrNull(selectedIndex)
    val canModifyPrimary = primary != null && !primary.transform.locked
    val canMergeDown = canModifyPrimary && layers.take(selectedIndex).any { it.transform.visible }

    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
    ) {
        CompactActionChip(
            icon = Icons.Outlined.ContentCopy,
            label = stringResource(R.string.studio_layers_duplicate),
            enabled = editable.isNotEmpty(),
            onClick = component::duplicateSelectedLayers,
        )
        CompactActionChip(
            icon = Icons.Outlined.Delete,
            label = stringResource(R.string.studio_layers_delete),
            enabled = editable.isNotEmpty(),
            onClick = component::removeSelectedLayers,
        )
        CompactActionChip(
            icon = MaterialIcons.Outlined.Merge,
            label = stringResource(R.string.markup_merge_layer),
            enabled = canMergeDown,
            onClick = { primary?.let { component.mergeLayerDown(it.id) } },
        )
        CompactActionChip(
            icon = MaterialIcons.Outlined.KeyboardArrowUp,
            label = stringResource(R.string.markup_move_layer_up),
            enabled = canModifyPrimary && selectedIndex < layers.lastIndex,
            onClick = { primary?.let { component.moveLayerUp(it.id) } },
        )
        CompactActionChip(
            icon = MaterialIcons.Outlined.KeyboardArrowDown,
            label = stringResource(R.string.markup_move_layer_down),
            enabled = canModifyPrimary && selectedIndex > 0,
            onClick = { primary?.let { component.moveLayerDown(it.id) } },
        )
        CompactActionChip(
            icon = MaterialIcons.Outlined.GroupWork,
            label = stringResource(R.string.studio_layers_group),
            enabled = editable.size > 1,
            onClick = component::groupSelectedLayers,
        )
        CompactActionChip(
            icon = Icons.Outlined.LineLinkOff,
            label = stringResource(R.string.studio_layers_ungroup),
            enabled = editable.any { it.groupId != null },
            onClick = component::ungroupSelectedLayers,
        )
    }
}

@Composable
private fun CompactActionChip(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val contentColor = if (enabled) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .clip(ShapeDefaults.small)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            maxLines = 1,
        )
    }
}

@Composable
private fun SelectedLayerProperties(component: MarkupLayersComponent, layer: MarkupLayer) {
    var expanded by rememberSaveable(layer.id) { mutableStateOf(false) }
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.padding(horizontal = 16.dp)
    ) {
        TextButton(
            onClick = { expanded = !expanded },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.studio_layer_properties))
            Icon(
                imageVector = if (expanded) MaterialIcons.Outlined.KeyboardArrowUp
                else MaterialIcons.Outlined.KeyboardArrowDown,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
        }
        if (expanded) {
            CompactLayerPropertiesContent(component = component, layer = layer)
        }
    }
}

/** 紧凑图层属性正文：横向合并同类项，减少纵向占用 */
@Composable
private fun CompactLayerPropertiesContent(
    component: MarkupLayersComponent,
    layer: MarkupLayer,
    modifier: Modifier = Modifier,
) {
    var showRename by rememberSaveable(layer.id) { mutableStateOf(false) }
    var name by rememberSaveable(layer.id) { mutableStateOf("") }
    var nudgeStep by rememberSaveable { mutableIntStateOf(1) }
    val displayName = layerDisplayName(layer, component.layers)
    val enabled = !layer.transform.locked
    val replacePicker = rememberImagePicker { uri: Uri ->
        component.replaceImageLayerAsset(layer.id, uri)
    }

    DisposableEffect(layer.id) {
        onDispose { component.endLayerTransformChange() }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        // 第 1 行：图层名 + 重命名图标 + (图片替换) + 混合模式胶囊 合并为一行
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = displayName,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            LayerIconButton(
                icon = MaterialIcons.Outlined.Edit,
                contentDescription = stringResource(R.string.studio_layer_rename),
                enabled = enabled,
                buttonWidth = 40.dp,
                buttonHeight = 48.dp,
                iconSize = 18.dp,
                onClick = {
                    name = displayName
                    showRename = true
                },
            )
            if (layer.type is LayerType.Image) {
                LayerIconButton(
                    icon = MaterialIcons.Outlined.Image,
                    contentDescription = stringResource(R.string.studio_layer_replace_image),
                    enabled = enabled,
                    buttonWidth = 40.dp,
                    buttonHeight = 48.dp,
                    iconSize = 18.dp,
                    onClick = { replacePicker.pickImage() },
                )
            }
            BlendModeDropdown(
                current = layer.transform.blendMode,
                enabled = enabled,
                onChange = { component.setLayerBlendMode(layer.id, it) },
            )
        }

        // 第 2 行：不透明度
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = stringResource(R.string.markup_layer_opacity),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.widthIn(min = 52.dp),
            )
            LayerOpacitySlider(
                alpha = layer.transform.alpha,
                enabled = enabled,
                onDragStart = component::beginLayerAlphaChange,
                onAlphaChange = { component.updateLayerAlphaTransient(layer.id, it) },
                modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
            )
            Text(
                text = stringResource(R.string.studio_percent, (layer.transform.alpha * 100).roundToInt()),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                modifier = Modifier.widthIn(min = 38.dp),
            )
        }

        // 第 3 行：对齐与翻转 横向滚条合并为一行
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        ) {
            CompactTextPill(
                label = stringResource(R.string.studio_layer_align_x),
                enabled = enabled,
                onClick = { component.alignLayer(layer.id, horizontal = true, position = 0.5f) },
            )
            CompactTextPill(
                label = stringResource(R.string.studio_layer_align_y),
                enabled = enabled,
                onClick = { component.alignLayer(layer.id, horizontal = false, position = 0.5f) },
            )
            CompactTextPill(
                label = stringResource(R.string.markup_crop_flip_horizontal),
                enabled = enabled,
                onClick = { component.flipLayer(layer.id, horizontal = true) },
            )
            CompactTextPill(
                label = stringResource(R.string.markup_crop_flip_vertical),
                enabled = enabled,
                onClick = { component.flipLayer(layer.id, horizontal = false) },
            )
        }

        // 第 4 行：步长切换 (1px / 10px) + 四方向微调 合并为一行
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            listOf(1, 10).forEach { step ->
                val selected = nudgeStep == step
                Text(
                    text = stringResource(R.string.studio_layer_nudge_step, step),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clip(ShapeDefaults.small)
                        .background(
                            if (selected) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else MaterialTheme.colorScheme.surfaceContainer
                        )
                        .clickable { nudgeStep = step }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            LayerIconButton(
                icon = MaterialIcons.Outlined.KeyboardArrowLeft,
                contentDescription = stringResource(R.string.studio_layer_nudge_left),
                enabled = enabled,
                buttonWidth = 40.dp,
                buttonHeight = 48.dp,
                iconSize = 18.dp,
                onClick = { component.nudgeLayer(layer.id, -nudgeStep, 0) },
            )
            LayerIconButton(
                icon = MaterialIcons.Outlined.KeyboardArrowUp,
                contentDescription = stringResource(R.string.studio_layer_nudge_up),
                enabled = enabled,
                buttonWidth = 40.dp,
                buttonHeight = 48.dp,
                iconSize = 18.dp,
                onClick = { component.nudgeLayer(layer.id, 0, -nudgeStep) },
            )
            LayerIconButton(
                icon = MaterialIcons.Outlined.KeyboardArrowDown,
                contentDescription = stringResource(R.string.studio_layer_nudge_down),
                enabled = enabled,
                buttonWidth = 40.dp,
                buttonHeight = 48.dp,
                iconSize = 18.dp,
                onClick = { component.nudgeLayer(layer.id, 0, nudgeStep) },
            )
            LayerIconButton(
                icon = Icons.Outlined.LineKeyboardArrowRight,
                contentDescription = stringResource(R.string.studio_layer_nudge_right),
                enabled = enabled,
                buttonWidth = 40.dp,
                buttonHeight = 48.dp,
                iconSize = 18.dp,
                onClick = { component.nudgeLayer(layer.id, nudgeStep, 0) },
            )
        }

        // 第 5 & 6 行：缩放与旋转单行滑杆
        CompactTransformSlider(
            label = stringResource(R.string.studio_layer_scale_label),
            valueText = stringResource(R.string.studio_scale_value, layer.transform.scale),
            value = layer.transform.scale.coerceIn(0.1f, 10f),
            valueRange = 0.1f..10f,
            enabled = enabled,
            onStart = component::beginLayerTransformChange,
            onChange = {
                component.updateLayerTransformTransient(layer.id, layer.transform.copy(scale = it))
            },
            onEnd = {
                component.layers.firstOrNull { it.id == layer.id }?.let {
                    component.updateLayerTransformTransient(it.id, component.snapLayerTransform(it.transform))
                }
                component.endLayerTransformChange()
            },
        )
        val rotation = ((layer.transform.rotation + 180f) % 360f + 360f) % 360f - 180f
        CompactTransformSlider(
            label = stringResource(R.string.studio_layer_rotation_label),
            valueText = stringResource(R.string.studio_degrees_value, rotation),
            value = rotation,
            valueRange = -180f..180f,
            enabled = enabled,
            onStart = component::beginLayerTransformChange,
            onChange = {
                component.updateLayerTransformTransient(layer.id, layer.transform.copy(rotation = it))
            },
            onEnd = {
                component.layers.firstOrNull { it.id == layer.id }?.let {
                    component.updateLayerTransformTransient(it.id, component.snapLayerTransform(it.transform))
                }
                component.endLayerTransformChange()
            },
        )
    }

    EnhancedAlertDialog(
        visible = showRename,
        onDismissRequest = { showRename = false },
        title = { Text(stringResource(R.string.studio_layer_rename)) },
        text = {
            GlassOutlinedTextField(
                value = name,
                onValueChange = { name = it.take(120) },
                label = { Text(stringResource(R.string.studio_layer_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        dismissButton = {
            CancelButton(
                text = stringResource(R.string.markup_cancel),
                onClick = { showRename = false }
            )
        },
        confirmButton = {
            ConfirmButton(
                text = stringResource(R.string.markup_confirm),
                enabled = name.isNotBlank(),
                onClick = {
                    component.renameLayer(layer.id, name.trim())
                    showRename = false
                }
            )
        }
    )
}

@Composable
private fun CompactTextPill(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = if (enabled) {
            MaterialTheme.colorScheme.onSurfaceVariant
        } else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
        maxLines = 1,
        modifier = Modifier
            .clip(ShapeDefaults.small)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    )
}

@Composable
private fun CompactTransformSlider(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    onStart: () -> Unit,
    onChange: (Float) -> Unit,
    onEnd: () -> Unit,
) {
    var dragging by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.widthIn(min = 52.dp),
        )
        EnhancedSlider(
            value = value,
            enabled = enabled,
            valueRange = valueRange,
            onValueChange = {
                if (!dragging) {
                    dragging = true
                    onStart()
                }
                onChange(it)
            },
            onValueChangeFinished = {
                dragging = false
                onEnd()
            },
            modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
        )
        Text(
            text = valueText,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.widthIn(min = 38.dp),
        )
    }
}
