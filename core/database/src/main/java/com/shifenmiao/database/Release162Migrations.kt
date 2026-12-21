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

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.shifenmiao.model.Source
import com.shifenmiao.storage.AppSharedStorage

/**
 * App 1.6.2 (versionCode 162) 的 AppDatabase 迁移入口（145 → 162）。
 *
 * 变更内容（渐进式分类优化第一步）：
 * 1. `category` 表新增 `sort_order INTEGER NOT NULL DEFAULT 0`，承载服务端 `category.order`；
 * 2. 一次性归并历史种子遗留的 10 条 `source = REMOTE` 且 `document_id IS NULL` 的旧中文分类行：
 *    若同 `document_id` 的规范行已存在，把 `item_category` 引用（含用户 `LOCAL` 书签/笔记）
 *    全部迁至规范行后再删除旧行；若规范行尚未存在，直接回填 `document_id`。
 */
internal object Release162Migrations {
    const val VERSION = 162

    /** 历史上无 document_id 的 10 条默认远程分类名 → 规范 Strapi document_id 映射。 */
    private val LEGACY_REMOTE_CATEGORY_DOC_IDS: List<Pair<String, String>> = listOf(
        "IT技术" to "mtixsjcfkahy9bem4ha5rzt4",
        "生活实用" to "arfof76zmn0mnedzgfw6lz5q",
        "学习提升" to "vahyhxh0nqlzdwnsqtjmlan9",
        "创作生成" to "c08zag2vssli40cmc8o0gdnn",
        "智能助理" to "elt5dmsk7608x2t8rl1jsny9",
        "图像处理" to "khrkmz3ss1k9b6bj0i8ufytw",
        "休闲娱乐" to "dcvdrnt71y0d7w9c7y7izeed",
        "文件处理" to "itm8b6jd1pzqi9ozx76nlsx8",
        "个人助理" to "gm8k96cqnsu59noi8ce8kkmr",
        "收藏导航" to "lxgzomd8n397mnvcodoebtu1",
    )

    val app: Array<Migration> = arrayOf(
        object : Migration(Release145Migrations.VERSION, VERSION) {
            override fun migrate(db: SupportSQLiteDatabase) {
                migrateApp145To162(db)
            }
        },
    )

    private fun migrateApp145To162(db: SupportSQLiteDatabase) {
        addColumnIfMissing(db, "category", "sort_order", "INTEGER NOT NULL DEFAULT 0")
        consolidateLegacyRemoteCategories(db)
    }

    /**
     * 幂等归并无 `document_id` 的历史远程分类行（供 145→162 迁移与首次建库 onCreate 复用）。
     * 先做轻量存在性探针，无待归并行时零扫描直接返回；有待归并行时整批包裹在事务中，
     * 避免中途中断或与同步线程交错触发 `item_category` 的 `ON DELETE RESTRICT`。
     */
    fun consolidateLegacyRemoteCategories(db: SupportSQLiteDatabase) {
        val remoteSource = Source.REMOTE.value
        val hasLegacy = queryIntOrNull(
            db,
            "SELECT 1 FROM category WHERE source = ? AND (document_id IS NULL OR document_id = '') LIMIT 1",
            arrayOf(remoteSource.toString()),
        ) != null
        if (!hasLegacy) return

        val remappedIds = mutableMapOf<Int, Int>()
        db.beginTransaction()
        try {
            for ((legacyName, canonicalDocId) in LEGACY_REMOTE_CATEGORY_DOC_IDS) {
                val legacyId = queryIntOrNull(
                    db,
                    "SELECT id FROM category WHERE source = ? AND name = ? AND (document_id IS NULL OR document_id = '') LIMIT 1",
                    arrayOf(remoteSource.toString(), legacyName),
                ) ?: continue

                val canonicalId = queryIntOrNull(
                    db,
                    "SELECT id FROM category WHERE source = ? AND document_id = ? LIMIT 1",
                    arrayOf(remoteSource.toString(), canonicalDocId),
                )

                if (canonicalId != null && canonicalId != legacyId) {
                    // 把所有挂在旧 NULL 行上的条目（含 LOCAL 书签/笔记）迁到规范行，避免 RESTRICT 失败与分类分裂。
                    db.execSQL(
                        """
                        INSERT OR IGNORE INTO item_category (item_id, category_id, created_at)
                        SELECT item_id, ?, created_at FROM item_category WHERE category_id = ?
                        """.trimIndent(),
                        arrayOf<Any>(canonicalId, legacyId),
                    )
                    db.execSQL(
                        "DELETE FROM item_category WHERE category_id = ?",
                        arrayOf<Any>(legacyId),
                    )
                    db.execSQL(
                        "DELETE FROM category WHERE id = ?",
                        arrayOf<Any>(legacyId),
                    )
                    remappedIds[legacyId] = canonicalId
                } else {
                    db.execSQL(
                        "UPDATE category SET document_id = ? WHERE id = ?",
                        arrayOf<Any>(canonicalDocId, legacyId),
                    )
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        if (remappedIds.isNotEmpty()) {
            // 记录已合并删除的 legacyId → canonicalId，供同语言的 FeatureDatabase 草稿恢复时透明重映射。
            runCatching { AppSharedStorage.saveLegacyCategoryIdRemap(remappedIds) }
        }
    }

    private fun queryIntOrNull(
        db: SupportSQLiteDatabase,
        sql: String,
        bindArgs: Array<String>,
    ): Int? = db.query(sql, bindArgs).use { cursor ->
        if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getInt(0) else null
    }

    private fun addColumnIfMissing(
        db: SupportSQLiteDatabase,
        table: String,
        column: String,
        definition: String,
    ) {
        val exists = db.query("PRAGMA table_info(`$table`)").use { cursor ->
            val nameIndex = cursor.getColumnIndexOrThrow("name")
            var found = false
            while (cursor.moveToNext()) {
                if (cursor.getString(nameIndex) == column) {
                    found = true
                    break
                }
            }
            found
        }
        if (!exists) {
            db.execSQL("ALTER TABLE `$table` ADD COLUMN `$column` $definition")
        }
    }
}
