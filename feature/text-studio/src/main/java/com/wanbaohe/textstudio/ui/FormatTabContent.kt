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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAutoFix
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCheckCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClear
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCodeEditor
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCompress
import com.t8rin.imagetoolbox.core.resources.icons.line.LineContentPaste
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFileOpen
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSwapHoriz
import com.wanbaohe.core.text.format.IndentStyle
import com.wanbaohe.core.text.format.JsonFormatter
import com.wanbaohe.core.text.format.TextFormatResult
import com.wanbaohe.core.text.format.YamlFormatter
import com.wanbaohe.core.ui.widget.controls.selection.DataSelector
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.textstudio.component.FormatToolMode
import com.wanbaohe.textstudio.component.TextStudioComponent
import com.wanbaohe.textstudio.component.TextStudioTab
import com.wanbaohe.textstudio.component.TextStudioUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun FormatTabContent(
    component: TextStudioComponent,
    state: TextStudioUiState,
) {
    val scope = rememberCoroutineScope()
    val inputState = rememberTextFieldState(initialText = state.initialText)
    var mode by rememberSaveable { mutableStateOf(FormatToolMode.JSON) }
    var indent by rememberSaveable { mutableStateOf(IndentStyle.TWO_SPACES) }
    var sortKeys by rememberSaveable { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val pendingInject = state.pendingClipboardInject
    LaunchedEffect(pendingInject?.version) {
        if (pendingInject != null && pendingInject.targetTab == TextStudioTab.FORMAT) {
            inputState.replaceAll(pendingInject.text)
            errorMessage = null
            statusMessage = null
            component.consumeClipboardInject(pendingInject.version)
        }
    }

    val openFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            component.readTextFromUri(uri) { text ->
                inputState.replaceAll(text)
                errorMessage = null
                statusMessage = null
            }
        }
    }

    val validStatus = stringResource(R.string.text_studio_format_valid)
    val lineColFormat = stringResource(R.string.text_studio_error_line_col)

    fun applyTransform(block: (String) -> TextFormatResult, replaceInput: Boolean = true) {
        val raw = inputState.text.toString()
        scope.launch {
            val result = withContext(Dispatchers.Default) { block(raw) }
            when (result) {
                is TextFormatResult.Success -> {
                    if (replaceInput) inputState.replaceAll(result.text)
                    errorMessage = null
                    statusMessage = validStatus
                }

                is TextFormatResult.Error -> {
                    statusMessage = null
                    errorMessage = if (result.line != null && result.column != null) {
                        String.format(lineColFormat, result.line, result.column, result.message)
                    } else {
                        result.message
                    }
                }
            }
        }
    }

    DataSelector(
        value = mode,
        onValueChange = {
            mode = it
            errorMessage = null
            statusMessage = null
        },
        entries = FormatToolMode.entries,
        title = null,
        titleIcon = null,
        itemContentText = { it.name },
        canExpand = false,
        wrapItems = true,
        behaveAsContainer = false,
        contentPadding = PaddingValues(0.dp),
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val twoLabel = stringResource(R.string.text_studio_indent_2)
        val fourLabel = stringResource(R.string.text_studio_indent_4)
        val tabLabel = stringResource(R.string.text_studio_indent_tab)
        DataSelector(
            value = indent,
            onValueChange = { indent = it },
            entries = IndentStyle.entries,
            title = null,
            titleIcon = null,
            itemContentText = {
                when (it) {
                    IndentStyle.TWO_SPACES -> twoLabel
                    IndentStyle.FOUR_SPACES -> fourLabel
                    IndentStyle.TAB -> tabLabel
                }
            },
            canExpand = false,
            wrapItems = true,
            behaveAsContainer = false,
            contentPadding = PaddingValues(0.dp),
            modifier = Modifier.weight(1f),
        )
        if (mode == FormatToolMode.JSON) {
            GlassFilterChip(
                selected = sortKeys,
                onClick = { sortKeys = !sortKeys },
                label = { Text(stringResource(R.string.text_studio_sort_keys)) },
            )
        }
    }

    GlassOutlinedTextField(
        state = inputState,
        label = { Text(stringResource(R.string.text_studio_input_placeholder)) },
        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
        lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 7, maxHeightInLines = 16),
        isError = errorMessage != null,
        modifier = Modifier.fillMaxWidth(),
    )

    StudioErrorBanner(errorMessage)
    if (statusMessage != null && errorMessage == null) {
        GlassSurface(
            style = GlassStyle.Thin,
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = ThemeCorners(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineCheckCircleOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = statusMessage.orEmpty(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
    }

    StudioActionFlexRow {
        GlassButton(
            onClick = {
                applyTransform({ raw ->
                    when (mode) {
                        FormatToolMode.JSON -> JsonFormatter.format(raw, indent = indent, sortKeys = sortKeys)
                        FormatToolMode.YAML -> YamlFormatter.format(raw, indentSpaces = indent.spaceWidth)
                    }
                })
            },
            enabled = inputState.text.isNotBlank(),
        ) {
            StudioButtonContent(Icons.Outlined.LineAutoFix, stringResource(R.string.text_studio_format))
        }
        if (mode == FormatToolMode.JSON) {
            GlassTonalButton(
                onClick = { applyTransform(JsonFormatter::minify) },
                enabled = inputState.text.isNotBlank(),
            ) {
                StudioButtonContent(Icons.Outlined.LineCompress, stringResource(R.string.text_studio_minify))
            }
            GlassTonalButton(
                onClick = {
                    applyTransform({ raw -> JsonFormatter.toYaml(raw, indent.spaceWidth) })
                    mode = FormatToolMode.YAML
                },
                enabled = inputState.text.isNotBlank(),
            ) {
                StudioButtonContent(Icons.Outlined.LineSwapHoriz, stringResource(R.string.text_studio_to_yaml))
            }
            GlassTonalButton(
                onClick = { applyTransform(JsonFormatter::escape) },
                enabled = inputState.text.isNotBlank(),
            ) {
                StudioButtonContent(Icons.Outlined.LineAutoFix, stringResource(R.string.text_studio_escape))
            }
            GlassTonalButton(
                onClick = { applyTransform(JsonFormatter::unescape) },
                enabled = inputState.text.isNotBlank(),
            ) {
                StudioButtonContent(Icons.Outlined.LineAutoFix, stringResource(R.string.text_studio_unescape))
            }
        } else {
            GlassTonalButton(
                onClick = {
                    applyTransform({ raw -> YamlFormatter.toJson(raw, indent = indent, sortKeys = sortKeys) })
                    mode = FormatToolMode.JSON
                },
                enabled = inputState.text.isNotBlank(),
            ) {
                StudioButtonContent(Icons.Outlined.LineSwapHoriz, stringResource(R.string.text_studio_to_json))
            }
        }
    }

    StudioActionFlexRow {
        GlassTonalButton(
            onClick = {
                component.readClipboardText()?.let {
                    inputState.replaceAll(it)
                    errorMessage = null
                    statusMessage = null
                }
            },
        ) {
            StudioButtonContent(Icons.Outlined.LineContentPaste, stringResource(R.string.text_studio_paste))
        }
        GlassTonalButton(
            onClick = { openFileLauncher.launch(arrayOf("text/*", "application/json", "*/*")) },
        ) {
            StudioButtonContent(Icons.Outlined.LineFileOpen, stringResource(R.string.text_studio_import_file))
        }
        GlassTonalButton(
            onClick = { component.copyText(inputState.text.toString()) },
            enabled = inputState.text.isNotBlank(),
        ) {
            StudioButtonContent(Icons.Outlined.LineCopy, stringResource(R.string.copy))
        }
        GlassTonalButton(
            onClick = {
                val ext = if (mode == FormatToolMode.JSON) "json" else "yaml"
                component.openInCodeEditor(inputState.text.toString(), ext)
            },
            enabled = inputState.text.isNotBlank(),
        ) {
            StudioButtonContent(Icons.Outlined.LineCodeEditor, stringResource(R.string.text_studio_open_code_editor))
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
                errorMessage = null
                statusMessage = null
            },
            enabled = inputState.text.isNotEmpty(),
        ) {
            StudioButtonContent(Icons.Outlined.LineClear, stringResource(R.string.clear))
        }
    }
}
