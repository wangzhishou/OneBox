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

package com.wanbaohe.loancalculator.viewmodel

import androidx.annotation.StringRes
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.shifenmiao.model.money.AppCurrency
import com.shifenmiao.model.money.MoneyFormat
import com.wanbaohe.loancalculator.R
import com.wanbaohe.loancalculator.domain.DecisionCalculator
import com.wanbaohe.loancalculator.domain.DecisionScenario
import com.wanbaohe.loancalculator.domain.DepositTiming
import com.wanbaohe.loancalculator.domain.InstallmentVsSaveResult
import com.wanbaohe.loancalculator.domain.LoanCalculator
import com.wanbaohe.loancalculator.domain.LoanMethodComparison
import com.wanbaohe.loancalculator.domain.LoanResult
import com.wanbaohe.loancalculator.domain.PrepayStrategy
import com.wanbaohe.loancalculator.domain.PrepayVsInvestResult
import com.wanbaohe.loancalculator.domain.RepaymentMethod
import com.wanbaohe.loancalculator.domain.SavingsCalculator
import com.wanbaohe.loancalculator.domain.SavingsGoalMode
import com.wanbaohe.loancalculator.domain.SavingsResult
import java.util.Locale
import kotlin.math.roundToLong

/**
 * 财务计算器一级 Tab
 */
enum class FinanceTab(
    @StringRes val labelRes: Int,
) {
    LOAN(R.string.finance_tab_loan),
    SAVINGS(R.string.finance_tab_savings),
    DECISION(R.string.finance_tab_decision),
}

/** 将主货币单位字符串转为分（Long），无效时返回 0L */
fun CharSequence.toFenOrZero(): Long {
    val d = toString().trim().toDoubleOrNull() ?: return 0L
    if (!d.isFinite() || d <= 0.0) return 0L
    return (d * 100.0).roundToLong()
}

/** 将分（Long）格式化为当前币种的展示字符串 */
fun Long.fenToMoneyString(currency: AppCurrency, locale: Locale = Locale.getDefault()): String =
    MoneyFormat.amount(this, currency, locale)

/**
 * 财务计算器统一 ViewModel（贷款 + 储蓄 + 决策对比）。
 * 全部输入采用 Compose 1.14 TextFieldState，并通过 derivedStateOf 实时推导结果。
 */
class FinanceCalculatorViewModel : ViewModel() {

    var activeTab by mutableStateOf(FinanceTab.LOAN)

    // ── 贷款 Tab 状态 ──────────────────────────────────────────────────────────

    val loanAmountState = TextFieldState()
    val loanTermMonthsState = TextFieldState(initialText = "120")
    val loanRateState = TextFieldState()
    var loanIsAnnualRate by mutableStateOf(true)
    var loanMethod by mutableStateOf(RepaymentMethod.EQUAL_PAYMENT)

    val loanAnnualRatePct: Double? by derivedStateOf {
        val raw = loanRateState.text.toString().trim().toDoubleOrNull() ?: return@derivedStateOf null
        if (!raw.isFinite() || raw < 0.0) return@derivedStateOf null
        if (loanIsAnnualRate) raw else raw * 12.0
    }

    val loanResult: LoanResult? by derivedStateOf {
        val principal = loanAmountState.text.toFenOrZero()
        val months = loanTermMonthsState.text.toString().trim().toIntOrNull() ?: 0
        val rate = loanAnnualRatePct ?: return@derivedStateOf null
        if (principal <= 0L || months <= 0 || months > 1200) return@derivedStateOf null
        LoanCalculator.calculate(
            principalFen = principal,
            termMonths = months,
            annualRatePct = rate,
            method = loanMethod,
        )
    }

    val loanMethodComparison: LoanMethodComparison? by derivedStateOf {
        val res = loanResult ?: return@derivedStateOf null
        if (res.method != RepaymentMethod.EQUAL_PAYMENT && res.method != RepaymentMethod.EQUAL_PRINCIPAL) {
            return@derivedStateOf null
        }
        LoanCalculator.comparePaymentVsPrincipal(
            principalFen = res.totalLoan,
            termMonths = res.termMonths,
            annualRatePct = res.nominalAnnualRatePct,
        )
    }

    // ── 储蓄 Tab 状态 ──────────────────────────────────────────────────────────

