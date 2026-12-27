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
import com.arkivanov.decompose.ComponentContext
import com.arkivanov.essenty.lifecycle.doOnDestroy
import com.shifenmiao.model.ModelProvider.AppJson
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import com.shifenmiao.ai.history.AIDuelConversationTitle
import com.shifenmiao.ai.history.withHistorySnapshot
import com.shifenmiao.ai.export.DuelHtmlExporter
import com.shifenmiao.ai.mediator.MessageRemoteMediator
import com.shifenmiao.model.moderation.SensitiveWordCheckField
import com.shifenmiao.network.service.SensitiveWordCheckOutcome
import com.shifenmiao.network.service.SensitiveWordChecker
import com.shifenmiao.ai.model.AIDuelConfig
import com.shifenmiao.ai.model.AIDuelConfigCodec
import com.shifenmiao.ai.model.AIDuelState
import com.shifenmiao.ai.model.DuelPhase
import com.shifenmiao.ai.model.DuelSpeaker
import com.shifenmiao.ai.model.MessageUiModel
import com.shifenmiao.ai.prompt.PromptManager
import com.wanbaohe.a2ui.catalog.A2uiRenderProvider
import com.shifenmiao.ai.repository.ConversationRepository
import com.shifenmiao.ai.repository.MessageRepository
import com.shifenmiao.ai.service.ConversationTitleSummaryService
import com.shifenmiao.ai.usecase.MessageListUseCase
import com.shifenmiao.ai.utils.AiUtils
import com.shifenmiao.base.utils.ActionUtils
import com.shifenmiao.base.utils.StringUtils
import com.shifenmiao.common.ai.report.AiContentReport
import com.shifenmiao.common.ai.report.AiContentReportReason
import com.shifenmiao.common.ai.report.AiContentReportRepository
import com.shifenmiao.common.ai.report.AiContentType
import com.shifenmiao.common.manager.AIEngineCatalogManager
import com.shifenmiao.common.manager.AIEngineManager
import com.shifenmiao.common.manager.AIEngineSyncManager
import com.shifenmiao.common.utils.BaseUtils
import com.shifenmiao.core.R
import com.shifenmiao.core.constants.Constants.TYPE_DELAY
import com.shifenmiao.database.AppDatabase
import com.shifenmiao.database.activity.ActivityLogRecorder
import com.shifenmiao.database.ai.entity.ConversationEntity
import com.shifenmiao.database.ai.entity.MessageEntity
import com.shifenmiao.database.chat_prompt.entity.PromptEntity
import com.shifenmiao.database.item.entity.Category
import com.shifenmiao.model.ai.AIConversationEntryType
import com.shifenmiao.model.ai.AIConversationTitleSource
import com.shifenmiao.model.ai.Conversation
import com.shifenmiao.model.ai.MessageUIState
import com.shifenmiao.model.ai.RoleType
import com.shifenmiao.model.ai.SearchCitation
import com.shifenmiao.model.ai.SearchResult
import com.shifenmiao.model.ai.Usage
import com.shifenmiao.model.ai.unified.LlmStreamEvent
import com.shifenmiao.model.channel.FlavorType
import com.shifenmiao.storage.AppSharedStorage
import com.shifenmiao.storage.RemoteConfigStorage
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.domain.resource.ResourceManager
import com.t8rin.logger.makeLog
import com.t8rin.imagetoolbox.core.utils.LocaleUtils
import com.wanbaohe.core.storage.AppStorageRegistry
import com.wanbaohe.core.storage.StorageDirectory
import com.wanbaohe.core.ui.review.ReviewPromptHost
import com.wanbaohe.core.ui.review.ReviewPromptTrigger
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.ceil

class AIDuelChatComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted conversationParams: Conversation,
    dispatchersHolder: DispatchersHolder,
    resourceManager: ResourceManager,
    private val appDatabase: AppDatabase,
    private val storage: dagger.Lazy<AppStorageRegistry>,
    aiEngineManager: AIEngineManager,
    aiEngineCatalogManager: AIEngineCatalogManager,
    aiEngineSyncManager: AIEngineSyncManager,
    promptManager: PromptManager,
    conversationRepository: ConversationRepository,
    messageRepository: MessageRepository,
    private val messageRemoteMediator: MessageRemoteMediator,
    private val activityLogRecorder: ActivityLogRecorder,
    private val sensitiveWordChecker: SensitiveWordChecker,
    private val aiContentReportRepository: AiContentReportRepository,
    private val conversationTitleSummaryService: ConversationTitleSummaryService,
    @ApplicationContext applicationContext: Context,
    messageListUseCase: MessageListUseCase,
    a2uiRenderProvider: A2uiRenderProvider,
) : AIChatBaseComponent(
    componentContext,
    conversationParams,
    dispatchersHolder,
    resourceManager,
    aiEngineManager,
    aiEngineCatalogManager,
    aiEngineSyncManager,
    applicationContext,
    messageListUseCase,
    promptManager,
    conversationRepository,
    messageRepository,
    a2uiRenderProvider,
) {
    suspend fun submitAiContentReport(
        message: MessageEntity,
        reason: AiContentReportReason,
        details: String,
    ): Result<Unit> = aiContentReportRepository.submit(
        report = AiContentReport(
            source = "ai_duel_chat",
            contentType = AiContentType.TEXT,
            content = message.answer,
            prompt = message.question,
            model = message.model,
            contentId = message.providerResponseId.ifBlank { message.completionId },
        ),
        reason = reason,
        details = details,
    )

    private companion object {
        val legacyAvatarName = Regex("""avatar_(?:[ab]_)?[0-9]+\.jpg""")
        const val RENDER_THROTTLE_MS = 16L
        const val TYPEWRITER_CHAR_DELAY_MS = 18L
        const val TYPEWRITER_FAST_DELAY_MS = 16L
        const val TYPEWRITER_IDLE_POLL_MS = 6L
        // 2 分钟无任何流式数据才判超时；reasoning 模型首 token 可能很慢，20 秒容易误杀。
        const val STREAM_INACTIVITY_TIMEOUT_MS = 120_000L
        const val MAX_CONTEXT_TURNS = 40
        const val MAX_UNLIMITED_TURNS = 120
        const val RESUME_WINDOW_MS = 12 * 60 * 60 * 1000L
        const val SESSION_NEW = "NEW"
        const val SESSION_PAUSED = "PAUSED"
        const val SESSION_BATCH_LIMIT = "BATCH_LIMIT"
        const val SESSION_ENDED = "ENDED"
    }

    private val messageDao = appDatabase.messageDao()
    private val chatPromptDao = appDatabase.chatPromptDao()
    private val categoryDao = appDatabase.categoryDao()
    private val defaultCategory = Category(
        id = 0,
        name = applicationContext.getString(R.string.ai_filter_all),
        canEdit = false
    )

    private var _messageUiModels = MutableStateFlow<List<MessageUiModel>>(emptyList())
    val messageUiModels: StateFlow<List<MessageUiModel>> = _messageUiModels

    private val cachedMessageUiModels = mutableMapOf<String, List<MessageUiModel>>()
    private var lastRenderTime = 0L

    private val _duelConfig = MutableStateFlow(AIDuelConfig())
    val duelConfig: StateFlow<AIDuelConfig> = _duelConfig

    private val _duelState = MutableStateFlow(AIDuelState())
    val duelState: StateFlow<AIDuelState> = _duelState

    private val _promptCategories = MutableStateFlow(listOf(defaultCategory))
    val promptCategories: StateFlow<List<Category>> = _promptCategories

    private val availableEngines = allEngines

    fun promptListFlow(categoryId: Int) = if (categoryId == 0) {
        chatPromptDao.getAllPromptsFlow()
    } else {
        chatPromptDao.getPromptsByCategoryId(categoryId, com.shifenmiao.model.ListItemType.PROMPT.id)
    }

    private var duelJob: Job? = null
    private var pauseRequested = false
    private var duelSessionToken = 0

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            conversation: Conversation
        ): AIDuelChatComponent
    }

    init {
        componentContext.lifecycle.doOnDestroy {
            onDestroy()
        }
        componentScope.launch {
            AppSharedStorage.isExpandedReasoningChat.collectLatest {
                synchronized(cachedMessageUiModels) { cachedMessageUiModels.clear() }
                renderMessage(forceUpdate = true)
            }
        }
    }

    override fun initReady() {
        componentScope.launch {
            if (_conversation.value.showLastMessage) {
                loadConversationFromDbIfNeeded(_conversation.value.id)
            } else {
                loadLastDuelDraftIfAvailable()
            }
            ensureDefaultEngines()
            loadPromptCategories()
            loadMessages()
        }
    }

    private suspend fun loadLastDuelDraftIfAvailable() {
        withContext(ioDispatcher) {
            val now = System.currentTimeMillis()
            // 最近一场即使还没有消息也要优先恢复：它就是用户刚点的“新建”，
            // 不能被更早但已经有消息的会话抢回去。
            val entity = appDatabase.conversationDao()
                .getLastConversationByType(AIConversationEntryType.DUEL.name)
                ?.takeIf { now - it.lastActiveAt <= RESUME_WINDOW_MS }
                ?: appDatabase.conversationDao()
                    .getLastHiddenConversationByType(AIConversationEntryType.DUEL.name)
            if (entity != null) {
                val conversation = ConversationEntity.toConversation(entity)
                _conversation.value = conversation
                restoreConfig(conversation.prompt)
            } else {
                _conversation.value = _conversation.value.copy(
                    entryType = AIConversationEntryType.DUEL,
                    appTitle = applicationContext.getString(R.string.ai_duel_chat_title),
                    title = applicationContext.getString(R.string.ai_duel_chat_title),
                    historyVisible = false,
                )
            }
        }
    }

    private suspend fun loadConversationFromDbIfNeeded(conversationId: String) {
        withContext(ioDispatcher) {
            val entity =
                appDatabase.conversationDao().getConversationByConversationId(conversationId)
            entity?.let {
                val conversation = ConversationEntity.toConversation(it)
                _conversation.value = conversation
                restoreConfig(conversation.prompt)
            }
        }
    }

    // Both restore paths run on ioDispatcher. Resolve only legacy filenames inside app storage.
    private fun restoreConfig(prompt: String) {
        val config = AIDuelConfigCodec.decodeOrNull(prompt) ?: return
        fun avatar(value: String): String {
            if (!value.startsWith('/')) return value
            val name = value.substringAfterLast('/')
            if (!legacyAvatarName.matches(name)) return ""
            return storage.get().resolveExistingFile(StorageDirectory.DUEL_AVATARS, name)?.absolutePath.orEmpty()
        }
        _duelConfig.value = config.copy(avatarA = avatar(config.avatarA), avatarB = avatar(config.avatarB))
    }

    private suspend fun ensureDefaultEngines() {
        val engines = availableEngines.value.takeIf { it.isNotEmpty() }
            ?: availableEngines.first { it.isNotEmpty() }
        val duelEngineA = aiEngineManager.getDuelEngineA()
        val duelEngineB = aiEngineManager.getDuelEngineB()
        val engineA = _duelConfig.value.engineA ?: duelEngineA
        val engineB = _duelConfig.value.engineB
            ?: duelEngineB.takeIf { it.name != engineA.name }
            ?: engines.firstOrNull()
            ?: _conversation.value.engine
        updateDraftConfig(
            _duelConfig.value.copy(engineA = engineA, engineB = engineB),
            persistDraft = false
        )
    }

    private fun loadPromptCategories() {
        componentScope.launch(ioDispatcher) {
            categoryDao.getAllCategories().collectLatest { categories ->
                _promptCategories.value = listOf(defaultCategory) + categories
            }
        }
    }

    private fun getSystemInstruction(currentName: String, opponentName: String): String {
        return applicationContext.getString(
            R.string.ai_duel_system_prompt,
            currentName,
            opponentName
        )
    }

    private fun getSeedMessage(): String {
        return applicationContext.getString(R.string.ai_duel_seed_start)
    }

    private fun getWrapUpInstruction(): String {
        return applicationContext.getString(R.string.ai_duel_wrap_up_instruction)
    }

    /**
     * 解析当前应用生效语言的干净名称（不含国家/地区括号），作为话题与人设均未指定语言时的兜底语言。
     * 以 [LocaleUtils.getCurrentLocaleTag] 为准，遵循应用内语言设置而非强行读取设备系统语言。
     */
    private fun resolveCurrentAppLanguageName(): String {
        val tag = LocaleUtils.getCurrentLocaleTag()
        val locale = Locale.forLanguageTag(tag)
        if (locale.language.equals("zh", ignoreCase = true)) {
            val isTraditional = locale.script.equals("Hant", ignoreCase = true) ||
                locale.country.equals("TW", ignoreCase = true) ||
                locale.country.equals("HK", ignoreCase = true) ||
                locale.country.equals("MO", ignoreCase = true)
            return if (isTraditional) "繁體中文" else "简体中文"
        }
        if (locale.language == "in" || locale.language == "id") {
            return "Bahasa Indonesia"
        }
        if (locale.language.equals("en", ignoreCase = true)) {
            return "English"
        }
        return locale.getDisplayLanguage(locale)
            .takeIf { it.isNotBlank() }
            ?.replaceFirstChar { it.uppercase(locale) }
            ?: tag
    }

    private var observeMessagesJob: Job? = null

    private fun buildMessagesFingerprint(list: List<MessageEntity>): String {
        if (list.isEmpty()) return ""
        val first = list.first()
        val last = list.last()
        val tokenSum = list.sumOf { it.totalTokens }
        val unpersistedCount = list.count { it.id <= 0 || it.uId < MessageUIState.NORMAL.value }
        return "${list.size}_${first.id}_${first.completionId}_${last.id}_${last.completionId}_${tokenSum}_${unpersistedCount}"
    }

    private fun observeMessages(conversationId: String) {
        observeMessagesJob?.cancel()
        observeMessagesJob = componentScope.launch(ioDispatcher) {
            messageDao.getMessagesFlowPaged(conversationId, limit = 200)
                .catch { e -> showFailureUI(e.message) }
                .collectLatest { messageList ->
                    if (conversationId != _conversation.value.id) return@collectLatest

                    // 合并正在流式生成中的内存占位消息，防止 Room 刷库时把当前流式气泡顶掉；
                    // 指纹纳入 id / totalTokens / 未落库计数，避免内存占位与落库真实行 size 相同而被误判跳过。
                    val merged = synchronized(messages) {
                        val persistedIds = messageList.mapTo(HashSet(messageList.size)) { it.completionId }
                        val activePlaceholders = messages.filter {
                            it.id <= 0 && it.uId < MessageUIState.NORMAL.value && it.completionId !in persistedIds
                        }
                        activePlaceholders + messageList
                    }
                    val oldFingerprint = synchronized(messages) { buildMessagesFingerprint(messages) }
                    val newFingerprint = buildMessagesFingerprint(merged)
                    if (oldFingerprint == newFingerprint) return@collectLatest

                    synchronized(messages) {
                        messages.clear()
                        messages.addAll(merged)
                    }
                    renderMessage(forceUpdate = true)
                    val turnCount = messageList.count { parseTurn(it) != null }
                    val phase = _duelState.value.phase
                    val shouldRestore = phase == DuelPhase.IDLE &&
                        messageList.isNotEmpty() &&
                        !_conversation.value.showLastMessage
                    val persistedState = _duelConfig.value.sessionState
                    _duelState.value = _duelState.value.copy(
                        totalTokens = messageList.sumOf { it.totalTokens },
                        round = turnCount / 2,
                        phase = if (shouldRestore && persistedState == SESSION_ENDED) {
                            DuelPhase.ENDED
                        } else if (shouldRestore) {
                            DuelPhase.PAUSED
                        } else {
                            phase
                        },
                        batchLimitReached = if (shouldRestore) {
                            persistedState == SESSION_BATCH_LIMIT
                        } else {
                            _duelState.value.batchLimitReached
                        }
                    )
                    if (messageList.isEmpty()) {
                        markPageReady()
                    } else {
                        showSuccessUI()
                    }
                }
        }
    }

    private fun renderMessage(forceUpdate: Boolean = false) {
        val currentTime = System.currentTimeMillis()
        if (!forceUpdate && currentTime - lastRenderTime < RENDER_THROTTLE_MS) return
        lastRenderTime = currentTime
        doRenderMessage()
    }

    private fun doRenderMessage() {
        lastRenderTime = System.currentTimeMillis()
        val showExpandedReasoning = AppSharedStorage.isExpandedReasoningChat.value

        // 按 (completionId, role) 去重：DB 中可能存在重复 completionId 的记录
        // （如错误后重试时服务端返回相同 chatCompletionChunk.id），会导致 LazyColumn key 冲突。
        val messagesCopy = synchronized(messages) {
            messages.toList()
        }.groupBy { "${it.completionId}_${it.role}" }
            .mapValues { (_, msgs) -> msgs.maxByOrNull { it.id }!! }
            .values
            .sortedByDescending { it.createdAt }
            .toList()

        val newUiModels = messagesCopy.flatMap { message ->
            val cacheKey = "${message.id}_${message.completionId}_${message.uId}_${if (showExpandedReasoning) 1 else 0}"
            val cached = if (message.uId > 0 && message.id > 0) {
                synchronized(cachedMessageUiModels) { cachedMessageUiModels[cacheKey] }
            } else {
                null
            }
            if (cached != null) return@flatMap cached

            val uiModels = MessageUiModel.fromMessage(
                message = message,
                conversation = _conversation.value,
                getAIModel = { modelName ->
                    aiEngineCatalogManager.getAiModelTitleByModel(modelName)
                },
                showExpandedReasoning = showExpandedReasoning
            )
            if (message.uId > 0 && message.id > 0) {
                synchronized(cachedMessageUiModels) { cachedMessageUiModels[cacheKey] = uiModels }
            }
            uiModels
        }
        _messageUiModels.value = newUiModels
    }

    override fun loadMessages() {
        if (_conversation.value.id.isNotEmpty()) {
            observeMessages(_conversation.value.id)
        }
    }

    override fun clearMessages() {
        synchronized(messages) { messages.clear() }
        synchronized(cachedMessageUiModels) { cachedMessageUiModels.clear() }
        _messageUiModels.value = emptyList()
    }

    fun updateDraftConfig(config: AIDuelConfig, persistDraft: Boolean = true) {
        if (_duelState.value.running) return
        val pairLabel = buildDuelPairLabel(config)
        val hasMessages = synchronized(messages) { messages.isNotEmpty() }
        val preserveSession = hasMessages ||
            (_conversation.value.historyVisible && _conversation.value.messageCount > 0)
        _duelConfig.value = config

        config.engineA?.let(aiEngineManager::setDuelEngineA)
        config.engineB?.let(aiEngineManager::setDuelEngineB)

        if (preserveSession) {
            // 已经在聊天中/从历史打开：只更新配置，不能把已落库的会话重新标成“草稿”。
            _conversation.value = _conversation.value.copy(
                entryType = AIConversationEntryType.DUEL,
                appTitle = pairLabel,
                // 已有会话保留用户重命名过的标题，只改参与方标签与配置
                title = _conversation.value.title.ifBlank {
                    duelContentTitle(config, firstMessage = null)
                },
                prompt = AIDuelConfigCodec.encode(config),
            )
            synchronized(cachedMessageUiModels) { cachedMessageUiModels.clear() }
            renderMessage(forceUpdate = true)
            if (persistDraft && shouldPersistDraftConfig(config)) {
                componentScope.launch(ioDispatcher) {
                    appDatabase.conversationDao()
                        .insertReplace(ConversationEntity.fromConversation(_conversation.value))
                }
            }
            return
        }

        _conversation.value = _conversation.value.copy(
            entryType = AIConversationEntryType.DUEL,
            appTitle = pairLabel,
            // 标题必须反映「在聊什么」；「A × B」只作为 badge 描述参与方
            title = duelContentTitle(config, firstMessage = null),
            prompt = AIDuelConfigCodec.encode(config),
            placeholder = applicationContext.getString(R.string.ai_duel_chat_description),
            historyVisible = false,
            lastMessagePreview = "",
            lastUserMessagePreview = "",
        ).withHistorySnapshot(
            defaultTitle = applicationContext.getString(R.string.ai_duel_chat_title),
            timestamp = System.currentTimeMillis()
        )
        synchronized(cachedMessageUiModels) { cachedMessageUiModels.clear() }
        renderMessage(forceUpdate = true)

        if (!persistDraft) return

        if (shouldPersistDraftConfig(config)) {
            componentScope.launch(ioDispatcher) {
                appDatabase.conversationDao()
                    .insertReplace(ConversationEntity.fromConversation(_conversation.value))
            }
        } else if (!_conversation.value.historyVisible) {
            val conversationId = _conversation.value.id
            componentScope.launch(ioDispatcher) {
                appDatabase.conversationDao().deleteConversationByConversationId(conversationId)
                // 顺手清掉会话级记忆/技能开关，避免死行堆积
                appDatabase.conversationMemoryPolicyDao().deleteByConversationId(conversationId)
            }
        }
    }

    private fun shouldPersistDraftConfig(config: AIDuelConfig): Boolean {
        if (config.hasMeaningfulDraftContent()) return true

        val conversation = _conversation.value
        return conversation.messageCount > 0 ||
            conversation.lastMessagePreview.isNotBlank() ||
            conversation.lastUserMessagePreview.isNotBlank() ||
            synchronized(messages) { messages.isNotEmpty() }
    }

    private fun AIDuelConfig.hasMeaningfulDraftContent(): Boolean {
        return personaA.isNotBlank() ||
            personaB.isNotBlank() ||
            roleNameA.isNotBlank() ||
            roleNameB.isNotBlank() ||
            avatarA.isNotBlank() ||
            avatarB.isNotBlank() ||
            promptIdA > 0 ||
            promptIdB > 0 ||
            promptNameA.isNotBlank() ||
            promptNameB.isNotBlank() ||
            scene.isNotBlank() ||
            sessionState.isNotBlank() ||
            maxRounds != 5
    }

    fun applyPromptToRole(role: DuelSpeaker, prompt: PromptEntity) {
        if (_duelState.value.running) return
        // 显示名称为空时，用提示词标题填充
        val current = _duelConfig.value
        val updated = if (role == DuelSpeaker.A) {
            current.copy(
                personaA = prompt.prompt ?: "",
                promptIdA = prompt.id,
                promptNameA = prompt.title ?: "",
                roleNameA = current.roleNameA.ifBlank { prompt.title ?: "" }
            )
        } else {
            current.copy(
                personaB = prompt.prompt ?: "",
                promptIdB = prompt.id,
                promptNameB = prompt.title ?: "",
                roleNameB = current.roleNameB.ifBlank { prompt.title ?: "" }
            )
        }
        updateDraftConfig(updated)
    }

    fun startNewConversation() {
        componentScope.launch(ioDispatcher) {
            pauseDuelInternal()
            _duelConfig.value = _duelConfig.value.copy(sessionState = SESSION_NEW)
            _conversation.value = _conversation.value.copy(
                id = Date().time.toString(),
                entryType = AIConversationEntryType.DUEL,
                appTitle = buildDuelPairLabel(_duelConfig.value),
                title = duelContentTitle(_duelConfig.value, firstMessage = null),
                showLastMessage = false,
                prompt = AIDuelConfigCodec.encode(_duelConfig.value),
                historyVisible = false,
                lastMessagePreview = "",
                lastUserMessagePreview = "",
                lastActiveAt = System.currentTimeMillis(),
                messageCount = 0,
            )
            clearMessages()
            _duelState.value = AIDuelState()
            // 落库：否则离开页面后“新建”会消失，12 小时自动恢复又捞回上一场。
            appDatabase.conversationDao()
                .insertReplace(ConversationEntity.fromConversation(_conversation.value))
            loadMessages()
        }
    }

    fun startDuel(config: AIDuelConfig) {
        componentScope.launch(ioDispatcher) {
            startDuelInternal(config = config, resume = false)
        }
    }

    /** 从当前最后一条发言接着聊；不新建会话、不清空记录。 */
    fun resumeDuel() {
        componentScope.launch(ioDispatcher) {
            startDuelInternal(config = _duelConfig.value, resume = true)
        }
    }

    /** 只重试上一条失败/中断的发言。 */
    fun retryDuel() {
        componentScope.launch(ioDispatcher) {
            startDuelInternal(config = _duelConfig.value, resume = true, maxTurnsOverride = 1)
        }
    }

    /** 让下一位用一句话收尾，然后结束本次会话。 */
    fun wrapUpDuel() {
        componentScope.launch(ioDispatcher) {
            startDuelInternal(
                config = _duelConfig.value,
                resume = true,
                maxTurnsOverride = 1,
                wrapUp = true,
            )
        }
    }

    fun stopDuel() {
        if (_duelState.value.running) {
            // 不立刻砍流：当前这句说完再停，避免屏幕上的半句突然消失。
            pauseRequested = true
            _duelState.value = _duelState.value.copy(pauseRequested = true)
        } else {
            componentScope.launch(ioDispatcher) {
                pauseDuelInternal()
            }
        }
    }

    private suspend fun startDuelInternal(
        config: AIDuelConfig,
        resume: Boolean,
        maxTurnsOverride: Int? = null,
        wrapUp: Boolean = false,
    ) {
        pauseDuelInternal()
        val engines = availableEngines.value
        val duelEngineA = aiEngineManager.getDuelEngineA()
        val duelEngineB = aiEngineManager.getDuelEngineB()
        val defaultEngineA = config.engineA
            ?: _duelConfig.value.engineA
            ?: duelEngineA
        val defaultEngineB = config.engineB
            ?: _duelConfig.value.engineB
            ?: duelEngineB.takeIf { it.name != defaultEngineA.name }
            ?: engines.firstOrNull { it.name != defaultEngineA.name }
            ?: engines.firstOrNull()
            ?: _conversation.value.engine

        val resolvedConfig = config.copy(
            engineA = defaultEngineA,
            engineB = defaultEngineB,
            sessionState = "",
        )
        val validationError = validateDuelConfigForStart(resolvedConfig)
        if (validationError != null) {
            withContext(Dispatchers.Main) {
                ActionUtils.showToast(applicationContext.getString(validationError))
            }
            return
        }

        if (!resume) {
            val sensitiveHit = checkDuelInputsForSensitiveWords(
                config = resolvedConfig,
                scene = "ai_duel_start"
            )
            if (sensitiveHit != null) {
                val message = sensitiveHit.message.ifBlank {
                    applicationContext.getString(R.string.ai_duel_sensitive_blocked)
                }
                withContext(Dispatchers.Main) {
                    ActionUtils.showToast(message)
                }
                return
            }
        }

        val pairLabel = buildDuelPairLabel(resolvedConfig)
        // 非续聊一律开新会话 ID：复用一个已经有消息的 ID 会让 clearMessages() 后的
        // loadMessages() 又把旧记录读回来。
        val conversationId = if (resume) {
            _conversation.value.id.ifBlank { Date().time.toString() }
        } else {
            Date().time.toString()
        }

        _duelConfig.value = resolvedConfig
        if (resume) {
            _conversation.value = _conversation.value.copy(
                entryType = AIConversationEntryType.DUEL,
                appTitle = pairLabel,
                // 兼容旧版本落下的空标题会话，恢复时补上能反映内容的标题
                title = _conversation.value.title.ifBlank {
                    duelContentTitle(resolvedConfig, firstMessage = null)
                },
                historyVisible = true,
                prompt = AIDuelConfigCodec.encode(resolvedConfig),
                placeholder = applicationContext.getString(R.string.ai_duel_chat_description)
            )
        } else {
            _conversation.value = _conversation.value.copy(
                id = conversationId,
                entryType = AIConversationEntryType.DUEL,
                appTitle = pairLabel,
                title = duelContentTitle(resolvedConfig, firstMessage = null),
                showLastMessage = false,
                // 第一句发言落库后才进历史中心，避免留下「0 条消息」的空记录
                historyVisible = false,
                lastMessagePreview = "",
                lastUserMessagePreview = "",
                messageCount = 0,
                prompt = AIDuelConfigCodec.encode(resolvedConfig),
                placeholder = applicationContext.getString(R.string.ai_duel_chat_description)
            ).withHistorySnapshot(
                defaultTitle = applicationContext.getString(R.string.ai_duel_chat_title),
                timestamp = System.currentTimeMillis()
            )

            clearMessages()
            loadMessages()
        }

        appDatabase.conversationDao()
            .insertReplace(ConversationEntity.fromConversation(_conversation.value))

        val turns = synchronized(messages) { messages.toList() }
            .asReversed()
            .mapNotNull(::parseTurn)
        val nextSpeaker = turns.lastOrNull()?.first?.other() ?: DuelSpeaker.A
        val totalTokens = synchronized(messages) { messages.sumOf { it.totalTokens } }
        val maxTurns = maxTurnsOverride ?: batchTurns(resolvedConfig)
        pauseRequested = false
        val sessionToken = ++duelSessionToken

        _duelState.value = AIDuelState(
            phase = DuelPhase.RUNNING,
            round = turns.size / 2,
            speaker = nextSpeaker,
            totalTokens = totalTokens,
            batchRound = 1,
            batchTotal = ((maxTurns + 1) / 2).coerceAtLeast(1),
        )
        duelJob = componentScope.launch(ioDispatcher) {
            // 会话级保活：覆盖"回合间空窗"——单条流结束时服务会停，锁屏后下一句的
            // 流可能因后台启动限制起不来；与逐流引用计数叠加，互不影响。
            messageRemoteMediator.beginTurnKeepAlive()
            try {
                runDuelLoop(
                    maxTurns = maxTurns,
                    wrapUp = wrapUp,
                    sessionToken = sessionToken,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                removeStreamingPlaceholder()
                _duelState.value = _duelState.value.copy(
                    phase = DuelPhase.PAUSED,
                    errorMessage = e.message?.takeIf { it.isNotBlank() }
                        ?: applicationContext.getString(R.string.ai_error_unknown),
                    retryAvailable = true,
                )
            } finally {
                messageRemoteMediator.endTurnKeepAlive()
            }
        }
    }

    private fun batchTurns(config: AIDuelConfig): Int {
        val rounds = config.maxRounds
        return if (rounds <= 0) {
            MAX_UNLIMITED_TURNS
        } else {
            (rounds * 2).coerceAtMost(MAX_UNLIMITED_TURNS)
        }
    }

    private suspend fun pauseDuelInternal() {
        pauseRequested = false
        duelJob?.cancel()
        duelJob = null
        fetchJob?.cancel()
        fetchJob = null
        removeStreamingPlaceholder()
        if (_duelState.value.phase == DuelPhase.RUNNING) {
            _duelState.value = _duelState.value.copy(
                phase = DuelPhase.PAUSED,
                retryAvailable = _duelState.value.hasError,
                pauseRequested = false,
            )
        }
        _chatUIState.value = _chatUIState.value.copy(chatActive = false)
    }

    private fun removeStreamingPlaceholder() {
        val removed = synchronized(messages) {
            messages.removeIf { it.id <= 0 && it.uId < MessageUIState.NORMAL.value }
        }
        if (removed) {
            renderMessage(forceUpdate = true)
        }
    }

    private fun parseDuelConfigTextField(prompt: String, key: String): String {
        if (prompt.isBlank()) return ""
        return kotlin.runCatching {
            val obj = AppJson.parseToJsonElement(prompt).jsonObject
            (obj[key] as? JsonPrimitive)?.contentOrNull.orEmpty().trim()
        }.getOrNull().orEmpty()
    }

    suspend fun loadPersonaHistory(role: DuelSpeaker, limit: Int = 30): List<String> {
        return withContext(ioDispatcher) {
            val entities = appDatabase.conversationDao()
                .getVisibleConversationsByType(AIConversationEntryType.DUEL.name, limit)

            val dedup = LinkedHashSet<String>()
            for (entity in entities) {
                val prompt = entity.prompt
                if (prompt.isBlank()) continue
                val key = if (role == DuelSpeaker.A) "personaA" else "personaB"
                val persona = parseDuelConfigTextField(prompt, key)
                if (persona.isNotBlank()) dedup.add(persona)
            }
            dedup.toList()
        }
    }

    suspend fun loadRoleNameHistory(role: DuelSpeaker, limit: Int = 30): List<String> {
        return withContext(ioDispatcher) {
            val entities = appDatabase.conversationDao()
                .getVisibleConversationsByType(AIConversationEntryType.DUEL.name, limit)

            val dedup = LinkedHashSet<String>()
            for (entity in entities) {
                val prompt = entity.prompt
                if (prompt.isBlank()) continue
                val key = if (role == DuelSpeaker.A) "roleNameA" else "roleNameB"
                val roleName = parseDuelConfigTextField(prompt, key)
                if (roleName.isNotBlank()) dedup.add(roleName)
            }
            dedup.toList()
        }
    }

    /**
     * 导出 AI 互动记录为专用 HTML。
     *
     * 与通用 [exportChatHistory] 不同，这里会：
     * - 显示每条消息的角色名 + 模型名；
     * - 顶部展示双方人设卡片（可展开）；
     * - AIGC 元数据写入 HTML 注释。
     */
    fun exportDuelChatHistory(exportHtml: (String, String) -> Unit) {
        componentScope.launch {
            val exporter = DuelHtmlExporter()
            exportHtml(
                exporter.exportToHtml(
                    conversation = _conversation.value,
                    messages = synchronized(messages) { messages.filter { !it.expired } },
                    aiEngineCatalogManager = aiEngineCatalogManager,
                ),
                exporter.aIgcInfoString
            )
        }
    }

    private suspend fun runDuelLoop(
        maxTurns: Int,
        wrapUp: Boolean = false,
        sessionToken: Int = duelSessionToken,
    ) {
        val loopConversationId = _conversation.value.id
        val currentAppLanguage = resolveCurrentAppLanguageName()
        var completedTurns = 0

        while (currentCoroutineContext().isActive && completedTurns < maxTurns) {
            if (pauseRequested) {
                pauseRequested = false
                _duelState.value = _duelState.value.copy(
                    phase = DuelPhase.PAUSED,
                    pauseRequested = false,
                    batchLimitReached = false,
                )
                break
            }
            val config = _duelConfig.value
            val speaker = nextSpeaker()
            val turnCount = currentTurnCount()
            _duelState.value = _duelState.value.copy(
                phase = DuelPhase.RUNNING,
                round = turnCount / 2,
                speaker = speaker,
                errorMessage = "",
                retryAvailable = false,
                batchLimitReached = false,
                batchRound = completedTurns / 2 + 1,
                batchTotal = ((maxTurns + 1) / 2).coerceAtLeast(1),
            )

            val speakerEngine = if (speaker == DuelSpeaker.A) config.engineA else config.engineB
            if (speakerEngine == null) {
                val modelNotSelected = applicationContext.getString(R.string.ai_duel_error_model_not_selected)
                _duelState.value = _duelState.value.copy(
                    phase = DuelPhase.PAUSED,
                    errorMessage = modelNotSelected,
                    retryAvailable = false,
                )
                break
            }

            val canProceed = ensureLoginAndCheckPointsForRound(speakerEngine)
            if (!canProceed) {
                _duelState.value = _duelState.value.copy(
                    phase = DuelPhase.PAUSED,
                    errorMessage = applicationContext.getString(R.string.ai_duel_error_cannot_start),
                    retryAvailable = true,
                )
                break
            }

            // 统一按「话题 > 人设/既有对话 > 当前应用语言」判定回复语言，
            // 避免留空话题但人设用外语时被强制拉回应用语言。
            val requestConversation = _conversation.value.copy(
                prompt = buildRoundPrompt(
                    languageInstruction = applicationContext.getString(
                        R.string.ai_duel_context_language,
                        currentAppLanguage
                    ),
                    speaker = speaker,
                    config = config,
                    wrapUp = wrapUp,
                ),
                engine = speakerEngine
            )
            val requestMessages = buildRequestMessages(speaker = speaker)
            val completionId = Date().time.toString()
            val isSpeakerA = speaker == DuelSpeaker.A
            val streaming = MessageEntity(
                completionId = completionId,
                conversationId = _conversation.value.id,
                role = if (isSpeakerA) RoleType.USER.value else RoleType.ASSISTANT.value,
                question = "",
                answer = "",
                reasoningContent = "",
                createdAt = Date(),
                engine = speakerEngine.name,
                model = speakerEngine.model.name,
                entryType = _conversation.value.entryType,
                title = _conversation.value.title,
            ).also {
                it.uId = MessageUIState.LOADING.value
            }

            updateStreamingPlaceholder(streaming, forceUpdate = true)
            _chatUIState.value = _chatUIState.value.copy(chatActive = true)

            val roundStartTimeMs = System.currentTimeMillis()
            var turnSucceeded = false
            val turnJob = componentScope.launch(ioDispatcher) {
                turnSucceeded = try {
                    streamWithTypewriter(
                        requestConversation = requestConversation,
                        requestMessages = requestMessages,
                        streaming = streaming,
                        speaker = speaker,
                        startTimeMs = roundStartTimeMs
                    )
                } catch (e: CancellationException) {
                    false
                } catch (e: Exception) {
                    removeStreamingPlaceholder()
                    _duelState.value = _duelState.value.copy(
                        phase = DuelPhase.PAUSED,
                        errorMessage = e.message?.takeIf { it.isNotBlank() }
                            ?: applicationContext.getString(R.string.ai_error_unknown),
                        retryAvailable = true,
                    )
                    false
                }
            }
            fetchJob = turnJob
            turnJob.join()
            fetchJob = null

            if (!currentCoroutineContext().isActive) break
            if (!turnSucceeded) {
                _duelState.value = _duelState.value.copy(
                    phase = DuelPhase.PAUSED,
                    retryAvailable = _duelState.value.hasError,
                )
                break
            }

            completedTurns += 1
            _duelState.value = _duelState.value.copy(
                round = currentTurnCount() / 2,
                totalTokens = synchronized(messages) { messages.sumOf { it.totalTokens } },
                batchRound = completedTurns / 2 + 1,
            )
            if (pauseRequested) {
                pauseRequested = false
                _duelState.value = _duelState.value.copy(
                    phase = DuelPhase.PAUSED,
                    pauseRequested = false,
                    batchLimitReached = false,
                )
                break
            }
        }

        if (_duelState.value.phase == DuelPhase.RUNNING) {
            _duelState.value = _duelState.value.copy(
                phase = if (wrapUp && completedTurns > 0) DuelPhase.ENDED else DuelPhase.PAUSED,
                batchLimitReached = !wrapUp &&
                    maxTurns == batchTurns(_duelConfig.value) &&
                    completedTurns >= maxTurns,
                pauseRequested = false,
            )
        }
        val persistedState = when {
            _duelState.value.phase == DuelPhase.ENDED -> SESSION_ENDED
            _duelState.value.batchLimitReached -> SESSION_BATCH_LIMIT
            else -> SESSION_PAUSED
        }
        if (sessionToken == duelSessionToken &&
            _conversation.value.id == loopConversationId
        ) {
            // 原来这里是静默 runCatching，DAO / JSON 出错时「完成却没记录」完全无感；
            // 现在把异常落到日志，仍然不打断会话收尾
            try {
                persistSessionState(persistedState)
            } catch (e: Exception) {
                "Failed to persist duel state: ${e.message}".makeLog("AIDuelChat")
            }
            // 完成事件再写一次终态日志；每句发言已写过，这里按 dedupKey 覆盖成最终摘要
            try {
                insertDuelOperationHistoryIfNeeded()
            } catch (e: Exception) {
                "Failed to record duel activity log: ${e.message}".makeLog("AIDuelChat")
            }
            // 正常跑完 / 收尾结束后才算成功时刻，与单聊求好评门控一致；
            // 中途失败、用户点暂停不累计，避免刚看到报错就弹评分层
            val finishedNormally = _duelState.value.phase == DuelPhase.ENDED ||
                _duelState.value.batchLimitReached
            if (completedTurns > 0 && finishedNormally) {
                ReviewPromptHost.notifySuccess(ReviewPromptTrigger.AI_DUEL_SUCCESS)
            }
        }
    }

    private suspend fun persistSessionState(state: String) {
        val config = _duelConfig.value.copy(sessionState = state)
        _duelConfig.value = config
        _conversation.value = _conversation.value.copy(
            prompt = AIDuelConfigCodec.encode(config)
        )
        kotlin.runCatching {
            appDatabase.conversationDao()
                .insertReplace(ConversationEntity.fromConversation(_conversation.value))
        }
    }

    private fun nextSpeaker(): DuelSpeaker {
        val lastSpeaker = synchronized(messages) { messages.toList() }
            .asReversed()
            .mapNotNull(::parseTurn)
            .lastOrNull()
            ?.first
        return lastSpeaker?.other() ?: DuelSpeaker.A
    }

    private fun currentTurnCount(): Int {
        return synchronized(messages) {
            messages.count { parseTurn(it) != null }
        }
    }

    private suspend fun ensureLoginAndCheckPointsForRound(engine: com.shifenmiao.model.ai.AiEngine): Boolean {
        // 端侧本地引擎不需要 token/代理/登录/积分,直接放行
        if (engine.requestProtocol == com.shifenmiao.model.ai.AiRequestProtocol.LOCAL_ON_DEVICE) {
            return true
        }
        // 海外渠道(google / foss): 自带 token 可直连的引擎免登录免积分直接聊
        if (FlavorType.fromName().isOverseas && engine.canChatDirectly()) {
            return true
        }
        // 海外渠道(google / foss): 无代理路由时登录也无意义(网关无对应代理), 直接失败并提示去设置
        if (FlavorType.fromName().isOverseas && !engine.hasProxyRouteConfigured()) {
            ActionUtils.showError(R.string.ai_chat_engine_unavailable_toast)
            return false
        }
        val point = ceil(engine.model.basePoints).toInt().coerceAtLeast(0)
        return withTimeoutOrNull(15_000L) {
            withContext(Dispatchers.Main) {
                suspendCancellableCoroutine { cont ->
                    ActionUtils.ensureLoginAndCheckPoints(
                        source = "AI_DUEL",
                        point = point,
                        onLoginFailure = {
                            if (cont.isActive) cont.resume(false)
                        },
                        onPointsFailure = {
                            if (cont.isActive) cont.resume(false)
                        },
                        onVerifyDismiss = {
                            if (cont.isActive) cont.resume(false)
                        },
                        onSuccess = {
                            if (cont.isActive) cont.resume(true)
                        }
                    )
                }
            }
        } ?: false
    }

    private suspend fun streamWithTypewriter(
        requestConversation: Conversation,
        requestMessages: List<MessageEntity>,
        streaming: MessageEntity,
        speaker: DuelSpeaker,
        startTimeMs: Long
    ): Boolean = coroutineScope {
        val bufferMutex = Mutex()
        val contentBuffer = StringBuilder()
        var contentCursor = 0
        val reasoningBuffer = StringBuilder()
        var reasoningCursor = 0
        val questionOut = StringBuilder(streaming.question)
        val answerOut = StringBuilder(streaming.answer)
        val reasoningOut = StringBuilder(streaming.reasoningContent)

        data class TypingBatch(
            val contentChunk: String,
            val reasoningChunk: String,
            val hasPending: Boolean,
            val delayMs: Long
        )

        var streamEnded = false
        var errorMsg: String? = null
        var lastChunkAtMs = System.currentTimeMillis()
        var lastUsage: Usage? = null

        val typingJob = launch {
            while (isActive) {
                val (contentChunk, reasoningChunk, hasPending, delayMs) = bufferMutex.withLock {
                    val pendingContent = contentBuffer.length - contentCursor
                    val pendingReasoning = reasoningBuffer.length - reasoningCursor

                    // 正文与思考分开控速：快模型（如 Flash）常在 1~2 秒内结束 HTTP 流，
                    // 流结束后改用平滑快打节奏排空，避免 256 字一把刷屏丢失打字机观感。
                    val contentMaxChars = when {
                        pendingContent <= 0 -> 0
                        streamEnded -> when {
                            pendingContent <= 300 -> 3
                            pendingContent <= 800 -> 6
                            pendingContent <= 2000 -> 12
                            else -> 32
                        }
                        pendingContent <= 32 -> 1
                        pendingContent <= 120 -> 2
                        pendingContent <= 320 -> 4
                        else -> 8
                    }
                    val reasoningExpanded = AppSharedStorage.isExpandedReasoningChat.value
                    val reasoningMaxChars = when {
                        pendingReasoning <= 0 -> 0
                        streamEnded || !reasoningExpanded -> if (pendingReasoning <= 600) 24 else 64
                        pendingReasoning <= 32 -> 1
                        pendingReasoning <= 120 -> 2
                        pendingReasoning <= 320 -> 4
                        else -> 8
                    }

                    val contentEnd = (contentCursor + contentMaxChars).coerceAtMost(contentBuffer.length)
                    val c = if (contentEnd > contentCursor) {
                        contentBuffer.substring(contentCursor, contentEnd)
                    } else {
                        ""
                    }
                    contentCursor = contentEnd

                    val reasoningEnd = (reasoningCursor + reasoningMaxChars).coerceAtMost(reasoningBuffer.length)
                    val r = if (reasoningEnd > reasoningCursor) {
                        reasoningBuffer.substring(reasoningCursor, reasoningEnd)
                    } else {
                        ""
                    }
                    reasoningCursor = reasoningEnd

                    if (contentCursor > 2048) {
                        contentBuffer.delete(0, contentCursor)
                        contentCursor = 0
                    }
                    if (reasoningCursor > 2048) {
                        reasoningBuffer.delete(0, reasoningCursor)
                        reasoningCursor = 0
                    }

                    val pendingNow =
                        (contentBuffer.length - contentCursor) + (reasoningBuffer.length - reasoningCursor) > 0
                    val stepDelay = if (!streamEnded && contentMaxChars <= 1 && reasoningMaxChars <= 1) {
                        TYPEWRITER_CHAR_DELAY_MS
                    } else {
                        TYPEWRITER_FAST_DELAY_MS
                    }
                    TypingBatch(c, r, pendingNow, stepDelay)
                }

                val wroteSomething = contentChunk.isNotEmpty() || reasoningChunk.isNotEmpty()
                if (wroteSomething) {
                    if (streaming.uId == MessageUIState.LOADING.value) {
                        streaming.uId = MessageUIState.STREAMING.value
                    }
                    if (contentChunk.isNotEmpty()) {
                        if (speaker == DuelSpeaker.A) {
                            questionOut.append(contentChunk)
                            streaming.question = questionOut.toString()
                        } else {
                            answerOut.append(contentChunk)
                            streaming.answer = answerOut.toString()
                        }
                    }
                    if (reasoningChunk.isNotEmpty()) {
                        reasoningOut.append(reasoningChunk)
                        streaming.reasoningContent = reasoningOut.toString()
                        streaming.reasoningTime = ((System.currentTimeMillis() - startTimeMs) / 1000L)
                    }

                    updateStreamingPlaceholder(
                        message = streaming,
                        forceUpdate = !hasPending && streamEnded,
                    )
                    delay(delayMs)
                    continue
                }

                val hasPendingNow = bufferMutex.withLock {
                    contentCursor < contentBuffer.length || reasoningCursor < reasoningBuffer.length
                }
                if (!hasPendingNow && streamEnded) break
                delay(TYPEWRITER_IDLE_POLL_MS)
            }
        }

        val collectJob = launch {
            messageRemoteMediator.fetchAndSaveMessages(
                conversation = requestConversation,
                questionMessageEntityList = requestMessages,
                enableWebSearch = false
            ).catch { error ->
                if (error is CancellationException) throw error
                errorMsg = error.message
                streamEnded = true
            }.collect { event ->
                lastChunkAtMs = System.currentTimeMillis()
                when (event) {
                    is LlmStreamEvent.Error -> {
                        errorMsg = event.errorMessage
                        streamEnded = true
                        this.cancel()
                    }

                    is LlmStreamEvent.SearchResultsEvent -> {
                        processSearchResults(
                            streaming = streaming,
                            searchResults = event.searchResults,
                            searchInfo = event.searchInfo
                        )
                    }

                    is LlmStreamEvent.UsageUpdated -> {
                        lastUsage = event.usage
                    }

                    is LlmStreamEvent.TextDelta -> {
                        bufferMutex.withLock { contentBuffer.append(event.text) }
                    }

                    is LlmStreamEvent.ReasoningDelta -> {
                        bufferMutex.withLock { reasoningBuffer.append(event.text) }
                    }

                    is LlmStreamEvent.Completed -> {
                        streamEnded = true
                        this.cancel()
                    }

                    is LlmStreamEvent.ResponseStarted,
                    is LlmStreamEvent.ToolCallDeltaEvent -> Unit

                    // 流异常中断(未收到结束标记连接即关闭): 与 Error 同路径, 走错误提示
                    is LlmStreamEvent.StreamAborted -> {
                        errorMsg = applicationContext.getString(R.string.ai_chat_stream_interrupted)
                        streamEnded = true
                        this.cancel()
                    }
                }
            }
        }

        val watchdogJob = launch {
            while (isActive && !streamEnded) {
                val idleMs = System.currentTimeMillis() - lastChunkAtMs
                if (idleMs > STREAM_INACTIVITY_TIMEOUT_MS) {
                    errorMsg = applicationContext.getString(R.string.ai_duel_error_stream_timeout)
                    streamEnded = true
                    collectJob.cancel()
                    break
                }
                delay(500L)
            }
        }

        collectJob.join()
        streamEnded = true
        watchdogJob.cancel()
        typingJob.join()

        val finalErrorMsg = errorMsg
        if (!finalErrorMsg.isNullOrBlank()) {
            // 错误只作为本次会话的临时状态展示，绝不落成一条“发言”。
            synchronized(messages) {
                messages.removeIf { it.completionId == streaming.completionId }
            }
            renderMessage(forceUpdate = true)
            _duelState.value = _duelState.value.copy(
                phase = DuelPhase.PAUSED,
                errorMessage = finalErrorMsg,
                retryAvailable = true,
            )
            _chatUIState.value = _chatUIState.value.copy(chatActive = false)
            return@coroutineScope false
        }

        delay(TYPE_DELAY)
        val completionText = if (speaker == DuelSpeaker.A) streaming.question else streaming.answer
        if (completionText.isBlank()) {
            synchronized(messages) {
                messages.removeIf { it.completionId == streaming.completionId }
            }
            renderMessage(forceUpdate = true)
            _duelState.value = _duelState.value.copy(
                phase = DuelPhase.PAUSED,
                errorMessage = applicationContext.getString(R.string.ai_error),
                retryAvailable = true,
            )
            _chatUIState.value = _chatUIState.value.copy(chatActive = false)
            return@coroutineScope false
        }

        val finalUsage = calculateUsageIfNull(
            usage = lastUsage,
            questionMessageEntityList = requestMessages,
            completionText = completionText
        )
        // 必须在 copy 前把状态置为 NORMAL，否则持久化到 DB 的消息 uId 为 STREAMING，
        // 下一轮 updateStreamingPlaceholder 会按 `uId <= STREAMING` 规则把上一轮消息误删。
        streaming.uId = MessageUIState.NORMAL.value
        val finalMessage = streaming.copy(
            id = 0,
            createdAt = Date(),
            entryType = _conversation.value.entryType,
            title = _conversation.value.title,
            promptTokens = finalUsage.promptTokens,
            completionTokens = finalUsage.completionTokens,
            totalTokens = finalUsage.totalTokens,
        )
        val persistedId = messageDao.insertReplace(finalMessage).toInt()
        val persistedMessage = if (persistedId > 0) finalMessage.copy(id = persistedId) else finalMessage
        // 立刻用带真实 DB id 与 totalTokens 的持久化消息替换内存占位并刷新 UI，
        // 避免聊完当轮仍停留在 totalTokens=0 的旧占位对象上。
        updateStreamingPlaceholder(persistedMessage, forceUpdate = true)
        // 对齐单聊「消息落库后立刻写 ActivityLog」的时机：每句发言成功落库即刷新会话摘要并记账，
        // 不再依赖整个循环正常收尾（用户中途退出 / 协程取消也不会丢记录）
        try {
            onDuelTurnPersisted(finalMessage)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            "Failed to settle duel turn: ${e.message}".makeLog("AIDuelChat")
        }
        kotlin.runCatching {
            consumePoints(
                engine = requestConversation.engine,
                messageEntity = finalMessage
            )
        }
        true
    }

    private fun calculateUsageIfNull(
        usage: Usage?,
        questionMessageEntityList: List<MessageEntity>,
        completionText: String
    ): Usage {
        if (usage != null && usage.totalTokens > 0) return usage
        val promptTokens = StringUtils.calculateTokens(
            AiUtils.concatenateQuestionsAndAnswers(questionMessageEntityList)
        )
        val completionTokens = StringUtils.calculateTokens(completionText)
        return Usage(
            promptTokens = promptTokens,
            completionTokens = completionTokens,
            totalTokens = promptTokens + completionTokens
        )
    }

    private fun consumePoints(engine: com.shifenmiao.model.ai.AiEngine, messageEntity: MessageEntity) {
        if (messageEntity.totalTokens <= 0) return
        val conversation = _conversation.value.copy(engine = engine)
        if (AiUtils.isNotFree(conversation)) {
            BaseUtils.consumePointsByToken(
                messageEntity.totalTokens,
                conversation,
                desc = messageEntity.completionId
            )
        }
    }

    /**
     * 一句发言成功落库后的收尾，对齐单聊 MessageListUseCase.insertQuestionAndAnswer 的时机：
     * 先落消息，紧接着刷新会话摘要并写 Activity Log。放在这里而不是 duel loop 尾部，
     * 是为了让用户中途退出 / 协程被取消时，已产生的记录依然完整。
     */
    private suspend fun onDuelTurnPersisted(message: MessageEntity) = withContext(ioDispatcher) {
        val conversationId = _conversation.value.id
        if (conversationId.isBlank()) return@withContext

        val turns = messageDao.getMessagesByConversationId(conversationId)
            .filter { it.entryType == AIConversationEntryType.DUEL && !it.expired }
        val firstTurnText = turns.firstOrNull()?.let(::duelTurnText).orEmpty()
        val lastTurnText = duelTurnText(message)
            .ifBlank { turns.lastOrNull()?.let(::duelTurnText).orEmpty() }

        val current = _conversation.value
        val keepExistingTitle = current.titleSource == AIConversationTitleSource.MANUAL ||
            current.titleSource == AIConversationTitleSource.AI_SUMMARY
        val updated = current.copy(
            title = if (keepExistingTitle) {
                current.title
            } else {
                duelContentTitle(_duelConfig.value, firstTurnText)
            },
            lastMessagePreview = lastTurnText,
            lastUserMessagePreview = firstTurnText,
            // 有第一句发言之后才进历史中心，杜绝「0 条消息」的空会话
            historyVisible = true,
            lastActiveAt = System.currentTimeMillis(),
            messageCount = turns.size,
        )
        _conversation.value = updated
        appDatabase.conversationDao()
            .insertReplace(ConversationEntity.fromConversation(updated))
        if (!keepExistingTitle) {
            appDatabase.messageDao()
                .updateTitlesByConversationId(conversationId, updated.title)
        }
        insertDuelOperationHistoryIfNeeded()
        // 未填写自定义话题时，首轮双方各说一句后异步生成简洁主题标题，避免顶栏长段开场白跑马灯滚动
        if (turns.size == 2 && _duelConfig.value.scene.isBlank() && !keepExistingTitle) {
            requestDuelTitleSummary(
                conversationSnapshot = updated,
                firstTurnText = firstTurnText,
                secondTurnText = lastTurnText,
            )
        }
    }

    private fun requestDuelTitleSummary(
        conversationSnapshot: Conversation,
        firstTurnText: String,
        secondTurnText: String,
    ) {
        componentScope.launch(ioDispatcher) {
            val summaryTitle = runCatching {
                conversationTitleSummaryService.generateTitle(
                    conversation = conversationSnapshot,
                    userMessage = firstTurnText,
                    assistantMessage = secondTurnText,
                )
            }.getOrNull()?.takeIf { it.isNotBlank() } ?: return@launch
            if (_conversation.value.id != conversationSnapshot.id) return@launch
            applyConversationTitleSummary(summaryTitle)
            insertDuelOperationHistoryIfNeeded()
        }
    }

    override fun deleteMessage(completionId: String) {
        if (_duelState.value.running) return
        componentScope.launch(ioDispatcher) {
            val rowsDeleted = messageRepository.deleteMessagesByCompletionId(completionId)
            if (rowsDeleted <= 0) {
                makeLog { "deleteMessage: No rows were deleted" }
                return@launch
            }
            val conversationId = _conversation.value.id
            if (conversationId.isBlank()) return@launch
            synchronized(cachedMessageUiModels) { cachedMessageUiModels.clear() }
            val remaining = messageDao.getMessagesByConversationId(conversationId)
                .filter { it.entryType == AIConversationEntryType.DUEL && !it.expired }
            val current = _conversation.value
            val keepExistingTitle = current.titleSource == AIConversationTitleSource.MANUAL ||
                current.titleSource == AIConversationTitleSource.AI_SUMMARY
            val firstTurnText = remaining.firstOrNull()?.let(::duelTurnText).orEmpty()
            val lastTurnText = remaining.lastOrNull()?.let(::duelTurnText).orEmpty()
            val updated = current.copy(
                title = if (keepExistingTitle) {
                    current.title
                } else {
                    duelContentTitle(_duelConfig.value, firstTurnText.ifBlank { null })
                },
                lastMessagePreview = lastTurnText,
                lastUserMessagePreview = firstTurnText,
                historyVisible = remaining.isNotEmpty(),
                messageCount = remaining.size,
            )
            _conversation.value = updated
            appDatabase.conversationDao()
                .insertReplace(ConversationEntity.fromConversation(updated))
            if (remaining.isEmpty()) {
                _duelState.value = AIDuelState()
                runCatching { activityLogRecorder.deleteAiDuelLog(conversationId) }
            } else {
                val turnCount = remaining.count { parseTurn(it) != null }
                _duelState.value = _duelState.value.copy(
                    totalTokens = remaining.sumOf { it.totalTokens },
                    round = turnCount / 2,
                )
                runCatching { insertDuelOperationHistoryIfNeeded() }
            }
        }
    }

    private fun duelTurnText(message: MessageEntity): String =
        AIDuelConversationTitle.normalize(
            if (message.role == RoleType.USER.value) message.question else message.answer
        )

    /**
     * 写互聊 Activity Log。与 recordAiChat 用同一套规则：成功落库之后才写、按 conversationId
     * 去重覆盖、description 取开场发言、时间戳取最后一句发言的 createdAt。
     */
    private suspend fun insertDuelOperationHistoryIfNeeded() {
        val conversationId = _conversation.value.id
        if (conversationId.isBlank()) return

        val messagesAsc = withContext(ioDispatcher) {
            messageDao.getMessagesByConversationId(conversationId)
                .filter { it.entryType == AIConversationEntryType.DUEL && !it.expired }
        }
        if (messagesAsc.isEmpty()) return

        val question = messagesAsc.firstOrNull {
            it.role == RoleType.USER.value && it.question.isNotBlank()
        } ?: messagesAsc.first()
        val answer = messagesAsc.last()
        if (question.id <= 0 || answer.id <= 0) return

        activityLogRecorder.recordAiDuel(
            conversationId = conversationId,
            title = _conversation.value.title.ifBlank {
                applicationContext.getString(R.string.ai_duel_chat_title)
            },
            appTitle = _conversation.value.appTitle,
            description = duelTurnText(question),
            questionId = question.id.toString(),
            answerId = answer.id.toString(),
            completionId = answer.completionId,
            timestamp = answer.createdAt
        )
    }

    /**
     * 处理搜索结果，支持多种 API 格式
     */
    private fun processSearchResults(
        streaming: MessageEntity,
        searchResults: List<SearchCitation>?,
        searchInfo: com.shifenmiao.model.ai.SearchInfo?
    ) {
        // 只处理一次搜索结果（通常在流的开始或结束返回）
        if (streaming.searchResults.isNotBlank()) {
            return
        }

        val citations = mutableListOf<SearchCitation>()

        // 方式1: 直接从 search_results 字段获取
        searchResults?.let { results ->
            citations.addAll(results)
        }

        // 方式2: 从百度千帆的 search_info 字段获取
        searchInfo?.searchResults?.let { baiduResults ->
            citations.addAll(baiduResults.map { it.toSearchCitation() })
        }

        // 如果有搜索结果，保存到消息实体
        if (citations.isNotEmpty()) {
            val searchResult = SearchResult(
                query = "",
                citations = citations.mapIndexed { index, citation ->
                    // 确保 index 正确
                    if (citation.index == 0) {
                        citation.copy(index = index + 1)
                    } else {
                        citation
                    }
                }
            )
            streaming.searchResults = searchResult.toJson()
        }
    }

    private fun updateStreamingPlaceholder(message: MessageEntity, forceUpdate: Boolean = false) {
        synchronized(messages) {
            // 只移除未完成的 placeholder（LOADING / STREAMING / ERROR）以及同 completionId 的旧副本。
            // 已流式结束但尚未拿到 DB 自增 id 的 placeholder（uId == NORMAL, id == 0）必须保留，
            // 否则下一轮发言会把上一轮的完整消息误删。
            messages.removeIf { it.uId < MessageUIState.NORMAL.value || it.completionId == message.completionId }
            messages.add(0, message)
        }
        renderMessage(forceUpdate = forceUpdate)
    }

    private fun buildRequestMessages(
        speaker: DuelSpeaker,
    ): List<MessageEntity> {
        val turnsAsc = synchronized(messages) { messages.toList() }
            .asReversed()
            .filter { it.id > 0 || it.uId == MessageUIState.NORMAL.value }
            .mapNotNull(::parseTurn)
            .takeLast(MAX_CONTEXT_TURNS)

        if (turnsAsc.isEmpty()) {
            // 有自定义话题时直接以原话题文本作为首轮触发，避免应用界面语言的种子文案把外语话题带偏
            val initialScene = _duelConfig.value.scene.trim()
            return listOf(
                MessageEntity(
                    completionId = "seed",
                    conversationId = _conversation.value.id,
                    role = RoleType.USER.value,
                    question = initialScene.ifBlank { getSeedMessage() }
                )
            )
        }

        val result = mutableListOf<MessageEntity>()

        for (i in 0 until turnsAsc.size) {
            val (turnSpeaker, content) = turnsAsc[i]
            result += if (turnSpeaker == speaker) {
                MessageEntity(
                    completionId = "a_$i",
                    conversationId = _conversation.value.id,
                    role = RoleType.ASSISTANT.value,
                    answer = content
                )
            } else {
                MessageEntity(
                    completionId = "u_$i",
                    conversationId = _conversation.value.id,
                    role = RoleType.USER.value,
                    question = content
                )
            }
        }

        // 严格轮转下最后一条一定是对手的 user 消息；只有历史数据异常时才会走到这里。
        if (result.lastOrNull()?.role != RoleType.USER.value) {
            result += MessageEntity(
                completionId = "u_tail",
                conversationId = _conversation.value.id,
                role = RoleType.USER.value,
                question = getSeedMessage()
            )
        }

        return result
    }

    private fun buildRoundPrompt(
        languageInstruction: String,
        speaker: DuelSpeaker,
        config: AIDuelConfig,
        wrapUp: Boolean = false,
    ): String {
        val currentName = resolveSpeakerDisplayName(config, speaker)
        val opponentName = resolveSpeakerDisplayName(config, speaker.other())
        val persona = (if (speaker == DuelSpeaker.A) config.personaA else config.personaB).trim()

        return buildString {
            append(getSystemInstruction(currentName, opponentName))
            append('\n')
            append(languageInstruction)
            if (persona.isNotBlank()) {
                append("\n\n")
                append(persona)
            }
            val scene = config.scene.trim()
            if (scene.isNotBlank()) {
                append("\n\n")
                append(applicationContext.getString(R.string.ai_duel_scene_prompt, scene))
            }
            if (wrapUp) {
                append("\n\n")
                append(getWrapUpInstruction())
            }
        }
    }

    private fun resolveSpeakerDisplayName(config: AIDuelConfig, speaker: DuelSpeaker): String {
        return when (speaker) {
            DuelSpeaker.A -> {
                config.roleNameA.ifBlank {
                    config.promptNameA.ifBlank { applicationContext.getString(R.string.ai_duel_speaker_a) }
                }
            }

            DuelSpeaker.B -> {
                config.roleNameB.ifBlank {
                    config.promptNameB.ifBlank { applicationContext.getString(R.string.ai_duel_speaker_b) }
                }
            }
        }
    }

    /** 「A × B」只描述本场两个参与方，用作历史 badge / 顶栏，不是会话内容标题。 */
    private fun buildDuelPairLabel(config: AIDuelConfig): String {
        val nameA = resolveSpeakerDisplayName(config, DuelSpeaker.A)
        val nameB = resolveSpeakerDisplayName(config, DuelSpeaker.B)
        return applicationContext.getString(R.string.ai_duel_title_format, nameA, nameB)
    }

    /** 会话内容标题：话题 > 第一句发言 > 功能名，规则集中在 [AIDuelConversationTitle]。 */
    private fun duelContentTitle(config: AIDuelConfig, firstMessage: String?): String =
        AIDuelConversationTitle.resolve(
            scene = config.scene,
            firstMessage = firstMessage,
            fallbackTitle = applicationContext.getString(R.string.ai_duel_chat_title),
        )

    private fun validateDuelConfigForStart(config: AIDuelConfig): Int? {
        return when {
            config.engineA == null || config.engineB == null -> {
                R.string.ai_duel_error_model_not_selected
            }

            else -> null
        }
    }

    /**
     * 在启动 duel 前对双方人设、角色名进行敏感词检测。
     * - 远端开关未启用 → 返回 null (放行)
     * - 命中 → 返回 [SensitiveWordCheckOutcome.Hit] (调用方负责拦截)
     * - 网络/接口异常 → 返回 null (fail-open, 放行)
     */
    private suspend fun checkDuelInputsForSensitiveWords(
        config: AIDuelConfig,
        scene: String,
    ): SensitiveWordCheckOutcome.Hit? {
        if (RemoteConfigStorage.getRemoteConfig().enableAgentSensitiveCheck != true) return null
        val fields = buildList {
            if (config.personaA.isNotBlank()) {
                add(SensitiveWordCheckField(key = "personaA", text = config.personaA))
            }
            if (config.personaB.isNotBlank()) {
                add(SensitiveWordCheckField(key = "personaB", text = config.personaB))
            }
            if (config.roleNameA.isNotBlank()) {
                add(SensitiveWordCheckField(key = "roleNameA", text = config.roleNameA))
            }
            if (config.roleNameB.isNotBlank()) {
                add(SensitiveWordCheckField(key = "roleNameB", text = config.roleNameB))
            }
            if (config.scene.isNotBlank()) {
                add(SensitiveWordCheckField(key = "scene", text = config.scene))
            }
        }
        if (fields.isEmpty()) return null
        return when (val outcome = sensitiveWordChecker.check(scene = scene, fields = fields)) {
            is SensitiveWordCheckOutcome.Hit -> outcome
            else -> null
        }
    }

    private fun parseTurn(message: MessageEntity): Pair<DuelSpeaker, String>? {
        // 旧版本会把网络错误文案落成一条普通消息；重放时不能再当成发言喂给对方。
        if (message.finishReason.startsWith("error:") || message.expired) return null
        val isSpeakerA = message.role == RoleType.USER.value
        val speaker = if (isSpeakerA) DuelSpeaker.A else DuelSpeaker.B
        val text = if (isSpeakerA) message.question else message.answer
        if (text.isBlank()) return null
        return speaker to stripLegacySpeakerPrefix(text).trim()
    }

    private fun stripLegacySpeakerPrefix(text: String): String {
        return when {
            text.startsWith("【A】") -> text.removePrefix("【A】").trimStart()
            text.startsWith("【B】") -> text.removePrefix("【B】").trimStart()
            text.startsWith("A：") -> text.removePrefix("A：").trimStart()
            text.startsWith("B：") -> text.removePrefix("B：").trimStart()
            text.startsWith("A:") -> text.removePrefix("A:").trimStart()
            text.startsWith("B:") -> text.removePrefix("B:").trimStart()
            else -> text
        }
    }

    fun onDestroy() {
        duelJob?.cancel()
        duelJob = null
        fetchJob?.cancel()
        fetchJob = null
    }
}
