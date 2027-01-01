package com.wanbaohe.calendar.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.core.R as CoreR
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBusiness
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronLeft
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePublic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineToday
import com.wanbaohe.calendar.R
import com.wanbaohe.calendar.calendar_view.screenLogic.CalendarViewState
import com.wanbaohe.calendar.data.CalendarDayInfo
import com.wanbaohe.calendar.data.FestivalType
import com.wanbaohe.core.interfaces.calendar.CalendarRegionService
import com.wanbaohe.core.interfaces.calendar.RegionalCalendar
import com.wanbaohe.core.ui.widget.controls.selection.DataSelector
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.*
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

@Composable
internal fun CalendarLandscape(
    state: CalendarViewState,
    onRegion: (String) -> Unit,
    onAlmanac: (Boolean) -> Unit,
) {
    val calendar = state.calendar ?: return
    val date = state.date
    val colors = MaterialTheme.colorScheme
    val localizer = rememberCalendarLocalizer()
    var show by rememberSaveable { mutableStateOf(false) }
    val regionLabel = if (calendar.region == null) stringResource(CoreR.string.calendar_gregorian)
        else countryName(calendar.country, calendar.locale)
    val weekday = remember(date, calendar.locale) {
        date.dayOfWeek.getDisplayName(TextStyle.FULL, calendar.locale)
    }
    val day = remember(state.calendarDays, date) { state.calendarDays.firstOrNull { it.date == date } }
    val summary = when {
        day?.workingWeekend == true -> stringResource(CoreR.string.calendar_workday)
        day != null && day.events.isNotEmpty() -> remember(day, localizer) {
            day.events.map { localizer.festivalName(it.name, it.type) }.distinct().joinToString(" · ")
        }
        day?.lunarDay != null && day.lunarMonth != null ->
            localizer.lunarMonthDay(day.lunarMonth, day.lunarDay, day.isLeapMonth)
        else -> remember(date, calendar.locale) {
            date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(calendar.locale))
        }
    }
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = ThemeCorners(28.dp),
        colors = tintedGlassCardColors(colors.primaryContainer),
        style = GlassStyle.Medium,
    ) {
        Box(Modifier.fillMaxWidth()) {
            Horizon(Modifier.matchParentSize(), date.monthValue)
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        weekday, Modifier.weight(1f), style = MaterialTheme.typography.titleMediumEmphasized,
                        color = colors.onPrimaryContainer, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        Modifier.widthIn(max = 176.dp).clip(CircleShape)
                            .glassBackground(GlassStyle.Medium, shape = CircleShape, color = colors.surfaceContainer)
                            .clickable { show = true }.padding(horizontal = 12.dp).heightIn(min = 42.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Outlined.LinePublic, stringResource(CoreR.string.calendar_region), Modifier.size(17.dp), colors.onSurface)
                        Text(regionLabel, Modifier.weight(1f, false), color = colors.onSurface,
                            style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Icon(Icons.Outlined.LineExpandMore, null, Modifier.size(OneBoxDesignSystem.chevronSize), colors.onSurface)
                    }
                }
                Text(
                    text = date.dayOfMonth.toString().padStart(2, '0'),
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFamily = FontFamily.Serif, fontSize = 74.sp, lineHeight = 78.sp,
                        letterSpacing = (-3).sp, fontWeight = FontWeight.Medium,
                    ), color = colors.onPrimaryContainer,
                )
                Text(summary, Modifier.fillMaxWidth(.54f), style = MaterialTheme.typography.bodyMediumEmphasized,
                    color = colors.onPrimaryContainer)
            }
        }
    }
    EnhancedModalBottomSheet(
        visible = show, onDismiss = { show = it }, title = stringResource(CoreR.string.calendar_region),
    ) {
        Column(
            Modifier
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            val system = stringResource(CoreR.string.profile_item_theme_system)
            val systemDisplay = if (calendar.followsSystem) "$system · $regionLabel" else system
            DataSelector(
                value = calendar.selection, onValueChange = onRegion,
                entries = CalendarRegionService.choices, title = null, titleIcon = null,
                itemContentText = {
                    if (it == CalendarRegionService.SYSTEM) systemDisplay else countryName(it, calendar.locale)
                },
                wrapItems = true, initialExpanded = true, canExpand = false,
            )
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(CoreR.string.calendar_chinese_almanac), Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge)
                GlassSwitch(checked = calendar.chineseAlmanac, onCheckedChange = onAlmanac)
            }
        }
    }
}

@Composable
private fun countryName(code: String, locale: Locale) = remember(code, locale) {
    Locale.Builder().setRegion(code).build().getDisplayCountry(locale)
}

