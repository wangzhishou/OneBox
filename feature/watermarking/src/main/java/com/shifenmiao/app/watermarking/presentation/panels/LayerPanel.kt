/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package com.shifenmiao.app.watermarking.presentation.panels

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.app.watermarking.domain.model.ResolvedWatermarkElement
import com.shifenmiao.app.watermarking.domain.model.WatermarkContent
import com.shifenmiao.app.watermarking.domain.model.WatermarkDocument
import com.shifenmiao.app.watermarking.domain.model.kind
import com.shifenmiao.app.watermarking.presentation.model.sampleText
import com.shifenmiao.app.watermarking.presentation.model.title
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowDown
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowUp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLock
import com.t8rin.imagetoolbox.core.resources.icons.line.LineUnlock
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVisibility
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVisibilityOff
import com.wanbaohe.core.ui.widget.editor.EditorPagedPanel
import com.wanbaohe.core.ui.widget.editor.EditorPanelTab
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults

/**
 * 紧凑非模态图层面板（对齐图片创作 LayersDockPanel）：
 * - 单行紧凑列表项（LazyColumn + key/contentType），用 primaryContainer 表达选中态；
 * - 底部横向快捷操作胶囊条（上移/下移/删除），全量采用项目自定义线框图标。
 */
@Composable
fun LayerPanel(
    document: WatermarkDocument,
    selectedElementId: String?,
    onSelect: (String) -> Unit,
    onToggleVisible: (String) -> Unit,
    onToggleLocked: (String) -> Unit,
    onMove: (Int) -> Unit,
    onDelete: () -> Unit,
    resolvedElements: List<ResolvedWatermarkElement>,
    modifier: Modifier = Modifier,
) {
    val resolvedById = remember(resolvedElements) {
        resolvedElements.associateBy { it.element.id }
    }
    val reversedElements = remember(document.elements) {
        document.elements.asReversed()
    }
    val selected = document.elements.firstOrNull { it.id == selectedElementId }
    val canArrange = selected != null && !selected.transform.locked

    val layersLabel = stringResource(R.string.watermark_layers)
    val tabs = remember(layersLabel) {
        listOf(EditorPanelTab(id = "layers", label = layersLabel))
    }

    EditorPagedPanel(
        tabs = tabs,
        userScrollEnabled = false,
        modifier = modifier,
    ) {
        if (reversedElements.isEmpty()) {
            EmptySelectionHint(R.string.watermark_no_layers)
        } else {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 136.dp),
                ) {
                    items(
                        items = reversedElements,
                        key = { it.id },
                        contentType = { "watermark_layer_row" },
                    ) { element ->
                        val isSelected = element.id == selectedElementId
                        val containerColor = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        }
                        val titleColor = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                        val subtitleColor = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(ShapeDefaults.default)
                                .glassBackground(
                                    style = if (isSelected) GlassStyle.Dense else GlassStyle.Thin,
                                    shape = ShapeDefaults.default,
                                    color = containerColor,
                                )
                                .clickable { onSelect(element.id) }
                                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = element.content.kind.title(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = titleColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = layerSubtitle(element.content, resolvedById[element.id]),
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = subtitleColor,
                                )
                            }
                            LayerAction(
                                icon = if (element.transform.visible) {
                                    Icons.Outlined.LineVisibility
                                } else {
                                    Icons.Outlined.LineVisibilityOff
                                },
                                description = stringResource(R.string.watermark_toggle_visibility),
                                tint = titleColor,
                                onClick = { onToggleVisible(element.id) },
                            )
                            LayerAction(
                                icon = if (element.transform.locked) {
                                    Icons.Outlined.LineLock
                                } else {
                                    Icons.Outlined.LineUnlock
                                },
                                description = stringResource(R.string.watermark_toggle_lock),
                                tint = titleColor,
                                onClick = { onToggleLocked(element.id) },
                            )
                        }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                ) {
                    CompactLayerChip(
                        icon = Icons.Outlined.LineKeyboardArrowUp,
                        label = stringResource(R.string.watermark_bring_forward),
                        enabled = canArrange,
                        onClick = { onMove(1) },
                    )
                    CompactLayerChip(
                        icon = Icons.Outlined.LineKeyboardArrowDown,
                        label = stringResource(R.string.watermark_send_backward),
                        enabled = canArrange,
                        onClick = { onMove(-1) },
                    )
                    CompactLayerChip(
                        icon = Icons.Outlined.LineDeleteOutline,
                        label = stringResource(R.string.delete),
                        enabled = selected != null,
                        onClick = onDelete,
                    )
                }
            }
        }
    }
}

@Composable
private fun layerSubtitle(
    content: WatermarkContent,
    resolved: ResolvedWatermarkElement?,
): String {
    val resolvedText = resolved?.text
    if (!resolvedText.isNullOrBlank() && resolved.hasData) return resolvedText
    if (content is WatermarkContent.Image && content.imageData.isBlank()) {
        return stringResource(R.string.watermark_pick_logo)
    }
    return content.sampleText()
}

@Composable
private fun LayerAction(
    icon: ImageVector,
    description: String,
    tint: androidx.compose.ui.graphics.Color,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    EnhancedIconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(38.dp)) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun CompactLayerChip(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val contentColor = if (enabled) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .clip(ShapeDefaults.small)
            .glassBackground(
                style = GlassStyle.Thin,
                shape = ShapeDefaults.small,
                color = MaterialTheme.colorScheme.surfaceContainer,
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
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
