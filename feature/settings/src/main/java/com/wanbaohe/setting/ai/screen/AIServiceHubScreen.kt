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

package com.wanbaohe.setting.ai.screen

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.shifenmiao.core.R as CoreR
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import com.shifenmiao.base.audio.NetworkAudioPlayer
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.imagegeneration.service.ImageGenerationManager
import com.shifenmiao.model.ai.AiRequestProtocol
import com.shifenmiao.model.channel.FlavorType
import com.shifenmiao.model.channel.OnDeviceAiCapabilities
import com.shifenmiao.model.tts.TTSConfig
import com.shifenmiao.tts.service.TTSService
import com.wanbaohe.core.ui.widget.navigation.BottomNavItem
import com.wanbaohe.core.ui.widget.navigation.BottomNavigationBar
import com.wanbaohe.setting.ai.component.AIEngineSettingsComponent
import com.wanbaohe.setting.image.screen.ImageGenerationSettingsContent
import com.wanbaohe.setting.local.component.LocalModelManagementComponent
import com.wanbaohe.setting.local.screen.LocalModelManagementContent
import com.wanbaohe.setting.router.AIServiceHubTab
import com.wanbaohe.settings.R
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImage
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePsychology
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStorage
import com.t8rin.imagetoolbox.core.resources.icons.line.LineText

