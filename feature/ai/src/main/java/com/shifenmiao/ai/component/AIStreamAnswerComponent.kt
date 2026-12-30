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

import com.arkivanov.decompose.ComponentContext
import com.shifenmiao.ai.history.withHistorySnapshot
import com.shifenmiao.ai.history.withSummaryTitle
import com.shifenmiao.ai.mediator.MessageRemoteMediator
import com.shifenmiao.ai.service.ConversationTitleSummaryService
import com.shifenmiao.ai.usecase.MessageListUseCase
import com.shifenmiao.base.utils.ActionUtils
import com.shifenmiao.base.utils.StringUtils
import com.shifenmiao.common.ai.AIPromptExecutor
import com.shifenmiao.common.manager.AIEngineManager
import com.shifenmiao.common.utils.BaseUtils
import com.shifenmiao.core.R
import com.shifenmiao.interfaces.singleton.AppContext
import com.shifenmiao.database.AppDatabase
import com.shifenmiao.database.ai.entity.ConversationEntity
import com.shifenmiao.database.ai.entity.MessageEntity
import com.shifenmiao.model.ai.AIConversationEntryType
import com.shifenmiao.model.ai.AiEngine
import com.shifenmiao.model.ai.Conversation
import com.shifenmiao.model.ai.RoleType
import com.shifenmiao.model.ai.StreamAnswerCachePolicy
import com.shifenmiao.model.ai.event.MainClickEvent
import com.shifenmiao.model.ai.event.MainClickEventFrom
import com.shifenmiao.model.ai.event.MainShowType
import com.shifenmiao.model.ai.unified.LlmStreamEvent
import com.shifenmiao.model.event.AppEventBus
import com.shifenmiao.network.AiRequestUrlResolver
import com.shifenmiao.storage.AppSharedStorage
import com.shifenmiao.storage.TokenStorage
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.core.ui.review.ReviewPromptHost
import com.wanbaohe.core.ui.review.ReviewPromptTrigger
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.navigation.Screen
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Date
import java.util.UUID

/**
 * 轻量 AI 问答流式输出组件
 *
 * 职责：
 * 1. 接收 systemPrompt + question，自动发起 AI 请求
 * 2. 支持流式（SSE）和同步两种模式（useStreaming 参数控制）
 * 3. 流/同步结束后通过 MessageListUseCase 持久化对话记录（写入 ActivityLog）
 * 4. 每次进入 Screen 生成新 UUID 作为 conversationId，互不干扰
 * 5. 暴露 retry() 方便 UI 重试
 */
class AIStreamAnswerComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val screen: Screen.AIStreamAnswer,
    dispatchersHolder: DispatchersHolder,
    private val aiEngineManager: AIEngineManager,
    private val messageRemoteMediator: MessageRemoteMediator,
    private val aiPromptExecutor: AIPromptExecutor,
    private val conversationTitleSummaryService: ConversationTitleSummaryService,
    private val messageListUseCase: MessageListUseCase,
    private val appDatabase: AppDatabase,
) : BaseComponent(dispatchersHolder, componentContext) {

    // ── 每次进入页面生成新的 conversationId ───────────────────────────
    private val conversationId: String = UUID.randomUUID().toString()

    // ── 对外暴露的状态 ────────────────────────────────────────────────
    private val _accumulatedText = MutableStateFlow("")
    val accumulatedText: StateFlow<String> = _accumulatedText.asStateFlow()

    /** 深度思考（reasoning）累积内容 */
    private val _reasoningText = MutableStateFlow("")
    val reasoningText: StateFlow<String> = _reasoningText.asStateFlow()

    private val _status = MutableStateFlow(AIStreamAnswerStatus.LOADING)
    val status: StateFlow<AIStreamAnswerStatus> = _status.asStateFlow()

    private val _errorMessage = MutableStateFlow("")
    val errorMessage: StateFlow<String> = _errorMessage.asStateFlow()

    /** "引擎名 · 模型名" 用于底部说明 */
    private val _engineInfo = MutableStateFlow("")
    val engineInfo: StateFlow<String> = _engineInfo.asStateFlow()

    /** TopBar 展示标题 */
    val displayTitle: String
        get() = screen.label.ifEmpty { screen.question.take(24) }

    /** UI 判断是否需要打字机动画（同步模式需要动画，流式模式已实时累积无需动画） */
    val useStreaming: Boolean get() = screen.useStreaming

    private var answerJob: Job? = null

    init {
        startAnswer()
    }

    // ── 公开操作 ──────────────────────────────────────────────────────

    /** 重试 / 重新生成：强制绕过缓存重新请求；代理路由走标准登录+核验+积分门控 */
    fun retry() {
        val engine = aiEngineManager.getCurrentAiEngine()
        if (AiRequestUrlResolver.shouldUseProxyRequest(engine)) {
            val estimatedPoints = (
                BaseUtils.tokenToPoints(StringUtils.calculateTokens(screen.systemPrompt + screen.question)) * 3
            ).coerceAtLeast(1)
            ActionUtils.ensureLoginAndCheckPoints(
                source = "ai_stream_answer_retry",
                point = estimatedPoints,
                requireVerified = true,
                onPointsFailure = {
                    ActionUtils.showToast(R.string.no_points)
                    AppEventBus.emit(
                        MainClickEvent(
                            from = MainClickEventFrom.AI_START_CHAT,
                            type = MainShowType.BUY_COFFEE,
                        )
                    )
                },
                onSuccess = {
                    resetAndStart(skipCache = true)
                },
            )
            return
        }
        resetAndStart(skipCache = true)
    }

    private fun resetAndStart(skipCache: Boolean) {
        _accumulatedText.value = ""
        _reasoningText.value = ""
        _status.value = AIStreamAnswerStatus.LOADING
        _errorMessage.value = ""
        startAnswer(skipCache = skipCache)
    }

    fun cancelAnswer() {
        answerJob?.cancel()
        answerJob = null
    }

    // ── 内部逻辑 ─────────────────────────────────────────────────────

    private fun startAnswer(skipCache: Boolean = false) {
        answerJob?.cancel()
        answerJob = componentScope.launch(Dispatchers.IO) {
            val engine = aiEngineManager.getCurrentAiEngine()
            _engineInfo.value = buildEngineInfo(engine)
            if (!skipCache && tryLoadCachedAnswer(engine)) return@launch
            // 登录 + 积分预估闸门:本页由用户主动进入,不弹全局登录页,直接在页面内提示
            if (!canAffordAnswer(engine)) return@launch
            if (screen.useStreaming) {
                runStreamingAnswer(engine)
            } else {
                runSyncAnswer(engine)
            }
        }
    }

    /**
     * 登录/核验/积分预检:代理路由要求「已登录 + 已核验 + 积分够」,不满足则直接在页面内报错返回;
     * BYOK 直连与端侧引擎免费放行。命中缓存的回答不花 AI 费用,不在此校验。
     */
    private fun canAffordAnswer(engine: AiEngine): Boolean {
        if (!AiRequestUrlResolver.shouldUseProxyRequest(engine)) return true
        val message = when {
            !TokenStorage.isLogin() -> AppContext.getContext().getString(R.string.login_first)
            !TokenStorage.isVerified() -> AppContext.getContext().getString(R.string.verify_contact_ai_desc)
            !BaseUtils.canConsumePoints(screen.systemPrompt + screen.question) ->
                AppContext.getContext().getString(R.string.no_points)

            else -> return true
        }
        _status.value = AIStreamAnswerStatus.ERROR
        _errorMessage.value = message
        return false
    }

    /** 流式路径成功后的按量扣积分:仅代理路由;优先用 usage 的 totalTokens,缺失时按输入+输出文本估算 */
    private fun chargeAnswerPoints(engine: AiEngine, totalTokens: Int, answer: String) {
        if (!AiRequestUrlResolver.shouldUseProxyRequest(engine)) return
        val tokens = totalTokens.takeIf { it > 0 }
            ?: (StringUtils.calculateTokens(screen.systemPrompt + screen.question) +
                StringUtils.calculateTokens(answer))
        if (tokens <= 0) return
        runCatching {
            BaseUtils.consumePoints(
                degree = BaseUtils.tokenToPoints(tokens, engine.model.basePoints),
                desc = screen.label.ifBlank { engine.model.name },
                source = engine.model.name,
            )
        }
    }

    // ── 回答缓存 ──────────────────────────────────────────────────────

    /**
     * 按「问题 + systemPrompt + 引擎/模型」内容键查找已持久化的回答，
     * 命中则直接展示（含思考内容），不再发起网络请求。
     */
    private suspend fun tryLoadCachedAnswer(engine: AiEngine): Boolean {
        val since = when (screen.cachePolicy) {
            StreamAnswerCachePolicy.NONE -> return false
            StreamAnswerCachePolicy.PERMANENT -> 0L
            StreamAnswerCachePolicy.TODAY -> startOfTodayMillis()
        }
        val cached = appDatabase.messageDao().findLatestStreamAnswer(
            question = screen.question,
            systemPrompt = screen.systemPrompt,
            engine = engine.name,
            model = engine.model.name,
            since = since,
        ) ?: return false
        _accumulatedText.value = cached.answer
        _reasoningText.value = cached.reasoningContent
        _status.value = AIStreamAnswerStatus.SUCCESS
        return true
    }

    private fun startOfTodayMillis(): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    // ── 流式路径 ──────────────────────────────────────────────────────

    private suspend fun runStreamingAnswer(engine: AiEngine) = coroutineScope {
        val conversation = buildConversation(engine)
        val questionMessage = buildQuestionMessage(engine, conversation)

        // 注意：不要在一开始就切到 STREAMING。
        // 等首个正文/思考增量到达后再切换。
        var lastUsagePromptTokens = 0
        var lastUsageCompletionTokens = 0
        var lastUsageTotalTokens = 0

        // 网络读流与 UI 展示解耦的平滑打字机节拍器（对齐 StreamContentProcessor）：
        // SSE 收集协程零阻塞全速写入缓冲区，独立吐字协程按帧自适应推进展示前缀，
        // 避免代理输出审核整包返回或快模型粘包时"整段瞬间弹出"丢失打字机观感。
        val bufferLock = Any()
        val textBuffer = StringBuilder()
        val reasoningBuffer = StringBuilder()
        var displayedTextLength = 0
        var displayedReasoningLength = 0
        var draining = false
        var drainDeadlineMs = 0L
        val typewriterSignal = Channel<Unit>(Channel.CONFLATED)

        fun advanceDisplayedFrame(): TypewriterFrame {
            val reasoningExpanded = AppSharedStorage.isExpandedReasoningChat.value
            return synchronized(bufferLock) {
                val totalReasoning = reasoningBuffer.length
                val totalText = textBuffer.length
                val prevReasoning = displayedReasoningLength
                val prevText = displayedTextLength

                // 思考卡片折叠且正文已到达时，直接同步思考区全文，把打字机节奏留给可见正文
                if (!reasoningExpanded && totalText > 0 && displayedReasoningLength < totalReasoning) {
                    displayedReasoningLength = totalReasoning
                }

                val reasoningBacklog = (totalReasoning - displayedReasoningLength).coerceAtLeast(0)
                val textBacklog = (totalText - displayedTextLength).coerceAtLeast(0)
                val totalBacklog = reasoningBacklog + textBacklog

                if (totalBacklog > 0) {
                    val displayedTotal = displayedReasoningLength + displayedTextLength
                    val step = computeRevealStep(
                        backlog = totalBacklog,
                        draining = draining,
                        drainDeadlineMs = drainDeadlineMs,
                        displayedLength = displayedTotal,
                    )
                    if (reasoningBacklog > 0) {
                        displayedReasoningLength = advanceIndexSafely(
                            buffer = reasoningBuffer,
                            currentIndex = displayedReasoningLength,
                            step = step,
                        )
                    } else {
                        displayedTextLength = advanceIndexSafely(
                            buffer = textBuffer,
                            currentIndex = displayedTextLength,
                            step = step,
                        )
                    }
                }

                val reasoningChanged = displayedReasoningLength != prevReasoning
                val textChanged = displayedTextLength != prevText
                val remaining = (totalReasoning - displayedReasoningLength).coerceAtLeast(0) +
                    (totalText - displayedTextLength).coerceAtLeast(0)

                TypewriterFrame(
                    textChanged = textChanged,
                    reasoningChanged = reasoningChanged,
                    text = if (textChanged) textBuffer.substring(0, displayedTextLength) else "",
                    reasoning = if (reasoningChanged) reasoningBuffer.substring(0, displayedReasoningLength) else "",
                    remainingBacklog = remaining,
                    totalDisplayedLength = displayedReasoningLength + displayedTextLength,
                    isDraining = draining,
                )
            }
        }

        val typewriterJob = launch(Dispatchers.Default) {
            while (currentCoroutineContext().isActive) {
                val frame = advanceDisplayedFrame()
                if (frame.reasoningChanged) {
                    _reasoningText.value = frame.reasoning
                }
                if (frame.textChanged) {
                    _accumulatedText.value = frame.text
                }
                if (frame.remainingBacklog > 0) {
                    delay(computeFrameIntervalMs(frame.totalDisplayedLength))
                    continue
                }
                if (frame.isDraining) {
                    break
                }
                typewriterSignal.receiveCatching().getOrNull() ?: break
            }
        }

        try {
            messageRemoteMediator.fetchAndSaveMessages(
                conversation = conversation,
                questionMessageEntityList = listOf(questionMessage),
                enableWebSearch = false,
            ).collect { event ->
                when (event) {
                    is LlmStreamEvent.Error -> {
                        typewriterJob.cancel()
                        _status.value = AIStreamAnswerStatus.ERROR
                        _errorMessage.value = event.errorMessage.ifBlank {
                            AppContext.getContext().getString(R.string.ai_error_unknown)
                        }
                    }

                    is LlmStreamEvent.TextDelta -> {
                        if (event.text.isNotEmpty()) {
                            if (_status.value == AIStreamAnswerStatus.LOADING) {
                                _status.value = AIStreamAnswerStatus.STREAMING
                            }
                            synchronized(bufferLock) {
                                textBuffer.append(event.text)
                            }
                            typewriterSignal.trySend(Unit)
                        }
                    }

                    is LlmStreamEvent.ReasoningDelta -> {
                        if (event.text.isNotEmpty()) {
                            if (_status.value == AIStreamAnswerStatus.LOADING) {
                                _status.value = AIStreamAnswerStatus.STREAMING
                            }
                            synchronized(bufferLock) {
                                reasoningBuffer.append(event.text)
                            }
                            typewriterSignal.trySend(Unit)
                        }
                    }

                    is LlmStreamEvent.UsageUpdated -> {
                        lastUsagePromptTokens = event.usage.promptTokens
                        lastUsageCompletionTokens = event.usage.completionTokens
                        lastUsageTotalTokens = event.usage.totalTokens
                    }

                    is LlmStreamEvent.ResponseStarted,
                    is LlmStreamEvent.SearchResultsEvent,
                    is LlmStreamEvent.ToolCallDeltaEvent,
                    is LlmStreamEvent.Completed -> Unit

                    // 流异常中断(未收到结束标记连接即关闭): 按错误处理,
                    // 不把残缺内容当完整回答持久化/计费
                    is LlmStreamEvent.StreamAborted -> {
                        typewriterJob.cancel()
                        _status.value = AIStreamAnswerStatus.ERROR
                        _errorMessage.value = AppContext.getContext().getString(R.string.ai_chat_stream_interrupted)
                    }
                }
            }

            // Flow 正常结束，若未出错则平滑打完剩余积压后再落库并切换完成态
            if (_status.value == AIStreamAnswerStatus.STREAMING ||
                _status.value == AIStreamAnswerStatus.LOADING
            ) {
                val (answer, reasoning) = synchronized(bufferLock) {
                    draining = true
                    drainDeadlineMs = System.currentTimeMillis() + TYPEWRITER_MAX_DRAIN_MS
                    textBuffer.toString() to reasoningBuffer.toString()
                }
                typewriterSignal.trySend(Unit)

                if (answer.isNotEmpty()) {
                    typewriterJob.join()
                    // 兜底 flush，保证最终内容与完整缓冲区完全一致
                    _accumulatedText.value = answer
                    _reasoningText.value = reasoning
                    persistMessages(
                        conversation = conversation,
                        questionMessage = questionMessage,
                        answer = answer,
                        reasoningContent = reasoning,
                        promptTokens = lastUsagePromptTokens,
                        completionTokens = lastUsageCompletionTokens,
                        totalTokens = lastUsageTotalTokens,
                    )
                    _status.value = AIStreamAnswerStatus.SUCCESS
                    chargeAnswerPoints(engine, lastUsageTotalTokens, answer)
                } else {
                    typewriterJob.cancel()
                    _status.value = AIStreamAnswerStatus.ERROR
                    _errorMessage.value = AppContext.getContext().getString(R.string.ai_chat_empty_response_error)
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            _status.value = AIStreamAnswerStatus.ERROR
            _errorMessage.value = e.message ?: AppContext.getContext().getString(R.string.ai_chat_error_desc_network)
        } finally {
            typewriterJob.cancel()
            typewriterSignal.close()
        }
    }

    private fun computeFrameIntervalMs(displayedLength: Int): Long = when {
        displayedLength >= TYPEWRITER_LONG_LENGTH -> TYPEWRITER_LONG_FRAME_INTERVAL_MS
        displayedLength >= TYPEWRITER_MEDIUM_LENGTH -> TYPEWRITER_MEDIUM_FRAME_INTERVAL_MS
        else -> TYPEWRITER_FRAME_INTERVAL_MS
    }

    private fun computeRevealStep(
        backlog: Int,
        draining: Boolean,
        drainDeadlineMs: Long,
        displayedLength: Int,
    ): Int {
        if (backlog <= 0) return 0
        val baseStep = when {
            backlog <= 4 -> if (draining) 2 else 1
            backlog <= 12 -> 2
            backlog <= 24 -> 3
            backlog <= 48 -> 5
            backlog <= 96 -> 8
            backlog <= 200 -> 12
            else -> ((backlog + 29) / 30).coerceIn(14, 72)
        }
        if (!draining) return baseStep

        val remainingMs = (drainDeadlineMs - System.currentTimeMillis()).coerceAtLeast(0L)
        if (remainingMs <= 0L) return backlog
        val frameMs = computeFrameIntervalMs(displayedLength)
        val remainingFrames = (remainingMs / frameMs).coerceAtLeast(1L).toInt()
        val deadlineStep = (backlog + remainingFrames - 1) / remainingFrames
        return maxOf(baseStep, deadlineStep)
    }

    /** 推进索引并避免切开 UTF-16 代理对（emoji）或 CRLF 换行对。 */
    private fun advanceIndexSafely(buffer: StringBuilder, currentIndex: Int, step: Int): Int {
        val total = buffer.length
        var next = (currentIndex + step).coerceAtMost(total)
        if (next in 1 until total) {
            val lastChar = buffer[next - 1]
            if (Character.isHighSurrogate(lastChar) || (lastChar == '\r' && buffer[next] == '\n')) {
                next++
            }
        }
        return next.coerceAtMost(total)
    }

    private data class TypewriterFrame(
        val textChanged: Boolean,
        val reasoningChanged: Boolean,
        val text: String,
        val reasoning: String,
        val remainingBacklog: Int,
        val totalDisplayedLength: Int,
        val isDraining: Boolean,
    )

    // ── 同步路径 ──────────────────────────────────────────────────────

    private suspend fun runSyncAnswer(engine: AiEngine) {
        try {
            val result = aiPromptExecutor.execute(
                input = screen.question,
                systemPrompt = screen.systemPrompt,
            )
            if (result.isSuccess) {
                _accumulatedText.value = result.content
                val conversation = buildConversation(engine)
                val questionMessage = buildQuestionMessage(engine, conversation)
                persistMessages(
                    conversation = conversation,
                    questionMessage = questionMessage,
                    answer = result.content,
                    promptTokens = 0,
                    completionTokens = 0,
                    totalTokens = 0,
                )
                _status.value = AIStreamAnswerStatus.SUCCESS
            } else {
                _status.value = AIStreamAnswerStatus.ERROR
                _errorMessage.value = result.errorMessage ?: AppContext.getContext().getString(R.string.ai_error)
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            _status.value = AIStreamAnswerStatus.ERROR
            _errorMessage.value = e.message ?: AppContext.getContext().getString(R.string.ai_chat_error_desc_network)
        }
    }

    // ── 数据构建 ──────────────────────────────────────────────────────

    private fun buildConversation(engine: AiEngine): Conversation = Conversation(
        id = conversationId,
        entryType = AIConversationEntryType.STREAM_QA,
        engine = engine,
        title = "",
        appTitle = displayTitle,
        prompt = screen.systemPrompt,
    )

    private fun buildQuestionMessage(engine: AiEngine, conversation: Conversation): MessageEntity =
        MessageEntity(
            completionId = "${Date().time}${System.nanoTime()}",
            conversationId = conversationId,
            role = RoleType.USER.value,
            question = screen.question,
            answer = "",
            reasoningContent = "",
            engine = engine.name,
            model = engine.model.name,
            entryType = AIConversationEntryType.STREAM_QA,
            title = conversation.title,
            createdAt = Date(),
        )

    private suspend fun persistMessages(
        conversation: Conversation,
        questionMessage: MessageEntity,
        answer: String,
        reasoningContent: String = "",
        promptTokens: Int,
        completionTokens: Int,
        totalTokens: Int,
    ) {
        val snapshot = conversation.withHistorySnapshot(
            defaultTitle = applicationTitle(),
            userMessage = questionMessage.question,
            assistantMessage = answer,
            messageIncrement = 2,
            timestamp = System.currentTimeMillis()
        )
        val answerMessage = MessageEntity(
            completionId = questionMessage.completionId,
            conversationId = conversationId,
            role = RoleType.ASSISTANT.value,
            question = "",
            answer = answer,
            reasoningContent = reasoningContent,
            engine = questionMessage.engine,
            model = questionMessage.model,
            entryType = AIConversationEntryType.STREAM_QA,
            title = snapshot.title,
            createdAt = Date(questionMessage.createdAt.time + 1),
            promptTokens = promptTokens,
            completionTokens = completionTokens,
            totalTokens = totalTokens,
        )
        // insertQuestionAndAnswer 会同时写入 ActivityLog
        messageListUseCase.insertQuestionAndAnswer(
            questionMessage.copy(title = snapshot.title),
            answerMessage,
            snapshot
        )
        appDatabase.conversationDao().insertReplace(ConversationEntity.fromConversation(snapshot))
        requestConversationTitleSummary(
            conversation = snapshot,
            userMessage = questionMessage.question,
            assistantMessage = answer
        )
        // 一轮问答完整落库 = 成功时刻。轻量问答（含 google 渠道 BYOK 直连）此前漏报，
        // 这里与主聊天链路 MessagePersistenceWorker 走同一套评分门控（阈值/冷却/上限不变）
        ReviewPromptHost.notifySuccess(ReviewPromptTrigger.AI_ANSWER_SUCCESS)
    }

    private fun applicationTitle(): String = screen.label.ifEmpty {
        screen.question.take(24).ifBlank { "AI" }
    }

    private fun requestConversationTitleSummary(
        conversation: Conversation,
        userMessage: String,
        assistantMessage: String,
    ) {
        componentScope.launch(ioDispatcher) {
            val title = conversationTitleSummaryService.generateTitle(
                conversation = conversation,
                userMessage = userMessage,
                assistantMessage = assistantMessage
            ) ?: return@launch

            val updatedConversation = conversation.withSummaryTitle(title)
            appDatabase.conversationDao().updateTitle(
                conversationId = updatedConversation.id,
                title = updatedConversation.title,
                titleSource = updatedConversation.titleSource.name
            )
            appDatabase.messageDao().updateTitlesByConversationId(
                conversationId = updatedConversation.id,
                title = updatedConversation.title
            )
        }
    }

    private fun buildEngineInfo(engine: AiEngine): String =
        "${engine.title.ifBlank { engine.name }} · ${engine.model.name}"

    // ── Factory ───────────────────────────────────────────────────────

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            screen: Screen.AIStreamAnswer,
        ): AIStreamAnswerComponent
    }

    private companion object {
        /** 平滑打字机默认帧间隔（短文约 28fps，中长文自动降频降低 Markdown 重组与 GC 压力） */
        const val TYPEWRITER_FRAME_INTERVAL_MS = 36L
        const val TYPEWRITER_MEDIUM_LENGTH = 2_000
        const val TYPEWRITER_LONG_LENGTH = 6_000
        const val TYPEWRITER_MEDIUM_FRAME_INTERVAL_MS = 64L
        const val TYPEWRITER_LONG_FRAME_INTERVAL_MS = 96L

        /** 流结束后排空剩余积压的最大收尾时长上限 */
        const val TYPEWRITER_MAX_DRAIN_MS = 2_400L
    }
}

/** 页面状态 */
enum class AIStreamAnswerStatus {
    /** 等待首个 chunk / 同步请求进行中 */
    LOADING,

    /** 已在接收流式 chunk */
    STREAMING,

    /** 已完成（流结束 / 同步返回） */
    SUCCESS,

    /** 请求失败 */
    ERROR,
}
