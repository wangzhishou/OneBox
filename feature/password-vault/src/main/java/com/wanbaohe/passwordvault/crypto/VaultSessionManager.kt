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

package com.wanbaohe.passwordvault.crypto

import android.content.Context
import com.shifenmiao.base.auth.AuthorizationCodeStateHolder
import com.shifenmiao.base.authcode.AuthCodeService
import com.shifenmiao.database.passwordvault.entity.PasswordVaultEntryEntity
import com.shifenmiao.database.passwordvault.entity.PasswordVaultMetaEntity
import com.shifenmiao.database.passwordvault.repo.PasswordVaultRepository
import com.wanbaohe.interfaces.vault.VaultKeyRotationHook
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 密码保险箱会话与主密钥协调器。
 *
 * 核心职责：
 * 1. 仅在内存中持有解包后的 256-bit DEK，一键锁定 / 退后台超时即刻清零；
 * 2. 首次升级到 v2 时，在单个 Room 事务内自动完成 v1 (PBKDF2) -> v2 (Argon2id + DEK) 无感迁移；
 * 3. 实现 [VaultKeyRotationHook]，在全局授权码修改的同一事务内重包 Slot 1，杜绝历史密码损坏；
 * 4. 支持方案 A 的可选进阶能力：开启本机生物识别（Slot 2）、升级/修改/回切独立高强度主口令、
 *    「进入即要求解锁」与后台自动锁定超时设置。
 */
