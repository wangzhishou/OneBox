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

package com.wanbaohe.loancalculator.ui.loan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexJustifyContent
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.model.money.AppCurrency
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAccountBalance
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCalendar
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCompareArrows
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePercent
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTableRows
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWarning
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassSegmentedButtonRow
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.glass.tintedGlassCardColors
import com.wanbaohe.core.ui.widget.glass.tintedGlassContentColor
import com.wanbaohe.core.ui.widget.modifier.AutoCornersShape
import com.wanbaohe.loancalculator.R
import com.wanbaohe.loancalculator.domain.LoanMethodComparison
import com.wanbaohe.loancalculator.domain.LoanResult
import com.wanbaohe.loancalculator.domain.RepaymentMethod
import com.wanbaohe.loancalculator.ui.common.BreakdownBar
import com.wanbaohe.loancalculator.ui.common.BreakdownSegment
import com.wanbaohe.loancalculator.ui.common.FinanceAmountField
import com.wanbaohe.loancalculator.ui.common.FinancePercentField
import com.wanbaohe.loancalculator.ui.common.FinanceTermField
import com.wanbaohe.loancalculator.ui.common.SummaryMetricCell
import com.wanbaohe.loancalculator.ui.common.formatPercent
import com.wanbaohe.loancalculator.viewmodel.FinanceCalculatorViewModel
import com.wanbaohe.loancalculator.viewmodel.fenToMoneyString

private val LoanQuickTerms = listOf(6, 12, 36, 60, 120, 240, 360)

/**
 * 贷款 Tab 内容（挂入外层单层 LazyColumn）
 */
fun LazyListScope.loanTabItems(
    viewModel: FinanceCalculatorViewModel,
    currency: AppCurrency,
    onOpenSchedule: () -> Unit,
    onTransferToPrepay: () -> Unit,
) {
    item(key = "loan_summary", contentType = "summary_card") {
        LoanSummaryGlassCard(
            result = viewModel.loanResult,
            currency = currency,
            onFillSample = viewModel::fillSampleForCurrentTab,
        )
    }

    item(key = "loan_method_selector", contentType = "selector") {
        GlassSegmentedButtonRow(
            options = RepaymentMethod.entries,
            selectedOption = viewModel.loanMethod,
            onOptionSelected = { viewModel.loanMethod = it },
            modifier = Modifier.fillMaxWidth(),
            label = { method ->
                // 4 个等宽槽位每格只有 ~90dp：用短名 + 最多两行 + 自动缩字号，长语言不再被省略号截断
                Text(
                    text = stringResource(method.shortLabelRes),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 2,
                    textAlign = TextAlign.Center,
                    overflow = TextOverflow.Ellipsis,
                    autoSize = TextAutoSize.StepBased(
                        minFontSize = 10.sp,
                        maxFontSize = 14.sp,
                    ),
                )
            },
        )
    }

    val result = viewModel.loanResult
    if (result != null && result.method == RepaymentMethod.EQUAL_INSTALLMENT && result.effectiveAnnualRatePct > result.nominalAnnualRatePct + 0.5) {
        item(key = "loan_irr_notice", contentType = "notice_card") {
            LoanIrrNoticeCard(result = result)
        }
    }

    item(key = "loan_inputs", contentType = "input_card") {
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            style = GlassStyle.Regular,
            shape = AutoCornersShape(20.dp),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = stringResource(viewModel.loanMethod.descriptionRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                FinanceAmountField(
                    label = stringResource(R.string.loan_calc_amount_label),
                    state = viewModel.loanAmountState,
                    currency = currency,
                    placeholder = stringResource(R.string.loan_calc_amount_hint),
                    leadingIcon = Icons.Outlined.LineAccountBalance,
                )

                FinanceTermField(
                    label = stringResource(R.string.loan_calc_term_label),
                    state = viewModel.loanTermMonthsState,
                    quickMonths = LoanQuickTerms,
                    onSelectMonths = viewModel::selectLoanTermMonths,
                    leadingIcon = Icons.Outlined.LineCalendar,
                )

                FinancePercentField(
                    label = if (viewModel.loanIsAnnualRate) {
                        stringResource(R.string.loan_calc_rate_label)
                    } else {
                        stringResource(R.string.loan_calc_monthly_rate_label)
                    },
                    state = viewModel.loanRateState,
                    placeholder = if (viewModel.loanIsAnnualRate) {
                        stringResource(R.string.loan_calc_rate_hint)
                    } else {
                        stringResource(R.string.loan_calc_monthly_rate_hint)
                    },
                    leadingIcon = Icons.Outlined.LinePercent,
                    labelTrailing = {
                        GlassSegmentedButtonRow(
                            options = listOf(true, false),
                            selectedOption = viewModel.loanIsAnnualRate,
                            onOptionSelected = viewModel::updateLoanRateMode,
                            hugContent = true,
                            buttonHeight = 28.dp,
                            contentPadding = PaddingValues(2.dp),
                            label = { isAnnual ->
                                Text(
                                    text = stringResource(
                                        if (isAnnual) R.string.loan_rate_mode_annual
                                        else R.string.loan_rate_mode_monthly
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            },
                        )
                    },
                )
            }
        }
    }

    val comparison = viewModel.loanMethodComparison
    if (comparison != null) {
        item(key = "loan_method_compare", contentType = "compare_card") {
            LoanQuickCompareCard(
                comparison = comparison,
                currency = currency,
            )
        }
    }

    if (result != null) {
        item(key = "loan_actions", contentType = "action_row") {
            FlexBox(
                modifier = Modifier.fillMaxWidth(),
                config = {
                    wrap(FlexWrap.Wrap)
                    justifyContent(FlexJustifyContent.End)
                    columnGap(8.dp)
                    rowGap(8.dp)
                },
            ) {
                GlassTonalButton(
                    onClick = onTransferToPrepay,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineCompareArrows,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.loan_action_to_prepay_compare))
                }

                GlassTonalButton(
                    onClick = onOpenSchedule,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineTableRows,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.loan_result_schedule_title))
                }
            }
        }
    }
}

