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
 *
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.wanbaohe.noisemeter.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.noisemeter.component.NoiseMeterUiState
import com.wanbaohe.noisemeter.domain.NoiseScenePreset
import com.shifenmiao.core.R as CoreR

/**
 * 保存本次噪音检测会话对话框。
 * 支持快捷点选场景标签（如卧室/看房/装修/办公）+ 可选备注（采用现代 TextFieldState）。
 */
@Composable
internal fun NoiseSaveDialog(
    state: NoiseMeterUiState,
    onConfirm: (sceneTag: String, note: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val presetLabels = NoiseScenePreset.entries.map { it to stringResource(it.labelRes()) }
    var selectedTag by remember { mutableStateOf("") }
    val noteState = rememberTextFieldState()
    val unit = state.settings.weightingMode.unitLabel

    EnhancedAlertDialog(
        visible = true,
        onDismissRequest = onDismiss,
        shape = ThemeCorners(22.dp),
        title = {
            Text(
                text = stringResource(CoreR.string.noise_meter_save_dialog_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                // 本次核心摘要预览
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(
                            CoreR.string.noise_meter_save_preview_summary,
                            formatDbOneDecimal(state.avgDb),
                            formatDbOneDecimal(state.maxDb),
                            unit,
                            formatDurationMmSs(state.durationSeconds),
                        ),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.Medium,
                        ),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = stringResource(CoreR.string.noise_meter_scene_tag_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Spacer(modifier = Modifier.height(8.dp))

                FlexBox(
                    modifier = Modifier.fillMaxWidth(),
                    config = {
                        wrap(FlexWrap.Wrap)
                        columnGap(8.dp)
                        rowGap(8.dp)
                    },
                ) {
                    presetLabels.forEach { (_, label) ->
                        val selected = selectedTag == label
                        GlassFilterChip(
                            selected = selected,
                            onClick = { selectedTag = if (selected) "" else label },
                            label = {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                GlassOutlinedTextField(
                    state = noteState,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = {
                        Text(text = stringResource(CoreR.string.noise_meter_note_hint))
                    },
                    lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = 3),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    onKeyboardAction = {
                        onConfirm(selectedTag, noteState.text.toString())
                    },
                )
            }
        },
        confirmButton = {
            GlassButton(
                onClick = { onConfirm(selectedTag, noteState.text.toString()) },
            ) {
                Text(text = stringResource(CoreR.string.noise_meter_action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(CoreR.string.cancel))
            }
        },
    )
}
