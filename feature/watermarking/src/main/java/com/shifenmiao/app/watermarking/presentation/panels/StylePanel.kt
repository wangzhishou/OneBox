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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shifenmiao.app.watermarking.domain.model.WatermarkContent
import com.shifenmiao.app.watermarking.domain.model.WatermarkElement
import com.shifenmiao.app.watermarking.domain.model.isTextBased
import com.shifenmiao.app.watermarking.presentation.components.FontStyleRow
import com.t8rin.imagetoolbox.core.domain.image.model.BlendingMode
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCheckCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore
import com.wanbaohe.core.ui.theme.toColor
import com.wanbaohe.core.ui.widget.color_picker.ColorSelectionRow
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.enhanced.EnhancedSlider
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import kotlin.math.roundToInt

/**
 * 样式小页（文本类水印）：单行紧凑字体选择 + 「文本颜色 / 背景色」胶囊切换共用一行横滚色板。
 */
@Composable
internal fun CompactWatermarkStylePage(
    selectedElement: WatermarkElement,
    onUpdateElement: (recordHistory: Boolean, transform: (WatermarkElement) -> WatermarkElement) -> Unit,
    modifier: Modifier = Modifier,
) {
    var colorTarget by rememberSaveable { mutableIntStateOf(0) }
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        FontStyleRow(
            font = selectedElement.style.font,
            onFontSelected = { font ->
                onUpdateElement(true) { it.copy(style = it.style.copy(font = font)) }
            },
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            CompactOptionPill(
                label = stringResource(R.string.text_color),
                selected = colorTarget == 0,
                onClick = { colorTarget = 0 },
            )
            CompactOptionPill(
                label = stringResource(R.string.background_color),
                selected = colorTarget == 1,
                onClick = { colorTarget = 1 },
            )
        }
        if (colorTarget == 0) {
            ColorSelectionRow(
                value = selectedElement.style.color.toColor(),
                onValueChange = { color ->
                    onUpdateElement(true) {
                        it.copy(style = it.style.copy(color = color.toArgb()))
                    }
                },
                allowAlpha = false,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            ColorSelectionRow(
                value = selectedElement.style.backgroundColor.toColor(),
                onValueChange = { color ->
                    onUpdateElement(true) {
                        it.copy(style = it.style.copy(backgroundColor = color.toArgb()))
                    }
                },
                allowAlpha = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/**
 * 布局小页（对齐图片创作 TextStylePanel LayoutPage）：
 * 顶部横向胶囊切换「大小 / 透明度 / 角度 / 平铺间距」，共用单根紧凑滑杆；
 * 底部单行承载「重复水印」切换胶囊与「叠加模式」紧凑下拉胶囊。
 */
@Composable
internal fun CompactWatermarkLayoutPage(
    selectedElement: WatermarkElement,
    onUpdateElement: (recordHistory: Boolean, transform: (WatermarkElement) -> WatermarkElement) -> Unit,
    onBeginCompoundEdit: () -> Unit,
    onEndCompoundEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isText = selectedElement.isTextBased()
    val imageContent = selectedElement.content as? WatermarkContent.Image
    val hasSizeMetric = isText || imageContent != null
    val hasSpacingMetric = selectedElement.layout.isRepeated
    var metricId by rememberSaveable(selectedElement.id) {
        mutableStateOf(if (hasSizeMetric) "size" else "alpha")
    }
    if (metricId == "spacing" && !hasSpacingMetric) metricId = "alpha"
    if (metricId == "size" && !hasSizeMetric) metricId = "alpha"

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        ) {
            if (hasSizeMetric) {
                CompactOptionPill(
                    label = stringResource(if (isText) R.string.font_size else R.string.watermark_logo_size),
                    selected = metricId == "size",
                    onClick = { metricId = "size" },
                )
            }
            CompactOptionPill(
                label = stringResource(R.string.paint_alpha),
                selected = metricId == "alpha",
                onClick = { metricId = "alpha" },
            )
            CompactOptionPill(
                label = stringResource(R.string.angle),
                selected = metricId == "angle",
                onClick = { metricId = "angle" },
            )
            if (hasSpacingMetric) {
                CompactOptionPill(
                    label = stringResource(R.string.watermark_repeat_spacing),
                    selected = metricId == "spacing",
                    onClick = { metricId = "spacing" },
                )
            }
        }

        when (metricId) {
            "size" -> if (isText) {
                CompactCompoundSlider(
                    value = selectedElement.style.sizeRatio.coerceIn(0.01f, 0.5f),
                    valueRange = 0.01f..0.5f,
                    valueText = "${(selectedElement.style.sizeRatio * 100).roundToInt()}%",
                    onBeginEdit = onBeginCompoundEdit,
                    onEndEdit = onEndCompoundEdit,
                    onValueChange = { value ->
                        onUpdateElement(false) { it.copy(style = it.style.copy(sizeRatio = value)) }
                    },
                )
            } else if (imageContent != null) {
                CompactCompoundSlider(
                    value = imageContent.size.coerceIn(0.01f, 1f),
                    valueRange = 0.01f..1f,
                    valueText = "${(imageContent.size * 100).roundToInt()}%",
                    onBeginEdit = onBeginCompoundEdit,
                    onEndEdit = onEndCompoundEdit,
                    onValueChange = { value ->
                        onUpdateElement(false) { it.copy(content = imageContent.copy(size = value)) }
                    },
                )
            }

            "angle" -> CompactCompoundSlider(
                value = selectedElement.transform.rotation.coerceIn(-180f, 180f),
                valueRange = -180f..180f,
                valueText = "${selectedElement.transform.rotation.roundToInt()}°",
                onBeginEdit = onBeginCompoundEdit,
                onEndEdit = onEndCompoundEdit,
                onValueChange = { value ->
                    onUpdateElement(false) { it.copy(transform = it.transform.copy(rotation = value)) }
                },
            )

            "spacing" -> CompactCompoundSlider(
                value = selectedElement.layout.repeatSpacing.coerceIn(1.1f, 4f),
                valueRange = 1.1f..4f,
                valueText = "${((selectedElement.layout.repeatSpacing * 10).roundToInt() / 10f)}x",
                onBeginEdit = onBeginCompoundEdit,
                onEndEdit = onEndCompoundEdit,
                onValueChange = { value ->
                    onUpdateElement(false) { it.copy(layout = it.layout.copy(repeatSpacing = value)) }
                },
            )

            else -> CompactCompoundSlider(
                value = selectedElement.transform.alpha.coerceIn(0f, 1f),
                valueRange = 0f..1f,
                valueText = "${(selectedElement.transform.alpha * 100).roundToInt()}%",
                onBeginEdit = onBeginCompoundEdit,
                onEndEdit = onEndCompoundEdit,
                onValueChange = { value ->
                    onUpdateElement(false) { it.copy(transform = it.transform.copy(alpha = value)) }
                },
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        ) {
            CompactOptionPill(
                label = stringResource(R.string.repeat_watermark),
                selected = selectedElement.layout.isRepeated,
                onClick = {
                    val next = !selectedElement.layout.isRepeated
                    onUpdateElement(true) { it.copy(layout = it.layout.copy(isRepeated = next)) }
                },
            )
            CompactOverlayModePill(
                value = selectedElement.overlayMode,
                onValueChange = { mode ->
                    onUpdateElement(true) { it.copy(overlayMode = mode) }
                },
            )
        }
    }
}

@Composable
private fun CompactCompoundSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueText: String,
    onBeginEdit: () -> Unit,
    onEndEdit: () -> Unit,
    onValueChange: (Float) -> Unit,
) {
    var dragging by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp),
    ) {
        EnhancedSlider(
            value = value,
            valueRange = valueRange,
            onValueChange = {
                if (!dragging) {
                    dragging = true
                    onBeginEdit()
                }
                onValueChange(it)
            },
            onValueChangeFinished = {
                dragging = false
                onEndEdit()
            },
            modifier = Modifier.weight(1f),
        )
        Text(
            text = valueText,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.widthIn(min = 44.dp),
        )
    }
}

