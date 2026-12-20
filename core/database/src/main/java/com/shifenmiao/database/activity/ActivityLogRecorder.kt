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

package com.shifenmiao.database.activity

import android.content.Context
import com.shifenmiao.database.R
import com.shifenmiao.database.activity.repository.ActivityLogRepository
import com.shifenmiao.database.item.entity.ItemEntity
import com.shifenmiao.interfaces.logging.ImageSaveLogger
import com.shifenmiao.model.ListItemType
import com.shifenmiao.model.activity.ActivityCategory
import com.shifenmiao.model.activity.ActivityLogEntry
import com.t8rin.imagetoolbox.core.data.utils.SafUriUtils
import dagger.hilt.android.qualifiers.ApplicationContext
import org.json.JSONObject
import java.util.Date
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 活动日志记录器 — 所有 feature 模块唯一的写入门面。
 *
 * 通过语义化的方法（[recordAiChat]、[recordImageSave] 等）构造正确的
 * [ActivityLogEntry] 并委托给 [ActivityLogRepository]。
 *
 * 新增一种活动类型只需：
 * 1. 在 [ActivityCategory] 加枚举值
 * 2. 在本类加一个 record* 方法
 * 3. 在对应 feature 的 Component 里调用它
 */
@Singleton
class ActivityLogRecorder @Inject constructor(
    private val repository: ActivityLogRepository,
    @ApplicationContext private val context: Context
) : ImageSaveLogger {

    // ── AI 对话 ──────────────────────────────────────

    /**
     * 记录 AI 单聊 / Prompt 对话。
     *
     * @param conversationId   对话 ID（用作 dedupKey，同一对话只保留最新摘要）
     * @param title            对话标题
     * @param description      最后一条消息摘要
     * @param screenRoute      跳转的 Screen.id
     * @param questionId       用户消息 ID
     * @param answerId         AI 消息 ID
     * @param completionId     AI completion ID
     */
    suspend fun recordAiChat(
        conversationId: String,
        appTitle: String,
        title: String,
        description: String,
        screenRoute: String = "",
        questionId: String = "",
        answerId: String = "",
        completionId: String = "",
        entryType: String = "",
        entryRefId: String = "",
        timestamp: Date = Date()
    ) {
        val payload = JSONObject().apply {
            put("conversationId", conversationId)
            put("questionId", questionId)
            put("answerId", answerId)
            put("completionId", completionId)
            put("entryType", entryType)
            put("entryRefId", entryRefId)
        }.toString()

        repository.record(
            ActivityLogEntry(
                category = ActivityCategory.AI_CHAT,
                appTitle = appTitle,
                title = title,
                description = description,
                screenRoute = screenRoute,
                payload = payload,
                dedupKey = "ai_chat_$conversationId",
                createdAt = timestamp
            )
        )
    }

    // ── AI 对战 ──────────────────────────────────────

    suspend fun recordAiDuel(
        conversationId: String,
        title: String,
        appTitle: String,
        description: String,
        screenRoute: String = "",
        questionId: String = "",
        answerId: String = "",
        completionId: String = "",
        timestamp: Date = Date()
    ) {
        val payload = JSONObject().apply {
            put("conversationId", conversationId)
            put("questionId", questionId)
            put("answerId", answerId)
            put("completionId", completionId)
            put("entryType", "DUEL")
        }.toString()

        repository.record(
            ActivityLogEntry(
                category = ActivityCategory.AI_DUEL,
                title = title,
                appTitle = appTitle,
                description = description,
                screenRoute = screenRoute,
                payload = payload,
                dedupKey = "ai_duel_$conversationId",
                createdAt = timestamp
            )
        )
    }

    // ── AI 智能体 ────────────────────────────────────
    suspend fun recordAiAgent(
        conversationId: String,
        agentId: String,
        title: String,
        appTitle: String,
        description: String,
        screenRoute: String = "",
        timestamp: Date = Date()
    ) {
        val payload = JSONObject().apply {
            put("conversationId", conversationId)
            put("agentId", agentId)
            put("entryType", "AGENT")
            put("entryRefId", agentId)
        }.toString()

        repository.record(
            ActivityLogEntry(
                category = ActivityCategory.AI_AGENT,
                title = title,
                appTitle = appTitle,
                description = description,
                screenRoute = screenRoute,
                payload = payload,
                dedupKey = "ai_agent_$conversationId",
                createdAt = timestamp
            )
        )
    }

    // ── 文本翻译 ─────────────────────────────────────

    suspend fun recordTranslation(
        recordId: String,
        sourceText: String,
        translatedText: String,
        sourceLanguage: String,
        targetLanguage: String,
        modelName: String,
        appTitle: String,
        timestamp: Date = Date(),
    ) {
        val payload = JSONObject().apply {
            put("recordId", recordId)
            put("sourceLanguage", sourceLanguage)
            put("targetLanguage", targetLanguage)
            put("modelName", modelName)
        }.toString()
        repository.record(
            ActivityLogEntry(
                category = ActivityCategory.TRANSLATION,
                appTitle = appTitle,
                title = sourceText.take(120),
                description = translatedText.take(240),
                screenRoute = "1125",
                payload = payload,
                dedupKey = "translation_$recordId",
                createdAt = timestamp,
            )
        )
    }

    // ── 图片编辑 / 保存 ─────────────────────────────
    /**
     * 图片操作每次保存都是独立记录（dedupKey = 时间戳），不做去重。
     */
    override suspend fun recordImageSave(
        screenId: String,
        screenName: String,
        description: String,
        fileUri: String,
        fileName: String,
        savePath: String
    ) {
        val timestamp = Date()
        val logFileUri = fileUri.toLogUri()
        val logSavePath = savePath.toLogUri()
        val payload = JSONObject().apply {
            put("fileUri", logFileUri)
            put("fileName", fileName)
            put("savePath", logSavePath)
        }.toString()

        repository.record(
            ActivityLogEntry(
                category = ActivityCategory.IMAGE_EDIT,
                title = screenName,
                appTitle = screenName,
                description = description,
                screenRoute = screenId,
                payload = payload,
                thumbnailUri = logFileUri.ifEmpty { null },
                dedupKey = "image_${timestamp.time}",
                createdAt = timestamp
            )
        )
    }

    // ── 压缩包制作 / 解压 ────────────────────────────

    /**
     * 制作压缩包成功。压缩包保存到 SAF 后授权可能过期，操作记录里仍保留原 URI，
     * 点开打不开时由页面自行提示，不影响记录本身。
     */
    suspend fun recordArchiveCreated(
        archiveName: String,
        fileCount: Int,
        archiveUri: String,
        timestamp: Date = Date()
    ) {
        val displayName = archiveName.ifBlank {
            context.getString(R.string.activity_log_archive_unnamed)
        }
        val count = fileCount.coerceAtLeast(0)
        repository.record(
            ActivityLogEntry(
                category = ActivityCategory.ARCHIVE,
                appTitle = context.getString(R.string.activity_log_archive_app_title),
                title = context.getString(R.string.activity_log_archive_created_title),
                description = context.resources.getQuantityString(
                    R.plurals.activity_log_archive_created_description,
                    count,
                    displayName,
                    count
                ),
                payload = archivePayload(
                    actionType = ARCHIVE_ACTION_CREATE,
                    archiveName = displayName,
                    archiveUri = archiveUri,
                    destinationUri = archiveUri,
                    fileCount = count
                ),
                dedupKey = "archive_create_${timestamp.time}",
                createdAt = timestamp
            )
        )
    }

    /**
     * 整包解压成功，[folderUri] 是新建出来的目标文件夹（document URI），供点击回跳。
     */
    suspend fun recordArchiveExtracted(
        archiveName: String,
        fileCount: Int,
        folderName: String,
        archiveUri: String,
        folderUri: String,
        timestamp: Date = Date()
    ) {
        val count = fileCount.coerceAtLeast(0)
        repository.record(
            ActivityLogEntry(
                category = ActivityCategory.ARCHIVE,
                appTitle = context.getString(R.string.activity_log_archive_app_title),
                title = context.getString(R.string.activity_log_archive_extracted_title),
                description = context.resources.getQuantityString(
                    R.plurals.activity_log_archive_extracted_description,
                    count,
                    count,
                    archiveFolderLabel(folderName)
                ),
                payload = archivePayload(
                    actionType = ARCHIVE_ACTION_EXTRACT,
                    archiveName = archiveName,
                    archiveUri = archiveUri,
                    destinationUri = folderUri,
                    fileCount = count
                ),
                dedupKey = "archive_extract_${timestamp.time}",
                createdAt = timestamp
            )
        )
    }

    /**
     * 单个条目解压成功，[fileUri] 是写出的目标文件，点击回跳到它所在的目录。
     */
    suspend fun recordArchiveEntryExtracted(
        fileName: String,
        folderName: String,
        archiveUri: String,
        fileUri: String,
        timestamp: Date = Date()
    ) {
        val displayName = fileName.ifBlank {
            context.getString(R.string.activity_log_archive_unnamed)
        }
        repository.record(
            ActivityLogEntry(
                category = ActivityCategory.ARCHIVE,
                appTitle = context.getString(R.string.activity_log_archive_app_title),
                title = context.getString(R.string.activity_log_archive_entry_extracted_title),
                description = context.getString(
                    R.string.activity_log_archive_entry_extracted_description,
                    displayName,
                    archiveFolderLabel(folderName)
                ),
                payload = archivePayload(
                    actionType = ARCHIVE_ACTION_EXTRACT_FILE,
                    archiveName = context.getString(R.string.activity_log_archive_unnamed),
                    archiveUri = archiveUri,
                    destinationUri = fileUri,
                    fileName = displayName,
                    fileCount = 1
                ),
                dedupKey = "archive_extract_file_${timestamp.time}",
                createdAt = timestamp
            )
        )
    }

    private fun archiveFolderLabel(folderName: String): String =
        folderName.ifBlank { context.getString(R.string.activity_log_archive_unknown_folder) }

    private fun archivePayload(
        actionType: String,
        archiveName: String,
        archiveUri: String,
        destinationUri: String = "",
        fileName: String = "",
        fileCount: Int = 0
    ): String = JSONObject().apply {
        put("actionType", actionType)
        put("archiveName", archiveName)
        // 保留原始 content URI：操作记录跳转走 FileBrowser/ZipBrowser，能直接吃 SAF URI；
        // 转成 file:// 会丢掉「解压出的那个子文件夹」，只剩父目录。
        put("archiveUri", archiveUri)
        put("destinationUri", destinationUri)
        put("fileName", fileName)
        put("fileCount", fileCount)
    }.toString()

    // ── 笔记 ────────────────────────────────────────

    suspend fun recordNote(
        itemId: Int,
        title: String,
        appTitle: String,
        description: String,
        screenRoute: String,
        timestamp: Date = Date()
    ) {
        val payload = JSONObject().apply {
            put("itemId", itemId)
        }.toString()

        repository.record(
            ActivityLogEntry(
                category = ActivityCategory.NOTE_EDIT,
                title = title,
                appTitle = appTitle,
                description = description,
                screenRoute = screenRoute,
                payload = payload,
                dedupKey = "note_$itemId",
                createdAt = timestamp
            )
        )
    }

// ── HTML 文章 ────────────────────────────────────────

    suspend fun recordPrompt(itemId: Int, title: String, appTitle: String, screenRoute: String) {
        if (itemId <= 0) return
        try {
            repository.record(
                ActivityLogEntry(
                    category = ActivityCategory.PROMPT_EDIT,
                    title = title,
                    appTitle = appTitle,
                    description = appTitle,
                    screenRoute = screenRoute,
                    payload = JSONObject().put("itemId", itemId).toString(),
                    dedupKey = "prompt_$itemId",
                    createdAt = Date(),
                )
            )
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            android.util.Log.w("ActivityLogRecorder", "Could not record prompt save", error)
        }
    }

    suspend fun recordHtml(
        itemId: Int,
        title: String,
        appTitle: String,
        description: String,
        screenRoute: String,
        timestamp: Date = Date()
    ) {
        val payload = JSONObject().apply {
            put("itemId", itemId)
        }.toString()

        repository.record(
            ActivityLogEntry(
                category = ActivityCategory.HTML_EDIT,
                title = title,
                appTitle = appTitle,
                description = description,
                screenRoute = screenRoute,
                payload = payload,
                dedupKey = "html_$itemId",
                createdAt = timestamp
            )
        )
    }

    // ── 记账 ────────────────────────────────────────

    /**
     * 记录一次账目变更。每次写入都是独立日志（审计场景不去重）。
     *
     * @param entityId      关联实体 ID（recordId / categoryId / "*" 表示批量）
     * @param entityType    "BookkeepingRecord" / "BookkeepingCategory" / "BookkeepingBackup"
     * @param actorType     USER / AGENT / SYSTEM
     * @param actionType    CREATE / UPDATE / DELETE / IMPORT / RESTORE
     * @param source        触发源（UI 路径 / AgentTool 名）
     * @param title         标题（如 "新增支出 ¥12.50"）
     * @param description   详细描述
     * @param snapshot      实体 JSON 快照（可选）
     */
    suspend fun recordBookkeeping(
        entityId: String,
        entityType: String,
        actorType: String,
        actionType: String,
        source: String,
        title: String,
        description: String,
        snapshot: String? = null,
        timestamp: Date = Date()
    ) {
        val payload = JSONObject().apply {
            put("entityId", entityId)
            put("entityType", entityType)
            put("actorType", actorType)
            put("actionType", actionType)
            put("source", source)
            if (snapshot != null) put("snapshot", snapshot)
        }.toString()

        repository.record(
            ActivityLogEntry(
                category = ActivityCategory.BOOKKEEPING,
                title = title,
                appTitle = context.getString(R.string.activity_log_bookkeeping_app_title),
                description = description,
                screenRoute = "",
                payload = payload,
                // 每次都唯一,避免同一 entityId 的旧日志被覆盖
                dedupKey = "bookkeeping_${timestamp.time}_${java.util.UUID.randomUUID()}",
                createdAt = timestamp
            )
        )
    }

    // ── 中国古诗词 ──────────────────────────────────

    /**
     * 记录一次古诗词操作。每次写入都是独立日志（审计场景不去重）。
     *
     * @param entityId      关联实体 ID（诗词 id / "*" 表示批量）
     * @param entityType    "Poem"
     * @param actorType     USER / AGENT / SYSTEM
     * @param actionType    CREATE / UPDATE / DELETE / FAVORITE / UNFAVORITE
     * @param source        触发源（UI 路径 / AgentTool 名）
     * @param title         标题（如 "收藏《静夜思》"）
     * @param description   详细描述
     * @param snapshot      实体 JSON 快照（可选）
     * @param screenRoute   跳转的 Screen.id
     */
    suspend fun recordPoem(
        entityId: String,
        entityType: String = "Poem",
        actorType: String,
        actionType: String,
        source: String,
        title: String,
        description: String? = null,
        snapshot: String? = null,
        screenRoute: String? = null,
        timestamp: Date = Date()
    ) {
        val payload = JSONObject().apply {
            put("entityId", entityId)
            put("entityType", entityType)
            put("actorType", actorType)
            put("actionType", actionType)
            put("source", source)
            if (snapshot != null) put("snapshot", snapshot)
        }.toString()

        repository.record(
            ActivityLogEntry(
                category = ActivityCategory.POEM,
                title = title,
                appTitle = context.getString(R.string.activity_log_poem_app_title),
                description = description ?: title,
                screenRoute = screenRoute ?: "",
                payload = payload,
                // 每次都唯一,避免同一 entityId 的旧日志被覆盖
                dedupKey = "poem_${timestamp.time}_${java.util.UUID.randomUUID()}",
                createdAt = timestamp
            )
        )
    }

    // ── 待办清单 ────────────────────────────────────

    /**
     * 记录待办清单变更。每次写入都是独立日志（覆盖式，同一实体保留最新状态）。
     *
     * @param entityId      关联实体 ID（categoryId / taskId）
     * @param entityType    "CATEGORY" / "TASK"
     * @param actionType    "CREATE" / "UPDATE" / "DELETE" / "TOGGLE_COMPLETE" / "TOGGLE_STAR" / "REORDER"
     * @param source        触发源（UI 路径 / AgentTool 名）
     * @param title         标题（如 "新增分类: 工作"）
     * @param description   详细描述
     */
    suspend fun recordMarkTodo(
        entityId: String,
        entityType: String,
        actionType: String,
        source: String,
        title: String,
        description: String,
        screenRoute: String = "marktodo",
        timestamp: Date = Date()
    ) {
        val payload = JSONObject().apply {
            put("entityId", entityId)
            put("entityType", entityType)
            put("actionType", actionType)
            put("source", source)
        }.toString()

        repository.record(
            ActivityLogEntry(
                category = ActivityCategory.TODO,
                title = title,
                appTitle = context.getString(R.string.activity_log_todo_app_title),
                description = description,
                screenRoute = screenRoute,
                payload = payload,
                dedupKey = "todo_${entityType.lowercase()}_$entityId",
                createdAt = timestamp
            )
        )
    }

    // ── 象棋对局 ────────────────────────────────────

    /**
     * 记录象棋对局操作。
     *
     * @param gameId        对局 ID
     * @param actionType    "CREATE" / "DELETE" / "RESIGN" / "RENAME"
     * @param title         标题（如 "新建人机对局"）
     * @param description   详细描述
     * @param screenRoute   跳转 Screen.id
     */
    suspend fun recordXiangqi(
        gameId: String,
        actionType: String,
        title: String,
        description: String,
        screenRoute: String = "",
        timestamp: Date = Date()
    ) {
        val payload = JSONObject().apply {
            put("gameId", gameId)
            put("actionType", actionType)
        }.toString()

        repository.record(
            ActivityLogEntry(
                category = ActivityCategory.XIANGQI,
                title = title,
                appTitle = context.getString(R.string.activity_log_xiangqi_app_title),
                description = description,
                screenRoute = screenRoute,
                payload = payload,
                dedupKey = "xiangqi_${actionType.lowercase()}_$gameId",
                createdAt = timestamp
            )
        )
    }

    // ── 提词器文稿 ──────────────────────────────────

    /**
     * 记录提词器文稿变更。
     *
     * @param scriptId      文稿 ID
     * @param actionType    "CREATE" / "UPDATE" / "DELETE"
     * @param source        触发源（UI 路径 / AgentTool 名）
     * @param title         标题（如 "新建提词文稿: xxx"）
     * @param description   详细描述
     * @param screenRoute   跳转 Screen.id
     */
    suspend fun recordTeleprompter(
        scriptId: String,
        actionType: String,
        source: String,
        title: String,
        description: String,
        screenRoute: String = "",
        timestamp: Date = Date()
    ) {
        val payload = JSONObject().apply {
            put("scriptId", scriptId)
            put("actionType", actionType)
            put("source", source)
        }.toString()

        repository.record(
            ActivityLogEntry(
                category = ActivityCategory.TELEPROMPTER,
                title = title,
                appTitle = context.getString(R.string.activity_log_teleprompter_app_title),
                description = description,
                screenRoute = screenRoute,
                payload = payload,
                dedupKey = "teleprompter_${actionType.lowercase()}_$scriptId",
                createdAt = timestamp
            )
        )
    }

    // ── 习惯打卡 ────────────────────────────────────

    /**
     * 记录一次习惯创建。同一习惯只保留最新一条(按 habitId 去重)。
     *
     * 历史卡片正文渲染的是 description,主文案放在 description(title 保留同内容)。
     *
     * @param habitId     习惯 ID
     * @param habitName   习惯名称
     * @param actor       USER / AGENT / SYSTEM
     * @param screenRoute 跳转目标 Screen.id 字符串(core/database 不依赖 core/ui,由调用方传)
     */
    suspend fun recordHabitCreated(
        habitId: String,
        habitName: String,
        actor: String,
        screenRoute: String = "",
        timestamp: Date = Date()
    ) {
        val payload = JSONObject().apply {
            put("habitId", habitId)
            put("habitName", habitName)
            put("actionType", "CREATE")
            put("actor", actor)
        }.toString()

        repository.record(
            ActivityLogEntry(
                category = ActivityCategory.HABIT,
                title = context.getString(R.string.activity_log_habit_created, habitName),
                appTitle = context.getString(R.string.activity_log_habit_app_title),
                description = context.getString(R.string.activity_log_habit_created, habitName),
                screenRoute = screenRoute,
                payload = payload,
                dedupKey = "habit_created_$habitId",
                createdAt = timestamp
            )
        )
    }

    /**
     * 记录一次习惯打卡。同一习惯同一天只保留最新一条。
     *
     * 历史卡片正文渲染的是 description,主文案放在 description(title 保留同内容)。
     *
     * @param habitId     习惯 ID
     * @param habitName   习惯名称
     * @param epochDay    打卡日期(LocalDate.toEpochDay())
     * @param actor       USER / AGENT / SYSTEM
     * @param screenRoute 跳转目标 Screen.id 字符串(core/database 不依赖 core/ui,由调用方传)
     */
    suspend fun recordHabitCheckIn(
        habitId: String,
        habitName: String,
        epochDay: Long,
        actor: String,
        screenRoute: String = "",
        timestamp: Date = Date()
    ) {
        val payload = JSONObject().apply {
            put("habitId", habitId)
            put("habitName", habitName)
            put("epochDay", epochDay)
            put("actionType", "CHECK_IN")
            put("actor", actor)
        }.toString()

        repository.record(
            ActivityLogEntry(
                category = ActivityCategory.HABIT,
                title = context.getString(R.string.activity_log_habit_check_in, habitName),
                appTitle = context.getString(R.string.activity_log_habit_app_title),
                description = context.getString(R.string.activity_log_habit_check_in, habitName),
                screenRoute = screenRoute,
                payload = payload,
                dedupKey = "habit_checkin_${habitId}_$epochDay",
                createdAt = timestamp
            )
        )
    }

    // ── 家庭物品 ────────────────────────────────────

    /**
     * 记录一次家庭物品/位置变更。每次写入都是独立日志（审计场景不去重）。
     *
     * @param entityId      关联实体 ID（itemId / locationId）
     * @param entityType    "HouseholdItem" / "HouseholdLocation"
     * @param actorType     USER / AGENT / SYSTEM
     * @param actionType    CREATE / UPDATE / DELETE / MOVE
     * @param source        触发源（UI 路径 / AgentTool 名）
     * @param title         标题（如 "新增物品: 感冒药"）
     * @param description   详细描述（通常为位置路径）
     * @param appTitle      来源功能名（由调用方提供本地化文案）
     * @param snapshot      实体 JSON 快照（可选）
     */
    suspend fun recordHousehold(
        entityId: String,
        entityType: String,
        actorType: String,
        actionType: String,
        source: String,
        title: String,
        description: String,
        appTitle: String,
        snapshot: String? = null,
        timestamp: Date = Date()
    ) {
        val payload = JSONObject().apply {
            put("entityId", entityId)
            put("entityType", entityType)
            put("actorType", actorType)
            put("actionType", actionType)
            put("source", source)
            if (snapshot != null) put("snapshot", snapshot)
        }.toString()

        repository.record(
            ActivityLogEntry(
                category = ActivityCategory.HOUSEHOLD,
                title = title,
                appTitle = appTitle,
                description = description.ifEmpty { title },
                screenRoute = "",
                payload = payload,
                // 每次都唯一,避免同一 entityId 的旧日志被覆盖
                dedupKey = "household_${timestamp.time}_${java.util.UUID.randomUUID()}",
                createdAt = timestamp
            )
        )
    }

    /**
     * 经期记录审计日志。
     *
     * @param entityId      记录 ID
     * @param entityType    "PeriodRecord"
     * @param actorType     USER / AGENT / SYSTEM
     * @param actionType    CREATE / UPDATE / DELETE
     * @param source        触发源（UI 路径 / AgentTool 名）
     * @param title         标题
     * @param description   详细描述（日期摘要等）
     * @param appTitle      来源功能名（由调用方提供本地化文案）
     * @param snapshot      实体 JSON 快照（可选）
     */
    suspend fun recordPeriod(
        entityId: String,
        entityType: String,
        actorType: String,
        actionType: String,
        source: String,
        title: String,
        description: String,
        appTitle: String,
        snapshot: String? = null,
        timestamp: Date = Date()
    ) {
        val payload = JSONObject().apply {
            put("entityId", entityId)
            put("entityType", entityType)
            put("actorType", actorType)
            put("actionType", actionType)
            put("source", source)
            if (snapshot != null) put("snapshot", snapshot)
        }.toString()

        repository.record(
            ActivityLogEntry(
                category = ActivityCategory.PERIOD,
                title = title,
                appTitle = appTitle,
                description = description.ifEmpty { title },
                screenRoute = "",
                payload = payload,
                dedupKey = "period_${timestamp.time}_${java.util.UUID.randomUUID()}",
                createdAt = timestamp
            )
        )
    }

    // ── 调色板 ──────────────────────────────────────

    /**
     * 记录调色板写操作（新建/重命名/更新颜色/删除）。
     *
     * 创建与删除每次独立留痕，其余编辑操作按 [paletteId] 去重避免高频刷屏。
     */
    suspend fun recordColorPalette(
        paletteId: String,
        paletteName: String,
        actorType: String,
        actionType: String,
        source: String,
        title: String,
        description: String,
        appTitle: String,
        screenRoute: String = "30",
        timestamp: Date = Date()
    ) {
        val payload = JSONObject().apply {
            put("paletteId", paletteId)
            put("paletteName", paletteName)
            put("actorType", actorType)
            put("actionType", actionType)
            put("source", source)
        }.toString()

        val dedupKey = when (actionType.uppercase(java.util.Locale.ROOT)) {
            "CREATE", "DELETE" -> "color_palette_${actionType.lowercase(java.util.Locale.ROOT)}_${timestamp.time}_${java.util.UUID.randomUUID()}"
            else -> "color_palette_edit_$paletteId"
        }

        repository.record(
            ActivityLogEntry(
                category = ActivityCategory.COLOR_PALETTE,
                title = title,
                appTitle = appTitle,
                description = description.ifEmpty { title },
                screenRoute = screenRoute,
                payload = payload,
                dedupKey = dedupKey,
                createdAt = timestamp
            )
        )
    }

    // ── 祈福墙 ──────────────────────────────────────

    /**
     * 记录祈福墙核心写操作（心愿保存、祈福海报分享）。
     *
     * 高频祈福点击不在此记录；心愿保存按日期+主题去重，海报分享每次独立留痕。
     */
    suspend fun recordBlessingWall(
        typeKey: String,
        date: String,
        actorType: String,
        actionType: String,
        title: String,
        description: String,
        appTitle: String,
        screenRoute: String = "1089",
        timestamp: Date = Date(),
    ) {
        val payload = JSONObject().apply {
            put("typeKey", typeKey)
            put("date", date)
            put("actorType", actorType)
            put("actionType", actionType)
        }.toString()

        val normalizedAction = actionType.uppercase(java.util.Locale.ROOT)
        val dedupKey = when (normalizedAction) {
            "SHARE_POSTER" -> "blessing_share_${typeKey}_${timestamp.time}"
            else -> "blessing_${normalizedAction.lowercase(java.util.Locale.ROOT)}_${date}_$typeKey"
        }

        try {
            repository.record(
                ActivityLogEntry(
                    category = ActivityCategory.BLESSING_WALL,
                    title = title,
                    appTitle = appTitle,
                    description = description.ifEmpty { title },
                    screenRoute = screenRoute,
                    payload = payload,
                    dedupKey = dedupKey,
                    createdAt = timestamp,
                )
            )
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            android.util.Log.w("ActivityLogRecorder", "Could not record blessing wall log", error)
        }
    }

    // ── 易经六爻 ──────────────────────────────────────

    /**
     * 记录易经六爻核心写操作（成卦落库、AI 解读完成）。
     * 同一条起卦记录按 [recordId] 去重，生成解读后自动更新摘要不刷屏。
     */
    suspend fun recordIChing(
        recordId: String,
        primaryNumber: Int,
        actionType: String,
        title: String,
        description: String,
        appTitle: String,
        actorType: String = "USER",
        screenRoute: String = "1098",
        timestamp: Date = Date(),
    ) {
        val payload = JSONObject().apply {
            put("recordId", recordId)
            put("primaryNumber", primaryNumber)
            put("actorType", actorType)
            put("actionType", actionType)
        }.toString()

        try {
            repository.record(
                ActivityLogEntry(
                    category = ActivityCategory.ICHING,
                    title = title,
                    appTitle = appTitle,
                    description = description.ifEmpty { title },
                    screenRoute = screenRoute,
                    payload = payload,
                    dedupKey = "iching_$recordId",
                    createdAt = timestamp,
                )
            )
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            android.util.Log.w("ActivityLogRecorder", "Could not record iching log", error)
        }
    }

    // ── 视频轻处理 ───────────────────────────────────

    /**
     * 记录视频轻处理导出产物（压缩、裁剪、旋转、提取音频）。
     * 每次导出独立留痕，点击日志可直接通过播放器打开成品。
     */
    suspend fun recordVideoTools(
        actionType: String,
        outputUri: String,
        fileName: String,
        isAudio: Boolean,
        title: String,
        description: String,
        appTitle: String,
        actorType: String = "USER",
        screenRoute: String = "1131",
        timestamp: Date = Date(),
    ) {
        val payload = JSONObject().apply {
            put("actionType", actionType)
            put("outputUri", outputUri)
            put("fileName", fileName)
            put("isAudio", isAudio)
            put("actorType", actorType)
        }.toString()

        try {
            repository.record(
                ActivityLogEntry(
                    category = ActivityCategory.VIDEO_TOOLS,
                    title = title,
                    appTitle = appTitle,
                    description = description.ifEmpty { title },
                    screenRoute = screenRoute,
                    payload = payload,
                    thumbnailUri = if (isAudio) null else outputUri.ifBlank { null },
                    dedupKey = "video_tools_${timestamp.time}_${java.util.UUID.randomUUID()}",
                    createdAt = timestamp,
                )
            )
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            android.util.Log.w("ActivityLogRecorder", "Could not record video tools log", error)
        }
    }

    // ── 通用记录 ────────────────────────────────────
    /**
     * 通用记录方法 — 当上面没有覆盖到的类型时使用。
     */
    suspend fun record(
        category: ActivityCategory,
        title: String,
        appTitle: String,
        description: String,
        screenRoute: String = "",
        payload: String = "",
        dedupKey: String = "${category.name}_${System.currentTimeMillis()}",
        thumbnailUri: String? = null,
        timestamp: Date = Date()
    ) {
        repository.record(
            ActivityLogEntry(
                category = category,
                title = title,
                appTitle = appTitle,
                description = description,
                screenRoute = screenRoute,
                payload = payload,
                thumbnailUri = thumbnailUri,
                dedupKey = dedupKey,
                createdAt = timestamp
            )
        )
    }

    // ── 密码保险箱 / 2FA ────────────────────────────

    /**
     * 记录密码保险箱 / 2FA 的安全审计日志。
     * 严禁写入任何明文密码、2FA Secret、动态验证码或私密字段内容。
     */
    suspend fun recordPasswordVault(
        entryId: String,
        actionType: String,
        title: String,
        description: String,
        appTitle: String,
        tab: String = "all",
        timestamp: Date = Date(),
    ) {
        val payload = JSONObject().apply {
            put("entryId", entryId)
            put("actionType", actionType)
            put("tab", tab)
        }.toString()

        repository.record(
            ActivityLogEntry(
                category = ActivityCategory.PASSWORD_VAULT,
                title = title,
                appTitle = appTitle,
                description = description.ifBlank { title },
                screenRoute = "",
                payload = payload,
                dedupKey = "password_vault_${timestamp.time}_${java.util.UUID.randomUUID()}",
                createdAt = timestamp,
            )
        )
    }

    /**
     * 记录应用管理导出操作（提取 APK / APKS / 图标 PNG）。
     */
    suspend fun recordAppExport(
        packageName: String,
        actionType: String,
        title: String,
        description: String,
        appTitle: String,
        timestamp: Date = Date(),
    ) {
        val payload = JSONObject().apply {
            put("packageName", packageName)
            put("actionType", actionType)
        }.toString()

        repository.record(
            ActivityLogEntry(
                category = ActivityCategory.APP_MANAGER,
                title = title,
                appTitle = appTitle,
                description = description.ifBlank { title },
                screenRoute = "",
                payload = payload,
                dedupKey = "app_manager_${actionType}_${packageName}_${timestamp.time}",
                createdAt = timestamp,
            )
        )
    }

    // ── 按 conversationId 删除（AI 场景） ────────────

    suspend fun deleteAiChatLog(conversationId: String) {
        repository.deleteByDedupKey("ai_chat_$conversationId")
    }

    suspend fun deleteAiDuelLog(conversationId: String) {
        repository.deleteByDedupKey("ai_duel_$conversationId")
    }

    suspend fun deleteAiAgentLog(conversationId: String) {
        repository.deleteByDedupKey("ai_agent_$conversationId")
    }

    suspend fun deleteNoteLog(itemId: Int): Int {
        return repository.deleteByDedupKey("note_$itemId")
    }

    suspend fun deleteHtmlLog(itemId: Int): Int {
        return repository.deleteByDedupKey("html_$itemId")
    }

    suspend fun deleteAiAgentLogsByAgentId(agentId: Int): Int {
        val agentIdValue = agentId.toString()
        return repository.deleteByCategoryAndAnyPayloadContains(
            category = ActivityCategory.AI_AGENT,
            primaryPayloadFragment = "\"agentId\":\"$agentIdValue\"",
            secondaryPayloadFragment = "\"entryRefId\":\"$agentIdValue\"",
        )
    }

    suspend fun deleteRelatedLogsForItem(item: ItemEntity) {
        val type = ListItemType.fromId(item.listType)
        when (type) {
            ListItemType.NOTE -> deleteNoteLog(item.id)
            ListItemType.PROMPT -> repository.deleteByDedupKey("prompt_${item.id}")
            ListItemType.HTML -> deleteHtmlLog(item.id)
            ListItemType.AGENT -> item.id.takeIf { it > 0 }?.let { deleteAiAgentLogsByAgentId(it) }
            else -> Unit
        }
    }

    // ── 日志 URI 持久化 ───────────────────────────────

    /**
     * 将可能过期的 content:// URI 转为 file:// URI 字符串。
     * 转换失败时回退到原始字符串，避免丢失信息。
     */
    private fun String?.toLogUri(): String {
        if (this.isNullOrBlank()) return this ?: ""
        return SafUriUtils.toFileUri(context, this) ?: this
    }

    companion object {
        /** 压缩包制作（payload.actionType） */
        const val ARCHIVE_ACTION_CREATE = "CREATE"

        /** 整个压缩包解压 */
        const val ARCHIVE_ACTION_EXTRACT = "EXTRACT"

        /** 单个条目解压 */
        const val ARCHIVE_ACTION_EXTRACT_FILE = "EXTRACT_FILE"
    }
}
