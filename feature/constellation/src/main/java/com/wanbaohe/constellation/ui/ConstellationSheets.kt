package com.wanbaohe.constellation.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAccessTime
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAutoFix
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCalendar
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowRight
import com.wanbaohe.base.ui.picker.ChineseDatePickerDialog
import com.wanbaohe.base.ui.picker.ChineseTimePickerDialog
import com.wanbaohe.constellation.R
import com.wanbaohe.constellation.data.ConstellationCatalog
import com.wanbaohe.core.interfaces.constellation.BirthSkyProfile
import com.wanbaohe.core.interfaces.constellation.ZodiacProfile
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSwitch
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * 出生星空选择面板：
 * 复用统一顶部标题重载的 [EnhancedModalBottomSheet] + 项目公共 [ChineseDatePickerDialog] / [ChineseTimePickerDialog] + [GlassCard]。
 */
@Composable
internal fun BirthSkyPickerSheet(
    visible: Boolean,
    currentBirthSky: BirthSkyProfile,
    onDismiss: () -> Unit,
    onApply: (year: Int, month: Int, day: Int, hour: Int, syncToProfile: Boolean) -> Unit,
) {
    var year by remember(visible, currentBirthSky) { mutableIntStateOf(currentBirthSky.year) }
    var month by remember(visible, currentBirthSky) { mutableIntStateOf(currentBirthSky.month) }
    var day by remember(visible, currentBirthSky) { mutableIntStateOf(currentBirthSky.day) }
    var hour by remember(visible, currentBirthSky) { mutableIntStateOf(currentBirthSky.hour) }
    var syncToProfile by remember(visible) { mutableStateOf(true) }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    val previewSign = remember(month, day) { ConstellationCatalog.zodiacForDate(month, day) }
    val colorScheme = MaterialTheme.colorScheme

    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = { if (!it) onDismiss() },
        title = stringResource(R.string.constellation_birth_sky_title),
        confirmButton = {
            GlassButton(
                onClick = { onApply(year, month, day, hour, syncToProfile) },
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineAutoFix,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.size(6.dp))
                Text(text = stringResource(R.string.constellation_birth_sky_apply))
            }
        },
        sheetContent = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // 公共日期选择入口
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
                                tint = colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = stringResource(R.string.constellation_birth_day),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "%04d-%02d-%02d".format(year, month, day),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colorScheme.onSurface,
                            )
                            Icon(
                                imageVector = Icons.Outlined.LineKeyboardArrowRight,
                                contentDescription = null,
                                tint = colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
                            )
                        }
                    }
                }

                // 公共时间选择入口
                GlassCard(
                    onClick = { showTimePicker = true },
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
                                imageVector = Icons.Outlined.LineAccessTime,
                                contentDescription = null,
                                tint = colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = stringResource(R.string.constellation_birth_hour),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "%02d:00".format(hour),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colorScheme.onSurface,
                            )
                            Icon(
                                imageVector = Icons.Outlined.LineKeyboardArrowRight,
                                contentDescription = null,
                                tint = colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
                            )
                        }
                    }
                }

                // 实时星象预览卡片
                GlassCard(
                    style = GlassStyle.Medium,
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = colorScheme.primaryContainer),
                    borderWidth = 0.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = zodiacLineIcon(previewSign.index),
                            contentDescription = null,
                            tint = colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(26.dp),
                        )
                        Column {
                            Text(
                                text = "${stringResource(zodiacNameRes(previewSign.index))} · ${stringResource(elementLabelRes(previewSign.element))}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = stringResource(R.string.constellation_birth_sky_preview_desc),
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }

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
        val initialMillis = remember(year, month, day) {
            runCatching {
                LocalDate.of(year, month, day)
                    .atStartOfDay(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()
            }.getOrNull()
        }
        ChineseDatePickerDialog(
            initialDateMillis = initialMillis,
            onDateSelected = { millis ->
                val date = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
                year = date.year.coerceIn(1900, 2100)
                month = date.monthValue
                day = date.dayOfMonth
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false },
            title = stringResource(R.string.constellation_birth_sky_title),
        )
    }

    if (showTimePicker) {
        ChineseTimePickerDialog(
            initialHour = hour,
            initialMinute = 0,
            title = stringResource(R.string.constellation_birth_hour),
            onTimeSelected = { selectedHour, _ ->
                hour = selectedHour.coerceIn(0, 23)
                showTimePicker = false
            },
            onDismiss = { showTimePicker = false },
        )
    }
}

