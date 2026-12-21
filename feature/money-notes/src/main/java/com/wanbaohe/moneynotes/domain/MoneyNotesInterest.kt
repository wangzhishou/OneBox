package com.wanbaohe.moneynotes.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

/**
 * MoneyLog-compatible daily simple interest.
 *
 * Rates are annual basis points (150 = 1.50%). The start date and as-of date
 * are excluded. Payments are applied chronologically; BOTH allocates interest
 * before principal. All externally visible money values are integer paise.
 */
object MoneyNotesInterest {
    private val denominator = BigDecimal.valueOf(10_000L * 365L)

    fun calculate(note: MoneyNote, asOf: LocalDate = LocalDate.now()): MoneyNoteBalance {
        if (!asOf.isAfter(note.startDate)) {
            return MoneyNoteBalance(note.principalPaise, 0L)
        }

        var principal = note.principalPaise
        var accruedInterest = BigDecimal.ZERO
        var cursor = note.startDate

        fun accrueUntil(exclusiveEnd: LocalDate) {
            while (cursor.isBefore(exclusiveEnd)) {
                val daily = BigDecimal.valueOf(principal)
                    .multiply(BigDecimal.valueOf(note.interestRateBasisPoints.toLong()))
                    .divide(denominator, 16, RoundingMode.HALF_UP)
                accruedInterest = accruedInterest.add(daily)
                cursor = cursor.plusDays(1)
            }
        }

        note.payments
            .asSequence()
            .filter { !it.date.isAfter(asOf) }
            .sortedBy { it.date }
            .forEach { payment ->
                if (payment.date.isBefore(cursor)) return@forEach
                accrueUntil(payment.date)
                var remaining = payment.amountPaise
                when (payment.allocation) {
                    MoneyNotePaymentAllocation.INTEREST_ONLY -> {
                        val due = accruedInterest.setScale(0, RoundingMode.HALF_UP).longValueExact()
                        val applied = minOf(remaining, due)
                        accruedInterest = accruedInterest.subtract(BigDecimal.valueOf(applied)).max(BigDecimal.ZERO)
                    }
                    MoneyNotePaymentAllocation.PRINCIPAL_ONLY -> {
                        val applied = minOf(remaining, principal)
                        principal -= applied
                    }
                    MoneyNotePaymentAllocation.BOTH -> {
                        val due = accruedInterest.setScale(0, RoundingMode.HALF_UP).longValueExact()
                        val interestApplied = minOf(remaining, due)
                        accruedInterest = accruedInterest.subtract(BigDecimal.valueOf(interestApplied)).max(BigDecimal.ZERO)
                        remaining -= interestApplied
                        val principalApplied = minOf(remaining, principal)
                        principal -= principalApplied
                    }
                }
            }

        accrueUntil(asOf)
        return MoneyNoteBalance(
            principalPaise = principal.coerceAtLeast(0L),
            unpaidInterestPaise = accruedInterest.setScale(0, RoundingMode.HALF_UP)
                .longValueExact().coerceAtLeast(0L),
        )
    }

    fun validatePayment(
        note: MoneyNote,
        payment: MoneyNotePayment,
        asOf: LocalDate = LocalDate.now(),
    ) {
        require(payment.amountPaise > 0L) { "Payment amount must be greater than zero" }
        require(!payment.date.isAfter(asOf)) { "Payment date cannot be in the future" }
        require(!payment.date.isBefore(note.startDate)) { "Payment date cannot be before the loan start date" }

        // Validate the complete chronological ledger, not only the new payment.
        // This prevents a newly entered backdated payment from making a later
        // already-recorded repayment exceed the balance that existed that day.
        val ordered = (note.payments + payment)
            .sortedWith(compareBy<MoneyNotePayment> { it.date }.thenBy { it.id })
        var prefix = note.copy(payments = emptyList())
        ordered.forEach { entry ->
            require(!entry.date.isAfter(asOf)) { "Payment date cannot be in the future" }
            val before = prefix.balance(entry.date)
            when (entry.allocation) {
                MoneyNotePaymentAllocation.INTEREST_ONLY ->
                    require(entry.amountPaise <= before.unpaidInterestPaise) { "Payment exceeds accrued interest" }
                MoneyNotePaymentAllocation.PRINCIPAL_ONLY ->
                    require(entry.amountPaise <= before.principalPaise) { "Payment exceeds remaining principal" }
                MoneyNotePaymentAllocation.BOTH ->
                    require(entry.amountPaise <= before.totalPaise) { "Payment exceeds the total outstanding amount" }
            }
            prefix = prefix.copy(payments = prefix.payments + entry)
        }
    }
}
