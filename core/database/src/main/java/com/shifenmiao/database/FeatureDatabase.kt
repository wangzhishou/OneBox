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

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import com.shifenmiao.database.altitude.dao.AltitudeRecordDao
import com.shifenmiao.database.altitude.entity.AltitudeRecordEntity
import com.shifenmiao.database.noisemeter.dao.NoiseMeterRecordDao
import com.shifenmiao.database.noisemeter.entity.NoiseMeterRecordEntity
import com.shifenmiao.database.aidetect.dao.AiDetectRecordDao
import com.shifenmiao.database.aidetect.entity.AiDetectRecordEntity
import com.shifenmiao.database.bookkeeping.dao.BookkeepingCategoryDao
import com.shifenmiao.database.bookkeeping.dao.BookkeepingRecordDao
import com.shifenmiao.database.bookkeeping.entity.BookkeepingCategoryEntity
import com.shifenmiao.database.bookkeeping.entity.BookkeepingRecordEntity
import com.shifenmiao.database.blessing.dao.BlessingRecordDao
import com.shifenmiao.database.blessing.dao.BlessingTabConfigDao
import com.shifenmiao.database.blessing.dao.BlessingWishDao
import com.shifenmiao.database.blessing.entity.BlessingRecordEntity
import com.shifenmiao.database.blessing.entity.BlessingTabConfigEntity
import com.shifenmiao.database.blessing.entity.BlessingWishEntity
import com.shifenmiao.database.chess.dao.ChessAiTaskDao
import com.shifenmiao.database.chess.dao.ChessGameDao
import com.shifenmiao.database.chess.dao.ChessPlyDao
import com.shifenmiao.database.chess.entity.ChessAiTaskEntity
import com.shifenmiao.database.chess.entity.ChessGameEntity
import com.shifenmiao.database.chess.entity.ChessPlyEntity
import com.shifenmiao.database.data_draft.dao.DataDraftDao
import com.shifenmiao.database.data_draft.entity.DataDraftEntity
import com.shifenmiao.database.decision_wheel.dao.WheelDao
import com.shifenmiao.database.decision_wheel.entity.WheelEntity
import com.shifenmiao.database.decision_wheel.entity.WheelHistoryEntity
import com.shifenmiao.database.decision_wheel.entity.WheelOptionEntity
import com.shifenmiao.database.docconvert.dao.DocConvertTaskDao
import com.shifenmiao.database.docconvert.entity.DocConvertTaskEntity
import com.shifenmiao.database.gomoku.dao.GomokuAiTaskDao
import com.shifenmiao.database.gomoku.dao.GomokuGameDao
import com.wanbaohe.database.voicestudio.VoiceStudioRecordDao
import com.wanbaohe.database.voicestudio.VoiceStudioRecordEntity
import com.wanbaohe.database.weiqi.WeiqiDao
import com.wanbaohe.database.weiqi.WeiqiGame
import com.wanbaohe.database.weiqi.WeiqiPly
import com.shifenmiao.database.gomoku.dao.GomokuPlyDao
import com.shifenmiao.database.gomoku.entity.GomokuAiTaskEntity
import com.shifenmiao.database.gomoku.entity.GomokuGameEntity
import com.shifenmiao.database.gomoku.entity.GomokuPlyEntity
import com.shifenmiao.database.habit.dao.HabitCheckInDao
import com.shifenmiao.database.habit.dao.HabitDao
import com.shifenmiao.database.habit.entity.HabitCheckInEntity
import com.shifenmiao.database.habit.entity.HabitEntity
import com.shifenmiao.database.household.dao.HouseholdItemDao
import com.shifenmiao.database.household.dao.HouseholdLocationDao
import com.shifenmiao.database.household.entity.HouseholdItemEntity
import com.shifenmiao.database.household.entity.HouseholdLocationEntity
import com.shifenmiao.database.idphoto.dao.IdPhotoSizeDao
import com.shifenmiao.database.idphoto.entity.IdPhotoSizeEntity
import com.shifenmiao.database.lifetime.dao.CountdownEventDao
import com.shifenmiao.database.lifetime.dao.FrequencyEventDao
import com.shifenmiao.database.lifetime.dao.LifetimeSeedStateDao
import com.shifenmiao.database.lifetime.dao.MilestoneAiInsightDao
import com.shifenmiao.database.lifetime.dao.PersonalMilestoneDao
import com.shifenmiao.database.lifetime.entity.CountdownEventEntity
import com.shifenmiao.database.lifetime.entity.FrequencyEventEntity
import com.shifenmiao.database.lifetime.entity.LifetimeSeedStateEntity
import com.shifenmiao.database.lifetime.entity.MilestoneAiInsightEntity
import com.shifenmiao.database.lifetime.entity.PersonalMilestoneEntity
import com.shifenmiao.database.marktodo.MarkTodoTypeConverters
import com.shifenmiao.database.marktodo.dao.MarkTodoCategoryDao
import com.shifenmiao.database.marktodo.dao.MarkTodoDashboardDao
import com.shifenmiao.database.marktodo.dao.MarkTodoTagDao
import com.shifenmiao.database.marktodo.dao.MarkTodoTaskDao
import com.shifenmiao.database.marktodo.entity.MarkTodoCategoryEntity
import com.shifenmiao.database.marktodo.entity.MarkTodoTagEntity
import com.shifenmiao.database.marktodo.entity.MarkTodoTaskEntity
import com.shifenmiao.database.ocr.dao.PaddleOcrTaskDao
import com.shifenmiao.database.ocr.entity.PaddleOcrTaskEntity
import com.shifenmiao.database.period.dao.PeriodRecordDao
import com.shifenmiao.database.period.entity.PeriodRecordEntity
import com.shifenmiao.database.poem.dao.PoemDao
import com.shifenmiao.database.poem.entity.PoemEntity
import com.shifenmiao.database.recent_access.dao.RecentAccessDao
import com.shifenmiao.database.recent_access.entity.RecentAccessEntity
import com.shifenmiao.database.recordcenter.dao.HealthRecordDao
import com.shifenmiao.database.recordcenter.entity.HealthRecordEntity
import com.shifenmiao.database.schedule.dao.ScheduleEventDao
import com.shifenmiao.database.schedule.dao.ScheduleProviderBindingDao
import com.shifenmiao.database.schedule.dao.ScheduleSyncStateDao
import com.shifenmiao.database.schedule.entity.ScheduleEventEntity
import com.shifenmiao.database.schedule.entity.ScheduleProviderBindingEntity
import com.shifenmiao.database.schedule.entity.ScheduleSyncStateEntity
import com.shifenmiao.database.speedtest.dao.SpeedTestConfigDao
import com.shifenmiao.database.speedtest.dao.SpeedTestRecordDao
import com.shifenmiao.database.speedtest.entity.SpeedTestConfigEntity
import com.shifenmiao.database.speedtest.entity.SpeedTestRecordEntity
import com.shifenmiao.database.teleprompter.dao.TeleprompterScriptDao
import com.shifenmiao.database.teleprompter.entity.TeleprompterScriptEntity
import com.shifenmiao.database.transfer.ChatMessageDao
import com.shifenmiao.database.transfer.ChatMessageEntity
import com.shifenmiao.database.transfer.ChatSessionDao
import com.shifenmiao.database.transfer.ChatSessionEntity
import com.shifenmiao.database.watermark.dao.WatermarkTemplateDao
import com.shifenmiao.database.watermark.entity.WatermarkTemplateEntity
import com.shifenmiao.database.xiangqi.dao.XiangqiAiTaskDao
import com.shifenmiao.database.xiangqi.dao.XiangqiGameDao
import com.shifenmiao.database.xiangqi.dao.XiangqiPlyDao
import com.shifenmiao.database.xiangqi.entity.XiangqiAiTaskEntity
import com.shifenmiao.database.xiangqi.entity.XiangqiGameEntity
import com.shifenmiao.database.xiangqi.entity.XiangqiPlyEntity
import com.t8rin.imagetoolbox.core.utils.LocaleUtils
import dagger.hilt.android.qualifiers.ApplicationContext

