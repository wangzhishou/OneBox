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

package com.wanbaohe.common.points

import android.os.SystemClock
import android.util.Log
import com.shifenmiao.base.utils.ActionUtils
import com.shifenmiao.core.R
import com.shifenmiao.model.event.AppEventBus
import com.shifenmiao.model.points.ConsumePoints
import com.shifenmiao.model.points.ConsumePointsEvent
import com.shifenmiao.storage.RemoteConfigStorage
import com.shifenmiao.storage.TokenStorage
import com.wanbaohe.core.storage.PendingGamePointsStorage

/**
 * 赚积分游戏的轻度积分消耗项。
 *
 * 后续若需扩展更多游戏（如扫雷/数独/2048），只需在此枚举补充对应项与默认单价即可。
 */
enum class GamePointsAction(
    val source: String,
    val defaultDesc: String,
) {
    XIANGQI_UNDO("game_xiangqi_undo", "象棋悔棋"),
    CHESS_UNDO("game_chess_undo", "国际象棋悔棋"),
    GOMOKU_UNDO("game_gomoku_undo", "五子棋悔棋"),
    WEIQI_UNDO("game_weiqi_undo", "围棋悔棋"),
    PINBALL_REVIVE("game_pinball_revive", "解压弹球原地续命"),
    SNAKE_REVIVE("game_snake_revive", "贪吃蛇原地复活"),
    SURVIVE30S_REVIVE("game_survive30s_revive", "坚持30秒原地复活"),
}

/**
 * 游戏积分消耗管理器（轻量乐观本地扣减 + 离页/结算异步合并同步）。
 *
 * 交互原则：
 * 1. 游戏内触发付费辅助（超额悔棋 / 原地续命 / 原地复活）时，不发同步网络请求，
 *    校验登录与可用积分后立即记入本地账本 [PendingGamePointsStorage]、弹轻提示并放行；
 * 2. 离开页面、本局领奖前或下次启动登录时调用 [flushPending]，按来源合并上报服务端，
 *    同步成功后自动清理本地待扣记录；永久性 4xx 错误或超最大重试次数自动清理死信避免卡死余额。
 */
object GamePointsManager {

    const val DEFAULT_BOARD_GAME_FREE_UNDO_COUNT = 3
    const val DEFAULT_BOARD_GAME_UNDO_POINTS = 10
    const val DEFAULT_PINBALL_MAX_REVIVES = 2
    const val DEFAULT_PINBALL_REVIVE_POINTS = 15
    const val DEFAULT_SNAKE_MAX_REVIVES = 2
    const val DEFAULT_SNAKE_REVIVE_POINTS = 15
    const val DEFAULT_SURVIVE30S_MAX_REVIVES = 1
    const val DEFAULT_SURVIVE30S_REVIVE_POINTS = 20
    const val DEFAULT_SURVIVE30S_REVIVE_MIN_SECONDS = 10

    private const val TAG = "GamePointsManager"
    private const val IN_FLIGHT_TIMEOUT_MS = 60_000L

    /** 正在同步中的 `userId:source` 及其发起时间，防止连点退页/重进重复上报。 */
    private val inFlightStartedAt = mutableMapOf<String, Long>()

    fun boardGameFreeUndoCount(): Int =
        (RemoteConfigStorage.getRemoteConfig().gamePointsConfig?.boardGameFreeUndoCount
            ?: DEFAULT_BOARD_GAME_FREE_UNDO_COUNT).coerceAtLeast(0)

    fun pinballMaxRevives(): Int =
        (RemoteConfigStorage.getRemoteConfig().gamePointsConfig?.pinballMaxRevives
            ?: DEFAULT_PINBALL_MAX_REVIVES).coerceAtLeast(0)

    fun snakeMaxRevives(): Int =
        (RemoteConfigStorage.getRemoteConfig().gamePointsConfig?.snakeMaxRevives
            ?: DEFAULT_SNAKE_MAX_REVIVES).coerceAtLeast(0)

    fun survive30sMaxRevives(): Int =
        (RemoteConfigStorage.getRemoteConfig().gamePointsConfig?.survive30sMaxRevives
            ?: DEFAULT_SURVIVE30S_MAX_REVIVES).coerceAtLeast(0)

    fun survive30sReviveMinSeconds(): Int =
        (RemoteConfigStorage.getRemoteConfig().gamePointsConfig?.survive30sReviveMinSeconds
            ?: DEFAULT_SURVIVE30S_REVIVE_MIN_SECONDS).coerceAtLeast(0)

    /** 解析某项游戏消耗动作的当前单价（<= 0 表示远端关闭扣费，直接免费放行）。 */
    fun costFor(action: GamePointsAction): Int {
        val cfg = RemoteConfigStorage.getRemoteConfig().gamePointsConfig
        val raw = when (action) {
            GamePointsAction.XIANGQI_UNDO,
            GamePointsAction.CHESS_UNDO,
            GamePointsAction.GOMOKU_UNDO,
            GamePointsAction.WEIQI_UNDO,
            -> cfg?.boardGameUndoPoints ?: DEFAULT_BOARD_GAME_UNDO_POINTS

            GamePointsAction.PINBALL_REVIVE ->
                cfg?.pinballRevivePoints ?: DEFAULT_PINBALL_REVIVE_POINTS

            GamePointsAction.SNAKE_REVIVE ->
                cfg?.snakeRevivePoints ?: DEFAULT_SNAKE_REVIVE_POINTS

            GamePointsAction.SURVIVE30S_REVIVE ->
                cfg?.survive30sRevivePoints ?: DEFAULT_SURVIVE30S_REVIVE_POINTS
        }
        return raw.coerceAtLeast(0)
    }

