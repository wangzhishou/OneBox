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

package com.shifenmiao.ai.service

import com.shifenmiao.model.ModelProvider.AppJson
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import com.shifenmiao.ai.agent.AgentLoopExecutor
import com.shifenmiao.ai.agent.tool.builtin.MemoryGetTool
import com.shifenmiao.ai.agent.tool.builtin.MemoryWriteTool
import com.shifenmiao.ai.agent.tool.builtin.UseSkillTool
import com.shifenmiao.ai.component.ToolConfigResolver
import com.shifenmiao.ai.memory.MemoryRepository
import com.shifenmiao.ai.prompt.SystemPromptRepository
import com.shifenmiao.ai.agent.tool.AgentToolRegistry
import com.shifenmiao.ai.skill.SkillRepository
import com.shifenmiao.model.ai.AIChatMode
import com.shifenmiao.model.ai.Conversation
import com.shifenmiao.model.ai.ToolDefinition
import com.shifenmiao.model.ai.tool.ToolSelectionResult
import com.shifenmiao.ai.agent.tool.AgentToolResult
import com.shifenmiao.model.ai.ToolCall
import com.t8rin.logger.makeLog
import com.wanbaohe.ai.agent.capability.CapabilityMapProvider
import com.wanbaohe.ai.agent.routing.ToolPreRouter
import com.wanbaohe.ai.agent.tool.GetCapabilitiesTool
import com.wanbaohe.ai.agent.tool.UpdateTaskPlanTool

/**
 * 提示词组装服务 —— 从 AgentLoopOrchestrator 中抽离，专职负责：
 * 1. 工具筛选（prepareToolSelection, buildRequestTools）
 * 2. 有效对话 prompt 构建（buildEffectiveConversation）
 * 3. 工具发现后的 follow-up 工具扩展（buildFollowUpToolsAfterDiscovery）
 *
 * 设计原则：
 * - 纯业务逻辑，不持有 UI 状态
 * - 无状态，所有方法均为纯函数或仅依赖注入的单例服务
 * - AgentLoopOrchestrator 通过委托调用此类，自身只负责协调
 *
 * 注：因为依赖 ToolConfigResolver（每个组件实例独立构造），无法作为 Hilt 单例注入，
 * 由 AIChatComponent 手动构造并传给 AgentLoopOrchestrator。
 */
