/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2024 T8RIN (Malik Mukhametzyanov)
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file has been modified from the original ImageToolbox source.
 *
 * Origin: ImageToolbox derivative, modified
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.wanbaohe.colortools.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R as CoreR
import com.t8rin.imagetoolbox.core.resources.icons.Add
import com.wanbaohe.colortools.domain.ColorSpaceConverter
import com.wanbaohe.colortools.presentation.audio.ColorStageSound
import com.wanbaohe.core.ui.theme.blend
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface

/** 色彩学中性灰（约 56% 明度），用于向基色混入生成 Tone（色调）阶梯 */
private val NeutralToneGray = Color(0xFF8E918F)

private class ShadingEmissionTracker {
    var lastLocalArgb: Int? = null
}

private class ShadingAnchorHolder(var color: Color)

@Composable
internal fun ColorShading(
    selectedColor: Color,
    onSelectColor: (Color) -> Unit,
    onSaveToPalette: (List<Color>) -> Unit,
    sound: ColorStageSound
) {
    var shadingVariation by rememberSaveable { mutableIntStateOf(5) }
    var bandAnchorColor by remember { mutableStateOf(selectedColor) }
    val emissionTracker = remember { ShadingEmissionTracker() }

    LaunchedEffect(selectedColor) {
        val lastLocalArgb = emissionTracker.lastLocalArgb
        if (lastLocalArgb == null || selectedColor.toArgb() != lastLocalArgb) {
            bandAnchorColor = selectedColor
            emissionTracker.lastLocalArgb = null
        }
    }

    val onLocalColorChange: (Color) -> Unit = { color ->
        emissionTracker.lastLocalArgb = color.toArgb()
        onSelectColor(color)
    }

    // 只随外部锚点或数量变化重建；本带拖动/点按输出的 selectedColor 不参与色带重算。
    val shadingColumns = remember(bandAnchorColor, shadingVariation) {
        listOf(
            CoreR.string.tints to ColorSpaceConverter.mixColors(
                base = bandAnchorColor,
                target = Color.White,
                variations = shadingVariation,
                maxPercent = 0.8f
            ),
            CoreR.string.tones to ColorSpaceConverter.mixColors(
                base = bandAnchorColor,
                target = NeutralToneGray,
                variations = shadingVariation,
                maxPercent = 0.9f
            ),
            CoreR.string.shades to ColorSpaceConverter.mixColors(
                base = bandAnchorColor,
                target = Color.Black,
                variations = shadingVariation,
                maxPercent = 0.9f
            )
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            style = GlassStyle.Regular,
            borderWidth = 0.dp,
            shape = MaterialTheme.shapes.large
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VariationSlider(
                    value = shadingVariation,
                    onValueChange = { shadingVariation = it },
                    modifier = Modifier.weight(1f)
                )
                GlassIconButton(
                    onClick = { onSaveToPalette(shadingColumns.flatMap { it.second }) },
                    modifier = Modifier.size(40.dp),
                    style = GlassStyle.Medium,
                    glassBorderWidth = 0.dp
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(CoreR.string.image_palette_save_all),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        shadingColumns.forEach { (titleRes, colors) ->
            GlassSurface(
                modifier = Modifier.fillMaxWidth(),
                style = GlassStyle.Regular,
                borderWidth = 0.dp,
                shape = MaterialTheme.shapes.large
            ) {
                ShadingBand(
                    title = stringResource(titleRes),
                    anchorColor = bandAnchorColor,
                    colors = colors,
                    onLocalColorChange = onLocalColorChange,
                    sound = sound,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp)
                )
            }
        }
    }
}

@Composable
private fun ShadingBand(
    title: String,
    anchorColor: Color,
    colors: List<Color>,
    onLocalColorChange: (Color) -> Unit,
    sound: ColorStageSound,
    modifier: Modifier = Modifier
) {
    val initialFraction = remember(title) { closestColorFraction(anchorColor, colors) }
    var activeFraction by remember(title) { mutableFloatStateOf(initialFraction) }
    var currentBandColor by remember(title) {
        mutableStateOf(sampleBandColor(initialFraction, colors))
    }
    val anchorHolder = remember { ShadingAnchorHolder(anchorColor) }
    val latestColors by rememberUpdatedState(colors)
    val latestOnColorChange by rememberUpdatedState(onLocalColorChange)
    val brush = remember(colors) { Brush.horizontalGradient(colors) }

    LaunchedEffect(colors, anchorColor) {
        if (anchorHolder.color.toArgb() != anchorColor.toArgb()) {
            val fraction = closestColorFraction(anchorColor, colors)
            anchorHolder.color = anchorColor
            activeFraction = fraction
            currentBandColor = sampleBandColor(fraction, colors)
        } else {
            currentBandColor = sampleBandColor(activeFraction, colors)
        }
    }

    fun applyLocalFraction(rawFraction: Float) {
        val fraction = rawFraction.coerceIn(0f, 1f)
        val color = sampleBandColor(fraction, latestColors)
        activeFraction = fraction
        currentBandColor = color
        latestOnColorChange(color)
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = ColorSpaceConverter.formatHexWithAlpha(currentBandColor),
                style = MaterialTheme.typography.labelLarge,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SoundEffectOnInteraction(enabled = false) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(14.dp))
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                val fraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                applyLocalFraction(fraction)
                                sound.playColor(currentBandColor)
                            }
                        }
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures(
                                onDragEnd = { sound.playColor(currentBandColor) },
                                onHorizontalDrag = { change, _ ->
                                    change.consume()
                                    val fraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                    applyLocalFraction(fraction)
                                }
                            )
                        }
                ) {
                    drawRect(brush = brush)
                    val x = size.width * activeFraction
                    val center = Offset(x, size.height * 0.5f)
                    drawCircle(
                        color = Color.White,
                        radius = 10.dp.toPx(),
                        center = center
                    )
                    drawCircle(
                        color = Color.Black,
                        radius = 10.dp.toPx(),
                        center = center,
                        alpha = 0.65f,
                        style = Stroke(width = 2.dp.toPx())
                    )
                    drawCircle(
                        color = currentBandColor,
                        radius = 6.5.dp.toPx(),
                        center = center
                    )
                }
            }
        }

        Text(
            text = stringResource(CoreR.string.ui_color_stage_shade_hint),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun sampleBandColor(fraction: Float, colors: List<Color>): Color {
    val clamped = fraction.coerceIn(0f, 1f)
    if (colors.isEmpty()) return Color.Unspecified
    if (colors.size <= 1) return colors.first()
    val scaled = clamped * (colors.size - 1)
    val leftIndex = scaled.toInt().coerceIn(0, colors.size - 2)
    val localFraction = (scaled - leftIndex).coerceIn(0f, 1f)
    return colors[leftIndex].blend(colors[leftIndex + 1], localFraction)
}

private fun closestColorFraction(target: Color, colors: List<Color>): Float {
    if (colors.size <= 1) return 0f
    var bestFraction = 0f
    var bestDistance = Float.MAX_VALUE
    for (index in 0 until colors.size - 1) {
        val start = colors[index]
        val end = colors[index + 1]
        val dr = end.red - start.red
        val dg = end.green - start.green
        val db = end.blue - start.blue
        val lengthSquared = dr * dr + dg * dg + db * db
        val projection = if (lengthSquared > 1e-10f) {
            val tr = target.red - start.red
            val tg = target.green - start.green
            val tb = target.blue - start.blue
            ((tr * dr + tg * dg + tb * db) / lengthSquared).coerceIn(0f, 1f)
        } else {
            0f
        }
        val er = target.red - (start.red + dr * projection)
        val eg = target.green - (start.green + dg * projection)
        val eb = target.blue - (start.blue + db * projection)
        val distance = er * er + eg * eg + eb * eb
        if (distance < bestDistance) {
            bestDistance = distance
            bestFraction = (index + projection) / (colors.size - 1)
        }
    }
    return bestFraction.coerceIn(0f, 1f)
}
