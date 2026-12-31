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

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCheckCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClear
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCompareArrows
import com.t8rin.imagetoolbox.core.resources.icons.line.LineContentPaste
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFileOpen
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRadioUnchecked
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSwapVert
import com.t8rin.imagetoolbox.core.resources.icons.line.LineUnfoldLess
import com.t8rin.imagetoolbox.core.resources.icons.line.LineUnfoldMore
import com.wanbaohe.core.text.diff.DiffLine
import com.wanbaohe.core.text.diff.DiffLineKind
import com.wanbaohe.core.text.diff.DiffOptions
import com.wanbaohe.core.text.diff.TextDiffEngine
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.textstudio.component.TextStudioComponent
import com.wanbaohe.textstudio.component.TextStudioUiState
import java.util.Objects
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun DiffTabContent(
    component: TextStudioComponent,
    state: TextStudioUiState,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val oldState = rememberTextFieldState()
    val newState = rememberTextFieldState()
    var ignoreCase by rememberSaveable { mutableStateOf(false) }
    var ignoreWhitespace by rememberSaveable { mutableStateOf(false) }
    var onlyChanges by rememberSaveable { mutableStateOf(false) }
    var inputsExpanded by rememberSaveable { mutableStateOf(true) }

    val oldText = oldState.text.toString()
    val newText = newState.text.toString()
    val currentFingerprint = remember(oldText, newText, ignoreCase, ignoreWhitespace) {
        Objects.hash(oldText, newText, ignoreCase, ignoreWhitespace)
    }
    val diffResult = state.diffResult

    // 输入、交换或对比选项变更时自动失效旧结果；仅切 Tab 回来时指纹一致则保留结果
    LaunchedEffect(currentFingerprint, state.diffFingerprint) {
        if (diffResult != null && state.diffFingerprint != currentFingerprint) {
            component.clearDiffResult()
        }
    }

    val openOldLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            component.readTextFromUri(uri) { oldState.replaceAll(it) }
        }
    }

    val openNewLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            component.readTextFromUri(uri) { newState.replaceAll(it) }
        }
    }

    val exportDiffLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/x-diff")
    ) { uri ->
        val res = diffResult
        if (uri != null && res != null) {
            val patch = TextDiffEngine.toUnifiedPatch(res)
            if (patch.isNotEmpty()) {
                component.exportTextToUri(uri, patch)
            }
        }
    }

    fun runDiff() {
        val snapOld = oldState.text.toString()
        val snapNew = newState.text.toString()
        val opts = DiffOptions(ignoreCase = ignoreCase, ignoreWhitespace = ignoreWhitespace)
        val fp = Objects.hash(snapOld, snapNew, ignoreCase, ignoreWhitespace)
        scope.launch {
            val computed = withContext(Dispatchers.Default) {
                TextDiffEngine.diff(snapOld, snapNew, opts)
            }
            component.updateDiffResult(computed, fp)
        }
    }

    val displayedLines = remember(diffResult, onlyChanges) {
        val res = diffResult ?: return@remember emptyList()
        if (onlyChanges) res.lines.filter { it.kind != DiffLineKind.UNCHANGED } else res.lines
    }

    val colorScheme = MaterialTheme.colorScheme
    val addedContainer = colorScheme.primaryContainer
    val addedOnContainer = colorScheme.onPrimaryContainer
    val addedFg = colorScheme.onPrimaryContainer
    val removedContainer = colorScheme.errorContainer
    val removedOnContainer = colorScheme.onErrorContainer
    val removedFg = colorScheme.error

    val cacheWindow = remember { LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 0.3f) }
    val hasAnyInput = oldState.text.isNotEmpty() || newState.text.isNotEmpty()

    LazyColumn(
        modifier = modifier,
        cacheWindow = cacheWindow,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (inputsExpanded) {
            item(key = "diff_input_old") {
                DiffInputCard(
                    title = stringResource(R.string.text_studio_diff_old),
                    state = oldState,
                    onPaste = { component.readClipboardText()?.let { oldState.replaceAll(it) } },
                    onClear = { oldState.replaceAll("") },
                    onImport = { openOldLauncher.launch(arrayOf("text/*", "*/*")) },
                )
            }

            item(key = "diff_swap") {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    StudioSecondaryPillButton(
                        icon = Icons.Outlined.LineSwapVert,
                        label = stringResource(R.string.text_studio_swap),
                        enabled = hasAnyInput,
                        onClick = {
                            val a = oldState.text.toString()
                            val b = newState.text.toString()
                            oldState.replaceAll(b)
                            newState.replaceAll(a)
                        },
                    )
                }
            }

            item(key = "diff_input_new") {
                DiffInputCard(
                    title = stringResource(R.string.text_studio_diff_new),
                    state = newState,
                    onPaste = { component.readClipboardText()?.let { newState.replaceAll(it) } },
                    onClear = { newState.replaceAll("") },
                    onImport = { openNewLauncher.launch(arrayOf("text/*", "*/*")) },
                    footerContent = {
                        DiffOptionChipsRow(
                            ignoreCase = ignoreCase,
                            ignoreWhitespace = ignoreWhitespace,
                            onlyChanges = onlyChanges,
                            onToggleIgnoreCase = { ignoreCase = !ignoreCase },
                            onToggleIgnoreWhitespace = { ignoreWhitespace = !ignoreWhitespace },
                            onToggleOnlyChanges = { onlyChanges = !onlyChanges },
                        )
                    },
                )
            }
        } else {
            item(key = "diff_options_collapsed") {
                DiffOptionChipsRow(
                    ignoreCase = ignoreCase,
                    ignoreWhitespace = ignoreWhitespace,
                    onlyChanges = onlyChanges,
                    onToggleIgnoreCase = { ignoreCase = !ignoreCase },
                    onToggleIgnoreWhitespace = { ignoreWhitespace = !ignoreWhitespace },
                    onToggleOnlyChanges = { onlyChanges = !onlyChanges },
                )
            }
        }

        item(key = "diff_run_cta") {
            StudioPrimaryButton(
                icon = Icons.Outlined.LineCompareArrows,
                label = stringResource(R.string.text_studio_diff_run),
                enabled = hasAnyInput,
                onClick = ::runDiff,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        val currentResult = diffResult
        if (currentResult != null) {
            val noDiff = currentResult.addedCount == 0 && currentResult.removedCount == 0
            val hasChanges = !noDiff ||
                (currentResult.oldLineCount > 0 && currentResult.newLineCount > 0 &&
                    currentResult.oldHasTrailingNewline != currentResult.newHasTrailingNewline)

            item(key = "diff_summary") {
                StudioSectionCard(verticalSpacing = 10.dp) {
                    StudioCardHeader(title = stringResource(R.string.text_studio_diff_result_title)) {
                        Text(
                            text = stringResource(
                                R.string.text_studio_diff_similarity,
                                currentResult.similarityPercent,
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        StudioCircleIconButton(
                            icon = if (inputsExpanded) {
                                Icons.Outlined.LineUnfoldLess
                            } else {
                                Icons.Outlined.LineUnfoldMore
                            },
                            contentDescription = stringResource(
                                if (inputsExpanded) {
                                    R.string.text_studio_diff_hide_inputs
                                } else {
                                    R.string.text_studio_diff_show_inputs
                                }
                            ),
                            onClick = { inputsExpanded = !inputsExpanded },
                        )
                        if (hasChanges) {
                            StudioCircleIconButton(
                                icon = Icons.Outlined.LineCopy,
                                contentDescription = stringResource(R.string.text_studio_diff_copy_patch),
                                onClick = {
                                    val patch = TextDiffEngine.toUnifiedPatch(currentResult)
                                    if (patch.isNotEmpty()) component.copyText(patch)
                                },
                            )
                            StudioCircleIconButton(
                                icon = Icons.Outlined.LineSave,
                                contentDescription = stringResource(R.string.text_studio_diff_export),
                                onClick = { exportDiffLauncher.launch("changes.diff") },
                            )
                        }
                    }

                    if (noDiff) {
                        GlassSurface(
                            style = GlassStyle.Thin,
                            color = colorScheme.primaryContainer,
                            shape = ThemeCorners(12.dp),
                            borderWidth = 0.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = stringResource(R.string.text_studio_diff_identical),
                                style = MaterialTheme.typography.labelLarge,
                                color = colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "+${currentResult.addedCount}",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = addedFg,
                            )
                            Text(
                                text = stringResource(R.string.text_studio_diff_added_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 3.dp),
                            )
                            Text(
                                text = "·",
                                style = MaterialTheme.typography.titleMedium,
                                color = colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 1.dp),
                            )
                            Text(
                                text = "-${currentResult.removedCount}",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = removedFg,
                            )
                            Text(
                                text = stringResource(R.string.text_studio_diff_removed_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 3.dp),
                            )
                        }
                    }
                }
            }

            itemsIndexed(
                items = displayedLines,
                key = { idx, line -> "${idx}_${line.kind.ordinal}_${line.oldLineNumber}_${line.newLineNumber}" },
                contentType = { _, line -> line.kind },
            ) { idx, line ->
                DiffLineRow(
                    displayIndex = idx + 1,
                    line = line,
                    addedContainer = addedContainer,
                    addedOnContainer = addedOnContainer,
                    addedFg = addedFg,
                    removedContainer = removedContainer,
                    removedOnContainer = removedOnContainer,
                    removedFg = removedFg,
                )
            }
        }
    }
}

