/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file was newly written for OneBox and is not derived
 * from ImageToolbox source.
 *
 * Origin: OneBox original work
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

package com.wanbaohe.pickcolor.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R as CoreR
import com.wanbaohe.pickcolor.study.Marks
import com.wanbaohe.pickcolor.study.StudyEditor
import com.wanbaohe.pickcolor.study.StudyLayout
import com.wanbaohe.pickcolor.study.StudyRenderer
import kotlin.math.hypot

@Composable
internal fun StudyStage(
    editor: StudyEditor,
    modifier: Modifier = Modifier,
    exampleTitle: String? = null,
    immersive: Boolean = false,
) {
    val study = editor.study
    val renderer = remember(study, editor, exampleTitle) {
        StudyRenderer(editor.source, if (exampleTitle == null) study else study.copy(title = exampleTitle))
    }
    val geometry = renderer.layout
    val description = stringResource(CoreR.string.color_study_tab)
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(
            Modifier
                .aspectRatio(geometry.width / geometry.height)
                .fillMaxSize()
                .clipToBounds()
                .semantics { contentDescription = description }
                .then(if (exampleTitle == null && !immersive) {
                    Modifier.studyGestures(editor, geometry)
                } else Modifier)
        ) {
            drawIntoCanvas {
                val canvas = it.nativeCanvas
                val save = canvas.save()
                canvas.scale(size.width / geometry.width, size.height / geometry.height)
                renderer.draw(canvas, if (immersive) -1 else editor.selected, editor.moving)
                canvas.restoreToCount(save)
            }
        }
    }
}

@Composable
private fun Modifier.studyGestures(
    editor: StudyEditor,
    geometry: StudyLayout,
): Modifier {
    val layout by rememberUpdatedState(geometry)
    return pointerInput(editor) {
        awaitEachGesture {
            val down = awaitFirstDown()
            val current = layout
            val scale = current.width / size.width
            val x = down.position.x * scale
            val y = down.position.y * scale
            val index = if (editor.study.marks == Marks.NONE) null else {
                val points = editor.study.samples
                fun distance(i: Int) = hypot(current.centerX(points[i]) - x, current.centerY(points[i]) - y)
                points.indices.minByOrNull { distance(it) }?.takeIf { distance(it) < 24.dp.toPx() * scale }
            }
            val hit = index ?: current.rowAt(x, y)
            if (hit == null) {
                // Leave blank taps to the parent (also handles the margins around the print).
                return@awaitEachGesture
            }
            down.consume()
            if (editor.busy) return@awaitEachGesture
            val locked = editor.study.samples[hit].locked
            val previous = editor.selected
            editor.select(hit)
            var moved = false
            val frame = current.photo
            val anchor = editor.study.samples[hit]
            var released = false
            try {
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (event.changes.size > 1 || change.isConsumed) break
                    change.consume()
                    val delta = change.position - down.position
                    if (index != null && !locked && (moved || delta.getDistance() > viewConfiguration.touchSlop)) {
                        moved = true
                        editor.move(hit, anchor.x + delta.x * scale / frame.width(), anchor.y + delta.y * scale / frame.height())
                    }
                    if (!change.pressed) {
                        released = true
                        break
                    }
                }
            } finally {
                editor.finishMove(hit, commit = released)
            }
            if (released && !moved && previous == hit) editor.select(-1)
        }
    }
}
