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

package com.wanbaohe.core.ui.widget.modifier

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wanbaohe.core.ui.theme.blend
import kotlin.math.ceil


fun Modifier.transparencyChecker(
    colorScheme: ColorScheme? = null,
    checkerWidth: Dp = 10.dp,
    checkerHeight: Dp = 10.dp,
) = this.composed {
    val scheme = colorScheme ?: MaterialTheme.colorScheme

    Modifier.drawWithCache {
        val width = this.size.width
        val height = this.size.height

        val checkerWidthPx = checkerWidth.toPx().coerceAtLeast(1f)
        val checkerHeightPx = checkerHeight.toPx().coerceAtLeast(1f)

        val horizontalSteps = ceil(width / checkerWidthPx).toInt()
        val verticalSteps = ceil(height / checkerHeightPx).toInt()

        val grayTileColor = scheme.surfaceColorAtElevation(20.dp)
        val lightTileColor = scheme.surface
        val baseColor = grayTileColor.blend(lightTileColor, 0.5f)

        onDrawBehind {
            drawRect(baseColor)
            for (y in 0 until verticalSteps) {
                val top = y * checkerHeightPx
                val tileHeight = minOf(checkerHeightPx, height - top)
                if (tileHeight <= 0f) continue
                for (x in 0 until horizontalSteps) {
                    val left = x * checkerWidthPx
                    val tileWidth = minOf(checkerWidthPx, width - left)
                    if (tileWidth <= 0f) continue
                    val isGrayTile = ((x + y) % 2 == 1)
                    drawRect(
                        color = if (isGrayTile) grayTileColor else lightTileColor,
                        topLeft = Offset(left, top),
                        size = Size(tileWidth, tileHeight),
                    )
                }
            }
        }
    }
}