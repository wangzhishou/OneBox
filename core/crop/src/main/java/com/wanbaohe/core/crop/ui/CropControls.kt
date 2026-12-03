/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package com.wanbaohe.core.crop.ui


import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.wanbaohe.core.ui.widget.enhanced.EnhancedSlider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.core.R as SharedR
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.AddPhotoAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCategory
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCrop
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFlip
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGridOn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRotate90
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRotateLeft
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRotateRight
import com.t8rin.imagetoolbox.core.resources.icons.FreeArrow
import com.wanbaohe.core.crop.model.CropAspectPreset
import com.wanbaohe.core.crop.model.CropCapabilities
import com.wanbaohe.core.crop.model.CropMaskSpec
import com.wanbaohe.core.ui.utils.content_pickers.rememberImagePicker
import com.wanbaohe.core.ui.widget.editor.GlassEditorBottomChrome
import com.wanbaohe.core.ui.widget.editor.GlassEditorTab
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImageSearch

private const val TAB_RATIO = "ratio"
private const val TAB_ROTATE = "rotate"
private const val TAB_MASK = "mask"
private const val TAB_FREE_CORNERS = "free_corners"

data class CropEditorExtraTab(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val content: @Composable () -> Unit,
)

@Composable
internal fun CropBottomControls(
    state: CropEditorState,
    capabilities: CropCapabilities,
    extraTabs: List<CropEditorExtraTab>,
    trailingAction: @Composable () -> Unit,
) {
    var activeTab by rememberSaveable {
        mutableStateOf(if (capabilities.enableAspectRatio) TAB_RATIO else TAB_ROTATE)
    }
    var panelCollapsed by rememberSaveable { mutableStateOf(false) }
    val tabs = buildList {
        if (capabilities.enableAspectRatio) {
            add(GlassEditorTab(TAB_RATIO, stringResource(R.string.aspect_ratio), Icons.Outlined.LineCrop))
        }
        if (capabilities.enableRotateFlip) {
            add(GlassEditorTab(TAB_ROTATE, stringResource(R.string.rotation), Icons.Outlined.LineRotate90))
        }
        if (capabilities.enableMask) {
            add(GlassEditorTab(TAB_MASK, stringResource(R.string.crop_mask), Icons.Outlined.LineCategory))
        }
        if (capabilities.enableFreeCorners) {
            add(GlassEditorTab(TAB_FREE_CORNERS, stringResource(R.string.free_corners), Icons.Rounded.FreeArrow))
        }
        extraTabs.forEach { tab ->
            add(GlassEditorTab(tab.id, tab.label, tab.icon))
        }
    }
    GlassEditorBottomChrome(
        tabs = tabs,
        activeTabId = activeTab,
        onTabClick = { tab ->
            panelCollapsed = if (activeTab == tab) !panelCollapsed else false
            activeTab = tab
            if (capabilities.enableFreeCorners) {
                if (tab == TAB_FREE_CORNERS) state.setPerspective(true)
                else state.setPerspective(false)
            }
        },
        panelVisible = !panelCollapsed,
        trailingAction = trailingAction,
        maxPanelHeight = 144.dp,
        panelContent = { tab ->
            when (tab) {
                TAB_RATIO -> AspectRatioPanel(state, capabilities.aspectRatioPresets)
                TAB_ROTATE -> RotatePanel(state)
                TAB_MASK -> MaskPanel(state)
                TAB_FREE_CORNERS -> FreeCornersPanel(state)
                else -> extraTabs.firstOrNull { it.id == tab }?.content?.invoke()
            }
        },
    )
}

@Composable
private fun AspectRatioPanel(state: CropEditorState, presets: List<CropAspectPreset>) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(items = presets, key = { it.id }, contentType = { "aspect_preset" }) { preset ->
            val label = when {
                preset.id == "free" -> stringResource(R.string.free)
                preset.useSourceRatio -> stringResource(R.string.original)
                else -> preset.id
            }
            RatioButton(
                preset = preset,
                label = label,
                selected = state.aspectPresetId == preset.id,
                onClick = { state.setAspect(preset) },
            )
        }
    }
}

