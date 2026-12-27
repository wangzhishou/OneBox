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

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.view.View
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.shifenmiao.base.utils.ActionUtils
import com.shifenmiao.common.ui.LoadingOverlay
import com.shifenmiao.model.HomeTabKey
import com.shifenmiao.theme.AppTheme
import com.shifenmiao.theme.AppWidthMode
import com.shifenmiao.webview.common.WebViewPool
import com.shifenmiao.webview.common.WebViewSettings
import com.t8rin.imagetoolbox.core.domain.model.MimeType
import com.t8rin.imagetoolbox.core.domain.saving.model.SaveResult
import com.wanbaohe.core.ui.atelier.LocalLandscapeAssistantSend
import com.wanbaohe.core.ui.utils.content_pickers.rememberFileCreator
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.SaveSuccessNotifier
import com.wanbaohe.core.ui.utils.navigation.LocalOnNavigate
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.webview.browser.ExternalAppInterceptor
import com.wanbaohe.webview.browser.audio.BrowserSoundCue
import com.wanbaohe.webview.browser.stage.BrowserOpticalStageSurface
import com.wanbaohe.webview.browser.stage.BrowserStageProtocol
import com.wanbaohe.webview.browser.ui.BrowserReaderOverlay
import com.wanbaohe.webview.browser.ui.ExternalAppPromptBar
import com.wanbaohe.webview.browser.ui.FindInPageFloatingBar

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserScreen(
    component: BrowserComponent,
    onGoBack: () -> Unit,
) {
    val state by component.state.collectAsState()
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scheme = MaterialTheme.colorScheme
    val backgroundColor = scheme.surface.toArgb()
    val isDarkTheme = scheme.surface.luminance() < 0.5f

    val widthMode = AppTheme.uiProfile.widthMode
    val isWideLayout = widthMode == AppWidthMode.Medium || widthMode == AppWidthMode.Expanded
    val isTabHost = component.hostMode == BrowserHostMode.TAB
    val onSendToAssistant = LocalLandscapeAssistantSend.current
    val onNavigate = LocalOnNavigate.current

    val addressState = rememberTextFieldState(initialText = state.currentUrl)
    val addressFocusRequester = remember { FocusRequester() }
    var isSearchFocused by remember { mutableStateOf(false) }
    var showMoreSheet by remember { mutableStateOf(false) }
    var bookmarksInitialSegment by remember { mutableIntStateOf(0) }
    var isSaving by remember { mutableStateOf(false) }
    var barsCollapsed by remember { mutableStateOf(false) }
    val askAiPromptPrefix = stringResource(com.shifenmiao.webview.R.string.browser_ask_ai_prompt_prefix)

    LaunchedEffect(isDarkTheme) {
        component.syncThemeDark(isDarkTheme)
    }

    // 非网页浏览态时恢复工具栏展开
    LaunchedEffect(state.isHomePage, state.selectedPage, state.settings.autoHideBarsOnScroll) {
        if (state.isHomePage || state.selectedPage != BrowserState.BrowserPage.Home || !state.settings.autoHideBarsOnScroll) {
            barsCollapsed = false
        }
    }

    val savePngLauncher = rememberFileCreator(
        mimeType = MimeType.StaticPng,
        onSuccess = { uri ->
            isSaving = true
            component.savePngFile(fileUri = uri) { result ->
                isSaving = false
                when (result) {
                    is SaveResult.Success -> {
                        component.playSound(BrowserSoundCue.SHUTTER)
                        SaveSuccessNotifier.notify(result)
                    }
                    is SaveResult.Error -> AppToastHost.showFailureToast(result.throwable)
                    SaveResult.Skipped -> {}
                }
            }
        },
    )

    // 从收藏进来的本地 HTML 文件：交给同一套 WebView 渲染
    LaunchedEffect(component) {
        component.initialLocalUri?.let { uri ->
            component.loadLocalFile(uri, uri.lastPathSegment)
        }
    }

    LaunchedEffect(state.currentUrl, isSearchFocused) {
        if (!isSearchFocused && addressState.text.toString() != state.currentUrl) {
            addressState.setTextAndPlaceCursorAtEnd(state.currentUrl)
        }
    }

    val dismissSearch: () -> Unit = {
        isSearchFocused = false
        keyboardController?.hide()
        focusManager.clearFocus()
    }

    val submitAddress: () -> Unit = {
        val text = addressState.text.toString().trim()
        if (text.isNotBlank()) {
            component.playSound(BrowserSoundCue.TAP)
            component.loadUrl(text)
            dismissSearch()
        }
    }

    /** 收藏查看器里顶栏返回 = 回到收藏列表；Tab 宿主到头退回起始页；独立推入退回上页。 */
    val onTopBarBack: () -> Unit = {
        when {
            state.isReaderModeActive -> component.toggleReaderMode()
            state.findInPage.isActive -> component.toggleFindInPage()
            state.selectedPage != BrowserState.BrowserPage.Home -> {
                component.selectPage(BrowserState.BrowserPage.Home)
            }
            state.isBookmarkViewer -> onGoBack()
            state.canGoBack -> component.goBack()
            isTabHost && !state.isHomePage -> component.goHome()
            else -> onGoBack()
        }
    }

    // 仅在存在已打开网页标签且切入 3D 标签画廊时激活 OpenGL ES 3.0 舞台；
    // 起始页/空标签/书签/设置/网格标签保持 100% 透明，0% 常驻 GL GPU 占用。
    val isStageActive = state.selectedPage == BrowserState.BrowserPage.Tabs &&
        state.openedTabCount > 0 &&
        state.settings.tabViewMode == TabViewMode.DECK_3D &&
        !state.isReaderModeActive
    val stageMode = if (isStageActive) 1f else 0f

    Box(
        modifier = Modifier
            .fillMaxSize()
            // Pad 外接键盘快捷键（Ctrl/Cmd + T/W/L/R/F, Alt + ←/→, Esc）
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val mod = event.isCtrlPressed || event.isMetaPressed
                when {
                    mod && event.key == Key.T -> {
                        component.addTab()
                        true
                    }
                    mod && event.key == Key.W -> {
                        state.activeTabId?.let { component.closeTab(it) }
                        true
                    }
                    mod && event.key == Key.L -> {
                        isSearchFocused = true
                        try {
                            addressFocusRequester.requestFocus()
                        } catch (_: Throwable) {
                        }
                        true
                    }
                    mod && event.key == Key.R -> {
                        if (!state.isHomePage) component.reload()
                        true
                    }
                    mod && event.key == Key.F -> {
                        if (!state.isHomePage) component.toggleFindInPage()
                        true
                    }
                    event.isAltPressed && event.key == Key.DirectionLeft -> {
                        if (state.canGoBack) component.goBack()
                        true
                    }
                    event.isAltPressed && event.key == Key.DirectionRight -> {
                        if (state.canGoForward) component.goForward()
                        true
                    }
                    event.key == Key.Escape -> {
                        when {
                            isSearchFocused -> {
                                dismissSearch()
                                true
                            }
                            state.findInPage.isActive -> {
                                component.toggleFindInPage()
                                true
                            }
                            state.isReaderModeActive -> {
                                component.toggleReaderMode()
                                true
                            }
                            else -> false
                        }
                    }
                    else -> false
                }
            },
    ) {
        // 底层 OpenGL ES 3.0 光学舞台：仅在 3D 标签画廊激活时实例化原生引擎，其余态不拉起 GL
        BrowserOpticalStageSurface(
            controller = if (isStageActive) component.stageController else component.getInitializedStageController(),
            isActive = isStageActive,
            mode = stageMode,
            privacyMode = state.settings.enablePrivacyMode,
            modifier = Modifier.fillMaxSize(),
        )

        Column(modifier = Modifier.fillMaxSize()) {
            if (isWideLayout) {
                BrowserPadTopChrome(
                    addressState = addressState,
                    focusRequester = addressFocusRequester,
                    state = state,
                    isSearchFocused = isSearchFocused,
                    isTabHost = isTabHost,
                    onSearchFocusChange = { focused ->
                        isSearchFocused = focused
                    },
                    onSubmit = submitAddress,
                    onExitBrowser = onGoBack,
                    onToggleSidebar = component::togglePadSidebar,
                    onGoBack = component::goBack,
                    onGoForward = component::goForward,
                    onReload = component::reload,
                    onStop = component::stopLoading,
                    onSelectTab = { tabId ->
                        component.switchTab(tabId)
                        component.selectPage(BrowserState.BrowserPage.Home)
                    },
                    onCloseTab = component::closeTab,
                    onAddTab = { component.addTab() },
                    onOpenTabGallery = {
                        component.selectPage(
                            if (state.selectedPage == BrowserState.BrowserPage.Tabs) {
                                BrowserState.BrowserPage.Home
                            } else {
                                BrowserState.BrowserPage.Tabs
                            }
                        )
                    },
                    onToggleReader = component::toggleReaderMode,
                    onToggleBookmark = component::toggleBookmark,
                    onToggleSnapshot = component::toggleSnapshotView,
                    onOpenMore = { showMoreSheet = true },
                    onAskAi = onSendToAssistant?.let { send ->
                        {
                            component.extractPageContextForAi(askAiPromptPrefix) { prompt ->
                                prompt?.let(send)
                            }
                        }
                    },
                )
            } else {
                BrowserTopBar(
                    addressState = addressState,
                    focusRequester = addressFocusRequester,
                    state = state,
                    isSearchFocused = isSearchFocused,
                    isCollapsed = barsCollapsed,
                    isTabHost = isTabHost,
                    onSearchFocusChange = { focused ->
                        isSearchFocused = focused
                    },
                    onCancelSearch = dismissSearch,
                    onSubmit = submitAddress,
                    onGoBack = onTopBarBack,
                    onHome = component::goHome,
                    onReload = component::reload,
                    onStop = component::stopLoading,
                    onToggleReader = component::toggleReaderMode,
                    onToggleSnapshot = component::toggleSnapshotView,
                    onOpenTabs = {
                        component.selectPage(
                            if (state.selectedPage == BrowserState.BrowserPage.Tabs) {
                                BrowserState.BrowserPage.Home
                            } else {
                                BrowserState.BrowserPage.Tabs
                            }
                        )
                    },
                    onOpenBookmarks = {
                        bookmarksInitialSegment = 0
                        component.selectPage(BrowserState.BrowserPage.Bookmarks)
                    },
                    onOpenMore = { showMoreSheet = true },
                    onSwipeAdjacentTab = { delta ->
                        component.switchAdjacentTab(delta)
                    },
                )
            }

            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                // Pad 横屏可折叠左侧玻璃侧栏（书签 & 历史左查右看，不打断浏览）
                if (isWideLayout) {
                    AnimatedVisibility(
                        visible = state.isPadSidebarOpen && state.selectedPage == BrowserState.BrowserPage.Home,
                        enter = fadeIn() + expandHorizontally(),
                        exit = fadeOut() + shrinkHorizontally(),
                    ) {
                        GlassSurface(
                            modifier = Modifier
                                .width(296.dp)
                                .fillMaxHeight(),
                            shape = ThemeCorners(0.dp),
                            style = GlassStyle.Regular,
                            color = scheme.surfaceContainer,
                            borderWidth = 0.dp,
                        ) {
                            BrowserBookmarksPage(
                                component = component,
                                isWideLayout = true,
                                compactSidebar = true,
                                initialSegment = bookmarksInitialSegment,
                                onNavigateFinished = { },
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    // WebView 常驻：不放进 Crossfade 分支里，切去标签页/书签/设置/搜索聚焦时保持渲染状态与历史不丢
                    BrowserWebViewContent(
                        state = state,
                        component = component,
                        backgroundColor = backgroundColor,
                        isWideLayout = isWideLayout,
                        isTabHost = isTabHost,
                        isSearchFocused = isSearchFocused,
                        onAddressUpdate = { url ->
                            if (!isSearchFocused && addressState.text.toString() != url) {
                                addressState.setTextAndPlaceCursorAtEnd(url)
                            }
                        },
                        onScrollDirectionChanged = { scrollingDown ->
                            if (!isWideLayout && state.settings.autoHideBarsOnScroll && !state.isHomePage) {
                                barsCollapsed = scrollingDown
                            }
                        },
                        onSearchActivate = {
                            isSearchFocused = true
                            try {
                                addressFocusRequester.requestFocus()
                            } catch (_: Throwable) {
                            }
                        },
                        onOpenBookmarks = { segment ->
                            bookmarksInitialSegment = segment
                            if (isWideLayout) {
                                component.setPadSidebarOpen(true)
                            } else {
                                component.selectPage(BrowserState.BrowserPage.Bookmarks)
                            }
                        },
                        onOpenHomeSites = {
                            onNavigate(Screen.NewApp(initialTab = HomeTabKey.WEB))
                        },
                    )

                    if (isSearchFocused) {
                        SearchSuggestionPanel(
                            query = addressState.text.toString(),
                            currentSearchEngine = state.settings.currentSearchEngine,
                            history = state.history,
                            bookmarks = state.bookmarks,
                            catalogSites = state.catalogSites,
                            onSearchEngineSelect = { engine ->
                                component.playSound(BrowserSoundCue.TAP)
                                component.updateSettings(state.settings.copy(searchEngineName = engine.name))
                            },
                            onItemClick = { url ->
                                component.playSound(BrowserSoundCue.TAP)
                                component.loadUrl(url)
                                dismissSearch()
                            },
                            onCatalogSiteClick = { entry ->
                                component.playSound(BrowserSoundCue.TAP)
                                component.openCatalogSite(entry)
                                dismissSearch()
                            },
                            onDismiss = dismissSearch,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Crossfade(
                            targetState = state.selectedPage,
                            label = "browser_page_crossfade",
                        ) { page ->
                            if (page != BrowserState.BrowserPage.Home) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        // 吞掉穿透点击，但不铺死板实底，让 OpenGL 光学舞台透出！
                                        .pointerInput(Unit) { detectTapGestures { } },
                                ) {
                                    when (page) {
                                        BrowserState.BrowserPage.Tabs -> BrowserTabsPage(
                                            component = component,
                                            isWideLayout = isWideLayout,
                                            isTabHost = isTabHost,
                                            onStartNewTabSearch = {
                                                component.addTab()
                                                isSearchFocused = true
                                                try {
                                                    addressFocusRequester.requestFocus()
                                                } catch (_: Throwable) {
                                                }
                                            },
                                        )
                                        BrowserState.BrowserPage.Bookmarks -> BrowserBookmarksPage(
                                            component = component,
                                            isWideLayout = isWideLayout,
                                            initialSegment = bookmarksInitialSegment,
                                            isTabHost = isTabHost,
                                        )
                                        BrowserState.BrowserPage.Settings -> BrowserSettingsPage(
                                            component = component,
                                            isWideLayout = isWideLayout,
                                            isTabHost = isTabHost,
                                        )
                                        BrowserState.BrowserPage.Home -> Unit
                                    }
                                }
                            }
                        }
                    }

                    // 外部 App DeepLink 拦截轻提示层（百度/知乎等自动唤端不弹报错页，交由用户确认）
                    val hasStandaloneDock = !isTabHost && !isWideLayout && !isSearchFocused &&
                        !state.findInPage.isActive && !state.isReaderModeActive && !barsCollapsed
                    ExternalAppPromptBar(
                        request = if (!isSearchFocused && !state.isHomePage && state.selectedPage == BrowserState.BrowserPage.Home && !state.findInPage.isActive) {
                            state.pendingExternalAppRequest
                        } else {
                            null
                        },
                        onConfirm = { component.confirmOpenExternalApp(context) },
                        onDismiss = { component.dismissExternalAppPrompt(rememberForPage = true) },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .then(if (!isTabHost && !isWideLayout) Modifier.navigationBarsPadding() else Modifier)
                            .padding(bottom = if (hasStandaloneDock) 72.dp else 8.dp),
                    )

                    // 页内查找悬浮胶囊
                    FindInPageFloatingBar(
                        state = state.findInPage,
                        onQueryChange = component::updateFindQuery,
                        onPrev = { component.findNextMatch(forward = false) },
                        onNext = { component.findNextMatch(forward = true) },
                        onClose = component::toggleFindInPage,
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )

                    // 手机独立推入态底部悬浮光学胶囊坞（Tab 模式零双重底栏，Pad 横屏彻底取消底栏）
                    if (!isTabHost && !isWideLayout && !isSearchFocused && !state.findInPage.isActive && !state.isReaderModeActive) {
                        BrowserBottomBar(
                            canGoBack = state.canGoBack,
                            canGoForward = state.canGoForward,
                            tabCount = state.openedTabCount,
                            selectedPage = state.selectedPage,
                            isBookmarkViewer = state.isBookmarkViewer,
                            isCollapsed = barsCollapsed,
                            onGoBack = component::goBack,
                            onGoForward = component::goForward,
                            onHome = {
                                if (state.selectedPage != BrowserState.BrowserPage.Home) {
                                    component.selectPage(BrowserState.BrowserPage.Home)
                                } else {
                                    component.goHome()
                                }
                            },
                            onEditBookmark = {
                                if (component.onEditBookmark != null) {
                                    component.requestEditBookmark()
                                } else {
                                    onGoBack()
                                }
                            },
                            onTabs = {
                                component.selectPage(
                                    if (state.selectedPage == BrowserState.BrowserPage.Tabs) {
                                        BrowserState.BrowserPage.Home
                                    } else {
                                        BrowserState.BrowserPage.Tabs
                                    }
                                )
                            },
                            onSwipeAdjacentTab = { delta ->
                                component.switchAdjacentTab(delta)
                            },
                            onMoreClick = { showMoreSheet = true },
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                    }
                }
            }
        }

        // 原生 Compose 纯净阅读模式浮层
        val readerArticle = state.readerArticle
        if (state.isReaderModeActive && readerArticle != null) {
            BrowserReaderOverlay(
                article = readerArticle,
                readerTheme = state.settings.readerTheme,
                fontScale = state.settings.readerFontScale,
                onThemeChange = component::updateReaderTheme,
                onFontScaleChange = component::updateReaderFontScale,
                onClose = component::toggleReaderMode,
            )
        }

        // 三层控制底栏面板
        BrowserMoreSheet(
            visible = showMoreSheet,
            state = state,
            isTabHost = isTabHost,
            onDismiss = { showMoreSheet = false },
            onGoForward = component::goForward,
            onGoHome = component::goHome,
            onToggleReader = component::toggleReaderMode,
            onToggleDarkWeb = component::toggleForceDarkWeb,
            onToggleDesktop = component::toggleDesktopSite,
            onTogglePrivacy = component::togglePrivacyMode,
            onBookmarkToggle = component::toggleBookmark,
            onFindInPage = component::toggleFindInPage,
            onExportPng = { savePngLauncher.make(component.getExportFileName() + ".png") },
            onExportPdf = {
                component.playSound(BrowserSoundCue.SHUTTER)
                component.exportPdf(context)
            },
            onToggleSnapshot = component::toggleSnapshotView,
            onOpenExternal = {
                state.currentUrl
                    .takeIf { it.isNotBlank() && it != "about:blank" }
                    ?.let { ActionUtils.openWebBrowser(context, it) }
            },
            onSharePage = {
                component.playSound(BrowserSoundCue.SHUTTER)
                component.sharePage()
            },
            onBookmarks = {
                bookmarksInitialSegment = 0
                if (isWideLayout) {
                    component.setPadSidebarOpen(true)
                    component.selectPage(BrowserState.BrowserPage.Home)
                } else {
                    component.selectPage(BrowserState.BrowserPage.Bookmarks)
                }
            },
            onSettings = { component.selectPage(BrowserState.BrowserPage.Settings) },
        )

        LoadingOverlay(
            visible = isSaving || state.isReaderLoading,
            onCancelLoading = { isSaving = false },
            canCancel = isSaving,
        )
    }

    // 一级 Tab 宿主处于起始页空态时放行给 MainBackHandler，避免吞掉返回退出/栈底行为
    val hasInternalBackConsumer = showMoreSheet ||
        isSearchFocused ||
        state.findInPage.isActive ||
        state.isReaderModeActive ||
        state.selectedPage != BrowserState.BrowserPage.Home ||
        state.canGoBack ||
        (isTabHost && !state.isHomePage) ||
        !isTabHost

    BackHandler(enabled = hasInternalBackConsumer) {
        when {
            showMoreSheet -> showMoreSheet = false
            isSearchFocused -> dismissSearch()
            state.findInPage.isActive -> component.toggleFindInPage()
            state.isReaderModeActive -> component.toggleReaderMode()
            state.selectedPage != BrowserState.BrowserPage.Home -> {
                component.selectPage(BrowserState.BrowserPage.Home)
            }
            state.isBookmarkViewer -> onGoBack()
            state.canGoBack -> component.goBack()
            isTabHost && !state.isHomePage -> component.goHome()
            else -> onGoBack()
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun BrowserWebViewContent(
    state: BrowserState,
    component: BrowserComponent,
    backgroundColor: Int,
    isWideLayout: Boolean,
    isTabHost: Boolean = false,
    isSearchFocused: Boolean = false,
    onAddressUpdate: (String) -> Unit,
    onScrollDirectionChanged: (scrollingDown: Boolean) -> Unit,
    onSearchActivate: () -> Unit,
    onOpenBookmarks: (initialSegment: Int) -> Unit,
    onOpenHomeSites: () -> Unit,
) {
    // 聚焦搜索时临时隐藏原生 WebView（实例保留不重载），防止 AndroidView 内容穿透半透明搜索建议面板
    val isWebLayerVisible = !isSearchFocused &&
        !state.isHomePage &&
        state.selectedPage == BrowserState.BrowserPage.Home
    // 等内核 startUpWebView 完成后再挂载 WebView，避免与后台内核启动任务抢主线程/锁导致首帧绘制延迟；
    // 引擎已就绪（App 打开后空闲预热完成）时 StateFlow 初值即为 true，零额外等待。
    val isEngineReady by WebViewPool.engineReadyFlow.collectAsState()
    val addressUpdateState = rememberUpdatedState(onAddressUpdate)
    val scrollDirectionState = rememberUpdatedState(onScrollDirectionChanged)
    val webViewClient = remember(component) {
        BrowserWebViewClient(component) { url -> addressUpdateState.value(url) }
    }
    val webChromeClient = remember(component) {
        object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                component.onProgressChanged(newProgress)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().clipToBounds()) {
        // 仅当正在浏览网页（而非起始页/子页）时铺防白屏底，起始页和标签页完全透出背景
        if (isWebLayerVisible) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(backgroundColor)),
            )
        }

        // WebView 起始页也预挂载（借池预热实例并保持 attached），起始页期间 INVISIBLE 透出起始页 UI，
        // 点站即可立即 loadUrl，不再临时构造实例；独立推入态也不干等固定延迟。
        if (isEngineReady) {
            val holderToken = remember(component) { Any() }
            AndroidView(
                factory = { ctx ->
                    component.obtainOwnedWebView(ctx, holderToken).also { view ->
                        view.visibility = View.INVISIBLE
                        WebViewSettings.applyCommonSettings(view, view.context)
                        view.webViewClient = webViewClient
                        view.webChromeClient = webChromeClient
                        view.setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
                            val dy = scrollY - oldScrollY
                            if (dy > 24 && scrollY > 120) {
                                scrollDirectionState.value(true)
                            } else if (dy < -18 || scrollY <= 24) {
                                scrollDirectionState.value(false)
                            }
                        }
                        val consumedPending = component.attachWebView(view)
                        val currentUrl = component.state.value.currentUrl
                        val viewBlank = view.url.isNullOrBlank() || view.url == "about:blank"
                        if (!consumedPending && currentUrl.isNotBlank() && currentUrl != "about:blank" && viewBlank) {
                            view.loadUrl(currentUrl)
                        } else if (!view.url.isNullOrBlank() && view.url != "about:blank" && isWebLayerVisible) {
                            view.visibility = View.VISIBLE
                        }
                    }
                },
                modifier = Modifier.fillMaxSize(),
                update = { view ->
                    view.webViewClient = webViewClient
                    view.webChromeClient = webChromeClient
                    val isBlank = state.currentUrl.isBlank() || state.currentUrl == "about:blank"
                    view.setBackgroundColor(
                        if (isBlank || !isWebLayerVisible) android.graphics.Color.TRANSPARENT else backgroundColor
                    )
                    if (isBlank || !isWebLayerVisible) {
                        view.visibility = View.INVISIBLE
                    } else if (!view.url.isNullOrBlank() && view.url != "about:blank" && !state.isLoading) {
                        view.visibility = View.VISIBLE
                    }
                },
                onRelease = { view ->
                    component.releaseOwnedWebView(view, holderToken)
                },
            )
        }

        if (state.isHomePage && state.selectedPage == BrowserState.BrowserPage.Home && !isSearchFocused) {
            BrowserHomePage(
                state = state,
                isWideLayout = isWideLayout,
                isTabHost = isTabHost,
                onSearchActivate = onSearchActivate,
                onCycleSearchEngine = {
                    val engines = SearchEngine.all
                    val curIdx = engines.indexOfFirst { it.name == state.settings.searchEngineName }.coerceAtLeast(0)
                    val next = engines[(curIdx + 1) % engines.size]
                    component.updateSettings(state.settings.copy(searchEngineName = next.name))
                },
                onSiteClick = { url -> component.loadUrl(url) },
                onCatalogSiteClick = { entry -> component.openCatalogSite(entry) },
                onOpenBookmarks = onOpenBookmarks,
                onOpenHomeSites = onOpenHomeSites,
                onStageTapRipple = { nx, nyBottom ->
                    component.getInitializedStageController()?.let {
                        BrowserStageProtocol.triggerRipple(it, nx, nyBottom, 0.9f)
                    }
                },
                onPlaySound = { cue -> component.playSound(cue) },
            )
        }
    }
}

