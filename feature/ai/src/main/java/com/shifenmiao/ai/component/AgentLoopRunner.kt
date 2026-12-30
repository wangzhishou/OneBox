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

import android.content.Context
import com.shifenmiao.model.ModelProvider.AppJson
import kotlinx.serialization.encodeToString
import com.shifenmiao.ai.BuildConfig
import com.shifenmiao.ai.agent.AgentLoopExecutor
import com.shifenmiao.ai.agent.AgentLoopSessionState
import com.shifenmiao.ai.agent.ToolCallRecord
import com.shifenmiao.ai.agent.tool.AgentToolRegistry
import com.shifenmiao.ai.agent.tool.AgentToolResult
import com.shifenmiao.ai.context.ContextCompactor
import com.shifenmiao.ai.context.ContextWindowManager
import com.shifenmiao.ai.context.TokenBudgetTracker
import com.shifenmiao.ai.context.ToolResultTruncator
import com.shifenmiao.ai.service.PromptAssemblyService
import com.shifenmiao.ai.execution.model.ExecutionStepStatus
import com.shifenmiao.ai.execution.presenter.ToolExecutionTextResolver
import com.shifenmiao.ai.utils.AiUtils
import com.shifenmiao.model.ai.AIChatMode
import com.shifenmiao.model.ai.AttachedMedia
import com.shifenmiao.core.R
import com.shifenmiao.database.ai.entity.MessageEntity
import com.shifenmiao.database.image.dao.ImageDao
import com.shifenmiao.model.ai.AiRequestProtocol
import com.shifenmiao.model.ai.Conversation
import com.shifenmiao.model.ai.ToolCall
import com.shifenmiao.model.ai.ToolDefinition
import com.shifenmiao.model.ai.Usage
import com.shifenmiao.model.ai.unified.LlmBuiltinTool
import com.shifenmiao.model.ai.unified.LlmContentPart
import com.shifenmiao.model.ai.unified.LlmMessage
import com.shifenmiao.model.ai.unified.LlmStreamEvent
import com.shifenmiao.model.ai.unified.LlmTurnRequest
import com.shifenmiao.storage.AIChatStorage
import com.t8rin.logger.makeLog
import com.wanbaohe.ai.agent.plan.TaskPlanStore
import com.wanbaohe.ai.agent.tool.UpdateTaskPlanTool
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.onEach
import java.util.concurrent.ConcurrentHashMap

/**
 * Agent Loop 执行器 —— 负责 Agent Loop 的核心执行循环。
 *
 * 从 AgentLoopOrchestrator 中抽离，职责边界：
 * 1. Agent Loop 主循环（while 迭代控制）
 * 2. 单次工具迭代执行
 * 3. LLM follow-up 请求
 * 4. 上下文消息构建与工具结果追加
 * 5. 工具调用链持久化
 *
 * 设计原则：
 * - 核心逻辑与 UI 分离：执行器不直接操作 UI 状态
 * - 通过回调向调用方报告执行事件（工具开始/完成/等待输入等）
 * - [AgentLoopSessionState] 由外部传入，因为生命周期由 Orchestrator 管理
 */