class PromptAssemblyService(
    private val agentLoopExecutor: AgentLoopExecutor,
    private val toolConfigResolver: ToolConfigResolver,
    private val systemPromptRepository: SystemPromptRepository,
    private val agentToolRegistry: AgentToolRegistry,
    private val memoryRepository: MemoryRepository,
    private val skillRepository: SkillRepository,
    private val capabilityMapProvider: CapabilityMapProvider,
    private val toolPreRouter: ToolPreRouter,
) {
    fun prepareToolSelection(
        engine: com.shifenmiao.model.ai.AiEngine,
    ): ToolSelectionResult {
        return ToolSelectionResult
    }

    suspend fun buildRequestTools(userQuery: String = ""): List<ToolDefinition>? {
        val effectiveConfig = toolConfigResolver.resolve()
        val allVisibleTools = agentToolRegistry.getVisibleTools()
        if (allVisibleTools.isEmpty()) return null

        // 规则 1: 首轮 = 开启. 规则 2: 绑定 = 开启.
        // 开启集 = 持久化 binding ∪ policy.selectedToolNames.
        // 不再叠加 bootstrap: bootstrap 已在 [ToolConfigResolver.resolveFresh] 的
        // shouldBootstrapDefaults 阶段被烘焙进 policy.selectedToolNames,
        // 用户在工具中心显式清空时不会被 bootstrap 反扑覆盖.
        val selectedNames = effectiveConfig.policy.selectedToolNames
        // 隐式系统工具（visibleToUser = false）：不进工具中心、不参与 bootstrap、
        // 不受 selectedToolNames 约束，只受全局 + 会话两个开关控制。
        // 强制并集放在最后，保证老会话（已有 policy 行）也能用上。
        // 模型不支持 Function Calling 时不并集（正文无法加载，发了也用不上）。
        val implicitToolNames = buildList {
            if (!effectiveConfig.toolsSupported) return@buildList
            add(GetCapabilitiesTool.TOOL_NAME)
            add(UpdateTaskPlanTool.TOOL_NAME)
            if (effectiveConfig.memoryEnabled) {
                add(MemoryWriteTool.TOOL_NAME)
                add(MemoryGetTool.TOOL_NAME)
            }
            if (effectiveConfig.skillsEnabled) {
                add(UseSkillTool.TOOL_NAME)
            }
        }
        val disabledNames = effectiveConfig.disabledToolNames
        // Turn-0 确定性预路由：仅在未显式绑定窄工具集且支持 Function Calling 时生效，
        // 为高置信用户意图直接预注入 Top-K 工具，消除额外的 discover_tools 往返。
        val preRoutedNames = if (effectiveConfig.toolsSupported && effectiveConfig.boundToolNames == null) {
            toolPreRouter.selectInitialTools(
                userQuery = userQuery,
                disabledToolNames = disabledNames,
            )
        } else {
            emptyList()
        }
        val toolNames = (effectiveConfig.boundToolNames.orEmpty() + selectedNames + preRoutedNames + implicitToolNames)
            .filterNot { it in disabledNames }
            .distinct()

        if (toolNames.isEmpty()) return null
        val tools = agentLoopExecutor.toolRegistry.getToolDefinitions(toolNames.toSet())
        return tools.takeIf { it.isNotEmpty() }
    }

    suspend fun buildChatRequestTools(): List<ToolDefinition>? {
        val engine = toolConfigResolver.currentConversation().engine
        if (!agentToolRegistry.isToolCallSupported(engine)) return null
        return agentToolRegistry.getToolDefinitions(setOf("discover_apps"))
            .takeIf { it.isNotEmpty() }
    }

    /**
     * 构建带有系统 prompt 的有效对话。
     */
    suspend fun buildEffectiveConversation(
        baseConversation: Conversation,
        preResolvedConfig: ToolConfigResolver.EffectiveToolConfig? = null,
        chatMode: AIChatMode = AIChatMode.AGENT,
    ): Conversation {
        val effectiveToolConfig = if (chatMode == AIChatMode.AGENT) {
            preResolvedConfig ?: toolConfigResolver.resolve()
        } else {
            null
        }
        val promptBudget = systemPromptRepository.calculatePromptBudget(baseConversation.engine.model)

        // 记忆/技能注入：门控判定后取 fragment，关闭即不注入。
        // 模型不支持工具调用时：SKILLS 层不注入（正文无法加载，清单无意义）；
        // MEMORY 层保留但省略提示不带 memory_get 指引。
        val memoryFragment = if (effectiveToolConfig?.memoryEnabled == true) {
            memoryRepository.buildPromptFragment(
                tokenBudget = promptBudget,
                includeSearchHint = effectiveToolConfig.toolsSupported
            )
        } else {
            null
        }
        val skillsFragment = if (effectiveToolConfig?.skillsEnabled == true && effectiveToolConfig.toolsSupported) {
            skillRepository.buildPromptFragment(promptBudget)
        } else {
            null
        }
        val capabilityMap = if (effectiveToolConfig?.toolsSupported == true) {
            capabilityMapProvider.buildCompactMap(effectiveToolConfig.disabledToolNames)
        } else {
            null
        }

        val composition = systemPromptRepository.composeConversationPrompt(
            conversation = baseConversation,
            chatMode = chatMode,
            capabilityMap = capabilityMap,
            memoryFragment = memoryFragment,
            skillsFragment = skillsFragment,
            tokenBudget = promptBudget
        )
        // droppedLayers 无任何消费方，层被整层丢弃时这里留一条排查日志
        if (composition.droppedLayers.isNotEmpty()) {
            "buildEffectiveConversation: budget=$promptBudget " +
                "droppedLayers=${composition.droppedLayers.map { "${it.key}(p=${it.priority})" }}"
                .makeLog("PromptAssembly")
        }
        return baseConversation.copy(prompt = composition.mergedPrompt)
    }

    /**
     * 工具发现后扩展 follow-up 工具集（并集去重策略）。
     *
     * 核心逻辑：下一轮可用工具 = 当前轮已有工具 ∪ discover_tools 新发现工具。
     * - 保证工具不丢失：原始工具在后续轮次仍可调用
     * - 保证不重复：通过 LinkedHashSet 按名称去重
     * - 保证安全：仅扩展工具目录中已注册的可见工具
     * - CHAT 模式保持原工具集，不允许发现后扩展
     *
     * 这样 LLM 可以在第1轮通过 discover_tools 搜索工具，
     * 第2轮直接调用新发现的工具，同时继续使用原始工具。
     */
    suspend fun buildFollowUpToolsAfterDiscovery(
        results: List<Pair<ToolCall, AgentToolResult>>,
        currentTools: List<ToolDefinition>?,
        chatMode: AIChatMode = AIChatMode.AGENT,
    ): List<ToolDefinition>? {
        if (chatMode == AIChatMode.CHAT) return currentTools

        // Step 1: 识别本轮调用了哪些发现类工具
        val discoveryToolNames = agentToolRegistry.getDiscoveryToolNames()
        val calledDiscoveryTools = results
            .map { (call, _) -> call.function.name }
            .filter { it in discoveryToolNames }
            .toSet()

        val disabledNames = toolConfigResolver.resolve().disabledToolNames

        // Step 2: 从发现类工具的成功结果中提取推荐的工具名称
        // 校验范围使用工具目录，同时严格过滤会话级禁用黑名单
        val catalogNames = agentToolRegistry.getVisibleTools()
            .map { it.name }
            .filterNot { it in disabledNames }
            .toSet()
        val discoveredNames = results
            .filter { (call, result) ->
                call.function.name in discoveryToolNames && !result.isError
            }
            .flatMap { (_, result) -> extractRecommendedToolNames(result.content) }
            .plus(buildImplicitFollowUpToolNames(calledDiscoveryTools))
            .filter { it in catalogNames }
            .distinct()

        if (discoveredNames.isEmpty()) return currentTools

        // Step 3: 当前轮已有工具名称（保留，不丢弃）
        val currentNames = currentTools
            ?.map { it.function.name }
            ?.toSet()
            .orEmpty()

        // Step 4: 新发现工具及其依赖链，校验在目录中存在
        val expandedNames = agentToolRegistry
            .resolveDependencies(discoveredNames)
            .filter { it in catalogNames }

        // Step 5: 并集去重 — 当前工具 ∪ 新发现工具 ∪ 发现类工具本身
        val mergedNames = linkedSetOf<String>().apply {
            addAll(currentNames)                                                // 保留当前轮所有工具
            addAll(discoveryToolNames.filter { it in catalogNames })            // 保留发现类工具
            addAll(expandedNames)                                               // 追加新发现的工具
        }

        if (mergedNames.isEmpty()) return currentTools

        val mergedTools = agentLoopExecutor.toolRegistry.getToolDefinitions(mergedNames)
            .takeIf { it.isNotEmpty() }
            ?: return currentTools

        // Trace: 记录工具扩展情况，便于调试动态扩展行为
        val addedNames = mergedNames - currentNames
        if (addedNames.isNotEmpty()) {
            "buildFollowUpToolsAfterDiscovery: current=${currentNames.size} " +
                "added=${addedNames} merged=${mergedTools.size}"
                .makeLog("PromptAssembly")
        }

        return mergedTools
    }

    private fun buildImplicitFollowUpToolNames(calledDiscoveryTools: Set<String>): List<String> {
        return buildList {
            if ("discover_apps" in calledDiscoveryTools) add("navigate_app_screen")
        }
    }

    /**
     * 从 discover_tools 响应中提取工具名称。
     * 响应格式：JSON 数组 ["name1", "name2"]（精简格式，不含 title/summary，节省 token）
     */
    private fun extractRecommendedToolNames(content: String): List<String> {
        if (content.isBlank()) return emptyList()
        return runCatching {
            val root = AppJson.parseToJsonElement(content)
            // 新格式：JSON 数组 ["name1", "name2"]
            if (root is JsonArray) {
                root.mapNotNull { elem ->
                    (elem as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
                }
            } else {
                val obj = root as? JsonObject ?: return@runCatching emptyList()
                // 新零命中兜底格式：{"matched": [...], "availableCategories": "...", "hint": "..."}
                val matchedArray = obj["matched"] as? JsonArray
                if (matchedArray != null) {
                    return@runCatching matchedArray.mapNotNull { elem ->
                        (elem as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
                    }
                }
                // 兼容旧格式：{"matchedTools": [{"name": "xxx", ...}]}
                val matchedTools = obj["matchedTools"] as? JsonArray ?: return@runCatching emptyList()
                matchedTools.mapNotNull { element ->
                    ((element as? JsonObject)?.get("name") as? JsonPrimitive)
                        ?.contentOrNull?.takeIf { it.isNotBlank() }
                }
            }
        }.onFailure { e ->
            "Failed to parse discover_tools result: ${e.message}"
                .makeLog("PromptAssembly")
        }.getOrDefault(emptyList())
    }
}