@Composable
private fun LoanSummaryGlassCard(
    result: LoanResult?,
    currency: AppCurrency,
    onFillSample: () -> Unit,
) {
    val tint = MaterialTheme.colorScheme.primaryContainer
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
                    text = stringResource(R.string.loan_empty_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.loan_empty_subtitle),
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
                    GlassTonalButton(
                        onClick = onFillSample,
                        style = GlassStyle.Thin,
                    ) {
                        Text(stringResource(R.string.finance_fill_sample))
                    }
                }
                return@Column
            }

            Text(
                text = stringResource(result.method.labelRes),
                style = MaterialTheme.typography.labelMedium,
                color = contentColor.copy(alpha = 0.78f),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = result.firstPayment.fenToMoneyString(currency),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = contentColor,
            )
            Text(
                text = when (result.method) {
                    RepaymentMethod.EQUAL_PRINCIPAL -> stringResource(
                        R.string.loan_first_payment_decrease_hint,
                        result.monthlyDecrease.fenToMoneyString(currency),
                    )
                    RepaymentMethod.INTEREST_FIRST -> stringResource(
                        R.string.loan_last_payment_hint,
                        result.lastPayment.fenToMoneyString(currency),
                    )
                    else -> stringResource(R.string.loan_result_monthly_payment)
                },
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.72f),
            )

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                SummaryMetricCell(
                    label = stringResource(R.string.loan_result_total_interest),
                    value = result.totalInterest.fenToMoneyString(currency),
                    contentColor = contentColor,
                    modifier = Modifier.weight(1f),
                )
                SummaryMetricCell(
                    label = stringResource(R.string.loan_result_total_repayment),
                    value = result.totalRepayment.fenToMoneyString(currency),
                    contentColor = contentColor,
                    modifier = Modifier.weight(1f),
                    alignEnd = true,
                )
            }

            Spacer(Modifier.height(14.dp))

            BreakdownBar(
                segments = listOf(
                    BreakdownSegment(
                        label = stringResource(R.string.loan_result_principal_col),
                        value = result.totalLoan,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        formattedValue = result.totalLoan.fenToMoneyString(currency),
                    ),
                    BreakdownSegment(
                        label = stringResource(R.string.loan_result_interest_col),
                        value = result.totalInterest,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        formattedValue = result.totalInterest.fenToMoneyString(currency),
                    ),
                ),
                labelColor = contentColor,
                secondaryLabelColor = contentColor.copy(alpha = 0.72f),
            )
        }
    }
}

@Composable
private fun LoanIrrNoticeCard(result: LoanResult) {
    val tint = MaterialTheme.colorScheme.tertiaryContainer
    val contentColor = tintedGlassContentColor(tint)

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        style = GlassStyle.Regular,
        shape = AutoCornersShape(16.dp),
        colors = tintedGlassCardColors(tint),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.LineWarning,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = stringResource(
                    R.string.loan_irr_warning,
                    formatPercent(result.nominalAnnualRatePct),
                    formatPercent(result.effectiveAnnualRatePct),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = contentColor,
            )
        }
    }
}

@Composable
private fun LoanQuickCompareCard(
    comparison: LoanMethodComparison,
    currency: AppCurrency,
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        style = GlassStyle.Thin,
        shape = AutoCornersShape(18.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = stringResource(R.string.loan_quick_compare_title),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.loan_method_equal_payment),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = comparison.equalPaymentFirstMonth.fenToMoneyString(currency),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(
                            R.string.loan_compare_interest_inline,
                            comparison.equalPaymentTotalInterest.fenToMoneyString(currency),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.End,
                ) {
                    Text(
                        text = stringResource(R.string.loan_method_equal_principal),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = comparison.equalPrincipalFirstMonth.fenToMoneyString(currency),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(
                            R.string.loan_compare_interest_saved,
                            comparison.interestSavedByPrincipal.fenToMoneyString(currency),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }
    }
}
