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

package com.wanbaohe.weiqi.domain

import kotlin.math.abs
import kotlin.random.Random

/** 端侧入门对手。优先提子、脱先救棋，避开填眼和自紧气；没有有价值的着手就虚着。 */
object LocalOpponent {
    fun choose(match: Match): Int {
        val board = match.position
        val n = board.size
        val history = match.frames.subList(0, match.cursor + 1)
        val cells = board.stones
        val mine = board.turn
        val theirs = mine.opponent()
        var best = PASS
        var bestValue = 0.0
        // 入门对弈允许玩家主动提议数子。双方都可在确认前回到棋盘继续收官。
        if (board.passes == 1 && match.cursor > 1) return PASS
        val urgent = mutableMapOf<Int, Int>()
        val visited = mutableSetOf<Int>()
        for (p in cells.indices) {
            if (cells[p] == EMPTY || p in visited) continue
            val group = Rules.group(board, p)
            visited += group
            val liberty = group.flatMap { Rules.adjacent(n, it).asList() }.filter { cells[it] == EMPTY }.toSet()
            if (liberty.size == 1) {
                val value = group.size * if (cells[p] == mine) 16 else 24
                urgent[liberty.first()] = (urgent[liberty.first()] ?: 0) + value
            }
        }
        // 避免反复往已经围好的空里送子，优先争夺双方仍然接壤的空点。
        val territory = if (match.cursor >= n * n / 3) Rules.score(board, emptySet(), 0.0).territory else null
        // 极长的循环战局降低继续争小官子的意愿，只救大块、提大块。
        val threshold = ((match.cursor - n * n) / n).coerceAtLeast(0)
        for (p in cells.indices) {
            if (cells[p] != EMPTY) continue
            if (territory != null && territory[p] != EMPTY && p !in urgent) continue
            val around = Rules.adjacent(n, p)
            if (around.all { cells[it] == mine }) continue
            val neighbors = around.count { cells[it] == mine }
            val enemies = around.count { cells[it] == theirs }
            val next = Rules.play(board, p, history) ?: continue
            if (next.blackCaptures == board.blackCaptures && next.whiteCaptures == board.whiteCaptures &&
                around.count { cells[it] == EMPTY } < 2
            ) {
                val libs = Rules.group(next, p).flatMap { Rules.adjacent(n, it).asList() }
                    .filter { next.stones[it] == EMPTY }.toSet()
                if (libs.size < 2) continue
            }
            val center = n / 2
            val distance = abs(p % n - center) + abs(p / n - center)
            val value = (urgent[p] ?: 0) + around.size - neighbors * 1.9 + enemies * 0.6 -
                distance * 0.09 + Random.nextDouble(1.8)
            if (value > bestValue && value > threshold * 1.5) {
                bestValue = value
                best = p
            }
        }
        return best
    }
}
