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

import com.shifenmiao.model.ai.WeiqiEngineResponse
import com.wanbaohe.weiqi.domain.*

/** 引擎按行棋方返回数值，复盘各手统一换算到黑方视角。 */
data class Analysis(
    val blackWinRate: Double,
    val blackLead: Double,
    val candidates: List<Int>,
    val territory: String,
) {
    // 仅整块都被判为对方强势地域时才建议死子，仍可由玩家调整。
    fun suggestedDead(position: Position): Set<Int> = buildSet {
        val seen = mutableSetOf<Int>()
        for (p in position.stones.indices) {
            val color = position.stones[p]
            if (color == EMPTY || p in seen) continue
            val group = Rules.group(position, p)
            seen += group
            if (group.all { territory[it] == color.opponent() }) addAll(group)
        }
    }
}

internal fun WeiqiEngineResponse.toAnalysis(frame: Position): Analysis? {
    val rate = winRate?.takeIf { it in 0.0..1.0 } ?: return null
    val lead = scoreLead?.takeIf { it.isFinite() } ?: return null
    if (ownership.size != frame.stones.length) return null
    val black = frame.turn == BLACK
    val owners = CharArray(ownership.size) { index ->
        val value = if (black) ownership[index] else -ownership[index]
        when {
            value > 0.8 -> BLACK
            value < -0.8 -> WHITE
            else -> EMPTY
        }
    }
    return Analysis(
        blackWinRate = if (black) rate else 1 - rate,
        blackLead = if (black) lead else -lead,
        candidates = moves.mapNotNull { parsePoint(frame.size, it.move) }
            .filter { it == PASS || frame.stones[it] == EMPTY }.distinct().take(3),
        territory = owners.concatToString(),
    )
}

internal fun parsePoint(size: Int, value: String): Int? {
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

internal data class WinRateDrop(val ply: Int, val loss: Double)

/** 只比较相邻两手，计算实际落子方的胜率损失。 */
internal fun largestDrop(match: Match, results: Map<Int, Analysis>): WinRateDrop? {
    var worst: WinRateDrop? = null
    for (index in 1..match.cursor) {
        val before = results[index - 1]?.blackWinRate ?: continue
        val after = results[index]?.blackWinRate ?: continue
        val loss = if (match.frames[index - 1].turn == BLACK) before - after else after - before
        if (loss > (worst?.loss ?: 0.0)) worst = WinRateDrop(index, loss)
    }
    return worst
}
