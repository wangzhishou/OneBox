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

package com.wanbaohe.boardgame.reward

import android.os.SystemClock
import androidx.annotation.StringRes
import com.shifenmiao.base.utils.ActionUtils
import com.shifenmiao.common.utils.BaseUtils
import com.shifenmiao.interfaces.singleton.AppContext
import com.shifenmiao.storage.RemoteConfigStorage
import com.shifenmiao.storage.TokenStorage
import com.tencent.mmkv.MMKV
import com.wanbaohe.boardgame.R

/**
 * 参与人机对弈获胜积分奖励的棋类标识。
 */
enum class BoardGameRewardType(
    val key: String,
    val source: String,
    @param:StringRes val rewardDescRes: Int,
) {
    XIANGQI(
        key = "xiangqi",
        source = "xiangqi_ai_win",
        rewardDescRes = R.string.boardgame_win_reward_desc_xiangqi,
    ),
    CHESS(
        key = "chess",
        source = "chess_ai_win",
        rewardDescRes = R.string.boardgame_win_reward_desc_chess,
    ),
    GOMOKU(
        key = "gomoku",
        source = "gomoku_ai_win",
        rewardDescRes = R.string.boardgame_win_reward_desc_gomoku,
    );

    companion object {
        fun fromKey(key: String): BoardGameRewardType? = entries.firstOrNull { it.key == key }
    }
}

/**
 * 棋类人机获胜积分发放器（中国象棋 / 国际象棋 / 五子棋共用）。
 *
 * 规则：
 * 1. 仅限标准开局、非摆棋派生、全程使用专业棋类引擎（排除聊天大模型）的人机对局；
 * 2. 每赢一局发放 RemoteConfig `boardGameWinRewardPoints`（默认 100，<= 0 则关闭）；
 * 3. 同一对局（按 `gameType + gameId`）只奖励一次：先落 pending 队列，仅在服务端返回成功后才置
 *    `rewarded` 并逐笔移出 pending；网络失败、协程取消或触发每日上限时保留在 pending 供后续自动重试，
 *    同时服务端按固定 `bizId` 幂等兜底；
 * 4. 未登录时先落 pending，提示并拉起登录，登录/注册成功后自动补发。
 */
object BoardGameWinRewarder {

    const val DEFAULT_REWARD_POINTS = 100

    private const val MMKV_ID = "boardgame_win_reward"
    private const val KEY_PENDING_SET = "pending_rewards"
    private const val KEY_REWARDED_PREFIX = "rewarded_"
    private const val KEY_DISQUALIFIED_PREFIX = "disqualified_"
    /** 内存去重超时时间：防止事件流丢包或协程取消导致某局永久卡在 inFlight 状态。 */
    private const val IN_FLIGHT_TIMEOUT_MS = 2 * 60 * 1000L

    private val mmkv by lazy { MMKV.mmkvWithID(MMKV_ID) }

    /** 正在发奖中的对局键及发起时间（`elapsedRealtime`），超时后自动放行重试，服务端按 bizId 幂等兜底。 */
    private val inFlightStartedAt = mutableMapOf<String, Long>()

    /** 当前单次获胜奖励积分：读取远程配置，未下发默认 100。 */
    val rewardPoints: Int
        get() = RemoteConfigStorage.getRemoteConfig().boardGameWinRewardPoints
            ?: DEFAULT_REWARD_POINTS

    /**
     * 标记某局曾经配置或切换过非专业引擎（如聊天大模型），防止局中先用大模型占优再切回专业引擎套取积分。
     */
    fun markDisqualified(gameType: BoardGameRewardType, gameId: String) {
        if (gameId.isBlank()) return
        mmkv.encode(disqualifiedKey(gameType, gameId), true)
    }

    fun isDisqualified(gameType: BoardGameRewardType, gameId: String): Boolean {
        if (gameId.isBlank()) return false
        return mmkv.decodeBool(disqualifiedKey(gameType, gameId), false)
    }

