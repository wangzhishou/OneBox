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
        if (asOf.isBefore(note.startDate)) {
            return MoneyNoteBalance(note.principalPaise, 0L)
        }
        if (note.interestRateBasisPoints <= 0) {
            val paid = note.payments
                .filter { !it.date.isBefore(note.startDate) && !it.date.isAfter(asOf) }
                .sumOf { it.amountPaise }
                .coerceAtMost(note.principalPaise)
            return MoneyNoteBalance((note.principalPaise - paid).coerceAtLeast(0L), 0L)
        }
        if (!asOf.isAfter(note.startDate)) {
            return MoneyNoteBalance(note.principalPaise, 0L)
        }

        var principal = note.principalPaise
        var accruedInterest = BigDecimal.ZERO
        // The start date and as-of date are excluded: accrual begins on the day
        // after startDate and stops before asOf. Payments on startDate still apply.
        var cursor = note.startDate.plusDays(1)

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
                if (!payment.date.isBefore(cursor)) {
                    accrueUntil(payment.date)
                }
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
        validateLedger(note.copy(payments = note.payments + payment), asOf)
    }

    fun validateLedger(
        note: MoneyNote,
        asOf: LocalDate = LocalDate.now(),
    ) {
        val ordered = note.payments.sortedBy { it.date }
        var prefix = note.copy(payments = emptyList())
        ordered.forEach { entry ->
            require(entry.amountPaise > 0L) { "Payment amount must be greater than zero" }
            require(!entry.date.isAfter(asOf)) { "Payment date cannot be in the future" }
            require(!entry.date.isBefore(note.startDate)) { "Payment date cannot be before the loan start date" }
            val before = prefix.balance(entry.date)
            if (note.interestRateBasisPoints <= 0) {
                require(entry.amountPaise <= before.principalPaise) { "Payment exceeds remaining principal" }
            } else {
                when (entry.allocation) {
                    MoneyNotePaymentAllocation.INTEREST_ONLY ->
                        require(entry.amountPaise <= before.unpaidInterestPaise) { "Payment exceeds accrued interest" }
                    MoneyNotePaymentAllocation.PRINCIPAL_ONLY ->
                        require(entry.amountPaise <= before.principalPaise) { "Payment exceeds remaining principal" }
                    MoneyNotePaymentAllocation.BOTH ->
                        require(entry.amountPaise <= before.totalPaise) { "Payment exceeds the total outstanding amount" }
                }
            }
            prefix = prefix.copy(payments = prefix.payments + entry)
        }
    }
}