@Composable
private fun RatioButton(
    preset: CropAspectPreset,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
    else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .clip(ShapeDefaults.default)
            .then(
                if (selected) Modifier.glassBackground(shape = ShapeDefaults.default, color = MaterialTheme.colorScheme.primaryContainer)
                else Modifier.background(MaterialTheme.colorScheme.surfaceContainer)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        val ratio = preset.ratio ?: 4f / 3f
        Box(
            modifier = Modifier
                .size(width = (14.dp * ratio).coerceIn(14.dp, 30.dp), height = 14.dp)
                .drawBehind {
                    drawRect(
                        color = contentColor,
                        style = Stroke(
                            width = 1.dp.toPx(),
                            pathEffect = if (preset.id == "free") {
                                PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))
                            } else null,
                        ),
                    )
                },
        )
        Spacer(Modifier.height(3.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = contentColor, maxLines = 1)
    }
}

@Composable
private fun RotatePanel(state: CropEditorState) {
    Column {
        RotationDial(value = state.spec.freeRotation, onValueChange = state::setFreeRotation)
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 4.dp),
        ) {
            item(key = "left", contentType = "rotate_action") {
                CropPanelButton(Icons.Outlined.LineRotateLeft, stringResource(SharedR.string.unified_crop_rotate_left)) {
                    state.rotateBy(-1)
                }
            }
            item(key = "right", contentType = "rotate_action") {
                CropPanelButton(Icons.Outlined.LineRotateRight, stringResource(SharedR.string.unified_crop_rotate_right)) {
                    state.rotateBy(1)
                }
            }
            item(key = "horizontal", contentType = "rotate_action") {
                CropPanelButton(
                    Icons.Outlined.LineFlip,
                    stringResource(SharedR.string.unified_crop_flip_horizontal),
                    selected = state.spec.flipHorizontal,
                ) {
                    state.toggleFlip(horizontal = true)
                }
            }
            item(key = "vertical", contentType = "rotate_action") {
                CropPanelButton(
                    Icons.Outlined.LineFlip,
                    stringResource(SharedR.string.unified_crop_flip_vertical),
                    selected = state.spec.flipVertical,
                    iconModifier = Modifier.graphicsLayer { rotationZ = 90f },
                ) {
                    state.toggleFlip(horizontal = false)
                }
            }
        }
    }
}

