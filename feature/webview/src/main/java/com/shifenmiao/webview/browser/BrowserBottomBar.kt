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

package com.shifenmiao.webview.browser

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexJustifyContent
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.webview.R
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAddToHome
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAiChat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineArchive
import com.t8rin.imagetoolbox.core.resources.icons.line.LineArrowForwardIos
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBook
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBookmark
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBookmarkBorder
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBugReport
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronLeft
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDarkMode
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDevices
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDownload
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGridOn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImage
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLocHome
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMarkdownEdit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineOpenInBrowser
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePdf
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSearch
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSettings
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShield
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTab
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTravelExplore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineViewList
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import kotlin.math.abs

/**
 * 手机端悬浮光学胶囊底栏：
 * - 左右轻扫无缝切换相邻标签页、上滑直达 3D 标签画廊；
 * - 长按后退/前进按钮弹出当前标签历史步进列表。
 */
@Composable
fun BrowserBottomBar(
    canGoBack: Boolean,
    canGoForward: Boolean,
    tabCount: Int,
    selectedPage: BrowserState.BrowserPage,
    isBookmarkViewer: Boolean,
    isCollapsed: Boolean,
    onGoBack: () -> Unit,
    onLongPressBack: () -> Unit = {},
    onGoForward: () -> Unit,
    onLongPressForward: () -> Unit = {},
    onHome: () -> Unit,
    onEditBookmark: () -> Unit,
    onTabs: () -> Unit,
    onSwipeAdjacentTab: (Int) -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    var dragAccumX by remember { mutableFloatStateOf(0f) }
    var dragAccumY by remember { mutableFloatStateOf(0f) }

    SoundEffectOnInteraction(enabled = false) {
        AnimatedVisibility(
            visible = !isCollapsed,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = modifier.fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                GlassSurface(
                    modifier = Modifier
                        .widthIn(max = 420.dp)
                        .fillMaxWidth()
                        .pointerInput(tabCount) {
                            detectDragGestures(
                                onDragEnd = {
                                    when {
                                        dragAccumY < -54f && abs(dragAccumY) > abs(dragAccumX) -> {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onTabs()
                                        }
                                        dragAccumX > 72f -> {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSwipeAdjacentTab(-1)
                                        }
                                        dragAccumX < -72f -> {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSwipeAdjacentTab(1)
                                        }
                                    }
                                    dragAccumX = 0f
                                    dragAccumY = 0f
                                },
                                onDragCancel = {
                                    dragAccumX = 0f
                                    dragAccumY = 0f
                                },
                            ) { change, dragAmount ->
                                change.consume()
                                dragAccumX += dragAmount.x
                                dragAccumY += dragAmount.y
                            }
                        },
                    shape = ThemeCorners(28.dp),
                    style = GlassStyle.Thick,
                    color = scheme.surfaceContainer,
                    borderWidth = 0.dp,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BottomDockButton(
                            icon = Icons.Outlined.LineChevronLeft,
                            contentDescription = stringResource(R.string.browser_back),
                            enabled = canGoBack,
                            onClick = onGoBack,
                            onLongClick = onLongPressBack,
                        )
                        BottomDockButton(
                            icon = Icons.Outlined.LineArrowForwardIos,
                            contentDescription = stringResource(R.string.browser_forward),
                            enabled = canGoForward,
                            onClick = onGoForward,
                            onLongClick = onLongPressForward,
                        )
                        if (isBookmarkViewer) {
                            BottomDockButton(
                                icon = Icons.Outlined.LineMarkdownEdit,
                                contentDescription = stringResource(R.string.browser_edit_bookmark),
                                selected = true,
                                onClick = onEditBookmark,
                            )
                        } else {
                            BottomDockButton(
                                icon = Icons.Outlined.LineLocHome,
                                contentDescription = stringResource(R.string.browser_home),
                                selected = selectedPage == BrowserState.BrowserPage.Home,
                                onClick = onHome,
                            )
                        }
                        BottomDockButton(
                            icon = Icons.Outlined.LineTab,
                            contentDescription = stringResource(R.string.browser_tabs),
                            selected = selectedPage == BrowserState.BrowserPage.Tabs,
                            badgeCount = tabCount,
                            onClick = onTabs,
                        )
                        BottomDockButton(
                            icon = Icons.Outlined.LineMore,
                            contentDescription = stringResource(R.string.browser_more),
                            onClick = onMoreClick,
                        )
                    }
                }
            }
        }
    }
}

