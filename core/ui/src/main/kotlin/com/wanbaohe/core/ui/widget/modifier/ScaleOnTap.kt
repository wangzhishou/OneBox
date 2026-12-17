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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.SuspendingPointerInputModifierNode
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Constraints
import com.wanbaohe.core.ui.utils.animation.springySpec
import com.wanbaohe.core.ui.widget.enhanced.longPress
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

fun Modifier.scaleOnTap(
    initial: Float = 1f,
    min: Float = 0.8f,
    max: Float = 1.3f,
    interactionSource: MutableInteractionSource? = null,
    onHold: () -> Unit = {},
    onRelease: (time: Long) -> Unit
): Modifier = this then ScaleOnTapElement(
    initial = initial,
    min = min,
    max = max,
    interactionSource = interactionSource,
    onHold = onHold,
    onRelease = onRelease,
)

private data class ScaleOnTapElement(
    val initial: Float,
    val min: Float,
    val max: Float,
    val interactionSource: MutableInteractionSource?,
    val onHold: () -> Unit,
    val onRelease: (time: Long) -> Unit,
) : ModifierNodeElement<ScaleOnTapNode>() {
    override fun create(): ScaleOnTapNode = ScaleOnTapNode(
        initial = initial,
        min = min,
        max = max,
        interactionSource = interactionSource,
        onHold = onHold,
        onRelease = onRelease,
    )

    override fun update(node: ScaleOnTapNode) {
        node.updateParams(
            initial = initial,
            min = min,
            max = max,
            interactionSource = interactionSource,
            onHold = onHold,
            onRelease = onRelease,
        )
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "scaleOnTap"
        properties["initial"] = initial
        properties["min"] = min
        properties["max"] = max
    }
}

private class ScaleOnTapNode(
    private var initial: Float,
    private var min: Float,
    private var max: Float,
    private var interactionSource: MutableInteractionSource?,
    private var onHold: () -> Unit,
    private var onRelease: (time: Long) -> Unit,
) : DelegatingNode(), LayoutModifierNode, CompositionLocalConsumerModifierNode {
    private val scale = Animatable(initial)
    private var scaleJob: Job? = null

    private fun animateScale(target: Float) {
        scaleJob?.cancel()
        scaleJob = coroutineScope.launch {
            scale.animateTo(target, animationSpec = springySpec())
        }
    }

    @Suppress("unused")
    private val pointerInputNode = delegate(
        SuspendingPointerInputModifierNode {
            detectTapGestures(
                onPress = { offset ->
                    val time = System.currentTimeMillis()
                    val haptics = currentValueOf(LocalHapticFeedback)
                    animateScale(max)
                    haptics.longPress()

                    val press = PressInteraction.Press(offset)
                    interactionSource?.emit(press)
                    onHold()

                    delay(200)
                    tryAwaitRelease()

                    onRelease(System.currentTimeMillis() - time)
                    haptics.longPress()
                    interactionSource?.emit(PressInteraction.Release(press))

                    animateScale(min)
                    delay(200)
                    animateScale(initial)
                }
            )
        }
    )

    fun updateParams(
        initial: Float,
        min: Float,
        max: Float,
        interactionSource: MutableInteractionSource?,
        onHold: () -> Unit,
        onRelease: (time: Long) -> Unit,
    ) {
        val initialChanged = this.initial != initial
        this.initial = initial
        this.min = min
        this.max = max
        this.interactionSource = interactionSource
        this.onHold = onHold
        this.onRelease = onRelease
        if (initialChanged && isAttached) {
            coroutineScope.launch { scale.snapTo(initial) }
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
