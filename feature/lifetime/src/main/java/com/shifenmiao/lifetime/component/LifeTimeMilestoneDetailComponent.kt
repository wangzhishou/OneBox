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

package com.shifenmiao.lifetime.component

import androidx.compose.runtime.Immutable
import com.arkivanov.decompose.ComponentContext
import com.shifenmiao.common.ai.AIPromptExecutor
import com.shifenmiao.storage.TokenStorage
import com.shifenmiao.network.AiRequestUrlResolver
import com.shifenmiao.lifetime.data.MilestoneAiInsightRepository
import com.shifenmiao.lifetime.data.PersonalMilestoneRepository
import com.shifenmiao.lifetime.domain.MilestoneInsightService
import com.shifenmiao.lifetime.domain.model.PersonalMilestone
import com.shifenmiao.database.lifetime.entity.MilestoneAiInsightEntity
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.navigation.Screen
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

@Immutable
data class MilestoneDetailUiState(
    val milestone: PersonalMilestone? = null,
    val currentInsight: String = "",
    val insights: List<MilestoneAiInsightEntity> = emptyList(),
    val isLoadingInsight: Boolean = false,
)

class LifeTimeMilestoneDetailComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val milestoneId: Long,
    @Assisted val onGoBack: () -> Unit,
    @Assisted val onNavigate: (Screen) -> Unit,
    dispatchersHolder: DispatchersHolder,
    private val repository: PersonalMilestoneRepository,
    private val insightRepository: MilestoneAiInsightRepository,
    private val insightService: MilestoneInsightService,
    private val aiPromptExecutor: AIPromptExecutor,
) : BaseComponent(dispatchersHolder, componentContext) {

    private val _uiState = MutableStateFlow(MilestoneDetailUiState())
    val uiState = _uiState.asStateFlow()

    init {
        observeMilestone()
        observeInsights()
    }

    /**
     * 观察而不是一次性读取：编辑返回后标题/日期要刷新。
     * 只在该详情第一次拿到记录时生成一次灵感，之后不再自动生成。
     */
    private fun observeMilestone() {
        var insightRequested = false
        repository.allMilestonesFlow
            .onEach { items ->
                val milestone = items.firstOrNull { it.id == milestoneId }
                _uiState.emit(_uiState.value.copy(milestone = milestone))
                if (milestone != null && !insightRequested) {
                    insightRequested = true
                    val engine = aiPromptExecutor.effectiveEngine() ?: return@onEach
                    val direct = AiRequestUrlResolver.resolveRequestRoute(engine) == AiRequestUrlResolver.RequestRoute.DIRECT
                    if (direct || (TokenStorage.isLogin() && TokenStorage.isVerified())) {
                        componentScope.launch { generateNewInsight() }
                    }
                }
            }
            .launchIn(componentScope)
    }

    private fun observeInsights() {
        componentScope.launch {
            insightRepository.observeByMilestone(milestoneId).collect { items ->
                _uiState.emit(
                    _uiState.value.copy(
                        insights = items,
                        currentInsight = items.firstOrNull()?.content.orEmpty(),
                    )
                )
            }
        }
    }

    private suspend fun generateNewInsight() {
        _uiState.emit(_uiState.value.copy(isLoadingInsight = true))
        val milestone = _uiState.value.milestone
        if (milestone == null) {
            _uiState.emit(_uiState.value.copy(isLoadingInsight = false))
            return
        }
        try {
            insightService.generateAndSave(milestone)
        } finally {
            _uiState.value = _uiState.value.copy(isLoadingInsight = false)
        }
    }

    fun refreshInsight() {
        aiPromptExecutor.runWithAccessGate(source = "lifetime_milestone") {
            componentScope.launch { generateNewInsight() }
        }
    }

    fun deleteInsight(id: Long) {
        componentScope.launch { insightRepository.deleteInsight(id) }
    }

    fun updateNote(note: String) {
        componentScope.launch {
            val current = _uiState.value.milestone ?: return@launch
            val updated = current.copy(note = note.takeIf { it.isNotBlank() })
            repository.updateMilestone(updated)
            _uiState.emit(_uiState.value.copy(milestone = updated))
        }
    }

    fun editMilestone() {
        onNavigate(Screen.LifeTimeAddMilestone(milestoneId = milestoneId))
    }

    fun deleteMilestone() {
        componentScope.launch {
            insightRepository.deleteByMilestone(milestoneId)
            _uiState.value.milestone?.let { repository.deleteMilestone(it) }
            onGoBack()
        }
    }

    @AssistedFactory
    interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            milestoneId: Long,
            onGoBack: () -> Unit,
            onNavigate: (Screen) -> Unit
        ): LifeTimeMilestoneDetailComponent
    }
}
