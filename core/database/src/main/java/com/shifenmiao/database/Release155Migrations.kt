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

internal object Release155Migrations {
    const val VERSION = 155

    val feature = arrayOf<Migration>(
        object : Migration(Release154Migrations.VERSION, VERSION) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS weiqi_game (
                        id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, mode TEXT NOT NULL,
                        size INTEGER NOT NULL, komi REAL NOT NULL, handicap INTEGER NOT NULL,
                        initial TEXT NOT NULL, firstTurn TEXT NOT NULL, currentPly INTEGER NOT NULL,
                        counting INTEGER NOT NULL, dead TEXT NOT NULL, result TEXT NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        rewardEligible INTEGER NOT NULL DEFAULT 0,
                        engine TEXT NOT NULL DEFAULT 'LOCAL',
                        difficulty TEXT NOT NULL DEFAULT 'NORMAL',
                        practice INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS weiqi_ply (
                        gameId TEXT NOT NULL, ply INTEGER NOT NULL, point INTEGER NOT NULL,
                        PRIMARY KEY(gameId, ply),
                        FOREIGN KEY(gameId) REFERENCES weiqi_game(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS voice_studio_record (
                        id TEXT NOT NULL PRIMARY KEY,
                        kind TEXT NOT NULL,
                        text TEXT NOT NULL,
                        provider TEXT NOT NULL,
                        voice_or_source TEXT NOT NULL DEFAULT '',
                        language_tag TEXT NOT NULL DEFAULT '',
                        speed REAL NOT NULL DEFAULT 1.0,
                        audio_path TEXT NOT NULL DEFAULT '',
                        audio_size INTEGER NOT NULL DEFAULT 0,
                        created_at INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_voice_studio_record_kind_created_at ON voice_studio_record (kind, created_at)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_voice_studio_record_created_at ON voice_studio_record (created_at)"
                )
            }
        },
    )
}
