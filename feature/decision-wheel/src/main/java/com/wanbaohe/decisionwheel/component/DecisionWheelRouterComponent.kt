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

package com.wanbaohe.decisionwheel.component

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.arkivanov.decompose.ComponentContext
import com.arkivanov.decompose.childContext
import com.arkivanov.decompose.router.stack.ChildStack
import com.arkivanov.decompose.router.stack.StackNavigation
import com.arkivanov.decompose.router.stack.childStack
import com.arkivanov.decompose.router.stack.pop
import com.arkivanov.decompose.router.stack.pushNew
import com.arkivanov.decompose.value.Value
import com.shifenmiao.database.decision_wheel.entity.WheelHistoryEntity
import com.shifenmiao.interfaces.singleton.AppContext
import com.shifenmiao.model.ai.AIConversationEntryType
import com.shifenmiao.model.ai.Conversation
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.com.color.ColorGenerator
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.decisionwheel.R
import com.wanbaohe.decisionwheel.data.DecisionWheelPresetsProvider
import com.wanbaohe.decisionwheel.data.WheelRepository
import com.wanbaohe.decisionwheel.data.WheelSettingsHolder
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.UUID

/**
 * 底部 tab：决策大厅 / 历史 / 设置。
 */
enum class WheelTab { HUB, HISTORY, SETTINGS }

/**
 * 决策转盘模块的内部路由。
 *
 * - **底部 tab**（[WheelTab]）：决策大厅 / 历史 / 设置，横切切换。
 * - **返回栈**（[Route]）：大厅（栈底）/ 转盘 / 编辑 / 我的转盘。
 *   进入模块先看到大厅，顶部直达「继续上次」；从大厅点转盘或模板压栈进入 [Route.Spin]。
 */
class DecisionWheelRouterComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted private val onGoBack: () -> Unit,
    @Assisted private val onNavigate: (Screen) -> Unit,
    @Assisted private val initialWheelId: String?,
    private val repository: WheelRepository,
    private val presetsProvider: DecisionWheelPresetsProvider,
    private val settingsHolder: WheelSettingsHolder,
    spinFactory: DecisionWheelSpinComponent.Factory,
    private val editorFactory: DecisionWheelEditorComponent.Factory,
    dispatchersHolder: DispatchersHolder
) : BaseComponent(dispatchersHolder, componentContext) {

    sealed interface Child {
        data object Hub : Child
        data class Spin(val component: DecisionWheelSpinComponent) : Child
        data class Editor(val component: DecisionWheelEditorComponent) : Child
        data object WheelList : Child
    }

    @Serializable
    sealed interface Route {
        @Serializable
        @SerialName("Hub")
        data object Hub : Route

        @Serializable
        @SerialName("Spin")
        data object Spin : Route

        @Serializable
        @SerialName("Editor")
        data class Editor(val wheelId: String) : Route

        @Serializable
        @SerialName("WheelList")
        data object WheelList : Route
    }

    private val _currentTab = MutableStateFlow(WheelTab.HUB)
    val currentTab: StateFlow<WheelTab> = _currentTab.asStateFlow()

    val spinComponent: DecisionWheelSpinComponent = spinFactory(
        componentContext = componentContext.childContext("decision_wheel_spin"),
        onGoBack = ::handleSpinBack,
        onOpenWheelList = ::openWheelList,
        onNavigate = ::handleSpinNavigation
    )

    private val navigation = StackNavigation<Route>()

    val childStack: Value<ChildStack<Route, Child>> = childStack(
        source = navigation,
        serializer = Route.serializer(),
        initialConfiguration = Route.Hub,
        handleBackButton = true,
        childFactory = ::createChild
    )

    // ─── 共享数据（大厅 / 列表 / 历史用） ──────────────────────────────────────

    val wheels: StateFlow<List<DecisionWheel>> = repository.getAllWheels()
        .stateIn(componentScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val history: StateFlow<List<WheelHistoryEntity>> = repository.observeAllHistory()
        .stateIn(componentScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val settings: StateFlow<WheelSettings> = settingsHolder.settings

    val lastWheel: StateFlow<DecisionWheel?> = combine(
        wheels,
        settingsHolder.lastWheelId
    ) { list, savedId ->
        if (list.isEmpty()) null
        else list.firstOrNull { it.id == savedId }
            ?: list.maxByOrNull { it.lastUsedAt }?.takeIf { it.lastUsedAt > 0L }
            ?: list.firstOrNull()
    }.stateIn(componentScope, SharingStarted.WhileSubscribed(5_000), null)

    val templates: List<DecisionWheelPresetsProvider.PresetDefinitionLocalized>
        get() = presetsProvider.presets()

    init {
        // 深链直达(onebox://screen/decision_wheel?wheel_id=xxx):
        // 确认转盘存在再压栈到 Spin 页，返回仍可回到大厅。
        if (!initialWheelId.isNullOrBlank()) {
            componentScope.launch {
                val wheel = repository.getWheelById(initialWheelId)
                if (wheel != null) {
                    spinComponent.switchWheel(wheel.id)
                    _currentTab.value = WheelTab.HUB
                    navigation.pushNew(Route.Spin)
                }
            }
        }
    }

    // ─── 导航 ──────────────────────────────────────────────────────────────

    fun openWheel(wheelId: String) {
        spinComponent.switchWheel(wheelId)
        navigation.pushNew(Route.Spin)
    }

    fun openWheelList() {
        navigation.pushNew(Route.WheelList)
    }

    fun switchTab(tab: WheelTab) {
        _currentTab.value = tab
    }

    fun onTabBack() {
        if (_currentTab.value != WheelTab.HUB) switchTab(WheelTab.HUB) else onGoBack()
    }

    fun openEditor(wheelId: String? = null) {
        val targetId = wheelId ?: spinComponent.uiState.value.currentWheel?.id ?: return
        navigation.pushNew(Route.Editor(targetId))
    }

    fun navigateBack() {
        navigation.pop()
    }

    fun openAiAssistant(prompt: String) {
        onNavigate(
            Screen.AITabChatScreen(
                Conversation(
                    entryType = AIConversationEntryType.ASSISTANT,
                    title = AppContext.getString(R.string.ai_assistant_title),
                    template = prompt
                )
            )
        )
    }

    private fun handleSpinNavigation(destination: SpinDestination) {
        when (destination) {
            SpinDestination.Editor -> openEditor()
            SpinDestination.History -> {
                navigation.pop()
                switchTab(WheelTab.HISTORY)
            }
            SpinDestination.Settings -> {
                navigation.pop()
                switchTab(WheelTab.SETTINGS)
            }
        }
    }

    private fun handleSpinBack() {
        if (childStack.value.items.size > 1) navigation.pop() else onGoBack()
    }

    private fun createChild(route: Route, context: ComponentContext): Child = when (route) {
        Route.Hub -> Child.Hub
        Route.Spin -> Child.Spin(spinComponent)
        is Route.Editor -> Child.Editor(
            editorFactory(
                componentContext = context,
                wheelId = route.wheelId,
                onGoBack = ::navigateBack,
                onOpenAiAssistant = ::openAiAssistant
            )
        )
        Route.WheelList -> Child.WheelList
    }

    // ─── 转盘与模板操作 ──────────────────────────────────────────────────────

    fun selectWheel(wheelId: String) {
        spinComponent.switchWheel(wheelId)
        navigation.pop()
    }

    /**
     * 从模板库打开转盘：若「我的转盘」里已有同名转盘则直接复用并进入，
     * 否则自动生成配色、落库并进入转盘页。
     */
    fun openTemplate(template: DecisionWheelPresetsProvider.PresetDefinitionLocalized) {
        componentScope.launch {
            val existing = repository.getAllWheels().firstOrNull()
                ?.firstOrNull { it.title == template.title }
            if (existing != null) {
                spinComponent.switchWheel(existing.id)
                navigation.pushNew(Route.Spin)
                return@launch
            }
            val baseColor = TEMPLATE_BASE_COLORS[kotlin.math.abs(template.id.hashCode()) % TEMPLATE_BASE_COLORS.size]
            val backgrounds = ColorGenerator.generateSegmentBackgrounds(
                baseColor = baseColor,
                count = template.options.size
            )
            val wheel = DecisionWheel(
                title = template.title,
                options = template.options.mapIndexed { i, name ->
                    WheelOption(
                        name = name,
                        color = backgrounds.getOrNull(i) ?: baseColor
                    )
                }
            )
            repository.saveWheel(wheel)
            spinComponent.switchWheel(wheel.id)
            navigation.pushNew(Route.Spin)
        }
    }

    fun createWheel() {
        componentScope.launch {
            val baseColor = Color(AppTheme.colorScheme.primaryContainer.toArgb())
            val names = presetsProvider.defaultNewWheelOptionNames()
            val colors = ColorGenerator.generateSegmentBackgrounds(baseColor, names.size)
            val wheel = DecisionWheel(
                title = presetsProvider.defaultNewWheelTitle(),
                options = names.mapIndexed { i, name ->
                    WheelOption(name = name, color = colors.getOrNull(i) ?: baseColor)
                }
            )
            repository.saveWheel(wheel)
            spinComponent.switchWheel(wheel.id)
            openEditor(wheel.id)
        }
    }

    fun duplicateWheel(wheelId: String) {
        componentScope.launch {
            val source = repository.getWheelById(wheelId) ?: return@launch
            val copy = DecisionWheel(
                title = source.title + presetsProvider.copyTitleSuffix(),
                options = source.options.map { it.copy(id = UUID.randomUUID().toString()) },
                createdAt = System.currentTimeMillis()
            )
            repository.saveWheel(copy)
        }
    }

    fun deleteWheel(wheelId: String) {
        componentScope.launch {
            repository.deleteWheel(wheelId)
            val remaining = repository.getAllWheels().firstOrNull().orEmpty()
            if (settingsHolder.currentLastWheelId() == wheelId) {
                settingsHolder.setLastWheelId(remaining.firstOrNull()?.id)
            }
            if (spinComponent.uiState.value.currentWheel?.id == wheelId) {
                remaining.firstOrNull()?.let { spinComponent.switchWheel(it.id) }
            }
        }
    }

    fun deleteHistory(historyId: Long) {
        componentScope.launch { repository.deleteHistory(historyId) }
    }

    fun clearHistory() {
        componentScope.launch { repository.clearHistory() }
    }

    fun updateSettings(settings: WheelSettings) {
        settingsHolder.update(settings)
    }

    companion object {
        val TEMPLATE_BASE_COLORS = listOf(
            Color(0xFFA3F6F6),
            Color(0xFFF5A3F6),
            Color(0xFFD8F6A3),
            Color(0xFFF6D0A3),
            Color(0xFFA3B7F6),
            Color(0xFFB3F2EA)
        )
    }

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            onGoBack: () -> Unit,
            onNavigate: (Screen) -> Unit,
            initialWheelId: String?
        ): DecisionWheelRouterComponent
    }
}
