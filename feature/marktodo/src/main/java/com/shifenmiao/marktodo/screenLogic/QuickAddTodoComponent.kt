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
import com.shifenmiao.database.marktodo.repo.MarkTodoRepository
import com.shifenmiao.marktodo.R
import com.shifenmiao.marktodo.data.iconFromKey
import com.shifenmiao.marktodo.data.toModel
import com.shifenmiao.marktodo.domain.CreatedCategoryTracker
import com.shifenmiao.marktodo.domain.QuickAddTextParser
import com.shifenmiao.marktodo.model.AddTodoUiState
import com.shifenmiao.marktodo.model.QuickAddMetadataType
import com.shifenmiao.marktodo.model.QuickAddParseResult
import com.shifenmiao.marktodo.model.QuickAddTodoUiEvent
import com.shifenmiao.marktodo.model.QuickAddTodoUiState
import com.shifenmiao.marktodo.model.QuickAddToken
import com.shifenmiao.marktodo.model.QuickAddTokenType
import com.shifenmiao.marktodo.model.TodoCategory
import com.shifenmiao.marktodo.model.TodoTask
import com.shifenmiao.marktodo.service.MarkTodoSelectionStore
import com.shifenmiao.marktodo.service.MarkTodoServiceImpl
import com.shifenmiao.model.todo.TaskInput
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar

