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

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R as CoreR
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.line.*
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.widget.controls.selection.DataSelector
import com.wanbaohe.core.ui.widget.editor.EditorPagedPanel
import com.wanbaohe.core.ui.widget.editor.EditorPanelTab
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.glassMedium
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.pickcolor.study.Layout
import com.wanbaohe.pickcolor.study.Marks
import com.wanbaohe.pickcolor.study.Paper
import com.wanbaohe.pickcolor.study.Ratio
import com.wanbaohe.pickcolor.study.StudyEditor

@Composable
internal fun StudyControls(editor: StudyEditor, wide: Boolean, onCollapse: (() -> Unit)?) {
    val tabs = listOf(
        EditorPanelTab("layout", stringResource(R.string.layout)),
        EditorPanelTab("colors", stringResource(R.string.color)),
        EditorPanelTab("text", stringResource(R.string.text)),
    )
    EditorPagedPanel(tabs = tabs, userScrollEnabled = false, onCollapse = onCollapse) { page ->
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(if (wide) 6.dp else 8.dp)
        ) {
            when (page) {
                0 -> {
                    LayoutControls(editor)
                    if (wide) ColorRows(editor)
                }
                1 -> {
                    val count = editor.study.count
                    val locked = editor.study.samples.count { it.locked }
                    Choices(R.string.max_colors_count, count, (maxOf(3, locked)..8).toList(), {
                        if (!editor.busy) editor.regenerate(it)
                    }) { it.toString() }
                    ColorRows(editor)
                    GlassTonalButton(
                        onClick = { editor.regenerate(count, preserveLocks = false) },
                        enabled = !editor.busy, modifier = Modifier.align(Alignment.End)
                    ) {
                        Icon(Icons.Outlined.LineRestartAlt, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(CoreR.string.color_study_restore))
                    }
                }
                else -> key(editor.resetVersion) {
                    StudyField(CoreR.string.create_ai_common_title_label, editor.study.title, 42) {
                        editor.change(editor.study.copy(title = it))
                    }
                    StudyField(CoreR.string.color_study_caption, editor.study.subtitle, 72) {
                        editor.change(editor.study.copy(subtitle = it))
                    }
                }
            }
        }
    }
}

@Composable
private fun LayoutControls(editor: StudyEditor) {
    val study = editor.study
    Choices(R.string.template, study.layout, Layout.entries, {
        editor.change(editor.study.copy(layout = it))
    }) {
        stringResource(when (it) {
            Layout.JOURNAL -> CoreR.string.color_study_journal
            Layout.STRIP -> CoreR.string.color_study_strip
            Layout.CARDS -> CoreR.string.color_study_cards
            Layout.MAT -> CoreR.string.color_study_mat
        })
    }
    Choices(CoreR.string.color_study_marks, study.marks, Marks.entries, {
        editor.change(editor.study.copy(marks = it))
    }) {
        stringResource(when (it) {
            Marks.HEX -> CoreR.string.color_study_hex
            Marks.DOT -> CoreR.string.color_study_dot
            Marks.NONE -> R.string.none
        })
    }
    Choices(CoreR.string.color_study_paper, study.paper, Paper.entries, {
        editor.change(editor.study.copy(paper = it))
    }) {
        stringResource(when (it) {
            Paper.AUTO -> R.string.auto
            Paper.DARK -> R.string.dark_color
            Paper.LIGHT -> R.string.light_color
        })
    }
    Choices(R.string.aspect_ratio, study.ratio, Ratio.entries, {
        editor.change(editor.study.copy(ratio = it))
    }) {
        when (it) {
            Ratio.AUTO -> stringResource(R.string.auto)
            Ratio.PORTRAIT -> "3:4"
            Ratio.STORY -> "9:16"
            Ratio.SQUARE -> "1:1"
        }
    }
}

@Composable
internal fun <T : Any> Choices(
    title: Int,
    value: T,
    items: List<T>,
    onChange: (T) -> Unit,
    label: @Composable (T) -> String,
) {
    DataSelector(
        value = value,
        entries = items,
        onValueChange = onChange,
        title = stringResource(title),
        titleIcon = null,
        itemContentText = label,
        canExpand = false,
        wrapItems = true,
        behaveAsContainer = false,
        selectedItemColor = MaterialTheme.colorScheme.primaryContainer,
        contentPadding = PaddingValues(vertical = 4.dp),
        titlePadding = PaddingValues(0.dp),
    )
}

@Composable
private fun StudyField(label: Int, value: String, max: Int, onChange: (String) -> Unit) {
    val field = remember { TextFieldState(value) }
    val change by rememberUpdatedState(onChange)
    LaunchedEffect(field) { snapshotFlow { field.text.toString() }.collect { change(it) } }
    GlassOutlinedTextField(
        state = field,
        label = { Text(stringResource(label)) },
        lineLimits = TextFieldLineLimits.SingleLine,
        inputTransformation = InputTransformation.maxLengthTrim(max),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun ColorRows(editor: StudyEditor) {
    val study = editor.study
    study.samples.forEachIndexed { i, point ->
        val selected = i == editor.selected
        Row(
            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
                .then(if (selected) Modifier.glassMedium(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    borderWidth = 0.dp
                ) else Modifier)
                .clickable { editor.select(i) }.padding(start = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(32.dp).clip(MaterialTheme.shapes.small).background(Color(point.argb)))
            Text(
                point.hex,
                Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace, textDirection = TextDirection.Ltr),
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
            )
            Text("${study.percentages[i]}%", style = MaterialTheme.typography.labelMedium)
            GlassIconButton(onClick = { Clipboard.copy(point.hex, R.string.color_copied) }, showBackground = false) {
                Icon(Icons.Outlined.LineCopy, stringResource(R.string.copy), Modifier.size(20.dp))
            }
            GlassIconButton(onClick = { editor.toggleLock(i) }, showBackground = point.locked, enabled = !editor.busy) {
                Icon(
                    if (point.locked) Icons.Outlined.LineLock else Icons.Outlined.LineUnlock,
                    stringResource(if (point.locked) R.string.unlock else CoreR.string.color_study_lock),
                    Modifier.size(20.dp)
                )
            }
        }
    }
}
