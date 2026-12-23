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

package com.wanbaohe.bookkeeping.screen.tab

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.model.money.AppCurrency
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.Delete
import com.t8rin.imagetoolbox.core.resources.icons.Edit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAutoFix
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBookkeeping
import com.wanbaohe.base.ui.empty.EmptyStateGuide
import com.wanbaohe.base.ui.empty.EmptyStateGuideAction
import com.wanbaohe.base.ui.picker.ChineseDateRangePickerDialog
import com.wanbaohe.bookkeeping.R
import com.wanbaohe.bookkeeping.component.BookkeepingComponent
import com.wanbaohe.bookkeeping.model.BookkeepingRecentPreset
import com.wanbaohe.bookkeeping.model.BookkeepingRecordType
import com.wanbaohe.bookkeeping.model.BookkeepingRecordUi
import com.wanbaohe.bookkeeping.model.BookkeepingTimeFilter
import com.wanbaohe.bookkeeping.model.dateRange
import com.wanbaohe.bookkeeping.model.displayLabel
import com.wanbaohe.bookkeeping.model.rememberBookkeepingTimePresets
import com.wanbaohe.bookkeeping.model.selectedPresetKey
import com.wanbaohe.bookkeeping.screen.component.PrimaryTypeChip
import com.wanbaohe.bookkeeping.screen.component.SplitAmountText
import com.wanbaohe.bookkeeping.screen.sheet.CategoryPickerSheet
import com.wanbaohe.bookkeeping.screen.util.bookkeepingCategoryIcon
import com.wanbaohe.bookkeeping.screen.util.centsText
import com.wanbaohe.bookkeeping.screen.util.recordLineSubtitle
import com.wanbaohe.bookkeeping.screen.util.signedAmount
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.enhanced.EnhancedTimeFilterBar
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import java.time.LocalDate

// ─────────────────────────────────────────────────────────────────────────────
// 分类筛选与分组模型
// ─────────────────────────────────────────────────────────────────────────────

private sealed class DetailFilter {
    data object All : DetailFilter()
    data class ByCategory(val id: String, val name: String) : DetailFilter()
}

private data class DetailSummaryUi(
    val expenseCents: Long = 0L,
    val incomeCents: Long = 0L,
)

private data class DaySectionCardUi(
    val date: LocalDate,
    val expenseCents: Long,
    val incomeCents: Long,
    val records: List<BookkeepingRecordUi>,
)

// ─────────────────────────────────────────────────────────────────────────────
// 明细 Tab 入口
// ─────────────────────────────────────────────────────────────────────────────

