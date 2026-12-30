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

import com.shifenmiao.ai.BuildConfig
import com.shifenmiao.ai.R as AiR
import com.shifenmiao.ai.agent.AgentLoopExecutor
import com.shifenmiao.base.utils.ActionUtils
import com.shifenmiao.ai.agent.AgentLoopSessionState
import com.shifenmiao.ai.agent.ToolCallRecord
import com.shifenmiao.ai.agent.callback.CallbackResult
import com.shifenmiao.ai.agent.callback.NavigationRequest
import com.shifenmiao.ai.agent.callback.ToolCallbackRouter
import com.shifenmiao.ai.agent.tool.AgentUserQuestionRequest
import com.shifenmiao.ai.agent.tool.AgentToolResult
import com.shifenmiao.ai.agent.tool.ConversationToolPolicyRepository
import com.shifenmiao.ai.agent.tool.InteractiveToolRuntime
import com.shifenmiao.ai.agent.tool.ToolConfirmationRequest
import com.shifenmiao.ai.agent.tool.AgentToolRegistry
import com.shifenmiao.ai.execution.model.ExecutionStepUiModel
import com.shifenmiao.ai.execution.presenter.ToolExecutionTextResolver
import com.shifenmiao.ai.memory.ConversationMemoryPolicyRepository
import com.shifenmiao.ai.service.PromptAssemblyService
import com.shifenmiao.database.ai.entity.MessageEntity
import com.shifenmiao.model.ai.AIChatMode
import com.shifenmiao.model.ai.Conversation
import com.shifenmiao.model.state.PageState
import com.shifenmiao.model.ai.ToolCall
import com.shifenmiao.model.ai.ToolDefinition
import com.shifenmiao.model.ai.tool.ConversationToolPolicy
import com.shifenmiao.model.ai.tool.ToolCategory
import com.shifenmiao.model.ai.tool.ToolPolicyMode
import com.shifenmiao.model.ai.tool.ToolSelectionResult
import com.shifenmiao.model.ai.unified.LlmStreamEvent
import com.shifenmiao.model.ai.unified.LlmTurnRequest
import com.shifenmiao.storage.AIChatStorage
import com.t8rin.logger.makeLog
import com.wanbaohe.ai.agent.plan.TaskPlanStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

fun interface StreamCollector {
    suspend fun collectStream(
        flow: Flow<LlmStreamEvent>,
        questionMessageEntityList: List<MessageEntity>,
        watchdogReason: String
    )
}

fun interface RemoteRequestProvider {
    suspend fun fetchWithDirectRequest(
        conversation: Conversation,
        request: LlmTurnRequest
    ): Flow<LlmStreamEvent>
}

/**
 * Agent Loop 编排器 —— 负责工具筛选、Agent Loop 执行和工具中心状态。
 *
 * 从 [AIChatComponent] 中抽离，职责边界：
 * 1. 工具策略筛选与配置（EffectiveToolConfig, ToolSelectionResult）
 * 2. Agent Loop 循环执行（execute/continue）
 * 3. 工具调用 UI 状态（AgentToolCallUIState, ToolCenterUiState）
 * 4. 工具回调路由观察
 *
 * 设计说明：
 * - 编排器本身不持有 LLM 流式收集逻辑，通过外部注入的流收集器回调，
 *   让 AIChatComponent 继续负责 Flow.collect + handleLlmEvent。
 * - [AgentLoopSessionState] 由编排器持有，因为它是 Agent Loop 的专属状态。
 */
