package com.wanbaohe.loantracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LoanTrackerTest {
    private fun sampleLoan() = LoanTrackerLoan(
        lender = "Example Bank",
        outstandingPrincipalPaise = 10_000_000L,
        monthlyEmiPaise = 1_000_000L,
        nextDueDate = LocalDate.parse("2027-01-05"),
        annualInterestRateBasisPoints = 1_200,
        originalPrincipalPaise = 10_000_000L,
        totalPayments = 12,
        startDate = LocalDate.parse("2026-12-05"),
    )

    @Test
    fun reducingBalanceScheduleUsesMonthlyInterestAndReducesPrincipal() {
        val schedule = sampleLoan().schedule()
        assertEquals(11, schedule.size)
        assertEquals(100_000L, schedule.first().interestPaise)
        assertEquals(900_000L, schedule.first().principalPaise)
        assertEquals(9_100_000L, schedule.first().closingPrincipalPaise)
        assertEquals(LocalDate.parse("2027-01-05"), schedule.first().dueDate)
    }

    @Test
    fun emiThatDoesNotExceedMonthlyInterestDoesNotInventAmortization() {
        val loan = sampleLoan().copy(monthlyEmiPaise = 100_000L)
        assertTrue(loan.schedule().isEmpty())
        assertTrue(loan.monthlyInterestPaise >= loan.monthlyEmiPaise)
    }

    @Test
    fun recordingEmiReducesPrincipalAndMovesNextDueDate() {
        val loan = sampleLoan()
        val first = loan.schedule().first()
        val updated = LoanTrackerMath.recordPayment(
            loan = loan,
            installment = first,
            amountPaise = first.amountPaise,
            date = first.dueDate,
            note = "Paid from bank account",
        )
        assertEquals(9_100_000L, updated.outstandingPrincipalPaise)
        assertEquals(1, updated.paymentsMade)
        assertEquals(LocalDate.parse("2027-02-05"), updated.nextDueDate)
        assertEquals(1, updated.payments.size)
        assertEquals(900_000L, updated.payments.single().principalReductionPaise)
        assertEquals(100_000L, updated.payments.single().interestPortionPaise)
        assertEquals(LoanInstallmentStatus.PAID, updated.schedule().first().status)
        assertEquals(2, updated.schedule().first { it.status != LoanInstallmentStatus.PAID }.installmentNumber)
    }

    @Test
    fun partialEmiPaymentDoesNotAdvanceDueDateOrCountInstallmentAsPaid() {
        val loan = sampleLoan()
        val first = loan.schedule().first()
        val updated = LoanTrackerMath.recordPayment(
            loan = loan,
            installment = first,
            amountPaise = 50_000L,
            date = first.dueDate,
            note = "Partial payment",
        )
        assertEquals(0, updated.paymentsMade)
        assertEquals(loan.nextDueDate, updated.nextDueDate)
        assertEquals(LoanInstallmentStatus.PARTIALLY_PAID, updated.schedule().first().status)
        assertEquals(950_000L, updated.schedule().first().remainingAmountPaise)
        assertEquals(loan.outstandingPrincipalPaise, updated.outstandingPrincipalPaise)
    }

    @Test
    fun pendingTotalExcludesPaidInstallments() {
        val rows = sampleLoan().schedule()
        val changed = rows.mapIndexed { index, row ->
            if (index == 0) row.copy(status = LoanInstallmentStatus.PAID) else row
        }
        assertEquals(changed.drop(1).sumOf { it.effectiveAmountPaise }, LoanTrackerMath.calculatePendingTotal(changed))
    }

    @Test
    fun lenderDocumentSchedulePreservesExactRowsAndDates() {
        val exactRows = listOf(
            LoanTrackerInstallment(
                installmentNumber = 1,
                dueDate = LocalDate.parse("2027-01-05"),
                amountPaise = 1_234_567L,
                principalPaise = 1_100_000L,
                interestPaise = 134_567L,
                openingPrincipalPaise = 10_000_000L,
                closingPrincipalPaise = 8_900_000L,
                source = LoanScheduleSource.LENDER_DOCUMENT,
                annualRateBasisPoints = 950,
            ),
            LoanTrackerInstallment(
                installmentNumber = 2,
                dueDate = LocalDate.parse("2027-02-05"),
                amountPaise = 1_234_567L,
                principalPaise = 1_110_000L,
                interestPaise = 124_567L,
                openingPrincipalPaise = 8_900_000L,
                closingPrincipalPaise = 7_790_000L,
                source = LoanScheduleSource.LENDER_DOCUMENT,
                annualRateBasisPoints = 900,
            ),
        )
        val loan = sampleLoan().copy(installments = exactRows)
        assertEquals(exactRows, loan.schedule())
        assertEquals(950, loan.schedule().first().annualRateBasisPoints)
        assertEquals(LocalDate.parse("2027-02-05"), loan.schedule().last().dueDate)
    }

    @Test
    fun nonContiguousPaidRowDoesNotSkipEarlierUnpaidInstallment() {
        val rows = sampleLoan().schedule().map { row ->
            if (row.installmentNumber == 2) row.copy(
                status = LoanInstallmentStatus.PAID,
                statusManuallySet = true,
                paidAmountPaise = row.amountPaise,
            ) else row
        }
        val schedule = sampleLoan().copy(installments = rows).schedule()
        assertEquals(LoanInstallmentStatus.UPCOMING, schedule.first { it.installmentNumber == 1 }.status)
        assertEquals(LoanInstallmentStatus.PAID, schedule.first { it.installmentNumber == 2 }.status)
        assertEquals(1, schedule.first { it.status != LoanInstallmentStatus.PAID }.installmentNumber)
        assertTrue(schedule.any { it.installmentNumber == 3 })
        assertEquals(schedule.size, schedule.map { it.installmentNumber }.distinct().size)
        assertEquals(schedule.sumOf { it.remainingAmountPaise }, LoanTrackerMath.calculatePendingTotal(schedule))
    }


    @Test
    fun payingLaterInstallmentDoesNotSkipEarlierUnpaidInstallment() {
        val loan = sampleLoan()
        val second = loan.schedule().first { it.installmentNumber == 2 }
        val updated = LoanTrackerMath.recordPayment(
            loan = loan,
            installment = second,
            amountPaise = second.amountPaise,
            date = second.dueDate,
            note = "Out-of-order payment",
        )
        assertEquals(0, updated.paymentsMade)
        assertEquals(loan.nextDueDate, updated.nextDueDate)
        val schedule = updated.schedule()
        assertEquals(1, schedule.first { it.status != LoanInstallmentStatus.PAID }.installmentNumber)
        assertEquals(LoanInstallmentStatus.PAID, schedule.first { it.installmentNumber == 2 }.status)
        assertEquals(schedule.size, schedule.map { it.installmentNumber }.distinct().size)
    }

    @Test
    fun progressIsClampedAndReflectsPrincipalReduction() {
        val loan = sampleLoan().copy(outstandingPrincipalPaise = 2_500_000L)
        assertEquals(0.75f, loan.progress)
        assertFalse(loan.progress < 0f)
    }
}
