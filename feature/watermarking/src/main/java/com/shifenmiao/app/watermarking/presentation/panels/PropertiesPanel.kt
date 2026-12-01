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

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shifenmiao.app.watermarking.domain.model.ResolvedWatermarkElement
import com.shifenmiao.app.watermarking.domain.model.WatermarkContent
import com.shifenmiao.app.watermarking.domain.model.WatermarkElement
import com.shifenmiao.app.watermarking.domain.model.isTextBased
import com.t8rin.imagetoolbox.core.resources.R
import com.wanbaohe.core.ui.widget.editor.EditorPagedPanel
import com.wanbaohe.core.ui.widget.editor.EditorPanelTab

/**
 * 非模态属性小面板（对齐图片创作 TextStylePanel）：
 * 采用 [EditorPagedPanel] 将原本超过 600dp 的纵向堆叠拆分为 3 个紧凑横向分页：
 * - 内容：文本 / Logo / 时间格式 / 动态定位与 EXIF 覆盖；
 * - 样式：字体选择 + 文字色/背景色切换共用横向色板（图片类水印展示 Logo 尺寸与透明度）；
 * - 布局：横向胶囊切换（字号 / 透明度 / 角度 / 平铺间距）共用单根滑杆 + 平铺开关 + 叠加模式。
 */
@Composable
fun PropertiesPanel(
    selectedElement: WatermarkElement?,
    resolvedElement: ResolvedWatermarkElement?,
    needsDeviceLocation: Boolean,
    weatherAvailable: Boolean,
    isDynamicDataLoading: Boolean,
    isResolvingPhoto: Boolean,
    locationLoadFailed: Boolean,
    onContentChange: (WatermarkContent, Boolean) -> Unit,
    onRequestLocation: () -> Unit,
    onUpdateElement: (recordHistory: Boolean, transform: (WatermarkElement) -> WatermarkElement) -> Unit,
    onBeginCompoundEdit: () -> Unit,
    onEndCompoundEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val contentLabel = stringResource(R.string.content)
    val styleLabel = stringResource(R.string.watermark_style)
    val layoutLabel = stringResource(R.string.layout)
    val isEditable = selectedElement != null && !selectedElement.transform.locked
    val showStyleTab = selectedElement?.isTextBased() == true
    val tabs = remember(contentLabel, styleLabel, layoutLabel, isEditable, showStyleTab) {
        when {
            !isEditable -> listOf(EditorPanelTab(id = "content", label = contentLabel))
            showStyleTab -> listOf(
                EditorPanelTab(id = "content", label = contentLabel),
                EditorPanelTab(id = "style", label = styleLabel),
                EditorPanelTab(id = "layout", label = layoutLabel),
            )
            else -> listOf(
                EditorPanelTab(id = "content", label = contentLabel),
                EditorPanelTab(id = "layout", label = layoutLabel),
            )
        }
    }

    EditorPagedPanel(
        tabs = tabs,
        userScrollEnabled = false,
        modifier = modifier,
    ) { page ->
        when {
            selectedElement == null -> EmptySelectionHint(R.string.watermark_no_selection)
            selectedElement.transform.locked -> EmptySelectionHint(R.string.watermark_layer_locked)
            else -> when (tabs.getOrNull(page)?.id) {
                "content" -> ContentPanel(
                    selectedElement = selectedElement,
                    resolvedElement = resolvedElement,
                    needsDeviceLocation = needsDeviceLocation,
                    weatherAvailable = weatherAvailable,
                    isDynamicDataLoading = isDynamicDataLoading,
                    isResolvingPhoto = isResolvingPhoto,
                    locationLoadFailed = locationLoadFailed,
                    onContentChange = onContentChange,
                    onRequestLocation = onRequestLocation,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 186.dp)
                        .verticalScroll(rememberScrollState()),
                )

                "style" -> CompactWatermarkStylePage(
                    selectedElement = selectedElement,
                    onUpdateElement = onUpdateElement,
                )

                else -> CompactWatermarkLayoutPage(
                    selectedElement = selectedElement,
                    onUpdateElement = onUpdateElement,
                    onBeginCompoundEdit = onBeginCompoundEdit,
                    onEndCompoundEdit = onEndCompoundEdit,
                )
            }
        }
    }
}
