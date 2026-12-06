package com.wanbaohe.common.reward

import android.util.Log
import com.shifenmiao.common.utils.BaseUtils
import com.shifenmiao.network.api.ApiService
import com.shifenmiao.storage.TokenStorage
import com.tencent.mmkv.MMKV
import com.wanbaohe.core.model.points.StartGameSessionRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 服务端签发的一次性游戏局会话票据。
 */
data class GameRewardTicket(
    val userId: Long,
    val source: String,
    val sessionId: String,
    val nonce: String,
    val startedAtSec: Long,
    val expiresAtMs: Long,
) {
    fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean =
        expiresAtMs > 0L && nowMs >= expiresAtMs
}

/**
 * 统一游戏积分防刷会话管理器（撑 30 秒 / 解压弹球 / 中国象棋 / 国际象棋 / 五子棋共用）。
 *
 * 流程：
 * 1. 开局调 [start] 向服务端 `POST /game/session/start` 申请一次性 `sessionId` + `nonce`，
 *    持久化到 MMKV（按 `bindingKey` 绑定，棋类续盘 / 弹球跨关仍保留有效票据）；
 * 2. 结算调 [claim] 将 `sessionId` 作为 `bizId` 并携带本局结果 SHA-256 `proofHash` 上报
 *    `POST /user/reward-points`；
 * 3. 仅在服务端成功返回后清除票据；网络超时失败保留票据供幂等重试；
 * 4. 未登录或未联网开局（无有效票据）仍可正常离线游玩，但不触发积分发放。
 */
