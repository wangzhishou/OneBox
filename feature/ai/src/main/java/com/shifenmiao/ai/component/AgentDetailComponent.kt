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
import com.shifenmiao.ai.agent.AgentLoopExecutor
import com.shifenmiao.ai.agent.tool.ConversationToolPolicyRepository
import com.shifenmiao.ai.agent.tool.InteractiveToolRuntime
import com.shifenmiao.ai.agent.tool.AgentToolRegistry
import com.shifenmiao.ai.agent.tool.ToolBindingRepository
import com.shifenmiao.ai.context.ContextCompactor
import com.shifenmiao.ai.logic.ChatInputComponent
import com.shifenmiao.ai.mediator.MessageRemoteMediator
import com.shifenmiao.ai.memory.ConversationMemoryPolicyRepository
import com.shifenmiao.ai.memory.MemoryRepository
import com.shifenmiao.ai.prompt.PromptManager
import com.shifenmiao.ai.prompt.SystemPromptRepository
import com.shifenmiao.ai.request.OnDeviceLlmService
import com.wanbaohe.a2ui.catalog.A2uiRenderProvider
import com.wanbaohe.ai.agent.di.AgentIntelligenceServices
import com.shifenmiao.ai.repository.ConversationRepository
import com.shifenmiao.ai.repository.MessageRepository
import com.shifenmiao.ai.service.ConversationTitleSummaryService
import com.shifenmiao.ai.service.PromptTemplateToolService
import com.shifenmiao.ai.skill.SkillRepository
import com.shifenmiao.ai.upload.AttachmentContentResolver
import com.shifenmiao.ai.upload.FileUploadRouter
import com.shifenmiao.ai.usecase.MessageListUseCase
import com.shifenmiao.ai.utils.AiUtils
import com.shifenmiao.common.manager.AIEngineCatalogManager
import com.shifenmiao.common.manager.AIEngineManager
import com.shifenmiao.common.manager.AIEngineSyncManager
import com.shifenmiao.database.AppDatabase
import com.shifenmiao.database.ai.entity.ConversationEntity
import com.shifenmiao.database.image.dao.ImageDao
import com.shifenmiao.database.utils.DataBaseUtils
import com.shifenmiao.model.AIChatObject
import com.shifenmiao.model.ai.Agent
import com.shifenmiao.common.ai.report.AiContentReportRepository
import com.shifenmiao.network.api.ApiService
import com.shifenmiao.model.ai.AiModel
import com.shifenmiao.model.ai.AIConversationEntryType
import com.shifenmiao.model.state.PageState
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.domain.resource.ResourceManager
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

