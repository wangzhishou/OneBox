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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import com.shifenmiao.common.ui.BaseScreen
import com.wanbaohe.core.ui.widget.navigation.BottomNavItem
import com.wanbaohe.core.ui.widget.navigation.BottomNavigationBar
import com.wanbaohe.setting.memory.component.MemoryManagementComponent
import com.wanbaohe.setting.memory.screen.MemoryManagementContent
import com.wanbaohe.setting.prompt.component.SystemPromptManagementComponent
import com.wanbaohe.setting.prompt.screen.SystemPromptManagementContent
import com.wanbaohe.setting.skill.component.SkillManagementComponent
import com.wanbaohe.setting.skill.screen.SkillManagementContent
import com.wanbaohe.settings.R
import com.shifenmiao.core.R as CoreR
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMemory
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePrompt
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePsychology

private enum class PersonalizationTab {
    Prompt,
    Memory,
    Skill,
}

private data class PersonalizationTabInfo(
    val key: PersonalizationTab,
    @StringRes val titleRes: Int,
    val icon: ImageVector,
)

// 「提示词与个性化」聚合页: 底部导航切换 系统提示词 / AI 记忆 / AI 技能,
// 每个 tab 内嵌对应独立页面的完整内容(独立页面与深链路由保留不动)
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AIPersonalizationScreen(
    promptComponent: SystemPromptManagementComponent,
    memoryComponent: MemoryManagementComponent,
    skillComponent: SkillManagementComponent,
    onGoBack: () -> Unit,
) {
    val tabs = remember {
        listOf(
            PersonalizationTabInfo(
                key = PersonalizationTab.Prompt,
                titleRes = R.string.ai_personalization_tab_prompts,
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePrompt,
            ),
            PersonalizationTabInfo(
                key = PersonalizationTab.Memory,
                titleRes = CoreR.string.profile_item_ai_memory,
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMemory,
            ),
            PersonalizationTabInfo(
                key = PersonalizationTab.Skill,
                titleRes = CoreR.string.profile_item_ai_skill,
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePsychology,
            ),
        )
    }
    var selectedTab by remember { mutableStateOf(PersonalizationTab.Prompt) }

    BaseScreen(
        title = stringResource(CoreR.string.profile_item_ai_personalization),
        onGoBack = onGoBack,
        showNavigationBarsPadding = false,
        supportGlassEffect = true,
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
                        val direction = if (targetState.ordinal > initialState.ordinal) 1 else -1
                        (fadeIn(animationSpec = effectsSpec) +
                            slideInHorizontally(animationSpec = spatialSpec) { it / 4 * direction })
                            .togetherWith(
                                fadeOut(animationSpec = effectsSpec) +
                                    slideOutHorizontally(animationSpec = spatialSpec) { -it / 4 * direction }
                            )
                    },
                    label = "ai_personalization_tab_switch",
                ) { tab ->
                    when (tab) {
                        PersonalizationTab.Prompt -> SystemPromptManagementContent(
                            component = promptComponent,
                            modifier = Modifier.fillMaxSize(),
                        )

                        PersonalizationTab.Memory -> MemoryManagementContent(
                            component = memoryComponent,
                            modifier = Modifier.fillMaxSize(),
                        )

                        PersonalizationTab.Skill -> SkillManagementContent(
                            component = skillComponent,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }

            PersonalizationBottomBar(
                tabs = tabs,
                selectedTab = selectedTab,
                onSelect = { selectedTab = it },
            )
        }
    }
}

@Composable
private fun PersonalizationBottomBar(
    tabs: List<PersonalizationTabInfo>,
    selectedTab: PersonalizationTab,
    onSelect: (PersonalizationTab) -> Unit,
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
        selectedItemId = selectedTab.ordinal.toString(),
        onItemClick = { clicked ->
            val index = clicked.id.toIntOrNull() ?: return@BottomNavigationBar
            tabs.getOrNull(index)?.let { onSelect(it.key) }
        },
        modifier = Modifier.fillMaxWidth(),
    )
}
