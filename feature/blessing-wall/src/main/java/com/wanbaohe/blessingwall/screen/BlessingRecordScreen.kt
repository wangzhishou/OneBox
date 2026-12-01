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

package com.wanbaohe.blessingwall.screen

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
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
import com.wanbaohe.blessingwall.component.BlessingRecordComponent
import com.wanbaohe.blessingwall.model.BlessingCalendarDayLabel
import com.wanbaohe.blessingwall.model.BlessingTabCustomization
import com.wanbaohe.blessingwall.model.BlessingThemeRegistry
import com.wanbaohe.blessingwall.model.BlessingType
import com.wanbaohe.blessingwall.model.DailyBlessingRecord
import com.wanbaohe.blessingwall.model.resolveTabText
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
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
    val recordDates = remember(uiState.monthRecords) {
        uiState.monthRecords.map { it.date }.toSet()
    }

    BaseScreen(
        title = stringResource(R.string.blessing_record_title),
        onGoBack = component.onGoBack,
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "calendar_card", contentType = "calendar") {
                CalendarCard(
                    currentYearMonth = uiState.currentYearMonth,
                    selectedDate = uiState.selectedDate,
                    recordDates = recordDates,
                    calendarDayLabels = uiState.calendarDayLabels,
                    onPreviousMonth = component::previousMonth,
                    onNextMonth = component::nextMonth,
                    onMonthSelected = component::selectMonth,
                    onDateSelected = { component.onDateSelected(it) },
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
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.blessing_empty_state),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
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

@Composable
private fun CalendarCard(
    currentYearMonth: YearMonth,
    selectedDate: String?,
    recordDates: Set<String>,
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
        modifier = Modifier.fillMaxWidth(),
        shape = ThemeCorners(16.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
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
                val hasRecord = day.date.format(dateFormatter) in recordDates
                val dayLabel = calendarDayLabels[day.date]
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(2.dp)
                        .clip(CircleShape)
                        .background(
                            if (day.isSelected) MaterialTheme.colorScheme.primaryContainer
                            else Color.Transparent
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = day.date.dayOfMonth.toString(),
                            fontSize = 13.sp,
                            color = when {
                                day.isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
                                day.isToday -> MaterialTheme.colorScheme.onPrimaryContainer
                                !day.isCurrentMonth -> {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                                }
                                else -> MaterialTheme.colorScheme.onSurface
                            },
                            fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Normal,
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
                        if (hasRecord && !day.isSelected) {
                            Box(
                                modifier = Modifier
                                    .size(4.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer)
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
        DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT)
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
        shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = dateDisplay,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f),
                )

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = stringResource(R.string.blessing_total_count, record.total),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.SemiBold,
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
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Image(
                            painter = painterResource(spec.coverIconRes),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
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
                            )
                        }
                        Text(
                            text = stringResource(
                                R.string.blessing_total_count,
                                record.counts[type] ?: 0,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    if (wish.isNotBlank()) {
                        Text(
                            text = stringResource(R.string.blessing_record_note_prefix, wish),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(start = 28.dp, top = 2.dp),
                        )
                    }
                }
            }
        }
    }
}
