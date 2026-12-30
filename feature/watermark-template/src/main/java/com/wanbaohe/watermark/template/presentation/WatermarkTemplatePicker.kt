/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package com.wanbaohe.watermark.template.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.watermark.template.domain.TemplateCatalog
import com.wanbaohe.watermark.template.domain.WatermarkTemplate

/**
 * 共享玻璃质感模板选择器（图片水印与水印相机共用同一份卡片契约）：
 * - 通过 [GlassStyle.Thin] / [GlassStyle.Dense] + Container 色表达未选与激活态，零多余描边；
 * - 配置稳定版 [LazyLayoutCacheWindow] 提升横滑跟手度；
 * - 宿主经 [thumbnail] 决定缩略图画法，保持单源真相。
 */
@Composable
fun WatermarkTemplatePicker(
    catalog: TemplateCatalog,
    onTemplateSelected: (WatermarkTemplate) -> Unit,
    modifier: Modifier = Modifier,
    selectedId: String? = null,
    cardWidth: Dp = 112.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp),
    thumbnail: @Composable (WatermarkTemplate) -> Unit = {},
) {
    val templates by catalog.observe().collectAsState(initial = emptyList())
    val listState = rememberLazyListState()
    LazyRow(
        state = listState,
        cacheWindow = LazyLayoutCacheWindow(ahead = 180.dp, behind = 90.dp),
        modifier = modifier.fillMaxWidth(),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(
            items = templates,
            key = { it.id },
            contentType = { it.source.name },
        ) { template ->
            val isSelected = template.id == selectedId
            val title = if (template.nameRes != 0) {
                stringResource(template.nameRes)
            } else {
                template.name
            }
            GlassSurface(
                onClick = { onTemplateSelected(template) },
                modifier = Modifier
                    .width(cardWidth)
                    .semantics { selected = isSelected },
                shape = OneBoxDesignSystem.sectionCardShape,
                color = if (isSelected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
                contentColor = if (isSelected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                style = if (isSelected) GlassStyle.Dense else GlassStyle.Thin,
                borderWidth = 0.dp,
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(OneBoxDesignSystem.sectionCardShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        thumbnail(template)
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}
