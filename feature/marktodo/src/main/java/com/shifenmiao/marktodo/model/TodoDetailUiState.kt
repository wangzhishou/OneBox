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

package com.shifenmiao.marktodo.model

import androidx.compose.runtime.Immutable
import com.wanbaohe.schedule.model.LinkedScheduleSnapshot

/**
 * 待办详情页的 UI 状态（全字段所见即所得直编，不再区分查看/编辑态）
 */
@Immutable
data class TodoDetailUiState(
    val task: TodoTask? = null,
    val categoryTitle: String = "",
    val availableTags: List<TodoTag> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val isCreatingSchedule: Boolean = false,
    val linkedSchedule: LinkedScheduleSnapshot? = null,
    val showDatePicker: Boolean = false,
    val showTimePicker: Boolean = false,
)

sealed interface TodoDetailNotice {
    data object MissingDueDate : TodoDetailNotice
    data object ScheduleCreated : TodoDetailNotice
    data object ScheduleCreateFailed : TodoDetailNotice
}

/**
 * 待办详情页的用户事件
 */
sealed interface TodoDetailUiEvent {
    // 任务状态与操作
    data object ToggleComplete : TodoDetailUiEvent
    data object ToggleStar : TodoDetailUiEvent
    data object DeleteTask : TodoDetailUiEvent
    data object ConfirmDelete : TodoDetailUiEvent
    data object OpenScheduleHub : TodoDetailUiEvent
    data object CreateLinkedSchedule : TodoDetailUiEvent
    data object RemoveLinkedSchedule : TodoDetailUiEvent

    // 所见即所得字段更新
    data class UpdateDueDate(val dateMillis: Long?) : TodoDetailUiEvent
    data class UpdateDueTime(val hour: Int, val minute: Int) : TodoDetailUiEvent
    data object ClearDueTime : TodoDetailUiEvent
    data class ToggleTag(val tagName: String) : TodoDetailUiEvent
    data class AddCustomTag(val name: String, val colorArgb: Int?) : TodoDetailUiEvent
    data class ToggleDatePicker(val show: Boolean) : TodoDetailUiEvent
    data class ToggleTimePicker(val show: Boolean) : TodoDetailUiEvent
}
