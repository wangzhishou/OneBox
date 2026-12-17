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
 *
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.wanbaohe.core.ui.skeleton

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
fun Modifier.shimmerLoading(
    isActive: Boolean = true,
    isLightMode: Boolean = !isSystemInDarkTheme(),
    widthOfShadowBrush: Int = 500,
    durationMillis: Int = 1500
): Modifier {
    if (!isActive) return this
    val colorScheme = MaterialTheme.colorScheme
    val shimmerColors = remember(isLightMode, colorScheme) {
        getColors(isLightMode, colorScheme)
    }
    return this then ShimmerLoadingElement(
        colors = shimmerColors,
        widthOfShadowBrush = widthOfShadowBrush,
        durationMillis = durationMillis,
    )
}

private data class ShimmerLoadingElement(
    val colors: List<Color>,
    val widthOfShadowBrush: Int,
    val durationMillis: Int,
) : ModifierNodeElement<ShimmerLoadingNode>() {
    override fun create(): ShimmerLoadingNode = ShimmerLoadingNode(
        colors = colors,
        widthOfShadowBrush = widthOfShadowBrush,
        durationMillis = durationMillis,
    )

    override fun update(node: ShimmerLoadingNode) {
        node.updateParams(
            colors = colors,
            widthOfShadowBrush = widthOfShadowBrush,
            durationMillis = durationMillis,
        )
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "shimmerLoading"
        properties["widthOfShadowBrush"] = widthOfShadowBrush
        properties["durationMillis"] = durationMillis
    }
}

private class ShimmerLoadingNode(
    private var colors: List<Color>,
    private var widthOfShadowBrush: Int,
    private var durationMillis: Int,
) : Modifier.Node(), DrawModifierNode {
    private val offsetX = Animatable(0f)
    private var animationJob: Job? = null
    private var cachedBrush: Brush = buildBrush(colors, widthOfShadowBrush)

    override fun onAttach() {
        startAnimation()
    }

    override fun onDetach() {
        animationJob?.cancel()
        animationJob = null
    }

    fun updateParams(
        colors: List<Color>,
        widthOfShadowBrush: Int,
        durationMillis: Int,
    ) {
        val brushChanged = this.colors != colors || this.widthOfShadowBrush != widthOfShadowBrush
        val animChanged = this.widthOfShadowBrush != widthOfShadowBrush || this.durationMillis != durationMillis
        this.colors = colors
        this.widthOfShadowBrush = widthOfShadowBrush
        this.durationMillis = durationMillis
        if (brushChanged) {
            cachedBrush = buildBrush(colors, widthOfShadowBrush)
            invalidateDraw()
        }
        if (animChanged && isAttached) {
            startAnimation()
        }
    }

    private fun startAnimation() {
        animationJob?.cancel()
        animationJob = coroutineScope.launch {
            offsetX.snapTo(0f)
            offsetX.animateTo(
                targetValue = (durationMillis + widthOfShadowBrush).toFloat(),
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = durationMillis, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart,
                ),
            )
        }
    }

    override fun ContentDrawScope.draw() {
        val currentOffset = offsetX.value
        clipRect {
            translate(left = currentOffset) {
                drawRect(
                    brush = cachedBrush,
                    topLeft = Offset(x = -currentOffset, y = 0f),
                    size = size,
                )
            }
        }
        drawContent()
    }

    companion object {
        private fun buildBrush(colors: List<Color>, widthOfShadowBrush: Int): Brush =
            Brush.linearGradient(
                colors = colors,
                start = Offset(x = -widthOfShadowBrush.toFloat(), y = 0f),
                end = Offset.Zero,
            )
    }
}

private fun getColors(isLightMode: Boolean, colorScheme: ColorScheme): List<Color> {
    return if (isLightMode) {
        val color = colorScheme.surfaceContainerLow
        listOf(
            color.copy(0.4f),
            color.copy(1f),
            color.copy(0.4f)
        )
    } else {
        val color = colorScheme.surfaceContainer
        listOf(
            color.copy(0.0f),
            color.copy(0.3f),
            color.copy(0.5f),
            color.copy(0.3f),
            color.copy(0.0f),
        )
    }
}
