/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.shifenmiao.model.ai

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class WeiqiEngineStone(
    @SerialName("color") val color: String,
    @SerialName("point") val point: String,
)

@Serializable
data class WeiqiEngineRequest(
    @SerialName("board_size") val boardSize: Int,
    @SerialName("komi") val komi: Double,
    @SerialName("handicap") val handicap: Int,
    @SerialName("initial_stones") val initialStones: List<WeiqiEngineStone>,
    @SerialName("moves") val moves: List<WeiqiEngineStone>,
    @SerialName("turn") val turn: String,
    @SerialName("max_visits") val maxVisits: Int,
    @SerialName("max_time_ms") val maxTimeMs: Int,
)

@Serializable
data class WeiqiEngineMoveInfo(
    @SerialName("move") val move: String,
    @SerialName("visits") val visits: Int = 0,
    @SerialName("winrate") val winRate: Double = 0.0,
    @SerialName("score_lead") val scoreLead: Double = 0.0,
    @SerialName("prior") val prior: Double = 0.0,
    @SerialName("pv") val pv: List<String> = emptyList(),
)

@Serializable
data class WeiqiEngineResponse(
    @SerialName("bestmove") val bestMove: String = "",
    @SerialName("visits") val visits: Int = 0,
    @SerialName("winrate") val winRate: Double? = null,
    @SerialName("score_lead") val scoreLead: Double? = null,
    @SerialName("ownership") val ownership: List<Double> = emptyList(),
    @SerialName("moves") val moves: List<WeiqiEngineMoveInfo> = emptyList(),
    @SerialName("time_ms") val timeMs: Long = 0,
)
