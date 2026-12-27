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

package com.wanbaohe.pickcolor.study

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class StudyEditor(
    val source: StudySource,
    private val initial: Study,
    private val scope: CoroutineScope,
    private val compute: CoroutineContext,
) {
    var study by mutableStateOf(initial)
        private set
    var selected by mutableIntStateOf(-1)
        private set
    var busy by mutableStateOf(false)
        private set
    var moving by mutableStateOf<Sample?>(null)
        private set
    var resetVersion by mutableIntStateOf(0)
        private set
    private var update: Job? = null
    private val defaultMarks = initial.marks.takeUnless { it == Marks.NONE } ?: Marks.HEX
    private var visibleMarks = defaultMarks

    fun setMarks(style: Marks) {
        if (style != Marks.NONE) visibleMarks = style
        study = study.copy(marks = style)
    }

    fun setMarksVisible(visible: Boolean) {
        setMarks(if (visible) visibleMarks else Marks.NONE)
    }

    fun inheritMarks(previous: StudyEditor) {
        visibleMarks = previous.visibleMarks
        setMarks(previous.study.marks)
    }

    fun select(index: Int) {
        selected = index
    }

    fun change(value: Study) {
        study = value
    }

    fun reset() {
        update?.cancel()
        busy = false
        moving = null
        resetVersion++
        visibleMarks = defaultMarks
        study = initial
        selected = -1
    }

    fun regenerate(count: Int, preserveLocks: Boolean = true) {
        val locked = if (preserveLocks) study.samples.filter { it.locked } else emptyList()
        recompute { source.generate(count.coerceAtLeast(locked.size), locked) }
        selected = -1
    }

    fun toggleLock(index: Int) {
        val samples = study.samples.toMutableList()
        samples[index] = samples[index].copy(locked = !samples[index].locked)
        study = study.copy(samples = samples)
        selected = index
    }

    fun move(index: Int, x: Float, y: Float) {
        val previous = study.samples.getOrNull(index) ?: return
        if (previous.locked) return
        val next = source.at(x, y) ?: return
        if (study.samples.any { it !== previous && it.argb == next.argb }) return
        moving = next
    }

    // Only the canvas reads moving. Commit once and reclassify pixels after release.
    fun finishMove(index: Int, commit: Boolean) {
        val next = moving ?: return
        moving = null
        if (!commit || index !in study.samples.indices || study.samples[index] == next) return
        val updated = study.samples.toMutableList()
        updated[index] = next
        val current = study.copy(samples = updated)
        study = current
        recompute { current.copy(percentages = source.percentages(current.samples)) }
    }

    private fun recompute(calculate: () -> Study) {
        update?.cancel()
        busy = true
        update = scope.launch {
            val result = withContext(compute) { calculate() }
            study = study.copy(samples = result.samples, percentages = result.percentages, count = result.count)
            busy = false
        }
    }
}
