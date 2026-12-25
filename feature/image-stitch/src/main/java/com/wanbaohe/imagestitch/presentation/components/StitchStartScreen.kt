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

package com.wanbaohe.imagestitch.presentation.components

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.icons.Check
import com.t8rin.imagetoolbox.core.resources.icons.AddPhotoAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGridOn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMagic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTableRows
import com.t8rin.imagetoolbox.core.resources.icons.line.LineViewColumn
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.tintedGlassCardColors
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxPillButton
import com.wanbaohe.imagestitch.R as StitchR
import com.wanbaohe.imagestitch.domain.StitchMode
import com.wanbaohe.imagestitch.presentation.audio.StitchSoundCue
import com.wanbaohe.imagestitch.presentation.audio.StitchStageSound

internal enum class StitchStartPreset(
    @StringRes val titleRes: Int,
    @StringRes val descRes: Int,
    val icon: ImageVector,
    val mode: StitchMode,
    val autoDedup: Boolean,
) {
    LONG_SCREENSHOT(
        titleRes = StitchR.string.stitch_preset_dedup,
        descRes = StitchR.string.stitch_preset_dedup_desc,
        icon = CoreIcons.Outlined.LineMagic,
        mode = StitchMode.Vertical,
        autoDedup = true,
    ),
    VERTICAL(
        titleRes = StitchR.string.stitch_preset_vertical,
        descRes = StitchR.string.stitch_preset_vertical_desc,
        icon = CoreIcons.Outlined.LineTableRows,
        mode = StitchMode.Vertical,
        autoDedup = false,
    ),
    HORIZONTAL(
        titleRes = StitchR.string.stitch_preset_horizontal,
        descRes = StitchR.string.stitch_preset_horizontal_desc,
        icon = CoreIcons.Outlined.LineViewColumn,
        mode = StitchMode.Horizontal,
        autoDedup = false,
    ),
    GRID(
        titleRes = StitchR.string.stitch_preset_grid,
        descRes = StitchR.string.stitch_preset_grid_desc,
        icon = CoreIcons.Outlined.LineGridOn,
        mode = StitchMode.Grid.Vertical(2),
        autoDedup = false,
    ),
}

