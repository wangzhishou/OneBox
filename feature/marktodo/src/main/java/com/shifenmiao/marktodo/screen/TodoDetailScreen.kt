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

package com.shifenmiao.marktodo.screen

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.wanbaohe.base.ui.picker.ChineseDatePickerDialog
import com.wanbaohe.base.ui.picker.ChineseTimePickerDialog
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.marktodo.R
import com.shifenmiao.marktodo.components.TaskCompletionButton
import com.shifenmiao.marktodo.components.firstLineCenterAligned
import com.shifenmiao.marktodo.components.TaskDateField
import com.shifenmiao.marktodo.components.TaskTimeField
import com.shifenmiao.marktodo.model.TodoDetailNotice
import com.shifenmiao.marktodo.model.TodoDetailUiEvent
import com.shifenmiao.marktodo.components.ScheduleLinkStatus
import com.shifenmiao.marktodo.model.TodoTask
import com.shifenmiao.marktodo.screenLogic.TodoDetailComponent
import com.wanbaohe.schedule.model.LinkedScheduleSnapshot
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.system.OneBoxDangerButton
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxOutlinedTextField
import com.wanbaohe.core.ui.widget.system.OneBoxSectionCard
import com.wanbaohe.core.ui.widget.system.OneBoxSectionHeader
import com.wanbaohe.core.ui.widget.system.OnePrimaryButton
import com.wanbaohe.core.ui.widget.system.OneSecondaryButton
import java.util.Calendar
import com.t8rin.imagetoolbox.core.resources.icons.ArrowBack
import com.t8rin.imagetoolbox.core.resources.icons.Check
import com.t8rin.imagetoolbox.core.resources.icons.Delete
import com.t8rin.imagetoolbox.core.resources.icons.Edit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStar
import com.t8rin.imagetoolbox.core.resources.icons.line.LineEventAvailable
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronLeft

