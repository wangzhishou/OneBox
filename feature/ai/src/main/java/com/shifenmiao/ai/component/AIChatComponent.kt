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
import com.shifenmiao.ai.BuildConfig
import com.shifenmiao.ai.agent.AgentLoopExecutor
import com.shifenmiao.ai.agent.callback.NavigationRequest
import com.shifenmiao.ai.agent.callback.ToolCallbackRouter
import com.shifenmiao.ai.agent.tool.ConversationToolPolicyRepository
import com.shifenmiao.ai.agent.tool.InteractiveToolRuntime
import com.shifenmiao.ai.agent.tool.AgentToolRegistry
import com.shifenmiao.ai.agent.tool.ToolBindingRepository
import com.shifenmiao.ai.context.ContextCompactor
import com.shifenmiao.ai.agent.ToolCallRecord
import com.shifenmiao.ai.error.AiChatError
import com.shifenmiao.ai.error.AiChatErrorFactory
import com.shifenmiao.ai.logic.ChatInputComponent
import com.shifenmiao.ai.mediator.MessageRemoteMediator
import com.shifenmiao.ai.request.OnDeviceLlmService
import com.wanbaohe.ai.request.AiProviderCapabilities
import com.shifenmiao.ai.memory.ConversationMemoryPolicyRepository
import com.shifenmiao.ai.memory.MemoryRepository
import com.shifenmiao.ai.model.MessageUiModel
import com.shifenmiao.ai.prompt.PromptManager
import com.shifenmiao.ai.prompt.SystemPromptRepository
import com.shifenmiao.ai.repository.ConversationRepository
import com.shifenmiao.ai.repository.MessageRepository
import com.shifenmiao.ai.service.ConversationTitleSummaryService
import com.shifenmiao.ai.service.PromptAssemblyService
import com.shifenmiao.ai.service.PromptTemplateToolService
import com.shifenmiao.ai.skill.SkillRepository
import com.shifenmiao.ai.upload.AttachmentContentResolver
import com.shifenmiao.ai.upload.FileUploadRouter
import com.shifenmiao.ai.usecase.MessageListUseCase
import com.shifenmiao.ai.utils.AiUtils
import com.shifenmiao.ai.utils.AttachmentPayloadUtils
import com.shifenmiao.base.utils.ActionUtils
import com.shifenmiao.common.ai.report.AiContentReport
import com.shifenmiao.common.ai.report.AiContentReportReason
import com.shifenmiao.common.ai.report.AiContentReportRepository
import com.shifenmiao.common.ai.report.AiContentType
import com.shifenmiao.common.manager.AIEngineCatalogManager
import com.shifenmiao.common.manager.AIEngineManager
import com.shifenmiao.common.manager.AIEngineSyncManager
import com.shifenmiao.core.R
import com.shifenmiao.database.AppDatabase
import com.shifenmiao.database.ai.entity.MessageEntity
import com.shifenmiao.database.image.dao.ImageDao
import com.shifenmiao.database.utils.DataBaseUtils
import com.shifenmiao.model.Source
import com.shifenmiao.model.ai.ChatPrompt
import com.shifenmiao.network.api.ApiService
import com.shifenmiao.network.utils.NetworkUtils
import com.wanbaohe.a2ui.catalog.A2uiRenderProvider
import com.wanbaohe.ai.agent.di.AgentIntelligenceServices
import com.shifenmiao.model.ai.AttachedMedia
import com.shifenmiao.model.ai.AIChatMode
import com.shifenmiao.model.ai.AiModel
import com.shifenmiao.model.ai.ContentType
import com.shifenmiao.model.ai.AiRequestProtocol
import com.shifenmiao.model.ai.Conversation
import com.shifenmiao.model.ai.resolveChatMode
import com.shifenmiao.model.ai.MessageUIState
import com.shifenmiao.model.ai.RoleType
import com.shifenmiao.model.ai.ToolDefinition
import com.shifenmiao.model.ai.tool.ToolPolicyMode
import com.shifenmiao.model.ai.Usage
import com.shifenmiao.model.ai.event.MainClickEvent
import com.shifenmiao.model.ai.event.MainClickEventFrom
import com.shifenmiao.model.ai.event.MainShowType
import com.shifenmiao.model.ai.unified.LlmStreamEvent
import com.shifenmiao.model.event.AppEventBus
import com.shifenmiao.model.state.PageState
import com.shifenmiao.model.user.event.VerifyContactEvent
import com.shifenmiao.storage.AIChatStorage
import com.shifenmiao.storage.AppSharedStorage
import com.shifenmiao.storage.TokenStorage
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.domain.resource.ResourceManager
import com.t8rin.logger.makeLog
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Date

