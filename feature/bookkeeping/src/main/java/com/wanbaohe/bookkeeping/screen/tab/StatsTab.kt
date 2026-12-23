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
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.model.money.AppCurrency
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBarChart
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePieChart
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTrendingDown
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTrendingUp
import com.wanbaohe.base.ui.picker.ChineseDateRangePickerDialog
import com.wanbaohe.bookkeeping.R
import com.wanbaohe.bookkeeping.component.BookkeepingComponent
import com.wanbaohe.bookkeeping.model.BookkeepingRecentPreset
import com.wanbaohe.bookkeeping.model.BookkeepingTimeFilter
import com.wanbaohe.bookkeeping.model.CategoryBreakdownUi
import com.wanbaohe.bookkeeping.model.dateRange
import com.wanbaohe.bookkeeping.model.displayLabel
import com.wanbaohe.bookkeeping.model.rememberBookkeepingTimePresets
import com.wanbaohe.bookkeeping.model.selectedPresetKey
import com.wanbaohe.bookkeeping.screen.component.SplitAmountText
import com.wanbaohe.bookkeeping.screen.util.centsText
import com.wanbaohe.core.ui.widget.charts.CompareBarChart
import com.wanbaohe.core.ui.widget.charts.DonutChartSlice
import com.wanbaohe.core.ui.widget.charts.DonutExpenseChart
import com.wanbaohe.core.ui.widget.enhanced.EnhancedTimeFilterBar
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import java.time.LocalDate

