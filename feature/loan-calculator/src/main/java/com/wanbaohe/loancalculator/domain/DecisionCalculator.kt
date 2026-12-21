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
import kotlin.math.ceil
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToLong

/**
 * 决策对比场景
 */
enum class DecisionScenario(
    @StringRes val labelRes: Int,
) {
    /** 提前还贷 vs 留钱理财 */
    PREPAY_VS_INVEST(R.string.decision_scenario_prepay_vs_invest),

    /** 分期先买 vs 攒钱全款 */
    INSTALLMENT_VS_SAVE(R.string.decision_scenario_installment_vs_save),
}

/**
 * 提前还贷策略
 */
enum class PrepayStrategy(
    @StringRes val labelRes: Int,
) {
    /** 月供不变，缩短还款年限 */
    SHORTEN_TERM(R.string.decision_prepay_shorten_term),

    /** 年限不变，减少每月月供 */
    REDUCE_PAYMENT(R.string.decision_prepay_reduce_payment),
}

/**
 * 提前还贷 vs 留钱理财 测算结果（金额精度：分）
 */
@Immutable
data class PrepayVsInvestResult(
    val extraCashFen: Long,
    val effectivePrepayFen: Long,
    val remainingPrincipalFen: Long,
    val remainingMonths: Int,
    val loanRatePct: Double,
    val investRatePct: Double,
    val strategy: PrepayStrategy,
    val originalMonthlyPaymentFen: Long,
    val newMonthlyPaymentFen: Long,
    val monthsSaved: Int,
    val prepayInterestSavedFen: Long,
    val investProfitFen: Long,
    /** 正数表示提前还贷更划算，负数表示留钱理财更划算 */
    val netAdvantageFen: Long,
    /** 理财收益追平提前还贷省息所需的年化收益率（%） */
    val breakevenAnnualRatePct: Double,
)

/**
 * 分期先买 vs 攒钱全款 测算结果（金额精度：分）
 */
@Immutable
data class InstallmentVsSaveResult(
    val itemPriceFen: Long,
    val existingCashFen: Long,
    val financedPrincipalFen: Long,
    val installmentMonths: Int,
    val installmentMethod: RepaymentMethod,
    val installmentMonthlyPaymentFen: Long,
    val installmentInterestFen: Long,
    val installmentTotalCostFen: Long,
    val effectiveAnnualRatePct: Double,
    val monthsToSave: Int,
    val savingsEarnedFen: Long,
    /** 攒钱全款相对分期先买的综合成本优势（分期利息 + 攒钱期间复利收益） */
    val totalWealthAdvantageFen: Long,
    val isSavingsUnreachable: Boolean,
)

/**
 * 跨贷款与储蓄的决策对比引擎（纯函数，无副作用）
 */
object DecisionCalculator {

