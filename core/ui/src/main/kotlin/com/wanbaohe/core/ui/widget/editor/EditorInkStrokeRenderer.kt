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

import android.os.Build
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.withSave
import androidx.compose.ui.graphics.withSaveLayer
import androidx.core.graphics.withSave
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import androidx.ink.strokes.Stroke
import com.shifenmiao.model.editor.BrushType

internal class EditorInkStrokeRenderer {
    private val renderer = CanvasStrokeRenderer.create()
    private val multiplyPaint = Paint().apply { blendMode = BlendMode.Multiply }
    // 注意：PorterDuff.Mode.MULTIPLY 是 [Sa*Da, Sc*Dc]，在透明离屏层上会把整层清成透明；
    // 必须使用 W3C 语义的 android.graphics.BlendMode.MULTIPLY（API 29+），低版本退回 SrcOver。
    private val nativeHighlighterPaint = android.graphics.Paint().apply {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            blendMode = android.graphics.BlendMode.MULTIPLY
        }
    }

    fun draw(
        scope: DrawScope,
        stroke: Stroke,
        transform: android.graphics.Matrix,
    ) {
        val nativeCanvas = scope.drawContext.canvas.nativeCanvas
        if (stroke.isHighlighter()) {
            scope.drawContext.canvas.withSaveLayer(scope.drawContext.size.toRect(), multiplyPaint) {
                nativeCanvas.withSave {
                    concat(transform)
                    renderer.draw(
                        canvas = this,
                        stroke = stroke,
                        strokeToScreenTransform = transform,
                    )
                }
            }
        } else {
            nativeCanvas.withSave {
                concat(transform)
                renderer.draw(
                    canvas = this,
                    stroke = stroke,
                    strokeToScreenTransform = transform,
                )
            }
        }
    }

    fun draw(
        canvas: android.graphics.Canvas,
        stroke: Stroke,
        transform: android.graphics.Matrix,
        width: Float,
        height: Float,
    ) {
        if (stroke.isHighlighter()) {
            val saveCount = canvas.saveLayer(0f, 0f, width, height, nativeHighlighterPaint)
            try {
                canvas.concat(transform)
                renderer.draw(canvas, stroke, transform)
            } finally {
                canvas.restoreToCount(saveCount)
            }
        } else {
            canvas.withSave {
                concat(transform)
                renderer.draw(this, stroke, transform)
            }
        }
    }

    private fun Stroke.isHighlighter(): Boolean =
        brush.family == editorInkBrushFamily(BrushType.Marker)
}
