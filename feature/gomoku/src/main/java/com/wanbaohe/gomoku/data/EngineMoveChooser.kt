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

package com.wanbaohe.gomoku.data

import com.shifenmiao.core.constants.UrlConstants
import com.shifenmiao.model.ai.BoardGameEngineRequest
import com.shifenmiao.network.AiRequestUrlResolver
import com.shifenmiao.network.NetworkBuilder
import com.shifenmiao.network.api.BoardGameEngineService
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.gomoku.application.port.outbound.EngineSlot
import com.wanbaohe.gomoku.application.port.outbound.MoveDecision
import com.wanbaohe.gomoku.domain.model.BoardState
import com.wanbaohe.gomoku.domain.model.GomokuMove
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import retrofit2.awaitResponse
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 服务端五子棋引擎走棋(当前内置 Rapfi,接口可按 [engineId] 扩展多引擎)。
 * 经 Go 网关 `POST /gomoku/engine/bestmove`,把 `bestmove` 坐标(如 "H8")映射回 [legalMoves]。
 *
 * 失败时回退到 [GomokuMoveFallback]（端侧浅层搜索）并在 reason 标明原因(不静默伪装引擎着法)。
 */
@Singleton
class EngineMoveChooser @Inject constructor(
    private val local: com.wanbaohe.boardgame.engine.BoardEngines,
    private val boardGameEngineService: BoardGameEngineService,
    dispatchersHolder: DispatchersHolder,
) : DispatchersHolder by dispatchersHolder {

    suspend fun choose(
        boardState: BoardState,
        fen: String,
        history: List<String>,
        legalMoves: List<GomokuMove>,
        slot: EngineSlot,
        engineId: String,
    ): MoveDecision? {
        if (legalMoves.isEmpty()) return null

        if (engineId.equals(local.rapfi.title, ignoreCase = true) &&
            withContext(ioDispatcher) { local.rapfi.ready() }
        ) {
            val best = localMove(boardState)
            val move = best?.let { matchMove(it, legalMoves) }
            return if (move != null) {
                MoveDecision(move, "local $engineId", "bestmove=$best", fallbackUsed = false)
            } else {
                GomokuMoveFallback.decision(boardState, legalMoves)?.copy(fallbackUsed = true)
            }
        }

        val request = BoardGameEngineRequest(
            fen = fen,
            engine = engineId,
            moveTimeMs = DEFAULT_MOVE_TIME_MS,
            skill = DEFAULT_SKILL,
        )

        val outcome = withContext(ioDispatcher) {
            runCatching {
                val url = AiRequestUrlResolver.joinUrl(
                    baseUrl = NetworkBuilder.getBaseUrl(),
                    path = UrlConstants.GOMOKU_ENGINE_PROXY_PATH,
                )
                val response = boardGameEngineService.bestMove(url = url, body = request).awaitResponse()
                if (!response.isSuccessful) {
                    return@runCatching Result.failure(IllegalStateException("http ${response.code()}"))
                }
                val body = response.body()
                    ?: return@runCatching Result.failure(IllegalStateException("empty body"))
                Result.success(body)
            }.getOrElse {
                if (it is CancellationException) throw it
                Result.failure(it)
            }
        }

        val body = outcome.getOrNull()
        if (body == null) {
            val reason = "$engineId: ${outcome.exceptionOrNull()?.message ?: "failed"}"
            return GomokuMoveFallback.decision(boardState, legalMoves)
                ?.copy(reason = reason, fallbackUsed = true)
        }

        val selected = matchMove(body.bestmove, legalMoves)
        if (selected == null) {
            return GomokuMoveFallback.decision(boardState, legalMoves)
                ?.copy(reason = "$engineId: unmapped bestmove=${body.bestmove}", fallbackUsed = true)
        }

        val scoreText = body.scoreCp?.let { "cp=$it" } ?: "score=?"
        return MoveDecision(
            move = selected,
            reason = "$engineId $scoreText depth=${body.depth ?: 0} t=${body.timeMs ?: 0}ms",
            rawResponse = "bestmove=${body.bestmove}",
            fallbackUsed = false,
        )
    }

    /** bestmove 是连续 A-O 坐标(如 "H8"),与 [GomokuMove.notationUcci] 同格式,匹配不区分大小写 */
    private fun matchMove(bestmove: String, legalMoves: List<GomokuMove>): GomokuMove? {
        val key = bestmove.trim()
        if (key.isEmpty()) return null
        return legalMoves.firstOrNull { it.notationUcci.trim().equals(key, ignoreCase = true) }
    }

    private suspend fun localMove(state: BoardState): String? {
        val board = if (state.placedCount() == 0) "BEGIN" else buildString {
            appendLine("BOARD")
            state.board.forEachIndexed { index, side ->
                if (side != null) appendLine("${index % 15},${index / 15},${if (side == state.sideToMove) 1 else 2}")
            }
            append("DONE")
        }
        val coords = local.gomoku(board, DEFAULT_MOVE_TIME_MS)?.split(',') ?: return null
        if (coords.size != 2) return null
        val file = coords[0].toIntOrNull()?.takeIf { it in 0..14 } ?: return null
        val rank = coords[1].toIntOrNull()?.takeIf { it in 0..14 } ?: return null
        return com.wanbaohe.gomoku.domain.model.BoardPoint(file, rank).toCoordinate()
    }

    companion object {
        private const val DEFAULT_MOVE_TIME_MS = 300
        private const val DEFAULT_SKILL = 12
    }
}