    var savingsMode by mutableStateOf(SavingsGoalMode.MONTHLY_DEPOSIT)
    val savingsTargetState = TextFieldState()
    val savingsInitialState = TextFieldState()
    val savingsMonthlyState = TextFieldState()
    val savingsTermMonthsState = TextFieldState(initialText = "12")
    var savingsIncludeReturn by mutableStateOf(false)
    val savingsReturnRateState = TextFieldState(initialText = "2.5")
    var savingsTiming by mutableStateOf(DepositTiming.END_OF_MONTH)

    val savingsResult: SavingsResult? by derivedStateOf {
        val initial = savingsInitialState.text.toFenOrZero()
        val annualRate = if (savingsIncludeReturn) {
            savingsReturnRateState.text.toString().trim().toDoubleOrNull()
                ?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
        } else {
            0.0
        }

        when (savingsMode) {
            SavingsGoalMode.MONTHLY_DEPOSIT -> {
                val target = savingsTargetState.text.toFenOrZero()
                val months = savingsTermMonthsState.text.toString().trim().toIntOrNull() ?: 0
                if (target <= 0L || months <= 0 || months > 1200) return@derivedStateOf null
                SavingsCalculator.calculateMonthlyDeposit(
                    targetAmountFen = target,
                    initialDepositFen = initial,
                    months = months,
                    annualReturnPct = annualRate,
                    timing = savingsTiming,
                )
            }

            SavingsGoalMode.TIME_TO_GOAL -> {
                val target = savingsTargetState.text.toFenOrZero()
                val monthly = savingsMonthlyState.text.toFenOrZero()
                if (target <= 0L || (monthly <= 0L && initial <= 0L)) return@derivedStateOf null
                SavingsCalculator.calculateTimeToGoal(
                    targetAmountFen = target,
                    initialDepositFen = initial,
                    monthlyDepositFen = monthly,
                    annualReturnPct = annualRate,
                    timing = savingsTiming,
                )
            }

            SavingsGoalMode.FINAL_AMOUNT -> {
                val monthly = savingsMonthlyState.text.toFenOrZero()
                val months = savingsTermMonthsState.text.toString().trim().toIntOrNull() ?: 0
                if (months <= 0 || months > 1200 || (monthly <= 0L && initial <= 0L)) {
                    return@derivedStateOf null
                }
                SavingsCalculator.calculateFinalAmount(
                    initialDepositFen = initial,
                    monthlyDepositFen = monthly,
                    months = months,
                    annualReturnPct = annualRate,
                    timing = savingsTiming,
                )
            }
        }
    }

    // ── 决策对比 Tab 状态 ──────────────────────────────────────────────────────

    var decisionScenario by mutableStateOf(DecisionScenario.PREPAY_VS_INVEST)

    // 场景 1：提前还贷 vs 留钱理财
    val prepayCashState = TextFieldState()
    val prepayRemainingPrincipalState = TextFieldState()
    val prepayRemainingMonthsState = TextFieldState(initialText = "180")
    val prepayLoanRateState = TextFieldState(initialText = "3.5")
    val prepayInvestRateState = TextFieldState(initialText = "2.5")
    var prepayStrategy by mutableStateOf(PrepayStrategy.SHORTEN_TERM)

    val prepayVsInvestResult: PrepayVsInvestResult? by derivedStateOf {
        val cash = prepayCashState.text.toFenOrZero()
        val principal = prepayRemainingPrincipalState.text.toFenOrZero()
        val months = prepayRemainingMonthsState.text.toString().trim().toIntOrNull() ?: 0
        val loanRate = prepayLoanRateState.text.toString().trim().toDoubleOrNull()
            ?.takeIf { it.isFinite() && it >= 0.0 } ?: return@derivedStateOf null
        val investRate = prepayInvestRateState.text.toString().trim().toDoubleOrNull()
            ?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
        if (cash <= 0L || principal <= 0L || months <= 0 || months > 1200) {
            return@derivedStateOf null
        }
        DecisionCalculator.calculatePrepayVsInvest(
            extraCashFen = cash,
            remainingPrincipalFen = principal,
            remainingMonths = months,
            loanAnnualRatePct = loanRate,
            investAnnualRatePct = investRate,
            strategy = prepayStrategy,
        )
    }

    // 场景 2：分期先买 vs 攒钱全款
    val buyItemPriceState = TextFieldState()
    val buyExistingCashState = TextFieldState()
    val buyInstallmentMonthsState = TextFieldState(initialText = "12")
    val buyInstallmentRateState = TextFieldState(initialText = "6")
    var buyInstallmentMethod by mutableStateOf(RepaymentMethod.EQUAL_INSTALLMENT)
    val buyMonthlyBudgetState = TextFieldState()
    val buySavingsRateState = TextFieldState(initialText = "2.0")

