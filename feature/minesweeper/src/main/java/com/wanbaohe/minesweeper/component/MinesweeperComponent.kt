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

package com.wanbaohe.minesweeper.component

import android.graphics.Bitmap
import com.arkivanov.decompose.ComponentContext
import com.arkivanov.essenty.lifecycle.doOnDestroy
import com.tencent.mmkv.MMKV
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.domain.image.ImageShareProvider
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.image.model.ImageInfo
import com.wanbaohe.core.ui.review.ReviewPromptHost
import com.wanbaohe.core.ui.review.ReviewPromptTrigger
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.engine.android.tilestage.TileStageViewMode
import com.wanbaohe.minesweeper.logic.BOARD_COLS
import com.wanbaohe.minesweeper.logic.BOARD_ROWS_DEFAULT
import com.wanbaohe.minesweeper.logic.BoardDimensions
import com.wanbaohe.minesweeper.logic.Cell
import com.wanbaohe.minesweeper.logic.GameState
import com.wanbaohe.minesweeper.logic.MinesweeperDifficulty
import com.wanbaohe.minesweeper.logic.adaptiveBoardDimensions
import com.wanbaohe.minesweeper.logic.resolvePresetDimensions
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.random.Random

class MinesweeperComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val onGoBack: () -> Unit,
    dispatchersHolder: DispatchersHolder,
    private val shareProvider: ImageShareProvider<Bitmap>,
) : BaseComponent(dispatchersHolder, componentContext) {

    private val mmkv: MMKV by lazy { MMKV.mmkvWithID(MMKV_ID) }

    private val _uiState = MutableStateFlow(MinesweeperUiState())
    val uiState = _uiState.asStateFlow()

    private var timerJob: Job? = null
    private var eventSeq = 0
    private var layoutCols = BOARD_COLS
    private var layoutRows = BOARD_ROWS_DEFAULT
    private var layoutMines = (BOARD_COLS * BOARD_ROWS_DEFAULT * 0.153f).toInt()
    private var currentGameMines = layoutMines
    private var lastAdaptiveDimensions = BoardDimensions(BOARD_COLS, BOARD_ROWS_DEFAULT, currentGameMines)
    private var isWideLandscape = false

    init {
        val soundEnabled = runCatching { mmkv.decodeBool(KEY_SOUND_ENABLED, true) }.getOrDefault(true)
        val viewMode = runCatching {
            if (mmkv.containsKey(KEY_VIEW_MODE)) {
                TileStageViewMode.fromCode(mmkv.decodeInt(KEY_VIEW_MODE, TileStageViewMode.Mode2D.code))
            } else if (mmkv.decodeBool(KEY_IS_3D_VIEW, false)) {
                TileStageViewMode.Mode3D
            } else {
                TileStageViewMode.Mode2D
            }
        }.getOrDefault(TileStageViewMode.Mode2D)
        val difficulty = runCatching {
            mmkv.decodeString(KEY_DIFFICULTY, null)
                ?.let { MinesweeperDifficulty.valueOf(it) }
        }.getOrNull() ?: MinesweeperDifficulty.ADAPTIVE
        val bestTimes = MinesweeperDifficulty.entries.associateWith { d ->
            runCatching { mmkv.decodeInt(bestKey(d), 0) }.getOrDefault(0)
        }.filterValues { it > 0 }

        componentContext.lifecycle.doOnDestroy {
            timerJob?.cancel()
        }

        resetGame(difficulty = difficulty, emitEvent = false)
        _uiState.update {
            it.copy(
                soundEnabled = soundEnabled,
                viewMode = viewMode,
                bestSeconds = bestTimes
            )
        }
    }

    fun applyAdaptiveLayout(
        slotWidthDp: Float,
        slotHeightDp: Float,
        wideLandscape: Boolean
    ) {
        isWideLandscape = wideLandscape
        lastAdaptiveDimensions = adaptiveBoardDimensions(slotWidthDp, slotHeightDp, wideLandscape)
        val target = dimensionsFor(_uiState.value.difficulty)
        applyLayout(target)
    }

    private fun dimensionsFor(difficulty: MinesweeperDifficulty): BoardDimensions =
        if (difficulty == MinesweeperDifficulty.ADAPTIVE) {
            lastAdaptiveDimensions
        } else {
            resolvePresetDimensions(difficulty, isWideLandscape)
        }

    private fun applyLayout(target: BoardDimensions) {
        val sizeChanged = layoutCols != target.cols || layoutRows != target.rows || layoutMines != target.totalMines
        layoutCols = target.cols
        layoutRows = target.rows
        layoutMines = target.totalMines
        if (sizeChanged && _uiState.value.gameState == GameState.INITIAL) {
            resetGame()
        }
    }

    fun setDifficulty(difficulty: MinesweeperDifficulty) {
        if (_uiState.value.difficulty == difficulty) return
        runCatching { mmkv.encode(KEY_DIFFICULTY, difficulty.name) }
        resetGame(difficulty = difficulty, emitEvent = true)
    }

    fun resetGame() {
        resetGame(difficulty = _uiState.value.difficulty, emitEvent = true)
    }

    private fun resetGame(difficulty: MinesweeperDifficulty, emitEvent: Boolean) {
        timerJob?.cancel()
        timerJob = null
        val dims = dimensionsFor(difficulty)
        layoutCols = dims.cols
        layoutRows = dims.rows
        layoutMines = dims.totalMines
        currentGameMines = dims.totalMines
        val board = List(dims.rows) { r ->
            List(dims.cols) { c -> Cell(row = r, col = c) }
        }
        val resetEvent = if (emitEvent) MinesweeperEvent.Reset(nextSeq()) else null
        _uiState.update { current ->
            current.copy(
                board = board,
                gameState = GameState.INITIAL,
                timer = 0,
                minesLeft = dims.totalMines,
                totalMines = dims.totalMines,
                difficulty = difficulty,
                newRecord = false,
                lastEvent = resetEvent
            )
        }
    }

    fun toggleFlagMode() {
        _uiState.update { it.copy(flagMode = !it.flagMode) }
    }

    fun toggleSound() {
        val enabled = !_uiState.value.soundEnabled
        runCatching { mmkv.encode(KEY_SOUND_ENABLED, enabled) }
        _uiState.update { it.copy(soundEnabled = enabled) }
    }

    fun cycleViewMode() {
        val next = _uiState.value.viewMode.next()
        runCatching { mmkv.encode(KEY_VIEW_MODE, next.code) }
        _uiState.update { it.copy(viewMode = next) }
    }

    fun shareBitmap(bitmap: Bitmap, onComplete: () -> Unit = {}) {
        componentScope.launch {
            runCatching {
                shareProvider.shareImage(
                    imageInfo = ImageInfo(
                        width = bitmap.width,
                        height = bitmap.height,
                        imageFormat = ImageFormat.Png.Lossless
                    ),
                    image = bitmap,
                    onComplete = onComplete
                )
            }
        }
    }

    fun onCellClicked(r: Int, c: Int) {
        val state = _uiState.value
        if (state.gameState == GameState.WON || state.gameState == GameState.LOST) return
        val rows = state.board.size
        if (r !in 0 until rows) return
        val cols = state.board[0].size
        if (c !in 0 until cols) return

        val board = copyBoardForAction(state.board)

        if (board[r][c].isRevealed) {
            if (board[r][c].neighborMines > 0 && countNeighborFlags(board, r, c) == board[r][c].neighborMines) {
                val seeds = neighborPositions(r, c, rows, cols).filter { (nr, nc) ->
                    val n = board[nr][nc]
                    !n.isRevealed && !n.isFlagged
                }
                if (seeds.isEmpty()) return
                val fatal = seeds.firstOrNull { (nr, nc) -> board[nr][nc].isMine }
                if (fatal != null) {
                    performDetonation(board, fatal.first, fatal.second)
                    return
                }
                val count = floodReveal(board, seeds, initialOrder = 1)
                if (count > 0) {
                    commitReveal(board, r, c, count, gameBecamePlaying = false)
                }
            }
            return
        }

        if (state.flagMode) {
            performFlagToggle(board, r, c)
            return
        }
        if (board[r][c].isFlagged) return

        val startedNow = state.gameState == GameState.INITIAL
        val playableBoard = if (startedNow) {
            placeMinesAndCalculateNeighbors(board, r, c, state.totalMines)
        } else {
            board
        }
        if (playableBoard[r][c].isMine) {
            performDetonation(playableBoard, r, c)
            return
        }
        val count = floodReveal(playableBoard, listOf(r to c), initialOrder = 0)
        commitReveal(playableBoard, r, c, count, gameBecamePlaying = startedNow)
    }

    fun onCellLongClicked(r: Int, c: Int) {
        val state = _uiState.value
        if (state.gameState == GameState.WON || state.gameState == GameState.LOST) return
        val rows = state.board.size
        if (r !in 0 until rows) return
        val cols = state.board.firstOrNull()?.size ?: return
        if (c !in 0 until cols || state.board[r][c].isRevealed) return
        val board = state.board.map { it.toMutableList() }.toMutableList()
        performFlagToggle(board, r, c)
    }

    private fun commitReveal(
        board: MutableList<MutableList<Cell>>,
        originR: Int,
        originC: Int,
        count: Int,
        gameBecamePlaying: Boolean
    ) {
        val won = checkWin(board)
        if (gameBecamePlaying) startTimer()

        if (won) {
            for (r in board.indices) {
                for (c in board[r].indices) {
                    val cell = board[r][c]
                    if (cell.isMine && !cell.isFlagged) {
                        board[r][c] = cell.copy(isFlagged = true)
                    }
                }
            }
        }

        val immutableBoard = board.map { it.toList() }
        if (won) {
            timerJob?.cancel()
            timerJob = null
            val difficulty = _uiState.value.difficulty
            val elapsed = _uiState.value.timer.coerceAtLeast(1)
            val previousBest = _uiState.value.bestSeconds[difficulty]
            val isNewBest = previousBest == null || elapsed < previousBest
            val updatedBest = if (isNewBest) {
                runCatching { mmkv.encode(bestKey(difficulty), elapsed) }
                _uiState.value.bestSeconds + (difficulty to elapsed)
            } else {
                _uiState.value.bestSeconds
            }
            _uiState.update { current ->
                current.copy(
                    board = immutableBoard,
                    gameState = GameState.WON,
                    minesLeft = 0,
                    bestSeconds = updatedBest,
                    newRecord = isNewBest,
                    lastEvent = MinesweeperEvent.Win(nextSeq())
                )
            }
            ReviewPromptHost.notifySuccess(ReviewPromptTrigger.GAME_WIN)
        } else {
            val revealEvent = MinesweeperEvent.Reveal(nextSeq(), originR, originC, count)
            _uiState.update { current ->
                current.copy(
                    board = immutableBoard,
                    gameState = GameState.PLAYING,
                    lastEvent = revealEvent
                )
            }
        }
    }

    private fun performDetonation(
        board: MutableList<MutableList<Cell>>,
        detRow: Int,
        detCol: Int
    ) {
        timerJob?.cancel()
        timerJob = null
        for (r in board.indices) {
            for (c in board[r].indices) {
                val cell = board[r][c]
                when {
                    cell.isMine -> board[r][c] = cell.copy(
                        isRevealed = true,
                        isDetonatedMine = r == detRow && c == detCol,
                        revealWaveOrder = maxOf(abs(r - detRow), abs(c - detCol))
                    )
                    cell.isFlagged -> board[r][c] = cell.copy(
                        isWrongFlag = true,
                        revealWaveOrder = -1
                    )
                    else -> board[r][c] = cell.copy(revealWaveOrder = -1)
                }
            }
        }
        val immutableBoard = board.map { it.toList() }
        _uiState.update { current ->
            current.copy(
                board = immutableBoard,
                gameState = GameState.LOST,
                lastEvent = MinesweeperEvent.Explode(nextSeq(), detRow, detCol)
            )
        }
    }

    private fun performFlagToggle(
        board: MutableList<MutableList<Cell>>,
        r: Int,
        c: Int
    ) {
        val cell = board[r][c]
        if (cell.isRevealed) return
        val placed = !cell.isFlagged
        board[r][c] = cell.copy(isFlagged = placed, revealWaveOrder = -1)
        val flags = board.sumOf { row -> row.count { it.isFlagged } }
        val minesLeft = (currentGameMines - flags).coerceAtLeast(0)
        val flagEvent = MinesweeperEvent.Flag(nextSeq(), r, c, placed)
        _uiState.update { current ->
            current.copy(
                board = board.map { it.toList() },
                minesLeft = minesLeft,
                lastEvent = flagEvent
            )
        }
    }

    private fun copyBoardForAction(source: List<List<Cell>>): MutableList<MutableList<Cell>> =
        source.map { row -> row.map { it.copy(revealWaveOrder = -1) }.toMutableList() }.toMutableList()

    private fun placeMinesAndCalculateNeighbors(
        source: MutableList<MutableList<Cell>>,
        firstR: Int,
        firstC: Int,
        mineCount: Int
    ): MutableList<MutableList<Cell>> {
        val rows = source.size
        val cols = source[0].size
        val indices = (0 until rows * cols).toMutableList().apply { shuffle(Random) }

        val preferred = indices.filter { idx ->
            val r = idx / cols
            val c = idx % cols
            abs(r - firstR) > 1 || abs(c - firstC) > 1
        }
        val relaxed = indices.filter { idx ->
            val r = idx / cols
            val c = idx % cols
            !(r == firstR && c == firstC)
        }
        val chosen = (preferred + relaxed).distinct().take(mineCount)

        val board = source.map { row -> row.toMutableList() }.toMutableList()
        for (idx in chosen) {
            val r = idx / cols
            val c = idx % cols
            board[r][c] = board[r][c].copy(isMine = true)
        }
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                if (board[r][c].isMine) continue
                val count = neighborPositions(r, c, rows, cols).count { (nr, nc) -> board[nr][nc].isMine }
                board[r][c] = board[r][c].copy(neighborMines = count)
            }
        }
        return board
    }

    private fun floodReveal(
        board: MutableList<MutableList<Cell>>,
        seeds: List<Pair<Int, Int>>,
        initialOrder: Int
    ): Int {
        val rows = board.size
        val cols = board[0].size
        val orders = HashMap<Int, Int>()
        val queue = ArrayDeque<Pair<Int, Int>>()

        for ((r, c) in seeds) {
            val cell = board[r][c]
            if (cell.isRevealed || cell.isFlagged || cell.isMine) continue
            board[r][c] = cell.copy(isRevealed = true, revealWaveOrder = initialOrder)
            orders[r * cols + c] = initialOrder
            if (cell.neighborMines == 0) queue.add(r to c)
        }

        var count = orders.size
        while (queue.isNotEmpty()) {
            val (cr, cc) = queue.removeFirst()
            val nextOrder = (orders[cr * cols + cc] ?: initialOrder) + 1
            for ((nr, nc) in neighborPositions(cr, cc, rows, cols)) {
                val neighbor = board[nr][nc]
                if (neighbor.isRevealed || neighbor.isFlagged || neighbor.isMine) continue
                board[nr][nc] = neighbor.copy(isRevealed = true, revealWaveOrder = nextOrder)
                orders[nr * cols + nc] = nextOrder
                count++
                if (neighbor.neighborMines == 0) queue.add(nr to nc)
            }
        }
        return count
    }

    private fun neighborPositions(r: Int, c: Int, rows: Int, cols: Int): List<Pair<Int, Int>> {
        val list = ArrayList<Pair<Int, Int>>(8)
        for (dr in -1..1) {
            for (dc in -1..1) {
                if (dr == 0 && dc == 0) continue
                val nr = r + dr
                val nc = c + dc
                if (nr in 0 until rows && nc in 0 until cols) list.add(nr to nc)
            }
        }
        return list
    }

    private fun countNeighborFlags(board: List<List<Cell>>, r: Int, c: Int): Int {
        val rows = board.size
        val cols = board[0].size
        return neighborPositions(r, c, rows, cols).count { (nr, nc) -> board[nr][nc].isFlagged }
    }

    private fun checkWin(board: List<List<Cell>>): Boolean {
        for (r in board.indices) {
            for (c in board[r].indices) {
                val cell = board[r][c]
                if (!cell.isMine && !cell.isRevealed) return false
            }
        }
        return true
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = componentScope.launch {
            while (true) {
                delay(1000)
                _uiState.update { it.copy(timer = it.timer + 1) }
            }
        }
    }

    private fun nextSeq(): Int = ++eventSeq

    private fun bestKey(difficulty: MinesweeperDifficulty): String =
        "${KEY_BEST_PREFIX}_${difficulty.name}"

    @AssistedFactory
    interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            onGoBack: () -> Unit
        ): MinesweeperComponent
    }

    private companion object {
        const val MMKV_ID = "minesweeper"
        const val KEY_DIFFICULTY = "difficulty"
        const val KEY_SOUND_ENABLED = "sound_enabled"
        const val KEY_IS_3D_VIEW = "is_3d_view"
        const val KEY_VIEW_MODE = "view_mode"
        const val KEY_BEST_PREFIX = "best_seconds"
    }
}