    /**
     * 在对局从可下状态进入终局、且确认人类战胜专业引擎时调用。
     *
     * @param isStandardOpening 必须为标准开局且无摆棋派生来源（`initialFen == INITIAL_FEN && origin == null`）
     * @param isProfessionalEngine 当前 AI 对手必须是专业棋类引擎（排除聊天大模型 / Jev）
     * @param plyCount 已走手数，需 > 0
     */
    @Synchronized
    fun onHumanWin(
        gameType: BoardGameRewardType,
        gameId: String,
        isStandardOpening: Boolean,
        isProfessionalEngine: Boolean,
        plyCount: Int,
    ) {
        if (gameId.isBlank() || plyCount <= 0) return
        if (!isStandardOpening || !isProfessionalEngine) return
        if (isDisqualified(gameType, gameId)) return

        val points = rewardPoints
        if (points <= 0) return

        val rewardedKey = rewardedKey(gameType, gameId)
        if (mmkv.decodeBool(rewardedKey, false)) return

        val entry = encodePendingEntry(gameType, gameId, points)
        // 先落盘到 pending，避免发奖途中杀进程、断网或触及每日上限导致积分永久丢失
        val added = enqueuePending(entry, gameType, gameId)

        if (TokenStorage.isLogin()) {
            dispatchReward(gameType, gameId, points, entry)
        } else if (added) {
            ActionUtils.showToast(R.string.boardgame_win_reward_login_to_claim)
            ActionUtils.showLogin(source = gameType.source) { flushPending() }
        }
    }

    /**
     * 若已登录且存在未领取的获胜积分，逐笔补发（仅单笔成功后移出队列，失败保留待重试）。
     */
    @Synchronized
    fun flushPending() {
        if (!TokenStorage.isLogin()) return
        val pending = mmkv.decodeStringSet(KEY_PENDING_SET)?.toList().orEmpty()
        if (pending.isEmpty()) return
        pending.forEach { raw ->
            val parts = raw.split('|')
            if (parts.size != 3) {
                removePendingEntry(raw)
                return@forEach
            }
            val gameType = BoardGameRewardType.fromKey(parts[0])
            val gameId = parts[1]
            val points = parts[2].toIntOrNull()
            if (gameType == null || gameId.isBlank() || points == null || points <= 0) {
                removePendingEntry(raw)
                return@forEach
            }
            if (mmkv.decodeBool(rewardedKey(gameType, gameId), false)) {
                removePendingEntry(raw)
                return@forEach
            }
            dispatchReward(gameType, gameId, points, raw)
        }
    }

    @Synchronized
    private fun enqueuePending(
        entry: String,
        gameType: BoardGameRewardType,
        gameId: String,
    ): Boolean {
        val current = mmkv.decodeStringSet(KEY_PENDING_SET)?.toMutableSet() ?: mutableSetOf()
        val prefix = "${gameType.key}|$gameId|"
        if (current.any { it.startsWith(prefix) }) return false
        current.add(entry)
        mmkv.encode(KEY_PENDING_SET, current)
        return true
    }

    @Synchronized
    private fun removePendingEntry(entry: String) {
        val current = mmkv.decodeStringSet(KEY_PENDING_SET)?.toMutableSet() ?: return
        if (current.remove(entry)) {
            if (current.isEmpty()) {
                mmkv.removeValueForKey(KEY_PENDING_SET)
            } else {
                mmkv.encode(KEY_PENDING_SET, current)
            }
        }
    }

    private fun dispatchReward(
        gameType: BoardGameRewardType,
        gameId: String,
        points: Int,
        pendingEntry: String,
    ) {
        val flightKey = "${gameType.key}:$gameId"
        val now = SystemClock.elapsedRealtime()
        synchronized(this) {
            if (mmkv.decodeBool(rewardedKey(gameType, gameId), false)) {
                removePendingEntry(pendingEntry)
                return
            }
            val previousStart = inFlightStartedAt[flightKey]
            if (previousStart != null && now - previousStart < IN_FLIGHT_TIMEOUT_MS) return
            inFlightStartedAt[flightKey] = now
        }

        BaseUtils.rewardPoints(
            points = points,
            desc = AppContext.getString(gameType.rewardDescRes),
            source = gameType.source,
            bizId = "boardgame_ai_win_${gameType.key}_$gameId",
            showToast = true,
            onSuccess = {
                synchronized(this) {
                    inFlightStartedAt.remove(flightKey)
                    mmkv.encode(rewardedKey(gameType, gameId), true)
                    removePendingEntry(pendingEntry)
                }
            },
            onFailure = {
                synchronized(this) {
                    inFlightStartedAt.remove(flightKey)
                }
            },
        )
    }

    private fun encodePendingEntry(
        gameType: BoardGameRewardType,
        gameId: String,
        points: Int,
    ): String = "${gameType.key}|$gameId|$points"

    private fun rewardedKey(gameType: BoardGameRewardType, gameId: String): String =
        "$KEY_REWARDED_PREFIX${gameType.key}_$gameId"

    private fun disqualifiedKey(gameType: BoardGameRewardType, gameId: String): String =
        "$KEY_DISQUALIFIED_PREFIX${gameType.key}_$gameId"
}
