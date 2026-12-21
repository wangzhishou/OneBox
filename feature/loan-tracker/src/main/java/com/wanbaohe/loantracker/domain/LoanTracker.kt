package com.wanbaohe.loantracker.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.util.UUID

enum class LoanInstallmentStatus { UPCOMING, OVERDUE, PAID }
enum class LoanScheduleSource { ESTIMATED, LENDER_DOCUMENT }

data class LoanTrackerPayment(
    val id: String = UUID.randomUUID().toString(),
    val date: LocalDate,
    val amountPaise: Long,
    val principalReductionPaise: Long,
    val interestPortionPaise: Long,
    val installmentDate: LocalDate? = null,
    val note: String = "",
) {
    init {
        require(amountPaise > 0L) { "Payment amount must be positive" }
        require(principalReductionPaise >= 0L && interestPortionPaise >= 0L)
        require(Math.addExact(principalReductionPaise, interestPortionPaise) <= amountPaise)
    }
}

data class LoanTrackerInstallment(
    val installmentNumber: Int,
    val dueDate: LocalDate,
    val amountPaise: Long,
    val principalPaise: Long,
    val interestPaise: Long,
    val openingPrincipalPaise: Long,
    val closingPrincipalPaise: Long,
    val source: LoanScheduleSource = LoanScheduleSource.ESTIMATED,
    val status: LoanInstallmentStatus = LoanInstallmentStatus.UPCOMING,
    val rescheduledDate: LocalDate? = null,
    val amountOverridePaise: Long? = null,
) {
    val effectiveDate: LocalDate get() = rescheduledDate ?: dueDate
    val effectiveAmountPaise: Long get() = amountOverridePaise ?: amountPaise
}

data class LoanTrackerLoan(
    val id: String = UUID.randomUUID().toString(),
    val lender: String,
    val outstandingPrincipalPaise: Long,
    val monthlyEmiPaise: Long,
    val nextDueDate: LocalDate,
    val annualInterestRateBasisPoints: Int = 0,
    val originalPrincipalPaise: Long = outstandingPrincipalPaise,
    val paymentsMade: Int = 0,
    val totalPayments: Int = 0,
    val borrowerName: String = "",
    val agreementNumber: String = "",
    val loanNumber: String = "",
    val startDate: LocalDate = nextDueDate,
    val installments: List<LoanTrackerInstallment> = emptyList(),
    val payments: List<LoanTrackerPayment> = emptyList(),
) {
    init {
        require(lender.isNotBlank()) { "Lender name is required" }
        require(outstandingPrincipalPaise >= 0L) { "Outstanding balance cannot be negative" }
        require(monthlyEmiPaise >= 0L) { "Monthly EMI cannot be negative" }
        require(originalPrincipalPaise > 0L) { "Original principal must be greater than zero" }
        require(outstandingPrincipalPaise <= originalPrincipalPaise) { "Outstanding balance cannot exceed original principal" }
        require(annualInterestRateBasisPoints in 0..1_000_000) { "Annual interest rate must be between 0% and 10000%" }
        require(paymentsMade >= 0)
        require(totalPayments in 0..600)
        require(totalPayments == 0 || paymentsMade <= totalPayments) { "Paid installments cannot exceed loan tenure" }
        require(installments.map { it.installmentNumber }.distinct().size == installments.size)
        require(installments.all { it.amountPaise >= 0L && it.principalPaise >= 0L && it.interestPaise >= 0L })
    }

    val progress: Float
        get() = ((originalPrincipalPaise - outstandingPrincipalPaise).toDouble() / originalPrincipalPaise)
            .toFloat().coerceIn(0f, 1f)

    val monthlyInterestPaise: Long
        get() = BigDecimal.valueOf(outstandingPrincipalPaise)
            .multiply(BigDecimal.valueOf(annualInterestRateBasisPoints.toLong()))
            .divide(BigDecimal.valueOf(10_000L * 12L), 0, RoundingMode.HALF_UP)
            .longValueExact()

    fun schedule(): List<LoanTrackerInstallment> {
        if (installments.isNotEmpty()) return installments.sortedBy { it.installmentNumber }
        if (outstandingPrincipalPaise == 0L || monthlyEmiPaise == 0L) return emptyList()
        val maxMonths = if (totalPayments > 0) (totalPayments - paymentsMade).coerceAtLeast(0) else 600
        if (maxMonths == 0) return emptyList()
        var balance = outstandingPrincipalPaise
        val monthlyRate = BigDecimal.valueOf(annualInterestRateBasisPoints.toLong())
            .divide(BigDecimal.valueOf(10_000L * 12L), 18, RoundingMode.HALF_UP)
        val rows = ArrayList<LoanTrackerInstallment>()
        var month = 0
        while (balance > 0L && month < maxMonths) {
            val interest = BigDecimal.valueOf(balance).multiply(monthlyRate)
                .setScale(0, RoundingMode.HALF_UP).longValueExact()
            if (monthlyEmiPaise <= interest) break
            val amount = minOf(monthlyEmiPaise, Math.addExact(balance, interest))
            val principal = (amount - interest).coerceIn(0L, balance)
            val closing = balance - principal
            val date = nextDueDate.plusMonths(month.toLong())
            rows += LoanTrackerInstallment(
                installmentNumber = paymentsMade + month + 1,
                dueDate = date,
                amountPaise = amount,
                principalPaise = principal,
                interestPaise = interest,
                openingPrincipalPaise = balance,
                closingPrincipalPaise = closing,
            )
            balance = closing
            month++
        }
        return rows
    }

    fun nextUnpaidDueDate(today: LocalDate = LocalDate.now()): LocalDate? =
        schedule().firstOrNull { row ->
            row.status != LoanInstallmentStatus.PAID && (row.rescheduledDate ?: row.dueDate).let { !it.isBefore(today) || it.isBefore(today) }
        }?.effectiveDate

    fun statusFor(installment: LoanTrackerInstallment, today: LocalDate = LocalDate.now()): LoanInstallmentStatus =
        when {
            installment.status == LoanInstallmentStatus.PAID -> LoanInstallmentStatus.PAID
            installment.effectiveDate.isBefore(today) -> LoanInstallmentStatus.OVERDUE
            else -> LoanInstallmentStatus.UPCOMING
        }
}