    /**
     * 尝试消耗积分执行游戏辅助动作：
     * - [canProceed] 在入口与真正扣分前各校验一次，防止异步登录返回后局面已变或快速连点导致误扣/双扣；
     * - 单价 <= 0：直接放行；
     * - 未登录：拉起登录弹窗，登录成功后自动继续判余额；
     * - 积分不足：温和提示（不打断当前局，玩家可选择免费重开或去赚积分）；
     * - 积分充足：写入本地待扣账本、弹轻提示，立刻回调 [onProceed]。
     */
    fun spend(
        action: GamePointsAction,
        canProceed: () -> Boolean = { true },
        onProceed: () -> Unit,
    ) {
        if (!canProceed()) return
        val cost = costFor(action)
        if (cost <= 0) {
            onProceed()
            return
        }
        ActionUtils.ensureLoginAndCheckPoints(
            source = action.source,
            point = cost,
            requireVerified = false,
            onPointsFailure = {
                if (!canProceed()) return@ensureLoginAndCheckPoints
                val msg = ActionUtils.getString(
                    R.string.game_points_insufficient_toast,
                    cost,
                    TokenStorage.availablePoints(),
                )
                ActionUtils.showToast(msg)
            },
            onSuccess = {
                if (!canProceed()) return@ensureLoginAndCheckPoints
                val userId = TokenStorage.getLoginInfo()?.user?.id ?: 0
                if (userId > 0) {
                    PendingGamePointsStorage.add(
                        userId = userId,
                        source = action.source,
                        points = cost,
                        desc = action.defaultDesc,
                    )
                    val tip = ActionUtils.getString(
                        R.string.game_points_deducted_toast,
                        cost,
                        TokenStorage.availablePoints(),
                    )
                    ActionUtils.showToast(tip)
                }
                onProceed()
            },
        )
    }

    /**
     * 将当前登录账号在本地累计的待扣积分合并上报至服务端，成功后清理本地记录。
     * 未登录或无待同步记录时静默返回。
     */
    fun flushPending() {
        if (!TokenStorage.isLogin()) return
        val userId = TokenStorage.getLoginInfo()?.user?.id ?: return
        if (userId <= 0) return

        val entries = PendingGamePointsStorage.snapshotFor(userId)
        if (entries.isEmpty()) return

        val now = SystemClock.elapsedRealtime()
        for (entry in entries) {
            val key = "${entry.userId}:${entry.source}"
            val acquired = synchronized(inFlightStartedAt) {
                val started = inFlightStartedAt[key]
                if (started != null && now - started < IN_FLIGHT_TIMEOUT_MS) {
                    false
                } else {
                    inFlightStartedAt[key] = now
                    true
                }
            }
            if (!acquired) continue

            val summaryDesc = if (entry.count > 1) {
                "${entry.desc}×${entry.count}"
            } else {
                entry.desc
            }
            val consume = ConsumePoints().apply {
                points = entry.points
                desc = summaryDesc
                source = entry.source
            }
            val emitted = AppEventBus.emit(
                ConsumePointsEvent(
                    consumePoints = consume,
                    onSuccess = {
                        PendingGamePointsStorage.markSynced(
                            userId = entry.userId,
                            source = entry.source,
                            syncedPoints = entry.points,
                            syncedCount = entry.count,
                        )
                        synchronized(inFlightStartedAt) { inFlightStartedAt.remove(key) }
                    },
                    onFailureWithCode = { httpCode, message ->
                        val permanent = isPermanentClientError(httpCode)
                        val dropped = PendingGamePointsStorage.recordFailure(
                            userId = entry.userId,
                            source = entry.source,
                            failedPoints = entry.points,
                            failedCount = entry.count,
                            permanent = permanent,
                        )
                        if (dropped) {
                            Log.w(
                                TAG,
                                "drop dead-letter game points: user=${entry.userId} source=${entry.source} " +
                                    "points=${entry.points} code=$httpCode msg=$message"
                            )
                        }
                        synchronized(inFlightStartedAt) { inFlightStartedAt.remove(key) }
                    },
                )
            )
            if (!emitted) {
                synchronized(inFlightStartedAt) { inFlightStartedAt.remove(key) }
            }
        }
    }

    /** 400..499 中排除 401（鉴权过期可重登恢复）、408（超时）、429（限流），其余视为永久业务拒绝。 */
    private fun isPermanentClientError(httpCode: Int?): Boolean =
        httpCode != null && httpCode in 400..499 && httpCode != 401 && httpCode != 408 && httpCode != 429
}