/**
 * Feature-only database.
 *
 * IMPORTANT: This is intentionally separated from [AppDatabase] so that feature schemas can evolve
 * independently without affecting the main "one_box" database.
 */
@Database(
    entities = [
        MarkTodoCategoryEntity::class,
        MarkTodoTaskEntity::class,
        MarkTodoTagEntity::class,
        FrequencyEventEntity::class,
        PersonalMilestoneEntity::class,
        CountdownEventEntity::class,
        MilestoneAiInsightEntity::class,
        LifetimeSeedStateEntity::class,
        WatermarkTemplateEntity::class,
        IdPhotoSizeEntity::class,
        PaddleOcrTaskEntity::class,
        DocConvertTaskEntity::class,
        ScheduleEventEntity::class,
        ScheduleProviderBindingEntity::class,
        ScheduleSyncStateEntity::class,
        AltitudeRecordEntity::class,
        SpeedTestRecordEntity::class,
        SpeedTestConfigEntity::class,
        BookkeepingCategoryEntity::class,
        BookkeepingRecordEntity::class,
        TeleprompterScriptEntity::class,
        DataDraftEntity::class,
        XiangqiGameEntity::class,
        XiangqiPlyEntity::class,
        XiangqiAiTaskEntity::class,
        WeiqiGame::class,
        WeiqiPly::class,
        GomokuGameEntity::class,
        GomokuPlyEntity::class,
        GomokuAiTaskEntity::class,
        ChessGameEntity::class,
        ChessPlyEntity::class,
        ChessAiTaskEntity::class,
        WheelEntity::class,
        WheelOptionEntity::class,
        WheelHistoryEntity::class,
        ChatMessageEntity::class,
        ChatSessionEntity::class,
        RecentAccessEntity::class,
        BlessingRecordEntity::class,
        BlessingWishEntity::class,
        BlessingTabConfigEntity::class,
        HabitEntity::class,
        HabitCheckInEntity::class,
        PoemEntity::class,
        AiDetectRecordEntity::class,
        HealthRecordEntity::class,
        HouseholdLocationEntity::class,
        HouseholdItemEntity::class,
        PeriodRecordEntity::class,
        NoiseMeterRecordEntity::class,
        VoiceStudioRecordEntity::class,
    ],
    version = Release155Migrations.VERSION,
    exportSchema = true
)
@TypeConverters(MarkTodoTypeConverters::class)
abstract class FeatureDatabase : RoomDatabase() {

