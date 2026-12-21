package com.wanbaohe.loantracker.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.util.UUID

enum class LoanInstallmentStatus { UPCOMING, PARTIALLY_PAID, OVERDUE, PAID }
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
        require(Math.addExact(principalReductionPaise, interestPortionPaise) == amountPaise)
    }
}

data class LoanTrackerInstallment(
    val installmentNumber: Int,
    val dueDate: LocalDate,
    val amountPaise: Long,
    val principalPaise: Long,
    val interestPaise: Long,
    val openingPrincipalPaise: Long?,
    val closingPrincipalPaise: Long?,
    val source: LoanScheduleSource = LoanScheduleSource.ESTIMATED,
    val status: LoanInstallmentStatus = LoanInstallmentStatus.UPCOMING,
    val statusManuallySet: Boolean = false,
    val rescheduledDate: LocalDate? = null,
    val amountOverridePaise: Long? = null,
    val paidAmountPaise: Long = 0L,
    val annualRateBasisPoints: Int? = null,
) {
    val effectiveDate: LocalDate get() = rescheduledDate ?: dueDate
    val effectiveAmountPaise: Long get() = amountOverridePaise ?: amountPaise
    val remainingAmountPaise: Long get() = (effectiveAmountPaise - paidAmountPaise).coerceAtLeast(0L)

    init {
        require(installmentNumber > 0)
        require(amountPaise >= 0L && principalPaise >= 0L && interestPaise >= 0L)
        require(openingPrincipalPaise == null || openingPrincipalPaise >= 0L)
        require(closingPrincipalPaise == null || closingPrincipalPaise >= 0L)
        require(amountOverridePaise == null || amountOverridePaise > 0L)
        require(paidAmountPaise >= 0L)
        require(annualRateBasisPoints == null || annualRateBasisPoints in 0..1_000_000)
    }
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
    val statementOutstandingPaise: Long? = null,
    val statementDate: LocalDate? = null,
    val documentAprPercent: Double? = null,
    val documentProcessingFeePaise: Long? = null,
    val documentTotalInterestPaise: Long? = null,
    val documentDeclaredTotalRepaymentPaise: Long? = null,
    val documentNetDisbursedPaise: Long? = null,
    val documentLoanId: String? = null,
    val documentRepaymentEndDate: String? = null,
    val documentPrepaymentCharge: String? = null,
    val documentForeclosureCharge: String? = null,
    val documentBounceCharge: String? = null,
    val documentIllustrative: Boolean = false,
    val documentWarnings: List<String> = emptyList(),
    val remindersEnabled: Boolean = true,
) {
    init {
        require(lender.isNotBlank()) { "Lender name is required" }
        require(outstandingPrincipalPaise >= 0L) { "Outstanding balance cannot be negative" }
        require(monthlyEmiPaise >= 0L) { "Monthly EMI cannot be negative" }
        require(originalPrincipalPaise > 0L) { "Original principal must be greater than zero" }
        require(outstandingPrincipalPaise <= originalPrincipalPaise) { "Outstanding balance cannot exceed original principal" }
        require(statementOutstandingPaise == null || statementOutstandingPaise in 0L..originalPrincipalPaise)
        require(documentProcessingFeePaise == null || documentProcessingFeePaise >= 0L)
        require(documentTotalInterestPaise == null || documentTotalInterestPaise >= 0L)
        require(documentDeclaredTotalRepaymentPaise == null || documentDeclaredTotalRepaymentPaise >= 0L)
        require(documentNetDisbursedPaise == null || documentNetDisbursedPaise >= 0L)
        require(documentAprPercent == null || documentAprPercent.isFinite() && documentAprPercent >= 0.0)
        require(annualInterestRateBasisPoints in 0..1_000_000) { "Annual interest rate must be between 0% and 10000%" }
        require(paymentsMade >= 0)
        require(totalPayments in 0..600)
        require(totalPayments == 0 || paymentsMade <= totalPayments) { "Paid installments cannot exceed loan tenure" }
        require(installments.map { it.installmentNumber }.distinct().size == installments.size)
        require(installments.all { it.installmentNumber > 0 })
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
        if (installments.any { it.source == LoanScheduleSource.LENDER_DOCUMENT }) {
            return installments.sortedBy { it.installmentNumber }
        }
        val paidRows = installments.filter { it.status == LoanInstallmentStatus.PAID }
            .sortedBy { it.installmentNumber }
        if (outstandingPrincipalPaise == 0L || monthlyEmiPaise == 0L) return paidRows
        var contiguousPaidCount = 0
        while (installments.firstOrNull { it.installmentNumber == contiguousPaidCount + 1 }?.status == LoanInstallmentStatus.PAID) {
            contiguousPaidCount++
        }
        val effectivePaidCount = maxOf(paymentsMade, contiguousPaidCount)
        val maxMonths = if (totalPayments > 0) (totalPayments - effectivePaidCount).coerceAtLeast(0) else 600
        if (maxMonths == 0) return paidRows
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
                installmentNumber = effectivePaidCount + month + 1,
                dueDate = date,
                amountPaise = amount,
                principalPaise = principal,
                interestPaise = interest,
                openingPrincipalPaise = balance,
                closingPrincipalPaise = closing,
                annualRateBasisPoints = annualInterestRateBasisPoints,
            )
            balance = closing
            month++
        }
        val savedByNumber = installments.associateBy { it.installmentNumber }
        val merged = rows.map { generated ->
            val saved = savedByNumber[generated.installmentNumber] ?: return@map generated
            generated.copy(
                status = saved.status,
                statusManuallySet = saved.statusManuallySet,
                rescheduledDate = saved.rescheduledDate,
                amountOverridePaise = saved.amountOverridePaise,
                paidAmountPaise = saved.paidAmountPaise,
                annualRateBasisPoints = saved.annualRateBasisPoints ?: generated.annualRateBasisPoints,
            )
        }
        return (paidRows.filter { it.installmentNumber <= effectivePaidCount } + merged)
            .distinctBy { it.installmentNumber }
            .sortedBy { it.installmentNumber }
    }

    fun nextUnpaidDueDate(today: LocalDate = LocalDate.now()): LocalDate? =
        schedule().firstOrNull { statusFor(it, today) != LoanInstallmentStatus.PAID }?.effectiveDate

    fun statusFor(installment: LoanTrackerInstallment, today: LocalDate = LocalDate.now()): LoanInstallmentStatus =
        when {
            installment.status == LoanInstallmentStatus.PAID -> LoanInstallmentStatus.PAID
            installment.status == LoanInstallmentStatus.PARTIALLY_PAID -> LoanInstallmentStatus.PARTIALLY_PAID
            installment.statusManuallySet -> installment.status
            installment.effectiveDate.isBefore(today) -> LoanInstallmentStatus.OVERDUE
            else -> LoanInstallmentStatus.UPCOMING
        }
}

