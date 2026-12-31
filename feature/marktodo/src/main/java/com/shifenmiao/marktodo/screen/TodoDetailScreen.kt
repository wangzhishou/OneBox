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

package com.shifenmiao.marktodo.screen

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.marktodo.R
import com.shifenmiao.marktodo.components.ScheduleLinkStatus
import com.shifenmiao.marktodo.components.TagSelector
import com.shifenmiao.marktodo.components.TaskCompletionButton
import com.shifenmiao.marktodo.components.firstLineCenterAligned
import com.shifenmiao.marktodo.model.TodoDetailNotice
import com.shifenmiao.marktodo.model.TodoDetailUiEvent
import com.shifenmiao.marktodo.model.TodoTag
import com.shifenmiao.marktodo.model.TodoTask
import com.shifenmiao.marktodo.screenLogic.TodoDetailComponent
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.Add
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAccessTime
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineEventAvailable
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStar
import com.wanbaohe.base.ui.picker.ChineseDatePickerDialog
import com.wanbaohe.base.ui.picker.ChineseTimePickerDialog
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.system.OneBoxDangerButton
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxSectionCard
import com.wanbaohe.core.ui.widget.system.OneBoxSectionHeader
import com.wanbaohe.core.ui.widget.system.OneSecondaryButton
import com.wanbaohe.schedule.model.LinkedScheduleSnapshot
import kotlinx.coroutines.flow.drop
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Locale

private val DETAIL_DATE_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.getDefault())
private val DETAIL_TIME_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())