object LoanTrackerMath {
    fun calculatePendingTotal(installments: List<LoanTrackerInstallment>): Long =
        installments.filter { it.status != LoanInstallmentStatus.PAID }
            .fold(0L) { total, row -> Math.addExact(total, row.effectiveAmountPaise) }

    fun calculateEstimatedRemainingInterest(loan: LoanTrackerLoan): Long =
        loan.schedule().fold(0L) { total, row -> Math.addExact(total, row.interestPaise) }

    fun recordPayment(
        loan: LoanTrackerLoan,
        installment: LoanTrackerInstallment,
        amountPaise: Long,
        date: LocalDate,
        note: String = "",
    ): LoanTrackerLoan {
        require(amountPaise > 0L) { "Payment must be greater than zero" }
        require(date >= loan.startDate) { "Payment date cannot be before the loan start date" }
        val interestDue = installment.interestPaise
        val interestPaid = minOf(amountPaise, interestDue)
        val principalPaid = minOf((amountPaise - interestPaid).coerceAtLeast(0L), loan.outstandingPrincipalPaise)
        require(principalPaid + interestPaid <= amountPaise)
        val updatedRows = loan.schedule().map {
            if (it.installmentNumber == installment.installmentNumber) it.copy(status = LoanInstallmentStatus.PAID) else it
        }
        val payment = LoanTrackerPayment(
            date = date,
            amountPaise = amountPaise,
            principalReductionPaise = principalPaid,
            interestPortionPaise = interestPaid,
            installmentDate = installment.dueDate,
            note = note,
        )
        return loan.copy(
            outstandingPrincipalPaise = (loan.outstandingPrincipalPaise - principalPaid).coerceAtLeast(0L),
            paymentsMade = loan.paymentsMade + 1,
            installments = updatedRows,
            payments = loan.payments + payment,
        )
    }
}
