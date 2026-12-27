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

package com.wanbaohe.core.ui.widget.editor

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import kotlinx.coroutines.launch

/**
 * 编辑器非模态底部面板的子 Tab 描述项。
 */
@Immutable
data class EditorPanelTab(
    val id: String,
    val label: String,
    val icon: ImageVector? = null,
)

/**
 * 跨编辑器通用的「子 Tab + 分页内容」非模态面板容器：
 * - 顶部为极致扁平的横滚 Tab 胶囊条（通过 primaryContainer 区分选中态，无多余描边），
 *   右侧可选挂载 [trailingHeaderContent]（如添加、下载、完成/取消等紧凑操作）；
 * - 若提供 [onCollapse]（挂载于 [GlassEditorBottomChrome] 时自动注入），选中态子 Tab
 *   会展示折叠箭头，再次点击直接收起浮动层，未选中子 Tab 单击切换；
 * - 当未指定固定 [pageHeight] 且禁用侧滑（`userScrollEnabled = false`）时，自动改用
 *   [AnimatedContent] + [SizeTransform]，各子页按实际内容自适应高度并平滑伸缩；
 * - 其他场景沿用 [HorizontalPager] 支持左右滑动切换分组。
 */
@Composable
fun EditorPagedPanel(
    tabs: List<EditorPanelTab>,
    modifier: Modifier = Modifier,
    initialPage: Int = 0,
    pageHeight: Dp? = null,
    userScrollEnabled: Boolean = true,
    onCollapse: (() -> Unit)? = LocalEditorPanelCollapse.current,
    trailingHeaderContent: (@Composable RowScope.() -> Unit)? = null,
    onPageChange: (Int) -> Unit = {},
    pageContent: @Composable (pageIndex: Int) -> Unit,
) {
    if (tabs.isEmpty()) return
    val clampedInitial = initialPage.coerceIn(0, tabs.lastIndex)
    val useAdaptiveHeight = pageHeight == null && !userScrollEnabled
    var adaptivePage by rememberSaveable(tabs.size) { mutableIntStateOf(clampedInitial) }
    val pagerState = rememberPagerState(initialPage = clampedInitial) { tabs.size }
    val scope = rememberCoroutineScope()
    val currentPage = if (useAdaptiveHeight) {
        adaptivePage.coerceIn(0, tabs.lastIndex)
    } else {
        pagerState.currentPage
    }
    LaunchedEffect(currentPage) { onPageChange(currentPage) }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
            ) {
                tabs.forEachIndexed { index, tab ->
                    val selected = currentPage == index
                    val contentColor = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .height(34.dp)
                            .clip(ShapeDefaults.small)
                            .background(
                                if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    Color.Transparent
                                }
                            )
                            .clickable {
                                if (selected && onCollapse != null) {
                                    onCollapse()
                                } else if (useAdaptiveHeight) {
                                    adaptivePage = index
                                } else if (pagerState.currentPage != index) {
                                    scope.launch { pagerState.animateScrollToPage(index) }
                                }
                            }
                            .padding(horizontal = 12.dp),
                    ) {
                        if (tab.icon != null) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = contentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (selected && onCollapse != null) {
                            Icon(
                                imageVector = CoreIcons.Outlined.LineExpandMore,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
                            )
                        }
                    }
                }
            }
            if (trailingHeaderContent != null) {
                Spacer(Modifier.width(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    content = trailingHeaderContent,
                )
            }
        }

        if (useAdaptiveHeight) {
            AnimatedContent(
                targetState = currentPage,
                transitionSpec = {
                    (fadeIn(tween(160)) togetherWith fadeOut(tween(110))).using(
                        SizeTransform(clip = true) { _, _ ->
                            spring(stiffness = Spring.StiffnessMediumLow)
                        }
                    )
                },
                contentAlignment = Alignment.TopCenter,
                label = "editorPagedPanelAdaptiveContent",
                modifier = Modifier.fillMaxWidth(),
            ) { page ->
                pageContent(page)
            }
        } else {
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                userScrollEnabled = userScrollEnabled,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (pageHeight != null) Modifier.height(pageHeight) else Modifier),
            ) { page ->
                pageContent(page)
            }
        }
    }
}

/**
 * 编辑器横向快捷操作项描述（用于 AI 快捷处理、工具条等单行横滚场景）。
 */
@Immutable
data class EditorHorizontalActionItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val badge: String? = null,
    val highlighted: Boolean = false,
    val enabled: Boolean = true,
)

/**
 * 跨编辑器通用的单行横向滚动快捷操作条：
 * - 固定紧凑高度，使用图标 + 单行短标签，避免长文案撑高面板遮挡画布；
 * - [EditorHorizontalActionItem.highlighted] 用于突出主推项（如离线免费抠图），
 *   以 primaryContainer 区分主次，保持扁平无描边风格；
 * - 使用稳定 key/contentType 降低滚动重组开销。
 */
@Composable
fun EditorHorizontalActionStrip(
    items: List<EditorHorizontalActionItem>,
    onItemClick: (EditorHorizontalActionItem) -> Unit,
    modifier: Modifier = Modifier,
    onDisabledItemClick: ((EditorHorizontalActionItem) -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 2.dp),
) {
    val listState = rememberLazyListState()
    LazyRow(
        state = listState,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = contentPadding,
        modifier = modifier.fillMaxWidth(),
    ) {
        items(
            items = items,
            key = { it.id },
            contentType = { if (it.highlighted) "highlighted_action" else "standard_action" },
        ) { item ->
            EditorHorizontalActionTile(
                item = item,
                onClick = { onItemClick(item) },
                onDisabledClick = onDisabledItemClick?.let { callback -> { callback(item) } },
            )
        }
    }
}

@Composable
private fun EditorHorizontalActionTile(
    item: EditorHorizontalActionItem,
    onClick: () -> Unit,
    onDisabledClick: (() -> Unit)? = null,
) {
    val containerColor = if (item.highlighted) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val contentColor = if (item.highlighted) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val iconBgColor = if (item.highlighted) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val iconTint = if (item.highlighted) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val isClickable = item.enabled || onDisabledClick != null

    Box(
        modifier = Modifier
            .widthIn(min = 72.dp, max = 92.dp)
            .alpha(if (item.enabled) 1f else 0.45f)
            .clip(ShapeDefaults.default)
            .background(containerColor)
            .clickable(
                enabled = isClickable,
                onClick = {
                    if (item.enabled) onClick()
                    else onDisabledClick?.invoke()
                },
            )
            .padding(horizontal = 8.dp, vertical = 8.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(ShapeDefaults.small)
                    .background(iconBgColor),
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp),
                )
            }
            // 标签折两行:英文能力名("Lossless Compress")按单词换行显示完整,
            // 固定两行块保证一排磁贴等高;仍放不下再按宽度缩字号
            Text(
                text = item.label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                textAlign = TextAlign.Center,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                autoSize = TextAutoSize.StepBased(
                    minFontSize = 8.sp,
                    maxFontSize = MaterialTheme.typography.labelSmall.fontSize,
                    stepSize = 0.25.sp,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (!item.badge.isNullOrBlank()) {
            Text(
                text = item.badge,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                maxLines = 1,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .clip(ShapeDefaults.extraSmall)
                    .background(MaterialTheme.colorScheme.secondaryContainer)
                    .padding(horizontal = 4.dp, vertical = 1.dp),
            )
        }
    }
}