@Composable
private fun DiffOptionChipsRow(
    ignoreCase: Boolean,
    ignoreWhitespace: Boolean,
    onlyChanges: Boolean,
    onToggleIgnoreCase: () -> Unit,
    onToggleIgnoreWhitespace: () -> Unit,
    onToggleOnlyChanges: () -> Unit,
) {
    FlexBox(
        modifier = Modifier.fillMaxWidth(),
        config = {
            wrap(FlexWrap.Wrap)
            columnGap(8.dp)
            rowGap(8.dp)
        },
    ) {
        StudioPillChip(
            selected = ignoreCase,
            label = stringResource(R.string.text_studio_ignore_case),
            leadingIcon = if (ignoreCase) {
                Icons.Outlined.LineCheckCircleOutline
            } else {
                Icons.Outlined.LineRadioUnchecked
            },
            onClick = onToggleIgnoreCase,
        )
        StudioPillChip(
            selected = ignoreWhitespace,
            label = stringResource(R.string.text_studio_diff_ignore_ws),
            leadingIcon = if (ignoreWhitespace) {
                Icons.Outlined.LineCheckCircleOutline
            } else {
                Icons.Outlined.LineRadioUnchecked
            },
            onClick = onToggleIgnoreWhitespace,
        )
        StudioPillChip(
            selected = onlyChanges,
            label = stringResource(R.string.text_studio_diff_only_changes),
            leadingIcon = if (onlyChanges) {
                Icons.Outlined.LineCheckCircleOutline
            } else {
                Icons.Outlined.LineRadioUnchecked
            },
            onClick = onToggleOnlyChanges,
        )
    }
}

