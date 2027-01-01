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

package com.wanbaohe.calendar.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexJustifyContent
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAquarius
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAries
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAutumn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCancer
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCapricorn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCheckCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCold
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCompass
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDog
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDragon
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDragonBoat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineEmojiFace
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFrost
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGemini
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGoat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHeat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHoliday
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHorse
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLabor
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLantern
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLeo
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLibra
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMagic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMidAutumn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMonkey
import com.t8rin.imagetoolbox.core.resources.icons.line.LineNationalDay
import com.t8rin.imagetoolbox.core.resources.icons.line.LineNewYear
import com.t8rin.imagetoolbox.core.resources.icons.line.LineOx
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePets
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePig
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePisces
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRabbit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRain
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRooster
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSagittarius
import com.t8rin.imagetoolbox.core.resources.icons.line.LineScorpio
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSnake
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSnow
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSpring
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStar
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSummer
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSunny
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTaurus
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTiger
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTombSweeping
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVirgo
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWinter
import com.wanbaohe.calendar.R
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.wanbaohe.calendar.calendar_view.screenLogic.CalendarViewState
import com.shifenmiao.core.R as CoreR
import com.wanbaohe.calendar.data.FestivalType
import com.wanbaohe.calendar.data.FotoData
import com.wanbaohe.calendar.data.LunarDate
import com.wanbaohe.calendar.data.LunarTimeSlot
import com.wanbaohe.calendar.data.TaoData
import com.wanbaohe.calendar.data.UpcomingFestivalItem
import com.wanbaohe.calendar.share.formatCalendarMonthDay
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassCardSegment
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.glass.glassCardSegment
import com.wanbaohe.core.ui.widget.glass.tintedGlassCardColors
import com.wanbaohe.core.ui.widget.glass.tintedGlassContentColor
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import java.time.LocalDate
import java.util.Calendar

private val CardCornerRadius = 20.dp
private val ChipCornerRadius = 10.dp

/**
 * 日历 Tab（合并了原来的详情 Tab 内容）
 *
 * 显示选中日详情卡片 + 月历网格 + 宜忌分段卡片 + 详细信息 + 时辰吉凶 + 佛历/道历 + 未来节气节日
 */
@Composable
fun CalendarTab(
    state: CalendarViewState,
    onSelectDate: (LocalDate) -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onReset: () -> Unit,
    onRegion: (String) -> Unit,
    onAlmanac: (Boolean) -> Unit,
    onOpenZodiac: (zodiac: String, year: Int) -> Unit = { _, _ -> },
    onOpenConstellation: (constellation: String) -> Unit = {},
    onOpenMansion: (star28: String) -> Unit = {},
    onOpenClashZodiac: (chong: String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val currentTimeSlot = remember(state.timeSlots) { getCurrentTimeSlot(state.timeSlots) }
    val currentTimeSlotGanZhi = currentTimeSlot?.ganZhi?.takeIf { it.isNotBlank() } ?: "--"

    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    LazyColumn(
        state = list,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "date", contentType = "date") {
            CalendarLandscape(state, onRegion, onAlmanac)
        }
        item(key = "month", contentType = "month") {
            RegionalMonth(state, onSelectDate, onPreviousMonth, onNextMonth, onReset)
        }
        state.lunarDate?.let { lunar ->
            item(key = "lunar", contentType = "lunar") {
                val localizer = rememberCalendarLocalizer()
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        localizer.lunarMonthDay(lunar.month, lunar.day, lunar.isLeapMonth) + " · " +
                            localizer.ganZhiSummary(lunar.ganZhiMonth, lunar.ganZhiDay, currentTimeSlotGanZhi),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    FlexBox(config = { wrap(FlexWrap.Wrap); columnGap(8.dp); rowGap(6.dp) }) {
                        InfoChip(zodiacIconFor(lunar.zodiac), stringResource(R.string.zodiac_chip, localizedZodiac(lunar.zodiac))) {
                            onOpenZodiac(lunar.zodiac, state.currentYear)
                        }
                        InfoChip(constellationIconFor(lunar.constellation),
                            stringResource(R.string.constellation_chip, localizedConstellation(lunar.constellation))) {
                            onOpenConstellation(lunar.constellation)
                        }
                    }
                }
            }
        }
        if (state.yiJi.yi.isNotEmpty() || state.yiJi.ji.isNotEmpty()) {
            item(key = "yiJi", contentType = "yiJi") {
                YiJiSegmentedSection(state.yiJi.yi, state.yiJi.ji)
            }
        }
        if (state.upcomingFestivalItems.isNotEmpty()) {
            item(key = "upcoming", contentType = "heading") {
                SectionHeader(title = stringResource(CoreR.string.calendar_upcoming))
            }
            items(state.upcomingFestivalItems,
                key = { "event_${it.date}_${it.type}_${it.name}" }, contentType = { "holiday" }) { item ->
                UpcomingFestivalListRow(item, requireNotNull(state.calendar).today) {
                    onSelectDate(item.date)
                    scope.launch { list.animateScrollToItem(0) }
                }
            }
        }
        state.lunarDate?.let { lunar ->
            item(key = "details", contentType = "details") {
                DetailInfoCard(lunar, { onOpenMansion(lunar.star28) }, { onOpenClashZodiac(lunar.chong) })
            }
        }
        if (state.timeSlots.isNotEmpty()) {
            item(key = "hours", contentType = "hours") {
                TimeSlotsSection(state.timeSlots, currentTimeSlot?.timeRange)
            }
        }
        if (state.fotoData != null || state.taoData != null) {
            item(key = "traditions", contentType = "traditions") {
                FotoTaoSection(
                    fotoData = state.fotoData, taoData = state.taoData, lunar = state.lunarDate,
                    currentTimeSlot = currentTimeSlotGanZhi, solarYear = state.currentYear,
                )
            }
        }
    }
}