class QuickAddTodoComponent @AssistedInject internal constructor(
    @Assisted private val componentScope: CoroutineScope,
    @Assisted("onOpenAiAssistant") private val onOpenAiAssistant: (String) -> Unit,
    @ApplicationContext private val context: Context,
    private val repository: MarkTodoRepository,
    private val service: MarkTodoServiceImpl,
    private val selectionStore: MarkTodoSelectionStore,
) {
    private val _uiState = MutableStateFlow(QuickAddTodoUiState())
    val uiState: StateFlow<QuickAddTodoUiState> = _uiState.asStateFlow()
    private val createdCategoryTracker = CreatedCategoryTracker()

    init {
        componentScope.launch {
            repository.observeDashboard().collect { dashboard ->
                val categories = dashboard.map { relation ->
                    relation.category.toModel(
                        icon = iconFromKey(relation.category.iconKey.ifBlank { "inbox" }),
                        tasks = emptyList(),
                    )
                }
                val newestCreatedId = createdCategoryTracker.newestCreatedId(
                    dashboard.map { it.category.id to it.category.createdAt }
                )
                if (newestCreatedId != null) {
                    selectionStore.setLastCategoryId(newestCreatedId)
                }
                val current = _uiState.value
                val createdCategory = newestCreatedId?.let { id ->
                    categories.firstOrNull { it.id == id }
                }
                // 面板开着时才改当前选择；面板关着只更新默认分组，下次添加再用。
                val next = if (createdCategory != null && current.isVisible) {
                    current.copy(
                        categories = categories,
                        initialCategoryId = createdCategory.id,
                        selectedCategory = createdCategory,
                        manuallyEditedMetadata = current.manuallyEditedMetadata + QuickAddMetadataType.CATEGORY,
                    )
                } else {
                    val selectedCategoryId = when {
                        QuickAddMetadataType.CATEGORY in current.manuallyEditedMetadata ||
                            current.recognizedTokens.any { it.type == QuickAddTokenType.CATEGORY } -> {
                            current.selectedCategory?.id ?: TodoCategory.INBOX_ID
                        }
                        else -> current.initialCategoryId
                    }
                    current.copy(
                        categories = categories,
                        selectedCategory = categories.firstOrNull { it.id == selectedCategoryId },
                    )
                }
                _uiState.value = next
                reparseTitle()
            }
        }
        componentScope.launch {
            repository.observeTags().collect { tags ->
                _uiState.value = _uiState.value.copy(tags = tags.map { it.toModel() })
                reparseTitle()
            }
        }
    }

    fun open(
        initialCategoryId: String? = null,
        useInitialCategory: Boolean = initialCategoryId != null,
    ) {
        val current = _uiState.value
        val preferredCategoryId = if (useInitialCategory) {
            initialCategoryId ?: TodoCategory.INBOX_ID
        } else {
            selectionStore.getLastCategoryId()
        }
        _uiState.value = if (current.hasRestorableEdits) {
            val shouldUpdateCategory = useInitialCategory &&
                QuickAddMetadataType.CATEGORY !in current.manuallyEditedMetadata &&
                current.recognizedTokens.none { it.type == QuickAddTokenType.CATEGORY }
            current.copy(
                isVisible = true,
                showValidationErrors = false,
                initialCategoryId = if (shouldUpdateCategory) preferredCategoryId else current.initialCategoryId,
                selectedCategory = if (shouldUpdateCategory) {
                    current.categories.firstOrNull { it.id == preferredCategoryId }
                } else {
                    current.selectedCategory
                },
                titleFocusRequestId = current.titleFocusRequestId + 1,
            )
        } else {
            blankState(
                current = current,
                isVisible = true,
                preferredCategoryId = preferredCategoryId,
                requestFocus = true,
            )
        }
    }

    fun close() {
        if (_uiState.value.isSaving) return
        _uiState.value = _uiState.value.copy(
            isVisible = false,
            showDatePicker = false,
            showTimePicker = false,
        )
    }

    fun handleEvent(event: QuickAddTodoUiEvent): Boolean = when (event) {
        is QuickAddTodoUiEvent.UpdateTitle -> {
            updateTitle(event.title)
            true
        }

        is QuickAddTodoUiEvent.UpdateNote -> {
            _uiState.value = _uiState.value.copy(
                note = event.note.take(AddTodoUiState.NOTE_MAX_LENGTH),
            )
            true
        }

        is QuickAddTodoUiEvent.SelectCategory -> {
            selectionStore.setLastCategoryId(event.category?.id)
            _uiState.value = _uiState.value.copy(
                selectedCategory = event.category,
                manuallyEditedMetadata = _uiState.value.manuallyEditedMetadata + QuickAddMetadataType.CATEGORY,
            )
            true
        }

        is QuickAddTodoUiEvent.ToggleTag -> {
            val selected = _uiState.value.selectedTagNames
            _uiState.value = _uiState.value.copy(
                selectedTagNames = if (event.tagName in selected) selected - event.tagName else selected + event.tagName,
                manuallyEditedMetadata = _uiState.value.manuallyEditedMetadata + QuickAddMetadataType.TAG,
            )
            true
        }

        is QuickAddTodoUiEvent.SelectPriority -> {
            _uiState.value = _uiState.value.copy(
                priority = event.priority,
                manuallyEditedMetadata = _uiState.value.manuallyEditedMetadata + QuickAddMetadataType.PRIORITY,
            )
            true
        }

        is QuickAddTodoUiEvent.UpdateDueDate -> {
            val current = _uiState.value
            val updatedDate = event.dateMillis?.let { date ->
                if (current.hasDueTime && current.dueDateMillis != null) {
                    withTimeOfDay(date, current.dueDateMillis)
                } else {
                    startOfDay(date)
                }
            }
            _uiState.value = current.copy(
                dueDateMillis = updatedDate,
                hasDueTime = updatedDate != null && current.hasDueTime,
                showDatePicker = false,
                manuallyEditedMetadata = current.manuallyEditedMetadata + QuickAddMetadataType.DATE,
            )
            true
        }

        is QuickAddTodoUiEvent.UpdateDueTime -> {
            val current = _uiState.value
            val date = current.dueDateMillis ?: startOfDay(System.currentTimeMillis())
            _uiState.value = current.copy(
                dueDateMillis = withTimeOfDay(date, event.hour, event.minute),
                hasDueTime = true,
                showTimePicker = false,
                manuallyEditedMetadata = current.manuallyEditedMetadata + QuickAddMetadataType.TIME,
            )
            true
        }

        QuickAddTodoUiEvent.ClearDueTime -> {
            val current = _uiState.value
            _uiState.value = current.copy(
                dueDateMillis = current.dueDateMillis?.let(::startOfDay),
                hasDueTime = false,
                manuallyEditedMetadata = current.manuallyEditedMetadata + QuickAddMetadataType.TIME,
            )
            true
        }

        is QuickAddTodoUiEvent.DismissRecognizedToken -> {
            val metadataType = when (event.token.type) {
                QuickAddTokenType.DATE -> QuickAddMetadataType.DATE
                QuickAddTokenType.TIME -> QuickAddMetadataType.TIME
                QuickAddTokenType.PRIORITY -> QuickAddMetadataType.PRIORITY
                QuickAddTokenType.TAG -> QuickAddMetadataType.TAG
                QuickAddTokenType.CATEGORY -> QuickAddMetadataType.CATEGORY
            }
            val current = _uiState.value
            _uiState.value = current.copy(
                preservedContextMetadata = current.preservedContextMetadata - metadataType,
            )
            updateTitle(current.title, additionalSuppressedToken = event.token)
            true
        }

        QuickAddTodoUiEvent.ToggleDetails -> {
            _uiState.value = _uiState.value.copy(showDetails = !_uiState.value.showDetails)
            true
        }

        is QuickAddTodoUiEvent.ToggleDatePicker -> {
            _uiState.value = _uiState.value.copy(showDatePicker = event.show)
            true
        }

        is QuickAddTodoUiEvent.ToggleTimePicker -> {
            _uiState.value = _uiState.value.copy(showTimePicker = event.show)
            true
        }

        QuickAddTodoUiEvent.ClearDraft -> clearDraft()
        QuickAddTodoUiEvent.ShowAiCreate -> openAiAssistant()
        QuickAddTodoUiEvent.Submit -> submit()
    }

    private fun clearDraft(): Boolean {
        val current = _uiState.value
        if (current.isSaving || !current.hasUnsavedDraft) return false
        val snapshot = current
        _uiState.value = blankState(
            current = current,
            isVisible = current.isVisible,
            preferredCategoryId = current.initialCategoryId,
            requestFocus = true,
        )
        AppToastHost.showActionToast(
            message = context.getString(R.string.quick_add_draft_cleared),
            actionLabel = context.getString(R.string.action_undo),
            onAction = { restoreDraft(snapshot) },
        )
        return true
    }

    private fun restoreDraft(snapshot: QuickAddTodoUiState) {
        val latest = _uiState.value
        if (latest.isSaving || latest.hasUnsavedDraft) return
        val restoredCategoryId = snapshot.selectedCategory?.id
        _uiState.value = snapshot.copy(
            isVisible = true,
            isSaving = false,
            showDatePicker = false,
            showTimePicker = false,
            showValidationErrors = false,
            categories = latest.categories,
            tags = latest.tags,
            selectedCategory = restoredCategoryId?.let { id ->
                latest.categories.firstOrNull { it.id == id }
            },
            titleFocusRequestId = latest.titleFocusRequestId + 1,
        )
    }

    private fun blankState(
        current: QuickAddTodoUiState,
        isVisible: Boolean,
        preferredCategoryId: String?,
        requestFocus: Boolean,
    ): QuickAddTodoUiState = QuickAddTodoUiState(
        isVisible = isVisible,
        categories = current.categories,
        tags = current.tags,
        initialCategoryId = preferredCategoryId,
        selectedCategory = current.categories.firstOrNull { it.id == preferredCategoryId },
        titleFocusRequestId = if (requestFocus) current.titleFocusRequestId + 1 else current.titleFocusRequestId,
    )

    private fun openAiAssistant(): Boolean {
        val title = _uiState.value.title.trim()
        val prompt = buildString {
            append(context.getString(R.string.quick_add_ai_prompt_prefix))
            if (title.isNotEmpty()) {
                append('：')
                append('\n')
                append(title)
            }
            // 末尾保留换行，跳过去后可以继续补充多行需求。
            append('\n')
        }
        onOpenAiAssistant(prompt)
        _uiState.value = _uiState.value.copy(isVisible = false)
        return true
    }

    private fun submit(): Boolean {
        val current = _uiState.value
        val title = current.cleanedTitle.trim()
        if (current.isSaving) return false
        if (title.isBlank()) {
            _uiState.value = current.copy(showValidationErrors = true)
            return false
        }

        val input = TaskInput(
            categoryId = current.selectedCategory?.id,
            title = title,
            note = current.note.trim().takeIf { it.isNotBlank() },
            dueDateMillis = current.dueDateMillis,
            tags = current.selectedTagNames.toList(),
            priority = current.priority,
            hasDueTime = current.hasDueTime && current.dueDateMillis != null,
        )
        _uiState.value = current.copy(isSaving = true, showValidationErrors = false)
        componentScope.launch {
            val result = service.createTask(input = input, source = "UI:QuickAddTodoSheet")
            if (result.isSuccess) {
                selectionStore.setLastCategoryId(input.categoryId)
                AppToastHost.showToast(context.getString(R.string.snackbar_task_added))
                _uiState.value = _uiState.value.copy(
                    isVisible = false,
                    isSaving = false,
                    showDatePicker = false,
                    showTimePicker = false,
                )
                // 面板滑出期间保持原布局尺寸，避免高度骤缩打断 hide 动画导致弹窗卡住不消失。
                delay(DRAFT_RESET_AFTER_CLOSE_MS)
                if (!_uiState.value.isVisible) {
                    _uiState.value = blankState(
                        current = _uiState.value,
                        isVisible = false,
                        preferredCategoryId = input.categoryId,
                        requestFocus = false,
                    )
                }
            } else {
                _uiState.value = _uiState.value.copy(isSaving = false)
                AppToastHost.showToast(context.getString(R.string.error_save_failed))
            }
        }
        return true
    }

    private fun reparseTitle() {
        val current = _uiState.value
        if (current.title.isNotEmpty()) updateTitle(current.title)
    }

    private fun updateTitle(title: String, additionalSuppressedToken: QuickAddToken? = null) {
        val current = _uiState.value
        val result = QuickAddTextParser.parse(title, current.categories, current.tags)
        val suppressedKeys = current.suppressedTokenKeys + listOfNotNull(additionalSuppressedToken?.key)
        val activeTokens = result.tokens.filterNot { it.key in suppressedKeys }
        val updated = current.copy(
            title = title,
            cleanedTitle = result.cleanedTitle,
            recognizedTokens = activeTokens,
            suppressedTokenKeys = suppressedKeys.intersect(result.tokens.map { it.key }.toSet()),
            showValidationErrors = current.showValidationErrors && result.cleanedTitle.isBlank(),
        )
        _uiState.value = applyParsedMetadata(updated, result, activeTokens)
    }

    private fun applyParsedMetadata(
        current: QuickAddTodoUiState,
        result: QuickAddParseResult,
        activeTokens: List<QuickAddToken>,
    ): QuickAddTodoUiState {
        val manual = current.manuallyEditedMetadata
        val preserved = current.preservedContextMetadata
        val activeTypes = activeTokens.map { it.type }.toSet()
        var selectedCategory = current.selectedCategory
        var selectedTags = current.selectedTagNames
        var priority = current.priority
        var dueDate = current.dueDateMillis
        var hasDueTime = current.hasDueTime

        val categoryToken = activeTokens.firstOrNull { it.type == QuickAddTokenType.CATEGORY }
        if (QuickAddMetadataType.CATEGORY !in manual &&
            (categoryToken != null || QuickAddMetadataType.CATEGORY !in preserved)
        ) {
            selectedCategory = current.categories.firstOrNull {
                it.id == (categoryToken?.value ?: current.initialCategoryId)
            }
        }
        if (QuickAddMetadataType.TAG !in manual &&
            (QuickAddTokenType.TAG in activeTypes || QuickAddMetadataType.TAG !in preserved)
        ) {
            selectedTags = activeTokens.filter { it.type == QuickAddTokenType.TAG }
                .map { it.value }
                .distinctBy { it.lowercase() }
                .toSet()
        }
        if (QuickAddMetadataType.PRIORITY !in manual &&
            (QuickAddTokenType.PRIORITY in activeTypes || QuickAddMetadataType.PRIORITY !in preserved)
        ) {
            priority = activeTokens.firstOrNull { it.type == QuickAddTokenType.PRIORITY }
                ?.value?.toIntOrNull() ?: TodoTask.PRIORITY_MEDIUM
        }

        val hasDateToken = QuickAddTokenType.DATE in activeTypes
        val hasTimeToken = QuickAddTokenType.TIME in activeTypes
        if (QuickAddMetadataType.DATE !in manual &&
            (hasDateToken || QuickAddMetadataType.DATE !in preserved)
        ) {
            dueDate = if (hasDateToken || hasTimeToken) result.dueDateMillis?.let(::startOfDay) else null
            val keepExistingTime = current.hasDueTime && (
                QuickAddMetadataType.TIME in manual ||
                    (QuickAddMetadataType.TIME in preserved && !hasTimeToken)
                )
            if (dueDate != null && keepExistingTime) {
                current.dueDateMillis?.let { dueDate = withTimeOfDay(dueDate!!, it) }
                hasDueTime = true
            } else if (QuickAddMetadataType.TIME !in manual) {
                hasDueTime = false
            }
            hasDueTime = hasDueTime && dueDate != null
        }
        if (QuickAddMetadataType.TIME !in manual &&
            (hasTimeToken || QuickAddMetadataType.TIME !in preserved)
        ) {
            if (hasTimeToken && result.dueTimeMinutes != null) {
                val timeDate = dueDate ?: result.dueDateMillis
                if (timeDate != null) {
                    dueDate = withTimeOfDay(
                        timeDate,
                        result.dueTimeMinutes / 60,
                        result.dueTimeMinutes % 60,
                    )
                    hasDueTime = true
                }
            } else if (!hasTimeToken) {
                dueDate = dueDate?.let(::startOfDay)
                hasDueTime = false
            }
        }

        return current.copy(
            selectedCategory = selectedCategory,
            selectedTagNames = selectedTags,
            priority = priority,
            dueDateMillis = dueDate,
            hasDueTime = hasDueTime && dueDate != null,
        )
    }

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentScope: CoroutineScope,
            @Assisted("onOpenAiAssistant") onOpenAiAssistant: (String) -> Unit,
        ): QuickAddTodoComponent
    }
}

private const val DRAFT_RESET_AFTER_CLOSE_MS = 500L

private fun startOfDay(millis: Long): Long = Calendar.getInstance().apply {
    timeInMillis = millis
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis

private fun withTimeOfDay(dateMillis: Long, timeMillis: Long): Long {
    val time = Calendar.getInstance().apply { timeInMillis = timeMillis }
    return withTimeOfDay(dateMillis, time.get(Calendar.HOUR_OF_DAY), time.get(Calendar.MINUTE))
}

private fun withTimeOfDay(dateMillis: Long, hour: Int, minute: Int): Long = Calendar.getInstance().apply {
    timeInMillis = dateMillis
    set(Calendar.HOUR_OF_DAY, hour)
    set(Calendar.MINUTE, minute)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis
