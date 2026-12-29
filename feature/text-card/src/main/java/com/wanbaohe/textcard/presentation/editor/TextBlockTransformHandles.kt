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

package com.wanbaohe.textcard.presentation.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRotateRight
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.textcard.R
import com.wanbaohe.textcard.domain.model.TextBlock
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

@Composable
internal fun BoxScope.TextBlockTransformHandles(
    block: TextBlock,
    boxSize: IntSize,
    elementCoordinates: LayoutCoordinates?,
    canvasWidthPx: Float,
    canvasHeightPx: Float,
    onStart: () -> Unit,
    onChange: (TextBlock) -> Unit,
    onEnd: () -> Unit,
) {
    if (boxSize == IntSize.Zero) return
    val density = LocalDensity.current
    val inverseScale = 1f / block.scale.coerceAtLeast(0.01f)
    val counterRotation = -block.rotation
    val center = Offset(boxSize.width / 2f, boxSize.height / 2f)
    val visualBoxHeightDp = with(density) { (boxSize.height * block.scale).toDp() }
    val edgeHandleTouchHeight = (visualBoxHeightDp * 0.5f).coerceIn(14.dp, 48.dp)

    // 独立 matchParentSize 覆盖层 + 0x0 锚点，避免 48.dp 触控热区撑高父文本 Box
    Box(modifier = Modifier.matchParentSize()) {
        listOf(
            Alignment.TopStart,
            Alignment.TopEnd,
            Alignment.BottomStart,
            Alignment.BottomEnd
        ).forEach { alignment ->
            var startBlock by remember { mutableStateOf(block) }
            var centerRoot by remember { mutableStateOf(Offset.Zero) }
            var startDistance by remember { mutableStateOf(1f) }
            TextBlockTransformHandle(
                description = stringResource(R.string.textcard_scale_text),
                alignment = alignment,
                inverseScale = inverseScale,
                counterRotation = counterRotation,
                onStart = { root ->
                    startBlock = block
                    centerRoot = elementCoordinates?.localToRoot(center) ?: root
                    startDistance = (root - centerRoot).getDistance().coerceAtLeast(1f)
                    onStart()
                },
                onDrag = { root ->
                    val distance = (root - centerRoot).getDistance()
                    onChange(
                        startBlock.copy(
                            scale = (startBlock.scale * distance / startDistance)
                                .coerceIn(0.1f, 10f)
                        )
                    )
                },
                onEnd = onEnd
            ) {
                HandleSquare()
            }
        }

        var rotationStartBlock by remember { mutableStateOf(block) }
        var rotationCenterRoot by remember { mutableStateOf(Offset.Zero) }
        var startAngle by remember { mutableStateOf(0f) }
        // 旋转手柄下移至文字框底部正中，彻底消除与画布上方悬浮工具条的物理碰撞
        TextBlockTransformHandle(
            description = stringResource(R.string.textcard_rotate_text),
            alignment = Alignment.BottomCenter,
            offsetY = 20.dp * inverseScale,
            inverseScale = inverseScale,
            counterRotation = counterRotation,
            onStart = { root ->
                rotationStartBlock = block
                rotationCenterRoot = elementCoordinates?.localToRoot(center) ?: root
                startAngle = atan2(root.y - rotationCenterRoot.y, root.x - rotationCenterRoot.x)
                onStart()
            },
            onDrag = { root ->
                val angle = atan2(root.y - rotationCenterRoot.y, root.x - rotationCenterRoot.x)
                onChange(
                    rotationStartBlock.copy(
                        rotation = rotationStartBlock.rotation +
                            Math.toDegrees((angle - startAngle).toDouble()).toFloat()
                    )
                )
            },
            onEnd = onEnd
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(24.dp)
                    .dropShadow(CircleShape) {
                        radius = 6.dp.toPx()
                        offset = Offset(0f, 2.dp.toPx())
                        color = Color.Black
                        alpha = 0.16f
                    }
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .border(1.dp, MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.35f), CircleShape)
            ) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRotateRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(14.dp)
                )
            }
        }

        listOf(-1, 1).forEach { edge ->
            var startBlock by remember { mutableStateOf(block) }
            var startRoot by remember { mutableStateOf(Offset.Zero) }
            var startSize by remember { mutableStateOf(IntSize.Zero) }
            var axisRoot by remember { mutableStateOf(Offset(1f, 0f)) }
            TextBlockTransformHandle(
                description = stringResource(R.string.textcard_resize_text_width),
                alignment = if (edge < 0) Alignment.CenterStart else Alignment.CenterEnd,
                inverseScale = inverseScale,
                counterRotation = counterRotation,
                touchHeight = edgeHandleTouchHeight,
                onStart = { root ->
                    startBlock = block
                    startRoot = root
                    startSize = boxSize
                    axisRoot = elementCoordinates?.let {
                        it.localToRoot(Offset(1f, 0f)) - it.localToRoot(Offset.Zero)
                    } ?: Offset(1f, 0f)
                    onStart()
                },
                onDrag = { root ->
                    val drag = root - startRoot
                    val projected = (drag.x * axisRoot.x + drag.y * axisRoot.y) /
                        (axisRoot.x * axisRoot.x + axisRoot.y * axisRoot.y).coerceAtLeast(0.001f)
                    val startWidth = startSize.width.toFloat()
                    val newWidth = (startWidth + edge * projected)
                        .coerceIn(canvasWidthPx * 0.1f, canvasWidthPx)
                    val widthDelta = startWidth - newWidth
                    val shift = Offset(-edge * widthDelta / 2f, 0f)
                        .rotateBy(startBlock.rotation) * startBlock.scale
                    onChange(
                        startBlock.copy(
                            widthRatio = newWidth / canvasWidthPx,
                            widthManuallySet = true,
                            offsetX = startBlock.offsetX + (widthDelta / 2f + shift.x) / canvasWidthPx,
                            offsetY = startBlock.offsetY + shift.y / canvasHeightPx
                        )
                    )
                },
                onEnd = onEnd
            ) {
                HandleEdgeBar(maxHeight = (visualBoxHeightDp * 0.55f).coerceIn(8.dp, 18.dp))
            }
        }
    }
}

