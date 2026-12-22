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

package com.shifenmiao.ai.component

import com.shifenmiao.ai.agent.tool.AgentToolRegistry
import com.shifenmiao.ai.agent.tool.ConversationToolPolicyRepository
import com.shifenmiao.ai.agent.tool.ToolBindingRepository
import com.shifenmiao.ai.memory.ConversationMemoryPolicyRepository
import com.shifenmiao.ai.service.PromptTemplateToolService
import com.shifenmiao.model.ai.AiRequestProtocol
import com.shifenmiao.model.ai.Conversation
import com.shifenmiao.model.ai.tool.ConversationToolPolicy

/**
 * 工具配置解析器 —— 从 AgentLoopOrchestrator 中抽离。
 *
 * 职责：
 * 1. 解析当前会话的有效工具配置（[EffectiveToolConfig]）
 * 2. 请求级缓存，避免同一请求内多次 DB 查询
 * 3. 工具绑定同步 (AGENT / PROMPT 持久化场景)
 *
 * 缓存生命周期：
 * - [snapshot] 在请求开始时调用，缓存配置
 * - [clearCache] 在请求结束或配置变更时调用
 *
 * 首轮默认策略 (统一为 [AgentTool] 的 [com.shifenmiao.model.ai.tool.ToolCatalogItem.bootstrap] 兜底):
 * - boundToolNames (AGENT override / PROMPT scope) 有 → 用它
 * - 否则 → 所有 visible tools 中 `bootstrap == true` 的子集
 * - 首次访问时通过 [shouldBootstrapDefaults] 把这份默认集烘焙进
 *   [com.shifenmiao.model.ai.tool.ConversationToolPolicy.selectedToolNames]
 *
 * 历史上曾有 CHAT / ASSISTANT entry-scoped default (基于 [ToolCategory.SYSTEM] 过滤),
 * 现已删除: "SYSTEM 分类" 不再用于首轮默认, 它仅是工具中心的展示分组.
 */
