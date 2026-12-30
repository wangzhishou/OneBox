/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package com.shifenmiao.app.watermarking.presentation.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import com.wanbaohe.core.ui.widget.glass.GlassSegmentedButtonRow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shifenmiao.app.watermarking.presentation.WatermarkPanel
import com.shifenmiao.app.watermarking.presentation.title
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAutoAwesomeMosaic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBuild
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFilterFrames
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFilters
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImage
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMarkupLayers
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStar
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTune
import com.wanbaohe.base.ui.button.ConfirmButton
import com.wanbaohe.core.ui.widget.editor.GlassEditorBottomChrome
import com.wanbaohe.core.ui.widget.editor.GlassEditorTab

/**
 * 图片水印底部通栏与非模态小面板组合，复用公共 [GlassEditorBottomChrome] 对齐「图片创作」交互：
 * - 单一互斥工作态：点未激活 Tab 展开对应面板（或左侧工具栏），再点当前 Tab 收起；
 * - 面板紧贴底栏、自适应高度（上限 252dp）、无暗色遮罩，调参时上方预览实时可见可缩放。
 */
@Composable
fun WatermarkBottomBar(
    activePanel: WatermarkPanel?,
    isPrivacyActive: Boolean,
    panelVisible: Boolean,
    onPanelClick: (WatermarkPanel) -> Unit,
    onExportClick: () -> Unit,
    panelContent: @Composable (WatermarkPanel) -> Unit,
    modifier: Modifier = Modifier,
) {
    val visiblePanels = remember(isPrivacyActive) {
        buildList {
            add(WatermarkPanel.PRESETS)
            if (isPrivacyActive) {
                add(WatermarkPanel.PRIVACY)
            } else {
                add(WatermarkPanel.PROPERTIES)
                add(WatermarkPanel.LAYERS)
            }
            add(WatermarkPanel.IMAGES)
        }
    }
    val activeGroup = when (activePanel) {
        WatermarkPanel.MOUNT, WatermarkPanel.FILTER -> WatermarkPanel.PRESETS
        WatermarkPanel.TOOLS -> WatermarkPanel.PROPERTIES
        else -> activePanel
    }
    val tabs = visiblePanels.map { panel ->
        GlassEditorTab(
            id = panel.name,
            label = when (panel) {
                WatermarkPanel.PRESETS -> stringResource(R.string.watermark_style)
                WatermarkPanel.PROPERTIES -> stringResource(R.string.content)
                else -> panel.title()
            },
            icon = panel.icon(),
        )
    }
    GlassEditorBottomChrome(
        tabs = tabs,
        activeTabId = activeGroup?.name,
        onTabClick = { id ->
            val target = WatermarkPanel.valueOf(id)
            onPanelClick(if (target == activeGroup && activePanel != null) activePanel else target)
        },
        trailingAction = {
            ConfirmButton(
                text = stringResource(R.string.export),
                onClick = onExportClick,
            )
        },
        maxPanelHeight = 288.dp,
        panelVisible = panelVisible,
        panelContent = { tabId ->
            val group = WatermarkPanel.valueOf(tabId)
            val options = remember(group) {
                when (group) {
                    WatermarkPanel.PRESETS -> listOf(group, WatermarkPanel.MOUNT, WatermarkPanel.FILTER)
                    WatermarkPanel.PROPERTIES -> listOf(group, WatermarkPanel.TOOLS)
                    else -> emptyList()
                }
            }
            val current = activePanel?.takeIf { it in options } ?: group
            Column {
                if (options.isNotEmpty()) {
                    GlassSegmentedButtonRow(
                        options = options,
                        selectedOption = current,
                        onOptionSelected = { if (it != current) onPanelClick(it) },
                        label = { Text(it.title()) },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    )
                }
                panelContent(current)
            }
        },
        modifier = modifier,
    )
}

private fun WatermarkPanel.icon() = when (this) {
    WatermarkPanel.PRESETS -> Icons.Outlined.LineStar
    WatermarkPanel.MOUNT -> Icons.Outlined.LineFilterFrames
    WatermarkPanel.FILTER -> Icons.Outlined.LineFilters
    WatermarkPanel.TOOLS -> Icons.Outlined.LineBuild
    WatermarkPanel.PROPERTIES -> Icons.Outlined.LineTune
    WatermarkPanel.LAYERS -> Icons.Outlined.LineMarkupLayers
    WatermarkPanel.PRIVACY -> Icons.Outlined.LineAutoAwesomeMosaic
    WatermarkPanel.IMAGES -> Icons.Outlined.LineImage
}