@Singleton
class GameRewardSessionManager @Inject constructor(
    private val apiService: ApiService,
) {
    private val mmkv by lazy { MMKV.mmkvWithID(MMKV_ID) }
    private val memoryCache = mutableMapOf<String, GameRewardTicket>()
    private val inFlightStarts = mutableSetOf<String>()

    /**
     * 为指定游戏开启一次服务端防刷会话。
     * 未登录或网络不可用时静默返回 null，不影响离线正常游玩。
     */
    suspend fun start(
        source: String,
        bindingKey: String = source,
    ): GameRewardTicket? {
        val userId = currentUserId() ?: return null
        return withContext(Dispatchers.IO) {
            runCatching {
                val resp = apiService.startGameSession(StartGameSessionRequest(source = source))
                if (!resp.isSuccessful) {
                    Log.w(TAG, "startGameSession failed: source=$source code=${resp.code()}")
                    return@runCatching null
                }
                val body = resp.body() ?: return@runCatching null
                if (body.sessionId.isBlank()) return@runCatching null
                val ttlMs = if (body.expiresIn > 0L) body.expiresIn * 1000L else DEFAULT_TTL_MS
                val ticket = GameRewardTicket(
                    userId = userId,
                    source = source,
                    sessionId = body.sessionId,
                    nonce = body.nonce,
                    startedAtSec = body.startedAt,
                    expiresAtMs = System.currentTimeMillis() + ttlMs,
                )
                saveTicket(bindingKey, ticket)
                ticket
            }.onFailure { err ->
                Log.w(TAG, "startGameSession exception: source=$source err=${err.message}")
            }.getOrNull()
        }
    }

    /**
     * 若当前账号在 [bindingKey] 下已有未过期票据则直接复用，否则申请新票据。
     * 适用于棋类续盘、弹球跨关等长生命周期对局。
     */
    suspend fun ensureStarted(
        source: String,
        bindingKey: String = source,
    ): GameRewardTicket? {
        val existing = peekTicket(bindingKey)
        if (existing != null && existing.source == source) {
            return existing
        }
        val acquired = synchronized(this) { inFlightStarts.add(bindingKey) }
        if (!acquired) return null
        return try {
            start(source = source, bindingKey = bindingKey)
        } finally {
            synchronized(this) { inFlightStarts.remove(bindingKey) }
        }
    }

    /**
     * 读取当前登录账号下尚未过期的有效票据。
     */
    @Synchronized
    fun peekTicket(bindingKey: String): GameRewardTicket? {
        val userId = currentUserId() ?: return null
        val cached = memoryCache[bindingKey] ?: decodeTicket(mmkv.decodeString(storageKey(bindingKey)))
            ?.also { memoryCache[bindingKey] = it }
            ?: return null
        if (cached.userId != userId || cached.isExpired()) {
            clearTicket(bindingKey)
            return null
        }
        return cached
    }

    /**
     * 作废本地缓存的局会话票据（如切非专业引擎或发奖完成）。
     */
    @Synchronized
    fun clearTicket(bindingKey: String) {
        memoryCache.remove(bindingKey)
        mmkv.removeValueForKey(storageKey(bindingKey))
    }

    /**
     * 使用当前有效局会话核销奖励积分。
     * 无有效票据（未登录或离线局）时返回 false 且不发起发奖请求。
     */
    fun claim(
        source: String,
        bindingKey: String = source,
        points: Int,
        desc: String,
        proofPayload: String = "",
        showToast: Boolean = true,
        onSuccess: () -> Unit = {},
        onFailure: (String) -> Unit = {},
    ): Boolean {
        if (points <= 0 || !TokenStorage.isLogin()) return false
        val ticket = peekTicket(bindingKey) ?: return false
        if (ticket.source != source) return false

        val proofHash = sha256Hex(proofPayload)
        BaseUtils.rewardPoints(
            points = points,
            desc = desc,
            source = source,
            bizId = ticket.sessionId,
            proofHash = proofHash,
            integrityToken = "",
            showToast = showToast,
            onSuccess = {
                clearTicket(bindingKey)
                onSuccess()
            },
            onFailure = onFailure,
        )
        return true
    }

    @Synchronized
    private fun saveTicket(bindingKey: String, ticket: GameRewardTicket) {
        memoryCache[bindingKey] = ticket
        mmkv.encode(storageKey(bindingKey), encodeTicket(ticket))
    }

    private fun currentUserId(): Long? {
        if (!TokenStorage.isLogin()) return null
        val id = TokenStorage.getLoginInfo()?.user?.id?.toLong() ?: return null
        return id.takeIf { it > 0L }
    }

    private fun storageKey(bindingKey: String): String = "ticket_$bindingKey"

    private fun encodeTicket(t: GameRewardTicket): String =
        "${t.userId}|${t.source}|${t.sessionId}|${t.nonce}|${t.startedAtSec}|${t.expiresAtMs}"

    private fun decodeTicket(raw: String?): GameRewardTicket? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.split('|')
        if (parts.size != 6) return null
        val userId = parts[0].toLongOrNull() ?: return null
        val source = parts[1].takeIf { it.isNotBlank() } ?: return null
        val sessionId = parts[2].takeIf { it.isNotBlank() } ?: return null
        val nonce = parts[3]
        val startedAt = parts[4].toLongOrNull() ?: return null
        val expiresAt = parts[5].toLongOrNull() ?: return null
        return GameRewardTicket(
            userId = userId,
            source = source,
            sessionId = sessionId,
            nonce = nonce,
            startedAtSec = startedAt,
            expiresAtMs = expiresAt,
        )
    }

    companion object {
        private const val TAG = "GameRewardSession"
        private const val MMKV_ID = "game_reward_session"
        private const val DEFAULT_TTL_MS = 30 * 60 * 1000L

        fun sha256Hex(raw: String): String {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return ""
            val bytes = MessageDigest.getInstance("SHA-256").digest(trimmed.toByteArray(Charsets.UTF_8))
            return buildString(bytes.size * 2) {
                for (b in bytes) {
                    append(((b.toInt() ushr 4) and 0xF).toString(16))
                    append((b.toInt() and 0xF).toString(16))
                }
            }
        }
    }
}
