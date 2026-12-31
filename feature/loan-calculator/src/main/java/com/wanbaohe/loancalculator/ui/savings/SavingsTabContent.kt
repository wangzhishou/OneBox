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

package com.wanbaohe.loancalculator.ui.savings

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.model.money.AppCurrency
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAccountBalance
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAccountWallet
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCalendar
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePercent
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePiggybank
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShoppingCheckout
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTableRows
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassSegmentedButtonRow
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.glass.tintedGlassCardColors
import com.wanbaohe.core.ui.widget.glass.tintedGlassContentColor
import com.wanbaohe.core.ui.widget.modifier.AutoCornersShape
import com.wanbaohe.loancalculator.R
import com.wanbaohe.loancalculator.domain.DepositTiming
import com.wanbaohe.loancalculator.domain.SavingsGoalMode
import com.wanbaohe.loancalculator.domain.SavingsResult
import com.wanbaohe.loancalculator.ui.common.BreakdownBar
import com.wanbaohe.loancalculator.ui.common.BreakdownSegment
import com.wanbaohe.loancalculator.ui.common.FinanceAmountField
import com.wanbaohe.loancalculator.ui.common.FinancePercentField
import com.wanbaohe.loancalculator.ui.common.FinanceTermField
import com.wanbaohe.loancalculator.ui.common.FinanceToggleRow
import com.wanbaohe.loancalculator.ui.common.SummaryMetricCell
import com.wanbaohe.loancalculator.ui.common.formatTargetYearMonth
import com.wanbaohe.loancalculator.ui.common.formatTermMonths
import com.wanbaohe.loancalculator.viewmodel.FinanceCalculatorViewModel
import com.wanbaohe.loancalculator.viewmodel.fenToMoneyString

private val SavingsQuickTerms = listOf(6, 12, 24, 36, 60, 120)

/**
 * 储蓄 Tab 内容（三向反推 + 复利拆解）
 */
