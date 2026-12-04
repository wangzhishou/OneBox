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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R as ResR
import com.t8rin.imagetoolbox.core.resources.icons.Eyedropper
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePaletteTools
import com.wanbaohe.core.ui.utils.helper.toHex
import com.wanbaohe.core.ui.widget.color_picker.ColorSelectionRow
import com.wanbaohe.core.ui.widget.editor.EditorPagedPanel
import com.wanbaohe.core.ui.widget.editor.EditorPanelTab
import com.wanbaohe.core.ui.widget.enhanced.EnhancedChip
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.draw.presentation.screenLogic.DrawComponent

/**
 * 底部「颜色」面板：复用 [EditorPagedPanel] 头部（选中态带向下折叠箭头，点击收起）
 * + 右侧当前色值徽章与快捷吸管 + 色板横滚条。
 */
@Composable
internal fun DrawColorPanel(
    component: DrawComponent,
    onOpenEyedropper: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tabs = listOf(
        EditorPanelTab(
            id = "color",
            label = stringResource(ResR.string.color),
            icon = Icons.Outlined.LinePaletteTools,
        )
    )

    EditorPagedPanel(
        tabs = tabs,
        userScrollEnabled = false,
        modifier = modifier.fillMaxWidth(),
        trailingHeaderContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .glassBackground(
                        style = GlassStyle.Thin,
                        shape = ShapeDefaults.default,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                    )
                    .padding(horizontal = 8.dp, vertical = 5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(ShapeDefaults.circle)
                        .background(component.drawColor)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = component.drawColor.toHex(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            Spacer(Modifier.width(6.dp))

            EnhancedChip(
                selected = false,
                onClick = onOpenEyedropper,
                selectedColor = MaterialTheme.colorScheme.secondaryContainer,
                unselectedColor = MaterialTheme.colorScheme.secondaryContainer,
                unselectedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Eyedropper,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(ResR.string.pipette),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        },
    ) {
        ColorSelectionRow(
            value = component.drawColor,
            onValueChange = component::updateDrawColor,
            allowAlpha = false,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
