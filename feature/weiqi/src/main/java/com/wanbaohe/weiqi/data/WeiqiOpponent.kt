/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.wanbaohe.weiqi.data

import android.os.SystemClock
import android.util.Log
import com.shifenmiao.core.constants.UrlConstants
import com.shifenmiao.model.ai.WeiqiEngineRequest
import com.shifenmiao.model.ai.WeiqiEngineStone
import com.shifenmiao.network.AiRequestUrlResolver
import com.shifenmiao.network.NetworkBuilder
import com.shifenmiao.network.api.BoardGameEngineService
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.weiqi.domain.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import retrofit2.awaitResponse
import javax.inject.Inject
import javax.inject.Singleton

data class OpponentDecision(val point: Int, val fallback: Boolean)

@Singleton
class WeiqiOpponent @Inject constructor(
    private val api: BoardGameEngineService,
    dispatchers: DispatchersHolder,
) : DispatchersHolder by dispatchers {
    private var retryAt = 0L
    private var failureLogged = false

    suspend fun choose(match: Match, preferences: Preferences): OpponentDecision {
        if (preferences.engine == Engine.LOCAL) return local(match)
        if (SystemClock.elapsedRealtime() < retryAt) return local(match).copy(fallback = true)
        val remote = runCatching {
            withContext(ioDispatcher) { katago(match, preferences.difficulty) }
        }.getOrElse {
            if (it is CancellationException) throw it
            retryAt = SystemClock.elapsedRealtime() + RETRY_DELAY_MS
            if (!failureLogged) Log.w("WeiqiOpponent", "KataGo unavailable: ${it.message}")
            failureLogged = true
            null
        }
        if (remote != null) {
            retryAt = 0
            failureLogged = false
            return OpponentDecision(remote, fallback = false)
        }
        if (retryAt == 0L) {
            retryAt = SystemClock.elapsedRealtime() + RETRY_DELAY_MS
            if (!failureLogged) Log.w("WeiqiOpponent", "KataGo returned an invalid or empty move")
            failureLogged = true
        }
        return local(match).copy(fallback = true)
    }

    private suspend fun local(match: Match) = withContext(defaultDispatcher) {
        OpponentDecision(LocalOpponent.choose(match), fallback = false)
    }

    private suspend fun katago(match: Match, difficulty: Difficulty): Int? {
        val initial = match.frames.first()
        val initialStones = initial.stones.mapIndexedNotNull { index, color ->
            if (color == EMPTY) null else WeiqiEngineStone(color.toString(), initial.coordinate(index))
        }
        val moves = (1..match.cursor).map { index ->
            val before = match.frames[index - 1]
            val point = requireNotNull(match.frames[index].last)
            WeiqiEngineStone(before.turn.toString(), if (point == PASS) "pass" else before.coordinate(point))
        }
        val request = WeiqiEngineRequest(
            boardSize = initial.size,
            komi = match.komi,
            initialStones = initialStones,
            moves = moves,
            turn = match.position.turn.toString(),
            maxVisits = difficulty.visits,
            maxTimeMs = difficulty.maxTimeMs,
        )
        val url = AiRequestUrlResolver.joinUrl(NetworkBuilder.getBaseUrl(), UrlConstants.WEIQI_ENGINE_PROXY_PATH)
        val response = api.weiqiBestMove(url, request).awaitResponse()
        if (!response.isSuccessful) return null
        val move = response.body()?.bestMove ?: return null
        val point = parsePoint(initial.size, move) ?: return null
        val history = match.frames.subList(0, match.cursor + 1)
        return point.takeIf { Rules.play(match.position, it, history) != null }
    }

    private fun parsePoint(size: Int, value: String): Int? {
        val move = value.trim().uppercase()
        if (move == "PASS") return PASS
        if (move.length !in 2..3) return null
        val column = move[0]
        if (column == 'I' || column !in 'A'..'T') return null
        val x = (column - 'A') - if (column > 'I') 1 else 0
        val rank = move.substring(1).toIntOrNull() ?: return null
        if (x !in 0 until size || rank !in 1..size) return null
        return (size - rank) * size + x
    }

    private companion object {
        const val RETRY_DELAY_MS = 30_000L
    }
}
