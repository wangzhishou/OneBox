package com.wanbaohe.core.model.points

import kotlinx.serialization.Serializable

/** 统一游戏开局领票请求 (POST /game/session/start) */
@Serializable
data class StartGameSessionRequest(
    val source: String,
)

/** 统一游戏开局领票响应 */
@Serializable
data class StartGameSessionResponse(
    val sessionId: String = "",
    val nonce: String = "",
    val startedAt: Long = 0L,
    val expiresIn: Long = 0L,
)
