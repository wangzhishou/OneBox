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

package com.wanbaohe.setting.router.screenLogic

import com.arkivanov.decompose.ComponentContext
import com.arkivanov.decompose.childContext
import com.shifenmiao.base.audio.NetworkAudioPlayer
import com.shifenmiao.common.logic.AppComponent
import com.shifenmiao.imagegeneration.service.ImageGenerationManager
import com.shifenmiao.model.channel.OnDeviceAiCapabilities
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.setting.ai.component.AIFeatureSettingsComponent
import com.wanbaohe.setting.ai.component.AIAddEngineComponent
import com.wanbaohe.setting.ai.component.AIEngineSettingsComponent
import com.wanbaohe.setting.ai.component.AIEngineSettingsDetailComponent
import com.wanbaohe.setting.ai.component.AIWorkingModelSettingsComponent
import com.wanbaohe.setting.authcode.component.AuthCodeSettingsComponent
import com.wanbaohe.setting.display.component.DisplaySettingsComponent
import com.wanbaohe.setting.easter.component.EasterEggComponent
import com.wanbaohe.setting.font.component.FontSettingsComponent
import com.wanbaohe.setting.local.component.LocalModelManagementComponent
import com.wanbaohe.setting.memory.component.MemoryManagementComponent
import com.wanbaohe.setting.prompt.component.SystemPromptDetailComponent
import com.shifenmiao.tts.service.TTSService
import com.wanbaohe.setting.prompt.component.SystemPromptManagementComponent
import com.wanbaohe.setting.router.AIServiceHubTab
import com.wanbaohe.setting.router.SettingsRoute
import com.wanbaohe.setting.skill.component.SkillDetailComponent
import com.wanbaohe.setting.skill.component.SkillManagementComponent
import com.wanbaohe.setting.theme.component.ThemeSettingsComponent
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject

class SettingRouterComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val route: SettingsRoute,
    @Assisted val onGoBack: () -> Unit,
    @Assisted val onNavigate: (Screen) -> Unit,
    @Assisted val appComponent: AppComponent?,
    private val aiFeatureSettingsComponentFactory: AIFeatureSettingsComponent.Factory,
    private val localModelManagementComponentFactory: LocalModelManagementComponent.Factory,
    private val aiEngineSettingsComponentFactory: AIEngineSettingsComponent.Factory,
    private val aiEngineSettingsDetailComponentFactory: AIEngineSettingsDetailComponent.Factory,
    private val aiWorkingModelSettingsComponentFactory: AIWorkingModelSettingsComponent.Factory,
    private val aiAddEngineComponentFactory: AIAddEngineComponent.Factory,
    private val themeSettingsComponentFactory: ThemeSettingsComponent.Factory,
    private val systemPromptManagementComponentFactory: SystemPromptManagementComponent.Factory,
    private val systemPromptDetailComponentFactory: SystemPromptDetailComponent.Factory,
    private val memoryManagementComponentFactory: MemoryManagementComponent.Factory,
    private val skillManagementComponentFactory: SkillManagementComponent.Factory,
    private val skillDetailComponentFactory: SkillDetailComponent.Factory,
    private val displaySettingsComponentFactory: DisplaySettingsComponent.Factory,
    private val fontSettingsComponentFactory: FontSettingsComponent.Factory,
    private val easterEggComponentFactory: EasterEggComponent.Factory,
    private val authCodeSettingsComponentFactory: AuthCodeSettingsComponent.Factory,
    private val ttsService: TTSService,
    private val imageGenerationManager: ImageGenerationManager,
    private val networkAudioPlayer: NetworkAudioPlayer,
    dispatchersHolder: DispatchersHolder,
) : BaseComponent(dispatchersHolder, componentContext) {

    val child: SettingChild = when (route) {
        is SettingsRoute.AIFeatureSettings -> SettingChild.AIFeatureSettings(
            aiFeatureSettingsComponentFactory(
                componentContext = componentContext.childContext("ai_feature_settings"),
                onGoBack = onGoBack,
                onNavigate = onNavigate,
            )
        )

        is SettingsRoute.AIServiceHub -> {
            val supportsLocalModels =
                OnDeviceAiCapabilities.fromFlavor().isLocalModelManagementSupported
            SettingChild.AIServiceHub(
                initialTab = if (route.initialTab == AIServiceHubTab.Local && !supportsLocalModels) {
                    AIServiceHubTab.Text
                } else {
                    route.initialTab
                },
                engineComponent = aiEngineSettingsComponentFactory(
                    componentContext = componentContext.childContext("ai_engine_list"),
                    onGoBack = onGoBack,
                    onNavigate = onNavigate,
                ),
                localModelComponent = if (supportsLocalModels) {
                    localModelManagementComponentFactory(
                        componentContext = componentContext.childContext("local_model_management"),
                        onGoBack = onGoBack,
                    )
                } else {
                    null
                },
                ttsService = ttsService,
                networkAudioPlayer = networkAudioPlayer,
                imageGenerationManager = imageGenerationManager,
                onGoBack = onGoBack,
            )
        }

        is SettingsRoute.AIEngineDetail -> SettingChild.AIEngineDetail(
            aiEngineSettingsDetailComponentFactory(
                componentContext = componentContext.childContext("ai_engine_detail"),
                engineName = route.engineName,
                requestProtocol = route.requestProtocol,
                onGoBack = onGoBack,
                onNavigate = onNavigate,
            )
        )

        is SettingsRoute.AIWorkingModel -> SettingChild.AIWorkingModel(
            aiWorkingModelSettingsComponentFactory(
                componentContext = componentContext.childContext("ai_working_model"),
                onGoBack = onGoBack,
            )
        )

        is SettingsRoute.AIAddEngine -> SettingChild.AIAddEngine(
            aiAddEngineComponentFactory(
                componentContext = componentContext.childContext("ai_add_engine"),
                initialProtocol = route.initialProtocol,
                importConfig = route.importConfig,
                onGoBack = onGoBack,
            )
        )

        is SettingsRoute.ThemeSettings -> SettingChild.ThemeSettings(
            themeSettingsComponentFactory(
                componentContext = componentContext.childContext("theme_settings"),
                onGoBack = onGoBack,
                onNavigate = onNavigate,
            )
        )

        is SettingsRoute.SystemPromptManagement -> SettingChild.SystemPromptManagement(
            systemPromptManagementComponentFactory(
                componentContext = componentContext.childContext("system_prompt_mgmt"),
                onGoBack = onGoBack,
                onNavigate = onNavigate,
            )
        )

        is SettingsRoute.SystemPromptDetail -> SettingChild.SystemPromptDetail(
            systemPromptDetailComponentFactory(
                componentContext = componentContext.childContext("system_prompt_detail"),
                promptId = route.promptId,
                onGoBack = onGoBack,
            )
        )

        is SettingsRoute.MemoryManagement -> SettingChild.MemoryManagement(
            memoryManagementComponentFactory(
                componentContext = componentContext.childContext("memory_mgmt"),
                onGoBack = onGoBack,
                onNavigate = onNavigate,
            )
        )

        is SettingsRoute.SkillManagement -> SettingChild.SkillManagement(
            skillManagementComponentFactory(
                componentContext = componentContext.childContext("skill_mgmt"),
                onGoBack = onGoBack,
                onNavigate = onNavigate,
            )
        )

        is SettingsRoute.SkillDetail -> SettingChild.SkillDetail(
            skillDetailComponentFactory(
                componentContext = componentContext.childContext("skill_detail"),
                skillId = route.skillId,
                onGoBack = onGoBack,
            )
        )

        is SettingsRoute.AIPersonalization -> SettingChild.AIPersonalization(
            promptComponent = systemPromptManagementComponentFactory(
                componentContext = componentContext.childContext("system_prompt_mgmt"),
                onGoBack = onGoBack,
                onNavigate = onNavigate,
            ),
            memoryComponent = memoryManagementComponentFactory(
                componentContext = componentContext.childContext("memory_mgmt"),
                onGoBack = onGoBack,
                onNavigate = onNavigate,
            ),
            skillComponent = skillManagementComponentFactory(
                componentContext = componentContext.childContext("skill_mgmt"),
                onGoBack = onGoBack,
                onNavigate = onNavigate,
            ),
            onGoBack = onGoBack,
        )

        is SettingsRoute.DisplaySettings -> SettingChild.DisplaySettings(
            displaySettingsComponentFactory(
                componentContext = componentContext.childContext("display_settings"),
                onGoBack = onGoBack,
                onNavigate = onNavigate,
                appComponent = appComponent ?: error("AppComponent required for DisplaySettings"),
            )
        )

        is SettingsRoute.FontSettings -> SettingChild.FontSettings(
            fontSettingsComponentFactory(
                componentContext = componentContext.childContext("font_settings"),
                onGoBack = onGoBack,
                onNavigate = onNavigate,
            )
        )

        is SettingsRoute.EasterEgg -> SettingChild.EasterEgg(
            easterEggComponentFactory(
                componentContext = componentContext.childContext("easter_egg"),
                onGoBack = onGoBack,
            )
        )

        is SettingsRoute.AuthCodeSettings -> SettingChild.AuthCodeSettings(
            authCodeSettingsComponentFactory(
                componentContext = componentContext.childContext("auth_code_settings"),
                onGoBack = onGoBack,
            )
        )

        is SettingsRoute.StartEntrySettings -> SettingChild.StartEntrySettings(
            onGoBack = onGoBack,
        )
    }

    sealed interface SettingChild {
        class AIFeatureSettings(val component: AIFeatureSettingsComponent) : SettingChild
        class AIServiceHub(
            val initialTab: AIServiceHubTab,
            val engineComponent: AIEngineSettingsComponent,
            val localModelComponent: LocalModelManagementComponent?,
            val ttsService: TTSService,
            val networkAudioPlayer: NetworkAudioPlayer,
            val imageGenerationManager: ImageGenerationManager,
            val onGoBack: () -> Unit,
        ) : SettingChild
        class AIEngineDetail(val component: AIEngineSettingsDetailComponent) : SettingChild
        class AIWorkingModel(val component: AIWorkingModelSettingsComponent) : SettingChild
        class AIAddEngine(val component: AIAddEngineComponent) : SettingChild
        class ThemeSettings(val component: ThemeSettingsComponent) : SettingChild
        class SystemPromptManagement(val component: SystemPromptManagementComponent) : SettingChild
        class SystemPromptDetail(val component: SystemPromptDetailComponent) : SettingChild
        class MemoryManagement(val component: MemoryManagementComponent) : SettingChild
        class SkillManagement(val component: SkillManagementComponent) : SettingChild
        class SkillDetail(val component: SkillDetailComponent) : SettingChild
        class AIPersonalization(
            val promptComponent: SystemPromptManagementComponent,
            val memoryComponent: MemoryManagementComponent,
            val skillComponent: SkillManagementComponent,
            val onGoBack: () -> Unit,
        ) : SettingChild
        class DisplaySettings(val component: DisplaySettingsComponent) : SettingChild
        class FontSettings(val component: FontSettingsComponent) : SettingChild
        class EasterEgg(val component: EasterEggComponent) : SettingChild
        class AuthCodeSettings(val component: AuthCodeSettingsComponent) : SettingChild
        class StartEntrySettings(val onGoBack: () -> Unit) : SettingChild
    }

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            route: SettingsRoute,
            onGoBack: () -> Unit,
            onNavigate: (Screen) -> Unit,
            appComponent: AppComponent?,
        ): SettingRouterComponent
    }
}