fun LazyListScope.savingsTabItems(
    viewModel: FinanceCalculatorViewModel,
    currency: AppCurrency,
    onOpenSchedule: () -> Unit,
    onTransferToLoan: () -> Unit,
) {
    item(key = "savings_summary", contentType = "summary_card") {
        SavingsSummaryGlassCard(
            result = viewModel.savingsResult,
            currency = currency,
            onFillSample = viewModel::fillSampleForCurrentTab,
        )
    }

    item(key = "savings_mode_selector", contentType = "selector") {
        GlassSegmentedButtonRow(
            options = SavingsGoalMode.entries,
            selectedOption = viewModel.savingsMode,
            onOptionSelected = { viewModel.savingsMode = it },
            modifier = Modifier.fillMaxWidth(),
            label = { mode ->
                Text(
                    text = stringResource(mode.labelRes),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
        )
    }

    item(key = "savings_inputs", contentType = "input_card") {
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            style = GlassStyle.Regular,
            shape = AutoCornersShape(20.dp),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (viewModel.savingsMode != SavingsGoalMode.FINAL_AMOUNT) {
                    FinanceAmountField(
                        label = stringResource(R.string.savings_target_amount_label),
                        state = viewModel.savingsTargetState,
                        currency = currency,
                        placeholder = stringResource(R.string.savings_amount_hint),
                        leadingIcon = Icons.Outlined.LineShoppingCheckout,
                    )
                }

                FinanceAmountField(
                    label = stringResource(R.string.savings_initial_deposit_label),
                    state = viewModel.savingsInitialState,
                    currency = currency,
                    placeholder = stringResource(R.string.savings_initial_hint),
                    leadingIcon = Icons.Outlined.LineAccountWallet,
                )

                if (viewModel.savingsMode != SavingsGoalMode.MONTHLY_DEPOSIT) {
                    FinanceAmountField(
                        label = stringResource(R.string.savings_monthly_deposit_label),
                        state = viewModel.savingsMonthlyState,
                        currency = currency,
                        placeholder = stringResource(R.string.savings_amount_hint),
                        leadingIcon = Icons.Outlined.LinePiggybank,
                    )
                }

                if (viewModel.savingsMode != SavingsGoalMode.TIME_TO_GOAL) {
                    FinanceTermField(
                        label = stringResource(R.string.savings_term_label),
                        state = viewModel.savingsTermMonthsState,
                        quickMonths = SavingsQuickTerms,
                        onSelectMonths = viewModel::selectSavingsTermMonths,
                        leadingIcon = Icons.Outlined.LineCalendar,
                    )
                }

                FinanceToggleRow(
                    title = stringResource(R.string.savings_include_return_label),
                    subtitle = stringResource(R.string.savings_include_return_desc),
                    checked = viewModel.savingsIncludeReturn,
                    onCheckedChange = { viewModel.savingsIncludeReturn = it },
                )

                AnimatedVisibility(visible = viewModel.savingsIncludeReturn) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        FinancePercentField(
                            label = stringResource(R.string.savings_annual_return_label),
                            state = viewModel.savingsReturnRateState,
                            placeholder = stringResource(R.string.savings_annual_return_hint),
                            leadingIcon = Icons.Outlined.LinePercent,
                        )
                        GlassSegmentedButtonRow(
                            options = DepositTiming.entries,
                            selectedOption = viewModel.savingsTiming,
                            onOptionSelected = { viewModel.savingsTiming = it },
                            label = { timing ->
                                Text(
                                    text = stringResource(timing.labelRes),
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            },
                        )
                    }
                }
            }
        }
    }

    val result = viewModel.savingsResult
    if (result != null && !result.isUnreachable) {
        item(key = "savings_actions", contentType = "action_row") {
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
                    onClick = onTransferToLoan,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineAccountBalance,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.savings_action_to_loan))
                }

                if (result.schedule.isNotEmpty()) {
                    GlassTonalButton(
                        onClick = onOpenSchedule,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineTableRows,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.savings_schedule_title))
                    }
                }
            }
        }
    }

    item(key = "savings_disclaimer", contentType = "footnote") {
        Text(
            text = stringResource(R.string.savings_disclaimer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

@Composable
private fun SavingsSummaryGlassCard(
    result: SavingsResult?,
    currency: AppCurrency,
    onFillSample: () -> Unit,
) {
    val tint = MaterialTheme.colorScheme.secondaryContainer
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
                    text = stringResource(R.string.savings_empty_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.savings_empty_subtitle),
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

            if (result.isUnreachable) {
                Text(
                    text = stringResource(R.string.savings_unreachable_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.savings_unreachable_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor.copy(alpha = 0.78f),
                )
                return@Column
            }

            Text(
                text = stringResource(result.mode.labelRes),
                style = MaterialTheme.typography.labelMedium,
                color = contentColor.copy(alpha = 0.78f),
            )
            Spacer(Modifier.height(4.dp))

            val headline = when (result.mode) {
                SavingsGoalMode.MONTHLY_DEPOSIT -> result.monthlyDepositFen.fenToMoneyString(currency)
                SavingsGoalMode.TIME_TO_GOAL -> {
                    if (result.months == 0) stringResource(R.string.savings_already_reached)
                    else formatTermMonths(result.months)
                }
                SavingsGoalMode.FINAL_AMOUNT -> result.finalAmountFen.fenToMoneyString(currency)
            }
            val subCaption = when (result.mode) {
                SavingsGoalMode.MONTHLY_DEPOSIT -> stringResource(
                    R.string.savings_monthly_caption,
                    formatTermMonths(result.months),
                )
                SavingsGoalMode.TIME_TO_GOAL -> {
                    if (result.months == 0) stringResource(R.string.savings_already_reached_desc)
                    else stringResource(R.string.savings_eta_caption, formatTargetYearMonth(result.months))
                }
                SavingsGoalMode.FINAL_AMOUNT -> stringResource(
                    R.string.savings_final_caption,
                    formatTermMonths(result.months),
                )
            }

            Text(
                text = headline,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = contentColor,
            )
            Text(
                text = subCaption,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.72f),
            )

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                SummaryMetricCell(
                    label = stringResource(R.string.savings_metric_total_contributed),
                    value = (result.initialDepositFen + result.addedContributionFen).fenToMoneyString(currency),
                    contentColor = contentColor,
                    modifier = Modifier.weight(1f),
                )
                SummaryMetricCell(
                    label = stringResource(R.string.savings_metric_total_interest),
                    value = result.totalInterestFen.fenToMoneyString(currency),
                    contentColor = contentColor,
                    modifier = Modifier.weight(1f),
                    alignEnd = true,
                )
            }

            if (result.finalAmountFen > 0L) {
                Spacer(Modifier.height(14.dp))
                val segments = buildList {
                    if (result.initialDepositFen > 0L) {
                        add(
                            BreakdownSegment(
                                label = stringResource(R.string.savings_legend_initial),
                                value = result.initialDepositFen,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                formattedValue = result.initialDepositFen.fenToMoneyString(currency),
                            )
                        )
                    }
                    if (result.addedContributionFen > 0L) {
                        add(
                            BreakdownSegment(
                                label = stringResource(R.string.savings_legend_added),
                                value = result.addedContributionFen,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                formattedValue = result.addedContributionFen.fenToMoneyString(currency),
                            )
                        )
                    }
                    if (result.totalInterestFen > 0L) {
                        add(
                            BreakdownSegment(
                                label = stringResource(R.string.savings_legend_interest),
                                value = result.totalInterestFen,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                formattedValue = result.totalInterestFen.fenToMoneyString(currency),
                            )
                        )
                    }
                }
                if (segments.isNotEmpty()) {
                    BreakdownBar(
                        segments = segments,
                        labelColor = contentColor,
                        secondaryLabelColor = contentColor.copy(alpha = 0.72f),
                    )
                }
            }
        }
    }
}