@Composable
private fun CompactOptionPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .height(34.dp)
            .clip(ShapeDefaults.small)
            .glassBackground(
                style = if (selected) GlassStyle.Dense else GlassStyle.Thin,
                shape = ShapeDefaults.small,
                color = if (selected) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer
            else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

private val compactOverlayModes = listOf(
    BlendingMode.SrcOver,
    BlendingMode.Multiply,
    BlendingMode.Screen,
    BlendingMode.Overlay,
    BlendingMode.Softlight,
    BlendingMode.Hardlight,
    BlendingMode.Darken,
    BlendingMode.Lighten,
    BlendingMode.ColorDodge,
    BlendingMode.ColorBurn,
    BlendingMode.Difference,
    BlendingMode.Exclusion,
    BlendingMode.Plus,
    BlendingMode.Hue,
    BlendingMode.Saturation,
    BlendingMode.Color,
    BlendingMode.Luminosity,
)

@Composable
private fun CompactOverlayModePill(
    value: BlendingMode,
    onValueChange: (BlendingMode) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val modes = remember(value) {
        if (value in compactOverlayModes) compactOverlayModes else compactOverlayModes + value
    }
    Box {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .height(34.dp)
                .clip(ShapeDefaults.small)
                .glassBackground(
                    style = GlassStyle.Thin,
                    shape = ShapeDefaults.small,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                )
                .clickable { expanded = true }
                .padding(horizontal = 12.dp),
        ) {
            Text(
                text = "${stringResource(R.string.overlay_mode)}: ${compactBlendModeLabel(value)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Outlined.LineExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
            )
        }
        EnhancedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            modes.forEach { mode ->
                DropdownMenuItem(
                    text = { Text(compactBlendModeLabel(mode)) },
                    trailingIcon = if (mode == value) {
                        {
                            Icon(
                                imageVector = Icons.Outlined.LineCheckCircleOutline,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    } else null,
                    onClick = {
                        expanded = false
                        onValueChange(mode)
                    },
                )
            }
        }
    }
}

@Composable
private fun compactBlendModeLabel(mode: BlendingMode): String = when (mode) {
    BlendingMode.SrcOver -> stringResource(R.string.blend_mode_normal)
    BlendingMode.Multiply -> stringResource(R.string.blend_mode_multiply)
    BlendingMode.Screen -> stringResource(R.string.blend_mode_screen)
    BlendingMode.Overlay -> stringResource(R.string.blend_mode_overlay)
    BlendingMode.Softlight -> stringResource(R.string.blend_mode_soft_light)
    BlendingMode.Hardlight -> stringResource(R.string.blend_mode_hard_light)
    BlendingMode.ColorDodge -> stringResource(R.string.blend_mode_color_dodge)
    BlendingMode.ColorBurn -> stringResource(R.string.blend_mode_color_burn)
    BlendingMode.Darken -> stringResource(R.string.blend_mode_darken)
    BlendingMode.Lighten -> stringResource(R.string.blend_mode_lighten)
    BlendingMode.Difference -> stringResource(R.string.blend_mode_difference)
    BlendingMode.Exclusion -> stringResource(R.string.blend_mode_exclusion)
    BlendingMode.Plus -> stringResource(R.string.blend_mode_add)
    BlendingMode.Hue -> stringResource(R.string.blend_mode_hue)
    BlendingMode.Saturation -> stringResource(R.string.blend_mode_saturation)
    BlendingMode.Color -> stringResource(R.string.blend_mode_color)
    BlendingMode.Luminosity -> stringResource(R.string.blend_mode_luminosity)
    else -> mode.toString()
}
