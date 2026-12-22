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

import com.shifenmiao.ai.model.MessageUiModel
import com.shifenmiao.common.manager.AIEngineCatalogManager
import com.shifenmiao.database.ai.entity.MessageEntity
import com.shifenmiao.model.ai.MessageUIState
import com.shifenmiao.storage.AppSharedStorage
import com.t8rin.logger.makeLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * 流式内容处理器 —— 负责流式内容累积、平滑吐字节奏、看门狗和消息 UI 模型管理。
 *
 * 从 [AIChatComponent] 中抽离，职责边界：
 * 1. 流式文本缓冲（answer / reasoning）+ O(n) 追加
 * 2. 网络读流与 UI 展示解耦的平滑打字机节拍器（Typewriter Pacer）
 * 3. Markdown 源码 → MessageUiModel 列表构建与缓存
 * 4. SSE 看门狗（空闲超时检测 + 兜底取消）
 * 5. Placeholder 消息更新
 *
 * 线程安全：
 * - [answerBuffer] / [reasoningBuffer] 与已展示游标均受 [bufferLock] 保护，
 *   SSE 收集协程可全速写入，吐字协程按帧独立推进展示前缀，互不阻塞。
 * - [cachedMessageUiModels] 与 [doRenderMessage] 受 [renderLock] 保护。
 * - 看门狗协程与流式协程通过 [lastChunkAt] / [streamSawEnd] 的 @Volatile 保证可见性。
 */
