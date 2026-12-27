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

package com.wanbaohe.game2048.data

import com.tencent.mmkv.MMKV
import com.wanbaohe.engine.android.tilestage.TileStageViewMode
import org.json.JSONArray

object Game2048Storage {

    private val mmkv: MMKV = MMKV.mmkvWithID("game_2048")

    private const val KEY_BEST_SCORE = "best_score"
    private const val KEY_CURRENT_SCORE = "current_score"
    private const val KEY_BOARD = "board_v1"

    private const val KEY_BEST_SCORE_5 = "best_score_5"
    private const val KEY_CURRENT_SCORE_5 = "current_score_5"
    private const val KEY_BOARD_5 = "board_5x5_v1"

    private const val KEY_MOVES_COUNT_4 = "moves_count_4"
    private const val KEY_MOVES_COUNT_5 = "moves_count_5"

    private const val KEY_BOARD_SIZE = "board_size"
    private const val KEY_SOUND_ENABLED = "sound_enabled"
    private const val KEY_IS_3D_VIEW = "is_3d_view"
    private const val KEY_VIEW_MODE = "view_mode"

    private fun bestScoreKey(size: Int) = if (size == 5) KEY_BEST_SCORE_5 else KEY_BEST_SCORE
    private fun currentScoreKey(size: Int) = if (size == 5) KEY_CURRENT_SCORE_5 else KEY_CURRENT_SCORE
    private fun boardKey(size: Int) = if (size == 5) KEY_BOARD_5 else KEY_BOARD
    private fun movesCountKey(size: Int) = if (size == 5) KEY_MOVES_COUNT_5 else KEY_MOVES_COUNT_4

    fun loadBestScore(size: Int = 4): Int = mmkv.decodeInt(bestScoreKey(size), 0)

    fun saveBestScore(score: Int, size: Int = 4) {
        mmkv.encode(bestScoreKey(size), score)
    }

    fun saveBoard(grid: List<List<Int>>, score: Int, size: Int = grid.size) {
        val arr = JSONArray()
        grid.forEach { row ->
            val rowArr = JSONArray()
            row.forEach { rowArr.put(it) }
            arr.put(rowArr)
        }
        mmkv.encode(boardKey(size), arr.toString())
        mmkv.encode(currentScoreKey(size), score)
    }

    fun loadBoard(size: Int = 4): List<List<Int>>? {
        val json = mmkv.decodeString(boardKey(size)) ?: return null
        return runCatching {
            val arr = JSONArray(json)
            if (arr.length() != size) return@runCatching null
            (0 until arr.length()).map { r ->
                val rowArr = arr.getJSONArray(r)
                if (rowArr.length() != size) return@runCatching null
                (0 until rowArr.length()).map { c -> rowArr.getInt(c) }
            }
        }.getOrNull()
    }

    fun loadCurrentScore(size: Int = 4): Int = mmkv.decodeInt(currentScoreKey(size), 0)

    fun clearBoard(size: Int = 4) {
        mmkv.remove(boardKey(size))
        mmkv.remove(currentScoreKey(size))
    }

    fun loadMovesCount(size: Int = 4): Int = mmkv.decodeInt(movesCountKey(size), 0)

    fun saveMovesCount(count: Int, size: Int = 4) {
        mmkv.encode(movesCountKey(size), count)
    }

    fun loadBoardSize(): Int = when (val saved = mmkv.decodeInt(KEY_BOARD_SIZE, 4)) {
        4, 5 -> saved
        else -> 4
    }

    fun saveBoardSize(size: Int) {
        mmkv.encode(KEY_BOARD_SIZE, if (size == 5) 5 else 4)
    }

    fun loadSoundEnabled(): Boolean = mmkv.decodeBool(KEY_SOUND_ENABLED, true)

    fun saveSoundEnabled(enabled: Boolean) {
        mmkv.encode(KEY_SOUND_ENABLED, enabled)
    }

    fun loadViewMode(): TileStageViewMode {
        if (mmkv.containsKey(KEY_VIEW_MODE)) {
            return TileStageViewMode.fromCode(mmkv.decodeInt(KEY_VIEW_MODE, TileStageViewMode.Mode2D.code))
        }
        return if (mmkv.decodeBool(KEY_IS_3D_VIEW, false)) TileStageViewMode.Mode3D else TileStageViewMode.Mode2D
    }

    fun saveViewMode(mode: TileStageViewMode) {
        mmkv.encode(KEY_VIEW_MODE, mode.code)
    }
}