class AgentLoopRunner(
    private val agentLoopExecutor: AgentLoopExecutor,
    private val agentToolRegistry: AgentToolRegistry,
    private val promptAssemblyService: PromptAssemblyService,
    private val contextCompactor: ContextCompactor,
    private val contentReader: suspend (String) -> String?,
    private val imageDao: ImageDao,
    private val streamCollector: StreamCollector,
    private val remoteRequestProvider: RemoteRequestProvider,
    private val applicationContext: Context,
    private val agentLoopInterceptors: Set<AgentLoopInterceptor>,
    private val taskPlanStore: TaskPlanStore,
) {

    /**
     * Agent Loop 执行结果。
     *
     * @param toolCallsChainJson 工具调用链 JSON，用于持久化
     * @param maxIterationsReached 是否达到最大迭代次数
     * @param pausedContext 达到最大迭代时的暂停上下文，用于后续 continueAgentLoop
     */
    data class RunResult(
        val toolCallsChainJson: String,
        val maxIterationsReached: Boolean,
        val pausedContext: PausedContext? = null,
    )

    /** 暂停上下文，用于在达到最大迭代后恢复执行 */
    data class PausedContext(
        val effectiveConversation: Conversation,
        val originalQuestionMessages: List<MessageEntity>,
        val enableWebSearch: Boolean,
        val tools: List<ToolDefinition>?,
        val chatMode: AIChatMode,
    )

    /**
     * 执行 Agent Loop 主循环。
     *
     * 循环执行工具调用 → LLM follow-up，直到：
     * - LLM 不再发起工具调用
     * - 达到最大迭代次数
     * - 执行过程中出现异常
     *
     * @param session Agent Loop 会话状态
     * @param interactionOwnerId 交互所有者 ID
     * @param callbackRouter 工具回调路由
     * @param effectiveConversation 有效会话（含系统 prompt）
     * @param originalQuestionMessages 原始问题消息
     * @param enableWebSearch 是否启用网络搜索
     * @param enableReasoning 是否启用推理模式
     * @param tools 工具定义列表
     * @param conversation 当前会话（用于构建 LLM 请求参数）
     * @param conversationId 会话 ID
     * @param completionId 补全 ID
     * @param answerProvider 当前回答文本提供者
     * @param reasoningContentProvider 当前推理文本提供者
     * @param previousResponseIdProvider 上一次响应 ID 提供者
     * @param isShuttingDownProvider 会话 shutdown 标记提供者 (P1 review M1):
     *   置位后执行器跳过工具完成的 live 回调, 结果只入 DB, 避免与取消/超时
     *   catch 块对 live state 的并发读写
     * @param callback Agent Loop 执行回调，统一收口所有 UI/状态事件
     */
    suspend fun execute(
        session: AgentLoopSessionState,
        interactionOwnerId: String,
        callbackRouter: com.shifenmiao.ai.agent.callback.ToolCallbackRouter,
        conversation: Conversation,
        effectiveConversation: Conversation,
        originalQuestionMessages: List<MessageEntity>,
        enableWebSearch: Boolean,
        enableReasoning: Boolean,
        tools: List<ToolDefinition>?,
        chatMode: AIChatMode,
        conversationId: String,
        disabledToolNames: Set<String> = emptySet(),
        completionIdProvider: () -> String,
        answerProvider: () -> String,
        reasoningContentProvider: () -> String,
        previousResponseIdProvider: () -> String,
        isShuttingDownProvider: () -> Boolean = { false },
        callback: AgentLoopCallback,
    ): RunResult {
        callback.onEnsureStartingHint()
        val contextMessages = buildContextMessages(effectiveConversation, originalQuestionMessages)

        // Phase 3.1: 初始化全局 token 预算追踪
        val budgetTracker = TokenBudgetTracker.forModel(conversation.engine.model)
        val (systemMsgs, historyMsgs) = contextMessages.partition { it.role == "system" }
        budgetTracker.recordSystemTokens(systemMsgs)
        budgetTracker.recordInitialHistory(historyMsgs)

        val executionContext = ExecutionContext(
            effectiveConversation = effectiveConversation,
            originalQuestionMessages = originalQuestionMessages,
            enableWebSearch = enableWebSearch,
            initialTools = tools,
            activeTools = tools,
            chatMode = chatMode,
            contextMessages = contextMessages,
        )

        val allToolCallResults = mutableListOf<Pair<ToolCall, AgentToolResult>>()
        val allStepDescriptors = mutableListOf<ToolStepDescriptor>()
        // 并行工具在 coroutineScope { async { ... } } 中并发触发回调，必须使用线程安全 Map
        val allStepStatuses = ConcurrentHashMap<String, ExecutionStepStatus>()
        val allStepResults = ConcurrentHashMap<String, String>()
        var activeTools = tools

        // P0 #1+#13: 跨回合跟踪"已被 LLM context 消费过的" answer / reasoning 文本快照,
        // 避免每回合 assistant 消息 content 重复塞入前序所有回合的累积内容.
        // 初始为空串, 表示"此前没有任何 assistant 消息携带 LLM 文本".
        var consumedAnswerSnapshot = ""
        var consumedReasoningSnapshot = ""

        fun turnContext(iteration: Int) = AgentTurnContext(
            conversation = conversation,
            conversationId = conversationId,
            completionId = completionIdProvider(),
            iteration = iteration,
        )

        try {
            while (!agentLoopExecutor.isMaxIterationsReached(session)) {
                val iterationResult = executeToolIteration(
                    session = session,
                    executionContext = executionContext,
                    activeTools = activeTools,
                    allToolCallResults = allToolCallResults,
                    allStepDescriptors = allStepDescriptors,
                    allStepStatuses = allStepStatuses,
                    allStepResults = allStepResults,
                    interactionOwnerId = interactionOwnerId,
                    callbackRouter = callbackRouter,
                    conversationId = conversationId,
                    disabledToolNames = disabledToolNames,
                    completionIdProvider = completionIdProvider,
                    answerProvider = answerProvider,
                    reasoningContentProvider = reasoningContentProvider,
                    budgetTracker = budgetTracker,
                    callback = callback,
                    previousAnswerSnapshot = consumedAnswerSnapshot,
                    previousReasoningSnapshot = consumedReasoningSnapshot,
                    isShuttingDownProvider = isShuttingDownProvider,
                ) ?: break

                // 回合结束: 当前 answer / reasoning 已被 appendToolResultsToContext 消费过,
                // 下一回合用此刻的值作为快照基线.
                consumedAnswerSnapshot = answerProvider()
                consumedReasoningSnapshot = reasoningContentProvider()

                activeTools = iterationResult.activeTools
                executionContext.activeTools = activeTools
                // Phase 3.2: 发送 follow-up 前检查上下文预算，必要时裁剪
                if (budgetTracker.needsTruncation) {
                    val before = executionContext.contextMessages.size
                    val fitted = fitContextMessages(
                        messages = executionContext.contextMessages,
                        contextWindowTokens = conversation.engine.model.effectiveContextWindow(),
                        conversation = conversation,
                    )
                    executionContext.contextMessages.clear()
                    executionContext.contextMessages.addAll(fitted)
                    "AgentLoopRunner: context truncated $before → ${fitted.size} msgs " +
                        "(usage=${budgetTracker.currentUsage}/${budgetTracker.budget})"
                        .makeLog("AgentLoopRunner")
                }
                budgetTracker.snapshot()

                val hasMoreToolCalls = requestLlmFollowUp(
                    session = session,
                    conversation = conversation,
                    questionMessages = executionContext.originalQuestionMessages,
                    contextMessages = executionContext.contextMessages,
                    toolResultMessages = iterationResult.toolResultMessages,
                    activeTools = activeTools,
                    enableWebSearch = executionContext.enableWebSearch,
                    enableReasoning = enableReasoning,
                    iteration = iterationResult.iteration,
                    stepDescriptors = iterationResult.stepDescriptors,
                    stepStatuses = iterationResult.stepStatuses,
                    stepResults = allStepResults,
                    watchdogReason = "executeAgentLoop:iter=${iterationResult.iteration}",
                    previousResponseIdProvider = previousResponseIdProvider,
                    answerProvider = answerProvider,
                    reasoningContentProvider = reasoningContentProvider,
                    turnContext = turnContext(iterationResult.iteration),
                    callback = callback,
                )
                if (!hasMoreToolCalls) break
            }
        } catch (ce: CancellationException) {
            // 取消是正常控制流(用户停止/新一轮请求接管),不触发 onLoopError
            throw ce
        } catch (t: Throwable) {
            agentLoopInterceptors.forEachInterceptor {
                it.onLoopError(turnContext(session.currentIteration), t)
            }
            throw t
        }

        return finalizeExecutionLoop(session, executionContext, allToolCallResults, conversationId)
    }

    /**
     * 构建上下文消息列表。
     *
     * 将数据库消息转换为 LLM 消息格式。
     */
    suspend fun buildContextMessages(
        conversation: Conversation,
        sourceMessages: List<MessageEntity>,
    ): MutableList<LlmMessage> {
        return AiUtils.buildLlmMessages(
            conversation,
            sourceMessages,
            contentReader = contentReader,
            imageDao = imageDao,
        ).toMutableList()
    }

    /**
     * 将已完成的任务结果追加到上下文消息中（用于恢复场景）。
     */
    fun appendCompletedTasksToContext(
        contextMessages: MutableList<LlmMessage>,
        toolCalls: List<ToolCall>,
        completedTasks: List<com.shifenmiao.database.ai.entity.ToolCallTaskEntity>,
    ): List<LlmMessage> {
        contextMessages.add(LlmMessage.createAssistantToolCallMessage(toolCalls))
        return completedTasks.map { task ->
            LlmMessage.createToolResultMessage(
                toolCallId = task.id,
                toolName = task.toolName,
                content = task.result ?: "",
            ).also(contextMessages::add)
        }
    }

    /**
     * 解析工具步骤描述符。
     */
    suspend fun resolveToolStepDescriptors(toolCalls: List<ToolCall>): List<ToolStepDescriptor> {
        return toolCalls.map { toolCall ->
            val metadata = agentToolRegistry.getToolByName(toolCall.function.name)
            ToolStepDescriptor(
                id = toolCall.id,
                toolName = toolCall.function.name,
                title = ToolExecutionTextResolver.resolveTitle(
                    toolName = toolCall.function.name,
                    preferredTitle = metadata?.title,
                ),
                summary = metadata?.summary?.takeIf { it.isNotBlank() },
                arguments = toolCall.function.arguments
                    .takeIf { it.isNotBlank() && it != "{}" },
                debugInfo = buildString {
                    append("tool=")
                    append(toolCall.function.name)
                    append(" · callId=")
                    append(toolCall.id)
                },
            )
        }
    }

    // ---- private helpers ----

    /**
     * 上下文裁剪入口：压缩开关开启时，先把被裁掉的早期消息经 [ContextCompactor]
     * 总结为摘要插回上下文（不计迭代、不计费）；压缩不可用或失败时回退硬裁剪。
     *
     * 摘要必须作为普通历史消息(role=user)插回，而不是 system 消息：
     * [ContextWindowManager] 对 system 消息全量保留永不淘汰，摘要放 system 会
     * 随每次压缩单调膨胀直至耗尽预算；作为会话段开头的普通消息，它可以在下一轮
     * 压缩时被正常淘汰、连同更新的 evicted 段一起被再次总结（"摘要的摘要"）。
     */
    private suspend fun fitContextMessages(
        messages: List<LlmMessage>,
        contextWindowTokens: Int,
        conversation: Conversation,
    ): List<LlmMessage> {
        if (!AIChatStorage.isEnableContextCompaction.value) {
            return ContextWindowManager.fitToContextWindow(messages, contextWindowTokens)
        }
        val fit = ContextWindowManager.fitToContextWindowWithEvicted(messages, contextWindowTokens)
        val summary = fit.evicted.takeIf { it.isNotEmpty() }
            ?.let { contextCompactor.compact(it, conversation) }
            ?: return ContextWindowManager.fitToContextWindow(messages, contextWindowTokens)
        val summaryMessage = LlmMessage.createTextMessage(
            role = "user",
            text = "[早期对话摘要] $summary",
        )
        // 摘要插在 kept 中 system 段之后、会话段开头，替代硬裁剪的 omitted 占位
        val insertIndex = fit.kept.indexOfFirst { it.role != "system" }
            .let { if (it < 0) fit.kept.size else it }
        return fit.kept.toMutableList().apply { add(insertIndex, summaryMessage) }
    }

    private suspend fun executeToolIteration(
        session: AgentLoopSessionState,
        executionContext: ExecutionContext,
        activeTools: List<ToolDefinition>?,
        allToolCallResults: MutableList<Pair<ToolCall, AgentToolResult>>,
        allStepDescriptors: MutableList<ToolStepDescriptor>,
        allStepStatuses: ConcurrentHashMap<String, ExecutionStepStatus>,
        allStepResults: ConcurrentHashMap<String, String>,
        interactionOwnerId: String,
        callbackRouter: com.shifenmiao.ai.agent.callback.ToolCallbackRouter,
        conversationId: String,
        disabledToolNames: Set<String> = emptySet(),
        completionIdProvider: () -> String,
        answerProvider: () -> String,
        reasoningContentProvider: () -> String,
        budgetTracker: TokenBudgetTracker,
        callback: AgentLoopCallback,
        previousAnswerSnapshot: String,
        previousReasoningSnapshot: String,
        isShuttingDownProvider: () -> Boolean = { false },
    ): IterationResult? {
        agentLoopExecutor.incrementIteration(session)
        val iteration = session.currentIteration
        val contextWindowTokens = executionContext.effectiveConversation.engine.model.effectiveContextWindow()

        val completedToolCalls = agentLoopExecutor.buildCompletedToolCalls(session)
        if (completedToolCalls.isEmpty()) return null
        logToolTrace(
            "actual_tool_calls iteration=$iteration names=${completedToolCalls.map { it.function.name }} " +
                "ids=${completedToolCalls.map { it.id }}"
        )

        val stepDescriptors = resolveToolStepDescriptors(completedToolCalls)
        allStepDescriptors.addAll(stepDescriptors)
        stepDescriptors.forEach { descriptor ->
            allStepStatuses[descriptor.id] = ExecutionStepStatus.PENDING
        }
        val stepStatuses = allStepStatuses
        val stepResults = allStepResults
        val visibleStepDescriptors = allStepDescriptors.toList()

        fun buildVisibleExecutionSteps(finalStepStatus: ExecutionStepStatus) =
            buildExecutionSteps(
                visibleStepDescriptors,
                HashMap(stepStatuses),
                HashMap(stepResults),
                finalStepStatus
            )

        callback.onShowExecuting(
            completedToolCalls, null, null, iteration,
            buildVisibleExecutionSteps(ExecutionStepStatus.PENDING),
        )

        val results = agentLoopExecutor.executeToolCalls(
            session = session,
            toolCalls = completedToolCalls,
            conversationId = conversationId,
            completionId = completionIdProvider(),
            interactionOwnerId = interactionOwnerId,
            callbackRouter = callbackRouter,
            disabledToolNames = disabledToolNames,
            isShuttingDown = isShuttingDownProvider,
            onToolStarted = { toolCall ->
                callback.onResetStreamWatchdog()
                stepStatuses[toolCall.id] = ExecutionStepStatus.RUNNING
                val stepTitle = stepDescriptors.firstOrNull { it.id == toolCall.id }?.title
                    ?: ToolExecutionTextResolver.resolveTitle(toolCall.function.name)
                callback.onShowExecuting(
                    completedToolCalls, stepTitle, toolCall.id, iteration,
                    buildVisibleExecutionSteps(ExecutionStepStatus.PENDING),
                )
                callback.onToolStarted(toolCall, stepTitle)
            },
            onToolCompleted = { toolCall, result ->
                callback.onResetStreamWatchdog()
                stepStatuses[toolCall.id] = if (result.isError) {
                    ExecutionStepStatus.FAILED
                } else {
                    ExecutionStepStatus.DONE
                }
                if (result.content.isNotBlank()) {
                    stepResults[toolCall.id] = result.content
                }
                val stepTitle = stepDescriptors.firstOrNull { it.id == toolCall.id }?.title
                    ?: ToolExecutionTextResolver.resolveTitle(toolCall.function.name)
                callback.onShowExecuting(
                    completedToolCalls, null, null, iteration,
                    buildVisibleExecutionSteps(ExecutionStepStatus.PENDING),
                )
                callback.onToolCompleted(toolCall, result, stepTitle)
            },
            onToolWaitingInput = { toolCall ->
                callback.onResetStreamWatchdog()
                stepStatuses[toolCall.id] = ExecutionStepStatus.WAITING_USER
                val stepTitle = stepDescriptors.firstOrNull { it.id == toolCall.id }?.title
                    ?: ToolExecutionTextResolver.resolveTitle(toolCall.function.name)
                callback.onToolWaitingInput(toolCall, stepTitle)
            },
            onToolNeedConfirmation = { toolCall, _ ->
                callback.onResetStreamWatchdog()
                stepStatuses[toolCall.id] = ExecutionStepStatus.WAITING_USER
                callback.onToolNeedConfirmation(toolCall)
            },
        )
        allToolCallResults.addAll(results)

        val nextActiveTools = promptAssemblyService.buildFollowUpToolsAfterDiscovery(
            results = results,
            currentTools = activeTools,
            chatMode = executionContext.chatMode,
        )
        val appendedMessages = appendToolResultsToContext(
            contextMessages = executionContext.contextMessages,
            completedToolCalls = completedToolCalls,
            results = results,
            answerProvider = answerProvider,
            reasoningContentProvider = reasoningContentProvider,
            previousAnswer = previousAnswerSnapshot,
            previousReasoning = previousReasoningSnapshot,
            contextWindowTokens = contextWindowTokens,
        )
        // Phase 3.1: 追踪累积 token
        budgetTracker.addToolResultTokens(appendedMessages)
        agentLoopExecutor.resetAccumulator(session)

        return IterationResult(
            iteration = iteration,
            activeTools = nextActiveTools,
            toolResultMessages = results.map { (toolCall, result) ->
                val truncatedResult = ToolResultTruncator.truncate(
                    result,
                    maxChars = effectiveToolResultMaxChars(
                        toolName = toolCall.function.name,
                        contextWindowTokens = contextWindowTokens,
                    )
                )
                LlmMessage.createToolResultMessage(
                    toolCallId = toolCall.id,
                    toolName = toolCall.function.name,
                    content = truncatedResult.content,
                    imageUrls = extractImageUrls(truncatedResult.multiModalAttachments),
                )
            },
            stepDescriptors = visibleStepDescriptors,
            stepStatuses = stepStatuses.toMap(),
        )
    }

    /**
     * 工具结果字符上限：取「工具声明/远程配置」与「模型上下文窗口可承受值」的较小者。
     * 这里只影响回灌给模型的文本，不改变工具执行本身。
     */
    private fun effectiveToolResultMaxChars(toolName: String, contextWindowTokens: Int): Int {
        val declared = agentToolRegistry.getMaxResultLength(toolName)
        val byContext = when {
            contextWindowTokens <= 0 -> Int.MAX_VALUE
            contextWindowTokens <= 8_192 -> 4_096
            contextWindowTokens <= 32_768 -> 8_192
            contextWindowTokens <= 131_072 -> 16_384
            else -> 32_768
        }
        return minOf(declared, byContext)
    }

    private suspend fun requestLlmFollowUp(
        session: AgentLoopSessionState,
        conversation: Conversation,
        questionMessages: List<MessageEntity>,
        contextMessages: List<LlmMessage>,
        toolResultMessages: List<LlmMessage>,
        activeTools: List<ToolDefinition>?,
        enableWebSearch: Boolean,
        enableReasoning: Boolean,
        iteration: Int,
        stepDescriptors: List<ToolStepDescriptor>,
        stepStatuses: Map<String, ExecutionStepStatus>,
        stepResults: Map<String, String>,
        watchdogReason: String,
        previousResponseIdProvider: () -> String,
        answerProvider: () -> String,
        reasoningContentProvider: () -> String,
        turnContext: AgentTurnContext,
        callback: AgentLoopCallback,
    ): Boolean {
        val previousResponseId = previousResponseIdProvider().takeIf {
            conversation.engine.requestProtocol == AiRequestProtocol.RESPONSES_COMPATIBLE &&
                it.isNotBlank()
        }
        if (previousResponseId != null) {
            callback.onUpdateAnswerMessage(previousResponseId)
        }

        callback.onShowWaitingLLM(
            iteration,
            buildExecutionSteps(
                stepDescriptors = stepDescriptors,
                statuses = stepStatuses.mapValues { (_, status) ->
                    if (status == ExecutionStepStatus.RUNNING || status == ExecutionStepStatus.WAITING_USER) {
                        ExecutionStepStatus.DONE
                    } else {
                        status
                    }
                },
                stepResults = stepResults,
                finalStepStatus = ExecutionStepStatus.RUNNING,
            ),
        )

        // 流中断重试基准: 本回合开始时的 UI 内容快照, 重试前回滚避免内容重复叠加
        val answerSnapshot = answerProvider()
        val reasoningSnapshot = reasoningContentProvider()

        var attempt = 0
        val planAnchor = taskPlanStore.formatAnchor(conversation.id)
        val outgoingMessages = attachPlanAnchor(
            messages = if (previousResponseId != null) toolResultMessages else contextMessages,
            planAnchor = planAnchor,
        )
        while (true) {
            val followUpRequest = LlmTurnRequest(
                stream = conversation.engine.stream,
                model = conversation.engine.model.name,
                messages = outgoingMessages,
                tools = activeTools,
                builtinTools = buildSet {
                    if (enableWebSearch) add(LlmBuiltinTool.WEB_SEARCH)
                },
                reasoningEnabled = enableReasoning && conversation.engine.model.canReasoning,
                previousResponseId = previousResponseId,
            )
            agentLoopInterceptors.forEachInterceptor { it.beforeLlmTurn(turnContext) }
            val followUpFlow = remoteRequestProvider.fetchWithDirectRequest(
                conversation,
                followUpRequest,
            )
            // 拦截链:tap 流事件捕获 usage(不改变事件本身),流正常结束后统一 afterLlmTurn.
            // 流中途异常时 afterLlmTurn 不触发,由 execute() 的异常出口走 onLoopError.
            var turnUsage: Usage? = null
            var streamAborted = false
            var turnErrored = false
            var lastStreamAbortDetail = ""
            streamCollector.collectStream(
                followUpFlow.onEach { event ->
                    when (event) {
                        is LlmStreamEvent.UsageUpdated -> turnUsage = event.usage
                        is LlmStreamEvent.StreamAborted -> {
                            streamAborted = true
                            lastStreamAbortDetail = event.detail
                        }
                        is LlmStreamEvent.Error -> turnErrored = true
                        else -> Unit
                    }
                },
                questionMessages,
                watchdogReason,
            )
            if (turnErrored) {
                return false
            }
            if (!streamAborted) {
                agentLoopInterceptors.forEachInterceptor { it.afterLlmTurn(turnContext, turnUsage) }
                break
            }

            attempt++
            if (attempt > MAX_STREAM_ABORT_RETRIES) {
                "llm turn stream aborted, retries exhausted (attempt=$attempt)"
                    .makeLog("AgentLoopRunner")
                throw LlmStreamAbortedException(
                    "LLM stream aborted after $attempt attempts",
                    detail = lastStreamAbortDetail,
                )
            }
            "llm turn stream aborted, retrying (attempt=$attempt/$MAX_STREAM_ABORT_RETRIES)"
                .makeLog("AgentLoopRunner")
            // 重试前清理: 残留的 tool_call 碎片直接丢弃(参数可能已被截断, 不能执行);
            // 已流式渲染的内容连同流式缓冲区一起回滚到回合开始快照, 否则重试输出会与
            // 作废文本叠加成重复段落。
            agentLoopExecutor.resetAccumulator(session)
            callback.onRestoreStreamContent(answerSnapshot, reasoningSnapshot)
            callback.onResetStreamWatchdog()
            delay(STREAM_ABORT_RETRY_DELAY_MS)
        }

        return agentLoopExecutor.hasAccumulatedToolCalls(session)
    }

    private fun appendToolResultsToContext(
        contextMessages: MutableList<LlmMessage>,
        completedToolCalls: List<ToolCall>,
        results: List<Pair<ToolCall, AgentToolResult>>,
        answerProvider: () -> String,
        reasoningContentProvider: () -> String,
        previousAnswer: String,
        previousReasoning: String,
        contextWindowTokens: Int,
    ): List<LlmMessage> {
        val appended = mutableListOf<LlmMessage>()
        // P0 #1+#13: 仅取本回合 LLM 新增的 answer / reasoning delta 作为 assistant 消息 content,
        // 避免回合 N≥2 的 assistant 消息把前序所有回合文本当作"自己一次说出的内容"重复塞回 context.
        val llmTextContent = answerProvider().deltaFrom(previousAnswer)
        val llmReasoningContent = reasoningContentProvider().deltaFrom(previousReasoning)
        val assistantMsg = LlmMessage.createAssistantToolCallMessage(
            toolCalls = completedToolCalls,
            content = llmTextContent,
            reasoningContent = llmReasoningContent,
        )
        contextMessages.add(assistantMsg)
        appended.add(assistantMsg)
        results.forEach { (toolCall, result) ->
            // 工具自身上限 + 当前模型上下文窗口双重收紧：云端长上下文可用到工具声明值，
            // 端侧 4K 模型则回落到 4K 字符，避免一个工具结果吃穿整个窗口。
            val truncatedResult = ToolResultTruncator.truncate(
                result,
                maxChars = effectiveToolResultMaxChars(
                    toolName = toolCall.function.name,
                    contextWindowTokens = contextWindowTokens,
                )
            )
            val imageUrls = extractImageUrls(truncatedResult.multiModalAttachments)
            val toolResultMsg = LlmMessage.createToolResultMessage(
                toolCallId = toolCall.id,
                toolName = toolCall.function.name,
                content = truncatedResult.content,
                imageUrls = imageUrls,
            )
            contextMessages.add(toolResultMsg)
            appended.add(toolResultMsg)
        }
        return appended
    }

    /**
     * 计算 current 相对 previous 的增量, 仅当 previous 是 current 的前缀时返回增量,
     * 否则返回 null (保守策略: 不发送可能错误的整段文本).
     *
     * - previous 为空 → 返回 current (去掉首尾空白后)
     * - current.length ≤ previous.length → 返回 null (内容被截短, 不当作增量)
     * - current 不以 previous 起头 → 返回 null (不变量被破坏, 可能是 _answerMessageEntity 被外部重置)
     */
    private fun String.deltaFrom(previous: String): String? {
        if (previous.isEmpty()) return takeIf { it.isNotBlank() }
        if (length <= previous.length) return null
        if (!startsWith(previous)) return null
        return substring(previous.length).takeIf { it.isNotBlank() }
    }

    /**
     * 从工具返回的多模态附件中提取可发送给 LLM 的 URL 列表。
     *
     * 优先级:
     * 1. 远程 url(已上传) —— 优先使用
     * 2. localContent (Base64 data URI) —— 降级使用,适用于截图类工具
     * 3. 都为空 → 跳过该附件
     *
     * 数量上限: 最多 3 张,避免单次 tool result 体积过大撑爆上下文窗口。
     */
    private fun extractImageUrls(attachments: List<AttachedMedia>): List<String> {
        if (attachments.isEmpty()) return emptyList()
        return attachments
            .asSequence()
            .mapNotNull { media ->
                when {
                    !media.url.isNullOrBlank() -> media.url
                    !media.localContent.isNullOrBlank() -> {
                        val mime = media.mimeType.takeIf { it.isNotBlank() } ?: "image/jpeg"
                        "data:$mime;base64,${media.localContent}"
                    }
                    else -> null
                }
            }
            .take(3)
            .toList()
    }

    private suspend fun finalizeExecutionLoop(
        session: AgentLoopSessionState,
        executionContext: ExecutionContext,
        allToolCallResults: List<Pair<ToolCall, AgentToolResult>>,
        conversationId: String,
    ): RunResult {
        val chainJson = persistToolCallChain(allToolCallResults, conversationId)

        if (agentLoopExecutor.isMaxIterationsReached(session)) {
            return RunResult(
                toolCallsChainJson = chainJson,
                maxIterationsReached = true,
                pausedContext = PausedContext(
                    effectiveConversation = executionContext.effectiveConversation,
                    originalQuestionMessages = executionContext.originalQuestionMessages,
                    enableWebSearch = executionContext.enableWebSearch,
                    tools = executionContext.activeTools,
                    chatMode = executionContext.chatMode,
                ),
            )
        }

        try {
            agentLoopExecutor.taskManager.deleteByConversation(conversationId)
        } catch (_: Exception) {}
        taskPlanStore.clear(conversationId)

        return RunResult(
            toolCallsChainJson = chainJson,
            maxIterationsReached = false,
        )
    }

    /**
     * Attaches the active multi-step plan ephemerally to the last tool result message
     * (recency position) so all providers (OpenAI / Responses / Anthropic / Local) preserve it
     * without role violations or history duplication.
     */
    private fun attachPlanAnchor(
        messages: List<LlmMessage>,
        planAnchor: String?,
    ): List<LlmMessage> {
        if (planAnchor.isNullOrBlank() || messages.isEmpty()) return messages
        val lastToolIdx = messages.indexOfLast { it.role == "tool" }
        if (lastToolIdx < 0) return messages
        val target = messages[lastToolIdx]

        val updatedParts = target.parts.toMutableList()
        val lastTextIdx = updatedParts.indexOfLast { it is LlmContentPart.Text }
        if (lastTextIdx >= 0) {
            val existing = (updatedParts[lastTextIdx] as LlmContentPart.Text).text
            updatedParts[lastTextIdx] = LlmContentPart.Text("$existing\n\n$planAnchor")
        } else {
            updatedParts.add(LlmContentPart.Text(planAnchor))
        }
        return messages.toMutableList().apply {
            set(lastToolIdx, target.copy(parts = updatedParts))
        }
    }

    private suspend fun persistToolCallChain(
        allToolCallResults: List<Pair<ToolCall, AgentToolResult>>,
        conversationId: String,
    ): String {
        val currentRecords = buildToolCallRecords(allToolCallResults)
        val dbRecords = runCatching {
            agentLoopExecutor.taskManager.toToolCallRecords(conversationId)
        }.getOrElse { emptyList() }
        val mergedRecords = ToolCallRecord.merge(
            existing = dbRecords,
            incoming = currentRecords,
        )
        if (mergedRecords.isEmpty()) return ""
        return AppJson.encodeToString(enrichToolCallRecords(mergedRecords))
    }

    private fun buildToolCallRecords(results: List<Pair<ToolCall, AgentToolResult>>): List<ToolCallRecord> {
        return results.map { (call, result) ->
            ToolCallRecord(
                id = call.id,
                name = call.function.name,
                arguments = call.function.arguments,
                result = result.content,
                isError = result.isError,
                displayTitle = ToolExecutionTextResolver.resolveTitle(call.function.name),
            )
        }
    }

    private fun enrichToolCallRecords(records: List<ToolCallRecord>): List<ToolCallRecord> {
        return records.map { record ->
            if (!record.displayTitle.isNullOrBlank() || !record.displaySummary.isNullOrBlank()) {
                record
            } else {
                record.copy(
                    displayTitle = ToolExecutionTextResolver.resolveTitle(record.name),
                )
            }
        }
    }

    private fun buildExecutionSteps(
        stepDescriptors: List<ToolStepDescriptor>,
        statuses: Map<String, ExecutionStepStatus>,
        stepResults: Map<String, String>,
        finalStepStatus: ExecutionStepStatus,
    ): List<com.shifenmiao.ai.execution.model.ExecutionStepUiModel> {
        return buildList {
            add(
                com.shifenmiao.ai.execution.model.ExecutionStepUiModel(
                    id = "prepare_execution",
                    title = applicationContext.getString(R.string.ai_execution_step_prepare),
                    status = ExecutionStepStatus.DONE,
                    isSystemStep = true,
                )
            )
            val lastPlanIdx = stepDescriptors.indexOfLast { it.toolName == UpdateTaskPlanTool.TOOL_NAME }
            stepDescriptors.forEachIndexed { idx, descriptor ->
                if (descriptor.toolName == UpdateTaskPlanTool.TOOL_NAME && idx != lastPlanIdx) {
                    return@forEachIndexed
                }
                val result = stepResults[descriptor.id]
                add(
                    com.shifenmiao.ai.execution.model.ExecutionStepUiModel(
                        id = descriptor.id,
                        title = descriptor.title,
                        subtitle = descriptor.summary,
                        status = statuses[descriptor.id] ?: ExecutionStepStatus.PENDING,
                        debugInfo = descriptor.debugInfo,
                        arguments = descriptor.arguments,
                        result = result?.takeIf { it.isNotBlank() },
                    )
                )
            }
            add(
                com.shifenmiao.ai.execution.model.ExecutionStepUiModel(
                    id = "final_response",
                    title = applicationContext.getString(R.string.ai_execution_step_generate_response),
                    subtitle = applicationContext.getString(R.string.ai_execution_waiting_response_summary),
                    status = finalStepStatus,
                    isSystemStep = true,
                )
            )
        }
    }

    private fun logToolTrace(message: String) {
        if (BuildConfig.DEBUG) {
            message.makeLog("AgentToolTrace")
        }
    }

    // ---- internal data classes ----

    private data class ExecutionContext(
        val effectiveConversation: Conversation,
        val originalQuestionMessages: List<MessageEntity>,
        val enableWebSearch: Boolean,
        val initialTools: List<ToolDefinition>?,
        var activeTools: List<ToolDefinition>?,
        val chatMode: AIChatMode,
        val contextMessages: MutableList<LlmMessage>,
    )

    private data class IterationResult(
        val iteration: Int,
        val activeTools: List<ToolDefinition>?,
        val toolResultMessages: List<LlmMessage>,
        val stepDescriptors: List<ToolStepDescriptor>,
        val stepStatuses: Map<String, ExecutionStepStatus>,
    )

    data class ToolStepDescriptor(
        val id: String,
        val toolName: String,
        val title: String,
        val summary: String?,
        val arguments: String?,
        val debugInfo: String?,
    )

    private companion object {
        /** 流中断(未收到结束标记连接即关闭)时单轮 LLM 请求的最大重试次数 */
        const val MAX_STREAM_ABORT_RETRIES = 2

        /** 流中断重试间隔(远小于看门狗 60s 空闲超时) */
        const val STREAM_ABORT_RETRY_DELAY_MS = 2_000L
    }
}

/**
 * LLM 流多次异常中断(未收到协议结束标记连接即关闭)后放弃重试。
 * 由 executeStreamingChat 的 catch 统一映射为"连接中断"错误 UI。
 */
class LlmStreamAbortedException(message: String, val detail: String = "") : java.io.IOException(message)
