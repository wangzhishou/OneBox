package com.wanbaohe.base.ui.card

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners

@Immutable
data class CardQuickMenuAction(
    val icon: ImageVector,
    val label: String,
    val active: Boolean = false,
    val onClick: () -> Unit,
)

@Immutable
data class CardListMenuAction(
    val icon: ImageVector,
    val label: String,
    val destructive: Boolean = false,
    val onClick: () -> Unit,
)

/** 只在打开时测量卡片，向可用空间更大的一侧展开，短窗口内允许菜单滚动。 */
@Composable
fun BoxScope.CardDropdownMenu(
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.(dismiss: () -> Unit) -> Unit,
) {
    var bounds by remember { mutableStateOf<Rect?>(null) }
    Box(Modifier.matchParentSize().onGloballyPositioned { bounds = it.boundsInWindow() }) {
        val anchor = bounds ?: return@Box
        val density = LocalDensity.current
        val safe = WindowInsets.safeDrawing
        val above = anchor.top - safe.getTop(density)
        val below = LocalWindowInfo.current.containerSize.height - safe.getBottom(density) - anchor.bottom
        val available = with(density) { maxOf(above, below).toDp() }
        EnhancedDropdownMenu(
            expanded = true,
            onDismissRequest = onDismiss,
            modifier = Modifier.matchParentSize(),
            expandUp = above > below,
            maxHeight = (available - 16.dp).coerceAtLeast(72.dp),
        ) {
            content(onDismiss)
        }
    }
}

/**
 * 卡片长按上下文浮层内容（类 iOS Context Menu 混合排布）：
 * - 顶部横向高频快钮（置顶 / 收藏 / 加锁），激活态走 `primaryContainer` 柔和提亮；
 * - 下方低频列表项（启动入口 / 桌面快捷方式 / 评论 / 编辑 / 删除），删除走 `error` 语义色；
 * - 极致扁平、无硬分割线，靠玻璃浓度与留白自然分层。
 */
@Composable
fun CardContextMenuContent(
    quickActions: List<CardQuickMenuAction>,
    listActions: List<CardListMenuAction>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tileShape = ThemeCorners(12.dp)
    val rowShape = ThemeCorners(10.dp)
    val quickLabelStyle = MaterialTheme.typography.labelSmall.copy(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
    )

    Column(
        modifier = modifier
            .widthIn(min = 228.dp, max = 264.dp)
            .padding(horizontal = 8.dp, vertical = 2.dp),
    ) {
        if (quickActions.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                quickActions.forEach { action ->
                    val containerColor = if (action.active) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    }
                    val contentColor = if (action.active) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                    val glassStyle = if (action.active) GlassStyle.Regular else GlassStyle.Thin

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 54.dp)
                            .clip(tileShape)
                            .glassBackground(
                                style = glassStyle,
                                shape = tileShape,
                                color = containerColor,
                                borderWidth = 0.dp,
                            )
                            .clickable(role = Role.Button) {
                                onDismiss()
                                action.onClick()
                            }
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                    ) {
                        Icon(
                            imageVector = action.icon,
                            contentDescription = null,
                            modifier = Modifier.size(19.dp),
                            tint = contentColor,
                        )
                        Text(
                            text = action.label,
                            style = quickLabelStyle,
                            color = contentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            autoSize = TextAutoSize.StepBased(
                                minFontSize = 9.5.sp,
                                maxFontSize = 11.sp,
                                stepSize = 0.5.sp,
                            ),
                        )
                    }
                }
            }
        }

        if (quickActions.isNotEmpty() && listActions.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
        }

        listActions.forEach { action ->
            val tint = if (action.destructive) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurface
            }
            val iconTint = if (action.destructive) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 42.dp)
                    .clip(rowShape)
                    .clickable(role = Role.Button) {
                        onDismiss()
                        action.onClick()
                    }
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = action.icon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = iconTint,
                )
                Text(
                    text = action.label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = tint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