@Singleton
class VaultSessionManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: PasswordVaultRepository,
    private val authCodeStateHolder: AuthorizationCodeStateHolder,
    private val authCodeService: AuthCodeService,
    private val biometricKeystoreManager: BiometricKeystoreManager,
) : VaultKeyRotationHook {

    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val keyMutex = Mutex()

    @Volatile
    private var activeDek: ByteArray? = null

    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    private val _isUnlocking = MutableStateFlow(false)
    val isUnlocking: StateFlow<Boolean> = _isUnlocking.asStateFlow()

    private val _unlockMismatchWithGlobalAuthCode = MutableStateFlow(false)
    val unlockMismatchWithGlobalAuthCode: StateFlow<Boolean> =
        _unlockMismatchWithGlobalAuthCode.asStateFlow()

    private val _meta = MutableStateFlow<PasswordVaultMetaEntity?>(null)
    val meta: StateFlow<PasswordVaultMetaEntity?> = _meta.asStateFlow()

    private val _requireUnlockOnEnter = MutableStateFlow(
        prefs.getBoolean(KEY_REQUIRE_UNLOCK_ON_ENTER, false)
    )
    val requireUnlockOnEnter: StateFlow<Boolean> = _requireUnlockOnEnter.asStateFlow()

    private val _autoLockTimeoutSeconds = MutableStateFlow(
        prefs.getInt(KEY_AUTO_LOCK_TIMEOUT_SECONDS, DEFAULT_AUTO_LOCK_SECONDS)
    )
    val autoLockTimeoutSeconds: StateFlow<Int> = _autoLockTimeoutSeconds.asStateFlow()

    val usesIndependentMasterPassword: Boolean
        get() = _meta.value?.usesIndependentMasterPassword == true

    val hasBiometricSlot: Boolean
        get() = _meta.value?.wrappedDekSlotBiometric != null &&
            !_meta.value?.biometricKeyAlias.isNullOrBlank()

    init {
        scope.launch {
            repository.observeMeta().collect { currentMeta ->
                _meta.value = currentMeta
            }
        }
        // 默认模式（复用全局授权码）下，全局授权码解锁后自动解包 DEK；全局锁定时同步清零 DEK
        scope.launch {
            authCodeStateHolder.authCode.collect { code ->
                if (!code.isNullOrEmpty()) {
                    val currentMeta = repository.getMeta()
                    _meta.value = currentMeta
                    val independent = currentMeta?.usesIndependentMasterPassword == true
                    if (!independent && !_isUnlocked.value && !_requireUnlockOnEnter.value) {
                        val result = unlockWithSecret(code)
                        if (authCodeStateHolder.authCode.value == code) {
                            _unlockMismatchWithGlobalAuthCode.value = result.isFailure
                        }
                    }
                } else {
                    _unlockMismatchWithGlobalAuthCode.value = false
                }
            }
        }
    }

    /**
     * 读取当前内存 DEK 的副本执行加密/解密，执行完立即清零副本。
     */
    fun <T> withDek(block: (dek: ByteArray) -> T): T? {
        val copy = synchronized(this) { activeDek?.copyOf() } ?: return null
        return try {
            block(copy)
        } finally {
            VaultCrypto.wipe(copy)
        }
    }

    /**
     * 读取当前内存 DEK 的副本（调用方用完必须立即 [VaultCrypto.wipe]）。
     */
    fun copyActiveDekOrNull(): ByteArray? = synchronized(this) { activeDek?.copyOf() }

    /**
     * 使用用户口令（全局授权码或独立主口令）解锁密码本。
     * 若数据库尚无 v2 元信息，将在事务内自动初始化并把全部历史 v1 条目无感迁移至 v2。
     */
    suspend fun unlockWithSecret(secret: String): Result<Unit> = keyMutex.withLock {
        if (secret.isBlank()) {
            return@withLock Result.failure(VaultWrongKeyException("Blank secret"))
        }
        _isUnlocking.value = true
        try {
            val existingMeta = repository.getMeta()
            if (existingMeta != null) {
                val kek = VaultCrypto.deriveKekArgon2id(
                    secret = secret,
                    params = VaultCrypto.Argon2Params(
                        salt = existingMeta.kdfSalt,
                        memoryKb = existingMeta.kdfMemoryKb,
                        iterations = existingMeta.kdfIterations,
                        parallelism = existingMeta.kdfParallelism,
                    ),
                )
                val dek = try {
                    VaultCrypto.unwrapDek(existingMeta.wrappedDekSlotPassword, kek)
                } finally {
                    VaultCrypto.wipe(kek)
                }
                // 防御性检查：如存在残留 v1 条目（如导入旧库），顺手完成迁移
                migrateResidualLegacyEntriesIfNeeded(secret, dek)
                setActiveDek(dek)
                _meta.value = existingMeta
                _unlockMismatchWithGlobalAuthCode.value = false
                Result.success(Unit)
            } else {
                initializeV2AndMigrateLegacy(secret = secret, independent = false)
            }
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            _isUnlocking.value = false
        }
    }

    /**
     * 使用生物识别解包出的 DEK 解锁会话。
     */
    fun unlockWithBiometricDek(dek: ByteArray): Result<Unit> {
        if (dek.size != VaultCrypto.DEK_LENGTH_BYTES) {
            VaultCrypto.wipe(dek)
            return Result.failure(VaultWrongKeyException("Invalid DEK size"))
        }
        setActiveDek(dek)
        _unlockMismatchWithGlobalAuthCode.value = false
        return Result.success(Unit)
    }

    /**
     * 若当前仍处于复用全局授权码模式且全局已授权，确保 DEK 已解包就绪。
     */
    suspend fun ensureUnlockedIfGlobalAuthorized(): Boolean {
        if (_isUnlocked.value) return true
        val currentMeta = repository.getMeta()
        _meta.value = currentMeta
        if (currentMeta?.usesIndependentMasterPassword == true) return false
        val globalCode = authCodeStateHolder.authCode.value
        if (globalCode.isNullOrEmpty()) return false
        val ok = unlockWithSecret(globalCode).isSuccess
        _unlockMismatchWithGlobalAuthCode.value = !ok
        return ok
    }

    /**
     * 当旧版改码导致现有全局授权码与密码本旧口令不一致时，允许用户输入历史口令解包并重绑到当前全局授权码。
     */
    suspend fun recoverAndRebindToGlobalAuthCode(legacySecret: String): Result<Unit> = keyMutex.withLock {
        val currentGlobalCode = authCodeStateHolder.authCode.value
            ?: return@withLock Result.failure(IllegalStateException("Global auth code not unlocked"))
        val existingMeta = repository.getMeta()
        try {
            if (existingMeta != null) {
                val oldKek = VaultCrypto.deriveKekArgon2id(
                    secret = legacySecret,
                    params = VaultCrypto.Argon2Params(
                        salt = existingMeta.kdfSalt,
                        memoryKb = existingMeta.kdfMemoryKb,
                        iterations = existingMeta.kdfIterations,
                        parallelism = existingMeta.kdfParallelism,
                    ),
                )
                val dek = try {
                    VaultCrypto.unwrapDek(existingMeta.wrappedDekSlotPassword, oldKek)
                } finally {
                    VaultCrypto.wipe(oldKek)
                }
                val newSalt = VaultCrypto.generateSalt()
                val newKek = VaultCrypto.deriveKekArgon2id(
                    secret = currentGlobalCode,
                    params = VaultCrypto.Argon2Params(salt = newSalt),
                )
                val newWrapped = try {
                    VaultCrypto.wrapDek(dek, newKek)
                } finally {
                    VaultCrypto.wipe(newKek)
                }
                val updatedMeta = existingMeta.copy(
                    kdfAlgorithm = PasswordVaultMetaEntity.DEFAULT_KDF_ALGORITHM,
                    kdfSalt = newSalt,
                    kdfMemoryKb = VaultCrypto.DEFAULT_ARGON2_MEMORY_KB,
                    kdfIterations = VaultCrypto.DEFAULT_ARGON2_ITERATIONS,
                    kdfParallelism = VaultCrypto.DEFAULT_ARGON2_PARALLELISM,
                    wrappedDekSlotPassword = newWrapped,
                    usesIndependentMasterPassword = false,
                    updatedAt = System.currentTimeMillis(),
                )
                repository.saveMeta(updatedMeta)
                _meta.value = updatedMeta
                setActiveDek(dek)
                _unlockMismatchWithGlobalAuthCode.value = false
                Result.success(Unit)
            } else {
                // v1 条目由 legacySecret 解密，直接重包到当前全局授权码
                migrateV1WithSeparateWrapSecret(
                    decryptSecret = legacySecret,
                    wrapSecret = currentGlobalCode,
                    independent = false,
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * 一键锁定：立即清零内存中的 DEK，并同步锁定全局授权码会话。
     */
    fun lock() {
        clearDekOnly()
        if (authCodeStateHolder.isAuthorized) {
            authCodeStateHolder.lock()
        }
    }

    /**
     * 开启「进入即要求解锁」时，每次真正进入密码本都清空已有会话，
     * 确保离开再进入必须重新验证，不会沿用缓存的全局授权码或 DEK 自动解锁。
     */
    fun lockOnVaultEntryIfRequired(): Boolean {
        if (!_requireUnlockOnEnter.value) return false
        lock()
        return true
    }

    /**
     * 将当前已解锁的密码本升级为独立高强度主口令（与全局授权码解耦）。
     */
    suspend fun upgradeToIndependentMasterPassword(newMasterPassword: String): Result<Unit> = keyMutex.withLock {
        if (newMasterPassword.length < MIN_INDEPENDENT_PASSWORD_LENGTH) {
            return@withLock Result.failure(IllegalArgumentException("master_password_too_short"))
        }
        val dekCopy = copyActiveDekOrNull()
            ?: return@withLock Result.failure(IllegalStateException("vault_locked"))
        try {
            val existingMeta = repository.getMeta()
            val newSalt = VaultCrypto.generateSalt()
            val newKek = VaultCrypto.deriveKekArgon2id(
                secret = newMasterPassword,
                params = VaultCrypto.Argon2Params(salt = newSalt),
            )
            val newWrapped = try {
                VaultCrypto.wrapDek(dekCopy, newKek)
            } finally {
                VaultCrypto.wipe(newKek)
            }
            val updatedMeta = (existingMeta ?: PasswordVaultMetaEntity(
                kdfSalt = newSalt,
                kdfMemoryKb = VaultCrypto.DEFAULT_ARGON2_MEMORY_KB,
                kdfIterations = VaultCrypto.DEFAULT_ARGON2_ITERATIONS,
                kdfParallelism = VaultCrypto.DEFAULT_ARGON2_PARALLELISM,
                wrappedDekSlotPassword = newWrapped,
            )).copy(
                kdfAlgorithm = PasswordVaultMetaEntity.DEFAULT_KDF_ALGORITHM,
                kdfSalt = newSalt,
                kdfMemoryKb = VaultCrypto.DEFAULT_ARGON2_MEMORY_KB,
                kdfIterations = VaultCrypto.DEFAULT_ARGON2_ITERATIONS,
                kdfParallelism = VaultCrypto.DEFAULT_ARGON2_PARALLELISM,
                wrappedDekSlotPassword = newWrapped,
                usesIndependentMasterPassword = true,
                updatedAt = System.currentTimeMillis(),
            )
            repository.saveMeta(updatedMeta)
            _meta.value = updatedMeta
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            VaultCrypto.wipe(dekCopy)
        }
    }

    /**
     * 修改独立主口令（先校验旧口令能成功解包 DEK，再以新口令重包 Slot 1）。
     */
    suspend fun changeIndependentMasterPassword(
        oldPassword: String,
        newPassword: String,
    ): Result<Unit> = keyMutex.withLock {
        if (newPassword.length < MIN_INDEPENDENT_PASSWORD_LENGTH) {
            return@withLock Result.failure(IllegalArgumentException("master_password_too_short"))
        }
        val existingMeta = repository.getMeta()
            ?: return@withLock Result.failure(IllegalStateException("vault_meta_missing"))
        try {
            val oldKek = VaultCrypto.deriveKekArgon2id(
                secret = oldPassword,
                params = VaultCrypto.Argon2Params(
                    salt = existingMeta.kdfSalt,
                    memoryKb = existingMeta.kdfMemoryKb,
                    iterations = existingMeta.kdfIterations,
                    parallelism = existingMeta.kdfParallelism,
                ),
            )
            val dek = try {
                VaultCrypto.unwrapDek(existingMeta.wrappedDekSlotPassword, oldKek)
            } finally {
                VaultCrypto.wipe(oldKek)
            }
            try {
                val newSalt = VaultCrypto.generateSalt()
                val newKek = VaultCrypto.deriveKekArgon2id(
                    secret = newPassword,
                    params = VaultCrypto.Argon2Params(salt = newSalt),
                )
                val newWrapped = try {
                    VaultCrypto.wrapDek(dek, newKek)
                } finally {
                    VaultCrypto.wipe(newKek)
                }
                val updated = existingMeta.copy(
                    kdfAlgorithm = PasswordVaultMetaEntity.DEFAULT_KDF_ALGORITHM,
                    kdfSalt = newSalt,
                    kdfMemoryKb = VaultCrypto.DEFAULT_ARGON2_MEMORY_KB,
                    kdfIterations = VaultCrypto.DEFAULT_ARGON2_ITERATIONS,
                    kdfParallelism = VaultCrypto.DEFAULT_ARGON2_PARALLELISM,
                    wrappedDekSlotPassword = newWrapped,
                    usesIndependentMasterPassword = true,
                    updatedAt = System.currentTimeMillis(),
                )
                repository.saveMeta(updated)
                _meta.value = updated
                setActiveDek(dek.copyOf())
                Result.success(Unit)
            } finally {
                VaultCrypto.wipe(dek)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * 从独立主口令切回“复用全局授权码”模式（需已解锁且验证当前全局授权码）。
     */
    suspend fun revertToGlobalAuthCode(globalAuthCode: String): Result<Unit> = keyMutex.withLock {
        if (!authCodeService.verify(globalAuthCode)) {
            return@withLock Result.failure(VaultWrongKeyException("Invalid global auth code"))
        }
        val dekCopy = copyActiveDekOrNull()
            ?: return@withLock Result.failure(IllegalStateException("vault_locked"))
        val existingMeta = repository.getMeta()
            ?: return@withLock Result.failure(IllegalStateException("vault_meta_missing"))
        try {
            val newSalt = VaultCrypto.generateSalt()
            val newKek = VaultCrypto.deriveKekArgon2id(
                secret = globalAuthCode,
                params = VaultCrypto.Argon2Params(salt = newSalt),
            )
            val newWrapped = try {
                VaultCrypto.wrapDek(dekCopy, newKek)
            } finally {
                VaultCrypto.wipe(newKek)
            }
            val updated = existingMeta.copy(
                kdfAlgorithm = PasswordVaultMetaEntity.DEFAULT_KDF_ALGORITHM,
                kdfSalt = newSalt,
                kdfMemoryKb = VaultCrypto.DEFAULT_ARGON2_MEMORY_KB,
                kdfIterations = VaultCrypto.DEFAULT_ARGON2_ITERATIONS,
                kdfParallelism = VaultCrypto.DEFAULT_ARGON2_PARALLELISM,
                wrappedDekSlotPassword = newWrapped,
                usesIndependentMasterPassword = false,
                updatedAt = System.currentTimeMillis(),
            )
            repository.saveMeta(updated)
            _meta.value = updated
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            VaultCrypto.wipe(dekCopy)
        }
    }

    suspend fun saveBiometricSlot(wrappedDek: ByteArray, keyAlias: String): Result<Unit> = keyMutex.withLock {
        val existingMeta = repository.getMeta()
            ?: return@withLock Result.failure(IllegalStateException("vault_meta_missing"))
        val updated = existingMeta.copy(
            wrappedDekSlotBiometric = wrappedDek,
            biometricKeyAlias = keyAlias,
            updatedAt = System.currentTimeMillis(),
        )
        repository.saveMeta(updated)
        _meta.value = updated
        Result.success(Unit)
    }

    suspend fun clearBiometricSlot() = keyMutex.withLock {
        val existingMeta = repository.getMeta() ?: return@withLock
        existingMeta.biometricKeyAlias?.let { biometricKeystoreManager.deleteKey(it) }
        val updated = existingMeta.copy(
            wrappedDekSlotBiometric = null,
            biometricKeyAlias = null,
            updatedAt = System.currentTimeMillis(),
        )
        repository.saveMeta(updated)
        _meta.value = updated
    }

    fun setRequireUnlockOnEnter(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_REQUIRE_UNLOCK_ON_ENTER, enabled).apply()
        _requireUnlockOnEnter.value = enabled
    }

    fun setAutoLockTimeoutSeconds(seconds: Int) {
        prefs.edit().putInt(KEY_AUTO_LOCK_TIMEOUT_SECONDS, seconds).apply()
        _autoLockTimeoutSeconds.value = seconds
    }

    fun suppressNextAutoLockOnce() {
        authCodeStateHolder.suppressNextAutoLockOnce()
    }

    // ── VaultKeyRotationHook ────────────────────────────────────────────

    override suspend fun onAuthCodeChanged(oldCode: String, newCode: String): Result<Unit> =
        keyMutex.withLock {
            try {
                val existingMeta = repository.getMeta()
                if (existingMeta != null) {
                    if (existingMeta.usesIndependentMasterPassword) {
                        // 已解耦为独立主口令，全局授权码变更不影响密码本 Slot 1
                        return@withLock Result.success(Unit)
                    }
                    val oldKek = VaultCrypto.deriveKekArgon2id(
                        secret = oldCode,
                        params = VaultCrypto.Argon2Params(
                            salt = existingMeta.kdfSalt,
                            memoryKb = existingMeta.kdfMemoryKb,
                            iterations = existingMeta.kdfIterations,
                            parallelism = existingMeta.kdfParallelism,
                        ),
                    )
                    val dek = try {
                        VaultCrypto.unwrapDek(existingMeta.wrappedDekSlotPassword, oldKek)
                    } finally {
                        VaultCrypto.wipe(oldKek)
                    }
                    try {
                        val newSalt = VaultCrypto.generateSalt()
                        val newKek = VaultCrypto.deriveKekArgon2id(
                            secret = newCode,
                            params = VaultCrypto.Argon2Params(salt = newSalt),
                        )
                        val newWrapped = try {
                            VaultCrypto.wrapDek(dek, newKek)
                        } finally {
                            VaultCrypto.wipe(newKek)
                        }
                        val updatedMeta = existingMeta.copy(
                            kdfAlgorithm = PasswordVaultMetaEntity.DEFAULT_KDF_ALGORITHM,
                            kdfSalt = newSalt,
                            kdfMemoryKb = VaultCrypto.DEFAULT_ARGON2_MEMORY_KB,
                            kdfIterations = VaultCrypto.DEFAULT_ARGON2_ITERATIONS,
                            kdfParallelism = VaultCrypto.DEFAULT_ARGON2_PARALLELISM,
                            wrappedDekSlotPassword = newWrapped,
                            updatedAt = System.currentTimeMillis(),
                        )
                        repository.saveMeta(updatedMeta)
                        _meta.value = updatedMeta
                        Result.success(Unit)
                    } finally {
                        VaultCrypto.wipe(dek)
                    }
                } else {
                    // 老用户尚未解锁过 v2 就先去改授权码：在当前事务内直接把 v1 条目用 oldCode 解密并按 newCode 升级成 v2
                    val legacyEntries = repository.getAll()
                    if (legacyEntries.isEmpty()) {
                        return@withLock Result.success(Unit)
                    }
                    migrateV1InsideCurrentTransaction(
                        legacyEntries = legacyEntries,
                        decryptSecret = oldCode,
                        wrapSecret = newCode,
                        independent = false,
                        keepUnlocked = _isUnlocked.value,
                    )
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    override fun onVaultSessionLocked() {
        clearDekOnly()
    }

    override fun isVaultUnlocked(): Boolean = _isUnlocked.value

    override fun getAutoLockTimeoutMillis(): Long {
        val seconds = _autoLockTimeoutSeconds.value
        return if (seconds < 0) -1L else seconds * 1000L
    }

    // ── Internal helpers ────────────────────────────────────────────────

    private suspend fun initializeV2AndMigrateLegacy(
        secret: String,
        independent: Boolean,
    ): Result<Unit> = migrateV1WithSeparateWrapSecret(
        decryptSecret = secret,
        wrapSecret = secret,
        independent = independent,
    )

    private suspend fun migrateV1WithSeparateWrapSecret(
        decryptSecret: String,
        wrapSecret: String,
        independent: Boolean,
    ): Result<Unit> {
        val legacyEntries = repository.getAll()
        return repository.runInTransaction {
            migrateV1InsideCurrentTransaction(
                legacyEntries = legacyEntries,
                decryptSecret = decryptSecret,
                wrapSecret = wrapSecret,
                independent = independent,
                keepUnlocked = true,
            )
        }
    }

    private suspend fun migrateV1InsideCurrentTransaction(
        legacyEntries: List<PasswordVaultEntryEntity>,
        decryptSecret: String,
        wrapSecret: String,
        independent: Boolean,
        keepUnlocked: Boolean,
    ): Result<Unit> {
        // 先全部用旧 PBKDF2 解密，若任一条失败立即中止，绝不写入半成品
        val decryptedLegacy = legacyEntries.map { entity ->
            val plaintext = VaultCrypto.decryptLegacyV1(decryptSecret, entity.encryptedPayload).plaintext
            entity to plaintext
        }

        val dek = VaultCrypto.generateDek()
        val salt = VaultCrypto.generateSalt()
        val kek = VaultCrypto.deriveKekArgon2id(
            secret = wrapSecret,
            params = VaultCrypto.Argon2Params(salt = salt),
        )
        val wrappedDek = try {
            VaultCrypto.wrapDek(dek, kek)
        } finally {
            VaultCrypto.wipe(kek)
        }

        val metaEntity = PasswordVaultMetaEntity(
            id = PasswordVaultMetaEntity.SINGLETON_ID,
            kdfAlgorithm = PasswordVaultMetaEntity.DEFAULT_KDF_ALGORITHM,
            kdfSalt = salt,
            kdfMemoryKb = VaultCrypto.DEFAULT_ARGON2_MEMORY_KB,
            kdfIterations = VaultCrypto.DEFAULT_ARGON2_ITERATIONS,
            kdfParallelism = VaultCrypto.DEFAULT_ARGON2_PARALLELISM,
            wrappedDekSlotPassword = wrappedDek,
            usesIndependentMasterPassword = independent,
            updatedAt = System.currentTimeMillis(),
        )
        val migratedEntries = decryptedLegacy.map { (entity, plaintext) ->
            entity.copy(
                encryptedPayload = VaultCrypto.encryptPayloadV2(plaintext, dek, entity.id),
                salt = ByteArray(0),
                payloadVersion = PasswordVaultEntryEntity.PAYLOAD_VERSION_V2,
            )
        }

        repository.saveMeta(metaEntity)
        if (migratedEntries.isNotEmpty()) {
            repository.saveAll(migratedEntries)
        }
        _meta.value = metaEntity
        _unlockMismatchWithGlobalAuthCode.value = false
        if (keepUnlocked) {
            setActiveDek(dek)
        } else {
            VaultCrypto.wipe(dek)
        }
        return Result.success(Unit)
    }

    private suspend fun migrateResidualLegacyEntriesIfNeeded(
        secret: String,
        dek: ByteArray,
    ) {
        val legacy = repository.getLegacyEntries()
        if (legacy.isEmpty()) return
        val migrated = legacy.mapNotNull { entity ->
            runCatching {
                val plaintext = VaultCrypto.decryptLegacyV1(secret, entity.encryptedPayload).plaintext
                entity.copy(
                    encryptedPayload = VaultCrypto.encryptPayloadV2(plaintext, dek, entity.id),
                    salt = ByteArray(0),
                    payloadVersion = PasswordVaultEntryEntity.PAYLOAD_VERSION_V2,
                )
            }.getOrNull()
        }
        if (migrated.isNotEmpty()) {
            repository.saveAll(migrated)
        }
    }

    private fun setActiveDek(newDek: ByteArray) {
        synchronized(this) {
            VaultCrypto.wipe(activeDek)
            activeDek = newDek
        }
        _isUnlocked.value = true
    }

    private fun clearDekOnly() {
        synchronized(this) {
            VaultCrypto.wipe(activeDek)
            activeDek = null
        }
        _isUnlocked.value = false
    }

    companion object {
        const val MIN_INDEPENDENT_PASSWORD_LENGTH = 8
        const val DEFAULT_AUTO_LOCK_SECONDS = 60
        private const val PREFS_NAME = "password_vault_prefs"
        private const val KEY_REQUIRE_UNLOCK_ON_ENTER = "require_unlock_on_enter"
        private const val KEY_AUTO_LOCK_TIMEOUT_SECONDS = "auto_lock_timeout_seconds"
    }
}
