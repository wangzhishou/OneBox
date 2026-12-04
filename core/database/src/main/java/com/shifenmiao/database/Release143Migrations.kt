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

internal object Release143Migrations {
    const val VERSION = 143

    val app: Array<Migration> = arrayOf(
        object : Migration(142, VERSION) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS editor_ai_usage (
                        id TEXT NOT NULL PRIMARY KEY, source TEXT NOT NULL, action TEXT NOT NULL,
                        engine TEXT NOT NULL, model TEXT NOT NULL, createdAt INTEGER NOT NULL,
                        status TEXT NOT NULL, totalTokens INTEGER, inputTokens INTEGER, outputTokens INTEGER
                    )
                    """.trimIndent()
                )
            }
        },
    )
}
