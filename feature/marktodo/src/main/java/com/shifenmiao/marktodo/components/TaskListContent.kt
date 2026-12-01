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

import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import com.shifenmiao.marktodo.R
import com.shifenmiao.marktodo.model.TaskWithCategory
import com.shifenmiao.marktodo.model.TodoTag
import com.shifenmiao.marktodo.model.TodoTask
import com.shifenmiao.marktodo.theme.priorityColor
import com.t8rin.imagetoolbox.core.resources.icons.CheckCircle
import com.t8rin.imagetoolbox.core.resources.icons.ContentCopy
import com.t8rin.imagetoolbox.core.resources.icons.Delete
import com.t8rin.imagetoolbox.core.resources.icons.Edit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAccessTime
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCheckBoxBlank
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFlag
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStar
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.other.RevealDirection
import com.wanbaohe.core.ui.widget.other.RevealValue
import com.wanbaohe.core.ui.widget.other.SwipeToReveal
import com.wanbaohe.core.ui.widget.other.rememberRevealState
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneSecondaryButton
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@Composable
fun TaskListContent(
    tasks: List<TaskWithCategory>,
    tagsByName: Map<String, TodoTag>,
    onTaskClick: (TodoTask) -> Unit,
    onToggleComplete: (TodoTask) -> Unit,
    onToggleStar: (TodoTask) -> Unit,
    onDuplicate: (TodoTask) -> Unit,
    onDelete: (TodoTask) -> Unit,
    modifier: Modifier = Modifier,
    onTagClick: ((String) -> Unit)? = null,
    showCategory: Boolean = true,
    isGrid: Boolean = false,
    enableSwipeDelete: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(
        horizontal = OneBoxDesignSystem.screenPadding,
        vertical = OneBoxDesignSystem.compactSpacing,
    ),
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(if (isGrid) 2 else 1),
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.compactSpacing),
        horizontalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.compactSpacing),
    ) {
        items(items = tasks, key = { it.task.id }, contentType = { "task_list_item" }) { item ->
            if (enableSwipeDelete) {
                SwipeableTaskListItem(
                    item = item,
                    tagsByName = tagsByName,
                    onTaskClick = onTaskClick,
                    onToggleComplete = onToggleComplete,
                    onToggleStar = onToggleStar,
                    onDuplicate = onDuplicate,
                    onDelete = onDelete,
                    onTagClick = onTagClick,
                    showCategory = showCategory,
                    compact = isGrid,
                )
            } else {
                TaskListItem(
                    item = item,
                    tagsByName = tagsByName,
                    onClick = onTaskClick,
                    onToggleComplete = onToggleComplete,
                    onToggleStar = onToggleStar,
                    onDuplicate = onDuplicate,
                    onDelete = onDelete,
                    onTagClick = onTagClick,
                    showCategory = showCategory,
                    compact = isGrid,
                )
            }
        }
    }
}

@Composable
fun TaskListItem(
    item: TaskWithCategory,
    tagsByName: Map<String, TodoTag>,
    onClick: (TodoTask) -> Unit,
    onToggleComplete: (TodoTask) -> Unit,
    onToggleStar: (TodoTask) -> Unit,
    onDuplicate: (TodoTask) -> Unit,
    onDelete: (TodoTask) -> Unit,
    modifier: Modifier = Modifier,
    onTagClick: ((String) -> Unit)? = null,
    showCategory: Boolean = true,
    compact: Boolean = false,
) {
    val task = item.task
    var menuExpanded by remember(task.id) { mutableStateOf(false) }
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        onClick = { onClick(task) },
        colors = com.wanbaohe.core.ui.widget.glass.tintedGlassCardColors(
            MaterialTheme.colorScheme.surfaceContainerLow
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                // 左侧留内边距，复选框不要贴着卡片边缘；右侧由 48dp 的更多按钮自带留白
                .padding(start = OneBoxDesignSystem.listItemHorizontalPadding),
        ) {
            val titleStyle = MaterialTheme.typography.bodyMedium
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
            ) {
                TaskCompletionButton(
                    task = task,
                    onToggle = onToggleComplete,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(
                        alpha = taskCheckAlpha(task.isCompleted),
                    ),
                    modifier = firstLineCenterAligned(titleStyle),
                )
                Text(
                    text = task.title,
                    style = titleStyle,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textDecoration = if (task.isCompleted) TextDecoration.LineThrough else null,
                    modifier = Modifier
                        .weight(1f)
                        .alignBy(FirstBaseline),
                )
                TaskOverflowMenu(
                    task = task,
                    onEdit = onClick,
                    onToggleStar = onToggleStar,
                    onDuplicate = onDuplicate,
                    onDelete = onDelete,
                    expanded = menuExpanded,
                    onExpandedChange = { menuExpanded = it },
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(
                        alpha = taskMoreAlpha(task.isCompleted),
                    ),
                    modifier = firstLineCenterAligned(titleStyle),
                )
            }
            TaskMetadata(
                item = item,
                tagsByName = tagsByName,
                onTagClick = onTagClick,
                showCategory = showCategory,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = CompletionCheckStartInset, bottom = OneBoxDesignSystem.compactSpacing),
            )
        }
    }
}

