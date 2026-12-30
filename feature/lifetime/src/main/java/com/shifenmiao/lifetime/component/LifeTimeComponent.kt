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
import com.shifenmiao.lifetime.data.CountdownEventRepository
import com.shifenmiao.lifetime.data.FrequencyEventRepository
import com.shifenmiao.lifetime.data.LifeTimeRepository
import com.shifenmiao.lifetime.data.PersonalMilestoneRepository
import com.shifenmiao.lifetime.domain.CountdownCalculator
import com.shifenmiao.lifetime.domain.CountdownSeedService
import com.shifenmiao.lifetime.domain.FrequencyCalculator
import com.shifenmiao.lifetime.domain.LifeTimeCalculator
import com.shifenmiao.lifetime.domain.LifeTimeData
import com.shifenmiao.lifetime.domain.PersonalMilestoneCalculator
import com.shifenmiao.lifetime.domain.RemainingLifeData
import com.shifenmiao.lifetime.domain.model.CountdownStatus
import com.shifenmiao.lifetime.domain.model.FrequencyEvent
import com.shifenmiao.lifetime.domain.model.FrequencyEventStats
import com.shifenmiao.lifetime.domain.model.MilestoneStatus
import com.shifenmiao.lifetime.domain.model.PersonalMilestone
import com.wanbaohe.lifetime.ui.TimeDisplayMode
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.navigation.Screen
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import java.time.LocalDate

/**
 * 秒级时钟状态：独立于 [LifeTimeUiState]，仅由沙漏与时间读数订阅，
 * 避免每秒 tick 触发整个主页（倒数日、纪念日、频率网格）跟着重组。
 */
@Immutable
data class LifeTimeClockState(
    val pastTimeData: LifeTimeData = LifeTimeData(),
    val remainingLifeData: RemainingLifeData = RemainingLifeData(),
)

@Immutable
data class LifeTimeUiState(
    val startDate: LocalDate? = null,
    val targetAge: Int = 80,
    val motionEnabled: Boolean = true,
    val soundEnabled: Boolean = false,
    val frequencyEventStats: List<FrequencyEventStats> = emptyList(),
    val allEvents: List<FrequencyEvent> = emptyList(),
    val personalMilestones: List<MilestoneStatus> = emptyList(),
    val countdowns: List<CountdownStatus> = emptyList(),
    val timeDisplayMode: TimeDisplayMode = TimeDisplayMode.PAST,
    val isLifeProgressExpanded: Boolean = true,
    val isLoading: Boolean = false,
    val isDemoMode: Boolean = false
)

class LifeTimeComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val onNavigate: (Screen) -> Unit,
    @Assisted val onGoBack: () -> Unit,
    dispatchersHolder: DispatchersHolder,
    private val repository: LifeTimeRepository,
    private val frequencyEventRepository: FrequencyEventRepository,
    private val personalMilestoneRepository: PersonalMilestoneRepository,
    private val countdownRepository: CountdownEventRepository,
    private val countdownSeedService: CountdownSeedService,
    private val countdownCalculator: CountdownCalculator,
) : BaseComponent(dispatchersHolder, componentContext) {

    private val _uiState = MutableStateFlow(LifeTimeUiState())
    val uiState = _uiState.asStateFlow()

    private val _clockState = MutableStateFlow(LifeTimeClockState())
    val clockState = _clockState.asStateFlow()

    @Volatile
    private var currentEnabledEvents: List<FrequencyEvent> = emptyList()

    @Volatile
    private var currentMilestones: List<PersonalMilestone> = emptyList()

    init {
        repository.motionEnabled
            .onEach { enabled -> _uiState.update { it.copy(motionEnabled = enabled) } }
            .launchIn(componentScope)
        repository.soundEnabled
            .onEach { enabled -> _uiState.update { it.copy(soundEnabled = enabled) } }
            .launchIn(componentScope)

        loadDates()
        loadTargetAge()
        loadFrequencyEvents()
        loadAllEvents()
        loadPersonalMilestones()
        loadCountdowns()
        initializePresetEvents()
        seedPresetCountdowns()
        startRealTimeUpdate()
    }

    private fun loadDates() {
        repository.birthDateFlow
            .onEach { startDate ->
                val isRealDateSet = startDate != null
                // 演示数据别用整 25 年：余天会恒为 0，看着像 bug
                val dateToUse = startDate ?: LifeTimeCalculator.demoBirthDate()
                var currentTargetAge = 80
                _uiState.update { state ->
                    currentTargetAge = state.targetAge
                    state.copy(
                        startDate = dateToUse,
                        isLoading = false,
                        isDemoMode = !isRealDateSet,
                        frequencyEventStats = FrequencyCalculator.calculateAll(currentEnabledEvents, dateToUse, currentTargetAge),
                        personalMilestones = PersonalMilestoneCalculator.calculateAll(currentMilestones, dateToUse),
                    )
                }
                refreshClock(dateToUse, currentTargetAge)
            }
            .launchIn(componentScope)
    }

    private fun loadTargetAge() {
        repository.targetAgeFlow
            .onEach { age ->
                var currentStartDate: LocalDate? = null
                _uiState.update { state ->
                    currentStartDate = state.startDate
                    if (currentStartDate != null) {
                        state.copy(
                            targetAge = age,
                            frequencyEventStats = FrequencyCalculator.calculateAll(currentEnabledEvents, currentStartDate, age),
                        )
                    } else {
                        state.copy(targetAge = age)
                    }
                }
                currentStartDate?.let { refreshClock(it, age) }
            }
            .launchIn(componentScope)
    }

    private fun refreshClock(startDate: LocalDate, targetAge: Int) {
        _clockState.value = LifeTimeClockState(
            pastTimeData = LifeTimeCalculator.calculatePastTime(startDate),
            remainingLifeData = LifeTimeCalculator.calculateRemainingLife(startDate, targetAge),
        )
    }

    private fun startRealTimeUpdate() {
        componentScope.launch {
            var lastDate = LocalDate.now()
            while (isActive) {
                val stateSnapshot = _uiState.value
                stateSnapshot.startDate?.let { refreshClock(it, stateSnapshot.targetAge) }

                val nowDate = LocalDate.now()
                if (nowDate != lastDate) {
                    lastDate = nowDate
                    // 倒数日、频率与纪念日均为天级数据，仅在跨天时重算
                    _uiState.update { state ->
                        val startDate = state.startDate
                        val refreshedCountdowns = countdownCalculator.calculateAll(
                            state.countdowns.map { it.event },
                            nowDate,
                        )
                        state.copy(
                            countdowns = refreshedCountdowns,
                            frequencyEventStats = startDate?.let {
                                FrequencyCalculator.calculateAll(currentEnabledEvents, it, state.targetAge)
                            } ?: state.frequencyEventStats,
                            personalMilestones = startDate?.let {
                                PersonalMilestoneCalculator.calculateAll(currentMilestones, it)
                            } ?: state.personalMilestones,
                        )
                    }
                }
                delay(1000L)
            }
        }
    }

    private fun initializePresetEvents() {
        componentScope.launch { frequencyEventRepository.initializePresetEvents() }
    }

    private fun seedPresetCountdowns() {
        componentScope.launch { countdownSeedService.seedIfNeeded() }
    }

    private fun loadFrequencyEvents() {
        frequencyEventRepository.enabledEventsFlow
            .onEach { events ->
                currentEnabledEvents = events
                _uiState.update { state ->
                    val startDate = state.startDate ?: return@update state
                    state.copy(
                        frequencyEventStats = FrequencyCalculator.calculateAll(events, startDate, state.targetAge)
                    )
                }
            }
            .launchIn(componentScope)
    }

    private fun loadAllEvents() {
        frequencyEventRepository.allEventsFlow
            .onEach { events ->
                _uiState.update { it.copy(allEvents = events) }
            }
            .launchIn(componentScope)
    }

    private fun loadPersonalMilestones() {
        personalMilestoneRepository.allMilestonesFlow
            .onEach { milestones ->
                currentMilestones = milestones
                _uiState.update { state ->
                    val birthDate = state.startDate ?: LocalDate.now()
                    state.copy(
                        personalMilestones = PersonalMilestoneCalculator.calculateAll(milestones, birthDate)
                    )
                }
            }
            .launchIn(componentScope)
    }

    private fun loadCountdowns() {
        countdownRepository.allCountdownsFlow
            .onEach { events ->
                val statuses = countdownCalculator.calculateAll(events)
                _uiState.update { it.copy(countdowns = statuses) }
            }
            .launchIn(componentScope)
    }

    fun toggleTimeDisplayMode() {
        _uiState.update { state ->
            val newMode = when (state.timeDisplayMode) {
                TimeDisplayMode.PAST -> TimeDisplayMode.REMAINING
                TimeDisplayMode.REMAINING -> TimeDisplayMode.PAST
            }
            state.copy(timeDisplayMode = newMode)
        }
    }

    fun toggleLifeProgressExpanded() {
        _uiState.update { it.copy(isLifeProgressExpanded = !it.isLifeProgressExpanded) }
    }

    fun toggleEventEnabled(event: FrequencyEvent) {
        componentScope.launch { frequencyEventRepository.toggleEnabled(event.id, !event.isEnabled) }
    }

    fun deleteFrequencyEvent(event: FrequencyEvent) {
        componentScope.launch { frequencyEventRepository.deleteEvent(event) }
    }

    fun navigateToSettings() {
        onNavigate(Screen.LifeTimeSettings)
    }

    fun navigateToAddEvent() {
        onNavigate(Screen.LifeTimeAddEvent())
    }

    fun navigateToEditEvent(eventId: Long) {
        onNavigate(Screen.LifeTimeAddEvent(eventId = eventId))
    }

    fun navigateToAddMilestone() {
        onNavigate(Screen.LifeTimeAddMilestone())
    }

    fun navigateToAddCountdown() {
        onNavigate(Screen.LifeTimeAddCountdown())
    }

    fun navigateToMilestoneDetail(milestoneId: Long) {
        onNavigate(Screen.LifeTimeMilestoneDetail(milestoneId = milestoneId))
    }

    fun navigateToCountdownDetail(countdownId: Long) {
        onNavigate(Screen.LifeTimeCountdownDetail(countdownId = countdownId))
    }

    @AssistedFactory
    interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            onNavigate: (Screen) -> Unit,
            onGoBack: () -> Unit
        ): LifeTimeComponent
    }
}
