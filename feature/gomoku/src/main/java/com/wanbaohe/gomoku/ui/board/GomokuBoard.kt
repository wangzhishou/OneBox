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

package com.wanbaohe.gomoku.ui.board

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.wanbaohe.boardgame.model.BoardGameKind
import com.wanbaohe.boardgame.ui.IntersectionBoard
import com.wanbaohe.gomoku.domain.GameArbiter
import com.wanbaohe.gomoku.domain.model.BoardPoint
import com.wanbaohe.gomoku.domain.model.BoardState
import com.wanbaohe.gomoku.domain.model.Side

/** 空盘准备态下的天元起手意象，让首屏一眼区别于围棋且不再是干瘪空白网格。 */
private val GOMOKU_PREVIEW_STONES = mapOf(
    7 * 15 + 7 to true,
    6 * 15 + 8 to false,
    8 * 15 + 8 to true,
)

@Composable
fun GomokuBoard(
    boardState: BoardState,
    selectedPoint: BoardPoint?,
    candidateTargets: Set<BoardPoint>,
    onCellTap: (file: Int, rank: Int) -> Unit,
    modifier: Modifier = Modifier,
    bottomSide: Side = Side.BLACK,
    lastMove: BoardPoint? = null,
    forExport: Boolean = false,
    showPreviewStones: Boolean = false,
) {
    val stones = remember(boardState) {
        buildString {
            for (side in boardState.board) append(
                when (side) {
                    Side.BLACK -> 'B'
                    Side.WHITE -> 'W'
                    null -> '.'
                },
            )
        }
    }
    val winning = remember(boardState, lastMove) {
        GameArbiter.findWinningLine(boardState, lastMove).map { it.index }
    }
    IntersectionBoard(
        lines = BoardPoint.FILE_COUNT,
        stones = stones,
        onPoint = { onCellTap(it % BoardPoint.FILE_COUNT, it / BoardPoint.FILE_COUNT) },
        modifier = modifier,
        kind = BoardGameKind.GOMOKU,
        flipped = bottomSide == Side.WHITE,
        last = lastMove?.index,
        selected = selectedPoint?.index,
        candidates = remember(candidateTargets) { candidateTargets.mapTo(mutableSetOf()) { it.index } },
        winning = winning,
        forExport = forExport,
        ghostStones = if (showPreviewStones && !forExport) GOMOKU_PREVIEW_STONES else emptyMap(),
    )
}
