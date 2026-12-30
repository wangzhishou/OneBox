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

package com.shifenmiao.ai.prompt

import com.shifenmiao.ai.agent.tool.AgentToolTextProvider
import com.shifenmiao.database.AppDatabase
import com.shifenmiao.database.chat_prompt.entity.PromptEntity
import com.shifenmiao.model.ai.AIChatMode
import com.shifenmiao.model.ai.AiModel
import com.shifenmiao.model.ai.Conversation
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SystemPromptRepository @Inject constructor(
    private val appDatabase: AppDatabase,
    private val textProvider: AgentToolTextProvider,
    private val environmentContextProvider: EnvironmentContextProvider,
) {

    suspend fun getSystemPrompt(title: String, fallback: String = ""): String {
        return appDatabase.chatPromptDao()
            .getSystemPromptByKey(title)
            ?.prompt
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: fallback.trim()
    }

    fun composeToolAwarePrompt(
        systemRules: String,
        interactionProtocol: String = "",
        agentExecutionProtocol: String = "",
        capabilityMap: String = "",
        agentRole: String = "",
        userOverride: String = "",
        environmentContext: String = "",
        memoryFragment: String = "",
        skillsFragment: String = "",
        tokenBudget: Int = 0
    ): PromptComposition {
        return PromptComposer.compose(
            layers = listOf(
                PromptLayer(
                    type = PromptLayerType.SYSTEM_RULES,
                    content = systemRules,
                    required = true
                ),
                PromptLayer(
                    type = PromptLayerType.ENVIRONMENT_CONTEXT,
                    content = environmentContext,
                    required = false
                ),
                PromptLayer(
                    type = PromptLayerType.INTERACTION_PROTOCOL,
                    content = interactionProtocol,
                    required = false
                ),
                PromptLayer(
                    type = PromptLayerType.AGENT_EXECUTION_PROTOCOL,
                    content = agentExecutionProtocol,
                    required = false
                ),
                PromptLayer(
                    type = PromptLayerType.CAPABILITY_MAP,
                    content = capabilityMap,
                    required = false
                ),
                PromptLayer(
                    type = PromptLayerType.AGENT_ROLE,
                    content = agentRole,
                    required = false
                ),
                PromptLayer(
                    type = PromptLayerType.MEMORY,
                    content = memoryFragment,
                    required = false
                ),
                PromptLayer(
                    type = PromptLayerType.SKILLS,
                    content = skillsFragment,
                    required = false
                ),
                PromptLayer(
                    type = PromptLayerType.USER_OVERRIDE,
                    content = userOverride,
                    required = false
                )
            ),
            tokenBudget = tokenBudget
        )
    }

    suspend fun composeConversationPrompt(
        conversation: Conversation,
        chatMode: AIChatMode = AIChatMode.AGENT,
        userOverride: String? = null,
        capabilityMap: String? = null,
        memoryFragment: String? = null,
        skillsFragment: String? = null,
        tokenBudget: Int = 0
    ): PromptComposition {
        val systemRules = getSystemPrompt(
            title = PromptEntity.SYSTEM_PROMPT_KEY_DEFAULT_PROMPT,
            fallback = textProvider.rawAsync(com.shifenmiao.database.R.raw.prompt_system_default)
        )
        val interactionProtocol = if (chatMode == AIChatMode.CHAT) {
            textProvider.rawAsync(com.shifenmiao.database.R.raw.chat_app_discovery)
        } else {
            ""
        }
        val agentExecutionProtocol = if (chatMode == AIChatMode.AGENT) {
            getSystemPrompt(
                title = PromptEntity.SYSTEM_PROMPT_KEY_WORKING_MODE_AGENT,
                fallback = textProvider.rawAsync(com.shifenmiao.database.R.raw.chat_working_mode_agent)
            )
        } else {
            ""
        }
        val composition = composeToolAwarePrompt(
            systemRules = systemRules,
            interactionProtocol = interactionProtocol,
            agentExecutionProtocol = agentExecutionProtocol,
            capabilityMap = capabilityMap.orEmpty(),
            agentRole = conversation.prompt,
            userOverride = userOverride.orEmpty(),
            environmentContext = if (chatMode == AIChatMode.AGENT) {
                environmentContextProvider.buildContextText()
            } else {
                environmentContextProvider.buildLanguageContextText()
            },
            memoryFragment = memoryFragment.orEmpty(),
            skillsFragment = skillsFragment.orEmpty(),
            tokenBudget = tokenBudget
        )
        return composition
    }

    /**
     * 计算系统 prompt 的 token 预算。
     *
     * 按模型上下文窗口大小分档：
     * - ≤16K：25%（小窗口模型需为对话历史保留更多空间）
     * - ≤64K：20%
     * - ≤128K：15%
     * - >128K：固定 8K（大窗口模型无需更多 prompt）
     */
    fun calculatePromptBudget(model: AiModel): Int {
        val contextWindow = model.effectiveContextWindow()
        return when {
            contextWindow <= 16_384 -> (contextWindow * 0.25).toInt()
            contextWindow <= 65_536 -> (contextWindow * 0.20).toInt()
            contextWindow <= 131_072 -> (contextWindow * 0.15).toInt()
            else -> 8192
        }
    }
}


