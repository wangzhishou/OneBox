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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.model.editor.BrushType
import com.shifenmiao.core.R as CoreR
import com.t8rin.imagetoolbox.core.domain.model.pt
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R as ResR
import com.t8rin.imagetoolbox.core.resources.icons.NeonBrush
import com.t8rin.imagetoolbox.core.resources.icons.Pen
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAutoAwesomeMosaic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBlurOn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBorderColor
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBrush
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDraw
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFilters
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHealing
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImage
import com.t8rin.imagetoolbox.core.resources.icons.line.LineText
import com.t8rin.imagetoolbox.feature.draw.domain.DrawMode
import com.t8rin.imagetoolbox.feature.draw.presentation.components.element.CustomPathEffectParamsSelector
import com.t8rin.imagetoolbox.feature.draw.presentation.components.element.ImageParamsSelector
import com.t8rin.imagetoolbox.feature.draw.presentation.components.element.PixelationParamsSelector
import com.t8rin.imagetoolbox.feature.draw.presentation.components.element.PrivacyBlurParamsSelector
import com.t8rin.imagetoolbox.feature.draw.presentation.components.element.SpotHealParamsSelector
import com.t8rin.imagetoolbox.feature.draw.presentation.components.element.TextParamsSelector
import com.wanbaohe.core.ui.widget.editor.LocalEditorPanelCollapse
import com.wanbaohe.core.ui.widget.enhanced.EnhancedChip
import com.wanbaohe.core.ui.widget.enhanced.EnhancedSlider
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.draw.domain.DrawBrush
import com.wanbaohe.draw.presentation.screenLogic.DrawComponent
import kotlin.math.roundToInt

/**
 * 底部「画笔」面板：
 * - 第一行横向展示共享 androidx.ink 基础笔刷 + 可插拔特效/创意笔刷，一键切换；
 * - 第二部分按当前笔刷 [DrawBrush.capabilities] 动态展示粗细 / 不透明度 / 柔边滑杆及插件专属参数。
 */
