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

/**
 * AppDatabase 162 → 165：`blog_article` 增加 `document_id` 与 `comment_count` 及 `document_id` 索引，
 * 供玩法文章评论入口与评论数角标直接读取 Strapi cuid 和本地计数。
 */
internal object Release165Migrations {
    const val VERSION = 165

    val app: Array<Migration> = arrayOf(
        object : Migration(Release162Migrations.VERSION, VERSION) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `blog_article` ADD COLUMN `document_id` TEXT")
                db.execSQL("ALTER TABLE `blog_article` ADD COLUMN `comment_count` INTEGER")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_blog_article_document_id` ON `blog_article` (`document_id`)"
                )
            }
        },
    )
}
