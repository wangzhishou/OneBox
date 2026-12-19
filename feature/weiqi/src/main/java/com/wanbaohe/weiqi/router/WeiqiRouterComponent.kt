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

package com.wanbaohe.weiqi.router

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.arkivanov.decompose.ComponentContext
import com.arkivanov.essenty.lifecycle.doOnStart
import com.arkivanov.essenty.lifecycle.doOnStop
import com.shifenmiao.base.utils.ActionUtils
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.boardgame.R as BoardR
import com.wanbaohe.boardgame.export.BoardGameGifExporter
import com.wanbaohe.boardgame.reward.BoardGameRewardType
import com.wanbaohe.boardgame.reward.BoardGameUndoQuota
import com.wanbaohe.boardgame.reward.BoardGameWinRewarder
import com.wanbaohe.common.points.GamePointsManager
import com.wanbaohe.common.reward.GameRewardSessionManager
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.weiqi.data.OpponentDecision
import com.wanbaohe.weiqi.data.Preferences
import com.wanbaohe.weiqi.data.Summary
import com.wanbaohe.weiqi.data.WeiqiService
import com.wanbaohe.weiqi.data.WeiqiOpponent
import com.wanbaohe.weiqi.domain.*
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class Tab { PLAY, ANALYSIS, HISTORY, SETTINGS }