@Composable
internal fun StitchStartScreen(
    selectedPreset: StitchStartPreset,
    onSelect: (StitchStartPreset) -> Unit,
    onStart: (StitchStartPreset) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding(),
    ) {
        val isLandscape = maxWidth > maxHeight
        if (isLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(0.85f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(StitchR.string.stitch_start_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(StitchR.string.stitch_start_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    StitchHeroSketch(
                        preset = selectedPreset,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .heightIn(min = 96.dp, max = 170.dp),
                    )
                    StitchStartButton(
                        onClick = { onStart(selectedPreset) },
                        modifier = Modifier.align(Alignment.Start),
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1.15f)
                        .verticalScroll(rememberScrollState()),
                ) {
                    PresetGrid(
                        selectedPreset = selectedPreset,
                        onSelect = onSelect,
                        compact = true,
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                Text(
                    text = stringResource(StitchR.string.stitch_start_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(StitchR.string.stitch_start_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(12.dp))
                StitchHeroSketch(
                    preset = selectedPreset,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 108.dp, max = 168.dp),
                )
                Spacer(Modifier.height(14.dp))
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                    ) {
                        PresetGrid(
                            selectedPreset = selectedPreset,
                            onSelect = onSelect,
                            compact = false,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    StitchStartButton(
                        onClick = { onStart(selectedPreset) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun StitchStartButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    SoundEffectOnInteraction(enabled = false) {
        OneBoxPillButton(
            text = stringResource(StitchR.string.stitch_start_pick_photos),
            onClick = {
                StitchStageSound.play(StitchSoundCue.SEAM_TICK)
                onClick()
            },
            modifier = modifier
                .heightIn(min = 48.dp)
                .testTag("stitch_start_pick_button"),
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            textStyle = MaterialTheme.typography.titleSmall,
            leadingIcon = {
                Icon(
                    imageVector = CoreIcons.Outlined.AddPhotoAlt,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
            },
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 24.dp, vertical = 12.dp),
            glassStyle = GlassStyle.Regular,
        )
    }
}

@Composable
private fun PresetGrid(
    selectedPreset: StitchStartPreset,
    onSelect: (StitchStartPreset) -> Unit,
    compact: Boolean,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth < 320.dp) 1 else 2
        val width = with(androidx.compose.ui.platform.LocalDensity.current) {
            ((maxWidth.roundToPx() - 12.dp.roundToPx() * (columns - 1)) / columns).toDp()
        }
        FlexBox(
            modifier = Modifier.fillMaxWidth(),
            config = {
                wrap(FlexWrap.Wrap)
                maxItemsInEachLine(columns)
                columnGap(12.dp)
                rowGap(10.dp)
            },
        ) {
            StitchStartPreset.entries.forEach { preset ->
                val selected = preset == selectedPreset
                SoundEffectOnInteraction(enabled = false) {
                    GlassCard(
                        onClick = {
                            onSelect(preset)
                            StitchStageSound.play(StitchSoundCue.PAPER_FLIP)
                        },
                        modifier = Modifier.width(width),
                        style = GlassStyle.Thin,
                        shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
                        colors = if (selected) {
                            tintedGlassCardColors(MaterialTheme.colorScheme.primaryContainer)
                        } else {
                            null
                        },
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(if (compact) 10.dp else 12.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(
                                    imageVector = preset.icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(if (compact) 20.dp else 24.dp),
                                    tint = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                                Spacer(Modifier.weight(1f))
                                if (selected) {
                                    Icon(
                                        imageVector = CoreIcons.Outlined.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = stringResource(preset.titleRes),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = stringResource(preset.descRes),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = if (compact) 2 else 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StitchHeroSketch(
    preset: StitchStartPreset,
    modifier: Modifier = Modifier,
) {
    val sky = MaterialTheme.colorScheme.primaryContainer
    val mountain = MaterialTheme.colorScheme.secondaryContainer
    val sun = MaterialTheme.colorScheme.tertiary
    val paperEdge = MaterialTheme.colorScheme.surface
    val accent = MaterialTheme.colorScheme.primary
    val onAccent = MaterialTheme.colorScheme.onPrimary

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val corner = CornerRadius(12.dp.toPx(), 12.dp.toPx())

            fun drawMiniPhoto(left: Float, top: Float, pw: Float, ph: Float) {
                drawRoundRect(color = Color(0x14000000), topLeft = Offset(left + 2.dp.toPx(), top + 4.dp.toPx()), size = Size(pw, ph), cornerRadius = corner)
                drawRoundRect(color = paperEdge, topLeft = Offset(left, top), size = Size(pw, ph), cornerRadius = corner)
                val pad = 4.dp.toPx()
                val ix = left + pad
                val iy = top + pad
                val iw = pw - pad * 2
                val ih = ph - pad * 2
                drawRoundRect(color = sky, topLeft = Offset(ix, iy), size = Size(iw, ih), cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()))
                val path = Path().apply {
                    moveTo(ix, iy + ih)
                    lineTo(ix + iw * 0.32f, iy + ih * 0.42f)
                    lineTo(ix + iw * 0.58f, iy + ih * 0.72f)
                    lineTo(ix + iw * 0.8f, iy + ih * 0.5f)
                    lineTo(ix + iw, iy + ih)
                    close()
                }
                drawPath(path, color = mountain)
                drawCircle(color = sun, radius = iw * 0.08f, center = Offset(ix + iw * 0.72f, iy + ih * 0.28f))
            }

            when (preset) {
                StitchStartPreset.LONG_SCREENSHOT -> {
                    val pw = minOf(w * 0.56f, 210.dp.toPx())
                    val ph = h * 0.44f
                    val x = (w - pw) / 2f
                    drawMiniPhoto(x - 12.dp.toPx(), h * 0.06f, pw, ph)
                    drawMiniPhoto(x + 12.dp.toPx(), h * 0.28f, pw, ph)
                    drawMiniPhoto(x, h * 0.50f, pw, ph)
                    val y = h * 0.50f + 2.dp.toPx()
                    drawLine(
                        color = accent,
                        start = Offset(x - 18.dp.toPx(), y),
                        end = Offset(x + pw + 18.dp.toPx(), y),
                        strokeWidth = 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx())),
                    )
                    drawCircle(color = onAccent, radius = 3.dp.toPx(), center = Offset(x + pw + 10.dp.toPx(), y))
                    drawCircle(color = accent, radius = 5.dp.toPx(), center = Offset(x + pw + 10.dp.toPx(), y))
                }

                StitchStartPreset.VERTICAL -> {
                    val pw = minOf(w * 0.52f, 190.dp.toPx())
                    val ph = h * 0.26f
                    val x = (w - pw) / 2f
                    val gap = h * 0.045f
                    val top0 = h * 0.08f
                    for (i in 0..2) {
                        drawMiniPhoto(x, top0 + i * (ph + gap), pw, ph)
                    }
                    val fx = x - 16.dp.toPx()
                    val dots = 6
                    for (i in 0 until dots) {
                        val dy = top0 + (i + 0.5f) * (h * 0.8f / dots)
                        drawRoundRect(
                            color = accent,
                            topLeft = Offset(fx, dy - 3.dp.toPx()),
                            size = Size(5.dp.toPx(), 6.dp.toPx()),
                            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                        )
                    }
                }

                StitchStartPreset.HORIZONTAL -> {
                    val pw = minOf(w * 0.24f, 150.dp.toPx())
                    val ph = h * 0.76f
                    val gap = w * 0.035f
                    val totalW = pw * 3 + gap * 2
                    val startX = (w - totalW) / 2f
                    val top = (h - ph) / 2f
                    for (i in 0..2) {
                        drawMiniPhoto(startX + i * (pw + gap), top, pw, ph)
                    }
                }

                StitchStartPreset.GRID -> {
                    val tile = minOf(w * 0.24f, h * 0.40f)
                    val gap = 10.dp.toPx()
                    val totalW = tile * 2 + gap
                    val totalH = tile * 2 + gap
                    val startX = (w - totalW) / 2f
                    val startY = (h - totalH) / 2f
                    for (r in 0..1) {
                        for (c in 0..1) {
                            drawMiniPhoto(startX + c * (tile + gap), startY + r * (tile + gap), tile, tile)
                        }
                    }
                }
            }
        }
    }
}
