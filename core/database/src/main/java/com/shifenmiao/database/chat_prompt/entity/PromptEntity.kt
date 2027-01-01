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

package com.shifenmiao.database.chat_prompt.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.shifenmiao.model.Source

/**
 * PROMPT 类型条目的资源行。
 * 通过 [com.shifenmiao.database.item.entity.ItemPromptLink] 与 item 建立 1:1 关联。
 *
 * placeholder 字段语义：
 * - 非空 = 系统预置 key（用于 [isSystemPreset]）
 * - null  = 远端 / 本地用户 prompt
 */
@Entity(
    tableName = "item_prompt",
    indices = [
        Index(value = ["source", "document_id"], unique = true),
    ]
)
data class PromptEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    @ColumnInfo(name = "remote_id") val remoteId: Int? = null,
    /**
     * Strapi v5 文档级 cuid，远端 prompt 的同步去重主键；数字 [remoteId] 重发后会漂移，仅作遗留信息。
     * 系统预置 / 本地用户 prompt 没有该字段，保持 null。
     */
    @ColumnInfo(name = "document_id") val documentId: String? = null,
    @ColumnInfo(name = "source", defaultValue = "0") val source: Source = Source.REMOTE,
    val title: String = "",
    val description: String? = null,
    val prompt: String? = null,
    val placeholder: String? = null,
    val templates: String? = null,
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
) {
    companion object {
        /** 系统预置标识：AI 助手默认提示词 */
        const val SYSTEM_PROMPT_KEY_DEFAULT_PROMPT = "system_default_prompt"
        /** 系统预置标识：AI Agent生成器提示词 */
        const val SYSTEM_PROMPT_KEY_AGENT_CREATE = "system_agent_create"
        /** 系统预置标识：AI ChatPrompt生成器提示词 */
        const val SYSTEM_PROMPT_KEY_CHAT_PROMPT_CREATE = "system_prompt_create"
        /** 系统预置标识：八字命盘解析提示词 */
        const val SYSTEM_PROMPT_KEY_BAZI = "system_bazi"
        /** 系统预置标识：中国象棋走子提示词 */
        const val SYSTEM_PROMPT_KEY_XIANGQI_MOVE = "system_xiangqi_move"
        /** 系统预置标识：五子棋走子提示词 */
        const val SYSTEM_PROMPT_KEY_GOMOKU_MOVE = "system_gomoku_move"
        /** 系统预置标识：国际象棋走子提示词 */
        const val SYSTEM_PROMPT_KEY_CHESS_MOVE = "system_chess_move"
        /** 系统预置标识：易经卜卦解读提示词 */
        const val SYSTEM_PROMPT_KEY_ICHING_INTERPRETATION = "system_iching_interpretation"
        /** 系统预置标识：执行协议(历史命名,三工作模式时代遗留;单模式后语义=执行协议,key 不变以免旧行成孤儿) */
        const val SYSTEM_PROMPT_KEY_WORKING_MODE_AGENT = "system_working_mode_agent"
        /** 系统预置标识：AI 对聊/互动 prompt 模板集合 */
        const val SYSTEM_PROMPT_KEY_DUEL_TEMPLATES = "system_duel_templates"
        /** 系统预置标识：AI 记忆注入的用户档案引导语 */
        const val SYSTEM_PROMPT_KEY_MEMORY_GLOBAL_GUIDANCE = "system_memory_global_guidance"
        /** 系统预置标识：AI 记忆注入的近期日志引导语（含 memory_get 搜索提示） */
        const val SYSTEM_PROMPT_KEY_MEMORY_RECENT_GUIDANCE = "system_memory_recent_guidance"
        /** 系统预置标识：近期日志引导语的降级版（模型不支持工具调用时，不含 memory_get） */
        const val SYSTEM_PROMPT_KEY_MEMORY_RECENT_GUIDANCE_NO_TOOL = "system_memory_recent_guidance_no_tool"
        /** 系统预置标识：可用技能清单引导语 */
        const val SYSTEM_PROMPT_KEY_SKILLS_LIST_GUIDANCE = "system_skills_list_guidance"
        /** 系统预置标识：3D 星座星语解读提示词 */
        const val SYSTEM_PROMPT_KEY_CONSTELLATION_ORACLE = "system_constellation_oracle"
        /** 系统预置标识：3D 十二生肖文化解读提示词 */
        const val SYSTEM_PROMPT_KEY_CHINESE_ZODIAC_GUIDE = "system_chinese_zodiac_guide"
        /** 系统预置标识：日历分享卡心语提示词 */
        const val SYSTEM_PROMPT_KEY_CALENDAR_SHARE = "system_calendar_share"
        /** 系统预置标识：中国古诗词诗意赏析提示词 */
        const val SYSTEM_PROMPT_KEY_POEM_INSIGHT = "system_poem_insight"
        /** 系统预置标识：中国古诗词现代汉语译文提示词 */
        const val SYSTEM_PROMPT_KEY_POEM_TRANSLATION = "system_poem_translation"
    }

    fun isSystemPreset(): Boolean = source == Source.SYSTEM
}