@Composable
internal fun DetailTab(
    component: BookkeepingComponent,
    modifier: Modifier = Modifier,
) {
    val allCategories by component.allCategoriesFlow.collectAsState()
    val allRecords by component.allRecordsFlow.collectAsState()
    val uiState by component.uiState.collectAsState()
    val timeFilter = uiState.timeFilter

    var detailFilter by remember { mutableStateOf<DetailFilter>(DetailFilter.All) }
    var showCategoryPicker by remember { mutableStateOf(false) }
    var showDateRangePicker by remember { mutableStateOf(false) }
    var pendingDeleteRecordId by remember { mutableStateOf<String?>(null) }

    val rangeRecords = remember(allRecords, timeFilter) {
        allRecords.filterBy(timeFilter)
    }

    val filteredRecords = remember(rangeRecords, detailFilter) {
        when (val f = detailFilter) {
            is DetailFilter.All -> rangeRecords
            is DetailFilter.ByCategory -> rangeRecords.filter { it.categoryId == f.id }
        }
    }

    val rangeSummary = remember(filteredRecords) { filteredRecords.toSummary() }
    val daySections = remember(filteredRecords) { filteredRecords.toDaySectionCards() }

    val chipLabel = when (val f = detailFilter) {
        is DetailFilter.All -> stringResource(R.string.bookkeeping_filter_all)
        is DetailFilter.ByCategory -> f.name
    }

    val listState = rememberLazyListState(
        cacheWindow = LazyLayoutCacheWindow(ahead = 120.dp, behind = 120.dp)
    )

    LazyColumn(
        state = listState,
        modifier = modifier
            .padding(horizontal = OneBoxDesignSystem.screenPadding)
            .fillMaxSize(),
        contentPadding = PaddingValues(top = 10.dp, bottom = 56.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "detail_hero", contentType = "hero") {
            DetailHeroSummaryCard(
                summary = rangeSummary,
                currency = uiState.currency,
                onAiAssistClick = component::navigateToAiAssist,
            )
        }

        item(key = "detail_filters", contentType = "filters") {
            DetailFilterHeader(
                timeFilter = timeFilter,
                chipLabel = chipLabel,
                onChipClick = { showCategoryPicker = true },
                onCustomRangeClick = { showDateRangePicker = true },
                onTimeFilterChange = component::setTimeFilter,
            )
        }

        if (daySections.isEmpty()) {
            item(key = "detail_empty", contentType = "empty") {
                if (allRecords.isEmpty()) {
                    EmptyStateGuide(
                        icon = Icons.Outlined.LineBookkeeping,
                        title = stringResource(R.string.bookkeeping_empty_title),
                        description = stringResource(R.string.bookkeeping_empty_description),
                        actions = listOf(
                            EmptyStateGuideAction(
                                icon = Icons.Outlined.Edit,
                                title = stringResource(R.string.bookkeeping_add_manually),
                                onClick = component::navigateToAddRecord,
                            ),
                            EmptyStateGuideAction(
                                icon = Icons.Outlined.LineAutoFix,
                                title = stringResource(R.string.bookkeeping_add_with_ai),
                                onClick = component::navigateToAiAssist,
                            ),
                        ),
                        footerHint = stringResource(R.string.bookkeeping_created_content_hint),
                        modifier = Modifier.fillParentMaxHeight(0.68f),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.bookkeeping_no_records),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items(
                items = daySections,
                key = { section -> section.date.toString() },
                contentType = { "day_section" },
            ) { section ->
                DaySectionCard(
                    section = section,
                    currency = uiState.currency,
                    onDeleteRecord = { recordId -> pendingDeleteRecordId = recordId },
                    onEditRecord = { recordId ->
                        component.onNavigate(
                            Screen.Bookkeeping(
                                Screen.Bookkeeping.Type.AddRecord(
                                    editingRecordId = recordId
                                )
                            )
                        )
                    },
                )
            }
        }
    }

    pendingDeleteRecordId?.let { recordId ->
        EnhancedAlertDialog(
            visible = true,
            containerColor = AppTheme.colors.getContainerSurfaceColor(),
            enableGlass = true,
            onDismissRequest = { pendingDeleteRecordId = null },
            title = { Text(text = stringResource(R.string.bookkeeping_delete_confirm_title)) },
            text = { Text(text = stringResource(R.string.bookkeeping_delete_confirm_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        component.removeRecord(recordId)
                        pendingDeleteRecordId = null
                    }
                ) {
                    Text(
                        text = stringResource(R.string.bookkeeping_confirm),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteRecordId = null }) {
                    Text(text = stringResource(R.string.bookkeeping_cancel))
                }
            },
        )
    }

    if (showCategoryPicker) {
        CategoryPickerSheet(
            title = stringResource(R.string.bookkeeping_filter_title),
            grouped = allCategories,
            onSelectAll = {
                detailFilter = DetailFilter.All
                showCategoryPicker = false
            },
            onSelectCategory = { id, name ->
                detailFilter = DetailFilter.ByCategory(id = id, name = name)
                showCategoryPicker = false
            },
            onDismiss = { showCategoryPicker = false },
        )
    }

    if (showDateRangePicker) {
        val currentRange = timeFilter.dateRange()
        ChineseDateRangePickerDialog(
            initialStartDate = currentRange.startDate,
            initialEndDate = currentRange.endDate,
            maxDate = LocalDate.now(),
            onDateRangeSelected = { start, end ->
                component.setTimeFilter(BookkeepingTimeFilter.Custom(startDate = start, endDate = end))
                showDateRangePicker = false
            },
            onDismiss = { showDateRangePicker = false },
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 首屏 Hero 收支摘要卡
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun DetailHeroSummaryCard(
    summary: DetailSummaryUi,
    currency: AppCurrency,
    onAiAssistClick: () -> Unit,
) {
    val netCents = summary.incomeCents - summary.expenseCents
    val totalFlow = (summary.expenseCents + summary.incomeCents).coerceAtLeast(1L)
    val expenseRatio = (summary.expenseCents.toFloat() / totalFlow.toFloat()).coerceIn(0f, 1f)
    val hasFlow = summary.expenseCents > 0L || summary.incomeCents > 0L

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = ThemeCorners(OneBoxDesignSystem.largeRadius),
        style = GlassStyle.Regular,
        borderWidth = 0.dp,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.bookkeeping_current_balance),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    SplitAmountText(
                        cents = netCents,
                        currency = currency,
                        integerFontSize = MaterialTheme.typography.headlineLarge.fontSize,
                        secondaryFontSize = MaterialTheme.typography.titleMedium.fontSize,
                        color = MaterialTheme.colorScheme.onSurface,
                        secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                GlassIconButton(onClick = onAiAssistClick) {
                    Icon(
                        imageVector = Icons.Outlined.LineAutoFix,
                        contentDescription = stringResource(R.string.bookkeeping_add_with_ai),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            if (hasFlow) {
                val animatedRatio by animateFloatAsState(
                    targetValue = expenseRatio,
                    label = "hero_expense_ratio",
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(ThemeCorners(99.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                ) {
                    if (animatedRatio > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animatedRatio)
                                .fillMaxHeight()
                                .clip(ThemeCorners(99.dp))
                                .background(MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.72f)),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                HeroFlowItem(
                    modifier = Modifier.weight(1f),
                    label = stringResource(R.string.bookkeeping_total_expense),
                    value = centsText(summary.expenseCents, currency),
                    dotColor = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.75f),
                )
                HeroFlowItem(
                    modifier = Modifier.weight(1f),
                    label = stringResource(R.string.bookkeeping_total_income),
                    value = centsText(summary.incomeCents, currency),
                    dotColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                )
            }
        }
    }
}

@Composable
private fun HeroFlowItem(
    modifier: Modifier = Modifier,
    label: String,
    value: String,
    dotColor: androidx.compose.ui.graphics.Color,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(ThemeCorners(99.dp))
                    .background(dotColor),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 筛选条
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun DetailFilterHeader(
    timeFilter: BookkeepingTimeFilter,
    chipLabel: String,
    onChipClick: () -> Unit,
    onCustomRangeClick: () -> Unit,
    onTimeFilterChange: (BookkeepingTimeFilter) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PrimaryTypeChip(text = chipLabel, onClick = onChipClick)

        EnhancedTimeFilterBar(
            customRangeLabel = timeFilter.dateRange().displayLabel(),
            isCustomRangeSelected = timeFilter is BookkeepingTimeFilter.Custom,
            onCustomRangeClick = onCustomRangeClick,
            presets = rememberBookkeepingTimePresets(),
            selectedPresetKey = timeFilter.selectedPresetKey,
            onPresetSelected = { preset ->
                onTimeFilterChange(
                    BookkeepingTimeFilter.Recent(
                        BookkeepingRecentPreset.valueOf(preset.key)
                    )
                )
            },
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 合并式日账单组（一张玻璃卡片收纳当日全部流水）
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun DaySectionCard(
    section: DaySectionCardUi,
    onDeleteRecord: (String) -> Unit,
    onEditRecord: (String) -> Unit,
    currency: AppCurrency,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = section.date.inlineDayHeader(),
                style = MaterialTheme.typography.titleSmallEmphasized,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (section.expenseCents > 0L) {
                    Text(
                        text = "${stringResource(R.string.bookkeeping_expense_short)} ${centsText(section.expenseCents, currency)}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFeatureSettings = "tnum",
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (section.incomeCents > 0L) {
                    Text(
                        text = "${stringResource(R.string.bookkeeping_income_short)} +${centsText(section.incomeCents, currency)}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFeatureSettings = "tnum",
                        ),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }

        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
            style = GlassStyle.Regular,
            borderWidth = 0.dp,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
            ),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                section.records.forEachIndexed { index, record ->
                    RecordItemRow(
                        record = record,
                        currency = currency,
                        onDelete = { onDeleteRecord(record.id) },
                        onEdit = { onEditRecord(record.id) },
                    )
                    if (index < section.records.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 64.dp, end = 14.dp),
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                        )
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 单条账单行（整行点击编辑，左滑删除，无多余编辑按钮）
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun RecordItemRow(
    record: BookkeepingRecordUi,
    onDelete: () -> Unit,
    onEdit: () -> Unit,
    currency: AppCurrency,
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onDelete()
            }
            false
        },
    )

    val (badgeBg, badgeFg) = when (record.type) {
        BookkeepingRecordType.EXPENSE ->
            MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        BookkeepingRecordType.INCOME ->
            MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        BookkeepingRecordType.EXCLUDED ->
            MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
    }

    val amountColor = when (record.type) {
        BookkeepingRecordType.INCOME -> MaterialTheme.colorScheme.onPrimaryContainer
        BookkeepingRecordType.EXCLUDED -> MaterialTheme.colorScheme.onSurfaceVariant
        BookkeepingRecordType.EXPENSE -> MaterialTheme.colorScheme.onSurface
    }

    SwipeToDismissBox(
        modifier = Modifier.fillMaxWidth(),
        state = dismissState,
        backgroundContent = {
            val isSwipingToDelete = dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart
            val alpha by animateFloatAsState(
                targetValue = if (isSwipingToDelete) 1f else 0f,
                label = "swipe_bg",
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = alpha * 0.85f))
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                if (isSwipingToDelete) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = stringResource(R.string.bookkeeping_swipe_delete),
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        },
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onEdit)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(ThemeCorners(OneBoxDesignSystem.smallRadius))
                    .background(badgeBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = bookkeepingCategoryIcon(record.categoryIconKey),
                    contentDescription = null,
                    tint = badgeFg,
                    modifier = Modifier.size(20.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = record.categoryName,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.Medium,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = recordLineSubtitle(record),
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFeatureSettings = "tnum",
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Text(
                text = signedAmount(record, currency),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = if (record.type == BookkeepingRecordType.EXCLUDED) {
                        FontWeight.Medium
                    } else {
                        FontWeight.SemiBold
                    },
                    fontFeatureSettings = "tnum",
                ),
                color = amountColor,
                maxLines = 1,
            )
        }
    }
}

private fun List<BookkeepingRecordUi>.filterBy(timeFilter: BookkeepingTimeFilter): List<BookkeepingRecordUi> {
    val range = timeFilter.dateRange()
    return this.filter { record ->
        record.happenedDate in range.startDate..range.endDate
    }.sortedByDescending { it.happenedAt }
}

private fun List<BookkeepingRecordUi>.toSummary(): DetailSummaryUi {
    return fold(DetailSummaryUi()) { acc, record ->
        when (record.type) {
            BookkeepingRecordType.EXPENSE -> acc.copy(expenseCents = acc.expenseCents + record.amountCents)
            BookkeepingRecordType.INCOME -> acc.copy(incomeCents = acc.incomeCents + record.amountCents)
            BookkeepingRecordType.EXCLUDED -> acc
        }
    }
}

private fun List<BookkeepingRecordUi>.toDaySectionCards(): List<DaySectionCardUi> {
    return groupBy { it.happenedDate }
        .toSortedMap(compareByDescending { it })
        .map { (date, records) ->
            val sortedRecords = records.sortedByDescending { it.happenedAt }
            val summary = sortedRecords.toSummary()
            DaySectionCardUi(
                date = date,
                expenseCents = summary.expenseCents,
                incomeCents = summary.incomeCents,
                records = sortedRecords,
            )
        }
}

@Composable
private fun LocalDate.dayLabel(today: LocalDate = LocalDate.now()): String {
    return when (this) {
        today -> stringResource(R.string.bookkeeping_day_today)
        today.minusDays(1) -> stringResource(R.string.bookkeeping_day_yesterday)
        else -> when (dayOfWeek) {
            java.time.DayOfWeek.MONDAY -> stringResource(R.string.bookkeeping_day_monday)
            java.time.DayOfWeek.TUESDAY -> stringResource(R.string.bookkeeping_day_tuesday)
            java.time.DayOfWeek.WEDNESDAY -> stringResource(R.string.bookkeeping_day_wednesday)
            java.time.DayOfWeek.THURSDAY -> stringResource(R.string.bookkeeping_day_thursday)
            java.time.DayOfWeek.FRIDAY -> stringResource(R.string.bookkeeping_day_friday)
            java.time.DayOfWeek.SATURDAY -> stringResource(R.string.bookkeeping_day_saturday)
            java.time.DayOfWeek.SUNDAY -> stringResource(R.string.bookkeeping_day_sunday)
        }
    }
}

@Composable
private fun LocalDate.inlineDayHeader(): String {
    return stringResource(
        R.string.bookkeeping_day_header_inline,
        stringResource(R.string.bookkeeping_day_month_day, monthValue, dayOfMonth),
        dayLabel(),
    )
}
