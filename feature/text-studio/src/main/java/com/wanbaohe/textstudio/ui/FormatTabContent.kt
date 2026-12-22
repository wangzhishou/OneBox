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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.Check
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAutoFix
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCheckCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClear
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCodeEditor
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCompress
import com.t8rin.imagetoolbox.core.resources.icons.line.LineContentPaste
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDataObject
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFileOpen
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSwapHoriz
import com.wanbaohe.core.text.format.IndentStyle
import com.wanbaohe.core.text.format.JsonFormatter
import com.wanbaohe.core.text.format.TextFormatResult
import com.wanbaohe.core.text.format.YamlFormatter
import com.wanbaohe.core.ui.widget.glass.GlassSegmentedButtonRow
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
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
    var indent by rememberSaveable { mutableStateOf(IndentStyle.FOUR_SPACES) }
    var sortKeys by rememberSaveable { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    // 产生当前横幅时的输入快照:输入一旦变化,旧报错/旧「有效」提示即失效清除。
    var messageAnchor by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        snapshotFlow { inputState.text.toString() }.collect { text ->
            if (text != messageAnchor) {
                errorMessage = null
                statusMessage = null
            }
        }
    }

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

    fun applyTransform(block: (String) -> TextFormatResult, onSuccessMode: FormatToolMode? = null) {
        val raw = inputState.text.toString()
        scope.launch {
            val result = withContext(Dispatchers.Default) { block(raw) }
            when (result) {
                is TextFormatResult.Success -> {
                    inputState.replaceAll(result.text)
                    if (onSuccessMode != null) mode = onSuccessMode
                    errorMessage = null
                    statusMessage = validStatus
                    messageAnchor = inputState.text.toString()
                }

                is TextFormatResult.Error -> {
                    statusMessage = null
                    errorMessage = if (result.line != null && result.column != null) {
                        String.format(lineColFormat, result.line, result.column, result.message)
                    } else {
                        result.message
                    }
                    messageAnchor = raw
                }
            }
        }
    }

    // 1. 顶部 JSON / YAML 分段胶囊
    GlassSegmentedButtonRow(
        options = FormatToolMode.entries,
        selectedOption = mode,
        onOptionSelected = {
            mode = it
            errorMessage = null
            statusMessage = null
        },
        rowShape = ThemeCorners(50),
        buttonShape = ThemeCorners(50),
        rowBorderWidth = 0.dp,
        buttonBorderWidth = 0.dp,
        buttonHeight = 42.dp,
        selectedIcon = {
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
        },
        label = {
            Text(
                text = it.name,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        modifier = Modifier.fillMaxWidth(),
    )

    // 2. 缩进选择 + 键排序开关
    val twoLabel = stringResource(R.string.text_studio_indent_2)
    val fourLabel = stringResource(R.string.text_studio_indent_4)
    val tabLabel = stringResource(R.string.text_studio_indent_tab)

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FlexBox(
            modifier = Modifier.weight(1f),
            config = {
                wrap(FlexWrap.Wrap)
                columnGap(6.dp)
                rowGap(6.dp)
            },
        ) {
            IndentStyle.entries.forEach { styleOption ->
                val label = when (styleOption) {
                    IndentStyle.TWO_SPACES -> twoLabel
                    IndentStyle.FOUR_SPACES -> fourLabel
                    IndentStyle.TAB -> tabLabel
                }
                StudioPillChip(
                    selected = indent == styleOption,
                    label = label,
                    onClick = { indent = styleOption },
                )
            }
        }
        if (mode == FormatToolMode.JSON) {
            StudioLabelSwitch(
                label = stringResource(R.string.text_studio_sort_keys),
                checked = sortKeys,
                onCheckedChange = { sortKeys = it },
            )
        }
    }

    // 3. 输入卡片（内嵌等宽代码区 + 语法着色 + 右下角实时字数）
    val palette = rememberStudioSyntaxPalette()
    val syntaxTransformation = remember(mode, palette) {
        createFormatSyntaxTransformation(isJson = mode == FormatToolMode.JSON, palette = palette)
    }
    val hasContent = inputState.text.isNotBlank()
    val charCount = inputState.text.length

    StudioSectionCard {
        StudioCardHeader(title = stringResource(R.string.text_studio_input_title)) {
            StudioCircleIconButton(
                icon = Icons.Outlined.LineContentPaste,
                contentDescription = stringResource(R.string.text_studio_paste),
                onClick = {
                    component.readClipboardText()?.let {
                        inputState.replaceAll(it)
                        errorMessage = null
                        statusMessage = null
                    }
                },
            )
            StudioCircleIconButton(
                icon = Icons.Outlined.LineClear,
                contentDescription = stringResource(R.string.clear),
                enabled = inputState.text.isNotEmpty(),
                onClick = {
                    inputState.replaceAll("")
                    errorMessage = null
                    statusMessage = null
                },
            )
        }

        val charCountText = if (charCount > 0) {
            stringResource(R.string.text_studio_char_count, formatGroupedNumber(charCount))
        } else {
            null
        }
        StudioCodeEditorField(
            state = inputState,
            placeholder = stringResource(R.string.text_studio_input_placeholder),
            lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 7, maxHeightInLines = 16),
            isError = errorMessage != null,
            outputTransformation = syntaxTransformation,
            footerText = charCountText,
        )
    }

    // 错误与语法有效状态
    StudioErrorBanner(errorMessage)
    if (statusMessage != null && errorMessage == null) {
        GlassSurface(
            style = GlassStyle.Thin,
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = ThemeCorners(14.dp),
            borderWidth = 0.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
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

    // 4. 主操作通栏胶囊 + 双列次操作胶囊
    StudioPrimaryButton(
        icon = Icons.Outlined.LineDataObject,
        label = stringResource(R.string.text_studio_format),
        enabled = hasContent,
        onClick = {
            applyTransform({ raw ->
                when (mode) {
                    FormatToolMode.JSON -> JsonFormatter.format(raw, indent = indent, sortKeys = sortKeys)
                    FormatToolMode.YAML -> YamlFormatter.format(raw, indentSpaces = indent.spaceWidth)
                }
            })
        },
        modifier = Modifier.fillMaxWidth(),
    )

    if (mode == FormatToolMode.JSON) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            StudioSecondaryPillButton(
                icon = Icons.Outlined.LineCompress,
                label = stringResource(R.string.text_studio_minify),
                enabled = hasContent,
                onClick = { applyTransform(JsonFormatter::minify) },
                modifier = Modifier.weight(1f),
            )
            StudioSecondaryPillButton(
                icon = Icons.Outlined.LineSwapHoriz,
                label = stringResource(R.string.text_studio_to_yaml),
                enabled = hasContent,
                onClick = {
                    applyTransform(
                        block = { raw -> JsonFormatter.toYaml(raw, indent.spaceWidth) },
                        onSuccessMode = FormatToolMode.YAML,
                    )
                },
                modifier = Modifier.weight(1f),
            )
        }
    } else {
        StudioSecondaryPillButton(
            icon = Icons.Outlined.LineSwapHoriz,
            label = stringResource(R.string.text_studio_to_json),
            enabled = hasContent,
            onClick = {
                applyTransform(
                    block = { raw -> YamlFormatter.toJson(raw, indent = indent, sortKeys = sortKeys) },
                    onSuccessMode = FormatToolMode.JSON,
                )
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }

    // 5. 底部「文本处理」卡片（转义 / 反转义 / 代码编辑器 + 粘贴 / 导入文件 / 复制 / 分享）
    StudioSectionCard {
        StudioCardHeader(title = stringResource(R.string.text_studio_text_processing))

        FlexBox(
            modifier = Modifier.fillMaxWidth(),
            config = {
                wrap(FlexWrap.Wrap)
                columnGap(8.dp)
                rowGap(8.dp)
            },
        ) {
            if (mode == FormatToolMode.JSON) {
                StudioSecondaryPillButton(
                    icon = Icons.Outlined.LineAutoFix,
                    label = stringResource(R.string.text_studio_escape),
                    enabled = hasContent,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    style = GlassStyle.Thin,
                    onClick = { applyTransform(JsonFormatter::escape) },
                )
                StudioSecondaryPillButton(
                    icon = Icons.Outlined.LineAutoFix,
                    label = stringResource(R.string.text_studio_unescape),
                    enabled = hasContent,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    style = GlassStyle.Thin,
                    onClick = { applyTransform(JsonFormatter::unescape) },
                )
            }
            StudioSecondaryPillButton(
                icon = Icons.Outlined.LineCodeEditor,
                label = stringResource(R.string.text_studio_open_code_editor),
                enabled = hasContent,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
                style = GlassStyle.Thin,
                onClick = {
                    val ext = if (mode == FormatToolMode.JSON) "json" else "yaml"
                    component.openInCodeEditor(inputState.text.toString(), ext)
                },
            )
        }

        GlassSurface(
            style = GlassStyle.Thin,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = ThemeCorners(14.dp),
            borderWidth = 0.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StudioQuickActionItem(
                    icon = Icons.Outlined.LineContentPaste,
                    label = stringResource(R.string.text_studio_paste),
                    onClick = {
                        component.readClipboardText()?.let {
                            inputState.replaceAll(it)
                            errorMessage = null
                            statusMessage = null
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
                StudioQuickActionItem(
                    icon = Icons.Outlined.LineFileOpen,
                    label = stringResource(R.string.text_studio_import_file),
                    onClick = { openFileLauncher.launch(arrayOf("text/*", "application/json", "*/*")) },
                    modifier = Modifier.weight(1f),
                )
                StudioQuickActionItem(
                    icon = Icons.Outlined.LineCopy,
                    label = stringResource(R.string.copy),
                    enabled = hasContent,
                    onClick = { component.copyText(inputState.text.toString()) },
                    modifier = Modifier.weight(1f),
                )
                StudioQuickActionItem(
                    icon = Icons.Outlined.LineShare,
                    label = stringResource(R.string.text_studio_share),
                    enabled = hasContent,
                    onClick = { component.shareText(inputState.text.toString()) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