    val installmentVsSaveResult: InstallmentVsSaveResult? by derivedStateOf {
        val price = buyItemPriceState.text.toFenOrZero()
        val existing = buyExistingCashState.text.toFenOrZero()
        val months = buyInstallmentMonthsState.text.toString().trim().toIntOrNull() ?: 0
        val rate = buyInstallmentRateState.text.toString().trim().toDoubleOrNull()
            ?.takeIf { it.isFinite() && it >= 0.0 } ?: return@derivedStateOf null
        val budget = buyMonthlyBudgetState.text.toFenOrZero()
        val saveRate = buySavingsRateState.text.toString().trim().toDoubleOrNull()
            ?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
        if (price <= 0L || months <= 0 || months > 600) return@derivedStateOf null
        DecisionCalculator.calculateInstallmentVsSave(
            itemPriceFen = price,
            existingCashFen = existing,
            installmentMonths = months,
            installmentAnnualRatePct = rate,
            installmentMethod = buyInstallmentMethod,
            monthlyBudgetFen = budget,
            savingsAnnualRatePct = saveRate,
        )
    }

    // ── 交互辅助方法 ──────────────────────────────────────────────────────────

    fun updateLoanRateMode(annual: Boolean) {
        if (loanIsAnnualRate == annual) return
        val current = loanRateState.text.toString().trim().toDoubleOrNull()
        loanIsAnnualRate = annual
        if (current != null && current.isFinite() && current > 0.0) {
            val converted = if (annual) current * 12.0 else current / 12.0
            val formatted = String.format(Locale.US, "%.3f", converted)
                .trimEnd('0')
                .trimEnd('.')
            loanRateState.setTextAndPlaceCursorAtEnd(formatted)
        }
    }

    fun selectLoanTermMonths(months: Int) {
        loanTermMonthsState.setTextAndPlaceCursorAtEnd(months.toString())
    }

    fun selectSavingsTermMonths(months: Int) {
        savingsTermMonthsState.setTextAndPlaceCursorAtEnd(months.toString())
    }

    fun selectPrepayTermMonths(months: Int) {
        prepayRemainingMonthsState.setTextAndPlaceCursorAtEnd(months.toString())
    }

    fun selectInstallmentMonths(months: Int) {
        buyInstallmentMonthsState.setTextAndPlaceCursorAtEnd(months.toString())
    }

    /** 将当前贷款参数一键带入「提前还贷 vs 理财」 */
    fun transferLoanToPrepayDecision(currency: AppCurrency) {
        val current = loanResult ?: return
        decisionScenario = DecisionScenario.PREPAY_VS_INVEST
        prepayRemainingPrincipalState.setTextAndPlaceCursorAtEnd(
            MoneyFormat.inputText(current.totalLoan, currency)
        )
        prepayRemainingMonthsState.setTextAndPlaceCursorAtEnd(current.termMonths.toString())
        prepayLoanRateState.setTextAndPlaceCursorAtEnd(
            formatEditableRate(current.nominalAnnualRatePct)
        )
        if (prepayCashState.text.toFenOrZero() <= 0L) {
            val suggestedCash = (current.totalLoan / 5L).coerceAtLeast(100_00L)
            prepayCashState.setTextAndPlaceCursorAtEnd(
                MoneyFormat.inputText(suggestedCash, currency)
            )
        }
        activeTab = FinanceTab.DECISION
    }

    /** 将当前储蓄目标差额（或目标金额）一键带入贷款测算 */
    fun transferSavingsToLoan(currency: AppCurrency) {
        val current = savingsResult ?: return
        val gapFen = (current.targetAmountFen - current.initialDepositFen)
            .takeIf { it > 0L } ?: current.finalAmountFen
        if (gapFen <= 0L) return
        loanAmountState.setTextAndPlaceCursorAtEnd(MoneyFormat.inputText(gapFen, currency))
        if (loanRateState.text.isBlank()) {
            loanIsAnnualRate = true
            loanRateState.setTextAndPlaceCursorAtEnd("3.5")
        }
        activeTab = FinanceTab.LOAN
    }

