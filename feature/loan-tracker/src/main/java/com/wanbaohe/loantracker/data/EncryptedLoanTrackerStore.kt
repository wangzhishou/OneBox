package com.wanbaohe.loantracker.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.wanbaohe.loantracker.domain.*
import dagger.hilt.android.qualifiers.ApplicationContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.KeyStore
import java.time.LocalDate
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class EncryptedLoanTrackerStore @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val file = File(context.noBackupFilesDir, "loan-tracker-v1.enc")
    private val keyAlias = "onebox_loan_tracker_aes_v1"
    private val BACKUP_MAGIC = byteArrayOf(0x4f, 0x42, 0x4c, 0x54, 0x01)
    private val BACKUP_PBKDF2_ITERATIONS = 310_000

    @Synchronized
    fun load(): List<LoanTrackerLoan> {
        if (!file.exists()) return emptyList()
        val bytes = file.readBytes()
        require(bytes.size > 12) { "Loan Tracker encrypted data is incomplete" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes.copyOfRange(0, 12)))
        return decode(cipher.doFinal(bytes.copyOfRange(12, bytes.size)).toString(Charsets.UTF_8))
    }

    @Synchronized
    fun save(loans: List<LoanTrackerLoan>) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.iv + cipher.doFinal(encode(loans).toByteArray(Charsets.UTF_8))
        val temp = File(file.parentFile, file.name + ".tmp")
        temp.writeBytes(encrypted)
        try {
            Files.move(temp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } catch (failure: Exception) {
            temp.delete()
            throw IllegalStateException("Unable to save encrypted Loan Tracker data", failure)
        }
    }

    @Synchronized
    fun exportEncryptedBackup(passphrase: CharArray): ByteArray {
        require(passphrase.size >= 12) { "Backup passphrase must contain at least 12 characters" }
        val salt = ByteArray(16).also(SecureRandom()::nextBytes)
        val header = BACKUP_MAGIC
        val derived = deriveBackupKey(passphrase, salt)
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(derived, "AES"), GCMParameterSpec(128, ByteArray(12).also(SecureRandom()::nextBytes)))
            cipher.updateAAD(header + salt)
            val encrypted = cipher.doFinal(encode(load()).toByteArray(Charsets.UTF_8))
            header + salt + cipher.iv + encrypted
        } finally {
            derived.fill(0)
        }
    }

    @Synchronized
    fun importEncryptedBackup(bytes: ByteArray, passphrase: CharArray) {
        require(passphrase.size >= 12) { "Backup passphrase must contain at least 12 characters" }
        require(bytes.size >= BACKUP_MAGIC.size + 16 + 12 + 16) { "Encrypted backup is incomplete" }
        val header = bytes.copyOfRange(0, BACKUP_MAGIC.size)
        require(header.contentEquals(BACKUP_MAGIC)) { "Unsupported Loan Tracker backup format" }
        val saltStart = BACKUP_MAGIC.size
        val salt = bytes.copyOfRange(saltStart, saltStart + 16)
        val iv = bytes.copyOfRange(saltStart + 16, saltStart + 28)
        val ciphertext = bytes.copyOfRange(saltStart + 28, bytes.size)
        val derived = deriveBackupKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(derived, "AES"), GCMParameterSpec(128, iv))
        cipher.updateAAD(header + salt)
        val decoded = try {
            decode(cipher.doFinal(ciphertext).toString(Charsets.UTF_8))
        } catch (failure: Exception) {
            throw IllegalArgumentException("Incorrect passphrase or damaged Loan Tracker backup", failure)
        } finally {
            derived.fill(0)
        }
        require(decoded.map { it.id }.distinct().size == decoded.size) {
            "Backup contains duplicate loan IDs and cannot be restored."
        }
        save(decoded)
    }

    private fun deriveBackupKey(passphrase: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(passphrase, salt, BACKUP_PBKDF2_ITERATIONS, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(keyAlias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(keyAlias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setKeySize(256)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    private fun encode(loans: List<LoanTrackerLoan>): String {
        val array = JSONArray()
        loans.forEach { loan ->
            val installments = JSONArray()
            loan.installments.forEach { row ->
                installments.put(JSONObject()
                    .put("installmentNumber", row.installmentNumber)
                    .put("dueDate", row.dueDate.toString())
                    .put("amountPaise", row.amountPaise)
                    .put("principalPaise", row.principalPaise)
                    .put("interestPaise", row.interestPaise)
                    .put("openingPrincipalPaise", row.openingPrincipalPaise ?: JSONObject.NULL)
                    .put("closingPrincipalPaise", row.closingPrincipalPaise ?: JSONObject.NULL)
                    .put("source", row.source.name)
                    .put("status", row.status.name)
                    .put("statusManuallySet", row.statusManuallySet)
                    .put("rescheduledDate", row.rescheduledDate?.toString() ?: JSONObject.NULL)
                    .put("amountOverridePaise", row.amountOverridePaise ?: JSONObject.NULL)
                    .put("paidAmountPaise", row.paidAmountPaise)
                    .put("annualRateBasisPoints", row.annualRateBasisPoints ?: JSONObject.NULL))
            }
            val payments = JSONArray()
            loan.payments.forEach { payment ->
                payments.put(JSONObject()
                    .put("id", payment.id)
                    .put("date", payment.date.toString())
                    .put("amountPaise", payment.amountPaise)
                    .put("principalReductionPaise", payment.principalReductionPaise)
                    .put("interestPortionPaise", payment.interestPortionPaise)
                    .put("installmentDate", payment.installmentDate?.toString() ?: JSONObject.NULL)
                    .put("note", payment.note))
            }
            array.put(JSONObject()
                .put("id", loan.id)
                .put("lender", loan.lender)
                .put("outstandingPrincipalPaise", loan.outstandingPrincipalPaise)
                .put("monthlyEmiPaise", loan.monthlyEmiPaise)
                .put("nextDueDate", loan.nextDueDate.toString())
                .put("annualInterestRateBasisPoints", loan.annualInterestRateBasisPoints)
                .put("originalPrincipalPaise", loan.originalPrincipalPaise)
                .put("paymentsMade", loan.paymentsMade)
                .put("totalPayments", loan.totalPayments)
                .put("borrowerName", loan.borrowerName)
                .put("agreementNumber", loan.agreementNumber)
                .put("loanNumber", loan.loanNumber)
                .put("startDate", loan.startDate.toString())
                .put("installments", installments)
                .put("payments", payments)
                .put("statementOutstandingPaise", loan.statementOutstandingPaise ?: JSONObject.NULL)
                .put("statementDate", loan.statementDate?.toString() ?: JSONObject.NULL)
                .put("documentAprPercent", loan.documentAprPercent ?: JSONObject.NULL)
                .put("documentProcessingFeePaise", loan.documentProcessingFeePaise ?: JSONObject.NULL)
                .put("documentTotalInterestPaise", loan.documentTotalInterestPaise ?: JSONObject.NULL)
                .put("documentDeclaredTotalRepaymentPaise", loan.documentDeclaredTotalRepaymentPaise ?: JSONObject.NULL)
                .put("documentNetDisbursedPaise", loan.documentNetDisbursedPaise ?: JSONObject.NULL)
                .put("documentLoanId", loan.documentLoanId ?: JSONObject.NULL)
                .put("documentRepaymentEndDate", loan.documentRepaymentEndDate ?: JSONObject.NULL)
                .put("documentPrepaymentCharge", loan.documentPrepaymentCharge ?: JSONObject.NULL)
                .put("documentForeclosureCharge", loan.documentForeclosureCharge ?: JSONObject.NULL)
                .put("documentBounceCharge", loan.documentBounceCharge ?: JSONObject.NULL)
                .put("documentIllustrative", loan.documentIllustrative)
                .put("documentWarnings", JSONArray(loan.documentWarnings))
                .put("remindersEnabled", loan.remindersEnabled))
        }
        return array.toString()
    }

    private fun decode(raw: String): List<LoanTrackerLoan> {
        val array = JSONArray(raw)
        return (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            val installmentArray = item.optJSONArray("installments") ?: JSONArray()
            val installments = (0 until installmentArray.length()).map { rowIndex ->
                val row = installmentArray.getJSONObject(rowIndex)
                LoanTrackerInstallment(
                    installmentNumber = row.getInt("installmentNumber"),
                    dueDate = LocalDate.parse(row.getString("dueDate")),
                    amountPaise = row.getLong("amountPaise"),
                    principalPaise = row.getLong("principalPaise"),
                    interestPaise = row.getLong("interestPaise"),
                    openingPrincipalPaise = if (row.isNull("openingPrincipalPaise")) null else row.optLong("openingPrincipalPaise"),
                    closingPrincipalPaise = if (row.isNull("closingPrincipalPaise")) null else row.optLong("closingPrincipalPaise"),
                    source = LoanScheduleSource.valueOf(row.optString("source", LoanScheduleSource.ESTIMATED.name)),
                    status = LoanInstallmentStatus.valueOf(row.optString("status", LoanInstallmentStatus.UPCOMING.name)),
                    statusManuallySet = row.optBoolean("statusManuallySet", false),
                    rescheduledDate = row.optString("rescheduledDate").takeIf { it.isNotBlank() && it != "null" }?.let(LocalDate::parse),
                    amountOverridePaise = if (row.isNull("amountOverridePaise")) null else row.optLong("amountOverridePaise"),
                    paidAmountPaise = row.optLong("paidAmountPaise", 0L),
                    annualRateBasisPoints = if (row.isNull("annualRateBasisPoints")) null else row.optInt("annualRateBasisPoints"),
                )
            }
            val paymentArray = item.optJSONArray("payments") ?: JSONArray()
            val payments = (0 until paymentArray.length()).map { paymentIndex ->
                val payment = paymentArray.getJSONObject(paymentIndex)
                LoanTrackerPayment(
                    id = payment.getString("id"),
                    date = LocalDate.parse(payment.getString("date")),
                    amountPaise = payment.getLong("amountPaise"),
                    principalReductionPaise = payment.getLong("principalReductionPaise"),
                    interestPortionPaise = payment.getLong("interestPortionPaise"),
                    installmentDate = payment.optString("installmentDate").takeIf { it.isNotBlank() && it != "null" }?.let(LocalDate::parse),
                    note = payment.optString("note", ""),
                )
            }
            LoanTrackerLoan(
                id = item.getString("id"),
                lender = item.getString("lender"),
                outstandingPrincipalPaise = item.getLong("outstandingPrincipalPaise"),
                monthlyEmiPaise = item.getLong("monthlyEmiPaise"),
                nextDueDate = LocalDate.parse(item.getString("nextDueDate")),
                annualInterestRateBasisPoints = item.optInt("annualInterestRateBasisPoints", 0),
                originalPrincipalPaise = item.optLong("originalPrincipalPaise", item.getLong("outstandingPrincipalPaise")),
                paymentsMade = item.optInt("paymentsMade", 0),
                totalPayments = item.optInt("totalPayments", 0),
                borrowerName = item.optString("borrowerName", ""),
                agreementNumber = item.optString("agreementNumber", ""),
                loanNumber = item.optString("loanNumber", ""),
                startDate = LocalDate.parse(item.optString("startDate", item.getString("nextDueDate"))),
                installments = installments,
                payments = payments,
                statementOutstandingPaise = if (item.isNull("statementOutstandingPaise")) null else item.optLong("statementOutstandingPaise"),
                statementDate = item.optString("statementDate").takeIf { it.isNotBlank() && it != "null" }?.let(LocalDate::parse),
                documentAprPercent = if (item.isNull("documentAprPercent")) null else item.optDouble("documentAprPercent"),
                documentProcessingFeePaise = if (item.isNull("documentProcessingFeePaise")) null else item.optLong("documentProcessingFeePaise"),
                documentTotalInterestPaise = if (item.isNull("documentTotalInterestPaise")) null else item.optLong("documentTotalInterestPaise"),
                documentDeclaredTotalRepaymentPaise = if (item.isNull("documentDeclaredTotalRepaymentPaise")) null else item.optLong("documentDeclaredTotalRepaymentPaise"),
                documentNetDisbursedPaise = if (item.isNull("documentNetDisbursedPaise")) null else item.optLong("documentNetDisbursedPaise"),
                documentLoanId = item.optString("documentLoanId").takeIf { it.isNotBlank() && it != "null" },
                documentRepaymentEndDate = item.optString("documentRepaymentEndDate").takeIf { it.isNotBlank() && it != "null" },
                documentPrepaymentCharge = item.optString("documentPrepaymentCharge").takeIf { it.isNotBlank() && it != "null" },
                documentForeclosureCharge = item.optString("documentForeclosureCharge").takeIf { it.isNotBlank() && it != "null" },
                documentBounceCharge = item.optString("documentBounceCharge").takeIf { it.isNotBlank() && it != "null" },
                documentIllustrative = item.optBoolean("documentIllustrative", false),
                documentWarnings = item.optJSONArray("documentWarnings")?.let { warnings ->
                    (0 until warnings.length()).map { warnings.getString(it) }
                } ?: emptyList(),
                remindersEnabled = item.optBoolean("remindersEnabled", true),
            )
        }
    }
}