private class BrowserWebViewClient(
    private val component: BrowserComponent,
    private val onAddressUpdate: (String) -> Unit,
) : WebViewClient() {

    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
        super.onPageStarted(view, url, favicon)
        component.onPageStarted(url)
        url?.let { onAddressUpdate(it) }
    }

    override fun onPageCommitVisible(view: WebView?, url: String?) {
        super.onPageCommitVisible(view, url)
        reveal(view, url)
        component.onPageCommitVisible(url)
    }

    override fun onPageFinished(view: WebView?, url: String?) {
        super.onPageFinished(view, url)
        reveal(view, url)
        component.onPageFinished(url, view?.title)
        if (view != null) {
            component.onNavigationStateChanged(view.canGoBack(), view.canGoForward())
        }
        onAddressUpdate(url ?: "")
    }

    override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
        super.onReceivedError(view, request, error)
        if (request?.isForMainFrame == true) {
            reveal(view, request.url?.toString())
        }
    }

    private fun reveal(view: WebView?, url: String?) {
        if (url.isNullOrBlank() || url == "about:blank") return
        view?.visibility = View.VISIBLE
    }

    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
        return request?.url?.let { handleExternalUri(view, it) } ?: false
    }

    @Suppress("OVERRIDE_DEPRECATION")
    override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
        return url?.let { handleExternalUri(view, Uri.parse(it)) } ?: false
    }

    private fun handleExternalUri(view: WebView?, uri: Uri): Boolean {
        if (ExternalAppInterceptor.isWebHandledScheme(uri)) return false
        val context = view?.context ?: return true
        ExternalAppInterceptor.inspect(context, uri)?.let { request ->
            component.onExternalAppLinkIntercepted(request)
        }
        // 非标准 Web 协议一律拦截，杜绝 WebView 加载出现 ERR_UNKNOWN_URL_SCHEME 报错页
        return true
    }

    override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
        AppToastHost.showToast("页面渲染进程已终止，请返回后重新打开")
        return true
    }
}