@Composable
private fun TaskMetadata(
    item: TaskWithCategory,
    tagsByName: Map<String, TodoTag>,
    onTagClick: ((String) -> Unit)?,
    showCategory: Boolean,
    modifier: Modifier = Modifier,
) {
    val task = item.task
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        if (showCategory) {
            Text(
                text = item.category?.title ?: stringResource(R.string.p1_inbox),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        task.dueDate?.let { dueDate ->
            val dateColor = if (task.isOverdue) {
                MaterialTheme.colorScheme.onErrorContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAccessTime,
                    contentDescription = null,
                    tint = dateColor,
                    modifier = Modifier.size(12.dp),
                )
                Text(
                    text = buildString {
                        append(formatTodoDate(dueDate))
                        if (task.hasDueTime) {
                            append(' ')
                            append(formatTaskTime(dueDate))
                        }
                    },
                    style = metaLabelStyle(),
                    color = dateColor,
                )
            }
        }
        if (!task.note.isNullOrBlank()) {
            Text(
                text = task.note,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                // 长语种的引导文案在两行里会断在半句，列表详情给到三行
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (task.tags.isNotEmpty() || task.priority != TodoTask.PRIORITY_MEDIUM) {
            FlexBox(
                config = {
                    wrap(FlexWrap.Wrap)
                    columnGap(OneBoxDesignSystem.microSpacing)
                    rowGap(OneBoxDesignSystem.microSpacing)
                },
            ) {
                if (task.priority != TodoTask.PRIORITY_MEDIUM) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFlag,
                        contentDescription = stringResource(
                            if (task.priority == TodoTask.PRIORITY_HIGH) {
                                R.string.priority_high
                            } else {
                                R.string.priority_low
                            }
                        ),
                        tint = priorityColor(task.priority),
                        modifier = Modifier.size(14.dp),
                    )
                }
                task.tags.forEachIndexed { index, tagName ->
                    TodoTagChip(
                        tagName = tagName,
                        tag = tagsByName[tagName],
                        themeIndex = tagsByName.keys.indexOf(tagName).takeIf { it >= 0 } ?: index,
                        onClick = onTagClick?.let { callback -> { callback(tagName) } },
                    )
                }
            }
        }
    }
}

/** 任务行勾选框的尺寸 */
internal val CompletionCheckSize: Dp = 18.dp

/** 勾选框与右侧文字的间距 */
private val CompletionCheckEndSpacing: Dp = 4.dp

/** 勾选框整体占位宽度（供元信息行与标题左边缘对齐） */
internal val CompletionCheckStartInset: Dp = CompletionCheckSize + CompletionCheckEndSpacing

/** 任务行「更多」按钮的触控尺寸 */
internal val TaskOverflowButtonSize: Dp = 48.dp

/**
 * 将勾选框、图标等控件的垂直中线对齐到同排 [Text] 第一行的字形视觉中心。
 *
 * 同排标题 [Text] 配合 `Modifier.alignBy(FirstBaseline)` 使用：
 * [FirstBaseline] 由底层字体引擎在当前分辨率、DPI、系统字号缩放（fontScale）、
 * 字体族及行高下实时算出，减去字形中心相对基线的高度（约 0.37em，兼顾 CJK 与拉丁字符）
 * 即可在单次布局内精准对齐，无需硬编码偏移，也不触发二次测量或首帧跳动。
 */
@Composable
internal fun RowScope.firstLineCenterAligned(
    textStyle: TextStyle,
    modifier: Modifier = Modifier,
): Modifier {
    val glyphCenterAboveBaselinePx = with(LocalDensity.current) {
        textStyle.fontSize.toPx() * FIRST_LINE_GLYPH_CENTER_RATIO
    }
    return modifier.alignBy { measured ->
        (measured.measuredHeight / 2f + glyphCenterAboveBaselinePx).roundToInt()
    }
}

private const val FIRST_LINE_GLYPH_CENTER_RATIO = 0.37f