private data class MoreMenuAction(
    val icon: ImageVector,
    val label: String,
    val active: Boolean = false,
    val enabled: Boolean = true,
    val onClick: () -> Unit,
)

/**
 * 浏览器控制面板：
 * - 顶栏左置「网格 / 列表」样式切换胶囊，右置关闭按钮；
 * - 精简本地化操作术语，支持 4 列网格卡片模式与列表模式一键切换并记忆偏好。
 */
@Composable
fun BrowserMoreSheet(
    visible: Boolean,
    state: BrowserState,
    isTabHost: Boolean = false,
    onDismiss: () -> Unit,
    onMenuStyleChange: (MoreMenuStyle) -> Unit = {},
    onGoForward: () -> Unit = {},
    onGoHome: () -> Unit = {},
    onToggleReader: () -> Unit,
    onToggleDarkWeb: () -> Unit,
    onToggleDesktop: () -> Unit,
    onTogglePrivacy: () -> Unit,
    onBookmarkToggle: () -> Unit,
    onPinToHome: () -> Unit = {},
    onFindInPage: () -> Unit,
    onAskAiPage: () -> Unit = {},
    onTranslatePage: () -> Unit = {},
    onExportPng: () -> Unit,
    onExportPdf: () -> Unit,
    onSaveArchive: () -> Unit = {},
    onOpenDownloads: () -> Unit = {},
    onOpenDevTools: () -> Unit = {},
    onToggleSnapshot: () -> Unit,
    onOpenExternal: () -> Unit,
    onSharePage: () -> Unit,
    onBookmarks: () -> Unit,
    onSettings: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val hasPage = !state.isHomePage
    val menuStyle = state.settings.moreMenuStyle

    // 精简本地化操作标签
    val lblReader = stringResource(R.string.browser_menu_reader)
    val lblDark = stringResource(R.string.browser_menu_dark)
    val lblDesktop = stringResource(R.string.browser_desktop_site)
    val lblPrivate = stringResource(R.string.browser_menu_private)
    val lblForward = stringResource(R.string.browser_forward)
    val lblHome = stringResource(R.string.browser_home)
    val lblSnapshot = stringResource(
        if (state.isShowingSnapshot) R.string.browser_menu_original else R.string.browser_menu_snapshot
    )
    val lblAskAi = stringResource(R.string.browser_menu_ask_ai)
    val lblTranslate = stringResource(R.string.browser_menu_translate)
    val lblBookmark = stringResource(
        if (state.isCurrentPageBookmarked) R.string.browser_menu_bookmarked else R.string.browser_menu_bookmark
    )
    val lblPin = stringResource(R.string.browser_menu_pin)
    val lblFind = stringResource(R.string.browser_menu_find)
    val lblShare = stringResource(R.string.browser_menu_share)
    val lblExternal = stringResource(R.string.browser_menu_external)
    val lblOffline = stringResource(R.string.browser_menu_offline)
    val lblPng = stringResource(R.string.browser_menu_png)
    val lblPdf = stringResource(R.string.browser_menu_pdf)
    val lblDevTools = stringResource(R.string.browser_menu_devtools)
    val lblDownloads = stringResource(R.string.browser_downloads)
    val lblBookmarks = stringResource(R.string.browser_bookmarks)
    val lblSettings = stringResource(R.string.browser_settings)

    val pageActions = buildList {
        if (hasPage) {
            if (isTabHost && state.canGoForward) {
                add(MoreMenuAction(Icons.Outlined.LineArrowForwardIos, lblForward) { onDismiss(); onGoForward() })
            }
            if (isTabHost) {
                add(MoreMenuAction(Icons.Outlined.LineLocHome, lblHome) { onDismiss(); onGoHome() })
            }
            if (state.isBookmarkViewer && state.viewingBookmark?.hasSnapshot == true) {
                add(MoreMenuAction(Icons.Outlined.LineTravelExplore, lblSnapshot) { onDismiss(); onToggleSnapshot() })
            }
            add(MoreMenuAction(Icons.Outlined.LineAiChat, lblAskAi) { onDismiss(); onAskAiPage() })
            add(MoreMenuAction(Icons.Outlined.LineTravelExplore, lblTranslate) { onDismiss(); onTranslatePage() })
            add(
                MoreMenuAction(
                    icon = if (state.isCurrentPageBookmarked) Icons.Outlined.LineBookmark else Icons.Outlined.LineBookmarkBorder,
                    label = lblBookmark,
                    active = state.isCurrentPageBookmarked,
                ) { onDismiss(); onBookmarkToggle() }
            )
            add(MoreMenuAction(Icons.Outlined.LineAddToHome, lblPin) { onDismiss(); onPinToHome() })
            add(MoreMenuAction(Icons.Outlined.LineSearch, lblFind) { onDismiss(); onFindInPage() })
            add(MoreMenuAction(Icons.Outlined.LineShare, lblShare) { onDismiss(); onSharePage() })
            add(MoreMenuAction(Icons.Outlined.LineOpenInBrowser, lblExternal) { onDismiss(); onOpenExternal() })
        }
    }

    val toolActions = buildList {
        if (hasPage) {
            add(MoreMenuAction(Icons.Outlined.LineArchive, lblOffline) { onDismiss(); onSaveArchive() })
            add(MoreMenuAction(Icons.Outlined.LineImage, lblPng) { onDismiss(); onExportPng() })
            add(MoreMenuAction(Icons.Outlined.LinePdf, lblPdf) { onDismiss(); onExportPdf() })
            if (state.settings.developerToolsEnabled) {
                add(MoreMenuAction(Icons.Outlined.LineBugReport, lblDevTools) { onDismiss(); onOpenDevTools() })
            }
        }
        add(MoreMenuAction(Icons.Outlined.LineDownload, lblDownloads) { onDismiss(); onOpenDownloads() })
        add(MoreMenuAction(Icons.Outlined.LineBookmark, lblBookmarks) { onDismiss(); onBookmarks() })
        add(MoreMenuAction(Icons.Outlined.LineSettings, lblSettings) { onDismiss(); onSettings() })
    }

    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = { if (!it) onDismiss() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 顶部：左侧样式切换胶囊（网格 / 列表） + 右侧关闭图标
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MenuStyleSwitchCapsule(
                    selected = menuStyle,
                    onSelect = onMenuStyleChange,
                )
                GlassIconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineClose,
                        contentDescription = stringResource(R.string.browser_close),
                        modifier = Modifier.size(18.dp),
                        tint = scheme.onSurfaceVariant,
                    )
                }
            }

            // 高频状态开关 4 格砖（两种样式均常驻顶排）
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                QuickToggleTile(
                    icon = Icons.Outlined.LineBook,
                    label = lblReader,
                    active = state.isReaderModeActive,
                    enabled = hasPage,
                    onClick = { onDismiss(); onToggleReader() },
                    modifier = Modifier.weight(1f),
                )
                QuickToggleTile(
                    icon = Icons.Outlined.LineDarkMode,
                    label = lblDark,
                    active = state.settings.forceDarkWebContent,
                    onClick = { onDismiss(); onToggleDarkWeb() },
                    modifier = Modifier.weight(1f),
                )
                QuickToggleTile(
                    icon = Icons.Outlined.LineDevices,
                    label = lblDesktop,
                    active = state.isDesktopSiteOverride,
                    onClick = { onDismiss(); onToggleDesktop() },
                    modifier = Modifier.weight(1f),
                )
                QuickToggleTile(
                    icon = Icons.Outlined.LineShield,
                    label = lblPrivate,
                    active = state.settings.enablePrivacyMode,
                    onClick = { onDismiss(); onTogglePrivacy() },
                    modifier = Modifier.weight(1f),
                )
            }

            // 两种模式切换展示：网格模式 vs 列表模式
            AnimatedContent(
                targetState = menuStyle,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "more_menu_style",
            ) { style ->
                when (style) {
                    MoreMenuStyle.GRID -> {
                        val allGridActions = pageActions + toolActions
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            allGridActions.chunked(4).forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    rowItems.forEach { action ->
                                        QuickToggleTile(
                                            icon = action.icon,
                                            label = action.label,
                                            active = action.active,
                                            enabled = action.enabled,
                                            onClick = action.onClick,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    repeat(4 - rowItems.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }

                    MoreMenuStyle.LIST -> {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (pageActions.isNotEmpty()) {
                                GlassSurface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = ThemeCorners(18.dp),
                                    style = GlassStyle.Regular,
                                    color = scheme.surfaceContainer,
                                    borderWidth = 0.dp,
                                ) {
                                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                        pageActions.forEach { action ->
                                            SheetActionRow(
                                                icon = action.icon,
                                                label = action.label,
                                                active = action.active,
                                                onClick = action.onClick,
                                            )
                                        }
                                    }
                                }
                            }

                            val compactBtnPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                            FlexBox(
                                modifier = Modifier.fillMaxWidth(),
                                config = {
                                    wrap(FlexWrap.Wrap)
                                    justifyContent(FlexJustifyContent.End)
                                    columnGap(8.dp)
                                    rowGap(8.dp)
                                },
                            ) {
                                toolActions.forEach { action ->
                                    GlassTonalButton(
                                        onClick = action.onClick,
                                        contentPadding = compactBtnPadding,
                                    ) {
                                        Icon(action.icon, null, Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = action.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun MenuStyleSwitchCapsule(
    selected: MoreMenuStyle,
    onSelect: (MoreMenuStyle) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    GlassSurface(
        shape = ThemeCorners(50),
        style = GlassStyle.Regular,
        color = scheme.surfaceContainer,
        borderWidth = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            StylePillOption(
                icon = Icons.Outlined.LineGridOn,
                label = stringResource(R.string.browser_menu_style_grid),
                selected = selected == MoreMenuStyle.GRID,
                onClick = { onSelect(MoreMenuStyle.GRID) },
            )
            StylePillOption(
                icon = Icons.Outlined.LineViewList,
                label = stringResource(R.string.browser_menu_style_list),
                selected = selected == MoreMenuStyle.LIST,
                onClick = { onSelect(MoreMenuStyle.LIST) },
            )
        }
    }
}

@Composable
private fun StylePillOption(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    GlassSurface(
        modifier = Modifier
            .clip(ThemeCorners(50))
            .clickable(onClick = onClick),
        shape = ThemeCorners(50),
        style = if (selected) GlassStyle.Thick else GlassStyle.None,
        color = if (selected) scheme.primaryContainer else scheme.surfaceContainer,
        borderWidth = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier.size(15.dp),
                tint = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun QuickToggleTile(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val container = if (active) scheme.primaryContainer else scheme.surfaceContainer
    val fg = when {
        !enabled -> scheme.onSurface.copy(alpha = 0.32f)
        active -> scheme.onPrimaryContainer
        else -> scheme.onSurface
    }
    GlassSurface(
        modifier = modifier
            .clip(ThemeCorners(16.dp))
            .clickable(enabled = enabled, onClick = onClick),
        shape = ThemeCorners(16.dp),
        style = if (active) GlassStyle.Thick else GlassStyle.Regular,
        color = container,
        borderWidth = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 11.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier.size(20.dp),
                tint = fg,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SheetActionRow(
    icon: ImageVector,
    label: String,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = if (active) scheme.primary else scheme.onPrimaryContainer,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = if (active) scheme.primary else scheme.onSurface,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BottomDockButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean = true,
    selected: Boolean = false,
    badgeCount: Int = 0,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val tint = when {
        !enabled -> scheme.onSurface.copy(alpha = 0.3f)
        selected -> scheme.onPrimaryContainer
        else -> scheme.onSurfaceVariant
    }

    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(ThemeCorners(24.dp))
            .combinedClickable(
                enabled = enabled,
                onClick = onClick,
                onLongClick = onLongClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (badgeCount > 0) {
            BadgedBox(
                badge = {
                    Badge(
                        containerColor = scheme.primaryContainer,
                        contentColor = scheme.onPrimaryContainer,
                    ) {
                        Text(text = badgeCount.toString(), style = MaterialTheme.typography.labelSmall)
                    }
                },
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    modifier = Modifier.size(22.dp),
                    tint = tint,
                )
            }
        } else {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(22.dp),
                tint = tint,
            )
        }
    }
}
