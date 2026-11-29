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

package com.wanbaohe.habittracker.screen.tab

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.theme.AppFontMode
import com.shifenmiao.theme.AppTheme
import com.shifenmiao.theme.AppWidthMode
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.Check
import com.t8rin.imagetoolbox.core.resources.icons.Delete
import com.wanbaohe.core.ui.widget.charts.DonutChartSlice
import com.wanbaohe.core.ui.widget.charts.DonutExpenseChart
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.week_selector.WeekSelector
import com.wanbaohe.habittracker.R
import com.wanbaohe.habittracker.component.HabitTrackerComponent
import com.wanbaohe.habittracker.model.HabitIcons
import com.wanbaohe.habittracker.model.HabitRepeat
import com.wanbaohe.habittracker.model.HabitWithStatus
import com.wanbaohe.habittracker.model.resolveHabitColor
import java.time.LocalDate
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem


// ─────────────────────────────────────────────────────────────────────────────
// 打卡 tab:周日历条 + 今日汇总卡 + 习惯列表
// ─────────────────────────────────────────────────────────────────────────────

@Composable
internal fun CheckInTab(
    component: HabitTrackerComponent,
    modifier: Modifier = Modifier,
) {
    val uiState by component.uiState.collectAsState()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // ── 周筛选(chip 跳周 + 周一~周日,未来日期置灰) ──
        item {
            WeekSelector(
                selectedDate = LocalDate.ofEpochDay(uiState.selectedDateEpochDay),
                onDateSelected = { component.selectDate(it.toEpochDay()) },
                maxDate = LocalDate.now(),
            )
        }

        // ── 今日汇总卡 ─────────────────────────────────
        item {
            SummaryCard(
                doneCount = uiState.doneCount,
                dueCount = uiState.dueCount,
            )
        }

        // ── "今日打卡" 标题行 + 编辑切换 ─────────────────
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.habit_today_section),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(
                        if (uiState.isEditMode) R.string.habit_edit_done
                        else R.string.habit_edit_mode
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(ThemeCorners(50))
                        .clickable(onClick = component::toggleEditMode)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }

        // ── 习惯列表 ───────────────────────────────────
        if (uiState.habits.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 160.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.habit_empty_list),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            items(
                items = uiState.habits,
                key = { it.habit.id },
            ) { item ->
                HabitListItem(
                    item = item,
                    isEditMode = uiState.isEditMode,
                    isReadOnly = uiState.selectedDateEpochDay > LocalDate.now().toEpochDay(),
                    onToggle = { component.toggleCheckIn(item.habit.id) },
                    onDelete = { component.deleteHabit(item.habit.id) },
                    onEdit = { component.navigateToEditHabit(item.habit.id) },
                )
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 今日汇总卡(圆环完成率 + 三项统计；窄屏与大字下改为上下排列)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun SummaryCard(
    doneCount: Int,
    dueCount: Int,
) {
    val rate = if (dueCount > 0) doneCount.toFloat() / dueCount.toFloat() else 0f
    val percentText = "${(rate * 100).toInt()}%"
    val ringColor = MaterialTheme.colorScheme.onPrimaryContainer
    // 卡片底走玻璃管线的 surfaceContainer, 圆环底槽再用 surfaceContainer 就看不见了,
    // 用分隔线角色 outlineVariant 定住"未完成"那一段
    val trackColor = MaterialTheme.colorScheme.outlineVariant

    val slices = remember(doneCount, dueCount, ringColor, trackColor) {
        listOf(
            DonutChartSlice(value = doneCount.toFloat().coerceAtLeast(0f), color = ringColor),
            DonutChartSlice(
                value = (dueCount - doneCount).toFloat().coerceAtLeast(0f),
                color = trackColor,
            ),
        )
    }

    val stacked = AppTheme.uiProfile.widthMode == AppWidthMode.Narrow ||
        AppTheme.uiProfile.fontMode == AppFontMode.ExtraLarge
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
    ) {
        if (stacked) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                DonutExpenseChart(
                    slices = slices,
                    centerText = percentText,
                    chartSize = 92.dp,
                    strokeWidth = 12.dp,
                )
                Spacer(modifier = Modifier.height(12.dp))
                SummaryStats(
                    doneCount = doneCount,
                    dueCount = dueCount,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DonutExpenseChart(
                    slices = slices,
                    centerText = percentText,
                    chartSize = 92.dp,
                    strokeWidth = 12.dp,
                )
                Spacer(modifier = Modifier.width(18.dp))
                SummaryStats(
                    doneCount = doneCount,
                    dueCount = dueCount,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun SummaryStats(
    doneCount: Int,
    dueCount: Int,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        SummaryStatColumn(
            modifier = Modifier.weight(1f),
            value = "$doneCount / $dueCount",
            label = stringResource(R.string.habit_summary_rate),
        )
        SummaryStatColumn(
            modifier = Modifier.weight(1f),
            value = doneCount.toString(),
            label = stringResource(R.string.habit_summary_done),
        )
        SummaryStatColumn(
            modifier = Modifier.weight(1f),
            value = (dueCount - doneCount).toString(),
            label = stringResource(R.string.habit_summary_missed),
        )
    }
}

@Composable
private fun SummaryStatColumn(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 习惯列表行(彩色图标 + 名称 + 频率,右侧勾选/删除)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun HabitListItem(
    item: HabitWithStatus,
    isEditMode: Boolean,
    isReadOnly: Boolean,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    onEdit: () -> Unit,
) {
    val habitColor = resolveHabitColor(item.habit.colorArgb, item.habit.id)

    // 行本身保持中性玻璃卡(surfaceContainer 默认档), 习惯色只落在图标 chip 与勾选圈上:
    // 整行染色会把勾选态吃掉, 而容器色 + onXContainer 的前景配对才不会糊。
    // 做法参考功能卡片(TypeSelectionCard / GenericTonalCard)。
    GlassCard(
        onClick = if (isEditMode) onEdit else onToggle,
        // 整行可点:编辑模式进编辑页,普通模式直接打卡(未来日期只读除外)
        enabled = isEditMode || !isReadOnly,
        modifier = Modifier.fillMaxWidth(),
        shape = ThemeCorners(16.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 彩色圆角方块图标:容器色铺玻璃底, 图标用配对的 on 色
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .glassBackground(
                        shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
                        color = habitColor.container,
                        borderWidth = 0.dp,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = HabitIcons.iconFor(item.habit.iconKey),
                    contentDescription = null,
                    tint = habitColor.content,
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.habit.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                // 副标题:频率文案,备注非空时追加 " · 备注"(备注可能多行,先压成单行)
                val frequencyText = HabitRepeat.frequencySubtitle(item.habit)
                val noteText = item.habit.note?.replace('\n', ' ')?.trim().orEmpty()
                Text(
                    text = if (noteText.isEmpty()) frequencyText else "$frequencyText · $noteText",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            if (isEditMode) {
                // 管理模式:行尾删除按钮
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = stringResource(R.string.habit_delete_habit),
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            } else {
                // 圆形勾选钮:已打卡 = 容器色实心对勾(点击事件由整行统一处理)
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(if (item.isChecked) habitColor.container else Color.Transparent)
                        .border(
                            width = 2.dp,
                            color = if (item.isChecked) habitColor.container
                            else MaterialTheme.colorScheme.outlineVariant,
                            shape = CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (item.isChecked) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = null,
                            tint = habitColor.content,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}
