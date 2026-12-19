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

import java.util.UUID

/** FF[4] 单局主线。保留初始摆子、让子、贴目、虚着和结果；变化树只读取首分支。 */
object Sgf {
    const val MAX_BYTES = 1_048_576
    private const val MAX_MOVES = 4096

    fun write(match: Match): String = buildString {
        val initial = match.frames.first()
        val size = initial.size
        fun coordinate(p: Int) = if (p == PASS) "" else "" + ('a' + p % size) + ('a' + p / size)
        fun points(key: String, points: Collection<Int>) {
            if (points.isEmpty()) return
            append(key)
            points.forEach { append('[').append(coordinate(it)).append(']') }
        }
        append("(;GM[1]FF[4]CA[UTF-8]RU[Chinese]SZ[").append(size).append("]KM[").append(match.komi).append(']')
        if (match.title.isNotBlank()) {
            append("GN[").append(match.title.replace("\\", "\\\\").replace("]", "\\]")).append(']')
        }
        if (match.handicap > 0) append("HA[").append(match.handicap).append(']')
        if (match.result.isNotEmpty()) append("RE[").append(match.result).append(']')
        append("PL[").append(initial.turn).append(']')
        points("AB", initial.stones.indices.filter { initial.stones[it] == BLACK })
        points("AW", initial.stones.indices.filter { initial.stones[it] == WHITE })
        for (i in 1..match.cursor) {
            append(';').append(match.frames[i - 1].turn).append('[')
            append(coordinate(requireNotNull(match.frames[i].last))).append(']')
        }
        // 双停后同意续弈且尚未落子时，保留续弈决定，不增加虚假着手。
        if (match.playing && match.position.passes == 2) append("XRESUME[1]")
        points("XDEAD", match.dead)
        append(')')
    }

    fun read(text: String): Match {
        require(text.length in 1..MAX_BYTES)
        val nodes = Reader(text.removePrefix("\uFEFF")).mainLine()
        val root = nodes.first()
        fun property(name: String) = root[name]?.single()
        require((property("GM") ?: "1") == "1")
        val size = (property("SZ") ?: "19").toInt()
        require(size in boardSizes)
        val handicap = (property("HA") ?: "0").toInt()
        require(handicap == 0 || handicap in 2..9)
        val komi = (property("KM") ?: if (handicap > 0) "0.5" else "7.5").toDouble()
        require(Rules.validKomi(komi))
        fun index(value: String): Int {
            require(value.length == 2)
            val x = value[0] - 'a'
            val y = value[1] - 'a'
            require(x in 0 until size && y in 0 until size)
            return y * size + x
        }
        val cells = CharArray(size * size) { EMPTY }
        for (color in listOf(BLACK, WHITE)) {
            root["A" + color].orEmpty().forEach { value ->
                val p = index(value)
                require(cells[p] == EMPTY)
                cells[p] = color
            }
        }
        require(handicap == 0 || cells.count { it == BLACK } >= handicap)
        val turn = property("PL")?.single() ?: if (handicap > 0) WHITE else BLACK
        val initial = Position(size, cells.concatToString(), turn)
        require(Rules.validStart(initial))
        val frames = mutableListOf(initial)
        nodes.forEachIndexed { nodeIndex, node ->
            require("AE" !in node && (nodeIndex == 0 || node.keys.none { it in setOf("AB", "AW", "PL", "SZ") }))
            val black = node["B"]
            val white = node["W"]
            if (black == null && white == null) return@forEachIndexed
            val current = frames.last()
            require((black == null) != (white == null) && (black != null) == (current.turn == BLACK))
            val value = (black ?: requireNotNull(white)).single()
            val point = if (value.isEmpty() || value == "tt") PASS else index(value)
            frames += requireNotNull(Rules.play(current, point, frames))
        }
        val result = property("RE").orEmpty().uppercase().let {
            when (it) {
                "", "?", "VOID" -> ""
                "DRAW", "0" -> "0"
                else -> {
                    require(it.matches(Regex("[BW]\\+(?:[0-9]{1,4}(?:\\.[0-9]+)?|R(?:ESIGN)?|T(?:IME)?|F(?:ORFEIT)?)?")))
                    it
                }
            }
        }
        val dead = nodes.last()["XDEAD"].orEmpty().map(::index).toSet()
        val resumed = nodes.last()["XRESUME"]?.singleOrNull() == "1"
        require(!resumed || (frames.last().passes == 2 && result.isEmpty() && dead.isEmpty()))
        require(dead.all { frames.last().stones[it] != EMPTY })
        return Match(
            UUID.randomUUID().toString(), property("GN").orEmpty().trim().take(120), Mode.LOCAL, komi,
            handicap, frames, counting = !resumed && result.isEmpty() && frames.last().passes == 2,
            dead = dead, result = result,
        )
    }

    private class Reader(private val text: String) {
        private var i = 0
        private val nodes = mutableListOf<Map<String, List<String>>>()

        fun mainLine(): List<Map<String, List<String>>> {
            tree(0, true)
            space()
            require(i == text.length && nodes.isNotEmpty())
            return nodes
        }

        private fun space() {
            while (text.getOrNull(i)?.isWhitespace() == true) i++
        }

        private fun tree(depth: Int, selected: Boolean) {
            space()
            require(depth <= 128 && text.getOrNull(i++) == '(')
            space()
            require(text.getOrNull(i) == ';')
            while (text.getOrNull(i) == ';') {
                i++
                space()
                val properties = mutableMapOf<String, List<String>>()
                while (text.getOrNull(i) in 'A'..'Z') {
                    val start = i
                    while (text.getOrNull(i) in 'A'..'Z') i++
                    val name = text.substring(start, i)
                    space()
                    val values = mutableListOf<String>()
                    while (text.getOrNull(i) == '[') {
                        values += value()
                        space()
                    }
                    require(values.isNotEmpty() && properties.put(name, values) == null)
                }
                if (selected) {
                    require(nodes.size <= MAX_MOVES)
                    nodes += properties
                }
            }
            var first = true
            while (text.getOrNull(i) == '(') {
                tree(depth + 1, selected && first)
                first = false
                space()
            }
            require(text.getOrNull(i++) == ')')
        }

        private fun value(): String = buildString {
            i++
            while (i < text.length) {
                val c = text[i++]
                when (c) {
                    ']' -> return@buildString
                    '\\' -> {
                        require(i < text.length)
                        val escaped = text[i++]
                        if (escaped == '\r' && text.getOrNull(i) == '\n') i++
                        if (escaped != '\r' && escaped != '\n') append(escaped)
                    }
                    else -> append(c)
                }
            }
            throw IllegalArgumentException()
        }
    }
}