    /**
     * 测算「提前还贷 vs 留钱理财」
     * 基准模型：等额本息剩余贷款，比较同一剩余期限窗口内「提前还贷省下的利息」与「同笔闲钱按月复利的收益」。
     */
    fun calculatePrepayVsInvest(
        extraCashFen: Long,
        remainingPrincipalFen: Long,
        remainingMonths: Int,
        loanAnnualRatePct: Double,
        investAnnualRatePct: Double,
        strategy: PrepayStrategy,
    ): PrepayVsInvestResult {
        val safeMonths = remainingMonths.coerceAtLeast(1)
        val effectivePrepay = extraCashFen.coerceIn(1L, remainingPrincipalFen)
        val originalLoan = LoanCalculator.calculate(
            principalFen = remainingPrincipalFen,
            termMonths = safeMonths,
            annualRatePct = loanAnnualRatePct,
            method = RepaymentMethod.EQUAL_PAYMENT,
        )

        val newPrincipal = remainingPrincipalFen - effectivePrepay
        val newMonthlyPaymentFen: Long
        val newTotalInterestFen: Long
        val monthsSaved: Int

        if (newPrincipal <= 0L) {
            newMonthlyPaymentFen = 0L
            newTotalInterestFen = 0L
            monthsSaved = safeMonths
        } else if (strategy == PrepayStrategy.REDUCE_PAYMENT) {
            val reducedLoan = LoanCalculator.calculate(
                principalFen = newPrincipal,
                termMonths = safeMonths,
                annualRatePct = loanAnnualRatePct,
                method = RepaymentMethod.EQUAL_PAYMENT,
            )
            newMonthlyPaymentFen = reducedLoan.firstPayment
            newTotalInterestFen = reducedLoan.totalInterest
            monthsSaved = 0
        } else {
            // 缩短年限：维持原月供（至少覆盖首月利息 + 1分），反推新期数
            val r = loanAnnualRatePct / 100.0 / 12.0
            val pmt = originalLoan.firstPayment.toDouble()
            val newMonths = if (r == 0.0) {
                ceil(newPrincipal.toDouble() / pmt).toInt().coerceIn(1, safeMonths)
            } else {
                val ratio = 1.0 - (newPrincipal.toDouble() * r / pmt)
                if (ratio <= 0.0) {
                    safeMonths
                } else {
                    ceil(-ln(ratio) / ln(1.0 + r)).toInt().coerceIn(1, safeMonths)
                }
            }
            val shortenedLoan = LoanCalculator.calculate(
                principalFen = newPrincipal,
                termMonths = newMonths,
                annualRatePct = loanAnnualRatePct,
                method = RepaymentMethod.EQUAL_PAYMENT,
            )
            newMonthlyPaymentFen = shortenedLoan.firstPayment
            newTotalInterestFen = shortenedLoan.totalInterest
            monthsSaved = (safeMonths - newMonths).coerceAtLeast(0)
        }

        val prepayInterestSavedFen = (originalLoan.totalInterest - newTotalInterestFen).coerceAtLeast(0L)

        // 同笔闲钱在相同剩余期限内按月复利的净收益
        val investMonthlyRate = investAnnualRatePct.coerceAtLeast(0.0) / 100.0 / 12.0
        val investFinal = effectivePrepay.toDouble() * (1.0 + investMonthlyRate).pow(safeMonths)
        val investProfitFen = (investFinal - effectivePrepay.toDouble()).roundToLong().coerceAtLeast(0L)

        // 盈亏平衡年化：使 effectivePrepay * (1 + r_m)^safeMonths - effectivePrepay = prepayInterestSavedFen
        val breakevenAnnualRatePct = if (prepayInterestSavedFen <= 0L) {
            0.0
        } else {
            val growthRatio = 1.0 + prepayInterestSavedFen.toDouble() / effectivePrepay.toDouble()
            val monthlyNeeded = growthRatio.pow(1.0 / safeMonths) - 1.0
            (monthlyNeeded * 12.0 * 100.0).coerceAtLeast(0.0)
        }

        return PrepayVsInvestResult(
            extraCashFen = extraCashFen,
            effectivePrepayFen = effectivePrepay,
            remainingPrincipalFen = remainingPrincipalFen,
            remainingMonths = safeMonths,
            loanRatePct = loanAnnualRatePct,
            investRatePct = investAnnualRatePct.coerceAtLeast(0.0),
            strategy = strategy,
            originalMonthlyPaymentFen = originalLoan.firstPayment,
            newMonthlyPaymentFen = newMonthlyPaymentFen,
            monthsSaved = monthsSaved,
            prepayInterestSavedFen = prepayInterestSavedFen,
            investProfitFen = investProfitFen,
            netAdvantageFen = prepayInterestSavedFen - investProfitFen,
            breakevenAnnualRatePct = breakevenAnnualRatePct,
        )
    }

    /**
     * 测算「分期先买 vs 攒钱全款」
     */
    fun calculateInstallmentVsSave(
        itemPriceFen: Long,
        existingCashFen: Long,
        installmentMonths: Int,
        installmentAnnualRatePct: Double,
        installmentMethod: RepaymentMethod,
        monthlyBudgetFen: Long,
        savingsAnnualRatePct: Double,
    ): InstallmentVsSaveResult {
        val safeExisting = existingCashFen.coerceAtLeast(0L)
        val financedPrincipal = (itemPriceFen - safeExisting).coerceAtLeast(0L)

        val loanResult = if (financedPrincipal > 0L) {
            LoanCalculator.calculate(
                principalFen = financedPrincipal,
                termMonths = installmentMonths.coerceAtLeast(1),
                annualRatePct = installmentAnnualRatePct.coerceAtLeast(0.0),
                method = installmentMethod,
            )
        } else {
            null
        }

        val savingsResult = SavingsCalculator.calculateTimeToGoal(
            targetAmountFen = itemPriceFen,
            initialDepositFen = safeExisting,
            monthlyDepositFen = monthlyBudgetFen.coerceAtLeast(0L),
            annualReturnPct = savingsAnnualRatePct.coerceAtLeast(0.0),
            timing = DepositTiming.END_OF_MONTH,
        )

        val installmentInterest = loanResult?.totalInterest ?: 0L
        val savingsEarned = if (savingsResult.isUnreachable) 0L else savingsResult.totalInterestFen

        return InstallmentVsSaveResult(
            itemPriceFen = itemPriceFen,
            existingCashFen = safeExisting,
            financedPrincipalFen = financedPrincipal,
            installmentMonths = installmentMonths.coerceAtLeast(1),
            installmentMethod = installmentMethod,
            installmentMonthlyPaymentFen = loanResult?.firstPayment ?: 0L,
            installmentInterestFen = installmentInterest,
            installmentTotalCostFen = itemPriceFen + installmentInterest,
            effectiveAnnualRatePct = loanResult?.effectiveAnnualRatePct ?: 0.0,
            monthsToSave = savingsResult.months,
            savingsEarnedFen = savingsEarned,
            totalWealthAdvantageFen = installmentInterest + savingsEarned,
            isSavingsUnreachable = savingsResult.isUnreachable,
        )
    }
}
