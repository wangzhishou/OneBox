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

internal object Release154Migrations {
    const val VERSION = 154

    val feature: Array<Migration> = arrayOf(
        object : Migration(Release153Migrations.VERSION, VERSION) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `noise_meter_record` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `recordedAt` INTEGER NOT NULL,
                        `durationSeconds` INTEGER NOT NULL,
                        `avgDb` REAL NOT NULL,
                        `minDb` REAL NOT NULL,
                        `maxDb` REAL NOT NULL,
                        `exceedSeconds` INTEGER NOT NULL,
                        `thresholdDb` REAL NOT NULL,
                        `weightingMode` TEXT NOT NULL,
                        `sceneTag` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `samplesCsv` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        },
    )
}
