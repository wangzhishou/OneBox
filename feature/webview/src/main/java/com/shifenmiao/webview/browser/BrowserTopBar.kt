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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.selectAll
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.theme.AppTheme
import com.shifenmiao.webview.R
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAddCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAiChat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineArrowForwardIos
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBook
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBookmark
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBookmarkBorder
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronLeft
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClear
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDrawerClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDrawerOpen
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFilterFrames
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLocHome
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLock
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRestartAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSearch
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShield
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStop
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTab
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.webview.browser.ui.OpticalProgressLine
import com.wanbaohe.webview.browser.ui.SiteMonogramBadge

/**
 * 手机端光学顶栏：
 * - 浏览态：极简悬浮胶囊，隐藏冗长 URL 仅呈主域名与 HTTPS/快照/隐私徽章 + 光学流光加载条，随滚动收起；
 * - 聚焦态：迁移至 Compose 1.14 `TextFieldState`，聚焦自动全选并展开完整输入胶囊。
 */
@Composable
fun BrowserTopBar(
    addressState: TextFieldState,
    focusRequester: FocusRequester,
    state: BrowserState,
    isSearchFocused: Boolean,
    isCollapsed: Boolean,
    isTabHost: Boolean = false,
    onSearchFocusChange: (Boolean) -> Unit,
    onCancelSearch: () -> Unit = { onSearchFocusChange(false) },
    onSubmit: () -> Unit,
    onGoBack: () -> Unit,
    onHome: () -> Unit = {},
    onReload: () -> Unit,
    onStop: () -> Unit,
    onToggleReader: () -> Unit,
    onToggleSnapshot: () -> Unit,
    onOpenTabs: () -> Unit = {},
    onOpenBookmarks: () -> Unit = {},
    onOpenMore: () -> Unit = {},
    onSwipeAdjacentTab: (Int) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val displayHost = remember(state.currentUrl, state.currentTitle, state.isShowingSnapshot) {
        when {
            state.isHomePage -> ""
            state.isShowingSnapshot -> state.viewingBookmark?.title?.ifBlank { state.currentUrl.extractDisplayHost() } ?: ""
            else -> state.currentUrl.extractDisplayHost().ifBlank { state.currentTitle }
        }
    }

    // 起始页/子页非聚焦时呈极简通透眉栏，让 OpenGL 光学舞台充分呼吸
    val showMinimalChromeOnly = !isSearchFocused &&
        (state.selectedPage != BrowserState.BrowserPage.Home || state.isHomePage)
    val isTabStartPage = isTabHost && state.isHomePage && state.selectedPage == BrowserState.BrowserPage.Home

    SoundEffectOnInteraction(enabled = false) {
        AnimatedVisibility(
            visible = !isCollapsed || isSearchFocused || showMinimalChromeOnly,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
            modifier = modifier.fillMaxWidth(),
        ) {
            if (showMinimalChromeOnly) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(
                            horizontal = AppTheme.dimens.pageHorizontal,
                            vertical = 6.dp,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    if (isTabStartPage) {
                        // 一级 Tab 起始页：取消退出箭头，左置克制环境微标，右置标签/书签/更多轻操作组
                        if (state.settings.enablePrivacyMode) {
                            GlassSurface(
                                shape = ThemeCorners(50),
                                style = GlassStyle.Medium,
                                color = scheme.tertiaryContainer,
                                borderWidth = 0.dp,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.LineShield,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                        tint = scheme.onTertiaryContainer,
                                    )
                                    Text(
                                        text = stringResource(R.string.browser_privacy_mode),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = scheme.onTertiaryContainer,
                                    )
                                }
                            }
                        } else {
                            Spacer(modifier = Modifier.width(8.dp))
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            BrowserTabCountIconButton(
                                tabCount = state.openedTabCount,
                                selected = false,
                                onClick = onOpenTabs,
                            )
                            GlassIconButton(
                                onClick = onOpenBookmarks,
                                modifier = Modifier.size(42.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.LineBookmark,
                                    contentDescription = stringResource(R.string.browser_bookmarks_history),
                                    modifier = Modifier.size(20.dp),
                                    tint = scheme.onSurfaceVariant,
                                )
                            }
                            GlassIconButton(
                                onClick = onOpenMore,
                                modifier = Modifier.size(42.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.LineMore,
                                    contentDescription = stringResource(R.string.browser_more),
                                    modifier = Modifier.size(20.dp),
                                    tint = scheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        GlassIconButton(
                            onClick = onGoBack,
                            modifier = Modifier.size(44.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LineChevronLeft,
                                contentDescription = stringResource(R.string.browser_back),
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        if (!state.isHomePage && state.selectedPage != BrowserState.BrowserPage.Home) {
                            Text(
                                text = displayHost,
                                style = MaterialTheme.typography.labelLarge,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 12.dp),
                            )
                        }
                        Spacer(modifier = Modifier.size(44.dp))
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (!isSearchFocused) {
                            val showHomeInLeftSlot = isTabHost && !state.canGoBack && !state.isHomePage
                            GlassIconButton(
                                onClick = if (showHomeInLeftSlot) onHome else onGoBack,
                                modifier = Modifier.size(42.dp),
                            ) {
                                Icon(
                                    imageVector = if (showHomeInLeftSlot) {
                                        Icons.Outlined.LineLocHome
                                    } else {
                                        Icons.Outlined.LineChevronLeft
                                    },
                                    contentDescription = stringResource(
                                        if (showHomeInLeftSlot) R.string.browser_home else R.string.browser_back
                                    ),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }

                        OpticalAddressCapsule(
                            addressState = addressState,
                            focusRequester = focusRequester,
                            displayHost = displayHost,
                            state = state,
                            isSearchFocused = isSearchFocused,
                            showInlineReload = isTabHost && !isSearchFocused && !state.isHomePage,
                            enableSwipeTabGesture = isTabHost && !isSearchFocused && state.openedTabCount > 1,
                            onSearchFocusChange = onSearchFocusChange,
                            onSubmit = onSubmit,
                            onReload = onReload,
                            onStop = onStop,
                            onToggleSnapshot = onToggleSnapshot,
                            onSwipeAdjacentTab = onSwipeAdjacentTab,
                            modifier = Modifier.weight(1f),
                        )

                        if (isSearchFocused) {
                            Text(
                                text = stringResource(R.string.browser_cancel),
                                style = MaterialTheme.typography.labelLarge,
                                color = scheme.onPrimaryContainer,
                                modifier = Modifier
                                    .clip(ThemeCorners(14.dp))
                                    .clickable { onCancelSearch() }
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                            )
                        } else if (isTabHost) {
                            // 浏览器 Tab 网页浏览态：零双重底栏，顶栏右侧承接阅读/标签画廊/更多
                            if (!state.isHomePage) {
                                GlassIconButton(
                                    onClick = onToggleReader,
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.LineBook,
                                        contentDescription = stringResource(R.string.browser_reader_mode),
                                        modifier = Modifier.size(19.dp),
                                        tint = if (state.isReaderModeActive) scheme.primary else scheme.onSurfaceVariant,
                                    )
                                }
                            }
                            BrowserTabCountIconButton(
                                tabCount = state.openedTabCount,
                                selected = state.selectedPage == BrowserState.BrowserPage.Tabs,
                                onClick = onOpenTabs,
                                buttonSize = 40.dp,
                            )
                            GlassIconButton(
                                onClick = onOpenMore,
                                modifier = Modifier.size(40.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.LineMore,
                                    contentDescription = stringResource(R.string.browser_more),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        } else {
                            if (!state.isHomePage) {
                                GlassIconButton(
                                    onClick = onToggleReader,
                                    modifier = Modifier.size(42.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.LineBook,
                                        contentDescription = stringResource(R.string.browser_reader_mode),
                                        modifier = Modifier.size(19.dp),
                                        tint = if (state.isReaderModeActive) scheme.primary else scheme.onSurfaceVariant,
                                    )
                                }
                            }
                            GlassIconButton(
                                onClick = if (state.isLoading) onStop else onReload,
                                modifier = Modifier.size(42.dp),
                            ) {
                                Icon(
                                    imageVector = if (state.isLoading) Icons.Outlined.LineStop else Icons.Outlined.LineRestartAlt,
                                    contentDescription = stringResource(
                                        if (state.isLoading) R.string.browser_stop else R.string.browser_refresh
                                    ),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BrowserTabCountIconButton(
    tabCount: Int,
    selected: Boolean,
    onClick: () -> Unit,
    buttonSize: androidx.compose.ui.unit.Dp = 42.dp,
) {
    val scheme = MaterialTheme.colorScheme
    GlassIconButton(
        onClick = onClick,
        modifier = Modifier.size(buttonSize),
    ) {
        BadgedBox(
            badge = {
                if (tabCount > 0) {
                    Badge(
                        containerColor = scheme.primaryContainer,
                        contentColor = scheme.onPrimaryContainer,
                    ) {
                        Text(
                            text = tabCount.coerceAtMost(99).toString(),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            },
        ) {
            Icon(
                imageVector = Icons.Outlined.LineTab,
                contentDescription = stringResource(R.string.browser_tabs),
                modifier = Modifier.size(20.dp),
                tint = if (selected) scheme.primary else scheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Pad 横屏一体化桌面级工作顶栏：
 * - 第一行：紧凑玻璃标签条（左侧返回 + 侧栏开关，中间可滚动胶囊标签，右侧新建 + 3D 展台入口）；
 * - 第二行：桌面导航组 + 居中限宽 640dp 光学地址胶囊 + 阅读/收藏/更多工具组，彻底取消手机底栏。
 */
@Composable
fun BrowserPadTopChrome(
    addressState: TextFieldState,
    focusRequester: FocusRequester,
    state: BrowserState,
    isSearchFocused: Boolean,
    isTabHost: Boolean = false,
    onSearchFocusChange: (Boolean) -> Unit,
    onSubmit: () -> Unit,
    onExitBrowser: () -> Unit,
    onToggleSidebar: () -> Unit,
    onGoBack: () -> Unit,
    onGoForward: () -> Unit,
    onReload: () -> Unit,
    onStop: () -> Unit,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onAddTab: () -> Unit,
    onOpenTabGallery: () -> Unit,
    onToggleReader: () -> Unit,
    onToggleBookmark: () -> Unit,
    onToggleSnapshot: () -> Unit,
    onOpenMore: () -> Unit,
    onAskAi: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val displayHost = remember(state.currentUrl, state.currentTitle, state.isShowingSnapshot) {
        when {
            state.isHomePage -> ""
            state.isShowingSnapshot -> state.viewingBookmark?.title?.ifBlank { state.currentUrl.extractDisplayHost() } ?: ""
            else -> state.currentUrl.extractDisplayHost().ifBlank { state.currentTitle }
        }
    }

    SoundEffectOnInteraction(enabled = false) {
        GlassSurface(
            modifier = modifier.fillMaxWidth(),
            shape = ThemeCorners(0.dp),
            style = if (isTabHost) GlassStyle.Thin else GlassStyle.Regular,
            color = scheme.surfaceContainer,
            borderWidth = 0.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Row 1: 顶部桌面级胶囊标签条
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (!isTabHost) {
                        GlassIconButton(
                            onClick = onExitBrowser,
                            modifier = Modifier.size(38.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LineChevronLeft,
                                contentDescription = stringResource(R.string.browser_back),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    GlassIconButton(
                        onClick = onToggleSidebar,
                        modifier = Modifier.size(38.dp),
                    ) {
                        Icon(
                            imageVector = if (state.isPadSidebarOpen) Icons.Outlined.LineDrawerClose else Icons.Outlined.LineDrawerOpen,
                            contentDescription = stringResource(R.string.browser_sidebar),
                            modifier = Modifier.size(19.dp),
                            tint = if (state.isPadSidebarOpen) scheme.primary else scheme.onSurfaceVariant,
                        )
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        state.openedTabs.forEach { tab ->
                            val isActive = tab.id == state.activeTabId &&
                                state.selectedPage == BrowserState.BrowserPage.Home
                            GlassSurface(
                                modifier = Modifier
                                    .widthIn(min = 128.dp, max = 216.dp)
                                    .height(34.dp)
                                    .clip(ThemeCorners(12.dp))
                                    .clickable { onSelectTab(tab.id) },
                                shape = ThemeCorners(12.dp),
                                style = if (isActive) GlassStyle.Thick else GlassStyle.Thin,
                                color = if (isActive) scheme.primaryContainer else scheme.surfaceContainer,
                                borderWidth = 0.dp,
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 8.dp, end = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    SiteMonogramBadge(
                                        url = tab.url,
                                        faviconUrl = tab.favicon,
                                        title = tab.title,
                                        containerSize = 20.dp,
                                        iconSize = 12.dp,
                                        cornerRadius = 6.dp,
                                        style = GlassStyle.Thin,
                                    )
                                    Text(
                                        text = tab.title.ifBlank { stringResource(R.string.browser_new_tab) },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (isActive) scheme.onPrimaryContainer else scheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(ThemeCorners(8.dp))
                                            .clickable { onCloseTab(tab.id) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.LineClose,
                                            contentDescription = stringResource(R.string.browser_close),
                                            modifier = Modifier.size(13.dp),
                                            tint = if (isActive) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }

                        GlassIconButton(
                            onClick = onAddTab,
                            modifier = Modifier.size(34.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LineAddCircleOutline,
                                contentDescription = stringResource(R.string.browser_new_tab),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    GlassIconButton(
                        onClick = onOpenTabGallery,
                        modifier = Modifier.size(38.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineFilterFrames,
                            contentDescription = stringResource(R.string.browser_tabs),
                            modifier = Modifier.size(19.dp),
                            tint = if (state.selectedPage == BrowserState.BrowserPage.Tabs) scheme.primary else scheme.onSurfaceVariant,
                        )
                    }
                }

                // Row 2: 导航 + 居中限宽地址胶囊 + 效率工具组
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    GlassIconButton(
                        onClick = onGoBack,
                        enabled = state.canGoBack,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineChevronLeft,
                            contentDescription = stringResource(R.string.browser_back),
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    GlassIconButton(
                        onClick = onGoForward,
                        enabled = state.canGoForward,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineArrowForwardIos,
                            contentDescription = stringResource(R.string.browser_forward),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    GlassIconButton(
                        onClick = if (state.isLoading) onStop else onReload,
                        enabled = !state.isHomePage,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            imageVector = if (state.isLoading) Icons.Outlined.LineStop else Icons.Outlined.LineRestartAlt,
                            contentDescription = stringResource(
                                if (state.isLoading) R.string.browser_stop else R.string.browser_refresh
                            ),
                            modifier = Modifier.size(19.dp),
                        )
                    }

                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        OpticalAddressCapsule(
                            addressState = addressState,
                            focusRequester = focusRequester,
                            displayHost = displayHost,
                            state = state,
                            isSearchFocused = isSearchFocused,
                            onSearchFocusChange = onSearchFocusChange,
                            onSubmit = onSubmit,
                            onToggleSnapshot = onToggleSnapshot,
                            modifier = Modifier
                                .widthIn(max = 640.dp)
                                .fillMaxWidth(),
                        )
                    }

                    if (onAskAi != null && !state.isHomePage) {
                        GlassIconButton(
                            onClick = onAskAi,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LineAiChat,
                                contentDescription = stringResource(R.string.browser_ask_ai_page),
                                modifier = Modifier.size(19.dp),
                                tint = scheme.primary,
                            )
                        }
                    }
                    GlassIconButton(
                        onClick = onToggleReader,
                        enabled = !state.isHomePage,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineBook,
                            contentDescription = stringResource(R.string.browser_reader_mode),
                            modifier = Modifier.size(19.dp),
                            tint = if (state.isReaderModeActive) scheme.primary else scheme.onSurfaceVariant,
                        )
                    }
                    GlassIconButton(
                        onClick = onToggleBookmark,
                        enabled = !state.isHomePage,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            imageVector = if (state.isCurrentPageBookmarked) Icons.Outlined.LineBookmark else Icons.Outlined.LineBookmarkBorder,
                            contentDescription = stringResource(
                                if (state.isCurrentPageBookmarked) R.string.browser_remove_bookmark else R.string.browser_add_bookmark
                            ),
                            modifier = Modifier.size(19.dp),
                            tint = if (state.isCurrentPageBookmarked) scheme.primary else scheme.onSurfaceVariant,
                        )
                    }
                    GlassIconButton(
                        onClick = onOpenMore,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineMore,
                            contentDescription = stringResource(R.string.browser_more),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OpticalAddressCapsule(
    addressState: TextFieldState,
    focusRequester: FocusRequester,
    displayHost: String,
    state: BrowserState,
    isSearchFocused: Boolean,
    showInlineReload: Boolean = false,
    enableSwipeTabGesture: Boolean = false,
    onSearchFocusChange: (Boolean) -> Unit,
    onSubmit: () -> Unit,
    onReload: () -> Unit = {},
    onStop: () -> Unit = {},
    onToggleSnapshot: () -> Unit,
    onSwipeAdjacentTab: (Int) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val isSecure = remember(state.currentUrl) { state.currentUrl.isSecureHttps() }
    var swipeAccumX by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isSearchFocused) {
        if (isSearchFocused) {
            try {
                focusRequester.requestFocus()
            } catch (_: Throwable) {
            }
            addressState.edit { selectAll() }
        }
    }

    GlassSurface(
        modifier = modifier
            .height(44.dp)
            .then(
                if (enableSwipeTabGesture) {
                    Modifier.pointerInput(state.openedTabCount) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                when {
                                    swipeAccumX > 64f -> {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSwipeAdjacentTab(-1)
                                    }
                                    swipeAccumX < -64f -> {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSwipeAdjacentTab(1)
                                    }
                                }
                                swipeAccumX = 0f
                            },
                            onDragCancel = { swipeAccumX = 0f },
                        ) { change, dragAmount ->
                            change.consume()
                            swipeAccumX += dragAmount
                        }
                    }
                } else {
                    Modifier
                }
            ),
        shape = ThemeCorners(22.dp),
        style = if (isSearchFocused) GlassStyle.Dense else GlassStyle.Medium,
        color = if (state.settings.enablePrivacyMode) scheme.tertiaryContainer else scheme.surfaceContainer,
        borderWidth = 0.dp,
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .padding(start = 12.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when {
                    state.isShowingSnapshot && !isSearchFocused -> {
                        GlassSurface(
                            modifier = Modifier
                                .clip(ThemeCorners(50))
                                .clickable(onClick = onToggleSnapshot),
                            shape = ThemeCorners(50),
                            style = GlassStyle.Thick,
                            color = scheme.secondaryContainer,
                            borderWidth = 0.dp,
                        ) {
                            Text(
                                text = stringResource(R.string.browser_snapshot_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                    state.settings.enablePrivacyMode -> {
                        Icon(
                            imageVector = Icons.Outlined.LineShield,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = scheme.onTertiaryContainer,
                        )
                    }
                    isSecure && !isSearchFocused -> {
                        Icon(
                            imageVector = Icons.Outlined.LineLock,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = scheme.onSurfaceVariant,
                        )
                    }
                    else -> {
                        Icon(
                            imageVector = Icons.Outlined.LineSearch,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = scheme.onSurfaceVariant,
                        )
                    }
                }

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    val showHostText = !isSearchFocused && displayHost.isNotBlank()
                    if (addressState.text.isEmpty() && !showHostText) {
                        Text(
                            text = stringResource(R.string.browser_search_or_url),
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    // BasicTextField 常驻组合，避免聚焦态切换时销毁持有焦点的 FocusTargetNode
                    // 触发 Compose 焦点系统与 WebView AndroidView 互操作的竞态崩溃。
                    BasicTextField(
                        state = addressState,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = scheme.onSurface),
                        cursorBrush = SolidColor(scheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        onKeyboardAction = { onSubmit() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .alpha(if (showHostText) 0f else 1f)
                            .focusRequester(focusRequester)
                            .onFocusChanged { onSearchFocusChange(it.isFocused) },
                    )
                    if (showHostText) {
                        // 浏览态：主域名覆盖层（置于输入框上层吞掉点击，点击立即切入完整 URL 编辑）
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clickable {
                                    onSearchFocusChange(true)
                                    try {
                                        focusRequester.requestFocus()
                                    } catch (_: Throwable) {
                                    }
                                },
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Text(
                                text = displayHost,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Medium,
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                if (isSearchFocused && addressState.text.isNotEmpty() && addressState.text.toString() != "about:blank") {
                    GlassIconButton(
                        onClick = { addressState.edit { replace(0, length, "") } },
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineClear,
                            contentDescription = stringResource(R.string.browser_clear),
                            modifier = Modifier.size(17.dp),
                        )
                    }
                } else if (showInlineReload) {
                    GlassIconButton(
                        onClick = if (state.isLoading) onStop else onReload,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            imageVector = if (state.isLoading) Icons.Outlined.LineStop else Icons.Outlined.LineRestartAlt,
                            contentDescription = stringResource(
                                if (state.isLoading) R.string.browser_stop else R.string.browser_refresh
                            ),
                            modifier = Modifier.size(17.dp),
                            tint = scheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // 胶囊底缘光学流光加载条
            OpticalProgressLine(
                progress = state.progress,
                isLoading = state.isLoading && !isSearchFocused,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp),
            )
        }
    }
}
