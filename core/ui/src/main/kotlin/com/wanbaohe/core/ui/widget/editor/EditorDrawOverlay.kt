/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.core.ui.widget.editor

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.ink.authoring.compose.InProgressStrokes
import androidx.ink.strokes.Stroke
import com.shifenmiao.model.editor.BrushType
import com.shifenmiao.model.editor.DrawStroke
import java.util.concurrent.atomic.AtomicLong

private val inkBatchCounter = AtomicLong(1L)

private data class PendingInkBatch(
    val batchId: Long,
    val strokes: List<Stroke>,
)

/**
 * 可复用的低延迟 androidx.ink 实时笔迹输入层（图片创作 / 图文卡片 / 画笔绘制共用）。
 *
 * 通过 [committedBatchId] 与宿主增量离屏图层握手：笔迹抬笔后先由本层暂绘 [pendingBatches]，
 * 待宿主离屏图层渲染完成并推进 [committedBatchId] 后再移除，避免 1 帧闪烁或重复绘制。
 */
@Composable
fun EditorInkInputLayer(
    brushType: BrushType,
    colorInt: Int,
    widthPx: Float,
    alpha: Float,
    canvasWidthPx: Float,
    canvasHeightPx: Float,
    committedBatchId: Long,
    onStrokesFinished: (batchId: Long, strokes: List<DrawStroke>) -> Unit,
    modifier: Modifier = Modifier,
) {
    var pendingBatches by remember { mutableStateOf<List<PendingInkBatch>>(emptyList()) }

    SideEffect {
        if (pendingBatches.any { it.batchId <= committedBatchId }) {
            pendingBatches = pendingBatches.filter { it.batchId > committedBatchId }
        }
    }

    val pendingStrokes = remember(pendingBatches) {
        pendingBatches.flatMap { it.strokes }
    }

    val currentBrush = remember(brushType, colorInt, widthPx, alpha) {
        createEditorInkBrush(
            type = brushType,
            colorInt = colorInt,
            widthPx = widthPx,
            alpha = alpha,
        )
    }

    // InProgressStrokes 内部会在首次组合时缓存 nextBrush 与 onStrokesFinished 回调，
    // 必须通过 rememberUpdatedState 读取最新画笔与画布尺寸，避免调节粗细/颜色/笔刷/面板开合后仍沿用旧值。
    val latestBrush by rememberUpdatedState(currentBrush)
    val latestBrushType by rememberUpdatedState(brushType)
    val latestCanvasWidthPx by rememberUpdatedState(canvasWidthPx)
    val latestCanvasHeightPx by rememberUpdatedState(canvasHeightPx)
    val latestOnStrokesFinished by rememberUpdatedState(onStrokesFinished)

    Box(modifier = modifier) {
        if (pendingStrokes.isNotEmpty()) {
            EditorInkStrokeCanvas(
                strokes = pendingStrokes,
                modifier = Modifier.fillMaxSize(),
            )
        }
        InProgressStrokes(
            defaultBrush = latestBrush,
            nextBrush = { latestBrush },
            onStrokesFinished = { finished ->
                val models = finished.mapNotNull { stroke ->
                    stroke.toEditorDrawStroke(
                        type = latestBrushType,
                        canvasWidthPx = latestCanvasWidthPx,
                        canvasHeightPx = latestCanvasHeightPx,
                    )
                }
                if (models.isNotEmpty()) {
                    val batchId = inkBatchCounter.getAndIncrement()
                    pendingBatches = pendingBatches + PendingInkBatch(batchId, finished)
                    latestOnStrokesFinished(batchId, models)
                }
            },
        )
    }
}

@Composable
fun EditorDrawOverlay(
    session: EditorDrawSessionState,
    canvasWidthPx: Float,
    canvasHeightPx: Float,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val latestCanvasWidthPx by rememberUpdatedState(canvasWidthPx)
    val latestCanvasHeightPx by rememberUpdatedState(canvasHeightPx)
    var pendingStrokes by remember(session) { mutableStateOf<List<Stroke>>(emptyList()) }
    SideEffect {
        if (pendingStrokes.isNotEmpty()) {
            pendingStrokes = if (session.inkStrokes.isEmpty()) {
                emptyList()
            } else {
                pendingStrokes.filter { pending ->
                    session.inkStrokes.none { it === pending }
                }
            }
        }
    }
    val strokesToDraw = remember(session.inkStrokes, pendingStrokes) {
        session.inkStrokes + pendingStrokes.filter { pending ->
            session.inkStrokes.none { it === pending }
        }
    }
    Box(
        modifier = modifier.size(
            width = with(density) { canvasWidthPx.toDp() },
            height = with(density) { canvasHeightPx.toDp() },
        )
    ) {
        EditorInkStrokeCanvas(
            strokes = strokesToDraw,
            modifier = Modifier.fillMaxSize(),
        )
        when {
            session.isEraser -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(session) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                session.startErase()
                                session.erase(offset.x, offset.y)
                            },
                            onDragEnd = session::endErase,
                            onDragCancel = session::endErase,
                            onDrag = { change, _ ->
                                session.erase(change.position.x, change.position.y)
                                change.consume()
                            },
                        )
                    }
            )

            session.isPanMode -> Unit

            else -> InProgressStrokes(
                defaultBrush = session.currentInkBrush(),
                nextBrush = { session.currentInkBrush() },
                onStrokesFinished = { finished ->
                    pendingStrokes = pendingStrokes + finished
                    session.addStrokes(finished, latestCanvasWidthPx, latestCanvasHeightPx)
                },
            )
        }
    }
}
