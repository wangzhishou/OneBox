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

package com.wanbaohe.core.ui.widget.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.shifenmiao.model.editor.LayerTransform
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRotateRight
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * One finger moves the selected layer. Explicit handles resize/rotate; multi-touch is never
 * consumed here, so the canvas can take over even in the middle of a layer drag.
 */
data class EditorLayerBoxLabels(
    val scale: String,
    val rotate: String,
    val resizeWidth: String,
    val delete: String,
)

@Composable
fun BoxWithConstraintsScope.EditorLayerBox(
    transform: LayerTransform,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onTransformEnd: (LayerTransform) -> Unit,
    labels: EditorLayerBoxLabels,
    modifier: Modifier = Modifier,
    onTransformStart: () -> Unit = {},
    onTransformChange: ((LayerTransform) -> Unit)? = null,
    onEditRequest: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    tapSelectable: Boolean = true,
    gesturesEnabled: Boolean = true,
    showHandles: Boolean = true,
    canvasScale: Float = 1f,
    rotationEnabled: Boolean = true,
    resizeConfig: BoxResizeConfig? = null,
    startAligned: Boolean = false,
    allowOutside: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    if (!transform.visible) return
    val canvasWidth = constraints.maxWidth.toFloat()
    val canvasHeight = constraints.maxHeight.toFloat()
    var localTransform by remember { mutableStateOf(transform) }
    var changing by remember { mutableStateOf(false) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    var elementCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentOnEdit by rememberUpdatedState(onEditRequest)
    val currentOnStart by rememberUpdatedState(onTransformStart)
    val currentOnChange by rememberUpdatedState(onTransformChange)
    val currentOnEnd by rememberUpdatedState(onTransformEnd)
    val canTransform = gesturesEnabled && isSelected && !transform.locked

    LaunchedEffect(transform) {
        if (!changing) localTransform = transform
    }
    val finish = {
        if (changing) {
            changing = false
            currentOnEnd(localTransform)
        }
    }
    val start = {
        changing = true
        currentOnStart()
    }
    val update: (LayerTransform) -> Unit = {
        localTransform = it
        currentOnChange?.invoke(it)
    }
    val moveBy: (Offset) -> Unit = { delta ->
        val canvasPan = (delta * localTransform.scale).rotateBy(localTransform.rotation)
        val nextCenterX = localTransform.centerX + canvasPan.x / canvasWidth
        val nextCenterY = localTransform.centerY + canvasPan.y / canvasHeight
        update(
            localTransform.copy(
                centerX = if (allowOutside) nextCenterX else nextCenterX.coerceIn(0f, 1f),
                centerY = if (allowOutside) nextCenterY else nextCenterY.coerceIn(0f, 1f)
            )
        )
    }

    Box(
        modifier = modifier
            .align(Alignment.Center)
            .onSizeChanged { boxSize = it }
            .onGloballyPositioned { elementCoordinates = it }
            .graphicsLayer {
                scaleX = localTransform.scale
                scaleY = localTransform.scale
                rotationZ = localTransform.rotation
                translationX = (localTransform.centerX - 0.5f) * canvasWidth +
                    if (startAligned) boxSize.width / 2f else 0f
                translationY = (localTransform.centerY - 0.5f) * canvasHeight
            }
            .pointerInput(canTransform, tapSelectable, gesturesEnabled, canvasWidth, canvasHeight) {
                if (!gesturesEnabled || transform.locked || (!canTransform && !tapSelectable)) {
                    return@pointerInput
                }
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (down.isConsumed) return@awaitEachGesture
                    var pan = Offset.Zero
                    var moved = false
                    var canceled = false
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.changes.size > 1 || event.changes.any { it.isConsumed }) {
                                canceled = true
                                break
                            }
                            val change = event.changes.first()
                            val delta = change.positionChange()
                            pan += delta
                            if (canTransform && !moved &&
                                pan.getDistance() * localTransform.scale * canvasScale >
                                viewConfiguration.touchSlop
                            ) {
                                moved = true
                                start()
                            }
                            if (moved && delta != Offset.Zero) {
                                moveBy(delta)
                                change.consume()
                            }
                            if (!change.pressed) {
                                if (moved) change.consume()
                                if (!moved && !canceled && tapSelectable &&
                                    pan.getDistance() * localTransform.scale * canvasScale <=
                                    viewConfiguration.touchSlop
                                ) {
                                    change.consume()
                                    if (isSelected) currentOnEdit?.invoke() else currentOnSelect()
                                }
                                break
                            }
                        }
                    } finally {
                        finish()
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier.graphicsLayer {
                scaleX = if (localTransform.flipHorizontal) -1f else 1f
                scaleY = if (localTransform.flipVertical) -1f else 1f
                alpha = localTransform.alpha
            },
            contentAlignment = Alignment.Center,
            content = content
        )
        val chromeScale = (localTransform.scale * canvasScale).coerceAtLeast(0.01f)
        val inverseScale = 1f / chromeScale
        // 标记外观不随图层变换:缩放由 inverseScale 抵消、旋转由 counterRotation 抵消,
        // 缩放/旋转选中区域时标记大小与朝向恒定。
        val counterRotation = -localTransform.rotation
        // 选框动效与图文卡片一致:就地编辑态不隐藏,弱化显示(alphaScale 0.4)
        AnimatedSelectionBorder(
            isVisible = isSelected,
            scale = chromeScale,
            modifier = Modifier.matchParentSize(),
            alphaScale = if (gesturesEnabled) 1f else 0.4f
        )
        if (canTransform && showHandles && boxSize != IntSize.Zero) {
            val density = LocalDensity.current
            val visualBoxHeightDp = with(density) { (boxSize.height * chromeScale).toDp() }
            val edgeHandleTouchHeight = (visualBoxHeightDp * 0.5f).coerceIn(14.dp, 48.dp)
            var startTransform by remember { mutableStateOf(localTransform) }
            var centerRoot by remember { mutableStateOf(Offset.Zero) }
            var startDistance by remember { mutableStateOf(1f) }
            var startAngle by remember { mutableStateOf(0f) }

            // 独立 matchParentSize 覆盖层 + 0x0 锚点，避免 48.dp 触控热区撑高父容器
            Box(modifier = Modifier.matchParentSize()) {
                // 四角等比缩放;左右可改框宽,上下及无框宽配置的边中点等比缩放。
                // 旋转与删除放在选框外,避免占用角手柄或遮挡正文。
                listOf(
                    Alignment.TopStart,
                    Alignment.TopEnd,
                    Alignment.BottomStart,
                    Alignment.BottomEnd,
                ).forEach { corner ->
                    LayerTransformHandle(
                        description = labels.scale,
                        alignment = corner,
                        inverseScale = inverseScale,
                        counterRotation = counterRotation,
                        onStart = { root ->
                            startTransform = localTransform
                            centerRoot = elementCoordinates?.localToRoot(
                                Offset(boxSize.width / 2f, boxSize.height / 2f)
                            ) ?: root
                            startDistance = (root - centerRoot).getDistance().coerceAtLeast(1f)
                            start()
                        },
                        onDrag = { root ->
                            update(
                                startTransform.copy(
                                    scale = (startTransform.scale *
                                        (root - centerRoot).getDistance() / startDistance)
                                        .coerceIn(0.1f, 10f)
                                )
                            )
                        },
                        onEnd = finish,
                        onLongPressDrag = moveBy
                    ) {
                        HandleBlock()
                    }
                }
                if (rotationEnabled) {
                    LayerTransformHandle(
                        description = labels.rotate,
                        alignment = Alignment.TopCenter,
                        offsetY = -(HANDLE_OUTSIDE_DP.dp * inverseScale),
                        inverseScale = inverseScale,
                        counterRotation = counterRotation,
                        onStart = { root ->
                            startTransform = localTransform
                            centerRoot = elementCoordinates?.localToRoot(
                                Offset(boxSize.width / 2f, boxSize.height / 2f)
                            ) ?: root
                            startAngle = atan2(root.y - centerRoot.y, root.x - centerRoot.x)
                            start()
                        },
                        onDrag = { root ->
                            val angle = atan2(root.y - centerRoot.y, root.x - centerRoot.x)
                            update(
                                startTransform.copy(
                                    rotation = startTransform.rotation +
                                        Math.toDegrees((angle - startAngle).toDouble()).toFloat()
                                )
                            )
                        },
                        onEnd = finish,
                        onLongPressDrag = moveBy
                    ) {
                        HandleIcon(Icons.Outlined.LineRotateRight)
                    }
                }
                listOf(
                    Alignment.TopCenter,
                    Alignment.BottomCenter,
                ).forEach { edge ->
                    LayerTransformHandle(
                        description = labels.scale,
                        alignment = edge,
                        inverseScale = inverseScale,
                        counterRotation = counterRotation,
                        onStart = { root ->
                            startTransform = localTransform
                            centerRoot = elementCoordinates?.localToRoot(
                                Offset(boxSize.width / 2f, boxSize.height / 2f)
                            ) ?: root
                            startDistance = (root - centerRoot).getDistance().coerceAtLeast(1f)
                            start()
                        },
                        onDrag = { root ->
                            update(
                                startTransform.copy(
                                    scale = (startTransform.scale *
                                        (root - centerRoot).getDistance() / startDistance)
                                        .coerceIn(0.1f, 10f)
                                )
                            )
                        },
                        onEnd = finish,
                        onLongPressDrag = moveBy
                    ) {
                        HandleBlock(horizontal = true)
                    }
                }
                if (resizeConfig == null) {
                    listOf(Alignment.CenterStart, Alignment.CenterEnd).forEach { edge ->
                        LayerTransformHandle(
                            description = labels.scale,
                            alignment = edge,
                            inverseScale = inverseScale,
                            counterRotation = counterRotation,
                            touchHeight = edgeHandleTouchHeight,
                            onStart = { root ->
                                startTransform = localTransform
                                centerRoot = elementCoordinates?.localToRoot(
                                    Offset(boxSize.width / 2f, boxSize.height / 2f)
                                ) ?: root
                                startDistance = (root - centerRoot).getDistance().coerceAtLeast(1f)
                                start()
                            },
                            onDrag = { root ->
                                update(
                                    startTransform.copy(
                                        scale = (startTransform.scale *
                                            (root - centerRoot).getDistance() / startDistance)
                                            .coerceIn(0.1f, 10f)
                                    )
                                )
                            },
                            onEnd = finish,
                            onLongPressDrag = moveBy
                        ) {
                            HandleBlock(horizontal = false)
                        }
                    }
                }
                resizeConfig?.let { config ->
                    listOf(-1, 1).forEach { edge ->
                        var startRoot by remember { mutableStateOf(Offset.Zero) }
                        var axisRoot by remember { mutableStateOf(Offset(1f, 0f)) }
                        var startSize by remember { mutableStateOf(IntSize.Zero) }
                        LayerTransformHandle(
                            description = labels.resizeWidth,
                            alignment = if (edge < 0) Alignment.CenterStart else Alignment.CenterEnd,
                            inverseScale = inverseScale,
                            counterRotation = counterRotation,
                            touchHeight = edgeHandleTouchHeight,
                            onStart = { root ->
                                startRoot = root
                                startSize = boxSize
                                startTransform = localTransform
                                axisRoot = elementCoordinates?.let {
                                    it.localToRoot(Offset(1f, 0f)) - it.localToRoot(Offset.Zero)
                                } ?: Offset(1f, 0f)
                                changing = true
                                config.onGestureStart()
                            },
                            onDrag = { root ->
                                val drag = root - startRoot
                                val projected = (drag.x * axisRoot.x + drag.y * axisRoot.y) /
                                    (axisRoot.x * axisRoot.x + axisRoot.y * axisRoot.y).coerceAtLeast(0.001f)
                                val width = (startSize.width + edge * projected)
                                    .coerceIn(config.minWidthPx, config.maxWidthPx)
                                val shift = Offset(edge * (width - startSize.width) / 2f, 0f)
                                    .rotateBy(startTransform.rotation) * startTransform.scale
                                val left = startTransform.centerX * canvasWidth +
                                    shift.x - width / 2f
                                val top = startTransform.centerY * canvasHeight +
                                    shift.y - startSize.height / 2f
                                localTransform = startTransform.copy(
                                    centerX = ((left + width / 2f) / canvasWidth).coerceIn(0f, 1f),
                                    centerY = ((top + startSize.height / 2f) / canvasHeight).coerceIn(0f, 1f)
                                )
                                config.onResize(width, startSize.height.toFloat(), left, top)
                            },
                            onEnd = finish,
                            onLongPressDrag = moveBy
                        ) {
                            HandleBlock(horizontal = false)
                        }
                    }
                }
                if (onDelete != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .offset(y = HANDLE_OUTSIDE_DP.dp * inverseScale)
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
                                .size(48.dp)
                                .graphicsLayer {
                                    scaleX = inverseScale
                                    scaleY = inverseScale
                                    rotationZ = counterRotation
                                }
                                .clip(CircleShape)
                                .clickable(role = Role.Button, onClick = onDelete)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(24.dp).clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.errorContainer)
                                    .border(1.dp, Color.White, CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.LineClose,
                                    contentDescription = labels.delete,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 旋转、删除与边中点之间保留一个完整热区半径。 */
private const val HANDLE_OUTSIDE_DP = 24

/** Root coordinates avoid feedback from a handle moving as its layer is transformed. */
@Composable
private fun BoxScope.LayerTransformHandle(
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
    onLongPressDrag: ((Offset) -> Unit)? = null,
    visual: @Composable BoxScope.() -> Unit,
) {
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val currentOnStart by rememberUpdatedState(onStart)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnEnd by rememberUpdatedState(onEnd)
    val currentOnLongPressDrag by rememberUpdatedState(onLongPressDrag)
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
                        var longPressDragging = false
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
                                    longPressDragging = currentOnLongPressDrag != null &&
                                        change.uptimeMillis - down.uptimeMillis >=
                                        viewConfiguration.longPressTimeoutMillis
                                    currentOnStart(startRoot)
                                }
                                if (dragging && change.positionChange() != Offset.Zero) {
                                    if (longPressDragging) {
                                        currentOnLongPressDrag?.invoke(change.positionChange())
                                    } else {
                                        currentOnDrag(root)
                                    }
                                    change.consume()
                                }
                                if (!change.pressed) {
                                    if (dragging) change.consume()
                                    break
                                }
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

/** 角用手柄为方块,边中点用方向条,旋转和删除不占用调整区域。 */
@Composable
private fun HandleBlock(horizontal: Boolean? = null) {
    val shape = ThemeCorners(2.dp)
    Box(
        modifier = Modifier
            .then(
                when (horizontal) {
                    true -> Modifier.size(width = 20.dp, height = 7.dp)
                    false -> Modifier.size(width = 7.dp, height = 20.dp)
                    null -> Modifier.size(13.5.dp)
                }
            )
            .clip(shape)
            .background(MaterialTheme.colorScheme.primaryContainer, shape)
            .border(1.dp, Color.White, shape)
    )
}

/** 圆形图标手柄视觉(旋转/改文字框宽):主色圆底 + onPrimaryContainer 图标 */
@Composable
private fun HandleIcon(icon: ImageVector) {
    Box(
        modifier = Modifier.size(24.dp).clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(18.dp)
        )
    }
}

private fun Offset.rotateBy(degrees: Float): Offset {
    val radians = Math.toRadians(degrees.toDouble())
    return Offset(
        x = (x * cos(radians) - y * sin(radians)).toFloat(),
        y = (x * sin(radians) + y * cos(radians)).toFloat()
    )
}
