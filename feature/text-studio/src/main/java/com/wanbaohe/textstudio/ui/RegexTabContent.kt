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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClear
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSearch
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSwapHoriz
import com.wanbaohe.core.text.regex.RegexFlags
import com.wanbaohe.core.text.regex.RegexTestResult
import com.wanbaohe.core.text.regex.RegexTester
import com.wanbaohe.textstudio.component.TextStudioComponent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
internal fun RegexTabContent(
    component: TextStudioComponent,
) {
    val patternState = rememberTextFieldState()
    val sampleState = rememberTextFieldState()
    val replaceState = rememberTextFieldState()
    var ignoreCase by rememberSaveable { mutableStateOf(false) }
    var multiline by rememberSaveable { mutableStateOf(true) }
    var dotAll by rememberSaveable { mutableStateOf(false) }
    var showReplace by rememberSaveable { mutableStateOf(false) }
    var selectedPresetId by rememberSaveable { mutableStateOf("") }
    var manualRunTrigger by remember { mutableIntStateOf(0) }
    var result by remember { mutableStateOf<RegexTestResult?>(null) }

    val patternText = patternState.text.toString()
    val sampleText = sampleState.text.toString()
    val replaceText = if (showReplace) replaceState.text.toString() else null

    LaunchedEffect(patternText, sampleText, replaceText, ignoreCase, multiline, dotAll, manualRunTrigger) {
        if (manualRunTrigger == 0) delay(120)
        result = withContext(Dispatchers.Default) {
            RegexTester.test(
                patternText = patternText,
                input = sampleText,
                flags = RegexFlags(
                    ignoreCase = ignoreCase,
                    multiline = multiline,
                    dotAll = dotAll,
                ),
                replacement = replaceText,
            )
        }
    }

    val presetLabels = mapOf(
        "email" to stringResource(R.string.text_studio_regex_preset_email),
        "url" to "URL",
        "ipv4" to "IPv4",
        "date" to stringResource(R.string.text_studio_regex_preset_date),
        "phone_cn" to stringResource(R.string.text_studio_regex_preset_phone),
        "hex_color" to "HEX Color",
        "uuid" to "UUID",
    )

    // 1. 常用规则单行横滑芯片栏
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.text_studio_regex_presets_title),
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 0.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(
                items = RegexTester.presets,
                key = { it.id },
            ) { preset ->
                StudioPillChip(
                    selected = selectedPresetId == preset.id,
                    label = presetLabels[preset.id] ?: preset.id,
                    onClick = {
                        selectedPresetId = preset.id
                        patternState.replaceAll(preset.pattern)
                    },
                )
            }
        }
    }

    // 2. 正则表达式卡片（单行正则 + 标志芯片 + 可选替换输入框）
    StudioSectionCard {
        StudioCardHeader(title = stringResource(R.string.text_studio_regex_pattern)) {
            StudioCircleIconButton(
                icon = Icons.Outlined.LineClear,
                contentDescription = stringResource(R.string.clear),
                enabled = patternText.isNotEmpty() || replaceState.text.isNotEmpty(),
                onClick = {
                    patternState.replaceAll("")
                    replaceState.replaceAll("")
                    selectedPresetId = ""
                },
            )
        }

        StudioCodeEditorField(
            state = patternState,
            placeholder = stringResource(R.string.text_studio_regex_pattern),
            lineLimits = TextFieldLineLimits.SingleLine,
            isError = result is RegexTestResult.SyntaxError || result is RegexTestResult.Timeout,
        )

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
                label = "i · IgnoreCase",
                onClick = { ignoreCase = !ignoreCase },
            )
            StudioPillChip(
                selected = multiline,
                label = "m · Multiline",
                onClick = { multiline = !multiline },
            )
            StudioPillChip(
                selected = dotAll,
                label = "s · DotAll",
                onClick = { dotAll = !dotAll },
            )
            StudioPillChip(
                selected = showReplace,
                label = stringResource(R.string.text_studio_regex_replace),
                onClick = { showReplace = !showReplace },
            )
        }

        AnimatedVisibility(visible = showReplace) {
            StudioCodeEditorField(
                state = replaceState,
                placeholder = stringResource(R.string.text_studio_regex_replace_placeholder),
                lineLimits = TextFieldLineLimits.SingleLine,
            )
        }
    }

    // 3. 测试文本卡片（内嵌原位高亮 + 右上角匹配徽标 + 右下角行/字统计）
    val currentSuccess = result as? RegexTestResult.Success
    val activeMatches = if (patternText.isNotEmpty() && sampleText.isNotEmpty()) {
        currentSuccess?.matches.orEmpty()
    } else {
        emptyList()
    }
    val highlightBg = MaterialTheme.colorScheme.primaryContainer
    val highlightFg = MaterialTheme.colorScheme.onPrimaryContainer
    val regexHighlightTransformation = remember(activeMatches, highlightBg, highlightFg) {
        if (activeMatches.isEmpty()) {
            null
        } else {
            createRegexHighlightTransformation(
                matches = activeMatches,
                highlightBg = highlightBg,
                highlightFg = highlightFg,
            )
        }
    }

    StudioSectionCard {
        StudioCardHeader(title = stringResource(R.string.text_studio_regex_test_text)) {
            if (currentSuccess != null && patternText.isNotEmpty() && sampleText.isNotEmpty()) {
                val matchCount = currentSuccess.matches.size
                StudioBadgePill(
                    text = stringResource(R.string.text_studio_regex_match_badge, matchCount),
                    containerColor = if (matchCount > 0) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    contentColor = if (matchCount > 0) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            if (sampleText.isNotEmpty()) {
                StudioCircleIconButton(
                    icon = Icons.Outlined.LineClear,
                    contentDescription = stringResource(R.string.clear),
                    onClick = { sampleState.replaceAll("") },
                )
            }
        }

        val statsFooter = if (sampleText.isNotEmpty()) {
            stringResource(
                R.string.text_studio_lines_chars_count,
                countLines(sampleText),
                formatGroupedNumber(sampleText.length),
            )
        } else {
            null
        }

        StudioCodeEditorField(
            state = sampleState,
            placeholder = stringResource(R.string.text_studio_regex_test_text),
            lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 5, maxHeightInLines = 12),
            outputTransformation = regexHighlightTransformation,
            footerText = statsFooter,
        )
    }

    // 4. 底部操作行：左侧「替换」胶囊 + 右侧主按钮「开始匹配」
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val replaced = currentSuccess?.replacedText
        StudioSecondaryPillButton(
            icon = Icons.Outlined.LineSwapHoriz,
            label = if (showReplace && replaced != null && patternText.isNotEmpty() && sampleText.isNotEmpty()) {
                stringResource(R.string.text_studio_regex_apply_replace)
            } else {
                stringResource(R.string.text_studio_regex_replace)
            },
            onClick = {
                if (!showReplace) {
                    showReplace = true
                } else if (replaced != null && patternText.isNotEmpty() && sampleText.isNotEmpty()) {
                    sampleState.replaceAll(replaced)
                } else {
                    showReplace = false
                }
            },
        )
        StudioPrimaryButton(
            icon = Icons.Outlined.LineSearch,
            label = stringResource(R.string.text_studio_regex_run_match),
            enabled = patternText.isNotEmpty() && sampleText.isNotEmpty(),
            onClick = { manualRunTrigger++ },
            modifier = Modifier.weight(1f),
        )
    }

    // 5. 错误提示、匹配列表明细与替换结果卡片
    when (val current = result) {
        is RegexTestResult.SyntaxError -> StudioErrorBanner(current.message)
        RegexTestResult.Timeout -> StudioErrorBanner(stringResource(R.string.text_studio_regex_timeout))
        is RegexTestResult.Success -> {
            if (patternText.isNotEmpty() && sampleText.isNotEmpty()) {
                if (current.matches.isNotEmpty()) {
                    StudioSectionCard(verticalSpacing = 6.dp) {
                        StudioCardHeader(
                            title = stringResource(
                                R.string.text_studio_regex_match_summary,
                                current.matches.size,
                                current.elapsedMs,
                            ),
                        ) {
                            StudioCircleIconButton(
                                icon = Icons.Outlined.LineCopy,
                                contentDescription = stringResource(R.string.text_studio_copy_all_matches),
                                onClick = {
                                    component.copyText(current.matches.joinToString("\n") { it.value })
                                },
                            )
                        }
                        if (current.truncated) {
                            Text(
                                text = stringResource(R.string.text_studio_regex_truncated),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                        }
                        current.matches.take(30).forEach { item ->
                            val groupInfo = if (item.groups.isNotEmpty()) {
                                "  " + item.groups.mapIndexed { idx, g -> "\$${idx + 1}=${g ?: "null"}" }
                                    .joinToString(", ")
                            } else {
                                ""
                            }
                            StudioKeyValueRow(
                                label = "#${item.index + 1} [${item.start}..${item.end}]$groupInfo",
                                value = item.value,
                                onCopy = component::copyText,
                            )
                        }
                    }
                }

                current.replacedText?.let { replaced ->
                    StudioResultCard(
                        title = stringResource(R.string.text_studio_regex_replace_result),
                        content = replaced,
                        onCopy = { component.copyText(replaced) },
                    )
                }
            }
        }

        null -> Unit
    }
}
