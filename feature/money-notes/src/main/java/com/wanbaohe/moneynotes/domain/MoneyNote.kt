package com.wanbaohe.moneynotes.domain

import java.time.LocalDate
import java.util.UUID

enum class MoneyNoteDirection { I_NEED_TO_PAY, I_NEED_TO_COLLECT }
enum class MoneyNoteLoanType { GOLD_LOAN, LOCAL_LOAN, FAMILY_FRIENDS, OTHER }
enum class MoneyNoteStatus { PENDING, PARTIALLY_PAID, SETTLED }
enum class MoneyNotePaymentAllocation { INTEREST_ONLY, PRINCIPAL_ONLY, BOTH }

data class MoneyNotePayment(
    val id: String = UUID.randomUUID().toString(),
    val amountPaise: Long,
    val date: LocalDate,
    val note: String = "",
    val allocation: MoneyNotePaymentAllocation = MoneyNotePaymentAllocation.BOTH,
)

data class MoneyNoteBalance(
    val principalPaise: Long,
    val unpaidInterestPaise: Long,
) {
    val totalPaise: Long
        get() = Math.addExact(principalPaise, unpaidInterestPaise)
}

data class MoneyNote(
    val id: String = UUID.randomUUID().toString(),
    val direction: MoneyNoteDirection,
    val personName: String,
    val principalPaise: Long,
    val startDate: LocalDate,
    val description: String = "",
    val interestRateBasisPoints: Int = 0,
    val loanType: MoneyNoteLoanType = MoneyNoteLoanType.OTHER,
    val payments: List<MoneyNotePayment> = emptyList(),
) {
    init {
        require(personName.isNotBlank()) { "Person name is required" }
        require(principalPaise > 0L) { "Principal must be greater than zero" }
        require(interestRateBasisPoints in 0..100_000) { "Annual interest rate must be between 0% and 1000%" }
        require(payments.all { it.amountPaise > 0L }) { "Payment amounts must be positive" }
        require(payments.all { !it.date.isBefore(startDate) }) { "Payment date cannot be before the loan start date" }
    }

    fun balance(asOf: LocalDate = LocalDate.now()): MoneyNoteBalance =
        MoneyNotesInterest.calculate(this, asOf)

    fun status(asOf: LocalDate = LocalDate.now()): MoneyNoteStatus = when {
        balance(asOf).totalPaise == 0L -> MoneyNoteStatus.SETTLED
        payments.isNotEmpty() -> MoneyNoteStatus.PARTIALLY_PAID
        else -> MoneyNoteStatus.PENDING
    }
}
