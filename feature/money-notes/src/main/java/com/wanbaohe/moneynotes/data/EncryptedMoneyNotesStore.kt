package com.wanbaohe.moneynotes.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import dagger.hilt.android.qualifiers.ApplicationContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import java.time.LocalDate
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton
import com.wanbaohe.moneynotes.domain.*

/**
 * Encrypted local-only storage. The ciphertext is stored under noBackupFilesDir,
 * and the AES-256 key is non-exportable in Android Keystore.
 *
 * This deliberately does not reuse OneBox's shared Room databases or backup set.
 */
@Singleton
class EncryptedMoneyNotesStore @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val file = File(context.noBackupFilesDir, "money-notes-v1.enc")
    private val keyAlias = "onebox_money_notes_aes_v1"
    private val transformation = "AES/GCM/NoPadding"
    private val BACKUP_MAGIC = byteArrayOf(0x4f, 0x42, 0x4d, 0x4e, 0x01)
    private val BACKUP_PBKDF2_ITERATIONS = 310_000

    @Synchronized
    fun load(): List<MoneyNote> {
        if (!file.exists()) return emptyList()
        val bytes = file.readBytes()
        require(bytes.size > 12) { "Money Notes encrypted data is incomplete" }
        val nonce = bytes.copyOfRange(0, 12)
        val ciphertext = bytes.copyOfRange(12, bytes.size)
        val cipher = Cipher.getInstance(transformation)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, nonce))
        return decode(cipher.doFinal(ciphertext).toString(Charsets.UTF_8))
    }

    @Synchronized
    fun save(notes: List<MoneyNote>) {
        val cipher = Cipher.getInstance(transformation)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(encode(notes).toByteArray(Charsets.UTF_8))
        val output = cipher.iv + encrypted
        val temporary = File(file.parentFile, file.name + ".tmp")
        temporary.writeBytes(output)
        try {
            Files.move(
                temporary.toPath(),
                file.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING,
            )
        } catch (failure: Exception) {
            temporary.delete()
            throw IllegalStateException("Unable to commit encrypted Money Notes file", failure)
        }
    }

    @Synchronized
    fun exportEncryptedBackup(passphrase: CharArray): ByteArray {
        require(passphrase.size >= 12) { "Backup passphrase must contain at least 12 characters" }
        val salt = ByteArray(16).also(SecureRandom()::nextBytes)
        val iv = ByteArray(12).also(SecureRandom()::nextBytes)
        val derived = deriveBackupKey(passphrase, salt)
        return try {
            val cipher = Cipher.getInstance(transformation)
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(derived, "AES"), GCMParameterSpec(128, iv))
            cipher.updateAAD(BACKUP_MAGIC + salt)
            val encrypted = cipher.doFinal(encode(load()).toByteArray(Charsets.UTF_8))
            BACKUP_MAGIC + salt + iv + encrypted
        } finally {
            derived.fill(0)
        }
    }

    @Synchronized
    fun decryptEncryptedBackup(bytes: ByteArray, passphrase: CharArray): List<MoneyNote> {
        require(passphrase.size >= 12) { "Backup passphrase must contain at least 12 characters" }
        require(bytes.size >= BACKUP_MAGIC.size + 16 + 12 + 16) { "Encrypted backup is incomplete" }
        val header = bytes.copyOfRange(0, BACKUP_MAGIC.size)
        require(header.contentEquals(BACKUP_MAGIC)) { "Unsupported Money Notes backup format" }
        val salt = bytes.copyOfRange(BACKUP_MAGIC.size, BACKUP_MAGIC.size + 16)
        val iv = bytes.copyOfRange(BACKUP_MAGIC.size + 16, BACKUP_MAGIC.size + 28)
        val ciphertext = bytes.copyOfRange(BACKUP_MAGIC.size + 28, bytes.size)
        val derived = deriveBackupKey(passphrase, salt)
        val cipher = Cipher.getInstance(transformation)
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(derived, "AES"), GCMParameterSpec(128, iv))
        cipher.updateAAD(header + salt)
        return try {
            decode(cipher.doFinal(ciphertext).toString(Charsets.UTF_8))
        } catch (failure: Exception) {
            throw IllegalArgumentException("Incorrect passphrase or damaged Money Notes backup", failure)
        } finally {
            derived.fill(0)
        }
    }

    private fun deriveBackupKey(passphrase: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(passphrase, salt, BACKUP_PBKDF2_ITERATIONS, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(keyAlias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                keyAlias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setKeySize(256)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build(),
        )
        return generator.generateKey()
    }

    private fun encode(notes: List<MoneyNote>): String {
        val array = JSONArray()
        notes.forEach { note ->
            val payments = JSONArray()
            note.payments.forEach { payment ->
                payments.put(JSONObject()
                    .put("id", payment.id)
                    .put("amountPaise", payment.amountPaise)
                    .put("date", payment.date.toString())
                    .put("note", payment.note)
                    .put("allocation", payment.allocation.name))
            }
            array.put(JSONObject()
                .put("id", note.id)
                .put("direction", note.direction.name)
                .put("personName", note.personName)
                .put("principalPaise", note.principalPaise)
                .put("startDate", note.startDate.toString())
                .put("description", note.description)
                .put("interestRateBasisPoints", note.interestRateBasisPoints)
                .put("loanType", note.loanType.name)
                .put("payments", payments))
        }
        return array.toString()
    }

    private fun decode(json: String): List<MoneyNote> {
        val array = JSONArray(json)
        return (0 until array.length()).map { index ->
            val item = requireNotNull(array.optJSONObject(index)) { "Invalid Money Notes record at index $index" }
            val paymentsArray = item.getJSONArray("payments")
            val payments = (0 until paymentsArray.length()).map { paymentIndex ->
                val payment = paymentsArray.getJSONObject(paymentIndex)
                MoneyNotePayment(
                    id = payment.getString("id"),
                    amountPaise = payment.getLong("amountPaise"),
                    date = LocalDate.parse(payment.getString("date")),
                    note = payment.optString("note", ""),
                    allocation = MoneyNotePaymentAllocation.valueOf(payment.getString("allocation")),
                )
            }
            MoneyNote(
                id = item.getString("id"),
                direction = MoneyNoteDirection.valueOf(item.getString("direction")),
                personName = item.getString("personName"),
                principalPaise = item.getLong("principalPaise"),
                startDate = LocalDate.parse(item.getString("startDate")),
                description = item.optString("description", ""),
                interestRateBasisPoints = item.getInt("interestRateBasisPoints"),
                loanType = MoneyNoteLoanType.valueOf(item.getString("loanType")),
                payments = payments,
            )
        }
    }
}