@Composable
private fun BoxScope.TextBlockTransformHandle(
    description: String,
    alignment: Alignment,
    inverseScale: Float,
    counterRotation: Float,
    offsetX: Dp = 0.dp,
    offsetY: Dp = 0.dp,
    touchWidth: Dp = 48.dp,
    touchHeight: Dp = 48.dp,
    onStart: (Offset) -> Unit,
    onDrag: (Offset) -> Unit,
    onEnd: () -> Unit,
    visual: @Composable BoxScope.() -> Unit,
) {
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val currentOnStart by rememberUpdatedState(onStart)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnEnd by rememberUpdatedState(onEnd)
    Box(
        modifier = Modifier
            .align(alignment)
            .offset(offsetX, offsetY)
            .layout { measurable, _ ->
                val placeable = measurable.measure(Constraints())
                layout(0, 0) {
                    placeable.place(-placeable.width / 2, -placeable.height / 2)
                }
            }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(width = touchWidth, height = touchHeight)
                .graphicsLayer {
                    scaleX = inverseScale
                    scaleY = inverseScale
                    rotationZ = counterRotation
                }
                .onGloballyPositioned { coordinates = it }
                .semantics { contentDescription = description }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (down.isConsumed) return@awaitEachGesture
                        val startRoot = coordinates?.localToRoot(down.position) ?: down.position
                        down.consume()
                        var dragging = false
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                if (event.changes.size > 1 || event.changes.any { it.isConsumed }) break
                                val change = event.changes.first()
                                val root = coordinates?.localToRoot(change.position) ?: change.position
                                if (!dragging &&
                                    (root - startRoot).getDistance() > viewConfiguration.touchSlop
                                ) {
                                    dragging = true
                                    currentOnStart(startRoot)
                                }
                                if (dragging && change.positionChange() != Offset.Zero) {
                                    currentOnDrag(root)
                                    change.consume()
                                }
                                if (!change.pressed) break
                            }
                        } finally {
                            if (dragging) currentOnEnd()
                        }
                    }
                },
            content = visual
        )
    }
}

@Composable
private fun HandleSquare() {
    Box(
        modifier = Modifier
            .size(10.dp)
            .dropShadow(CircleShape) {
                radius = 4.dp.toPx()
                offset = Offset(0f, 1.dp.toPx())
                color = Color.Black
                alpha = 0.18f
            }
            .clip(CircleShape)
            .background(Color.White, CircleShape)
            .border(1.5.dp, MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f), CircleShape)
    )
}

@Composable
private fun HandleEdgeBar(maxHeight: Dp) {
    val shape = ThemeCorners(3.dp)
    Box(
        modifier = Modifier
            .size(width = 4.5.dp, height = maxHeight.coerceAtMost(16.dp))
            .dropShadow(shape) {
                radius = 3.dp.toPx()
                color = Color.Black
                alpha = 0.14f
            }
            .clip(shape)
            .background(Color.White, shape)
            .border(1.dp, MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.65f), shape)
    )
}

internal fun Offset.rotateBy(degrees: Float): Offset {
    val radians = Math.toRadians(degrees.toDouble())
    return Offset(
        x = (x * cos(radians) - y * sin(radians)).toFloat(),
        y = (x * sin(radians) + y * cos(radians)).toFloat()
    )
}
