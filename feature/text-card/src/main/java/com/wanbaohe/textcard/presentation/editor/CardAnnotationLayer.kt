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

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.wanbaohe.core.ui.widget.editor.EditorLayerBox
import com.wanbaohe.core.ui.widget.editor.EditorLayerBoxLabels
import com.wanbaohe.core.ui.widget.editor.drawEditorShape
import com.wanbaohe.core.ui.widget.editor.EditorStrokeCanvas
import com.wanbaohe.textcard.R
import com.wanbaohe.textcard.domain.model.TextBlock
import com.wanbaohe.textcard.domain.model.TextCardAnnotation
import com.wanbaohe.textcard.domain.model.TextCardAnnotationType
import com.wanbaohe.textcard.presentation.screenLogic.TextCardAnnotationEditor

@Composable
internal fun BoxWithConstraintsScope.CardAnnotationLayer(
    annotation: TextCardAnnotation,
    editor: TextCardAnnotationEditor,
    editingState: TextFieldState?,
    canvasWidthPx: Float,
    canvasHeightPx: Float,
    interactive: Boolean,
    onEditingSync: () -> Unit,
    onOpenStylePanel: () -> Unit,
    onClearSelectionStyles: () -> Unit,
    selectionToolbarVisible: Boolean,
) {
    val density = LocalDensity.current
    val isEditing = editingState != null && annotation.type is TextCardAnnotationType.Text
    EditorLayerBox(
        transform = annotation.transform,
        isSelected = interactive && editor.isActive && editor.selectedId == annotation.id,
        onSelect = { editor.select(annotation.id) },
        onTransformEnd = { transform ->
            editor.updateTransform(annotation.id, transform)
            editor.endTransform()
        },
        labels = EditorLayerBoxLabels(
            scale = stringResource(R.string.textcard_scale_text),
            rotate = stringResource(R.string.textcard_rotate_text),
            resizeWidth = stringResource(R.string.textcard_resize_text_width),
            delete = stringResource(R.string.textcard_delete_selected),
        ),
        onTransformStart = editor::beginTransform,
        onTransformChange = { editor.updateTransform(annotation.id, it) },
        onEditRequest = when (annotation.type) {
            is TextCardAnnotationType.Text -> {
                { editor.beginTextEdit(annotation.id) }
            }
            is TextCardAnnotationType.Shape -> {
                {
                    editor.select(annotation.id)
                    editor.openShapePanel()
                }
            }
            is TextCardAnnotationType.Draw -> null
        },
        onDelete = { editor.delete(annotation.id) },
        gesturesEnabled = interactive && editor.isActive && !isEditing && editor.drawSession == null,
        showHandles = interactive && editor.isActive && !isEditing && editor.drawSession == null,
        tapSelectable = interactive && editor.isActive && annotation.type !is TextCardAnnotationType.Draw,
        resizeConfig = when (val type = annotation.type) {
            is TextCardAnnotationType.Text -> com.wanbaohe.core.ui.widget.editor.BoxResizeConfig(
                minWidthPx = canvasWidthPx * 0.12f,
                maxWidthPx = canvasWidthPx * 0.95f,
                minHeightPx = 1f,
                maxHeightPx = canvasHeightPx,
                onGestureStart = editor::beginTransform,
                onResize = { width, height, left, top ->
                    editor.updateTextBlock(type.block.id) {
                        it.copy(
                            widthRatio = width / canvasWidthPx,
                            widthManuallySet = true,
                        )
                    }
                    editor.updateTransform(
                        annotation.id,
                        annotation.transform.copy(
                            centerX = ((left + width / 2f) / canvasWidthPx).coerceIn(0f, 1f),
                            centerY = ((top + height / 2f) / canvasHeightPx).coerceIn(0f, 1f),
                        )
                    )
                },
            )
            is TextCardAnnotationType.Shape -> {
                val contentPadding = with(density) { 24.dp.toPx() }
                com.wanbaohe.core.ui.widget.editor.BoxResizeConfig(
                    minWidthPx = canvasWidthPx * 0.06f + contentPadding,
                    maxWidthPx = canvasWidthPx * 0.95f + contentPadding,
                    minHeightPx = 1f,
                    maxHeightPx = canvasHeightPx,
                    onGestureStart = editor::beginTransform,
                    onResize = { width, height, left, top ->
                        editor.updateShapeSpec(
                            type.spec.copy(widthRatio = (width - contentPadding) / canvasWidthPx)
                        )
                        editor.updateTransform(
                            annotation.id,
                            annotation.transform.copy(
                                centerX = ((left + width / 2f) / canvasWidthPx).coerceIn(0f, 1f),
                                centerY = ((top + height / 2f) / canvasHeightPx).coerceIn(0f, 1f),
                            )
                        )
                    },
                )
            }
            is TextCardAnnotationType.Draw -> null
        },
    ) {
        when (val type = annotation.type) {
            is TextCardAnnotationType.Text -> {
                val block = type.block
                val maxWidthPx = block.widthRatio * canvasWidthPx
                val width = with(density) { maxWidthPx.toDp() }
                if (isEditing) {
                    val fieldWidthPx = measureAnnotationFieldWidth(
                        state = editingState,
                        block = block,
                        baseSizePx = canvasWidthPx * block.baseSizeRatio,
                        maxWidthPx = maxWidthPx,
                        measurer = rememberTextMeasurer(),
                        style = cardTextStyle(block, canvasWidthPx * block.baseSizeRatio),
                    )
                    InPlaceTextEditor(
                        block = block,
                        baseSizePx = canvasWidthPx * block.baseSizeRatio,
                        state = editingState,
                        onSync = onEditingSync,
                        onOpenStylePanel = onOpenStylePanel,
                        onClearSelectionStyles = onClearSelectionStyles,
                        selectionToolbarVisible = selectionToolbarVisible,
                        modifier = Modifier.width(with(density) { fieldWidthPx.toDp() })
                    )
                } else {
                    CardText(
                        block = block,
                        baseSizePx = canvasWidthPx * block.baseSizeRatio,
                        canvasWidthPx = canvasWidthPx,
                        onTextLayout = {},
                        modifier = if (block.widthManuallySet) {
                            Modifier.width(width)
                        } else {
                            Modifier.widthIn(max = width)
                        }
                    )
                }
            }
            is TextCardAnnotationType.Draw -> {
                EditorStrokeCanvas(
                    strokes = type.strokes,
                    modifier = Modifier
                        .size(
                            width = with(density) { canvasWidthPx.toDp() },
                            height = with(density) { canvasHeightPx.toDp() }
                        )
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                )
            }
            is TextCardAnnotationType.Shape -> {
                val spec = type.spec
                Canvas(
                    modifier = Modifier
                        .padding(12.dp)
                        .size(
                            width = with(density) { (spec.widthRatio * canvasWidthPx).toDp() },
                            height = with(density) { (spec.heightRatio * canvasHeightPx).toDp() }
                        )
                ) {
                    drawEditorShape(
                        spec = spec,
                        strokeWidthPx = (spec.strokeWidthRatio * canvasWidthPx).coerceAtLeast(1f),
                        cornerRadiusPx = spec.cornerRadiusRatio * canvasWidthPx
                    )
                }
            }
        }
    }
}


private fun measureAnnotationFieldWidth(
    state: TextFieldState,
    block: TextBlock,
    baseSizePx: Float,
    maxWidthPx: Float,
    measurer: TextMeasurer,
    style: TextStyle,
): Float {
    if (block.widthManuallySet) return maxWidthPx
    val minWidthPx = (baseSizePx * block.sizeScale * 0.9f).coerceAtMost(maxWidthPx)
    val text = state.text.toString()
    if (text.isEmpty()) return minWidthPx
    val spans = state.textStyles.getSpanStyles(TextRange(0, text.length))
    val result = measurer.measure(
        text = AnnotatedString(text, spanStyles = spans),
        style = style,
        constraints = Constraints(maxWidth = maxWidthPx.toInt().coerceAtLeast(1)),
    )
    if (result.lineCount <= 0) return minWidthPx
    val contentWidth = (0 until result.lineCount).maxOf { result.multiParagraph.getLineWidth(it) }
    return contentWidth.coerceIn(minWidthPx, maxWidthPx)
}
