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

package com.wanbaohe.lifetime.screen

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.BottomSaveCancelBar
import com.shifenmiao.lifetime.R
import com.shifenmiao.lifetime.component.LifeTimeAddEventComponent
import com.shifenmiao.lifetime.domain.model.FrequencyEvent
import com.shifenmiao.lifetime.domain.model.FrequencyType
import com.shifenmiao.lifetime.util.localizedEventUnit
import com.t8rin.imagetoolbox.core.resources.icons.Check
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore
import com.wanbaohe.core.ui.widget.controls.selection.DataSelector
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxOutlinedTextField
import com.wanbaohe.lifetime.ui.EventFormFields

@Composable
fun LifeTimeAddEventScreen(
    component: LifeTimeAddEventComponent
) {
    val uiState by component.uiState.collectAsState()

    if (uiState.isLoading) {
        BaseScreen(
            title = stringResource(R.string.lifetime_loading),
            onGoBack = { component.onGoBack() }
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.lifetime_loading),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    EventForm(
        initial = uiState.event,
        onCancel = { component.onGoBack() },
        onSave = component::save,
    )
}

@Composable
private fun EventForm(
    initial: FrequencyEvent?,
    onCancel: () -> Unit,
    onSave: (FrequencyEvent) -> Unit,
) {
    val isEditing = initial != null
    val name = rememberTextFieldState(initial?.name.orEmpty())
    var selectedIconKey by rememberSaveable(initial?.id) { mutableStateOf(initial?.iconKey ?: "Category") }
    var frequencyType by rememberSaveable(initial?.id) { mutableStateOf(initial?.frequencyType ?: FrequencyType.DAILY) }
    val timesPerPeriod = rememberTextFieldState((initial?.timesPerPeriod ?: 1).toString())
    var selectedUnit by rememberSaveable(initial?.id) { mutableStateOf(initial?.unit ?: "次") }
    var unitMenuExpanded by rememberSaveable { mutableStateOf(false) }
    var hasSubmitted by rememberSaveable { mutableStateOf(false) }

    val trimmedName = name.text.toString().trim()
    val parsedTimesPerPeriod = timesPerPeriod.text.toString().toIntOrNull()
    val isNameValid = trimmedName.isNotEmpty()
    val isTimesPerPeriodValid = (parsedTimesPerPeriod ?: 0) > 0
    val canSave = isNameValid && isTimesPerPeriodValid
    val shouldShowNameError = hasSubmitted && !isNameValid
    val shouldShowTimesPerPeriodError = hasSubmitted && !isTimesPerPeriodValid
    val placeholderColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)

    BaseScreen(
        title = stringResource(
            if (isEditing) R.string.lifetime_edit_event else R.string.lifetime_add_event
        ),
        onGoBack = onCancel,
        consumeImeInsets = true,
        bottomBar = {
            BottomSaveCancelBar(
                primaryIcon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Check,
                secondaryIcon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineClose,
                onCancel = onCancel,
                onSave = {
                    hasSubmitted = true
                    if (!canSave) return@BottomSaveCancelBar

                    // 编辑时保留 id / 启用状态 / 预置标记等原字段
                    val base = initial ?: FrequencyEvent(
                        name = trimmedName,
                        iconKey = selectedIconKey,
                        frequencyType = frequencyType,
                        timesPerPeriod = parsedTimesPerPeriod ?: 1,
                        unit = selectedUnit
                    )
                    onSave(
                        base.copy(
                            name = trimmedName,
                            iconKey = selectedIconKey,
                            frequencyType = frequencyType,
                            timesPerPeriod = parsedTimesPerPeriod ?: 1,
                            unit = selectedUnit
                        )
                    )
                },
                saveEnabled = true,
                saveText = stringResource(
                    if (isEditing) R.string.lifetime_note_save else R.string.lifetime_add_to_timeline
                )
            )
        },
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    horizontal = OneBoxDesignSystem.screenPadding,
                    vertical = OneBoxDesignSystem.compactSpacing
                ),
            verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.sectionSpacing)
        ) {
            EventFormFields(
                name = name,
                title = R.string.lifetime_event_name_label,
                placeholder = R.string.lifetime_event_name_placeholder,
                error = if (shouldShowNameError) R.string.lifetime_validation_event_name_required else null,
                icon = selectedIconKey,
                onIcon = { selectedIconKey = it }
            )

            DataSelector(
                value = frequencyType,
                onValueChange = { frequencyType = it },
                entries = FrequencyType.entries,
                title = stringResource(R.string.lifetime_frequency_label),
                titleIcon = null,
                wrapItems = true,
                canExpand = false,
                behaveAsContainer = false,
                itemContentText = { getFrequencyLabel(it) }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.itemSpacing)
            ) {
                OneBoxOutlinedTextField(
                    state = timesPerPeriod,
                    inputTransformation = InputTransformation {
                        if (!asCharSequence().all { it.isDigit() }) revertAllChanges()
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    label = { Text(stringResource(R.string.lifetime_times_per_period)) },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.lifetime_default_times_per_period),
                            color = placeholderColor
                        )
                    },
                    modifier = Modifier.weight(1f),
                    lineLimits = TextFieldLineLimits.SingleLine,
                    isError = shouldShowTimesPerPeriodError,
                    supportingText = {
                        if (shouldShowTimesPerPeriodError) {
                            Text(stringResource(R.string.lifetime_validation_times_per_period_required))
                        }
                    }
                )

                Box(modifier = Modifier.weight(1f)) {
                    val unit = localizedEventUnit(selectedUnit)
                    OneBoxOutlinedTextField(
                        state = remember(unit) { TextFieldState(unit) },
                        label = { Text(stringResource(R.string.lifetime_unit_label)) },
                        modifier = Modifier.fillMaxWidth(),
                        readOnly = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        trailingIcon = {
                            Icon(
                                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineExpandMore,
                                contentDescription = null,
                                modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
                            )
                        }
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clickable { unitMenuExpanded = true }
                    )
                    EnhancedDropdownMenu(
                        alignToAnchor = true,
                        expanded = unitMenuExpanded,
                        onDismissRequest = { unitMenuExpanded = false }
                    ) {
                        UNIT_OPTIONS.forEach { unit ->
                            DropdownMenuItem(
                                text = { Text(localizedEventUnit(unit)) },
                                onClick = {
                                    selectedUnit = unit
                                    unitMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(OneBoxDesignSystem.compactSpacing))
        }
    }
}

@Composable
private fun getFrequencyLabel(type: FrequencyType): String {
    return when (type) {
        FrequencyType.ONE_TIME -> stringResource(R.string.lifetime_frequency_one_time)
        FrequencyType.DAILY -> stringResource(R.string.lifetime_frequency_daily)
        FrequencyType.WEEKLY -> stringResource(R.string.lifetime_frequency_weekly)
        FrequencyType.MONTHLY -> stringResource(R.string.lifetime_frequency_monthly)
        FrequencyType.YEARLY -> stringResource(R.string.lifetime_frequency_yearly)
    }
}

private val UNIT_OPTIONS = listOf(
    "次", "顿", "篇", "本", "部", "集",
    "公里", "米", "步", "分钟", "小时",
    "个", "杯", "瓶", "包", "盒"
)
