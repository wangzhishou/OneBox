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

package com.wanbaohe.minesweeper.logic

import kotlin.math.roundToInt

data class Cell(
    val row: Int,
    val col: Int,
    val isMine: Boolean = false,
    val isRevealed: Boolean = false,
    val isFlagged: Boolean = false,
    val neighborMines: Int = 0,
    val revealWaveOrder: Int = -1,
    val isDetonatedMine: Boolean = false,
    val isWrongFlag: Boolean = false
)

enum class GameState {
    INITIAL, PLAYING, WON, LOST
}

enum class MinesweeperDifficulty {
    ADAPTIVE,
    BEGINNER,
    INTERMEDIATE,
    EXPERT;

    val compactDimensionLabel: String?
        get() = when (this) {
            ADAPTIVE -> null
            BEGINNER -> "9×9"
            INTERMEDIATE -> "12×16"
            EXPERT -> "16×24"
        }
}

data class BoardDimensions(
    val cols: Int,
    val rows: Int,
    val totalMines: Int
)

const val BOARD_COLS = 9
const val MINE_DENSITY = 0.153f
const val BOARD_ROWS_MIN = 8
const val BOARD_ROWS_MAX = 18
const val BOARD_ROWS_DEFAULT = 14
const val MAX_STAGE_TILES = 480

fun resolvePresetDimensions(
    difficulty: MinesweeperDifficulty,
    isWideLandscape: Boolean
): BoardDimensions {
    val (cols, rows, mines) = when (difficulty) {
        MinesweeperDifficulty.ADAPTIVE -> Triple(BOARD_COLS, BOARD_ROWS_DEFAULT, 0)
        MinesweeperDifficulty.BEGINNER -> Triple(9, 9, 10)
        MinesweeperDifficulty.INTERMEDIATE ->
            if (isWideLandscape) Triple(16, 12, 30) else Triple(12, 16, 30)
        MinesweeperDifficulty.EXPERT ->
            if (isWideLandscape) Triple(24, 16, 60) else Triple(16, 24, 60)
    }
    return BoardDimensions(
        cols = cols,
        rows = rows,
        totalMines = if (mines > 0) mines else (cols * rows * MINE_DENSITY).toInt().coerceAtLeast(1)
    )
}

fun adaptiveBoardDimensions(
    slotWidthDp: Float,
    slotHeightDp: Float,
    isWideLandscape: Boolean
): BoardDimensions {
    val safeW = slotWidthDp.coerceAtLeast(160f)
    val safeH = slotHeightDp.coerceAtLeast(160f)
    val (cols, rows) = if (isWideLandscape) {
        val rowsFit = (safeH / 40f).roundToInt().coerceIn(9, 11)
        val maxColsByBudget = (MAX_STAGE_TILES / rowsFit).coerceAtLeast(12)
        val colsFit = (rowsFit * (safeW / safeH)).roundToInt()
            .coerceIn((rowsFit + 4).coerceAtMost(maxColsByBudget), maxColsByBudget)
        colsFit to rowsFit
    } else {
        val colsFit = BOARD_COLS
        val rowsFit = (colsFit * (safeH / safeW)).roundToInt()
            .coerceIn(BOARD_ROWS_MIN, minOf(BOARD_ROWS_MAX, MAX_STAGE_TILES / colsFit))
        colsFit to rowsFit
    }
    val totalMines = (cols * rows * MINE_DENSITY).toInt().coerceAtLeast(1)
    return BoardDimensions(cols = cols, rows = rows, totalMines = totalMines)
}

fun chordPreviewNeighbors(
    board: List<List<Cell>>,
    row: Int,
    col: Int
): List<Pair<Int, Int>> {
    if (board.isEmpty() || row !in board.indices || col !in board[row].indices) return emptyList()
    val cell = board[row][col]
    if (!cell.isRevealed || cell.neighborMines <= 0) return emptyList()
    val rows = board.size
    val cols = board[0].size
    val result = ArrayList<Pair<Int, Int>>(8)
    for (dr in -1..1) {
        for (dc in -1..1) {
            val nr = row + dr
            val nc = col + dc
            if (nr !in 0 until rows || nc !in 0 until cols) continue
            val neighbor = board[nr][nc]
            if (!neighbor.isRevealed && !neighbor.isFlagged) {
                result.add(nr to nc)
            }
        }
    }
    return result
}