    abstract fun paddleOcrTaskDao(): PaddleOcrTaskDao
    abstract fun docConvertTaskDao(): DocConvertTaskDao

    abstract fun markTodoCategoryDao(): MarkTodoCategoryDao

    abstract fun markTodoTaskDao(): MarkTodoTaskDao

    abstract fun markTodoDashboardDao(): MarkTodoDashboardDao

    abstract fun markTodoTagDao(): MarkTodoTagDao

    abstract fun scheduleEventDao(): ScheduleEventDao

    abstract fun scheduleProviderBindingDao(): ScheduleProviderBindingDao

    abstract fun scheduleSyncStateDao(): ScheduleSyncStateDao

    abstract fun frequencyEventDao(): FrequencyEventDao

    abstract fun personalMilestoneDao(): PersonalMilestoneDao

    abstract fun countdownEventDao(): CountdownEventDao

    abstract fun milestoneAiInsightDao(): MilestoneAiInsightDao

    abstract fun lifetimeSeedStateDao(): LifetimeSeedStateDao

    abstract fun watermarkTemplateDao(): WatermarkTemplateDao

    abstract fun idPhotoSizeDao(): IdPhotoSizeDao

    abstract fun altitudeRecordDao(): AltitudeRecordDao

    abstract fun noiseMeterRecordDao(): NoiseMeterRecordDao

    abstract fun speedTestRecordDao(): SpeedTestRecordDao

    abstract fun speedTestConfigDao(): SpeedTestConfigDao

    abstract fun bookkeepingCategoryDao(): BookkeepingCategoryDao

    abstract fun bookkeepingRecordDao(): BookkeepingRecordDao

    abstract fun teleprompterScriptDao(): TeleprompterScriptDao

    abstract fun dataDraftDao(): DataDraftDao

    abstract fun xiangqiGameDao(): XiangqiGameDao

    abstract fun xiangqiPlyDao(): XiangqiPlyDao

