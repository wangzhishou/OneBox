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
    fun annualRateAccruesFromStartDateAndExcludesAsOfDate() {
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
        assertEquals(10_808L, balance.unpaidInterestPaise)
    }

    @Test
    fun zeroInterestRepaymentsReducePrincipalRegardlessOfAllocation() {
        val payment = MoneyNotePayment(
            amountPaise = 10_000L,
            date = LocalDate.parse("2026-10-10"),
            allocation = MoneyNotePaymentAllocation.INTEREST_ONLY,
        )
        val noInterestNote = note(listOf(payment)).copy(interestRateBasisPoints = 0)
        MoneyNotesInterest.validateLedger(noInterestNote, LocalDate.parse("2026-10-10"))
        val balance = MoneyNotesInterest.calculate(noInterestNote, LocalDate.parse("2026-10-10"))
        assertEquals(8_990_000L, balance.principalPaise)
        assertEquals(0L, balance.unpaidInterestPaise)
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
    fun paymentOnStartDateAppliesBeforeTheFirstAccrualDay() {
        val payment = MoneyNotePayment(
            amountPaise = 1_000_000L,
            date = LocalDate.parse("2026-10-01"),
            allocation = MoneyNotePaymentAllocation.PRINCIPAL_ONLY,
        )
        val balance = MoneyNotesInterest.calculate(note(listOf(payment)), LocalDate.parse("2026-10-02"))
        assertEquals(8_000_000L, balance.principalPaise)
        assertEquals(329L, balance.unpaidInterestPaise)
    }

    @Test
    fun firstAccrualDayIsTheStartDateAndAsOfDateIsExcluded() {
        val startDate = MoneyNotesInterest.calculate(note(), LocalDate.parse("2026-10-01"))
        assertEquals(0L, startDate.unpaidInterestPaise)
        val nextDay = MoneyNotesInterest.calculate(note(), LocalDate.parse("2026-10-02"))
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
        assertEquals(8_985_548L, balance.principalPaise)
        assertEquals(0L, balance.unpaidInterestPaise)
    }
}
