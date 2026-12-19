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
 * You should have received a copy of the Apache License,
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.wanbaohe.boardgame.reward

import com.shifenmiao.storage.MMKVName
import com.tencent.mmkv.MMKV
import com.wanbaohe.common.points.GamePointsAction
import com.wanbaohe.common.points.GamePointsManager

/**
 * 棋类人机对局悔棋额度管理（中国象棋 / 国际象棋 / 五子棋 / 围棋共用）。
 *
 * 规则：
 * - 本地双人 PvP 与残局摆棋不受限制；
 * - 人机模式每局（按 `gameType + gameId` 持久化）前 N 次免费（默认 3 次），
 *   超出后经 [GamePointsManager.spend] 本地先扣积分并轻提示，离页/结算时异步合并同步；
 * - 按写入顺序维护最多 [MAX_TRACKED_GAMES] 条历史对局记录，超限时自动淘汰最早条目避免无界增长。
 */
object BoardGameUndoQuota {

    private const val KEY_TRACKED_ORDER = "__tracked_keys__"
    private const val MAX_TRACKED_GAMES = 200

    private val mmkv by lazy { MMKV.mmkvWithID(MMKVName.BOARDGAME_UNDO_QUOTA) }

    @Synchronized
    fun usedCount(gameType: BoardGameRewardType, gameId: String): Int {
        if (gameId.isBlank()) return 0
        return mmkv.decodeInt(storageKey(gameType, gameId), 0).coerceAtLeast(0)
    }

    fun remainingFreeUndos(gameType: BoardGameRewardType, gameId: String): Int =
        (GamePointsManager.boardGameFreeUndoCount() - usedCount(gameType, gameId)).coerceAtLeast(0)

    /** 返回下一次人机悔棋所需积分（仍在免费额度内或远端关闭扣费时返回 0）。 */
    fun nextUndoPointsCost(gameType: BoardGameRewardType, gameId: String, isHumanVsAi: Boolean): Int {
        if (!isHumanVsAi || gameId.isBlank()) return 0
        if (remainingFreeUndos(gameType, gameId) > 0) return 0
        return GamePointsManager.costFor(actionFor(gameType))
    }

    /**
     * 拦截人机悔棋：
     * - [canProceed] 在扣除免费次数或扣分前再次校验，防止异步登录返回后局面变化或连点导致误扣；
     * - 非人机模式或仍在免费次数内 → 直接放行（人机模式累加已用次数）；
     * - 超出免费次数 → 走 [GamePointsManager.spend]，本地扣分成功后再执行悔棋。
     */
    fun consumeUndo(
        gameType: BoardGameRewardType,
        gameId: String,
        isHumanVsAi: Boolean,
        canProceed: () -> Boolean = { true },
        onProceed: () -> Unit,
    ) {
        if (!canProceed()) return
        if (!isHumanVsAi || gameId.isBlank()) {
            onProceed()
            return
        }
        val cost = nextUndoPointsCost(gameType, gameId, isHumanVsAi = true)
        if (cost <= 0) {
            recordUndo(gameType, gameId)
            onProceed()
            return
        }
        GamePointsManager.spend(
            action = actionFor(gameType),
            canProceed = canProceed,
        ) {
            recordUndo(gameType, gameId)
            onProceed()
        }
    }

    @Synchronized
    private fun recordUndo(gameType: BoardGameRewardType, gameId: String) {
        val key = storageKey(gameType, gameId)
        val next = mmkv.decodeInt(key, 0).coerceAtLeast(0) + 1
        mmkv.encode(key, next)

        val order = loadTrackedOrder()
        order.remove(key)
        order.add(key)
        while (order.size > MAX_TRACKED_GAMES) {
            val oldest = order.removeAt(0)
            mmkv.removeValueForKey(oldest)
        }
        mmkv.encode(KEY_TRACKED_ORDER, order.joinToString("\n"))
    }

    private fun loadTrackedOrder(): MutableList<String> {
        val raw = mmkv.decodeString(KEY_TRACKED_ORDER, "").orEmpty()
        if (raw.isBlank()) return mutableListOf()
        return raw.lineSequence().map(String::trim).filter(String::isNotEmpty).toMutableList()
    }

    private fun actionFor(gameType: BoardGameRewardType): GamePointsAction = when (gameType) {
        BoardGameRewardType.XIANGQI -> GamePointsAction.XIANGQI_UNDO
        BoardGameRewardType.CHESS -> GamePointsAction.CHESS_UNDO
        BoardGameRewardType.GOMOKU -> GamePointsAction.GOMOKU_UNDO
        BoardGameRewardType.WEIQI -> GamePointsAction.WEIQI_UNDO
    }

    private fun storageKey(gameType: BoardGameRewardType, gameId: String): String =
        "${gameType.key}_$gameId"
}
