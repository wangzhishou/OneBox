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
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.database.product

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import com.shifenmiao.core.R
import com.shifenmiao.model.Source
import com.shifenmiao.model.channel.FlavorType

internal object ProductRankingCatalog {
    private const val SCREEN = "1138"
    private const val CATEGORY_ANCHOR_SCREEN = "1095"

    fun ensure(db: SupportSQLiteDatabase, context: Context) {
        if (FlavorType.fromName().isOverseas) return
        val query = """
            SELECT 1 FROM item anchor
            JOIN item_category anchor_category ON anchor_category.item_id = anchor.id
            WHERE anchor.list_type = 1 AND anchor.mini_program_id = '$CATEGORY_ANCHOR_SCREEN'
            AND NOT EXISTS (SELECT 1 FROM item WHERE list_type = 1 AND mini_program_id = '$SCREEN')
            LIMIT 1
        """.trimIndent()
        if (!db.query(query).use { it.moveToFirst() }) return
        db.beginTransaction()
        try {
            val now = System.currentTimeMillis()
            db.execSQL(
                """
                INSERT INTO item (source, list_type, title, description, url, mini_program_id,
                    placeholder, icon_name, keywords, recommend, is_online, created_at, updated_at)
                SELECT ?, 1, ?, ?, '', '$SCREEN', '', 'ShoppingCart',
                    'shopping products hot deals douyin ecommerce', 1, 1, ?, ?
                WHERE NOT EXISTS (SELECT 1 FROM item WHERE list_type = 1 AND mini_program_id = '$SCREEN')
                """.trimIndent(),
                arrayOf<Any>(
                    Source.SYSTEM.value,
                    context.getString(R.string.product_ranking),
                    context.getString(R.string.product_ranking_description),
                    now,
                    now,
                ),
            )
            db.execSQL(
                """
                INSERT OR IGNORE INTO item_category (item_id, category_id, created_at)
                SELECT product.id, anchor_category.category_id, ? FROM item product
                JOIN item anchor ON anchor.mini_program_id = '$CATEGORY_ANCHOR_SCREEN' AND anchor.list_type = 1
                JOIN item_category anchor_category ON anchor_category.item_id = anchor.id
                WHERE product.mini_program_id = '$SCREEN' AND product.source = ? AND product.list_type = 1
                """.trimIndent(),
                arrayOf<Any>(now, Source.SYSTEM.value),
            )
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }
}
