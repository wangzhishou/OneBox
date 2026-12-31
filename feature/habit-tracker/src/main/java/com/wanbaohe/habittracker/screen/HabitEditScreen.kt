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

package com.wanbaohe.habittracker.screen

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.Check
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAlarm
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBarChart
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowRight
import com.wanbaohe.base.ui.icon.IconPickerSheet
import com.wanbaohe.base.ui.picker.ChineseTimePickerDialog
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.widget.color_picker.ColorSelectionRow
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassSegmentedButtonRow
import com.wanbaohe.core.ui.widget.glass.GlassStepper
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.preferences.PreferenceRow
import com.wanbaohe.core.ui.widget.preferences.PreferenceRowSwitch
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.habittracker.R
import com.wanbaohe.habittracker.component.HabitEditComponent
import com.wanbaohe.habittracker.model.HabitColorPair
import com.wanbaohe.habittracker.model.HabitIcons
import com.wanbaohe.habittracker.model.HabitRepeat
import com.wanbaohe.habittracker.model.habitContainerColor
import com.wanbaohe.habittracker.model.habitPalette
import com.wanbaohe.habittracker.model.resolveHabitColor

// ─────────────────────────────────────────────────────────────────────────────
// 新增/编辑习惯页
// ─────────────────────────────────────────────────────────────────────────────

private const val MAX_HABIT_NAME_LENGTH = 30
private const val MAX_HABIT_NOTE_LENGTH = 200

