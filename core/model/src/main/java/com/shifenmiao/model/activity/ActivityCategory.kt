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

package com.shifenmiao.model.activity

/**
 * 活动日志分类 — 用户在 App 中所有「写操作」的类型枚举。
 *
 * 每种类型可携带不同的 payload（JSON），在 [ActivityLogEntry.payload] 中序列化。
 * 新增类型只需在这里加一条枚举，再在对应 feature 模块通过 Recorder 写入即可。
 */
enum class ActivityCategory {
    /** AI 对话（单聊、Prompt） */
    AI_CHAT,

    /** AI 对战 / 双人对话 */
    AI_DUEL,

    /** AI 智能体 */
    AI_AGENT,

    /** 文本翻译 */
    TRANSLATION,

    /** 图片编辑 / 保存 */
    IMAGE_EDIT,

    /** 文件格式转换（PDF、文档等） */
    FILE_CONVERT,

    /** 压缩包制作 / 解压 */
    ARCHIVE,

    /** 笔记编辑 */
    NOTE_EDIT,

    PROMPT_EDIT,

    /** HTML 文章编辑 */
    HTML_EDIT,

    /** 音频处理 */
    AUDIO_EDIT,

    /** 博客 / 文章发布 */
    BLOG_POST,

    /** OCR 文档识别 */
    OCR_DOCUMENT,

    /** 记账（新增/编辑/删除/导入/恢复账目） */
    BOOKKEEPING,

    /** 记录中心（新增/编辑/删除健康记录） */
    RECORD_CENTER,

    /** 待办清单（新增/编辑/删除/完成/收藏分类和任务） */
    TODO,

    /** 象棋对局（创建/删除/认输/重命名） */
    XIANGQI,
    WEIQI,

    /** 提词器文稿（创建/更新/删除） */
    TELEPROMPTER,

    /** 习惯打卡（创建习惯/打卡） */
    HABIT,

    /** 中国古诗词（浏览/收藏/解读等操作） */
    POEM,

    /** 家庭物品（新增/编辑/删除/移动物品，新增/重命名/删除位置） */
    HOUSEHOLD,

    /** 经期记录（新增/编辑/删除） */
    PERIOD,

    /** 调色板（新建/重命名/增删颜色/更新/删除） */
    COLOR_PALETTE,

    /** 祈福墙（心愿保存、祈福海报分享） */
    BLESSING_WALL,

    /** 易经六爻（起卦、AI 解读） */
    ICHING,

    /** 视频轻处理（压缩、裁剪、旋转、提取音频） */
    VIDEO_TOOLS,

    /** 密码本与 2FA 验证码（仅记操作与条目标题/数量，严禁记录明文密码或密钥） */
    PASSWORD_VAULT,

    /** 应用管理（提取安装包 APK/APKS、提取图标等导出操作） */
    APP_MANAGER,

    /** 其他 / 通用 */
    OTHER;

    companion object {
        fun fromName(name: String): ActivityCategory {
            return entries.find { it.name == name } ?: OTHER
        }
    }
}
