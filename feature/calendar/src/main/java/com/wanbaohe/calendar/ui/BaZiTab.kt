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

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.outlined.Check
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.glass.tintedGlassCardColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wanbaohe.base.ui.picker.ChineseDatePickerDialog
import com.wanbaohe.base.ui.utils.Animation.StaggeredAnimatedItem
import com.shifenmiao.theme.AppTheme
import com.wanbaohe.calendar.R
import com.wanbaohe.calendar.data.CalendarUiState
import com.wanbaohe.calendar.data.CHINESE_HOUR_SLOTS
import com.wanbaohe.calendar.data.DaYunItem
import com.wanbaohe.calendar.data.LunarCalendarCalculator
import com.wanbaohe.calendar.data.getChineseHourSlot
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import java.time.LocalDate
import com.t8rin.imagetoolbox.core.resources.icons.Check
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCalendar
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMagic
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem


/**
 * 八字 Tab
 *
 * 显示：生辰八字四柱、大运走势、五行分布、流年详批
 */
@Composable
fun BaZiTab(
    state: CalendarUiState,
    onSelectDate: (Int, Int, Int) -> Unit,
    onSelectHour: (Int) -> Unit,
    onShare: () -> Unit,
    onAiBaZiClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val localizer = rememberCalendarLocalizer()
    var showDatePicker by remember { mutableStateOf(false) }
    val baZi = state.baZiData ?: return
    val baZiLunar = remember(state.baZiYear, state.baZiMonth, state.baZiDay) {
        LunarCalendarCalculator.solarToLunar(state.baZiYear, state.baZiMonth, state.baZiDay)
    }
    val selectedHourSlot = getChineseHourSlot(state.baZiHour)

    if (showDatePicker) {
        ChineseDatePickerDialog(
            initialDate = LocalDate.of(state.baZiYear, state.baZiMonth, state.baZiDay),
            onDateSelected = { date ->
                onSelectDate(date.year, date.monthValue, date.dayOfMonth)
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false },
            minYear = 1900,
            maxYear = 2100
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        StaggeredAnimatedItem(index = 0) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = stringResource(
                            R.string.date_ymd_format,
                            state.baZiYear, state.baZiMonth, state.baZiDay
                        ),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Normal),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${stringResource(R.string.lunar_label)} ${localizer.lunarMonthDay(baZiLunar.month, baZiLunar.day, baZiLunar.isLeapMonth)} · ${localizer.chineseHourName(selectedHourSlot)}",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(onClick = { showDatePicker = true }) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCalendar,
                        contentDescription = stringResource(R.string.select_bazi_date),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        StaggeredAnimatedItem(index = 1) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(CHINESE_HOUR_SLOTS) { option ->
                    val isSelected = state.baZiHour == option.hour
                    val bgColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer
                    val textColor = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                    val labelColor = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface

                    Box(
                        modifier = Modifier
                            .height(52.dp)
                            .glassBackground(
                                shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
                                color = bgColor
                            )
                            .clickable { onSelectHour(option.hour) }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Column(horizontalAlignment = if (isSelected) Alignment.Start else Alignment.CenterHorizontally) {
                                Text(
                                    text = localizer.chineseHourChipLabel(option),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = labelColor
                                )
                                Text(
                                    text = option.timeRange,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp,
                                    color = textColor.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // ── 生辰八字卡片 ──────────────────────────────────────
        StaggeredAnimatedItem(index = 2) {
            NatalChartCard(baZi = baZi)
        }

        Spacer(modifier = Modifier.height(16.dp))

        // ── 大运走势卡片 ──────────────────────────────────────
        StaggeredAnimatedItem(index = 3) {
            DaYunCard(daYunList = state.daYunList)
        }

        Spacer(modifier = Modifier.height(16.dp))

        // ── 五行分布卡片 ──────────────────────────────────────
        StaggeredAnimatedItem(index = 4) {
            WuXingCard(wuXingDist = baZi.wuXingDistribution)
        }

        Spacer(modifier = Modifier.height(16.dp))

        // ── 流年详批卡片 ──────────────────────────────────────
        StaggeredAnimatedItem(index = 5) {
            state.fortuneData?.let { fortune ->
                FortuneCard(fortune = fortune)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // ── 底部 Wisdom 卡片 ──────────────────────────────────
        StaggeredAnimatedItem(index = 6) {
            WisdomCard()
        }

        Spacer(modifier = Modifier.height(16.dp))

        // ── AI 解盘入口 ────────────────────────────────────────
        StaggeredAnimatedItem(index = 7) {
            AiBaZiCard(onClick = onAiBaZiClick)
        }

        Spacer(modifier = Modifier.height(16.dp))

        StaggeredAnimatedItem(index = 8) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                FilledTonalButton(
                    onClick = onShare,
                    colors = AppTheme.colors.filledTonalButtonColors()
                ) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineShare,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.share_current_tab),
                        modifier = Modifier.padding(start = 6.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}


/** 生辰八字卡片 */
@Composable
private fun NatalChartCard(
    baZi: com.wanbaohe.calendar.data.BaZiData
) {
    val localizer = rememberCalendarLocalizer()
    val pillars = listOf(baZi.yearPillar, baZi.monthPillar, baZi.dayPillar, baZi.hourPillar)
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = ThemeCorners(16.dp),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            // 标题行
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.natal_chart_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = stringResource(R.string.natal_chart),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = localizer.baziDayMaster(baZi.dayMaster),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${localizer.baziStrength(baZi.strength)} · ${localizer.baziFavorable(baZi.favorableElements)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 十神行
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                pillars.forEach {
                    Text(
                        text = localizer.shiShen(it.shiShen),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (it.shiShen == "日主") MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 天干行
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                pillars.forEach {
                    PillarBox(
                        text = localizer.stemLabel(it.tianGan),
                        isChinese = localizer.isChinese,
                        isHighlight = it.shiShen == "日主",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 地支行
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                pillars.forEach {
                    PillarBox(
                        text = localizer.branchLabel(it.diZhi),
                        isChinese = localizer.isChinese,
                        isHighlight = false,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 柱名行
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    stringResource(R.string.year_pillar),
                    stringResource(R.string.month_pillar),
                    stringResource(R.string.day_pillar),
                    stringResource(R.string.hour_pillar)
                ).forEach {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

/** 八字方格 */
@Composable
private fun PillarBox(
    text: String,
    isChinese: Boolean,
    isHighlight: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .height(60.dp)
            .glassBackground(
                shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
                color = if (isHighlight) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceContainer
            )
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = if (isChinese) {
                MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 28.sp
                )
            } else {
                MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    lineHeight = 16.sp
                )
            },
            color = if (isHighlight) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2
        )
    }
}

/** 大运走势卡片：宽度足够时平铺全部大运，窄屏退化为可横向滑动的时间轴 */
@Composable
private fun DaYunCard(daYunList: List<DaYunItem>) {
    val localizer = rememberCalendarLocalizer()
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = ThemeCorners(16.dp),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            val spacing = 10.dp
            val minStepWidth = if (localizer.isChinese) 88.dp else 112.dp
            // 当前宽度能完整容纳几步；容不下才启用横向滚动
            val columns = ((maxWidth.value + spacing.value) / (minStepWidth.value + spacing.value))
                .toInt().coerceAtLeast(1)
            val needsScroll = daYunList.size > columns

            Column(modifier = Modifier.fillMaxWidth()) {
                // 标题行：右侧露出的半截格子本身就是可滑动的信号，不再额外写提示文案
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMagic,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.dayun_trend),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (daYunList.isNotEmpty()) {
                    if (needsScroll) {
                        // 初始就把当前大运带进视野，并保留前一步作为上下文
                        val currentIndex = daYunList.indexOfFirst { it.isCurrent }.coerceAtLeast(0)
                        val listState = rememberLazyListState()
                        LaunchedEffect(currentIndex) {
                            if (currentIndex > 0) {
                                listState.scrollToItem(currentIndex - 1)
                            }
                        }
                        LazyRow(
                            state = listState,
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing),
                            contentPadding = PaddingValues(end = 4.dp)
                        ) {
                            items(daYunList, key = { it.startYear }) { item ->
                                DaYunStep(
                                    item = item,
                                    localizer = localizer,
                                    modifier = Modifier.width(minStepWidth)
                                )
                            }
                        }
                    } else {
                        // 宽屏：所有大运等宽平铺，不留空白也不裁切任何一步
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing)
                        ) {
                            daYunList.forEach { item ->
                                DaYunStep(
                                    item = item,
                                    localizer = localizer,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // 当前大运说明
                daYunList.find { it.isCurrent }?.let { current ->
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .glassBackground(
                                style = GlassStyle.Medium,
                                shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
                                color = MaterialTheme.colorScheme.surfaceContainer
                            )
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 3.dp, height = 28.dp)
                                .clip(ThemeCorners(2.dp))
                                .background(MaterialTheme.colorScheme.onPrimaryContainer)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = stringResource(
                                R.string.current_dayun,
                                localizer.ganZhiPair(current.ganZhi),
                                localizer.baziDaYunDesc(current.ganZhi)
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 20.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

/** 单步大运：高度由内容撑开，年份不换行，彻底避免干支被裁切 */
@Composable
private fun DaYunStep(
    item: DaYunItem,
    localizer: CalendarLocalizer,
    modifier: Modifier = Modifier
) {
    val gan = item.ganZhi.take(1)
    val zhi = item.ganZhi.drop(1).take(1)
    val shape = ThemeCorners(OneBoxDesignSystem.mediumRadius)
    val containerColor = if (item.isCurrent) MaterialTheme.colorScheme.primaryContainer
    else MaterialTheme.colorScheme.surfaceContainer
    val inkColor = if (item.isCurrent) MaterialTheme.colorScheme.onPrimaryContainer
    else MaterialTheme.colorScheme.onSurface
    val subInkColor = if (item.isCurrent) MaterialTheme.colorScheme.onPrimaryContainer
    else MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = modifier
            .glassBackground(
                style = GlassStyle.Medium,
                shape = shape,
                color = containerColor
            )
            .padding(horizontal = 8.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.dayun_year_range, item.startYear, item.startYear + 9),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium
            ),
            color = subInkColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false
        )

        Spacer(modifier = Modifier.height(10.dp))

        if (localizer.isChinese) {
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = gan,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp
                    ),
                    color = inkColor
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = zhi,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp
                    ),
                    color = inkColor
                )
            }
        } else {
            Text(
                text = localizer.ganZhiPair(item.ganZhi),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    lineHeight = 18.sp
                ),
                color = inkColor,
                textAlign = TextAlign.Center,
                maxLines = 2
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 底部状态位固定高度，保证每一步等高；当前步用圆点 + 徽标突出
        Box(
            modifier = Modifier.height(16.dp),
            contentAlignment = Alignment.Center
        ) {
            if (item.isCurrent) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onPrimaryContainer)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = stringResource(R.string.dayun_current),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(width = 16.dp, height = 2.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )
            }
        }
    }
}

/** 五行分布卡片 */
@Composable
private fun WuXingCard(wuXingDist: Map<String, Float>) {
    val localizer = rememberCalendarLocalizer()
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = ThemeCorners(16.dp),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = stringResource(R.string.wuxing_dist),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 五行列表
            val wuXingColors = mapOf(
                "水" to MaterialTheme.colorScheme.onTertiaryContainer,
                "火" to MaterialTheme.colorScheme.onErrorContainer,
                "金" to MaterialTheme.colorScheme.onSecondaryContainer,
                "木" to MaterialTheme.colorScheme.onPrimaryContainer,
                "土" to MaterialTheme.colorScheme.outline
            )
            val wuXingStrength = mapOf(
                0f..15f to stringResource(R.string.very_weak),
                15f..30f to stringResource(R.string.balanced),
                30f..100f to stringResource(R.string.extremely_strong)
            )

            wuXingDist.entries.sortedByDescending { it.value }.forEach { (element, value) ->
                val strength = wuXingStrength.entries.find { value in it.key }?.value
                    ?: stringResource(R.string.balanced)
                val color = wuXingColors[element] ?: MaterialTheme.colorScheme.onPrimaryContainer

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${localizer.element(element)} ($strength)",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = color,
                        maxLines = 1,
                        modifier = Modifier.width(if (localizer.isChinese) 88.dp else 132.dp)
                    )
                    LinearProgressIndicator(
                        progress = { (value / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .weight(1f)
                            .height(8.dp)
                            .clip(ThemeCorners(4.dp)),
                        color = color,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${value.toInt()}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(40.dp),
                        textAlign = TextAlign.End
                    )
                }
            }
        }
    }
}

/** 流年详批卡片 */
@Composable
private fun FortuneCard(fortune: com.wanbaohe.calendar.data.FortuneData) {
    val localizer = rememberCalendarLocalizer()
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = ThemeCorners(16.dp),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            // 标题行
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.yearly_fortune),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Box(
                    modifier = Modifier
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant,
                            ThemeCorners(16.dp)
                        )
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.switch_year),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 年份与运势
            Row(verticalAlignment = Alignment.Top) {
                // 年份标签
                Box(
                    modifier = Modifier
                        .glassBackground(
                            shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
                            color = MaterialTheme.colorScheme.primaryContainer
                        )
                        .padding(horizontal = 12.dp, vertical = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (localizer.isChinese && fortune.ganZhiYear.length >= 2) {
                            Text(
                                text = fortune.ganZhiYear.substring(0, 1),
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = fortune.ganZhiYear.substring(1, 2),
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        } else {
                            Text(
                                text = localizer.ganZhiPair(fortune.ganZhiYear),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    lineHeight = 18.sp
                                ),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.width(64.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${fortune.year}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(16.dp))

                // 运势描述
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = localizer.baziFortuneTitle(fortune.templateIndex, fortune.title),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = localizer.baziFortuneDesc(fortune.templateIndex, fortune.description),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 20.sp
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // 标签
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FortuneTag(
                            text = stringResource(R.string.fortune_score, fortune.fortuneScore),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        FortuneTag(
                            text = stringResource(R.string.career_level, localizer.baziCareerLevel(fortune.careerLevel)),
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 月运势网格
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                fortune.monthlyFortunes.forEach { mf ->
                    MonthFortuneCard(
                        fortune = mf,
                        localizer = localizer,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun FortuneTag(text: String, color: Color) {
    Box(
        modifier = Modifier
            .border(1.dp, color, ThemeCorners(OneBoxDesignSystem.mediumRadius))
            .padding(horizontal = 10.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = color
        )
    }
}

@Composable
private fun MonthFortuneCard(
    fortune: com.wanbaohe.calendar.data.MonthlyFortune,
    localizer: CalendarLocalizer,
    modifier: Modifier = Modifier
) {
    val tagColor = when (fortune.tagType) {
        "positive" -> MaterialTheme.colorScheme.onPrimaryContainer
        "negative" -> MaterialTheme.colorScheme.onErrorContainer
        else -> MaterialTheme.colorScheme.onTertiaryContainer
    }

    GlassCard(
        modifier = modifier,
        shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = "${localizer.monthName(fortune.monthNumber)} · ${localizer.ganZhiPair(fortune.ganZhi)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = localizer.baziMonthKeyword(fortune.templateIndex, fortune.keyword),
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = localizer.baziMonthTag(fortune.templateIndex, fortune.tag),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = tagColor,
                maxLines = 2
            )
        }
    }
}

/** Wisdom 卡片 */
@Composable
private fun WisdomCard() {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = ThemeCorners(16.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.wisdom_cycles),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.wisdom_desc),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

// ─── 工具函数 ────────────────────────────────────────────────

/** AI 解盘卡片 */
@Composable
private fun AiBaZiCard(onClick: () -> Unit) {
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = ThemeCorners(16.dp),
        colors = tintedGlassCardColors(MaterialTheme.colorScheme.primaryContainer)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .glassBackground(
                        shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMagic,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.bazi_ai_interpret_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = stringResource(R.string.bazi_ai_interpret_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            FilledTonalButton(
                onClick = onClick,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            ) {
                Text(
                    text = stringResource(R.string.bazi_ai_interpret_btn),
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}

