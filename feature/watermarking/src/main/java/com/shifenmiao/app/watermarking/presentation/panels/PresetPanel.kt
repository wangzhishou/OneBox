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

import com.shifenmiao.app.watermarking.domain.model.WatermarkDocument
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.app.watermarking.domain.preset.WatermarkPreset
import com.shifenmiao.app.watermarking.presentation.components.PresetSchematic
import com.shifenmiao.app.watermarking.presentation.components.presetTypeNames
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAddCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteOutline
import com.wanbaohe.base.ui.button.ConfirmButton
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.widget.editor.EditorPagedPanel
import com.wanbaohe.core.ui.widget.editor.EditorPanelTab
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.glass.tintedGlassCardColors
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.system.OneBoxDangerButton
import com.wanbaohe.core.ui.widget.system.OneSecondaryButton

/**
 * 编辑器非模态模板小面板：单行横滚精简卡片 + 右上角「保存当前为预设」轻入口，
 * 释放原本常驻输入框行占用的 64dp 高度，给预览区留出更大空间。
 */
@Composable
fun PresetPanel(
    presets: List<WatermarkPreset>,
    activeDocument: WatermarkDocument,
    activePresetId: String?,
    hasLayers: Boolean,
    appliesWithoutReplacing: (WatermarkPreset) -> Boolean,
    onApplyPreset: (WatermarkPreset) -> Unit,
    onSaveCurrent: (String, (Boolean) -> Unit) -> Unit,
    onDeletePreset: (String, (Boolean) -> Unit) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showSaveDialog by rememberSaveable { mutableStateOf(false) }
    var presetName by rememberSaveable { mutableStateOf("") }
    var pendingApply by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingDelete by rememberSaveable { mutableStateOf<String?>(null) }
    val presetToApply = presets.firstOrNull { it.id == pendingApply }
    val presetToDelete = presets.firstOrNull { it.id == pendingDelete }

    val presetsLabel = stringResource(R.string.presets)
    val tabs = remember(presetsLabel) {
        listOf(EditorPanelTab(id = "presets", label = presetsLabel))
    }

    EditorPagedPanel(
        tabs = tabs,
        userScrollEnabled = false,
        modifier = modifier,
        trailingHeaderContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clip(ShapeDefaults.small)
                    .glassBackground(
                        style = GlassStyle.Thin,
                        shape = ShapeDefaults.small,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    )
                    .clickable {
                        presetName = ""
                        showSaveDialog = true
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineAddCircleOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = stringResource(R.string.watermark_save_preset),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1,
                )
            }
        },
    ) {
        val listState = rememberLazyListState()
        LazyRow(
            state = listState,
            cacheWindow = LazyLayoutCacheWindow(ahead = 180.dp, behind = 90.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 2.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(
                items = presets,
                key = WatermarkPreset::id,
                contentType = { if (it.isBuiltin) "builtin_preset" else "custom_preset" },
            ) { preset ->
                PresetCard(
                    preset = if (preset.id == activePresetId) preset.copy(document = activeDocument) else preset,
                    selected = preset.id == activePresetId,
                    onApply = {
                        if (hasLayers && !appliesWithoutReplacing(preset)) pendingApply = preset.id
                        else onApplyPreset(preset)
                    },
                    onDelete = { pendingDelete = preset.id },
                )
            }
        }
    }

    EnhancedAlertDialog(
        visible = showSaveDialog,
        onDismissRequest = { showSaveDialog = false },
        title = { Text(stringResource(R.string.watermark_save_preset)) },
        text = {
            GlassOutlinedTextField(
                value = presetName,
                onValueChange = { presetName = it.take(30) },
                label = { Text(stringResource(R.string.watermark_preset_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        dismissButton = {
            OneSecondaryButton(
                text = stringResource(R.string.close),
                onClick = { showSaveDialog = false },
            )
        },
        confirmButton = {
            ConfirmButton(
                text = stringResource(R.string.watermark_save_preset),
                enabled = presetName.isNotBlank(),
                onClick = {
                    val trimmed = presetName.trim()
                    onSaveCurrent(trimmed) { success ->
                        if (success) {
                            presetName = ""
                            showSaveDialog = false
                            AppToastHost.showToast(R.string.watermark_preset_saved)
                        } else {
                            AppToastHost.showFailureToast(R.string.watermark_preset_save_failed)
                        }
                    }
                },
            )
        },
    )

    EnhancedAlertDialog(
        visible = presetToApply != null,
        onDismissRequest = { pendingApply = null },
        title = { Text(stringResource(R.string.watermark_replace_preset_title)) },
        text = { Text(stringResource(R.string.watermark_replace_preset_sub)) },
        dismissButton = {
            OneSecondaryButton(
                text = stringResource(R.string.close),
                onClick = { pendingApply = null },
            )
        },
        confirmButton = {
            ConfirmButton(
                text = stringResource(R.string.watermark_replace_preset_confirm),
                onClick = {
                    presetToApply?.let(onApplyPreset)
                    pendingApply = null
                },
            )
        },
    )

    EnhancedAlertDialog(
        visible = presetToDelete != null,
        onDismissRequest = { pendingDelete = null },
        title = { Text(stringResource(R.string.watermark_delete_preset_title)) },
        text = { Text(stringResource(R.string.watermark_delete_preset_sub)) },
        dismissButton = {
            OneSecondaryButton(
                text = stringResource(R.string.close),
                onClick = { pendingDelete = null },
            )
        },
        confirmButton = {
            OneBoxDangerButton(
                text = stringResource(R.string.delete),
                onClick = {
                    val id = pendingDelete
                    pendingDelete = null
                    if (id != null) {
                        onDeletePreset(id) { success ->
                            if (success) AppToastHost.showToast(R.string.watermark_preset_deleted)
                            else AppToastHost.showFailureToast(R.string.watermark_preset_delete_failed)
                        }
                    }
                },
            )
        },
    )
}

@Composable
private fun PresetCard(
    preset: WatermarkPreset,
    selected: Boolean,
    onApply: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val title = if (preset.nameRes != 0) stringResource(preset.nameRes) else preset.name
    Box {
        GlassCard(
            onClick = onApply,
            modifier = Modifier
                .width(118.dp)
                .semantics { this.selected = selected },
            style = if (selected) GlassStyle.Dense else GlassStyle.Thin,
            borderWidth = 0.dp,
            colors = if (selected) {
                tintedGlassCardColors(colors.primaryContainer)
                    .copy(contentColor = colors.onPrimaryContainer)
            } else {
                null
            },
        ) {
            PresetSchematic(preset = preset, height = 64.dp)
            Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!preset.isBuiltin) {
                    Text(
                        text = presetTypeNames(preset),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) {
                            colors.onPrimaryContainer.copy(alpha = 0.78f)
                        } else {
                            colors.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (!preset.isBuiltin) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(26.dp)
                    .clip(ShapeDefaults.circle)
                    .glassBackground(
                        style = GlassStyle.Regular,
                        shape = ShapeDefaults.circle,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                    )
                    .clickable(onClick = onDelete),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineDeleteOutline,
                    contentDescription = stringResource(R.string.delete),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}
