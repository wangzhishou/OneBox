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
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface

/** 色彩学中性灰（约 56% 明度），用于向基色混入生成 Tone（色调）阶梯 */
private val NeutralToneGray = Color(0xFF8E918F)

@Composable
internal fun ColorShading(
    selectedColor: Color,
    onSelectColor: (Color) -> Unit,
    onSaveToPalette: (List<Color>) -> Unit,
    sound: ColorStageSound
) {
    var shadingVariation by rememberSaveable { mutableIntStateOf(5) }
    val shadingColumns = remember(selectedColor, shadingVariation) {
        listOf(
            CoreR.string.tints to ColorSpaceConverter.mixColors(
                base = selectedColor,
                target = Color.White,
                variations = shadingVariation,
                maxPercent = 0.8f
            ),
            CoreR.string.tones to ColorSpaceConverter.mixColors(
                base = selectedColor,
                target = NeutralToneGray,
                variations = shadingVariation,
                maxPercent = 0.9f
            ),
            CoreR.string.shades to ColorSpaceConverter.mixColors(
                base = selectedColor,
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
                    colors = colors,
                    selectedColor = selectedColor,
                    onSelectColor = onSelectColor,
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
    colors: List<Color>,
    selectedColor: Color,
    onSelectColor: (Color) -> Unit,
    sound: ColorStageSound,
    modifier: Modifier = Modifier
) {
    var activeFraction by remember(title) { mutableFloatStateOf(0f) }
    var lastLocalColor by remember(title) { mutableStateOf<Color?>(null) }
    var currentBandColor by remember { mutableStateOf(colors.first()) }
    var isDragging by remember { mutableStateOf(false) }
    var frozenColors by remember { mutableStateOf(colors) }
    val displayColors = if (isDragging) frozenColors else colors
    val latestColors by rememberUpdatedState(displayColors)
    val brush = remember(displayColors) { Brush.horizontalGradient(displayColors) }

    LaunchedEffect(selectedColor, colors, isDragging) {
        if (!isDragging && lastLocalColor != selectedColor) {
            val fraction = closestColorFraction(selectedColor, colors)
            activeFraction = fraction
            currentBandColor = sampleBandColor(fraction, colors)
        }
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
                                val color = sampleBandColor(fraction, latestColors)
                                activeFraction = fraction
                                currentBandColor = color
                                lastLocalColor = color
                                onSelectColor(color)
                                sound.playColor(color)
                            }
                        }
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures(
                                onDragStart = {
                                    frozenColors = latestColors
                                    isDragging = true
                                },
                                onDragEnd = {
                                    isDragging = false
                                    sound.playColor(currentBandColor)
                                },
                                onDragCancel = { isDragging = false },
                                onHorizontalDrag = { change, _ ->
                                    change.consume()
                                    val fraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                    val color = sampleBandColor(fraction, latestColors)
                                    activeFraction = fraction
                                    currentBandColor = color
                                    lastLocalColor = color
                                    onSelectColor(color)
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
    if (colors.size <= 1) return colors.first()
    val scaled = clamped * (colors.size - 1)
    val leftIndex = scaled.toInt().coerceIn(0, colors.size - 2)
    val localFraction = scaled - leftIndex
    val left = colors[leftIndex]
    val right = colors[leftIndex + 1]
    return Color(
        red = left.red + (right.red - left.red) * localFraction,
        green = left.green + (right.green - left.green) * localFraction,
        blue = left.blue + (right.blue - left.blue) * localFraction,
        alpha = 1f
    )
}

private fun closestColorFraction(target: Color, colors: List<Color>): Float {
    if (colors.size <= 1) return 0f
    var bestIndex = 0
    var bestDistance = Float.MAX_VALUE
    colors.forEachIndexed { index, color ->
        val dr = target.red - color.red
        val dg = target.green - color.green
        val db = target.blue - color.blue
        val distance = dr * dr + dg * dg + db * db
        if (distance < bestDistance) {
            bestDistance = distance
            bestIndex = index
        }
    }
    return bestIndex.toFloat() / (colors.size - 1)
}
