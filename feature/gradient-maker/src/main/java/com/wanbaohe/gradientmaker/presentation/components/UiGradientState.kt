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

package com.wanbaohe.gradientmaker.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpSize
import com.wanbaohe.gradientmaker.domain.GradientState
import com.wanbaohe.gradientmaker.domain.GradientType
import com.wanbaohe.gradientmaker.domain.MeshGradientState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

@Composable
fun rememberGradientState(
    size: DpSize = DpSize.Zero
): UiGradientState {
    val density = LocalDensity.current
    return remember {
        val sizePx = if (size == DpSize.Zero) {
            Size.Zero
        } else {
            with(density) {
                Size(size.width.toPx(), size.height.toPx())
            }
        }
        UiGradientState(sizePx)
    }
}

class UiGradientState(
    size: Size = Size.Zero
) : GradientState<ShaderBrush, Size, Color, TileMode, Offset> {

    override var size by mutableStateOf(size)

    override val brush: ShaderBrush?
        get() = getBrush(size)

    override fun getBrush(size: Size): ShaderBrush? = buildGradientBrush(
        size = size,
        gradientType = gradientType,
        stops = colorStops,
        tileMode = tileMode,
        angle = linearGradientAngle,
        center = centerFriction,
        radius = radiusFriction,
    )

    override var gradientType: GradientType by mutableStateOf(GradientType.Linear)

    override val colorStops = mutableStateListOf<Pair<Float, Color>>()

    override var tileMode by mutableStateOf(TileMode.Clamp)

    override var linearGradientAngle by mutableFloatStateOf(45f)

    override var centerFriction by mutableStateOf(Offset(.5f, .5f))

    override var radiusFriction by mutableFloatStateOf(.5f)
}

class UiMeshGradientState : MeshGradientState<Color, Offset> {

    override val points = mutableStateListOf<List<Pair<Offset, Color>>>().apply {
        addAll(generateMesh(size = 3, palette = MeshGradientPresets.first().colors))
    }

    val gridSize: Int
        get() = points.firstOrNull()?.size ?: 0

    override var resolutionX: Int by mutableIntStateOf(16)

    override var resolutionY: Int by mutableIntStateOf(16)

    fun updatePointPosition(row: Int, col: Int, newOffset: Offset) {
        val currentRow = points.getOrNull(row) ?: return
        if (col !in currentRow.indices) return
        val clamped = Offset(newOffset.x.coerceIn(0f, 1f), newOffset.y.coerceIn(0f, 1f))
        points[row] = currentRow.mapIndexed { index, pair ->
            if (index == col) clamped to pair.second else pair
        }
    }

    fun updatePointColor(row: Int, col: Int, newColor: Color) {
        val currentRow = points.getOrNull(row) ?: return
        if (col !in currentRow.indices) return
        points[row] = currentRow.mapIndexed { index, pair ->
            if (index == col) pair.first to newColor else pair
        }
    }

    fun resetPositions() {
        val rows = points.size
        if (rows < 2) return
        for (y in 0 until rows) {
            val cols = points[y].size
            if (cols < 2) continue
            points[y] = points[y].mapIndexed { x, (_, color) ->
                Offset(x / (cols - 1f), y / (rows - 1f)) to color
            }
        }
    }

    fun randomizePositions() {
        val rows = points.size
        if (rows < 2) return
        for (y in 0 until rows) {
            val cols = points[y].size
            if (cols < 2) continue
            points[y] = points[y].mapIndexed { x, (_, color) ->
                val baseX = x / (cols - 1f)
                val baseY = y / (rows - 1f)
                val isBorderX = x == 0 || x == cols - 1
                val isBorderY = y == 0 || y == rows - 1
                val jitterX = if (isBorderX) 0f else (Random.nextFloat() - 0.5f) * (0.6f / (cols - 1f))
                val jitterY = if (isBorderY) 0f else (Random.nextFloat() - 0.5f) * (0.6f / (rows - 1f))
                Offset(
                    x = (baseX + jitterX).coerceIn(0.05f, 0.95f),
                    y = (baseY + jitterY).coerceIn(0.05f, 0.95f),
                ) to color
            }
        }
    }
}

fun generateMesh(
    size: Int,
    palette: List<Color>? = null,
): List<List<Pair<Offset, Color>>> {
    val safeSize = size.coerceIn(2, 6)
    return List(safeSize) { y ->
        List(safeSize) { x ->
            val idx = y * safeSize + x
            val color = if (!palette.isNullOrEmpty()) {
                palette[idx % palette.size]
            } else {
                randomHarmoniousColor()
            }
            Offset(x / (safeSize - 1f), y / (safeSize - 1f)) to color
        }
    }
}

internal fun linearGradientEndpoints(size: Size, angle: Float): Pair<Offset, Offset> {
    val angleRad = angle / 180f * PI
    val x = cos(angleRad).toFloat()
    val y = sin(angleRad).toFloat()
    val radiusValue = sqrt(size.width.pow(2) + size.height.pow(2)) / 2f
    val offset = size.center + Offset(x * radiusValue, y * radiusValue)
    val exactOffset = Offset(
        x = min(offset.x.coerceAtLeast(0f), size.width),
        y = size.height - min(offset.y.coerceAtLeast(0f), size.height)
    )
    return (Offset(size.width, size.height) - exactOffset) to exactOffset
}

internal fun buildGradientBrush(
    size: Size,
    gradientType: GradientType,
    stops: List<Pair<Float, Color>>,
    tileMode: TileMode,
    angle: Float,
    center: Offset,
    radius: Float,
): ShaderBrush? {
    if (stops.isEmpty()) return null

    val sortedStops = stops.sortedBy { it.first }.let { pairs ->
        if (gradientType != GradientType.Sweep) {
            pairs.distinctBy { it.first }
        } else pairs
    }.let {
        if (it.size == 1) {
            listOf(it.first(), it.first())
        } else it
    }.toTypedArray()

    return runCatching {
        when (gradientType) {
            GradientType.Linear -> {
                val (startOffset, endOffset) = linearGradientEndpoints(size, angle)
                Brush.linearGradient(
                    colorStops = sortedStops,
                    start = startOffset,
                    end = endOffset,
                    tileMode = tileMode
                )
            }

            GradientType.Radial -> Brush.radialGradient(
                colorStops = sortedStops,
                center = Offset(
                    x = size.width * center.x,
                    y = size.height * center.y
                ),
                radius = ((size.width.coerceAtLeast(size.height)) / 2 * radius)
                    .coerceAtLeast(0.01f),
                tileMode = tileMode
            )

            GradientType.Sweep -> Brush.sweepGradient(
                colorStops = sortedStops,
                center = Offset(
                    x = size.width * center.x,
                    y = size.height * center.y
                )
            )
        } as ShaderBrush
    }.getOrNull()
}

internal fun randomHarmoniousColor(): Color {
    val hue = Random.nextFloat() * 360f
    val saturation = 0.55f + Random.nextFloat() * 0.35f
    val lightness = 0.45f + Random.nextFloat() * 0.3f
    return Color.hsl(hue = hue, saturation = saturation, lightness = lightness)
}
