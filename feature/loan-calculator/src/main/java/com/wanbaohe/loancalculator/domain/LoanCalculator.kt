/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.wanbaohe.loancalculator.domain

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.wanbaohe.loancalculator.R
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToLong

/**
 * 贷款还款方式枚举
 *
 * @param labelRes      完整名称，用于摘要卡、对比卡等有充裕宽度的场景
 * @param shortLabelRes 分段选择条等窄槽位专用短名（4 个按钮等宽，每格只装得下十余个字符）
 */
enum class RepaymentMethod(
    @StringRes val labelRes: Int,
    @StringRes val descriptionRes: Int,
    @StringRes val shortLabelRes: Int,
) {
    /** 等额本息：每月还款额相同，本金逐月递增，利息逐月递减 */
    EQUAL_PAYMENT(
        R.string.loan_method_equal_payment,
        R.string.loan_method_equal_payment_desc,
        R.string.loan_method_equal_payment_short,
    ),

    /** 等额本金：每月还固定本金，利息逐月递减，月供逐月递减 */
    EQUAL_PRINCIPAL(
        R.string.loan_method_equal_principal,
        R.string.loan_method_equal_principal_desc,
        R.string.loan_method_equal_principal_short,
    ),

    /** 等本等息：每月还固定本金 + 固定利息（常见于消费分期，真实年化显著高于名义利率） */
    EQUAL_INSTALLMENT(
        R.string.loan_method_equal_installment,
        R.string.loan_method_equal_installment_desc,
        R.string.loan_method_equal_installment_short,
    ),

    /** 先息后本：每月只还利息，到期一次性还清全部本金 */
    INTEREST_FIRST(
        R.string.loan_method_interest_first,
        R.string.loan_method_interest_first_desc,
        R.string.loan_method_interest_first_short,
    ),
}

/**
 * 单期还款数据（金额精度：分）
 */
@Immutable
data class InstallmentItem(
    val month: Int,
    val payment: Long,
    val principal: Long,
    val interest: Long,
    val remaining: Long,
)

/**
 * 贷款计算结果（金额精度：分）
 */
@Immutable
data class LoanResult(
    val method: RepaymentMethod,
    val termMonths: Int,
    val nominalAnnualRatePct: Double,
    val effectiveAnnualRatePct: Double,
    val totalLoan: Long,
    val totalRepayment: Long,
    val totalInterest: Long,
    val firstPayment: Long,
    val lastPayment: Long,
    val monthlyDecrease: Long,
    val schedule: List<InstallmentItem>,
)

/**
 * 等额本息 vs 等额本金 速比结果
 */
@Immutable
data class LoanMethodComparison(
    val equalPaymentFirstMonth: Long,
    val equalPaymentTotalInterest: Long,
    val equalPrincipalFirstMonth: Long,
    val equalPrincipalTotalInterest: Long,
    val interestSavedByPrincipal: Long,
)

/**
 * 贷款核心计算器（纯函数，无副作用，全部分单位精度）
 */
object LoanCalculator {

    fun calculate(
        principalFen: Long,
        termMonths: Int,
        annualRatePct: Double,
        method: RepaymentMethod,
    ): LoanResult {
        require(principalFen > 0L && termMonths > 0 && annualRatePct >= 0.0)
        return when (method) {
            RepaymentMethod.EQUAL_INSTALLMENT -> calcEqualInstallment(principalFen, termMonths, annualRatePct)
            RepaymentMethod.EQUAL_PAYMENT -> calcEqualPayment(principalFen, termMonths, annualRatePct)
            RepaymentMethod.EQUAL_PRINCIPAL -> calcEqualPrincipal(principalFen, termMonths, annualRatePct)
            RepaymentMethod.INTEREST_FIRST -> calcInterestFirst(principalFen, termMonths, annualRatePct)
        }
    }