class StreamContentProcessor(
    private val sharedState: ChatSharedState,
    private val aiEngineCatalogManager: AIEngineCatalogManager,
    private val onStreamIdleTimeout: () -> Unit,
) {
    companion object {
        /** 普通非流式强制刷新的最小节流间隔 */
        const val RENDER_THROTTLE_MS = 48L

        /** 平滑打字机默认帧间隔（短文约 28fps，中长文自动降频至 ~15/10fps 以降低列表重建与 GC 压力） */
        private const val TYPEWRITER_FRAME_INTERVAL_MS = 36L
        private const val TYPEWRITER_MEDIUM_LENGTH = 2_000
        private const val TYPEWRITER_LONG_LENGTH = 6_000
        private const val TYPEWRITER_MEDIUM_FRAME_INTERVAL_MS = 64L
        private const val TYPEWRITER_LONG_FRAME_INTERVAL_MS = 96L

        /**
         * 网络流已结束（Completed）但仍有缓冲积压（如国内输出审核整包返回或快模型粘包）时的
         * 最大平滑收尾时长上限，既保留自然打字感又避免超长回答让用户干等。
         */
        private const val TYPEWRITER_MAX_DRAIN_MS = 2_400L

        /** SSE 空闲超时阈值 */
        const val STREAM_IDLE_TIMEOUT_MS = 60_000L

        /** 看门狗轮询间隔 */
        const val WATCHDOG_INTERVAL_MS = 5_000L

        /** 活跃聊天消息上限 */
        const val ACTIVE_CHAT_MESSAGE_LIMIT = 50
    }

    // ── 流式内容缓冲（完整已收内容 vs 当前已展示前缀）────────────
    private val bufferLock = Any()
    private val renderLock = Any()
    private val answerBuffer = StringBuilder()
    private val reasoningBuffer = StringBuilder()
    private var displayedAnswerLength: Int = 0
    private var displayedReasoningLength: Int = 0
    private var hasPendingAnswerUpdate = false
    private var hasPendingReasoningUpdate = false

    // ── 平滑吐字器状态 ────────────────────────────────────────
    private val typewriterSignal = Channel<Unit>(Channel.CONFLATED)
    private var typewriterJob: Job? = null

    @Volatile
    private var typewriterDraining: Boolean = false

    @Volatile
    private var typewriterDrainDeadlineMs: Long = 0L

    // ── 渲染状态 ──────────────────────────────────────────────
    @Volatile
    private var lastRenderTime = 0L

    @Volatile
    private var lastPlaceholderUpdateTime = 0L

    /** UI 模型列表状态流 */
    private val _messageUiModels = MutableStateFlow<List<MessageUiModel>>(emptyList())
    val messageUiModels: MutableStateFlow<List<MessageUiModel>> = _messageUiModels

    /** 缓存已构建的消息 UI 模型，key 为 completionId_role_uId_expanded_hash */
    private val cachedMessageUiModels = mutableMapOf<String, List<MessageUiModel>>()

    // ── 看门狗状态 ────────────────────────────────────────────
    @Volatile
    private var lastChunkAt: Long = 0L

    @Volatile
    private var streamChunkCount: Int = 0

    @Volatile
    var streamSawEnd: Boolean = false
        private set

    private var watchdogJob: Job? = null

    // ── 时间追踪 ──────────────────────────────────────────────
    @Volatile
    var startQuestionTime: Long = 0L

    @Volatile
    var reasoningTime: Long = 0L

    // ── 内容追加方法 ──────────────────────────────────────────

    /** 追加 LLM 生成的回答内容（干净内容，会被持久化） */
    fun updateAnswerContentOptimized(incrementContent: String) {
        if (incrementContent.isEmpty()) return
        synchronized(bufferLock) {
            answerBuffer.append(incrementContent)
            hasPendingAnswerUpdate = true
        }
    }

    /** 追加推理内容 */
    fun updateReasoningContentOptimized(incrementContent: String) {
        if (incrementContent.isEmpty()) return
        synchronized(bufferLock) {
            val cleaned = normalizeReasoningIncrementLocked(incrementContent)
            if (cleaned.isEmpty()) return
            reasoningBuffer.append(cleaned)
            hasPendingReasoningUpdate = true
        }
    }

    /** 检查流式缓冲区中是否已收到任意可见正文或思考内容（含尚未吐字完的积压）。 */
    fun hasAnyStreamContent(): Boolean = synchronized(bufferLock) {
        answerBuffer.isNotBlank() || reasoningBuffer.isNotBlank()
    }

    /**
     * 立即停止吐字器，并将缓冲区中的全部已收内容一次性发布到 live 实体。
     * 用于流结束落库、工具调用切换、中断持久化或错误收尾。
     */
    fun flushBufferedContent() {
        stopTypewriter()
        val (answer, reasoning, shouldUpdateAnswer, shouldUpdateReasoning) = synchronized(bufferLock) {
            val updateAnswer = hasPendingAnswerUpdate || displayedAnswerLength < answerBuffer.length
            val updateReasoning = hasPendingReasoningUpdate || displayedReasoningLength < reasoningBuffer.length
            displayedAnswerLength = answerBuffer.length
            displayedReasoningLength = reasoningBuffer.length
            hasPendingAnswerUpdate = false
            hasPendingReasoningUpdate = false
            FlushPayload(
                answer = if (updateAnswer) answerBuffer.toString() else "",
                reasoning = if (updateReasoning) reasoningBuffer.toString() else "",
                updateAnswer = updateAnswer,
                updateReasoning = updateReasoning,
            )
        }
        if (!shouldUpdateAnswer && !shouldUpdateReasoning) return
        sharedState.updateAnswerMessage { current ->
            current.copy(
                answer = if (shouldUpdateAnswer) answer else current.answer,
                reasoningContent = if (shouldUpdateReasoning) reasoning else current.reasoningContent,
            )
        }
    }

    /** 仅将当前吐字器已推进到的展示前缀同步到 live 实体（不提前透出积压尾部）。 */
    private fun flushDisplayedContentIfStreaming() {
        if (sharedState.answerMessageEntity.value.uId != MessageUIState.STREAMING.value) return
        val payload = synchronized(bufferLock) {
            val hasAnswer = answerBuffer.isNotEmpty()
            val hasReasoning = reasoningBuffer.isNotEmpty()
            if (!hasAnswer && !hasReasoning) return
            FlushPayload(
                answer = if (hasAnswer) answerBuffer.substring(0, displayedAnswerLength) else "",
                reasoning = if (hasReasoning) reasoningBuffer.substring(0, displayedReasoningLength) else "",
                updateAnswer = hasAnswer,
                updateReasoning = hasReasoning,
            )
        }
        sharedState.updateAnswerMessage { current ->
            if (current.uId != MessageUIState.STREAMING.value) {
                current
            } else {
                current.copy(
                    answer = if (payload.updateAnswer) payload.answer else current.answer,
                    reasoningContent = if (payload.updateReasoning) payload.reasoning else current.reasoningContent,
                )
            }
        }
    }

    /**
     * 流中断重试前，把流式内容整体回滚到本回合开始时的快照。
     *
     * 为什么必须连缓冲区一起回滚：增量只写 [answerBuffer]/[reasoningBuffer]，
     * UI 实体是吐字器与 [flushBufferedContent] 的产物。只改实体不回滚缓冲区时，
     * 重试流的第一个增量就会把已作废的文本整段冲回 UI（画面表现为"内容先回退、
     * 随后又跳回旧长度"），且最终回答里会混入失败尝试的重复段落。
     * 缓冲区回滚后，重试输出恰好接在快照之后，实体长度与缓冲区恒等。
     */
    fun restoreStreamSnapshot(answerSnapshot: String, reasoningSnapshot: String) {
        stopTypewriter()
        synchronized(bufferLock) {
            answerBuffer.setLength(0)
            answerBuffer.append(answerSnapshot)
            reasoningBuffer.setLength(0)
            reasoningBuffer.append(reasoningSnapshot)
            displayedAnswerLength = answerSnapshot.length
            displayedReasoningLength = reasoningSnapshot.length
            hasPendingAnswerUpdate = true
            hasPendingReasoningUpdate = true
        }
        flushBufferedContent()
        updatePlaceHolderMessage(forceUpdate = true)
    }

    fun currentStreamContentLength(): Int = synchronized(bufferLock) {
        answerBuffer.length + reasoningBuffer.length
    }

    fun currentStreamContentSnapshot(): Pair<String, String> = synchronized(bufferLock) {
        answerBuffer.toString() to reasoningBuffer.toString()
    }

    /**
     * 归一化 reasoning 增量，避免多轮 Agent Loop 拼接后产生连续空行。
     * 调用方需持有 [bufferLock]。
     */
    private fun normalizeReasoningIncrementLocked(increment: String): String {
        if (increment.isEmpty()) return ""
        val lf = increment.replace("\r\n", "\n")
        if (reasoningBuffer.isEmpty()) {
            return lf.trimStart { it == '\n' || it == '\r' }
        }
        val boundaryPrefix = reasoningBuffer.takeLast(2).toString()
        val combined = boundaryPrefix + lf
        val collapsed = combined.replace(Regex("""\n{3,}"""), "\n\n")
        return collapsed.removePrefix(boundaryPrefix)
    }

    /**
     * 获取当前已展示 reasoning 的最后一段内容（用于折叠态 preview）。
     * 仅向前回扫至多 [maxLength] + 32 字符，O(1) 且与当前吐字进度一致。
     */
    fun currentReasoningTail(maxLength: Int = 120): String = synchronized(bufferLock) {
        val end = displayedReasoningLength.coerceIn(0, reasoningBuffer.length)
        if (end <= 0) return@synchronized ""
        val scanStart = (end - maxLength - 32).coerceAtLeast(0)
        var lineStart = scanStart
        for (i in end - 1 downTo scanStart) {
            if (reasoningBuffer[i] == '\n') {
                lineStart = i + 1
                break
            }
        }
        if (lineStart >= end) return@synchronized ""
        reasoningBuffer.substring(lineStart, end).trim().take(maxLength)
    }

    /** 原子更新推理时间和消息 uid 状态（仅在 LOADING/STREAMING 态推进，防止迟到 delta 覆盖终态） */
    fun updateReasoningTimeAndUid() {
        val currentReasoningTime = reasoningTime
        sharedState.updateAnswerMessage(preserveUid = false) { current ->
            if (current.uId != MessageUIState.LOADING.value &&
                current.uId != MessageUIState.STREAMING.value
            ) {
                current
            } else if (current.reasoningTime == currentReasoningTime &&
                current.uId == MessageUIState.STREAMING.value
            ) {
                current
            } else {
                current.copy(reasoningTime = currentReasoningTime)
                    .also { it.uId = MessageUIState.STREAMING.value }
            }
        }
        sharedState.updateQuestionMessage(preserveUid = false) { current ->
            if (current.uId != MessageUIState.LOADING.value) {
                current
            } else {
                current.copy().also { it.uId = MessageUIState.STREAMING.value }
            }
        }
    }

    // ── 增量追加与平滑吐字 ─────────────────────────────────────

    /**
     * 追加一段 SSE 增量内容到缓冲区，并唤醒后台平滑吐字协程按帧推进展示。
     *
     * 设计说明：
     * - SSE 网络读取与收集协程保持零阻塞全速消费，避免 socket 反压与终态延迟；
     * - 展示节奏交由 [typewriterJob] 按帧推进：实时流逐字跟进，国内输出审核整包返回或
     *   快模型粘包积压时自适应加速平滑吐出，彻底消除 Release 包“整段瞬间弹出”的现象。
     */
    fun appendDeltaAndRender(
        content: String,
        update: (String) -> Unit
    ) {
        if (content.isEmpty()) return
        update(content)
        ensureTypewriterRunning()
        typewriterSignal.trySend(Unit)
    }

    /**
     * 在网络流正常结束（Completed）后等待吐字器平滑打完剩余积压。
     *
     * - 无积压时立即返回；
     * - 有积压时启用截止时间预算（[TYPEWRITER_MAX_DRAIN_MS]），保证自然打完且不拖沓；
     * - 可响应协程取消（用户点停止 / 切会话 / 返回），取消时立即停止吐字协程。
     */
    suspend fun drainTypewriter() {
        val job = synchronized(bufferLock) {
            val hasBacklog = displayedAnswerLength < answerBuffer.length ||
                displayedReasoningLength < reasoningBuffer.length
            if (!hasBacklog) {
                val current = typewriterJob
                typewriterDraining = false
                typewriterDrainDeadlineMs = 0L
                typewriterJob = null
                current?.cancel()
                return
            }
            typewriterDrainDeadlineMs = System.currentTimeMillis() + TYPEWRITER_MAX_DRAIN_MS
            typewriterDraining = true
            ensureTypewriterRunningLocked()
        }
        typewriterSignal.trySend(Unit)
        try {
            job.join()
        } finally {
            // 仅清理本次 drain 捕获到的 job，避免跨代际误杀新一轮刚启动的吐字协程
            stopTypewriterIfCurrent(job)
        }
    }

    /** 立即停止吐字协程并重置收尾状态（切会话、取消、出错、重试或销毁时调用）。 */
    fun stopTypewriter() {
        val jobToCancel = synchronized(bufferLock) {
            typewriterDraining = false
            typewriterDrainDeadlineMs = 0L
            val current = typewriterJob
            typewriterJob = null
            current
        }
        jobToCancel?.cancel()
    }

    private fun stopTypewriterIfCurrent(expectedJob: Job) {
        val jobToCancel = synchronized(bufferLock) {
            if (typewriterJob !== expectedJob) return
            typewriterDraining = false
            typewriterDrainDeadlineMs = 0L
            typewriterJob = null
            expectedJob
        }
        jobToCancel.cancel()
    }

    private fun ensureTypewriterRunning(): Job = synchronized(bufferLock) {
        ensureTypewriterRunningLocked()
    }

    private fun ensureTypewriterRunningLocked(): Job {
        val existing = typewriterJob
        if (existing != null && existing.isActive) {
            return existing
        }
        return sharedState.componentScope.launch(Dispatchers.Default) {
            runTypewriterLoop()
        }.also { launched ->
            typewriterJob = launched
        }
    }

    private suspend fun runTypewriterLoop() {
        while (currentCoroutineContext().isActive) {
            val frame = advanceDisplayedLengths()
            if (frame.changed) {
                publishDisplayedFrame(frame)
            }
            if (frame.remainingBacklog > 0) {
                delay(computeFrameIntervalMs(frame.totalDisplayedLength))
                continue
            }
            if (typewriterDraining) {
                break
            }
            typewriterSignal.receiveCatching().getOrNull() ?: break
        }
    }

    private fun advanceDisplayedLengths(): TypewriterFrame {
        val reasoningExpanded = AppSharedStorage.isExpandedReasoningChat.value
        return synchronized(bufferLock) {
            val totalReasoning = reasoningBuffer.length
            val totalAnswer = answerBuffer.length
            val prevReasoning = displayedReasoningLength
            val prevAnswer = displayedAnswerLength

            // 思考卡片折叠且正文已到达时，直接同步思考区完整内容，把逐字节奏留给可见正文
            if (!reasoningExpanded && totalAnswer > 0 && displayedReasoningLength < totalReasoning) {
                displayedReasoningLength = totalReasoning
            }

            val reasoningBacklog = (totalReasoning - displayedReasoningLength).coerceAtLeast(0)
            val answerBacklog = (totalAnswer - displayedAnswerLength).coerceAtLeast(0)
            val totalBacklog = reasoningBacklog + answerBacklog

            if (totalBacklog > 0) {
                val displayedTotal = displayedReasoningLength + displayedAnswerLength
                val step = computeRevealStep(
                    backlog = totalBacklog,
                    draining = typewriterDraining,
                    displayedLength = displayedTotal,
                )
                if (reasoningBacklog > 0) {
                    displayedReasoningLength = advanceIndexSafely(
                        buffer = reasoningBuffer,
                        currentIndex = displayedReasoningLength,
                        step = step,
                    )
                } else {
                    displayedAnswerLength = advanceIndexSafely(
                        buffer = answerBuffer,
                        currentIndex = displayedAnswerLength,
                        step = step,
                    )
                }
            }

            val changed = displayedReasoningLength != prevReasoning || displayedAnswerLength != prevAnswer
            val remaining = (totalReasoning - displayedReasoningLength).coerceAtLeast(0) +
                (totalAnswer - displayedAnswerLength).coerceAtLeast(0)

            TypewriterFrame(
                changed = changed,
                answer = if (changed && totalAnswer > 0) {
                    answerBuffer.substring(0, displayedAnswerLength)
                } else "",
                reasoning = if (changed && totalReasoning > 0) {
                    reasoningBuffer.substring(0, displayedReasoningLength)
                } else "",
                hasAnswer = totalAnswer > 0,
                hasReasoning = totalReasoning > 0,
                remainingBacklog = remaining,
                totalDisplayedLength = displayedReasoningLength + displayedAnswerLength,
            )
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

        val remainingMs = (typewriterDrainDeadlineMs - System.currentTimeMillis()).coerceAtLeast(0L)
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

    private fun publishDisplayedFrame(frame: TypewriterFrame) {
        if (sharedState.answerMessageEntity.value.uId != MessageUIState.STREAMING.value) {
            return
        }
        sharedState.updateAnswerMessage { current ->
            if (current.uId != MessageUIState.STREAMING.value) {
                current
            } else {
                current.copy(
                    answer = if (frame.hasAnswer) frame.answer else current.answer,
                    reasoningContent = if (frame.hasReasoning) frame.reasoning else current.reasoningContent,
                )
            }
        }
        syncLiveMessagesIntoList()
        renderMessage(forceUpdate = true)
    }

    // ── 渲染方法 ──────────────────────────────────────────────

    /** 带节流的消息渲染 */
    fun renderMessage(forceUpdate: Boolean = false) {
        val currentTime = System.currentTimeMillis()
        if (!forceUpdate && currentTime - lastRenderTime < RENDER_THROTTLE_MS) {
            return
        }
        doRenderMessage()
    }

    private fun doRenderMessage() = synchronized(renderLock) {
        lastRenderTime = System.currentTimeMillis()
        val showExpandedReasoning = AppSharedStorage.isExpandedReasoningChat.value

        val liveQuestion = sharedState.questionMessageEntity.value
        val liveAnswer = sharedState.answerMessageEntity.value
        val messagesCopy = sharedState.getMessagesSnapshot()
            // 同一 DB 行在内存里可能滞留多份快照（cid 随 Agent 轮次漂移后按 cid 去重失效）,
            // 已落库的行优先按行主键归组; 未落库(id<=0)的占位仍按 cid+role。
            .groupBy {
                if (it.id > 0) RenderRowKey(it.id, it.role) else RenderCidKey(it.completionId, it.role)
            }
            .mapValues { (_, msgs) -> msgs.first() }
            .values
            // 本回合的 Q/A 一律用 live 实体覆盖同组快照: 列表里可能残留这行的旧拷贝
            // （例如刚 beginStreamDraft 时插入的空占位、或上一轮 uId 翻转前后的快照）。
            // 不覆盖时会出现气泡短暂变空/回退到上一轮正文，随后又被下一帧"追平"的闪烁。
            .map { message ->
                when {
                    message === liveAnswer || message === liveQuestion -> message
                    isSameRenderRow(message, liveAnswer) -> liveAnswer
                    isSameRenderRow(message, liveQuestion) -> liveQuestion
                    else -> message
                }
            }
            .sortedByDescending { it.createdAt }
            .toList()

        val hasReasoningBuffer = synchronized(bufferLock) { displayedReasoningLength > 0 }
        val newUiModels = messagesCopy.flatMap { message ->
            val isStreaming = message.uId == MessageUIState.STREAMING.value
            val cacheable = !isStreaming && message.uId > 0 && message.id > 0
            // uId 决定消息的渲染形态(NORMAL / ERROR / ...); 错误态必须与流式/正常态分开缓存,
            // 否则本轮流式期间生成的 RobotContent 会被错误消息复用, 错误卡片退化成一坨纯文本.
            // 流式消息不进缓存，直接跳过 cacheKey 与全量字符串 hashCode() 计算。
            val cacheKey = if (cacheable) {
                "${message.completionId}_${message.role}_${message.uId}_" +
                    "${if (showExpandedReasoning) 1 else 0}_${message.hashCode()}"
            } else {
                null
            }

            if (cacheKey != null && cachedMessageUiModels.containsKey(cacheKey)) {
                cachedMessageUiModels[cacheKey]!!
            } else {
                val uiModels = MessageUiModel.fromMessage(
                    message = message,
                    conversation = sharedState.conversation.value,
                    getAIModel = { modelName ->
                        aiEngineCatalogManager.getAiModelTitleByModel(modelName)
                    },
                    showExpandedReasoning = showExpandedReasoning
                )
                val finalUiModels = if (isStreaming && hasReasoningBuffer) {
                    // 用 O(1) 的 currentReasoningTail 直接覆盖 preview，
                    // 跳过 buildReasoningPreview 的正则/split/数组分配
                    val tail = currentReasoningTail()
                    uiModels.map { model ->
                        when (model) {
                            is MessageUiModel.RobotReasoningHeader -> model.copy(preview = tail)
                            is MessageUiModel.UserReasoningHeader -> model.copy(preview = tail)
                            else -> model
                        }
                    }
                } else {
                    uiModels
                }
                if (cacheKey != null) {
                    cachedMessageUiModels[cacheKey] = finalUiModels
                }
                finalUiModels
            }
        }

        _messageUiModels.value = newUiModels
    }

    /**
     * 更新 placeholder 消息（用于加载态、工具调用、完成/中断/错误等非吐字帧路径）。
     */
    fun updatePlaceHolderMessage(forceUpdate: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!forceUpdate && now - lastPlaceholderUpdateTime < RENDER_THROTTLE_MS) {
            return
        }
        lastPlaceholderUpdateTime = now
        flushDisplayedContentIfStreaming()
        syncLiveMessagesIntoList()
        renderMessage(forceUpdate = true)
    }

    private fun syncLiveMessagesIntoList() {
        val liveQuestion = sharedState.questionMessageEntity.value
        val liveAnswer = sharedState.answerMessageEntity.value
        val currentCompletionId = liveQuestion.completionId

        sharedState.mutateMessages { msgs ->
            msgs.removeIf {
                it.uId <= MessageUIState.STREAMING.value ||
                    it.id <= 0 ||
                    it.completionId == currentCompletionId ||
                    // 同一对 DB 行的旧快照按行主键驱逐：cid 会随 Agent 轮次
                    // (processResponseStarted) 漂移、uId 会随终态翻转，上面三个条件
                    // 都可能漏掉本回合的旧占位，导致同一问题/回答在列表里渲染两次。
                    (liveQuestion.id > 0 && it.id == liveQuestion.id) ||
                    (liveAnswer.id > 0 && it.id == liveAnswer.id)
            }
            msgs.addAll(
                0,
                listOf(
                    liveAnswer,
                    liveQuestion
                )
            )
        }
    }

    // ── 看门狗 ────────────────────────────────────────────────

    /** 记录收到 chunk 的时间戳（在 handleChatCompletion 开头调用） */
    fun recordChunkReceived() {
        lastChunkAt = System.currentTimeMillis()
        streamChunkCount++
    }

    /** 标记流结束 */
    fun markStreamSawEnd() {
        streamSawEnd = true
    }

    /** 启动 SSE 看门狗 */
    fun startStreamWatchdog(reason: String = "stream") {
        stopStreamWatchdog()
        lastChunkAt = System.currentTimeMillis()
        streamChunkCount = 0
        streamSawEnd = false
        watchdogJob = sharedState.componentScope.launch(sharedState.ioDispatcher) {
            while (isActive && sharedState.chatUIState.value.chatActive) {
                delay(WATCHDOG_INTERVAL_MS)
                val idle = System.currentTimeMillis() - lastChunkAt
                if (!sharedState.chatUIState.value.chatActive) break
                if (streamSawEnd) break
                if (idle > STREAM_IDLE_TIMEOUT_MS) {
                    "Stream idle timeout: idle=${idle}ms chunkCount=$streamChunkCount reason=$reason"
                        .makeLog("StreamContentProcessor")
                    sharedState.componentScope.launch {
                        onStreamIdleTimeout()
                    }
                    break
                }
            }
        }
    }

    /** 停止看门狗 */
    fun stopStreamWatchdog() {
        watchdogJob?.cancel()
        watchdogJob = null
    }

    fun resetStreamWatchdog() {
        lastChunkAt = System.currentTimeMillis()
    }

    // ── 重置/清理 ─────────────────────────────────────────────

    /** 重置所有缓冲区和缓存（新聊天轮次开始时调用） */
    fun resetBuffers() {
        stopTypewriter()
        synchronized(bufferLock) {
            answerBuffer.clear()
            reasoningBuffer.clear()
            displayedAnswerLength = 0
            displayedReasoningLength = 0
            hasPendingAnswerUpdate = false
            hasPendingReasoningUpdate = false
        }
    }

    /** 清理所有缓存和 UI 模型 */
    fun clearAll() {
        resetBuffers()
        synchronized(renderLock) {
            cachedMessageUiModels.clear()
        }
        _messageUiModels.value = emptyList()
        lastRenderTime = 0L
        lastPlaceholderUpdateTime = 0L
    }

    /** 清理消息缓存（消息列表变化时调用） */
    fun invalidateMessageCache() {
        synchronized(renderLock) {
            cachedMessageUiModels.clear()
        }
    }

    private data class FlushPayload(
        val answer: String,
        val reasoning: String,
        val updateAnswer: Boolean,
        val updateReasoning: Boolean,
    )

    private data class TypewriterFrame(
        val changed: Boolean,
        val answer: String,
        val reasoning: String,
        val hasAnswer: Boolean,
        val hasReasoning: Boolean,
        val remainingBacklog: Int,
        val totalDisplayedLength: Int,
    )
}

/**
 * 判断 [candidate] 是否就是 [live] 这条消息的某个快照。
 *
 * 已落库的行按行主键比对；尚未落库(id<=0)的占位按 completionId+role 比对——
 * 与 [doRenderMessage] 的归组键保持一致，避免把别的消息误判成本回合的行。
 */
private fun isSameRenderRow(candidate: MessageEntity, live: MessageEntity): Boolean {
    if (candidate.role != live.role) return false
    return if (live.id > 0) {
        candidate.id == live.id
    } else {
        candidate.id <= 0 && live.completionId.isNotBlank() &&
            candidate.completionId == live.completionId
    }
}

/** 渲染归组键：已落库的行按行主键，未落库的占位按 cid+role；类型化避免与 cid 字符串撞 key。 */
private data class RenderRowKey(val id: Int, val role: String)

private data class RenderCidKey(val cid: String, val role: String)