@Composable
fun HabitEditScreen(component: HabitEditComponent) {
    val uiState by component.uiState.collectAsState()
    var showTimePicker by remember { mutableStateOf(false) }
    var showIconPicker by remember { mutableStateOf(false) }

    val nameState = rememberTextFieldState(initialText = uiState.name)
    val noteState = rememberTextFieldState(initialText = uiState.note)
    var hasSeededLoadedFields by remember(uiState.habitId) { mutableStateOf(uiState.habitId == null) }

    LaunchedEffect(uiState.isLoaded) {
        if (uiState.isLoaded && !hasSeededLoadedFields) {
            nameState.setTextAndPlaceCursorAtEnd(uiState.name)
            noteState.setTextAndPlaceCursorAtEnd(uiState.note)
            hasSeededLoadedFields = true
        }
    }

    LaunchedEffect(nameState) {
        snapshotFlow { nameState.text.toString() }.collect { text ->
            if (hasSeededLoadedFields && text != component.uiState.value.name) {
                component.onNameChange(text)
            }
        }
    }

    LaunchedEffect(noteState) {
        snapshotFlow { noteState.text.toString() }.collect { text ->
            if (hasSeededLoadedFields && text != component.uiState.value.note) {
                component.onNoteChange(text)
            }
        }
    }

    val nameRequiredMessage = stringResource(R.string.habit_name_required)
    val savedMessage = stringResource(R.string.habit_saved)
    val previewColor = resolveHabitColor(uiState.colorArgb, uiState.habitId.orEmpty())

    val submit: () -> Unit = {
        val accepted = component.save {
            AppToastHost.showConfetti()
            AppToastHost.showToast(savedMessage)
            component.onGoBack()
        }
        if (!accepted) {
            AppToastHost.showToast(nameRequiredMessage)
        }
    }

    BaseScreen(
        title = {
            Text(
                text = stringResource(
                    if (uiState.isEditing) R.string.habit_edit_title
                    else R.string.habit_add_title
                )
            )
        },
        onGoBack = component.onGoBack,
        actions = {
            GlassIconButton(
                onClick = submit,
                enabled = uiState.name.isNotBlank() && !uiState.isSaving,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = stringResource(R.string.habit_save),
                )
            }
        },
        supportGlassEffect = true,
        content = {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = AppTheme.dimens.pageHorizontal)
                    .padding(top = 8.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                // ── 习惯名称（左侧内嵌带下拉箭头的联动色图标选择器） ──
                FormSection(title = stringResource(R.string.habit_edit_name_label)) {
                    GlassOutlinedTextField(
                        state = nameState,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text(stringResource(R.string.habit_edit_name_hint)) },
                        leadingIcon = {
                            HabitIconLeadingPicker(
                                iconKey = uiState.iconKey,
                                colorPair = previewColor,
                                onClick = { showIconPicker = true },
                            )
                        },
                        inputTransformation = InputTransformation.maxLengthTrim(MAX_HABIT_NAME_LENGTH),
                        lineLimits = TextFieldLineLimits.SingleLine,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    )
                }

                // ── 选择颜色（不选 = 自动主题色，点击已选色或右上角「自动」可恢复） ──
                FormSection(
                    title = stringResource(R.string.habit_edit_color_label),
                    trailing = {
                        ColorAutoStatusChip(
                            isAuto = uiState.colorArgb == null,
                            onResetToAuto = { component.onColorSelect(null) },
                        )
                    },
                ) {
                    ColorSection(
                        selectedArgb = uiState.colorArgb,
                        onSelect = component::onColorSelect,
                    )
                }

                // ── 重复频率 ──────────────────────────────
                FormSection(title = stringResource(R.string.habit_edit_repeat_label)) {
                    RepeatSection(
                        repeatType = uiState.repeatType,
                        repeatTarget = uiState.repeatTarget,
                        weekdaysMask = uiState.weekdaysMask,
                        onRepeatTypeChange = component::onRepeatTypeChange,
                        onRepeatTargetSet = component::onRepeatTargetSet,
                        onWeekdayToggle = component::onWeekdayToggle,
                    )
                }

                // ── 提醒时间（可选） ─────────────────────────
                FormSection(title = stringResource(R.string.habit_edit_reminder_label)) {
                    val remindText = formatRemindMinutes(uiState.remindMinutes)
                    PreferenceRow(
                        modifier = Modifier.fillMaxWidth(),
                        title = remindText ?: stringResource(R.string.habit_edit_reminder_none),
                        subtitle = stringResource(R.string.habit_edit_reminder_subtitle),
                        applyHorizontalPadding = false,
                        drawStartIconContainer = false,
                        resultModifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        startContent = {
                            Icon(
                                imageVector = Icons.Outlined.LineAlarm,
                                contentDescription = null,
                                tint = if (remindText != null) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier
                                    .padding(end = 12.dp)
                                    .size(22.dp),
                            )
                        },
                        endContent = {
                            if (remindText != null) {
                                Box(
                                    modifier = Modifier
                                        .clip(ThemeCorners(OneBoxDesignSystem.smallRadius))
                                        .clickable(onClick = component::onRemindClear)
                                        .padding(6.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.LineClose,
                                        contentDescription = stringResource(R.string.habit_edit_reminder_clear),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.LineKeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
                                )
                            }
                        },
                        onClick = { showTimePicker = true },
                    )
                }

                // ── 备注（可选） ────────────────────────────
                FormSection(title = stringResource(R.string.habit_edit_note_label)) {
                    GlassOutlinedTextField(
                        state = noteState,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text(stringResource(R.string.habit_edit_note_hint)) },
                        inputTransformation = InputTransformation.maxLengthTrim(MAX_HABIT_NOTE_LENGTH),
                        lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 2, maxHeightInLines = 4),
                    )
                }

                // ── 统计打卡数据开关 ────────────────────────
                PreferenceRowSwitch(
                    modifier = Modifier.fillMaxWidth(),
                    title = stringResource(R.string.habit_edit_stats_label),
                    subtitle = stringResource(R.string.habit_edit_stats_subtitle),
                    applyHorizontalPadding = false,
                    drawStartIconContainer = false,
                    resultModifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    startContent = {
                        Icon(
                            imageVector = Icons.Outlined.LineBarChart,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(end = 12.dp)
                                .size(22.dp),
                        )
                    },
                    checked = uiState.statsEnabled,
                    onClick = component::onStatsEnabledChange,
                )
            }
        },
        showNavigationBarsPadding = true,
    )

    if (showTimePicker) {
        val initial = uiState.remindMinutes ?: 9 * 60
        ChineseTimePickerDialog(
            initialHour = initial / 60,
            initialMinute = initial % 60,
            onTimeSelected = { hour, minute ->
                component.onRemindTimeSelect(hour, minute)
                showTimePicker = false
            },
            onDismiss = { showTimePicker = false },
        )
    }

    IconPickerSheet(
        visible = showIconPicker,
        onDismiss = { showIconPicker = false },
        onIconSelected = component::onIconSelect,
        selectedIconName = HabitIcons.resolvedRegistryKey(uiState.iconKey),
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// 表单小节容器
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun FormSection(
    title: String,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            trailing?.invoke()
        }
        content()
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 名称输入框左侧内嵌图标选择器（随所选颜色联动 + 右侧小下拉箭头提示可切换）
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun HabitIconLeadingPicker(
    iconKey: String,
    colorPair: HabitColorPair,
    onClick: () -> Unit,
) {
    val badgeShape = ThemeCorners(OneBoxDesignSystem.smallRadius)
    Row(
        modifier = Modifier
            .padding(start = 8.dp, end = 4.dp)
            .height(40.dp)
            .clip(badgeShape)
            .glassBackground(
                style = GlassStyle.Regular,
                shape = badgeShape,
                color = colorPair.container,
                borderWidth = 0.dp,
            )
            .clickable(onClick = onClick)
            .padding(start = 10.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(
            imageVector = HabitIcons.iconFor(iconKey),
            contentDescription = stringResource(R.string.habit_edit_icon_label),
            tint = colorPair.content,
            modifier = Modifier.size(20.dp),
        )
        Icon(
            imageVector = Icons.Outlined.LineExpandMore,
            contentDescription = null,
            tint = colorPair.content.copy(alpha = 0.72f),
            modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 颜色区（自动主题色状态/复位 + ColorSelectionRow 主题派生色板）
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun ColorAutoStatusChip(
    isAuto: Boolean,
    onResetToAuto: () -> Unit,
) {
    val chipShape = ThemeCorners(OneBoxDesignSystem.smallRadius)
    Text(
        text = stringResource(R.string.habit_edit_color_auto),
        style = MaterialTheme.typography.labelMedium,
        color = if (isAuto) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        modifier = Modifier
            .clip(chipShape)
            .glassBackground(
                style = if (isAuto) GlassStyle.Regular else GlassStyle.Thin,
                shape = chipShape,
                color = if (isAuto) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
                borderWidth = 0.dp,
            )
            .clickable(enabled = !isAuto, onClick = onResetToAuto)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
private fun ColorSection(
    selectedArgb: Long?,
    onSelect: (Long?) -> Unit,
) {
    val selectedColor = selectedArgb?.let { habitContainerColor(it) }
    ColorSelectionRow(
        defaultColors = habitPalette(),
        value = selectedColor ?: Color.Unspecified,
        onValueChange = { color ->
            if (color == selectedColor) {
                onSelect(null)
            } else {
                onSelect(color.toArgb().toLong())
            }
        },
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// 重复频率区（GlassSegmentedButtonRow 单选 + GlassStepper 次数 + 多选星期条）
// ─────────────────────────────────────────────────────────────────────────────

private val REPEAT_TYPE_OPTIONS: List<Pair<String, Int>> = listOf(
    HabitRepeat.DAILY to R.string.habit_repeat_daily,
    HabitRepeat.WEEKLY_TIMES to R.string.habit_repeat_weekly,
    HabitRepeat.MONTHLY_TIMES to R.string.habit_repeat_monthly,
    HabitRepeat.CUSTOM_WEEKDAYS to R.string.habit_repeat_custom,
)

private val WEEKDAY_NUMBERS: List<Int> = (1..7).toList()

@Composable
private fun RepeatSection(
    repeatType: String,
    repeatTarget: Int,
    weekdaysMask: Int,
    onRepeatTypeChange: (String) -> Unit,
    onRepeatTargetSet: (Int) -> Unit,
    onWeekdayToggle: (Int) -> Unit,
) {
    val rowShape = ThemeCorners(OneBoxDesignSystem.mediumRadius)
    val buttonShape = ThemeCorners(OneBoxDesignSystem.smallRadius)
    val selectedOption = remember(repeatType) {
        REPEAT_TYPE_OPTIONS.firstOrNull { it.first == repeatType } ?: REPEAT_TYPE_OPTIONS.first()
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassSegmentedButtonRow(
            options = REPEAT_TYPE_OPTIONS,
            selectedOption = selectedOption,
            onOptionSelected = { (type, _) -> onRepeatTypeChange(type) },
            modifier = Modifier.fillMaxWidth(),
            rowShape = rowShape,
            buttonShape = buttonShape,
            label = { (_, labelRes) ->
                Text(
                    text = stringResource(labelRes),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    autoSize = TextAutoSize.StepBased(
                        minFontSize = 10.sp,
                        maxFontSize = 14.sp,
                    ),
                )
            },
        )

        when (repeatType) {
            HabitRepeat.WEEKLY_TIMES, HabitRepeat.MONTHLY_TIMES -> {
                val labelRes = if (repeatType == HabitRepeat.WEEKLY_TIMES) {
                    R.string.habit_repeat_times_week_label
                } else {
                    R.string.habit_repeat_times_month_label
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(labelRes),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    GlassStepper(
                        value = repeatTarget,
                        onValueChange = onRepeatTargetSet,
                        valueRange = 1..30,
                        buttonShape = buttonShape,
                    )
                }
            }

            HabitRepeat.CUSTOM_WEEKDAYS -> {
                val labels = stringArrayResource(R.array.habit_weekdays_short)
                val selectedDays = remember(weekdaysMask) {
                    WEEKDAY_NUMBERS.filter { HabitRepeat.isWeekdaySet(weekdaysMask, it) }.toSet()
                }
                GlassSegmentedButtonRow(
                    options = WEEKDAY_NUMBERS,
                    selectedOptions = selectedDays,
                    onOptionSelected = { dayOfWeek, _ -> onWeekdayToggle(dayOfWeek) },
                    modifier = Modifier.fillMaxWidth(),
                    rowShape = rowShape,
                    buttonShape = buttonShape,
                    spacing = 2.dp,
                    contentPadding = PaddingValues(3.dp),
                    label = { dayOfWeek ->
                        Text(
                            text = labels[dayOfWeek - 1],
                            maxLines = 1,
                            autoSize = TextAutoSize.StepBased(
                                minFontSize = 9.sp,
                                maxFontSize = 13.sp,
                            ),
                        )
                    },
                )
            }
        }
    }
}

/** 一天内分钟数 → "HH:mm" */
private fun formatRemindMinutes(minutes: Int?): String? {
    if (minutes == null) return null
    return "%02d:%02d".format(minutes / 60, minutes % 60)
}