    /**
     * 快速对比等额本息与等额本金
     */
    fun comparePaymentVsPrincipal(
        principalFen: Long,
        termMonths: Int,
        annualRatePct: Double,
    ): LoanMethodComparison {
        val equalPayment = calcEqualPayment(principalFen, termMonths, annualRatePct)
        val equalPrincipal = calcEqualPrincipal(principalFen, termMonths, annualRatePct)
        return LoanMethodComparison(
            equalPaymentFirstMonth = equalPayment.firstPayment,
            equalPaymentTotalInterest = equalPayment.totalInterest,
            equalPrincipalFirstMonth = equalPrincipal.firstPayment,
            equalPrincipalTotalInterest = equalPrincipal.totalInterest,
            interestSavedByPrincipal = (equalPayment.totalInterest - equalPrincipal.totalInterest).coerceAtLeast(0L),
        )
    }

    /**
     * 通过牛顿迭代 + 二分兜底计算固定每期还款的真实年化利率（IRR × 12，百分比）。
     * 用于揭示「等本等息」分期的实际资金成本。
     */
    fun calcEffectiveAnnualRatePct(
        principal: Double,
        monthlyPayment: Double,
        termMonths: Int,
    ): Double {
        if (principal <= 0.0 || termMonths <= 0) return 0.0
        if (monthlyPayment * termMonths <= principal) return 0.0
        if (termMonths == 1) {
            return ((monthlyPayment - principal) / principal) * 12.0 * 100.0
        }

        var low = 0.0
        var high = 5.0 // 月利率上限 500%
        repeat(80) {
            val mid = (low + high) / 2.0
            val pv = presentValueOfAnnuity(monthlyPayment, mid, termMonths)
            if (pv > principal) {
                low = mid
            } else {
                high = mid
            }
            if (abs(high - low) < 1e-10) return@repeat
        }
        return ((low + high) / 2.0) * 12.0 * 100.0
    }

    private fun presentValueOfAnnuity(payment: Double, monthlyRate: Double, months: Int): Double {
        if (monthlyRate <= 0.0) return payment * months
        return payment * (1.0 - (1.0 + monthlyRate).pow(-months)) / monthlyRate
    }

    private fun calcEqualInstallment(
        principalFen: Long,
        termMonths: Int,
        annualRatePct: Double,
    ): LoanResult {
        val monthlyRate = annualRatePct / 100.0 / 12.0
        val basePrincipal = (principalFen.toDouble() / termMonths).roundToLong()
        val monthlyInterest = (principalFen.toDouble() * monthlyRate).roundToLong()

        var remaining = principalFen
        val schedule = ArrayList<InstallmentItem>(termMonths)
        for (month in 1..termMonths) {
            val actualPrincipal = if (month == termMonths) remaining else basePrincipal
            val payment = actualPrincipal + monthlyInterest
            remaining = (remaining - actualPrincipal).coerceAtLeast(0L)
            schedule.add(
                InstallmentItem(
                    month = month,
                    payment = payment,
                    principal = actualPrincipal,
                    interest = monthlyInterest,
                    remaining = remaining,
                )
            )
        }

        val totalRepayment = schedule.sumOf { it.payment }
        val avgPayment = totalRepayment.toDouble() / termMonths
        val effectiveApr = calcEffectiveAnnualRatePct(
            principal = principalFen.toDouble(),
            monthlyPayment = avgPayment,
            termMonths = termMonths,
        )
        return LoanResult(
            method = RepaymentMethod.EQUAL_INSTALLMENT,
            termMonths = termMonths,
            nominalAnnualRatePct = annualRatePct,
            effectiveAnnualRatePct = effectiveApr,
            totalLoan = principalFen,
            totalRepayment = totalRepayment,
            totalInterest = (totalRepayment - principalFen).coerceAtLeast(0L),
            firstPayment = schedule.first().payment,
            lastPayment = schedule.last().payment,
            monthlyDecrease = 0L,
            schedule = schedule,
        )
    }

