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

package com.wanbaohe.passwordvault.service

import android.content.Context
import android.net.Uri
import com.shifenmiao.database.activity.ActivityLogRecorder
import com.shifenmiao.database.passwordvault.entity.PasswordVaultCategoryEntity
import com.shifenmiao.database.passwordvault.entity.PasswordVaultEntryEntity
import com.shifenmiao.database.passwordvault.repo.PasswordVaultRepository
import com.wanbaohe.passwordvault.R
import com.wanbaohe.passwordvault.crypto.VaultCrypto
import com.wanbaohe.passwordvault.crypto.VaultSessionManager
import com.wanbaohe.passwordvault.importexport.ParsedPasswordItem
import com.wanbaohe.passwordvault.importexport.PasswordImportCandidate
import com.wanbaohe.passwordvault.importexport.PasswordImportResult
import com.wanbaohe.passwordvault.model.PasswordVaultCategoryUi
import com.wanbaohe.passwordvault.model.SecretField
import com.wanbaohe.passwordvault.model.VaultEntry
import com.wanbaohe.passwordvault.otp.OtpImportCandidate
import com.wanbaohe.passwordvault.otp.OtpImportResult
import com.wanbaohe.passwordvault.otp.VaultOtpConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

interface PasswordVaultService {
    suspend fun hasEntries(): Boolean
    fun observeEntrySummaries(): Flow<List<VaultEntry>>
    fun observeUnlockedTotpEntries(): Flow<List<VaultEntry>>
    suspend fun getEntrySummary(entryId: String): VaultEntry?
    suspend fun getEntry(entryId: String): VaultEntry?
    suspend fun saveEntry(entry: VaultEntry): String
    suspend fun deleteEntry(entryId: String): Boolean
    suspend fun incrementHotpCounter(entryId: String): VaultEntry?
    suspend fun prepareOtpImportCandidates(configs: List<VaultOtpConfig>): List<OtpImportCandidate>
    suspend fun importOtpConfigs(configs: List<VaultOtpConfig>, categoryId: String? = null): OtpImportResult
    suspend fun preparePasswordImportCandidates(items: List<ParsedPasswordItem>): List<PasswordImportCandidate>
    suspend fun importPasswordEntries(items: List<ParsedPasswordItem>, categoryId: String? = null): PasswordImportResult

    fun observeCategories(): Flow<List<PasswordVaultCategoryUi>>
    suspend fun getAllCategories(): List<PasswordVaultCategoryUi>
    suspend fun addCategory(name: String): String
    suspend fun renameCategory(categoryId: String, newName: String)
    suspend fun deleteCategory(categoryId: String)
    suspend fun reorderCategories(orderedIds: List<String>)
    suspend fun ensureDefaultCategories()
}

