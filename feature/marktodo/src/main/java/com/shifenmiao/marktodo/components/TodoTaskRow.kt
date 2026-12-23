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

package com.shifenmiao.marktodo.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shifenmiao.marktodo.R
import com.shifenmiao.marktodo.model.TodoTag
import com.shifenmiao.marktodo.model.TodoTask
import com.shifenmiao.marktodo.theme.priorityColor
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAccessTime
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFlag
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun TodoTaskRow(
    task: TodoTask,
    contentColor: Color,
    tagsByName: Map<String, TodoTag>,
    onToggleComplete: (TodoTask) -> Unit,
    onClick: (TodoTask) -> Unit,
    modifier: Modifier = Modifier,
    onTagClick: ((String) -> Unit)? = null,
    compact: Boolean = false,
    onToggleStar: ((TodoTask) -> Unit)? = null,
    onDuplicate: ((TodoTask) -> Unit)? = null,
    onDelete: ((TodoTask) -> Unit)? = null,
) {
    val contentAlpha = if (task.isCompleted) 0.45f else 1f
    var menuExpanded by remember(task.id) { mutableStateOf(false) }
    val hasOverflowActions = onDelete != null && onToggleStar != null

    val titleStyle = if (compact) {
        MaterialTheme.typography.bodyMedium
    } else {
        MaterialTheme.typography.bodyLarge
    }
    val metaStyle = metaLabelStyle()
    val showOverflowButton = !compact && onDelete != null && onToggleStar != null && onDuplicate != null
    // 勾选框和「更多」是辅助控件，比正文淡一档（系数见 taskCheckAlpha / taskMoreAlpha）
    val checkTint = contentColor.copy(alpha = taskCheckAlpha(task.isCompleted))
    val moreTint = contentColor.copy(alpha = taskMoreAlpha(task.isCompleted))

    Column(
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = { onClick(task) },
                onLongClick = if (compact && hasOverflowActions) {
                    { menuExpanded = true }
                } else {
                    null
                },
            )
            .padding(vertical = if (compact) 4.dp else 8.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        // 勾选框、标题、完成时间与「更多」在同一 Row 内通过 FirstBaseline 对齐，
        // 跨分辨率、DPI、系统字号缩放与字体均能单次测量精准居中于第一行字形。
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            TaskCompletionButton(
                task = task,
                onToggle = onToggleComplete,
                tint = checkTint,
                modifier = firstLineCenterAligned(titleStyle),
            )
            Text(
                text = task.title,
                style = titleStyle,
                color = contentColor.copy(alpha = contentAlpha),
                textDecoration = if (task.isCompleted) TextDecoration.LineThrough else null,
                modifier = Modifier
                    .weight(1f)
                    .alignBy(FirstBaseline),
            )
            // 完成时间贴在标题行右侧：不额外占一行，勾选/取消时行高不变，列表不会跳
            val completionMillis = task.completedAt.takeIf {
                task.isCompleted && task.dueDate == null && !compact
            }
            if (completionMillis != null) {
                Text(
                    text = formatTodoDate(completionMillis),
                    style = metaStyle,
                    color = contentColor.copy(alpha = 0.65f),
                    maxLines = 1,
                    modifier = Modifier
                        .padding(start = 6.dp)
                        .alignBy(FirstBaseline),
                )
            }
            if (onDelete != null && onToggleStar != null && onDuplicate != null) {
                TaskOverflowMenu(
                    task = task,
                    onEdit = onClick,
                    onToggleStar = onToggleStar,
                    onDuplicate = onDuplicate,
                    onDelete = onDelete,
                    expanded = menuExpanded,
                    onExpandedChange = { menuExpanded = it },
                    showButton = !compact,
                    contentColor = moreTint,
                    // 保留 48dp 按钮触控区，同时仅上报勾选框高度参与 FirstBaseline 对齐，
                    // 避免把单行标题整体顶低；紧凑卡片不显示按钮（长按出菜单），不动锚点。
                    modifier = if (compact) {
                        Modifier
                    } else {
                        firstLineCenterAligned(titleStyle)
                            .compactVerticalLayout(CompletionCheckSize)
                    },
                )
            }
        }
        // 第二行的日期只用截止时间：换成完成时间会让行高忽大忽小
        val timeMillis = task.dueDate
        val showPriority = task.priority != TodoTask.PRIORITY_MEDIUM
        if (showPriority || task.tags.isNotEmpty() || !task.note.isNullOrBlank() || timeMillis != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = CompletionCheckStartInset,
                        end = if (showOverflowButton) TaskOverflowButtonSize else 0.dp,
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (showPriority) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFlag,
                        contentDescription = null,
                        tint = priorityColor(task.priority).copy(alpha = contentAlpha),
                        modifier = Modifier.size(12.dp),
                    )
                }
                task.tags.take(2).forEachIndexed { index, tagName ->
                    TodoTagChip(
                        tagName = tagName,
                        tag = tagsByName[tagName],
                        themeIndex = tagsByName.keys.indexOf(tagName).takeIf { it >= 0 } ?: index,
                        onClick = onTagClick?.let { callback -> { callback(tagName) } },
                    )
                }
                if (!task.note.isNullOrBlank()) {
                    Text(
                        text = task.note,
                        style = MaterialTheme.typography.labelSmall,
                        color = contentColor.copy(alpha = 0.55f * contentAlpha),
                        // 长语种的预设引导两行读不完，紧凑卡片也给到三行；
                        // 短备注仍按原高度显示，不会把所有任务行都撑高。
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }
                if (timeMillis != null) {
                    val dateColor = if (task.isOverdue) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        contentColor.copy(alpha = 0.7f)
                    }
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAccessTime,
                        contentDescription = null,
                        tint = dateColor,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = formatTodoDate(timeMillis),
                        style = metaStyle,
                        color = dateColor,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
fun TodoTagChip(
    tagName: String,
    tag: TodoTag?,
    themeIndex: Int,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val tagColor = com.shifenmiao.marktodo.theme.tagAccentColor(tag?.colorArgb, themeIndex)
    Row(
        modifier = modifier
            .background(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = OneBoxDesignSystem.chipShape,
            )
            .then(
                if (onClick != null) {
                    Modifier.clickable(onClick = onClick)
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 6.dp, vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "#$tagName",
            style = metaLabelStyle(),
            color = tagColor,
            maxLines = 1,
        )
    }
}

/**
 * 任务行元信息（标签、日期、完成时间）共用的小号字：比 labelSmall 再小一档，
 * 免得日期和标题抢视线；标签与时间必须走同一份，不然两种字号并排会一高一矮。
 */
@Composable
internal fun metaLabelStyle(): TextStyle =
    MaterialTheme.typography.labelSmall.copy(
        fontSize = MaterialTheme.typography.labelSmall.fontSize * 0.85f,
    )

/**
 * 保留子组件原始触控/测量尺寸，但仅向父布局上报 [reportedHeight]，
 * 并垂直居中放置子组件。用于让 48dp 的「更多」按钮与 18dp 勾选框按同一高度参与
 * `FirstBaseline` 对齐，不额外撑高单行任务项。
 */
private fun Modifier.compactVerticalLayout(reportedHeight: Dp): Modifier =
    layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        val layoutHeight = reportedHeight.roundToPx().coerceAtMost(placeable.height)
        layout(placeable.width, layoutHeight) {
            placeable.placeRelative(0, (layoutHeight - placeable.height) / 2)
        }
    }

@Composable
fun formatTodoDate(timestamp: Long): String {
    val today = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val target = Calendar.getInstance().apply {
        timeInMillis = timestamp
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val daysDiff = ((target.timeInMillis - today.timeInMillis) / (24 * 60 * 60 * 1000)).toInt()

    return when (daysDiff) {
        0 -> stringResource(R.string.date_today)
        1 -> stringResource(R.string.date_tomorrow)
        -1 -> stringResource(R.string.date_yesterday)
        else -> {
            val locale = Locale.getDefault()
            val pattern = if (locale.language == "zh" || locale.language == "ja") "M月d日" else "MMM d"
            SimpleDateFormat(pattern, locale).format(Date(timestamp))
        }
    }
}