@Composable
private fun DiffInputCard(
    title: String,
    state: TextFieldState,
    onPaste: () -> Unit,
    onClear: () -> Unit,
    onImport: () -> Unit,
    footerContent: (@Composable () -> Unit)? = null,
) {
    StudioSectionCard(verticalSpacing = 10.dp) {
        StudioCardHeader(title = title) {
            StudioCircleIconButton(
                icon = Icons.Outlined.LineContentPaste,
                contentDescription = stringResource(R.string.text_studio_paste),
                onClick = onPaste,
            )
            StudioCircleIconButton(
                icon = Icons.Outlined.LineClear,
                contentDescription = stringResource(R.string.clear),
                enabled = state.text.isNotEmpty(),
                onClick = onClear,
            )
            StudioCircleIconButton(
                icon = Icons.Outlined.LineFileOpen,
                contentDescription = stringResource(R.string.text_studio_import_file),
                onClick = onImport,
            )
        }
        StudioCodeEditorField(
            state = state,
            lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 4, maxHeightInLines = 8),
        )
        footerContent?.invoke()
    }
}

@Composable
private fun DiffLineRow(
    displayIndex: Int,
    line: DiffLine,
    addedContainer: Color,
    addedOnContainer: Color,
    addedFg: Color,
    removedContainer: Color,
    removedOnContainer: Color,
    removedFg: Color,
) {
    val lineColor = when (line.kind) {
        DiffLineKind.ADDED -> addedContainer
        DiffLineKind.REMOVED -> removedContainer
        DiffLineKind.UNCHANGED -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val spanHighlightBg = when (line.kind) {
        DiffLineKind.ADDED -> addedContainer
        DiffLineKind.REMOVED -> removedContainer
        DiffLineKind.UNCHANGED -> Color.Transparent
    }
    val spanHighlightFg = when (line.kind) {
        DiffLineKind.ADDED -> addedOnContainer
        DiffLineKind.REMOVED -> removedOnContainer
        DiffLineKind.UNCHANGED -> MaterialTheme.colorScheme.onSurface
    }
    val prefix = when (line.kind) {
        DiffLineKind.ADDED -> "+"
        DiffLineKind.REMOVED -> "-"
        DiffLineKind.UNCHANGED -> " "
    }
    val prefixColor = when (line.kind) {
        DiffLineKind.ADDED -> addedFg
        DiffLineKind.REMOVED -> removedFg
        DiffLineKind.UNCHANGED -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val annotated = remember(line.spans, spanHighlightBg, spanHighlightFg) {
        buildAnnotatedString {
            for (span in line.spans) {
                if (span.emphasized && span.text.isNotEmpty()) {
                    withStyle(
                        SpanStyle(
                            background = spanHighlightBg,
                            color = spanHighlightFg,
                            fontWeight = FontWeight.SemiBold,
                        )
                    ) {
                        append(span.text)
                    }
                } else {
                    append(span.text)
                }
            }
        }
    }

    GlassSurface(
        style = if (line.kind == DiffLineKind.UNCHANGED) GlassStyle.Thin else GlassStyle.Regular,
        color = lineColor,
        shape = ThemeCorners(10.dp),
        borderWidth = 0.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = displayIndex.toString(),
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                modifier = Modifier.width(24.dp),
            )
            Text(
                text = prefix,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 19.sp,
                ),
                color = prefixColor,
                modifier = Modifier.width(12.dp),
            )
            Text(
                text = annotated,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.Monospace,
                    lineHeight = 19.sp,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                softWrap = false,
            )
        }
    }
}
