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
 */

package com.wanbaohe.core.ui.widget.editor

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.res.stringResource
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.R as CoreRes
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassDense
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.LocalPillButtonGlassStyle
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem

/**
 * 图像编辑器底部通栏 Tab 描述项，与「图片创作」EditorBottomBar 保持一致。
 */
@Immutable
data class GlassEditorTab(
    val id: String,
    val label: String,
    val icon: ImageVector,
)

/**
 * 由 [GlassEditorBottomChrome] 向下透传的「收起当前浮动面板」回调；
 * 挂载在其中的 [EditorPagedPanel] 会在选中子 Tab 上显示折叠箭头并支持点击收起。
 */
val LocalEditorPanelCollapse = staticCompositionLocalOf<(() -> Unit)?> { null }

private val EDITOR_TAB_MIN_WIDTH = 64.dp
private val EDITOR_BOTTOM_BAR_SHAPE = ThemeCorners(topStart = 24.dp, topEnd = 24.dp)

/**
 * 通栏无左右留白的 Glass 编辑器底栏与面板组合（对齐「图片创作」交互规范）：
 * - 整个底部区域通栏铺满（无左右外边距），使用公共 [glassDense] 玻璃容器；
 * - 默认无折叠/展开箭头：点击未激活 Tab 展开对应面板，再点当前 Tab 收起面板；
 *   [showCollapseAction] 为 true 时，面板展开期间在浮动层右上角显示圆形玻璃收起按钮（[GlassIconButton]）；
 * - 面板自适应内容高度并受 [maxPanelHeight] 限制，切换底部 Tab 时平滑伸缩过渡；
 * - 底部单行承载：左侧 Tab 区（宽屏均分、窄屏横滑）+ 右侧固定主操作按钮（保存/导出）。
 */
@Composable
fun GlassEditorBottomChrome(
    tabs: List<GlassEditorTab>,
    activeTabId: String?,
    onTabClick: (String) -> Unit,
    trailingAction: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    maxPanelHeight: Dp = 240.dp,
    panelVisible: Boolean = activeTabId != null,
    navigationBarsPadding: Boolean = true,
    showCollapseAction: Boolean = false,
    panelContent: (@Composable (tabId: String) -> Unit)? = null,
) {
    val showPanel = panelVisible && activeTabId != null && panelContent != null

    Column(
        modifier = modifier
            .fillMaxWidth()
            .glassDense(shape = EDITOR_BOTTOM_BAR_SHAPE)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { /* 消费点击，防止穿透到画布 */ },
            )
            .then(if (navigationBarsPadding) Modifier.navigationBarsPadding() else Modifier),
    ) {
        if (panelContent != null) {
            AnimatedVisibility(
                visible = showPanel,
                enter = expandVertically(expandFrom = Alignment.Bottom) + fadeIn(),
                exit = shrinkVertically(shrinkTowards = Alignment.Bottom) + fadeOut(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .wrapContentHeight()
                        .heightIn(max = maxPanelHeight),
                ) {
                    if (showCollapseAction && activeTabId != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp, end = 4.dp),
                            contentAlignment = Alignment.CenterEnd,
                        ) {
                            GlassIconButton(
                                onClick = { onTabClick(activeTabId) },
                                style = GlassStyle.Thin,
                                glassBorderWidth = 0.dp,
                            ) {
                                Icon(
                                    imageVector = CoreIcons.Outlined.LineExpandMore,
                                    contentDescription = stringResource(CoreRes.string.hide),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
                                )
                            }
                        }
                    }
                    AnimatedContent(
                        targetState = activeTabId,
                        transitionSpec = {
                            (fadeIn(tween(180)) togetherWith fadeOut(tween(120))).using(
                                SizeTransform(clip = true) { _, _ ->
                                    spring(stiffness = Spring.StiffnessMediumLow)
                                }
                            )
                        },
                        contentAlignment = Alignment.BottomCenter,
                        label = "glassEditorPanelAnimatedContent",
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                    ) { currentId ->
                        if (currentId != null) {
                            CompositionLocalProvider(
                                LocalEditorPanelCollapse provides if (showCollapseAction) {
                                    null
                                } else {
                                    { onTabClick(currentId) }
                                }
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(
                                            start = 12.dp,
                                            end = 12.dp,
                                            top = if (showCollapseAction) 0.dp else 10.dp,
                                            bottom = 10.dp,
                                        ),
                                ) {
                                    panelContent(currentId)
                                }
                            }
                        }
                    }
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
        ) {
            BoxWithConstraints(modifier = Modifier.weight(1f)) {
                val count = tabs.size.coerceAtLeast(1)
                val itemWidth = maxOf(EDITOR_TAB_MIN_WIDTH, maxWidth / count)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    tabs.forEach { tab ->
                        GlassEditorTabItem(
                            tab = tab,
                            isActive = activeTabId == tab.id,
                            onClick = { onTabClick(tab.id) },
                            // 必须等宽固定：用 widthIn(min=...) 时首个长标签会把自身撑宽，
                            // 把后面的 Tab 挤到 horizontalScroll 视口外，标签被截成「Mode de mise à …」。
                            modifier = Modifier.width(itemWidth),
                        )
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            CompositionLocalProvider(LocalPillButtonGlassStyle provides GlassStyle.Dense) {
                trailingAction()
            }
        }
    }
}

@Composable
private fun GlassEditorTabItem(
    tab: GlassEditorTab,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val contentColor = if (isActive) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .defaultMinSize(minWidth = EDITOR_TAB_MIN_WIDTH, minHeight = 56.dp)
            .clip(ShapeDefaults.default)
            .background(
                if (isActive) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    Color.Transparent
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Icon(
            imageVector = tab.icon,
            contentDescription = tab.label,
            tint = contentColor,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.height(2.dp))
        EditorToolLabel(
            text = tab.label,
            color = contentColor,
            maxLines = 2,
        )
    }
}
