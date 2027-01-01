/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.app.daily.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBusiness
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCalendar
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronLeft
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDashboard
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDateRange
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHistory
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowRight
import com.wanbaohe.app.daily.model.DailyCalendarInfo
import com.wanbaohe.app.daily.model.DailyTimeScope
import com.wanbaohe.app.daily.model.DailyViewMode
import com.wanbaohe.calendar.data.CalendarFestivalResolver
import com.wanbaohe.calendar.data.CalendarDayInfo
import com.wanbaohe.core.interfaces.calendar.RegionalCalendar
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.wanbaohe.calendar.ui.rememberCalendarLocalizer
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassTextButton
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

@Composable
internal fun DailyDateHeader(
    selectedDate: LocalDate,
    today: LocalDate,
    timeScope: DailyTimeScope,
    viewMode: DailyViewMode,
    calendarInfo: DailyCalendarInfo?,
    activeEpochDays: Set<Long>,
    onSelectDate: (LocalDate) -> Unit,
    onSelectToday: () -> Unit,
    onSelectAllRecent: () -> Unit,
    onToggleViewMode: () -> Unit,
    onOpenCalendar: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    doneGoalCount: Int = 0,
    totalGoalCount: Int = 0,
) {
    var showMonthPicker by remember { mutableStateOf(false) }
    val appLocale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    val cardShape = ThemeCorners(20.dp)

    // 「今日时光卡（TodayPulseCard）」：将日期、进度微环、农历宜忌与 7 天周历收拢进一张通透卡片，
    // 消除旧版多层横向控件叠罗汉，首屏把视觉重心让给真正的今日事项。
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = AppTheme.dimens.pageHorizontal)
            .glassBackground(
                style = GlassStyle.Thin,
                shape = cardShape,
                color = MaterialTheme.colorScheme.surfaceContainer,
                borderWidth = 0.dp,
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // 第一行：左侧日期+回今天（weight 弹性收缩防止窄宽/长语种把右侧进度与视图切换推出卡片）
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .clip(ThemeCorners(10.dp))
                        .clickable { showMonthPicker = true }
                        .padding(vertical = 2.dp, horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val titleText = if (timeScope == DailyTimeScope.ALL_RECENT) {
                        stringResource(CoreR.string.daily_timeline_range_hint)
                    } else {
                        remember(selectedDate, appLocale) { formatDateHeaderTitle(selectedDate, appLocale) }
                    }
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Icon(
                        imageVector = Icons.Outlined.LineExpandMore,
                        contentDescription = stringResource(CoreR.string.daily_calendar_picker_title),
                        modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (selectedDate != today || timeScope == DailyTimeScope.ALL_RECENT) {
                    Box(
                        modifier = Modifier
                            .clip(ThemeCorners(50))
                            .glassBackground(
                                style = GlassStyle.Thick,
                                shape = ThemeCorners(50),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                borderWidth = 0.dp,
                            )
                            .clickable(onClick = onSelectToday)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(CoreR.string.daily_back_to_today),
                            style = MaterialTheme.typography.labelSmallEmphasized,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                        )
                    }
                }
            }

            if (totalGoalCount > 0) {
                DailyPulseCompletionBadge(
                    doneCount = doneGoalCount,
                    totalCount = totalGoalCount,
                )
            }

            ViewModeTogglePill(
                viewMode = viewMode,
                onToggle = onToggleViewMode,
            )
        }

        // 第二行：内嵌极简万年历摘要（不再额外套盒子，克制一行）
        if (timeScope == DailyTimeScope.SINGLE_DAY && calendarInfo != null) {
            LunarAlmanacStrip(
                info = calendarInfo,
                onClick = { onOpenCalendar(selectedDate) },
            )
        }

        // 第三行：紧贴于时光卡底部的紧凑周历条
        CompactWeekStrip(
            calendar = calendarInfo?.calendar,
            selectedDate = selectedDate,
            today = today,
            isAllRecent = timeScope == DailyTimeScope.ALL_RECENT,
            activeEpochDays = activeEpochDays,
            onSelectDate = onSelectDate,
            onSelectAllRecent = onSelectAllRecent,
        )
    }

    if (showMonthPicker && calendarInfo != null) {
        DailyMonthCalendarSheet(
            calendar = calendarInfo.calendar,
            selectedDate = selectedDate,
            today = today,
            activeEpochDays = activeEpochDays,
            onSelectDate = { picked ->
                showMonthPicker = false
                onSelectDate(picked)
            },
            onSelectToday = {
                showMonthPicker = false
                onSelectToday()
            },
            onDismiss = { showMonthPicker = false },
        )
    }
}

