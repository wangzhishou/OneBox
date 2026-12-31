package com.wanbaohe.chinesezodiac.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexJustifyContent
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.shifenmiao.core.R as CoreR
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAiChat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAutoFix
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCalendar
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHistory
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMagic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineNote
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSend
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStop
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStar
import com.wanbaohe.base.ui.StreamingMarkdownContent
import com.wanbaohe.base.ui.picker.ChineseDatePickerDialog
import com.wanbaohe.chinesezodiac.R
import com.wanbaohe.chinesezodiac.data.ChineseZodiacCatalog
import com.wanbaohe.chinesezodiac.model.ChineseZodiacUiState
import com.wanbaohe.core.interfaces.chinesezodiac.ChineseZodiacProfile
import com.wanbaohe.core.interfaces.chinesezodiac.SexagenaryYearInfo
import com.wanbaohe.core.interfaces.chinesezodiac.ZodiacStageMode
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSwitch
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * 出生公历日期查生肖弹窗（精准立春分界 + 60 甲子干支 + 纳音五行实时预览）
 */
@Composable
internal fun BirthZodiacPickerSheet(
    visible: Boolean,
    currentInfo: SexagenaryYearInfo,
    initialMonth: Int,
    initialDay: Int,
    onDismiss: () -> Unit,
    onApply: (year: Int, month: Int, day: Int, syncToProfile: Boolean) -> Unit,
) {
    var year by remember(visible, currentInfo) { mutableIntStateOf(currentInfo.inputYear) }
    var month by remember(visible, initialMonth) { mutableIntStateOf(initialMonth.coerceIn(1, 12)) }
    var day by remember(visible, initialDay) { mutableIntStateOf(initialDay.coerceIn(1, 31)) }
    var syncToProfile by remember(visible) { mutableStateOf(true) }
    var showDatePicker by remember { mutableStateOf(false) }

    val preview = remember(year, month, day) {
        ChineseZodiacCatalog.computeBySolarDate(year, month, day)
    }
    val colorScheme = MaterialTheme.colorScheme

    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = { if (!it) onDismiss() },
        title = stringResource(R.string.cz_birth_picker_title),
        confirmButton = {
            GlassButton(onClick = { onApply(year, month, day, syncToProfile) }) {
                Icon(
                    imageVector = Icons.Outlined.LineAutoFix,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.size(6.dp))
                Text(text = stringResource(R.string.cz_birth_picker_apply))
            }
        },
        sheetContent = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlassCard(
                    onClick = { showDatePicker = true },
                    style = GlassStyle.Thin,
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceContainer),
                    borderWidth = 0.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LineCalendar,
                                contentDescription = null,
                                tint = colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp),
                            )
                            Column {
                                Text(
                                    text = stringResource(R.string.cz_birth_solar_date_label),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = String.format("%04d-%02d-%02d", year, month, day),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colorScheme.onSurface,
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

                // 实时干支、纳音、立春分界预览卡
                GlassCard(
                    style = GlassStyle.Regular,
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = colorScheme.primaryContainer),
                    borderWidth = 0.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "${stringResource(zodiacNameRes(preview.zodiac.index))} · ${preview.effectiveYear} ${preview.ganZhi}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = "${stringResource(naYinNameRes(preview.naYinKey))} · ${stringResource(wuXingNameRes(preview.naYinElement))}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = stringResource(
                                R.string.cz_lichun_note_fmt,
                                year,
                                preview.liChunMonth,
                                preview.liChunDay,
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onPrimaryContainer,
                        )
                    }
                }

                // 同步到本地个人档案开关
                GlassCard(
                    onClick = { syncToProfile = !syncToProfile },
                    style = GlassStyle.Thin,
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceContainer),
                    borderWidth = 0.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(CoreR.string.local_profile_sync_birth_toggle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        GlassSwitch(
                            checked = syncToProfile,
                            onCheckedChange = { syncToProfile = it },
                        )
                    }
                }
            }
        },
    )

    if (showDatePicker) {
        val initMillis = remember(year, month, day) {
            runCatching {
                LocalDate.of(year.coerceIn(1900, 2100), month.coerceIn(1, 12), day.coerceIn(1, 28))
                    .atStartOfDay(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()
            }.getOrElse { System.currentTimeMillis() }
        }
        ChineseDatePickerDialog(
            initialDateMillis = initMillis,
            onDateSelected = { millis ->
                val date = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
                year = date.year.coerceIn(1900, 2100)
                month = date.monthValue
                day = date.dayOfMonth
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false },
            title = stringResource(R.string.cz_birth_picker_title),
        )
    }
}

/**
 * 十二生肖百科详情弹窗：展示性格关键词、文化寓意、时辰五行、三合六合贵人、六冲相刑与对应年份速跳。
 */