/**
 * 双人合盘对象星座选择面板：
 * 复用统一顶部标题重载的 [EnhancedModalBottomSheet] + 等宽对齐的 3×4 全量 12 星座 [GlassCard] 网格，
 * 一屏完整展示全部 12 星座与合盘契合度，零裁切、严丝合缝对齐。
 */
@Composable
internal fun SynastryPartnerSheet(
    visible: Boolean,
    primarySign: ZodiacProfile,
    currentPartner: ZodiacProfile,
    allZodiacs: List<ZodiacProfile>,
    onDismiss: () -> Unit,
    onSelectPartner: (Int) -> Unit,
) {
    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = { if (!it) onDismiss() },
        title = stringResource(R.string.constellation_pick_partner_title),
        sheetContent = {
            ZodiacAllTwelveGrid(
                allZodiacs = allZodiacs,
                selectedIndex = currentPartner.index,
                scoreProvider = { zodiac ->
                    ConstellationCatalog.computeSynastry(primarySign.index, zodiac.index).overallScore
                },
                onSelect = onSelectPartner,
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            )
        },
    )
}

/**
 * 全量 12 星座快速选择面板（点顶部星象胶囊可展开，一屏完整对齐显示全部 12 星座）。
 */
@Composable
internal fun ZodiacQuickPickerSheet(
    visible: Boolean,
    currentSign: ZodiacProfile,
    allZodiacs: List<ZodiacProfile>,
    onDismiss: () -> Unit,
    onSelectSign: (Int) -> Unit,
) {
    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = { if (!it) onDismiss() },
        title = stringResource(R.string.constellation_title),
        sheetContent = {
            ZodiacAllTwelveGrid(
                allZodiacs = allZodiacs,
                selectedIndex = currentSign.index,
                scoreProvider = null,
                onSelect = { idx ->
                    onSelectSign(idx)
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            )
        },
    )
}

/**
 * 公共对齐 3×4 全量 12 星座网格：无固定高度裁切、严格三列等宽四行对齐。
 */
@Composable
private fun ZodiacAllTwelveGrid(
    allZodiacs: List<ZodiacProfile>,
    selectedIndex: Int,
    scoreProvider: ((ZodiacProfile) -> Int)?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val rows = remember(allZodiacs) { allZodiacs.chunked(3) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        rows.forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rowItems.forEach { zodiac ->
                    val selected = zodiac.index == selectedIndex
                    val score = remember(zodiac.index, scoreProvider) {
                        scoreProvider?.invoke(zodiac)
                    }
                    val container = if (selected) colorScheme.primaryContainer else colorScheme.surfaceContainer
                    val contentColor = if (selected) colorScheme.onPrimaryContainer else colorScheme.onSurface
                    val subColor = if (selected) colorScheme.onPrimaryContainer else colorScheme.primary

                    GlassCard(
                        onClick = { onSelect(zodiac.index) },
                        style = if (selected) GlassStyle.Thick else GlassStyle.Thin,
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = container),
                        borderWidth = 0.dp,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp)),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = zodiacLineIcon(zodiac.index),
                                contentDescription = null,
                                tint = if (selected) colorScheme.onPrimaryContainer else colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                            Text(
                                text = stringResource(zodiacNameRes(zodiac.index)),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = contentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (score != null) "$score%" else "${zodiac.startMonth}/${zodiac.startDay}–${zodiac.endMonth}/${zodiac.endDay}",
                                style = MaterialTheme.typography.labelSmall,
                                color = subColor,
                                maxLines = 1,
                            )
                        }
                    }
                }
                repeat(3 - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
    }
}