// ── 通用区块标题 & 语义标签 ──────────────────────────────────────────

@Composable
private fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(horizontal = 4.dp),
    )
}

@Composable
private fun TonalChip(
    text: String,
    containerColor: Color,
    contentColor: Color = tintedGlassContentColor(containerColor),
    style: GlassStyle = GlassStyle.Thin,
    shape: androidx.compose.ui.graphics.Shape = ThemeCorners(ChipCornerRadius),
    horizontalPadding: androidx.compose.ui.unit.Dp = 10.dp,
    verticalPadding: androidx.compose.ui.unit.Dp = 6.dp,
    onClick: (() -> Unit)? = null,
) {
    Box(
        modifier = Modifier
            .glassBackground(
                style = style,
                shape = shape,
                color = containerColor,
            )
            .let { if (onClick != null) it.clip(shape).clickable(onClick = onClick) else it }
            .padding(horizontal = horizontalPadding, vertical = verticalPadding),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
            color = contentColor,
        )
    }
}

// ── 宜忌分段卡片（M3 Expressive Segmented Group） ───────────────────

@Composable
private fun YiJiSegmentedSection(
    yiItems: List<String>,
    jiItems: List<String>,
) {
    val hasYi = yiItems.isNotEmpty()
    val hasJi = jiItems.isNotEmpty()
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (hasYi) {
            YiJiSegmentCard(
                title = stringResource(R.string.yi),
                items = yiItems,
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCheckCircleOutline,
                badgeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                badgeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                chipContainerColor = MaterialTheme.colorScheme.primaryContainer,
                segment = if (hasJi) GlassCardSegment.Top else GlassCardSegment.Solo,
            )
        }
        if (hasJi) {
            YiJiSegmentCard(
                title = stringResource(R.string.ji),
                items = jiItems,
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineClose,
                badgeContainerColor = MaterialTheme.colorScheme.errorContainer,
                badgeContentColor = MaterialTheme.colorScheme.onErrorContainer,
                chipContainerColor = MaterialTheme.colorScheme.errorContainer,
                segment = if (hasYi) GlassCardSegment.Bottom else GlassCardSegment.Solo,
            )
        }
    }
}

@Composable
private fun YiJiSegmentCard(
    title: String,
    items: List<String>,
    icon: ImageVector,
    badgeContainerColor: Color,
    badgeContentColor: Color,
    chipContainerColor: Color,
    segment: GlassCardSegment,
) {
    val localizer = rememberCalendarLocalizer()
    val chipContentColor = tintedGlassContentColor(chipContainerColor)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glassCardSegment(
                segment = segment,
                style = GlassStyle.Regular,
                shape = segment.toShape(CardCornerRadius),
                color = MaterialTheme.colorScheme.surfaceContainer,
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .glassBackground(
                        style = GlassStyle.Medium,
                        shape = CircleShape,
                        color = badgeContainerColor,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = badgeContentColor,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = items.size.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        FlexBox(
            modifier = Modifier.fillMaxWidth(),
            config = {
                wrap(FlexWrap.Wrap)
                justifyContent(FlexJustifyContent.Start)
                columnGap(8.dp)
                rowGap(8.dp)
            },
        ) {
            items.forEach { item ->
                TonalChip(
                    text = localizer.yiJi(item),
                    containerColor = chipContainerColor,
                    contentColor = chipContentColor,
                )
            }
        }
    }
}

// ── 时辰吉凶（去嵌套、语义色、稳定三行键值不挤压） ──────────────────

@Composable
private fun TimeSlotsSection(
    timeSlots: List<LunarTimeSlot>,
    currentSlotRange: String?,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader(title = stringResource(R.string.current_time_slot_label))
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(
                items = timeSlots,
                key = { it.timeRange },
                contentType = { "time_slot" },
            ) { slot ->
                TimeSlotItem(
                    slot = slot,
                    isCurrent = slot.timeRange == currentSlotRange,
                )
            }
        }
    }
}

