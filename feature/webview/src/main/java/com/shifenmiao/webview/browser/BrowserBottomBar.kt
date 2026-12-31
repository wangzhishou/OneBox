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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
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
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDarkMode
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDevices
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDownload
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
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassSegmentedButtonRow
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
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
                                dragAccumX += dragAmount.x
                                dragAccumY += dragAmount.y
                                if (abs(dragAccumX) > 24f || abs(dragAccumY) > 24f) {
                                    change.consume()
                                }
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
 * - 快捷开关、页面操作与工具操作合并为统一数据源，不再混排多种控件形态；
 * - 顶部分段选择器切换「胶囊 / 列表 / 网格」三种纯净布局并记忆偏好，右上角统一关闭。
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

    val allActions = buildList {
        add(
            MoreMenuAction(
                icon = Icons.Outlined.LineBook,
                label = lblReader,
                active = state.isReaderModeActive,
                enabled = hasPage,
            ) { onDismiss(); onToggleReader() }
        )
        add(MoreMenuAction(Icons.Outlined.LineDarkMode, lblDark, active = state.settings.forceDarkWebContent) { onDismiss(); onToggleDarkWeb() })
        add(MoreMenuAction(Icons.Outlined.LineDevices, lblDesktop, active = state.isDesktopSiteOverride) { onDismiss(); onToggleDesktop() })
        add(MoreMenuAction(Icons.Outlined.LineShield, lblPrivate, active = state.settings.enablePrivacyMode) { onDismiss(); onTogglePrivacy() })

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
        title = stringResource(R.string.browser_more),
        showCloseButton = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            GlassSegmentedButtonRow(
                options = MoreMenuStyle.entries,
                selectedOption = menuStyle,
                onOptionSelected = onMenuStyleChange,
                modifier = Modifier.fillMaxWidth(),
                rowStyle = GlassStyle.Thin,
                selectedStyle = GlassStyle.Thick,
                rowBorderWidth = 0.dp,
                buttonBorderWidth = 0.dp,
                label = { style ->
                    Text(
                        text = stringResource(
                            when (style) {
                                MoreMenuStyle.CAPSULE -> R.string.browser_menu_style_capsule
                                MoreMenuStyle.LIST -> R.string.browser_menu_style_list
                                MoreMenuStyle.GRID -> R.string.browser_menu_style_grid
                            }
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )

            AnimatedContent(
                targetState = menuStyle,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "more_menu_style",
            ) { style ->
                when (style) {
                    MoreMenuStyle.CAPSULE -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 420.dp)
                                .verticalScroll(rememberScrollState()),
                        ) {
                            FlexBox(
                                modifier = Modifier.fillMaxWidth(),
                                config = {
                                    wrap(FlexWrap.Wrap)
                                    justifyContent(FlexJustifyContent.Start)
                                    columnGap(8.dp)
                                    rowGap(8.dp)
                                },
                            ) {
                                allActions.forEach { action ->
                                    GlassFilterChip(
                                        selected = action.active,
                                        onClick = action.onClick,
                                        enabled = action.enabled,
                                        shape = CircleShape,
                                        pressedShape = CircleShape,
                                        glassBorderWidth = 0.dp,
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                        leadingIcon = {
                                            Icon(
                                                imageVector = action.icon,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = action.label,
                                                style = MaterialTheme.typography.labelLarge,
                                                maxLines = 1,
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }

                    MoreMenuStyle.LIST -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 420.dp)
                                .verticalScroll(rememberScrollState()),
                        ) {
                            GlassSurface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = ThemeCorners(18.dp),
                                style = GlassStyle.Regular,
                                color = scheme.surfaceContainer,
                                borderWidth = 0.dp,
                            ) {
                                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                    allActions.forEach { action ->
                                        SheetActionRow(
                                            icon = action.icon,
                                            label = action.label,
                                            active = action.active,
                                            enabled = action.enabled,
                                            onClick = action.onClick,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    MoreMenuStyle.GRID -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 440.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            allActions.chunked(4).forEach { rowItems ->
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
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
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
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ThemeCorners(14.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = when {
                !enabled -> scheme.onSurface.copy(alpha = 0.32f)
                active -> scheme.onPrimaryContainer
                else -> scheme.onSurfaceVariant
            },
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = when {
                !enabled -> scheme.onSurface.copy(alpha = 0.38f)
                active -> scheme.onPrimaryContainer
                else -> scheme.onSurface
            },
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
