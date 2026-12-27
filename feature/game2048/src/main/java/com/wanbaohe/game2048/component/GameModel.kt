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

import androidx.compose.runtime.Immutable
import com.wanbaohe.engine.android.tilestage.TileStageViewMode

enum class Direction { Up, Down, Left, Right }

@Immutable
data class TileAnimItem(
    val id: Long,
    val value: Int,
    val fromRow: Int,
    val fromCol: Int,
    val toRow: Int,
    val toCol: Int,
    val isMerged: Boolean = false,
    val isSpawned: Boolean = false,
)

typealias TileMoveAnim = TileAnimItem

@Immutable
data class Game2048UiState(
    val boardSize: Int = GRID_SIZE,
    val grid: List<List<Int>> = List(GRID_SIZE) { List(GRID_SIZE) { 0 } },
    val tiles: List<TileAnimItem> = emptyList(),
    val score: Int = 0,
    val bestScore: Int = 0,
    val isGameOver: Boolean = false,
    val isWon: Boolean = false,
    val hasShownWinDialog: Boolean = false,
    val moveSeq: Int = 0,
    val undoSeq: Int = 0,
    val lastDirection: Direction? = null,
    val lastMergeScore: Int = 0,
    val highestMergedValue: Int = 0,
    val mergedCoords: List<Pair<Int, Int>> = emptyList(),
    val movesCount: Int = 0,
    val canUndo: Boolean = false,
    val soundEnabled: Boolean = true,
    val viewMode: TileStageViewMode = TileStageViewMode.Mode2D,
) {
    val maxTile: Int
        get() = grid.maxOfOrNull { row -> row.maxOrNull() ?: 0 } ?: 0

    companion object {
        const val GRID_SIZE = 4
        const val LARGE_GRID_SIZE = 5
        const val MAX_UNDO_STEPS = 5
        val SUPPORTED_BOARD_SIZES = listOf(GRID_SIZE, LARGE_GRID_SIZE)
    }
}