@Composable
private fun TimeSlotItem(
    slot: LunarTimeSlot,
    isCurrent: Boolean,
    modifier: Modifier = Modifier,
) {
    val localizer = rememberCalendarLocalizer()
    val isYellowPath = slot.tianShenType.trim() == "黄道"
    val isAuspicious = slot.luck.trim() == "吉"

    val cardColors = if (isCurrent) {
        tintedGlassCardColors(MaterialTheme.colorScheme.secondaryContainer)
    } else {
        CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
        )
    }

    GlassCard(
        modifier = modifier.width(276.dp),
        shape = ThemeCorners(CardCornerRadius),
        style = if (isCurrent) GlassStyle.Medium else GlassStyle.Regular,
        colors = cardColors,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // 干支 + 时段
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = localizer.ganZhiPair(slot.ganZhi).ifBlank { "--" },
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = slot.timeRange,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // 语义状态标签（黄道/黑道、吉/凶区分容器色）
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (slot.tianShenType.isNotBlank()) {
                    val pathBg = if (isYellowPath) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    }
                    val pathFg = if (isYellowPath) {
                        tintedGlassContentColor(pathBg)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    TonalChip(
                        text = localizer.tianShenType(slot.tianShenType),
                        containerColor = pathBg,
                        contentColor = pathFg,
                        shape = CircleShape,
                        horizontalPadding = 10.dp,
                        verticalPadding = 4.dp,
                    )
                }
                if (slot.luck.isNotBlank()) {
                    val luckBg = if (isAuspicious) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.errorContainer
                    }
                    TonalChip(
                        text = localizer.luck(slot.luck),
                        containerColor = luckBg,
                        contentColor = tintedGlassContentColor(luckBg),
                        shape = CircleShape,
                        horizontalPadding = 10.dp,
                        verticalPadding = 4.dp,
                    )
                }
            }

            // 值神 / 冲 / 煞 —— 规范两列键值行，彻底杜绝英文挤压竖排
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassBackground(
                        style = GlassStyle.Thin,
                        shape = ThemeCorners(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                TimeSlotMetaRow(
                    label = stringResource(R.string.time_slot_deity),
                    value = localizer.tianShen(slot.tianShen).ifBlank { "-" },
                )
                TimeSlotMetaRow(
                    label = stringResource(R.string.chong_label),
                    value = localizer.chongValue(slot.chong).ifBlank { "-" },
                )
                TimeSlotMetaRow(
                    label = stringResource(R.string.sha_label),
                    value = localizer.shaValue(slot.sha).ifBlank { "-" },
                )
            }

            // 宜 / 忌 摘要（固定 2 行占位 + 始终渲染两段，保证 12 张时辰卡严格等高不跳动）
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val separator = localizer.listSeparator()
                val yiLabel = stringResource(R.string.yi)
                val yiContent = slot.yi.map(localizer::yiJi).joinToString(separator).ifBlank { "-" }
                Text(
                    text = buildAnnotatedString {
                        withStyle(
                            SpanStyle(
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.SemiBold,
                            )
                        ) {
                            append(yiLabel)
                            append("  ")
                        }
                        withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) {
                            append(yiContent)
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                val jiLabel = stringResource(R.string.ji)
                val jiContent = slot.ji.map(localizer::yiJi).joinToString(separator).ifBlank { "-" }
                Text(
                    text = buildAnnotatedString {
                        withStyle(
                            SpanStyle(
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.SemiBold,
                            )
                        ) {
                            append(jiLabel)
                            append("  ")
                        }
                        withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) {
                            append(jiContent)
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun TimeSlotMetaRow(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
    }
}

// ── 佛历 & 道历卡片（去重度嵌套与装饰竖线，扁平 M3 层次） ───────────

@Composable
private fun FotoTaoSection(
    fotoData: FotoData?,
    taoData: TaoData?,
    lunar: LunarDate?,
    currentTimeSlot: String,
    solarYear: Int
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        fotoData?.let { foto ->
            FotoCard(foto = foto, solarYear = solarYear)
        }
        taoData?.let { tao ->
            TaoCard(tao = tao, lunar = lunar, currentTimeSlot = currentTimeSlot, solarYear = solarYear)
        }
    }
}

@Composable
private fun FotoCard(foto: FotoData, solarYear: Int) {
    val localizer = rememberCalendarLocalizer()
    val warmContainer = MaterialTheme.colorScheme.tertiaryContainer
    val onWarmContainer = tintedGlassContentColor(warmContainer)

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = ThemeCorners(CardCornerRadius),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            FotoTaoHeader(
                symbol = "☸",
                title = stringResource(R.string.buddhist_calendar),
                yearLabel = stringResource(R.string.buddhist_year_value, foto.year),
                containerColor = warmContainer,
                contentColor = onWarmContainer,
            )

            // 日期 + 纪元 扁平两列指标（不套内层卡片与竖线）
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                MetricField(
                    label = stringResource(R.string.buddhist_date_label),
                    value = localizer.lunarMonthDay(foto.month, foto.day, foto.isLeapMonth),
                    modifier = Modifier.weight(1f),
                )
                MetricField(
                    label = stringResource(R.string.buddhist_era_label),
                    value = stringResource(R.string.gregorian_era_offset, solarYear, 544),
                    modifier = Modifier.weight(1f),
                )
            }

            // 星宿
            if (foto.xiu.isNotBlank()) {
                MetricField(
                    label = stringResource(R.string.buddhist_xiu_label),
                    value = localizer.xiuWithLuck(foto.xiu, foto.xiuLuck),
                    valueColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }

            // 因果犯忌
            if (foto.festivals.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.buddhist_festivals_label),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    foto.festivals.forEach { f ->
                        FotoTaoDetailItem(
                            title = localizer.fotoName(f.name),
                            subtitle = localizer.fotoResult(f.result),
                            remark = localizer.fotoRemark(f.remark),
                        )
                    }
                }
            }

            // 斋日标签
            val zhaiTags = buildList {
                if (foto.isMonthZhai) add(stringResource(R.string.foto_month_zhai))
                if (foto.isDayZhaiShuoWang) add(stringResource(R.string.foto_zhai_shuo_wang))
                if (foto.isDayZhaiSix) add(stringResource(R.string.foto_zhai_six))
                if (foto.isDayZhaiTen) add(stringResource(R.string.foto_zhai_ten))
                if (foto.isDayZhaiGuanYin) add(stringResource(R.string.foto_zhai_guan_yin))
                if (foto.isDayYangGong) add(stringResource(R.string.foto_yang_gong))
            }
            if (zhaiTags.isNotEmpty()) {
                FotoTaoTagSection(
                    title = stringResource(R.string.buddhist_zhai_label),
                    tags = zhaiTags,
                    containerColor = warmContainer,
                    contentColor = onWarmContainer,
                )
            }

            // 纪念日
            if (foto.otherFestivals.isNotEmpty()) {
                FotoTaoTagSection(
                    title = stringResource(R.string.buddhist_memorial_label),
                    tags = foto.otherFestivals.map(localizer::fotoMemorial),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = tintedGlassContentColor(MaterialTheme.colorScheme.primaryContainer),
                )
            }

            // 星宿歌诀（全卡唯一内嵌柔色底块，形成清晰视觉重心）
            if (foto.xiuSong.isNotBlank()) {
                QuoteSurfaceBlock(text = localizer.xiuSong(foto.xiu, foto.xiuSong))
            }
        }
    }
}

