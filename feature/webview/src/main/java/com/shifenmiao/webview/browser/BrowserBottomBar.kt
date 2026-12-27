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
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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

/**
 * 三层结构控制面板：
 * - 顶排：4 格高频开关砖（阅读模式 / 网页暗黑 / 桌面视图 / 隐私模式）；
 * - 中排：高频页面操作（AI 解读 / AI 翻译 / 收藏 / 固定到起始页 / 页内查找 / 分享 / 外部打开）；
 * - 底排：导出与工具箱入口（下载管理 / 离线 MHTML / PNG / PDF / 开发者工具 / 书签历史 / 设置）。
 */
@Composable
fun BrowserMoreSheet(
    visible: Boolean,
    state: BrowserState,
    isTabHost: Boolean = false,
    onDismiss: () -> Unit,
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

    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = { if (!it) onDismiss() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                QuickToggleTile(
                    icon = Icons.Outlined.LineBook,
                    label = stringResource(R.string.browser_reader_mode),
                    active = state.isReaderModeActive,
                    enabled = hasPage,
                    onClick = {
                        onDismiss()
                        onToggleReader()
                    },
                    modifier = Modifier.weight(1f),
                )
                QuickToggleTile(
                    icon = Icons.Outlined.LineDarkMode,
                    label = stringResource(R.string.browser_force_dark_web_short),
                    active = state.settings.forceDarkWebContent,
                    onClick = {
                        onDismiss()
                        onToggleDarkWeb()
                    },
                    modifier = Modifier.weight(1f),
                )
                QuickToggleTile(
                    icon = Icons.Outlined.LineDevices,
                    label = stringResource(R.string.browser_desktop_site),
                    active = state.isDesktopSiteOverride,
                    onClick = {
                        onDismiss()
                        onToggleDesktop()
                    },
                    modifier = Modifier.weight(1f),
                )
                QuickToggleTile(
                    icon = Icons.Outlined.LineShield,
                    label = stringResource(R.string.browser_privacy_mode),
                    active = state.settings.enablePrivacyMode,
                    onClick = {
                        onDismiss()
                        onTogglePrivacy()
                    },
                    modifier = Modifier.weight(1f),
                )
            }

            if (hasPage) {
                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = ThemeCorners(18.dp),
                    style = GlassStyle.Regular,
                    color = scheme.surfaceContainer,
                    borderWidth = 0.dp,
                ) {
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        if (isTabHost) {
                            if (state.canGoForward) {
                                SheetActionRow(
                                    icon = Icons.Outlined.LineArrowForwardIos,
                                    label = stringResource(R.string.browser_forward),
                                    onClick = {
                                        onDismiss()
                                        onGoForward()
                                    },
                                )
                            }
                            SheetActionRow(
                                icon = Icons.Outlined.LineLocHome,
                                label = stringResource(R.string.browser_home),
                                onClick = {
                                    onDismiss()
                                    onGoHome()
                                },
                            )
                        }
                        if (state.isBookmarkViewer && state.viewingBookmark?.hasSnapshot == true) {
                            SheetActionRow(
                                icon = Icons.Outlined.LineTravelExplore,
                                label = stringResource(
                                    if (state.isShowingSnapshot) R.string.browser_show_original
                                    else R.string.browser_show_snapshot
                                ),
                                onClick = {
                                    onDismiss()
                                    onToggleSnapshot()
                                },
                            )
                        }
                        SheetActionRow(
                            icon = Icons.Outlined.LineAiChat,
                            label = stringResource(R.string.browser_ask_ai_page),
                            onClick = {
                                onDismiss()
                                onAskAiPage()
                            },
                        )
                        SheetActionRow(
                            icon = Icons.Outlined.LineTravelExplore,
                            label = stringResource(R.string.browser_translate_page_ai),
                            onClick = {
                                onDismiss()
                                onTranslatePage()
                            },
                        )
                        SheetActionRow(
                            icon = if (state.isCurrentPageBookmarked) Icons.Outlined.LineBookmark else Icons.Outlined.LineBookmarkBorder,
                            label = stringResource(
                                if (state.isCurrentPageBookmarked) R.string.browser_remove_bookmark
                                else R.string.browser_add_bookmark
                            ),
                            onClick = {
                                onDismiss()
                                onBookmarkToggle()
                            },
                        )
                        SheetActionRow(
                            icon = Icons.Outlined.LineAddToHome,
                            label = stringResource(R.string.browser_pin_to_home),
                            onClick = {
                                onDismiss()
                                onPinToHome()
                            },
                        )
                        SheetActionRow(
                            icon = Icons.Outlined.LineSearch,
                            label = stringResource(R.string.browser_find_in_page),
                            onClick = {
                                onDismiss()
                                onFindInPage()
                            },
                        )
                        SheetActionRow(
                            icon = Icons.Outlined.LineShare,
                            label = stringResource(R.string.browser_share_page),
                            onClick = {
                                onDismiss()
                                onSharePage()
                            },
                        )
                        SheetActionRow(
                            icon = Icons.Outlined.LineOpenInBrowser,
                            label = stringResource(R.string.browser_open_external),
                            onClick = {
                                onDismiss()
                                onOpenExternal()
                            },
                        )
                    }
                }
            }

            val compactBtnPadding = PaddingValues(horizontal = 11.dp, vertical = 8.dp)
            FlexBox(
                modifier = Modifier.fillMaxWidth(),
                config = {
                    wrap(FlexWrap.Wrap)
                    justifyContent(FlexJustifyContent.End)
                    columnGap(6.dp)
                    rowGap(8.dp)
                },
            ) {
                if (hasPage) {
                    GlassTonalButton(
                        onClick = {
                            onDismiss()
                            onSaveArchive()
                        },
                        contentPadding = compactBtnPadding,
                    ) {
                        Icon(Icons.Outlined.LineArchive, null, Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.browser_save_offline),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    GlassTonalButton(
                        onClick = {
                            onDismiss()
                            onExportPng()
                        },
                        contentPadding = compactBtnPadding,
                    ) {
                        Icon(Icons.Outlined.LineImage, null, Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.browser_export_png),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    GlassTonalButton(
                        onClick = {
                            onDismiss()
                            onExportPdf()
                        },
                        contentPadding = compactBtnPadding,
                    ) {
                        Icon(Icons.Outlined.LinePdf, null, Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.browser_export_pdf),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    if (state.settings.developerToolsEnabled) {
                        GlassTonalButton(
                            onClick = {
                                onDismiss()
                                onOpenDevTools()
                            },
                            contentPadding = compactBtnPadding,
                        ) {
                            Icon(Icons.Outlined.LineBugReport, null, Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.browser_devtools),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
                GlassTonalButton(
                    onClick = {
                        onDismiss()
                        onOpenDownloads()
                    },
                    contentPadding = compactBtnPadding,
                ) {
                    Icon(Icons.Outlined.LineDownload, null, Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.browser_downloads),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                GlassTonalButton(
                    onClick = {
                        onDismiss()
                        onBookmarks()
                    },
                    contentPadding = compactBtnPadding,
                ) {
                    Icon(Icons.Outlined.LineBookmark, null, Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.browser_bookmarks_history),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                GlassTonalButton(
                    onClick = {
                        onDismiss()
                        onSettings()
                    },
                    contentPadding = compactBtnPadding,
                ) {
                    Icon(Icons.Outlined.LineSettings, null, Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.browser_settings),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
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
                .padding(horizontal = 6.dp, vertical = 12.dp),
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
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = scheme.onPrimaryContainer,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = scheme.onSurface,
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
