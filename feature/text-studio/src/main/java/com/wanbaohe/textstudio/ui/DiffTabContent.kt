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

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClear
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCompareArrows
import com.t8rin.imagetoolbox.core.resources.icons.line.LineContentPaste
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFileOpen
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSwapVert
import com.wanbaohe.core.text.diff.DiffLine
import com.wanbaohe.core.text.diff.DiffLineKind
import com.wanbaohe.core.text.diff.DiffOptions
import com.wanbaohe.core.text.diff.TextDiffEngine
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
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

    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val addedFg = if (isDark) Color(0xFF81C784) else Color(0xFF1B5E20)
    val removedFg = if (isDark) Color(0xFFEF9A9A) else Color(0xFFB71C1C)

    val cacheWindow = remember { LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 0.3f) }

    LazyColumn(
        modifier = modifier,
        cacheWindow = cacheWindow,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (inputsExpanded) {
            item(key = "diff_input_old") {
                DiffInputCard(
                    title = stringResource(R.string.text_studio_diff_old),
                    state = oldState,
                    onPaste = { component.readClipboardText()?.let { oldState.replaceAll(it) } },
                    onImport = { openOldLauncher.launch(arrayOf("text/*", "*/*")) },
                    onClear = { oldState.replaceAll("") },
                )
            }
            item(key = "diff_input_new") {
                DiffInputCard(
                    title = stringResource(R.string.text_studio_diff_new),
                    state = newState,
                    onPaste = { component.readClipboardText()?.let { newState.replaceAll(it) } },
                    onImport = { openNewLauncher.launch(arrayOf("text/*", "*/*")) },
                    onClear = { newState.replaceAll("") },
                )
            }
        }

        item(key = "diff_options") {
            StudioActionFlexRow {
                GlassFilterChip(
                    selected = ignoreCase,
                    onClick = { ignoreCase = !ignoreCase },
                    label = { Text(stringResource(R.string.text_studio_ignore_case)) },
                )
                GlassFilterChip(
                    selected = ignoreWhitespace,
                    onClick = { ignoreWhitespace = !ignoreWhitespace },
                    label = { Text(stringResource(R.string.text_studio_diff_ignore_ws)) },
                )
                GlassFilterChip(
                    selected = onlyChanges,
                    onClick = { onlyChanges = !onlyChanges },
                    label = { Text(stringResource(R.string.text_studio_diff_only_changes)) },
                )
            }
        }

        item(key = "diff_actions") {
            val hasChanges = diffResult != null &&
                (diffResult.addedCount > 0 || diffResult.removedCount > 0 ||
                    (diffResult.oldLineCount > 0 && diffResult.newLineCount > 0 &&
                        diffResult.oldHasTrailingNewline != diffResult.newHasTrailingNewline))

            StudioActionFlexRow {
                GlassButton(
                    onClick = ::runDiff,
                    enabled = oldState.text.isNotEmpty() || newState.text.isNotEmpty(),
                ) {
                    StudioButtonContent(Icons.Outlined.LineCompareArrows, stringResource(R.string.text_studio_diff_run))
                }
                GlassTonalButton(
                    onClick = {
                        val a = oldState.text.toString()
                        val b = newState.text.toString()
                        oldState.replaceAll(b)
                        newState.replaceAll(a)
                    },
                    enabled = oldState.text.isNotEmpty() || newState.text.isNotEmpty(),
                ) {
                    StudioButtonContent(Icons.Outlined.LineSwapVert, stringResource(R.string.text_studio_swap))
                }
                if (diffResult != null) {
                    GlassTonalButton(
                        onClick = { inputsExpanded = !inputsExpanded },
                    ) {
                        Text(
                            stringResource(
                                if (inputsExpanded) {
                                    R.string.text_studio_diff_hide_inputs
                                } else {
                                    R.string.text_studio_diff_show_inputs
                                }
                            )
                        )
                    }
                    if (hasChanges) {
                        GlassTonalButton(
                            onClick = {
                                val patch = TextDiffEngine.toUnifiedPatch(diffResult)
                                if (patch.isNotEmpty()) component.copyText(patch)
                            },
                        ) {
                            StudioButtonContent(Icons.Outlined.LineCopy, stringResource(R.string.text_studio_diff_copy_patch))
                        }
                        GlassTonalButton(
                            onClick = { exportDiffLauncher.launch("changes.diff") },
                        ) {
                            StudioButtonContent(Icons.Outlined.LineSave, stringResource(R.string.text_studio_diff_export))
                        }
                    }
                }
            }
        }

        val currentResult = diffResult
        if (currentResult != null) {
            item(key = "diff_summary") {
                val noDiff = currentResult.addedCount == 0 && currentResult.removedCount == 0
                GlassSurface(
                    style = GlassStyle.Thin,
                    color = if (noDiff) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    shape = ThemeCorners(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (noDiff) {
                            Text(
                                text = stringResource(R.string.text_studio_diff_identical),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        } else {
                            Text(
                                text = "+${currentResult.addedCount}",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = addedFg,
                            )
                            Text(
                                text = "-${currentResult.removedCount}",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = removedFg,
                            )
                            Text(
                                text = "=${currentResult.unchangedCount}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            itemsIndexed(
                items = displayedLines,
                key = { idx, line -> "${idx}_${line.kind.ordinal}_${line.oldLineNumber}_${line.newLineNumber}" },
            ) { _, line ->
                DiffLineRow(line = line, isDark = isDark)
            }
        }
    }
}

@Composable
private fun DiffInputCard(
    title: String,
    state: androidx.compose.foundation.text.input.TextFieldState,
    onPaste: () -> Unit,
    onImport: () -> Unit,
    onClear: () -> Unit,
) {
    GlassCard(
        style = GlassStyle.Thin,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    GlassIconButton(onClick = onPaste, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.LineContentPaste,
                            contentDescription = stringResource(R.string.text_studio_paste),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    GlassIconButton(onClick = onImport, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.LineFileOpen,
                            contentDescription = stringResource(R.string.text_studio_import_file),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    GlassIconButton(onClick = onClear, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.LineClear,
                            contentDescription = stringResource(R.string.clear),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
            GlassOutlinedTextField(
                state = state,
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 4, maxHeightInLines = 8),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun DiffLineRow(
    line: DiffLine,
    isDark: Boolean,
) {
    val lineBg = when (line.kind) {
        DiffLineKind.ADDED -> if (isDark) Color(0x334CAF50) else Color(0x242E7D32)
        DiffLineKind.REMOVED -> if (isDark) Color(0x33EF5350) else Color(0x24C62828)
        DiffLineKind.UNCHANGED -> Color.Transparent
    }
    val spanHighlightBg = when (line.kind) {
        DiffLineKind.ADDED -> if (isDark) Color(0x664CAF50) else Color(0x522E7D32)
        DiffLineKind.REMOVED -> if (isDark) Color(0x66EF5350) else Color(0x52C62828)
        DiffLineKind.UNCHANGED -> Color.Transparent
    }
    val prefix = when (line.kind) {
        DiffLineKind.ADDED -> "+"
        DiffLineKind.REMOVED -> "-"
        DiffLineKind.UNCHANGED -> " "
    }
    val prefixColor = when (line.kind) {
        DiffLineKind.ADDED -> if (isDark) Color(0xFF81C784) else Color(0xFF1B5E20)
        DiffLineKind.REMOVED -> if (isDark) Color(0xFFEF9A9A) else Color(0xFFB71C1C)
        DiffLineKind.UNCHANGED -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val annotated = remember(line.spans, spanHighlightBg) {
        buildAnnotatedString {
            for (span in line.spans) {
                if (span.emphasized && span.text.isNotEmpty()) {
                    withStyle(SpanStyle(background = spanHighlightBg, fontWeight = FontWeight.SemiBold)) {
                        append(span.text)
                    }
                } else {
                    append(span.text)
                }
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(lineBg, ThemeCorners(6.dp))
            .padding(horizontal = 6.dp, vertical = 3.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = line.oldLineNumber?.toString().orEmpty(),
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            modifier = Modifier.width(28.dp),
        )
        Text(
            text = line.newLineNumber?.toString().orEmpty(),
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            modifier = Modifier.width(28.dp),
        )
        Text(
            text = prefix,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
            ),
            color = prefixColor,
            modifier = Modifier.width(12.dp),
        )
        Text(
            text = annotated,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            softWrap = false,
        )
    }
}