private data class HubTab(
    val key: AIServiceHubTab,
    @StringRes val titleRes: Int,
    val icon: ImageVector,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AIServiceHubScreen(
    initialTab: AIServiceHubTab,
    engineComponent: AIEngineSettingsComponent,
    localModelComponent: LocalModelManagementComponent?,
    ttsService: TTSService,
    networkAudioPlayer: NetworkAudioPlayer,
    imageGenerationManager: ImageGenerationManager,
    onGoBack: () -> Unit,
) {
    // 「服务与模型」聚合页: 底部导航切换 文本引擎 / 本地模型 / 语音 / 图片 / Jev
    // 本地模型(端侧 LiteRT-LM)仅海外渠道(google / foss)开放,
    // 与原 Profile 入口按 isOverseas 过滤的可见性保持一致
    val tabs = remember {
        buildList {
            add(
                HubTab(
                    key = AIServiceHubTab.Text,
                    titleRes = R.string.ai_service_hub_tab_text,
                    icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineText,
                )
            )
            if (OnDeviceAiCapabilities.fromFlavor().isLocalModelManagementSupported) {
                add(
                    HubTab(
                        key = AIServiceHubTab.Local,
                        titleRes = R.string.ai_service_hub_tab_local,
                        icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineStorage,
                    )
                )
            }
            add(
                HubTab(
                    key = AIServiceHubTab.Voice,
                    titleRes = CoreR.string.ai_input_voice,
                    icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMic,
                )
            )
            add(
                HubTab(
                    key = AIServiceHubTab.Image,
                    titleRes = CoreR.string.ai_input_image,
                    icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineImage,
                )
            )
            // Jev(TypeSafe) 国内无备案, 仅海外渠道展示
            if (FlavorType.fromName().isOverseas) {
                add(
                    HubTab(
                        key = AIServiceHubTab.Jev,
                        titleRes = R.string.ai_service_hub_tab_jev,
                        icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePsychology,
                    )
                )
            }
        }
    }
    var selectedTab by remember(initialTab) {
        mutableStateOf(
            tabs.firstOrNull { it.key == initialTab }?.key ?: AIServiceHubTab.Text
        )
    }
    val isRefreshing by engineComponent.isRefreshing.collectAsState()
    val lastRefreshError by engineComponent.lastRefreshError.collectAsState()

    val isLocalTab = selectedTab == AIServiceHubTab.Local

    BaseScreen(
        title = {
            AIServiceHubTitle(
                isRefreshing = !isLocalTab && isRefreshing,
                refreshError = if (isLocalTab) null else lastRefreshError,
                defaultHintRes = if (isLocalTab) {
                    R.string.ai_service_hub_local_free_hint
                } else {
                    R.string.ai_service_hub_byok_free_hint
                },
            )
        },
        onGoBack = onGoBack,
        showNavigationBarsPadding = false,
        supportGlassEffect = true,
        actions = {
            // 「新增引擎」按钮只在引擎列表类 Tab 显示, Jev tab 新增时预选 JEV 协议
            when (selectedTab) {
                AIServiceHubTab.Text -> AIEngineAddEngineAction(onNavigate = engineComponent.onNavigate)
                AIServiceHubTab.Jev -> AIEngineAddEngineAction(
                    onNavigate = engineComponent.onNavigate,
                    initialProtocol = AiRequestProtocol.JEV.name,
                )
                else -> Unit
            }
        },
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val effectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
                val spatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = {
                        val direction = if (
                            tabs.indexOfFirst { it.key == targetState } >
                            tabs.indexOfFirst { it.key == initialState }
                        ) 1 else -1
                        (fadeIn(animationSpec = effectsSpec) +
                            slideInHorizontally(animationSpec = spatialSpec) { it / 4 * direction })
                            .togetherWith(
                                fadeOut(animationSpec = effectsSpec) +
                                    slideOutHorizontally(animationSpec = spatialSpec) { -it / 4 * direction }
                            )
                    },
                    label = "ai_service_hub_tab_switch",
                ) { tab ->
                    when (tab) {
                        AIServiceHubTab.Text -> AIEngineSettingsContent(
                            component = engineComponent,
                            modifier = Modifier.fillMaxSize(),
                            // Jev/Pikafish 是决策/引擎类，不混进普通聊天引擎列表；模型选择面板也不出它们的筛选 tab
                            engineFilter = { !it.requestProtocol.isNonChat },
                            onManageLocalModels = if (localModelComponent != null) {
                                { selectedTab = AIServiceHubTab.Local }
                            } else {
                                null
                            },
                        )

                        AIServiceHubTab.Jev -> AIEngineSettingsContent(
                            component = engineComponent,
                            modifier = Modifier.fillMaxSize(),
                            engineFilter = { it.requestProtocol == AiRequestProtocol.JEV },
                            emptyMessageRes = R.string.ai_engine_jev_list_empty,
                        )

                        AIServiceHubTab.Local -> localModelComponent?.let { component ->
                            LocalModelManagementContent(
                                component = component,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }

                        AIServiceHubTab.Voice -> {
                            val config by remember(ttsService) { ttsService.observeConfig() }
                                .collectAsState(initial = TTSConfig())
                            TTSSettingsContent(
                                config = config,
                                ttsService = ttsService,
                                networkAudioPlayer = networkAudioPlayer,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }

                        AIServiceHubTab.Image -> ImageGenerationSettingsContent(
                            manager = imageGenerationManager,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }

            HubBottomBar(
                tabs = tabs,
                selectedTab = selectedTab,
                onSelect = { selectedTab = it },
            )
        }
    }
}

@Composable
private fun HubBottomBar(
    tabs: List<HubTab>,
    selectedTab: AIServiceHubTab,
    onSelect: (AIServiceHubTab) -> Unit,
) {
    val items = tabs.mapIndexed { index, tab ->
        BottomNavItem(
            id = index.toString(),
            label = stringResource(tab.titleRes),
            icon = tab.icon,
            contentDescription = stringResource(tab.titleRes),
        )
    }
    BottomNavigationBar(
        items = items,
        selectedItemId = tabs.indexOfFirst { it.key == selectedTab }.toString(),
        onItemClick = { clicked ->
            val index = clicked.id.toIntOrNull() ?: return@BottomNavigationBar
            tabs.getOrNull(index)?.let { onSelect(it.key) }
        },
        modifier = Modifier.fillMaxWidth(),
    )
}