open class AgentDetailComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted private val aiChatObject: AIChatObject,
    dispatchersHolder: DispatchersHolder,
    resourceManager: ResourceManager,
    appDatabase: AppDatabase,
    apiService: ApiService,
    aiContentReportRepository: AiContentReportRepository,
    aiEngineManager: AIEngineManager,
    aiEngineCatalogManager: AIEngineCatalogManager,
    aiEngineSyncManager: AIEngineSyncManager,
    promptManager: PromptManager,
    conversationRepository: ConversationRepository,
    messageRepository: MessageRepository,
    messageRemoteMediator: MessageRemoteMediator,
    agentLoopExecutor: AgentLoopExecutor,
    interactiveToolBridge: InteractiveToolRuntime,
    globalToolUiHost: GlobalToolUiHost,
    private val localAgentToolRegistry: AgentToolRegistry,
    private val agentLoopInterceptors: Set<@JvmSuppressWildcards AgentLoopInterceptor>,
    private val toolBindingRepository: ToolBindingRepository,
    conversationToolPolicyRepository: ConversationToolPolicyRepository,
    promptTemplateToolService: PromptTemplateToolService,
    conversationMemoryPolicyRepository: ConversationMemoryPolicyRepository,
    memoryRepository: MemoryRepository,
    skillRepository: SkillRepository,
    fileUploadRouter: FileUploadRouter,
    attachmentContentResolver: AttachmentContentResolver,
    systemPromptRepository: SystemPromptRepository,
    conversationTitleSummaryService: ConversationTitleSummaryService,
    contextCompactor: ContextCompactor,
    onDeviceLlmService: OnDeviceLlmService,
    agentIntelligenceServices: AgentIntelligenceServices,
    @ApplicationContext applicationContext: Context,
    messageListUseCase: MessageListUseCase,
    chatInputComponentFactory: ChatInputComponent.Factory,
    imageDao: ImageDao,
    a2uiRenderProvider: A2uiRenderProvider
) : AIChatComponent(
    componentContext = componentContext,
    conversationParams = aiChatObject.conversation,
    interactionOwnerId = "agent_detail_${aiChatObject.agentId}_${componentContext.hashCode()}",
    ownsInteractiveRuntimeLifecycle = true,
    dispatchersHolder = dispatchersHolder,
    resourceManager = resourceManager,
    appDatabase = appDatabase,
    apiService = apiService,
    aiContentReportRepository = aiContentReportRepository,
    aiEngineManager = aiEngineManager,
    aiEngineCatalogManager = aiEngineCatalogManager,
    aiEngineSyncManager = aiEngineSyncManager,
    promptManager = promptManager,
    conversationRepository = conversationRepository,
    messageRepository = messageRepository,
    appContext = applicationContext,
    messageListUseCase = messageListUseCase,
    messageRemoteMediator = messageRemoteMediator,
    agentLoopExecutor = agentLoopExecutor,
    chatInputComponentFactory = chatInputComponentFactory,
    interactiveToolBridge = interactiveToolBridge,
    globalToolUiHost = globalToolUiHost,
    toolBindingRepository = toolBindingRepository,
    agentToolRegistry = localAgentToolRegistry,
    agentLoopInterceptors = agentLoopInterceptors,
    conversationToolPolicyRepository = conversationToolPolicyRepository,
    promptTemplateToolService = promptTemplateToolService,
    conversationMemoryPolicyRepository = conversationMemoryPolicyRepository,
    memoryRepository = memoryRepository,
    skillRepository = skillRepository,
    fileUploadRouter = fileUploadRouter,
    attachmentContentResolver = attachmentContentResolver,
    systemPromptRepository = systemPromptRepository,
    conversationTitleSummaryService = conversationTitleSummaryService,
    contextCompactor = contextCompactor,
    onDeviceLlmService = onDeviceLlmService,
    agentIntelligenceServices = agentIntelligenceServices,
    imageDao = imageDao,
    a2uiRenderProvider = a2uiRenderProvider
) {
    private var _isRecommendState = MutableStateFlow(false)
    val isRecommendState: StateFlow<Boolean> = _isRecommendState

    init {
        initDataAndStart()
    }

    private fun initDataAndStart() {
        _conversation.value = _conversation.value.copy(
            entryType = AIConversationEntryType.AGENT,
            entryRefId = aiChatObject.agentId,
            appTitle = _conversation.value.appTitle
        )
        if (aiChatObject.message.isNullOrEmpty()) {
            fetchLocalData()
            if (aiChatObject.showHistory) {
                showHistory()
                loadLastConversation()
            } else {
                markPageReady()
            }
            return
        }
        _isRecommendState.value = false
        startChatWithStreaming(aiChatObject.message!!)
    }

    fun loadLastConversation() {
        componentScope.launch(Dispatchers.IO) {
            val lastConversation =
                appDatabase.conversationDao().getLastConversationByEntry(
                    entryType = AIConversationEntryType.AGENT.name,
                    entryRefId = aiChatObject.agentId
                )
            lastConversation?.let { conversationEntity ->
                _conversation.value = _conversation.value.copy(
                    id = conversationEntity.conversationId,
                    title = conversationEntity.title,
                    appTitle = conversationEntity.appTitle,
                    prompt = conversationEntity.prompt,
                    entryType = AIConversationEntryType.AGENT,
                    entryRefId = aiChatObject.agentId,
                    titleSource = ConversationEntity.toConversation(conversationEntity).titleSource,
                    lastMessagePreview = conversationEntity.lastMessagePreview,
                    lastUserMessagePreview = conversationEntity.lastUserMessagePreview,
                    lastActiveAt = conversationEntity.lastActiveAt,
                    messageCount = conversationEntity.messageCount,
                )
            }
        }
    }

    override fun showSuccessUI() {
        _isRecommendState.value = true
        _chatUIState.value = _chatUIState.value.copy(
            pageState = PageState.IDLE
        )
    }

    /** 已经绑定过的模型。首次回放和同模型刷新都不算用户切换。 */
    private var observedModelKey: String? = null

    override fun onModelChanged(aiModel: AiModel) {
        super.onModelChanged(aiModel)
        // 活动记录 / 历史中心带 showLastMessage 进来，只是回看这条会话。
        // currentAIModel 进页面就会回放当前值，引擎目录刷新也会再推一次
        // （往往只是 updateTime 变了）。这两种都不是用户换模型，不能把已有回答重新生成。
        if (_conversation.value.showLastMessage) return
        val modelKey = "${aiModel.engineName}:${aiModel.id}:${aiModel.name}"
        val previous = observedModelKey
        observedModelKey = modelKey
        if (previous == null || previous == modelKey) return
        val completionId = synchronized(messages) {
            messages.firstOrNull()?.completionId
        }
        if (completionId.isNullOrEmpty()) return
        reGenerateMessage(completionId = completionId)
    }

    private fun fetchLocalData() {
        componentScope.launch(Dispatchers.IO) {
            val agentEntity = appDatabase.agentDao().getAgentById(aiChatObject.agentId.toInt())
            agentEntity?.let {
                val agent = DataBaseUtils.agentEntityToAgent(it)
                if (!agent.dynamicBody.isNullOrBlank()) {
                    updateAgentAndConversation(agent)
                }
            }
        }
    }

    private fun updateAgentAndConversation(agent: Agent) {
        _conversation.value = _conversation.value.copy(
            appTitle = agent.title.orEmpty(),
            prompt = agent.prompt.orEmpty(),
            entryType = AIConversationEntryType.AGENT,
            entryRefId = agent.id.toString()
        )
    }

    override suspend fun resolveBoundToolNames(): Set<String>? {
        // Agent 详情页必须严格受绑定表约束。
        // 若当前 Agent 还没有绑定记录，也不要回退到全量工具，避免越权把所有工具发给模型。
        return toolBindingRepository.getAgentBoundToolNames(aiChatObject.agentId.toInt()).orEmpty()
    }

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            aiChatObject: AIChatObject
        ): AgentDetailComponent
    }
}