class AgentLoopOrchestrator(
    private val agentLoopExecutor: AgentLoopExecutor,
    private val interactiveToolBridge: InteractiveToolRuntime,
    private val globalToolUiHost: GlobalToolUiHost,
    private val agentToolRegistry: AgentToolRegistry,
    private val conversationToolPolicyRepository: ConversationToolPolicyRepository,
    private val conversationMemoryPolicyRepository: ConversationMemoryPolicyRepository,
    private val toolConfigResolver: ToolConfigResolver,
    private val toolCallbackRouter: ToolCallbackRouter,
    private val sharedState: ChatSharedState,
    private val streamContentProcessor: StreamContentProcessor,
    val agentToolCallStatus: MutableStateFlow<AgentToolCallUIState>,
    private val toolUiCoordinator: ToolExecutionUiBridge,
    private val interactionOwnerId: String,
    private val ownsInteractiveRuntimeLifecycle: Boolean,
    private val promptAssemblyService: PromptAssemblyService,
    private val agentLoopRunner: AgentLoopRunner,
    private val taskPlanStore: TaskPlanStore,
    /** Agent Loop 完成后的持久化回调（工具调用链落库），由 AIChatComponent 注入 */
    private val onAgentLoopCompletion: suspend (toolCallsChainJson: String, questionMessages: List<MessageEntity>) -> Unit,
) {
    private val agentLoopSession = AgentLoopSessionState()

    /** Agent Loop 累积的工具调用链 JSON，用于持久化 */
    var toolCallsChainJson: String = ""
        private set

    /** 工具中心状态流 */
    private val _toolCenterUiState = MutableStateFlow(ToolCenterUiState())
    val toolCenterUiState: MutableStateFlow<ToolCenterUiState> = _toolCenterUiState

    /** Agent Loop 暂停上下文 */
    private var pausedAgentLoopContext: PausedAgentLoopContext? = null

    /** 当前是否处于「达到最大迭代、等待用户点继续」的暂停态。 */
    val isAgentLoopPaused: Boolean
        get() = pausedAgentLoopContext != null

    /**
     * P1 review M1: 会话取消/超时后的 shutdown 标记.
     *
     * 旧 fetchJob 被 cancel 后, [AgentLoopExecutor.executeBatchedToolCalls] 内
     * coroutineScope 的工具子协程不会立刻终止 (要到下一个 suspension point),
     * 可能在 catch 块执行 persistInterruptedChat() 期间完成并触发 onToolCompleted
     * 修改 live _answerMessageEntity, 造成入库快照与内存状态不一致.
     *
     * 置位后 onToolCompleted 跳过 live state 修改 (工具结果已由执行器侧
     * persistCallbacks 落 DB, 即"只入 DB"); [reset] 在新一轮请求开始时清除.
     */
    @Volatile
    private var isShuttingDown = false

    /** 标记当前会话进入 shutdown (取消/超时由 catch 块统一接管), 见 [isShuttingDown] */
    fun beginShutdown() {
        isShuttingDown = true
    }

    fun prepareToolSelection(): ToolSelectionResult {
        return promptAssemblyService.prepareToolSelection(
            engine = sharedState.conversation.value.engine
        )
    }

    suspend fun buildRequestTools(userQuery: String = ""): List<ToolDefinition>? {
        val tools = promptAssemblyService.buildRequestTools(userQuery)
        logToolTrace("request_tools names=${tools?.map { it.function.name }} count=${tools?.size}")
        return tools
    }

    suspend fun buildChatRequestTools(): List<ToolDefinition>? {
        return promptAssemblyService.buildChatRequestTools()
    }

    suspend fun buildEffectiveConversation(
        baseConversation: Conversation,
        preResolvedConfig: ToolConfigResolver.EffectiveToolConfig? = null,
        chatMode: AIChatMode = AIChatMode.AGENT,
    ): Conversation {
        return promptAssemblyService.buildEffectiveConversation(
            baseConversation = baseConversation,
            preResolvedConfig = preResolvedConfig,
            chatMode = chatMode,
        )
    }

    suspend fun buildToolCenterUiState(): ToolCenterUiState {
        val effectiveToolConfig = toolConfigResolver.resolveFresh()
        val policy = effectiveToolConfig.policy
        val allTools = agentToolRegistry.getVisibleTools()
        val allToolNames = allTools.mapTo(HashSet(allTools.size)) { it.name }
        val disabledSet = policy.disabledToolNames
            .filter { it in allToolNames }
            .distinct()
        val disabledLookup = disabledSet.toSet()
        // 常驻首轮集 = 持久化 binding ∪ policy.selectedToolNames，扣除已禁用黑名单
        val pinnedSet = (effectiveToolConfig.boundToolNames.orEmpty() + policy.selectedToolNames)
            .filter { it in allToolNames && it !in disabledLookup }
            .distinct()
        val bootstrapToolNames = allTools
            .filter { it.bootstrap }
            .map { it.name }
        val systemTools = allTools.filter { it.category == ToolCategory.SYSTEM }
        val disabledSystemToolTitles = systemTools
            .filter { it.name in disabledLookup }
            .map { it.title }
        // 会话级记忆/技能开关：会话表值与全局总开关分开展示，
        // 全局关闭时面板中的会话行禁用（不靠 effectiveToolConfig 的合并值反推）
        val memoryPolicy = conversationMemoryPolicyRepository.getPolicy(sharedState.conversation.value.id)
        return ToolCenterUiState(
            allTools = allTools,
            bootstrapToolNames = bootstrapToolNames,
            pinnedToolNames = pinnedSet,
            disabledToolNames = disabledSet,
            maxPinnedTools = ConversationToolPolicy.MAX_PINNED_TOOLS,
            systemToolNames = systemTools.map { it.name },
            disabledSystemToolTitles = disabledSystemToolTitles,
            memoryEnabled = memoryPolicy?.memoryEnabled ?: true,
            skillsEnabled = memoryPolicy?.skillsEnabled ?: true,
            memoryGlobalEnabled = AIChatStorage.isEnableMemory.value,
            skillsGlobalEnabled = AIChatStorage.isEnableSkills.value
        )
    }

    fun refreshToolCenter() {
        sharedState.componentScope.launch(sharedState.ioDispatcher) {
            _toolCenterUiState.value = _toolCenterUiState.value.copy(isLoading = true)
            _toolCenterUiState.value = buildToolCenterUiState().copy(isLoading = false)
        }
    }

    fun setToolMode(toolName: String, mode: ToolPolicyMode) {
        setToolsMode(listOf(toolName), mode)
    }

    /** 会话级记忆开关：写表 + 清请求级缓存 + 重建面板状态 */
    fun setMemoryEnabled(enabled: Boolean) {
        sharedState.componentScope.launch(sharedState.ioDispatcher) {
            conversationMemoryPolicyRepository.setMemoryEnabled(
                conversationId = sharedState.conversation.value.id,
                enabled = enabled
            )
            toolConfigResolver.clearCache()
            _toolCenterUiState.value = buildToolCenterUiState()
        }
    }

    /** 会话级技能开关：同 [setMemoryEnabled] */
    fun setSkillsEnabled(enabled: Boolean) {
        sharedState.componentScope.launch(sharedState.ioDispatcher) {
            conversationMemoryPolicyRepository.setSkillsEnabled(
                conversationId = sharedState.conversation.value.id,
                enabled = enabled
            )
            toolConfigResolver.clearCache()
            _toolCenterUiState.value = buildToolCenterUiState()
        }
    }

    private val toolPolicyMutex = Mutex()

    fun setToolsMode(toolNames: List<String>, mode: ToolPolicyMode) {
        sharedState.componentScope.launch(sharedState.ioDispatcher) {
            val targets = toolNames.distinct()
            if (targets.isEmpty()) return@launch
            toolPolicyMutex.withLock {
                val conversation = sharedState.conversation.value
                val currentPolicy = conversationToolPolicyRepository.getPolicy(conversation)
                    ?: ConversationToolPolicy()
                val resolved = toolConfigResolver.resolveFresh()
                val pinned = (currentPolicy.selectedToolNames + resolved.boundToolNames.orEmpty())
                    .toMutableSet()
                val disabled = currentPolicy.disabledToolNames.toMutableSet()
                pinned.removeAll(disabled)

                when (mode) {
                    ToolPolicyMode.AUTO -> {
                        pinned.removeAll(targets)
                        disabled.removeAll(targets)
                    }

                    ToolPolicyMode.PINNED -> {
                        val toAdd = targets.filterNot { it in pinned }
                        if (pinned.size + toAdd.size > ConversationToolPolicy.MAX_PINNED_TOOLS) {
                            ActionUtils.showToast(
                                sharedState.applicationContext.getString(
                                    AiR.string.ai_tools_pin_limit_reached,
                                    ConversationToolPolicy.MAX_PINNED_TOOLS
                                )
                            )
                            return@withLock
                        }
                        disabled.removeAll(targets)
                        pinned.addAll(targets)
                    }

                    ToolPolicyMode.DISABLED -> {
                        pinned.removeAll(targets)
                        disabled.addAll(targets)
                    }
                }

                val newPinned = pinned.toList().sorted()
                val newDisabled = disabled.toList().sorted()
                conversationToolPolicyRepository.savePolicy(
                    conversation = conversation,
                    policy = currentPolicy.copy(
                        selectedToolNames = newPinned,
                        disabledToolNames = newDisabled,
                    )
                )
                toolConfigResolver.syncDefaultBindings(conversation, newPinned)
                toolConfigResolver.clearCache()
                _toolCenterUiState.value = buildToolCenterUiState()
            }
        }
    }


    suspend fun executeAgentLoop(
        effectiveConversation: Conversation,
        originalQuestionMessages: List<MessageEntity>,
        enableWebSearch: Boolean,
        tools: List<ToolDefinition>?,
        chatMode: AIChatMode,
    ) {
        // P1 review M1: 新一轮 (含 continueAgentLoop 续跑) 开始时清除 shutdown 标记.
        isShuttingDown = false
        val conversation = sharedState.conversation.value
        val enableReasoning = AIChatStorage.isEnableReasoning.value
        val conversationId = conversation.id
        // P1 #4: 用 provider 替代一次性快照, 保证 follow-up 回合关联到当回合 ResponseStarted 的
        // 新 responseId (在 processResponseStarted 中更新), 而不是初始回合的旧 ID.
        // ToolCallTaskEntity 入库时按此 ID 关联, 跨会话恢复时也能正确归位.
        val completionIdProvider: () -> String = {
            sharedState.answerMessageEntity.value.completionId.takeIf { it.isNotBlank() }
                ?: sharedState.questionMessageEntity.value.completionId
        }

        val disabledToolNames = toolConfigResolver.resolve().disabledToolNames

        try {
            val result = agentLoopRunner.execute(
                session = agentLoopSession,
                interactionOwnerId = interactionOwnerId,
                callbackRouter = toolCallbackRouter,
                conversation = conversation,
                effectiveConversation = effectiveConversation,
                originalQuestionMessages = originalQuestionMessages,
                enableWebSearch = enableWebSearch,
                enableReasoning = enableReasoning,
                tools = tools,
                chatMode = chatMode,
                conversationId = conversationId,
                disabledToolNames = disabledToolNames,
                completionIdProvider = completionIdProvider,
                answerProvider = { sharedState.answerMessageEntity.value.answer },
                reasoningContentProvider = { sharedState.answerMessageEntity.value.reasoningContent },
                previousResponseIdProvider = { sharedState.answerMessageEntity.value.providerResponseId },
                isShuttingDownProvider = { isShuttingDown },
                callback = buildAgentLoopCallback(),
            )

            toolCallsChainJson = result.toolCallsChainJson
            if (result.maxIterationsReached && result.pausedContext != null) {
                val ctx = result.pausedContext
                pausedAgentLoopContext = PausedAgentLoopContext(
                    effectiveConversation = ctx.effectiveConversation,
                    originalQuestionMessages = ctx.originalQuestionMessages,
                    enableWebSearch = ctx.enableWebSearch,
                    tools = ctx.tools,
                    chatMode = ctx.chatMode,
                )
                toolUiCoordinator.showMaxIterationsReached(
                    iteration = agentLoopSession.currentIteration,
                    maxIterations = agentLoopExecutor.currentMaxIterations(agentLoopSession),
                    steps = currentExecutionSteps(),
                )
            } else {
                pausedAgentLoopContext = null
                toolUiCoordinator.showIdle()
            }
        } catch (e: Exception) {
            pausedAgentLoopContext = null
            toolCallsChainJson = ""
            taskPlanStore.clear(conversationId)
            toolUiCoordinator.showIdle()
            throw e
        }
    }

    suspend fun handleToolCallbackRequest(request: NavigationRequest.ToolCall) {
        val disabledToolNames = toolConfigResolver.resolve().disabledToolNames
        val result = agentLoopExecutor.executeSingleTool(
            toolName = request.toolName,
            arguments = request.arguments,
            interactionOwnerId = interactionOwnerId,
            // callback 路径同样透传会话 id 与禁用黑名单，隐式工具门控/记忆来源会话都依赖它
            conversationId = sharedState.conversation.value.id,
            disabledToolNames = disabledToolNames,
            callbackRouter = toolCallbackRouter
        )
        toolCallbackRouter.completeCallback(
            request.callbackId,
            if (result.isError) CallbackResult.error(result.content)
            else CallbackResult.success(result.content)
        )
    }

    fun handleScreenNavigationRequest(request: NavigationRequest.ScreenNavigation) {
        globalToolUiHost.enqueueScreenNavigation(
            requestId = request.callbackId,
            screen = request.screen
        )
    }

    fun onInteractiveRequestChanged(
        confirmationRequest: ToolConfirmationRequest?,
        questionRequest: AgentUserQuestionRequest?
    ) {
        toolUiCoordinator.onInteractiveRequestChanged(
            confirmationRequest = confirmationRequest,
            questionRequest = questionRequest,
            interactionOwnerId = interactionOwnerId,
            steps = currentExecutionSteps()
        )
    }

    fun handleOpenScreenRequest(request: NavigationRequest.OpenScreen) {
        globalToolUiHost.enqueueScreenNavigation(
            requestId = request.requestId,
            screen = request.screen
        )
    }

    /**
     * 在请求开始时快照工具配置，整个请求生命周期内复用。
     *
     * 解决两个问题：
     * 1. 避免同一请求内多次 resolveEffectiveToolConfig() 的重复 DB 查询
     * 2. 防止用户在请求过程中切换工作模式导致的竞态条件
     */
    suspend fun snapshotToolConfig(): ToolConfigResolver.EffectiveToolConfig {
        return toolConfigResolver.snapshot()
    }

    fun continueAgentLoop() {
        val ctx = pausedAgentLoopContext ?: return
        val pausedSteps = currentExecutionSteps()

        sharedState.updateChatUiState { it.copy(chatActive = true) }
        if (agentLoopSession.currentIteration >= agentLoopExecutor.currentMaxIterations(agentLoopSession)) {
            agentLoopExecutor.extendIterationLimit(agentLoopSession)
        }

        sharedState.componentScope.launch(sharedState.ioDispatcher) {
            try {
                executeAgentLoop(
                    effectiveConversation = ctx.effectiveConversation,
                    originalQuestionMessages = ctx.originalQuestionMessages,
                    enableWebSearch = ctx.enableWebSearch,
                    tools = ctx.tools,
                    chatMode = ctx.chatMode,
                )
                if (pausedAgentLoopContext == null &&
                    sharedState.chatUIState.value.pageState != PageState.ERROR
                ) {
                    // Agent Loop 完成后触发持久化（工具调用链落库）
                    onAgentLoopCompletion(toolCallsChainJson, ctx.originalQuestionMessages)
                }
            } catch (e: Exception) {
                "Failed to continue Agent Loop: ${e.message}".makeLog("AgentLoopOrchestrator")
                pausedAgentLoopContext = ctx
                runCatching {
                    agentLoopExecutor.taskManager.failAllIncompleteTasks(
                        sharedState.conversation.value.id,
                        e.message ?: "error"
                    )
                }
                toolUiCoordinator.showMaxIterationsReached(
                    iteration = agentLoopSession.currentIteration,
                    maxIterations = agentLoopExecutor.currentMaxIterations(agentLoopSession),
                    steps = pausedSteps,
                )
            } finally {
                sharedState.updateChatUiState { it.copy(chatActive = false) }
            }
        }
    }

    fun reset() {
        agentLoopExecutor.reset(agentLoopSession)
        taskPlanStore.clear(sharedState.conversation.value.id)
        interactiveToolBridge.clearPendingRequestOwnedBy(interactionOwnerId)
        pausedAgentLoopContext = null
        toolCallsChainJson = ""
        toolConfigResolver.clearCache()
        toolUiCoordinator.showIdle()
        isShuttingDown = false
    }

    fun onDestroy() {
        taskPlanStore.clear(sharedState.conversation.value.id)
        if (ownsInteractiveRuntimeLifecycle) {
            interactiveToolBridge.clearPendingRequestOwnedBy(interactionOwnerId)
        }
    }

    fun hasAccumulatedToolCalls(): Boolean =
        agentLoopExecutor.hasAccumulatedToolCalls(agentLoopSession)

    fun currentIteration(): Int = agentLoopSession.currentIteration

    fun currentMaxIterations(): Int = agentLoopExecutor.currentMaxIterations(agentLoopSession)


    fun accumulateToolCallDeltas(deltas: List<com.shifenmiao.model.ai.ToolCallDelta>) {
        agentLoopExecutor.accumulateToolCallDeltas(agentLoopSession, deltas)
    }

    fun showToolCallPlanning(deltaCount: Int) {
        if (agentToolCallStatus.value is AgentToolCallUIState.Planning) return
        if (
            agentToolCallStatus.value is AgentToolCallUIState.Executing ||
            agentToolCallStatus.value is AgentToolCallUIState.WaitingUserInput ||
            agentToolCallStatus.value is AgentToolCallUIState.WaitingLLM
        ) {
            return
        }
        toolUiCoordinator.showPlanning(
            toolCallCount = deltaCount,
            iteration = agentLoopSession.currentIteration,
            maxIterations = agentLoopExecutor.currentMaxIterations(agentLoopSession)
        )
        logToolTrace("stream_tool_call_delta count=$deltaCount")
    }

    fun showToolUiIdle() {
        toolUiCoordinator.showIdle()
    }

    /**
     * 构建 AgentLoopCallback 实现，将 Runner 执行事件桥接到 UI 层。
     */
    /**
     * P1 #2: 保护 `toolCalls` JSON 的 read-modify-write 原子性.
     *
     * [onToolCompleted] 在并行工具执行场景下会被多个 coroutine 并发触发
     * (见 [AgentLoopExecutor.executeBatchedToolCalls] 的 `async { ... }.awaitAll()`),
     * 而 [ToolCallRecord.appendToJson] 是 parse → merge → serialize 的非原子过程.
     * 若不加锁, 多个 callback 并发读旧值、各自 merge 后写回, 后写覆盖导致记录丢失.
     *
     * 用普通对象锁即可, 不需要协程 Mutex (callback 上下文可能不在协程里).
     */
    private val toolCallAppendLock = Any()

    private fun buildAgentLoopCallback(): AgentLoopCallback = object : AgentLoopCallback {
        override fun onEnsureStartingHint() = Unit

        override fun onToolStarted(toolCall: ToolCall, stepTitle: String) = Unit

        override fun onToolCompleted(toolCall: ToolCall, result: AgentToolResult, stepTitle: String) {
            // P1 #2: read → 解析 → 合并 → 序列化 → 写回 整段必须在同一把锁内完成.
            // 旧实现只把 read-modify 放锁内, write 暴露在锁外, 导致:
            //   协程A 释放锁 → 计算 "[recordA]" → 协程B 立刻拿锁 → 读 "[]" (A 还没写) → 计算 "[recordB]"
            //   → A 写 "[recordA]" → B 写 "[recordB]" 覆盖 → recordA 丢失.
            // 修复: 把 [sharedState.updateAnswerMessage] 也收进 synchronized 块, 保证整个
            // append 流程对其它并发的 onToolCompleted 不可分割.
            synchronized(toolCallAppendLock) {
                // P1 review M1: 会话已进入 shutdown (取消/超时由 catch 块接管) 时,
                // 跳过 live state 修改 — 工具结果已由执行器侧 persistCallbacks 落 DB,
                // 避免与 catch 块 (persistInterruptedChat / renderErrorUIForChat)
                // 对同一 _answerMessageEntity 形成并发读写.
                if (isShuttingDown) return
                val currentJson = sharedState.answerMessageEntity.value.toolCalls
                val newToolCallsJson = ToolCallRecord.appendToJson(
                    existingJson = currentJson,
                    record = ToolCallRecord(
                        id = toolCall.id,
                        name = toolCall.function.name,
                        arguments = toolCall.function.arguments,
                        result = result.content,
                        isError = result.isError,
                        displayTitle = stepTitle,
                    )
                )
                sharedState.updateAnswerMessage { current ->
                    current.copy(toolCalls = newToolCallsJson)
                }
            }
            // updatePlaceHolderMessage 只读 StateFlow 刷新 UI, 放锁外即可 —
            // 即使读到稍旧的值也只会延迟一帧渲染, 不会丢数据.
            streamContentProcessor.updatePlaceHolderMessage(forceUpdate = true)
        }

        override fun onToolWaitingInput(toolCall: ToolCall, stepTitle: String) {
            toolUiCoordinator.showWaitingUserInput(
                toolName = stepTitle, toolCallId = toolCall.id,
                requestType = "INPUT",
                iteration = agentLoopSession.currentIteration,
                maxIterations = agentLoopExecutor.currentMaxIterations(agentLoopSession),
                steps = currentExecutionSteps(),
            )
        }

        override fun onToolNeedConfirmation(toolCall: ToolCall) {
            val stepTitle = ToolExecutionTextResolver.resolveTitle(toolCall.function.name)
            toolUiCoordinator.showWaitingUserInput(
                toolName = stepTitle, toolCallId = toolCall.id,
                requestType = "CONFIRMATION",
                iteration = agentLoopSession.currentIteration,
                maxIterations = agentLoopExecutor.currentMaxIterations(agentLoopSession),
                steps = currentExecutionSteps(),
            )
        }

        override fun onShowExecuting(
            toolCalls: List<ToolCall>,
            currentToolName: String?,
            currentToolCallId: String?,
            iteration: Int,
            steps: List<ExecutionStepUiModel>,
        ) {
            toolUiCoordinator.showExecuting(
                toolCalls = toolCalls,
                currentToolName = currentToolName,
                currentToolCallId = currentToolCallId,
                iteration = iteration,
                maxIterations = agentLoopExecutor.currentMaxIterations(agentLoopSession),
                steps = steps,
            )
        }

        override fun onShowWaitingLLM(iteration: Int, steps: List<ExecutionStepUiModel>) {
            toolUiCoordinator.showWaitingLLM(
                iteration = iteration,
                maxIterations = agentLoopExecutor.currentMaxIterations(agentLoopSession),
                steps = steps
            )
        }

        override fun onResetStreamWatchdog() = streamContentProcessor.resetStreamWatchdog()
        override fun onUpdatePlaceHolder(forceUpdate: Boolean) = streamContentProcessor.updatePlaceHolderMessage(forceUpdate)
        override fun onUpdateAnswerMessage(previousResponseId: String?) {
            if (previousResponseId != null) {
                sharedState.updateAnswerMessage { it.copy(previousResponseId = previousResponseId) }
            }
        }

        override fun onRestoreStreamContent(answerSnapshot: String, reasoningSnapshot: String) {
            if (isShuttingDown) return
            // 实体与流式缓冲区必须一起回滚：只改实体时，重试流的首个增量会把作废文本
            // 重新发布回 UI（先回退再跳回），最终回答还会混入重复段落。
            streamContentProcessor.restoreStreamSnapshot(answerSnapshot, reasoningSnapshot)
        }
    }


    private fun currentExecutionSteps(): List<ExecutionStepUiModel> {
        return when (val status = agentToolCallStatus.value) {
            AgentToolCallUIState.Idle -> emptyList()
            is AgentToolCallUIState.Planning -> status.steps
            is AgentToolCallUIState.Executing -> status.steps
            is AgentToolCallUIState.WaitingLLM -> status.steps
            is AgentToolCallUIState.WaitingUserInput -> status.steps
            is AgentToolCallUIState.MaxIterationsReached -> status.steps
        }
    }


    private fun logToolTrace(message: String) {
        if (BuildConfig.DEBUG) {
            message.makeLog("AgentToolTrace")
        }
    }

    private data class PausedAgentLoopContext(
        val effectiveConversation: Conversation,
        val originalQuestionMessages: List<MessageEntity>,
        val enableWebSearch: Boolean,
        val tools: List<ToolDefinition>?,
        val chatMode: AIChatMode,
    )

    private companion object
}