@Composable
fun TodoDetailScreen(
    component: TodoDetailComponent,
    onGoBack: () -> Unit,
) {
    val uiState by component.uiState.collectAsState()
    val showDeleteConfirm by component.showDeleteConfirm.collectAsState()
    val scheduleActionNotice by component.scheduleActionNotice.collectAsState()

    var showMoreMenu by remember { mutableStateOf(false) }
    var showTagPicker by remember { mutableStateOf(false) }
    var showAddTagDialog by remember { mutableStateOf(false) }

    val scheduleMissingDueDate = stringResource(R.string.schedule_missing_due_date)
    val scheduleCreated = stringResource(R.string.schedule_created_success)
    val scheduleCreateFailed = stringResource(R.string.schedule_created_failed)

    val focusManager = LocalFocusManager.current
    val handleBack = {
        focusManager.clearFocus()
        component.flushAndGoBack(onGoBack)
    }

    DisposableEffect(component) {
        onDispose {
            component.flushOnDispose()
        }
    }

    LaunchedEffect(scheduleActionNotice) {
        val message = when (scheduleActionNotice) {
            TodoDetailNotice.MissingDueDate -> scheduleMissingDueDate
            TodoDetailNotice.ScheduleCreated -> scheduleCreated
            TodoDetailNotice.ScheduleCreateFailed -> scheduleCreateFailed
            null -> null
        }
        if (message != null) {
            AppToastHost.showToast(message)
            component.clearScheduleActionNotice()
        }
    }

    BaseScreen(
        title = {
            Text(
                text = uiState.categoryTitle.ifEmpty { stringResource(R.string.marktodo) },
                style = MaterialTheme.typography.titleLargeEmphasized,
            )
        },
        actions = {
            val task = uiState.task
            if (task != null) {
                Box {
                    GlassIconButton(onClick = { showMoreMenu = true }) {
                        Icon(
                            imageVector = Icons.Outlined.LineMore,
                            contentDescription = stringResource(R.string.action_menu),
                        )
                    }
                    EnhancedDropdownMenu(
                        expanded = showMoreMenu,
                        onDismissRequest = { showMoreMenu = false },
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    stringResource(
                                        if (task.isStarred) R.string.cd_remove_star
                                        else R.string.action_star
                                    )
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.LineStar,
                                    contentDescription = null,
                                    tint = if (task.isStarred) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            },
                            onClick = {
                                showMoreMenu = false
                                component.handleEvent(TodoDetailUiEvent.ToggleStar)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_open_schedule)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.LineEventAvailable,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            onClick = {
                                showMoreMenu = false
                                component.handleEvent(TodoDetailUiEvent.OpenScheduleHub)
                            },
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(R.string.action_delete),
                                    color = MaterialTheme.colorScheme.error,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.LineDeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            },
                            onClick = {
                                showMoreMenu = false
                                component.handleEvent(TodoDetailUiEvent.DeleteTask)
                            },
                        )
                    }
                }
            }
        },
        isShowDefaultActions = false,
        onGoBack = handleBack,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                uiState.isLoading -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
                uiState.error != null -> {
                    Text(
                        text = uiState.error!!,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
                uiState.task != null -> {
                    TodoDetailContent(
                        task = uiState.task!!,
                        linkedSchedule = uiState.linkedSchedule,
                        isCreatingSchedule = uiState.isCreatingSchedule,
                        onDraftChanged = component::onContentDraftChanged,
                        onFlushPendingEdits = component::flushPendingEdits,
                        onToggleComplete = { component.handleEvent(TodoDetailUiEvent.ToggleComplete) },
                        onToggleStar = { component.handleEvent(TodoDetailUiEvent.ToggleStar) },
                        onOpenDatePicker = { component.handleEvent(TodoDetailUiEvent.ToggleDatePicker(true)) },
                        onClearDate = { component.handleEvent(TodoDetailUiEvent.UpdateDueDate(null)) },
                        onOpenTimePicker = { component.handleEvent(TodoDetailUiEvent.ToggleTimePicker(true)) },
                        onClearTime = { component.handleEvent(TodoDetailUiEvent.ClearDueTime) },
                        onRemoveTag = { tag -> component.handleEvent(TodoDetailUiEvent.ToggleTag(tag)) },
                        onOpenTagPicker = { showTagPicker = true },
                        onOpenSchedule = { component.handleEvent(TodoDetailUiEvent.OpenScheduleHub) },
                        onCreateSchedule = { component.handleEvent(TodoDetailUiEvent.CreateLinkedSchedule) },
                        onRemoveSchedule = { component.handleEvent(TodoDetailUiEvent.RemoveLinkedSchedule) },
                    )
                }
            }
        }
    }

    val currentTask = uiState.task
    if (uiState.showDatePicker && currentTask != null) {
        ChineseDatePickerDialog(
            initialDateMillis = currentTask.dueDate ?: System.currentTimeMillis(),
            onDismiss = { component.handleEvent(TodoDetailUiEvent.ToggleDatePicker(false)) },
            onDateSelected = { millis ->
                component.handleEvent(TodoDetailUiEvent.UpdateDueDate(millis))
            },
        )
    }

    if (uiState.showTimePicker && currentTask != null) {
        val calendar = Calendar.getInstance().apply {
            timeInMillis = currentTask.dueDate ?: System.currentTimeMillis()
        }
        ChineseTimePickerDialog(
            initialHour = calendar.get(Calendar.HOUR_OF_DAY),
            initialMinute = calendar.get(Calendar.MINUTE),
            onTimeSelected = { hour, minute ->
                component.handleEvent(TodoDetailUiEvent.UpdateDueTime(hour, minute))
            },
            onDismiss = { component.handleEvent(TodoDetailUiEvent.ToggleTimePicker(false)) },
        )
    }

    if (showTagPicker && currentTask != null) {
        TodoTagPickerSheet(
            availableTags = uiState.availableTags,
            selectedTags = currentTask.tags.toSet(),
            onToggleTag = { tag -> component.handleEvent(TodoDetailUiEvent.ToggleTag(tag)) },
            onAddTag = {
                showTagPicker = false
                showAddTagDialog = true
            },
            onDismiss = { showTagPicker = false },
        )
    }

    if (showAddTagDialog) {
        AddTagDialog(
            onDismiss = { showAddTagDialog = false },
            onConfirm = { name, colorArgb ->
                component.handleEvent(TodoDetailUiEvent.AddCustomTag(name, colorArgb))
                showAddTagDialog = false
            },
        )
    }

    // 删除确认对话框
    if (showDeleteConfirm && currentTask != null) {
        EnhancedAlertDialog(
            visible = true,
            containerColor = AppTheme.colors.getContainerSurfaceColor(),
            onDismissRequest = { component.dismissDeleteConfirm() },
            title = { Text(stringResource(R.string.action_delete)) },
            text = { Text(stringResource(R.string.dialog_delete_task_message, currentTask.title)) },
            confirmButton = {
                OneBoxDangerButton(
                    text = stringResource(R.string.action_delete),
                    onClick = { component.handleEvent(TodoDetailUiEvent.ConfirmDelete) },
                )
            },
            dismissButton = {
                OneSecondaryButton(
                    text = stringResource(R.string.action_cancel),
                    onClick = { component.dismissDeleteConfirm() },
                )
            },
        )
    }
}

