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

package com.shifenmiao.database.passwordvault.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.shifenmiao.database.passwordvault.entity.PasswordVaultEntryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PasswordVaultEntryDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: PasswordVaultEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<PasswordVaultEntryEntity>)

    @Query("SELECT * FROM password_vault_entry ORDER BY updated_at DESC")
    fun observeAll(): Flow<List<PasswordVaultEntryEntity>>

    @Query("SELECT * FROM password_vault_entry WHERE has_totp = 1 ORDER BY updated_at DESC")
    fun observeTotpEntries(): Flow<List<PasswordVaultEntryEntity>>

    @Query("SELECT * FROM password_vault_entry ORDER BY updated_at DESC")
    suspend fun getAll(): List<PasswordVaultEntryEntity>

    @Query("SELECT * FROM password_vault_entry WHERE payload_version = 1")
    suspend fun getLegacyEntries(): List<PasswordVaultEntryEntity>

    @Query("SELECT * FROM password_vault_entry WHERE id = :entryId LIMIT 1")
    suspend fun getById(entryId: String): PasswordVaultEntryEntity?

    @Query("DELETE FROM password_vault_entry WHERE id = :entryId")
    suspend fun deleteById(entryId: String)

    @Query("DELETE FROM password_vault_entry")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM password_vault_entry")
    suspend fun count(): Int
}