@Composable
fun TodoDetailScreen(
    component: TodoDetailComponent,
    onGoBack: () -> Unit
) {
    val uiState by component.uiState.collectAsState()
    val showDeleteConfirm by component.showDeleteConfirm.collectAsState()
    val scheduleActionNotice by component.scheduleActionNotice.collectAsState()

    val scheduleMissingDueDate = stringResource(R.string.schedule_missing_due_date)
    val scheduleCreated = stringResource(R.string.schedule_created_success)
    val scheduleCreateFailed = stringResource(R.string.schedule_created_failed)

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
                style = MaterialTheme.typography.titleMedium
            )
        },
        navigationIcon = {
            IconButton(onClick = {
                if (uiState.isEditing) {
                    component.handleEvent(TodoDetailUiEvent.CancelEdit)
                } else {
                    onGoBack()
                }
            }) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineChevronLeft,
                    contentDescription = stringResource(com.shifenmiao.core.R.string.back_button)
                )
            }
        },
        actions = {
            if (uiState.isEditing) {
                // 编辑模式下右上角显示保存按钮
                IconButton(onClick = { component.handleEvent(TodoDetailUiEvent.SaveEdit) }) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Check,
                        contentDescription = stringResource(R.string.action_confirm)
                    )
                }
            } else if (uiState.task != null) {
                // 查看模式下的操作按钮
                IconButton(onClick = { component.handleEvent(TodoDetailUiEvent.EnterEditMode) }) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Edit,
                        contentDescription = stringResource(R.string.action_edit)
                    )
                }
                IconButton(onClick = { component.handleEvent(TodoDetailUiEvent.ToggleStar) }) {
                    Icon(
                        imageVector = if (uiState.task!!.isStarred) com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineStar else Icons.Outlined.StarBorder,
                        contentDescription = stringResource(R.string.action_star),
                        tint = if (uiState.task!!.isStarred) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { component.handleEvent(TodoDetailUiEvent.OpenScheduleHub) }) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineEventAvailable,
                        contentDescription = stringResource(R.string.action_open_schedule)
                    )
                }
                IconButton(onClick = { component.handleEvent(TodoDetailUiEvent.DeleteTask) }) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Delete,
                        contentDescription = stringResource(R.string.action_delete),
                        tint = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        },
        isShowDefaultActions = false,
        onGoBack = {
            if (uiState.isEditing) {
                component.handleEvent(TodoDetailUiEvent.CancelEdit)
            } else {
                onGoBack()
            }
        }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                uiState.isLoading -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                uiState.error != null -> {
                    Text(
                        text = uiState.error!!,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                uiState.task != null -> {
                    if (uiState.isEditing) {
                        TodoEditContent(
                            title = uiState.editTitle,
                            note = uiState.editNote,
                            tagsText = uiState.editTagsText,
                            dueDateMillis = uiState.editDueDateMillis,
                            hasDueTime = uiState.editHasDueTime,
                            titleError = uiState.hasTitleError,
                            showValidationErrors = uiState.showValidationErrors,
                            onTitleChange = { component.handleEvent(TodoDetailUiEvent.UpdateEditTitle(it)) },
                            onNoteChange = { component.handleEvent(TodoDetailUiEvent.UpdateEditNote(it)) },
                            onTagsChange = { component.handleEvent(TodoDetailUiEvent.UpdateEditTags(it)) },
                            onDueDateChange = { component.handleEvent(TodoDetailUiEvent.UpdateEditDueDate(it)) },
                            onDueTimeChange = { hour, minute ->
                                component.handleEvent(TodoDetailUiEvent.UpdateEditDueTime(hour, minute))
                            },
                            onClearTime = { component.handleEvent(TodoDetailUiEvent.ClearEditDueTime) },
                            onToggleDatePicker = { component.handleEvent(TodoDetailUiEvent.ToggleDatePicker(it)) },
                            onToggleTimePicker = { component.handleEvent(TodoDetailUiEvent.ToggleTimePicker(it)) },
                            showDatePicker = uiState.showDatePicker,
                            showTimePicker = uiState.showTimePicker,
                            onSave = { component.handleEvent(TodoDetailUiEvent.SaveEdit) },
                            onCancel = { component.handleEvent(TodoDetailUiEvent.CancelEdit) }
                        )
                    } else {
                        TodoDetailContent(
                            task = uiState.task!!,
                            linkedSchedule = uiState.linkedSchedule,
                            isCreatingSchedule = uiState.isCreatingSchedule,
                            onToggleComplete = { component.handleEvent(TodoDetailUiEvent.ToggleComplete) },
                            onOpenSchedule = { component.handleEvent(TodoDetailUiEvent.OpenScheduleHub) },
                            onCreateSchedule = { component.handleEvent(TodoDetailUiEvent.CreateLinkedSchedule) },
                            onRemoveSchedule = { component.handleEvent(TodoDetailUiEvent.RemoveLinkedSchedule) },
                        )
                    }
                }
            }
        }
    }

    // 删除确认对话框
    if (showDeleteConfirm && uiState.task != null) {
        EnhancedAlertDialog(
            visible = true,
            containerColor = MaterialTheme.colorScheme.surface,
            onDismissRequest = { component.dismissDeleteConfirm() },
            title = { Text(stringResource(R.string.action_delete)) },
            text = { Text(stringResource(R.string.dialog_delete_task_message, uiState.task!!.title)) },
            confirmButton = {
                OneBoxDangerButton(
                    text = stringResource(R.string.action_delete),
                    onClick = { component.handleEvent(TodoDetailUiEvent.ConfirmDelete) }
                )
            },
            dismissButton = {
                OneSecondaryButton(
                    text = stringResource(R.string.action_cancel),
                    onClick = { component.dismissDeleteConfirm() }
                )
            }
        )
    }

    BackHandler {
        when {
            showDeleteConfirm -> component.dismissDeleteConfirm()
            uiState.isEditing -> component.handleEvent(TodoDetailUiEvent.CancelEdit)
            else -> onGoBack()
        }
    }
}

