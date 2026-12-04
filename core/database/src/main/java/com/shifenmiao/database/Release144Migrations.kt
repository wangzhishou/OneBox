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
 *     http://www.apache.org/licenses/LICENSE-2.0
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

internal object Release144Migrations {
    const val VERSION = 144

    val app: Array<Migration> = arrayOf(
        object : Migration(143, VERSION) {
            override fun migrate(db: SupportSQLiteDatabase) {
                addColumnIfMissing(
                    db = db,
                    table = "theme_preset",
                    column = "draw_container_shadows",
                    definition = "INTEGER NOT NULL DEFAULT 0",
                )
                // 组件圆角从全局外观（DataStore）归入主题预设。
                // DEFAULT 1.0 = 100% 标准圆角，历史主题一律保持默认圆角。
                addColumnIfMissing(
                    db = db,
                    table = "theme_preset",
                    column = "corner_radius_scale",
                    definition = "REAL NOT NULL DEFAULT 1.0",
                )
            }
        },
    )

    /**
     * 列已存在则跳过：143→144 期间该迁移可能被重复执行（例如用户从更早版本一路升上来，
     * 或开发期反复改版本号），直接 ALTER 会抛 duplicate column。
     */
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
