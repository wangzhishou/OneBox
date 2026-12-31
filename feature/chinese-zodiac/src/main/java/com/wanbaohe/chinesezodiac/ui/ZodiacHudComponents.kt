package com.wanbaohe.chinesezodiac.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAutoFix
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFavorite
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSwapHoriz
import com.wanbaohe.chinesezodiac.R
import com.wanbaohe.chinesezodiac.model.ChineseZodiacUiState
import com.wanbaohe.core.interfaces.chinesezodiac.ChineseZodiacProfile
import com.wanbaohe.core.interfaces.chinesezodiac.ZodiacRelationType
import com.wanbaohe.core.interfaces.chinesezodiac.ZodiacStageMode
import com.wanbaohe.core.ui.widget.glass.GlassCustomSlider
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassSegmentedButtonRow
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import kotlin.math.roundToInt

/**
 * 十二生肖舞台统一液态玻璃面板（零硬描边，层次全靠 GlassStyle 浓淡与 MaterialTheme.colorScheme 区分）
 */
@Composable
internal fun ZodiacGlassPanel(
    modifier: Modifier = Modifier,
    style: GlassStyle = GlassStyle.Regular,
    shape: Shape = RoundedCornerShape(22.dp),
    contentPadding: PaddingValues = PaddingValues(12.dp),
    content: @Composable () -> Unit,
) {
    GlassSurface(
        modifier = modifier,
        style = style,
        shape = shape,
        borderWidth = 0.dp,
    ) {
        Box(modifier = Modifier.padding(contentPadding)) {
            content()
        }
    }
}

/**
 * 上方信息头卡：年柱字牌（合盘时为双方地支）+ 生肖、纳音与时辰，点击直达百科或切换合盘伴侣。
 */
