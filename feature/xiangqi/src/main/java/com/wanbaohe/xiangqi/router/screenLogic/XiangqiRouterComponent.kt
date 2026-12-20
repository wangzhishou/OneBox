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

package com.wanbaohe.xiangqi.router.screenLogic

import com.arkivanov.essenty.lifecycle.Lifecycle
import com.arkivanov.essenty.lifecycle.doOnDestroy
import com.arkivanov.essenty.lifecycle.doOnStart
import com.arkivanov.essenty.lifecycle.doOnStop
import com.arkivanov.decompose.ComponentContext
import com.wanbaohe.xiangqi.screen.XiangqiModelSection
import com.wanbaohe.boardgame.engine.EngineWeights
import com.wanbaohe.xiangqi.data.local.XiangqiEngineWeights
import com.arkivanov.decompose.childContext
import com.arkivanov.decompose.router.stack.ChildStack
import com.arkivanov.decompose.router.stack.StackNavigation
import com.arkivanov.decompose.router.stack.childStack
import com.arkivanov.decompose.router.stack.pop
import com.arkivanov.decompose.router.stack.replaceAll
import com.arkivanov.decompose.router.stack.replaceCurrent
import com.arkivanov.decompose.value.Value
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.shifenmiao.common.manager.AIEngineCatalogManager
import com.shifenmiao.common.manager.AIEngineManager
import com.shifenmiao.database.chat_prompt.dao.PromptDao
import com.shifenmiao.database.chat_prompt.entity.PromptEntity
import com.shifenmiao.model.ai.AiEngine
import com.shifenmiao.model.ai.AiModel
import com.shifenmiao.model.tts.TTSConfig
import com.shifenmiao.tts.service.TTSService
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.xiangqi.application.audio.XiangqiAudioDefaults
import com.wanbaohe.xiangqi.application.port.outbound.EngineSlot
import com.wanbaohe.xiangqi.application.port.outbound.SoundPlayer
import com.wanbaohe.xiangqi.application.port.outbound.XiangqiAiConfig
import com.wanbaohe.xiangqi.application.port.outbound.XiangqiAiSource
import com.wanbaohe.xiangqi.application.port.outbound.XiangqiAiStore
import com.wanbaohe.xiangqi.application.usecase.GameQueryUseCase
import com.wanbaohe.xiangqi.application.usecase.CreateGameUseCase
import com.wanbaohe.xiangqi.application.dto.GameAiPlayerConfig
import com.wanbaohe.xiangqi.application.dto.GamePreparation
import com.wanbaohe.xiangqi.application.dto.engineSlotFor
import com.wanbaohe.xiangqi.component.XiangqiGameUiState
import com.wanbaohe.xiangqi.domain.BoardSetupDraft
import com.wanbaohe.xiangqi.domain.FenCodec
import com.wanbaohe.xiangqi.domain.SetupPositionValidator
import com.wanbaohe.xiangqi.domain.model.GameMode
import com.wanbaohe.xiangqi.domain.model.GameStatus
import com.wanbaohe.xiangqi.domain.model.PlayerType
import com.wanbaohe.xiangqi.domain.model.Side
import com.wanbaohe.xiangqi.presentation.displayNames
import com.shifenmiao.base.utils.ActionUtils
import com.wanbaohe.xiangqi.application.usecase.AudioFeedbackUseCase
import com.wanbaohe.xiangqi.application.usecase.SettingsUseCase
import com.wanbaohe.xiangqi.component.XiangqiAnalysisComponent
import com.wanbaohe.xiangqi.component.XiangqiGameComponent
import com.wanbaohe.xiangqi.component.XiangqiLibraryComponent
import com.wanbaohe.xiangqi.data.XiangqiSettings
import com.wanbaohe.xiangqi.data.XiangqiTTSTemplate
import com.shifenmiao.interfaces.singleton.AppContext
import com.wanbaohe.xiangqi.R
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.io.File

