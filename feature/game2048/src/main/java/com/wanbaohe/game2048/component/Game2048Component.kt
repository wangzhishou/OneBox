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

package com.wanbaohe.game2048.component

import android.content.Context
import com.arkivanov.decompose.ComponentContext
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.core.ui.review.ReviewPromptHost
import com.wanbaohe.core.ui.review.ReviewPromptTrigger
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.engine.android.tilestage.TileStageViewMode
import com.wanbaohe.game2048.data.Game2048Storage
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

private class UndoSnapshot(
    val grid: List<List<Int>>,
    val idGrid: List<List<Long>>,
    val score: Int,
    val movesCount: Int,
    val isWon: Boolean,
    val hasShownWinDialog: Boolean,
)

class Game2048Component @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val onGoBack: () -> Unit,
    @ApplicationContext private val context: Context,
    dispatchersHolder: DispatchersHolder,
) : BaseComponent(dispatchersHolder, componentContext) {

    private var nextTileId: Long = 1L
    private var idGrid: List<List<Long>> = emptyList()
    private var undoStack: List<UndoSnapshot> = emptyList()

    private val _uiState = MutableStateFlow(loadOrNewGame())
    val uiState = _uiState.asStateFlow()

    private fun allocateId(): Long = nextTileId++

    private fun freshIdGrid(grid: List<List<Int>>): List<List<Long>> {
        return grid.map { row -> row.map { if (it != 0) allocateId() else 0L } }
    }

    fun move(direction: Direction) {
        val current = _uiState.value
        if (current.isGameOver) return

        val result = GameEngine.moveTracked(current.grid, idGrid, direction, ::allocateId)
        if (!result.moved) return

        undoStack = (undoStack + UndoSnapshot(
            grid = current.grid,
            idGrid = idGrid.map { it.toList() },
            score = current.score,
            movesCount = current.movesCount,
            isWon = current.isWon,
            hasShownWinDialog = current.hasShownWinDialog,
        )).takeLast(Game2048UiState.MAX_UNDO_STEPS)

        idGrid = result.idGrid
        val newScore = current.score + result.addedScore
        val newBest = maxOf(newScore, current.bestScore)
        val gameOver = GameEngine.isGameOver(result.grid)
        val won = GameEngine.hasWon(result.grid)
        val newMoves = current.movesCount + 1

        if (newBest > current.bestScore) {
            Game2048Storage.saveBestScore(newBest, current.boardSize)
        }
        Game2048Storage.saveBoard(result.grid, newScore, current.boardSize)
        Game2048Storage.saveMovesCount(newMoves, current.boardSize)

        _uiState.update {
            it.copy(
                grid = result.grid,
                tiles = result.tiles,
                score = newScore,
                bestScore = newBest,
                isGameOver = gameOver,
                isWon = won,
                moveSeq = it.moveSeq + 1,
                lastDirection = direction,
                lastMergeScore = result.addedScore,
                highestMergedValue = result.highestMergedValue,
                mergedCoords = result.mergedCoords,
                movesCount = newMoves,
                canUndo = undoStack.isNotEmpty(),
            )
        }

        if (won && !current.isWon) {
            ReviewPromptHost.notifySuccess(ReviewPromptTrigger.GAME_WIN)
        }
    }

    fun undo() {
        val current = _uiState.value
        val snapshot = undoStack.lastOrNull() ?: return
        undoStack = undoStack.dropLast(1)

        val currentPosById = mutableMapOf<Long, Pair<Int, Int>>()
        for (r in idGrid.indices) {
            for (c in idGrid[r].indices) {
                val id = idGrid[r][c]
                if (id != 0L) currentPosById[id] = r to c
            }
        }

        val restoredTiles = mutableListOf<TileAnimItem>()
        for (r in snapshot.grid.indices) {
            for (c in snapshot.grid[r].indices) {
                val value = snapshot.grid[r][c]
                if (value != 0) {
                    val id = snapshot.idGrid[r][c]
                    val from = currentPosById[id]
                    restoredTiles.add(
                        TileAnimItem(
                            id = id,
                            value = value,
                            fromRow = from?.first ?: r,
                            fromCol = from?.second ?: c,
                            toRow = r,
                            toCol = c,
                            isMerged = false,
                            isSpawned = from == null,
                        )
                    )
                }
            }
        }

        idGrid = snapshot.idGrid
        val gameOver = GameEngine.isGameOver(snapshot.grid)
        val won = GameEngine.hasWon(snapshot.grid)

        Game2048Storage.saveBoard(snapshot.grid, snapshot.score, current.boardSize)
        Game2048Storage.saveMovesCount(snapshot.movesCount, current.boardSize)

        _uiState.update {
            it.copy(
                grid = snapshot.grid,
                tiles = restoredTiles,
                score = snapshot.score,
                isGameOver = gameOver,
                isWon = won,
                hasShownWinDialog = snapshot.hasShownWinDialog,
                undoSeq = it.undoSeq + 1,
                lastDirection = null,
                lastMergeScore = 0,
                highestMergedValue = 0,
                mergedCoords = emptyList(),
                movesCount = snapshot.movesCount,
                canUndo = undoStack.isNotEmpty(),
            )
        }
    }

    fun newGame() {
        val size = _uiState.value.boardSize
        undoStack = emptyList()
        val board = GameEngine.newBoard(size)
        idGrid = freshIdGrid(board)
        Game2048Storage.saveBoard(board, 0, size)
        Game2048Storage.saveMovesCount(0, size)

        _uiState.update {
            it.copy(
                boardSize = size,
                grid = board,
                tiles = GameEngine.initialTiles(board, idGrid, spawned = true),
                score = 0,
                isGameOver = false,
                isWon = false,
                hasShownWinDialog = false,
                lastDirection = null,
                lastMergeScore = 0,
                highestMergedValue = 0,
                mergedCoords = emptyList(),
                movesCount = 0,
                canUndo = false,
            )
        }
    }

    fun setBoardSize(size: Int) {
        if (size !in Game2048UiState.SUPPORTED_BOARD_SIZES) return
        val current = _uiState.value
        if (size == current.boardSize) return

        Game2048Storage.saveBoardSize(size)
        undoStack = emptyList()
        val bestScore = Game2048Storage.loadBestScore(size)
        val savedBoard = Game2048Storage.loadBoard(size)

        val grid: List<List<Int>>
        val score: Int
        val moves: Int
        if (savedBoard != null) {
            grid = savedBoard
            score = Game2048Storage.loadCurrentScore(size)
            moves = Game2048Storage.loadMovesCount(size)
        } else {
            grid = GameEngine.newBoard(size)
            score = 0
            moves = 0
            Game2048Storage.saveBoard(grid, 0, size)
            Game2048Storage.saveMovesCount(0, size)
        }

        idGrid = freshIdGrid(grid)
        val won = GameEngine.hasWon(grid)

        _uiState.update {
            it.copy(
                boardSize = size,
                grid = grid,
                tiles = GameEngine.initialTiles(grid, idGrid, spawned = true),
                score = score,
                bestScore = bestScore,
                isGameOver = GameEngine.isGameOver(grid),
                isWon = won,
                hasShownWinDialog = won,
                lastDirection = null,
                lastMergeScore = 0,
                highestMergedValue = 0,
                mergedCoords = emptyList(),
                movesCount = moves,
                canUndo = false,
            )
        }
    }

    fun setSoundEnabled(enabled: Boolean) {
        Game2048Storage.saveSoundEnabled(enabled)
        _uiState.update { it.copy(soundEnabled = enabled) }
    }

    fun toggleSound() = setSoundEnabled(!_uiState.value.soundEnabled)

    fun setViewMode(mode: TileStageViewMode) {
        Game2048Storage.saveViewMode(mode)
        _uiState.update { it.copy(viewMode = mode) }
    }

    fun cycleViewMode() = setViewMode(_uiState.value.viewMode.next())

    fun dismissWinDialog() {
        _uiState.update { it.copy(hasShownWinDialog = true) }
    }

    private fun loadOrNewGame(): Game2048UiState {
        val boardSize = Game2048Storage.loadBoardSize()
        val bestScore = Game2048Storage.loadBestScore(boardSize)
        val savedBoard = Game2048Storage.loadBoard(boardSize)
        val soundEnabled = Game2048Storage.loadSoundEnabled()
        val viewMode = Game2048Storage.loadViewMode()

        return if (savedBoard != null) {
            val savedScore = Game2048Storage.loadCurrentScore(boardSize)
            val moves = Game2048Storage.loadMovesCount(boardSize)
            idGrid = freshIdGrid(savedBoard)
            val won = GameEngine.hasWon(savedBoard)
            Game2048UiState(
                boardSize = boardSize,
                grid = savedBoard,
                tiles = GameEngine.initialTiles(savedBoard, idGrid, spawned = true),
                score = savedScore,
                bestScore = bestScore,
                isGameOver = GameEngine.isGameOver(savedBoard),
                isWon = won,
                hasShownWinDialog = won,
                movesCount = moves,
                soundEnabled = soundEnabled,
                viewMode = viewMode,
            )
        } else {
            val board = GameEngine.newBoard(boardSize)
            idGrid = freshIdGrid(board)
            Game2048Storage.saveBoard(board, 0, boardSize)
            Game2048Storage.saveMovesCount(0, boardSize)
            Game2048UiState(
                boardSize = boardSize,
                grid = board,
                tiles = GameEngine.initialTiles(board, idGrid, spawned = true),
                bestScore = bestScore,
                soundEnabled = soundEnabled,
                viewMode = viewMode,
            )
        }
    }

    @AssistedFactory
    interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            onGoBack: () -> Unit
        ): Game2048Component
    }
}