@Composable
internal fun ZodiacStageHeader(
    state: ChineseZodiacUiState,
    onHeaderClick: () -> Unit,
    onTodayBadgeClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val z = state.activeZodiac
    val info = state.yearInfo

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ZodiacGlassPanel(
            style = GlassStyle.Regular,
            shape = RoundedCornerShape(24.dp),
            contentPadding = PaddingValues(start = 10.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .clickable(onClick = onHeaderClick),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (state.mode == ZodiacStageMode.SYNASTRY) {
                    SynastryBranches(first = z, second = state.partnerZodiac)
                } else {
                    YearPillar(info = info)
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (state.mode == ZodiacStageMode.SYNASTRY) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "${stringResource(zodiacNameRes(z.index))} × ${stringResource(zodiacNameRes(state.partnerZodiac.index))}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${state.synastry.overallScore}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = colorScheme.onPrimaryContainer,
                            )
                        }
                        Text(
                            text = stringResource(relationTypeLabelRes(state.synastry.relationType)),
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.onTertiaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(zodiacNameRes(z.index)),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(zodiacTitleRes(z.index)),
                                style = MaterialTheme.typography.labelMedium,
                                color = colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = "${info.effectiveYear} · ${stringResource(naYinNameRes(info.naYinKey))} · ${z.doubleHourRange}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Outlined.LineKeyboardArrowRight,
                    contentDescription = null,
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
                )
            }
        }

        if (info.beforeLiChunAdjusted && state.mode != ZodiacStageMode.SYNASTRY) {
            ZodiacGlassPanel(
                style = GlassStyle.Thin,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp),
            ) {
                Text(
                    text = stringResource(
                        R.string.cz_lichun_adjusted_badge,
                        info.inputYear,
                        info.liChunMonth,
                        info.liChunDay,
                        info.effectiveYear,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onTertiaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else if (state.mode != ZodiacStageMode.SYNASTRY && state.todayAlmanac != null && state.todayDayRelation != null) {
            val rel = state.todayDayRelation
            if (rel == ZodiacRelationType.SAN_HE || rel == ZodiacRelationType.LIU_HE || rel == ZodiacRelationType.LIU_CHONG || rel == ZodiacRelationType.SAME) {
                val badgeColor = when (rel) {
                    ZodiacRelationType.LIU_CHONG -> colorScheme.error
                    ZodiacRelationType.LIU_HE -> colorScheme.onTertiaryContainer
                    else -> colorScheme.onPrimaryContainer
                }
                ZodiacGlassPanel(
                    style = GlassStyle.Thin,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onTodayBadgeClick),
                ) {
                    Text(
                        text = stringResource(
                            R.string.cz_today_harmony_fmt,
                            state.todayAlmanac.ganZhiDay,
                            stringResource(relationTypeLabelRes(rel)),
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * 底部控制坞：按模式展示关系开关 / 合盘仪表 / 干支字尺，舞台与合盘附十二地支横条，底行为模式切换与 AI 解读。
 */
@Composable
internal fun ZodiacBottomDock(
    state: ChineseZodiacUiState,
    allZodiacs: List<ChineseZodiacProfile>,
    onSelectMode: (ZodiacStageMode) -> Unit,
    onSelectZodiac: (Int) -> Unit,
    onToggleRelationFlag: (Int) -> Unit,
    onToggleCompareCurrentYear: () -> Unit,
    onSelectYear: (Int) -> Unit,
    onOpenPartnerPicker: () -> Unit,
    onSwapSynastry: () -> Unit,
    onOpenAiPanel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        when (state.mode) {
            ZodiacStageMode.STAGE -> Unit

            ZodiacStageMode.RELATIONS -> {
                // 三合 / 六合 / 六冲连线开关，配色与方位盘一致
                ZodiacGlassPanel(
                    style = GlassStyle.Medium,
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            RelationToggleChip(
                                label = stringResource(R.string.cz_relation_sanhe),
                                active = state.showSanHe,
                                role = BranchRole.SAN_HE,
                                onClick = { onToggleRelationFlag(1) },
                                modifier = Modifier.weight(1f),
                            )
                            RelationToggleChip(
                                label = stringResource(R.string.cz_relation_liuhe),
                                active = state.showLiuHe,
                                role = BranchRole.LIU_HE,
                                onClick = { onToggleRelationFlag(2) },
                                modifier = Modifier.weight(1f),
                            )
                            RelationToggleChip(
                                label = stringResource(R.string.cz_relation_liuchong),
                                active = state.showLiuChong,
                                role = BranchRole.LIU_CHONG,
                                onClick = { onToggleRelationFlag(4) },
                                modifier = Modifier.weight(1f),
                            )
                            RelationToggleChip(
                                label = stringResource(R.string.cz_compare_this_year),
                                active = state.compareCurrentYear,
                                role = BranchRole.SAN_HE,
                                onClick = onToggleCompareCurrentYear,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (state.compareCurrentYear && state.todayAlmanac != null) {
                            Text(
                                text = stringResource(
                                    R.string.cz_this_year_status_fmt,
                                    state.todayAlmanac.ganZhiYear,
                                    stringResource(relationTypeLabelRes(state.currentYearRelation)),
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (state.currentYearRelation == ZodiacRelationType.LIU_CHONG) {
                                    colorScheme.error
                                } else {
                                    colorScheme.onPrimaryContainer
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        } else {
                            val z = state.activeZodiac
                            val sanHeNames = buildList {
                                for (idx in z.sanHeIndices) {
                                    add(stringResource(zodiacNameRes(idx)))
                                }
                            }.joinToString(" · ")
                            val liuHeName = stringResource(zodiacNameRes(z.liuHeIndex))
                            val chongName = stringResource(zodiacNameRes(z.liuChongIndex))
                            Text(
                                text = stringResource(
                                    R.string.cz_relations_summary_fmt,
                                    sanHeNames,
                                    liuHeName,
                                    chongName,
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            ZodiacStageMode.SYNASTRY -> {
                SynastryDockCard(
                    state = state,
                    onPickPartner = onOpenPartnerPicker,
                    onSwap = onSwapSynastry,
                )
            }

            ZodiacStageMode.TIMELINE -> {
                // 干支字尺 + 1900–2100 年份滑块
                ZodiacGlassPanel(
                    style = GlassStyle.Medium,
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${state.yearInfo.effectiveYear} · ${state.yearInfo.ganZhi}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = stringResource(naYinNameRes(state.yearInfo.naYinKey)),
                                style = MaterialTheme.typography.labelMedium,
                                color = colorScheme.onTertiaryContainer,
                            )
                        }
                        GanZhiRuler(
                            info = state.yearInfo,
                            zodiacs = allZodiacs,
                            onSelectYear = onSelectYear,
                            onSelectZodiac = onSelectZodiac,
                        )
                        GlassCustomSlider(
                            value = state.yearInfo.effectiveYear.toFloat(),
                            onValueChange = { onSelectYear(it.roundToInt()) },
                            valueRange = 1900f..2100f,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }

        // 方位盘与字尺本身就能点选，只有另外两种模式需要横条
        if (state.mode == ZodiacStageMode.STAGE || state.mode == ZodiacStageMode.SYNASTRY) {
            BranchRail(
                zodiacs = allZodiacs,
                activeIndex = state.activeZodiac.index,
                currentHourIndex = state.currentDoubleHourBranch,
                onSelect = onSelectZodiac,
            )
        }

        // 底行：4 模式分段器 + AI 控屏解读按钮
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            GlassSegmentedButtonRow(
                options = ZodiacStageMode.entries,
                selectedOption = state.mode,
                onOptionSelected = onSelectMode,
                modifier = Modifier.weight(1f),
                rowStyle = GlassStyle.Thin,
                selectedStyle = GlassStyle.Thick,
                rowBorderWidth = 0.dp,
                buttonBorderWidth = 0.dp,
                label = { mode ->
                    Text(
                        text = stringResource(stageModeLabelRes(mode)),
                        style = MaterialTheme.typography.labelMedium,
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
            ZodiacGlassPanel(
                style = GlassStyle.Thick,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp),
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onOpenAiPanel),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineAutoFix,
                        contentDescription = null,
                        tint = colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.cz_ai_button),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun RelationToggleChip(
    label: String,
    active: Boolean,
    role: BranchRole,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    ZodiacGlassPanel(
        style = if (active) GlassStyle.Thick else GlassStyle.Thin,
        shape = CircleShape,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        modifier = modifier
            .clip(CircleShape)
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                color = if (active) colorScheme.relationColor(role) else colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SynastryDockCard(
    state: ChineseZodiacUiState,
    onPickPartner: () -> Unit,
    onSwap: () -> Unit,
) {
    val report = state.synastry
    val colorScheme = MaterialTheme.colorScheme
    ZodiacGlassPanel(
        style = GlassStyle.Medium,
        shape = RoundedCornerShape(20.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "${stringResource(relationTypeLabelRes(report.relationType))} · ${report.overallScore}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.onTertiaryContainer,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ZodiacGlassPanel(
                        style = GlassStyle.Thin,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onPickPartner),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LineFavorite,
                                contentDescription = null,
                                tint = colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = stringResource(R.string.cz_change_partner),
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.onSurface,
                            )
                        }
                    }
                    GlassIconButton(onClick = onSwap) {
                        Icon(
                            imageVector = Icons.Outlined.LineSwapHoriz,
                            contentDescription = stringResource(R.string.cz_swap_pair),
                            tint = colorScheme.onSurface,
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                SynastryMetric(stringResource(R.string.cz_metric_affinity), report.affinityScore)
                SynastryMetric(stringResource(R.string.cz_metric_communication), report.communicationScore)
                SynastryMetric(stringResource(R.string.cz_metric_synergy), report.synergyScore)
            }
        }
    }
}

@Composable
private fun SynastryMetric(label: String, score: Int) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colorScheme.onSurfaceVariant,
        )
        Text(
            text = "$score",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = colorScheme.onPrimaryContainer,
        )
    }
}
