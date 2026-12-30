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
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.os.ConfigurationCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.shifenmiao.base.utils.ActionUtils
import com.shifenmiao.common.ui.LoadingOverlay
import com.shifenmiao.model.HomeTabKey
import com.shifenmiao.theme.AppTheme
import com.shifenmiao.theme.AppWidthMode
import com.shifenmiao.webview.R
import com.shifenmiao.webview.common.WebViewPool
import com.shifenmiao.webview.common.WebViewSettings
import com.t8rin.imagetoolbox.core.domain.model.MimeType
import com.t8rin.imagetoolbox.core.domain.saving.model.SaveResult
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRestartAlt
import com.wanbaohe.core.ui.atelier.LocalLandscapeAssistantSend
import com.wanbaohe.core.ui.utils.content_pickers.rememberFileCreator
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.utils.helper.SaveSuccessNotifier
import com.wanbaohe.core.ui.utils.navigation.LocalOnNavigate
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.webview.browser.audio.BrowserSoundCue
import com.wanbaohe.webview.browser.engine.BlobDownloadJsBridge
import com.wanbaohe.webview.browser.engine.BrowserWebChromeClientImpl
import com.wanbaohe.webview.browser.engine.BrowserWebViewClientImpl
import com.wanbaohe.webview.browser.engine.inspectHitTestTarget
import com.wanbaohe.webview.browser.stage.BrowserOpticalStageSurface
import com.wanbaohe.webview.browser.stage.BrowserStageProtocol
import com.wanbaohe.webview.browser.ui.BrowserBackForwardSheet
import com.wanbaohe.webview.browser.ui.BrowserContextMenuSheet
import com.wanbaohe.webview.browser.ui.BrowserDevToolsSheet
import com.wanbaohe.webview.browser.ui.BrowserDownloadsSheet
import com.wanbaohe.webview.browser.ui.BrowserErrorOverlay
import com.wanbaohe.webview.browser.ui.BrowserHttpAuthDialog
import com.wanbaohe.webview.browser.ui.BrowserJsDialog
import com.wanbaohe.webview.browser.ui.BrowserPageInfoSheet
import com.wanbaohe.webview.browser.ui.BrowserReaderOverlay
import com.wanbaohe.webview.browser.ui.BrowserSitePermissionDialog
import com.wanbaohe.webview.browser.ui.BrowserSslErrorDialog
import com.wanbaohe.webview.browser.ui.ExternalAppPromptBar
import com.wanbaohe.webview.browser.ui.FindInPageFloatingBar
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserScreen(
    component: BrowserComponent,
    onGoBack: () -> Unit,
) {
    val state by component.state.collectAsState()
    val webViewEpoch by component.webViewEpoch.collectAsState()
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scheme = MaterialTheme.colorScheme
    val backgroundColor = scheme.surface.toArgb()
    val isDarkTheme = scheme.surface.luminance() < 0.5f

    val configuration = LocalConfiguration.current
    val locale = ConfigurationCompat.getLocales(configuration)[0] ?: Locale.getDefault()
    val widthMode = AppTheme.uiProfile.widthMode
    val isWideLayout = widthMode == AppWidthMode.Medium || widthMode == AppWidthMode.Expanded
    val isTabHost = component.hostMode == BrowserHostMode.TAB
    val isBottomAddressBar = !isWideLayout &&
        state.settings.addressBarPosition == AddressBarPosition.BOTTOM &&
        !state.isHomePage &&
        state.selectedPage == BrowserState.BrowserPage.Home
    val onSendToAssistant = LocalLandscapeAssistantSend.current
    val onNavigate = LocalOnNavigate.current

    val addressState = rememberTextFieldState(initialText = state.currentUrl)
    val addressFocusRequester = remember { FocusRequester() }
    val uiScope = rememberCoroutineScope()
    var isSearchFocused by remember { mutableStateOf(false) }
    var showMoreSheet by remember { mutableStateOf(false) }
    var showPageInfoSheet by remember { mutableStateOf(false) }
    var showDownloadsSheet by remember { mutableStateOf(false) }
    var showDevToolsSheet by remember { mutableStateOf(false) }
    var backForwardEntries by remember { mutableStateOf<List<BackForwardEntry>>(emptyList()) }
    var showBackForwardSheet by remember { mutableStateOf(false) }
    var backForwardIsBackward by remember { mutableStateOf(true) }
    var bookmarksInitialSegment by remember { mutableIntStateOf(0) }
    var isSaving by remember { mutableStateOf(false) }
    var barsCollapsed by remember { mutableStateOf(false) }

    // <input type="file"> 回调
    var pendingFileChooserCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    val fileChooserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val callback = pendingFileChooserCallback
        pendingFileChooserCallback = null
        if (callback == null) return@rememberLauncherForActivityResult
        val uris = extractFileChooserUris(result.resultCode, result.data)
        callback.onReceiveValue(uris)
    }

    // H5 视频全屏状态
    var fullscreenView by remember { mutableStateOf<View?>(null) }
    var fullscreenCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    val exitFullscreen: () -> Unit = {
        fullscreenCallback?.onCustomViewHidden()
        fullscreenCallback = null
        fullscreenView = null
        component.setFullscreenVideo(false)
        activity?.let { act ->
            act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            WindowCompat.getInsetsController(act.window, act.window.decorView)
                .show(WindowInsetsCompat.Type.systemBars())
        }
    }

    // OAuth / window.open 弹窗子 WebView
    var popupWebView by remember { mutableStateOf<WebView?>(null) }
    val closePopupWindow: () -> Unit = {
        popupWebView?.let { v ->
            (v.parent as? ViewGroup)?.removeView(v)
            runCatching { v.destroy() }
        }
        popupWebView = null
    }

    val askAiPromptPrefix = stringResource(R.string.browser_ask_ai_prompt_prefix)
    val translateAiPromptPrefix = stringResource(R.string.browser_translate_ai_prompt_prefix)
    val askAiLabel = stringResource(R.string.browser_ask_ai_page)
    val translateAiLabel = stringResource(R.string.browser_translate_page_ai)

    LaunchedEffect(isDarkTheme) {
        component.syncThemeDark(isDarkTheme)
    }
    LaunchedEffect(isWideLayout) {
        component.syncLayoutWide(isWideLayout)
    }

    LaunchedEffect(state.isHomePage, state.selectedPage, state.settings.autoHideBarsOnScroll) {
        if (state.isHomePage || state.selectedPage != BrowserState.BrowserPage.Home || !state.settings.autoHideBarsOnScroll) {
            barsCollapsed = false
        }
        if (state.selectedPage != BrowserState.BrowserPage.Home) {
            showMoreSheet = false
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            pendingFileChooserCallback?.onReceiveValue(null)
            pendingFileChooserCallback = null
            closePopupWindow()
            if (fullscreenView != null) exitFullscreen()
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

    val openAiForPage: (prefix: String, label: String, source: String) -> Unit = { prefix, label, source ->
        if (onSendToAssistant != null) {
            // 横屏常驻助手栏仅将网页上下文填入草稿框，不立即发请求；
            // 登录/核验/积分门控交给助手栏真正点发送时执行，避免重复门控与阻断草稿。
            component.extractPageContextForAi(prefix) { prompt ->
                if (prompt != null) {
                    onSendToAssistant(prompt)
                } else {
                    AppToastHost.showToast(context.getString(R.string.browser_share_unavailable))
                }
            }
        } else {
            component.runWithAiPageGate(
                instructionPrefix = prefix,
                source = source,
            ) { prompt ->
                onNavigate(
                    Screen.AIStreamAnswer(
                        question = prompt,
                        label = label,
                    )
                )
            }
        }
    }

    val openBackForwardHistory: (backward: Boolean) -> Unit = { backward ->
        val entries = component.getBackForwardEntries(backward)
        if (entries.isNotEmpty()) {
            backForwardEntries = entries
            backForwardIsBackward = backward
            showBackForwardSheet = true
        }
    }

    val onTopBarBack: () -> Unit = {
        when {
            fullscreenView != null -> exitFullscreen()
            popupWebView != null -> closePopupWindow()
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

    val isStageActive = state.selectedPage == BrowserState.BrowserPage.Tabs &&
        state.openedTabCount > 0 &&
        state.settings.tabViewMode == TabViewMode.DECK_3D &&
        !state.isReaderModeActive
    val stageMode = if (isStageActive) 1f else 0f

    Box(
        modifier = Modifier
            .fillMaxSize()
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
                            fullscreenView != null -> {
                                exitFullscreen()
                                true
                            }
                            popupWebView != null -> {
                                closePopupWindow()
                                true
                            }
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
                    onSearchFocusChange = { focused -> isSearchFocused = focused },
                    onSubmit = submitAddress,
                    onExitBrowser = onGoBack,
                    onToggleSidebar = component::togglePadSidebar,
                    onGoBack = component::goBack,
                    onLongPressBack = { openBackForwardHistory(true) },
                    onGoForward = component::goForward,
                    onLongPressForward = { openBackForwardHistory(false) },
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
                    onOpenPageInfo = { showPageInfoSheet = true },
                    onOpenQrScanner = { onNavigate(Screen.ScanCode) },
                    onOpenMore = { showMoreSheet = true },
                    onAskAi = { openAiForPage(askAiPromptPrefix, askAiLabel, "browser_ask_ai") },
                )
            } else if (!isBottomAddressBar) {
                // 非浏览网页态（起始页/书签/设置/标签）由 Column 布局自然占位；
                // 浏览网页态放在下方 Box 叠层中，配合 graphicsLayer 位移避免滚动期间 WebView 逐帧 resize 重排
                if (state.isHomePage || state.selectedPage != BrowserState.BrowserPage.Home) {
                    BrowserTopBar(
                        addressState = addressState,
                        focusRequester = addressFocusRequester,
                        state = state,
                        isSearchFocused = isSearchFocused,
                        isCollapsed = false,
                        isTabHost = isTabHost,
                        onSearchFocusChange = { focused -> isSearchFocused = focused },
                        onCancelSearch = dismissSearch,
                        onSubmit = submitAddress,
                        onGoBack = onTopBarBack,
                        onLongPressBack = { openBackForwardHistory(true) },
                        onHome = component::goHome,
                        onReload = component::reload,
                        onStop = component::stopLoading,
                        onToggleReader = component::toggleReaderMode,
                        onToggleSnapshot = component::toggleSnapshotView,
                        onOpenPageInfo = { showPageInfoSheet = true },
                        onOpenQrScanner = { onNavigate(Screen.ScanCode) },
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
                        onSwipeAdjacentTab = { delta -> component.switchAdjacentTab(delta) },
                    )
                }
            }

            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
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
                    // 浏览网页态手机端顶栏/底栏：展开时预留 56dp 避免遮挡首屏抬头，收起后立即归零消除顶部留白占位
                    val phoneWebContentModifier = if (!isWideLayout && !state.isHomePage && state.selectedPage == BrowserState.BrowserPage.Home) {
                        if (isBottomAddressBar || barsCollapsed) {
                            Modifier.fillMaxSize().statusBarsPadding()
                        } else {
                            Modifier.fillMaxSize().statusBarsPadding().padding(top = 56.dp)
                        }
                    } else {
                        Modifier.fillMaxSize()
                    }

                    BrowserWebViewContent(
                        state = state,
                        component = component,
                        webViewEpoch = webViewEpoch,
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
                        onShowFileChooser = { callback, params ->
                            pendingFileChooserCallback?.onReceiveValue(null)
                            pendingFileChooserCallback = callback
                            val intent = runCatching { params?.createIntent() }.getOrNull()
                                ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                                    addCategory(Intent.CATEGORY_OPENABLE)
                                    type = "*/*"
                                }
                            if (params?.mode == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE) {
                                intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                            }
                            runCatching {
                                fileChooserLauncher.launch(intent)
                                true
                            }.getOrElse {
                                pendingFileChooserCallback = null
                                callback.onReceiveValue(null)
                                false
                            }
                        },
                        onEnterFullscreen = { view, callback ->
                            fullscreenView = view
                            fullscreenCallback = callback
                            component.setFullscreenVideo(true)
                            activity?.let { act ->
                                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                val controller = WindowCompat.getInsetsController(act.window, act.window.decorView)
                                controller.systemBarsBehavior =
                                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                                controller.hide(WindowInsetsCompat.Type.systemBars())
                            }
                        },
                        onExitFullscreen = exitFullscreen,
                        onCreatePopupWindow = { resultMsg ->
                            val transport = resultMsg.obj as? WebView.WebViewTransport ?: return@BrowserWebViewContent false
                            val child = WebViewPool.create(context, backgroundColor).apply {
                                WebViewSettings.applyCommonSettings(this, context)
                                webViewClient = WebViewClient()
                                webChromeClient = object : WebChromeClient() {
                                    override fun onCloseWindow(window: WebView?) {
                                        closePopupWindow()
                                    }
                                }
                            }
                            popupWebView = child
                            transport.webView = child
                            resultMsg.sendToTarget()
                            true
                        },
                        onSearchActivate = {
                            isSearchFocused = true
                            try {
                                addressFocusRequester.requestFocus()
                            } catch (_: Throwable) {
                            }
                        },
                        onOpenQrScanner = { onNavigate(Screen.ScanCode) },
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
                        webContainerModifier = phoneWebContentModifier,
                    )

                    // 自定义玻璃网页错误页（替换 Chromium 英文灰屏）
                    val pageError = state.pageError
                    if (pageError != null && !state.isHomePage && !isSearchFocused && state.selectedPage == BrowserState.BrowserPage.Home) {
                        BrowserErrorOverlay(
                            error = pageError,
                            canGoBack = state.canGoBack,
                            onReload = component::reload,
                            onGoBack = component::goBack,
                            modifier = Modifier
                                .fillMaxSize()
                                .background(scheme.surface),
                        )
                    }

                    // 手机端网页浏览态叠层地址栏（顶部或底部，graphicsLayer 位移 0 重排）
                    if (!isWideLayout && !state.isHomePage && state.selectedPage == BrowserState.BrowserPage.Home) {
                        BrowserTopBar(
                            addressState = addressState,
                            focusRequester = addressFocusRequester,
                            state = state,
                            isSearchFocused = isSearchFocused,
                            isCollapsed = barsCollapsed,
                            isTabHost = isTabHost,
                            isBottomPlacement = isBottomAddressBar,
                            onSearchFocusChange = { focused -> isSearchFocused = focused },
                            onCancelSearch = dismissSearch,
                            onSubmit = submitAddress,
                            onGoBack = onTopBarBack,
                            onLongPressBack = { openBackForwardHistory(true) },
                            onHome = component::goHome,
                            onReload = component::reload,
                            onStop = component::stopLoading,
                            onToggleReader = component::toggleReaderMode,
                            onToggleSnapshot = component::toggleSnapshotView,
                            onOpenPageInfo = { showPageInfoSheet = true },
                            onOpenQrScanner = { onNavigate(Screen.ScanCode) },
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
                            onSwipeAdjacentTab = { delta -> component.switchAdjacentTab(delta) },
                            modifier = Modifier.align(
                                if (isBottomAddressBar) Alignment.BottomCenter else Alignment.TopCenter
                            ),
                        )
                    }

                    if (isSearchFocused) {
                        SearchSuggestionPanel(
                            query = addressState.text.toString(),
                            currentSearchEngine = state.settings.currentSearchEngine,
                            allSearchEngines = state.settings.allSearchEngines,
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
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (!isWideLayout && !state.isHomePage && !isBottomAddressBar) {
                                        Modifier.statusBarsPadding().padding(top = 54.dp)
                                    } else Modifier
                                ),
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

                    val hasStandaloneDock = !isTabHost && !isWideLayout && !isBottomAddressBar && !isSearchFocused &&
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
                            .padding(bottom = if (hasStandaloneDock || isBottomAddressBar) 72.dp else 8.dp),
                    )

                    FindInPageFloatingBar(
                        state = state.findInPage,
                        onQueryChange = component::updateFindQuery,
                        onPrev = { component.findNextMatch(forward = false) },
                        onNext = { component.findNextMatch(forward = true) },
                        onClose = component::toggleFindInPage,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = if (isBottomAddressBar) 64.dp else 0.dp),
                    )

                    if (!isTabHost && !isWideLayout && !isBottomAddressBar && !isSearchFocused && !state.findInPage.isActive && !state.isReaderModeActive) {
                        BrowserBottomBar(
                            canGoBack = state.canGoBack,
                            canGoForward = state.canGoForward,
                            tabCount = state.openedTabCount,
                            selectedPage = state.selectedPage,
                            isBookmarkViewer = state.isBookmarkViewer,
                            isCollapsed = barsCollapsed,
                            onGoBack = component::goBack,
                            onLongPressBack = { openBackForwardHistory(true) },
                            onGoForward = component::goForward,
                            onLongPressForward = { openBackForwardHistory(false) },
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
                            onSwipeAdjacentTab = { delta -> component.switchAdjacentTab(delta) },
                            onMoreClick = { showMoreSheet = true },
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                    }
                }
            }
        }

        // OAuth / window.open 弹窗浮层
        popupWebView?.let { childView ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scheme.surface)
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.browser_popup_window_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = scheme.onSurface,
                        )
                        GlassIconButton(
                            onClick = closePopupWindow,
                            modifier = Modifier.size(38.dp),
                        ) {
                            Icon(Icons.Outlined.LineClose, stringResource(R.string.browser_close), Modifier.size(18.dp))
                        }
                    }
                    AndroidView(
                        factory = {
                            (childView.parent as? ViewGroup)?.removeView(childView)
                            childView
                        },
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )
                }
            }
        }

        // H5 视频全屏播放容器
        fullscreenView?.let { fsView ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
            ) {
                AndroidView(
                    factory = {
                        (fsView.parent as? ViewGroup)?.removeView(fsView)
                        fsView
                    },
                    modifier = Modifier.fillMaxSize(),
                )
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
        val defaultDials = remember(locale) {
            BrowserPresetSites.forLocale(locale).mapIndexed { idx, s ->
                CustomSpeedDialItem(id = "preset_$idx", title = s.title, url = s.url, faviconUrl = s.faviconUrl)
            }
        }
        BrowserMoreSheet(
            visible = showMoreSheet,
            state = state,
            isTabHost = isTabHost,
            onDismiss = { showMoreSheet = false },
            onMenuStyleChange = component::setMoreMenuStyle,
            onGoForward = component::goForward,
            onGoHome = component::goHome,
            onToggleReader = component::toggleReaderMode,
            onToggleDarkWeb = component::toggleForceDarkWeb,
            onToggleDesktop = component::toggleDesktopSite,
            onTogglePrivacy = component::togglePrivacyMode,
            onBookmarkToggle = component::toggleBookmark,
            onPinToHome = { component.pinCurrentPageToHome(defaultDials) },
            onFindInPage = component::toggleFindInPage,
            onAskAiPage = { openAiForPage(askAiPromptPrefix, askAiLabel, "browser_ask_ai") },
            onTranslatePage = { openAiForPage(translateAiPromptPrefix, translateAiLabel, "browser_translate_ai") },
            onExportPng = { savePngLauncher.make(component.getExportFileName() + ".png") },
            onExportPdf = {
                component.playSound(BrowserSoundCue.SHUTTER)
                component.exportPdf(context)
            },
            onSaveArchive = component::saveOfflineMhtmlArchive,
            onOpenDownloads = {
                uiScope.launch {
                    delay(80L)
                    showDownloadsSheet = true
                }
            },
            onOpenDevTools = {
                uiScope.launch {
                    delay(80L)
                    showDevToolsSheet = true
                }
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
                uiScope.launch {
                    delay(80L)
                    if (isWideLayout) {
                        component.setPadSidebarOpen(true)
                        component.selectPage(BrowserState.BrowserPage.Home)
                    } else {
                        component.selectPage(BrowserState.BrowserPage.Bookmarks)
                    }
                }
            },
            onSettings = {
                uiScope.launch {
                    delay(80L)
                    component.selectPage(BrowserState.BrowserPage.Settings)
                }
            },
        )

        // 页面信息 & 单站设置面板
        BrowserPageInfoSheet(
            visible = showPageInfoSheet,
            state = state,
            onDismiss = { showPageInfoSheet = false },
            onUpdateOverride = component::updateSiteOverride,
            onClearSiteData = component::clearCurrentSiteData,
            onReload = component::reload,
        )

        // 长按网页上下文菜单（链接 / 图片直通 OneBox 工具箱 / 电话 / 邮箱）
        BrowserContextMenuSheet(
            target = state.hitTestTarget,
            onDismiss = { component.onHitTestTarget(null) },
            onOpenInNewTab = { url -> component.addTab(url = url) },
            onOpenInBackgroundTab = { url -> component.openInBackgroundTab(url = url) },
            onCopyText = { text -> Clipboard.copy(text) },
            onShareText = { text ->
                runCatching {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, text)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, null))
                }
            },
            onBookmarkUrl = { url ->
                component.addBookmark(url = url, title = url.extractDisplayHost().ifBlank { url })
                AppToastHost.showToast(context.getString(R.string.browser_add_bookmark))
            },
            onDownloadImage = { imgUrl ->
                component.enqueueDownload(imgUrl, null, null, "image/*", 0L)
            },
            onEditImageInOneBox = { imgUrl ->
                isSaving = true
                component.fetchWebImageForTool(imgUrl) { uri ->
                    isSaving = false
                    if (uri != null) onNavigate(Screen.SingleEdit(uri = uri))
                    else AppToastHost.showToast(context.getString(R.string.browser_download_failed))
                }
            },
            onOcrImageInOneBox = { imgUrl ->
                isSaving = true
                component.fetchWebImageForTool(imgUrl) { uri ->
                    isSaving = false
                    if (uri != null) {
                        onNavigate(Screen.RecognizeText(Screen.RecognizeText.Type.Extraction(uri = uri)))
                    } else {
                        AppToastHost.showToast(context.getString(R.string.browser_download_failed))
                    }
                }
            },
            onOpenExternalUri = { rawUri ->
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(rawUri)))
                }.onFailure {
                    AppToastHost.showToast(context.getString(R.string.browser_external_app_not_installed))
                }
            },
        )

        // 下载管理与离线归档面板
        BrowserDownloadsSheet(
            visible = showDownloadsSheet,
            downloads = state.downloads,
            onDismiss = { showDownloadsSheet = false },
            onRemove = component::removeDownloadItem,
            onClearAll = component::clearDownloads,
        )

        // 开发者微工具面板
        BrowserDevToolsSheet(
            visible = showDevToolsSheet,
            consoleLogs = state.consoleLogs,
            cookies = if (showDevToolsSheet) component.getCurrentCookiesSummary() else "",
            activeUserAgent = if (showDevToolsSheet) component.getActiveUserAgent() else "",
            onRequestSource = component::extractPageSource,
            onClearLogs = component::clearConsoleLogs,
            onDismiss = { showDevToolsSheet = false },
        )

        // 长按前进/后退步进历史面板
        BrowserBackForwardSheet(
            entries = backForwardEntries,
            visible = showBackForwardSheet,
            isBackward = backForwardIsBackward,
            onSelect = component::goBackOrForward,
            onDismiss = { showBackForwardSheet = false },
        )

        // 安全/权限/JS 原生协议玻璃弹窗
        state.pendingSslError?.let { ssl ->
            BrowserSslErrorDialog(prompt = ssl, onResolve = component::resolveSslError)
        }
        state.pendingHttpAuth?.let { auth ->
            BrowserHttpAuthDialog(prompt = auth, onResolve = component::resolveHttpAuth)
        }
        state.pendingJsDialog?.let { js ->
            BrowserJsDialog(prompt = js, onResolve = component::resolveJsDialog)
        }
        state.pendingPermission?.let { perm ->
            BrowserSitePermissionDialog(prompt = perm, onResolve = component::resolveSitePermission)
        }

        LoadingOverlay(
            visible = isSaving || state.isReaderLoading,
            onCancelLoading = { isSaving = false },
            canCancel = isSaving,
        )
    }

    val hasInternalBackConsumer = fullscreenView != null ||
        popupWebView != null ||
        showMoreSheet ||
        showPageInfoSheet ||
        showDownloadsSheet ||
        showDevToolsSheet ||
        showBackForwardSheet ||
        state.hitTestTarget != null ||
        isSearchFocused ||
        state.findInPage.isActive ||
        state.isReaderModeActive ||
        state.selectedPage != BrowserState.BrowserPage.Home ||
        state.canGoBack ||
        (isTabHost && !state.isHomePage) ||
        !isTabHost

    BackHandler(enabled = hasInternalBackConsumer) {
        when {
            fullscreenView != null -> exitFullscreen()
            popupWebView != null -> closePopupWindow()
            showMoreSheet -> showMoreSheet = false
            showPageInfoSheet -> showPageInfoSheet = false
            showDownloadsSheet -> showDownloadsSheet = false
            showDevToolsSheet -> showDevToolsSheet = false
            showBackForwardSheet -> showBackForwardSheet = false
            state.hitTestTarget != null -> component.onHitTestTarget(null)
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

@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
private fun BrowserWebViewContent(
    state: BrowserState,
    component: BrowserComponent,
    webViewEpoch: Int,
    backgroundColor: Int,
    isWideLayout: Boolean,
    isTabHost: Boolean = false,
    isSearchFocused: Boolean = false,
    onAddressUpdate: (String) -> Unit,
    onScrollDirectionChanged: (scrollingDown: Boolean) -> Unit,
    onShowFileChooser: (ValueCallback<Array<Uri>>, WebChromeClient.FileChooserParams?) -> Boolean,
    onEnterFullscreen: (View, WebChromeClient.CustomViewCallback) -> Unit,
    onExitFullscreen: () -> Unit,
    onCreatePopupWindow: (android.os.Message) -> Boolean,
    onSearchActivate: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onOpenBookmarks: (initialSegment: Int) -> Unit,
    onOpenHomeSites: () -> Unit,
    webContainerModifier: Modifier = Modifier,
) {
    val isWebLayerVisible = !isSearchFocused &&
        !state.isHomePage &&
        state.selectedPage == BrowserState.BrowserPage.Home
    val isEngineReady by WebViewPool.engineReadyFlow.collectAsState()
    val addressUpdateState = rememberUpdatedState(onAddressUpdate)
    val scrollDirectionState = rememberUpdatedState(onScrollDirectionChanged)
    val fileChooserState = rememberUpdatedState(onShowFileChooser)
    val enterFullscreenState = rememberUpdatedState(onEnterFullscreen)
    val exitFullscreenState = rememberUpdatedState(onExitFullscreen)
    val createPopupState = rememberUpdatedState(onCreatePopupWindow)
    val pullToRefreshEnabledState = rememberUpdatedState(state.settings.pullToRefreshEnabled)

    var pullProgress by remember { mutableFloatStateOf(0f) }

    val webViewClient = remember(component) {
        BrowserWebViewClientImpl(
            component = component,
            resourceEngine = component.resourceEngine,
            onAddressUpdate = { url -> addressUpdateState.value(url) },
            onRenderProcessCrash = { },
        )
    }
    val webChromeClient = remember(component) {
        BrowserWebChromeClientImpl(
            component = component,
            onShowFileChooserRequest = { cb, params -> fileChooserState.value(cb, params) },
            onEnterFullscreen = { view, cb -> enterFullscreenState.value(view, cb) },
            onExitFullscreen = { exitFullscreenState.value() },
            onCreatePopupWindow = { msg -> createPopupState.value(msg) },
        )
    }
    val blobBridge = remember(component) {
        BlobDownloadJsBridge { dataUri, fileName, mimeType ->
            component.saveDataOrBlobDownload(dataUri, fileName, mimeType)
        }
    }

    Box(modifier = Modifier.fillMaxSize().clipToBounds()) {
        if (isWebLayerVisible) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(backgroundColor)),
            )
        }

        // 真多标签 LRU 宿主 FrameLayout：切标签直接替换子 WebView，零重建、零历史串栈、保留滚动位置
        if (isEngineReady) {
            AndroidView(
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                    }
                },
                // 独立浏览器态全屏沉浸式绘制，WebView 视口需避让系统底部导航栏，
                // 否则网页自身的固定底栏（如 Google Play 的「游戏/应用/图书/儿童」）会被手势条压住；
                // Tab 宿主态外层 NavigationContent 已预留系统栏，不重复避让。
                modifier = webContainerModifier
                    .then(if (!isTabHost) Modifier.navigationBarsPadding() else Modifier),
                update = { host ->
                    val activeTabId = state.activeTabId
                    val isPrivate = state.settings.enablePrivacyMode
                    val desiredTag = "$activeTabId:$isPrivate:$webViewEpoch"
                    val isBlank = state.currentUrl.isBlank() || state.currentUrl == "about:blank"

                    if (host.tag != desiredTag) {
                        host.tag = desiredTag
                        val acquired = component.acquireWebViewForActiveTab(host.context) { view ->
                            bindWebViewCallbacks(
                                view = view,
                                component = component,
                                webViewClient = webViewClient,
                                webChromeClient = webChromeClient,
                                blobBridge = blobBridge,
                                onScrollDirection = { down -> scrollDirectionState.value(down) },
                                isPullToRefreshEnabled = { pullToRefreshEnabledState.value },
                                onPullProgress = { p -> pullProgress = p },
                            )
                        }
                        val view = acquired.webView
                        if (host.childCount != 1 || host.getChildAt(0) !== view) {
                            host.removeAllViews()
                            (view.parent as? ViewGroup)?.removeView(view)
                            host.addView(
                                view,
                                FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                ),
                            )
                        }
                        val targetUrl = state.currentUrl
                        if (!acquired.alreadyLoaded && targetUrl.isNotBlank() && targetUrl != "about:blank") {
                            if (view.url != targetUrl) {
                                view.loadUrl(targetUrl)
                            }
                        } else if (acquired.alreadyLoaded) {
                            component.syncFromLiveWebView(
                                liveUrl = view.url,
                                liveTitle = view.title,
                                canGoBack = view.canGoBack(),
                                canGoForward = view.canGoForward(),
                            )
                            view.url?.takeIf { it.isNotBlank() && it != "about:blank" }?.let {
                                addressUpdateState.value(it)
                            }
                        }
                    }

                    val activeView = host.getChildAt(0) as? WebView
                    if (activeView != null) {
                        activeView.webViewClient = webViewClient
                        activeView.webChromeClient = webChromeClient
                        activeView.setBackgroundColor(
                            if (isBlank || !isWebLayerVisible) android.graphics.Color.TRANSPARENT else backgroundColor
                        )
                        if (isBlank || !isWebLayerVisible) {
                            activeView.visibility = View.INVISIBLE
                        } else if (!activeView.url.isNullOrBlank() && activeView.url != "about:blank") {
                            activeView.visibility = View.VISIBLE
                        }
                    }
                },
                onRelease = { host ->
                    host.removeAllViews()
                    component.detachWebViewHosting()
                },
            )
        }

        // 下拉刷新光学指示胶囊（仅 WebView scrollY == 0 往下拉时出现）
        if (pullProgress > 0.12f && isWebLayerVisible) {
            val scheme = MaterialTheme.colorScheme
            GlassSurface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 64.dp),
                shape = ThemeCorners(50),
                style = GlassStyle.None,
                color = if (pullProgress >= 1f) scheme.primaryContainer else scheme.surfaceContainerHigh,
                borderWidth = 0.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineRestartAlt,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = if (pullProgress >= 1f) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(
                            if (pullProgress >= 1f) R.string.browser_release_to_refresh
                            else R.string.browser_pull_to_refresh
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (pullProgress >= 1f) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (state.isHomePage && state.selectedPage == BrowserState.BrowserPage.Home && !isSearchFocused) {
            BrowserHomePage(
                state = state,
                isWideLayout = isWideLayout,
                isTabHost = isTabHost,
                onSearchActivate = onSearchActivate,
                onCycleSearchEngine = {
                    val engines = state.settings.allSearchEngines
                    val curIdx = engines.indexOfFirst { it.name == state.settings.searchEngineName }.coerceAtLeast(0)
                    val next = engines[(curIdx + 1) % engines.size]
                    component.updateSettings(state.settings.copy(searchEngineName = next.name))
                },
                onOpenQrScanner = onOpenQrScanner,
                onSaveSpeedDials = component::saveCustomSpeedDials,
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

@SuppressLint("ClickableViewAccessibility")
private fun bindWebViewCallbacks(
    view: WebView,
    component: BrowserComponent,
    webViewClient: WebViewClient,
    webChromeClient: WebChromeClient,
    blobBridge: BlobDownloadJsBridge,
    onScrollDirection: (Boolean) -> Unit,
    isPullToRefreshEnabled: () -> Boolean,
    onPullProgress: (Float) -> Unit,
) {
    view.webViewClient = webViewClient
    view.webChromeClient = webChromeClient
    runCatching { view.removeJavascriptInterface("OneBoxBlobBridge") }
    view.addJavascriptInterface(blobBridge, "OneBoxBlobBridge")

    view.setDownloadListener { url, userAgent, contentDisposition, mimeType, contentLength ->
        component.enqueueDownload(url, userAgent, contentDisposition, mimeType, contentLength)
    }

    view.setOnLongClickListener { v ->
        val target = (v as? WebView)?.inspectHitTestTarget()
        if (target != null) {
            component.onHitTestTarget(target)
            true
        } else {
            false
        }
    }

    view.setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
        val dy = scrollY - oldScrollY
        if (dy > 24 && scrollY > 120) {
            onScrollDirection(true)
        } else if (dy < -18 || scrollY <= 24) {
            onScrollDirection(false)
        }
    }

    var startY = -1f
    var startX = -1f
    var trackingPull = false
    val triggerPx = 190f
    view.setOnTouchListener { v, event ->
        if (!isPullToRefreshEnabled()) return@setOnTouchListener false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (v.scrollY == 0) {
                    startY = event.rawY
                    startX = event.rawX
                    trackingPull = true
                } else {
                    trackingPull = false
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (trackingPull && v.scrollY == 0 && event.pointerCount == 1) {
                    val dy = event.rawY - startY
                    val dx = kotlin.math.abs(event.rawX - startX)
                    if (dy > 36f && dy > dx * 1.8f) {
                        onPullProgress(((dy - 36f) / triggerPx).coerceIn(0f, 1.2f))
                    } else if (dy <= 0f) {
                        trackingPull = false
                        onPullProgress(0f)
                    }
                } else if (trackingPull) {
                    trackingPull = false
                    onPullProgress(0f)
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (trackingPull) {
                    val dy = event.rawY - startY
                    trackingPull = false
                    onPullProgress(0f)
                    if (event.actionMasked == MotionEvent.ACTION_UP && v.scrollY == 0 && dy >= triggerPx + 36f) {
                        component.reload()
                    }
                }
            }
        }
        false
    }
}

private fun extractFileChooserUris(resultCode: Int, data: Intent?): Array<Uri>? {
    if (resultCode != Activity.RESULT_OK || data == null) return null
    val clipData = data.clipData
    if (clipData != null && clipData.itemCount > 0) {
        return Array(clipData.itemCount) { i -> clipData.getItemAt(i).uri }
    }
    return data.data?.let { arrayOf(it) }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