open class AIChatComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted conversationParams: Conversation,
    @Assisted private val interactionOwnerId: String,
    @Assisted private val ownsInteractiveRuntimeLifecycle: Boolean,
    dispatchersHolder: DispatchersHolder,
    resourceManager: ResourceManager,
    val appDatabase: AppDatabase,
    private val apiService: ApiService,
    private val aiContentReportRepository: AiContentReportRepository,
    aiEngineManager: AIEngineManager,
    aiEngineCatalogManager: AIEngineCatalogManager,
    aiEngineSyncManager: AIEngineSyncManager,
    promptManager: PromptManager,
    conversationRepository: ConversationRepository,
    messageRepository: MessageRepository,
    private val messageRemoteMediator: MessageRemoteMediator,
    private val agentLoopExecutor: AgentLoopExecutor,
    private val interactiveToolBridge: InteractiveToolRuntime,
    private val globalToolUiHost: GlobalToolUiHost,
    private val toolBindingRepository: ToolBindingRepository,
    private val agentToolRegistry: AgentToolRegistry,
    private val agentLoopInterceptors: Set<@JvmSuppressWildcards AgentLoopInterceptor>,
    private val conversationToolPolicyRepository: ConversationToolPolicyRepository,
    private val promptTemplateToolService: PromptTemplateToolService,
    private val conversationMemoryPolicyRepository: ConversationMemoryPolicyRepository,
    private val memoryRepository: MemoryRepository,
    private val skillRepository: SkillRepository,
    private val fileUploadRouter: FileUploadRouter,
    private val attachmentContentResolver: AttachmentContentResolver,
    private val systemPromptRepository: SystemPromptRepository,
    private val conversationTitleSummaryService: ConversationTitleSummaryService,
    private val contextCompactor: ContextCompactor,
    private val onDeviceLlmService: OnDeviceLlmService,
    private val agentIntelligenceServices: AgentIntelligenceServices,
    @ApplicationContext private val appContext: Context,
    messageListUseCase: MessageListUseCase,
    a2uiRenderProvider: A2uiRenderProvider,
    chatInputComponentFactory: ChatInputComponent.Factory,
    private val imageDao: ImageDao
) : AIChatBaseComponent(
    componentContext,
    conversationParams,
    dispatchersHolder,
    resourceManager,
    aiEngineManager,
    aiEngineCatalogManager,
    aiEngineSyncManager,
    appContext,
    messageListUseCase,
    promptManager,
    conversationRepository,
    messageRepository,
    a2uiRenderProvider,
) {
    val chatInputComponent = chatInputComponentFactory(componentContext)
    private val toolCallbackRouter = ToolCallbackRouter(_conversation.value.id, componentContext)

    private val sharedState = ChatSharedState(
        _conversation = _conversation,
        _chatUIState = _chatUIState,
        _questionMessageEntity = _questionMessageEntity,
        _answerMessageEntity = _answerMessageEntity,
        messages = messages,
        componentScope = componentScope,
        ioDispatcher = ioDispatcher,
        applicationContext = appContext
    )

    private val streamContentProcessor = StreamContentProcessor(
        sharedState = sharedState,
        aiEngineCatalogManager = aiEngineCatalogManager,
        onStreamIdleTimeout = { onStreamIdleTimeout() }
    )

    private val attachmentUploadCoordinator = AttachmentUploadCoordinator(
        fileUploadRouter = fileUploadRouter,
        attachmentContentResolver = attachmentContentResolver,
        imageDao = imageDao,
        sharedState = sharedState,
        chatInputComponent = chatInputComponent,
        onProgressStateChanged = { uri, state ->
            componentScope.launch(Dispatchers.Main) {
                chatInputComponent.updateAttachmentState(uri, state)
            }
        }
    )

    private val messagePersistenceWorker = MessagePersistenceWorker(
        messageListUseCase = messageListUseCase,
        conversationTitleSummaryService = conversationTitleSummaryService,
        appDatabase = appDatabase,
        sharedState = sharedState,
        streamContentProcessor = streamContentProcessor,
        attachmentUploadCoordinator = attachmentUploadCoordinator
    )

    private val agentToolCallState = MutableStateFlow<AgentToolCallUIState>(AgentToolCallUIState.Idle)
    private var resolveAgentLoopIteration: () -> Int = { 0 }
    private var resolveAgentLoopMaxIterations: () -> Int = { 0 }

    /** 取消确认弹窗状态：仅在 chatActive 时触发，防止误操作中断已生成内容 */
    private val _showCancelConfirmDialog = MutableStateFlow(false)
    val showCancelConfirmDialog: StateFlow<Boolean> get() = _showCancelConfirmDialog

    /** 记录取消确认是否由返回键触发，随组件生命周期保存，避免页面重组或配置变更丢失退出意图 */
    private var pendingExitOnCancel: Boolean = false

    private val toolExecutionUiBridge: ToolExecutionUiBridge = AIChatToolUiCoordinator(
        state = agentToolCallState,
        iterationProvider = { resolveAgentLoopIteration() },
        maxIterationsProvider = { resolveAgentLoopMaxIterations() }
    )

    private val toolConfigResolver = ToolConfigResolver(
        resolveBoundToolNames = { resolveBoundToolNames() },
        conversationToolPolicyRepository = conversationToolPolicyRepository,
        promptTemplateToolService = promptTemplateToolService,
        agentToolRegistry = agentToolRegistry,
        toolBindingRepository = toolBindingRepository,
        conversationMemoryPolicyRepository = conversationMemoryPolicyRepository,
        conversationProvider = { _conversation.value },
    )

    private val promptAssemblyService = PromptAssemblyService(
        agentLoopExecutor = agentLoopExecutor,
        toolConfigResolver = toolConfigResolver,
        systemPromptRepository = systemPromptRepository,
        agentToolRegistry = agentToolRegistry,
        memoryRepository = memoryRepository,
        skillRepository = skillRepository,
        capabilityMapProvider = agentIntelligenceServices.capabilityMapProvider,
        toolPreRouter = agentIntelligenceServices.toolPreRouter,
    )

    private val agentLoopRunner = AgentLoopRunner(
        agentLoopExecutor = agentLoopExecutor,
        agentToolRegistry = agentToolRegistry,
        promptAssemblyService = promptAssemblyService,
        contextCompactor = contextCompactor,
        contentReader = { path -> attachmentContentResolver.readContentFromPath(path) },
        imageDao = imageDao,
        streamCollector = { flow, pendingQuestionMessages, watchdogReason ->
            val generation = chatGeneration.get()
            streamContentProcessor.startStreamWatchdog(reason = watchdogReason)
            try {
                flow.collect { streamEvent ->
                    processingMutex.withLock {
                        handleLlmEvent(
                            streamEvent = streamEvent,
                            questionMessageEntityList = pendingQuestionMessages,
                            draft = activeStreamDraft,
                            generation = generation,
                            agentFollowUp = true,
                        )
                    }
                }
            } finally {
                streamContentProcessor.stopStreamWatchdog()
            }
        },
        remoteRequestProvider = { conversation, request ->
            messageRemoteMediator.fetchWithDirectRequest(conversation, request)
        },
        applicationContext = appContext,
        agentLoopInterceptors = agentLoopInterceptors,
        taskPlanStore = agentIntelligenceServices.taskPlanStore,
    )

    private val agentLoopOrchestrator = AgentLoopOrchestrator(
        agentLoopExecutor = agentLoopExecutor,
        interactiveToolBridge = interactiveToolBridge,
        globalToolUiHost = globalToolUiHost,
        agentToolRegistry = agentToolRegistry,
        conversationToolPolicyRepository = conversationToolPolicyRepository,
        conversationMemoryPolicyRepository = conversationMemoryPolicyRepository,
        toolConfigResolver = toolConfigResolver,
        toolCallbackRouter = toolCallbackRouter,
        sharedState = sharedState,
        streamContentProcessor = streamContentProcessor,
        agentToolCallStatus = agentToolCallState,
        toolUiCoordinator = toolExecutionUiBridge,
        interactionOwnerId = interactionOwnerId,
        ownsInteractiveRuntimeLifecycle = ownsInteractiveRuntimeLifecycle,
        promptAssemblyService = promptAssemblyService,
        agentLoopRunner = agentLoopRunner,
        taskPlanStore = agentIntelligenceServices.taskPlanStore,
        onAgentLoopCompletion = { toolCallsChainJson, questionMessages ->
            messagePersistenceWorker.calculateUsageIfNull(null, questionMessages)
            messagePersistenceWorker.onChatCompletionEnd(
                toolCallsChainJson = toolCallsChainJson,
                startQuestionTime = streamContentProcessor.startQuestionTime,
                fallbackQuestion = questionMessages
                    .lastOrNull { it.role == RoleType.USER.value }
                    ?.question.orEmpty(),
                // 续跑没有新草稿，这里通常为 null；显式带上句柄与直走路径保持一致。
                draft = activeStreamDraft
            )
        },
    )

    init {
        resolveAgentLoopIteration = { agentLoopOrchestrator.currentIteration() }
        resolveAgentLoopMaxIterations = { agentLoopOrchestrator.currentMaxIterations() }

        _chatUIState.value = _chatUIState.value.copy(
            showAvatar = true,
            showTokens = true
        )

        componentContext.lifecycle.doOnDestroy {
            onDestroy()
        }

        messagePersistenceWorker.setTitleSummaryCallback { title ->
            applyConversationTitleSummary(title)
        }

        componentScope.launch {
            combine(
                interactiveToolBridge.confirmationRequest,
                interactiveToolBridge.questionRequest
            ) { confirmationRequest, questionRequest ->
                confirmationRequest to questionRequest
            }
                .collectLatest { (confirmationRequest, questionRequest) ->
                    agentLoopOrchestrator.onInteractiveRequestChanged(
                        confirmationRequest = confirmationRequest,
                        questionRequest = questionRequest
                    )
                }
        }

        componentScope.launch {
            AppSharedStorage.isExpandedReasoningChat.collectLatest {
                streamContentProcessor.invalidateMessageCache()
                streamContentProcessor.renderMessage(forceUpdate = true)
            }
        }

        observeNavigationRequests()
    }

    private var observeMessagesJob: kotlinx.coroutines.Job? = null

    val messageUiModels: StateFlow<List<MessageUiModel>> get() = streamContentProcessor.messageUiModels
    val agentToolCallStatus: StateFlow<AgentToolCallUIState> get() = agentToolCallState
    val toolCenterUiState: StateFlow<ToolCenterUiState> get() = agentLoopOrchestrator.toolCenterUiState
    val chatMode: StateFlow<AIChatMode> get() = AIChatStorage.chatMode

    fun setChatMode(mode: AIChatMode) {
        AIChatStorage.saveChatMode(mode)
    }

    private var questionMessageEntityList: MutableList<MessageEntity> = mutableListOf()
    val messageDao = appDatabase.messageDao()

    /**
     * 当前回合的草稿句柄，供 Agent Loop 续轮的公共 streamCollector 读取。
     *
     * 句柄按回合持有；旧回合退出时只有在它还指向自己时才清空，
     * 不会误清新回合的句柄。
     */
    @Volatile
    private var activeStreamDraft: MessagePersistenceWorker.StreamDraft? = null

    companion object {
        @Volatile
        private var hasScheduledTaskCleanup = false

        const val ACTIVE_CHAT_MESSAGE_LIMIT = StreamContentProcessor.ACTIVE_CHAT_MESSAGE_LIMIT
    }

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            conversation: Conversation,
            interactionOwnerId: String,
            ownsInteractiveRuntimeLifecycle: Boolean
        ): AIChatComponent
    }

    private fun observeNavigationRequests() {
        componentScope.launch(ioDispatcher) {
            toolCallbackRouter.navigationRequests.collect { request ->
                when (request) {
                    is NavigationRequest.ToolCall -> {
                        agentLoopOrchestrator.handleToolCallbackRequest(request)
                    }
                    is NavigationRequest.ScreenNavigation -> {
                        agentLoopOrchestrator.handleScreenNavigationRequest(request)
                    }
                    is NavigationRequest.OpenScreen -> {
                        agentLoopOrchestrator.handleOpenScreenRequest(request)
                    }
                }
            }
        }
    }

    override fun initReady() {
        maybeCleanupOldToolTasks()
        loadMessages()
    }

    /**
     * 空态引导进入 AI 助手 Tab：全局单例组件不走导航参数构造，
     * 由调用方把引导会话参数应用进来——开启新会话并把填充词预填到输入框
     * （template 仅作填充词，置空避免发送时重复拼接）。
     * 不传系统 prompt：Agent 工作模式根据输入文案自行发现并使用工具。
     */
    override fun stopActiveTurnForConversationSwitch() {
        chatGeneration.incrementAndGet()
        streamContentProcessor.stopStreamWatchdog()
        streamContentProcessor.stopTypewriter()
        streamTimeoutByWatchdog = false
        agentLoopOrchestrator.beginShutdown()
        fetchJob?.cancel()
        fetchJob = null
        _chatUIState.value = _chatUIState.value.copy(chatActive = false)
    }

    fun startGuidedConversation(guide: Conversation) {
        componentScope.launch {
            stopActiveTurnForConversationSwitch()
            val fillIn = guide.template?.trim().orEmpty()
            clearMessages()
            // 引导会话也是全新会话：与 changeConversationId 共用同一套重置，
            // 统计/预览不沿用上一个会话。
            _conversation.value = _conversation.value.resetForNewConversation(
                newId = Date().time.toString(),
                newTitle = guide.title,
            ).copy(template = null)
            clearCurrentQuestionAndAnswer()
            loadMessages()
            hideHistory()
            hideFailureUI()
            if (fillIn.isNotEmpty()) {
                chatInputComponent.onInputTextChange(fillIn)
            }
        }
    }

    private fun maybeCleanupOldToolTasks() {
        if (hasScheduledTaskCleanup) return
        synchronized(AIChatComponent::class.java) {
            if (hasScheduledTaskCleanup) return
            hasScheduledTaskCleanup = true
        }
        componentScope.launch(ioDispatcher) {
            runCatching { agentLoopExecutor.taskManager.cleanupOldTasks() }
                .onFailure {
                    "cleanupOldToolTasks failed: ${it.message}".makeLog("AIChatComponent")
                }
        }
    }


    fun refreshToolCenter() = agentLoopOrchestrator.refreshToolCenter()

    fun setToolMode(toolName: String, mode: ToolPolicyMode) =
        agentLoopOrchestrator.setToolMode(toolName, mode)

    fun setToolsMode(toolNames: List<String>, mode: ToolPolicyMode) =
        agentLoopOrchestrator.setToolsMode(toolNames, mode)

    fun setMemoryEnabled(enabled: Boolean) =
        agentLoopOrchestrator.setMemoryEnabled(enabled)

    fun setSkillsEnabled(enabled: Boolean) =
        agentLoopOrchestrator.setSkillsEnabled(enabled)

    fun pushPromptToRemote(
        onSuccess: () -> Unit = {},
        onFailure: (String) -> Unit = {},
    ) {
        val currentConversation = _conversation.value
        val promptId = currentConversation.promptId
            ?: currentConversation.entryRefId?.toIntOrNull()
        if (promptId == null || promptId <= 0) {
            onFailure(getString(R.string.prompt_push_failed))
            return
        }
        componentScope.launch(Dispatchers.IO) {
            val localPromptEntity = appDatabase.chatPromptDao().getPromptById(promptId)
            if (localPromptEntity == null) {
                withContext(Dispatchers.Main) {
                    onFailure(getString(R.string.prompt_push_failed))
                }
                return@launch
            }
            val prompt = DataBaseUtils.promptEntityToPrompt(localPromptEntity)
            // documentId 是 Strapi v5 稳定定位符，优先带上；数字 id 重发后可能已失效
            val requestPrompt = prompt.copy(
                id = localPromptEntity.remoteId ?: promptId,
                documentId = localPromptEntity.documentId ?: prompt.documentId,
            )
            val response = NetworkUtils.safeApiCall {
                apiService.updatePrompt(requestPrompt)
            }
            if (response != null) {
                if (response.isSuccessful) {
                    response.body()?.let {
                        val entity = DataBaseUtils.promptToPromptEntity(it.data, source = Source.REMOTE)
                        appDatabase.chatPromptDao().upsertRemotePrompt(entity)
                        _conversation.value = _conversation.value.copy(
                            prompt = it.data.prompt.orEmpty(),
                            title = it.data.title.orEmpty(),
                        )
                    }
                    withContext(Dispatchers.Main) { onSuccess() }
                } else {
                    var errorMsg: String? = null
                    NetworkUtils.handleErrorResponse(
                        response,
                        onFriendlyErrorTip = { message ->
                            errorMsg = message
                        }
                    )
                    withContext(Dispatchers.Main) {
                        onFailure(errorMsg ?: getString(R.string.prompt_push_failed))
                    }
                }
            } else {
                withContext(Dispatchers.Main) {
                    onFailure(getString(R.string.prompt_push_failed))
                }
            }
        }
    }

    private suspend fun buildRequestTools(userQuery: String = ""): List<ToolDefinition>? =
        agentLoopOrchestrator.buildRequestTools(userQuery)

    private fun logAgentTrace(message: String) {
        if (BuildConfig.DEBUG) {
            message.makeLog("AgentTrace")
        }
    }

    protected open suspend fun resolveBoundToolNames(): Set<String>? = null

    private fun observeMessages() {
        observeMessagesJob?.cancel()
        observeMessagesJob = componentScope.launch(ioDispatcher) {
            try {
                messageDao.getMessagesFlowPaged(_conversation.value.id, limit = ACTIVE_CHAT_MESSAGE_LIMIT).catch { e ->
                    showFailureUI(e.message)
                }.collectLatest { messageList ->
                    if (messageList.isEmpty()) {
                        if (_chatUIState.value.chatActive) return@collectLatest
                        markPageReady()
                        return@collectLatest
                    }
                    if (_chatUIState.value.chatActive) return@collectLatest

                    // messages 与 messageList 均为"最新在前", 指纹必须取最新一条(first):
                    // 用 last()(最旧一条) 会在消息数达到 LIMIT 后永久相等, DB 更新被永久跳过
                    val oldFingerprint = synchronized(messages) {
                        if (messages.isEmpty()) "" else "${messages.size}_${messages.first().completionId}"
                    }
                    val newFingerprint = "${messageList.size}_${messageList.first().completionId}"
                    if (oldFingerprint == newFingerprint) return@collectLatest

                    synchronized(messages) {
                        messages.clear()
                        messages.addAll(messageList)
                    }
                    streamContentProcessor.invalidateMessageCache()
                    streamContentProcessor.renderMessage(forceUpdate = true)
                    _chatUIState.value = _chatUIState.value.copy(
                        pageState = PageState.IDLE,
                        showMessageLimitNotice = messageList.size >= ACTIVE_CHAT_MESSAGE_LIMIT
                    )
                }
            } catch (e: Exception) {
                showFailureUI(
                    e.message ?: applicationContext.getString(R.string.ai_chat_failed_to_load_messages)
                )
            }
        }
    }

    override fun loadMessages() {
        if (_conversation.value.id.isNotEmpty()) {
            // 先修上次进程被杀留下的流式草稿（补「已中断」标记），再开始观察消息流，
            // 避免用户首先看到一条没有下文的空气泡。
            componentScope.launch(ioDispatcher) {
                messagePersistenceWorker.recoverInterruptedStreamDrafts(_conversation.value.id)
            }
            observeMessages()
        } else {
            "loadMessages skipped: conversation id is empty".makeLog("AIChatComponent")
        }
    }

    override fun clearMessages() {
        synchronized(messages) {
            messages.clear()
        }
        streamContentProcessor.clearAll()
    }

    @Synchronized
    fun startChatWithStreaming(
        messageContent: String,
        templateContent: String = getTemplateContent(),
        attachments: List<AttachedMedia> = emptyList(),
        enableReasoning: Boolean? = null,
        systemPromptOverride: String? = null,
        excludeCompletionId: String? = null,
        replayToolHistory: String = "",
        onNext: () -> Unit = {}
    ) {
        if (excludeCompletionId != null && fetchJob?.isActive == true) return
        if (!_conversation.value.engine.hasAvailableChatRoute()) {
            ActionUtils.showToast(R.string.ai_chat_engine_unavailable_toast)
            return
        }
        if (!validateChatContent(messageContent, templateContent, attachments)) {
            return
        }
        streamContentProcessor.startQuestionTime = System.currentTimeMillis()
        val requestChatMode = _conversation.value.resolveChatMode(AIChatStorage.chatMode.value)
        // P1 #6: 自增代际号, 让本次 launch 知道自己是不是"当前最新".
        val myGeneration = chatGeneration.incrementAndGet()
        val newJob = componentScope.launch(ioDispatcher, start = kotlinx.coroutines.CoroutineStart.LAZY) {
            val effectiveReasoningEnabled = enableReasoning
                ?: (_conversation.value.engine.model.canReasoning && AIChatStorage.isEnableReasoning.value)
            val mutableMessageContent = templateContent.trim() + messageContent.trim()
            val turnMessages = prepareQuestionMessages(
                messageContent = mutableMessageContent,
                attachments = attachments,
                excludeCompletionId = excludeCompletionId
            )
            if (!validateUserCanChat(turnMessages) || chatGeneration.get() != myGeneration) return@launch
            questionMessageEntityList = turnMessages
            val currentQuestionEntity = turnMessages
                .lastOrNull { it.role == RoleType.USER.value }
                ?.copy()
                ?: return@launch
            onNext()
            prepareUIForChat(currentQuestionEntity)
            if (replayToolHistory.isNotBlank()) {
                sharedState.updateAnswerMessage { it.copy(toolCalls = replayToolHistory) }
            }
            try {
                executeStreamingChat(
                    questionMessageEntityList = turnMessages,
                    attachments = attachments,
                    enableReasoning = effectiveReasoningEnabled,
                    systemPromptOverride = systemPromptOverride,
                    generation = myGeneration,
                    replaceCompletionId = excludeCompletionId,
                    replayToolHistory = replayToolHistory,
                    chatMode = requestChatMode,
                )
            } finally {
                // P1 #6: 只有当本协程仍是"最新一代"时, 才清 chatActive.
                // 避免前序被覆盖的旧 job 结束时把后续 job 的 UI 状态误杀.
                if (chatGeneration.get() == myGeneration) {
                    _chatUIState.value = _chatUIState.value.copy(chatActive = false)
                }
            }
        }
        // P1 #6: 主动 cancel 旧 job, 释放网络/DB 资源, 避免新旧 job 并发改写
        // _answerMessageEntity / _conversation / DB. 旧引用也写入 fetchJob 保持向后兼容.
        // 旧 job 取消时, 其父 coroutine (executeStreamingChat) 会立刻进入 catch (CancellationException),
        // 但 [AgentLoopExecutor.executeBatchedToolCalls] 内部的
        //   coroutineScope { async { executeSingleToolCall(...) }.awaitAll() }
        // 是 structured concurrency: 取消信号会传播到子协程, 但子协程要到达下一个 suspension
        // point 才会真正取消. 在这之间的 race window 内, 工具仍可能完成.
        // P1 review M1: 先置 shutdown 标记再 cancel — 窗口内完成的工具结果由执行器侧
        // persistCallbacks 落 DB, onToolCompleted 跳过 live state 修改, 避免与旧 job
        // catch 块 (persistInterruptedChat) 对同一 entity 形成并发读写.
        agentLoopOrchestrator.beginShutdown()
        fetchJob?.cancel()
        fetchJob = newJob
        newJob.start()
    }

    private fun validateChatContent(messageContent: String, templateContent: String, attachments: List<AttachedMedia> = emptyList()): Boolean {
        return messageContent.trim().isNotEmpty() || templateContent.trim().isNotEmpty() || attachments.isNotEmpty()
    }

    private fun MessageEntity.isValidHistoryContextMessage(): Boolean {
        if (expired) return false
        if (uId != MessageUIState.NORMAL.value) return false

        return when (role) {
            RoleType.USER.value -> {
                question.isNotBlank() || attachmentsJson.isNotBlank() || contentType != ContentType.TEXT.value
            }
            RoleType.ASSISTANT.value -> {
                answer.isNotBlank() || reasoningContent.isNotBlank() || toolCalls.isNotBlank()
            }
            else -> {
                question.isNotBlank() || answer.isNotBlank() || reasoningContent.isNotBlank()
            }
        }
    }

    private fun prepareQuestionMessages(
        messageContent: String,
        attachments: List<AttachedMedia> = emptyList(),
        excludeCompletionId: String? = null
    ): MutableList<MessageEntity> {
        val questionMessageEntityList = mutableListOf<MessageEntity>()
        val historySnapshot = synchronized(messages) { messages.toList() }
        questionMessageEntityList.addAll(
            historySnapshot.reversed().filter {
                it.isValidHistoryContextMessage() &&
                    (excludeCompletionId == null || it.completionId != excludeCompletionId)
            }
        )
        val entity = MessageEntity(
            completionId = "${Date().time}${System.nanoTime()}${(1000..9999).random()}",
            question = messageContent,
            conversationId = _conversation.value.id,
            contentType = if (attachments.isEmpty()) ContentType.TEXT.value else ContentType.MIXED.value,
            requestProtocol = _conversation.value.engine.requestProtocol.name
        )
        if (attachments.isNotEmpty()) {
            entity.attachmentsJson = attachmentUploadCoordinator.serializeAttachmentsJson(attachments)
        }
        questionMessageEntityList.add(entity)
        return questionMessageEntityList
    }

    private fun validateUserCanChat(questionMessageEntityList: List<MessageEntity>): Boolean {
        if (AiUtils.canProxy(_conversation.value)) {
            // 统一内核门控（覆盖发送、重试、重生成、A2UI 提交、Agent 自动发送）：
            // 未登录优先拉起登录，避免误弹「积分不足去充值」。
            if (!TokenStorage.isLogin()) {
                ActionUtils.showToast(R.string.login_first)
                ActionUtils.showLogin(source = "AIChatComponent")
                return false
            }
            // 自有代理引擎要求先完成联系方式验证(邮箱/手机), 未验证弹引导, 由服务端二期兜底
            if (!TokenStorage.isVerified()) {
                ActionUtils.showToast(R.string.verify_contact_ai_desc)
                AppEventBus.emit(VerifyContactEvent(source = "AIChatComponent"))
                return false
            }
        }
        if (!AiUtils.canChat(_conversation.value, questionMessageEntityList)) {
            ActionUtils.showToast(R.string.no_points)
            AppEventBus.emit(
                MainClickEvent(
                    from = MainClickEventFrom.AI_START_CHAT,
                    type = MainShowType.BUY_COFFEE
                )
            )
            return false
        }
        return true
    }

    private fun prepareUIForChat(questionEntity: MessageEntity) {
        showLoadingUI()
        updateCurrentAnswerAndQuestion(questionEntity)
        streamContentProcessor.updatePlaceHolderMessage(forceUpdate = true)
    }

    private suspend fun renderErrorUIForChat(
        error: AiChatError,
        questionMessageEntityList: List<MessageEntity>? = null,
        draft: MessagePersistenceWorker.StreamDraft? = null,
        skipPoints: Boolean = true
    ) {
        messagePersistenceWorker.renderErrorUIForChat(
            error = error,
            questionMessageEntityList = questionMessageEntityList,
            reasoningTime = streamContentProcessor.reasoningTime,
            skipPoints = skipPoints,
            draft = draft
        )
    }

    private val processingMutex = kotlinx.coroutines.sync.Mutex()

    /**
     * P0 #11: 标记当前 fetchJob 取消是否由 watchdog 空闲超时触发.
     *
     * 设 true 后, [executeStreamingChat] 的 catch 块会把原本走
     * "interrupted" 路径 (persistInterruptedChat, 拼上"已中断"后缀)
     * 改成走 "error" 路径 (renderErrorUIForChat, 覆盖为"网络超时"提示).
     * 同时 [onStreamIdleTimeout] 不再自行 renderErrorUIForChat, 避免
     * 与 catch 块对同一 _answerMessageEntity 双重写 + 双重 DB insert.
     */
    @Volatile
    private var streamTimeoutByWatchdog = false

    /**
     * P1 #6: 单调递增的 chat 代际号, 用于协调"快速连发场景下前序 job 误杀后续 job UI 状态".
     *
     * 旧实现: [fetchJob] 是单 var, 新的 launch 覆盖旧引用, 旧 job 的 finally
     * 块 (清 chatActive=false) 与新 job 的 chatActive=true 形成竞态 — 前序 job
     * 结束时把后续 job 的 UI 状态也"误杀"成 false.
     *
     * 新实现: 每次 [startChatWithStreaming] 触发时自增 generation, 外层 finally
     * 仅在 generation 仍是最新时清 chatActive. 同时主动 cancel 旧 job, 避免资源泄漏.
     */
    private val chatGeneration = java.util.concurrent.atomic.AtomicInteger(0)

    private suspend fun executeStreamingChat(
        questionMessageEntityList: List<MessageEntity>,
        attachments: List<AttachedMedia> = emptyList(),
        enableReasoning: Boolean = false,
        systemPromptOverride: String? = null,
        replaceCompletionId: String?,
        replayToolHistory: String,
        generation: Int = chatGeneration.get(),
        chatMode: AIChatMode,
    ) {
        // P0 #11: 进入新一轮请求时清空 watchdog flag, 避免上轮超时的残留.
        streamTimeoutByWatchdog = false

        // 草稿句柄按回合持有。beginStreamDraft 与保活都放在 try 内：
        // 任何在请求启动阶段发生的取消/异常都必须走同一条收尾路径，
        // 否则已经插入的草稿行会留在库里，变成一条与后续回答重复的半截消息。
        var draft: MessagePersistenceWorker.StreamDraft? = null
        try {
            // 回合级前台保活：覆盖"首轮流 → 工具执行 → 续轮流"之间的空窗，
            // 与逐流引用计数叠加，回合结束时在下面的 finally 里释放。
            messageRemoteMediator.beginTurnKeepAlive()

            // 先落一条草稿(问题 + 空回答), 之后每 2 秒把已生成内容写回同一行。
            // 进程被系统杀掉时, 重新打开会话仍能看到已生成的部分; 正常结束复用这组 id 原地更新。
            // 传本回合的 completionId：快速连发时 live state 可能已被下一轮接管，此时放弃插草稿。
            val expectedCompletionId = questionMessageEntityList
                .lastOrNull { it.role == RoleType.USER.value }
                ?.completionId
                .orEmpty()
            draft = messagePersistenceWorker.beginStreamDraft(expectedCompletionId, replaceCompletionId)
            if (replaceCompletionId != null && draft == null) {
                error(applicationContext.getString(R.string.ai_chat_interrupted))
            }
            if (draft != null && chatGeneration.get() == generation) {
                activeStreamDraft = draft
            }
            agentLoopOrchestrator.reset()
            streamContentProcessor.resetBuffers()
            agentLoopOrchestrator.showToolUiIdle()

            val isAgentRequest = chatMode == AIChatMode.AGENT
            // 快照工具配置：整个请求生命周期内复用，避免重复 DB 查询和竞态条件
            val requestToolConfig = if (isAgentRequest) {
                agentLoopOrchestrator.snapshotToolConfig()
            } else {
                null
            }

            try {
                agentLoopExecutor.taskManager.deleteByConversation(_conversation.value.id)
            } catch (_: Exception) { /* ignore */ }

            val uploadedAttachments = if (attachments.isNotEmpty()) {
                val hasPendingAttachmentProcessing = attachments.any { attachment ->
                    attachment.url == null && attachment.localContent == null && attachment.localPath == null
                }
                if (hasPendingAttachmentProcessing) {
                    _chatUIState.value = _chatUIState.value.copy(pageState = PageState.INITIALIZING)
                    sharedState.updateAnswerMessage {
                        it.copy(answer = applicationContext.getString(R.string.ai_chat_uploading_attachments))
                    }
                    streamContentProcessor.updatePlaceHolderMessage(forceUpdate = true)
                }

                val enableCompression = chatInputComponent.chatInputState.value.enableImageCompression
                val finalAttachments = attachmentUploadCoordinator.processAttachments(
                    attachments = attachments,
                    enableCompression = enableCompression
                )

                if (hasPendingAttachmentProcessing) {
                    sharedState.updateAnswerMessage { it.copy(answer = "") }
                }

                val currentQuestion = questionMessageEntityList.lastOrNull { it.role == RoleType.USER.value }
                currentQuestion?.let { entity ->
                    entity.contentType = ContentType.MIXED.value
                    entity.attachmentsJson = attachmentUploadCoordinator.serializeAttachmentsJson(
                        finalAttachments, stripLocalContent = false
                    )
                    sharedState.updateQuestionMessage {
                        it.copy(
                            contentType = entity.contentType,
                            attachmentsJson = entity.attachmentsJson
                        )
                    }
                }
                finalAttachments
            } else {
                emptyList()
            }

            if (attachments.isNotEmpty()) {
                chatInputComponent.clearAttachments()
            }

            val currentQuestion = questionMessageEntityList.lastOrNull { it.role == RoleType.USER.value }?.question
                ?: _questionMessageEntity.value.question
            val replay = replayToolHistory.isNotBlank()
            val enableWebSearch = !replay &&
                AIChatStorage.isEnableWebSearch.value &&
                AiProviderCapabilities.canUseNativeWebSearch(_conversation.value.engine)
            val shouldEnableReasoning = enableReasoning && _conversation.value.engine.model.canReasoning
            // 有执行回执时仅重写回答。即使供应商仍返回工具调用，也不交给执行器。
            val tools = if (replay) null else if (isAgentRequest) {
                agentLoopOrchestrator.prepareToolSelection()
                buildRequestTools(currentQuestion)
            } else {
                agentLoopOrchestrator.buildChatRequestTools()
            }
            val isToolCallSupported = tools != null
            val canCallTools = !replay && (isAgentRequest || isToolCallSupported)
            logAgentTrace(
                "initial_request mode=$chatMode questionLen=${currentQuestion.length} tools=${tools?.size ?: 0} " +
                    "toolNames=${tools?.joinToString { it.function.name }.orEmpty()} " +
                    "webSearch=$enableWebSearch attachments=${uploadedAttachments.size}"
            )

            val baseConversation = if (systemPromptOverride != null) {
                _conversation.value.copy(prompt = systemPromptOverride)
            } else {
                _conversation.value
            }
            val effectiveConversation = agentLoopOrchestrator.buildEffectiveConversation(
                baseConversation = baseConversation,
                preResolvedConfig = requestToolConfig,
                chatMode = chatMode,
            )

            // 拦截链首轮钩子: follow-up 回合的 before/after/onLoopError 在 AgentLoopRunner 内
            // 触发, 首轮请求不经过 Runner, 在这里补齐. iteration 固定 0: Agent Loop 迭代从 1
            // 起计, 0 表示首轮(尚未进入循环); completionId 在 ResponseStarted 前可能为空.
            val firstTurnContext = AgentTurnContext(
                conversation = effectiveConversation,
                conversationId = _conversation.value.id,
                completionId = _answerMessageEntity.value.completionId
                    .takeIf { it.isNotBlank() }
                    ?: _questionMessageEntity.value.completionId,
                iteration = 0,
            )
            var firstTurnUsage: Usage? = null
            agentLoopInterceptors.forEachInterceptor { it.beforeLlmTurn(firstTurnContext) }

            val resultFlow: Flow<LlmStreamEvent> = messageRemoteMediator.fetchAndSaveMessages(
                effectiveConversation,
                if (replay) questionMessageEntityList + MessageEntity(
                    role = RoleType.ASSISTANT.value,
                    toolCalls = replayToolHistory,
                ) else questionMessageEntityList,
                enableWebSearch,
                shouldEnableReasoning,
                tools,
                includeToolCallHistory = canCallTools || replay,
            )

            streamContentProcessor.startStreamWatchdog(reason = "executeStreamingChat")
            var firstTurnAborted = false
            var firstTurnAbortDetail = ""
            var firstTurnErrored = false
            try {
                resultFlow.onEach { streamEvent ->
                    when (streamEvent) {
                        is LlmStreamEvent.UsageUpdated -> firstTurnUsage = streamEvent.usage
                        is LlmStreamEvent.StreamAborted -> {
                            firstTurnAborted = true
                            firstTurnAbortDetail = streamEvent.detail
                        }
                        is LlmStreamEvent.Error -> firstTurnErrored = true
                        else -> Unit
                    }
                }.collect { streamEvent: LlmStreamEvent ->
                    processingMutex.withLock {
                        handleLlmEvent(
                            streamEvent = streamEvent,
                            questionMessageEntityList = questionMessageEntityList,
                            draft = draft,
                            generation = generation,
                            allowToolCalls = canCallTools,
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                "resultFlow.collect EXCEPTION: ${e.javaClass.simpleName}: ${e.message}".makeLog("AIChatComponent")
                // 与 Runner 语义一致: 取消不触发 onLoopError, 首轮流异常在这里上报
                agentLoopInterceptors.forEachInterceptor { it.onLoopError(firstTurnContext, e) }
                throw e
            } finally {
                streamContentProcessor.stopStreamWatchdog()
                if (chatGeneration.get() == generation) {
                    streamContentProcessor.stopTypewriter()
                }
            }
            // 流正常结束才触发 afterLlmTurn(usage 可能为空: 上游未上报);
            // 中途异常已由上面 catch 走 onLoopError, 不会执行到这里.
            agentLoopInterceptors.forEachInterceptor { it.afterLlmTurn(firstTurnContext, firstTurnUsage) }

            if (firstTurnErrored || _chatUIState.value.pageState == PageState.ERROR) {
                // 已由 handleLlmEvent(Error) 落错误卡：阻断后续工具循环与完成覆盖
                return
            }

            if (firstTurnAborted) {
                // 首轮流异常中断(未收到协议结束标记连接即关闭): 已流出的内容不完整,
                // 直接走错误 UI, 不进入 Agent Loop / 完成持久化路径(避免为失败轮次扣积分)。
                // 首轮不自动重试 —— fetchAndSaveMessages 已落库, 重试可能产生重复消息。
                renderErrorUIForChat(
                    AiChatErrorFactory.interrupted(technicalDetail = firstTurnAbortDetail),
                    questionMessageEntityList,
                    draft = draft
                )
                return
            }

            if (isToolCallSupported && agentLoopOrchestrator.hasAccumulatedToolCalls()) {
                // 先持久化执行标记。进程退出或取消后，重试不会把已提交的操作再做一次。
                if (draft == null || messageDao.markToolHistory(draft.answerId, draft.completionId, "[]") != 1) {
                    error(applicationContext.getString(R.string.agent_tool_error))
                }
                sharedState.updateAnswerMessage { it.copy(toolCalls = "[]") }
                if (replaceCompletionId != null && messageDao.claimRetryTools(_conversation.value.id, replaceCompletionId) != 1) {
                    error(applicationContext.getString(R.string.ai_tool_result_uncertain))
                }
                agentLoopOrchestrator.executeAgentLoop(
                    effectiveConversation = effectiveConversation,
                    originalQuestionMessages = questionMessageEntityList,
                    enableWebSearch = enableWebSearch,
                    tools = tools,
                    chatMode = chatMode,
                )
                if (_chatUIState.value.pageState == PageState.ERROR) {
                    return
                }
                // Agent Loop 完成后持久化消息（包含工具调用链 JSON）。
                // 触顶暂停时 paused=true：内容照常落库，评价/标题等终态副作用延后到续跑结束。
                messagePersistenceWorker.calculateUsageIfNull(null, questionMessageEntityList)
                messagePersistenceWorker.onChatCompletionEnd(
                    toolCallsChainJson = agentLoopOrchestrator.toolCallsChainJson,
                    startQuestionTime = streamContentProcessor.startQuestionTime,
                    fallbackQuestion = questionMessageEntityList
                        .lastOrNull { it.role == RoleType.USER.value }
                        ?.question.orEmpty(),
                    draft = draft,
                    paused = agentLoopOrchestrator.isAgentLoopPaused
                )
            }
        } catch (e: Exception) {
            if (chatGeneration.get() != generation) {
                // P1 #6: 旧 job 被新一轮发送取代, 共享状态(orchestrator/watchdog/任务表/Q&A 实体)
                // 已归新一轮所有, 任何清理或持久化都会污染进行中的新轮次(中断后缀写进新回答、
                // 双扣积分、误杀新任务等), 仅记录后退出; 旧轮次未完成任务由新一轮
                // executeStreamingChat 开头的 deleteByConversation 统一清理.
                "stale generation $generation (current=${chatGeneration.get()}) catch, " +
                    "skip cleanup & persist: ${e.javaClass.name}".makeLog("AIChatComponent")
                // 旧回合不会再走完成/错误/取消中的任何一个收尾路径，它自己的草稿行
                // 必须在这里删掉，否则下一轮落库后它会以重复消息的形式留在会话里。
                messagePersistenceWorker.discardStreamDraft(draft)
                return
            }
            streamContentProcessor.stopStreamWatchdog()
            streamContentProcessor.stopTypewriter()
            agentLoopOrchestrator.showToolUiIdle()
            // P1 review M1: 兜底置 shutdown 标记 (覆盖 onDestroy 等未经 cancel 入口的取消来源),
            // 本 catch 块接管期间, 窗口内完成的工具结果只入 DB, 不改 live state.
            agentLoopOrchestrator.beginShutdown()
            // 完整栈写到 logcat，UI 上的 errorMessage 只带栈首帧，避免无意义刷屏。
            "executeStreamingChat failed: ${e.javaClass.name}: ${e.message}".makeLog("AIChatComponent")
            e.stackTrace.take(5).forEach { frame ->
                "  at ${frame.className}.${frame.methodName}(${frame.fileName}:${frame.lineNumber})"
                    .makeLog("AIChatComponent")
            }
            try {
                agentLoopExecutor.taskManager.failAllIncompleteTasks(
                    _conversation.value.id,
                    if (e is CancellationException) "cancelled" else (e.message ?: "error")
                )
            } catch (_: Exception) { /* ignore cleanup errors */ }

            // P0 #11: 区分用户主动取消 (走 interrupted 路径) 与 watchdog 超时 (走 error 路径).
            // 旧逻辑: onStreamIdleTimeout 自己在另一个协程里调 renderErrorUIForChat, 与这里的
            // persistInterruptedChat 双路径并发写 _answerMessageEntity + 双重 DB insert + 双重扣分.
            val isWatchdogTimeout = streamTimeoutByWatchdog
            streamTimeoutByWatchdog = false   // 重置 flag, 避免影响下一轮请求
            // 取消/看门狗超时两条路径都是在本 job 已 cancel 后进来的；不切到 NonCancellable
            // 的话，第一条 suspend DB 调用就会再次抛 CancellationException，草稿行永远等不到
            // 收尾，用户重新打开会话时会看到一条没有中断标记的半截消息。
            withContext(NonCancellable) {
                when {
                    e is CancellationException && !isWatchdogTimeout -> {
                        persistInterruptedChat(draft, generation)
                    }
                    else -> {
                        val error = when {
                            isWatchdogTimeout -> AiChatErrorFactory.timeout(
                                applicationContext.getString(R.string.agent_stream_timeout)
                            )
                            e is LlmStreamAbortedException -> AiChatErrorFactory.interrupted(
                                technicalDetail = e.detail
                            )
                            else -> AiChatErrorFactory.fromThrowable(e)
                        }
                        renderErrorUIForChat(error, questionMessageEntityList, draft = draft)
                    }
                }
            }
        } finally {
            // 只有句柄还属于本回合时才清，避免旧回合退出误清新回合的句柄。
            if (activeStreamDraft === draft) {
                activeStreamDraft = null
            }
            // 与上面的 beginTurnKeepAlive 成对；任何退出路径（正常/取消/异常）都会释放。
            messageRemoteMediator.endTurnKeepAlive()
        }
        // P1 #6: chatActive 清理已上移到 [startChatWithStreaming] 的 launch lambda finally,
        // 由 chatGeneration 代际号守卫, 避免旧 job 误杀新 job 的 UI 状态.
    }

    private suspend fun handleLlmEvent(
        streamEvent: LlmStreamEvent,
        questionMessageEntityList: List<MessageEntity>,
        draft: MessagePersistenceWorker.StreamDraft?,
        generation: Int,
        allowToolCalls: Boolean = true,
        agentFollowUp: Boolean = false,
    ) {
        if (chatGeneration.get() != generation) return
        streamContentProcessor.recordChunkReceived()

        if (chatUIState.value.pageState == PageState.ERROR) return
        if (streamContentProcessor.streamSawEnd) return

        when (streamEvent) {
            is LlmStreamEvent.Error -> {
                renderErrorUIForChat(
                    AiChatErrorFactory.fromStreamError(
                        errorCode = streamEvent.errorCode,
                        errorCodeName = streamEvent.errorCodeName,
                        errorMessage = streamEvent.errorMessage,
                    ),
                    questionMessageEntityList,
                    draft = draft,
                    skipPoints = true
                )
            }

            is LlmStreamEvent.ResponseStarted -> {
                processResponseStarted(streamEvent)
            }

            is LlmStreamEvent.UsageUpdated -> {
                // Agent Loop 中每轮 LLM 请求独立上报 usage，必须累加而非覆写
                messagePersistenceWorker.accumulateMessageUsage(streamEvent.usage)
            }

            is LlmStreamEvent.SearchResultsEvent -> {
                messagePersistenceWorker.processSearchResults(
                    streamEvent.searchResults,
                    streamEvent.searchInfo
                )
            }

            is LlmStreamEvent.ToolCallDeltaEvent -> {
                if (allowToolCalls) {
                    agentLoopOrchestrator.accumulateToolCallDeltas(streamEvent.deltas)
                    agentLoopOrchestrator.showToolCallPlanning(streamEvent.deltas.size)
                    streamContentProcessor.updatePlaceHolderMessage(forceUpdate = true)
                }
            }

            is LlmStreamEvent.TextDelta -> {
                processTextDelta(streamEvent.text)
                persistStreamDraftIfNeeded(draft)
            }

            is LlmStreamEvent.ReasoningDelta -> {
                processReasoningDelta(streamEvent.text)
                persistStreamDraftIfNeeded(draft)
            }

            is LlmStreamEvent.Completed -> {
                sharedState.updateAnswerMessage {
                    it.copy(
                        responseItemsJson = streamEvent.outputItemsJson.orEmpty(),
                        finishReason = streamEvent.finishReason.orEmpty()
                    )
                }
                streamContentProcessor.markStreamSawEnd()
                val hasVisibleAssistantOutput = streamContentProcessor.hasAnyStreamContent() ||
                    _answerMessageEntity.value.answer.isNotBlank() ||
                    _answerMessageEntity.value.reasoningContent.isNotBlank()
                if (!hasVisibleAssistantOutput && !agentLoopOrchestrator.hasAccumulatedToolCalls()) {
                    streamContentProcessor.flushBufferedContent()
                    renderErrorUIForChat(
                        AiChatErrorFactory.emptyResponse(
                            applicationContext.getString(R.string.ai_chat_empty_response_error)
                        ),
                        questionMessageEntityList,
                        draft = draft
                    )
                    return
                }
                if (agentLoopOrchestrator.hasAccumulatedToolCalls()) {
                    streamContentProcessor.flushBufferedContent()
                    streamContentProcessor.updatePlaceHolderMessage(forceUpdate = true)
                    return
                }
                // 网络流已收齐，停掉空闲看门狗后平滑打完剩余积压（如国内输出审核整包吐出），再切入落库终态
                streamContentProcessor.stopStreamWatchdog()
                streamContentProcessor.drainTypewriter()
                if (chatGeneration.get() != generation) return
                streamContentProcessor.flushBufferedContent()
                // 工具续轮由外层在调用链收齐后统一提交，避免提前替换原问答。
                if (agentFollowUp) return
                messagePersistenceWorker.calculateUsageIfNull(null, questionMessageEntityList)
                messagePersistenceWorker.onChatCompletionEnd(
                    toolCallsChainJson = agentLoopOrchestrator.toolCallsChainJson,
                    startQuestionTime = streamContentProcessor.startQuestionTime,
                    fallbackQuestion = questionMessageEntityList
                        .lastOrNull { it.role == RoleType.USER.value }
                        ?.question.orEmpty(),
                    draft = draft
                )
            }

            is LlmStreamEvent.StreamAborted -> {
                // 不渲染错误、不标记 sawEnd: Agent Loop follow-up 回合由 Runner 捕获后重试;
                // 首轮/非 Agent 场景由 executeStreamingChat 在 collect 结束后统一渲染错误。
                "stream aborted before end marker (responseId=${streamEvent.responseId})"
                    .makeLog("AIChatComponent")
            }
        }
    }

    private fun onStreamIdleTimeout() {
        // P0 #11: 仅置 flag + cancel fetchJob, 不再自行 renderErrorUIForChat.
        // 真正的错误 UI + DB 持久化由 executeStreamingChat 的 catch 块统一处理,
        // 避免与 persistInterruptedChat 对 _answerMessageEntity / DB 双重写.
        streamTimeoutByWatchdog = true
        // P1 review M1: 先置 shutdown 标记, 窗口内完成的工具结果只入 DB, 不改 live state.
        agentLoopOrchestrator.beginShutdown()
        runCatching { fetchJob?.cancel() }
    }

    private fun processResponseStarted(event: LlmStreamEvent.ResponseStarted) {
        if (event.responseId.isBlank()) return
        // 重生成时服务商可能复用原响应 ID。保留独立本地键，错误落库也不会 REPLACE 原问答。
        val localId = if (activeStreamDraft?.replaceCompletionId != null) {
            _questionMessageEntity.value.completionId
        } else event.responseId
        sharedState.updateAnswerMessage {
            it.copy(
                completionId = localId,
                providerResponseId = event.responseId,
                requestProtocol = _conversation.value.engine.requestProtocol.name,
                contentUrl = event.responseId
            )
        }
        sharedState.updateQuestionMessage {
            it.copy(
                completionId = localId,
                providerResponseId = event.responseId,
                requestProtocol = _conversation.value.engine.requestProtocol.name,
                contentUrl = event.responseId
            )
        }
    }

    private suspend fun processTextDelta(content: String) {
        streamContentProcessor.updateReasoningTimeAndUid()
        if (content.isEmpty()) return
        streamContentProcessor.appendDeltaAndRender(
            content = content,
            update = { streamContentProcessor.updateAnswerContentOptimized(it) }
        )
    }

    private suspend fun processReasoningDelta(content: String) {
        // 本地模型可能自行输出思考块，与云端请求开关无关。
        val engine = _conversation.value.engine
        if (engine.requestProtocol != AiRequestProtocol.LOCAL_ON_DEVICE &&
            (!engine.model.canReasoning || !AIChatStorage.isEnableReasoning.value)
        ) {
            return
        }
        streamContentProcessor.updateReasoningTimeAndUid()
        if (content.isEmpty()) return
        streamContentProcessor.reasoningTime =
            (System.currentTimeMillis() - streamContentProcessor.startQuestionTime) / 1000
        streamContentProcessor.appendDeltaAndRender(
            content = content,
            update = { streamContentProcessor.updateReasoningContentOptimized(it) }
        )
    }

    fun consumePoints(messageEntity: MessageEntity) =
        messagePersistenceWorker.consumePoints(messageEntity)

    private fun updateCurrentAnswerAndQuestion(questionEntity: MessageEntity) {
        _questionMessageEntity.value = questionEntity.copy(
            question = questionEntity.question.trim(),
            conversationId = _conversation.value.id,
            expired = false
        ).also { it.uId = MessageUIState.LOADING.value }
        _answerMessageEntity.value = AiUtils.newAnswerMessageEntity(_conversation.value)
        _answerMessageEntity.value = _answerMessageEntity.value.copy(
            completionId = _questionMessageEntity.value.completionId,
            conversationId = _questionMessageEntity.value.conversationId,
            expired = false
        ).also { it.uId = MessageUIState.LOADING.value }
    }

    /**
     * 请求取消：若当前正在流式输出且已有生成内容，先弹确认弹窗并返回 true；
     * 若无内容（刚发送还没收到响应）则直接取消并返回 false（如传了 [onCancelledImmediately]，
     * 会在取消与中断落库完成后回调）。
     */
    fun requestCancelFetch(
        exitAfterCancel: Boolean = false,
        onCancelledImmediately: (() -> Unit)? = null,
    ): Boolean {
        if (!_chatUIState.value.chatActive) {
            if (exitAfterCancel) onCancelledImmediately?.invoke()
            return false
        }
        // 已生成内容（含尚在吐字缓冲区内的积压）时才弹确认弹窗；刚发请求尚无内容时直接取消
        val hasContent = streamContentProcessor.hasAnyStreamContent()
            || _answerMessageEntity.value.answer.isNotBlank()
            || _answerMessageEntity.value.reasoningContent.isNotBlank()
        return if (hasContent) {
            pendingExitOnCancel = exitAfterCancel
            _showCancelConfirmDialog.value = true
            true
        } else {
            pendingExitOnCancel = exitAfterCancel
            confirmCancelFetch(onExitRequested = onCancelledImmediately)
            false
        }
    }

    /**
     * 取消确认弹窗中用户选择"停止回复"。
     * 若本次取消来自返回退出，先等待中断持久化完成再回调 [onExitRequested]，
     * 避免页面 onDestroy() -> clearMessages() 在落库前清空流式缓冲区导致尾部内容丢失。
     */
    fun confirmCancelFetch(onExitRequested: (() -> Unit)? = null) {
        val shouldExit = pendingExitOnCancel
        pendingExitOnCancel = false
        _showCancelConfirmDialog.value = false
        val jobToAwait = fetchJob
        componentScope.launch {
            attachmentUploadCoordinator.clearPendingImageCaches()

            streamContentProcessor.stopStreamWatchdog()
            streamContentProcessor.stopTypewriter()
            // P1 review M3: 同 [cancelCurrentTool], 防御性重置 watchdog flag.
            streamTimeoutByWatchdog = false
            // P1 review M1: 先置 shutdown 标记再 cancel, 窗口内完成的工具结果只入 DB.
            agentLoopOrchestrator.beginShutdown()
            jobToAwait?.cancel()
            _chatUIState.value = _chatUIState.value.copy(chatActive = false)
            // fetchJob 被 cancel 后会在 executeStreamingChat 的 catch 块中触发 persistInterruptedChat()，
            // 此处不重复调用，避免双重入库
            if (shouldExit && onExitRequested != null) {
                withTimeoutOrNull(2_000L) {
                    jobToAwait?.join()
                }
                withContext(Dispatchers.Main) {
                    onExitRequested()
                }
            }
        }
    }

    /** 取消确认弹窗中用户选择"继续生成"（仅关闭弹窗并清除待退出标记，不中断流式） */
    fun dismissCancelConfirm() {
        pendingExitOnCancel = false
        _showCancelConfirmDialog.value = false
    }

    /**
     * 流式内容兜底落库（节流）：每 2 秒最多写一次，异步 IO，写失败不影响正在进行的流。
     *
     * 目的只有一个——进程被系统杀掉时，用户重新打开会话还能看到已经生成的部分，
     * 而不是整段回答凭空消失。正常完成时由 [MessagePersistenceWorker.onChatCompletionEnd]
     * 复用同一组行 id 原地更新。
     *
     * @param draft 本回合的草稿句柄；回合已在退出路径上时会变为 inactive，写入直接丢弃。
     */
    private fun persistStreamDraftIfNeeded(draft: MessagePersistenceWorker.StreamDraft?) {
        if (!messagePersistenceWorker.shouldPersistStreamDraft(draft)) return
        val (answer, reasoning) = streamContentProcessor.currentStreamContentSnapshot()
        componentScope.launch(ioDispatcher) {
            messagePersistenceWorker.persistStreamDraft(draft, answer, reasoning)
        }
    }

    /**
     * 持久化已中断的聊天内容：不再标 expired，正常入库，
     * 用户可在聊天历史中查看已生成的内容。
     *
     * @param draft 本回合的草稿句柄；中断消息复用它的行 id 原地 REPLACE。
     * @param generation 本回合的代际号。用户取消后立刻重发时，新回合可能在本方法
     *                   执行期间接管 live state；此时只按本回合快照落库，不能覆盖新实体。
     */
    private suspend fun persistInterruptedChat(
        draft: MessagePersistenceWorker.StreamDraft?,
        generation: Int,
    ) {
        streamContentProcessor.flushBufferedContent()
        // 中断消息复用草稿行原地 REPLACE；作废句柄，防止排队中的草稿写入覆盖中断后缀。
        messagePersistenceWorker.finishStreamDraft(draft)

        // 保留已累积的服务器 usage，仅在无累积值时才降级到本地估算。
        // 只在仍是当前回合时写 live usage，避免污染已接管的新回合；随后取快照，
        // 让中断消息带上刚补算的 usage。
        if (chatGeneration.get() == generation) {
            messagePersistenceWorker.calculateUsageIfNull(null, questionMessageEntityList)
        }
        // 先取本回合自己的 Q/A 快照，后面不再读 live state：
        // 新回合若在落库期间启动，读 live state 会把新问题写进旧回合的中断消息。
        val questionSnapshot = _questionMessageEntity.value
        val answerSnapshot = _answerMessageEntity.value
        if (draft != null && questionSnapshot.id != draft.questionId) {
            // live state 已归新回合所有（草稿 id 已被换掉），这一轮实际上被顶掉了：
            // 删掉自己的草稿行，不再生成一条与新回答重复的中断消息。
            messagePersistenceWorker.discardStreamDraft(draft)
            return
        }

        val currentTime = Date()
        val insertCompletionId = questionSnapshot.completionId
        val interruptedQuestion = questionSnapshot.copy(
            completionId = insertCompletionId,
            question = resolveQuestionTextForPersist(questionSnapshot.question, questionSnapshot.completionId),
            createdAt = currentTime,
            entryType = _conversation.value.entryType,
            entryRefId = _conversation.value.entryRefId,
            title = _conversation.value.title,
            reasoningTime = streamContentProcessor.reasoningTime,
        ).also { it.uId = MessageUIState.NORMAL.value }
        // 在已生成内容末尾追加中断标记（而非取消标记）;
        // 幂等处理, 避免同一回答被重复追加标记
        val interruptedSuffix = applicationContext.getString(R.string.ai_chat_interrupted)
        val currentAnswer = answerSnapshot.answer
        val answerWithSuffix = when {
            currentAnswer.endsWith(interruptedSuffix) -> currentAnswer
            currentAnswer.isBlank() -> interruptedSuffix
            else -> currentAnswer + "\n\n$interruptedSuffix"
        }
        val interruptedAnswer = answerSnapshot.copy(
            completionId = insertCompletionId,
            createdAt = Date(currentTime.time + 1),
            entryType = _conversation.value.entryType,
            entryRefId = _conversation.value.entryRefId,
            title = _conversation.value.title,
            reasoningTime = streamContentProcessor.reasoningTime,
            answer = answerWithSuffix,
            // 主动标记为「已中断」：草稿哨兵被覆盖，下次打开会话不会重复补标记
            finishReason = MessagePersistenceWorker.INTERRUPTED_FINISH_REASON
        ).also { it.uId = MessageUIState.NORMAL.value }

        // 只有本回合仍是当前回合时才更新 live state；否则会把新回合的 Q/A 实体
        // 覆盖成旧回合的 id，导致新回答落库时 REPLACE 到错误（或已删除）的行。
        if (chatGeneration.get() == generation) {
            _questionMessageEntity.value = interruptedQuestion
            _answerMessageEntity.value = interruptedAnswer
        }
        // 正常入库（expired = false），用户可在聊天列表中看到这条消息
        val questionEntityForDb = interruptedQuestion.let { entity ->
            val strippedJson = AttachmentPayloadUtils.stripLocalContent(entity.attachmentsJson)
            if (strippedJson == entity.attachmentsJson) entity
            else entity.copy(attachmentsJson = strippedJson)
        }
        messageListUseCase.insertQuestionAndAnswer(
            questionEntityForDb,
            interruptedAnswer,
            _conversation.value
        )
        if (chatGeneration.get() == generation) {
            messagePersistenceWorker.syncPersistedMessageIds(insertCompletionId)
            streamContentProcessor.updatePlaceHolderMessage(forceUpdate = true)
        }
        messagePersistenceWorker.persistConversationSnapshot(
            userMessage = interruptedQuestion.question,
            assistantMessage = interruptedAnswer.answer,
            messageIncrement = messagePersistenceWorker.messagePairCountIncrement(interruptedAnswer.id),
            timestamp = currentTime.time
        )
        consumePoints(interruptedAnswer)
    }

    /**
     * 落库前解析 question 文本: 实体在流式期间被竞态重置为空时,
     * 从发送时固化的 [questionMessageEntityList] 兜底恢复原文;
     * 仍为空则记日志, 便于定位实体被清空的源头.
     */
    private fun resolveQuestionTextForPersist(current: String, completionId: String): String {
        if (current.isNotBlank()) return current
        val fallback = questionMessageEntityList
            .lastOrNull { it.role == RoleType.USER.value }
            ?.question?.trim().orEmpty()
        if (fallback.isNotBlank()) {
            "question blank at persist, recovered from send-time list (completionId=$completionId)"
                .makeLog("AIChatComponent")
            return fallback
        }
        "persisting BLANK question (completionId=$completionId)".makeLog("AIChatComponent")
        return current
    }

    fun retryMessage(completionId: String) = regenerate(completionId, allowLiveFallback = true)

    fun reGenerateMessage(completionId: String) = regenerate(completionId, allowLiveFallback = false)

    private fun regenerate(completionId: String, allowLiveFallback: Boolean) {
        if (completionId.isBlank() || _chatUIState.value.chatActive) return
        componentScope.launch(ioDispatcher) {
            val existing = messageDao.queryQuestionAndAnswerByCompletionId(completionId)
                .filter { it.conversationId == _conversation.value.id }
            val question = existing.firstOrNull { it.role == RoleType.USER.value }
                ?: _questionMessageEntity.value.takeIf {
                    allowLiveFallback && existing.isEmpty() && it.completionId == completionId
                } ?: return@launch
            if (question.conversationId != _conversation.value.id) return@launch
            val history = existing.firstOrNull { it.role == RoleType.ASSISTANT.value }?.toolCalls
                ?: _answerMessageEntity.value.takeIf { it.completionId == completionId }?.toolCalls.orEmpty()
            // 已进入工具执行阶段但没有完整回执时，不能推断写入失败。
            if (history.isNotBlank() && ToolCallRecord.parseFromJson(history).isEmpty()) {
                ActionUtils.showToast(R.string.ai_tool_result_uncertain)
                return@launch
            }
            val attachments = attachmentUploadCoordinator.resolveAttachmentsFromJson(question.attachmentsJson)
            if (question.conversationId != _conversation.value.id || _chatUIState.value.chatActive) return@launch
            startChatWithStreaming(
                messageContent = question.question,
                templateContent = "",
                attachments = attachments,
                excludeCompletionId = completionId,
                replayToolHistory = history,
            )
        }
    }

    fun cancelCurrentTool() {
        componentScope.launch {
            attachmentUploadCoordinator.clearPendingImageCaches()
            streamContentProcessor.stopStreamWatchdog()
            streamContentProcessor.stopTypewriter()
            // P1 review M3: 防御性重置 watchdog flag, 避免 cancel 时机晚于 watchdog 触发
            // 导致 flag 残留. 严格说下一轮 executeStreamingChat 入口会再次重置, 这里只是
            // 缩短 flag 残留窗口, 减少误判可能.
            streamTimeoutByWatchdog = false
            // P1 review M1: 先置 shutdown 标记再 cancel, 窗口内完成的工具结果只入 DB.
            agentLoopOrchestrator.beginShutdown()
            fetchJob?.cancel()
            agentLoopOrchestrator.showToolUiIdle()
            _chatUIState.value = _chatUIState.value.copy(chatActive = false)
            streamContentProcessor.updatePlaceHolderMessage(forceUpdate = true)
        }
    }

    override fun deleteMessage(completionId: String) {
        if (completionId.isBlank()) return
        componentScope.launch(ioDispatcher) {
            val rowsDeleted = messageRepository.deleteMessagesByCompletionId(completionId)
            if (rowsDeleted > 0) {
                synchronized(messages) {
                    messages.removeAll { it.completionId == completionId }
                }
                streamContentProcessor.invalidateMessageCache()
                streamContentProcessor.renderMessage(forceUpdate = true)
            } else {
                makeLog { "deleteMessage: No rows were deleted" }
            }
        }
    }

    suspend fun submitAiContentReport(
        message: MessageEntity,
        reason: AiContentReportReason,
        details: String,
    ): Result<Unit> = aiContentReportRepository.submit(
        report = AiContentReport(
            source = "ai_chat",
            contentType = AiContentType.TEXT,
            content = message.answer,
            prompt = message.question,
            model = message.model,
            contentId = message.providerResponseId.ifBlank { message.completionId },
        ),
        reason = reason,
        details = details,
    )

    fun continueAgentLoop() = agentLoopOrchestrator.continueAgentLoop()

    override fun onModelChanged(aiModel: AiModel) {
        // 进入聊天页 / 切换模型后,若当前是端侧引擎则后台预热(大内存设备才生效),
        // 用户看历史消息与打字的几秒里模型已加载完,首 token 接近秒回
        onDeviceLlmService.maybeWarmUp(_conversation.value.engine)
    }

    fun onDestroy() {
        streamContentProcessor.stopStreamWatchdog()
        streamContentProcessor.stopTypewriter()
        agentLoopOrchestrator.onDestroy()
        observeMessagesJob?.cancel()
        clearMessages()
        fetchJob?.cancel()
        chatInputComponent.onDispose()
        // 离开聊天页延迟释放端侧模型权重(60s 内重回会取消),模型只在聊天场景存活
        onDeviceLlmService.scheduleRelease()
    }
}
