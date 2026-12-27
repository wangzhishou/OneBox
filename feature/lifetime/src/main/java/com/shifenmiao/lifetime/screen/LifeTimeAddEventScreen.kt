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

package com.shifenmiao.lifetime.screen

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wanbaohe.base.ui.icon.IconRegistry
import com.wanbaohe.base.ui.icon.IconSelector
import com.wanbaohe.base.ui.icon.IconSelectorDisplayMode
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.BottomSaveCancelBar
import com.t8rin.imagetoolbox.core.resources.icons.Check
import com.shifenmiao.lifetime.R
import com.shifenmiao.lifetime.component.LifeTimeAddEventComponent
import com.shifenmiao.lifetime.domain.model.FrequencyEvent
import com.shifenmiao.lifetime.domain.model.FrequencyType
import com.shifenmiao.lifetime.util.localizedEventUnit
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxOutlinedTextField
import com.wanbaohe.core.ui.widget.system.OneBoxSectionHeader
import com.wanbaohe.core.ui.widget.system.OnePrimaryButton
import com.wanbaohe.core.ui.widget.system.OneSecondaryButton
import com.t8rin.imagetoolbox.core.resources.icons.line.LineArrowDropDown
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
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
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var selectedIconKey by remember(initial) { mutableStateOf(initial?.iconKey ?: "Category") }
    var frequencyType by remember(initial) { mutableStateOf(initial?.frequencyType ?: FrequencyType.DAILY) }
    var timesPerPeriod by remember(initial) { mutableStateOf((initial?.timesPerPeriod ?: 1).toString()) }
    var selectedUnit by remember(initial) { mutableStateOf(initial?.unit ?: "次") }
    var unitMenuExpanded by remember { mutableStateOf(false) }
    var hasSubmitted by remember { mutableStateOf(false) }

    val trimmedName = name.trim()
    val parsedTimesPerPeriod = timesPerPeriod.toIntOrNull()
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
        bottomBar = {
            BottomSaveCancelBar(
                modifier = Modifier.imePadding(),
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
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    horizontal = OneBoxDesignSystem.screenPadding,
                    vertical = OneBoxDesignSystem.compactSpacing
                ),
            verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.sectionSpacing)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.compactSpacing)) {
                OneBoxSectionHeader(
                    title = stringResource(R.string.lifetime_event_name_label)
                )
                val nameTextStyle = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.ExtraBold
                )
                val namePlaceholderTextStyle = MaterialTheme.typography.headlineMedium
                OneBoxOutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.lifetime_event_name_placeholder),
                            style = namePlaceholderTextStyle,
                            color = placeholderColor
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    textStyle = nameTextStyle,
                    isError = shouldShowNameError,
                    supportingText = {
                        if (shouldShowNameError) {
                            Text(stringResource(R.string.lifetime_validation_event_name_required))
                        }
                    }
                )
            }

            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = OneBoxDesignSystem.sectionCardShape,
                colors = androidx.compose.material3.CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(
                    modifier = Modifier.padding(OneBoxDesignSystem.cardPadding),
                    verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.itemSpacing)
                ) {
                    OneBoxSectionHeader(
                        title = stringResource(R.string.lifetime_choose_icon)
                    )
                    IconSelector(
                        selectedIconKey = selectedIconKey,
                        onIconSelected = { selectedIconKey = it },
                        iconKeys = IconRegistry.allKeys,
                        displayMode = IconSelectorDisplayMode.ROW,
                        modifier = Modifier.height(56.dp)
                    )
                }
            }

            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = OneBoxDesignSystem.sectionCardShape,
                colors = androidx.compose.material3.CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(
                    modifier = Modifier.padding(OneBoxDesignSystem.cardPadding),
                    verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.itemSpacing)
                ) {
                    OneBoxSectionHeader(
                        title = stringResource(R.string.lifetime_frequency_label)
                    )
                    FlexBox(
                        config = {
                            wrap(FlexWrap.Wrap)
                            columnGap(OneBoxDesignSystem.compactSpacing)
                            rowGap(OneBoxDesignSystem.compactSpacing)
                        },
                    ) {
                        listOf(FrequencyType.ONE_TIME, FrequencyType.DAILY, FrequencyType.WEEKLY, FrequencyType.MONTHLY, FrequencyType.YEARLY).forEach { type ->
                            val isSelected = frequencyType == type
                            if (isSelected) {
                                OnePrimaryButton(
                                    text = getFrequencyLabel(type),
                                    onClick = { frequencyType = type }
                                )
                            } else {
                                OneSecondaryButton(
                                    text = getFrequencyLabel(type),
                                    onClick = { frequencyType = type }
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.itemSpacing)
            ) {
                OneBoxOutlinedTextField(
                    value = timesPerPeriod,
                    onValueChange = { if (it.all { c -> c.isDigit() }) timesPerPeriod = it },
                    label = { Text(stringResource(R.string.lifetime_times_per_period)) },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.lifetime_default_times_per_period),
                            color = placeholderColor
                        )
                    },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    isError = shouldShowTimesPerPeriodError,
                    supportingText = {
                        if (shouldShowTimesPerPeriodError) {
                            Text(stringResource(R.string.lifetime_validation_times_per_period_required))
                        }
                    }
                )

                Box(modifier = Modifier.weight(1f)) {
                    OneBoxOutlinedTextField(
                        value = localizedEventUnit(selectedUnit),
                        onValueChange = {},
                        label = { Text(stringResource(R.string.lifetime_unit_label)) },
                        modifier = Modifier.fillMaxWidth(),
                        readOnly = true,
                        singleLine = true,
                        trailingIcon = {
                            Icon(
                                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineArrowDropDown,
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
