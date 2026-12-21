package com.wanbaohe.loantracker.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.wanbaohe.loantracker.domain.*
import dagger.hilt.android.qualifiers.ApplicationContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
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
                    .put("openingPrincipalPaise", row.openingPrincipalPaise)
                    .put("closingPrincipalPaise", row.closingPrincipalPaise)
                    .put("source", row.source.name)
                    .put("status", row.status.name)
                    .put("rescheduledDate", row.rescheduledDate?.toString() ?: JSONObject.NULL)
                    .put("amountOverridePaise", row.amountOverridePaise ?: JSONObject.NULL)
                    .put("paidAmountPaise", row.paidAmountPaise))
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
                .put("payments", payments))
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
                    openingPrincipalPaise = row.getLong("openingPrincipalPaise"),
                    closingPrincipalPaise = row.getLong("closingPrincipalPaise"),
                    source = LoanScheduleSource.valueOf(row.optString("source", LoanScheduleSource.ESTIMATED.name)),
                    status = LoanInstallmentStatus.valueOf(row.optString("status", LoanInstallmentStatus.UPCOMING.name)),
                    rescheduledDate = row.optString("rescheduledDate").takeIf { it.isNotBlank() && it != "null" }?.let(LocalDate::parse),
                    amountOverridePaise = if (row.isNull("amountOverridePaise")) null else row.optLong("amountOverridePaise"),
                    paidAmountPaise = row.optLong("paidAmountPaise", 0L),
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
            )
        }
    }
}