@Composable
private fun TodoDetailContent(
    task: TodoTask,
    linkedSchedule: LinkedScheduleSnapshot?,
    isCreatingSchedule: Boolean,
    onDraftChanged: (title: String, note: String) -> Unit,
    onFlushPendingEdits: () -> Unit,
    onToggleComplete: () -> Unit,
    onToggleStar: () -> Unit,
    onOpenDatePicker: () -> Unit,
    onClearDate: () -> Unit,
    onOpenTimePicker: () -> Unit,
    onClearTime: () -> Unit,
    onRemoveTag: (String) -> Unit,
    onOpenTagPicker: () -> Unit,
    onOpenSchedule: () -> Unit,
    onCreateSchedule: () -> Unit,
    onRemoveSchedule: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    val noteFocusRequester = remember { FocusRequester() }
    val titleState = remember(task.id) { TextFieldState(initialText = task.title) }
    val noteState = remember(task.id) { TextFieldState(initialText = task.note.orEmpty()) }
    var titleWasFocused by remember(task.id) { mutableStateOf(false) }
    var noteWasFocused by remember(task.id) { mutableStateOf(false) }

    LaunchedEffect(titleState, noteState) {
        snapshotFlow { titleState.text.toString() to noteState.text.toString() }
            .drop(1)
            .collect { (title, note) ->
                onDraftChanged(title, note)
            }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(OneBoxDesignSystem.screenPadding),
        verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.blockSpacing),
    ) {
        // 标题行 + 完成状态（无框直编：外观与纯文本一致，点按即出光标）
        val titleStyle = MaterialTheme.typography.headlineSmall
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            TaskCompletionButton(
                task = task,
                onToggle = { onToggleComplete() },
                modifier = firstLineCenterAligned(titleStyle),
            )
            BasicTextField(
                state = titleState,
                textStyle = titleStyle.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                    textDecoration = if (task.isCompleted) TextDecoration.LineThrough else null,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.onPrimaryContainer),
                lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 1),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                onKeyboardAction = {
                    focusManager.clearFocus()
                    onFlushPendingEdits()
                },
                modifier = Modifier
                    .weight(1f)
                    .alignBy(FirstBaseline)
                    .onFocusChanged { focusState ->
                        if (titleWasFocused && !focusState.isFocused) {
                            if (titleState.text.isBlank()) {
                                titleState.setTextAndPlaceCursorAtEnd(task.title)
                            } else {
                                onFlushPendingEdits()
                            }
                        }
                        titleWasFocused = focusState.isFocused
                    },
                decorator = { innerTextField ->
                    Box(modifier = Modifier.fillMaxWidth()) {
                        if (titleState.text.isEmpty()) {
                            Text(
                                text = stringResource(R.string.dialog_add_task_hint),
                                style = titleStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                            )
                        }
                        innerTextField()
                    }
                },
            )
        }

        // 备注（无内嵌输入框，点整卡或正文即可直接输入）
        OneBoxSectionCard(
            onClick = { noteFocusRequester.requestFocus() },
        ) {
            OneBoxSectionHeader(title = stringResource(R.string.task_note))
            val noteStyle = MaterialTheme.typography.bodyLarge
            BasicTextField(
                state = noteState,
                textStyle = noteStyle.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.onPrimaryContainer),
                lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 1),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(noteFocusRequester)
                    .onFocusChanged { focusState ->
                        if (noteWasFocused && !focusState.isFocused) {
                            onFlushPendingEdits()
                        }
                        noteWasFocused = focusState.isFocused
                    },
                decorator = { innerTextField ->
                    Box(modifier = Modifier.fillMaxWidth()) {
                        if (noteState.text.isEmpty()) {
                            Text(
                                text = stringResource(R.string.dialog_add_task_note_hint),
                                style = noteStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                            )
                        }
                        innerTextField()
                    }
                },
            )
        }

        // 截止日期与具体时间（点按直选，无输入框轮廓）
        DueDateSectionCard(
            task = task,
            onOpenDatePicker = onOpenDatePicker,
            onClearDate = onClearDate,
            onOpenTimePicker = onOpenTimePicker,
            onClearTime = onClearTime,
        )

        // 标签（玻璃胶囊直显，轻点 × 移除，点 + 弹窗勾选/新建）
        TagsSectionCard(
            tags = task.tags,
            onRemoveTag = onRemoveTag,
            onOpenTagPicker = onOpenTagPicker,
        )

        // 日程联动
        OneBoxSectionCard {
            OneBoxSectionHeader(title = stringResource(R.string.schedule_section_title))
            ScheduleLinkStatus(
                dueDateMillis = task.dueDate,
                hasDueTime = task.hasDueTime,
                linked = linkedSchedule,
                joinOnSave = false,
                joining = isCreatingSchedule,
                explainPendingSave = false,
                onJoin = onCreateSchedule,
                onView = onOpenSchedule,
                onRemove = onRemoveSchedule,
                onCancelJoinOnSave = {},
            )
        }

        // 状态信息
        OneBoxSectionCard {
            OneBoxSectionHeader(title = stringResource(R.string.label_status))
            FlexBox(
                config = {
                    wrap(FlexWrap.Wrap)
                    columnGap(OneBoxDesignSystem.compactSpacing)
                    rowGap(OneBoxDesignSystem.compactSpacing)
                },
            ) {
                StatusChip(
                    label = if (task.isCompleted) {
                        stringResource(R.string.task_completed)
                    } else {
                        stringResource(R.string.task_pending)
                    },
                    isActive = task.isCompleted,
                    onClick = onToggleComplete,
                )
                if (task.isStarred) {
                    StatusChip(
                        label = stringResource(R.string.action_star),
                        isActive = true,
                        onClick = onToggleStar,
                    )
                }
                if (task.isOverdue) {
                    StatusChip(
                        label = stringResource(R.string.status_overdue),
                        isActive = true,
                    )
                }
            }
        }
    }
}