    private fun calcEqualPayment(
        principalFen: Long,
        termMonths: Int,
        annualRatePct: Double,
    ): LoanResult {
        val r = annualRatePct / 100.0 / 12.0
        val p = principalFen.toDouble()
        val monthlyPayment = if (r == 0.0) {
            p / termMonths
        } else {
            val factor = (1.0 + r).pow(termMonths)
            p * r * factor / (factor - 1.0)
        }

        var remaining = principalFen
        val schedule = ArrayList<InstallmentItem>(termMonths)
        for (month in 1..termMonths) {
            val interestFen = (remaining.toDouble() * r).roundToLong()
            val principalFenItem = if (month == termMonths) {
                remaining
            } else {
                (monthlyPayment - interestFen.toDouble()).roundToLong().coerceIn(0L, remaining)
            }
            val actualPayment = principalFenItem + interestFen
            remaining = (remaining - principalFenItem).coerceAtLeast(0L)
            schedule.add(
                InstallmentItem(
                    month = month,
                    payment = actualPayment,
                    principal = principalFenItem,
                    interest = interestFen,
                    remaining = remaining,
                )
            )
        }

        val totalRepayment = schedule.sumOf { it.payment }
        return LoanResult(
            method = RepaymentMethod.EQUAL_PAYMENT,
            termMonths = termMonths,
            nominalAnnualRatePct = annualRatePct,
            effectiveAnnualRatePct = annualRatePct,
            totalLoan = principalFen,
            totalRepayment = totalRepayment,
            totalInterest = (totalRepayment - principalFen).coerceAtLeast(0L),
            firstPayment = schedule.first().payment,
            lastPayment = schedule.last().payment,
            monthlyDecrease = 0L,
            schedule = schedule,
        )
    }

    private fun calcEqualPrincipal(
        principalFen: Long,
        termMonths: Int,
        annualRatePct: Double,
    ): LoanResult {
        val monthlyRate = annualRatePct / 100.0 / 12.0
        val basePrincipal = (principalFen.toDouble() / termMonths).roundToLong()

        var remaining = principalFen
        val schedule = ArrayList<InstallmentItem>(termMonths)
        for (month in 1..termMonths) {
            val interestFen = (remaining.toDouble() * monthlyRate).roundToLong()
            val actualPrincipal = if (month == termMonths) remaining else basePrincipal
            val payment = actualPrincipal + interestFen
            remaining = (remaining - actualPrincipal).coerceAtLeast(0L)
            schedule.add(
                InstallmentItem(
                    month = month,
                    payment = payment,
                    principal = actualPrincipal,
                    interest = interestFen,
                    remaining = remaining,
                )
            )
        }

        val totalRepayment = schedule.sumOf { it.payment }
        val monthlyDecrease = if (schedule.size >= 2) {
            (schedule[0].payment - schedule[1].payment).coerceAtLeast(0L)
        } else {
            0L
        }
        return LoanResult(
            method = RepaymentMethod.EQUAL_PRINCIPAL,
            termMonths = termMonths,
            nominalAnnualRatePct = annualRatePct,
            effectiveAnnualRatePct = annualRatePct,
            totalLoan = principalFen,
            totalRepayment = totalRepayment,
            totalInterest = (totalRepayment - principalFen).coerceAtLeast(0L),
            firstPayment = schedule.first().payment,
            lastPayment = schedule.last().payment,
            monthlyDecrease = monthlyDecrease,
            schedule = schedule,
        )
    }

    private fun calcInterestFirst(
        principalFen: Long,
        termMonths: Int,
        annualRatePct: Double,
    ): LoanResult {
        val monthlyRate = annualRatePct / 100.0 / 12.0
        val monthlyInterest = (principalFen.toDouble() * monthlyRate).roundToLong()

        val schedule = (1..termMonths).map { month ->
            val isLastMonth = month == termMonths
            val principal = if (isLastMonth) principalFen else 0L
            InstallmentItem(
                month = month,
                payment = principal + monthlyInterest,
                principal = principal,
                interest = monthlyInterest,
                remaining = if (isLastMonth) 0L else principalFen,
            )
        }

        val totalRepayment = schedule.sumOf { it.payment }
        return LoanResult(
            method = RepaymentMethod.INTEREST_FIRST,
            termMonths = termMonths,
            nominalAnnualRatePct = annualRatePct,
            effectiveAnnualRatePct = annualRatePct,
            totalLoan = principalFen,
            totalRepayment = totalRepayment,
            totalInterest = (totalRepayment - principalFen).coerceAtLeast(0L),
            firstPayment = schedule.first().payment,
            lastPayment = schedule.last().payment,
            monthlyDecrease = 0L,
            schedule = schedule,
        )
    }
}
