package com.wanbaohe.moneynotes.domain

import org.junit.Assert.assertEquals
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
    fun annualRateAccruesDailyAndExcludesStartAndAsOfDates() {
        val balance = MoneyNotesInterest.calculate(note(), LocalDate.parse("2026-11-01"))
        assertEquals(9_000_000L, balance.principalPaise)
        assertEquals(11_466L, balance.unpaidInterestPaise)
    }

    @Test
    fun interestOnlyPaymentDoesNotReducePrincipal() {
        val payment = MoneyNotePayment(
            amountPaise = 11_466L,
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
        assert(balance.unpaidInterestPaise in 10_700L..10_900L)
    }

    @Test
    fun combinedPaymentAllocatesInterestBeforePrincipal() {
        val payment = MoneyNotePayment(
            amountPaise = 20_000L,
            date = LocalDate.parse("2026-10-16"),
            allocation = MoneyNotePaymentAllocation.BOTH,
        )
        val balance = MoneyNotesInterest.calculate(note(listOf(payment)), LocalDate.parse("2026-10-16"))
        assertEquals(8_998_000L, balance.principalPaise)
        assertEquals(0L, balance.unpaidInterestPaise)
    }
}
