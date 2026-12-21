package com.wanbaohe.moneynotes.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDate

class MoneyNotesInterestTest {
    private fun note(
        payments: List<MoneyNotePayment> = emptyList(),
        principalRupees: Long = 90_000L,
    ) = MoneyNote(
        direction = MoneyNoteDirection.I_NEED_TO_PAY,
        personName = "Test lender",
        principalPaise = principalRupees * 100L,
        startDate = LocalDate.parse("2026-10-01"),
        interestRateBasisPoints = 150,
        payments = payments,
    )

    @Test
    fun annualRateAccruesOnStartDateAndExcludesAsOfDate() {
        val balance = MoneyNotesInterest.calculate(note(), LocalDate.parse("2026-11-01"))
        assertEquals(9_000_000L, balance.principalPaise)
        assertEquals(11_096L, balance.unpaidInterestPaise)
    }

    @Test
    fun interestOnlyPaymentDoesNotReducePrincipal() {
        val payment = MoneyNotePayment(
            amountPaise = 11_096L,
            date = LocalDate.parse("2026-11-01"),
            allocation = MoneyNotePaymentAllocation.INTEREST_ONLY,
        )
        val balance = MoneyNotesInterest.calculate(note(listOf(payment)), LocalDate.parse("2026-11-01"))
        assertEquals(9_000_000L, balance.principalPaise)
        assertEquals(0L, balance.unpaidInterestPaise)
    }

    @Test
    fun principalOnlyPaymentReducesFutureInterestBase() {
        val payment = MoneyNotePayment(
            amountPaise = 1_000_000L,
            date = LocalDate.parse("2026-10-16"),
            allocation = MoneyNotePaymentAllocation.PRINCIPAL_ONLY,
        )
        val balance = MoneyNotesInterest.calculate(note(listOf(payment)), LocalDate.parse("2026-11-01"))
        assertEquals(8_000_000L, balance.principalPaise)
        assertEquals(10_110L, balance.unpaidInterestPaise)
    }

    @Test
    fun backdatedPaymentCannotMakeLaterRecordedPaymentExceedBalance() {
        val laterPayment = MoneyNotePayment(
            amountPaise = 8_000_000L,
            date = LocalDate.parse("2026-10-25"),
            allocation = MoneyNotePaymentAllocation.PRINCIPAL_ONLY,
        )
        val existing = note(payments = listOf(laterPayment))
        val backdated = MoneyNotePayment(
            amountPaise = 8_500_000L,
            date = LocalDate.parse("2026-10-16"),
            allocation = MoneyNotePaymentAllocation.PRINCIPAL_ONLY,
        )
        assertThrows(IllegalArgumentException::class.java) {
            MoneyNotesInterest.validatePayment(existing, backdated, LocalDate.parse("2026-11-01"))
        }
    }

    
    @Test
    fun paymentOnStartDateIsAppliedWithoutAccruingInterest() {
        val payment = MoneyNotePayment(
            amountPaise = 1_000_000L,
            date = LocalDate.parse("2026-10-01"),
            allocation = MoneyNotePaymentAllocation.PRINCIPAL_ONLY,
        )
        val balance = MoneyNotesInterest.calculate(note(listOf(payment)), LocalDate.parse("2026-10-01"))
        assertEquals(8_000_000L, balance.principalPaise)
        assertEquals(0L, balance.unpaidInterestPaise)
    }

    @Test
    fun firstAccrualDayIsTheDayAfterStartDate() {
        val balance = MoneyNotesInterest.calculate(note(), LocalDate.parse("2026-10-02"))
        assertEquals(0L, balance.unpaidInterestPaise)
        val nextDay = MoneyNotesInterest.calculate(note(), LocalDate.parse("2026-10-03"))
        assertEquals(370L, nextDay.unpaidInterestPaise)
    }

    @Test
    fun combinedPaymentAllocatesInterestBeforePrincipal() {
        val payment = MoneyNotePayment(
            amountPaise = 20_000L,
            date = LocalDate.parse("2026-10-16"),
            allocation = MoneyNotePaymentAllocation.BOTH,
        )
        val balance = MoneyNotesInterest.calculate(note(listOf(payment)), LocalDate.parse("2026-10-16"))
        assertEquals(8_985_178L, balance.principalPaise)
        assertEquals(0L, balance.unpaidInterestPaise)
    }
}
