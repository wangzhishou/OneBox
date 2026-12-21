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

package com.wanbaohe.loancalculator

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.storage.AppSharedStorage
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAccountBalance
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAutoFix
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCompareArrows
import com.t8rin.imagetoolbox.core.resources.icons.line.LineInfo
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePiggybank
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRestartAlt
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.navigation.BottomNavItem
import com.wanbaohe.core.ui.widget.navigation.BottomNavigationBar
import com.wanbaohe.loancalculator.ui.common.FinanceInfoSheet
import com.wanbaohe.loancalculator.ui.common.LoanScheduleSheet
import com.wanbaohe.loancalculator.ui.common.SavingsScheduleSheet
import com.wanbaohe.loancalculator.ui.decision.decisionTabItems
import com.wanbaohe.loancalculator.ui.loan.loanTabItems
import com.wanbaohe.loancalculator.ui.savings.savingsTabItems
import com.wanbaohe.loancalculator.viewmodel.FinanceCalculatorViewModel
import com.wanbaohe.loancalculator.viewmodel.FinanceTab
import kotlinx.coroutines.launch

/**
 * 财务计算器入口（整合贷款、储蓄与决策对比）。
 * 保持 [LoanCalculatorScreen] 入口名与签名不变，无缝兼容现有路由与 DeepLink。
 */
@Composable
fun LoanCalculatorScreen(
    onGoBack: () -> Unit,
    viewModel: FinanceCalculatorViewModel = viewModel(),
) {
    val currency by AppSharedStorage.currency.collectAsState()
    val listState = rememberLazyListState()
    val cacheWindow = remember { LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 0.3f) }
    val scope = rememberCoroutineScope()

    var showMoreMenu by remember { mutableStateOf(false) }
    var showLoanSchedule by remember { mutableStateOf(false) }
    var showSavingsSchedule by remember { mutableStateOf(false) }
    var showInfoSheet by remember { mutableStateOf(false) }

    val loanLabel = stringResource(FinanceTab.LOAN.labelRes)
    val savingsLabel = stringResource(FinanceTab.SAVINGS.labelRes)
    val decisionLabel = stringResource(FinanceTab.DECISION.labelRes)
    val loanContainer = MaterialTheme.colorScheme.primaryContainer
    val savingsContainer = MaterialTheme.colorScheme.secondaryContainer
    val decisionContainer = MaterialTheme.colorScheme.tertiaryContainer
    val navItems = remember(
        loanLabel,
        savingsLabel,
        decisionLabel,
        loanContainer,
        savingsContainer,
        decisionContainer,
    ) {
        listOf(
            BottomNavItem(
                id = FinanceTab.LOAN.name,
                label = loanLabel,
                icon = Icons.Outlined.LineAccountBalance,
                selectedContainerColor = loanContainer,
            ),
            BottomNavItem(
                id = FinanceTab.SAVINGS.name,
                label = savingsLabel,
                icon = Icons.Outlined.LinePiggybank,
                selectedContainerColor = savingsContainer,
            ),
            BottomNavItem(
                id = FinanceTab.DECISION.name,
                label = decisionLabel,
                icon = Icons.Outlined.LineCompareArrows,
                selectedContainerColor = decisionContainer,
            ),
        )
    }

    BaseScreen(
        title = stringResource(R.string.finance_calc_title),
        onGoBack = onGoBack,
        showNavigationBarsPadding = false,
        consumeImeInsets = false,
        onTitleClick = {
            scope.launch { listState.animateScrollToItem(0) }
        },
        actions = {
            Box {
                GlassIconButton(onClick = { showMoreMenu = true }) {
                    Icon(
                        imageVector = Icons.Outlined.LineMore,
                        contentDescription = stringResource(R.string.finance_menu_more),
                    )
                }
                EnhancedDropdownMenu(
                    expanded = showMoreMenu,
                    onDismissRequest = { showMoreMenu = false },
                ) {
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.LineAutoFix,
                                contentDescription = null,
                            )
                        },
                        text = { Text(stringResource(R.string.finance_fill_sample)) },
                        onClick = {
                            showMoreMenu = false
                            viewModel.fillSampleForCurrentTab()
                        },
                    )
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.LineRestartAlt,
                                contentDescription = null,
                            )
                        },
                        text = { Text(stringResource(R.string.finance_reset_current)) },
                        onClick = {
                            showMoreMenu = false
                            viewModel.resetCurrentTab()
                        },
                    )
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.LineInfo,
                                contentDescription = null,
                            )
                        },
                        text = { Text(stringResource(R.string.finance_info_title)) },
                        onClick = {
                            showMoreMenu = false
                            showInfoSheet = true
                        },
                    )
                }
            }
        },
        bottomBar = {
            BottomNavigationBar(
                items = navItems,
                selectedItemId = viewModel.activeTab.name,
                onItemClick = { item ->
                    val target = FinanceTab.entries.firstOrNull { it.name == item.id } ?: return@BottomNavigationBar
                    if (viewModel.activeTab != target) {
                        viewModel.activeTab = target
                        scope.launch { listState.scrollToItem(0) }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        },
    ) {
        LazyColumn(
            state = listState,
            cacheWindow = cacheWindow,
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (viewModel.activeTab) {
                FinanceTab.LOAN -> loanTabItems(
                    viewModel = viewModel,
                    currency = currency,
                    onOpenSchedule = { showLoanSchedule = true },
                    onTransferToPrepay = {
                        viewModel.transferLoanToPrepayDecision(currency)
                        scope.launch { listState.scrollToItem(0) }
                    },
                )

                FinanceTab.SAVINGS -> savingsTabItems(
                    viewModel = viewModel,
                    currency = currency,
                    onOpenSchedule = { showSavingsSchedule = true },
                    onTransferToLoan = {
                        viewModel.transferSavingsToLoan(currency)
                        scope.launch { listState.scrollToItem(0) }
                    },
                )

                FinanceTab.DECISION -> decisionTabItems(
                    viewModel = viewModel,
                    currency = currency,
                )
            }
        }
    }

    val loanSchedule = viewModel.loanResult?.schedule.orEmpty()
    LoanScheduleSheet(
        visible = showLoanSchedule && loanSchedule.isNotEmpty(),
        items = loanSchedule,
        currency = currency,
        onDismiss = { showLoanSchedule = false },
    )

    val savingsSchedule = viewModel.savingsResult?.schedule.orEmpty()
    SavingsScheduleSheet(
        visible = showSavingsSchedule && savingsSchedule.isNotEmpty(),
        items = savingsSchedule,
        currency = currency,
        onDismiss = { showSavingsSchedule = false },
    )

    FinanceInfoSheet(
        visible = showInfoSheet,
        onDismiss = { showInfoSheet = false },
    )
}

@Preview(showBackground = true)
@Composable
private fun PreviewLoanCalculatorScreen() {
    LoanCalculatorScreen(onGoBack = {})
}