    abstract fun xiangqiAiTaskDao(): XiangqiAiTaskDao

    abstract fun weiqiDao(): WeiqiDao
    abstract fun gomokuGameDao(): GomokuGameDao

    abstract fun gomokuPlyDao(): GomokuPlyDao

    abstract fun gomokuAiTaskDao(): GomokuAiTaskDao

    abstract fun chessGameDao(): ChessGameDao

    abstract fun chessPlyDao(): ChessPlyDao

    abstract fun chessAiTaskDao(): ChessAiTaskDao

    abstract fun wheelDao(): WheelDao

    abstract fun chatMessageDao(): ChatMessageDao

    abstract fun chatSessionDao(): ChatSessionDao

    abstract fun recentAccessDao(): RecentAccessDao

    abstract fun blessingRecordDao(): BlessingRecordDao
    abstract fun blessingWishDao(): BlessingWishDao
    abstract fun blessingTabConfigDao(): BlessingTabConfigDao

    abstract fun poemDao(): PoemDao

    abstract fun habitDao(): HabitDao

    abstract fun habitCheckInDao(): HabitCheckInDao

    abstract fun aiDetectRecordDao(): AiDetectRecordDao

    abstract fun healthRecordDao(): HealthRecordDao

    abstract fun householdLocationDao(): HouseholdLocationDao

    abstract fun householdItemDao(): HouseholdItemDao

    abstract fun periodRecordDao(): PeriodRecordDao

    abstract fun voiceStudioRecordDao(): VoiceStudioRecordDao

