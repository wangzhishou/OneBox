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

package com.wanbaohe.loancalculator.ui.decision

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexJustifyContent
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.model.money.AppCurrency
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAccountBalance
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAccountWallet
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCalendar
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePercent
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePiggybank
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShoppingCheckout
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTrendingUp
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassSegmentedButtonRow
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.glass.tintedGlassCardColors
import com.wanbaohe.core.ui.widget.glass.tintedGlassContentColor
import com.wanbaohe.core.ui.widget.modifier.AutoCornersShape
import com.wanbaohe.loancalculator.R
import com.wanbaohe.loancalculator.domain.DecisionScenario
import com.wanbaohe.loancalculator.domain.InstallmentVsSaveResult
import com.wanbaohe.loancalculator.domain.PrepayStrategy
import com.wanbaohe.loancalculator.domain.PrepayVsInvestResult
import com.wanbaohe.loancalculator.domain.RepaymentMethod
import com.wanbaohe.loancalculator.ui.common.BreakdownBar
import com.wanbaohe.loancalculator.ui.common.BreakdownSegment
import com.wanbaohe.loancalculator.ui.common.FinanceAmountField
import com.wanbaohe.loancalculator.ui.common.FinancePercentField
import com.wanbaohe.loancalculator.ui.common.FinanceTermField
import com.wanbaohe.loancalculator.ui.common.SummaryMetricCell
import com.wanbaohe.loancalculator.ui.common.formatPercent
import com.wanbaohe.loancalculator.ui.common.formatTermMonths
import com.wanbaohe.loancalculator.viewmodel.FinanceCalculatorViewModel
import com.wanbaohe.loancalculator.viewmodel.fenToMoneyString
import kotlin.math.abs

private val PrepayQuickMonths = listOf(36, 60, 120, 180, 240, 300)
private val InstallmentQuickMonths = listOf(3, 6, 12, 24, 36)
private val InstallmentMethods = listOf(
    RepaymentMethod.EQUAL_INSTALLMENT,
    RepaymentMethod.EQUAL_PAYMENT,
)

/**
 * 决策对比 Tab 内容（提前还贷 vs 留钱理财 / 分期先买 vs 攒钱全款）
 */
fun LazyListScope.decisionTabItems(
    viewModel: FinanceCalculatorViewModel,
    currency: AppCurrency,
) {
    item(key = "decision_summary", contentType = "summary_card") {
        when (viewModel.decisionScenario) {
            DecisionScenario.PREPAY_VS_INVEST -> PrepayVerdictCard(
                result = viewModel.prepayVsInvestResult,
                currency = currency,
                hasLoanData = viewModel.loanResult != null,
                onLoadFromLoan = { viewModel.transferLoanToPrepayDecision(currency) },
                onFillSample = viewModel::fillSampleForCurrentTab,
            )

            DecisionScenario.INSTALLMENT_VS_SAVE -> InstallmentVerdictCard(
                result = viewModel.installmentVsSaveResult,
                currency = currency,
                onFillSample = viewModel::fillSampleForCurrentTab,
            )
        }
    }

    item(key = "decision_scenario_selector", contentType = "selector") {
        GlassSegmentedButtonRow(
            options = DecisionScenario.entries,
            selectedOption = viewModel.decisionScenario,
            onOptionSelected = { viewModel.decisionScenario = it },
            modifier = Modifier.fillMaxWidth(),
            label = { scenario ->
                Text(
                    text = stringResource(scenario.labelRes),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    autoSize = TextAutoSize.StepBased(
                        minFontSize = 10.sp,
                        maxFontSize = 14.sp,
                    ),
                )
            },
        )
    }

    item(key = "decision_inputs", contentType = "input_card") {
        when (viewModel.decisionScenario) {
            DecisionScenario.PREPAY_VS_INVEST -> PrepayInputsCard(viewModel, currency)
            DecisionScenario.INSTALLMENT_VS_SAVE -> InstallmentInputsCard(viewModel, currency)
        }
    }
}

