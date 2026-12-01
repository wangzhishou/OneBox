/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package com.wanbaohe.privacy.redaction.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R as CoreR
import com.t8rin.imagetoolbox.core.resources.icons.Refresh
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.wanbaohe.core.ui.widget.editor.EditorPagedPanel
import com.wanbaohe.core.ui.widget.editor.EditorPanelTab
import com.wanbaohe.core.ui.widget.enhanced.EnhancedButtonGroup
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.enhanced.EnhancedSlider
import com.wanbaohe.core.ui.widget.glass.GlassLinearProgressIndicator
import com.wanbaohe.core.ui.widget.glass.GlassSwitch
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.privacy.redaction.R
import com.wanbaohe.privacy.redaction.domain.model.PrivacyCategory
import com.wanbaohe.privacy.redaction.domain.model.PrivacyDocument
import com.wanbaohe.privacy.redaction.domain.model.PrivacyMask
import com.wanbaohe.privacy.redaction.presentation.model.PrivacyAnalysisStage
import com.wanbaohe.privacy.redaction.presentation.model.PrivacyAnalysisState
import kotlin.math.roundToInt

/**
 * 隐私打码非模态小面板（对齐图片创作 EditorPagedPanel）：
 * 拆分为「打码设置 / 识别区域」两个紧凑子页，顶部右侧提供重新识别与退出按钮，
 * 避免纵向堆叠过长遮挡画布，框选/调整马赛克强度时预览完全可见。
 */
@Composable
fun PrivacyRedactionPanel(
    document: PrivacyDocument,
    analysisState: PrivacyAnalysisState,
    selectedRegionId: String?,
    isDrawing: Boolean,
    onRescan: () -> Unit,
    onSelectRegion: (String?) -> Unit,
    onToggleRegion: (String, Boolean) -> Unit,
    onDeleteRegion: (String) -> Unit,
    onDrawingChange: (Boolean) -> Unit,
    onMaskChange: (PrivacyMask) -> Unit,
    onStrengthChange: (Float) -> Unit,
    onDisable: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val styleLabel = stringResource(R.string.privacy_redaction)
    val regionsLabel = stringResource(R.string.privacy_regions_found, document.regions.size)
    val tabs = remember(styleLabel, regionsLabel) {
        listOf(
            EditorPanelTab(id = "style", label = styleLabel),
            EditorPanelTab(id = "regions", label = regionsLabel),
        )
    }

    EditorPagedPanel(
        tabs = tabs,
        userScrollEnabled = false,
        modifier = modifier,
        trailingHeaderContent = {
            EnhancedIconButton(
                onClick = onRescan,
                enabled = !analysisState.isRunning,
                modifier = Modifier.size(34.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = stringResource(R.string.privacy_rescan),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
            EnhancedIconButton(
                onClick = onDisable,
                modifier = Modifier.size(34.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineClose,
                    contentDescription = stringResource(R.string.privacy_disable),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        },
    ) { page ->
        when (page) {
            0 -> Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (analysisState.isRunning) {
                    AnalysisProgress(analysisState)
                } else if (analysisState.stage == PrivacyAnalysisStage.FAILED) {
                    Text(
                        text = stringResource(R.string.privacy_analysis_failed),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    EnhancedButtonGroup(
                        items = listOf(
                            stringResource(R.string.privacy_mosaic),
                            stringResource(R.string.privacy_solid),
                        ),
                        selectedIndex = if (document.mask == PrivacyMask.MOSAIC) 0 else 1,
                        onIndexChange = { index ->
                            onMaskChange(if (index == 0) PrivacyMask.MOSAIC else PrivacyMask.SOLID)
                        },
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = stringResource(
                            if (isDrawing) R.string.privacy_finish_drawing else R.string.privacy_add_region
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isDrawing) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                        maxLines = 1,
                        modifier = Modifier
                            .clip(ShapeDefaults.small)
                            .background(
                                if (isDrawing) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.secondaryContainer
                            )
                            .clickable { onDrawingChange(!isDrawing) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
                if (document.mask == PrivacyMask.MOSAIC) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(36.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.privacy_strength),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        EnhancedSlider(
                            value = document.strength,
                            onValueChange = onStrengthChange,
                            valueRange = 0f..1f,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 8.dp),
                        )
                        Text(
                            text = "${(document.strength * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.End,
                            modifier = Modifier.widthIn(min = 36.dp),
                        )
                    }
                }
            }

            else -> if (document.regions.isEmpty()) {
                Text(
                    text = stringResource(R.string.privacy_no_regions),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 152.dp),
                ) {
                    itemsIndexed(
                        items = document.regions,
                        key = { _, region -> region.id },
                        contentType = { _, _ -> "privacy_region_row" },
                    ) { index, region ->
                        val categoryIndex = document.regions.take(index + 1).count {
                            it.category == region.category
                        }
                        val isSelected = selectedRegionId == region.id
                        val rowContainer = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        }
                        val contentColor = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(ShapeDefaults.default)
                                .background(rowContainer)
                                .clickable { onSelectRegion(region.id) }
                                .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                        ) {
                            Text(
                                text = "${stringResource(region.category.titleRes())} $categoryIndex",
                                style = MaterialTheme.typography.bodySmall,
                                color = contentColor,
                                modifier = Modifier.weight(1f),
                            )
                            GlassSwitch(
                                checked = region.isEnabled,
                                onCheckedChange = { onToggleRegion(region.id, it) },
                            )
                            EnhancedIconButton(
                                onClick = { onDeleteRegion(region.id) },
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.LineClose,
                                    contentDescription = stringResource(CoreR.string.delete),
                                    tint = contentColor,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalysisProgress(state: PrivacyAnalysisState) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val progress = state.progress
        if (state.stage == PrivacyAnalysisStage.PREPARING_MODEL && progress != null) {
            GlassLinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            GlassLinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        Text(
            text = when {
                state.stage == PrivacyAnalysisStage.PREPARING_MODEL && progress != null ->
                    stringResource(R.string.privacy_model_percent, (progress * 100).roundToInt())
                state.stage == PrivacyAnalysisStage.PREPARING_MODEL ->
                    stringResource(R.string.privacy_preparing_model)
                else -> stringResource(R.string.privacy_recognizing)
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun PrivacyCategory.titleRes(): Int = when (this) {
    PrivacyCategory.PHONE -> R.string.privacy_category_phone
    PrivacyCategory.ID_CARD -> R.string.privacy_category_id
    PrivacyCategory.BANK_CARD -> R.string.privacy_category_bank
    PrivacyCategory.EMAIL -> R.string.privacy_category_email
    PrivacyCategory.MANUAL -> R.string.privacy_category_manual
}
