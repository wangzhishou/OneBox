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
 */

package com.wanbaohe.textstudio.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAutoFix
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClear
import com.t8rin.imagetoolbox.core.resources.icons.line.LineContentPaste
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineNumbers
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSort
import com.wanbaohe.core.text.batch.LineSortMode
import com.wanbaohe.core.text.batch.TextBatchProcessor
import com.wanbaohe.core.text.batch.TextCaseMode
import com.wanbaohe.core.text.batch.TextStatsCalculator
import com.wanbaohe.core.ui.widget.controls.selection.DataSelector
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.textstudio.component.TextStudioComponent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(FlowPreview::class)
@Composable
internal fun BatchTabContent(component: TextStudioComponent) {
    val scope = rememberCoroutineScope()
    val inputState = rememberTextFieldState()
    var ignoreCaseDedupe by rememberSaveable { mutableStateOf(false) }
    var sortMode by rememberSaveable { mutableStateOf(LineSortMode.ASC) }
    var caseMode by rememberSaveable { mutableStateOf(TextCaseMode.UPPER) }
    var lastSnapshot by remember { mutableStateOf<String?>(null) }
    var stats by remember { mutableStateOf(TextStatsCalculator.analyze("")) }

    LaunchedEffect(inputState) {
        snapshotFlow { inputState.text.toString() }
            .debounce(150)
            .collectLatest { text ->
                stats = withContext(Dispatchers.Default) {
                    TextStatsCalculator.analyze(text)
                }
            }
    }

    fun applyBatch(transform: (String) -> String) {
        val raw = inputState.text.toString()
        if (raw.isEmpty()) return
        lastSnapshot = raw
        scope.launch {
            val out = withContext(Dispatchers.Default) { transform(raw) }
            inputState.replaceAll(out)
        }
    }

    GlassCard(
        style = GlassStyle.Regular,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatMetricItem(
                    label = stringResource(R.string.text_studio_stat_chars),
                    value = stats.chars.toString(),
                    modifier = Modifier.weight(1f),
                )
                StatMetricItem(
                    label = stringResource(R.string.text_studio_stat_words),
                    value = stats.words.toString(),
                    modifier = Modifier.weight(1f),
                )
                StatMetricItem(
                    label = stringResource(R.string.text_studio_stat_lines),
                    value = "${stats.nonEmptyLines}/${stats.lines}",
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatMetricItem(
                    label = stringResource(R.string.text_studio_stat_bytes),
                    value = stats.utf8Bytes.toString(),
                    modifier = Modifier.weight(1f),
                )
                StatMetricItem(
                    label = stringResource(R.string.text_studio_stat_cjk),
                    value = stats.cjkChars.toString(),
                    modifier = Modifier.weight(1f),
                )
                StatMetricItem(
                    label = stringResource(R.string.text_studio_stat_tokens),
                    value = "~${stats.estimatedTokens}",
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    GlassOutlinedTextField(
        state = inputState,
        label = { Text(stringResource(R.string.text_studio_batch_placeholder)) },
        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
        lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 6, maxHeightInLines = 14),
        modifier = Modifier.fillMaxWidth(),
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        GlassFilterChip(
            selected = ignoreCaseDedupe,
            onClick = { ignoreCaseDedupe = !ignoreCaseDedupe },
            label = { Text(stringResource(R.string.text_studio_ignore_case)) },
        )
        if (lastSnapshot != null) {
            GlassTonalButton(
                onClick = {
                    lastSnapshot?.let { prev ->
                        inputState.replaceAll(prev)
                        lastSnapshot = null
                    }
                },
            ) {
                Text(stringResource(R.string.text_studio_undo))
            }
        }
    }

    StudioActionFlexRow {
        GlassButton(
            onClick = { applyBatch { TextBatchProcessor.deduplicateLines(it, ignoreCaseDedupe) } },
            enabled = inputState.text.isNotEmpty(),
        ) {
            StudioButtonContent(Icons.Outlined.LineAutoFix, stringResource(R.string.text_studio_dedupe))
        }
        GlassTonalButton(
            onClick = { applyBatch(TextBatchProcessor::trimLines) },
            enabled = inputState.text.isNotEmpty(),
        ) {
            Text(stringResource(R.string.text_studio_trim_lines))
        }
        GlassTonalButton(
            onClick = { applyBatch(TextBatchProcessor::removeBlankLines) },
            enabled = inputState.text.isNotEmpty(),
        ) {
            Text(stringResource(R.string.text_studio_remove_blank))
        }
        GlassTonalButton(
            onClick = { applyBatch { TextBatchProcessor.addLineNumbers(it) } },
            enabled = inputState.text.isNotEmpty(),
        ) {
            StudioButtonContent(Icons.Outlined.LineNumbers, stringResource(R.string.text_studio_add_line_numbers))
        }
    }

    val ascLabel = stringResource(R.string.text_studio_sort_asc)
    val descLabel = stringResource(R.string.text_studio_sort_desc)
    val naturalLabel = stringResource(R.string.text_studio_sort_natural)
    val lengthLabel = stringResource(R.string.text_studio_sort_length)
    val reverseLabel = stringResource(R.string.text_studio_sort_reverse)

    GlassCard(
        style = GlassStyle.Thin,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DataSelector(
                value = sortMode,
                onValueChange = { sortMode = it },
                entries = LineSortMode.entries,
                title = null,
                titleIcon = null,
                itemContentText = {
                    when (it) {
                        LineSortMode.ASC -> ascLabel
                        LineSortMode.DESC -> descLabel
                        LineSortMode.NATURAL_ASC -> naturalLabel
                        LineSortMode.LENGTH_ASC -> lengthLabel
                        LineSortMode.REVERSE -> reverseLabel
                    }
                },
                canExpand = false,
                wrapItems = true,
                behaveAsContainer = false,
                contentPadding = PaddingValues(0.dp),
            )
            StudioActionFlexRow {
                GlassTonalButton(
                    onClick = { applyBatch { TextBatchProcessor.sortLines(it, sortMode) } },
                    enabled = inputState.text.isNotEmpty(),
                ) {
                    StudioButtonContent(Icons.Outlined.LineSort, stringResource(R.string.text_studio_apply_sort))
                }
            }
        }
    }

    GlassCard(
        style = GlassStyle.Thin,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DataSelector(
                value = caseMode,
                onValueChange = { caseMode = it },
                entries = TextCaseMode.entries,
                title = null,
                titleIcon = null,
                itemContentText = {
                    when (it) {
                        TextCaseMode.UPPER -> "UPPER"
                        TextCaseMode.LOWER -> "lower"
                        TextCaseMode.TITLE -> "Title"
                        TextCaseMode.CAMEL -> "camelCase"
                        TextCaseMode.SNAKE -> "snake_case"
                        TextCaseMode.KEBAB -> "kebab-case"
                    }
                },
                canExpand = false,
                wrapItems = true,
                behaveAsContainer = false,
                contentPadding = PaddingValues(0.dp),
            )
            StudioActionFlexRow {
                GlassTonalButton(
                    onClick = { applyBatch { TextBatchProcessor.convertCase(it, caseMode) } },
                    enabled = inputState.text.isNotEmpty(),
                ) {
                    StudioButtonContent(Icons.Outlined.LineAutoFix, stringResource(R.string.text_studio_apply_case))
                }
            }
        }
    }

    StudioActionFlexRow {
        GlassTonalButton(
            onClick = { component.readClipboardText()?.let { inputState.replaceAll(it) } },
        ) {
            StudioButtonContent(Icons.Outlined.LineContentPaste, stringResource(R.string.text_studio_paste))
        }
        GlassTonalButton(
            onClick = { component.copyText(inputState.text.toString()) },
            enabled = inputState.text.isNotBlank(),
        ) {
            StudioButtonContent(Icons.Outlined.LineCopy, stringResource(R.string.copy))
        }
        GlassTonalButton(
            onClick = { component.shareText(inputState.text.toString()) },
            enabled = inputState.text.isNotBlank(),
        ) {
            StudioButtonContent(Icons.Outlined.LineShare, stringResource(R.string.text_studio_share))
        }
        GlassTonalButton(
            onClick = {
                inputState.replaceAll("")
                lastSnapshot = null
            },
            enabled = inputState.text.isNotEmpty(),
        ) {
            StudioButtonContent(Icons.Outlined.LineClear, stringResource(R.string.clear))
        }
    }
}

@Composable
private fun StatMetricItem(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.Start,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
            ),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