/** Layered, theme-derived print. Paths are rebuilt only on size or palette changes. */
@Composable
private fun Horizon(modifier: Modifier, month: Int) {
    val palette = MaterialTheme.colorScheme
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val sun = if (month in 4..9) palette.tertiary else palette.error
    Box(modifier.drawWithCache {
        val w = size.width
        val h = size.height
        val center = Offset(w * .77f, h * .61f)
        val radius = minOf(w * .086f, h * .18f)
        val layers = listOf(
            Path().apply {
                moveTo(w * .42f, h)
                cubicTo(w * .61f, h * .95f, w * .56f, h * .56f, w * .76f, h * .77f)
                cubicTo(w * .88f, h * .86f, w * .89f, h * .51f, w, h * .49f)
                lineTo(w, h)
                close()
            },
            Path().apply {
                moveTo(w * .33f, h)
                cubicTo(w * .58f, h * .92f, w * .64f, h * .73f, w * .79f, h * .85f)
                cubicTo(w * .87f, h * .92f, w * .93f, h * .65f, w, h * .62f)
                lineTo(w, h)
                close()
            },
            Path().apply {
                moveTo(w * .48f, h)
                cubicTo(w * .62f, h * .88f, w * .74f, h, w * .82f, h * .93f)
                cubicTo(w * .9f, h * .89f, w * .95f, h * .75f, w, h * .78f)
                lineTo(w, h)
                close()
            },
        )
        val inks = listOf(
            lerp(palette.primaryContainer, palette.primary, .24f),
            lerp(palette.primaryContainer, palette.primary, .47f),
            lerp(palette.primaryContainer, palette.primary, .82f),
        )
        val birds = Path().apply {
            fun wings(x: Float, y: Float, span: Float) {
                val r = span * radius
                moveTo(x * w - r, y * h - r * .6f)
                quadraticTo(x * w - r * .3f, y * h - r * .5f, x * w, y * h)
                quadraticTo(x * w + r * .4f, y * h - r * .4f, x * w + r, y * h - r * .3f)
            }
            wings(.48f, .48f, .25f)
            wings(.54f, .41f, .18f)
            wings(.56f, .53f, .14f)
        }
        val outline = Stroke(1.4.dp.toPx(), cap = StrokeCap.Round)
        val disc = Brush.verticalGradient(
            listOf(lerp(palette.tertiaryContainer, sun, .8f), palette.tertiaryContainer),
            center.y - radius, center.y + radius * 1.5f,
        )
        val ring = Stroke(.8.dp.toPx())
        onDrawBehind {
            scale(if (rtl) -1f else 1f, 1f) {
                drawCircle(inks.first(), radius * 1.16f, center, style = ring)
                drawCircle(disc, radius, center)
                drawPath(birds, inks.last(), style = outline)
                layers.forEachIndexed { index, path -> drawPath(path, inks[index]) }
            }
        }
    })
}