@Composable
private fun TaoCard(
    tao: TaoData,
    lunar: LunarDate?,
    currentTimeSlot: String,
    solarYear: Int
) {
    val localizer = rememberCalendarLocalizer()
    val coolContainer = MaterialTheme.colorScheme.primaryContainer
    val onCoolContainer = tintedGlassContentColor(coolContainer)

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = ThemeCorners(CardCornerRadius),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            FotoTaoHeader(
                symbol = "☯",
                title = stringResource(R.string.daoist_calendar),
                yearLabel = stringResource(R.string.daoist_year_value, tao.year),
                containerColor = coolContainer,
                contentColor = onCoolContainer,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                MetricField(
                    label = stringResource(R.string.daoist_date_label),
                    value = localizer.lunarMonthDay(tao.month, tao.day, tao.isLeapMonth),
                    modifier = Modifier.weight(1f),
                )
                MetricField(
                    label = stringResource(R.string.daoist_era_label),
                    value = stringResource(R.string.gregorian_era_offset, solarYear, 2697),
                    modifier = Modifier.weight(1f),
                )
            }

            val specialTags = buildList {
                if (tao.isDaySanHui) add(stringResource(R.string.tao_san_hui))
                if (tao.isDaySanYuan) add(stringResource(R.string.tao_san_yuan))
                if (tao.isDayBaJie) add(stringResource(R.string.tao_ba_jie))
                if (tao.isDayWuLa) add(stringResource(R.string.tao_wu_la))
                if (tao.isDayBaHui) add(stringResource(R.string.tao_ba_hui))
                if (tao.isDayWu) add(stringResource(R.string.tao_wu_day))
                if (tao.isDayTianShe) add(stringResource(R.string.tao_tian_she))
            }
            if (specialTags.isNotEmpty()) {
                FotoTaoTagSection(
                    title = stringResource(R.string.daoist_special_label),
                    tags = specialTags,
                    containerColor = coolContainer,
                    contentColor = onCoolContainer,
                )
            }

            if (tao.festivals.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.daoist_festivals_label),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    tao.festivals.forEach { f ->
                        FotoTaoDetailItem(
                            title = localizer.taoName(f.name),
                            subtitle = "",
                            remark = localizer.taoRemark(f.remark),
                        )
                    }
                }
            }

            val chronicle = localizer.taoFullChronicle(tao, lunar, currentTimeSlot)
            if (chronicle.isNotBlank()) {
                QuoteSurfaceBlock(text = chronicle)
            }
        }
    }
}