class XiangqiRouterComponent @AssistedInject constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val type: Screen.XiangqiRouter.Type?,
    @Assisted val onGoBack: () -> Unit,
    @Assisted val onNavigate: (Screen) -> Unit,
    libraryFactory: XiangqiLibraryComponent.Factory,
    private val gameFactory: XiangqiGameComponent.Factory,
    private val analysisFactory: XiangqiAnalysisComponent.Factory,
    private val settingsUseCase: SettingsUseCase,
    private val soundPlayer: SoundPlayer,
    private val audioFeedback: AudioFeedbackUseCase,
    private val ttsService: TTSService,
    private val aiEngineManager: AIEngineManager,
    private val xiangqiAiStore: XiangqiAiStore,
    aiEngineCatalogManager: AIEngineCatalogManager,
    private val gameQuery: GameQueryUseCase,
    private val createGame: CreateGameUseCase,
    private val promptDao: PromptDao,
    val modelSection: XiangqiModelSection,
    private val engineWeights: XiangqiEngineWeights,
    dispatchersHolder: DispatchersHolder,
) : BaseComponent(dispatchersHolder, componentContext) {

    sealed interface SettingsAction {
        data object PreviewTTSConfig : SettingsAction
        data object PreviewMoveSound : SettingsAction
        data object PreviewCheckSound : SettingsAction
        data object PreviewBackgroundMusic : SettingsAction
        data object StopBackgroundMusic : SettingsAction
        data class GenerateTTS(val tag: String) : SettingsAction
        data class RegenerateTTS(val tag: String) : SettingsAction
        data class PlayTTS(val tag: String) : SettingsAction
    }

    enum class Tab { Play, Analyze, Library, Settings }

    sealed interface Child {
        data object PlayHome : Child
        data object AnalysisHome : Child
        data object Settings : Child
        data class Library(val component: XiangqiLibraryComponent) : Child
        data class Game(val component: XiangqiGameComponent) : Child
        data class Analysis(val component: XiangqiAnalysisComponent) : Child
    }

    @Serializable
    sealed interface Route {
        @Serializable @SerialName("PlayHome") data object PlayHome : Route
        @Serializable @SerialName("AnalysisHome") data object AnalysisHome : Route
        @Serializable @SerialName("Library") data object Library : Route
        @Serializable @SerialName("Settings") data object Settings : Route
        @Serializable @SerialName("Game") data class Game(val gameId: String) : Route
        @Serializable @SerialName("Analysis") data class Analysis(val gameId: String, val initialPly: Int = -1) : Route
    }

    val xiangqiSettings: StateFlow<XiangqiSettings> = settingsUseCase.observe()
        .mapToLegacy()
        .stateIn(componentScope, SharingStarted.WhileSubscribed(5_000), XiangqiSettings())

    val currentAIEngine: StateFlow<AiEngine> = aiEngineManager.fastAIEngine
    val duelEngineA: StateFlow<AiEngine> = aiEngineManager.duelEngineA
    val duelEngineB: StateFlow<AiEngine> = aiEngineManager.duelEngineB

    val xiangqiAiConfig: StateFlow<XiangqiAiConfig> = xiangqiAiStore.observe()
        .stateIn(componentScope, SharingStarted.WhileSubscribed(5_000), XiangqiAiConfig())

    val allAiEngines: StateFlow<List<AiEngine>> =
        aiEngineCatalogManager.observeAvailableEngines()
            .stateIn(componentScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val modelsByProvider: StateFlow<Map<String, List<AiModel>>> =
        aiEngineCatalogManager.observeModelsByProvider()
            .stateIn(componentScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val ttsConfig: Flow<TTSConfig> = ttsService.observeConfig()

    private val _runningSettingsActions = MutableStateFlow<Set<SettingsAction>>(emptySet())
    val runningSettingsActions: StateFlow<Set<SettingsAction>> = _runningSettingsActions.asStateFlow()

    /**
     * 端侧象棋引擎(离线引擎)对设置页暴露的状态。
     *
     * [isPackaged] 是编译期事实(离线构建没放 jniLibs 时恒为 false),运行期不变;
     * 安装状态由 [XiangqiEngineWeights] 单例持有,所以退出设置页不会中断下载。
     */
    val isLocalEnginePackaged: Boolean = modelSection.isPackaged()
    val localEngineWeights: XiangqiEngineWeights get() = engineWeights
    val localEngineInstallState: StateFlow<EngineWeights.InstallState> = engineWeights.state

    fun downloadLocalEngine() {
        engineWeights.startDownload()
    }

    fun cancelLocalEngineDownload() {
        engineWeights.cancelDownload()
    }

    var preparation by mutableStateOf(GamePreparation())
        private set
    var preparationSetupDraft by mutableStateOf<BoardSetupDraft?>(null)
        private set
    var isStartingPreparation by mutableStateOf(false)
        private set
    var isRestoringRecentGame by mutableStateOf(type == null)
        private set
    private var preparationTouched = false
    private var preparationStartAttempt = 0L

    fun prepareGame(game: GamePreparation) {
        preparationTouched = true
        pauseBeforeLeavingGame {
            preparation = game
            preparationSetupDraft = null
            selectedGameId = null
            navigation.replaceAll(Route.PlayHome)
        }
    }

    fun preparationAiConfig(side: Side): GameAiPlayerConfig {
        val slot = preparation.setup.mode.engineSlotFor(side)
        val engine = when (slot) {
            EngineSlot.FAST -> aiEngineManager.getFastAiEngine()
            EngineSlot.DUEL_A -> aiEngineManager.getDuelEngineA()
            EngineSlot.DUEL_B -> aiEngineManager.getDuelEngineB()
        }
        return preparation.aiConfigFor(side)
            ?: GameAiPlayerConfig.capture(xiangqiAiConfig.value.sourceFor(slot), engine)
    }

    fun preparationUiState(): XiangqiGameUiState {
        val red = preparationAiConfig(Side.RED).displayNames()
        val black = preparationAiConfig(Side.BLACK).displayNames()
        return XiangqiGameUiState(
            title = preparation.title,
            mode = preparation.setup.mode,
            boardState = FenCodec.parse(preparation.initialFen),
            initialFen = preparation.initialFen,
            status = GameStatus.NOT_STARTED,
            redPlayerType = preparation.setup.playerTypeFor(Side.RED),
            blackPlayerType = preparation.setup.playerTypeFor(Side.BLACK),
            redAiServiceName = red.first,
            redAiModelName = red.second,
            blackAiServiceName = black.first,
            blackAiModelName = black.second,
            isLoaded = !isRestoringRecentGame,
            isUpdating = isStartingPreparation,
            origin = preparation.origin,
        )
    }

    val canSwapPreparationSides: Boolean
        get() {
            if (isStartingPreparation || isRestoringRecentGame || preparationSetupDraft != null) return false
            val redSeat = preparation.setup.seats.firstOrNull { it.side == Side.RED } ?: return false
            val blackSeat = preparation.setup.seats.firstOrNull { it.side == Side.BLACK } ?: return false
            val redCfg = if (redSeat.playerType == PlayerType.LLM) preparationAiConfig(Side.RED) else null
            val blackCfg = if (blackSeat.playerType == PlayerType.LLM) preparationAiConfig(Side.BLACK) else null
            return redSeat.playerType != blackSeat.playerType || redCfg != blackCfg
        }

    fun swapPreparationSides() {
        if (!canSwapPreparationSides) return
        val redSeat = preparation.setup.seats.firstOrNull { it.side == Side.RED } ?: return
        val blackSeat = preparation.setup.seats.firstOrNull { it.side == Side.BLACK } ?: return
        val redCfg = if (redSeat.playerType == PlayerType.LLM) preparationAiConfig(Side.RED) else null
        val blackCfg = if (blackSeat.playerType == PlayerType.LLM) preparationAiConfig(Side.BLACK) else null
        preparationTouched = true
        preparation = preparation.copy(
            setup = preparation.setup.copy(
                seats = listOf(
                    com.wanbaohe.xiangqi.domain.model.PlayerSeat(Side.RED, blackSeat.playerType),
                    com.wanbaohe.xiangqi.domain.model.PlayerSeat(Side.BLACK, redSeat.playerType),
                ),
            ),
            redAiConfig = if (blackSeat.playerType == PlayerType.LLM) blackCfg else null,
            blackAiConfig = if (redSeat.playerType == PlayerType.LLM) redCfg else null,
        )
    }

    fun switchPreparationAi(side: Side, source: XiangqiAiSource) {
        if (source == preparationAiConfig(side).source) return
        preparationTouched = true
        val slot = preparation.setup.mode.engineSlotFor(side)
        val engine = when (slot) {
            EngineSlot.FAST -> aiEngineManager.getFastAiEngine()
            EngineSlot.DUEL_A -> aiEngineManager.getDuelEngineA()
            EngineSlot.DUEL_B -> aiEngineManager.getDuelEngineB()
        }
        preparation = preparation.withAiConfig(side, GameAiPlayerConfig.capture(source, engine))
        switchAiSource(slot, source)
    }

    fun switchPreparationModel(side: Side, engine: AiEngine, model: AiModel) {
        val slot = preparation.setup.mode.engineSlotFor(side)
        when (slot) {
            EngineSlot.FAST -> aiEngineManager.switchFastModel(engine, model)
            EngineSlot.DUEL_A -> aiEngineManager.setDuelEngineA(engine.copy(model = model))
            EngineSlot.DUEL_B -> aiEngineManager.setDuelEngineB(engine.copy(model = model))
        }
        preparationTouched = true
        preparation = preparation.withAiConfig(
            side, GameAiPlayerConfig.capture(XiangqiAiSource.WorkingModel, engine.copy(model = model)),
        )
        switchAiSource(slot, XiangqiAiSource.WorkingModel)
    }

    fun beginPreparationSetup() {
        preparationTouched = true
        preparationSetupDraft = BoardSetupDraft(FenCodec.parse(preparation.initialFen))
    }

    fun updatePreparationSetup(draft: BoardSetupDraft) {
        preparationSetupDraft = draft
    }

    fun cancelPreparationSetup() {
        preparationSetupDraft = null
    }

    fun finishPreparationSetup() {
        val draft = preparationSetupDraft ?: return
        if (draft.hasChanges) {
            if (SetupPositionValidator.validate(draft.startPosition()) != null) {
                ActionUtils.showToast(R.string.xiangqi_setup_invalid)
                return
            }
            preparation = preparation.copy(initialFen = FenCodec.encode(draft.startPosition()))
        }
        preparationSetupDraft = null
    }

    fun startPreparation() {
        if (isStartingPreparation || isRestoringRecentGame || preparationSetupDraft != null) return
        val draft = preparation
        if (SetupPositionValidator.validate(FenCodec.parse(draft.initialFen)) != null) {
            ActionUtils.showToast(R.string.xiangqi_setup_invalid)
            return
        }
        preparationTouched = true
        isStartingPreparation = true
        val attempt = ++preparationStartAttempt
        componentScope.launch {
            try {
                val resolved = createGame.resolvePreparation(draft)
                val configs = listOfNotNull(resolved.redAiConfig, resolved.blackAiConfig)
                if (configs.any { it.source == XiangqiAiSource.LocalEngine } &&
                    (!isLocalEnginePackaged || localEngineInstallState.value !is EngineWeights.InstallState.Installed)
                ) {
                    finishPreparationStart(attempt)
                    ActionUtils.showToast(R.string.xiangqi_setup_local_engine_required)
                    return@launch
                }
                val start = {
                    componentScope.launch {
                        try {
                            if (isCurrentPreparationStart(attempt, draft)) {
                                val title = resolved.title.ifBlank {
                                    AppContext.getString(
                                        when {
                                            resolved.origin != null -> R.string.xiangqi_setup_practice
                                            resolved.setup.mode == GameMode.LOCAL_PVP -> R.string.xiangqi_mode_local
                                            resolved.setup.mode == GameMode.LLM_VS_LLM -> R.string.xiangqi_mode_ai_vs_ai
                                            else -> R.string.xiangqi_mode_ai
                                        },
                                    )
                                }
                                val gameId = createGame.createPrepared(resolved.copy(title = title))
                                if (isCurrentPreparationStart(attempt, draft)) openGame(gameId, startImmediately = true)
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            if (attempt == preparationStartAttempt) ActionUtils.showToast(R.string.xiangqi_game_not_found)
                        } finally {
                            finishPreparationStart(attempt)
                        }
                    }
                    Unit
                }
                if (configs.any { it.source.requiresLogin }) {
                    ActionUtils.ensureLoginAndCheckPoints(
                        source = "xiangqi_preparation",
                        point = configs.maxOf { it.source.startPoints },
                        onLoginFailure = {
                            finishPreparationStart(attempt)
                            ActionUtils.showToast(com.shifenmiao.core.R.string.login_failed)
                        },
                        onPointsFailure = { finishPreparationStart(attempt) },
                        onVerifyDismiss = { finishPreparationStart(attempt) },
                        onSuccess = start,
                    )
                } else {
                    start()
                }
            } catch (cancelled: CancellationException) {
                finishPreparationStart(attempt)
                throw cancelled
            } catch (_: Exception) {
                if (attempt == preparationStartAttempt) ActionUtils.showToast(R.string.xiangqi_game_not_found)
                finishPreparationStart(attempt)
            }
        }
    }

    private fun isCurrentPreparationStart(attempt: Long, draft: GamePreparation): Boolean =
        attempt == preparationStartAttempt && isStartingPreparation && preparation == draft &&
            lifecycle.state >= Lifecycle.State.STARTED && childStack.value.active.configuration == Route.PlayHome

    private fun finishPreparationStart(attempt: Long) {
        if (attempt == preparationStartAttempt) isStartingPreparation = false
    }

    private fun cancelPreparationStart() {
        preparationStartAttempt++
        isStartingPreparation = false
    }

    val libraryComponent: XiangqiLibraryComponent = libraryFactory(
        componentContext = componentContext.childContext("xiangqi_library_shared"),
        onGoBack = ::navigateBack,
        onNavigate = ::handleInternalNavigation,
        onPrepareGame = ::prepareGame,
    )

    private val navigation = StackNavigation<Route>()
    private val gamesToStart = mutableSetOf<String>()

    val childStack: Value<ChildStack<Route, Child>> = childStack(
        source = navigation,
        serializer = Route.serializer(),
        initialConfiguration = type.toInitialRoute(),
        handleBackButton = false,
        childFactory = ::createChild,
    )

    private var selectedGameId: String? = childStack.value.items.asReversed().firstNotNullOfOrNull {
        when (val route = it.configuration) {
            is Route.Game -> route.gameId
            is Route.Analysis -> route.gameId
            else -> null
        }
    }

    var pendingJoinRoomId by mutableStateOf(type.initialJoinRoomId())
        private set

    private var backgroundPreviewActive = false

    init {
        lifecycle.doOnStop {
            cancelPreparationStart()
            gamesToStart.clear()
            stopSettingsPreview()
        }
        maybeOpenRecentGame()
        lifecycle.doOnStart {
            if (childStack.value.active.configuration == Route.AnalysisHome) openRecentAnalysis()
        }
        lifecycle.doOnDestroy {
            soundPlayer.stopBackground()
            soundPlayer.stopEffect()
        }
    }

    fun selectTab(tab: Tab) {
        if (tab != Tab.Settings) stopSettingsPreview()
        when (tab) {
            Tab.Play -> openPlayTab()
            Tab.Analyze -> openAnalyzeTab()
            Tab.Library -> openLibrary()
            Tab.Settings -> pauseBeforeLeavingGame { navigation.replaceAll(Route.Settings) }
        }
    }

    fun openLibrary() {
        stopSettingsPreview()
        pauseBeforeLeavingGame { navigation.replaceAll(Route.Library) }
    }
    fun openGame(gameId: String, startImmediately: Boolean = false) {
        stopSettingsPreview()
        selectedGameId = gameId
        val route = Route.Game(gameId)
        if (childStack.value.active.configuration == route) return
        if (startImmediately) gamesToStart.add(gameId)
        val current = childStack.value.active.configuration
        pauseBeforeLeavingGame {
            if (current == Route.Library) navigation.replaceAll(Route.Library, route)
            else navigation.replaceAll(route)
        }
    }
    fun openAnalysis(gameId: String, initialPly: Int = -1, fromTab: Boolean = false) {
        stopSettingsPreview()
        if (gameId.isBlank()) {
            openRecentAnalysis(fromTab = fromTab)
            return
        }
        selectedGameId = gameId
        val route = Route.Analysis(gameId, initialPly)
        if (childStack.value.active.configuration == route) return
        val current = childStack.value.active.configuration
        pauseBeforeLeavingGame {
            if (!fromTab && (current == Route.Library || current is Route.Game)) {
                navigation.replaceAll(current, route)
            } else {
                navigation.replaceAll(route)
            }
        }
    }
    fun joinOnlineRoom(roomId: String) {
        pauseBeforeLeavingGame { pendingJoinRoomId = roomId.trim() }
    }
    fun clearPendingJoinRoom() { pendingJoinRoomId = "" }
    fun exitModule() {
        stopSettingsPreview()
        pauseBeforeLeavingGame(onGoBack)
    }
    fun navigateBack() {
        stopSettingsPreview()
        val child = childStack.value.active.instance
        if (child is Child.Game && child.component.setupDraft != null) {
            child.component.cancelSetup()
            return
        }
        if (preparationSetupDraft != null && child == Child.PlayHome) {
            cancelPreparationSetup()
            return
        }
        pauseBeforeLeavingGame {
            val active = childStack.value.active.configuration
            when {
                childStack.value.items.size > 1 -> navigation.pop()
                tabOf(active) != Tab.Play -> navigation.replaceAll(playTabRoute())
                else -> onGoBack()
            }
        }
    }

    private fun pauseBeforeLeavingGame(onPaused: () -> Unit) {
        val child = childStack.value.active.instance
        if (child == Child.PlayHome && isStartingPreparation) cancelPreparationStart()
        if (child is Child.Game) child.component.pauseBeforeNavigating(onPaused) else onPaused()
    }

    fun tabOf(route: Route): Tab = when (route) {
        Route.PlayHome, is Route.Game -> Tab.Play
        Route.AnalysisHome, is Route.Analysis -> Tab.Analyze
        Route.Library -> Tab.Library
        Route.Settings -> Tab.Settings
    }

    fun canPop(): Boolean = childStack.value.items.size > 1

    fun updateMoveSoundUrl(url: String) { componentScope.launch { settingsUseCase.updateMoveSoundUrl(url) } }
    fun updateBackgroundMusicUrl(url: String) { componentScope.launch { settingsUseCase.updateBackgroundMusicUrl(url) } }
    fun updateCheckSoundUrl(url: String) { componentScope.launch { settingsUseCase.updateCheckSoundUrl(url) } }
    fun updateTTSEnabled(enabled: Boolean) {
        componentScope.launch {
            settingsUseCase.updateTTSEnabled(enabled)
            if (enabled) audioFeedback.prepareCustomVoice(settingsUseCase.current())
        }
    }
    fun updateSoundEnabled(enabled: Boolean) {
        componentScope.launch { settingsUseCase.updateSoundEnabled(enabled) }
        if (!enabled) {
            backgroundPreviewActive = false
            soundPlayer.stopBackground()
            soundPlayer.stopEffect()
        }
    }
    fun updateTTSTemplateText(tag: String, text: String) {
        componentScope.launch {
            settingsUseCase.updateTTSTemplateText(tag, text)
            audioFeedback.prepareCustomVoice(settingsUseCase.current())
        }
    }

    fun switchAiModel(engine: AiEngine, model: AiModel) { aiEngineManager.switchFastModel(engine, model) }
    fun switchDuelEngineA(engine: AiEngine, model: AiModel) { aiEngineManager.setDuelEngineA(engine.copy(model = model)) }
    fun switchDuelEngineB(engine: AiEngine, model: AiModel) { aiEngineManager.setDuelEngineB(engine.copy(model = model)) }

    fun switchAiSource(slot: EngineSlot, source: XiangqiAiSource) {
        componentScope.launch {
            xiangqiAiStore.update(slot, source)
        }
    }

    fun openAiModelSettings() {
        stopSettingsPreview()
        pauseBeforeLeavingGame { onNavigate(Screen.AISettings(Screen.AISettings.Type.WorkingModel)) }
    }
    fun openXiangqiPromptSettings() {
        componentScope.launch {
            val prompt = promptDao.getSystemPromptByKey(PromptEntity.SYSTEM_PROMPT_KEY_XIANGQI_MOVE)
            if (prompt != null) {
                stopSettingsPreview()
                pauseBeforeLeavingGame { onNavigate(Screen.SystemPromptDetail(promptId = prompt.id)) }
            }
        }
    }
    fun openTTSConfigSettings() {
        stopSettingsPreview()
        pauseBeforeLeavingGame { onNavigate(Screen.TTSSettings) }
    }

    fun showTTSLoginIfNeeded(source: String, onSuccess: () -> Unit) {
        if (ttsService.isProxyRoute()) {
            ActionUtils.showLogin(source = source, onSuccess = onSuccess)
        } else {
            onSuccess()
        }
    }

    fun generateTTS(template: XiangqiTTSTemplate, customText: String) {
        runSettingsAction(SettingsAction.GenerateTTS(template.tag)) {
            val text = customText.ifBlank { template.defaultText() }
            ttsService.synthesize(text = text, tag = template.tag)
        }
    }

    fun regenerateTTS(template: XiangqiTTSTemplate, customText: String) {
        runSettingsAction(SettingsAction.RegenerateTTS(template.tag)) {
            val text = customText.ifBlank { template.defaultText() }
            ttsService.regenerate(text = text, tag = template.tag)
        }
    }

    fun playTTSAudio(template: XiangqiTTSTemplate, customText: String) {
        runSettingsAction(SettingsAction.PlayTTS(template.tag)) {
            val text = customText.ifBlank { template.defaultText() }
            val audio = ttsService.getAudioByTextAndTag(text, template.tag)
            if (audio != null) {
                soundPlayer.playLocalFile(File(audio.filePath))
            } else {
                ttsService.synthesize(text = text, tag = template.tag)
                    .onSuccess { file -> soundPlayer.playLocalFile(file) }
            }
        }
    }

    fun previewTTSConfig() {
        runSettingsAction(SettingsAction.PreviewTTSConfig) {
            ttsService.synthesize(text = AppContext.getString(R.string.xiangqi_tts_test_text), tag = TTSService.PREVIEW_TAG)
                .onSuccess { file -> soundPlayer.playLocalFile(file) }
        }
    }

    fun previewMoveSound() = previewSound(
        action = SettingsAction.PreviewMoveSound,
        url = xiangqiSettings.value.moveSoundUrl,
        defaultUrl = XiangqiAudioDefaults.MOVE,
    )

    fun previewCheckSound() = previewSound(
        action = SettingsAction.PreviewCheckSound,
        url = xiangqiSettings.value.checkSoundUrl,
        defaultUrl = XiangqiAudioDefaults.CHECK,
    )

    fun previewBackgroundMusic() {
        backgroundPreviewActive = true
        runSettingsAction(SettingsAction.PreviewBackgroundMusic) {
            // 没填 URL 就试听内置的默认 BGM，否则点"试听"什么也听不到
            val url = xiangqiSettings.value.backgroundMusicUrl
                .ifBlank { XiangqiAudioDefaults.BACKGROUND }
            soundPlayer.playBackground(url)
        }
    }

    fun stopBackgroundMusicPreview() {
        runSettingsAction(SettingsAction.StopBackgroundMusic) {
            stopSettingsPreview()
        }
    }

    private fun stopSettingsPreview() {
        if (!backgroundPreviewActive) return
        backgroundPreviewActive = false
        soundPlayer.stopBackground()
    }

    private fun previewSound(action: SettingsAction, url: String, defaultUrl: String) {
        runSettingsAction(action) {
            // 没填 URL 就试听内置默认音, 否则点"试听"什么也听不到
            soundPlayer.playEffect(url.ifBlank { defaultUrl })
        }
    }

    private fun runSettingsAction(
        action: SettingsAction,
        block: suspend () -> Unit,
    ) {
        componentScope.launch {
            markSettingsActionRunning(action, true)
            try {
                block()
            } finally {
                markSettingsActionRunning(action, false)
            }
        }
    }

    private fun markSettingsActionRunning(
        action: SettingsAction,
        isRunning: Boolean,
    ) {
        _runningSettingsActions.value = if (isRunning) {
            _runningSettingsActions.value + action
        } else {
            _runningSettingsActions.value - action
        }
    }

    private fun createChild(route: Route, context: ComponentContext): Child = when (route) {
        Route.PlayHome -> Child.PlayHome
        Route.AnalysisHome -> Child.AnalysisHome
        Route.Library -> Child.Library(libraryComponent)
        Route.Settings -> Child.Settings
        is Route.Game -> Child.Game(gameFactory(
            context, route.gameId, ::navigateBack, ::handleInternalNavigation, ::prepareGame, gamesToStart.remove(route.gameId),
        ))
        is Route.Analysis -> Child.Analysis(analysisFactory(
            context, route.gameId, route.initialPly, ::navigateBack, ::handleInternalNavigation, ::prepareGame,
        ))
    }

    private fun playTabRoute(): Route = selectedGameId?.let(Route::Game) ?: Route.PlayHome

    private fun openPlayTab(clearSelectedGame: Boolean = false) {
        if (clearSelectedGame) selectedGameId = null
        val route = playTabRoute()
        if (childStack.value.active.configuration == route) return
        pauseBeforeLeavingGame { navigation.replaceAll(route) }
    }

    private fun maybeOpenRecentGame() {
        if (type != null) return
        componentScope.launch {
            val recent = GameQueryUseCase.mostRecentUnfinishedHumanAiGame(gameQuery.observeAll().first())
            if (recent != null && !preparationTouched && childStack.value.active.configuration == Route.PlayHome) {
                selectedGameId = recent.id
                navigation.replaceCurrent(Route.Game(recent.id))
            }
            isRestoringRecentGame = false
        }
    }

    private fun openAnalyzeTab() {
        val gameId = selectedGameId
        val child = childStack.value.active.instance
        when {
            child is Child.Game && child.component.gameId == gameId ->
                openAnalysis(gameId, child.component.uiState.currentPly, fromTab = true)
            gameId.isNullOrBlank() -> openRecentAnalysis(fromTab = true)
            else -> openAnalysis(gameId, fromTab = true)
        }
    }

    private fun openRecentAnalysis(fromTab: Boolean = true) {
        preparationTouched = true
        val sourceRoute = childStack.value.active.configuration
        val sourceGameId = selectedGameId
        componentScope.launch {
            val recent = GameQueryUseCase.mostRecentGameForAnalysis(gameQuery.observeAll().first())
            if (lifecycle.state < Lifecycle.State.STARTED ||
                childStack.value.active.configuration != sourceRoute || selectedGameId != sourceGameId
            ) return@launch
            if (recent != null) openAnalysis(recent.id, fromTab = fromTab)
            else pauseBeforeLeavingGame { navigation.replaceAll(Route.AnalysisHome) }
        }
    }

    private fun handleInternalNavigation(screen: Screen) {
        when (screen) {
            is Screen.XiangqiRouter -> when (val target = screen.type) {
                null -> openPlayTab(clearSelectedGame = true)
                Screen.XiangqiRouter.Type.Library -> openLibrary()
                is Screen.XiangqiRouter.Type.Game -> openGame(target.gameId)
                is Screen.XiangqiRouter.Type.Analysis -> openAnalysis(target.gameId, target.initialPly)
                is Screen.XiangqiRouter.Type.JoinOnlineRoom -> joinOnlineRoom(target.roomId)
            }
            else -> pauseBeforeLeavingGame { onNavigate(screen) }
        }
    }

    private fun Screen.XiangqiRouter.Type?.toInitialRoute(): Route = when (this) {
        is Screen.XiangqiRouter.Type.Game -> Route.Game(gameId)
        is Screen.XiangqiRouter.Type.Analysis ->
            if (gameId.isBlank()) Route.AnalysisHome else Route.Analysis(gameId, initialPly)
        Screen.XiangqiRouter.Type.Library -> Route.Library
        is Screen.XiangqiRouter.Type.JoinOnlineRoom -> Route.PlayHome
        null -> Route.PlayHome
    }

    private fun Screen.XiangqiRouter.Type?.initialJoinRoomId(): String = when (this) {
        is Screen.XiangqiRouter.Type.JoinOnlineRoom -> roomId.trim()
        else -> ""
    }

    private fun kotlinx.coroutines.flow.Flow<com.wanbaohe.xiangqi.application.port.outbound.AudioSettings>.mapToLegacy() =
        map { it.toLegacy() }

    private fun com.wanbaohe.xiangqi.application.port.outbound.AudioSettings.toLegacy() = XiangqiSettings(
        moveSoundUrl = moveSoundUrl,
        backgroundMusicUrl = backgroundMusicUrl,
        checkSoundUrl = checkSoundUrl,
        ttsEnabled = ttsEnabled,
        ttsTemplateTexts = ttsTemplateTexts,
        soundEnabled = soundEnabled,
    )

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            type: Screen.XiangqiRouter.Type?,
            onGoBack: () -> Unit,
            onNavigate: (Screen) -> Unit,
        ): XiangqiRouterComponent
    }
}