@Composable
internal fun RegionalMonth(
    state: CalendarViewState,
    onSelect: (LocalDate) -> Unit,
    previous: () -> Unit,
    next: () -> Unit,
    today: () -> Unit,
) {
    val calendar = state.calendar ?: return
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val colors = MaterialTheme.colorScheme
    var years by rememberSaveable { mutableStateOf(false) }
    val date = state.date
    val localizer = rememberCalendarLocalizer()
    val formatter = remember(calendar.locale) {
        DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(calendar.locale)
    }
    val monthName = remember(date.month, date.year, calendar.locale) {
        val pattern = android.text.format.DateFormat.getBestDateTimePattern(calendar.locale, "yMMMM")
        date.format(DateTimeFormatter.ofPattern(pattern, calendar.locale))
    }
    GlassCard(Modifier.fillMaxWidth(), shape = ThemeCorners(24.dp), style = GlassStyle.Regular) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.weight(1f).clip(CircleShape).clickable { years = true }.padding(start = 10.dp).heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(monthName, Modifier.weight(1f, false), style = MaterialTheme.typography.titleMediumEmphasized)
                    Icon(Icons.Outlined.LineExpandMore, stringResource(R.string.switch_year), Modifier.size(OneBoxDesignSystem.chevronSize))
                }
                GlassIconButton(onClick = today) { Icon(Icons.Outlined.LineToday, stringResource(R.string.today)) }
                GlassIconButton(onClick = previous) {
                    Icon(if (rtl) Icons.Outlined.LineChevronRight else Icons.Outlined.LineChevronLeft, stringResource(R.string.previous_month))
                }
                GlassIconButton(onClick = next) {
                    Icon(if (rtl) Icons.Outlined.LineChevronLeft else Icons.Outlined.LineChevronRight, stringResource(R.string.next_month))
                }
            }
            Row(Modifier.padding(vertical = 8.dp)) {
                repeat(7) { i ->
                    val day = calendar.firstDay.plus(i.toLong())
                    val label = remember(day, calendar.locale) { day.getDisplayName(TextStyle.SHORT, calendar.locale) }
                    Text(label, Modifier.weight(1f), textAlign = TextAlign.Center, maxLines = 1,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (day in calendar.weekend) colors.tertiary else colors.onSurfaceVariant)
                }
            }
            val weeks = remember(state.calendarDays) { state.calendarDays.chunked(7) }
            Column(Modifier.pointerInput(rtl, previous, next) {
                var drag = 0f
                detectHorizontalDragGestures(
                    onDragStart = { drag = 0f },
                    onDragEnd = {
                        val dx = if (rtl) -drag else drag
                        if (dx > 52.dp.toPx()) previous()
                        if (dx < -52.dp.toPx()) next()
                    },
                ) { _, delta -> drag += delta }
            }) {
                weeks.forEach { week ->
                    Row(Modifier.fillMaxWidth()) {
                        week.forEach { day ->
                            DayCell(
                                day, day.date == date, day.date == calendar.today,
                                calendar.chineseAlmanac, localizer, formatter, onSelect,
                            )
                        }
                    }
                }
            }
        }
    }
    EnhancedModalBottomSheet(visible = years, onDismiss = { years = it }, title = stringResource(R.string.switch_year)) {
        val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        LazyVerticalGrid(
            columns = GridCells.Adaptive(80.dp), modifier = Modifier.heightIn(max = 360.dp),
            state = rememberLazyGridState((date.year - 1900 - 8).coerceAtLeast(0)),
            contentPadding = PaddingValues(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 12.dp + navBottom),
        ) {
            items(201, key = { it + 1900 }, contentType = { "year" }) { index ->
                val year = index + 1900
                GlassTonalButton(onClick = { onSelect(date.withYear(year)); years = false },
                    modifier = Modifier.padding(3.dp), contentPadding = PaddingValues(6.dp)) {
                    Text(year.toString(), fontWeight = if (year == date.year) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
    }
}

@Composable
private fun RowScope.DayCell(
    day: CalendarDayInfo,
    selected: Boolean,
    today: Boolean,
    chineseAlmanac: Boolean,
    localizer: CalendarLocalizer,
    formatter: DateTimeFormatter,
    onSelect: (LocalDate) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = ThemeCorners(16.dp)
    val holiday = day.events.firstOrNull()?.type == FestivalType.LegalHoliday
    val label = when {
        day.workingWeekend -> stringResource(CoreR.string.calendar_workday)
        chineseAlmanac && holiday && !localizer.isChinese -> localizer.holidayBadge()
        chineseAlmanac -> remember(day, localizer) { localizer.gridLunarLabel(day) }
        else -> ""
    }
    val description = remember(day, localizer, label, formatter) {
        val fullDate = day.date.format(formatter)
        val names = day.events.joinToString { localizer.festivalName(it.name, it.type) }
        listOf(fullDate, names.ifEmpty { label }).filter(String::isNotBlank).joinToString(", ")
    }
    val tone = when {
        selected -> colors.onPrimaryContainer
        !day.isCurrentMonth -> colors.outline
        today -> colors.onSecondaryContainer
        holiday -> colors.error
        day.events.isNotEmpty() -> colors.primary
        day.isWeekend -> colors.tertiary
        else -> colors.onSurface
    }
    val decoration = when {
        selected -> Modifier.glassBackground(style = GlassStyle.Dense, color = colors.primaryContainer, shape = shape)
        today -> Modifier.glassBackground(style = GlassStyle.Medium, color = colors.secondaryContainer, shape = shape)
        else -> Modifier
    }
    Box(
        Modifier.weight(1f).heightIn(min = 48.dp).padding(1.dp).clip(shape).then(decoration)
            .selectable(selected, onClick = { onSelect(day.date) })
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Column(Modifier.clearAndSetSemantics { }, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(day.date.dayOfMonth.toString(), style = MaterialTheme.typography.bodyLarge, color = tone,
                fontWeight = if (selected || today || day.events.isNotEmpty()) FontWeight.Bold else FontWeight.Normal)
            if (day.workingWeekend && !localizer.isChinese) {
                Icon(Icons.Outlined.LineBusiness, null, Modifier.size(14.dp), tint = tone)
            } else if (label.isNotEmpty()) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = tone, maxLines = 1, overflow = TextOverflow.Ellipsis)
            } else {
                Spacer(Modifier.size(5.dp).drawWithCache {
                    onDrawBehind { if (day.events.isNotEmpty()) drawCircle(tone) }
                })
            }
        }
    }
}