@Composable
internal fun DrawBrushPanel(
    component: DrawComponent,
    modifier: Modifier = Modifier,
) {
    val selectedBrush = component.selectedBrush
    val capabilities = selectedBrush.capabilities
    val activePluginMode = (selectedBrush as? DrawBrush.Plugin)?.mode
    val onCollapse = LocalEditorPanelCollapse.current

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        ) {
            DrawBrush.inkPresets.forEach { ink ->
                val isSelected = !component.isEraser &&
                    selectedBrush is DrawBrush.Ink &&
                    selectedBrush.brushType == ink.brushType
                BrushOptionChip(
                    icon = ink.brushType.icon(),
                    label = stringResource(ink.brushType.labelRes()),
                    selected = isSelected,
                    showCollapseChevron = isSelected && onCollapse != null,
                    onClick = {
                        if (isSelected && onCollapse != null) {
                            onCollapse()
                        } else {
                            component.selectBrush(ink)
                        }
                    },
                )
            }

            Box(
                modifier = Modifier
                    .padding(horizontal = 2.dp)
                    .size(width = 1.dp, height = 24.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant)
            )

            DrawBrush.pluginPresets.forEach { plugin ->
                val isSelected = !component.isEraser &&
                    selectedBrush is DrawBrush.Plugin &&
                    selectedBrush.id == plugin.id
                BrushOptionChip(
                    icon = plugin.mode.pluginIcon(),
                    label = stringResource(plugin.mode.pluginLabelRes()),
                    selected = isSelected,
                    showCollapseChevron = isSelected && onCollapse != null,
                    onClick = {
                        if (isSelected && onCollapse != null) {
                            onCollapse()
                        } else if (selectedBrush is DrawBrush.Plugin && selectedBrush.id == plugin.id) {
                            // 选中已有同类型插件时不覆盖其已调参数
                            component.setEraser(false)
                        } else {
                            component.selectBrush(plugin)
                        }
                    },
                )
            }
        }

        if (component.drawPathMode.canChangeStrokeWidth || component.isEraser) {
            val range = if (component.isEraser) 2f..100f else capabilities.strokeWidthRange
            val sizeLabel = if (!component.isEraser && activePluginMode is DrawMode.Text) {
                stringResource(ResR.string.font_size)
            } else {
                stringResource(ResR.string.line_width)
            }
            CompactSliderRow(
                label = sizeLabel,
                valueText = "${component.strokeWidth.value.roundToInt()} pt",
            ) {
                EnhancedSlider(
                    value = component.strokeWidth.value.coerceIn(range.start, range.endInclusive),
                    onValueChange = { component.updateStrokeWidth(it.pt) },
                    valueRange = range,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        if (!component.isEraser && capabilities.supportsAlpha) {
            CompactSliderRow(
                label = stringResource(ResR.string.opacity),
                valueText = "${(component.alpha * 100f).roundToInt()}%",
            ) {
                EnhancedSlider(
                    value = component.alpha,
                    onValueChange = component::updateAlpha,
                    valueRange = 0.05f..1f,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        if (component.isEraser || capabilities.supportsSoftness) {
            CompactSliderRow(
                label = stringResource(ResR.string.brush_softness),
                valueText = "${component.brushSoftness.value.roundToInt()} pt",
            ) {
                EnhancedSlider(
                    value = component.brushSoftness.value,
                    onValueChange = { component.updateBrushSoftness(it.pt) },
                    valueRange = 0f..100f,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // 插件专属参数区：复用现有精细参数调节组件
        if (!component.isEraser && activePluginMode != null) {
            PrivacyBlurParamsSelector(
                value = activePluginMode,
                onValueChange = component::updatePluginMode,
            )
            PixelationParamsSelector(
                value = activePluginMode,
                onValueChange = component::updatePluginMode,
            )
            SpotHealParamsSelector(
                value = activePluginMode,
                onValueChange = component::updatePluginMode,
            )
            TextParamsSelector(
                value = activePluginMode,
                onValueChange = component::updatePluginMode,
            )
            ImageParamsSelector(
                value = activePluginMode,
                onValueChange = component::updatePluginMode,
                strokeWidth = component.strokeWidth,
            )
            CustomPathEffectParamsSelector(
                value = activePluginMode,
                onValueChange = component::updatePluginMode,
                addFiltersSheetComponent = component.addFiltersSheetComponent,
                filterTemplateCreationSheetComponent = component.filterTemplateCreationSheetComponent,
            )
        }

        Spacer(Modifier.height(2.dp))
    }
}

@Composable
private fun BrushOptionChip(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    showCollapseChevron: Boolean,
    onClick: () -> Unit,
) {
    EnhancedChip(
        selected = selected,
        onClick = onClick,
        selectedColor = MaterialTheme.colorScheme.primaryContainer,
        selectedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        unselectedColor = MaterialTheme.colorScheme.surfaceContainer,
        unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
            )
            if (showCollapseChevron) {
                Icon(
                    imageVector = Icons.Outlined.LineExpandMore,
                    contentDescription = null,
                    modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
                )
            }
        }
    }
}

@Composable
internal fun CompactSliderRow(
    label: String,
    valueText: String,
    slider: @Composable RowScope.() -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(92.dp),
        )
        Spacer(Modifier.width(8.dp))
        slider()
        Spacer(Modifier.width(8.dp))
        Text(
            text = valueText,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.widthIn(min = 46.dp),
        )
    }
}

private fun BrushType.icon(): ImageVector = when (this) {
    BrushType.Pencil -> Icons.Outlined.LineDraw
    BrushType.Pen -> Icons.Outlined.Pen
    BrushType.Brush -> Icons.Outlined.LineBrush
    BrushType.Marker -> Icons.Outlined.LineBorderColor
    BrushType.Eraser -> Icons.Outlined.LineDraw
}

private fun BrushType.labelRes(): Int = when (this) {
    BrushType.Pencil -> CoreR.string.draw_brush_pencil
    BrushType.Pen -> ResR.string.pen
    BrushType.Brush -> CoreR.string.draw_brush_soft_brush
    BrushType.Marker -> ResR.string.highlighter
    BrushType.Eraser -> CoreR.string.draw_eraser_mode
}

private fun DrawMode.pluginIcon(): ImageVector = when (this) {
    is DrawMode.Neon -> Icons.Outlined.NeonBrush
    is DrawMode.PathEffect.PrivacyBlur -> Icons.Outlined.LineBlurOn
    is DrawMode.PathEffect.Pixelation -> Icons.Outlined.LineAutoAwesomeMosaic
    is DrawMode.SpotHeal -> Icons.Outlined.LineHealing
    is DrawMode.Text -> Icons.Outlined.LineText
    is DrawMode.Image -> Icons.Outlined.LineImage
    is DrawMode.PathEffect.Custom -> Icons.Outlined.LineFilters
    else -> Icons.Outlined.Pen
}

private fun DrawMode.pluginLabelRes(): Int = when (this) {
    is DrawMode.Neon -> ResR.string.neon
    is DrawMode.PathEffect.PrivacyBlur -> ResR.string.privacy_blur
    is DrawMode.PathEffect.Pixelation -> ResR.string.pixelation
    is DrawMode.SpotHeal -> ResR.string.spot_heal
    is DrawMode.Text -> ResR.string.text
    is DrawMode.Image -> ResR.string.image
    is DrawMode.PathEffect.Custom -> ResR.string.filter
    else -> ResR.string.pen
}
