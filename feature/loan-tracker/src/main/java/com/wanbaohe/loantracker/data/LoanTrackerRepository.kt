package com.wanbaohe.loantracker.data

import com.wanbaohe.loantracker.domain.LoanTrackerLoan
import com.wanbaohe.loantracker.domain.LoanTrackerInstallment
import com.wanbaohe.loantracker.domain.LoanTrackerMath
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LoanTrackerRepository @Inject constructor(
    private val store: EncryptedLoanTrackerStore,
) {
    @Synchronized
    fun getAll(): List<LoanTrackerLoan> = store.load()

    @Synchronized
    fun exportEncryptedBackup(passphrase: CharArray): ByteArray = store.exportEncryptedBackup(passphrase)

    @Synchronized
    fun importEncryptedBackup(bytes: ByteArray, passphrase: CharArray) = store.importEncryptedBackup(bytes, passphrase)

    @Synchronized
    fun upsert(loan: LoanTrackerLoan) {
        val current = store.load().toMutableList()
        val index = current.indexOfFirst { it.id == loan.id }
        if (index < 0) {
            current += loan
        } else {
            val previous = current[index]
            val financialTermsChanged =
                previous.originalPrincipalPaise != loan.originalPrincipalPaise ||
                    previous.outstandingPrincipalPaise != loan.outstandingPrincipalPaise ||
                    previous.monthlyEmiPaise != loan.monthlyEmiPaise ||
                    previous.annualInterestRateBasisPoints != loan.annualInterestRateBasisPoints ||
                    previous.nextDueDate != loan.nextDueDate
            val hasExactLenderSchedule = loan.installments.any { it.source == com.wanbaohe.loantracker.domain.LoanScheduleSource.LENDER_DOCUMENT }
            current[index] = if (financialTermsChanged && !hasExactLenderSchedule) loan.copy(installments = emptyList()) else loan
        }
        store.save(current)
    }

    @Synchronized
    fun delete(id: String) {
        store.save(store.load().filterNot { it.id == id })
    }

    @Synchronized
    fun updateInstallment(
        loanId: String,
        installmentNumber: Int,
        status: com.wanbaohe.loantracker.domain.LoanInstallmentStatus? = null,
        rescheduledDate: LocalDate? = null,
        amountOverridePaise: Long? = null,
    ) {
        val current = store.load().toMutableList()
        val index = current.indexOfFirst { it.id == loanId }
        require(index >= 0) { "Loan not found" }
        val loan = current[index]
        val existingSchedule = loan.schedule()
        val target = existingSchedule.firstOrNull { it.installmentNumber == installmentNumber }
            ?: error("Installment not found")
        if (status == com.wanbaohe.loantracker.domain.LoanInstallmentStatus.PAID &&
            target.status != com.wanbaohe.loantracker.domain.LoanInstallmentStatus.PAID &&
            target.remainingAmountPaise > 0L
        ) {
            current[index] = LoanTrackerMath.recordPayment(
                loan = loan,
                installment = target,
                amountPaise = target.remainingAmountPaise,
                date = LocalDate.now(),
                note = "Marked paid",
            )
            store.save(current)
            return
        }
        val rows = existingSchedule.map { row ->
            if (row.installmentNumber != installmentNumber) row else row.copy(
                status = status ?: row.status,
                statusManuallySet = if (status != null) true else row.statusManuallySet,
                rescheduledDate = rescheduledDate ?: row.rescheduledDate,
                amountOverridePaise = amountOverridePaise ?: row.amountOverridePaise,
            )
        }
        var contiguousPaidCount = loan.paymentsMade
        while (rows.firstOrNull { it.installmentNumber == contiguousPaidCount + 1 }?.status == com.wanbaohe.loantracker.domain.LoanInstallmentStatus.PAID) {
            contiguousPaidCount++
        }
        val nextUnpaidDate = rows.firstOrNull { it.status != com.wanbaohe.loantracker.domain.LoanInstallmentStatus.PAID }?.effectiveDate
        current[index] = loan.copy(
            installments = rows,
            paymentsMade = contiguousPaidCount,
            nextDueDate = nextUnpaidDate ?: loan.nextDueDate,
        )
        store.save(current)
    }

    @Synchronized
    fun recordPayment(loanId: String, installmentNumber: Int, amountPaise: Long, date: LocalDate, note: String = "") {
        val current = store.load().toMutableList()
        val index = current.indexOfFirst { it.id == loanId }
        require(index >= 0) { "Loan not found" }
        val loan = current[index]
        val installment = loan.schedule().firstOrNull { it.installmentNumber == installmentNumber }
            ?: error("Installment not found")
        require(installment.status != com.wanbaohe.loantracker.domain.LoanInstallmentStatus.PAID) { "This installment is already marked as paid" }
        require(date <= LocalDate.now()) { "Payment date cannot be in the future" }
        current[index] = LoanTrackerMath.recordPayment(loan, installment, amountPaise, date, note)
        store.save(current)
    }
}
