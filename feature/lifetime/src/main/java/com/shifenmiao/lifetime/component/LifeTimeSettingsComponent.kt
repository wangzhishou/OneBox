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
import com.shifenmiao.lifetime.data.LifeTimeRepository
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.core.ui.utils.BaseComponent
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import java.time.LocalDate

@Immutable
data class LifeTimeSettingsUiState(
    val startDate: LocalDate? = null,
    val targetAge: Int = 80,
    val motionEnabled: Boolean = true,
    val soundEnabled: Boolean = false,
    val showDatePicker: Boolean = false
)

class LifeTimeSettingsComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val onGoBack: () -> Unit,
    dispatchersHolder: DispatchersHolder,
    private val repository: LifeTimeRepository
) : BaseComponent(dispatchersHolder, componentContext) {

    private val _uiState = MutableStateFlow(LifeTimeSettingsUiState())
    val uiState = _uiState.asStateFlow()

    init {
        repository.motionEnabled
            .onEach { enabled -> _uiState.update { it.copy(motionEnabled = enabled) } }
            .launchIn(componentScope)
        repository.soundEnabled
            .onEach { enabled -> _uiState.update { it.copy(soundEnabled = enabled) } }
            .launchIn(componentScope)

        repository.birthDateFlow
            .onEach { date -> _uiState.update { it.copy(startDate = date) } }
            .launchIn(componentScope)

        repository.targetAgeFlow
            .onEach { age -> _uiState.update { it.copy(targetAge = age) } }
            .launchIn(componentScope)
    }

    fun saveStartDate(date: LocalDate) {
        componentScope.launch {
            val today = LocalDate.now()
            val validDate = if (date.isAfter(today)) today else date
            repository.saveBirthDate(validDate)
            _uiState.update { it.copy(startDate = validDate, showDatePicker = false) }
        }
    }

    fun saveAndGoBack() {
        componentScope.launch {
            uiState.value.startDate?.let { date ->
                val today = LocalDate.now()
                val validDate = if (date.isAfter(today)) today else date
                repository.saveBirthDate(validDate)
            }
            onGoBack()
        }
    }

    fun saveTargetAge(age: Int) {
        componentScope.launch {
            repository.saveTargetAge(age)
        }
    }

    fun setMotionEnabled(enabled: Boolean) {
        componentScope.launch { repository.saveMotion(enabled) }
    }

    fun setSoundEnabled(enabled: Boolean) {
        componentScope.launch { repository.saveSound(enabled) }
    }

    fun showDatePicker() {
        _uiState.update { it.copy(showDatePicker = true) }
    }

    fun hideDatePicker() {
        _uiState.update { it.copy(showDatePicker = false) }
    }

    @AssistedFactory
    interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            onGoBack: () -> Unit
        ): LifeTimeSettingsComponent
    }
}