object LoanTrackerMath {
    fun calculatePendingTotal(installments: List<LoanTrackerInstallment>): Long =
        installments.filter { it.status != LoanInstallmentStatus.PAID }
            .fold(0L) { total, row -> Math.addExact(total, row.remainingAmountPaise) }

    fun calculateEstimatedRemainingInterest(loan: LoanTrackerLoan): Long =
        loan.schedule().filter { it.status != LoanInstallmentStatus.PAID }.fold(0L) { total, row ->
            val paid = loan.payments.filter { it.installmentDate == row.dueDate }.sumOf { it.interestPortionPaise }
            Math.addExact(total, (row.interestPaise - paid).coerceAtLeast(0L))
        }

    fun recordPayment(
        loan: LoanTrackerLoan,
        installment: LoanTrackerInstallment,
        amountPaise: Long,
        date: LocalDate,
        note: String = "",
    ): LoanTrackerLoan {
        require(amountPaise > 0L) { "Payment must be greater than zero" }
        require(date >= loan.startDate) { "Payment date cannot be before the loan start date" }
        require(installment.status != LoanInstallmentStatus.PAID) { "This installment is already paid" }
        val nextUnpaidNumber = loan.schedule().firstOrNull { it.status != LoanInstallmentStatus.PAID }?.installmentNumber
        require(nextUnpaidNumber == installment.installmentNumber) {
            "Record EMI payments against the next unpaid installment to keep the reducing-balance schedule accurate"
        }
        val interestAlreadyPaid = loan.payments
            .filter { it.installmentDate == installment.dueDate }
            .sumOf { it.interestPortionPaise }
        val interestRemaining = (installment.interestPaise - interestAlreadyPaid).coerceAtLeast(0L)
        val interestPaid = minOf(amountPaise, interestRemaining)
        val principalPaid = minOf((amountPaise - interestPaid).coerceAtLeast(0L), loan.outstandingPrincipalPaise)
        require(Math.addExact(interestPaid, principalPaid) == amountPaise) {
            "Payment exceeds the remaining principal and interest"
        }
        val paidTotal = Math.addExact(installment.paidAmountPaise, amountPaise)
        val isFullyPaid = paidTotal >= installment.effectiveAmountPaise
        val currentSchedule = loan.schedule()
        val updatedRows = currentSchedule.map { row ->
            if (row.installmentNumber == installment.installmentNumber) {
                row.copy(
                    status = if (isFullyPaid) LoanInstallmentStatus.PAID else LoanInstallmentStatus.PARTIALLY_PAID,
                    statusManuallySet = true,
                    paidAmountPaise = paidTotal,
                )
            } else row
        }
        val payment = LoanTrackerPayment(
            date = date,
            amountPaise = amountPaise,
            principalReductionPaise = principalPaid,
            interestPortionPaise = interestPaid,
            installmentDate = installment.dueDate,
            note = note,
        )
        var contiguousPaidCount = loan.paymentsMade
        while (updatedRows.firstOrNull { it.installmentNumber == contiguousPaidCount + 1 }?.status == LoanInstallmentStatus.PAID) {
            contiguousPaidCount++
        }
        val nextUnpaidDate = updatedRows.firstOrNull { it.status != LoanInstallmentStatus.PAID }?.effectiveDate
        return loan.copy(
            outstandingPrincipalPaise = (loan.outstandingPrincipalPaise - principalPaid).coerceAtLeast(0L),
            nextDueDate = nextUnpaidDate ?: if (isFullyPaid) installment.effectiveDate.plusMonths(1) else loan.nextDueDate,
            paymentsMade = contiguousPaidCount,
            installments = updatedRows,
            payments = loan.payments + payment,
        )
    }
}
