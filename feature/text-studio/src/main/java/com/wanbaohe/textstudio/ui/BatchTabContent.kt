/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.textstudio.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClear
import com.t8rin.imagetoolbox.core.resources.icons.line.LineContentPaste
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFlashOn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFormatClear
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFormatLineSpacing
import com.t8rin.imagetoolbox.core.resources.icons.line.LineNumbers
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShortText
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSort
import com.t8rin.imagetoolbox.core.resources.icons.line.LineUndo
import com.wanbaohe.core.text.batch.LineSortMode
import com.wanbaohe.core.text.batch.TextBatchProcessor
import com.wanbaohe.core.text.batch.TextCaseMode
import com.wanbaohe.core.text.batch.TextStatsCalculator
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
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

    // 清理选项（可多选组合）
    var dedupeEnabled by rememberSaveable { mutableStateOf(true) }
    var collapseSpacesEnabled by rememberSaveable { mutableStateOf(false) }
    var removeBlankEnabled by rememberSaveable { mutableStateOf(true) }
    var trimLinesEnabled by rememberSaveable { mutableStateOf(false) }
    var addLineNumbersEnabled by rememberSaveable { mutableStateOf(false) }
    var ignoreCaseDedupe by rememberSaveable { mutableStateOf(false) }

    // 排序与大小写（可单选，再次点击取消）
    var selectedSortMode by rememberSaveable { mutableStateOf<LineSortMode?>(null) }
    var selectedCaseMode by rememberSaveable { mutableStateOf<TextCaseMode?>(null) }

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

    val hasAnyTransform = dedupeEnabled ||
        collapseSpacesEnabled ||
        removeBlankEnabled ||
        trimLinesEnabled ||
        addLineNumbersEnabled ||
        selectedSortMode != null ||
        selectedCaseMode != null

    val selectHint = stringResource(R.string.text_studio_batch_select_hint)

    // 1. 顶部 6 项统计卡片
    StudioSectionCard(verticalSpacing = 14.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BatchMetricCell(
                label = stringResource(R.string.text_studio_stat_chars),
                value = formatGroupedNumber(stats.chars),
                emphasized = true,
                modifier = Modifier.weight(1f),
            )
            BatchMetricCell(
                label = stringResource(R.string.text_studio_stat_words),
                value = formatGroupedNumber(stats.words),
                emphasized = true,
                modifier = Modifier.weight(1f),
            )
            BatchMetricCell(
                label = stringResource(R.string.text_studio_stat_lines),
                value = formatGroupedNumber(stats.lines),
                emphasized = true,
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BatchMetricCell(
                label = stringResource(R.string.text_studio_stat_bytes),
                value = formatGroupedNumber(stats.utf8Bytes),
                emphasized = false,
                modifier = Modifier.weight(1f),
            )
            BatchMetricCell(
                label = stringResource(R.string.text_studio_stat_cjk),
                value = formatGroupedNumber(stats.cjkChars),
                emphasized = false,
                modifier = Modifier.weight(1f),
            )
            BatchMetricCell(
                label = stringResource(R.string.text_studio_stat_tokens),
                value = formatGroupedNumber(stats.estimatedTokens),
                emphasized = false,
                modifier = Modifier.weight(1f),
            )
        }
    }

    // 2. 多行文本输入卡片
    StudioSectionCard {
        StudioCardHeader(title = stringResource(R.string.text_studio_batch_placeholder)) {
            if (lastSnapshot != null) {
                StudioCircleIconButton(
                    icon = Icons.Outlined.LineUndo,
                    contentDescription = stringResource(R.string.text_studio_undo),
                    onClick = {
                        lastSnapshot?.let { prev ->
                            inputState.replaceAll(prev)
                            lastSnapshot = null
                        }
                    },
                )
            }
            StudioCircleIconButton(
                icon = Icons.Outlined.LineContentPaste,
                contentDescription = stringResource(R.string.text_studio_paste),
                onClick = { component.readClipboardText()?.let { inputState.replaceAll(it) } },
            )
            StudioCircleIconButton(
                icon = Icons.Outlined.LineClear,
                contentDescription = stringResource(R.string.clear),
                enabled = inputState.text.isNotEmpty(),
                onClick = {
                    inputState.replaceAll("")
                    lastSnapshot = null
                },
            )
        }

        StudioCodeEditorField(
            state = inputState,
            placeholder = stringResource(R.string.text_studio_batch_placeholder),
            lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 5, maxHeightInLines = 12),
        )
    }

    // 3. 「清理」卡片（多选组合 + 忽略大小写开关）
    StudioSectionCard {
        StudioCardHeader(title = stringResource(R.string.text_studio_batch_cleanup_title)) {
            StudioLabelSwitch(
                label = stringResource(R.string.text_studio_ignore_case),
                checked = ignoreCaseDedupe,
                onCheckedChange = { ignoreCaseDedupe = it },
            )
        }

        FlexBox(
            modifier = Modifier.fillMaxWidth(),
            config = {
                wrap(FlexWrap.Wrap)
                columnGap(8.dp)
                rowGap(8.dp)
            },
        ) {
            StudioPillChip(
                selected = dedupeEnabled,
                label = stringResource(R.string.text_studio_dedupe),
                leadingIcon = Icons.Outlined.LineCopy,
                onClick = { dedupeEnabled = !dedupeEnabled },
            )
            StudioPillChip(
                selected = collapseSpacesEnabled,
                label = stringResource(R.string.text_studio_batch_collapse_spaces),
                leadingIcon = Icons.Outlined.LineFormatClear,
                onClick = { collapseSpacesEnabled = !collapseSpacesEnabled },
            )
            StudioPillChip(
                selected = removeBlankEnabled,
                label = stringResource(R.string.text_studio_remove_blank),
                leadingIcon = Icons.Outlined.LineFormatLineSpacing,
                onClick = { removeBlankEnabled = !removeBlankEnabled },
            )
            StudioPillChip(
                selected = trimLinesEnabled,
                label = stringResource(R.string.text_studio_trim_lines),
                leadingIcon = Icons.Outlined.LineShortText,
                onClick = { trimLinesEnabled = !trimLinesEnabled },
            )
            StudioPillChip(
                selected = addLineNumbersEnabled,
                label = stringResource(R.string.text_studio_add_line_numbers),
                leadingIcon = Icons.Outlined.LineNumbers,
                onClick = { addLineNumbersEnabled = !addLineNumbersEnabled },
            )
        }
    }

    // 4. 「排序」卡片（可取消单选）
    val ascLabel = stringResource(R.string.text_studio_sort_asc)
    val descLabel = stringResource(R.string.text_studio_sort_desc)
    val naturalLabel = stringResource(R.string.text_studio_sort_natural)
    val lengthLabel = stringResource(R.string.text_studio_sort_length)
    val reverseLabel = stringResource(R.string.text_studio_sort_reverse)

    StudioSectionCard {
        StudioCardHeader(title = stringResource(R.string.text_studio_batch_sort_title))
        FlexBox(
            modifier = Modifier.fillMaxWidth(),
            config = {
                wrap(FlexWrap.Wrap)
                columnGap(8.dp)
                rowGap(8.dp)
            },
        ) {
            LineSortMode.entries.forEach { mode ->
                val label = when (mode) {
                    LineSortMode.ASC -> ascLabel
                    LineSortMode.DESC -> descLabel
                    LineSortMode.NATURAL_ASC -> naturalLabel
                    LineSortMode.LENGTH_ASC -> lengthLabel
                    LineSortMode.REVERSE -> reverseLabel
                }
                val selected = selectedSortMode == mode
                StudioPillChip(
                    selected = selected,
                    label = label,
                    leadingIcon = if (selected) Icons.Outlined.LineSort else null,
                    onClick = { selectedSortMode = if (selected) null else mode },
                )
            }
        }
    }

    // 5. 「大小写转换」卡片（可取消单选）
    StudioSectionCard {
        StudioCardHeader(title = stringResource(R.string.text_studio_apply_case))
        FlexBox(
            modifier = Modifier.fillMaxWidth(),
            config = {
                wrap(FlexWrap.Wrap)
                columnGap(8.dp)
                rowGap(8.dp)
            },
        ) {
            TextCaseMode.entries.forEach { mode ->
                val label = when (mode) {
                    TextCaseMode.UPPER -> "UPPER"
                    TextCaseMode.LOWER -> "lower"
                    TextCaseMode.TITLE -> "Title"
                    TextCaseMode.CAMEL -> "camelCase"
                    TextCaseMode.SNAKE -> "snake_case"
                    TextCaseMode.KEBAB -> "kebab-case"
                }
                val selected = selectedCaseMode == mode
                StudioPillChip(
                    selected = selected,
                    label = label,
                    onClick = { selectedCaseMode = if (selected) null else mode },
                )
            }
        }
    }

    // 6. 底部通栏胶囊主按钮「⚡ 应用转换」
    val hasInput = inputState.text.isNotEmpty()
    StudioPrimaryButton(
        icon = Icons.Outlined.LineFlashOn,
        label = stringResource(R.string.text_studio_batch_apply_transform),
        enabled = hasInput,
        onClick = {
            if (!hasAnyTransform) {
                AppToastHost.showToast(selectHint)
                return@StudioPrimaryButton
            }
            val raw = inputState.text.toString()
            if (raw.isEmpty()) return@StudioPrimaryButton
            lastSnapshot = raw
            scope.launch {
                val out = withContext(Dispatchers.Default) {
                    TextBatchProcessor.applyPipeline(
                        input = raw,
                        trimLines = trimLinesEnabled,
                        collapseSpaces = collapseSpacesEnabled,
                        removeBlankLines = removeBlankEnabled,
                        deduplicate = dedupeEnabled,
                        ignoreCaseDedupe = ignoreCaseDedupe,
                        sortMode = selectedSortMode,
                        caseMode = selectedCaseMode,
                        addLineNumbers = addLineNumbersEnabled,
                    )
                }
                inputState.replaceAll(out)
            }
        },
        modifier = Modifier.fillMaxWidth(),
    )

    // 7. 轻量复制/分享/撤销快捷栏
    GlassSurface(
        style = GlassStyle.Thin,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = ThemeCorners(16.dp),
        borderWidth = 0.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StudioQuickActionItem(
                icon = Icons.Outlined.LineCopy,
                label = stringResource(R.string.copy),
                enabled = inputState.text.isNotBlank(),
                onClick = { component.copyText(inputState.text.toString()) },
                modifier = Modifier.weight(1f),
            )
            StudioQuickActionItem(
                icon = Icons.Outlined.LineShare,
                label = stringResource(R.string.text_studio_share),
                enabled = inputState.text.isNotBlank(),
                onClick = { component.shareText(inputState.text.toString()) },
                modifier = Modifier.weight(1f),
            )
            StudioQuickActionItem(
                icon = Icons.Outlined.LineUndo,
                label = stringResource(R.string.text_studio_undo),
                enabled = lastSnapshot != null,
                onClick = {
                    lastSnapshot?.let { prev ->
                        inputState.replaceAll(prev)
                        lastSnapshot = null
                    }
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun BatchMetricCell(
    label: String,
    value: String,
    emphasized: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = if (emphasized) {
                MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
            } else {
                MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
            },
            color = if (emphasized) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
