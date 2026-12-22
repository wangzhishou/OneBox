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
import com.shifenmiao.model.ai.WeiqiEngineResponse
import com.shifenmiao.model.ai.WeiqiEngineStone
import com.shifenmiao.network.AiRequestUrlResolver
import com.shifenmiao.network.NetworkBuilder
import com.shifenmiao.network.api.BoardGameEngineService
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.network.GatewayHttpException
import com.wanbaohe.network.HttpErrorBodyParser
import com.wanbaohe.weiqi.domain.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import retrofit2.awaitResponse
import javax.inject.Inject
import javax.inject.Singleton

sealed interface OpponentDecision {
    data class Play(val point: Int, val fallback: Boolean = false) : OpponentDecision
    data object Resign : OpponentDecision
}

@Singleton
class WeiqiOpponent @Inject constructor(
    private val local: com.wanbaohe.boardgame.engine.BoardEngines,
    private val api: BoardGameEngineService,
    dispatchers: DispatchersHolder,
) : DispatchersHolder by dispatchers {
    @Volatile private var retryAt = 0L

    suspend fun choose(match: Match): OpponentDecision {
        val installed = match.engine == Engine.KATAGO && withContext(ioDispatcher) { local.kataGo.ready() }
        if (match.engine == Engine.KATAGO && Rules.validKomi(match.komi) &&
            (installed || SystemClock.elapsedRealtime() >= retryAt)
        ) {
            val move = if (installed) local.go(request(match, match.cursor, match.difficulty))
                else searchOrNull(match, match.cursor, match.difficulty, analyze = false)?.bestMove
            if (move.equals("resign", ignoreCase = true)) return OpponentDecision.Resign
            val point = move?.let { parsePoint(match.position.size, it) }
            if (point != null && Rules.play(match.position, point, match.frames.subList(0, match.cursor + 1)) != null) {
                retryAt = 0L
                return OpponentDecision.Play(point)
            }
            // HTTP 错误、空响应与非法着法都重新计时。取消请求不触发降级。
            if (!installed) retryAt = SystemClock.elapsedRealtime() + RETRY_DELAY_MS
            Log.w("WeiqiOpponent", "KataGo unavailable or returned an invalid move")
        }
        return withContext(defaultDispatcher) {
            OpponentDecision.Play(LocalOpponent.choose(match), fallback = match.engine == Engine.KATAGO)
        }
    }

    suspend fun analyze(match: Match, ply: Int, quick: Boolean = false): Analysis? {
        // 旧版导入的四分之一目棋谱可本地复盘，不能改写贴目后提交给引擎。
        if (!Rules.validKomi(match.komi)) return null
        val frame = match.frames[ply]
        // 双停之后盘面和行棋方都没有变化，对未终局的位置请求形势判断。
        val index = if (frame.passes == 2) ply - 2 else ply
        val level = if (quick) Difficulty.EASY else match.difficulty
        val response = search(match, index, level, analyze = true) ?: return null
        return response.toAnalysis(frame)
    }

    /** 走棋请求失败一律降级本地引擎,不打断对局;取消请求不触发降级。 */
    private suspend fun searchOrNull(
        match: Match,
        ply: Int,
        difficulty: Difficulty,
        analyze: Boolean,
    ): WeiqiEngineResponse? = try {
        search(match, ply, difficulty, analyze)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    /** HTTP 错误抛 [GatewayHttpException] 保留状态码与服务端文案,网络异常原样上抛,由调用方分类提示。 */
    private suspend fun search(
        match: Match,
        ply: Int,
        difficulty: Difficulty,
        analyze: Boolean,
    ): WeiqiEngineResponse? = withContext(ioDispatcher) {
        val path = if (analyze) UrlConstants.WEIQI_ANALYSIS_PROXY_PATH else UrlConstants.WEIQI_ENGINE_PROXY_PATH
        val url = AiRequestUrlResolver.joinUrl(NetworkBuilder.getBaseUrl(), path)
        val response = api.weiqiSearch(url, request(match, ply, difficulty)).awaitResponse()
        when {
            response.isSuccessful -> response.body()
            else -> throw GatewayHttpException(HttpErrorBodyParser.parse(response))
        }
    }

    private fun request(match: Match, ply: Int, difficulty: Difficulty): WeiqiEngineRequest {
        val initial = match.frames.first()
        val initialStones = initial.stones.mapIndexedNotNull { index, color ->
            if (color == EMPTY) null else WeiqiEngineStone(color.toString(), initial.coordinate(index))
        }
        val moves = (1..ply).map { index ->
            val before = match.frames[index - 1]
            val point = requireNotNull(match.frames[index].last)
            WeiqiEngineStone(before.turn.toString(), if (point == PASS) "pass" else before.coordinate(point))
        }
        return WeiqiEngineRequest(
            boardSize = initial.size,
            komi = match.komi,
            handicap = match.handicap,
            initialStones = initialStones,
            moves = moves,
            turn = match.frames[ply].turn.toString(),
            maxVisits = difficulty.visits,
            maxTimeMs = difficulty.maxTimeMs,
        )
    }

    private companion object {
        const val RETRY_DELAY_MS = 30_000L
    }
}
