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

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.bouncycastle.crypto.generators.Argon2BytesGenerator
import org.bouncycastle.crypto.params.Argon2Parameters
import java.nio.ByteBuffer
import java.security.SecureRandom
import java.security.spec.KeySpec
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * 密码保险箱加密原语（v2 双层信封加密 + v1 旧数据只读兼容）。
 *
 * v2 信封架构：
 * 1. 用户口令（默认全局授权码或独立高强度主口令）经 Argon2id（32 MiB / 3 轮 / 2 并行）派生 256-bit KEK；
 * 2. 随机 256-bit DEK 经 KEK 用 AES-256-GCM + 固定 AAD 包裹后写入 `password_vault_meta`（Slot 1）；
 * 3. 每条业务记录用 DEK + 随机 12B IV + `AAD = entryId` 做 AES-256-GCM 加密，毫秒级批量解密 2FA 列表；
 * 4. 改口令仅重包 Slot 1 的 32 字节 DEK，无需逐条重加密业务数据。
 */
object VaultCrypto {

    const val ARGON2_ALGORITHM = "argon2id"
    const val DEFAULT_ARGON2_MEMORY_KB = 32 * 1024
    const val DEFAULT_ARGON2_ITERATIONS = 3
    const val DEFAULT_ARGON2_PARALLELISM = 2

    const val DEK_LENGTH_BYTES = 32
    const val SALT_LENGTH_BYTES = 16
    const val GCM_IV_LENGTH_BYTES = 12

    private const val AES_KEY_SIZE_BITS = 256
    private const val GCM_TAG_LENGTH_BITS = 128
    private const val GCM_TAG_LENGTH_BYTES = 16
    private const val LEGACY_PBKDF2_ITERATION_COUNT = 120_000
    private const val ALGORITHM_PBE = "PBKDF2WithHmacSHA256"
    private const val ALGORITHM_CIPHER = "AES/GCM/NoPadding"
    private const val ALGORITHM_AES = "AES"
    private val DEK_WRAP_AAD = "onebox-vault-dek-v2".toByteArray(Charsets.UTF_8)

    private val secureRandom = SecureRandom()

    data class Argon2Params(
        val salt: ByteArray,
        val memoryKb: Int = DEFAULT_ARGON2_MEMORY_KB,
        val iterations: Int = DEFAULT_ARGON2_ITERATIONS,
        val parallelism: Int = DEFAULT_ARGON2_PARALLELISM,
    )

    class LegacyDecryptResult(
        val plaintext: String,
        val usedSalt: ByteArray,
    )

    fun generateDek(): ByteArray = ByteArray(DEK_LENGTH_BYTES).also { secureRandom.nextBytes(it) }

    fun generateSalt(): ByteArray = ByteArray(SALT_LENGTH_BYTES).also { secureRandom.nextBytes(it) }

    fun generateIv(): ByteArray = ByteArray(GCM_IV_LENGTH_BYTES).also { secureRandom.nextBytes(it) }

    fun wipe(bytes: ByteArray?) {
        bytes?.fill(0)
    }

    fun wipe(chars: CharArray?) {
        chars?.fill('\u0000')
    }

    /**
     * 使用 Argon2id 从用户口令派生 256-bit KEK。
     * 调用方使用完毕后应调用 [wipe] 清零返回的字节数组。
     */
    suspend fun deriveKekArgon2id(
        secret: String,
        params: Argon2Params,
    ): ByteArray = withContext(Dispatchers.Default) {
        val passwordBytes = secret.toByteArray(Charsets.UTF_8)
        val kek = ByteArray(DEK_LENGTH_BYTES)
        try {
            val argon2Params = Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
                .withVersion(Argon2Parameters.ARGON2_VERSION_13)
                .withSalt(params.salt)
                .withMemoryAsKB(params.memoryKb)
                .withIterations(params.iterations)
                .withParallelism(params.parallelism)
                .build()
            val generator = Argon2BytesGenerator()
            generator.init(argon2Params)
            generator.generateBytes(passwordBytes, kek, 0, kek.size)
            kek
        } finally {
            wipe(passwordBytes)
        }
    }