@Composable
private fun TodoDetailContent(
    task: TodoTask,
    linkedSchedule: LinkedScheduleSnapshot?,
    isCreatingSchedule: Boolean,
    onToggleComplete: () -> Unit,
    onOpenSchedule: () -> Unit,
    onCreateSchedule: () -> Unit,
    onRemoveSchedule: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(OneBoxDesignSystem.screenPadding),
        verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.blockSpacing)
    ) {
        // 标题行 + 完成状态（多行标题时复选框与第一行字形居中对齐）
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
            Text(
                text = task.title,
                style = titleStyle,
                textDecoration = if (task.isCompleted) TextDecoration.LineThrough else null,
                modifier = Modifier
                    .weight(1f)
                    .alignBy(FirstBaseline),
            )
        }

        // 备注
        if (!task.note.isNullOrBlank()) {
            OneBoxSectionCard {
                OneBoxSectionHeader(title = stringResource(R.string.task_note))
                Text(
                    text = task.note,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 截止日期
        if (task.dueDate != null) {
            OneBoxSectionCard {
                OneBoxSectionHeader(title = stringResource(R.string.task_date))
                val dateStr = android.text.format.DateFormat.format(
                    if (task.hasDueTime) "yyyy-MM-dd HH:mm" else "yyyy-MM-dd",
                    task.dueDate
                ).toString()
                val isOverdue = task.isOverdue
                Text(
                    text = dateStr,
                    style = MaterialTheme.typography.bodyLarge,
                    color = when {
                        isOverdue -> MaterialTheme.colorScheme.onErrorContainer
                        task.isDueSoon -> MaterialTheme.colorScheme.onTertiaryContainer
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }

        // 标签
        if (task.tags.isNotEmpty()) {
            OneBoxSectionCard {
                OneBoxSectionHeader(title = stringResource(R.string.task_tags))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.compactSpacing)
                ) {
                    task.tags.forEach { tag ->
                        Text(
                            text = tag,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier
                                .glassBackground(style = GlassStyle.Regular)
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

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
            Row(
                horizontalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.blockSpacing)
            ) {
                StatusChip(
                    label = if (task.isCompleted) stringResource(R.string.task_completed) else stringResource(R.string.task_pending),
                    isActive = task.isCompleted
                )
                if (task.isStarred) {
                    StatusChip(label = stringResource(R.string.action_star), isActive = true)
                }
                if (task.isOverdue) {
                    StatusChip(label = stringResource(R.string.status_overdue), isActive = true)
                }
            }
        }
    }
}

@Composable
private fun StatusChip(
    label: String,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = if (isActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier
            .glassBackground(
                style = if (isActive) GlassStyle.Dense else GlassStyle.Regular,
                shape = OneBoxDesignSystem.chipShape
            )
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
}

@Composable
private fun TodoEditContent(
    title: String,
    note: String,
    tagsText: String,
    dueDateMillis: Long?,
    hasDueTime: Boolean,
    titleError: Boolean,
    showValidationErrors: Boolean,
    onTitleChange: (String) -> Unit,
    onNoteChange: (String) -> Unit,
    onTagsChange: (String) -> Unit,
    onDueDateChange: (Long?) -> Unit,
    onDueTimeChange: (Int, Int) -> Unit,
    onClearTime: () -> Unit,
    onToggleDatePicker: (Boolean) -> Unit,
    onToggleTimePicker: (Boolean) -> Unit,
    showDatePicker: Boolean,
    showTimePicker: Boolean,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(OneBoxDesignSystem.screenPadding),
        verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.blockSpacing)
    ) {
        // 标题输入
        OneBoxOutlinedTextField(
            value = title,
            onValueChange = onTitleChange,
            singleLine = true,
            placeholder = { Text(text = stringResource(R.string.dialog_add_task_hint)) },
            modifier = Modifier.fillMaxWidth(),
            isError = titleError,
            supportingText = if (titleError) {
                { Text(text = stringResource(R.string.validation_task_title_required), style = MaterialTheme.typography.bodySmall) }
            } else null,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Next)
        )

        // 备注输入
        OneBoxOutlinedTextField(
            value = note,
            onValueChange = onNoteChange,
            placeholder = { Text(text = stringResource(R.string.dialog_add_task_note_hint)) },
            modifier = Modifier.fillMaxWidth(),
            minLines = 3,
            maxLines = 6,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Next)
        )

        // 截止日期与可选具体时间
        TaskDateField(
            dueDateMillis = dueDateMillis,
            onClearDate = { onDueDateChange(null) },
            onSelectDate = { onToggleDatePicker(true) },
            placeholder = { Text(text = stringResource(R.string.dialog_add_task_due_date)) },
            modifier = Modifier.fillMaxWidth()
        )
        if (dueDateMillis != null) {
            TaskTimeField(
                dueDateMillis = dueDateMillis,
                hasDueTime = hasDueTime,
                onSelectTime = { onToggleTimePicker(true) },
                onClearTime = onClearTime,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // 标签输入
        OneBoxOutlinedTextField(
            value = tagsText,
            onValueChange = onTagsChange,
            placeholder = { Text(text = stringResource(R.string.dialog_add_task_tags_hint)) },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(OneBoxDesignSystem.blockSpacing))
    }

    if (showDatePicker) {
        ChineseDatePickerDialog(
            initialDateMillis = dueDateMillis ?: System.currentTimeMillis(),
            onDismiss = { onToggleDatePicker(false) },
            onDateSelected = onDueDateChange
        )
    }

    if (showTimePicker) {
        val calendar = Calendar.getInstance().apply {
            timeInMillis = dueDateMillis ?: System.currentTimeMillis()
        }
        ChineseTimePickerDialog(
            initialHour = calendar.get(Calendar.HOUR_OF_DAY),
            initialMinute = calendar.get(Calendar.MINUTE),
            onTimeSelected = onDueTimeChange,
            onDismiss = { onToggleTimePicker(false) }
        )
    }
}