// ─────────────────────────────────────────────────────────────────────────────
// 协调低饱和图表色板（基于主题主/次/第三色线性插值，避免明度跳跃）
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun chartPalette(): List<Color> {
    val s = MaterialTheme.colorScheme
    return remember(s.primary, s.secondary, s.tertiary, s.surfaceContainerHighest) {
        val base1 = s.primary
        val base2 = s.tertiary
        val base3 = s.secondary
        val neutral = s.surfaceContainerHighest
        listOf(
            base1,
            base2,
            base3,
            lerp(base1, base2, 0.5f),
            lerp(base2, base3, 0.5f),
            lerp(base3, base1, 0.5f),
            lerp(base1, neutral, 0.35f),
            lerp(base2, neutral, 0.35f),
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 统计 Tab 入口
// ─────────────────────────────────────────────────────────────────────────────

@Composable
internal fun StatsTab(
    component: BookkeepingComponent,
    modifier: Modifier = Modifier,
) {
    val uiState by component.uiState.collectAsState()
    val palette = chartPalette()
    val timeFilter = uiState.timeFilter

    var showDateRangePicker by remember { mutableStateOf(false) }
    // 0 = 支出, 1 = 入账
    var selectedMode by remember { mutableIntStateOf(0) }
    var selectedSliceIndex by remember(selectedMode, uiState.breakdowns, uiState.incomeBreakdowns) {
        mutableStateOf<Int?>(null)
    }

    val activeBreakdowns = if (selectedMode == 0) uiState.breakdowns else uiState.incomeBreakdowns
    val activeTotalCents = if (selectedMode == 0) uiState.summary.expenseCents else uiState.summary.incomeCents
    val activeLabel = stringResource(
        if (selectedMode == 0) R.string.bookkeeping_total_expense
        else R.string.bookkeeping_total_income
    )

    val donutSlices = remember(activeBreakdowns, palette) {
        activeBreakdowns.map { item ->
            DonutChartSlice(
                value = item.amountCents.toFloat().coerceAtLeast(0f),
                color = palette[item.colorIndex % palette.size],
                label = item.name,
            )
        }
    }

    val selectedBreakdown = selectedSliceIndex?.let { activeBreakdowns.getOrNull(it) }
    val centerLabel = selectedBreakdown?.name ?: activeLabel
    val centerValue = centsText(selectedBreakdown?.amountCents ?: activeTotalCents, uiState.currency)

    val listState = rememberLazyListState(
        cacheWindow = LazyLayoutCacheWindow(ahead = 120.dp, behind = 120.dp)
    )

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = OneBoxDesignSystem.screenPadding,
            end = OneBoxDesignSystem.screenPadding,
            top = 10.dp,
            bottom = 80.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "stats_time_filter", contentType = "filter") {
            EnhancedTimeFilterBar(
                customRangeLabel = timeFilter.dateRange().displayLabel(),
                isCustomRangeSelected = timeFilter is BookkeepingTimeFilter.Custom,
                onCustomRangeClick = { showDateRangePicker = true },
                presets = rememberBookkeepingTimePresets(),
                selectedPresetKey = timeFilter.selectedPresetKey,
                onPresetSelected = { preset ->
                    component.setTimeFilter(
                        BookkeepingTimeFilter.Recent(
                            BookkeepingRecentPreset.valueOf(preset.key)
                        )
                    )
                },
            )
        }

        item(key = "stats_summary", contentType = "summary") {
            StatsSummaryHero(
                expenseCents = uiState.summary.expenseCents,
                incomeCents = uiState.summary.incomeCents,
                currency = uiState.currency,
            )
        }

        item(key = "stats_donut_stage", contentType = "donut") {
            StatsSectionCard(
                title = stringResource(
                    if (selectedMode == 0) R.string.bookkeeping_stats_category
                    else R.string.bookkeeping_income_composition
                ),
                icon = Icons.Outlined.LinePieChart,
                trailing = {
                    CompactModeToggle(
                        selectedIndex = selectedMode,
                        onSelect = { selectedMode = it },
                    )
                },
            ) {
                if (donutSlices.isEmpty()) {
                    EmptyChartHint(
                        text = stringResource(
                            if (selectedMode == 0) R.string.bookkeeping_empty_expense_chart
                            else R.string.bookkeeping_empty_income_chart
                        )
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        DonutExpenseChart(
                            slices = donutSlices,
                            centerLabel = centerLabel,
                            centerText = centerValue,
                            chartSize = 200.dp,
                            strokeWidth = 24.dp,
                            sliceGapDegrees = 2.5f,
                            selectedIndex = selectedSliceIndex,
                            onSliceSelected = { selectedSliceIndex = it },
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    DonutLegend(
                        breakdowns = activeBreakdowns,
                        palette = palette,
                        currency = uiState.currency,
                        selectedIndex = selectedSliceIndex,
                        onSelect = { idx ->
                            selectedSliceIndex = if (selectedSliceIndex == idx) null else idx
                        },
                    )
                }
            }
        }

        if (activeBreakdowns.isNotEmpty()) {
            item(key = "stats_rank", contentType = "rank") {
                StatsSectionCard(
                    title = stringResource(R.string.bookkeeping_category_rank),
                    icon = if (selectedMode == 0) Icons.Outlined.LineTrendingDown else Icons.Outlined.LineTrendingUp,
                ) {
                    activeBreakdowns.forEachIndexed { index, item ->
                        if (index > 0) {
                            Spacer(modifier = Modifier.height(10.dp))
                        }
                        RankRow(
                            rank = index + 1,
                            item = item,
                            color = palette[item.colorIndex % palette.size],
                            currency = uiState.currency,
                        )
                    }
                }
            }
        }

        if (uiState.dailyBars.isNotEmpty()) {
            item(key = "stats_daily_bars", contentType = "bars") {
                StatsSectionCard(
                    title = stringResource(R.string.bookkeeping_stats_daily),
                    icon = Icons.Outlined.LineBarChart,
                ) {
                    CompareBarChart(
                        entries = uiState.dailyBars,
                        barColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.fillMaxWidth(),
                        showAverageLine = true,
                    )
                }
            }
        }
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
// 区间收支总览（统一 GlassStyle.Regular，修复原图标同色 Bug）
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun StatsSummaryHero(
    expenseCents: Long,
    incomeCents: Long,
    currency: AppCurrency,
) {
    val netCents = incomeCents - expenseCents

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = ThemeCorners(OneBoxDesignSystem.largeRadius),
        style = GlassStyle.Regular,
        borderWidth = 0.dp,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SummarySubMetric(
                    modifier = Modifier.weight(1f),
                    label = stringResource(R.string.bookkeeping_total_expense),
                    value = centsText(expenseCents, currency),
                    icon = Icons.Outlined.LineTrendingDown,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                SummarySubMetric(
                    modifier = Modifier.weight(1f),
                    label = stringResource(R.string.bookkeeping_total_income),
                    value = centsText(incomeCents, currency),
                    icon = Icons.Outlined.LineTrendingUp,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
    }
}

@Composable
private fun SummarySubMetric(
    modifier: Modifier = Modifier,
    label: String,
    value: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
) {
    Row(
        modifier = modifier
            .clip(ThemeCorners(OneBoxDesignSystem.mediumRadius))
            .background(containerColor)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(18.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                ),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CompactModeToggle(
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    val shape = ThemeCorners(99.dp)
    Row(
        modifier = Modifier
            .glassBackground(
                style = GlassStyle.Thin,
                shape = shape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                borderWidth = 0.dp,
            )
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        listOf(
            stringResource(R.string.bookkeeping_expense),
            stringResource(R.string.bookkeeping_income),
        ).forEachIndexed { index, label ->
            val selected = index == selectedIndex
            val bg = if (selected) {
                if (index == 0) MaterialTheme.colorScheme.secondaryContainer
                else MaterialTheme.colorScheme.primaryContainer
            } else {
                Color.Transparent
            }
            val fg = if (selected) {
                if (index == 0) MaterialTheme.colorScheme.onSecondaryContainer
                else MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
            Box(
                modifier = Modifier
                    .clip(shape)
                    .background(bg)
                    .clickable { onSelect(index) }
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = fg,
                    maxLines = 1,
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 通用区块卡片容器（GlassStyle.Regular + surfaceContainer）
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun StatsSectionCard(
    title: String,
    icon: ImageVector,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
        borderWidth = 0.dp,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        style = GlassStyle.Regular,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmallEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                trailing?.invoke()
            }
            content()
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 可交互甜甜圈图例
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun DonutLegend(
    breakdowns: List<CategoryBreakdownUi>,
    palette: List<Color>,
    currency: AppCurrency,
    selectedIndex: Int?,
    onSelect: (Int) -> Unit,
) {
    val hasSelection = selectedIndex != null
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        breakdowns.forEachIndexed { index, item ->
            val color = palette[item.colorIndex % palette.size]
            val isSelected = selectedIndex == index
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(ThemeCorners(OneBoxDesignSystem.smallRadius))
                    .background(
                        if (isSelected) MaterialTheme.colorScheme.surfaceContainerHigh
                        else Color.Transparent
                    )
                    .clickable { onSelect(index) }
                    .alpha(if (hasSelection && !isSelected) 0.5f else 1f)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(color)
                )
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = centsText(item.amountCents, currency),
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${(item.progress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum",
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(36.dp),
                    textAlign = TextAlign.End,
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 极简分类排行行（等宽序号 + 细圆角进度条）
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun RankRow(
    rank: Int,
    item: CategoryBreakdownUi,
    color: Color,
    currency: AppCurrency,
) {
    val animatedProgress by animateFloatAsState(
        targetValue = item.progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 500),
        label = "progress_$rank",
    )

    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = rank.toString().padStart(2, '0'),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                ),
                color = if (rank <= 3) color else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(22.dp),
            )
            Text(
                text = item.name,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = centsText(item.amountCents, currency),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "${(item.progress * 100).toInt()}%",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFeatureSettings = "tnum",
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(36.dp),
                textAlign = TextAlign.End,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(ThemeCorners(99.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedProgress)
                    .fillMaxHeight()
                    .clip(ThemeCorners(99.dp))
                    .background(color),
            )
        }
    }
}

@Composable
private fun EmptyChartHint(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(140.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
