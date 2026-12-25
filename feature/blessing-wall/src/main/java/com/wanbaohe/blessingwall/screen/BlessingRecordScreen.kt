/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.blessingwall.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.model.remote.BlessingWallTabText
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineArrowDropDown
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronLeft
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronRight
import com.wanbaohe.base.ui.calendar.ChineseWeekdayHeader
import com.wanbaohe.base.ui.calendar.MonthCalendarGrid
import com.wanbaohe.base.ui.picker.ChineseYearMonthPickerDialog
import com.wanbaohe.blessingwall.R
import com.wanbaohe.blessingwall.artwork.BlessingArtworkThumbnail
import com.wanbaohe.blessingwall.component.BlessingRecordComponent
import com.wanbaohe.blessingwall.model.BlessingCalendarDayLabel
import com.wanbaohe.blessingwall.model.BlessingTabCustomization
import com.wanbaohe.blessingwall.model.BlessingThemeRegistry
import com.wanbaohe.blessingwall.model.BlessingType
import com.wanbaohe.blessingwall.model.DailyBlessingRecord
import com.wanbaohe.blessingwall.model.resolveTabText
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun BlessingRecordScreen(component: BlessingRecordComponent) {
    val uiState by component.uiState.collectAsState()
    val dailyTotals = remember(uiState.monthRecords) {
        uiState.monthRecords.associate { it.date to it.total }
    }
    val monthStats = remember(uiState.monthRecords) {
        computeMonthStats(uiState.monthRecords)
    }

    BaseScreen(
        title = stringResource(R.string.blessing_record_title),
        onGoBack = component.onGoBack,
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 720.dp
            val horizontalPad = AppTheme.dimens.pageHorizontal
            val gap = AppTheme.dimens.contentGap

            if (isWide) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = horizontalPad, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                ) {
                    Column(
                        modifier = Modifier
                            .width(380.dp)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(gap),
                    ) {
                        MonthlySummaryStrip(stats = monthStats)
                        CalendarCard(
                            currentYearMonth = uiState.currentYearMonth,
                            selectedDate = uiState.selectedDate,
                            dailyTotals = dailyTotals,
                            calendarDayLabels = uiState.calendarDayLabels,
                            onPreviousMonth = component::previousMonth,
                            onNextMonth = component::nextMonth,
                            onMonthSelected = component::selectMonth,
                            onDateSelected = component::onDateSelected,
                        )
                    }

                    RecordJournalList(
                        records = uiState.selectedDayRecords,
                        tabCustomizationsByDate = uiState.tabCustomizationsByDate,
                        remoteTabTexts = uiState.remoteTabTexts,
                        onOpenWall = component::openWall,
                        contentPadding = PaddingValues(bottom = 24.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
            } else {
                val listState = rememberLazyListState()
                val listCacheWindow = remember { LazyLayoutCacheWindow(aheadFraction = 0.6f, behindFraction = 0.3f) }
                LazyColumn(
                    state = listState,
                    cacheWindow = listCacheWindow,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = horizontalPad,
                        end = horizontalPad,
                        top = 12.dp,
                        bottom = 24.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(gap),
                ) {
                    item(key = "month_summary", contentType = "summary") {
                        MonthlySummaryStrip(stats = monthStats)
                    }

                    item(key = "calendar_card", contentType = "calendar") {
                        CalendarCard(
                            currentYearMonth = uiState.currentYearMonth,
                            selectedDate = uiState.selectedDate,
                            dailyTotals = dailyTotals,
                            calendarDayLabels = uiState.calendarDayLabels,
                            onPreviousMonth = component::previousMonth,
                            onNextMonth = component::nextMonth,
                            onMonthSelected = component::selectMonth,
                            onDateSelected = component::onDateSelected,
                        )
                    }

                    item(key = "stats_header", contentType = "header") {
                        Text(
                            text = stringResource(R.string.blessing_daily_stats_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    if (uiState.selectedDayRecords.isEmpty()) {
                        item(key = "empty_state", contentType = "empty") {
                            EmptyRecordNotice()
                        }
                    } else {
                        items(
                            items = uiState.selectedDayRecords,
                            key = { it.date },
                            contentType = { "daily_record" },
                        ) { record ->
                            DailyRecordItem(
                                record = record,
                                customizations = uiState.tabCustomizationsByDate[record.date].orEmpty(),
                                remoteTexts = uiState.remoteTabTexts,
                                onTypeClick = { type -> component.openWall(record.date, type) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecordJournalList(
    records: List<DailyBlessingRecord>,
    tabCustomizationsByDate: Map<String, Map<BlessingType, BlessingTabCustomization>>,
    remoteTabTexts: Map<BlessingType, BlessingWallTabText>,
    onOpenWall: (String, BlessingType) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val listCacheWindow = remember { LazyLayoutCacheWindow(aheadFraction = 0.6f, behindFraction = 0.3f) }
    LazyColumn(
        state = listState,
        cacheWindow = listCacheWindow,
        modifier = modifier,
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "stats_header", contentType = "header") {
            Text(
                text = stringResource(R.string.blessing_daily_stats_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        if (records.isEmpty()) {
            item(key = "empty_state", contentType = "empty") {
                EmptyRecordNotice()
            }
        } else {
            items(
                items = records,
                key = { it.date },
                contentType = { "daily_record" },
            ) { record ->
                DailyRecordItem(
                    record = record,
                    customizations = tabCustomizationsByDate[record.date].orEmpty(),
                    remoteTexts = remoteTabTexts,
                    onTypeClick = { type -> onOpenWall(record.date, type) },
                )
            }
        }
    }
}

@Composable
private fun EmptyRecordNotice() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 36.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.blessing_empty_state),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

private data class MonthBlessingStats(
    val activeDays: Int,
    val totalCount: Int,
    val bestStreak: Int,
)

private fun computeMonthStats(records: List<DailyBlessingRecord>): MonthBlessingStats {
    if (records.isEmpty()) return MonthBlessingStats(0, 0, 0)
    val totalCount = records.sumOf { it.total }
    val activeDates = records
        .mapNotNull { runCatching { LocalDate.parse(it.date) }.getOrNull() }
        .distinct()
        .sorted()
    var best = 0
    var current = 0
    var prev: LocalDate? = null
    for (d in activeDates) {
        current = if (prev != null && prev.plusDays(1) == d) current + 1 else 1
        if (current > best) best = current
        prev = d
    }
    return MonthBlessingStats(
        activeDays = activeDates.size,
        totalCount = totalCount,
        bestStreak = best,
    )
}

@Composable
private fun MonthlySummaryStrip(stats: MonthBlessingStats) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SummaryMetricTile(
            label = stringResource(R.string.blessing_record_month_days),
            value = stringResource(R.string.blessing_record_day_unit, stats.activeDays),
            accent = false,
            modifier = Modifier.weight(1f),
        )
        SummaryMetricTile(
            label = stringResource(R.string.blessing_record_month_total),
            value = stats.totalCount.toString(),
            accent = true,
            modifier = Modifier.weight(1f),
        )
        SummaryMetricTile(
            label = stringResource(R.string.blessing_record_month_streak),
            value = stringResource(R.string.blessing_record_day_unit, stats.bestStreak),
            accent = false,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun SummaryMetricTile(
    label: String,
    value: String,
    accent: Boolean,
    modifier: Modifier = Modifier,
) {
    GlassSurface(
        style = if (accent) GlassStyle.Medium else GlassStyle.Regular,
        color = if (accent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        shape = ThemeCorners(OneBoxDesignSystem.largeRadius),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = if (accent) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (accent) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CalendarCard(
    currentYearMonth: YearMonth,
    selectedDate: String?,
    dailyTotals: Map<String, Int>,
    calendarDayLabels: Map<LocalDate, BlessingCalendarDayLabel>,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onMonthSelected: (YearMonth) -> Unit,
    onDateSelected: (String?) -> Unit,
) {
    val locale = Locale.getDefault()
    val isChineseLocale = locale.language == Locale.CHINESE.language
    val dateFormatter = remember { DateTimeFormatter.ofPattern("yyyy-MM-dd") }
    var showYearMonthPicker by remember { mutableStateOf(false) }
    val selectedLocalDate = remember(selectedDate) {
        selectedDate?.let { runCatching { LocalDate.parse(it, dateFormatter) }.getOrNull() }
    }
    if (showYearMonthPicker) {
        ChineseYearMonthPickerDialog(
            initialYearMonth = currentYearMonth,
            onYearMonthSelected = onMonthSelected,
            onDismiss = { showYearMonthPicker = false },
        )
    }

    GlassSurface(
        style = GlassStyle.Regular,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
        shape = ThemeCorners(OneBoxDesignSystem.largeRadius),
    ) {
        Column(modifier = Modifier.padding(AppTheme.dimens.cardContentPadding)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onPreviousMonth, colors = AppTheme.colors.iconButtonColors()) {
                    Icon(Icons.Outlined.LineChevronLeft, contentDescription = null)
                }
                Row(
                    modifier = Modifier
                        .clip(ThemeCorners(OneBoxDesignSystem.mediumRadius))
                        .clickable { showYearMonthPicker = true }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(
                            R.string.blessing_calendar_year_month,
                            currentYearMonth.year,
                            currentYearMonth.monthValue,
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Icon(
                        imageVector = Icons.Outlined.LineArrowDropDown,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                    )
                }
                IconButton(onClick = onNextMonth, colors = AppTheme.colors.iconButtonColors()) {
                    Icon(Icons.Outlined.LineChevronRight, contentDescription = null)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (isChineseLocale) {
                ChineseWeekdayHeader(firstDayOfWeek = DayOfWeek.MONDAY)
            } else {
                LocalizedWeekdayHeader(locale = locale)
            }

            Spacer(modifier = Modifier.height(4.dp))

            MonthCalendarGrid(
                yearMonth = currentYearMonth,
                selectedDate = selectedLocalDate,
                firstDayOfWeek = DayOfWeek.MONDAY,
                onDateClick = { date ->
                    onDateSelected(
                        if (date == selectedLocalDate) null else date.format(dateFormatter)
                    )
                },
                isDateEnabled = { YearMonth.from(it) == currentYearMonth },
            ) { day ->
                val dateKey = day.date.format(dateFormatter)
                val dayTotal = dailyTotals[dateKey]
                val hasRecord = dayTotal != null
                val dayLabel = calendarDayLabels[day.date]

                // 3 阶热力印记（遵循 GlassStyle 阶梯，不靠硬编码 alpha）
                val thermalModifier = when {
                    day.isSelected -> Modifier.background(MaterialTheme.colorScheme.primaryContainer)
                    !hasRecord -> Modifier
                    (dayTotal ?: 0) >= 36 -> Modifier.glassBackground(
                        style = GlassStyle.Dense,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = CircleShape,
                    )
                    (dayTotal ?: 0) >= 10 -> Modifier.glassBackground(
                        style = GlassStyle.Medium,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = CircleShape,
                    )
                    else -> Modifier.glassBackground(
                        style = GlassStyle.Thin,
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = CircleShape,
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(2.dp)
                        .clip(CircleShape)
                        .then(thermalModifier),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = day.date.dayOfMonth.toString(),
                            fontSize = 13.sp,
                            color = when {
                                day.isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
                                hasRecord && (dayTotal ?: 0) >= 36 -> MaterialTheme.colorScheme.onPrimaryContainer
                                day.isToday -> MaterialTheme.colorScheme.onPrimaryContainer
                                !day.isCurrentMonth -> {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                                }
                                else -> MaterialTheme.colorScheme.onSurface
                            },
                            fontWeight = if (day.isToday || hasRecord) FontWeight.SemiBold else FontWeight.Normal,
                        )
                        if (dayLabel != null && dayLabel.text.isNotEmpty()) {
                            Text(
                                text = dayLabel.text,
                                fontSize = 9.sp,
                                color = when {
                                    day.isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
                                    !day.isCurrentMonth -> {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                                    }
                                    dayLabel.isRestDay -> MaterialTheme.colorScheme.onErrorContainer
                                    dayLabel.isHighlighted -> MaterialTheme.colorScheme.onTertiaryContainer
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LocalizedWeekdayHeader(locale: Locale) {
    val weekdays = remember(locale) {
        listOf(
            DayOfWeek.MONDAY,
            DayOfWeek.TUESDAY,
            DayOfWeek.WEDNESDAY,
            DayOfWeek.THURSDAY,
            DayOfWeek.FRIDAY,
            DayOfWeek.SATURDAY,
            DayOfWeek.SUNDAY,
        ).map { it.getDisplayName(TextStyle.SHORT, locale) }
    }
    Row(modifier = Modifier.fillMaxWidth()) {
        weekdays.forEach { label ->
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun DailyRecordItem(
    record: DailyBlessingRecord,
    customizations: Map<BlessingType, BlessingTabCustomization>,
    remoteTexts: Map<BlessingType, BlessingWallTabText>,
    onTypeClick: (BlessingType) -> Unit,
) {
    val dateFormatter = remember { DateTimeFormatter.ofPattern("yyyy-MM-dd") }
    val localDate = remember(record.date) {
        runCatching { LocalDate.parse(record.date, dateFormatter) }.getOrNull()
    }
    val displayDateFormatter = remember(Locale.getDefault()) {
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
            .withLocale(Locale.getDefault())
    }
    val dateDisplay = localDate?.format(displayDateFormatter) ?: record.date
    val activeTypes = remember(record) {
        BlessingType.entries.filter { type ->
            (record.counts[type] ?: 0) > 0 || record.wishes[type].orEmpty().isNotBlank()
        }
    }

    GlassSurface(
        style = GlassStyle.Regular,
        shape = ThemeCorners(OneBoxDesignSystem.largeRadius),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = dateDisplay,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = stringResource(R.string.blessing_total_count, record.total),
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .glassBackground(
                            style = GlassStyle.Medium,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = ThemeCorners(50),
                        )
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }

            activeTypes.forEach { type ->
                val spec = BlessingThemeRegistry.specFor(type)
                val customization = customizations[type]
                val remoteText = remoteTexts[type]
                val wish = record.wishes[type].orEmpty()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .clip(ThemeCorners(OneBoxDesignSystem.mediumRadius))
                        .clickable { onTypeClick(type) }
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BlessingArtworkThumbnail(
                            type = type,
                            scaleFactor = 1.28f,
                            modifier = Modifier.size(30.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = resolveTabText(
                                    customization?.title,
                                    remoteText?.title,
                                    stringResource(spec.titleRes),
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = resolveTabText(
                                    customization?.subtitle,
                                    remoteText?.subtitle,
                                    stringResource(spec.subtitleRes),
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = stringResource(
                                R.string.blessing_total_count,
                                record.counts[type] ?: 0,
                            ),
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    if (wish.isNotBlank()) {
                        Text(
                            text = stringResource(R.string.blessing_record_note_prefix, wish),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(start = 40.dp, top = 4.dp),
                        )
                    }
                }
            }
        }
    }
}