class ToolConfigResolver(
    private val resolveBoundToolNames: suspend () -> Set<String>?,
    private val conversationToolPolicyRepository: ConversationToolPolicyRepository,
    private val promptTemplateToolService: PromptTemplateToolService,
    private val agentToolRegistry: AgentToolRegistry,
    private val toolBindingRepository: ToolBindingRepository,
    private val conversationMemoryPolicyRepository: ConversationMemoryPolicyRepository,
    private val conversationProvider: () -> Conversation,
) {
    data class EffectiveToolConfig(
        val policy: ConversationToolPolicy,
        val boundToolNames: Set<String>?,
        /** 明确禁用的工具黑名单，用于首轮、发现与运行时执行三层屏蔽 */
        val disabledToolNames: Set<String> = emptySet(),
        /**
         * 记忆门控：全局 MMKV（AIChatStorage.isEnableMemory）AND 会话表
         * （conversation_memory_policy，按 conversation.id），判定规则收拢在
         * ConversationMemoryPolicyRepository。conversation.id 空白（草稿态）时视为 true 不设防。
         */
        val memoryEnabled: Boolean = true,
        /** 技能门控：规则同 [memoryEnabled] */
        val skillsEnabled: Boolean = true,
        /**
         * 当前模型是否支持 Function Calling（AiModel.supportToolCalls）。
         * false 时隐式工具不并集、SKILLS 层不注入（正文无法加载，清单无意义）。
         */
        val toolsSupported: Boolean = true,
    )

    /**
     * 当前会话（与 [resolve] 内部使用的同一来源）。
     * 供 PromptAssemblyService 构造 ToolFilterContext 等需要会话快照的场景使用。
     */
    fun currentConversation(): Conversation = conversationProvider()

    /**
     * 请求级快照缓存。
     *
     * 仅由 [snapshot] 写入，[resolve] 读取。
     * [buildToolCenterUiState] 等 UI 读取路径直接调用 [resolveFresh] 绕过缓存，
     * 确保始终拿到最新 DB 状态。
     */
    @Volatile
    private var cachedConfig: EffectiveToolConfig? = null

    /**
     * 解析有效工具配置。有请求级快照时直接返回缓存值，否则从 DB 实时计算。
     *
     * 优先级链：boundToolNames → promptScopedToolNames → bootstrap (in-memory)
     */
    suspend fun resolve(): EffectiveToolConfig {
        cachedConfig?.let { return it }
        return resolveFresh()
    }

    /**
     * 始终从 DB / in-memory 实时计算有效配置，忽略且不影响缓存。
     *
     * UI 展示路径（如 buildToolCenterUiState）应调用此方法，
     * 避免复用请求级快照导致展示过期数据。
     */
    suspend fun resolveFresh(): EffectiveToolConfig {
        val conversation = conversationProvider()
        val boundToolNames = resolveBoundToolNames()
        val promptScopedToolNames = if (boundToolNames == null) {
            promptTemplateToolService.getPromptScopedToolNames(conversation.promptId)
        } else {
            null
        }
        if (boundToolNames == null && promptScopedToolNames != null) {
            promptTemplateToolService.ensurePromptDefaultsEnabled(conversation = conversation)
        }
        // 首轮默认集:
        //   - 有显式 binding (AGENT override / PROMPT scope) → 用 binding
        //   - 否则 → in-memory 工具中 `bootstrap == true` 的子集
        // 不再有 "SYSTEM 分类" 特殊通道; [ToolCategory.SYSTEM] 仅为工具中心 UI 分组.
        val defaultEnabledToolNames = when {
            boundToolNames != null -> boundToolNames.toList().sorted()
            promptScopedToolNames != null -> promptScopedToolNames.toList().sorted()
            else -> {
                agentToolRegistry.getVisibleTools()
                    .filter { it.bootstrap }
                    .map { it.name }
                    .sorted()
            }
        }
        val storedPolicy = conversationToolPolicyRepository.getPolicy(conversation)
        val shouldBootstrapDefaults = conversation.id.isNotBlank() &&
            defaultEnabledToolNames.isNotEmpty() &&
            storedPolicy == null
        if (shouldBootstrapDefaults) {
            conversationToolPolicyRepository.savePolicy(
                conversation = conversation,
                policy = ConversationToolPolicy(
                    selectedToolNames = defaultEnabledToolNames
                )
            )
        }
        val effectiveStoredPolicy = storedPolicy
            ?: conversationToolPolicyRepository.getPolicy(conversation)
        val policy = effectiveStoredPolicy ?: ConversationToolPolicy(
            selectedToolNames = defaultEnabledToolNames
        )
        // 记忆/技能门控：全局 MMKV AND 会话表（判定规则收拢在 ConversationMemoryPolicyRepository）
        val memoryEnabled = conversationMemoryPolicyRepository.isMemoryEnabledFor(conversation.id)
        val local = conversation.engine.requestProtocol == AiRequestProtocol.LOCAL_ON_DEVICE
        val skillsEnabled = conversationMemoryPolicyRepository.isSkillsEnabledFor(conversation.id)
        return EffectiveToolConfig(
            policy = policy,
            boundToolNames = boundToolNames ?: promptScopedToolNames,
            disabledToolNames = policy.disabledToolNames.toSet(),
            memoryEnabled = memoryEnabled,
            skillsEnabled = skillsEnabled,
            toolsSupported = local || conversation.engine.model.supportToolCalls
        )
    }

    /**
     * 快照当前配置并缓存。在请求开始时调用，
     * 整个请求生命周期内 [resolve] 复用同一配置，防止竞态条件。
     */
    suspend fun snapshot(): EffectiveToolConfig {
        cachedConfig?.let { return it }
        val config = resolveFresh()
        cachedConfig = config
        return config
    }

    /** 清除缓存。在请求结束或工具配置变更时调用。 */
    fun clearCache() {
        cachedConfig = null
    }

    /**
     * 同步当前 scope 的默认绑定（用户在工具中心手动开关工具时调用）。
     *
     * 只服务于 AGENT / PROMPT (它们的 binding 是首轮默认的来源之一).
     * CHAT / ASSISTANT 已统一走 [com.shifenmiao.model.ai.tool.ToolCatalogItem.bootstrap] 兜底,
     * 不再持久化.
     */
    suspend fun syncDefaultBindings(conversation: Conversation, enabledToolNames: List<String>) {
        when (conversation.entryType) {
            com.shifenmiao.model.ai.AIConversationEntryType.AGENT -> {
                conversation.entryRefId?.toIntOrNull()?.let { agentId ->
                    toolBindingRepository.replaceAgentBindings(agentId, enabledToolNames)
                }
            }
            com.shifenmiao.model.ai.AIConversationEntryType.PROMPT -> {
                val promptId = conversation.promptId
                    ?: conversation.entryRefId?.toIntOrNull()
                promptId?.let { toolBindingRepository.replacePromptBindings(it, enabledToolNames) }
            }
            else -> Unit
        }
    }
}
