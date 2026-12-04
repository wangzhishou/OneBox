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

package com.wanbaohe.draw.presentation.panels

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R as ResR
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRectangle
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStyle
import com.t8rin.imagetoolbox.feature.draw.presentation.components.DrawLineStyleSelector
import com.t8rin.imagetoolbox.feature.draw.presentation.components.DrawPathModeSelector
import com.wanbaohe.core.ui.widget.editor.EditorPagedPanel
import com.wanbaohe.core.ui.widget.editor.EditorPanelTab
import com.wanbaohe.draw.presentation.screenLogic.DrawComponent

/**
 * 底部「形状」面板：通过共享 [EditorPagedPanel] 分为「路径形状」与「线条样式」两页，
 * 复用现有 19 种路径模式与 5 种线型选择器及全部精细参数。
 */
@Composable
internal fun DrawShapePanel(
    component: DrawComponent,
    modifier: Modifier = Modifier,
) {
    val allowedPathModes = remember(component.selectedBrush, component.drawLineStyle) {
        DrawComponent.allowedPathModesFor(component.selectedBrush, component.drawLineStyle)
    }
    val supportsLineStyle = component.selectedBrush.capabilities.supportsLineStyle

    val tabs = if (supportsLineStyle) {
        listOf(
            EditorPanelTab(
                id = "path",
                label = stringResource(ResR.string.draw_path_mode),
                icon = Icons.Outlined.LineRectangle,
            ),
            EditorPanelTab(
                id = "style",
                label = stringResource(ResR.string.line_style),
                icon = Icons.Outlined.LineStyle,
            ),
        )
    } else {
        listOf(
            EditorPanelTab(
                id = "path",
                label = stringResource(ResR.string.draw_path_mode),
                icon = Icons.Outlined.LineRectangle,
            ),
        )
    }

    EditorPagedPanel(
        tabs = tabs,
        userScrollEnabled = false,
        modifier = modifier.fillMaxWidth(),
    ) { page ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            when (page) {
                0 -> DrawPathModeSelector(
                    modifier = Modifier.fillMaxWidth(),
                    values = allowedPathModes,
                    value = component.drawPathMode,
                    onValueChange = component::updateDrawPathMode,
                )

                1 -> DrawLineStyleSelector(
                    modifier = Modifier.fillMaxWidth(),
                    value = component.drawLineStyle,
                    onValueChange = component::updateDrawLineStyle,
                )
            }
        }
    }
}
