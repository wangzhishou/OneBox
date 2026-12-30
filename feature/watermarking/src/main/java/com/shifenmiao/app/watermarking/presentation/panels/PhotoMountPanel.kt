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

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.shifenmiao.app.watermarking.domain.model.PhotoMount
import com.shifenmiao.app.watermarking.domain.model.PhotoMountRatio
import com.shifenmiao.app.watermarking.domain.model.PhotoMountStyle
import com.shifenmiao.app.watermarking.domain.model.WatermarkFrame
import com.shifenmiao.app.watermarking.domain.model.watermarkCanvasLayout
import com.shifenmiao.app.watermarking.presentation.components.CuratedSampleImage
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRemove
import com.wanbaohe.core.ui.widget.editor.EditorPagedPanel
import com.wanbaohe.core.ui.widget.editor.EditorPanelTab
import com.wanbaohe.core.ui.widget.enhanced.EnhancedSlider
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.glass.tintedGlassCardColors
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.watermark.template.domain.WatermarkSampleBackdrop
import com.wanbaohe.watermark.template.render.WatermarkPaperGrain
import kotlin.math.roundToInt

private val mountOptionStyle = GlassStyle.Thin
private val selectedMountOptionStyle = GlassStyle.Dense

/**
 * 照片装裱非模态小面板：采用 [EditorPagedPanel] 分为「边框 / 纵横比」两页，
 * 顶部右侧收敛「移除边框」轻操作，大幅压缩纵向高度，实时调宽/换框不遮挡画布。
 */