@Composable
private fun DailyPulseCompletionBadge(
    doneCount: Int,
    totalCount: Int,
    modifier: Modifier = Modifier,
) {
    val ratio = if (totalCount > 0) (doneCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f) else 0f
    val allDone = totalCount > 0 && doneCount >= totalCount
    val trackColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f)
    val activeColor = if (allDone) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onPrimaryContainer
    val textColor = if (allDone) {
        MaterialTheme.colorScheme.onTertiaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val containerColor = if (allDone) {
        MaterialTheme.colorScheme.tertiaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val badgeShape = ThemeCorners(50)

    Row(
        modifier = modifier
            .clip(badgeShape)
            .glassBackground(
                style = GlassStyle.Regular,
                shape = badgeShape,
                color = containerColor,
                borderWidth = 0.dp,
            )
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Canvas(modifier = Modifier.size(16.dp)) {
            val strokeWidth = 2.2.dp.toPx()
            val inset = strokeWidth / 2f
            val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
            val topLeft = Offset(inset, inset)
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )
            if (ratio > 0.01f) {
                drawArc(
                    color = activeColor,
                    startAngle = -90f,
                    sweepAngle = ratio * 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
            }
        }
        Text(
            text = "$doneCount/$totalCount",
            style = MaterialTheme.typography.labelSmallEmphasized.copy(
                fontFeatureSettings = "tnum",
            ),
            color = textColor,
            maxLines = 1,
        )
    }
}

@Composable
private fun ViewModeTogglePill(
    viewMode: DailyViewMode,
    onToggle: () -> Unit,
) {
    val isTimeline = viewMode == DailyViewMode.TIMELINE
    val containerColor = if (isTimeline) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val contentColor = if (isTimeline) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val shape = ThemeCorners(50)
    Row(
        modifier = Modifier
            .clip(shape)
            .glassBackground(
                style = if (isTimeline) GlassStyle.Thick else GlassStyle.Regular,
                shape = shape,
                color = containerColor,
                borderWidth = 0.dp,
            )
            .clickable(onClick = onToggle)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = if (isTimeline) Icons.Outlined.LineDashboard else Icons.Outlined.LineHistory,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = contentColor,
        )
        Text(
            text = stringResource(
                if (isTimeline) CoreR.string.daily_view_grouped else CoreR.string.daily_view_timeline
            ),
            style = if (isTimeline) {
                MaterialTheme.typography.labelMediumEmphasized
            } else {
                MaterialTheme.typography.labelMedium
            },
            color = contentColor,
            maxLines = 1,
        )
    }
}