@Composable
private fun FotoTaoHeader(
    symbol: String,
    title: String,
    yearLabel: String,
    containerColor: Color,
    contentColor: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .glassBackground(
                    style = GlassStyle.Medium,
                    shape = CircleShape,
                    color = containerColor,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = symbol,
                style = MaterialTheme.typography.titleMedium,
                color = contentColor,
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        TonalChip(
            text = yearLabel,
            containerColor = containerColor,
            contentColor = contentColor,
            shape = CircleShape,
            horizontalPadding = 12.dp,
            verticalPadding = 6.dp,
        )
    }
}

@Composable
private fun MetricField(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = valueColor,
        )
    }
}

@Composable
private fun QuoteSurfaceBlock(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .glassBackground(
                style = GlassStyle.Thin,
                shape = ThemeCorners(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            lineHeight = 20.sp,
        )
    }
}

@Composable
private fun FotoTaoDetailItem(
    title: String,
    subtitle: String,
    remark: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glassBackground(
                style = GlassStyle.Thin,
                shape = ThemeCorners(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (subtitle.isNotBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        if (remark.isNotBlank()) {
            Text(
                text = remark,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 18.sp,
            )
        }
    }
}

@Composable
private fun FotoTaoTagSection(
    title: String,
    tags: List<String>,
    containerColor: Color,
    contentColor: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlexBox(
            modifier = Modifier.fillMaxWidth(),
            config = {
                wrap(FlexWrap.Wrap)
                justifyContent(FlexJustifyContent.Start)
                columnGap(8.dp)
                rowGap(8.dp)
            },
        ) {
            tags.forEach { tag ->
                TonalChip(
                    text = tag,
                    containerColor = containerColor,
                    contentColor = contentColor,
                )
            }
        }
    }
}

// ── 详细信息卡片（统一全宽堆叠，杜绝半宽长句换行与左右不平衡） ──────

@Composable
private fun DetailInfoCard(
    lunar: LunarDate,
    onOpenMansion: () -> Unit = {},
    onOpenClashZodiac: () -> Unit = {},
) {
    val localizer = rememberCalendarLocalizer()

    val star28Label = remember(lunar.star28, localizer) {
        if (lunar.star28.isNotBlank()) localizer.star28Mansion(lunar.star28) else null
    }
    val chongLabel = remember(lunar.chong, localizer) {
        if (lunar.chong.isNotBlank()) localizer.chongFull(lunar.chong) else null
    }
    val liFa = remember(lunar, localizer, star28Label) {
        listOfNotNull(
            if (lunar.jianChu.isNotBlank()) localizer.jianChuDay(lunar.jianChu) else null,
            star28Label,
            lunar.naYin.takeIf { it.isNotBlank() }?.let(localizer::naYin),
        )
    }
    val shenSha = remember(lunar, localizer, chongLabel) {
        listOfNotNull(
            chongLabel,
            if (lunar.sha.isNotBlank()) localizer.shaFull(lunar.sha) else null,
            lunar.zhiShen.takeIf { it.isNotBlank() }?.let(localizer::tianShen),
        )
    }
    val pengZu = remember(lunar, localizer) {
        listOfNotNull(
            lunar.pengZuGan.takeIf { it.isNotBlank() }?.let(localizer::pengZuGan),
            lunar.pengZuZhi.takeIf { it.isNotBlank() }?.let(localizer::pengZuZhi),
        )
    }
    val taiShen = remember(lunar, localizer) {
        listOfNotNull(
            lunar.taiShen.takeIf { it.isNotBlank() }?.let(localizer::taiShen),
            lunar.nineStar.takeIf { it.isNotBlank() }?.let(localizer::nineStar),
        )
    }
    val jiShen = remember(lunar.dayJiShen, localizer) {
        lunar.dayJiShen.split(" ").filter { it.isNotBlank() }.map(localizer::shenSha)
    }
    val xiongSha = remember(lunar.dayXiongSha, localizer) {
        lunar.dayXiongSha.split(" ").filter { it.isNotBlank() }.map(localizer::shenSha)
    }

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = ThemeCorners(CardCornerRadius),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 吉神方位三列柔色卡
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.jishen_direction),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DirectionTile(
                        label = stringResource(R.string.xi_shen),
                        direction = localizer.direction(lunar.xiShen),
                        icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineEmojiFace,
                        iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        iconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    DirectionTile(
                        label = stringResource(R.string.cai_shen),
                        direction = localizer.direction(lunar.caiShen),
                        icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSunny,
                        iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        iconColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                    DirectionTile(
                        label = stringResource(R.string.fu_shen),
                        direction = localizer.direction(lunar.fuShen),
                        icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCompass,
                        iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        iconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }

            if (liFa.isNotEmpty()) {
                DetailTagGroup(
                    title = stringResource(R.string.calendar_elements),
                    items = liFa,
                    onItemClick = { label ->
                        if (label == star28Label) onOpenMansion()
                    },
                    isItemClickable = { it == star28Label },
                )
            }

            if (shenSha.isNotEmpty()) {
                DetailTagGroup(
                    title = stringResource(R.string.chong_sha_zhishen),
                    items = shenSha,
                    onItemClick = { label ->
                        if (label == chongLabel) onOpenClashZodiac()
                    },
                    isItemClickable = { it == chongLabel },
                )
            }

            if (taiShen.isNotEmpty()) {
                DetailTagGroup(
                    title = stringResource(R.string.taishen_nine_star),
                    items = taiShen,
                )
            }

            // 彭祖百忌为完整长句，使用全宽清单块而不是气泡胶囊
            if (pengZu.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.pengzu_taboos),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .glassBackground(
                                style = GlassStyle.Thin,
                                shape = ThemeCorners(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        pengZu.forEach { line ->
                            Text(
                                text = line,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                lineHeight = 19.sp,
                            )
                        }
                    }
                }
            }

            if (jiShen.isNotEmpty()) {
                DetailTagGroup(
                    title = stringResource(R.string.jishen_yiqu),
                    items = jiShen,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                )
            }

            if (xiongSha.isNotEmpty()) {
                DetailTagGroup(
                    title = stringResource(R.string.xiongshen_yiji),
                    items = xiongSha,
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                )
            }
        }
    }
}

