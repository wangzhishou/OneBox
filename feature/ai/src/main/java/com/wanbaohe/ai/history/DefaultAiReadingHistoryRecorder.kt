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
 */

package com.wanbaohe.ai.history

import com.shifenmiao.ai.history.withHistorySnapshot
import com.shifenmiao.ai.history.withSummaryTitle
import com.shifenmiao.ai.service.ConversationTitleSummaryService
import com.shifenmiao.ai.usecase.MessageListUseCase
import com.shifenmiao.common.manager.AIEngineManager
import com.shifenmiao.database.AppDatabase
import com.shifenmiao.database.ai.entity.ConversationEntity
import com.shifenmiao.database.ai.entity.MessageEntity
import com.shifenmiao.model.ai.AIConversationEntryType
import com.shifenmiao.model.ai.Conversation
import com.shifenmiao.model.ai.RoleType
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.logger.makeLog
import com.wanbaohe.interfaces.ai.AiReadingHistoryRecord
import com.wanbaohe.interfaces.ai.AiReadingHistoryRecorder
import java.util.Date
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * [AiReadingHistoryRecorder] 默认实现：
 * 复用与 [com.shifenmiao.ai.component.AIStreamAnswerComponent] 一致的落库管道
 * （`STREAM_QA` 会话类型 + `ActivityLog` + 异步标题摘要），确保任意 AI 浮层解读都能
 * 自动纳入「AI 历史中心」统一检索、回看与管理。
 */
@Singleton
class DefaultAiReadingHistoryRecorder @Inject constructor(
    private val aiEngineManager: AIEngineManager,
    private val messageListUseCase: MessageListUseCase,
    private val appDatabase: AppDatabase,
    private val conversationTitleSummaryService: ConversationTitleSummaryService,
    private val dispatchersHolder: DispatchersHolder,
) : AiReadingHistoryRecorder {

    private val backgroundScope = CoroutineScope(SupervisorJob() + dispatchersHolder.ioDispatcher)

    override fun recordAsync(entry: AiReadingHistoryRecord) {
        backgroundScope.launch {
            record(entry)
        }
    }

    override suspend fun record(entry: AiReadingHistoryRecord): String? {
        val cleanAnswer = entry.answer.trim()
        if (cleanAnswer.isEmpty()) return null
        val conversationId = entry.conversationId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        val displayTitle = entry.title.trim().ifEmpty {
            entry.question.trim().take(24).ifEmpty { "AI" }
        }
        val cleanQuestion = entry.question.trim().ifEmpty { displayTitle }

        return try {
            withContext(dispatchersHolder.ioDispatcher) {
                val resolvedEngine = resolveEngine(entry.engineName, entry.modelName)
                val engineName = entry.engineName?.takeIf { it.isNotBlank() } ?: resolvedEngine.name
                val modelName = entry.modelName?.takeIf { it.isNotBlank() } ?: resolvedEngine.model.name

                val conversation = Conversation(
                    id = conversationId,
                    entryType = AIConversationEntryType.STREAM_QA,
                    engine = resolvedEngine,
                    title = "",
                    appTitle = displayTitle,
                    prompt = entry.systemPrompt,
                )
                val now = System.currentTimeMillis()
                // withHistorySnapshot 会把 STREAM_QA 的 appTitle 覆写为通用「流式问答」，这里显式还原模块徽标。
                val snapshot = conversation.withHistorySnapshot(
                    defaultTitle = displayTitle,
                    userMessage = cleanQuestion,
                    assistantMessage = cleanAnswer,
                    messageIncrement = 2,
                    timestamp = now,
                ).copy(appTitle = displayTitle)
                val completionId = "${now}${System.nanoTime()}"
                val questionMessage = MessageEntity(
                    completionId = completionId,
                    conversationId = conversationId,
                    role = RoleType.USER.value,
                    question = cleanQuestion,
                    answer = "",
                    reasoningContent = "",
                    engine = engineName,
                    model = modelName,
                    entryType = AIConversationEntryType.STREAM_QA,
                    title = snapshot.title,
                    createdAt = Date(now),
                )
                val answerMessage = MessageEntity(
                    completionId = completionId,
                    conversationId = conversationId,
                    role = RoleType.ASSISTANT.value,
                    question = "",
                    answer = cleanAnswer,
                    reasoningContent = entry.reasoningContent,
                    engine = engineName,
                    model = modelName,
                    entryType = AIConversationEntryType.STREAM_QA,
                    title = snapshot.title,
                    createdAt = Date(now + 1),
                    promptTokens = entry.promptTokens,
                    completionTokens = entry.completionTokens,
                    totalTokens = entry.totalTokens,
                )
                // insertQuestionAndAnswer 会同时写入 ActivityLog
                messageListUseCase.insertQuestionAndAnswer(questionMessage, answerMessage, snapshot)
                appDatabase.conversationDao().insertReplace(ConversationEntity.fromConversation(snapshot))

                if (entry.generateSummaryTitle) {
                    scheduleSummaryTitle(snapshot, cleanQuestion, cleanAnswer)
                }
                conversationId
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (t: Throwable) {
            makeLog { "DefaultAiReadingHistoryRecorder: failed to record reading: ${t.javaClass.simpleName}: ${t.message}" }
            null
        }
    }

    /**
     * 匹配 AIPromptExecutor 实际执行引擎（端侧引擎会自动回退 FAST/DUEL 槽位），
     * 避免历史详情页后续追问沿用错误的端侧 Conversation.engine。
     */
    private fun resolveEngine(engineName: String?, modelName: String?) = run {
        val current = aiEngineManager.getCurrentAiEngine()
        if (engineName.isNullOrBlank()) return@run current
        val candidates = listOf(
            current,
            aiEngineManager.getFastAiEngine(),
            aiEngineManager.getDuelEngineA(),
            aiEngineManager.getDuelEngineB(),
        )
        val matched = candidates.firstOrNull { engine ->
            engine.name == engineName && (modelName.isNullOrBlank() || engine.model.name == modelName)
        } ?: candidates.firstOrNull { it.name == engineName }
        matched ?: current
    }

    private fun scheduleSummaryTitle(
        conversation: Conversation,
        userMessage: String,
        assistantMessage: String,
    ) {
        backgroundScope.launch {
            try {
                val title = conversationTitleSummaryService.generateTitle(
                    conversation = conversation,
                    userMessage = userMessage,
                    assistantMessage = assistantMessage,
                ) ?: return@launch
                val updated = conversation.withSummaryTitle(title)
                appDatabase.conversationDao().updateTitle(
                    conversationId = updated.id,
                    title = updated.title,
                    titleSource = updated.titleSource.name,
                )
                appDatabase.messageDao().updateTitlesByConversationId(
                    conversationId = updated.id,
                    title = updated.title,
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (t: Throwable) {
                makeLog { "DefaultAiReadingHistoryRecorder: summary title failed: ${t.javaClass.simpleName}" }
            }
        }
    }
}