@Singleton
class PasswordVaultServiceImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: PasswordVaultRepository,
    private val sessionManager: VaultSessionManager,
    private val activityLogRecorder: ActivityLogRecorder,
) : PasswordVaultService {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    // 串行化 HOTP 计数器自增，避免快速连点或列表/详情并发触发丢失递增
    private val hotpCounterMutex = Mutex()

    // ── Entry ────────────────────────────────────────────

    override suspend fun hasEntries(): Boolean = repository.hasEntries()

    override fun observeEntrySummaries(): Flow<List<VaultEntry>> {
        return combine(
            repository.observeAll(),
            repository.observeCategories(),
        ) { entries, categories ->
            val byId = categories.associateBy { it.id }
            entries.map { entity -> entity.toSummary(byId[entity.categoryId]) }
        }
    }

    override fun observeUnlockedTotpEntries(): Flow<List<VaultEntry>> {
        return combine(
            repository.observeTotpEntries(),
            repository.observeCategories(),
            sessionManager.isUnlocked,
        ) { entities, categories, unlocked ->
            if (!unlocked || entities.isEmpty()) {
                emptyList()
            } else {
                val byId = categories.associateBy { it.id }
                withContext(Dispatchers.Default) {
                    sessionManager.withDek { dek ->
                        entities.mapNotNull { entity ->
                            decryptEntityWithDek(dek, entity, byId[entity.categoryId])
                                ?.takeIf { it.otp != null }
                        }
                    } ?: emptyList()
                }
            }
        }
    }

    override suspend fun saveEntry(entry: VaultEntry): String {
        val resolvedCategoryId = entry.categoryId.takeIf { it.isNotBlank() }
            ?: repository.getAllCategories().firstOrNull()?.id
            ?: run {
                ensureDefaultCategories()
                DEFAULT_CATEGORY_LOGIN
            }

        val entryId = entry.id.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        val isUpdate = entry.id.isNotBlank() && repository.getById(entryId) != null
        val normalizedUrl = entry.url.trim()
        val normalizedOtp = entry.otp?.let {
            it.copy(
                secretBase32 = it.normalizedSecret,
                issuer = it.issuer.trim(),
                label = it.label.trim(),
            )
        }
        val payload = VaultPayload(
            password = entry.password,
            url = normalizedUrl,
            secretFields = entry.secretFields,
            note = entry.note,
            otp = normalizedOtp,
        )
        val jsonString = json.encodeToString(payload)
        val encryptedBundle = withContext(Dispatchers.Default) {
            sessionManager.withDek { dek ->
                VaultCrypto.encryptPayloadV2(
                    plaintext = jsonString,
                    dek = dek,
                    entryId = entryId,
                )
            } ?: error("vault_not_unlocked")
        }

        val now = System.currentTimeMillis()
        val title = entry.title.trim()
        val entity = PasswordVaultEntryEntity(
            id = entryId,
            title = title,
            categoryId = resolvedCategoryId,
            account = entry.account?.trim()?.takeIf { it.isNotBlank() },
            encryptedPayload = encryptedBundle,
            salt = ByteArray(0),
            createdAt = entry.createdAt.takeIf { it > 0 } ?: now,
            updatedAt = now,
            hasTotp = normalizedOtp != null,
            totpIssuer = normalizedOtp?.issuer?.takeIf { it.isNotBlank() },
            urlHost = extractHost(normalizedUrl),
            iconKey = entry.iconKey,
            expiresAt = entry.expiresAt,
            payloadVersion = PasswordVaultEntryEntity.PAYLOAD_VERSION_V2,
        )
        repository.save(entity)

        recordSafeAuditLog(
            entryId = entryId,
            actionType = if (isUpdate) "UPDATE" else "CREATE",
            title = title,
            tab = if (normalizedOtp != null && entry.password.isBlank()) "totp" else "all",
        )
        return entryId
    }

    override suspend fun getEntrySummary(entryId: String): VaultEntry? {
        val entity = repository.getById(entryId) ?: return null
        val category = repository.getCategoryById(entity.categoryId)
        return entity.toSummary(category)
    }

    override suspend fun getEntry(entryId: String): VaultEntry? {
        val entity = repository.getById(entryId) ?: return null
        val category = repository.getCategoryById(entity.categoryId)
        return withContext(Dispatchers.Default) {
            sessionManager.withDek { dek ->
                decryptEntityWithDek(dek, entity, category)
            }
        }
    }

    override suspend fun deleteEntry(entryId: String): Boolean {
        if (!sessionManager.isUnlocked.value) return false
        val existing = repository.getById(entryId) ?: return false
        repository.delete(entryId)
        recordSafeAuditLog(
            entryId = entryId,
            actionType = "DELETE",
            title = existing.title,
            tab = if (existing.hasTotp) "totp" else "all",
        )
        return true
    }

    override suspend fun incrementHotpCounter(entryId: String): VaultEntry? =
        hotpCounterMutex.withLock {
            if (!sessionManager.isUnlocked.value) return@withLock null
            repository.runInTransaction {
                val current = getEntry(entryId) ?: return@runInTransaction null
                val otp = current.otp ?: return@runInTransaction current
                val updated = current.copy(
                    otp = otp.copy(counter = otp.counter + 1L),
                    updatedAt = System.currentTimeMillis(),
                )
                saveEntry(updated)
                updated
            }
        }

    override suspend fun prepareOtpImportCandidates(
        configs: List<VaultOtpConfig>,
    ): List<OtpImportCandidate> {
        val existingSecrets = withContext(Dispatchers.Default) {
            val existingEntities = repository.getAll().filter { it.hasTotp }
            sessionManager.withDek { dek ->
                existingEntities.mapNotNull { entity ->
                    decryptEntityWithDek(dek, entity, null)?.otp?.normalizedSecret
                }.toSet()
            } ?: emptySet()
        }
        val seenInBatch = mutableSetOf<String>()
        return configs.map { config ->
            val normalized = config.normalizedSecret
            val duplicate = normalized in existingSecrets || !seenInBatch.add(normalized)
            OtpImportCandidate(
                config = config.copy(secretBase32 = normalized),
                isDuplicate = duplicate,
                selected = !duplicate,
            )
        }
    }

    override suspend fun importOtpConfigs(
        configs: List<VaultOtpConfig>,
        categoryId: String?,
    ): OtpImportResult {
        if (configs.isEmpty()) return OtpImportResult(0, 0)
        ensureDefaultCategories()
        val resolvedCategoryId = categoryId?.takeIf { it.isNotBlank() }
            ?: repository.getAllCategories().firstOrNull()?.id
            ?: DEFAULT_CATEGORY_LOGIN

        val existingSecrets = withContext(Dispatchers.Default) {
            val existingEntities = repository.getAll().filter { it.hasTotp }
            sessionManager.withDek { dek ->
                existingEntities.mapNotNull { entity ->
                    decryptEntityWithDek(dek, entity, null)?.otp?.normalizedSecret
                }.toMutableSet()
            } ?: error("vault_not_unlocked")
        }

        val now = System.currentTimeMillis()
        var skipped = 0
        val newEntities = withContext(Dispatchers.Default) {
            sessionManager.withDek { dek ->
                configs.mapIndexedNotNull { index, rawConfig ->
                    val normalizedSecret = rawConfig.normalizedSecret
                    if (!existingSecrets.add(normalizedSecret)) {
                        skipped++
                        return@mapIndexedNotNull null
                    }
                    val otpConfig = rawConfig.copy(
                        secretBase32 = normalizedSecret,
                        issuer = rawConfig.issuer.trim(),
                        label = rawConfig.label.trim(),
                    )
                    val entryId = UUID.randomUUID().toString()
                    val title = otpConfig.issuer.ifBlank { otpConfig.label.ifBlank { "2FA" } }
                    val account = otpConfig.label.takeIf { it.isNotBlank() && it != title }
                    val payload = VaultPayload(otp = otpConfig)
                    val encrypted = VaultCrypto.encryptPayloadV2(
                        plaintext = json.encodeToString(payload),
                        dek = dek,
                        entryId = entryId,
                    )
                    PasswordVaultEntryEntity(
                        id = entryId,
                        title = title,
                        categoryId = resolvedCategoryId,
                        account = account,
                        encryptedPayload = encrypted,
                        salt = ByteArray(0),
                        createdAt = now + index,
                        updatedAt = now + index,
                        hasTotp = true,
                        totpIssuer = otpConfig.issuer.takeIf { it.isNotBlank() },
                        urlHost = null,
                        iconKey = null,
                        expiresAt = null,
                        payloadVersion = PasswordVaultEntryEntity.PAYLOAD_VERSION_V2,
                    )
                }
            } ?: error("vault_not_unlocked")
        }

        if (newEntities.isNotEmpty()) {
            repository.saveAll(newEntities)
            recordSafeAuditLog(
                entryId = "*",
                actionType = "IMPORT_OTP",
                title = context.getString(R.string.password_vault_audit_import_otp, newEntities.size),
                tab = "totp",
            )
        }
        return OtpImportResult(
            importedCount = newEntities.size,
            skippedDuplicateCount = skipped,
        )
    }

    override suspend fun preparePasswordImportCandidates(
        items: List<ParsedPasswordItem>,
    ): List<PasswordImportCandidate> = withContext(Dispatchers.Default) {
        val existingKeys = repository.getAll().map { entity ->
            dedupKeyForPassword(
                urlHost = entity.urlHost,
                title = entity.title,
                account = entity.account,
            )
        }.toSet()
        val seenInBatch = mutableSetOf<String>()
        items.map { item ->
            val key = dedupKeyForPassword(
                urlHost = extractHost(item.url),
                title = item.title,
                account = item.account,
            )
            val duplicate = key in existingKeys || !seenInBatch.add(key)
            PasswordImportCandidate(
                item = item,
                isDuplicate = duplicate,
                selected = !duplicate,
            )
        }
    }

    override suspend fun importPasswordEntries(
        items: List<ParsedPasswordItem>,
        categoryId: String?,
    ): PasswordImportResult {
        if (items.isEmpty()) return PasswordImportResult(0, 0)
        ensureDefaultCategories()
        val resolvedCategoryId = categoryId?.takeIf { it.isNotBlank() }
            ?: DEFAULT_CATEGORY_LOGIN
        val fallbackTitle = context.getString(R.string.password_vault_entry_password)

        val now = System.currentTimeMillis()
        var skipped = 0
        val newEntities = withContext(Dispatchers.Default) {
            val existingKeys = repository.getAll().map { entity ->
                dedupKeyForPassword(
                    urlHost = entity.urlHost,
                    title = entity.title,
                    account = entity.account,
                )
            }.toMutableSet()

            sessionManager.withDek { dek ->
                items.mapIndexedNotNull { index, item ->
                    val normalizedUrl = item.url.trim()
                    val normalizedOtp = item.otp?.let {
                        it.copy(
                            secretBase32 = it.normalizedSecret,
                            issuer = it.issuer.trim(),
                            label = it.label.trim(),
                        )
                    }
                    if (item.password.isEmpty() && normalizedOtp == null) {
                        skipped++
                        return@mapIndexedNotNull null
                    }
                    val title = item.title.trim().ifBlank { fallbackTitle }
                    val account = item.account.trim().takeIf { it.isNotBlank() }
                    val urlHost = extractHost(normalizedUrl)
                    val dedupKey = dedupKeyForPassword(
                        urlHost = urlHost,
                        title = title,
                        account = account,
                    )
                    if (!existingKeys.add(dedupKey)) {
                        skipped++
                        return@mapIndexedNotNull null
                    }
                    val entryId = UUID.randomUUID().toString()
                    val payload = VaultPayload(
                        password = item.password,
                        url = normalizedUrl,
                        note = item.note.trim(),
                        otp = normalizedOtp,
                    )
                    val encrypted = VaultCrypto.encryptPayloadV2(
                        plaintext = json.encodeToString(payload),
                        dek = dek,
                        entryId = entryId,
                    )
                    PasswordVaultEntryEntity(
                        id = entryId,
                        title = title,
                        categoryId = resolvedCategoryId,
                        account = account,
                        encryptedPayload = encrypted,
                        salt = ByteArray(0),
                        createdAt = now + index,
                        updatedAt = now + index,
                        hasTotp = normalizedOtp != null,
                        totpIssuer = normalizedOtp?.issuer?.takeIf { it.isNotBlank() },
                        urlHost = urlHost,
                        iconKey = null,
                        expiresAt = null,
                        payloadVersion = PasswordVaultEntryEntity.PAYLOAD_VERSION_V2,
                    )
                }
            } ?: error("vault_not_unlocked")
        }

        if (newEntities.isNotEmpty()) {
            repository.saveAll(newEntities)
            recordSafeAuditLog(
                entryId = "*",
                actionType = "IMPORT_CSV",
                title = context.getString(R.string.password_vault_audit_import_csv, newEntities.size),
                tab = "all",
            )
        }
        return PasswordImportResult(
            importedCount = newEntities.size,
            skippedDuplicateCount = skipped,
        )
    }

    private fun dedupKeyForPassword(
        urlHost: String?,
        title: String,
        account: String?,
    ): String {
        val site = urlHost?.trim()?.lowercase()?.removePrefix("www.")?.takeIf { it.isNotBlank() }
            ?: title.trim().lowercase()
        val user = account?.trim()?.lowercase().orEmpty()
        return "$site|$user"
    }

    // ── Category ─────────────────────────────────────────

    override fun observeCategories(): Flow<List<PasswordVaultCategoryUi>> {
        return repository.observeCategories().map { list -> list.map { it.toUi() } }
    }

    override suspend fun getAllCategories(): List<PasswordVaultCategoryUi> {
        return repository.getAllCategories().map { it.toUi() }
    }

    override suspend fun addCategory(name: String): String {
        require(name.isNotBlank()) { "category_name_blank" }
        val existing = repository.getAllCategories()
        val id = UUID.randomUUID().toString()
        repository.upsertCategory(
            PasswordVaultCategoryEntity(
                id = id,
                name = name.trim(),
                sortOrder = existing.size,
                isDefault = false,
            )
        )
        return id
    }

    override suspend fun renameCategory(categoryId: String, newName: String) {
        require(newName.isNotBlank()) { "category_name_blank" }
        val target = repository.getAllCategories().firstOrNull { it.id == categoryId }
            ?: error("category_not_found")
        repository.upsertCategory(target.copy(name = newName.trim(), updatedAt = System.currentTimeMillis()))
    }

    override suspend fun deleteCategory(categoryId: String) {
        repository.deleteCustomCategory(categoryId)
    }

    override suspend fun reorderCategories(orderedIds: List<String>) {
        orderedIds.forEachIndexed { index, id ->
            repository.updateCategoryOrder(categoryId = id, order = index)
        }
    }

    override suspend fun ensureDefaultCategories() {
        val existing = repository.getAllCategories()
        if (existing.isNotEmpty()) return
        val now = System.currentTimeMillis()
        repository.ensureDefaultCategories(
            listOf(
                PasswordVaultCategoryEntity(
                    id = DEFAULT_CATEGORY_LOGIN,
                    name = "登录",
                    sortOrder = 0,
                    isDefault = true,
                    createdAt = now,
                    updatedAt = now,
                ),
                PasswordVaultCategoryEntity(
                    id = DEFAULT_CATEGORY_BANK,
                    name = "银行",
                    sortOrder = 1,
                    isDefault = true,
                    createdAt = now,
                    updatedAt = now,
                ),
                PasswordVaultCategoryEntity(
                    id = DEFAULT_CATEGORY_EMAIL,
                    name = "邮箱",
                    sortOrder = 2,
                    isDefault = true,
                    createdAt = now,
                    updatedAt = now,
                ),
                PasswordVaultCategoryEntity(
                    id = DEFAULT_CATEGORY_WIFI,
                    name = "Wi-Fi",
                    sortOrder = 3,
                    isDefault = true,
                    createdAt = now,
                    updatedAt = now,
                ),
                PasswordVaultCategoryEntity(
                    id = DEFAULT_CATEGORY_OTHER,
                    name = "其他",
                    sortOrder = 4,
                    isDefault = true,
                    createdAt = now,
                    updatedAt = now,
                ),
            )
        )
    }

    // ── Helpers ──────────────────────────────────────────

    private fun decryptEntityWithDek(
        dek: ByteArray,
        entity: PasswordVaultEntryEntity,
        category: PasswordVaultCategoryEntity?,
    ): VaultEntry? {
        if (entity.payloadVersion != PasswordVaultEntryEntity.PAYLOAD_VERSION_V2) {
            return null
        }
        return try {
            val plaintext = VaultCrypto.decryptPayloadV2(
                encryptedBundle = entity.encryptedPayload,
                dek = dek,
                entryId = entity.id,
            )
            val payload = json.decodeFromString<VaultPayload>(plaintext)
            VaultEntry(
                id = entity.id,
                title = entity.title,
                categoryId = entity.categoryId,
                categoryName = category?.name.orEmpty(),
                account = entity.account,
                password = payload.password,
                url = payload.url,
                urlHost = entity.urlHost,
                iconKey = entity.iconKey,
                expiresAt = entity.expiresAt,
                hasTotp = entity.hasTotp || payload.otp != null,
                totpIssuer = entity.totpIssuer ?: payload.otp?.issuer?.takeIf { it.isNotBlank() },
                otp = payload.otp,
                secretFields = payload.secretFields,
                note = payload.note,
                createdAt = entity.createdAt,
                updatedAt = entity.updatedAt,
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun PasswordVaultEntryEntity.toSummary(
        category: PasswordVaultCategoryEntity?,
    ): VaultEntry = VaultEntry(
        id = id,
        title = title,
        categoryId = this.categoryId,
        categoryName = category?.name.orEmpty(),
        account = account,
        password = "",
        url = "",
        urlHost = urlHost,
        iconKey = iconKey,
        expiresAt = expiresAt,
        hasTotp = hasTotp,
        totpIssuer = totpIssuer,
        otp = null,
        secretFields = emptyList(),
        note = "",
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

    private fun PasswordVaultCategoryEntity.toUi(): PasswordVaultCategoryUi =
        PasswordVaultCategoryUi(
            id = id,
            name = name,
            sortOrder = sortOrder,
            isDefault = isDefault,
        )

    private suspend fun recordSafeAuditLog(
        entryId: String,
        actionType: String,
        title: String,
        tab: String,
    ) {
        runCatching {
            val appTitle = context.getString(R.string.password_vault_title)
            val desc = when (actionType) {
                "CREATE" -> context.getString(R.string.password_vault_audit_created, title)
                "UPDATE" -> context.getString(R.string.password_vault_audit_updated, title)
                "DELETE" -> context.getString(R.string.password_vault_audit_deleted, title)
                else -> title
            }
            activityLogRecorder.recordPasswordVault(
                entryId = entryId,
                actionType = actionType,
                title = title,
                description = desc,
                appTitle = appTitle,
                tab = tab,
            )
        }
    }

    @Serializable
    private data class VaultPayload(
        val password: String = "",
        val url: String = "",
        val secretFields: List<SecretField> = emptyList(),
        val note: String = "",
        val otp: VaultOtpConfig? = null,
    )

    companion object {
        const val DEFAULT_CATEGORY_LOGIN = "default-login"
        const val DEFAULT_CATEGORY_BANK = "default-bank"
        const val DEFAULT_CATEGORY_EMAIL = "default-email"
        const val DEFAULT_CATEGORY_WIFI = "default-wifi"
        const val DEFAULT_CATEGORY_OTHER = "default-other"

        fun extractHost(rawUrl: String): String? {
            val trimmed = rawUrl.trim()
            if (trimmed.isEmpty()) return null
            val withScheme = if ("://" in trimmed) trimmed else "https://$trimmed"
            return runCatching {
                Uri.parse(withScheme).host?.trim()?.takeIf { it.isNotBlank() }
            }.getOrNull()
        }
    }
}
