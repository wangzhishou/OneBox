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
import com.shifenmiao.common.utils.BaseUtils
import com.shifenmiao.interfaces.singleton.AppContext
import com.shifenmiao.storage.RemoteConfigStorage
import com.shifenmiao.storage.TokenStorage
import com.tencent.mmkv.MMKV
import com.wanbaohe.boardgame.R
import com.wanbaohe.common.points.GamePointsManager
import com.wanbaohe.common.reward.GameRewardSessionManager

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
    ),
    WEIQI(
        key = "weiqi",
        source = "weiqi_ai_win",
        rewardDescRes = R.string.boardgame_win_reward_desc_weiqi,
    );

    companion object {
        fun fromKey(key: String): BoardGameRewardType? = entries.firstOrNull { it.key == key }
    }
}

/**
 * 棋类人机获胜积分发放器（中国象棋 / 国际象棋 / 五子棋 / 围棋共用）。
 *
 * 规则：
 * 1. 仅限标准开局、非摆棋派生、全程使用专业棋类引擎（排除聊天大模型）的人机对局；允许正常悔棋；
 * 2. 开局联网向服务端申请一次性局会话票据（[GameRewardSessionManager]），按 `gameType + gameId`
 *    持久化（2h 内续盘有效）；离线或未登录开局可正常游玩但不触发积分发放；
 * 3. 获胜时将 `sessionId` 作为 `bizId` 并携带本局着法序列 SHA-256 `proofHash` 上报核销；
 * 4. 仅在服务端成功返回后置 `rewarded` 并清理会话；网络超时保留在 pending 队列供同会话幂等重试。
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
    fun markDisqualified(
        gameType: BoardGameRewardType,
        gameId: String,
        sessionManager: GameRewardSessionManager? = null,
    ) {
        if (gameId.isBlank()) return
        mmkv.encode(disqualifiedKey(gameType, gameId), true)
        sessionManager?.clearTicket(sessionBindingKey(gameType, gameId))
    }

    fun isDisqualified(gameType: BoardGameRewardType, gameId: String): Boolean {
        if (gameId.isBlank()) return false
        return mmkv.decodeBool(disqualifiedKey(gameType, gameId), false)
    }

    /**
     * 在标准开局、使用专业引擎的人机对局进入可下状态时调用：
     * 为该局确保存在一枚有效的服务端局会话票据（已存在且未过期则复用，未登录/离线静默跳过）。
     */
    suspend fun ensureSession(
        sessionManager: GameRewardSessionManager,
        gameType: BoardGameRewardType,
        gameId: String,
        isStandardOpening: Boolean,
        isProfessionalEngine: Boolean,
    ) {
        if (gameId.isBlank() || !isStandardOpening || !isProfessionalEngine) return
        if (rewardPoints <= 0) return
        if (isDisqualified(gameType, gameId)) return
        if (mmkv.decodeBool(rewardedKey(gameType, gameId), false)) return
        sessionManager.ensureStarted(
            source = gameType.source,
            bindingKey = sessionBindingKey(gameType, gameId),
        )
    }

    /**
     * 在对局从可下状态进入终局、且确认人类战胜专业引擎时调用。
     *
     * @param isStandardOpening 必须为标准开局且无摆棋派生来源（`initialFen == INITIAL_FEN && origin == null`）
     * @param isProfessionalEngine 当前 AI 对手必须是专业棋类引擎（排除聊天大模型 / Jev）
     * @param plyCount 已走手数，需 > 0
     * @param moveSequence 本局着法序列（如 UCCI/UCI 列表拼接），用于生成防重放 `proofHash`
     */
    @Synchronized
    fun onHumanWin(
        gameType: BoardGameRewardType,
        gameId: String,
        isStandardOpening: Boolean,
        isProfessionalEngine: Boolean,
        plyCount: Int,
        sessionManager: GameRewardSessionManager,
        moveSequence: String = "",
    ) {
        GamePointsManager.flushPending()
        if (gameId.isBlank() || plyCount <= 0) return
        if (!isStandardOpening || !isProfessionalEngine) return
        if (isDisqualified(gameType, gameId)) return

        val points = rewardPoints
        if (points <= 0) return

        val rewardedKey = rewardedKey(gameType, gameId)
        if (mmkv.decodeBool(rewardedKey, false)) return

        // 未登录或离线开局（无有效服务端 sessionId）不发放积分，也不入死循环 pending 队列
        if (!TokenStorage.isLogin()) return
        val bindingKey = sessionBindingKey(gameType, gameId)
        val ticket = sessionManager.peekTicket(bindingKey) ?: return
        if (ticket.source != gameType.source) return

        val proofHash = GameRewardSessionManager.sha256Hex(
            "${gameType.key}|ply=$plyCount|moves=$moveSequence"
        )
        val entry = encodePendingEntry(gameType, gameId, points, ticket.sessionId, proofHash)
        enqueuePending(entry, gameType, gameId)
        dispatchReward(
            gameType = gameType,
            gameId = gameId,
            points = points,
            bizId = ticket.sessionId,
            proofHash = proofHash,
            pendingEntry = entry,
            sessionManager = sessionManager,
            isLegacyEntry = false,
        )
    }

    /**
     * 若已登录且存在因网络超时挂起的同会话领奖记录，逐笔幂等重试。
     */
    @Synchronized
    fun flushPending(sessionManager: GameRewardSessionManager) {
        if (!TokenStorage.isLogin()) return
        val pending = mmkv.decodeStringSet(KEY_PENDING_SET)?.toList().orEmpty()
        if (pending.isEmpty()) return
        pending.forEach { raw ->
            val parts = raw.split('|')
            // 兼容升级前遗留的 3 段式 pending 记录 (gameType|gameId|points):
            // 过渡期后端 require_game_session=false 时仍可正常补领;
            // 断网/5xx/429 等临时故障永远保留, 仅当服务端明确返回永久性 400 游戏会话必填错误时才清理。
            if (parts.size == 3) {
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
                dispatchReward(
                    gameType = gameType,
                    gameId = gameId,
                    points = points,
                    bizId = "boardgame_ai_win_${gameType.key}_$gameId",
                    proofHash = "",
                    pendingEntry = raw,
                    sessionManager = sessionManager,
                    isLegacyEntry = true,
                )
                return@forEach
            }
            if (parts.size != 5) {
                removePendingEntry(raw)
                return@forEach
            }
            val gameType = BoardGameRewardType.fromKey(parts[0])
            val gameId = parts[1]
            val points = parts[2].toIntOrNull()
            val sessionId = parts[3]
            val proofHash = parts[4]
            if (gameType == null || gameId.isBlank() || points == null || points <= 0 || sessionId.isBlank()) {
                removePendingEntry(raw)
                return@forEach
            }
            if (mmkv.decodeBool(rewardedKey(gameType, gameId), false)) {
                removePendingEntry(raw)
                return@forEach
            }
            // 会话票据已过期则移除挂起项，避免反复请求已失效会话
            val ticket = sessionManager.peekTicket(sessionBindingKey(gameType, gameId))
            if (ticket == null || ticket.sessionId != sessionId) {
                removePendingEntry(raw)
                return@forEach
            }
            dispatchReward(
                gameType = gameType,
                gameId = gameId,
                points = points,
                bizId = sessionId,
                proofHash = proofHash,
                pendingEntry = raw,
                sessionManager = sessionManager,
                isLegacyEntry = false,
            )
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
        bizId: String,
        proofHash: String,
        pendingEntry: String,
        sessionManager: GameRewardSessionManager,
        isLegacyEntry: Boolean = false,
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
            bizId = bizId,
            proofHash = proofHash,
            showToast = true,
            onSuccess = {
                synchronized(this) {
                    inFlightStartedAt.remove(flightKey)
                    mmkv.encode(rewardedKey(gameType, gameId), true)
                    removePendingEntry(pendingEntry)
                    if (!isLegacyEntry) {
                        sessionManager.clearTicket(sessionBindingKey(gameType, gameId))
                    }
                }
            },
            onFailureWithCode = { httpCode, errorCode, _ ->
                synchronized(this) {
                    inFlightStartedAt.remove(flightKey)
                    // 仅按服务端稳定业务错误码 INVALID_GAME_SESSION (HTTP 400) 清理历史无会话记录,
                    // 与界面语言无关; 断网(null)、5xx、429 限额、403 未验证等可恢复错误一律保留等待重试。
                    if (isLegacyEntry && isPermanentLegacySessionRejection(httpCode, errorCode)) {
                        removePendingEntry(pendingEntry)
                    }
                }
            },
        )
    }

    private fun isPermanentLegacySessionRejection(httpCode: Int?, errorCode: String): Boolean =
        httpCode == 400 && errorCode == ERROR_CODE_INVALID_GAME_SESSION

    private const val ERROR_CODE_INVALID_GAME_SESSION = "INVALID_GAME_SESSION"

    private fun sessionBindingKey(gameType: BoardGameRewardType, gameId: String): String =
        "boardgame_${gameType.key}_$gameId"

    private fun encodePendingEntry(
        gameType: BoardGameRewardType,
        gameId: String,
        points: Int,
        sessionId: String,
        proofHash: String,
    ): String = "${gameType.key}|$gameId|$points|$sessionId|$proofHash"

    private fun rewardedKey(gameType: BoardGameRewardType, gameId: String): String =
        "$KEY_REWARDED_PREFIX${gameType.key}_$gameId"

    private fun disqualifiedKey(gameType: BoardGameRewardType, gameId: String): String =
        "$KEY_DISQUALIFIED_PREFIX${gameType.key}_$gameId"
}
