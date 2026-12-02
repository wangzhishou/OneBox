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

package com.wanbaohe.gradientmaker.presentation.components

import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.domain.model.IntegerSize
import com.wanbaohe.core.ui.theme.inverseByLuma
import com.wanbaohe.core.ui.widget.image.Picture
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.modifier.detectSwipes
import com.wanbaohe.core.ui.widget.modifier.meshGradient
import com.wanbaohe.core.ui.widget.modifier.shimmer
import com.wanbaohe.core.ui.widget.modifier.transparencyChecker
import kotlin.math.hypot

private val CANVAS_CORNER_SHAPE = ThemeCorners(16.dp)

/**
 * 所见即所得全画布主舞台：
 * - 按输出尺寸宽高比（纯画布）或底图宽高比（叠图）居中自适应填充；
 * - 网格模式下直接将可拖拽控制点叠加在主画布上，避免「预览 + 独立编辑小窗」双重画布割裂；
 * - 多图叠图时，标准模式或隐藏手柄时支持左右滑动切换当前底图，与网格节点拖拽互不冲突。
 */
@Composable
internal fun GradientCanvasStage(
    isMeshMode: Boolean,
    showMeshHandles: Boolean,
    selectedMeshNode: Pair<Int, Int>,
    brush: ShaderBrush?,
    meshGradientState: UiMeshGradientState,
    gradientAlpha: Float,
    showOriginal: Boolean,
    hasOverlayImage: Boolean,
    canSwipeImages: Boolean,
    gradientSize: IntegerSize,
    imageAspectRatio: Float,
    selectedUri: Uri,
    onPreviewSizeChanged: (Size) -> Unit,
    onMeshNodeSelected: (row: Int, col: Int) -> Unit,
    onMeshNodeMoved: (row: Int, col: Int, newOffset: Offset) -> Unit,
    onSwipeLeft: () -> Unit,
    onSwipeRight: () -> Unit,
    onCanvasEmptyTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val targetAspectRatio = if (hasOverlayImage) {
        imageAspectRatio.coerceIn(0.15f, 6f)
    } else {
        gradientSize.aspectRatio.coerceIn(0.15f, 6f)
    }
    val animatedAspectRatio by animateFloatAsState(
        targetValue = targetAspectRatio,
        label = "gradientCanvasAspectRatio",
    )
    val effectiveAlpha by animateFloatAsState(
        targetValue = when {
            showOriginal -> 0f
            !isMeshMode && brush == null -> 1f
            else -> gradientAlpha
        },
        label = "gradientOverlayAlpha",
    )

    val swipeEnabled = canSwipeImages && (!isMeshMode || !showMeshHandles)

    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .then(
                if (swipeEnabled) {
                    Modifier.detectSwipes(
                        onSwipeRight = onSwipeRight,
                        onSwipeLeft = onSwipeLeft,
                    )
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        val availWidth = maxWidth
        val availHeight = maxHeight
        val containerAspect = if (availHeight.value > 0f) availWidth.value / availHeight.value else 1f
        val (canvasWidth, canvasHeight) = if (animatedAspectRatio >= containerAspect) {
            availWidth to (availWidth / animatedAspectRatio)
        } else {
            (availHeight * animatedAspectRatio) to availHeight
        }

        val solidFallback = SolidColor(MaterialTheme.colorScheme.surfaceContainerLow)

        Box(
            modifier = Modifier
                .size(width = canvasWidth, height = canvasHeight)
                .clip(CANVAS_CORNER_SHAPE)
                .then(if (!hasOverlayImage) Modifier.transparencyChecker() else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            if (hasOverlayImage) {
                Picture(
                    model = selectedUri,
                    modifier = Modifier.fillMaxSize(),
                    shape = CANVAS_CORNER_SHAPE,
                    size = 1500,
                )
            }

            if (isMeshMode) {
                Spacer(
                    modifier = Modifier
                        .fillMaxSize()
                        .meshGradient(
                            points = meshGradientState.points,
                            resolutionX = meshGradientState.resolutionX,
                            resolutionY = meshGradientState.resolutionY,
                            alpha = effectiveAlpha,
                        )
                )

                if (showMeshHandles && !showOriginal) {
                    MeshDirectEditOverlay(
                        meshGradientState = meshGradientState,
                        selectedNode = selectedMeshNode,
                        onNodeSelected = onMeshNodeSelected,
                        onNodeMoved = onMeshNodeMoved,
                        onEmptyTap = onCanvasEmptyTap,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectTapGestures(onTap = { onCanvasEmptyTap() })
                            }
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawBehind {
                            drawRect(
                                brush = brush ?: solidFallback,
                                alpha = effectiveAlpha,
                            )
                        }
                        .onGloballyPositioned { coords ->
                            onPreviewSizeChanged(
                                Size(
                                    coords.size.width.toFloat(),
                                    coords.size.height.toFloat(),
                                )
                            )
                        }
                        .pointerInput(Unit) {
                            detectTapGestures(onTap = { onCanvasEmptyTap() })
                        },
                ) {
                    Spacer(
                        modifier = Modifier
                            .fillMaxSize()
                            .shimmer(visible = brush == null)
                    )
                }
            }
        }
    }
}

@Composable
private fun MeshDirectEditOverlay(
    meshGradientState: UiMeshGradientState,
    selectedNode: Pair<Int, Int>,
    onNodeSelected: (row: Int, col: Int) -> Unit,
    onNodeMoved: (row: Int, col: Int, newOffset: Offset) -> Unit,
    onEmptyTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val hitRadiusPx = with(density) { 28.dp.toPx() }
    val normalRadiusPx = with(density) { 10.dp.toPx() }
    val selectedRadiusPx = with(density) { 14.dp.toPx() }
    val ringStrokePx = with(density) { 2.5.dp.toPx() }
    val lineStrokePx = with(density) { 1.dp.toPx() }

    val latestState by rememberUpdatedState(meshGradientState)
    val latestOnSelected by rememberUpdatedState(onNodeSelected)
    val latestOnMoved by rememberUpdatedState(onNodeMoved)
    val latestOnEmptyTap by rememberUpdatedState(onEmptyTap)

    Canvas(
        modifier = modifier
            .pointerInput(Unit) {
                detectTapGestures { tapOffset ->
                    val hit = findNearestNode(
                        points = latestState.points,
                        canvasWidth = size.width.toFloat(),
                        canvasHeight = size.height.toFloat(),
                        target = tapOffset,
                        maxDistance = hitRadiusPx,
                    )
                    if (hit != null) {
                        latestOnSelected(hit.first, hit.second)
                    } else {
                        latestOnEmptyTap()
                    }
                }
            }
            .pointerInput(Unit) {
                var draggingCell: Pair<Int, Int>? = null
                detectDragGestures(
                    onDragStart = { startOffset ->
                        val hit = findNearestNode(
                            points = latestState.points,
                            canvasWidth = size.width.toFloat(),
                            canvasHeight = size.height.toFloat(),
                            target = startOffset,
                            maxDistance = hitRadiusPx,
                        )
                        draggingCell = hit
                        if (hit != null) {
                            latestOnSelected(hit.first, hit.second)
                        }
                    },
                    onDrag = { change, dragAmount ->
                        val cell = draggingCell ?: return@detectDragGestures
                        change.consume()
                        val (row, col) = cell
                        val currentOffset = latestState.points
                            .getOrNull(row)
                            ?.getOrNull(col)
                            ?.first
                            ?: return@detectDragGestures
                        val width = size.width.toFloat().coerceAtLeast(1f)
                        val height = size.height.toFloat().coerceAtLeast(1f)
                        val updated = Offset(
                            x = ((currentOffset.x * width + dragAmount.x) / width).coerceIn(0f, 1f),
                            y = ((currentOffset.y * height + dragAmount.y) / height).coerceIn(0f, 1f),
                        )
                        latestOnMoved(row, col, updated)
                    },
                    onDragEnd = { draggingCell = null },
                    onDragCancel = { draggingCell = null },
                )
            }
    ) {
        val rows = meshGradientState.points
        if (rows.isEmpty()) return@Canvas

        // 绘制轻量化网格参考线，便于直觉感知拓扑结构
        val lineColor = Color.White.copy(alpha = 0.28f)
        for (r in rows.indices) {
            val row = rows[r]
            for (c in row.indices) {
                val p = Offset(row[c].first.x * size.width, row[c].first.y * size.height)
                if (c + 1 < row.size) {
                    val right = Offset(row[c + 1].first.x * size.width, row[c + 1].first.y * size.height)
                    drawLine(color = lineColor, start = p, end = right, strokeWidth = lineStrokePx)
                }
                if (r + 1 < rows.size && c < rows[r + 1].size) {
                    val down = Offset(rows[r + 1][c].first.x * size.width, rows[r + 1][c].first.y * size.height)
                    drawLine(color = lineColor, start = p, end = down, strokeWidth = lineStrokePx)
                }
            }
        }

        // 绘制控制点手柄（选中节点最后画，避免被邻近节点遮挡）
        var selectedDrawParams: Triple<Offset, Color, Color>? = null
        for (r in rows.indices) {
            val row = rows[r]
            for (c in row.indices) {
                val (normOffset, color) = row[c]
                val center = Offset(normOffset.x * size.width, normOffset.y * size.height)
                val inverseColor = color.inverseByLuma()
                if (selectedNode.first == r && selectedNode.second == c) {
                    selectedDrawParams = Triple(center, color, inverseColor)
                } else {
                    drawCircle(
                        color = Color.Black.copy(alpha = 0.28f),
                        radius = normalRadiusPx + ringStrokePx,
                        center = center,
                    )
                    drawCircle(
                        color = color,
                        radius = normalRadiusPx,
                        center = center,
                    )
                    drawCircle(
                        color = inverseColor.copy(alpha = 0.85f),
                        radius = normalRadiusPx,
                        center = center,
                        style = Stroke(width = ringStrokePx * 0.7f),
                    )
                }
            }
        }

        selectedDrawParams?.let { (center, color, inverseColor) ->
            drawCircle(
                color = Color.Black.copy(alpha = 0.35f),
                radius = selectedRadiusPx + ringStrokePx * 1.6f,
                center = center,
            )
            drawCircle(
                color = inverseColor,
                radius = selectedRadiusPx + ringStrokePx,
                center = center,
            )
            drawCircle(
                color = color,
                radius = selectedRadiusPx - ringStrokePx * 0.4f,
                center = center,
            )
            drawCircle(
                color = inverseColor,
                radius = selectedRadiusPx * 0.24f,
                center = center,
            )
        }
    }
}

private fun findNearestNode(
    points: List<List<Pair<Offset, Color>>>,
    canvasWidth: Float,
    canvasHeight: Float,
    target: Offset,
    maxDistance: Float,
): Pair<Int, Int>? {
    var bestCell: Pair<Int, Int>? = null
    var bestDist = maxDistance
    for (r in points.indices) {
        val row = points[r]
        for (c in row.indices) {
            val pt = row[c].first
            val px = pt.x * canvasWidth
            val py = pt.y * canvasHeight
            val dist = hypot(px - target.x, py - target.y)
            if (dist <= bestDist) {
                bestDist = dist
                bestCell = r to c
            }
        }
    }
    return bestCell
}