@Composable
private fun PrepayVerdictCard(
    result: PrepayVsInvestResult?,
    currency: AppCurrency,
    hasLoanData: Boolean,
    onLoadFromLoan: () -> Unit,
    onFillSample: () -> Unit,
) {
    val tint = if (result != null && result.netAdvantageFen < 0L) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.tertiaryContainer
    }
    val contentColor = tintedGlassContentColor(tint)

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        style = GlassStyle.Medium,
        shape = AutoCornersShape(22.dp),
        colors = tintedGlassCardColors(tint),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            if (result == null) {
                Text(
                    text = stringResource(R.string.decision_prepay_empty_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.decision_prepay_empty_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor.copy(alpha = 0.78f),
                )
                Spacer(Modifier.height(12.dp))
                FlexBox(
                    modifier = Modifier.fillMaxWidth(),
                    config = {
                        wrap(FlexWrap.Wrap)
                        justifyContent(FlexJustifyContent.End)
                        columnGap(8.dp)
                        rowGap(8.dp)
                    },
                ) {
                    if (hasLoanData) {
                        GlassTonalButton(onClick = onLoadFromLoan, style = GlassStyle.Thin) {
                            Text(stringResource(R.string.decision_load_from_loan))
                        }
                    }
                    GlassTonalButton(onClick = onFillSample, style = GlassStyle.Thin) {
                        Text(stringResource(R.string.finance_fill_sample))
                    }
                }
                return@Column
            }

            val verdictLabel = when {
                result.netAdvantageFen > 0L -> stringResource(R.string.decision_verdict_prepay_wins)
                result.netAdvantageFen < 0L -> stringResource(R.string.decision_verdict_invest_wins)
                else -> stringResource(R.string.decision_verdict_tie)
            }
            val advantageStr = abs(result.netAdvantageFen).fenToMoneyString(currency)

            Text(
                text = verdictLabel,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor.copy(alpha = 0.78f),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (result.netAdvantageFen == 0L) {
                    advantageStr
                } else {
                    stringResource(R.string.decision_net_advantage_value, advantageStr)
                },
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = contentColor,
            )
            Text(
                text = stringResource(
                    R.string.decision_breakeven_hint,
                    formatPercent(result.breakevenAnnualRatePct),
                ),
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.75f),
            )

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                SummaryMetricCell(
                    label = stringResource(R.string.decision_metric_prepay_saved),
                    value = result.prepayInterestSavedFen.fenToMoneyString(currency),
                    contentColor = contentColor,
                    modifier = Modifier.weight(1f),
                )
                SummaryMetricCell(
                    label = stringResource(R.string.decision_metric_invest_profit),
                    value = result.investProfitFen.fenToMoneyString(currency),
                    contentColor = contentColor,
                    modifier = Modifier.weight(1f),
                    alignEnd = true,
                )
            }

            Spacer(Modifier.height(12.dp))

            Text(
                text = if (result.strategy == PrepayStrategy.SHORTEN_TERM) {
                    stringResource(
                        R.string.decision_shorten_term_effect,
                        formatTermMonths(result.monthsSaved).ifEmpty { "0" },
                    )
                } else {
                    stringResource(
                        R.string.decision_reduce_payment_effect,
                        result.originalMonthlyPaymentFen.fenToMoneyString(currency),
                        result.newMonthlyPaymentFen.fenToMoneyString(currency),
                    )
                },
                style = MaterialTheme.typography.bodySmall,
                color = contentColor.copy(alpha = 0.85f),
            )

            if (result.prepayInterestSavedFen > 0L || result.investProfitFen > 0L) {
                Spacer(Modifier.height(14.dp))
                BreakdownBar(
                    segments = listOf(
                        BreakdownSegment(
                            label = stringResource(R.string.decision_legend_prepay),
                            value = result.prepayInterestSavedFen,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            formattedValue = result.prepayInterestSavedFen.fenToMoneyString(currency),
                        ),
                        BreakdownSegment(
                            label = stringResource(R.string.decision_legend_invest),
                            value = result.investProfitFen,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            formattedValue = result.investProfitFen.fenToMoneyString(currency),
                        ),
                    ),
                    labelColor = contentColor,
                    secondaryLabelColor = contentColor.copy(alpha = 0.72f),
                )
            }
        }
    }
}

