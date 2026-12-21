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

package com.wanbaohe.loancalculator.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.model.money.AppCurrency
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.modifier.AutoCornersShape
import com.wanbaohe.loancalculator.R
import com.wanbaohe.loancalculator.domain.InstallmentItem
import com.wanbaohe.loancalculator.domain.SavingsScheduleItem
import com.wanbaohe.loancalculator.viewmodel.fenToMoneyString

/**
 * 贷款逐期还款计划底部抽屉
 */
@Composable
fun LoanScheduleSheet(
    visible: Boolean,
    items: List<InstallmentItem>,
    currency: AppCurrency,
    onDismiss: () -> Unit,
) {
    val cacheWindow = remember { LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 0.3f) }

    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = { onDismiss() },
        title = stringResource(R.string.loan_result_schedule_title),
        nestedScrollEnabled = true,
        sheetContent = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp),
            ) {
                ScheduleHeaderBar {
                    HeaderCell(stringResource(R.string.loan_result_month), 0.13f)
                    HeaderCell(stringResource(R.string.loan_result_monthly_col), 0.22f)
                    HeaderCell(stringResource(R.string.loan_result_principal_col), 0.21f)
                    HeaderCell(stringResource(R.string.loan_result_interest_col), 0.21f)
                    HeaderCell(stringResource(R.string.loan_result_remaining_col), 0.23f)
                }
                Spacer(Modifier.height(6.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    cacheWindow = cacheWindow,
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    itemsIndexed(
                        items = items,
                        key = { _, item -> item.month },
                        contentType = { _, _ -> "loan_schedule_row" },
                    ) { index, item ->
                        ScheduleDataRow(highlighted = index % 2 == 1) {
                            DataCell(item.month.toString(), 0.13f, FontWeight.SemiBold)
                            DataCell(item.payment.fenToMoneyString(currency), 0.22f)
                            DataCell(item.principal.fenToMoneyString(currency), 0.21f)
                            DataCell(item.interest.fenToMoneyString(currency), 0.21f)
                            DataCell(item.remaining.fenToMoneyString(currency), 0.23f)
                        }
                    }
                }
            }
        },
    )
}

/**
 * 储蓄逐月增长进度底部抽屉
 */
@Composable
fun SavingsScheduleSheet(
    visible: Boolean,
    items: List<SavingsScheduleItem>,
    currency: AppCurrency,
    onDismiss: () -> Unit,
) {
    val cacheWindow = remember { LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 0.3f) }

    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = { onDismiss() },
        title = stringResource(R.string.savings_schedule_title),
        nestedScrollEnabled = true,
        sheetContent = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp),
            ) {
                ScheduleHeaderBar {
                    HeaderCell(stringResource(R.string.loan_result_month), 0.14f)
                    HeaderCell(stringResource(R.string.savings_col_deposit), 0.26f)
                    HeaderCell(stringResource(R.string.savings_col_interest), 0.24f)
                    HeaderCell(stringResource(R.string.savings_col_balance), 0.36f)
                }
                Spacer(Modifier.height(6.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    cacheWindow = cacheWindow,
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    itemsIndexed(
                        items = items,
                        key = { _, item -> item.month },
                        contentType = { _, _ -> "savings_schedule_row" },
                    ) { index, item ->
                        ScheduleDataRow(highlighted = index % 2 == 1) {
                            DataCell(item.month.toString(), 0.14f, FontWeight.SemiBold)
                            DataCell(item.deposit.fenToMoneyString(currency), 0.26f)
                            DataCell(item.interest.fenToMoneyString(currency), 0.24f)
                            DataCell(item.balance.fenToMoneyString(currency), 0.36f, FontWeight.Medium)
                        }
                    }
                }
            }
        },
    )
}

/**
 * 计算口径与免责说明抽屉
 */
@Composable
fun FinanceInfoSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
) {
    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = { onDismiss() },
        title = stringResource(R.string.finance_info_title),
        sheetContent = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                InfoSection(
                    title = stringResource(R.string.finance_info_loan_title),
                    body = stringResource(R.string.finance_info_loan_body),
                )
                InfoSection(
                    title = stringResource(R.string.finance_info_savings_title),
                    body = stringResource(R.string.finance_info_savings_body),
                )
                InfoSection(
                    title = stringResource(R.string.finance_info_decision_title),
                    body = stringResource(R.string.finance_info_decision_body),
                )
                Text(
                    text = stringResource(R.string.finance_disclaimer),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
                )
            }
        },
    )
}

@Composable
private fun InfoSection(
    title: String,
    body: String,
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        style = GlassStyle.Thin,
        shape = AutoCornersShape(16.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ScheduleHeaderBar(
    content: @Composable RowScope.() -> Unit,
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        style = GlassStyle.Medium,
        shape = AutoCornersShape(12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

@Composable
private fun ScheduleDataRow(
    highlighted: Boolean,
    content: @Composable RowScope.() -> Unit,
) {
    if (highlighted) {
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            style = GlassStyle.Thin,
            shape = AutoCornersShape(10.dp),
            borderWidth = 0.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = content,
            )
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

@Composable
private fun RowScope.HeaderCell(text: String, weight: Float) {
    Text(
        text = text,
        modifier = Modifier.weight(weight),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun RowScope.DataCell(
    text: String,
    weight: Float,
    fontWeight: FontWeight = FontWeight.Normal,
) {
    Text(
        text = text,
        modifier = Modifier.weight(weight),
        style = MaterialTheme.typography.bodySmall,
        fontWeight = fontWeight,
        textAlign = TextAlign.Center,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}
