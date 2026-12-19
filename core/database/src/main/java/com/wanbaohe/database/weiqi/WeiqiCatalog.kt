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

package com.wanbaohe.database.weiqi

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import com.shifenmiao.core.R
import com.shifenmiao.model.Source

/**
 * 本地游戏入口沿用同语言五子棋条目的分类，不假造国内/海外 CMS 的 remoteId 或 documentId。
 * 首装在种子事务末尾补齐，升级在打开已有库时补齐。正式条目同步后保留原行的收藏和点击记录。
 */
internal object WeiqiCatalog {
    const val SCREEN = "1133"

    fun ensure(db: SupportSQLiteDatabase, context: Context) {
        val query = """
            SELECT 1 FROM item WHERE list_type = 1 AND mini_program_id = '1103'
            AND NOT EXISTS (SELECT 1 FROM item WHERE list_type = 1 AND mini_program_id = '1133')
            LIMIT 1
        """.trimIndent()
        if (!db.query(query).use { it.moveToFirst() }) return
        db.beginTransaction()
        try {
            val now = System.currentTimeMillis()
            db.execSQL(
                """
                INSERT INTO item (source, list_type, title, description, url, mini_program_id, placeholder,
                    icon_name, keywords, created_at, updated_at)
                SELECT ?, 1, ?, ?, '', '1133', '', 'WeiqiRouter', 'go board game weiqi baduk igo sgf', ?, ?
                WHERE NOT EXISTS (SELECT 1 FROM item WHERE list_type = 1 AND mini_program_id = '1133')
                """.trimIndent(),
                arrayOf<Any>(Source.SYSTEM.value, context.getString(R.string.weiqi_title),
                    context.getString(R.string.weiqi_description), now, now),
            )
            db.execSQL(
                """
                INSERT OR IGNORE INTO item_category (item_id, category_id, created_at)
                SELECT w.id, c.category_id, ? FROM item w
                JOIN item g ON g.mini_program_id = '1103' AND g.list_type = 1
                JOIN item_category c ON c.item_id = g.id
                WHERE w.mini_program_id = '1133' AND w.source = ? AND w.list_type = 1
                """.trimIndent(),
                arrayOf<Any>(now, Source.SYSTEM.value),
            )
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }
}