@Composable
private fun RotationDial(value: Float, onValueChange: (Float) -> Unit) {
    val density = LocalDensity.current
    val pixelsPerDegree = with(density) { 7.dp.toPx() }
    val currentValue by rememberUpdatedState(value)
    val tickColor = MaterialTheme.colorScheme.onSurfaceVariant
    val pointerColor = MaterialTheme.colorScheme.onPrimaryContainer
    val labelPaint = remember(tickColor, density) {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            textSize = with(density) { 9.sp.toPx() }
            color = tickColor.toArgb()
            textAlign = android.graphics.Paint.Align.CENTER
        }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .pointerInput(pixelsPerDegree) {
                    detectHorizontalDragGestures { change, dragAmount ->
                        change.consume()
                        onValueChange((currentValue - dragAmount / pixelsPerDegree).coerceIn(-45f, 45f))
                    }
                },
        ) {
            val centerX = size.width / 2f
            val halfWindow = size.width / 2f / pixelsPerDegree
            val baseline = size.height - 3.dp.toPx()
            val firstTick = floor((value - halfWindow) / 5f).toInt() * 5
            val lastTick = ceil((value + halfWindow) / 5f).toInt() * 5
            for (degree in firstTick..lastTick step 5) {
                val x = centerX + (degree - value) * pixelsPerDegree
                val length = when {
                    degree % 30 == 0 -> 12.dp.toPx()
                    degree % 10 == 0 -> 9.dp.toPx()
                    else -> 6.dp.toPx()
                }
                drawLine(tickColor, Offset(x, baseline), Offset(x, baseline - length), 1.dp.toPx())
                if (degree % 30 == 0) {
                    drawContext.canvas.nativeCanvas.drawText("$degree°", x, baseline - length - 2.dp.toPx(), labelPaint)
                }
            }
            drawLine(pointerColor, Offset(centerX, baseline), Offset(centerX, baseline - 18.dp.toPx()), 2.dp.toPx())
        }
        Text(
            text = String.format(Locale.US, "%.1f°", if (value == 0f) 0f else value),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun MaskPanel(state: CropEditorState) {
    val picker = rememberImagePicker { uri: Uri ->
        state.setMask(CropMaskSpec.ImageMask(uri.toString()))
    }
    val masks = remember {
        buildList {
            add(CropMaskSpec.Rect)
            add(CropMaskSpec.RoundedRect())
            add(CropMaskSpec.CutCorner())
            CropShapeCatalog.ids.forEach { add(CropMaskSpec.PresetShape(it)) }
            add(CropMaskSpec.ImageMask(""))
        }
    }
    Column {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items(items = masks, key = ::maskKey, contentType = { "mask" }) { mask ->
                val selected = when (val current = state.spec.mask) {
                    is CropMaskSpec.RoundedRect -> mask is CropMaskSpec.RoundedRect
                    is CropMaskSpec.CutCorner -> mask is CropMaskSpec.CutCorner
                    is CropMaskSpec.PresetShape -> mask is CropMaskSpec.PresetShape && current.id == mask.id
                    is CropMaskSpec.ImageMask -> mask is CropMaskSpec.ImageMask
                    CropMaskSpec.Rect -> mask == CropMaskSpec.Rect
                }
                MaskButton(mask = mask, selected = selected) {
                    if (mask is CropMaskSpec.ImageMask) picker.pickImage() else state.setMask(mask)
                }
            }
        }
        val mask = state.spec.mask
        val radius = when (mask) {
            is CropMaskSpec.RoundedRect -> mask.radiusPercent
            is CropMaskSpec.CutCorner -> mask.radiusPercent
            else -> null
        }
        if (radius != null) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp)) {
                Text(stringResource(R.string.radius), style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.width(12.dp))
                EnhancedSlider(
                    value = radius.toFloat(),
                    onValueChange = { value ->
                        val percent = value.roundToInt()
                        state.setMask(
                            when (mask) {
                                is CropMaskSpec.RoundedRect -> mask.copy(radiusPercent = percent)
                                is CropMaskSpec.CutCorner -> mask.copy(radiusPercent = percent)
                                else -> mask
                            },
                        )
                    },
                    valueRange = 0f..50f,
                    modifier = Modifier.weight(1f).height(32.dp),
                )
            }
        }
    }
}

@Composable
private fun MaskButton(mask: CropMaskSpec, selected: Boolean, onClick: () -> Unit) {
    val shape = mask.composeShape() ?: ThemeCorners(4.dp)
    val contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
    else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .clip(ShapeDefaults.default)
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceContainer,
            )
            .clickable(onClick = onClick),
    ) {
        if (mask is CropMaskSpec.ImageMask) {
            Icon(
                imageVector = Icons.Rounded.AddPhotoAlt,
                contentDescription = stringResource(R.string.add_image),
                tint = contentColor,
                modifier = Modifier.size(24.dp),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .background(contentColor, shape),
            )
        }
    }
}

@Composable
private fun FreeCornersPanel(state: CropEditorState) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item(key = "bounds", contentType = "corner_option") {
            CropPanelButton(
                icon = Icons.Outlined.LineGridOn,
                label = stringResource(R.string.coerce_points_to_image_bounds),
                selected = state.coercePointsToImage,
            ) {
                state.coercePointsToImage = !state.coercePointsToImage
            }
        }
        item(key = "magnifier", contentType = "corner_option") {
            CropPanelButton(
                icon = Icons.Outlined.LineImageSearch,
                label = stringResource(R.string.magnifier),
                selected = state.magnifierEnabled,
            ) {
                state.magnifierEnabled = !state.magnifierEnabled
            }
        }
    }
}

@Composable
fun CropPanelButton(
    icon: ImageVector,
    label: String,
    selected: Boolean = false,
    iconModifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier
            .clip(ShapeDefaults.default)
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceContainer,
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Icon(icon, contentDescription = label, modifier = iconModifier.size(19.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

private fun maskKey(mask: CropMaskSpec): String = when (mask) {
    CropMaskSpec.Rect -> "rect"
    is CropMaskSpec.RoundedRect -> "rounded"
    is CropMaskSpec.CutCorner -> "cut"
    is CropMaskSpec.PresetShape -> mask.id
    is CropMaskSpec.ImageMask -> "image"
}
