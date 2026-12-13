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

package com.shifenmiao.database.passwordvault.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 密码保险箱主密钥信封元信息（单行表，固定主键 [SINGLETON_ID] = 1）。
 *
 * 仅存储 KDF 参数、随机盐与被 KEK 包裹的随机 256-bit DEK 密文，绝不明文落盘任何密钥或口令：
 * - Slot 1 ([wrappedDekSlotPassword])：主口令（默认复用全局授权码，或用户主动升级的独立主口令）经 Argon2id 派生 KEK 包裹，跨设备随 `.onebox` 备份 100% 可恢复；
 * - Slot 2 ([wrappedDekSlotBiometric])：可选本机生物识别（Android Keystore AES-GCM）包裹，仅本机有效，换机恢复后自动失效并无感回退 Slot 1。
 */
@Entity(tableName = "password_vault_meta")
data class PasswordVaultMetaEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: Int = SINGLETON_ID,
    @ColumnInfo(name = "kdf_algorithm") val kdfAlgorithm: String = DEFAULT_KDF_ALGORITHM,
    @ColumnInfo(name = "kdf_salt") val kdfSalt: ByteArray,
    @ColumnInfo(name = "kdf_memory_kb") val kdfMemoryKb: Int,
    @ColumnInfo(name = "kdf_iterations") val kdfIterations: Int,
    @ColumnInfo(name = "kdf_parallelism") val kdfParallelism: Int,
    @ColumnInfo(name = "wrapped_dek_slot_password") val wrappedDekSlotPassword: ByteArray,
    @ColumnInfo(name = "wrapped_dek_slot_biometric") val wrappedDekSlotBiometric: ByteArray? = null,
    @ColumnInfo(name = "biometric_key_alias") val biometricKeyAlias: String? = null,
    @ColumnInfo(name = "uses_independent_master_password", defaultValue = "0")
    val usesIndependentMasterPassword: Boolean = false,
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as PasswordVaultMetaEntity

        if (id != other.id) return false
        if (kdfAlgorithm != other.kdfAlgorithm) return false
        if (!kdfSalt.contentEquals(other.kdfSalt)) return false
        if (kdfMemoryKb != other.kdfMemoryKb) return false
        if (kdfIterations != other.kdfIterations) return false
        if (kdfParallelism != other.kdfParallelism) return false
        if (!wrappedDekSlotPassword.contentEquals(other.wrappedDekSlotPassword)) return false
        if (wrappedDekSlotBiometric != null) {
            if (other.wrappedDekSlotBiometric == null) return false
            if (!wrappedDekSlotBiometric.contentEquals(other.wrappedDekSlotBiometric)) return false
        } else if (other.wrappedDekSlotBiometric != null) return false
        if (biometricKeyAlias != other.biometricKeyAlias) return false
        if (usesIndependentMasterPassword != other.usesIndependentMasterPassword) return false
        if (updatedAt != other.updatedAt) return false

        return true
    }

    override fun hashCode(): Int {
        var result = id
        result = 31 * result + kdfAlgorithm.hashCode()
        result = 31 * result + kdfSalt.contentHashCode()
        result = 31 * result + kdfMemoryKb
        result = 31 * result + kdfIterations
        result = 31 * result + kdfParallelism
        result = 31 * result + wrappedDekSlotPassword.contentHashCode()
        result = 31 * result + (wrappedDekSlotBiometric?.contentHashCode() ?: 0)
        result = 31 * result + (biometricKeyAlias?.hashCode() ?: 0)
        result = 31 * result + usesIndependentMasterPassword.hashCode()
        result = 31 * result + updatedAt.hashCode()
        return result
    }

    companion object {
        const val SINGLETON_ID = 1
        const val DEFAULT_KDF_ALGORITHM = "argon2id"
    }
}
