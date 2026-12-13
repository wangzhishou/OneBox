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

package com.shifenmiao.marktodo.screenLogic

import android.content.Context
import com.arkivanov.decompose.ComponentContext
import com.shifenmiao.database.marktodo.repo.MarkTodoRepository
import com.shifenmiao.marktodo.R
import com.shifenmiao.marktodo.data.toModel
import com.shifenmiao.marktodo.model.TodoDetailNotice
import com.shifenmiao.marktodo.model.TodoDetailUiEvent
import com.shifenmiao.marktodo.model.TodoDetailUiState
import com.shifenmiao.marktodo.model.TodoTask
import com.shifenmiao.marktodo.service.MarkTodoServiceImpl
import com.shifenmiao.model.todo.TaskInput
import com.t8rin.imagetoolbox.core.domain.coroutines.AppScope
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.schedule.service.ScheduleService
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Calendar

class TodoDetailComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted("taskId") val taskId: String,
    @Assisted("categoryId") val categoryId: String?,
    @Assisted val onGoBack: () -> Unit,
    @Assisted val onNavigate: (Screen) -> Unit,
    @ApplicationContext private val context: Context,
    dispatchersHolder: DispatchersHolder,
    private val repository: MarkTodoRepository,
    private val service: MarkTodoServiceImpl,
    private val scheduleService: ScheduleService,
    private val appScope: AppScope,
) : BaseComponent(dispatchersHolder, componentContext) {

    private val _uiState = MutableStateFlow(TodoDetailUiState())
    val uiState: StateFlow<TodoDetailUiState> = _uiState.asStateFlow()

    private val _showDeleteConfirm = MutableStateFlow(false)
    val showDeleteConfirm: StateFlow<Boolean> = _showDeleteConfirm.asStateFlow()

    private val _scheduleActionNotice = MutableStateFlow<TodoDetailNotice?>(null)
    val scheduleActionNotice: StateFlow<TodoDetailNotice?> = _scheduleActionNotice.asStateFlow()

    private val persistMutex = Mutex()
    private var autoSaveJob: Job? = null
    private var draftTitle: String = ""
    private var draftNote: String = ""
    private var hasTextDraftChange: Boolean = false
    private var isDeleted: Boolean = false

    init {
        componentScope.launch {
            loadTask()
        }
        componentScope.launch {
            repository.observeTags().collect { tags ->
                _uiState.value = _uiState.value.copy(availableTags = tags.map { it.toModel() })
            }
        }
        componentScope.launch {
            scheduleService.observeLinkedSchedule(taskId).collect { linked ->
                _uiState.value = _uiState.value.copy(linkedSchedule = linked)
            }
        }
    }

    fun handleEvent(event: TodoDetailUiEvent): Boolean {
        return when (event) {
            is TodoDetailUiEvent.ToggleComplete -> {
                toggleComplete()
                true
            }
            is TodoDetailUiEvent.ToggleStar -> {
                toggleStar()
                true
            }
            is TodoDetailUiEvent.DeleteTask -> {
                _showDeleteConfirm.value = true
                true
            }
            is TodoDetailUiEvent.ConfirmDelete -> {
                confirmDelete()
                true
            }
            is TodoDetailUiEvent.OpenScheduleHub -> {
                openScheduleHub()
                true
            }
            is TodoDetailUiEvent.CreateLinkedSchedule -> {
                createLinkedSchedule()
                true
            }
            is TodoDetailUiEvent.RemoveLinkedSchedule -> {
                removeLinkedSchedule()
                true
            }
            is TodoDetailUiEvent.UpdateDueDate -> {
                updateDueDate(event.dateMillis)
                true
            }
            is TodoDetailUiEvent.UpdateDueTime -> {
                updateDueTime(event.hour, event.minute)
                true
            }
            TodoDetailUiEvent.ClearDueTime -> {
                clearDueTime()
                true
            }
            is TodoDetailUiEvent.ToggleTag -> {
                toggleTag(event.tagName)
                true
            }
            is TodoDetailUiEvent.AddCustomTag -> {
                addCustomTag(event.name, event.colorArgb)
                true
            }
            is TodoDetailUiEvent.ToggleDatePicker -> {
                _uiState.value = _uiState.value.copy(showDatePicker = event.show)
                true
            }
            is TodoDetailUiEvent.ToggleTimePicker -> {
                _uiState.value = _uiState.value.copy(showTimePicker = event.show)
                true
            }
        }
    }

    /** 标题或备注输入变化时防抖自动保存 */
    fun onContentDraftChanged(title: String, note: String) {
        val task = _uiState.value.task ?: return
        if (isDeleted) return
        draftTitle = title
        draftNote = note
        val normalizedTitle = title.trim()
        val normalizedNote = note.trim().takeIf { it.isNotBlank() }
        val changed = normalizedTitle.isNotEmpty() &&
            (normalizedTitle != task.title || normalizedNote != task.note)
        hasTextDraftChange = changed
        autoSaveJob?.cancel()
        if (changed) {
            autoSaveJob = componentScope.launch {
                delay(AUTO_SAVE_DEBOUNCE_MILLIS)
                persistDraftSnapshot()
            }
        }
    }

    /** 失焦时立即刷盘未提交的文字改动 */
    fun flushPendingEdits() {
        autoSaveJob?.cancel()
        if (!hasTextDraftChange || isDeleted) return
        componentScope.launch {
            persistDraftSnapshot()
        }
    }

    /** 返回前落盘挂起的文字改动，保证返回列表即见最新内容 */
    fun flushAndGoBack(onNavigateBack: () -> Unit = onGoBack) {
        autoSaveJob?.cancel()
        if (!hasTextDraftChange || isDeleted) {
            onNavigateBack()
            return
        }
        componentScope.launch {
            persistDraftSnapshot()
            onNavigateBack()
        }
    }

    /** 外部销毁页面（如系统手势直退）时使用应用级协程兜底刷盘 */
    fun flushOnDispose() {
        autoSaveJob?.cancel()
        if (!hasTextDraftChange || isDeleted) return
        val task = _uiState.value.task ?: return
        val target = applyDraftTextTo(task) ?: return
        hasTextDraftChange = false
        appScope.launch {
            persistTask(target, syncSchedule = true, showFailureToast = false)
        }
    }

    fun dismissDeleteConfirm() {
        _showDeleteConfirm.value = false
    }

    fun clearScheduleActionNotice() {
        _scheduleActionNotice.value = null
    }

    private suspend fun loadTask() {
        _uiState.value = _uiState.value.copy(isLoading = true)
        try {
            val task = service.getTask(taskId)
            if (task != null) {
                val category = categoryId?.let { service.getCategoryWithTasks(it) }
                draftTitle = task.title
                draftNote = task.note.orEmpty()
                hasTextDraftChange = false
                _uiState.value = _uiState.value.copy(
                    task = task,
                    categoryTitle = category?.title ?: "",
                    isLoading = false,
                    error = null,
                )
            } else {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = context.getString(R.string.error_todo_not_found),
                )
            }
        } catch (e: Exception) {
            _uiState.value = _uiState.value.copy(
                isLoading = false,
                error = e.message ?: context.getString(R.string.error_load_failed),
            )
        }
    }

    private fun applyDraftTextTo(task: TodoTask): TodoTask? {
        val normalizedTitle = draftTitle.trim().ifBlank { task.title }
        val normalizedNote = draftNote.trim().takeIf { it.isNotBlank() }
        if (normalizedTitle == task.title && normalizedNote == task.note) return null
        return task.copy(
            title = normalizedTitle,
            note = normalizedNote,
            updatedAt = System.currentTimeMillis(),
        )
    }

    private suspend fun persistDraftSnapshot() {
        if (isDeleted) return
        val task = _uiState.value.task ?: return
        val updated = applyDraftTextTo(task) ?: run {
            hasTextDraftChange = false
            return
        }
        hasTextDraftChange = false
        _uiState.value = _uiState.value.copy(task = updated)
        persistTask(updated, syncSchedule = true, showFailureToast = true)
    }

    private fun updateDueDate(dateMillis: Long?) {
        val current = _uiState.value.task ?: return
        val updatedDate = dateMillis?.let { date ->
            Calendar.getInstance().apply {
                timeInMillis = date
                if (current.hasDueTime && current.dueDate != null) {
                    val previousTime = Calendar.getInstance().apply {
                        timeInMillis = current.dueDate
                    }
                    set(Calendar.HOUR_OF_DAY, previousTime.get(Calendar.HOUR_OF_DAY))
                    set(Calendar.MINUTE, previousTime.get(Calendar.MINUTE))
                } else {
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                }
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }
        val base = applyDraftTextTo(current) ?: current
        val updated = base.copy(
            dueDate = updatedDate,
            hasDueTime = updatedDate != null && current.hasDueTime,
            updatedAt = System.currentTimeMillis(),
        )
        autoSaveJob?.cancel()
        hasTextDraftChange = false
        _uiState.value = _uiState.value.copy(
            task = updated,
            showDatePicker = false,
        )
        componentScope.launch {
            persistTask(updated, syncSchedule = true, showFailureToast = true)
        }
    }

    private fun updateDueTime(hour: Int, minute: Int) {
        val current = _uiState.value.task ?: return
        val date = current.dueDate ?: return
        val updatedDate = Calendar.getInstance().apply {
            timeInMillis = date
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val base = applyDraftTextTo(current) ?: current
        val updated = base.copy(
            dueDate = updatedDate,
            hasDueTime = true,
            updatedAt = System.currentTimeMillis(),
        )
        autoSaveJob?.cancel()
        hasTextDraftChange = false
        _uiState.value = _uiState.value.copy(
            task = updated,
            showTimePicker = false,
        )
        componentScope.launch {
            persistTask(updated, syncSchedule = true, showFailureToast = true)
        }
    }

    private fun clearDueTime() {
        val current = _uiState.value.task ?: return
        val date = current.dueDate ?: return
        val updatedDate = Calendar.getInstance().apply {
            timeInMillis = date
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val base = applyDraftTextTo(current) ?: current
        val updated = base.copy(
            dueDate = updatedDate,
            hasDueTime = false,
            updatedAt = System.currentTimeMillis(),
        )
        autoSaveJob?.cancel()
        hasTextDraftChange = false
        _uiState.value = _uiState.value.copy(task = updated)
        componentScope.launch {
            persistTask(updated, syncSchedule = true, showFailureToast = true)
        }
    }

    private fun toggleTag(tagName: String) {
        val current = _uiState.value.task ?: return
        val nextTags = if (tagName in current.tags) {
            current.tags.filterNot { it == tagName }
        } else {
            current.tags + tagName
        }
        val base = applyDraftTextTo(current) ?: current
        val updated = base.copy(
            tags = nextTags,
            updatedAt = System.currentTimeMillis(),
        )
        autoSaveJob?.cancel()
        hasTextDraftChange = false
        _uiState.value = _uiState.value.copy(task = updated)
        componentScope.launch {
            persistTask(updated, syncSchedule = false, showFailureToast = true)
        }
    }

    private fun addCustomTag(name: String, colorArgb: Int?) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val existing = _uiState.value.availableTags
            .firstOrNull { it.name.equals(trimmed, ignoreCase = true) }
        if (existing != null) {
            if (existing.name !in _uiState.value.task?.tags.orEmpty()) {
                toggleTag(existing.name)
            }
            return
        }
        componentScope.launch {
            service.createTag(
                name = trimmed,
                colorArgb = colorArgb,
                source = "UI:TodoDetailScreen",
            ).onSuccess {
                val current = _uiState.value.task ?: return@onSuccess
                if (trimmed !in current.tags) {
                    toggleTag(trimmed)
                }
            }.onFailure {
                AppToastHost.showToast(context.getString(R.string.error_create_tag_failed))
            }
        }
    }

    private suspend fun persistTask(
        updatedTask: TodoTask,
        syncSchedule: Boolean,
        showFailureToast: Boolean,
    ) {
        persistMutex.withLock {
            if (isDeleted) return@withLock
            service.updateTask(
                taskId = updatedTask.id,
                input = TaskInput(
                    categoryId = updatedTask.categoryId,
                    title = updatedTask.title,
                    note = updatedTask.note,
                    dueDateMillis = updatedTask.dueDate,
                    tags = updatedTask.tags,
                    priority = updatedTask.priority,
                    hasDueTime = updatedTask.hasDueTime,
                ),
                source = "UI:TodoDetailScreen",
            ).onSuccess {
                if (syncSchedule) {
                    val scheduleSynced = runCatching {
                        updatedTask.dueDate?.let { dueDate ->
                            scheduleService.syncTaskDeadlineEventIfExists(
                                linkedTaskId = updatedTask.id,
                                title = updatedTask.title,
                                description = updatedTask.note,
                                dueAtMillis = dueDate,
                                source = "UI:TodoDetailScreen:SyncSchedule",
                                isAllDay = !updatedTask.hasDueTime,
                            ).isSuccess
                        } ?: scheduleService.deleteEventsByLinkedTaskId(updatedTask.id).isSuccess
                    }.getOrDefault(false)
                    if (!scheduleSynced && showFailureToast) {
                        AppToastHost.showToast(context.getString(R.string.schedule_sync_failed))
                    }
                }
            }.onFailure {
                if (showFailureToast) {
                    AppToastHost.showToast(context.getString(R.string.error_save_failed))
                }
            }
        }
    }

    private fun toggleComplete() {
        val task = _uiState.value.task ?: return
        val newValue = !task.isCompleted
        val effectiveTitle = draftTitle.trim().ifBlank { task.title }
        _uiState.value = _uiState.value.copy(task = task.copy(isCompleted = newValue))

        componentScope.launch {
            service.toggleTaskComplete(
                taskId = task.id,
                isCompleted = newValue,
                taskTitle = effectiveTitle,
                source = "UI:TodoDetailScreen",
            )
        }
    }

    private fun toggleStar() {
        val task = _uiState.value.task ?: return
        val newValue = !task.isStarred
        val effectiveTitle = draftTitle.trim().ifBlank { task.title }
        _uiState.value = _uiState.value.copy(task = task.copy(isStarred = newValue))

        componentScope.launch {
            service.toggleTaskStar(
                taskId = task.id,
                isStarred = newValue,
                taskTitle = effectiveTitle,
                source = "UI:TodoDetailScreen",
            )
        }
    }

    private fun confirmDelete() {
        val task = _uiState.value.task ?: return
        _showDeleteConfirm.value = false
        autoSaveJob?.cancel()
        hasTextDraftChange = false
        isDeleted = true

        componentScope.launch {
            service.deleteTask(
                taskId = task.id,
                taskTitle = task.title,
                source = "UI:TodoDetailScreen",
            ).onSuccess {
                onGoBack()
            }.onFailure {
                isDeleted = false
                AppToastHost.showToast(context.getString(R.string.error_delete_failed))
            }
        }
    }

    private fun openScheduleHub() {
        val task = _uiState.value.task ?: return
        flushPendingEdits()
        onNavigate(
            Screen.Schedule(
                linkedTaskId = task.id,
                focusDateMillis = task.dueDate,
            )
        )
    }

    private fun createLinkedSchedule() {
        val current = _uiState.value.task ?: return
        val dueDate = current.dueDate ?: run {
            _scheduleActionNotice.value = TodoDetailNotice.MissingDueDate
            return
        }
        val effectiveTitle = draftTitle.trim().ifBlank { current.title }
        val effectiveNote = draftNote.trim().takeIf { it.isNotBlank() }

        _uiState.value = _uiState.value.copy(isCreatingSchedule = true)

        componentScope.launch {
            if (hasTextDraftChange) {
                persistDraftSnapshot()
            }
            val result = scheduleService.createTaskDeadlineEvent(
                linkedTaskId = current.id,
                title = effectiveTitle,
                description = effectiveNote,
                dueAtMillis = dueDate,
                source = "UI:TodoDetailScreen",
                isAllDay = !current.hasDueTime,
            )
            _uiState.value = _uiState.value.copy(isCreatingSchedule = false)

            result.onSuccess {
                _scheduleActionNotice.value = TodoDetailNotice.ScheduleCreated
            }.onFailure {
                _scheduleActionNotice.value = TodoDetailNotice.ScheduleCreateFailed
            }
        }
    }

    private fun removeLinkedSchedule() {
        componentScope.launch {
            scheduleService.deleteEventsByLinkedTaskId(taskId)
                .onSuccess {
                    AppToastHost.showToast(context.getString(R.string.schedule_removed))
                }
                .onFailure {
                    AppToastHost.showToast(context.getString(R.string.schedule_join_failed))
                }
        }
    }

    private companion object {
        const val AUTO_SAVE_DEBOUNCE_MILLIS = 600L
    }

    @AssistedFactory
    interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            @Assisted("taskId") taskId: String,
            @Assisted("categoryId") categoryId: String?,
            onGoBack: () -> Unit,
            onNavigate: (Screen) -> Unit,
        ): TodoDetailComponent
    }
}
