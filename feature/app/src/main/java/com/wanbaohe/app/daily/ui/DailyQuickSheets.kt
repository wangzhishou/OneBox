/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.app.daily.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.theme.AppTheme
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.recordcenter.registry.definitions.WeightRecordType

/**
 * 原地快速记体重底部表单（使用 Compose 1.13 TextFieldState API）。
 */
@Composable
internal fun DailyQuickWeightSheet(
    latestWeightText: String?,
    onSave: (weightKg: Float, note: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val weightState = rememberTextFieldState(initialText = "")
    val noteState = rememberTextFieldState(initialText = "")
    val weightUnit = WeightRecordType.fields.first().unit
    var showInvalidError by remember { mutableStateOf(false) }

    fun submit() {
        val parsed = weightState.text.toString().trim().replace(',', '.').toFloatOrNull()
        if (parsed == null || parsed < 10f || parsed > 500f) {
            showInvalidError = true
            return
        }
        showInvalidError = false
        onSave(parsed, noteState.text.toString().trim().takeIf { it.isNotEmpty() })
    }

    EnhancedModalBottomSheet(
        visible = true,
        onDismiss = { if (!it) onDismiss() },
        title = stringResource(CoreR.string.daily_quick_weight_title),
        confirmButton = {
            GlassButton(
                onClick = ::submit,
                enabled = weightState.text.toString().isNotBlank(),
            ) {
                Text(text = stringResource(CoreR.string.prompt_save))
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = AppTheme.dimens.pageHorizontal, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            GlassOutlinedTextField(
                state = weightState,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(CoreR.string.daily_quick_weight_label)) },
                placeholder = {
                    Text(
                        latestWeightText ?: stringResource(CoreR.string.daily_quick_weight_placeholder)
                    )
                },
                suffix = { Text(weightUnit) },
                isError = showInvalidError,
                supportingText = if (showInvalidError) {
                    { Text(stringResource(CoreR.string.daily_quick_weight_invalid)) }
                } else {
                    null
                },
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Next,
                ),
            )

            GlassOutlinedTextField(
                state = noteState,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(CoreR.string.daily_quick_weight_note_label)) },
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                onKeyboardAction = { submit() },
            )

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

/**
 * 原地快速添加待办底部表单（使用 Compose 1.13 TextFieldState API）。
 */
@Composable
internal fun DailyQuickTodoSheet(
    onSave: (title: String, priority: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val titleState = rememberTextFieldState(initialText = "")
    var priority by remember { mutableIntStateOf(1) }

    fun submit() {
        val text = titleState.text.toString().trim()
        if (text.isEmpty()) return
        onSave(text, priority)
    }

    EnhancedModalBottomSheet(
        visible = true,
        onDismiss = { if (!it) onDismiss() },
        title = stringResource(CoreR.string.daily_quick_todo_title),
        confirmButton = {
            GlassButton(
                onClick = ::submit,
                enabled = titleState.text.toString().isNotBlank(),
            ) {
                Text(text = stringResource(CoreR.string.prompt_save))
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = AppTheme.dimens.pageHorizontal, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            GlassOutlinedTextField(
                state = titleState,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(CoreR.string.daily_quick_todo_placeholder)) },
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                onKeyboardAction = { submit() },
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(CoreR.string.daily_quick_todo_priority),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlexBox(
                    modifier = Modifier.fillMaxWidth(),
                    config = {
                        wrap(FlexWrap.Wrap)
                        columnGap(8.dp)
                        rowGap(8.dp)
                    },
                ) {
                    val options = listOf(
                        0 to CoreR.string.daily_quick_todo_priority_low,
                        1 to CoreR.string.daily_quick_todo_priority_medium,
                        2 to CoreR.string.daily_quick_todo_priority_high,
                    )
                    options.forEach { (value, labelRes) ->
                        val isSelected = priority == value
                        val selectedBg = if (value == 2) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        }
                        val selectedFg = if (value == 2) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        }
                        GlassFilterChip(
                            selected = isSelected,
                            onClick = { priority = value },
                            label = {
                                Text(
                                    text = stringResource(labelRes),
                                    style = if (isSelected) {
                                        MaterialTheme.typography.labelMediumEmphasized
                                    } else {
                                        MaterialTheme.typography.labelMedium
                                    },
                                )
                            },
                            glassContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            glassSelectedContainerColor = selectedBg,
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                selectedContainerColor = selectedBg,
                                selectedLabelColor = selectedFg,
                            ),
                            style = GlassStyle.Regular,
                            selectedSurfaceStyle = GlassStyle.Thick,
                            glassBorderWidth = 0.dp,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}
