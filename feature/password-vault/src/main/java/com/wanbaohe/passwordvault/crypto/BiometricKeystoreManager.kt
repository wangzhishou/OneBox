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

import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import java.nio.ByteBuffer
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 密码保险箱 Slot 2 本机生物识别密钥管理器（Android Keystore AES-256-GCM + 原生 BiometricPrompt）。
 *
 * - 零额外三方依赖，兼容 Google / F-Droid FOSS 全渠道；
 * - 密钥绑定本机强生物特征（API 28+），新录入指纹/面容或换机恢复备份时密钥自动失效，
 *   调用方捕获 [BiometricResult.KeyInvalidated] 后清掉 Slot 2 并无缝回退 Slot 1 口令解锁。
 */
@Singleton
class BiometricKeystoreManager @Inject constructor() {

    sealed interface BiometricResult<out T> {
        data class Success<T>(val data: T) : BiometricResult<T>
        data object Cancelled : BiometricResult<Nothing>
        data object KeyInvalidated : BiometricResult<Nothing>
        data class Error(val message: String) : BiometricResult<Nothing>
    }

    fun isSupported(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val manager = context.getSystemService(BiometricManager::class.java) ?: return false
            manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) ==
                BiometricManager.BIOMETRIC_SUCCESS
        } else {
            val pm = context.packageManager
            pm.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT) ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                    (pm.hasSystemFeature(PackageManager.FEATURE_FACE) ||
                        pm.hasSystemFeature(PackageManager.FEATURE_IRIS)))
        }
    }

    fun promptEnrollAndWrapDek(
        activity: Activity,
        dek: ByteArray,
        title: String,
        subtitle: String,
        negativeText: String,
        onResult: (BiometricResult<Pair<ByteArray, String>>) -> Unit,
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            onResult(BiometricResult.Error("Requires Android 9+"))
            return
        }
        promptWrapDekApi28(activity, dek, title, subtitle, negativeText, onResult)
    }

    fun promptUnwrapDek(
        activity: Activity,
        wrappedDek: ByteArray,
        keyAlias: String,
        title: String,
        subtitle: String,
        negativeText: String,
        onResult: (BiometricResult<ByteArray>) -> Unit,
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            onResult(BiometricResult.Error("Requires Android 9+"))
            return
        }
        promptUnwrapDekApi28(activity, wrappedDek, keyAlias, title, subtitle, negativeText, onResult)
    }

    fun deleteKey(alias: String = DEFAULT_KEY_ALIAS) {
        runCatching {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (keyStore.containsAlias(alias)) {
                keyStore.deleteEntry(alias)
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun promptWrapDekApi28(
        activity: Activity,
        dek: ByteArray,
        title: String,
        subtitle: String,
        negativeText: String,
        onResult: (BiometricResult<Pair<ByteArray, String>>) -> Unit,
    ) {
        val cipher = try {
            deleteKey(DEFAULT_KEY_ALIAS)
            val key = generateKeystoreKey(DEFAULT_KEY_ALIAS)
            Cipher.getInstance(TRANSFORMATION).apply {
                init(Cipher.ENCRYPT_MODE, key)
            }
        } catch (e: Exception) {
            onResult(BiometricResult.Error(e.message ?: "Keystore init failed"))
            return
        }

        val dekCopy = dek.copyOf()
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = buildPrompt(activity, title, subtitle, negativeText) {
            VaultCrypto.wipe(dekCopy)
            onResult(BiometricResult.Cancelled)
        }
        prompt.authenticate(
            BiometricPrompt.CryptoObject(cipher),
            CancellationSignal(),
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    try {
                        val authedCipher = result.cryptoObject?.cipher
                            ?: error("Missing authenticated cipher")
                        val iv = authedCipher.iv
                        val ciphertext = authedCipher.doFinal(dekCopy)
                        val wrapped = ByteBuffer.allocate(iv.size + ciphertext.size)
                            .put(iv)
                            .put(ciphertext)
                            .array()
                        onResult(BiometricResult.Success(wrapped to DEFAULT_KEY_ALIAS))
                    } catch (e: Exception) {
                        onResult(BiometricResult.Error(e.message ?: "Biometric encrypt failed"))
                    } finally {
                        VaultCrypto.wipe(dekCopy)
                    }
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    VaultCrypto.wipe(dekCopy)
                    if (isCancelCode(errorCode)) {
                        onResult(BiometricResult.Cancelled)
                    } else {
                        onResult(BiometricResult.Error(errString.toString()))
                    }
                }
            },
        )
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun promptUnwrapDekApi28(
        activity: Activity,
        wrappedDek: ByteArray,
        keyAlias: String,
        title: String,
        subtitle: String,
        negativeText: String,
        onResult: (BiometricResult<ByteArray>) -> Unit,
    ) {
        if (wrappedDek.size <= VaultCrypto.GCM_IV_LENGTH_BYTES + 16) {
            onResult(BiometricResult.KeyInvalidated)
            return
        }
        val iv = wrappedDek.copyOfRange(0, VaultCrypto.GCM_IV_LENGTH_BYTES)
        val ciphertext = wrappedDek.copyOfRange(VaultCrypto.GCM_IV_LENGTH_BYTES, wrappedDek.size)

        val cipher = try {
            val key = loadKeystoreKey(keyAlias) ?: run {
                onResult(BiometricResult.KeyInvalidated)
                return
            }
            Cipher.getInstance(TRANSFORMATION).apply {
                init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            }
        } catch (_: KeyPermanentlyInvalidatedException) {
            deleteKey(keyAlias)
            onResult(BiometricResult.KeyInvalidated)
            return
        } catch (e: Exception) {
            onResult(BiometricResult.Error(e.message ?: "Keystore decrypt init failed"))
            return
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = buildPrompt(activity, title, subtitle, negativeText) {
            onResult(BiometricResult.Cancelled)
        }
        prompt.authenticate(
            BiometricPrompt.CryptoObject(cipher),
            CancellationSignal(),
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    try {
                        val authedCipher = result.cryptoObject?.cipher
                            ?: error("Missing authenticated cipher")
                        val dek = authedCipher.doFinal(ciphertext)
                        if (dek.size != VaultCrypto.DEK_LENGTH_BYTES) {
                            VaultCrypto.wipe(dek)
                            onResult(BiometricResult.KeyInvalidated)
                        } else {
                            onResult(BiometricResult.Success(dek))
                        }
                    } catch (e: Exception) {
                        onResult(BiometricResult.Error(e.message ?: "Biometric decrypt failed"))
                    }
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (isCancelCode(errorCode)) {
                        onResult(BiometricResult.Cancelled)
                    } else {
                        onResult(BiometricResult.Error(errString.toString()))
                    }
                }
            },
        )
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun buildPrompt(
        activity: Activity,
        title: String,
        subtitle: String,
        negativeText: String,
        onCancel: () -> Unit,
    ): BiometricPrompt {
        val executor = ContextCompat.getMainExecutor(activity)
        return BiometricPrompt.Builder(activity)
            .setTitle(title)
            .setSubtitle(subtitle)
            .setNegativeButton(negativeText, executor) { _, _ -> onCancel() }
            .build()
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun generateKeystoreKey(alias: String): SecretKey {
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val builder = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setKeySize(256)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setUserAuthenticationRequired(true)
            .setInvalidatedByBiometricEnrollment(true)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
        }
        generator.init(builder.build())
        return generator.generateKey()
    }

    private fun loadKeystoreKey(alias: String): SecretKey? {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        return keyStore.getKey(alias, null) as? SecretKey
    }

    private fun isCancelCode(errorCode: Int): Boolean {
        return errorCode == BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED ||
            errorCode == BiometricPrompt.BIOMETRIC_ERROR_CANCELED
    }

    companion object {
        const val DEFAULT_KEY_ALIAS = "onebox_vault_biometric_dek_v1"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
    }
}
