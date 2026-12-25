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

package com.wanbaohe.poem.component

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.material3.ColorScheme
import com.arkivanov.decompose.ComponentContext
import com.arkivanov.essenty.lifecycle.doOnDestroy
import com.shifenmiao.base.audio.NetworkAudioPlayer
import com.shifenmiao.base.utils.ActionUtils
import com.shifenmiao.base.utils.StringUtils
import com.shifenmiao.common.utils.BaseUtils
import com.shifenmiao.model.ai.event.MainClickEvent
import com.shifenmiao.model.ai.event.MainClickEventFrom
import com.shifenmiao.model.ai.event.MainShowType
import com.shifenmiao.model.event.AppEventBus
import com.shifenmiao.storage.MMKVName
import com.shifenmiao.storage.TokenStorage
import com.shifenmiao.tts.service.TTSService
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.domain.image.ImageShareProvider
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.image.model.ImageInfo
import com.t8rin.logger.makeLog
import com.tencent.mmkv.MMKV
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.engine.android.EngineController
import com.wanbaohe.poem.R
import com.wanbaohe.poem.model.Poem
import com.wanbaohe.poem.model.PoemDisplayMode
import com.wanbaohe.poem.model.PoemMoodAnalyzer
import com.wanbaohe.poem.model.PoemProsodyAnalyzer
import com.wanbaohe.poem.model.PoemSealConfig
import com.wanbaohe.poem.model.PoemSealInk
import com.wanbaohe.poem.model.PoemSealShape
import com.wanbaohe.poem.model.PoemStarterCatalog
import com.wanbaohe.poem.model.PoemStudyTab
import com.wanbaohe.poem.model.ProsodyTone
import com.wanbaohe.poem.model.isPinyinAligned
import com.wanbaohe.poem.screen.splitPoemSegments
import com.wanbaohe.poem.service.PoemGameEngine
import com.wanbaohe.poem.service.PoemInsightService
import com.wanbaohe.poem.service.PoemOfflineState
import com.wanbaohe.poem.service.PoemService
import com.wanbaohe.poem.ui.PoemStageProtocol
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class PoemComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted("poemId") poemId: Long?,
    @Assisted val onGoBack: () -> Unit,
    @Assisted val onNavigate: (Screen) -> Unit,
    @ApplicationContext private val appContext: Context,
    private val poemService: PoemService,
    private val insightService: PoemInsightService,
    val gameEngine: PoemGameEngine,
    private val ttsService: TTSService,
    private val networkAudioPlayer: NetworkAudioPlayer,
    private val shareProvider: ImageShareProvider<Bitmap>,
    dispatchersHolder: DispatchersHolder,
) : BaseComponent(dispatchersHolder, componentContext) {

    private val prefs: MMKV = MMKV.mmkvWithID(MMKVName.POEM_FILTER)

    val engineController: EngineController = EngineController(PoemStageProtocol.GAME_ID)

    private val _uiState = MutableStateFlow(
        PoemUiState(
            displayMode = PoemDisplayMode.fromKey(prefs.decodeString(KEY_DISPLAY_MODE)),
            audioEnabled = prefs.decodeBool(KEY_AUDIO_ENABLED, true),
            staticBackdrop = prefs.decodeBool(KEY_STATIC_BACKDROP, false),
            customFontPath = prefs.decodeString(KEY_CUSTOM_FONT_PATH)?.takeIf { it.isNotBlank() },
            customFontName = prefs.decodeString(KEY_CUSTOM_FONT_NAME)?.takeIf { it.isNotBlank() },
            prosodyGuqinEnabled = prefs.decodeBool(KEY_PROSODY_GUQIN, false),
            sealConfig = PoemSealConfig(
                customText = prefs.decodeString(KEY_SEAL_TEXT).orEmpty(),
                shape = PoemSealShape.fromKey(prefs.decodeString(KEY_SEAL_SHAPE)),
                ink = PoemSealInk.fromKey(prefs.decodeString(KEY_SEAL_INK)),
                preferSolidWhenFavorited = prefs.decodeBool(KEY_SEAL_SOLID, true),
            ),
            bestFeihuaStreak = prefs.decodeInt(KEY_BEST_FEIHUA, 0),
            bestMosaicStreak = prefs.decodeInt(KEY_BEST_MOSAIC, 0),
        )
    )
    val uiState = _uiState.asStateFlow()

    /** 当前展示的诗词 id;为空表示尚未选择 */
    private val currentPoemId = MutableStateFlow(poemId)

    /** 用户主动选择/生成过后,不再用「最新一条历史」自动回填 */
    private var userDrivenSelection = poemId != null

    /** 是否已为首次空历史写入过初遇名篇 */
    private var starterSeeded = false

    /** 记录上次已同步至引擎的诗词 id，区分初次进入（静音）与翻页切换（轻拨古琴泛音） */
    private var lastSyncedPoemId: Long? = null

    /** 已尝试过自动生成拼音的诗词 id,避免重复触发 */
    private val pinyinAttempts = mutableSetOf<Long>()

    init {
        lifecycle.doOnDestroy {
            stopRecite()
            stopAutoStrum()
            engineController.close()
        }

        // 在 IO 线程一次性加载 2 枚微 WebP（宣纸纤维 + 4 合 1 水墨图集）到 OpenGL ES 3.0
        componentScope.launch(ioDispatcher) {
            PoemStageProtocol.uploadMicroTextures(appContext, engineController)
        }

        // 同步初始音效与动效偏好（默认开启轻古琴音效）
        PoemStageProtocol.sendPlayback(
            controller = engineController,
            reciteActive = false,
            audioEnabled = _uiState.value.audioEnabled,
            staticMode = _uiState.value.staticBackdrop,
        )

        poemService.refreshOfflineState()
        componentScope.launch {
            poemService.offlineState.collect { offlineState ->
                val count = if (offlineState is PoemOfflineState.Ready) {
                    poemService.localPoemCount()
                } else {
                    0L
                }
                _uiState.update { it.copy(offlineState = offlineState, offlinePoemCount = count) }
            }
        }

        // 历史记录:全量供滑动翻页与书案/弹层;首次无历史时自动载入「今日初遇卷」消灭冷清空态
        componentScope.launch {
            poemService.observeHistory().collect { history ->
                _uiState.update { it.copy(history = history) }
                if (!userDrivenSelection && currentPoemId.value == null) {
                    val first = history.firstOrNull()
                    if (first != null) {
                        currentPoemId.value = first.id
                    } else if (!starterSeeded) {
                        starterSeeded = true
                        val starter = PoemStarterCatalog.pickDailyStarter()
                        componentScope.launch(ioDispatcher) {
                            poemService.upsertPoem(starter)
                            currentPoemId.value = starter.id
                        }
                    }
                }
            }
        }

        // 当前诗词:响应式观察,拼音/解读/翻译/收藏异步写库后自动刷新并同步水墨意境
        componentScope.launch {
            currentPoemId.filterNotNull().flatMapLatest { id ->
                poemService.observePoem(id)
            }.collect { poem ->
                val nextMood = PoemMoodAnalyzer.analyze(poem)
                val poemChanged = poem != null && poem.id != lastSyncedPoemId
                val shouldChime = poemChanged && lastSyncedPoemId != null
                if (poem != null) {
                    lastSyncedPoemId = poem.id
                    PoemStageProtocol.sendMood(engineController, nextMood, playChime = shouldChime)
                }
                if (poemChanged) {
                    stopAutoStrum()
                }
                _uiState.update { state ->
                    state.copy(
                        poem = poem,
                        mood = nextMood,
                        isLoading = false,
                        revealedVeilKeys = if (poemChanged) emptySet() else state.revealedVeilKeys,
                        focusedLineIndex = if (poemChanged) null else state.focusedLineIndex,
                        activeGuqinCharKey = if (poemChanged) null else state.activeGuqinCharKey,
                    )
                }
                maybeGeneratePinyin(poem)
            }
        }
    }

    // ── OpenGL ES 3.0 舞台同步 ──────────────────────────

    fun syncTheme(scheme: ColorScheme) {
        PoemStageProtocol.sendTheme(engineController, scheme)
    }

    fun updateStageInteraction(
        tiltX: Float,
        tiltY: Float,
        scrollProgress: Float,
        pagerOffset: Float,
        heroCenterX: Float,
        heroCenterY: Float,
        heroRadius: Float,
    ) {
        PoemStageProtocol.sendInteraction(
            controller = engineController,
            tiltX = tiltX,
            tiltY = tiltY,
            scrollProgress = scrollProgress,
            pagerOffset = pagerOffset,
            heroCenterX = heroCenterX,
            heroCenterY = heroCenterY,
            heroRadius = heroRadius,
        )
    }

    fun triggerInkRipple(normX: Float, normYFromBottom: Float, strength: Float = 1f) {
        PoemStageProtocol.triggerRipple(engineController, normX, normYFromBottom, strength)
    }

    fun setStagePaused(paused: Boolean) {
        engineController.setPaused(paused)
    }

    // ── 阅读偏好与互动玩法 ──────────────────────────────

    fun setDisplayMode(mode: PoemDisplayMode) {
        prefs.encode(KEY_DISPLAY_MODE, mode.storageKey)
        _uiState.update { it.copy(displayMode = mode, focusedLineIndex = null) }
    }

    fun cycleDisplayMode() {
        setDisplayMode(_uiState.value.displayMode.next())
    }

    fun toggleAudio() {
        val next = !_uiState.value.audioEnabled
        prefs.encode(KEY_AUDIO_ENABLED, next)
        _uiState.update { it.copy(audioEnabled = next) }
        PoemStageProtocol.sendPlayback(
            controller = engineController,
            reciteActive = _uiState.value.isReciting,
            audioEnabled = next,
            staticMode = _uiState.value.staticBackdrop,
        )
    }

    fun toggleStaticBackdrop() {
        val next = !_uiState.value.staticBackdrop
        prefs.encode(KEY_STATIC_BACKDROP, next)
        _uiState.update { it.copy(staticBackdrop = next) }
        PoemStageProtocol.sendPlayback(
            controller = engineController,
            reciteActive = _uiState.value.isReciting,
            audioEnabled = _uiState.value.audioEnabled,
            staticMode = next,
        )
    }

    fun toggleMemoryVeil() {
        _uiState.update {
            it.copy(
                memoryVeilEnabled = !it.memoryVeilEnabled,
                revealedVeilKeys = emptySet(),
            )
        }
    }

    fun revealVeilToken(key: String) {
        _uiState.update { state ->
            val next = if (key in state.revealedVeilKeys) {
                state.revealedVeilKeys - key
            } else {
                state.revealedVeilKeys + key
            }
            state.copy(revealedVeilKeys = next)
        }
    }

    fun revealAllVeils(allKeys: Set<String>) {
        _uiState.update { it.copy(revealedVeilKeys = allKeys) }
    }

    fun toggleFocusLine(index: Int) {
        _uiState.update { state ->
            state.copy(focusedLineIndex = if (state.focusedLineIndex == index) null else index)
        }
    }

    fun setReadingFont(path: String?, name: String?) {
        if (path.isNullOrBlank()) {
            prefs.removeValueForKey(KEY_CUSTOM_FONT_PATH)
            prefs.removeValueForKey(KEY_CUSTOM_FONT_NAME)
        } else {
            prefs.encode(KEY_CUSTOM_FONT_PATH, path)
            prefs.encode(KEY_CUSTOM_FONT_NAME, name.orEmpty())
        }
        _uiState.update {
            it.copy(
                customFontPath = path?.takeIf { p -> p.isNotBlank() },
                customFontName = name?.takeIf { n -> n.isNotBlank() },
            )
        }
    }

    fun selectStudyTab(tab: PoemStudyTab) {
        _uiState.update { it.copy(selectedStudyTab = tab) }
    }

    fun toggleHistoryFavoritesOnly() {
        _uiState.update { it.copy(historyFavoritesOnly = !it.historyFavoritesOnly) }
    }

    fun setZenFullscreen(enabled: Boolean) {
        _uiState.update { it.copy(zenFullscreen = enabled) }
    }

    // ── 平仄格律 & 抚琴弹诗 ──────────────────────────────

    private var autoStrumJob: Job? = null
    private var clearHighlightJob: Job? = null

    fun toggleProsodyGuqin() {
        val next = !_uiState.value.prosodyGuqinEnabled
        prefs.encode(KEY_PROSODY_GUQIN, next)
        if (!next) stopAutoStrum()
        _uiState.update { it.copy(prosodyGuqinEnabled = next, activeGuqinCharKey = null) }
    }

    fun pluckPoemChar(
        charKey: String,
        normX: Float,
        normYFromBottom: Float,
        pitchIndex: Int,
        isPing: Boolean,
        isRhyme: Boolean,
    ) {
        PoemStageProtocol.playGuqinNote(
            controller = engineController,
            normX = normX,
            normYFromBottom = normYFromBottom,
            pitchIndex = pitchIndex,
            isPing = isPing,
            isRhyme = isRhyme,
        )
        _uiState.update { it.copy(activeGuqinCharKey = charKey) }
        clearHighlightJob?.cancel()
        clearHighlightJob = componentScope.launch {
            delay(520L)
            _uiState.update { state ->
                if (state.activeGuqinCharKey == charKey) state.copy(activeGuqinCharKey = null) else state
            }
        }
    }

    fun playGameGuqinNote(pitchIndex: Int, isPing: Boolean, isRhyme: Boolean) {
        PoemStageProtocol.playGuqinNote(
            controller = engineController,
            normX = 0.25f + (pitchIndex % 6) * 0.10f,
            normYFromBottom = 0.45f,
            pitchIndex = pitchIndex,
            isPing = isPing,
            isRhyme = isRhyme,
        )
    }

    fun toggleAutoStrum() {
        if (_uiState.value.isAutoStrumming) {
            stopAutoStrum()
            return
        }
        val poem = _uiState.value.poem ?: return
        val segments = splitPoemSegments(poem)
        if (segments.isEmpty()) return
        val prosodyGrid = PoemProsodyAnalyzer.analyze(
            lineChars = segments.map { seg -> seg.cells.map { it.char } },
            linePinyins = segments.map { it.pinyinTokens },
        )
        if (!_uiState.value.prosodyGuqinEnabled) {
            prefs.encode(KEY_PROSODY_GUQIN, true)
            _uiState.update { it.copy(prosodyGuqinEnabled = true) }
        }
        autoStrumJob?.cancel()
        autoStrumJob = componentScope.launch {
            _uiState.update { it.copy(isAutoStrumming = true) }
            try {
                segments.forEachIndexed { segIdx, seg ->
                    val lineProsody = prosodyGrid.getOrNull(segIdx).orEmpty()
                    seg.cells.indices.forEach { charIdx ->
                        val p = lineProsody.getOrNull(charIdx) ?: return@forEach
                        val key = "$segIdx:$charIdx"
                        val normX = 0.24f + (charIdx.toFloat() / seg.cells.size.coerceAtLeast(1)) * 0.52f
                        val normY = (0.72f - (segIdx.toFloat() / segments.size.coerceAtLeast(1)) * 0.36f).coerceIn(0.25f, 0.80f)
                        PoemStageProtocol.playGuqinNote(
                            controller = engineController,
                            normX = normX,
                            normYFromBottom = normY,
                            pitchIndex = p.pitchIndex,
                            isPing = p.tone == ProsodyTone.PING,
                            isRhyme = p.isRhyme,
                        )
                        _uiState.update { it.copy(activeGuqinCharKey = key) }
                        val stepMs = when {
                            p.isRhyme -> 640L
                            p.tone == ProsodyTone.PING -> 430L
                            else -> 320L
                        }
                        delay(stepMs)
                    }
                    delay(260L)
                }
            } finally {
                _uiState.update { it.copy(isAutoStrumming = false, activeGuqinCharKey = null) }
            }
        }
    }

    fun stopAutoStrum() {
        autoStrumJob?.cancel()
        autoStrumJob = null
        _uiState.update { it.copy(isAutoStrumming = false, activeGuqinCharKey = null) }
    }

    // ── 私人闲章与游乐场记录 ──────────────────────────────

    fun saveSealConfig(config: PoemSealConfig) {
        prefs.encode(KEY_SEAL_TEXT, config.customText)
        prefs.encode(KEY_SEAL_SHAPE, config.shape.storageKey)
        prefs.encode(KEY_SEAL_INK, config.ink.storageKey)
        prefs.encode(KEY_SEAL_SOLID, config.preferSolidWhenFavorited)
        _uiState.update { it.copy(sealConfig = config) }
        PoemStageProtocol.triggerSealStamp(engineController, 0.5f, 0.45f, true)
    }

    fun updateBestFeihuaStreak(streak: Int) {
        if (streak <= _uiState.value.bestFeihuaStreak) return
        prefs.encode(KEY_BEST_FEIHUA, streak)
        _uiState.update { it.copy(bestFeihuaStreak = streak) }
    }

    fun updateBestMosaicStreak(streak: Int) {
        if (streak <= _uiState.value.bestMosaicStreak) return
        prefs.encode(KEY_BEST_MOSAIC, streak)
        _uiState.update { it.copy(bestMosaicStreak = streak) }
    }

    fun openPoemById(id: Long) {
        componentScope.launch(ioDispatcher) {
            val resolved = poemService.getOrResolvePoem(id) ?: return@launch
            selectPoem(resolved.id)
        }
    }

    // ── 收藏落印（主页直接支持） ────────────────────────

    fun toggleFavorite(originNormX: Float = 0.5f, originNormYFromBottom: Float = 0.45f) {
        val poem = _uiState.value.poem ?: return
        val willBeFavorite = !poem.isFavorite
        PoemStageProtocol.triggerSealStamp(
            controller = engineController,
            normX = originNormX,
            normYFromBottom = originNormYFromBottom,
            favorited = willBeFavorite,
        )
        componentScope.launch {
            poemService.toggleFavorite(poem.id)
        }
    }

    // ── 离线诗词库管理 ──────────────────────────────────

    fun refreshOfflineState() = poemService.refreshOfflineState()

    fun startOfflineDownload() = poemService.startOfflineDownload()

    fun cancelOfflineDownload() = poemService.cancelOfflineDownload()

    fun deleteOfflineLibrary() {
        componentScope.launch(ioDispatcher) {
            poemService.deleteOfflineLibrary()
        }
    }

    /** 换一首:优先随机取诗，失败且历史为空时回退内置名篇 */
    fun refresh() {
        if (_uiState.value.isLoading) return
        componentScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    error = null,
                    insightError = null,
                    translationError = null,
                    streamingInsight = null,
                    streamingReasoning = null,
                )
            }
            poemService.fetchRandomPoem()
                .onSuccess { poem ->
                    userDrivenSelection = true
                    currentPoemId.value = poem.id
                    _uiState.update { it.copy(isLoading = false, error = null) }
                }
                .onFailure { e ->
                    // 离线且网络异常时，从内置 12 首名篇轮换，避免直接卡死在错误页
                    val existingId = _uiState.value.poem?.id
                    val fallback = PoemStarterCatalog.poems.firstOrNull { it.id != existingId }
                    if (fallback != null && _uiState.value.poem == null) {
                        poemService.upsertPoem(fallback)
                        userDrivenSelection = true
                        currentPoemId.value = fallback.id
                        _uiState.update { it.copy(isLoading = false, error = null) }
                    } else {
                        _uiState.update { it.copy(isLoading = false, error = e.message) }
                        AppToastHost.showFailureToast(R.string.poem_load_failed)
                    }
                }
        }
    }

    /** 历史/书案点选:回填到主诗卷 */
    fun selectPoem(id: Long) {
        userDrivenSelection = true
        _uiState.update {
            it.copy(
                error = null,
                insightError = null,
                translationError = null,
                streamingInsight = null,
                streamingReasoning = null,
            )
        }
        currentPoemId.value = id
    }

    /** 键盘/快捷上一首下一首（按历史顺序） */
    fun stepHistory(delta: Int) {
        val list = _uiState.value.history
        val currentId = _uiState.value.poem?.id ?: return
        val idx = list.indexOfFirst { it.id == currentId }
        if (idx < 0) return
        val target = list.getOrNull(idx + delta) ?: return
        selectPoem(target.id)
    }

    // ── Pad 右侧书案快捷搜诗（免跳页实时联动左卷） ────────

    fun onDeskSearchQueryChange(query: String) {
        _uiState.update { it.copy(deskSearchQuery = query) }
    }

    fun searchInDesk(explicitQuery: String? = null) {
        val keyword = (explicitQuery ?: _uiState.value.deskSearchQuery).trim()
        if (keyword.isEmpty()) return
        if (explicitQuery != null) {
            _uiState.update { it.copy(deskSearchQuery = keyword) }
        }
        if (_uiState.value.isDeskSearching) return
        componentScope.launch {
            _uiState.update { it.copy(isDeskSearching = true) }
            val offlineReady = poemService.isOfflineLibraryReady()
            val result = when {
                offlineReady -> poemService.searchPoems(query = keyword, limit = 40)
                keyword.length >= 3 -> poemService.searchPoems(query = keyword, limit = 40)
                else -> poemService.fetchRandomPoems(char = keyword.firstOrNull()?.toString(), count = 10)
            }
            result.onSuccess { list ->
                _uiState.update {
                    it.copy(
                        deskSearchResults = list,
                        isDeskSearching = false,
                        deskHasSearched = true,
                    )
                }
            }.onFailure {
                _uiState.update { it.copy(isDeskSearching = false, deskHasSearched = true) }
            }
        }
    }

    fun openDeskPoem(poem: Poem) {
        componentScope.launch(ioDispatcher) {
            poemService.upsertPoem(poem)
            selectPoem(poem.id)
        }
    }

    // ── AI 赏析 / 译文 / 拼音 ───────────────────────────

    fun generateInsight() {
        val poem = _uiState.value.poem ?: return
        if (_uiState.value.isGeneratingInsight) return
        withAiGate(source = "poem_insight", poem = poem) {
            componentScope.launch {
                _uiState.update {
                    it.copy(
                        isGeneratingInsight = true,
                        insightError = null,
                        streamingInsight = "",
                        streamingReasoning = null,
                    )
                }
                val result = insightService.generateInsight(
                    poem = poem,
                    onDelta = { partial ->
                        _uiState.update { state ->
                            if (state.poem?.id == poem.id) state.copy(streamingInsight = partial) else state
                        }
                    },
                    onReasoningDelta = { partial ->
                        _uiState.update { state ->
                            if (state.poem?.id == poem.id) state.copy(streamingReasoning = partial) else state
                        }
                    },
                )
                when (result) {
                    is PoemInsightService.GenerationResult.Success -> {
                        _uiState.update {
                            it.copy(
                                poem = it.poem?.copy(aiInsight = result.content),
                                isGeneratingInsight = false,
                                streamingInsight = null,
                            )
                        }
                    }

                    is PoemInsightService.GenerationResult.Failed -> {
                        _uiState.update {
                            it.copy(
                                isGeneratingInsight = false,
                                insightError = result.reason,
                                streamingInsight = null,
                                streamingReasoning = null,
                            )
                        }
                    }
                }
            }
        }
    }

    fun generateTranslation() {
        val poem = _uiState.value.poem ?: return
        if (_uiState.value.isGeneratingTranslation) return
        withAiGate(source = "poem_translation", poem = poem) {
            componentScope.launch {
                _uiState.update { it.copy(isGeneratingTranslation = true, translationError = null) }
                when (val result = insightService.generateTranslation(poem)) {
                    is PoemInsightService.GenerationResult.Success -> {
                        _uiState.update {
                            it.copy(
                                poem = it.poem?.copy(translation = result.content),
                                isGeneratingTranslation = false,
                            )
                        }
                    }

                    is PoemInsightService.GenerationResult.Failed -> {
                        _uiState.update {
                            it.copy(isGeneratingTranslation = false, translationError = result.reason)
                        }
                    }
                }
            }
        }
    }

    /** 清空历史(保留收藏);若当前展示被清空则自动补回一首名篇 */
    fun clearHistory() {
        componentScope.launch {
            val currentId = currentPoemId.value
            poemService.clearHistory()
            userDrivenSelection = true
            if (currentId != null && poemService.getPoem(currentId) == null) {
                val starter = PoemStarterCatalog.pickDailyStarter()
                poemService.upsertPoem(starter)
                currentPoemId.value = starter.id
            }
        }
    }

    fun navigateToSearch() {
        onNavigate(Screen.PoemSearch())
    }

    fun createTextCard() {
        val poem = _uiState.value.poem ?: return
        val text = buildList {
            add(poem.title)
            addAll(poem.content)
            if (poem.authorWithDynasty.isNotBlank()) {
                add("")
                add(poem.authorWithDynasty)
            }
        }.joinToString("\n")
        onNavigate(Screen.TextCard(initialText = text))
    }

    fun sharePoster(bitmap: Bitmap, onComplete: () -> Unit = {}) {
        componentScope.launch {
            shareProvider.shareImage(
                imageInfo = ImageInfo(
                    width = bitmap.width,
                    height = bitmap.height,
                    imageFormat = ImageFormat.Png.Lossless,
                ),
                image = bitmap,
                onComplete = onComplete,
            )
        }
    }

    /** 手动触发生成拼音 */
    fun generatePinyin() {
        val poem = _uiState.value.poem ?: return
        withAiGate(source = "poem_pinyin", poem = poem) {
            maybeGeneratePinyin(poem, force = true)
        }
    }

    /** 诗朗诵:直连免费;代理合成需登录与积分。 */
    fun toggleRecite() {
        if (_uiState.value.isReciting || _uiState.value.isSynthesizingSpeech) {
            stopRecite()
            return
        }
        val poem = _uiState.value.poem ?: return
        val isProxyRoute = ttsService.isProxyRoute()
        if (isProxyRoute) {
            withAiGate(source = "poem_recite", poem = poem) {
                startRecite(poem, shouldConsumePoints = true)
            }
        } else {
            startRecite(poem, shouldConsumePoints = false)
        }
    }

    /** 停止朗诵(页面退出时必须调用,避免音频残留播放) */
    fun stopRecite() {
        reciteJob?.cancel()
        reciteJob = null
        networkAudioPlayer.stopEffect()
        _uiState.update { it.copy(isReciting = false, isSynthesizingSpeech = false) }
        PoemStageProtocol.sendPlayback(
            controller = engineController,
            reciteActive = false,
            audioEnabled = _uiState.value.audioEnabled,
            staticMode = _uiState.value.staticBackdrop,
        )
    }

    private var reciteJob: Job? = null

    private fun startRecite(poem: Poem, shouldConsumePoints: Boolean) {
        reciteJob?.cancel()
        reciteJob = componentScope.launch {
            val text = buildReciteText(poem)
            val cached = ttsService.getAudioByTextAndTag(text, RECITE_TTS_TAG)
            if (cached != null) {
                playReciteFile(File(cached.filePath))
                return@launch
            }
            _uiState.update { it.copy(isSynthesizingSpeech = true) }
            ttsService.synthesize(text = text, tag = RECITE_TTS_TAG)
                .onSuccess { file ->
                    if (shouldConsumePoints) {
                        val tokens = StringUtils.calculateTokens(text)
                        if (tokens > 0) {
                            runCatching {
                                BaseUtils.consumePoints(
                                    degree = BaseUtils.tokenToPoints(tokens),
                                    desc = "Poem recitation TTS",
                                    source = "poem_recite",
                                )
                            }
                        }
                    }
                    playReciteFile(file)
                }
                .onFailure { e ->
                    e.makeLog("PoemComponent")
                    _uiState.update { it.copy(isSynthesizingSpeech = false) }
                    AppToastHost.showFailureToast(R.string.poem_load_failed)
                }
        }
    }

    private suspend fun playReciteFile(file: File) {
        _uiState.update { it.copy(isSynthesizingSpeech = false, isReciting = true) }
        PoemStageProtocol.sendPlayback(
            controller = engineController,
            reciteActive = true,
            audioEnabled = _uiState.value.audioEnabled,
            staticMode = _uiState.value.staticBackdrop,
        )
        networkAudioPlayer.playLocalFile(file) {
            _uiState.update { state -> state.copy(isReciting = false) }
            PoemStageProtocol.sendPlayback(
                controller = engineController,
                reciteActive = false,
                audioEnabled = _uiState.value.audioEnabled,
                staticMode = _uiState.value.staticBackdrop,
            )
        }
    }

    private fun buildReciteText(poem: Poem): String = buildString {
        append(poem.title).append('。')
        append(poem.author).append('。')
        poem.content.forEach { append(it) }
    }

    private fun withAiGate(source: String, poem: Poem, action: () -> Unit) {
        val estimatedPoints = BaseUtils.tokenToPoints(
            StringUtils.calculateTokens(poem.content.joinToString(""))
        ) * POINTS_ESTIMATE_MARGIN
        ActionUtils.ensureLoginAndCheckPoints(
            source = source,
            point = estimatedPoints,
            onPointsFailure = {
                AppEventBus.emit(
                    MainClickEvent(
                        from = MainClickEventFrom.POEM,
                        type = MainShowType.BUY_COFFEE,
                    )
                )
            },
            onSuccess = action,
        )
    }

    private fun maybeGeneratePinyin(poem: Poem?, force: Boolean = false) {
        if (poem == null || !TokenStorage.isLogin()) return
        if (!force && poem.isPinyinAligned()) return
        if (_uiState.value.isGeneratingPinyin) return
        if (!force && !pinyinAttempts.add(poem.id)) return
        componentScope.launch {
            _uiState.update { it.copy(isGeneratingPinyin = true) }
            val result = insightService.generatePinyin(poem)
            if (result is PoemInsightService.GenerationResult.Failed) {
                pinyinAttempts.remove(poem.id)
            }
            _uiState.update { it.copy(isGeneratingPinyin = false) }
        }
    }

    companion object {
        private const val POINTS_ESTIMATE_MARGIN = 3
        private const val RECITE_TTS_TAG = "poem-recite"

        private const val KEY_DISPLAY_MODE = "poem_display_mode"
        private const val KEY_AUDIO_ENABLED = "poem_audio_enabled"
        private const val KEY_STATIC_BACKDROP = "poem_static_backdrop"
        private const val KEY_CUSTOM_FONT_PATH = "poem_custom_font_path"
        private const val KEY_CUSTOM_FONT_NAME = "poem_custom_font_name"
        private const val KEY_PROSODY_GUQIN = "poem_prosody_guqin"
        private const val KEY_SEAL_TEXT = "poem_seal_text"
        private const val KEY_SEAL_SHAPE = "poem_seal_shape"
        private const val KEY_SEAL_INK = "poem_seal_ink"
        private const val KEY_SEAL_SOLID = "poem_seal_solid"
        private const val KEY_BEST_FEIHUA = "poem_best_feihua"
        private const val KEY_BEST_MOSAIC = "poem_best_mosaic"
    }

    @AssistedFactory
    interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            @Assisted("poemId") poemId: Long?,
            onGoBack: () -> Unit,
            onNavigate: (Screen) -> Unit,
        ): PoemComponent
    }
}