class WeiqiRouterComponent @AssistedInject constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted private val route: Screen.WeiqiRouter,
    @Assisted private val onGoBack: () -> Unit,
    private val service: WeiqiService,
    private val opponent: WeiqiOpponent,
    private val rewardSession: GameRewardSessionManager,
    private val exporter: dagger.Lazy<BoardGameGifExporter>,
    dispatchers: DispatchersHolder,
) : BaseComponent(dispatchers, componentContext) {
    var tab by mutableStateOf(Tab.PLAY)
        private set
    var game by mutableStateOf<Match?>(null)
        private set
    var settings by mutableStateOf(Preferences())
        private set
    var setup by mutableStateOf<Position?>(null)
        private set
    var practice by mutableStateOf<Position?>(null)
        private set
    var ply by mutableStateOf(0)
        private set
    var busy by mutableStateOf(false)
        private set
    var ready by mutableStateOf(false)
        private set
    var preview by mutableStateOf<Int?>(null)
        private set
    var showResult by mutableStateOf(false)
    var flipped by mutableStateOf(false)
    var soundEvent by mutableStateOf(0)
        private set

    internal var active by mutableStateOf(false)
        private set
    private var panelOpen = false
    var aiSaveFailed by mutableStateOf(false)
        private set
    var engineFallback by mutableStateOf(false)
        private set
    private var aiJob: Job? = null
    private val preferenceWrites = Mutex()
    var selfPlayPaused by mutableStateOf(false)
        private set
    var selfPlayDelay by mutableStateOf(800L)
        private set
    val history get() = service.history
    val gifExporter get() = exporter.get()
    val startingPosition get() = practice ?: handicapPosition(settings.size, settings.handicap)

    init {
        lifecycle.doOnStart {
            active = true
            BoardGameWinRewarder.flushPending(rewardSession)
            ensureRewardSession(game)
            requestOpponent()
        }
        lifecycle.doOnStop {
            active = false
            aiJob?.cancel()
            GamePointsManager.flushPending()
        }
        transact(BoardR.string.boardgame_game_missing) {
            try {
                settings = service.settings()
                val id = route.gameId.ifBlank { service.recent(unfinished = !route.analysis).orEmpty() }
                if (id.isNotBlank()) {
                    val match = service.load(id)
                    if (match != null) display(match, route.analysis)
                    else ActionUtils.showToast(BoardR.string.boardgame_game_missing)
                }
            } finally {
                ready = true
            }
        }
    }

    /** 一次只接受一次状态提交。写入失败保留旧盘面，避免双击、AI 和悔棋争用游标。 */
    private fun transact(error: Int = R.string.save_failed, block: suspend () -> Unit) {
        if (busy) return
        busy = true
        aiJob?.cancel()
        componentScope.launch {
            var success = false
            try {
                block()
                success = true
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                aiSaveFailed = game?.computerTurn == true
                ActionUtils.showToast(error)
            } finally {
                busy = false
                if (success) {
                    aiSaveFailed = false
                    requestOpponent()
                }
            }
        }
    }

    fun setPanelOpen(visible: Boolean) {
        panelOpen = visible
        if (visible) aiJob?.cancel() else requestOpponent()
    }

    fun select(target: Tab) {
        if (busy || setup != null) return
        aiJob?.cancel()
        preview = null
        if (target == Tab.ANALYSIS && tab != target) ply = game?.cursor ?: 0
        tab = target
        if (target == Tab.ANALYSIS && game == null) {
            transact(BoardR.string.boardgame_game_missing) {
                service.recent(unfinished = false)?.let { service.load(it) }?.let { display(it, analysis = true) }
            }
        } else requestOpponent()
    }

    fun back() {
        when {
            setup != null -> edit(null)
            preview != null -> preview = null
            tab != Tab.PLAY -> select(Tab.PLAY)
            else -> onGoBack()
        }
    }

    fun configure(next: Preferences) {
        if (busy || !ready) return
        if (settings.size != next.size || settings.handicap != next.handicap) practice = null
        preview = null
        settings = next
        componentScope.launch {
            preferenceWrites.withLock {
                if (settings == next) service.configure(next)
            }
        }
    }

    private fun display(match: Match, analysis: Boolean = false) {
        game = match
        selfPlayPaused = match.mode == Mode.AI_VS_AI && match.cursor < match.frames.lastIndex
        engineFallback = false
        ply = match.cursor
        preview = null
        practice = null
        setup = null
        flipped = match.mode == Mode.HUMAN_WHITE
        showResult = match.result.isNotEmpty()
        tab = if (analysis) Tab.ANALYSIS else Tab.PLAY
        ensureRewardSession(match)
    }

    fun prepare(board: Position? = null, asPractice: Boolean = false) {
        if (busy) return
        aiJob?.cancel()
        val source = game
        game = null
        aiSaveFailed = false
        engineFallback = false
        setup = null
        preview = null
        flipped = false
        tab = Tab.PLAY
        if (board != null) {
            val original = board == source?.frames?.first()
            configure(settings.copy(
                size = board.size, mode = source?.mode ?: settings.mode,
                komi = source?.komi?.takeIf(Rules::validKomi) ?: settings.komi,
                handicap = if (original) source.handicap else 0,
                engine = source?.engine ?: settings.engine, difficulty = source?.difficulty ?: settings.difficulty,
            ))
        }
        practice = board?.let { Position(it.size, it.stones, it.turn) }?.takeIf {
            asPractice || source?.practice == true || it != handicapPosition(settings.size, settings.handicap)
        }
    }

    fun start() {
        if (game != null || !ready) return
        val initial = startingPosition
        transact { display(service.create(settings, initial, practice = practice != null)) }
    }

    fun edit(board: Position?) {
        if (busy) return
        aiJob?.cancel()
        preview = null
        setup = board
        if (board == null) requestOpponent()
    }

    fun applySetup() {
        val draft = setup ?: return
        if (!Rules.validStart(draft)) {
            ActionUtils.showToast(R.string.weiqi_illegal)
            return
        }
        prepare(draft, asPractice = true)
        configure(settings.copy(handicap = 0))
        practice = Position(draft.size, draft.stones, draft.turn)
    }

    fun tap(point: Int) {
        val current = game ?: return
        if (busy || current.computerTurn || current.result.isNotEmpty()) return
        if (current.counting) {
            val next = current.toggleDead(point)
            if (next !== current) update(next)
            return
        }
        if (point != PASS && current.position.stones[point] != EMPTY) {
            preview = null
            return
        }
        if (point != PASS && settings.placement(current.position.size) == Input.CONFIRM && preview != point) {
            preview = point
            return
        }
        preview = null
        submit(current, point)
    }

    private fun submit(current: Match, point: Int) {
        val next = current.play(point)
        if (next == null) ActionUtils.showToast(R.string.weiqi_illegal)
        else update(next, moved = true)
    }

    private fun update(
        next: Match,
        moved: Boolean = false,
        engineResigned: Boolean = false,
    ) = transact {
        val committed = if (next.rewardEligible && (engineFallback || next.engine != Engine.KATAGO)) {
            next.copy(rewardEligible = false)
        } else next
        service.save(committed, if (moved) committed.cursor else null)
        game = committed
        preview = null
        showResult = committed.result.isNotEmpty()
        if (moved && committed.position.last != PASS && settings.sound) soundEvent++
        // 人工数子不可作为奖励依据。只有本局的远端引擎明确认输才进入奖励流程。
        if (engineResigned) rewardHumanWin(committed)
    }

    fun retryOpponent() {
        aiSaveFailed = false
        requestOpponent()
    }

    fun toggleSelfPlay() {
        if (busy || game?.mode != Mode.AI_VS_AI) return
        selfPlayPaused = !selfPlayPaused
        if (selfPlayPaused) aiJob?.cancel() else requestOpponent()
    }

    fun changeSelfPlaySpeed() {
        selfPlayDelay = when (selfPlayDelay) {
            800L -> 400L
            400L -> 1600L
            else -> 800L
        }
    }

    fun stepSelfPlay() {
        if (game?.mode == Mode.AI_VS_AI && selfPlayPaused && aiJob?.isActive != true) {
            requestOpponent(singleStep = true)
        }
    }

    private fun requestOpponent(singleStep: Boolean = false) {
        val current = game ?: return
        if (!active || busy || panelOpen || aiSaveFailed || setup != null || tab != Tab.PLAY || !current.computerTurn) return
        val selfPlay = current.mode == Mode.AI_VS_AI
        if (selfPlay && selfPlayPaused && !singleStep) return
        aiJob?.cancel()
        aiJob = componentScope.launch {
            if (!singleStep) delay(if (selfPlay) selfPlayDelay else 360L)
            if (selfPlay && current.cursor < current.frames.lastIndex) {
                // 暂停后回看已有手数时，单步和继续均优先沿原谱前进。
                update(current.seek(current.cursor + 1))
                return@launch
            }
            val decision = opponent.choose(current)
            ensureActive()
            if (game !== current || busy || !active || panelOpen || tab != Tab.PLAY || setup != null) return@launch
            when (decision) {
                OpponentDecision.Resign -> update(current.resign(), engineResigned = true)
                is OpponentDecision.Play -> {
                    engineFallback = decision.fallback
                    submit(current, decision.point)
                }
            }
        }
    }

    fun undoCost(match: Match) = BoardGameUndoQuota.nextUndoPointsCost(
        BoardGameRewardType.WEIQI, match.id, isHumanVsAi = match.usesUndoQuota,
    )

    fun undoRedo(direction: Int) {
        val match = game ?: return
        val target = match.historyTarget(direction) ?: return
        if (match.mode == Mode.AI_VS_AI) selfPlayPaused = true
        if (direction >= 0) {
            update(match.seek(target))
            return
        }
        BoardGameUndoQuota.consumeUndo(
            gameType = BoardGameRewardType.WEIQI,
            gameId = match.id,
            isHumanVsAi = match.usesUndoQuota,
            canProceed = { game === match && match.historyTarget(direction) == target && !busy },
        ) { update(match.seek(target)) }
    }

    suspend fun analysis(match: Match, ply: Int, quick: Boolean = false) =
        opponent.analyze(match, ply, quick)

    fun suggestDead() {
        val current = game?.takeIf { it.counting && it.engine == Engine.KATAGO } ?: return
        transact {
            val result = opponent.analyze(current, current.cursor)
            if (result == null) {
                ActionUtils.showToast(R.string.weiqi_analysis_failed)
                return@transact
            }
            val next = current.copy(dead = result.suggestedDead(current.position))
            service.save(next)
            game = next
        }
    }

    fun count(reset: Boolean = false, resume: Boolean = false) {
        val match = game?.takeIf { it.counting } ?: return
        val next = when {
            reset -> match.copy(dead = emptySet())
            resume -> match.copy(dead = emptySet(), counting = false)
            else -> match.copy(counting = false, result = match.score().result, rewardEligible = false)
        }
        update(next)
    }

    fun resign() {
        val match = game?.takeIf { it.playing && !it.computerTurn } ?: return
        update(match.resign())
    }

    fun seek(index: Int) {
        ply = index.coerceIn(0, game?.cursor ?: 0)
    }

    fun open(id: String, analysis: Boolean) = transact(BoardR.string.boardgame_game_missing) {
        display(requireNotNull(service.load(id)), analysis)
    }

    fun openForExport(id: String, onLoaded: (Match) -> Unit) = transact(BoardR.string.boardgame_game_missing) {
        onLoaded(requireNotNull(service.load(id)))
    }

    fun rename(id: String, title: String) = transact {
        val name = title.trim().take(120)
        if (name.isNotEmpty()) {
            service.rename(id, name)
            game?.takeIf { it.id == id }?.let { game = it.copy(title = name) }
        }
    }

    fun delete(summary: Summary) = transact {
        service.delete(summary)
        if (summary.id == game?.id) game = null
    }

    fun importGame(uri: Uri?, text: String, onSuccess: () -> Unit) = transact(R.string.weiqi_invalid) {
        val match = if (uri == null) service.importSgf(text) else service.importSgf(uri)
        display(match, analysis = match.result.isNotEmpty())
        onSuccess()
    }

    fun export(match: Match, uri: Uri) = transact {
        service.writeSgf(match, uri)
        ActionUtils.showToast(R.string.save_success)
    }

    private fun ensureRewardSession(match: Match?) {
        if (match == null || !match.playing || match.engine != Engine.KATAGO || !match.rewardEligible) return
        componentScope.launch {
            BoardGameWinRewarder.ensureSession(
                sessionManager = rewardSession,
                gameType = BoardGameRewardType.WEIQI,
                gameId = match.id,
                isStandardOpening = true,
                isProfessionalEngine = true,
            )
        }
    }

    private fun rewardHumanWin(match: Match) {
        if (!match.rewardEligible || match.result.isEmpty()) return
        val human = when (match.mode) {
            Mode.HUMAN_BLACK -> BLACK
            Mode.HUMAN_WHITE -> WHITE
            else -> return
        }
        if (match.result != "$human+R") return
        val moves = (1..match.cursor).joinToString(",") { index ->
            val point = match.frames[index].last ?: return@joinToString ""
            if (point == PASS) "pass" else match.frames[index - 1].coordinate(point)
        }
        BoardGameWinRewarder.onHumanWin(
            gameType = BoardGameRewardType.WEIQI,
            gameId = match.id,
            isStandardOpening = true,
            isProfessionalEngine = true,
            plyCount = match.cursor,
            sessionManager = rewardSession,
            moveSequence = moves,
        )
    }

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            route: Screen.WeiqiRouter,
            onGoBack: () -> Unit,
        ): WeiqiRouterComponent
    }
}