/**
 * 勾选框 / 「更多」图标的淡化系数。
 *
 * 两个都是辅助控件，压淡一档免得跟标题抢视线；「更多」比勾选框更次要，
 * 已完成的行整体再淡一层（和标题的 0.45 淡化保持一致）。
 */
internal fun taskCheckAlpha(isCompleted: Boolean): Float = if (isCompleted) 0.45f else 0.68f
internal fun taskMoreAlpha(isCompleted: Boolean): Float = if (isCompleted) 0.4f else 0.55f

@Composable
fun TaskCompletionButton(
    task: TodoTask,
    onToggle: (TodoTask) -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onPrimaryContainer,
) {
    Icon(
        imageVector = if (task.isCompleted) {
            com.t8rin.imagetoolbox.core.resources.Icons.Outlined.CheckCircle
        } else {
            com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCheckBoxBlank
        },
        contentDescription = if (task.isCompleted) {
            stringResource(R.string.cd_task_completed)
        } else {
            stringResource(R.string.cd_task_pending)
        },
        tint = tint,
        modifier = modifier
            .padding(end = CompletionCheckEndSpacing)
            .size(CompletionCheckSize)
            .clickable(role = androidx.compose.ui.semantics.Role.Checkbox) {
                onToggle(task)
            },
    )
}

@Composable
fun TaskOverflowMenu(
    task: TodoTask,
    onEdit: (TodoTask) -> Unit,
    onToggleStar: (TodoTask) -> Unit,
    onDuplicate: (TodoTask) -> Unit,
    onDelete: (TodoTask) -> Unit,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    showButton: Boolean = true,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Box(modifier = modifier) {
        if (showButton) {
            IconButton(
                onClick = { onExpandedChange(true) },
                modifier = Modifier.size(TaskOverflowButtonSize),
            ) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMore,
                    contentDescription = stringResource(R.string.action_menu),
                    tint = contentColor,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
        EnhancedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { onExpandedChange(false) },
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_edit)) },
                leadingIcon = {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Edit,
                        contentDescription = null,
                    )
                },
                onClick = {
                    onExpandedChange(false)
                    onEdit(task)
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_duplicate)) },
                leadingIcon = {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Rounded.ContentCopy,
                        contentDescription = null,
                    )
                },
                onClick = {
                    onExpandedChange(false)
                    onDuplicate(task)
                },
            )
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(
                            if (task.isStarred) R.string.p1_remove_focus else R.string.p1_add_focus
                        )
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineStar,
                        contentDescription = null,
                    )
                },
                onClick = {
                    onExpandedChange(false)
                    onToggleStar(task)
                },
            )
            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Delete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                    )
                },
                onClick = {
                    onExpandedChange(false)
                    onDelete(task)
                },
            )
        }
    }
}

@Composable
fun TaskListEmptyState(
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (actionLabel != null && onAction != null) {
            OneSecondaryButton(
                text = actionLabel,
                onClick = onAction,
                modifier = Modifier.padding(top = OneBoxDesignSystem.itemSpacing),
            )
        }
    }
}

@Composable
private fun SwipeableTaskListItem(
    item: TaskWithCategory,
    tagsByName: Map<String, TodoTag>,
    onTaskClick: (TodoTask) -> Unit,
    onToggleComplete: (TodoTask) -> Unit,
    onToggleStar: (TodoTask) -> Unit,
    onDuplicate: (TodoTask) -> Unit,
    onDelete: (TodoTask) -> Unit,
    onTagClick: ((String) -> Unit)?,
    showCategory: Boolean,
    compact: Boolean,
) {
    val scope = rememberCoroutineScope()
    val revealState = rememberRevealState()
    SwipeToReveal(
        directions = setOf(RevealDirection.EndToStart),
        maxRevealDp = 72.dp,
        state = revealState,
        alphaTransformEnabled = true,
        revealedContentEnd = {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .padding(start = OneBoxDesignSystem.compactSpacing)
                    .width(72.dp)
                    .clip(ThemeCorners(OneBoxDesignSystem.mediumRadius))
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .clickable {
                        scope.launch { revealState.animateTo(RevealValue.Default) }
                        onDelete(item.task)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Delete,
                    contentDescription = stringResource(R.string.action_delete),
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        },
        swipeableContent = {
            TaskListItem(
                item = item,
                tagsByName = tagsByName,
                onClick = onTaskClick,
                onToggleComplete = onToggleComplete,
                onToggleStar = onToggleStar,
                onDuplicate = onDuplicate,
                onDelete = onDelete,
                onTagClick = onTagClick,
                showCategory = showCategory,
                compact = compact,
            )
        },
    )
}

private fun formatTaskTime(timestamp: Long): String =
    DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(timestamp))
