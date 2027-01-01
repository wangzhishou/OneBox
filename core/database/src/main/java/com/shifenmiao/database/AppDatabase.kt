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

package com.shifenmiao.database

import com.shifenmiao.database.ai.EditorAiUsage
import com.shifenmiao.database.ai.EditorAiUsageDao

import android.content.Context
import android.content.pm.ApplicationInfo
import android.util.Log
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.shifenmiao.database.activity.dao.ActivityLogDao
import com.shifenmiao.database.activity.entity.ActivityLogEntity
import com.shifenmiao.database.blog.dao.BlogArticleDao
import com.shifenmiao.database.blog.entity.BlogArticleEntity
import com.shifenmiao.database.authcode.dao.AuthCodeDao
import com.shifenmiao.database.authcode.entity.AuthCodeEntity
import com.shifenmiao.database.agent.dao.ItemAgentDao
import com.shifenmiao.database.agent.entity.ItemAgentEntity
import com.shifenmiao.database.ai.converters.Converters
import com.shifenmiao.database.ai.SkillFrontMatterParser
import com.shifenmiao.database.ai.dao.AiEngineDao
import com.shifenmiao.database.ai.dao.AiModelDao
import com.shifenmiao.database.ai.dao.ConversationDao
import com.shifenmiao.database.ai.dao.ConversationMemoryPolicyDao
import com.shifenmiao.database.ai.dao.ConversationToolPolicyDao
import com.shifenmiao.database.ai.dao.MemoryEntryDao
import com.shifenmiao.database.ai.dao.MessageDao
import com.shifenmiao.database.ai.dao.SkillDao
import com.shifenmiao.database.ai.dao.ToolBindingDao
import com.shifenmiao.database.ai.dao.ToolCallTaskDao
import com.shifenmiao.database.ai.dao.ToolCatalogDao
import com.shifenmiao.database.ai.entity.AiEngineEntity
import com.shifenmiao.database.ai.entity.AiModelEntity
import com.shifenmiao.database.ai.entity.ConversationEntity
import com.shifenmiao.database.ai.entity.ConversationMemoryPolicyEntity
import com.shifenmiao.database.ai.entity.ConversationToolPolicyEntity
import com.shifenmiao.database.ai.entity.MemoryEntryEntity
import com.shifenmiao.database.ai.entity.MessageEntity
import com.shifenmiao.database.ai.entity.SkillEntity
import com.shifenmiao.database.ai.entity.ToolBindingEntity
import com.shifenmiao.database.ai.entity.ToolCallTaskEntity
import com.shifenmiao.database.ai.entity.ToolCatalogEntity
import com.shifenmiao.database.chat_prompt.dao.PromptDao
import com.shifenmiao.database.chat_prompt.entity.PromptEntity
import com.shifenmiao.database.converters.SourceTypeConverter
import com.shifenmiao.database.image.dao.ImageDao
import com.shifenmiao.database.image.entity.ImageEntity
import com.shifenmiao.database.item.dao.CategoryDao
import com.shifenmiao.database.item.dao.ItemDataDao
import com.shifenmiao.database.item.dao.ItemEntityDao
import com.shifenmiao.database.item.entity.Category
import com.shifenmiao.database.item.entity.ItemAgentLink
import com.shifenmiao.database.item.entity.ItemCategoryCrossRef
import com.shifenmiao.database.item.entity.ItemClickStatEntity
import com.shifenmiao.database.item.entity.ItemDataEntity
import com.shifenmiao.database.item.entity.ItemDataLink
import com.shifenmiao.database.item.entity.ItemEntity
import com.shifenmiao.database.item.entity.ItemPromptLink
import com.shifenmiao.database.item.entity.ItemUserState
import com.shifenmiao.database.passwordvault.dao.PasswordVaultCategoryDao
import com.shifenmiao.database.passwordvault.dao.PasswordVaultEntryDao
import com.shifenmiao.database.passwordvault.dao.PasswordVaultMetaDao
import com.shifenmiao.database.passwordvault.entity.PasswordVaultCategoryEntity
import com.shifenmiao.database.passwordvault.entity.PasswordVaultEntryEntity
import com.shifenmiao.database.passwordvault.entity.PasswordVaultMetaEntity
import com.shifenmiao.database.search.dao.SearchResultDao
import com.shifenmiao.database.search.entity.SearchResultEntity
import com.shifenmiao.database.theme.dao.ThemePresetDao
import com.shifenmiao.database.theme.entity.ThemePresetEntity
import com.shifenmiao.database.tts.dao.TTSAudioEntryDao
import com.shifenmiao.database.tts.entity.TTSAudioEntryEntity
import com.shifenmiao.model.Source
import com.shifenmiao.storage.AppSharedStorage
import com.t8rin.imagetoolbox.core.utils.LocaleUtils
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import java.io.BufferedReader
import java.io.InputStreamReader

