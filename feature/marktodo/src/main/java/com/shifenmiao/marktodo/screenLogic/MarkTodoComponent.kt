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

package com.shifenmiao.marktodo.screenLogic

import android.content.Context
import com.arkivanov.decompose.ComponentContext
import com.shifenmiao.database.marktodo.repo.MarkTodoRepository
import com.shifenmiao.marktodo.R
import com.shifenmiao.marktodo.data.iconFromKey
import com.shifenmiao.marktodo.data.toModel
import com.shifenmiao.marktodo.model.DialogState
import com.shifenmiao.marktodo.model.MarkTodoUiEvent
import com.shifenmiao.marktodo.model.MarkTodoUiState
import com.shifenmiao.marktodo.model.TaskCompletionFilter
import com.shifenmiao.marktodo.model.TaskSortConfig
import com.shifenmiao.marktodo.model.TaskSortMode
import com.shifenmiao.marktodo.model.TodoCategory
import com.shifenmiao.marktodo.model.TodoTag
import com.shifenmiao.marktodo.model.TodoTask
import com.shifenmiao.marktodo.model.withQuickDateExclusivity
import com.shifenmiao.marktodo.service.MarkTodoServiceImpl
import com.shifenmiao.model.ai.AIConversationEntryType
import com.shifenmiao.model.ai.Conversation
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.tencent.mmkv.MMKV
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.navigation.Screen
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class MarkTodoComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val onNavigate: (Screen) -> Unit,
    @ApplicationContext private val context: Context,
    dispatchersHolder: DispatchersHolder,
    private val repository: MarkTodoRepository,
    private val service: MarkTodoServiceImpl,
    quickAddTodoFactory: QuickAddTodoComponent.Factory,
) : BaseComponent(dispatchersHolder, componentContext) {

    val quickAddTodoComponent = quickAddTodoFactory(componentScope) { prompt ->
        onNavigate(
            Screen.AITabChatScreen(
                Conversation(
                    entryType = AIConversationEntryType.ASSISTANT,
                    title = context.getString(R.string.quick_add_ai_dialog_title),
                    template = prompt,
                )
            )
        )
    }

    private val prefs by lazy { MMKV.mmkvWithID("marktodo_home") }
    private val completionRemovalJobs = mutableMapOf<String, Job>()

    private val _uiState = MutableStateFlow(
        MarkTodoUiState(
            statusTab = prefs.decodeString(KEY_STATUS_TAB, null)
                ?.let { runCatching { TaskCompletionFilter.valueOf(it) }.getOrNull() }
                ?: TaskCompletionFilter.ALL,
            sort = TaskSortConfig(
                mode = prefs.decodeString(KEY_SORT_MODE, null)
                    ?.let { runCatching { TaskSortMode.valueOf(it) }.getOrNull() }
                    ?: TaskSortMode.MANUAL,
                ascending = prefs.decodeBool(KEY_SORT_ASCENDING, true),
            ),
            // 首次进入默认网格（瀑布流双列），用户手动切换后的偏好仍按 MMKV 存的值走
            isGridView = prefs.decodeBool(KEY_GRID_VIEW, true),
        )
    )
    val uiState: StateFlow<MarkTodoUiState> = _uiState.asStateFlow()

    private val _categoriesState = MutableStateFlow<List<TodoCategory>>(emptyList())
    val categoriesState: StateFlow<List<TodoCategory>> = _categoriesState.asStateFlow()

    private val _tasksState = MutableStateFlow<List<TodoTask>>(emptyList())
    val tasksState: StateFlow<List<TodoTask>> = _tasksState.asStateFlow()

    private val _tagsState = MutableStateFlow<List<TodoTag>>(emptyList())
    val tagsState: StateFlow<List<TodoTag>> = _tagsState.asStateFlow()

    private val _dialogState = MutableStateFlow<DialogState>(DialogState.Dismissed)
    val dialogState: StateFlow<DialogState> = _dialogState.asStateFlow()

    init {
        componentScope.launch {
            service.ensurePresetTags(defaultPresetTagNames())
        }
        componentScope.launch {
            repository.observeTags().collect { tags ->
                _tagsState.value = tags.map { it.toModel() }
            }
        }
        componentScope.launch {
            repository.observeDashboard().collect { dashboardData ->
                _categoriesState.value = dashboardData.map { relation ->
                    val safeIconKey = relation.category.iconKey.ifBlank { "inbox" }
                    relation.category.toModel(
                        icon = iconFromKey(safeIconKey),
                        tasks = relation.tasks.map { it.toModel() }.sortedBy { it.sortOrder },
                    )
                }
            }
        }
        componentScope.launch {
            repository.observeAll().collect { tasks ->
                _tasksState.value = tasks.map { it.toModel() }
            }
        }
    }

    fun handleEvent(event: MarkTodoUiEvent): Boolean {
        when (event) {
            is MarkTodoUiEvent.CategoryClicked -> openCategory(event.category)
            MarkTodoUiEvent.AddCategoryClicked -> onNavigate(
                Screen.MarkTodoRouter(Screen.MarkTodoRouter.MarkTodoType.AddCategory())
            )
            is MarkTodoUiEvent.EditCategoryClicked -> onNavigate(
                Screen.MarkTodoRouter(
                    Screen.MarkTodoRouter.MarkTodoType.AddCategory(
                        editingCategoryId = event.category.id,
                    )
                )
            )
            is MarkTodoUiEvent.DeleteCategory -> {
                _dialogState.value = DialogState.DeleteCategoryConfirm(event.category)
            }
            is MarkTodoUiEvent.ConfirmDeleteCategory -> deleteCategory(event.category)
            is MarkTodoUiEvent.TaskClicked -> openTaskEditor(event.task)
            is MarkTodoUiEvent.AddTaskClicked -> {
                quickAddTodoComponent.open(initialCategoryId = event.category?.id)
            }
            is MarkTodoUiEvent.ToggleTaskComplete -> toggleTaskComplete(event.task)
            is MarkTodoUiEvent.ToggleTaskStar -> toggleTaskStar(event.task)
            is MarkTodoUiEvent.DuplicateTask -> duplicateTask(event.task)
            is MarkTodoUiEvent.DeleteTask -> deleteTask(event.task)
            is MarkTodoUiEvent.SelectStatusTab -> {
                _uiState.value = _uiState.value.copy(statusTab = event.tab)
                prefs.encode(KEY_STATUS_TAB, event.tab.name)
            }
            is MarkTodoUiEvent.SearchQueryChanged -> {
                _uiState.value = _uiState.value.copy(searchQuery = event.query)
            }
            is MarkTodoUiEvent.TagOnTaskClicked -> {
                val filter = _uiState.value.filter
                val selected = !filter.tagNames.contains(event.tagName)
                _uiState.value = _uiState.value.copy(
                    filter = filter.copy(
                        tagNames = if (selected) setOf(event.tagName) else filter.tagNames - event.tagName,
                    ).withQuickDateExclusivity()
                )
            }
            is MarkTodoUiEvent.SetFilter -> {
                _uiState.value = _uiState.value.copy(
                    filter = event.filter.withQuickDateExclusivity()
                )
            }
            is MarkTodoUiEvent.SetSort -> updateSort(event.sort)
            MarkTodoUiEvent.ShowFilterSortSheet -> {
                _uiState.value = _uiState.value.copy(isFilterSortSheetVisible = true)
            }
            MarkTodoUiEvent.DismissFilterSortSheet -> {
                _uiState.value = _uiState.value.copy(isFilterSortSheetVisible = false)
            }
            is MarkTodoUiEvent.ApplyFilterSort -> {
                _uiState.value = _uiState.value.copy(
                    filter = event.filter.withQuickDateExclusivity(),
                    isFilterSortSheetVisible = false,
                )
                updateSort(event.sort)
            }
            MarkTodoUiEvent.ClearFilters -> {
                _uiState.value = _uiState.value.copy(filter = com.shifenmiao.marktodo.model.TaskFilter())
            }
            is MarkTodoUiEvent.SetGridView -> {
                _uiState.value = _uiState.value.copy(isGridView = event.isGrid)
                prefs.encode(KEY_GRID_VIEW, event.isGrid)
            }
            is MarkTodoUiEvent.SetReorderMode -> {
                _uiState.value = _uiState.value.copy(isReorderMode = event.enabled)
            }
            is MarkTodoUiEvent.ReorderCategories -> reorderCategories(event)
            MarkTodoUiEvent.DismissDialog -> dismissDialog()
            MarkTodoUiEvent.NavigateBack -> Unit
        }
        return true
    }

    private fun openCategory(category: TodoCategory) {
        val safeTitle = if (category.isInbox) {
            context.getString(R.string.p1_inbox)
        } else {
            category.title.ifBlank { context.getString(R.string.category_unnamed) }
        }
        onNavigate(
            Screen.MarkTodoRouter(
                Screen.MarkTodoRouter.MarkTodoType.CategoryDetail(
                    categoryId = category.id,
                    categoryTitle = safeTitle,
                )
            )
        )
    }

    private fun openTaskEditor(task: TodoTask) {
        onNavigate(
            Screen.MarkTodoRouter(
                Screen.MarkTodoRouter.MarkTodoType.AddTodo(
                    initialCategoryId = task.categoryId,
                    editingTaskId = task.id,
                )
            )
        )
    }

    private fun deleteCategory(category: TodoCategory) {
        if (_uiState.value.isDeletingCategory) return
        _uiState.value = _uiState.value.copy(isDeletingCategory = true)
        componentScope.launch {
            service.deleteCategory(
                categoryId = category.id,
                categoryTitle = category.title,
                source = "UI:MarkTodoScreen",
            ).onSuccess {
                _dialogState.value = DialogState.Dismissed
                _uiState.value = _uiState.value.copy(isDeletingCategory = false)
            }.onFailure {
                _uiState.value = _uiState.value.copy(isDeletingCategory = false)
                AppToastHost.showFailureToast(R.string.error_delete_failed)
            }
        }
    }

    private fun reorderCategories(event: MarkTodoUiEvent.ReorderCategories) {
        val all = _categoriesState.value
        if (event.fromIndex !in event.visibleCategoryIds.indices ||
            event.toIndex !in event.visibleCategoryIds.indices
        ) return

        val reorderedVisible = event.visibleCategoryIds.toMutableList().apply {
            add(event.toIndex, removeAt(event.fromIndex))
        }
        val visibleIds = reorderedVisible.toSet()
        val queue = ArrayDeque(reorderedVisible)
        val mergedIds = all.map { category ->
            if (category.id in visibleIds) queue.removeFirst() else category.id
        }
        val previous = all
        val byId = all.associateBy { it.id }
        _categoriesState.value = mergedIds.mapNotNull(byId::get)

        componentScope.launch {
            service.reorderCategories(
                orderedIds = mergedIds,
                source = "UI:MarkTodoScreen",
            ).onFailure {
                _categoriesState.value = previous
                AppToastHost.showFailureToast(R.string.p1_error_update_failed)
            }
        }
    }

    private fun toggleTaskComplete(task: TodoTask) {
        val newValue = !task.isCompleted
        val wasPending = task.id in _uiState.value.pendingCompletionIds
        completionRemovalJobs.remove(task.id)?.cancel()
        setCompletionPending(task.id, newValue)
        if (newValue) scheduleCompletionRemoval(task.id)
        updateTask(task.id) {
            it.copy(
                isCompleted = newValue,
                completedAt = if (newValue) System.currentTimeMillis() else null,
            )
        }

        componentScope.launch {
            service.toggleTaskComplete(
                taskId = task.id,
                isCompleted = newValue,
                taskTitle = task.title,
                source = "UI:MarkTodoScreen",
            ).onSuccess {
                if (newValue && _tasksState.value.firstOrNull { it.id == task.id }?.isCompleted == true) {
                    AppToastHost.showActionToast(
                        message = context.getString(R.string.p1_task_completed_toast),
                        actionLabel = context.getString(R.string.action_undo),
                        onAction = { undoCompletion(task.id) },
                    )
                }
            }.onFailure {
                completionRemovalJobs.remove(task.id)?.cancel()
                setCompletionPending(task.id, false)
                if (!newValue && wasPending && task.isCompleted) {
                    setCompletionPending(task.id, true)
                    scheduleCompletionRemoval(task.id)
                }
                updateTask(task.id) { current ->
                    if (current.isCompleted == newValue) {
                        current.copy(isCompleted = task.isCompleted, completedAt = task.completedAt)
                    } else {
                        current
                    }
                }
                AppToastHost.showFailureToast(R.string.p1_error_update_failed)
            }
        }
    }

    private fun undoCompletion(taskId: String) {
        _tasksState.value.firstOrNull { it.id == taskId && it.isCompleted }?.let(::toggleTaskComplete)
    }

    private fun scheduleCompletionRemoval(taskId: String) {
        setCompletionPending(taskId, true)
        completionRemovalJobs[taskId] = componentScope.launch {
            delay(COMPLETION_UNDO_WINDOW_MILLIS)
            completionRemovalJobs.remove(taskId)
            setCompletionPending(taskId, false)
        }
    }

    private fun setCompletionPending(taskId: String, pending: Boolean) {
        val ids = _uiState.value.pendingCompletionIds
        _uiState.value = _uiState.value.copy(
            pendingCompletionIds = if (pending) ids + taskId else ids - taskId,
        )
    }

    private fun toggleTaskStar(task: TodoTask) {
        val newValue = !task.isStarred
        updateTask(task.id) { it.copy(isStarred = newValue) }
        componentScope.launch {
            service.toggleTaskStar(
                taskId = task.id,
                isStarred = newValue,
                taskTitle = task.title,
                source = "UI:MarkTodoScreen",
            ).onFailure {
                updateTask(task.id) { current ->
                    if (current.isStarred == newValue) current.copy(isStarred = task.isStarred) else current
                }
                AppToastHost.showFailureToast(R.string.p1_error_update_failed)
            }
        }
    }

    private fun duplicateTask(task: TodoTask) {
        componentScope.launch {
            service.duplicateTask(
                taskId = task.id,
                source = "UI:MarkTodoScreen",
            ).onSuccess {
                AppToastHost.showToast(context.getString(R.string.snackbar_task_duplicated))
            }.onFailure {
                AppToastHost.showFailureToast(R.string.error_save_failed)
            }
        }
    }

    private fun deleteTask(task: TodoTask) {
        componentScope.launch {
            service.deleteTask(
                taskId = task.id,
                taskTitle = task.title,
                source = "UI:MarkTodoScreen",
            ).onFailure {
                AppToastHost.showFailureToast(R.string.error_delete_failed)
            }
        }
    }

    private fun updateTask(taskId: String, transform: (TodoTask) -> TodoTask) {
        _tasksState.value = _tasksState.value.map { task ->
            if (task.id == taskId) transform(task) else task
        }
    }

    private fun updateSort(sort: TaskSortConfig) {
        _uiState.value = _uiState.value.copy(sort = sort)
        prefs.encode(KEY_SORT_MODE, sort.mode.name)
        prefs.encode(KEY_SORT_ASCENDING, sort.ascending)
    }

    private fun dismissDialog() {
        if (!_uiState.value.isDeletingCategory) {
            _dialogState.value = DialogState.Dismissed
        }
    }

    private fun defaultPresetTagNames(): Map<String, String> = mapOf(
        "preset_work" to context.getString(R.string.preset_tag_work),
        "preset_study" to context.getString(R.string.preset_tag_study),
        "preset_life" to context.getString(R.string.preset_tag_life),
        "preset_health" to context.getString(R.string.preset_tag_health),
        "preset_travel" to context.getString(R.string.preset_tag_travel),
    )

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            onNavigate: (Screen) -> Unit,
        ): MarkTodoComponent
    }

    private companion object {
        const val KEY_STATUS_TAB = "status_tab"
        const val KEY_GRID_VIEW = "grid_view"
        const val KEY_SORT_MODE = "sort_mode"
        const val KEY_SORT_ASCENDING = "sort_ascending"
        const val COMPLETION_UNDO_WINDOW_MILLIS = 6500L
    }
}
