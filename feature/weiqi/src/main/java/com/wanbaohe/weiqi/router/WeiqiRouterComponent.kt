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
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.weiqi.data.Preferences
import com.wanbaohe.weiqi.data.Summary
import com.wanbaohe.weiqi.data.WeiqiService
import com.wanbaohe.weiqi.domain.*
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.*

enum class Tab { PLAY, ANALYSIS, HISTORY, SETTINGS }

class WeiqiRouterComponent @AssistedInject constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted private val route: Screen.WeiqiRouter,
    @Assisted private val onGoBack: () -> Unit,
    private val service: WeiqiService,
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

    private var active = false
    private var panelOpen = false
    var aiSaveFailed by mutableStateOf(false)
        private set
    private var aiJob: Job? = null
    val history get() = service.history
    val gifExporter get() = exporter.get()
    val startingPosition get() = practice ?: handicapPosition(settings.size, settings.handicap)

    init {
        lifecycle.doOnStart {
            active = true
            requestOpponent()
        }
        lifecycle.doOnStop {
            active = false
            aiJob?.cancel()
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
        componentScope.launch { service.configure(next) }
    }

    private fun display(match: Match, analysis: Boolean = false) {
        game = match
        ply = match.cursor
        preview = null
        practice = null
        setup = null
        flipped = match.mode == Mode.HUMAN_WHITE
        showResult = match.result.isNotEmpty()
        tab = if (analysis) Tab.ANALYSIS else Tab.PLAY
    }

    fun prepare(board: Position? = null) {
        if (busy) return
        aiJob?.cancel()
        val source = game
        game = null
        aiSaveFailed = false
        setup = null
        preview = null
        flipped = false
        tab = Tab.PLAY
        if (board != null) {
            val original = board == source?.frames?.first()
            configure(settings.copy(
                size = board.size, mode = source?.mode ?: settings.mode, komi = source?.komi ?: settings.komi,
                handicap = if (original) source.handicap else 0,
            ))
        }
        practice = board?.let { Position(it.size, it.stones, it.turn) }
    }

    fun start() {
        if (game != null || !ready) return
        val initial = startingPosition
        transact { display(service.create(settings, initial)) }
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
        prepare(draft)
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

    private fun update(next: Match, moved: Boolean = false) = transact {
        service.save(next, if (moved) next.cursor else null)
        game = next
        preview = null
        showResult = next.result.isNotEmpty()
        if (moved && next.position.last != PASS && settings.sound) soundEvent++
    }

    fun retryOpponent() {
        aiSaveFailed = false
        requestOpponent()
    }

    private fun requestOpponent() {
        val current = game ?: return
        if (!active || busy || panelOpen || aiSaveFailed || setup != null || tab != Tab.PLAY || !current.computerTurn) return
        aiJob?.cancel()
        aiJob = componentScope.launch {
            delay(360)
            val move = withContext(Dispatchers.Default) { LocalOpponent.choose(current) }
            if (game === current && !busy && active && !panelOpen && tab == Tab.PLAY && setup == null) submit(current, move)
        }
    }

    fun undoRedo(direction: Int) {
        val match = game ?: return
        val target = match.historyTarget(direction) ?: return
        update(match.seek(target))
    }

    fun count(reset: Boolean = false, resume: Boolean = false) {
        val match = game?.takeIf { it.counting } ?: return
        val next = when {
            reset -> match.copy(dead = emptySet())
            resume -> match.copy(dead = emptySet(), counting = false)
            else -> match.copy(counting = false, result = Rules.score(match.position, match.dead, match.komi).result)
        }
        update(next)
    }

    fun resign() {
        val match = game?.takeIf { it.playing && !it.computerTurn } ?: return
        update(match.copy(result = match.position.turn.opponent().toString() + "+R"))
    }

    fun seek(index: Int) {
        ply = index.coerceIn(0, game?.cursor ?: 0)
    }

    fun open(id: String, analysis: Boolean) = transact(BoardR.string.boardgame_game_missing) {
        display(requireNotNull(service.load(id)), analysis)
    }

    fun openForExport(id: String, onLoaded: () -> Unit) = transact(BoardR.string.boardgame_game_missing) {
        val match = requireNotNull(service.load(id))
        game = match
        ply = match.cursor
        preview = null
        practice = null
        setup = null
        flipped = match.mode == Mode.HUMAN_WHITE
        onLoaded()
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

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            route: Screen.WeiqiRouter,
            onGoBack: () -> Unit,
        ): WeiqiRouterComponent
    }
}