@Composable
private fun LunarAlmanacStrip(
    info: DailyCalendarInfo,
    onClick: () -> Unit,
) {
    val localizer = rememberCalendarLocalizer()
    val shape = ThemeCorners(12.dp)
    val sep = localizer.listSeparator()
    val yiJoined = info.yiItems.map(localizer::yiJi).joinToString(sep)
    val jiJoined = info.jiItems.map(localizer::yiJi).joinToString(sep)
    val yiText = yiJoined.takeIf { it.isNotBlank() }?.let {
        stringResource(CoreR.string.daily_almanac_yi_prefix, it)
    }
    val jiText = jiJoined.takeIf { it.isNotBlank() }?.let {
        stringResource(CoreR.string.daily_almanac_ji_prefix, it)
    }
    val regionDisplayName = remember(info.calendar.region, info.calendar.locale) {
        info.calendar.region?.let {
            Locale.Builder().setRegion(it.name).build().getDisplayCountry(info.calendar.locale)
        }
    }
    val lunarLabel = if (info.lunarMonth != null && info.lunarDay != null) {
        localizer.dailyStripLunarDate(info.lunarMonth, info.lunarDay, info.isLeapMonth)
    } else if (info.calendar.holiday(info.date)?.workingWeekend == true) {
        stringResource(CoreR.string.calendar_workday)
    } else if (info.festivalName == null) {
        stringResource(CoreR.string.calendar_region) + " · " +
            (regionDisplayName ?: stringResource(CoreR.string.calendar_gregorian))
    } else null
    val summary = listOfNotNull(lunarLabel, yiText, jiText).joinToString(" · ")
    val festivalLabel = if (!info.festivalName.isNullOrBlank() && info.festivalType != null) {
        localizer.festivalName(info.festivalName, info.festivalType)
    } else {
        null
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.LineCalendar,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        if (!festivalLabel.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .glassBackground(
                        style = GlassStyle.Thick,
                        shape = ThemeCorners(8.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        borderWidth = 0.dp,
                    )
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            ) {
                Text(
                    text = festivalLabel,
                    style = MaterialTheme.typography.labelSmallEmphasized,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    maxLines = 1,
                )
            }
        }
        Text(
            text = summary,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = Icons.Outlined.LineKeyboardArrowRight,
            contentDescription = null,
            modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CompactWeekStrip(
    calendar: RegionalCalendar?,
    selectedDate: LocalDate,
    today: LocalDate,
    isAllRecent: Boolean,
    activeEpochDays: Set<Long>,
    onSelectDate: (LocalDate) -> Unit,
    onSelectAllRecent: () -> Unit,
) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val weekStart = remember(selectedDate, calendar?.firstDay) {
        selectedDate.with(TemporalAdjusters.previousOrSame(calendar?.firstDay ?: DayOfWeek.MONDAY))
    }
    val weekDays = remember(weekStart) {
        (0L..6L).map { weekStart.plusDays(it) }
    }
    val weekdayLabels = listOf(
        stringResource(CoreR.string.daily_weekday_mon),
        stringResource(CoreR.string.daily_weekday_tue),
        stringResource(CoreR.string.daily_weekday_wed),
        stringResource(CoreR.string.daily_weekday_thu),
        stringResource(CoreR.string.daily_weekday_fri),
        stringResource(CoreR.string.daily_weekday_sat),
        stringResource(CoreR.string.daily_weekday_sun),
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        // 左侧「全部」胶囊：进入近 30 天跨天时间轴
        val allShape = ThemeCorners(12.dp)
        Column(
            modifier = Modifier
                .widthIn(min = 44.dp)
                .clip(allShape)
                .glassBackground(
                    style = if (isAllRecent) GlassStyle.Thick else GlassStyle.Thin,
                    shape = allShape,
                    color = if (isAllRecent) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    borderWidth = 0.dp,
                )
                .clickable(role = Role.Button, onClick = onSelectAllRecent)
                .padding(horizontal = 4.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.LineDateRange,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = if (isAllRecent) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(CoreR.string.daily_scope_all),
                style = if (isAllRecent) {
                    MaterialTheme.typography.labelSmallEmphasized
                } else {
                    MaterialTheme.typography.labelSmall
                },
                color = if (isAllRecent) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // 上一周
        Box(
            modifier = Modifier
                .width(32.dp)
                .heightIn(min = 44.dp)
                .clip(ThemeCorners(percent = 50))
                .clickable(role = Role.Button) { onSelectDate(selectedDate.minusWeeks(1)) },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isRtl) Icons.Outlined.LineChevronRight else Icons.Outlined.LineChevronLeft,
                contentDescription = stringResource(CoreR.string.viewer_epub_previous),
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // 7 天日历格
        weekDays.forEach { date ->
            val isSelected = !isAllRecent && date == selectedDate
            val isToday = date == today
            val hasActivity = date.toEpochDay() in activeEpochDays
            val cellShape = ThemeCorners(12.dp)
            val bgColor = when {
                isSelected -> MaterialTheme.colorScheme.primaryContainer
                isToday -> MaterialTheme.colorScheme.secondaryContainer
                else -> Color.Transparent
            }
            val textColor = when {
                isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
                isToday -> MaterialTheme.colorScheme.onSecondaryContainer
                calendar?.isWeekend(date) == true -> MaterialTheme.colorScheme.tertiary
                else -> MaterialTheme.colorScheme.onSurface
            }
            val subColor = when {
                isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
                isToday -> MaterialTheme.colorScheme.onSecondaryContainer
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(cellShape)
                    .then(
                        if (isSelected || isToday) {
                            Modifier.glassBackground(
                                style = if (isSelected) GlassStyle.Thick else GlassStyle.Thin,
                                shape = cellShape,
                                color = bgColor,
                                borderWidth = 0.dp,
                            )
                        } else {
                            Modifier
                        }
                    )
                    .clickable { onSelectDate(date) }
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = weekdayLabels[date.dayOfWeek.ordinal],
                    style = MaterialTheme.typography.labelSmall,
                    color = subColor,
                    maxLines = 1,
                )
                Text(
                    text = date.dayOfMonth.toString(),
                    style = if (isSelected || isToday) {
                        MaterialTheme.typography.labelLargeEmphasized
                    } else {
                        MaterialTheme.typography.bodyMedium
                    },
                    color = textColor,
                    maxLines = 1,
                )
                Box(
                    modifier = Modifier
                        .size(4.dp)
                        .background(
                            color = if (hasActivity) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                Color.Transparent
                            },
                            shape = CircleShape,
                        ),
                )
            }
        }

        // 下一周
        Box(
            modifier = Modifier
                .width(32.dp)
                .heightIn(min = 44.dp)
                .clip(ThemeCorners(percent = 50))
                .clickable(role = Role.Button) { onSelectDate(selectedDate.plusWeeks(1)) },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isRtl) Icons.Outlined.LineChevronLeft else Icons.Outlined.LineChevronRight,
                contentDescription = stringResource(CoreR.string.viewer_epub_next),
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DailyMonthCalendarSheet(
    calendar: RegionalCalendar,
    selectedDate: LocalDate,
    today: LocalDate,
    activeEpochDays: Set<Long>,
    onSelectDate: (LocalDate) -> Unit,
    onSelectToday: () -> Unit,
    onDismiss: () -> Unit,
) {
    var displayedMonth by remember(selectedDate) {
        mutableStateOf(YearMonth.from(selectedDate))
    }
    val appLocale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val localizer = rememberCalendarLocalizer()
    val weeks by produceState<List<List<CalendarDayInfo>>>(emptyList(), displayedMonth, calendar) {
        value = emptyList()
        value = withContext(Dispatchers.Default) { CalendarFestivalResolver.month(calendar, displayedMonth).chunked(7) }
    }
    val weekdayHeaders = remember(calendar.firstDay, appLocale) {
        List(7) { calendar.firstDay.plus(it.toLong()).getDisplayName(java.time.format.TextStyle.SHORT, appLocale) }
    }
    val monthTitle = remember(displayedMonth, appLocale) { formatYearMonthTitle(displayedMonth, appLocale) }

    EnhancedModalBottomSheet(
        visible = true,
        onDismiss = { if (!it) onDismiss() },
        title = stringResource(CoreR.string.daily_calendar_picker_title),
        startContent = {
            GlassTextButton(onClick = onSelectToday) {
                Text(
                    text = stringResource(CoreR.string.daily_back_to_today),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = AppTheme.dimens.pageHorizontal, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 月份切换栏
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                GlassIconButton(
                    onClick = { displayedMonth = displayedMonth.minusMonths(1) },
                    style = GlassStyle.Thin,
                ) {
                    Icon(
                        imageVector = if (isRtl) Icons.Outlined.LineChevronRight else Icons.Outlined.LineChevronLeft,
                        contentDescription = stringResource(CoreR.string.daily_calendar_prev_month),
                        modifier = Modifier.size(20.dp),
                    )
                }
                Text(
                    text = monthTitle,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                GlassIconButton(
                    onClick = { displayedMonth = displayedMonth.plusMonths(1) },
                    style = GlassStyle.Thin,
                ) {
                    Icon(
                        imageVector = if (isRtl) Icons.Outlined.LineChevronLeft else Icons.Outlined.LineChevronRight,
                        contentDescription = stringResource(CoreR.string.daily_calendar_next_month),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            // 星期标题行
            Row(modifier = Modifier.fillMaxWidth()) {
                weekdayHeaders.forEach { label ->
                    Text(
                        text = label,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // 月历网格
            weeks.forEach { week ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    week.forEach { dayInfo ->
                        val cellDate = dayInfo.date
                        val isSelected = cellDate == selectedDate
                        val isToday = cellDate == today
                        val hasActivity = cellDate.toEpochDay() in activeEpochDays
                        val cellShape = ThemeCorners(12.dp)
                        val contentAlpha = if (dayInfo.isCurrentMonth) 1f else 0.38f

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(cellShape)
                                .then(
                                    when {
                                        isSelected -> Modifier.glassBackground(
                                            style = GlassStyle.Thick,
                                            shape = cellShape,
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            borderWidth = 0.dp,
                                        )
                                        isToday -> Modifier.glassBackground(
                                            style = GlassStyle.Thin,
                                            shape = cellShape,
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            borderWidth = 0.dp,
                                        )
                                        else -> Modifier
                                    }
                                )
                                .clickable { onSelectDate(cellDate) }
                                .padding(vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(1.dp),
                        ) {
                            Text(
                                text = cellDate.dayOfMonth.toString(),
                                style = if (isSelected || isToday) {
                                    MaterialTheme.typography.labelLargeEmphasized
                                } else {
                                    MaterialTheme.typography.bodyMedium
                                },
                                color = when {
                                    isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
                                    isToday -> MaterialTheme.colorScheme.onSecondaryContainer
                                    dayInfo.isWeekend -> MaterialTheme.colorScheme.tertiary.copy(alpha = contentAlpha)
                                    else -> MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha)
                                },
                                maxLines = 1,
                            )
                            val isHoliday = dayInfo.events.firstOrNull()?.type == com.wanbaohe.calendar.data.FestivalType.LegalHoliday
                            val subColor = when {
                                isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
                                isHoliday -> MaterialTheme.colorScheme.error.copy(alpha = contentAlpha)
                                dayInfo.events.isNotEmpty() -> MaterialTheme.colorScheme.primary.copy(alpha = contentAlpha)
                                else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha)
                            }
                            if (dayInfo.workingWeekend && !localizer.isChinese) {
                                Icon(
                                    imageVector = Icons.Outlined.LineBusiness,
                                    contentDescription = stringResource(CoreR.string.calendar_workday),
                                    modifier = Modifier.size(12.dp),
                                    tint = subColor,
                                )
                            } else if (dayInfo.workingWeekend) {
                                Text(
                                    text = stringResource(CoreR.string.calendar_workday),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = subColor,
                                    maxLines = 1,
                                )
                            } else if (calendar.chineseAlmanac) {
                                val cellLabel = if (isHoliday && !localizer.isChinese) {
                                    localizer.holidayBadge()
                                } else {
                                    remember(dayInfo, localizer) { localizer.gridLunarLabel(dayInfo) }
                                }
                                Text(
                                    text = cellLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = subColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            } else if (dayInfo.events.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .padding(vertical = 4.dp)
                                        .size(5.dp)
                                        .background(color = subColor, shape = CircleShape),
                                )
                            } else {
                                Spacer(modifier = Modifier.height(13.dp))
                            }
                            Box(
                                modifier = Modifier
                                    .size(4.dp)
                                    .background(
                                        color = if (hasActivity) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            Color.Transparent
                                        },
                                        shape = CircleShape,
                                    ),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

private fun formatDateHeaderTitle(date: LocalDate, locale: Locale): String {
    val skeleton = if (date.year == LocalDate.now().year) "MMMEd" else "yMMMd"
    val pattern = runCatching {
        android.text.format.DateFormat.getBestDateTimePattern(locale, skeleton)
    }.getOrElse {
        if (date.year == LocalDate.now().year) "EEE, MMM d" else "yyyy MMM d"
    }
    return date.format(DateTimeFormatter.ofPattern(pattern, locale))
}

private fun formatYearMonthTitle(ym: YearMonth, locale: Locale): String {
    val pattern = runCatching {
        android.text.format.DateFormat.getBestDateTimePattern(locale, "yMMMM")
    }.getOrElse {
        if (locale.language == Locale.CHINESE.language || locale.language == Locale.JAPANESE.language) {
            "yyyy年M月"
        } else {
            "MMMM yyyy"
        }
    }
    return ym.format(DateTimeFormatter.ofPattern(pattern, locale))
}