@Composable
fun PhotoMountPanel(
    mount: PhotoMount?,
    onChange: (PhotoMount?, Boolean) -> Unit,
    onBeginWidthEdit: () -> Unit,
    onEndWidthEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val styleLabel = stringResource(R.string.watermark_photo_mount_short)
    val ratioLabel = stringResource(R.string.aspect_ratio)
    val tabs = remember(styleLabel, ratioLabel, mount != null) {
        if (mount != null) {
            listOf(
                EditorPanelTab(id = "style", label = styleLabel),
                EditorPanelTab(id = "ratio", label = ratioLabel),
            )
        } else {
            listOf(EditorPanelTab(id = "style", label = styleLabel))
        }
    }

    EditorPagedPanel(
        tabs = tabs,
        userScrollEnabled = false,
        modifier = modifier,
        trailingHeaderContent = if (mount != null) {
            {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(ShapeDefaults.small)
                        .glassBackground(
                            style = GlassStyle.Thin,
                            shape = ShapeDefaults.small,
                            color = colors.surfaceContainer,
                        )
                        .clickable { onChange(null, true) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineRemove,
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.watermark_mount_remove),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        } else null,
    ) { page ->
        when (page) {
            0 -> Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PhotoMountStyle.entries.forEach { style ->
                        val selected = mount?.style == style
                        GlassCard(
                            onClick = {
                                if (!selected) {
                                    onChange(
                                        PhotoMount(
                                            style = style,
                                            ratio = mount?.ratio ?: PhotoMountRatio.NATURAL,
                                        ),
                                        true,
                                    )
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .semantics { this.selected = selected },
                            colors = if (selected) {
                                tintedGlassCardColors(colors.primaryContainer)
                                    .copy(contentColor = colors.onPrimaryContainer)
                            } else null,
                            style = if (selected) selectedMountOptionStyle else mountOptionStyle,
                            borderWidth = 0.dp,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                PhotoMountThumbnail(PhotoMount(style), 44.dp)
                                Text(
                                    text = stringResource(style.titleRes()),
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
                if (mount != null) {
                    var dragging by remember { mutableStateOf(false) }
                    val widthRatio = mount.widthRatio.coerceIn(PhotoMount.MIN_WIDTH, PhotoMount.MAX_WIDTH)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(36.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.watermark_mount_width),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                        )
                        EnhancedSlider(
                            value = widthRatio,
                            valueRange = PhotoMount.MIN_WIDTH..PhotoMount.MAX_WIDTH,
                            onValueChange = { value ->
                                if (!dragging) {
                                    dragging = true
                                    onBeginWidthEdit()
                                }
                                onChange(mount.copy(widthRatio = value), false)
                            },
                            onValueChangeFinished = {
                                dragging = false
                                onEndWidthEdit()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 8.dp),
                        )
                        Text(
                            text = "${(widthRatio * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                            textAlign = TextAlign.End,
                            modifier = Modifier.widthIn(min = 36.dp),
                        )
                    }
                }
            }

            else -> if (mount != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PhotoMountRatio.entries.forEach { ratio ->
                        GlassFilterChip(
                            selected = mount.ratio == ratio,
                            onClick = { onChange(mount.copy(ratio = ratio), true) },
                            colors = FilterChipDefaults.filterChipColors(
                                labelColor = colors.onSurfaceVariant,
                                selectedLabelColor = colors.onPrimaryContainer,
                            ),
                            style = mountOptionStyle,
                            selectedSurfaceStyle = selectedMountOptionStyle,
                            glassContainerColor = colors.surfaceContainer,
                            glassSelectedContainerColor = colors.primaryContainer,
                            glassBorderWidth = 0.dp,
                            elevation = null,
                            label = {
                                Text(
                                    if (ratio == PhotoMountRatio.NATURAL) {
                                        stringResource(R.string.watermark_mount_natural_ratio)
                                    } else {
                                        "${ratio.width}:${ratio.height}"
                                    },
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun PhotoMountThumbnail(mount: PhotoMount, height: Dp) {
    val photoWidth = 400
    val photoHeight = 270
    val layout = watermarkCanvasLayout(photoWidth, photoHeight, WatermarkFrame.InPlace, mount)
    val sampleRes = when (mount.style) {
        PhotoMountStyle.GALLERY -> WatermarkSampleBackdrop.ARCHITECTURE.drawableRes
        PhotoMountStyle.DARKROOM -> WatermarkSampleBackdrop.STUDIO_STILL.drawableRes
        PhotoMountStyle.INSTANT -> WatermarkSampleBackdrop.GOLDEN_HOUR.drawableRes
    }
    BoxWithConstraints(Modifier.fillMaxWidth().height(height)) {
        val density = LocalDensity.current
        val scale = with(density) {
            minOf(maxWidth.toPx() * 0.88f / layout.width, maxHeight.toPx() * 0.90f / layout.height)
        }
        Box(
            Modifier
                .align(Alignment.Center)
                .size(
                    with(density) { (layout.width * scale).toDp() },
                    with(density) { (layout.height * scale).toDp() },
                )
                .dropShadow(RectangleShape) {
                    radius = 8.dp.toPx()
                    offset = Offset(0f, 3.dp.toPx())
                    color = Color.Black
                    alpha = 0.16f
                }
                .drawBehind {
                    drawRect(Color(mount.style.color))
                    drawIntoCanvas { canvas ->
                        WatermarkPaperGrain.draw(
                            canvas = canvas.nativeCanvas,
                            left = 0f,
                            top = 0f,
                            right = size.width,
                            bottom = size.height,
                            isDarkSurface = mount.style == PhotoMountStyle.DARKROOM,
                        )
                    }
                    mount.style.keylineColor?.let { color ->
                        val line = (layout.keylineWidth * scale).coerceAtLeast(0.5f)
                        drawRect(
                            Color(color),
                            Offset(layout.contentLeft * scale - line, layout.contentTop * scale - line),
                            Size(photoWidth * scale + 2 * line, photoHeight * scale + 2 * line),
                        )
                    }
                },
        ) {
            CuratedSampleImage(
                drawableRes = sampleRes,
                targetHeight = height,
                modifier = Modifier
                    .align(AbsoluteAlignment.TopLeft)
                    .absoluteOffset {
                        IntOffset(
                            (layout.contentLeft * scale).roundToInt(),
                            (layout.contentTop * scale).roundToInt(),
                        )
                    }
                    .size(
                        with(density) { (photoWidth * scale).toDp() },
                        with(density) { (photoHeight * scale).toDp() },
                    ),
            )
        }
    }
}

private fun PhotoMountStyle.titleRes(): Int = when (this) {
    PhotoMountStyle.GALLERY -> R.string.watermark_mount_gallery
    PhotoMountStyle.DARKROOM -> R.string.watermark_mount_darkroom
    PhotoMountStyle.INSTANT -> R.string.watermark_mount_instant
}
