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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R as CoreR
import com.t8rin.imagetoolbox.core.resources.icons.Add
import com.t8rin.imagetoolbox.core.resources.icons.Analogous
import com.t8rin.imagetoolbox.core.resources.icons.AnalogousComplementary
import com.t8rin.imagetoolbox.core.resources.icons.Complementary
import com.t8rin.imagetoolbox.core.resources.icons.SplitComplementary
import com.t8rin.imagetoolbox.core.resources.icons.SquareHarmony
import com.t8rin.imagetoolbox.core.resources.icons.Tetradic
import com.t8rin.imagetoolbox.core.resources.icons.Triadic
import com.wanbaohe.colortools.domain.ColorSpaceConverter
import com.wanbaohe.colortools.domain.HarmonyType
import com.wanbaohe.colortools.presentation.audio.ColorStageSound
import com.wanbaohe.colortools.presentation.stage.ColorSolidGeometry
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.widget.controls.selection.DataSelector
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

@Composable
internal fun ColorHarmonies(
    selectedColor: Color,
    onSelectColor: (Color) -> Unit,
    onSaveToPalette: (List<Color>) -> Unit,
    sound: ColorStageSound
) {
    var selectedHarmony by rememberSaveable {
        mutableStateOf(HarmonyType.TRIADIC)
    }
    val harmonies = remember(selectedColor, selectedHarmony) {
        ColorSpaceConverter.applyHarmony(selectedColor, selectedHarmony)
    }
    // applyHarmony 的偏移首项恒为 0：点第 i 色后它成为新列表 Base(0)，且绝对色相角不变。
    // 按颜色匹配高亮索引，既跟随实际点中的颜色，也保持色轮上的原空间位置。
    val highlightedNodeIndex = remember(harmonies, selectedColor) {
        findHarmonyColorIndex(harmonies, selectedColor)
    }
    val seedRole = stringResource(CoreR.string.ui_color_stage_seed_role)
    val roleLabels = remember(selectedHarmony, seedRole) {
        buildList(selectedHarmony.hueOffsets.size) {
            add(seedRole)
            selectedHarmony.hueOffsets.drop(1).forEach { offset ->
                val degrees = offset.toInt()
                add(if (degrees >= 0) "+${degrees}°" else "${degrees}°")
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        DataSelector(
            value = selectedHarmony,
            onValueChange = { selectedHarmony = it },
            entries = HarmonyType.entries,
            title = null,
            titleIcon = null,
            itemContentText = { it.title() },
            itemContentIcon = { type, _ -> type.icon() },
            wrapItems = true,
            canExpand = false,
            behaveAsContainer = false,
            contentPadding = PaddingValues(0.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = selectedHarmony.title(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            GlassIconButton(
                onClick = { onSaveToPalette(harmonies) },
                modifier = Modifier.size(38.dp),
                style = GlassStyle.Regular,
                glassBorderWidth = 0.dp
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(CoreR.string.image_palette_save_all),
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            style = GlassStyle.Regular,
            borderWidth = 0.dp,
            shape = MaterialTheme.shapes.large
        ) {
            HarmonyWheel(
                harmonies = harmonies,
                selectedColor = selectedColor,
                activeNodeIndex = highlightedNodeIndex,
                onNodeClick = { index ->
                    sound.playHarmony(harmonies, clickedIndex = index)
                    onSelectColor(harmonies[index])
                },
                onNodeCopy = { index ->
                    Clipboard.copy(
                        text = ColorSpaceConverter.formatHexWithAlpha(harmonies[index]),
                        message = CoreR.string.color_copied
                    )
                },
                modifier = Modifier.fillMaxWidth()
            )
        }

        ColorSwatchGrid(
            colors = harmonies,
            roleLabels = roleLabels,
            onColorClick = { color, index ->
                sound.playHarmony(harmonies, clickedIndex = index)
                onSelectColor(color)
            },
            onCopyColor = { color ->
                Clipboard.copy(
                    text = ColorSpaceConverter.formatHexWithAlpha(color),
                    message = CoreR.string.color_copied
                )
            },
            playCustomSound = true,
            highlightedIndex = highlightedNodeIndex
        )
    }
}

private fun findHarmonyColorIndex(harmonies: List<Color>, target: Color): Int {
    val targetArgb = target.toArgb()
    val exactIndex = harmonies.indexOfFirst { it.toArgb() == targetArgb }
    if (exactIndex >= 0) return exactIndex
    if (harmonies.isEmpty()) return 0
    var bestIndex = 0
    var bestDistance = Float.MAX_VALUE
    harmonies.forEachIndexed { index, color ->
        val dr = color.red - target.red
        val dg = color.green - target.green
        val db = color.blue - target.blue
        val distance = dr * dr + dg * dg + db * db
        if (distance < bestDistance) {
            bestDistance = distance
            bestIndex = index
        }
    }
    return bestIndex
}

@Composable
private fun HarmonyWheel(
    harmonies: List<Color>,
    selectedColor: Color,
    activeNodeIndex: Int,
    onNodeClick: (Int) -> Unit,
    onNodeCopy: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val hues = remember(harmonies) {
        FloatArray(harmonies.size) { index ->
            FloatArray(3).also { android.graphics.Color.colorToHSV(harmonies[index].toArgb(), it) }[0]
        }
    }
    val hueRingColors = remember {
        List(72) { index -> Color(ColorSolidGeometry.hsvToArgb(index * 5f, 0.86f, 0.94f)) }
    }
    val chordPath = remember { Path() }
    val haptic = LocalHapticFeedback.current
    val wheelDescription = stringResource(CoreR.string.color_harmonies)
    val surfaceColor = MaterialTheme.colorScheme.surface
    val lineColor = MaterialTheme.colorScheme.onSurfaceVariant
    val chordColor = MaterialTheme.colorScheme.primary
    val spokeColor = MaterialTheme.colorScheme.secondary
    val activeColor = MaterialTheme.colorScheme.primary
    val touchRadiusPx = with(LocalDensity.current) { 36.dp.toPx() }

    SoundEffectOnInteraction(enabled = false) {
        Box(modifier = modifier) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(224.dp)
                    .semantics { contentDescription = wheelDescription }
                    .pointerInput(hues, touchRadiusPx) {
                        detectTapGestures(
                            onLongPress = { offset ->
                                findHarmonyNode(offset, size.width.toFloat(), size.height.toFloat(), hues, touchRadiusPx)?.let { index ->
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onNodeCopy(index)
                                }
                            },
                            onTap = { offset ->
                                findHarmonyNode(offset, size.width.toFloat(), size.height.toFloat(), hues, touchRadiusPx)?.let { index ->
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onNodeClick(index)
                                }
                            }
                        )
                    }
            ) {
                val center = Offset(size.width * 0.5f, size.height * 0.5f)
                val radius = min(size.width, size.height) * 0.36f
                val ringWidth = 12.dp.toPx()
                val arcTopLeft = Offset(center.x - radius, center.y - radius)
                val arcSize = Size(radius * 2f, radius * 2f)
                for (index in hueRingColors.indices) {
                    drawArc(
                        color = hueRingColors[index],
                        startAngle = index * 5f - 92.5f,
                        sweepAngle = 5.1f,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = ringWidth)
                    )
                }

                val points = hues.map { hue ->
                    val angle = (hue - 90f) * PI / 180.0
                    Offset(
                        x = (center.x + radius * cos(angle)).toFloat(),
                        y = (center.y + radius * sin(angle)).toFloat()
                    )
                }
                for (point in points) {
                    drawLine(
                        color = spokeColor,
                        start = center,
                        end = point,
                        strokeWidth = 1.dp.toPx(),
                        alpha = 0.16f
                    )
                }
                if (points.size > 1) {
                    chordPath.reset()
                    chordPath.moveTo(points.first().x, points.first().y)
                    for (i in 1 until points.size) chordPath.lineTo(points[i].x, points[i].y)
                    chordPath.close()
                    drawPath(
                        path = chordPath,
                        color = chordColor,
                        alpha = 0.46f,
                        style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                drawCircle(
                    color = surfaceColor,
                    radius = 19.dp.toPx(),
                    center = center
                )
                drawCircle(
                    color = selectedColor.copy(alpha = 1f),
                    radius = 15.dp.toPx(),
                    center = center
                )
                drawCircle(
                    color = lineColor,
                    radius = 15.dp.toPx(),
                    center = center,
                    alpha = 0.45f,
                    style = Stroke(width = 1.dp.toPx())
                )

                points.forEachIndexed { index, point ->
                    val isActive = index == activeNodeIndex
                    val nodeRadius = (if (isActive) 14.dp else 11.5.dp).toPx()
                    drawCircle(
                        color = harmonies[index],
                        radius = nodeRadius + 8.dp.toPx(),
                        center = point,
                        alpha = if (isActive) 0.28f else 0.16f
                    )
                    drawCircle(
                        color = surfaceColor,
                        radius = nodeRadius + 3.dp.toPx(),
                        center = point
                    )
                    drawCircle(
                        color = harmonies[index].copy(alpha = 1f),
                        radius = nodeRadius,
                        center = point
                    )
                    if (isActive) {
                        drawCircle(
                            color = activeColor,
                            radius = nodeRadius + 5.dp.toPx(),
                            center = point,
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }
                }
            }
        }
    }
}

private fun findHarmonyNode(
    offset: Offset,
    width: Float,
    height: Float,
    hues: FloatArray,
    touchRadiusPx: Float
): Int? {
    val centerX = width * 0.5f
    val centerY = height * 0.5f
    val radius = min(width, height) * 0.36f
    var bestIndex = -1
    var bestDistance = touchRadiusPx
    hues.forEachIndexed { index, hue ->
        val angle = (hue - 90f) * PI / 180.0
        val x = centerX + (radius * cos(angle)).toFloat()
        val y = centerY + (radius * sin(angle)).toFloat()
        val dx = offset.x - x
        val dy = offset.y - y
        val distance = sqrt(dx * dx + dy * dy)
        if (distance < bestDistance) {
            bestDistance = distance
            bestIndex = index
        }
    }
    return bestIndex.takeIf { it >= 0 }
}

@Composable
private fun HarmonyType.title(): String = when (this) {
    HarmonyType.COMPLEMENTARY -> stringResource(CoreR.string.harmony_complementary)
    HarmonyType.ANALOGOUS -> stringResource(CoreR.string.harmony_analogous)
    HarmonyType.TRIADIC -> stringResource(CoreR.string.harmony_triadic)
    HarmonyType.SPLIT_COMPLEMENTARY -> stringResource(CoreR.string.harmony_split_complementary)
    HarmonyType.TETRADIC -> stringResource(CoreR.string.harmony_tetradic)
    HarmonyType.SQUARE -> stringResource(CoreR.string.harmony_square)
    HarmonyType.ANALOGOUS_COMPLEMENTARY -> stringResource(CoreR.string.harmony_analogous_complementary)
}

private fun HarmonyType.icon(): androidx.compose.ui.graphics.vector.ImageVector = when (this) {
    HarmonyType.COMPLEMENTARY -> Icons.Filled.Complementary
    HarmonyType.ANALOGOUS -> Icons.Filled.Analogous
    HarmonyType.ANALOGOUS_COMPLEMENTARY -> Icons.Filled.AnalogousComplementary
    HarmonyType.TRIADIC -> Icons.Filled.Triadic
    HarmonyType.SPLIT_COMPLEMENTARY -> Icons.Filled.SplitComplementary
    HarmonyType.TETRADIC -> Icons.Filled.Tetradic
    HarmonyType.SQUARE -> Icons.Filled.SquareHarmony
}