    companion object {
        private val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `blessing_record` (
                        `id` TEXT NOT NULL,
                        `date` TEXT NOT NULL,
                        `type` TEXT NOT NULL,
                        `count` INTEGER NOT NULL DEFAULT 0,
                        `updated_at` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_blessing_record_date` ON `blessing_record` (`date`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_blessing_record_date_type` ON `blessing_record` (`date`, `type`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `blessing_wish` (
                        `date` TEXT NOT NULL,
                        `type` TEXT NOT NULL,
                        `content` TEXT NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        PRIMARY KEY(`date`, `type`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_blessing_wish_date` ON `blessing_wish` (`date`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `blessing_tab_config` (
                        `date` TEXT NOT NULL,
                        `type` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `subtitle` TEXT NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        PRIMARY KEY(`date`, `type`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `habit` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `icon_key` TEXT NOT NULL DEFAULT 'waterdrop',
                        `color_argb` INTEGER,
                        `repeat_type` TEXT NOT NULL DEFAULT 'DAILY',
                        `repeat_target` INTEGER NOT NULL DEFAULT 1,
                        `weekdays_mask` INTEGER NOT NULL DEFAULT 0,
                        `remind_minutes` INTEGER,
                        `note` TEXT,
                        `stats_enabled` INTEGER NOT NULL DEFAULT 1,
                        `sort_order` INTEGER NOT NULL DEFAULT 0,
                        `is_archived` INTEGER NOT NULL DEFAULT 0,
                        `created_at` INTEGER NOT NULL DEFAULT 0,
                        `updated_at` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `habit_check_in` (
                        `id` TEXT NOT NULL,
                        `habit_id` TEXT NOT NULL,
                        `date_epoch_day` INTEGER NOT NULL,
                        `checked_at` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`habit_id`) REFERENCES `habit`(`id`)
                            ON UPDATE CASCADE ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_habit_check_in_habit_id_date_epoch_day` ON `habit_check_in` (`habit_id`, `date_epoch_day`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_habit_check_in_date_epoch_day` ON `habit_check_in` (`date_epoch_day`)")
            }
        }

        // 139 已发布的 v4：诗词表包含 pinyin/translation，保留历史升级路径。
        private val MIGRATION_3_4 = object : androidx.room.migration.Migration(3, 4) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `poem` (
                        `id` INTEGER NOT NULL,
                        `title` TEXT NOT NULL,
                        `content` TEXT NOT NULL,
                        `author` TEXT NOT NULL,
                        `dynasty` TEXT NOT NULL,
                        `type` TEXT NOT NULL,
                        `aiInsight` TEXT,
                        `pinyin` TEXT,
                        `translation` TEXT,
                        `isFavorite` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_poem_createdAt` ON `poem` (`createdAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_poem_isFavorite` ON `poem` (`isFavorite`)")
            }
        }

        const val DB_NAME_PREFIX: String = "feature"

        // 语言切换后进程会冷重启（见 LocaleSwitchWatcher），Hilt @Singleton 注入的库实例
        // 因此总能对应当前语言；getInstanceOrCreate 内的懒切换是直连调用方
        // （如 FileTransferServer）在重启完成前的兜底。
        @Volatile
        private var INSTANCE: FeatureDatabase? = null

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

        fun getInstanceOrCreate(@ApplicationContext context: Context): FeatureDatabase {
            val currentLocale = LocaleUtils.getCurrentLocaleTag()
            val currentDbName = dbNameForLocale(currentLocale)

            val existing = INSTANCE
            if (existing != null && INSTANCE_LOCALE == currentLocale) {
                return existing
            }

            return synchronized(this) {
                if (INSTANCE != null && INSTANCE_LOCALE == currentLocale) {
                    return@synchronized INSTANCE!!
                }

                closeInstance()

                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    FeatureDatabase::class.java,
                    currentDbName
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        *Release140Migrations.feature,
                        *Release141Migrations.feature,
                        *Release145Migrations.feature,
                        *Release146Migrations.feature,
                        *Release147Migrations.feature,
                        *Release148Migrations.feature,
                        *Release151Migrations.feature,
                        *Release152Migrations.feature,
                        *Release153Migrations.feature,
                        *Release154Migrations.feature,
                        *Release155Migrations.feature,
                    )
                    .fallbackToDestructiveMigration(true)
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            // 预置数据按建库时的语言本地化（按 locale 分库，切语言建新库会重新走这里）
                            runCatching { seedMarkTodoPresets(context, db) }
                                .onFailure { it.printStackTrace() }
                        }

                        override fun onOpen(db: SupportSQLiteDatabase) {
                            super.onOpen(db)
                            // Ensure foreign keys are enforced.
                            db.execSQL("PRAGMA foreign_keys=ON")
                        }
                    })
                    .build()

                INSTANCE = instance
                INSTANCE_LOCALE = currentLocale
                instance
            }
        }

        /**
         * 待办事项预置种子（onCreate 时按当前语言写入本地化名称）。
         *
         * 历史版本用 res/raw/marktodo_presets.sql，非中/英语言会回落英文脏数据；
         * 改为字符串资源 + 参数绑定插入，各语言库各自本地化。
         */
        private fun seedMarkTodoPresets(context: Context, db: SupportSQLiteDatabase) {
            val now = System.currentTimeMillis()
            val dueDate2027 = java.util.Calendar.getInstance().apply {
                set(2027, java.util.Calendar.DECEMBER, 31, 0, 0, 0)
                set(java.util.Calendar.MILLISECOND, 0)
            }.timeInMillis

            val presetCategories = listOf(
                Triple("preset_2027_goals", R.string.marktodo_preset_cat_2027_title, R.string.marktodo_preset_cat_2027_desc) to "Flag",
                Triple("preset_life_goals", R.string.marktodo_preset_cat_life_title, R.string.marktodo_preset_cat_life_desc) to "Compass",
            )
            presetCategories.forEachIndexed { index, (meta, iconKey) ->
                val (categoryId, titleRes, descRes) = meta
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO marktodo_category
                        (id, title, icon_key, description, color_argb, is_pinned, sort_order, created_at, updated_at)
                    VALUES (?, ?, ?, ?, NULL, 0, ?, ?, ?)
                    """.trimIndent(),
                    arrayOf<Any>(
                        categoryId,
                        context.getString(titleRes),
                        iconKey,
                        context.getString(descRes),
                        index,
                        now,
                        now
                    )
                )
            }

            // 保留收集箱引导待办
            db.execSQL(
                """
                INSERT OR IGNORE INTO marktodo_task
                    (id, category_id, title, note, start_date, due_date, has_due_time, tags, is_completed, is_starred, sort_order, created_at, updated_at, deleted_at)
                VALUES (?, ?, ?, ?, ?, NULL, 0, '', 0, 0, 0, ?, ?, NULL)
                """.trimIndent(),
                arrayOf<Any?>(
                    "default_task_1",
                    null,
                    context.getString(R.string.marktodo_preset_task_title),
                    context.getString(R.string.marktodo_preset_task_note),
                    now,
                    now,
                    now
                )
            )

            val tagWork = context.getString(R.string.marktodo_preset_tag_work)
            val tagStudy = context.getString(R.string.marktodo_preset_tag_study)
            val tagLife = context.getString(R.string.marktodo_preset_tag_life)
            val tagHealth = context.getString(R.string.marktodo_preset_tag_health)
            val tagTravel = context.getString(R.string.marktodo_preset_tag_travel)

            val goals2027 = listOf(
                R.string.marktodo_preset_2027_1 to tagHealth,
                R.string.marktodo_preset_2027_2 to tagStudy,
                R.string.marktodo_preset_2027_3 to tagStudy,
                R.string.marktodo_preset_2027_4 to tagHealth,
                R.string.marktodo_preset_2027_5 to tagLife,
                R.string.marktodo_preset_2027_6 to tagTravel,
                R.string.marktodo_preset_2027_7 to tagLife,
                R.string.marktodo_preset_2027_8 to tagWork,
                R.string.marktodo_preset_2027_9 to tagLife,
                R.string.marktodo_preset_2027_10 to tagLife,
            )
            goals2027.forEachIndexed { index, (titleRes, tagName) ->
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO marktodo_task
                        (id, category_id, title, note, start_date, due_date, has_due_time, tags, is_completed, is_starred, sort_order, created_at, updated_at, deleted_at)
                    VALUES (?, ?, ?, NULL, ?, ?, 0, ?, 0, 0, ?, ?, ?, NULL)
                    """.trimIndent(),
                    arrayOf<Any?>(
                        "preset_2027_${index + 1}",
                        "preset_2027_goals",
                        context.getString(titleRes),
                        now,
                        dueDate2027,
                        tagName,
                        index,
                        now,
                        now
                    )
                )
            }

            val lifeGoals = listOf(
                R.string.marktodo_preset_life_1 to tagTravel,
                R.string.marktodo_preset_life_2 to tagStudy,
                R.string.marktodo_preset_life_3 to tagTravel,
                R.string.marktodo_preset_life_4 to tagLife,
                R.string.marktodo_preset_life_5 to tagStudy,
                R.string.marktodo_preset_life_6 to tagLife,
                R.string.marktodo_preset_life_7 to tagLife,
                R.string.marktodo_preset_life_8 to tagLife,
                R.string.marktodo_preset_life_9 to tagLife,
                R.string.marktodo_preset_life_10 to tagLife,
            )
            lifeGoals.forEachIndexed { index, (titleRes, tagName) ->
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO marktodo_task
                        (id, category_id, title, note, start_date, due_date, has_due_time, tags, is_completed, is_starred, sort_order, created_at, updated_at, deleted_at)
                    VALUES (?, ?, ?, NULL, ?, NULL, 0, ?, 0, 0, ?, ?, ?, NULL)
                    """.trimIndent(),
                    arrayOf<Any?>(
                        "preset_life_${index + 1}",
                        "preset_life_goals",
                        context.getString(titleRes),
                        now,
                        tagName,
                        index,
                        now,
                        now
                    )
                )
            }

            val tagNames = listOf(
                "preset_work" to tagWork,
                "preset_study" to tagStudy,
                "preset_life" to tagLife,
                "preset_health" to tagHealth,
                "preset_travel" to tagTravel,
            )
            // 与 feature/marktodo 的 PRESET_TAG_COLORS / PresetTagColors 保持一致
            val tagColors = listOf(-10777105, -7643914, -1292135, -15681151, -680437)
            tagNames.forEachIndexed { index, (tagId, tagName) ->
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO marktodo_tag
                        (id, name, color_argb, sort_order, is_preset, created_at, updated_at)
                    VALUES (?, ?, ?, ?, 1, ?, ?)
                    """.trimIndent(),
                    arrayOf<Any>(tagId, tagName, tagColors[index], index, now, now)
                )
            }
        }
    }
}
