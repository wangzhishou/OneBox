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

package com.wanbaohe.core.storage

import com.shifenmiao.storage.MMKVName
import com.tencent.mmkv.MMKV

/**
 * 待同步的游戏本地扣分条目（按 `userId + source` 聚合）。
 */
data class PendingGamePointsEntry(
    val userId: Int,
    val source: String,
    val points: Int,
    val count: Int,
    val desc: String,
)

/**
 * 游戏本地待扣积分账本（轻量 MMKV 存储，按账号与来源聚合）。
 *
 * 设计目的：
 * 1. 游戏内点击付费悔棋/原地续命时零网络等待，先记入本地待扣账本并从可用余额中扣减；
 * 2. 退页/结算/下次启动时合并上报 `consume-points`，成功后再从本地删除已同步金额；
 * 3. 不直接覆写 `TokenStorage` 中的服务端基准余额，避免与服务端刷新/发奖回包打架；
 * 4. 带有最大失败次数与过期时间兜底，防止异常条目永久卡死本地可用余额。
 */
object PendingGamePointsStorage {

    private const val MAX_RETRY_FAILURES = 5
    private const val MAX_ENTRY_AGE_MS = 7L * 24 * 60 * 60 * 1000L

    private val mmkv: MMKV by lazy { MMKV.mmkvWithID(MMKVName.GAME_PENDING_POINTS) }

    @Synchronized
    fun add(userId: Int, source: String, points: Int, desc: String) {
        if (userId <= 0 || source.isBlank() || points <= 0) return
        val sources = loadSources(userId)
        sources.add(source)
        saveSources(userId, sources)

        val currentPoints = mmkv.decodeInt(pointsKey(userId, source), 0).coerceAtLeast(0)
        val currentCount = mmkv.decodeInt(countKey(userId, source), 0).coerceAtLeast(0)
        mmkv.encode(pointsKey(userId, source), currentPoints + points)
        mmkv.encode(countKey(userId, source), currentCount + 1)
        if (mmkv.decodeLong(createdAtKey(userId, source), 0L) <= 0L) {
            mmkv.encode(createdAtKey(userId, source), System.currentTimeMillis())
        }
        // 新消费追加进来后重置失败计数，给新批次正常同步机会
        mmkv.encode(failCountKey(userId, source), 0)
        if (desc.isNotBlank()) {
            mmkv.encode(descKey(userId, source), desc)
        }
    }

    @Synchronized
    fun pendingPointsFor(userId: Int): Int {
        if (userId <= 0) return 0
        var total = 0
        for (source in loadSources(userId)) {
            total += mmkv.decodeInt(pointsKey(userId, source), 0).coerceAtLeast(0)
        }
        return total
    }

    @Synchronized
    fun snapshotFor(userId: Int): List<PendingGamePointsEntry> {
        if (userId <= 0) return emptyList()
        val now = System.currentTimeMillis()
        val result = mutableListOf<PendingGamePointsEntry>()
        val validSources = linkedSetOf<String>()
        for (source in loadSources(userId)) {
            val pts = mmkv.decodeInt(pointsKey(userId, source), 0).coerceAtLeast(0)
            val createdAt = mmkv.decodeLong(createdAtKey(userId, source), 0L)
            val expired = createdAt > 0L && now - createdAt > MAX_ENTRY_AGE_MS
            if (pts > 0 && !expired) {
                validSources.add(source)
                result.add(
                    PendingGamePointsEntry(
                        userId = userId,
                        source = source,
                        points = pts,
                        count = mmkv.decodeInt(countKey(userId, source), 1).coerceAtLeast(1),
                        desc = mmkv.decodeString(descKey(userId, source), "").orEmpty(),
                    )
                )
            } else {
                removeKeys(userId, source)
            }
        }
        saveSources(userId, validSources)
        return result
    }

    /**
     * 同步成功后按已上报金额精准扣减；若同步期间同一来源又产生新消费，保留差额待下次同步。
     */
    @Synchronized
    fun markSynced(userId: Int, source: String, syncedPoints: Int, syncedCount: Int) {
        if (userId <= 0 || source.isBlank() || syncedPoints <= 0) return
        val currentPoints = mmkv.decodeInt(pointsKey(userId, source), 0).coerceAtLeast(0)
        val remainingPoints = (currentPoints - syncedPoints).coerceAtLeast(0)
        if (remainingPoints <= 0) {
            removeKeys(userId, source)
            val sources = loadSources(userId)
            if (sources.remove(source)) {
                saveSources(userId, sources)
            }
        } else {
            val currentCount = mmkv.decodeInt(countKey(userId, source), 0).coerceAtLeast(0)
            val remainingCount = (currentCount - syncedCount).coerceAtLeast(1)
            mmkv.encode(pointsKey(userId, source), remainingPoints)
            mmkv.encode(countKey(userId, source), remainingCount)
            mmkv.encode(failCountKey(userId, source), 0)
            mmkv.encode(createdAtKey(userId, source), System.currentTimeMillis())
        }
    }

    /**
     * 记录一次同步失败；若命中永久错误、超过最大失败次数或超过过期窗口，自动清理已上报的那批死信并返回 true。
     */
    @Synchronized
    fun recordFailure(
        userId: Int,
        source: String,
        failedPoints: Int,
        failedCount: Int,
        permanent: Boolean,
    ): Boolean {
        if (userId <= 0 || source.isBlank()) return false
        if (permanent) {
            markSynced(userId, source, failedPoints, failedCount)
            return true
        }
        val fails = mmkv.decodeInt(failCountKey(userId, source), 0).coerceAtLeast(0) + 1
        val createdAt = mmkv.decodeLong(createdAtKey(userId, source), 0L)
        val expired = createdAt > 0L && System.currentTimeMillis() - createdAt > MAX_ENTRY_AGE_MS
        if (fails >= MAX_RETRY_FAILURES || expired) {
            markSynced(userId, source, failedPoints, failedCount)
            return true
        }
        mmkv.encode(failCountKey(userId, source), fails)
        return false
    }

    private fun loadSources(userId: Int): LinkedHashSet<String> {
        val raw = mmkv.decodeString(sourcesKey(userId), "").orEmpty()
        if (raw.isBlank()) return linkedSetOf()
        return raw.split(',').mapNotNullTo(linkedSetOf()) { token ->
            token.trim().takeIf { it.isNotEmpty() }
        }
    }

    private fun saveSources(userId: Int, sources: Set<String>) {
        if (sources.isEmpty()) {
            mmkv.removeValueForKey(sourcesKey(userId))
        } else {
            mmkv.encode(sourcesKey(userId), sources.joinToString(","))
        }
    }

    private fun removeKeys(userId: Int, source: String) {
        mmkv.removeValueForKey(pointsKey(userId, source))
        mmkv.removeValueForKey(countKey(userId, source))
        mmkv.removeValueForKey(descKey(userId, source))
        mmkv.removeValueForKey(failCountKey(userId, source))
        mmkv.removeValueForKey(createdAtKey(userId, source))
    }

    private fun sourcesKey(userId: Int): String = "sources_$userId"
    private fun pointsKey(userId: Int, source: String): String = "pts_${userId}_$source"
    private fun countKey(userId: Int, source: String): String = "cnt_${userId}_$source"
    private fun descKey(userId: Int, source: String): String = "desc_${userId}_$source"
    private fun failCountKey(userId: Int, source: String): String = "fail_${userId}_$source"
    private fun createdAtKey(userId: Int, source: String): String = "ts_${userId}_$source"
}
