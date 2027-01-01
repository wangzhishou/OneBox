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

import androidx.annotation.StringRes
import com.shifenmiao.core.R as CoreR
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
    /** 旧版本的分类标签；新物语不再固定分类 */
    val moodTag: String,
    val content: String,
    val avatarId: String,
    val isFavorite: Boolean = false,
    val calendarKey: String = "",
)

/** 历史物语的分类标签；新内容由集中管理的提示词自由选择方向 */
enum class WhisperMood(
    @param:StringRes val labelRes: Int,
) {
    WARM(CoreR.string.ai_whisper_mood_warm),
    INSPIRE(CoreR.string.ai_whisper_mood_inspire),
    HUMOR(CoreR.string.ai_whisper_mood_humor),
    NIGHT(CoreR.string.ai_whisper_mood_night),
    DAILY_OBSERVE(CoreR.string.ai_whisper_mood_daily),
    ;

    companion object {
        /** 兼容枚举名和历史版本中文标签，便于多语言动态渲染 */
        fun fromStoredTag(tag: String): WhisperMood? = when (tag) {
            WARM.name, "温暖治愈" -> WARM
            INSPIRE.name, "灵感充电" -> INSPIRE
            HUMOR.name, "轻松幽默" -> HUMOR
            NIGHT.name, "深夜陪伴" -> NIGHT
            DAILY_OBSERVE.name, "生活小确幸" -> DAILY_OBSERVE
            else -> null
        }
    }
}