@Composable
private fun PrepayInputsCard(
    viewModel: FinanceCalculatorViewModel,
    currency: AppCurrency,
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        style = GlassStyle.Regular,
        shape = AutoCornersShape(20.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            GlassSegmentedButtonRow(
                options = PrepayStrategy.entries,
                selectedOption = viewModel.prepayStrategy,
                onOptionSelected = { viewModel.prepayStrategy = it },
                label = { strategy ->
                    Text(
                        text = stringResource(strategy.labelRes),
                        style = MaterialTheme.typography.labelMedium,
                    )
                },
            )

            FinanceAmountField(
                label = stringResource(R.string.decision_extra_cash_label),
                state = viewModel.prepayCashState,
                currency = currency,
                placeholder = stringResource(R.string.savings_amount_hint),
                leadingIcon = Icons.Outlined.LineAccountWallet,
            )

            FinanceAmountField(
                label = stringResource(R.string.decision_remaining_principal_label),
                state = viewModel.prepayRemainingPrincipalState,
                currency = currency,
                placeholder = stringResource(R.string.loan_calc_amount_hint),
                leadingIcon = Icons.Outlined.LineAccountBalance,
            )

            FinanceTermField(
                label = stringResource(R.string.decision_remaining_months_label),
                state = viewModel.prepayRemainingMonthsState,
                quickMonths = PrepayQuickMonths,
                onSelectMonths = viewModel::selectPrepayTermMonths,
                leadingIcon = Icons.Outlined.LineCalendar,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FinancePercentField(
                    label = stringResource(R.string.decision_loan_rate_label),
                    state = viewModel.prepayLoanRateState,
                    placeholder = "3.5",
                    leadingIcon = Icons.Outlined.LinePercent,
                    modifier = Modifier.weight(1f),
                )
                FinancePercentField(
                    label = stringResource(R.string.decision_invest_rate_label),
                    state = viewModel.prepayInvestRateState,
                    placeholder = "2.5",
                    leadingIcon = Icons.Outlined.LineTrendingUp,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun InstallmentVerdictCard(
    result: InstallmentVsSaveResult?,
    currency: AppCurrency,
    onFillSample: () -> Unit,
) {
    val tint = MaterialTheme.colorScheme.tertiaryContainer
    val contentColor = tintedGlassContentColor(tint)

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        style = GlassStyle.Medium,
        shape = AutoCornersShape(22.dp),
        colors = tintedGlassCardColors(tint),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            if (result == null) {
                Text(
                    text = stringResource(R.string.decision_buy_empty_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.decision_buy_empty_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor.copy(alpha = 0.78f),
                )
                Spacer(Modifier.height(12.dp))
                FlexBox(
                    modifier = Modifier.fillMaxWidth(),
                    config = {
                        wrap(FlexWrap.Wrap)
                        justifyContent(FlexJustifyContent.End)
                    },
                ) {
                    GlassTonalButton(onClick = onFillSample, style = GlassStyle.Thin) {
                        Text(stringResource(R.string.finance_fill_sample))
                    }
                }
                return@Column
            }

            Text(
                text = stringResource(R.string.decision_buy_verdict_label),
                style = MaterialTheme.typography.labelMedium,
                color = contentColor.copy(alpha = 0.78f),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = result.totalWealthAdvantageFen.fenToMoneyString(currency),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = contentColor,
            )
            Text(
                text = if (result.isSavingsUnreachable) {
                    stringResource(R.string.decision_buy_budget_needed)
                } else if (result.monthsToSave == 0) {
                    stringResource(R.string.decision_buy_can_pay_cash_now)
                } else {
                    stringResource(
                        R.string.decision_buy_time_tradeoff,
                        formatTermMonths(result.monthsToSave),
                        formatPercent(result.effectiveAnnualRatePct),
                    )
                },
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.75f),
            )

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                SummaryMetricCell(
                    label = stringResource(R.string.decision_buy_installment_interest),
                    value = result.installmentInterestFen.fenToMoneyString(currency),
                    contentColor = contentColor,
                    modifier = Modifier.weight(1f),
                )
                SummaryMetricCell(
                    label = stringResource(R.string.decision_buy_monthly_payment),
                    value = result.installmentMonthlyPaymentFen.fenToMoneyString(currency),
                    contentColor = contentColor,
                    modifier = Modifier.weight(1f),
                    alignEnd = true,
                )
            }
        }
    }
}

@Composable
private fun InstallmentInputsCard(
    viewModel: FinanceCalculatorViewModel,
    currency: AppCurrency,
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        style = GlassStyle.Regular,
        shape = AutoCornersShape(20.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            GlassSegmentedButtonRow(
                options = InstallmentMethods,
                selectedOption = viewModel.buyInstallmentMethod,
                onOptionSelected = { viewModel.buyInstallmentMethod = it },
                label = { method ->
                    Text(
                        text = stringResource(method.labelRes),
                        style = MaterialTheme.typography.labelMedium,
                    )
                },
            )

            FinanceAmountField(
                label = stringResource(R.string.decision_buy_price_label),
                state = viewModel.buyItemPriceState,
                currency = currency,
                placeholder = stringResource(R.string.savings_amount_hint),
                leadingIcon = Icons.Outlined.LineShoppingCheckout,
            )

            FinanceAmountField(
                label = stringResource(R.string.savings_initial_deposit_label),
                state = viewModel.buyExistingCashState,
                currency = currency,
                placeholder = stringResource(R.string.savings_initial_hint),
                leadingIcon = Icons.Outlined.LineAccountWallet,
            )

            FinanceTermField(
                label = stringResource(R.string.decision_buy_installment_months_label),
                state = viewModel.buyInstallmentMonthsState,
                quickMonths = InstallmentQuickMonths,
                onSelectMonths = viewModel::selectInstallmentMonths,
                leadingIcon = Icons.Outlined.LineCalendar,
            )

            FinanceAmountField(
                label = stringResource(R.string.decision_buy_monthly_budget_label),
                state = viewModel.buyMonthlyBudgetState,
                currency = currency,
                placeholder = stringResource(R.string.savings_amount_hint),
                leadingIcon = Icons.Outlined.LinePiggybank,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FinancePercentField(
                    label = stringResource(R.string.decision_buy_installment_rate_label),
                    state = viewModel.buyInstallmentRateState,
                    placeholder = "6.0",
                    leadingIcon = Icons.Outlined.LinePercent,
                    modifier = Modifier.weight(1f),
                )
                FinancePercentField(
                    label = stringResource(R.string.decision_buy_savings_rate_label),
                    state = viewModel.buySavingsRateState,
                    placeholder = "2.0",
                    leadingIcon = Icons.Outlined.LineTrendingUp,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