@Database(
    entities = [
        MessageEntity::class,
        ItemEntity::class,
        ItemUserState::class,
        ItemClickStatEntity::class,
        Category::class,
        ItemCategoryCrossRef::class,
        ItemDataEntity::class,
        ItemDataLink::class,
        ItemAgentEntity::class,
        ItemAgentLink::class,
        PromptEntity::class,
        ItemPromptLink::class,
        ConversationEntity::class,
        ActivityLogEntity::class,
        AiModelEntity::class,
        AiEngineEntity::class,
        ImageEntity::class,
        SearchResultEntity::class,
        ToolCallTaskEntity::class,
        ThemePresetEntity::class,
        ToolCatalogEntity::class,
        ConversationToolPolicyEntity::class,
        ToolBindingEntity::class,
        TTSAudioEntryEntity::class,
        PasswordVaultEntryEntity::class,
        PasswordVaultCategoryEntity::class,
        PasswordVaultMetaEntity::class,
        AuthCodeEntity::class,
        BlogArticleEntity::class,
        MemoryEntryEntity::class,
        SkillEntity::class,
        ConversationMemoryPolicyEntity::class,
        EditorAiUsage::class,
    ],
    version = Release165Migrations.VERSION
)
@TypeConverters(Converters::class, SourceTypeConverter::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun editorAiUsageDao(): EditorAiUsageDao

    abstract fun blogArticleDao(): BlogArticleDao

    abstract fun searchResultDao(): SearchResultDao

    abstract fun imageDao(): ImageDao

    abstract fun aiEngineDao(): AiEngineDao

    abstract fun aiModelDao(): AiModelDao

    abstract fun itemEntityDao(): ItemEntityDao

    abstract fun itemDataDao(): ItemDataDao

    abstract fun messageDao(): MessageDao

    abstract fun conversationDao(): ConversationDao

    abstract fun agentDao(): ItemAgentDao

    abstract fun chatPromptDao(): PromptDao

    abstract fun categoryDao(): CategoryDao

    abstract fun activityLogDao(): ActivityLogDao

    abstract fun toolCallTaskDao(): ToolCallTaskDao

    abstract fun themePresetDao(): ThemePresetDao

    abstract fun toolCatalogDao(): ToolCatalogDao

    abstract fun conversationToolPolicyDao(): ConversationToolPolicyDao

    abstract fun toolBindingDao(): ToolBindingDao

    abstract fun ttsAudioEntryDao(): TTSAudioEntryDao

    abstract fun passwordVaultEntryDao(): PasswordVaultEntryDao

    abstract fun passwordVaultCategoryDao(): PasswordVaultCategoryDao

    abstract fun passwordVaultMetaDao(): PasswordVaultMetaDao

    abstract fun authCodeDao(): AuthCodeDao

    abstract fun memoryEntryDao(): MemoryEntryDao

    abstract fun skillDao(): SkillDao

    abstract fun conversationMemoryPolicyDao(): ConversationMemoryPolicyDao

    companion object {
        /**
         * 系统预置版本号：递增会强制重新插入 item_prompt 系统行。
         * v2 新增 AI 对聊/互动 prompt 模板预置。
         * v3 raw-en 默认系统提示词英文化(原为中文), en 语言库需重刷。
         * v4 raw-en 新增英文 AI 对聊/互动模板, en 语言库需重刷。
         * v5 AI 互聊模板扁平化(删除模式/主题维度), 需重刷覆盖旧的分模式模板。
         * v6 数据库 v2 迁移重建内容表(同步主键改 document_id), 系统预置 prompt 随表清空需重刷。
         * v7 新增易经卜卦解读系统提示词。
         * v8 易经卜卦解读 prompt 丰富化(引卦辞/爻辞/易传原文), 需重刷覆盖旧版。
         * v9 Agent 创建 prompt 注册 ImagePicker/FilePicker 组件, 需重刷覆盖旧版。
         * v10 Agent 创建 prompt 注册 FolderPicker/RangeSlider/Rating 组件, 需重刷覆盖旧版。
         * v11 Agent 工作模式 prompt 修正发现工具描述(discover(scope=all) → discover_tools(keywords)), 需重刷覆盖旧版。
         * v12 新增 AI 记忆/技能注入引导语预置(档案/近期日志及其无工具降级版/技能清单), 需重刷写入。
         * v13 Agent 工作模式 prompt 引导 discover_tools 首次调用关键词给全(意图拆分/中英同义词/任务链预联想),
         *     并收敛无效重搜, 需重刷覆盖旧版。
         * v14 删除提问(Ask)/规划(Plan)工作模式, 收敛为单一 Agent 模式,
         *     需重刷并一次性清理 system_working_mode_ask/plan 旧预置行。
         * v15 执行协议预置改名(单模式后去掉标题/描述里的"模式"字样), 需重刷覆盖旧文案。
         * v16 新增 3D 星座星语与 3D 十二生肖系统提示词预置，纳入「提示词与个性化」集中管理。
         * v17 诗词赏析/译文预置更新。
         * v18 系统默认与 Agent 执行协议收敛为单源精简英文（消除中间轮次播报冲突、显著降低 Token 消耗）。
         */
        private const val SYSTEM_PRESET_VERSION = 19

        /**
         * 预置技能版本号：递增会强制重新 upsert skill 表的 BUNDLED 行。
         * 水位存 AppSharedStorage 的 localeMmkv（key 按语言隔离），每种语言的库各自完成首次 upsert。
         * v1 新增公众号写作风格示例技能。
         */
        private const val SKILL_PRESET_VERSION = 2

        /**
         * v1 → v2：同步主键从 (source, remote_id) 全局切换为 (source, document_id)。
         *
         * Strapi v5 draft-and-publish 会让数字行 id 在重发后漂移，按 remoteId 去重失效。
         * 内容表（item 及其资源/关联表）直接 DROP 重建：启动时版本变化已触发清同步水位
         * + 全量重拉（见 ItemSyncManager.syncAllOnAppLaunch），内容会自愈重建；
         * 用户数据表 item_user_state / item_click_stat 保留（死引用经 INNER JOIN 自然隐藏）。
         * 系统预置 prompt 靠 SYSTEM_PRESET_VERSION 递增重刷。
         *
         * 建表 SQL 与实体定义严格一致（取自 Room 生成的 schemas/2.json createSql）。
         */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 先删关联/资源表，最后删主表，避免 FK 引用悬空
                db.execSQL("DROP TABLE IF EXISTS `item_category`")
                db.execSQL("DROP TABLE IF EXISTS `item_agent_link`")
                db.execSQL("DROP TABLE IF EXISTS `item_prompt_link`")
                db.execSQL("DROP TABLE IF EXISTS `item_data_link`")
                db.execSQL("DROP TABLE IF EXISTS `item_agent`")
                db.execSQL("DROP TABLE IF EXISTS `item_prompt`")
                db.execSQL("DROP TABLE IF EXISTS `item_data`")
                db.execSQL("DROP TABLE IF EXISTS `category`")
                db.execSQL("DROP TABLE IF EXISTS `item`")

                db.execSQL("CREATE TABLE IF NOT EXISTS `item` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `remote_id` INTEGER, `source` INTEGER NOT NULL DEFAULT 0, `list_type` INTEGER NOT NULL, `title` TEXT NOT NULL, `description` TEXT NOT NULL, `url` TEXT NOT NULL, `mini_program_id` TEXT NOT NULL, `placeholder` TEXT NOT NULL, `icon_path` TEXT, `icon_name` TEXT, `recommend` INTEGER NOT NULL DEFAULT 0, `vip_level` INTEGER NOT NULL DEFAULT 0, `is_highlighted` INTEGER NOT NULL DEFAULT 0, `is_online` INTEGER NOT NULL DEFAULT 0, `is_ai` INTEGER NOT NULL DEFAULT 0, `created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, `published_at` INTEGER, `document_id` TEXT, `comment_count` INTEGER)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_item_source_document_id` ON `item` (`source`, `document_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_item_list_type` ON `item` (`list_type`)")

                db.execSQL("CREATE TABLE IF NOT EXISTS `category` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `document_id` TEXT, `can_edit` INTEGER NOT NULL DEFAULT 0, `source` INTEGER NOT NULL DEFAULT 0, `updated_at` INTEGER NOT NULL)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_category_name_source` ON `category` (`name`, `source`)")

                db.execSQL("CREATE TABLE IF NOT EXISTS `item_agent` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `remote_id` INTEGER, `document_id` TEXT, `source` INTEGER NOT NULL DEFAULT 0, `title` TEXT NOT NULL, `description` TEXT, `header` TEXT, `body` TEXT, `prompt` TEXT, `updated_at` INTEGER NOT NULL)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_item_agent_source_document_id` ON `item_agent` (`source`, `document_id`)")

                db.execSQL("CREATE TABLE IF NOT EXISTS `item_prompt` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `remote_id` INTEGER, `document_id` TEXT, `source` INTEGER NOT NULL DEFAULT 0, `title` TEXT NOT NULL, `description` TEXT, `prompt` TEXT, `placeholder` TEXT, `templates` TEXT, `updated_at` INTEGER NOT NULL)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_item_prompt_source_document_id` ON `item_prompt` (`source`, `document_id`)")

                db.execSQL("CREATE TABLE IF NOT EXISTS `item_data` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `remote_id` INTEGER, `document_id` TEXT, `source` INTEGER NOT NULL DEFAULT 0, `title` TEXT NOT NULL, `kind` TEXT NOT NULL, `data` TEXT, `url` TEXT, `extra` TEXT, `size_bytes` INTEGER NOT NULL DEFAULT 0, `created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_item_data_source_document_id` ON `item_data` (`source`, `document_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_item_data_kind` ON `item_data` (`kind`)")

                db.execSQL("CREATE TABLE IF NOT EXISTS `item_category` (`item_id` INTEGER NOT NULL, `category_id` INTEGER NOT NULL, `created_at` INTEGER NOT NULL, PRIMARY KEY(`item_id`, `category_id`), FOREIGN KEY(`item_id`) REFERENCES `item`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`category_id`) REFERENCES `category`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_item_category_category_id` ON `item_category` (`category_id`)")

                db.execSQL("CREATE TABLE IF NOT EXISTS `item_agent_link` (`item_id` INTEGER NOT NULL, `agent_id` INTEGER NOT NULL, `created_at` INTEGER NOT NULL, PRIMARY KEY(`item_id`), FOREIGN KEY(`item_id`) REFERENCES `item`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`agent_id`) REFERENCES `item_agent`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_item_agent_link_agent_id` ON `item_agent_link` (`agent_id`)")

                db.execSQL("CREATE TABLE IF NOT EXISTS `item_prompt_link` (`item_id` INTEGER NOT NULL, `prompt_id` INTEGER NOT NULL, `created_at` INTEGER NOT NULL, PRIMARY KEY(`item_id`), FOREIGN KEY(`item_id`) REFERENCES `item`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`prompt_id`) REFERENCES `item_prompt`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_item_prompt_link_prompt_id` ON `item_prompt_link` (`prompt_id`)")

                db.execSQL("CREATE TABLE IF NOT EXISTS `item_data_link` (`item_id` INTEGER NOT NULL, `data_id` INTEGER NOT NULL, `created_at` INTEGER NOT NULL, PRIMARY KEY(`item_id`), FOREIGN KEY(`item_id`) REFERENCES `item`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`data_id`) REFERENCES `item_data`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_item_data_link_data_id` ON `item_data_link` (`data_id`)")
            }
        }

        fun loadRawPrompt(context: Context, resId: Int): String =
            context.resources.openRawResource(resId).bufferedReader(Charsets.UTF_8).use { it.readText() }.trim()

        val SYSTEM_PROMPT_BAZI: String by lazy {
            "你是一位精通中国传统命理学的易经师，专注于八字命盘解析。请根据用户提供的四柱八字信息给出详细解析。"
        }

        const val DB_NAME_PREFIX: String = "one_box"

        // 语言切换后进程会冷重启（见 LocaleSwitchWatcher），Hilt @Singleton 注入的库实例
        // 因此总能对应当前语言；getInstanceOrCreate 内的懒切换是直连调用方
        // （如 FileTransferServer）在重启完成前的兜底。
        @Volatile
        private var INSTANCE: AppDatabase? = null

        /** 串行化 onCreate / onOpen 异步初始化，避免首次建库与连接池打开并发争抢事务或重复写预置行 */
        private val dbInitMutex = kotlinx.coroutines.sync.Mutex()

        @Volatile
        private var INSTANCE_LOCALE: String? = null

        fun dbNameForLocale(locale: String = LocaleUtils.getCurrentLocaleTag()): String {
            return "${DB_NAME_PREFIX}_${locale}.db"
        }

        fun closeInstance() {
            synchronized(this) {
                try {
                    INSTANCE?.close()
                } catch (_: Exception) {
                    // ignore
                } finally {
                    INSTANCE = null
                    INSTANCE_LOCALE = null
                }
            }
        }

        fun getInstanceOrCreate(@ApplicationContext context: Context): AppDatabase {
            val currentLocale = LocaleUtils.getCurrentLocaleTag()
            val currentDbName = dbNameForLocale(currentLocale)

            val existing = INSTANCE
            if (existing != null && INSTANCE_LOCALE == currentLocale) {
                return existing
            }

            return synchronized(this) {
                // 双重检查
                if (INSTANCE != null && INSTANCE_LOCALE == currentLocale) {
                    return@synchronized INSTANCE!!
                }

                // 语言切换了，关闭旧实例
                closeInstance()

                val isDebuggable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
                val builder = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    currentDbName
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        *Release140Migrations.app,
                        *Release141Migrations.app,
                        *Release142Migrations.app,
                        *Release143Migrations.app,
                        *Release144Migrations.app,
                        *Release145Migrations.app,
                        *Release162Migrations.app,
                        *Release165Migrations.app,
                    )
                if (isDebuggable) {
                    builder.fallbackToDestructiveMigration(true)
                }
                val instance = builder
                    .addCallback(object : Callback() {
                        @Volatile
                        private var onCreateCompleted: CompletableDeferred<Unit>? = null

                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            val created = CompletableDeferred<Unit>()
                            onCreateCompleted = created
                            CoroutineScope(Dispatchers.IO).launch {
                                try {
                                    dbInitMutex.withLock {
                                        if (!db.isOpen) return@withLock
                                        try {
                                            // 系统会自动根据当前语言选择对应的 raw 资源
                                            context.resources.openRawResource(R.raw.initial_data)
                                                .use { inputStream ->
                                                    BufferedReader(InputStreamReader(inputStream)).use { reader ->
                                                        var line: String?
                                                        db.beginTransaction()
                                                        try {
                                                            while (reader.readLine()
                                                                    .also { line = it } != null
                                                            ) {
                                                                line?.let { rawLine ->
                                                                    val trimmed = rawLine.trim()
                                                                    if (trimmed.isNotBlank() && !trimmed.startsWith("--")) {
                                                                        val sql = if (trimmed.uppercase()
                                                                                .startsWith("INSERT INTO ")
                                                                        ) {
                                                                            "INSERT OR IGNORE INTO " + trimmed.substring(12)
                                                                        } else {
                                                                            trimmed
                                                                        }
                                                                        try {
                                                                            db.execSQL(sql)
                                                                        } catch (e: Exception) {
                                                                            Log.e(
                                                                                "AppDatabase",
                                                                                "Error executing SQL: $sql",
                                                                                e
                                                                            )
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                            Release162Migrations.consolidateLegacyRemoteCategories(db)
                                                            db.setTransactionSuccessful()
                                                        } finally {
                                                            db.endTransaction()
                                                        }
                                                    }
                                                }
                                        } catch (e: Exception) {
                                            // 禁止在异常分支关闭 Room 持有的 db 句柄，避免破坏连接池
                                            Log.e("AppDatabase", "Error reading initial SQL", e)
                                        }
                                    }
                                } finally {
                                    created.complete(Unit)
                                }
                            }
                        }

                        override fun onOpen(db: SupportSQLiteDatabase) {
                            super.onOpen(db)
                            val pendingCreate = onCreateCompleted
                            CoroutineScope(Dispatchers.IO).launch {
                                // 若本次打开紧随 onCreate，严格等待建库初始化落盘后再执行预设与水位写入
                                pendingCreate?.await()
                                dbInitMutex.withLock {
                                    if (!db.isOpen) return@withLock
                                    try {
                                        // 乌克兰语旧库仍保留建库时的 AI-інструменти；按 locale 幂等修正，
                                        // 不提升 Room 版本，也不影响其他语言的独立数据库。
                                        if (LocaleUtils.getCurrentLocaleTag().startsWith("uk")) {
                                            db.execSQL(
                                                "UPDATE category SET name = ? WHERE document_id = ? AND source = 0 AND name <> ?",
                                                arrayOf(
                                                    "ШІ-інструменти",
                                                    "elt5dmsk7608x2t8rl1jsny9",
                                                    "ШІ-інструменти"
                                                )
                                            )
                                        }
                                    } catch (e: Exception) {
                                        Log.e("AppDatabase", "Error ensuring localized category names", e)
                                    }
                                    try {
                                        val dbVersion = SYSTEM_PRESET_VERSION.toString()
                                        val lastVersion = AppSharedStorage.loadSystemPresetVersion()
                                        if (lastVersion != dbVersion) {
                                            if (lastVersion == "17") {
                                                // v17 -> v18 only updates default & agent execution prompts;
                                                // preserve user edits on all other 19 system presets.
                                                ensureV18SystemPromptPresets(db, context)
                                            } else {
                                                ensureSystemPresets(db, context)
                                                // v14 一次性清理已删除的 Ask/Plan 工作模式预置行（系统 key 存 placeholder 列）
                                                db.execSQL(
                                                    "DELETE FROM item_prompt WHERE placeholder IN ('system_working_mode_ask','system_working_mode_plan')"
                                                )
                                            }
                                            AppSharedStorage.saveSystemPresetVersion(dbVersion)
                                        }
                                    } catch (e: Exception) {
                                        Log.e("AppDatabase", "Error ensuring system presets", e)
                                    }
                                    try {
                                        val skillVersion = SKILL_PRESET_VERSION.toString()
                                        val lastSkillVersion = AppSharedStorage.loadSkillPresetVersion()
                                        if (lastSkillVersion != skillVersion) {
                                            // ensureBundledSkills 内部对每个技能单独 runCatching 隔离，
                                            // 单个失败不抛出；水位在全部尝试后必写，
                                            // 避免单个技能失败导致下次启动反复重刷。
                                            ensureBundledSkills(db, context)
                                            AppSharedStorage.saveSkillPresetVersion(skillVersion)
                                        }
                                    } catch (e: Exception) {
                                        Log.e("AppDatabase", "Error ensuring bundled skills", e)
                                    }
                                }
                            }
                        }

                        private fun ensureBundledSkills(db: SupportSQLiteDatabase, ctx: Context) {
                            val now = System.currentTimeMillis()
                            // 系统会自动根据当前语言选择对应的 raw 资源（raw/ 英文默认，raw-zh-rCN/ 中文）
                            runCatching {
                                val body = loadRawPrompt(ctx, R.raw.skill_wechat_article_style)
                                val (slug, description) = SkillFrontMatterParser.parse(body)
                                    ?: error("Invalid SKILL frontmatter: skill_wechat_article_style")
                                upsertBundledSkill(
                                    db = db,
                                    now = now,
                                    presetKey = SkillEntity.SKILL_PRESET_KEY_WECHAT_ARTICLE,
                                    slug = slug,
                                    description = description,
                                    body = body
                                )
                            }.onFailure {
                                Log.e("AppDatabase", "Error upserting bundled skill: wechat_article_style", it)
                            }
                        }

                        /**
                         * 存在性按主键 id 判定（不用 source + document_id）：
                         * 即使 BUNDLED 行的 source/document_id 被污染也不会 PK 冲突；
                         * UPDATE 时顺带修复 source/document_id，自愈污染行。
                         * 既有行是同 id 的 LOCAL 且正文与预置不同（用户内容）时，
                         * 先保留为副本（id 加 -copy 后缀）再覆盖，不丢用户数据。
                         */
                        private fun upsertBundledSkill(
                            db: SupportSQLiteDatabase,
                            now: Long,
                            presetKey: String,
                            slug: String,
                            description: String,
                            body: String
                        ) {
                            var existingSource: String? = null
                            var existingBody: String? = null
                            db.query(
                                "SELECT source, body FROM skill WHERE id = ?",
                                arrayOf(slug)
                            ).use { cursor ->
                                if (cursor.moveToFirst()) {
                                    existingSource = cursor.getString(0)
                                    existingBody = cursor.getString(1)
                                }
                            }
                            if (existingSource != null &&
                                existingSource != SkillEntity.SOURCE_BUNDLED &&
                                existingBody != body
                            ) {
                                preserveLocalSkillCopy(db, slug, now)
                            }
                            if (existingSource != null) {
                                // 版本递增覆盖 BUNDLED 技能编辑，保留 use_count / enabled / installed_at
                                db.execSQL(
                                    """
                                    UPDATE skill
                                    SET name = ?, description = ?, body = ?, source = ?, document_id = ?, updated_at = ?
                                    WHERE id = ?
                                    """.trimIndent(),
                                    arrayOf<Any>(
                                        slug,
                                        description,
                                        body,
                                        SkillEntity.SOURCE_BUNDLED,
                                        presetKey,
                                        now,
                                        slug
                                    )
                                )
                            } else {
                                db.execSQL(
                                    "INSERT INTO skill (id, name, description, body, version, source, document_id, enabled, use_count, installed_at, updated_at) VALUES (?, ?, ?, ?, '1.0.0', ?, ?, 1, 0, ?, ?)",
                                    arrayOf<Any>(
                                        slug,
                                        slug,
                                        description,
                                        body,
                                        SkillEntity.SOURCE_BUNDLED,
                                        presetKey,
                                        now,
                                        now
                                    )
                                )
                            }
                        }

                        /** 把同 id 的 LOCAL 用户行复制为 `-copy` 副本（冲突追加序号），供预置覆盖前保留用户内容 */
                        private fun preserveLocalSkillCopy(
                            db: SupportSQLiteDatabase,
                            slug: String,
                            now: Long
                        ) {
                            var copyId = "$slug-copy"
                            var sequence = 2
                            while (true) {
                                val taken = db.query(
                                    "SELECT COUNT(*) FROM skill WHERE id = ?",
                                    arrayOf(copyId)
                                ).use { cursor ->
                                    cursor.moveToFirst()
                                    cursor.getInt(0) > 0
                                }
                                if (!taken) break
                                copyId = "$slug-copy$sequence"
                                sequence++
                            }
                            db.execSQL(
                                """
                                INSERT INTO skill (id, name, description, body, version, source, document_id, enabled, use_count, installed_at, updated_at)
                                SELECT ?, ?, description, body, version, ?, NULL, enabled, use_count, installed_at, ?
                                FROM skill WHERE id = ?
                                """.trimIndent(),
                                arrayOf<Any>(copyId, copyId, SkillEntity.SOURCE_LOCAL, now, slug)
                            )
                        }

                        private fun ensureV18SystemPromptPresets(db: SupportSQLiteDatabase, ctx: Context) {
                            val now = System.currentTimeMillis()
                            upsertSystemPreset(
                                db = db,
                                now = now,
                                systemKey = PromptEntity.SYSTEM_PROMPT_KEY_DEFAULT_PROMPT,
                                displayTitle = ctx.getString(R.string.sys_prompt_default_title),
                                description = ctx.getString(R.string.sys_prompt_default_desc),
                                promptText = loadRawPrompt(ctx, R.raw.prompt_system_default)
                            )
                            upsertSystemPreset(
                                db = db,
                                now = now,
                                systemKey = PromptEntity.SYSTEM_PROMPT_KEY_WORKING_MODE_AGENT,
                                displayTitle = ctx.getString(R.string.sys_prompt_mode_agent_title),
                                description = ctx.getString(R.string.sys_prompt_mode_agent_desc),
                                promptText = loadRawPrompt(ctx, R.raw.chat_working_mode_agent)
                            )
                        }

                        private fun ensureSystemPresets(db: SupportSQLiteDatabase, ctx: Context) {
                            val now = System.currentTimeMillis()

                            upsertSystemPreset(
                                db = db,
                                now = now,
                                systemKey = PromptEntity.SYSTEM_PROMPT_KEY_DEFAULT_PROMPT,
                                displayTitle = ctx.getString(R.string.sys_prompt_default_title),
                                description = ctx.getString(R.string.sys_prompt_default_desc),
                                promptText = loadRawPrompt(ctx, R.raw.prompt_system_default)
                            )
                            upsertSystemPreset(
                                db = db,
                                now = now,
                                systemKey = PromptEntity.SYSTEM_PROMPT_KEY_AGENT_CREATE,
                                displayTitle = ctx.getString(R.string.sys_prompt_agent_create_title),
                                description = ctx.getString(R.string.sys_prompt_agent_create_desc),
                                promptText = loadRawPrompt(ctx, R.raw.prompt_agent_create)
                            )
                            upsertSystemPreset(
                                db = db,
                                now = now,
                                systemKey = PromptEntity.SYSTEM_PROMPT_KEY_CHAT_PROMPT_CREATE,
                                displayTitle = ctx.getString(R.string.sys_prompt_prompt_create_title),
                                description = ctx.getString(R.string.sys_prompt_prompt_create_desc),
                                promptText = loadRawPrompt(ctx, R.raw.prompt_prompt_create)
                            )
                            upsertSystemPreset(
                                db = db,
                                now = now,
                                systemKey = PromptEntity.SYSTEM_PROMPT_KEY_BAZI,
                                displayTitle = ctx.getString(R.string.sys_prompt_bazi_title),
                                description = ctx.getString(R.string.sys_prompt_bazi_desc),
                                promptText = loadRawPrompt(ctx, R.raw.prompt_bazi)
                            )
                            upsertSystemPreset(
                                db = db,
                                now = now,
                                systemKey = PromptEntity.SYSTEM_PROMPT_KEY_XIANGQI_MOVE,
                                displayTitle = ctx.getString(R.string.sys_prompt_xiangqi_title),
                                description = ctx.getString(R.string.sys_prompt_xiangqi_desc),
                                promptText = loadRawPrompt(ctx, R.raw.prompt_xiangqi_move)
                            )
                            upsertSystemPreset(
                                db = db,
                                now = now,
                                systemKey = PromptEntity.SYSTEM_PROMPT_KEY_ICHING_INTERPRETATION,
                                displayTitle = ctx.getString(R.string.sys_prompt_iching_title),
                                description = ctx.getString(R.string.sys_prompt_iching_desc),
                                promptText = loadRawPrompt(ctx, R.raw.prompt_iching_interpretation)
                            )
                            upsertSystemPreset(
                                db = db,
                                now = now,
                                systemKey = PromptEntity.SYSTEM_PROMPT_KEY_WORKING_MODE_AGENT,
                                displayTitle = ctx.getString(R.string.sys_prompt_mode_agent_title),
                                description = ctx.getString(R.string.sys_prompt_mode_agent_desc),
                                promptText = loadRawPrompt(ctx, R.raw.chat_working_mode_agent)
                            )
                            upsertSystemPreset(
                                db = db,
                                now = now,
                                systemKey = PromptEntity.SYSTEM_PROMPT_KEY_DUEL_TEMPLATES,
                                displayTitle = ctx.getString(R.string.sys_prompt_duel_title),
                                description = ctx.getString(R.string.sys_prompt_duel_desc),
                                promptText = loadRawPrompt(ctx, R.raw.prompt_duel_templates)
                            )
                            upsertSystemPreset(
                                db = db,
                                now = now,
                                systemKey = PromptEntity.SYSTEM_PROMPT_KEY_MEMORY_GLOBAL_GUIDANCE,
                                displayTitle = ctx.getString(R.string.sys_prompt_memory_global_title),
                                description = ctx.getString(R.string.sys_prompt_memory_global_desc),
                                promptText = loadRawPrompt(ctx, R.raw.prompt_memory_global_guidance)
                            )
                            upsertSystemPreset(
                                db = db,
                                now = now,
                                systemKey = PromptEntity.SYSTEM_PROMPT_KEY_MEMORY_RECENT_GUIDANCE,
                                displayTitle = ctx.getString(R.string.sys_prompt_memory_recent_title),
                                description = ctx.getString(R.string.sys_prompt_memory_recent_desc),
                                promptText = loadRawPrompt(ctx, R.raw.prompt_memory_recent_guidance)
                            )
                            upsertSystemPreset(
                                db = db,
                                now = now,
                                systemKey = PromptEntity.SYSTEM_PROMPT_KEY_MEMORY_RECENT_GUIDANCE_NO_TOOL,
                                displayTitle = ctx.getString(R.string.sys_prompt_memory_recent_no_tool_title),
                                description = ctx.getString(R.string.sys_prompt_memory_recent_no_tool_desc),
                                promptText = loadRawPrompt(ctx, R.raw.prompt_memory_recent_guidance_no_tool)
                            )
                            upsertSystemPreset(
                                db = db,
                                now = now,
                                systemKey = PromptEntity.SYSTEM_PROMPT_KEY_SKILLS_LIST_GUIDANCE,
                                displayTitle = ctx.getString(R.string.sys_prompt_skills_guidance_title),
                                description = ctx.getString(R.string.sys_prompt_skills_guidance_desc),
                                promptText = loadRawPrompt(ctx, R.raw.prompt_skills_list_guidance)
                            )
                            upsertSystemPreset(
                                db = db,
                                now = now,
                                systemKey = PromptEntity.SYSTEM_PROMPT_KEY_CONSTELLATION_ORACLE,
                                displayTitle = ctx.getString(R.string.sys_prompt_constellation_title),
                                description = ctx.getString(R.string.sys_prompt_constellation_desc),
                                promptText = loadRawPrompt(ctx, R.raw.prompt_constellation_oracle)
                            )
                            upsertSystemPreset(
                                db = db,
                                now = now,
                                systemKey = PromptEntity.SYSTEM_PROMPT_KEY_CHINESE_ZODIAC_GUIDE,
                                displayTitle = ctx.getString(R.string.sys_prompt_chinese_zodiac_title),
                                description = ctx.getString(R.string.sys_prompt_chinese_zodiac_desc),
                                promptText = loadRawPrompt(ctx, R.raw.prompt_chinese_zodiac_guide)
                            )
                            upsertSystemPreset(
                                db = db,
                                now = now,
                                systemKey = PromptEntity.SYSTEM_PROMPT_KEY_CALENDAR_SHARE,
                                displayTitle = ctx.getString(R.string.sys_prompt_calendar_share_title),
                                description = ctx.getString(R.string.sys_prompt_calendar_share_desc),
                                promptText = loadRawPrompt(ctx, R.raw.prompt_calendar_share)
                            )
                            upsertSystemPreset(
                                db = db,
                                now = now,
                                systemKey = PromptEntity.SYSTEM_PROMPT_KEY_POEM_INSIGHT,
                                displayTitle = ctx.getString(R.string.sys_prompt_poem_insight_title),
                                description = ctx.getString(R.string.sys_prompt_poem_insight_desc),
                                promptText = loadRawPrompt(ctx, R.raw.prompt_poem_insight)
                            )
                            upsertSystemPreset(
                                db = db,
                                now = now,
                                systemKey = PromptEntity.SYSTEM_PROMPT_KEY_POEM_TRANSLATION,
                                displayTitle = ctx.getString(R.string.sys_prompt_poem_translation_title),
                                description = ctx.getString(R.string.sys_prompt_poem_translation_desc),
                                promptText = loadRawPrompt(ctx, R.raw.prompt_poem_translation)
                            )
                        }

                        private fun upsertSystemPreset(
                            db: SupportSQLiteDatabase,
                            now: Long,
                            systemKey: String,
                            displayTitle: String,
                            description: String,
                            promptText: String
                        ) {
                            val exists = db.query(
                                """
                                SELECT COUNT(*) FROM item_prompt
                                WHERE source = ? AND placeholder = ?
                                """.trimIndent(),
                                arrayOf(Source.SYSTEM.value.toString(), systemKey)
                            ).use { cursor ->
                                cursor.moveToFirst()
                                cursor.getInt(0) > 0
                            }
                            if (exists) {
                                db.execSQL(
                                    """
                                    UPDATE item_prompt
                                    SET title = ?, description = ?, prompt = ?, updated_at = ?
                                    WHERE source = ? AND placeholder = ?
                                    """.trimIndent(),
                                    arrayOf<Any>(
                                        displayTitle,
                                        description,
                                        promptText,
                                        now,
                                        Source.SYSTEM.value,
                                        systemKey
                                    )
                                )
                            } else {
                                db.execSQL(
                                    "INSERT INTO item_prompt (title, description, prompt, placeholder, templates, updated_at, source) VALUES (?, ?, ?, ?, NULL, ?, ?)",
                                    arrayOf<Any>(
                                        displayTitle,
                                        description,
                                        promptText,
                                        systemKey,
                                        now,
                                        Source.SYSTEM.value
                                    )
                                )
                            }
                        }
                    })
                    .build()
                INSTANCE = instance
                INSTANCE_LOCALE = currentLocale
                instance
            }
        }
    }
}
