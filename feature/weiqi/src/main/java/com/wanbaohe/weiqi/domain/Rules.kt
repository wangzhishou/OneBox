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

object Rules {
    private val neighbors = boardSizes.associateWith { n ->
        Array(n * n) { p ->
            intArrayOf(p - n, p + n, p - 1, p + 1).filter {
                it in 0 until n * n && (abs(it - p) == n || it / n == p / n)
            }.toIntArray()
        }
    }

    fun adjacent(size: Int, point: Int) = neighbors.getValue(size)[point]

    /** 同色连通块。空点也用同一遍历计算地域，不递归。 */
    private fun collect(size: Int, stones: CharArray, start: Int): Set<Int> {
        val group = mutableSetOf(start)
        val queue = ArrayDeque<Int>()
        queue.add(start)
        while (queue.isNotEmpty()) {
            for (p in adjacent(size, queue.removeFirst())) {
                if (stones[p] == stones[start] && group.add(p)) queue.add(p)
            }
        }
        return group
    }

    fun group(board: Position, point: Int) = collect(board.size, board.stones.toCharArray(), point)

    private fun hasLiberty(size: Int, cells: CharArray, group: Set<Int>) =
        group.any { p -> adjacent(size, p).any { cells[it] == EMPTY } }

    fun validKomi(komi: Double) = komi in -100.0..100.0 && komi % 0.5 == 0.0

    fun validStart(board: Position): Boolean {
        if (board.size !in boardSizes || board.stones.length != board.size * board.size ||
            board.turn !in "BW" || board.stones.any { it !in "BW." }
        ) return false
        val cells = board.stones.toCharArray()
        val seen = mutableSetOf<Int>()
        for (p in cells.indices) {
            if (cells[p] == EMPTY || p in seen) continue
            val group = collect(board.size, cells, p)
            if (!hasLiberty(board.size, cells, group)) return false
            seen += group
        }
        return true
    }

    /** 先提对方无气的子，再判断自杀、全局同形。虚着不触发同形检查。 */
    fun play(board: Position, point: Int, history: List<Position>): Position? {
        val next = board.turn.opponent()
        if (point == PASS) return board.copy(
            turn = next, last = PASS, passes = if (board.passes == 1) 2 else 1,
        )
        if (board.stones.getOrNull(point) != EMPTY) return null
        val cells = board.stones.toCharArray()
        cells[point] = board.turn
        var taken = 0
        val size = board.size
        for (p in adjacent(size, point)) {
            if (cells[p] != next) continue
            val group = collect(size, cells, p)
            if (!hasLiberty(size, cells, group)) {
                group.forEach { cells[it] = EMPTY }
                taken += group.size
            }
        }
        if (taken == 0 && adjacent(size, point).none { cells[it] == EMPTY } &&
            !hasLiberty(size, cells, collect(size, cells, point))
        ) return null
        val stones = cells.concatToString()
        if (history.any { it.stones == stones }) return null
        return Position(
            size, stones, next, point,
            board.blackCaptures + if (next == WHITE) taken else 0,
            board.whiteCaptures + if (next == BLACK) taken else 0,
        )
    }

    /** 中国数子法。公气平分；比较双方总分时白方加贴目及让子补偿，提子不重复计分。 */
    fun score(position: Position, dead: Set<Int>, komi: Double, handicap: Int = 0): Score {
        val cells = position.stones.toCharArray()
        dead.forEach { cells[it] = EMPTY }
        val territory = CharArray(cells.size) { EMPTY }
        val seen = BooleanArray(cells.size)
        var black = cells.count { it == BLACK }.toDouble()
        for (p in cells.indices) {
            if (cells[p] != EMPTY || seen[p]) continue
            val area = collect(position.size, cells, p)
            var touchesBlack = false
            var touchesWhite = false
            for (q in area) {
                seen[q] = true
                for (r in adjacent(position.size, q)) {
                    if (cells[r] == BLACK) touchesBlack = true
                    if (cells[r] == WHITE) touchesWhite = true
                }
            }
            if (touchesBlack == touchesWhite) black += area.size / 2.0
            else {
                if (touchesBlack) black += area.size
                for (q in area) territory[q] = if (touchesBlack) BLACK else WHITE
            }
        }
        return Score(black, cells.size - black + komi + handicap, territory.concatToString())
    }
}

data class Score(val black: Double, val white: Double, val territory: String) {
    val result: String get() = when {
        black > white -> "B+" + (black - white)
        black < white -> "W+" + (white - black)
        else -> "0"
    }
}
