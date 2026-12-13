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

package com.shifenmiao.database.passwordvault.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 密码保险箱条目实体。
 *
 * 所有敏感字段（密码、2FA 密钥与参数、完整 URL、自定义密文字段、备注等）均以加密后的字节数组形式存储。
 * - [payloadVersion] = 1：旧版逐条 PBKDF2 加密，首次解锁时自动事务迁移至 v2；
 * - [payloadVersion] = 2：新版信封加密（Argon2id + 随机 256-bit DEK + AES-256-GCM with AAD=entryId）。
 */
@Entity(
    tableName = "password_vault_entry",
    indices = [
        Index(value = ["category_id"]),
        Index(value = ["updated_at"]),
    ]
)
data class PasswordVaultEntryEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "title") val title: String,
    @ColumnInfo(name = "category_id") val categoryId: String,
    @ColumnInfo(name = "account") val account: String? = null,
    @ColumnInfo(name = "encrypted_payload") val encryptedPayload: ByteArray,
    @ColumnInfo(name = "salt") val salt: ByteArray,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "has_totp", defaultValue = "0") val hasTotp: Boolean = false,
    @ColumnInfo(name = "totp_issuer") val totpIssuer: String? = null,
    @ColumnInfo(name = "url_host") val urlHost: String? = null,
    @ColumnInfo(name = "icon_key") val iconKey: String? = null,
    @ColumnInfo(name = "expires_at") val expiresAt: Long? = null,
    @ColumnInfo(name = "payload_version", defaultValue = "1") val payloadVersion: Int = PAYLOAD_VERSION_V1,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as PasswordVaultEntryEntity

        if (id != other.id) return false
        if (title != other.title) return false
        if (categoryId != other.categoryId) return false
        if (account != other.account) return false
        if (!encryptedPayload.contentEquals(other.encryptedPayload)) return false
        if (!salt.contentEquals(other.salt)) return false
        if (createdAt != other.createdAt) return false
        if (updatedAt != other.updatedAt) return false
        if (hasTotp != other.hasTotp) return false
        if (totpIssuer != other.totpIssuer) return false
        if (urlHost != other.urlHost) return false
        if (iconKey != other.iconKey) return false
        if (expiresAt != other.expiresAt) return false
        if (payloadVersion != other.payloadVersion) return false

        return true
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + title.hashCode()
        result = 31 * result + categoryId.hashCode()
        result = 31 * result + (account?.hashCode() ?: 0)
        result = 31 * result + encryptedPayload.contentHashCode()
        result = 31 * result + salt.contentHashCode()
        result = 31 * result + createdAt.hashCode()
        result = 31 * result + updatedAt.hashCode()
        result = 31 * result + hasTotp.hashCode()
        result = 31 * result + (totpIssuer?.hashCode() ?: 0)
        result = 31 * result + (urlHost?.hashCode() ?: 0)
        result = 31 * result + (iconKey?.hashCode() ?: 0)
        result = 31 * result + (expiresAt?.hashCode() ?: 0)
        result = 31 * result + payloadVersion
        return result
    }

    companion object {
        const val PAYLOAD_VERSION_V1 = 1
        const val PAYLOAD_VERSION_V2 = 2
    }
}