@Composable
private fun DetailTagGroup(
    title: String,
    items: List<String>,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    isItemClickable: (String) -> Boolean = { false },
    onItemClick: (String) -> Unit = {},
) {
    val isNeutral = containerColor == MaterialTheme.colorScheme.surfaceContainerLow
    val contentColor = if (isNeutral) {
        MaterialTheme.colorScheme.onSurface
    } else {
        tintedGlassContentColor(containerColor)
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlexBox(
            modifier = Modifier.fillMaxWidth(),
            config = {
                wrap(FlexWrap.Wrap)
                justifyContent(FlexJustifyContent.Start)
                columnGap(8.dp)
                rowGap(8.dp)
            },
        ) {
            items.forEach { item ->
                val clickable = isItemClickable(item)
                TonalChip(
                    text = item,
                    containerColor = if (clickable) MaterialTheme.colorScheme.primaryContainer else containerColor,
                    contentColor = if (clickable) MaterialTheme.colorScheme.onPrimaryContainer else contentColor,
                    onClick = if (clickable) ({ onItemClick(item) }) else null,
                )
            }
        }
    }
}

@Composable
private fun RowScope.DirectionTile(
    label: String,
    direction: String,
    icon: ImageVector,
    iconContainerColor: Color,
    iconColor: Color,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .weight(1f)
            .glassBackground(
                style = GlassStyle.Thin,
                shape = ThemeCorners(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            )
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .glassBackground(
                    style = GlassStyle.Medium,
                    shape = CircleShape,
                    color = iconContainerColor,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(18.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        Text(
            text = direction,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun InfoChip(
    icon: ImageVector,
    label: String,
    onClick: (() -> Unit)? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .glassBackground(
                style = GlassStyle.Thin,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            )
            .let { if (onClick != null) it.clip(CircleShape).clickable(onClick = onClick) else it }
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(14.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun UpcomingFestivalListRow(
    item: UpcomingFestivalItem,
    today: LocalDate,
    onClick: () -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    val icon = festivalIconFor(item)
    val typeLabel = when (item.type) {
        FestivalType.SolarTerm -> stringResource(R.string.solar_term_label)
        FestivalType.LunarFestival -> stringResource(R.string.lunar_festival_label)
        FestivalType.SolarFestival -> stringResource(R.string.intl_festival_label)
        FestivalType.LegalHoliday -> stringResource(R.string.legal_holiday_label)
    }
    val iconContainer = when (item.type) {
        FestivalType.SolarTerm -> MaterialTheme.colorScheme.primaryContainer
        FestivalType.LunarFestival -> MaterialTheme.colorScheme.tertiaryContainer
        FestivalType.SolarFestival -> MaterialTheme.colorScheme.secondaryContainer
        FestivalType.LegalHoliday -> MaterialTheme.colorScheme.errorContainer
    }
    val iconTint = when (item.type) {
        FestivalType.SolarTerm -> MaterialTheme.colorScheme.onPrimaryContainer
        FestivalType.LunarFestival -> MaterialTheme.colorScheme.onTertiaryContainer
        FestivalType.SolarFestival -> MaterialTheme.colorScheme.onSecondaryContainer
        FestivalType.LegalHoliday -> MaterialTheme.colorScheme.onErrorContainer
    }
    val isToday = item.date == today
    val remaining = item.date.toEpochDay() - today.toEpochDay()
    val daysLabel = when {
        isToday -> stringResource(R.string.today)
        remaining > 0 -> stringResource(R.string.days_until, remaining.toInt())
        else -> remember(item.date, locale) { item.date.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, locale) }
    }
    val dateLabel = remember(item.date, locale) { formatCalendarMonthDay(item.date.monthValue, item.date.dayOfMonth, locale) }
    val segment = GlassCardSegment.Solo

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glassCardSegment(
                segment = segment,
                style = GlassStyle.Regular,
                shape = segment.toShape(CardCornerRadius),
                color = MaterialTheme.colorScheme.surfaceContainer,
            )
            .clip(ThemeCorners(CardCornerRadius)).clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .glassBackground(
                    style = GlassStyle.Medium,
                    shape = CircleShape,
                    color = iconContainer,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = localizedFestivalName(item.name, item.type),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "$typeLabel · $dateLabel",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        val countdownBg = if (isToday) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        }
        val countdownFg = if (isToday) {
            tintedGlassContentColor(countdownBg)
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }
        TonalChip(
            text = daysLabel,
            containerColor = countdownBg,
            contentColor = countdownFg,
            shape = CircleShape,
            horizontalPadding = 10.dp,
            verticalPadding = 5.dp,
        )
    }
}

private fun getCurrentTimeSlot(timeSlots: List<LunarTimeSlot>): LunarTimeSlot? {
    if (timeSlots.isEmpty()) return null
    val now = Calendar.getInstance()
    val nowMinutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)

    return timeSlots.firstOrNull { slot ->
        val range = slot.timeRange.split("-")
        if (range.size != 2) return@firstOrNull false
        val start = parseHmMinutes(range[0]) ?: return@firstOrNull false
        val end = parseHmMinutes(range[1]) ?: return@firstOrNull false
        nowMinutes in start..end
    }
}

private fun parseHmMinutes(hm: String): Int? {
    val parts = hm.trim().split(":")
    if (parts.size != 2) return null
    val h = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    return h * 60 + m
}

private fun festivalIconFor(item: UpcomingFestivalItem): ImageVector {
    return festivalIconFor(item.name, item.type)
}

private fun festivalIconFor(name: String, type: FestivalType): ImageVector {
    val lower = name.lowercase(java.util.Locale.ROOT)
    return when (type) {
        FestivalType.SolarTerm -> {
            when {
                name.contains("立春") || name.contains("惊蛰") || name.contains("春分") -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSpring
                name.contains("雨水") || name.contains("谷雨") -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRain
                name.contains("清明") -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTombSweeping
                name.contains("立夏") || name.contains("小满") || name.contains("芒种") || name.contains("夏至") -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSummer
                name.contains("暑") -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineHeat
                name.contains("立秋") || name.contains("白露") || name.contains("秋分") || name.contains("寒露") -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAutumn
                name.contains("霜降") -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFrost
                name.contains("立冬") || name.contains("冬至") -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineWinter
                name.contains("雪") -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSnow
                name.contains("寒") -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCold
                else -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSunny
            }
        }

        FestivalType.LunarFestival -> {
            when {
                name.contains("春") || name.contains("除夕") -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineNewYear
                name.contains("元宵") -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLantern
                name.contains("端午") -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDragonBoat
                name.contains("中秋") -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMidAutumn
                name.contains("重阳") || name.contains("重陽") -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAutumn
                name.contains("腊八") || name.contains("臘八") -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCold
                else -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMagic
            }
        }

        FestivalType.SolarFestival -> {
            when {
                name.contains("元旦") || lower.contains("new year") -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineNewYear
                name.contains("妇女") || name.contains("植树") || name.contains("青年") || lower.contains("spring") || lower.contains("easter") -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSpring
                name.contains("儿童") || name.contains("建军") || lower.contains("summer") -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSummer
                name.contains("教师") || name.contains("感恩") || lower.contains("thanksgiving") || lower.contains("halloween") -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAutumn
                name.contains("圣诞") || name.contains("聖誕") || name.contains("平安夜") || lower.contains("christmas") -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSnow
                else -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineStar
            }
        }

        FestivalType.LegalHoliday -> {
            when {
                name.contains("春节") || name.contains("春節") || name.contains("元旦") || name.contains("除夕") ||
                    name.contains("年初") || name.contains("新年") || lower.contains("new year") || lower.contains("tet") -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineNewYear
                name.contains("清明") || name.contains("扫墓") || name.contains("掃墓") || lower.contains("tomb") -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTombSweeping
                name.contains("劳动") || name.contains("勞動") || name.contains("勤劳") || lower.contains("labor") || lower.contains("labour") || lower.contains("worker") || lower.contains("may day") -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLabor
                name.contains("端午") || lower.contains("dragon boat") -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDragonBoat
                name.contains("中秋") || name.contains("秋夕") || lower.contains("mid-autumn") || lower.contains("chuseok") -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMidAutumn
                name.contains("国庆") || name.contains("國慶") || name.contains("建国") || name.contains("独立") || name.contains("獨立") ||
                    name.contains("统一") || name.contains("共和国") || lower.contains("national") || lower.contains("independence") ||
                    lower.contains("republic") || lower.contains("unity") || lower.contains("constitution") -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineNationalDay
                name.contains("圣诞") || name.contains("聖誕") || lower.contains("christmas") || lower.contains("noël") || lower.contains("weihnacht") -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSnow
                name.contains("春分") || name.contains("复活") || name.contains("復活") || lower.contains("easter") || lower.contains("spring") -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSpring
                name.contains("秋分") || name.contains("感恩") || lower.contains("thanksgiving") || lower.contains("autumn") -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAutumn
                else -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineHoliday
            }
        }
    }
}

private fun zodiacIconFor(zodiac: String): ImageVector {
    return when (zodiac.trim()) {
        "鼠" -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRat
        "牛" -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineOx
        "虎" -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTiger
        "兔" -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRabbit
        "龙" -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDragon
        "蛇" -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSnake
        "马" -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineHorse
        "羊" -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineGoat
        "猴" -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMonkey
        "鸡" -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRooster
        "狗" -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDog
        "猪" -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePig
        else -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePets
    }
}

private fun constellationIconFor(constellation: String): ImageVector {
    return when (constellation.trim().removeSuffix("座")) {
        "白羊" -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAries
        "金牛" -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTaurus
        "双子" -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineGemini
        "巨蟹" -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCancer
        "狮子" -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLeo
        "处女" -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineVirgo
        "天秤" -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLibra
        "天蝎" -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineScorpio
        "射手" -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSagittarius
        "摩羯" -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCapricorn
        "水瓶" -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAquarius
        "双鱼" -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePisces
        else -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineStar
    }
}
