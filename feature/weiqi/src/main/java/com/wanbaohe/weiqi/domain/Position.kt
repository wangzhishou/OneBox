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

const val BLACK = 'B'
const val WHITE = 'W'
const val EMPTY = '.'
const val PASS = -1
val boardSizes = listOf(9, 13, 19)

fun Char.opponent() = if (this == BLACK) WHITE else BLACK

/** 行优先，原点在左上角，和 SGF 一致。每个快照只保存一个不可变棋盘。 */
data class Position(
    val size: Int,
    val stones: String = EMPTY.toString().repeat(size * size),
    val turn: Char = BLACK,
    val last: Int? = null,
    val blackCaptures: Int = 0,
    val whiteCaptures: Int = 0,
    val passes: Int = 0,
) {
    fun edit(point: Int, color: Char) = copy(
        stones = stones.toCharArray().also { it[point] = color }.concatToString(),
    )

    fun coordinate(point: Int): String = "ABCDEFGHJKLMNOPQRST"[point % size].toString() + (size - point / size)
}

fun handicapPosition(size: Int, handicap: Int): Position {
    require(size in boardSizes && (handicap == 0 || handicap in 2..9))
    if (handicap == 0) return Position(size)
    val low = if (size == 9) 2 else 3
    val high = size - 1 - low
    val mid = size / 2
    fun index(x: Int, y: Int) = y * size + x
    val spots = listOf(
        index(high, low), index(low, high), index(high, high), index(low, low),
        index(low, mid), index(high, mid), index(mid, low), index(mid, high),
    )
    val board = CharArray(size * size) { EMPTY }
    spots.take(if (handicap >= 5 && handicap % 2 == 1) handicap - 1 else handicap).forEach { board[it] = BLACK }
    if (handicap >= 5 && handicap % 2 == 1) board[index(mid, mid)] = BLACK
    return Position(size, board.concatToString(), WHITE)
}

enum class Mode(val ai: Char?) { LOCAL(null), HUMAN_BLACK(WHITE), HUMAN_WHITE(BLACK), AI_VS_AI(null) }
enum class Input { TAP, CONFIRM, DRAG }
enum class Engine { LOCAL, KATAGO }
enum class Difficulty(val visits: Int, val maxTimeMs: Int) {
    EASY(16, 1500), NORMAL(64, 4000), HARD(192, 10000),
}

/** cursor 之后为可重做的分支。只有真正下出新的一手才截断它。 */
data class Match(
    val id: String,
    val title: String,
    val mode: Mode,
    val komi: Double,
    val handicap: Int,
    val frames: List<Position>,
    val cursor: Int = frames.lastIndex,
    val counting: Boolean = false,
    val dead: Set<Int> = emptySet(),
    val result: String = "",
    val rewardEligible: Boolean = false,
    val engine: Engine = Engine.LOCAL,
    val difficulty: Difficulty = Difficulty.NORMAL,
    val practice: Boolean = false,
) {
    val position get() = frames[cursor]
    val playing get() = result.isEmpty() && !counting
    val computerTurn get() = playing && (mode == Mode.AI_VS_AI || position.turn == mode.ai)

    val usesUndoQuota get() = mode.ai != null && !practice

    fun score() = Rules.score(position, dead, komi, handicap)

    fun resign() = copy(result = position.turn.opponent().toString() + "+R")

    fun play(point: Int): Match? {
        if (!playing) return null
        val path = frames.subList(0, cursor + 1)
        val next = Rules.play(position, point, path) ?: return null
        return copy(frames = path + next, cursor = cursor + 1, counting = next.passes == 2)
    }

    fun historyTarget(direction: Int): Int? {
        if (!playing) return null
        if (mode == Mode.AI_VS_AI) return (cursor + direction).takeIf { it in frames.indices }
        var target = cursor + direction
        while (target in frames.indices) {
            if (frames[target].turn != mode.ai || target == frames.lastIndex) return target
            target += direction
        }
        return null
    }

    fun seek(target: Int): Match {
        if (target == cursor) return this
        // 重做到双停末手需重新数子。若后面还有着手，说明当时已选择续弈。
        return copy(
            cursor = target,
            counting = result.isEmpty() && target == frames.lastIndex && frames[target].passes == 2,
            dead = emptySet(),
        )
    }

    fun toggleDead(point: Int): Match {
        if (!counting || position.stones[point] == EMPTY) return this
        val group = Rules.group(position, point)
        return copy(dead = if (point in dead) dead - group else dead + group)
    }
}
