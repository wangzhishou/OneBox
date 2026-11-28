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

package com.wanbaohe.aiassistant.model

import kotlinx.serialization.Serializable

/** AI 助手中心底部双 Tab */
enum class AIAssistantTab {
    WHISPER,
    SETTINGS,
}

/**
 * 一条 AI 每日物语历史记录。
 */
@Serializable
data class DailyWhisper(
    val id: String,
    /** yyyy-MM-dd，方便按天归档与去重 */
    val dateKey: String,
    val timestamp: Long,
    val moodTag: String,
    val content: String,
    val avatarId: String,
    val isFavorite: Boolean = false,
)

/** 物语风格预设：用于引导 AI 生成不同语气的“今天最想说的一句话” */
enum class WhisperMood(
    val label: String,
    val promptHint: String,
) {
    WARM(
        label = "温暖治愈",
        promptHint = "Write a warm, gentle, healing sentence like a thoughtful companion cheering the user on today.",
    ),
    INSPIRE(
        label = "灵感充电",
        promptHint = "Write a crisp, insightful, inspiring sentence that sparks curiosity and creative energy.",
    ),
    HUMOR(
        label = "轻松幽默",
        promptHint = "Write a light-hearted, witty, playful sentence that brings a quick smile without being cheesy.",
    ),
    NIGHT(
        label = "深夜陪伴",
        promptHint = "Write a calm, comforting late-night sentence reminding the user to unwind and rest gently.",
    ),
    DAILY_OBSERVE(
        label = "生活小确幸",
        promptHint = "Write a poetic, grounded observation about everyday beauty, seasons, or small moments in life.",
    ),
}