    /**
     * 使用 KEK 包裹随机 DEK。输出格式：`iv(12) || ciphertext || tag(16)`。
     */
    suspend fun wrapDek(dek: ByteArray, kek: ByteArray): ByteArray = withContext(Dispatchers.Default) {
        require(dek.size == DEK_LENGTH_BYTES) { "Invalid DEK length: ${dek.size}" }
        require(kek.size == DEK_LENGTH_BYTES) { "Invalid KEK length: ${kek.size}" }
        val iv = generateIv()
        val cipher = Cipher.getInstance(ALGORITHM_CIPHER).apply {
            init(
                Cipher.ENCRYPT_MODE,
                SecretKeySpec(kek, ALGORITHM_AES),
                GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv),
            )
            updateAAD(DEK_WRAP_AAD)
        }
        val ciphertext = cipher.doFinal(dek)
        ByteBuffer.allocate(iv.size + ciphertext.size)
            .put(iv)
            .put(ciphertext)
            .array()
    }

    /**
     * 使用 KEK 解包 DEK。口令错误或密文损坏时抛出 [VaultWrongKeyException]。
     */
    suspend fun unwrapDek(wrappedDek: ByteArray, kek: ByteArray): ByteArray = withContext(Dispatchers.Default) {
        if (wrappedDek.size < GCM_IV_LENGTH_BYTES + GCM_TAG_LENGTH_BYTES + 1) {
            throw VaultWrongKeyException("Wrapped DEK bundle is too short")
        }
        require(kek.size == DEK_LENGTH_BYTES) { "Invalid KEK length: ${kek.size}" }
        val buffer = ByteBuffer.wrap(wrappedDek)
        val iv = ByteArray(GCM_IV_LENGTH_BYTES)
        buffer.get(iv)
        val ciphertext = ByteArray(buffer.remaining())
        buffer.get(ciphertext)

        val cipher = Cipher.getInstance(ALGORITHM_CIPHER).apply {
            init(
                Cipher.DECRYPT_MODE,
                SecretKeySpec(kek, ALGORITHM_AES),
                GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv),
            )
            updateAAD(DEK_WRAP_AAD)
        }
        try {
            val dek = cipher.doFinal(ciphertext)
            if (dek.size != DEK_LENGTH_BYTES) {
                wipe(dek)
                throw VaultWrongKeyException("Unexpected DEK length")
            }
            dek
        } catch (e: VaultWrongKeyException) {
            throw e
        } catch (e: Exception) {
            throw VaultWrongKeyException(cause = e)
        }
    }

    /**
     * v2 条目载荷加密：AES-256-GCM + 独立 12B IV + `AAD = entryId`。
     * 输出格式：`iv(12) || ciphertext || tag(16)`。
     */
    fun encryptPayloadV2(
        plaintext: String,
        dek: ByteArray,
        entryId: String,
    ): ByteArray {
        require(dek.size == DEK_LENGTH_BYTES) { "Invalid DEK length" }
        val iv = generateIv()
        val cipher = Cipher.getInstance(ALGORITHM_CIPHER).apply {
            init(
                Cipher.ENCRYPT_MODE,
                SecretKeySpec(dek, ALGORITHM_AES),
                GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv),
            )
            updateAAD(entryId.toByteArray(Charsets.UTF_8))
        }
        val plaintextBytes = plaintext.toByteArray(Charsets.UTF_8)
        return try {
            val ciphertext = cipher.doFinal(plaintextBytes)
            ByteBuffer.allocate(iv.size + ciphertext.size)
                .put(iv)
                .put(ciphertext)
                .array()
        } finally {
            wipe(plaintextBytes)
        }
    }

    /**
     * v2 条目载荷解密：AES-256-GCM + `AAD = entryId`。
     */
    fun decryptPayloadV2(
        encryptedBundle: ByteArray,
        dek: ByteArray,
        entryId: String,
    ): String {
        if (encryptedBundle.size < GCM_IV_LENGTH_BYTES + GCM_TAG_LENGTH_BYTES + 1) {
            throw VaultWrongKeyException("Encrypted payload is too short")
        }
        require(dek.size == DEK_LENGTH_BYTES) { "Invalid DEK length" }
        val buffer = ByteBuffer.wrap(encryptedBundle)
        val iv = ByteArray(GCM_IV_LENGTH_BYTES)
        buffer.get(iv)
        val ciphertext = ByteArray(buffer.remaining())
        buffer.get(ciphertext)

        val cipher = Cipher.getInstance(ALGORITHM_CIPHER).apply {
            init(
                Cipher.DECRYPT_MODE,
                SecretKeySpec(dek, ALGORITHM_AES),
                GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv),
            )
            updateAAD(entryId.toByteArray(Charsets.UTF_8))
        }
        return try {
            cipher.doFinal(ciphertext).toString(Charsets.UTF_8)
        } catch (e: Exception) {
            throw VaultWrongKeyException(cause = e)
        }
    }

    /**
     * v1 历史数据解密兼容（PBKDF2WithHmacSHA256 120,000 次 + AES-256-GCM，无 AAD）。
     * 仅用于升级后老数据向 v2 信封加密的无感迁移。
     */
    suspend fun decryptLegacyV1(
        masterPassword: String,
        encryptedBundle: ByteArray,
    ): LegacyDecryptResult = withContext(Dispatchers.Default) {
        if (encryptedBundle.size < SALT_LENGTH_BYTES + GCM_IV_LENGTH_BYTES + 1) {
            throw VaultWrongKeyException("Legacy encrypted data is too short")
        }
        val buffer = ByteBuffer.wrap(encryptedBundle)
        val salt = ByteArray(SALT_LENGTH_BYTES)
        val iv = ByteArray(GCM_IV_LENGTH_BYTES)
        buffer.get(salt)
        buffer.get(iv)
        val ciphertext = ByteArray(buffer.remaining())
        buffer.get(ciphertext)

        val passwordChars = masterPassword.toCharArray()
        val secretKey: SecretKey = try {
            val factory = SecretKeyFactory.getInstance(ALGORITHM_PBE)
            val spec: KeySpec = PBEKeySpec(
                passwordChars,
                salt,
                LEGACY_PBKDF2_ITERATION_COUNT,
                AES_KEY_SIZE_BITS,
            )
            val tmp = factory.generateSecret(spec)
            SecretKeySpec(tmp.encoded, ALGORITHM_AES)
        } finally {
            wipe(passwordChars)
        }

        val cipher = Cipher.getInstance(ALGORITHM_CIPHER).apply {
            init(
                Cipher.DECRYPT_MODE,
                secretKey,
                GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv),
            )
        }
        try {
            val plaintext = cipher.doFinal(ciphertext).toString(Charsets.UTF_8)
            LegacyDecryptResult(plaintext = plaintext, usedSalt = salt)
        } catch (e: Exception) {
            throw VaultWrongKeyException(cause = e)
        }
    }
}

class VaultWrongKeyException(
    message: String = "Wrong master password or corrupted data",
    cause: Throwable? = null,
) : Exception(message, cause)
