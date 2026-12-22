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

package com.wanbaohe.database.catalog

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import com.shifenmiao.core.R
import com.shifenmiao.model.Source
import com.shifenmiao.model.channel.FlavorType

/** Inherit localized categories from an existing tool until a CMS item is available. */
internal enum class BuiltInToolCatalog(
    val screen: String,
    private val anchorScreen: String,
    private val title: Int,
    private val description: Int,
    private val icon: String,
    private val keywords: String,
    private val recommended: Int = 0,
    private val online: Int = 0,
) {
    PeriodicTable(
        "1140", "1049", R.string.periodic_title, R.string.periodic_description,
        "Science", "periodic table elements chemistry atom 元素周期表 化学 原子"
    ),
    Constellation(
        "1141", "1098", R.string.constellation_title, R.string.constellation_description,
        "Constellation", "constellation zodiac horoscope star 3d synastry 星座 星盘 星座查询 二十八星宿 合盘"
    ),
    ChineseZodiac(
        "1142", "1098", R.string.chinese_zodiac_title, R.string.chinese_zodiac_description,
        "ChineseZodiac", "chinese zodiac shengxiao 3d ganzhi wuxing sanhe liuhe 十二生肖 生肖 属相 干支 纳音五行 立春 合盘 配对"
    ),
    ProductRanking(
        "1138", "1095", R.string.product_ranking, R.string.product_ranking_description,
        "ShoppingCart", "shopping products hot deals douyin ecommerce", recommended = 1, online = 1
    );

    fun ensure(db: SupportSQLiteDatabase, context: Context) {
        if (this == ProductRanking && FlavorType.fromName().isOverseas) return
        val query = """
            SELECT 1 FROM item anchor
            JOIN item_category anchor_category ON anchor_category.item_id = anchor.id
            WHERE anchor.list_type = 1 AND anchor.mini_program_id = '$anchorScreen'
            AND NOT EXISTS (SELECT 1 FROM item WHERE list_type = 1 AND mini_program_id = '$screen')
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
                SELECT ?, 1, ?, ?, '', '$screen', '', ?, ?, ?, ?, ?, ?
                WHERE NOT EXISTS (SELECT 1 FROM item WHERE list_type = 1 AND mini_program_id = '$screen')
                """.trimIndent(),
                arrayOf<Any>(
                    Source.SYSTEM.value,
                    context.getString(title),
                    context.getString(description),
                    icon, keywords, recommended, online,
                    now,
                    now,
                ),
            )
            db.execSQL(
                """
                INSERT OR IGNORE INTO item_category (item_id, category_id, created_at)
                SELECT tool.id, anchor_category.category_id, ? FROM item tool
                JOIN item anchor ON anchor.mini_program_id = '$anchorScreen' AND anchor.list_type = 1
                JOIN item_category anchor_category ON anchor_category.item_id = anchor.id
                WHERE tool.mini_program_id = '$screen' AND tool.source = ? AND tool.list_type = 1
                """.trimIndent(),
                arrayOf<Any>(now, Source.SYSTEM.value),
            )
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }
}