@Composable
internal fun ZodiacDetailSheet(
    visible: Boolean,
    state: ChineseZodiacUiState,
    onDismiss: () -> Unit,
    onJumpToZodiac: (Int) -> Unit,
    onJumpToYear: (Int) -> Unit,
    onOpenBaZi: () -> Unit = {},
    onOpenConstellation: () -> Unit = {},
) {
    val z = state.activeZodiac
    val info = state.yearInfo
    val colorScheme = MaterialTheme.colorScheme

    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = { if (!it) onDismiss() },
        title = "${stringResource(zodiacNameRes(z.index))} · ${z.earthlyBranch} (${z.earthlyBranchPinyin})",
        sheetContent = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // 概览芯片区
                GlassCard(
                    style = GlassStyle.Regular,
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = colorScheme.primaryContainer),
                    borderWidth = 0.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(zodiacTitleRes(z.index)),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = stringResource(zodiacTraitsRes(z.index)),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = stringResource(
                                R.string.cz_detail_meta_fmt,
                                "${info.effectiveYear} ${info.ganZhi}",
                                stringResource(naYinNameRes(info.naYinKey)),
                                stringResource(wuXingNameRes(z.fixedElement)),
                                z.doubleHourRange,
                                z.luckyNumbers.joinToString(" / "),
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.onPrimaryContainer,
                        )
                    }
                }

                // 文化渊源
                GlassCard(
                    style = GlassStyle.Thin,
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceContainer),
                    borderWidth = 0.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.cz_detail_lore_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(zodiacLoreRes(z.index)),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // 三合 / 六合 / 六冲关系直跳
                GlassCard(
                    style = GlassStyle.Thin,
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceContainer),
                    borderWidth = 0.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.cz_detail_relations_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.onSurface,
                        )
                        RelationRow(
                            label = stringResource(R.string.cz_relation_sanhe),
                            indices = z.sanHeIndices,
                            onSelect = { idx ->
                                onJumpToZodiac(idx)
                                onDismiss()
                            },
                        )
                        RelationRow(
                            label = stringResource(R.string.cz_relation_liuhe),
                            indices = listOf(z.liuHeIndex),
                            onSelect = { idx ->
                                onJumpToZodiac(idx)
                                onDismiss()
                            },
                        )
                        RelationRow(
                            label = stringResource(R.string.cz_relation_liuchong),
                            indices = listOf(z.liuChongIndex),
                            onSelect = { idx ->
                                onJumpToZodiac(idx)
                                onDismiss()
                            },
                        )
                    }
                }

                // 代表年份快跳
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.cz_detail_years_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onSurface,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(z.sampleYears, key = { it }, contentType = { "year" }) { yr ->
                            val selected = yr == info.effectiveYear
                            ZodiacGlassPanel(
                                style = if (selected) GlassStyle.Thick else GlassStyle.Thin,
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        onJumpToYear(yr)
                                        onDismiss()
                                    },
                            ) {
                                Text(
                                    text = "$yr",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) colorScheme.onPrimaryContainer else colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
                // 跨模块快捷联动：排八字 & 3D 星座
                FlexBox(
                    modifier = Modifier.fillMaxWidth(),
                    config = {
                        wrap(FlexWrap.Wrap)
                        justifyContent(FlexJustifyContent.End)
                        columnGap(8.dp)
                        rowGap(8.dp)
                    },
                ) {
                    GlassTonalButton(onClick = onOpenConstellation) {
                        Icon(
                            imageVector = Icons.Outlined.LineStar,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(text = stringResource(R.string.cz_menu_open_constellation))
                    }
                    GlassTonalButton(onClick = onOpenBaZi) {
                        Icon(
                            imageVector = Icons.Outlined.LineMagic,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(text = stringResource(R.string.cz_menu_open_bazi))
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        },
    )
}

@Composable
private fun RelationRow(
    label: String,
    indices: List<Int>,
    onSelect: (Int) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            indices.forEach { idx ->
                ZodiacGlassPanel(
                    style = GlassStyle.Regular,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onSelect(idx) },
                ) {
                    Text(
                        text = stringResource(zodiacNameRes(idx)),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = colorScheme.onPrimaryContainer,
                    )
                }
            }
        }
    }
}

/**
 * 双人合盘对象选择弹窗
 */
@Composable
internal fun SynastryZodiacPickerSheet(
    visible: Boolean,
    currentPartner: ChineseZodiacProfile,
    allZodiacs: List<ChineseZodiacProfile>,
    onDismiss: () -> Unit,
    onSelectPartner: (Int) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = { if (!it) onDismiss() },
        title = stringResource(R.string.cz_pick_partner_title),
        sheetContent = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                allZodiacs.chunked(3).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rowItems.forEach { z ->
                            val selected = z.index == currentPartner.index
                            GlassCard(
                                onClick = { onSelectPartner(z.index) },
                                style = if (selected) GlassStyle.Thick else GlassStyle.Thin,
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (selected) colorScheme.primaryContainer else colorScheme.surfaceContainer,
                                ),
                                borderWidth = 0.dp,
                                modifier = Modifier.weight(1f),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = z.earthlyBranch,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) colorScheme.onPrimaryContainer else colorScheme.onTertiaryContainer,
                                    )
                                    Text(
                                        text = stringResource(zodiacNameRes(z.index)),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) colorScheme.onPrimaryContainer else colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
    )
}

