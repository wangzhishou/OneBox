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

package com.wanbaohe.weiqi.data

import android.content.Context
import android.net.Uri
import com.shifenmiao.core.R
import com.shifenmiao.database.activity.ActivityLogRecorder
import com.shifenmiao.model.activity.ActivityCategory
import com.wanbaohe.boardgame.R as BoardR
import com.wanbaohe.database.weiqi.WeiqiDao
import com.wanbaohe.database.weiqi.WeiqiGame
import com.wanbaohe.database.weiqi.WeiqiPly
import com.wanbaohe.weiqi.domain.*
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.UUID
import javax.inject.Inject

data class Preferences(
    val size: Int = 9,
    val handicap: Int = 0,
    val komi: Double = 7.5,
    val input: Input = Input.TAP,
    val sound: Boolean = true,
    val mode: Mode = Mode.HUMAN_BLACK,
    val engine: Engine = Engine.LOCAL,
    val difficulty: Difficulty = Difficulty.NORMAL,
)

data class Summary(
    val id: String, val title: String, val size: Int, val mode: Mode, val ply: Int,
    val result: String, val updatedAt: Long,
)

/** 只保存首局面和着手。重新进入时重建完整历史，保证劫争和悔棋语义一致。 */
class WeiqiService @Inject constructor(
    private val local: com.wanbaohe.boardgame.engine.BoardEngines,
    @ApplicationContext private val context: Context,
    private val dao: WeiqiDao,
    private val logs: dagger.Lazy<ActivityLogRecorder>,
) {
    private val prefs by lazy { context.getSharedPreferences("weiqi", Context.MODE_PRIVATE) }
    val history = dao.history().map { rows ->
        rows.map {
            Summary(it.id, it.title, it.size, Mode.valueOf(it.mode), it.currentPly, it.result, it.updatedAt)
        }
    }.flowOn(Dispatchers.Default)

    suspend fun settings(): Preferences = withContext(Dispatchers.IO) {
        val handicap = prefs.getInt("handicap", 0)
        val komi = prefs.getFloat("komi", 7.5f).toDouble()
        Preferences(
            prefs.getInt("size", 9), handicap,
            komi.takeIf(Rules::validKomi) ?: if (handicap > 0) 0.5 else 7.5,
            if (prefs.getString("input", null) == Input.DRAG.name) Input.DRAG else Input.TAP,
            prefs.getBoolean("sound", true),
            Mode.valueOf(prefs.getString("mode", null) ?: Mode.HUMAN_BLACK.name),
            if (local.kataGo.ready()) {
                Engine.valueOf(prefs.getString("offlineEngine", null) ?: Engine.KATAGO.name)
            } else Engine.valueOf(prefs.getString("engine", null) ?: Engine.LOCAL.name),
            Difficulty.valueOf(prefs.getString("difficulty", null) ?: Difficulty.NORMAL.name),
        )
    }

    suspend fun configure(settings: Preferences) = withContext(Dispatchers.IO) {
        prefs.edit().putInt("size", settings.size).putInt("handicap", settings.handicap)
            .putFloat("komi", settings.komi.toFloat()).putString("input", settings.input.name)
            .putBoolean("sound", settings.sound).putString("mode", settings.mode.name)
            .putString(if (local.kataGo.ready()) "offlineEngine" else "engine", settings.engine.name).putString("difficulty", settings.difficulty.name).apply()
    }

    suspend fun recent(unfinished: Boolean = true) = dao.recent(unfinished)

    suspend fun load(id: String): Match? = withContext(Dispatchers.Default) {
        val record = dao.load(id) ?: return@withContext null
        val row = record.game
        val frames = mutableListOf(Position(row.size, row.initial, row.firstTurn.single()))
        record.moves.sortedBy { it.ply }.forEach {
            require(it.ply == frames.size)
            // 已落盘的旧局可能使用了不同的同形规则。只重建快照，新着仍检查完整历史。
            frames += requireNotNull(Rules.play(frames.last(), it.point, emptyList()))
        }
        require(row.currentPly in frames.indices)
        Match(
            row.id, row.title, Mode.valueOf(row.mode), row.komi, row.handicap, frames, row.currentPly,
            row.counting, row.dead.split(',').mapNotNull { it.toIntOrNull() }.toSet(), row.result,
            row.rewardEligible, Engine.valueOf(row.engine), Difficulty.valueOf(row.difficulty), row.practice,
        )
    }

    suspend fun create(settings: Preferences, board: Position, practice: Boolean): Match {
        require(Rules.validKomi(settings.komi) && Rules.validStart(board))
        val standard = settings.handicap == 0 && settings.komi == 7.5 && board == Position(board.size)
        val match = Match(
            UUID.randomUUID().toString(), "", settings.mode, settings.komi,
            settings.handicap, listOf(board),
            rewardEligible = !practice && standard && settings.engine == Engine.KATAGO && settings.mode.ai != null,
            engine = if (settings.mode == Mode.LOCAL) Engine.LOCAL else settings.engine,
            difficulty = settings.difficulty,
            practice = practice,
        )
        save(match)
        log(match.id, match.title, BoardR.string.boardgame_start_play)
        return match
    }

    suspend fun save(match: Match, fromPly: Int? = null) {
        val board = match.frames.first()
        val row = WeiqiGame(
            match.id, match.title, match.mode.name, board.size, match.komi, match.handicap,
            board.stones, board.turn.toString(), match.cursor, match.counting, match.dead.joinToString(","),
            match.result, System.currentTimeMillis(), match.rewardEligible,
            match.engine.name, match.difficulty.name, match.practice,
        )
        val changes = if (fromPly == null) emptyList() else (fromPly..match.cursor).map {
            WeiqiPly(match.id, it, requireNotNull(match.frames[it].last))
        }
        dao.save(row, changes)
        if (match.result.isNotEmpty() && fromPly == null) {
            log(match.id, match.title, BoardR.string.boardgame_library_status_game_over)
        }
    }

    suspend fun rename(id: String, title: String) {
        dao.rename(id, title)
        log(id, title, BoardR.string.boardgame_rename_game)
    }

    suspend fun delete(game: Summary) {
        dao.delete(game.id)
        log(game.id, game.title, BoardR.string.boardgame_delete_game, deleted = true)
    }

    suspend fun importSgf(uri: Uri): Match {
        val text = withContext(Dispatchers.IO) {
            requireNotNull(context.contentResolver.openInputStream(uri)).use { input ->
                val bytes = ByteArray(Sgf.MAX_BYTES + 1)
                var size = 0
                while (size < bytes.size) {
                    val count = input.read(bytes, size, bytes.size - size)
                    if (count <= 0) break
                    size += count
                }
                require(size <= Sgf.MAX_BYTES)
                bytes.decodeToString(0, size, throwOnInvalidSequence = true)
            }
        }
        return importSgf(text)
    }

    suspend fun importSgf(text: String): Match {
        val parsed = withContext(Dispatchers.Default) { Sgf.read(text) }
        val game = parsed.copy(title = parsed.title.ifBlank { context.getString(BoardR.string.boardgame_imported_game_title) })
        save(game, 1)
        log(game.id, game.title, BoardR.string.boardgame_import_dialog_title)
        return game
    }

    suspend fun writeSgf(match: Match, uri: Uri) = withContext(Dispatchers.IO) {
        requireNotNull(context.contentResolver.openOutputStream(uri, "wt")).bufferedWriter().use { it.write(Sgf.write(match)) }
        log(match.id, match.title, BoardR.string.boardgame_export_dialog_title)
    }

    private suspend fun log(id: String, title: String, action: Int, deleted: Boolean = false) {
        try {
            val name = context.getString(R.string.weiqi_title)
            logs.get().record(
                category = ActivityCategory.WEIQI, title = title.ifBlank { name }, appTitle = name,
                description = context.getString(action),
                payload = JSONObject().put("gameId", if (deleted) "" else id).toString(),
                dedupKey = "weiqi_" + id + "_" + context.resources.getResourceEntryName(action),
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // 审计不可影响已经落盘的对局。
        }
    }
}