    /** 为当前 Tab 填入一组贴近现实的示例数据 */
    fun fillSampleForCurrentTab() {
        when (activeTab) {
            FinanceTab.LOAN -> {
                loanAmountState.setTextAndPlaceCursorAtEnd("500000")
                loanTermMonthsState.setTextAndPlaceCursorAtEnd("240")
                loanIsAnnualRate = true
                loanRateState.setTextAndPlaceCursorAtEnd("3.45")
                loanMethod = RepaymentMethod.EQUAL_PAYMENT
            }

            FinanceTab.SAVINGS -> {
                savingsTargetState.setTextAndPlaceCursorAtEnd("100000")
                savingsInitialState.setTextAndPlaceCursorAtEnd("20000")
                savingsMonthlyState.setTextAndPlaceCursorAtEnd("3500")
                savingsTermMonthsState.setTextAndPlaceCursorAtEnd("24")
                savingsIncludeReturn = true
                savingsReturnRateState.setTextAndPlaceCursorAtEnd("2.8")
            }

            FinanceTab.DECISION -> {
                when (decisionScenario) {
                    DecisionScenario.PREPAY_VS_INVEST -> {
                        prepayCashState.setTextAndPlaceCursorAtEnd("100000")
                        prepayRemainingPrincipalState.setTextAndPlaceCursorAtEnd("600000")
                        prepayRemainingMonthsState.setTextAndPlaceCursorAtEnd("180")
                        prepayLoanRateState.setTextAndPlaceCursorAtEnd("3.6")
                        prepayInvestRateState.setTextAndPlaceCursorAtEnd("2.4")
                        prepayStrategy = PrepayStrategy.SHORTEN_TERM
                    }

                    DecisionScenario.INSTALLMENT_VS_SAVE -> {
                        buyItemPriceState.setTextAndPlaceCursorAtEnd("12000")
                        buyExistingCashState.setTextAndPlaceCursorAtEnd("2000")
                        buyInstallmentMonthsState.setTextAndPlaceCursorAtEnd("12")
                        buyInstallmentRateState.setTextAndPlaceCursorAtEnd("6")
                        buyInstallmentMethod = RepaymentMethod.EQUAL_INSTALLMENT
                        buyMonthlyBudgetState.setTextAndPlaceCursorAtEnd("1500")
                        buySavingsRateState.setTextAndPlaceCursorAtEnd("2.0")
                    }
                }
            }
        }
    }

    /** 重置当前 Tab 的输入 */
    fun resetCurrentTab() {
        when (activeTab) {
            FinanceTab.LOAN -> {
                loanAmountState.setTextAndPlaceCursorAtEnd("")
                loanTermMonthsState.setTextAndPlaceCursorAtEnd("120")
                loanRateState.setTextAndPlaceCursorAtEnd("")
                loanIsAnnualRate = true
                loanMethod = RepaymentMethod.EQUAL_PAYMENT
            }

            FinanceTab.SAVINGS -> {
                savingsTargetState.setTextAndPlaceCursorAtEnd("")
                savingsInitialState.setTextAndPlaceCursorAtEnd("")
                savingsMonthlyState.setTextAndPlaceCursorAtEnd("")
                savingsTermMonthsState.setTextAndPlaceCursorAtEnd("12")
                savingsIncludeReturn = false
                savingsReturnRateState.setTextAndPlaceCursorAtEnd("2.5")
                savingsTiming = DepositTiming.END_OF_MONTH
            }

            FinanceTab.DECISION -> {
                when (decisionScenario) {
                    DecisionScenario.PREPAY_VS_INVEST -> {
                        prepayCashState.setTextAndPlaceCursorAtEnd("")
                        prepayRemainingPrincipalState.setTextAndPlaceCursorAtEnd("")
                        prepayRemainingMonthsState.setTextAndPlaceCursorAtEnd("180")
                        prepayLoanRateState.setTextAndPlaceCursorAtEnd("3.5")
                        prepayInvestRateState.setTextAndPlaceCursorAtEnd("2.5")
                        prepayStrategy = PrepayStrategy.SHORTEN_TERM
                    }

                    DecisionScenario.INSTALLMENT_VS_SAVE -> {
                        buyItemPriceState.setTextAndPlaceCursorAtEnd("")
                        buyExistingCashState.setTextAndPlaceCursorAtEnd("")
                        buyInstallmentMonthsState.setTextAndPlaceCursorAtEnd("12")
                        buyInstallmentRateState.setTextAndPlaceCursorAtEnd("6")
                        buyInstallmentMethod = RepaymentMethod.EQUAL_INSTALLMENT
                        buyMonthlyBudgetState.setTextAndPlaceCursorAtEnd("")
                        buySavingsRateState.setTextAndPlaceCursorAtEnd("2.0")
                    }
                }
            }
        }
    }

    private fun formatEditableRate(rate: Double): String =
        String.format(Locale.US, "%.2f", rate).trimEnd('0').trimEnd('.')
}
