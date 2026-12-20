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
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClear
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.wanbaohe.core.text.regex.RegexFlags
import com.wanbaohe.core.text.regex.RegexTestResult
import com.wanbaohe.core.text.regex.RegexTester
import com.wanbaohe.core.ui.widget.controls.selection.DataSelector
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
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
    var result by remember { mutableStateOf<RegexTestResult?>(null) }

    val patternText = patternState.text.toString()
    val sampleText = sampleState.text.toString()
    val replaceText = if (showReplace) replaceState.text.toString() else null

    LaunchedEffect(patternText, sampleText, replaceText, ignoreCase, multiline, dotAll) {
        delay(120)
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

    DataSelector(
        value = selectedPresetId,
        onValueChange = { id ->
            selectedPresetId = id
            RegexTester.presets.find { it.id == id }?.let { preset ->
                patternState.replaceAll(preset.pattern)
            }
        },
        entries = RegexTester.presets.map { it.id },
        title = null,
        titleIcon = null,
        itemContentText = { presetLabels[it] ?: it },
        canExpand = false,
        wrapItems = true,
        behaveAsContainer = false,
        contentPadding = PaddingValues(0.dp),
    )

    GlassOutlinedTextField(
        state = patternState,
        label = { Text(stringResource(R.string.text_studio_regex_pattern)) },
        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
        lineLimits = TextFieldLineLimits.SingleLine,
        isError = result is RegexTestResult.SyntaxError || result is RegexTestResult.Timeout,
        modifier = Modifier.fillMaxWidth(),
    )

    FlexBox(
        modifier = Modifier.fillMaxWidth(),
        config = {
            wrap(FlexWrap.Wrap)
            columnGap(8.dp)
            rowGap(8.dp)
        },
    ) {
        GlassFilterChip(
            selected = ignoreCase,
            onClick = { ignoreCase = !ignoreCase },
            label = { Text("i · IgnoreCase") },
        )
        GlassFilterChip(
            selected = multiline,
            onClick = { multiline = !multiline },
            label = { Text("m · Multiline") },
        )
        GlassFilterChip(
            selected = dotAll,
            onClick = { dotAll = !dotAll },
            label = { Text("s · DotAll") },
        )
        GlassFilterChip(
            selected = showReplace,
            onClick = { showReplace = !showReplace },
            label = { Text(stringResource(R.string.text_studio_regex_replace)) },
        )
    }

    if (showReplace) {
        GlassOutlinedTextField(
            state = replaceState,
            label = { Text(stringResource(R.string.text_studio_regex_replace_placeholder)) },
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
            lineLimits = TextFieldLineLimits.SingleLine,
            modifier = Modifier.fillMaxWidth(),
        )
    }

    GlassOutlinedTextField(
        state = sampleState,
        label = { Text(stringResource(R.string.text_studio_regex_test_text)) },
        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
        lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 5, maxHeightInLines = 12),
        modifier = Modifier.fillMaxWidth(),
    )

    StudioActionFlexRow {
        GlassTonalButton(
            onClick = {
                patternState.replaceAll("")
                sampleState.replaceAll("")
                replaceState.replaceAll("")
                selectedPresetId = ""
            },
            enabled = patternText.isNotEmpty() || sampleText.isNotEmpty(),
        ) {
            StudioButtonContent(Icons.Outlined.LineClear, stringResource(R.string.clear))
        }
    }

    when (val current = result) {
        is RegexTestResult.SyntaxError -> StudioErrorBanner(current.message)
        RegexTestResult.Timeout -> StudioErrorBanner(stringResource(R.string.text_studio_regex_timeout))
        is RegexTestResult.Success -> {
            if (patternText.isNotEmpty() && sampleText.isNotEmpty()) {
                val highlightBg = MaterialTheme.colorScheme.primaryContainer
                val highlightFg = MaterialTheme.colorScheme.onPrimaryContainer
                val annotated = remember(sampleText, current.matches, highlightBg, highlightFg) {
                    buildAnnotatedString {
                        append(sampleText)
                        for (m in current.matches) {
                            if (m.start in 0..sampleText.length && m.end in m.start..sampleText.length) {
                                addStyle(
                                    SpanStyle(background = highlightBg, color = highlightFg),
                                    start = m.start,
                                    end = m.end,
                                )
                            }
                        }
                    }
                }
                GlassCard(style = GlassStyle.Regular, modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(
                                R.string.text_studio_regex_match_summary,
                                current.matches.size,
                                current.elapsedMs,
                            ),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        if (current.truncated) {
                            Text(
                                text = stringResource(R.string.text_studio_regex_truncated),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                        }
                        Text(
                            text = annotated,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        )
                    }
                }

                if (current.matches.isNotEmpty()) {
                    GlassCard(style = GlassStyle.Regular, modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            val summaryLines = current.matches.take(30)
                            summaryLines.forEach { item ->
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
                            StudioActionFlexRow {
                                GlassTonalButton(
                                    onClick = {
                                        component.copyText(current.matches.joinToString("\n") { it.value })
                                    },
                                ) {
                                    StudioButtonContent(
                                        Icons.Outlined.LineCopy,
                                        stringResource(R.string.text_studio_copy_all_matches),
                                    )
                                }
                            }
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