/**
 * 悬浮液态玻璃 AI 文化与合盘解读面板（占下半区，上方 3D 萌兽实时响应 AI 控屏指令！）
 */
@Composable
internal fun ZodiacAiPanel(
    state: ChineseZodiacUiState,
    onAsk: (String) -> Unit,
    onStop: () -> Unit = {},
    onClose: () -> Unit,
    onOpenDeepChat: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    onShareTextCard: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val inputState = rememberTextFieldState()
    val scrollState = rememberScrollState()
    val colorScheme = MaterialTheme.colorScheme

    LaunchedEffect(state.aiText) {
        if (state.aiLoading) {
            scrollState.animateScrollTo(scrollState.maxValue)
        }
    }

    val quickPrompts = if (state.mode == ZodiacStageMode.SYNASTRY) {
        listOf(
            stringResource(R.string.cz_prompt_synastry_harmony),
            stringResource(R.string.cz_prompt_synastry_advice),
        )
    } else {
        listOf(
            stringResource(R.string.cz_prompt_personality),
            stringResource(R.string.cz_prompt_nayin_wuxing),
            stringResource(R.string.cz_prompt_sanhe_benefactor),
        )
    }

    ZodiacGlassPanel(
        style = GlassStyle.Thick,
        shape = RoundedCornerShape(28.dp),
        contentPadding = PaddingValues(16.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                        imageVector = Icons.Outlined.LineAutoFix,
                        contentDescription = null,
                        tint = colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.cz_ai_panel_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onSurface,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GlassIconButton(onClick = onOpenHistory) {
                        Icon(
                            imageVector = Icons.Outlined.LineHistory,
                            contentDescription = stringResource(CoreR.string.ai_history_center_title),
                            tint = colorScheme.onSurface,
                        )
                    }
                    GlassIconButton(
                        onClick = {
                            if (state.aiLoading) onStop()
                            onClose()
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineClose,
                            contentDescription = null,
                            tint = colorScheme.onSurface,
                        )
                    }
                }
            }

            state.directorStatus?.let { status ->
                ZodiacGlassPanel(
                    style = GlassStyle.Thin,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = status.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onTertiaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (state.aiText.isNotBlank() || state.aiLoading || state.aiError != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp, max = 180.dp)
                        .verticalScroll(scrollState),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (state.aiError != null) {
                        Text(
                            text = state.aiError,
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.error,
                        )
                    } else if (state.aiText.isNotBlank()) {
                        StreamingMarkdownContent(
                            content = state.aiText,
                            isStreaming = state.aiLoading,
                            contentColor = colorScheme.onSurface,
                            textStyle = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    if (state.aiLoading) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = stringResource(R.string.cz_ai_thinking),
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            if (!state.aiLoading && state.aiText.isNotBlank()) {
                FlexBox(
                    modifier = Modifier.fillMaxWidth(),
                    config = {
                        wrap(FlexWrap.Wrap)
                        justifyContent(FlexJustifyContent.End)
                        columnGap(8.dp)
                        rowGap(6.dp)
                    },
                ) {
                    GlassTonalButton(onClick = onShareTextCard) {
                        Icon(
                            imageVector = Icons.Outlined.LineNote,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(modifier = Modifier.size(5.dp))
                        Text(
                            text = stringResource(R.string.cz_ai_text_card),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                    GlassTonalButton(onClick = onOpenDeepChat) {
                        Icon(
                            imageVector = Icons.Outlined.LineAiChat,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(modifier = Modifier.size(5.dp))
                        Text(
                            text = stringResource(R.string.cz_ai_followup),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(quickPrompts, key = { it }, contentType = { "prompt" }) { prompt ->
                    ZodiacGlassPanel(
                        style = GlassStyle.Thin,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(enabled = !state.aiLoading) { onAsk(prompt) },
                    ) {
                        Text(
                            text = prompt,
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.onPrimaryContainer,
                            maxLines = 1,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                GlassOutlinedTextField(
                    state = inputState,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.cz_ai_input_hint),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    modifier = Modifier.weight(1f),
                )
                GlassIconButton(
                    onClick = {
                        if (state.aiLoading) {
                            onStop()
                        } else {
                            val q = inputState.text.toString().trim()
                            if (q.isNotEmpty()) {
                                inputState.clearText()
                                onAsk(q)
                            }
                        }
                    },
                ) {
                    Icon(
                        imageVector = if (state.aiLoading) Icons.Outlined.LineStop else Icons.Outlined.LineSend,
                        contentDescription = stringResource(
                            if (state.aiLoading) CoreR.string.ai_duel_stop else R.string.cz_ai_send
                        ),
                        tint = colorScheme.onPrimaryContainer,
                    )
                }
            }
        }
    }
}
