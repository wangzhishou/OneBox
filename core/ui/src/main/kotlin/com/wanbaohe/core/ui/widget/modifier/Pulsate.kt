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

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Constraints
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

fun Modifier.pulsate(
    range: ClosedFloatingPointRange<Float> = 0.95f..1.05f,
    duration: Int = 1000,
    enabled: Boolean = true
): Modifier = if (!enabled) {
    this
} else {
    this then PulsateElement(range = range, duration = duration)
}

private data class PulsateElement(
    val range: ClosedFloatingPointRange<Float>,
    val duration: Int,
) : ModifierNodeElement<PulsateNode>() {
    override fun create(): PulsateNode = PulsateNode(range = range, duration = duration)

    override fun update(node: PulsateNode) {
        node.updateParams(range = range, duration = duration)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "pulsate"
        properties["range"] = range
        properties["duration"] = duration
    }
}

private class PulsateNode(
    private var range: ClosedFloatingPointRange<Float>,
    private var duration: Int,
) : Modifier.Node(), LayoutModifierNode {
    private val scale = Animatable(range.start)
    private var animationJob: Job? = null

    override fun onAttach() {
        startAnimation()
    }

    override fun onDetach() {
        animationJob?.cancel()
        animationJob = null
    }

    fun updateParams(range: ClosedFloatingPointRange<Float>, duration: Int) {
        if (this.range != range || this.duration != duration) {
            this.range = range
            this.duration = duration
            if (isAttached) {
                startAnimation()
            }
        }
    }

    private fun startAnimation() {
        animationJob?.cancel()
        animationJob = coroutineScope.launch {
            scale.snapTo(range.start)
            scale.animateTo(
                targetValue = range.endInclusive,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = duration),
                    repeatMode = RepeatMode.Reverse,
                ),
            )
        }
    }

    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints,
    ): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            placeable.placeWithLayer(0, 0) {
                val s = scale.value
                scaleX = s
                scaleY = s
            }
        }
    }
}