@Composable
private fun DueDateSectionCard(
    task: TodoTask,
    onOpenDatePicker: () -> Unit,
    onClearDate: () -> Unit,
    onOpenTimePicker: () -> Unit,
    onClearTime: () -> Unit,
) {
    val dueMillis = task.dueDate
    if (dueMillis == null) {
        OneBoxSectionCard(onClick = onOpenDatePicker) {
            OneBoxSectionHeader(title = stringResource(R.string.task_date))
            Text(
                text = stringResource(R.string.dialog_add_task_due_date_none),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
            )
        }
        return
    }

    val zoneId = remember { ZoneId.systemDefault() }
    val dateText = remember(dueMillis, zoneId) {
        Instant.ofEpochMilli(dueMillis).atZone(zoneId).format(DETAIL_DATE_FORMATTER)
    }
    val timeText = remember(dueMillis, task.hasDueTime, zoneId) {
        if (task.hasDueTime) {
            Instant.ofEpochMilli(dueMillis).atZone(zoneId).format(DETAIL_TIME_FORMATTER)
        } else {
            null
        }
    }
    val dateColor = when {
        task.isOverdue -> MaterialTheme.colorScheme.onErrorContainer
        task.isDueSoon -> MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    OneBoxSectionCard {
        OneBoxSectionHeader(title = stringResource(R.string.task_date))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.compactSpacing),
        ) {
            Text(
                text = dateText,
                style = MaterialTheme.typography.bodyLarge,
                color = dateColor,
                modifier = Modifier
                    .clip(OneBoxDesignSystem.chipShape)
                    .clickable(onClick = onOpenDatePicker)
                    .padding(vertical = 4.dp),
            )

            // 具体时间胶囊：有值显 HH:mm + 清除 ×，无值显轻量「选择时间」入口
            Row(
                modifier = Modifier
                    .clip(OneBoxDesignSystem.chipShape)
                    .glassBackground(
                        style = if (timeText != null) GlassStyle.Regular else GlassStyle.Thin,
                        shape = OneBoxDesignSystem.chipShape,
                        borderWidth = 0.dp,
                    )
                    .clickable(onClick = onOpenTimePicker)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineAccessTime,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = timeText ?: stringResource(R.string.action_select_time),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (timeText != null) {
                    Icon(
                        imageVector = Icons.Outlined.LineClose,
                        contentDescription = stringResource(R.string.action_clear_time),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(14.dp)
                            .clip(OneBoxDesignSystem.pillShape)
                            .clickable(onClick = onClearTime),
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            Box(
                modifier = Modifier
                    .clip(OneBoxDesignSystem.pillShape)
                    .clickable(onClick = onClearDate)
                    .padding(6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineClose,
                    contentDescription = stringResource(R.string.dialog_add_task_clear),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun TagsSectionCard(
    tags: List<String>,
    onRemoveTag: (String) -> Unit,
    onOpenTagPicker: () -> Unit,
) {
    OneBoxSectionCard {
        OneBoxSectionHeader(title = stringResource(R.string.task_tags))
        FlexBox(
            config = {
                wrap(FlexWrap.Wrap)
                columnGap(OneBoxDesignSystem.compactSpacing)
                rowGap(OneBoxDesignSystem.compactSpacing)
            },
        ) {
            tags.forEach { tag ->
                Row(
                    modifier = Modifier
                        .clip(OneBoxDesignSystem.chipShape)
                        .glassBackground(
                            style = GlassStyle.Regular,
                            shape = OneBoxDesignSystem.chipShape,
                            borderWidth = 0.dp,
                        )
                        .clickable(onClick = onOpenTagPicker)
                        .padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = tag,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Icon(
                        imageVector = Icons.Outlined.LineClose,
                        contentDescription = stringResource(R.string.action_delete),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(14.dp)
                            .clip(OneBoxDesignSystem.pillShape)
                            .clickable { onRemoveTag(tag) },
                    )
                }
            }

            Row(
                modifier = Modifier
                    .clip(OneBoxDesignSystem.chipShape)
                    .glassBackground(
                        style = GlassStyle.Thin,
                        shape = OneBoxDesignSystem.chipShape,
                        borderWidth = 0.dp,
                    )
                    .clickable(onClick = onOpenTagPicker)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = stringResource(R.string.action_add_tag),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp),
                )
                if (tags.isEmpty()) {
                    Text(
                        text = stringResource(R.string.action_add_tag),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun TodoTagPickerSheet(
    availableTags: List<TodoTag>,
    selectedTags: Set<String>,
    onToggleTag: (String) -> Unit,
    onAddTag: () -> Unit,
    onDismiss: () -> Unit,
) {
    EnhancedModalBottomSheet(
        visible = true,
        onDismiss = { if (!it) onDismiss() },
        title = stringResource(R.string.task_tags),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(
                    horizontal = OneBoxDesignSystem.screenPadding,
                    vertical = OneBoxDesignSystem.itemSpacing,
                ),
            verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.itemSpacing),
        ) {
            TagSelector(
                tags = availableTags,
                selectedTagNames = selectedTags,
                onToggle = onToggleTag,
                onAddTag = onAddTag,
            )
        }
    }
}

@Composable
private fun StatusChip(
    label: String,
    isActive: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = if (isActive) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        modifier = modifier
            .clip(OneBoxDesignSystem.chipShape)
            .glassBackground(
                style = if (isActive) GlassStyle.Dense else GlassStyle.Regular,
                shape = OneBoxDesignSystem.chipShape,
                color = if (isActive) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
                borderWidth = 0.dp,
            )
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}
