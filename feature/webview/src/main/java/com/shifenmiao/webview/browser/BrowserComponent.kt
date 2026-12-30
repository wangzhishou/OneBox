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

import android.content.Context
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.util.Base64
import android.webkit.CookieManager
import android.webkit.WebView
import androidx.annotation.MainThread
import androidx.core.content.FileProvider
import com.arkivanov.decompose.ComponentContext
import com.arkivanov.essenty.lifecycle.doOnDestroy
import com.arkivanov.essenty.lifecycle.doOnStart
import com.arkivanov.essenty.lifecycle.doOnStop
import com.shifenmiao.base.utils.ActionUtils
import com.shifenmiao.base.utils.ImageUtils
import com.shifenmiao.base.utils.StringUtils
import com.shifenmiao.common.manager.AIEngineManager
import com.shifenmiao.common.utils.BaseUtils
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.database.AppDatabase
import com.shifenmiao.database.activity.ActivityLogRecorder
import com.shifenmiao.database.data_draft.DataDraftHelper
import com.shifenmiao.interfaces.bookmark.SiteDirectoryEntry
import com.shifenmiao.interfaces.bookmark.UrlBookmark
import com.shifenmiao.interfaces.bookmark.UrlBookmarkService
import com.shifenmiao.interfaces.browser.BrowserAutomationService
import com.shifenmiao.interfaces.browser.BrowserController
import com.shifenmiao.interfaces.browser.BrowserExportFormat
import com.shifenmiao.interfaces.browser.BrowserExportResult
import com.shifenmiao.interfaces.browser.BrowserTabInfo
import com.shifenmiao.model.ListItemType
import com.shifenmiao.model.activity.ActivityCategory
import com.shifenmiao.model.ai.AiRequestProtocol
import com.shifenmiao.model.ai.event.MainClickEvent
import com.shifenmiao.model.ai.event.MainClickEventFrom
import com.shifenmiao.model.ai.event.MainShowType
import com.shifenmiao.model.event.AppEventBus
import com.shifenmiao.network.AiRequestUrlResolver
import com.shifenmiao.webview.R
import com.shifenmiao.webview.resource.WebResourceEngine
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.domain.image.ImageShareProvider
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.image.model.ImageInfo
import com.t8rin.imagetoolbox.core.domain.saving.FileController
import com.t8rin.imagetoolbox.core.domain.saving.model.SaveResult
import com.wanbaohe.core.storage.AppStorageRegistry
import com.wanbaohe.core.storage.StorageDirectory
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.engine.android.EngineController
import com.wanbaohe.webview.browser.ExternalAppInterceptor
import com.wanbaohe.webview.browser.ExternalAppRequest
import com.wanbaohe.webview.browser.audio.BrowserSoundCue
import com.wanbaohe.webview.browser.audio.BrowserStageSound
import com.wanbaohe.webview.browser.engine.BookmarkHtmlCodec
import com.wanbaohe.webview.browser.engine.BrowserDownloadManager
import com.wanbaohe.webview.browser.engine.BrowserScripts
import com.wanbaohe.webview.browser.engine.BrowserTabWebViewPool
import com.wanbaohe.webview.browser.reader.BrowserReaderExtractor
import com.wanbaohe.webview.browser.stage.BrowserStageProtocol
import com.wanbaohe.webview.browser.stage.BrowserThumbnailStore
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class BrowserComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val onGoBack: () -> Unit,
    @Assisted val hostMode: BrowserHostMode = BrowserHostMode.STANDALONE,
    @Assisted val initialUrl: String = "",
    @Assisted val bookmarkItemId: Int = 0,
    @Assisted val initialLocalUri: Uri? = null,
    /** 非空时按搜索处理：用当前搜索引擎拼地址，见 [buildSearchUrl] */
    @Assisted("initialSearchQuery") val initialSearchQuery: String = "",
    @Assisted val onEditBookmark: ((itemId: Int, draftId: Long) -> Unit)? = null,
    dispatchersHolder: DispatchersHolder,
    private val repository: BrowserRepository,
    private val bookmarkService: UrlBookmarkService,
    private val fileController: FileController,
    private val automationService: BrowserAutomationService,
    private val dataDraftHelper: DataDraftHelper,
    private val shareProvider: ImageShareProvider<Bitmap>,
    val thumbnailStore: BrowserThumbnailStore,
    val resourceEngine: WebResourceEngine,
    private val storageRegistry: AppStorageRegistry,
    private val activityLogRecorder: ActivityLogRecorder,
    private val aiEngineManager: AIEngineManager,
    appDatabase: AppDatabase,
    @ApplicationContext private val applicationContext: Context,
) : BaseComponent(dispatchersHolder, componentContext), BrowserController {

    private val navigator: WebViewNavigator = AndroidWebViewNavigator()
    internal val tabWebViewPool = BrowserTabWebViewPool(applicationContext)
    internal val downloadManager = BrowserDownloadManager(applicationContext, storageRegistry)

    private val stageLazy = lazy { EngineController(BrowserStageProtocol.GAME_ID) }
    val stageController: EngineController
        get() = stageLazy.value

    private val soundLazy = lazy { BrowserStageSound(applicationContext) }
    private var soundActive: Boolean = true

    @Volatile
    private var isAppDarkTheme: Boolean = false

    @Volatile
    private var isWideLayoutCache: Boolean = false

    private val itemDao = appDatabase.itemEntityDao()
    private val itemDataDao = appDatabase.itemDataDao()

    /** init 载入过目标收藏：可见时跳过首次重复加载。 */
    @Volatile
    private var isInitialBookmarkLoaded = false

    @Volatile
    private var isDestroyed = false

    private var isFirstLifecycleStart = true
    private val dismissedExternalSchemesForPage = mutableSetOf<String>()

    /** 进入无痕模式前暂存的普通会话，退出无痕时无损恢复地址栏与标签栈。 */
    private data class SavedTabSession(
        val tabs: List<BrowserTab>,
        val activeTabId: String?,
        val currentUrl: String,
        val currentTitle: String,
        val currentFaviconUrl: String,
    )
    private var savedNormalSession: SavedTabSession? = null

    /** 防 JS 弹窗轰炸：同页连续弹窗计数器与抑制标记。 */
    private var jsDialogCountForPage = 0
    private var suppressJsDialogsForPage = false

    /** 渲染进程崩溃自愈重建版本号（UI 观察它以重新挂载健康 WebView）。 */
    private val _webViewEpoch = MutableStateFlow(0)
    val webViewEpoch: StateFlow<Int> = _webViewEpoch.asStateFlow()

    private val _state = MutableStateFlow(
        BrowserState(
            tabs = if (hostMode == BrowserHostMode.TAB) repository.loadTabs() else emptyList(),
            history = repository.loadHistory(),
            settings = repository.loadSettings(),
            siteOverrides = repository.loadSiteOverrides(),
            customSpeedDials = repository.loadCustomSpeedDials(),
            downloads = repository.loadDownloads(),
        )
    )
    val state: StateFlow<BrowserState> = _state.asStateFlow()

    val supportsNativeIncognitoProfile: Boolean
        get() = tabWebViewPool.supportsNativeMultiProfile

    init {
        when {
            bookmarkItemId > 0 -> {
                isInitialBookmarkLoaded = true
                openBookmark(itemId = bookmarkItemId, asNewTab = true)
            }
            else -> initializeTabs(
                url = initialSearchQuery.takeIf { it.isNotBlank() }?.let { query ->
                    buildSearchUrl(query, _state.value.settings.currentSearchEngine)
                } ?: initialUrl
            )
        }
        observeUrlBookmarks()
        observeCatalogSites()
        observeBookmarkCategories()
        observeBookmarkChanges()
        automationService.attach(this)
        componentContext.lifecycle.doOnStart {
            setSoundActive(true)
            tabWebViewPool.resumeActive()
            if (isFirstLifecycleStart) {
                isFirstLifecycleStart = false
            } else {
                syncSharedBrowserPrefs()
            }
            onResumed()
        }
        componentContext.lifecycle.doOnStop {
            setSoundActive(false)
            tabWebViewPool.pauseAllIfNeeded()
        }
        componentContext.lifecycle.doOnDestroy {
            isDestroyed = true
            automationService.detach()
            dismissPendingNativeDialogs()
            val clearOnExit = _state.value.settings.clearCacheOnExit
            if (clearOnExit) {
                tabWebViewPool.clearAllBrowserStorage(clearCache = true, clearCookiesAndSiteData = true)
            }
            navigator.detach()
            tabWebViewPool.releaseAll(clearCacheOnExit = clearOnExit)
            if (soundLazy.isInitialized()) soundLazy.value.release()
            if (stageLazy.isInitialized()) stageLazy.value.close()
        }
    }

    /** 跨 TAB / STANDALONE 双宿实例保持历史与设置同步，避免一处修改另一处滞后。 */
    private fun syncSharedBrowserPrefs() {
        val latestSettings = repository.loadSettings()
        val latestHistory = repository.loadHistory()
        val latestOverrides = repository.loadSiteOverrides()
        val latestDials = repository.loadCustomSpeedDials()
        val latestDownloads = repository.loadDownloads()
        setSoundEnabled(latestSettings.enableSoundEffects)
        tabWebViewPool.updateLimits(isWideLayoutCache, latestSettings.allowBackgroundMediaPlay)
        _state.update { s ->
            s.copy(
                settings = latestSettings,
                history = latestHistory,
                siteOverrides = latestOverrides,
                customSpeedDials = latestDials,
                downloads = latestDownloads,
            )
        }
        applyNavigatorSettings()
    }

    fun syncLayoutWide(isWide: Boolean) {
        if (isWideLayoutCache == isWide) return
        isWideLayoutCache = isWide
        tabWebViewPool.updateLimits(isWide, _state.value.settings.allowBackgroundMediaPlay)
        applyNavigatorSettings()
    }

    private fun dismissPendingNativeDialogs() {
        val s = _state.value
        s.pendingSslError?.handler?.cancel()
        s.pendingHttpAuth?.handler?.cancel()
        s.pendingJsDialog?.result?.cancel()
        s.pendingJsDialog?.promptResult?.cancel()
        s.pendingPermission?.geoCallback?.invoke(s.pendingPermission.origin, false, false)
        s.pendingPermission?.webPermissionRequest?.deny()
    }

    /**
     * 浏览器 AI 解读/翻译统一门控入口：
     * - 端侧本地引擎 / BYOK 直连引擎：免登录、免核验、免积分直接放行；
     * - 无可用路由：提示配置 AI 引擎；
     * - 自有代理路由：提取页面上下文估算积分后，走标准「登录 → 联系方式核验 → 积分预检」闭环，
     *   积分不足提示并引导充值，通过后再执行 [onAllowed]。
     */
    fun runWithAiPageGate(
        instructionPrefix: String,
        source: String = "browser_ask_ai",
        onUnavailable: () -> Unit = {
            AppToastHost.showToast(applicationContext.getString(R.string.browser_share_unavailable))
        },
        onAllowed: (String) -> Unit,
    ) {
        if (_state.value.isHomePage) {
            onUnavailable()
            return
        }
        val engine = aiEngineManager.getCurrentAiEngine()
        val isLocal = engine.requestProtocol == AiRequestProtocol.LOCAL_ON_DEVICE
        val route = if (isLocal) null else AiRequestUrlResolver.resolveRequestRoute(engine)
        if (!isLocal && route == AiRequestUrlResolver.RequestRoute.UNAVAILABLE) {
            ActionUtils.showError(CoreR.string.ai_chat_engine_unavailable_toast)
            return
        }

        extractPageContextForAi(instructionPrefix) { prompt ->
            if (isDestroyed) return@extractPageContextForAi
            if (prompt == null) {
                onUnavailable()
                return@extractPageContextForAi
            }
            if (isLocal || route == AiRequestUrlResolver.RequestRoute.DIRECT) {
                onAllowed(prompt)
                return@extractPageContextForAi
            }
            val estimatedPoints = (
                BaseUtils.tokenToPoints(StringUtils.calculateTokens(prompt)) * 3
            ).coerceAtLeast(1)
            ActionUtils.ensureLoginAndCheckPoints(
                source = source,
                point = estimatedPoints,
                requireVerified = true,
                onPointsFailure = {
                    if (!isDestroyed) {
                        ActionUtils.showToast(CoreR.string.no_points)
                        AppEventBus.emit(
                            MainClickEvent(
                                from = MainClickEventFrom.BROWSER,
                                type = MainShowType.BUY_COFFEE,
                            )
                        )
                    }
                },
                onSuccess = {
                    if (!isDestroyed) {
                        onAllowed(prompt)
                    }
                },
            )
        }
    }

    /**
     * 为 AI 助手 / 手机端 AI 解读提取当前网页上下文并拼装带明确指令的提示词。
     */
    fun extractPageContextForAi(
        instructionPrefix: String,
        onReady: (String?) -> Unit,
    ) {
        val s = _state.value
        if (s.isHomePage) {
            onReady(null)
            return
        }
        val title = s.currentTitle.ifBlank { s.currentUrl.extractDisplayHost() }
        val url = s.currentUrl
        val cachedSnippet = s.readerArticle?.blocks
            ?.mapNotNull { block -> block.text.trim().takeIf { it.isNotEmpty() } }
            ?.take(8)
            ?.joinToString("\n")
            ?.take(1800)
            ?.takeIf { it.isNotBlank() }

        fun assemble(snippet: String?): String = buildString {
            append(instructionPrefix.trim())
            append("\n")
            append(title)
            if (url.isNotBlank() && !url.startsWith(SNAPSHOT_URL_PREFIX)) {
                append("\n")
                append(url)
            }
            if (!snippet.isNullOrBlank()) {
                append("\n\n")
                append(snippet)
            }
        }

        if (cachedSnippet != null) {
            onReady(assemble(cachedSnippet))
            return
        }

        navigator.evaluateJavascript(BrowserScripts.EXTRACT_PAGE_TRANSLATE_EXCERPT_SCRIPT) { raw ->
            val extracted = decodeJsStringLiteral(raw)
                ?.replace(Regex("\\s+"), " ")
                ?.trim()
                ?.take(1800)
                ?.takeIf { it.isNotBlank() }
            onReady(assemble(extracted))
        }
    }

    fun extractSelectedText(onReady: (String?) -> Unit) {
        navigator.evaluateJavascript(BrowserScripts.EXTRACT_SELECTED_TEXT_SCRIPT) { raw ->
            onReady(decodeJsStringLiteral(raw)?.takeIf { it.isNotBlank() })
        }
    }

    fun extractPageSource(onReady: (String) -> Unit) {
        navigator.evaluateJavascript(BrowserScripts.EXTRACT_PAGE_SOURCE_SCRIPT) { raw ->
            onReady(decodeJsStringLiteral(raw).orEmpty())
        }
    }

    fun getCurrentCookiesSummary(): String {
        val url = _state.value.currentUrl
        if (url.isBlank() || (!url.startsWith("http://") && !url.startsWith("https://"))) return ""
        return runCatching { CookieManager.getInstance().getCookie(url).orEmpty() }.getOrDefault("")
    }

    fun getActiveUserAgent(): String = navigator.currentUserAgent()

    private fun decodeJsStringLiteral(raw: String?): String? {
        if (raw.isNullOrBlank() || raw == "null" || raw == "undefined") return null
        return runCatching {
            org.json.JSONTokener(raw).nextValue()?.toString()
        }.getOrNull() ?: raw.trim('"')
    }

    private fun onResumed() {
        if (isInitialBookmarkLoaded) {
            isInitialBookmarkLoaded = false
            return
        }
        val context = _state.value.viewingBookmark
        val target = context?.itemId?.takeIf { it > 0 }
            ?: bookmarkItemId.takeIf { it > 0 }
            ?: return
        openBookmark(itemId = target, asNewTab = false, showSnapshot = true)
    }

    fun loadLocalFile(uri: Uri, displayName: String? = null) {
        val url = uri.toString()
        val title = displayName?.takeIf { it.isNotBlank() } ?: uri.lastPathSegment.orEmpty()
        _state.update {
            it.copy(
                currentTitle = title,
                viewingBookmark = null,
                pageError = null,
            )
        }
        updateActiveTabTitle(title)
        loadUrl(url)
    }

    private fun observeUrlBookmarks() {
        componentScope.launch {
            bookmarkService.observeBookmarks().collect { bookmarks ->
                _state.update { it.copy(bookmarks = bookmarks.map(::toBookmarkItem)) }
            }
        }
    }

    private fun observeCatalogSites() {
        componentScope.launch {
            bookmarkService.observeCatalogSites().collect { sites ->
                _state.update { it.copy(catalogSites = sites) }
            }
        }
    }

    fun openCatalogSite(entry: SiteDirectoryEntry) {
        if (entry.hasSnapshot) {
            openBookmark(itemId = entry.itemId.toInt(), asNewTab = false, showSnapshot = true)
        } else if (entry.url.isNotBlank()) {
            loadUrl(entry.url)
        }
    }

    private fun observeBookmarkCategories() {
        componentScope.launch {
            bookmarkService.observeCategories().collect { categories ->
                _state.update {
                    it.copy(
                        bookmarkFolders = categories.mapIndexed { index, category ->
                            BookmarkFolder(
                                id = category.id.toString(),
                                name = category.name,
                                order = index,
                                canEdit = category.canEdit,
                                isLocal = category.isLocal,
                            )
                        }
                    )
                }
            }
        }
    }

    private fun toBookmarkItem(bookmark: UrlBookmark) = BookmarkItem(
        id = bookmark.itemId.toString(),
        url = bookmark.url,
        title = bookmark.title,
        folderId = bookmark.categoryIds.firstOrNull()?.toString() ?: "",
        favicon = bookmark.url.toFaviconUrl(),
        timestamp = bookmark.createdAt,
    )

    // ── 网址收藏查看器 ──────────────────────────────────────────────────

    fun openBookmark(itemId: Int, asNewTab: Boolean = false, showSnapshot: Boolean = true) {
        componentScope.launch(ioDispatcher) {
            val item = itemDao.getItemEntityById(itemId) ?: return@launch
            val snapshot = itemDataDao.getByItemId(itemId)?.data.orEmpty()
            val hasSnapshot = snapshot.isNotBlank()
            val useSnapshot = showSnapshot && hasSnapshot
            val displayUrl = item.url.ifBlank { if (useSnapshot) SNAPSHOT_URL_PREFIX + itemId else "" }

            val context = BrowserState.BookmarkContext(
                itemId = itemId,
                title = item.title,
                url = displayUrl,
                hasSnapshot = hasSnapshot,
                showSnapshot = useSnapshot,
            )

            _state.update { current ->
                val blankActiveTabId = current.activeTabId?.takeIf { activeId ->
                    current.tabs.any { it.id == activeId && it.url.isBlank() }
                }
                val tabId = when {
                    !asNewTab -> current.activeTabId ?: uuid()
                    blankActiveTabId != null -> blankActiveTabId
                    else -> uuid()
                }
                val newTab = BrowserTab(
                    id = tabId,
                    url = displayUrl,
                    title = item.title,
                    favicon = displayUrl.toFaviconUrl(),
                    isActive = true,
                )
                val tabs = if (current.tabs.any { it.id == tabId }) {
                    current.tabs.map { if (it.id == tabId) newTab else it }
                } else {
                    current.tabs.map { it.copy(isActive = false) } + newTab
                }
                current.copy(
                    tabs = tabs,
                    activeTabId = tabId,
                    currentUrl = displayUrl,
                    currentTitle = item.title,
                    currentFaviconUrl = displayUrl.toFaviconUrl(),
                    canGoBack = false,
                    canGoForward = false,
                    viewingBookmark = context,
                    pageError = null,
                    selectedPage = BrowserState.BrowserPage.Home,
                )
            }
            persistTabs()

            withContext(uiDispatcher) {
                if (useSnapshot) {
                    navigator.loadHtml(snapshot, displayUrl.takeIf { it.isNotBlank() })
                } else if (displayUrl.isNotBlank()) {
                    navigator.loadUrl(displayUrl)
                }
            }
        }
    }

    fun toggleSnapshotView() {
        val context = _state.value.viewingBookmark ?: return
        if (!context.hasSnapshot) return
        openBookmark(
            itemId = context.itemId,
            asNewTab = false,
            showSnapshot = !context.showSnapshot,
        )
    }

    fun showBookmarkSnapshot() {
        val context = _state.value.viewingBookmark ?: return
        if (context.showSnapshot) return
        openBookmark(itemId = context.itemId, asNewTab = false, showSnapshot = true)
    }

    fun requestEditBookmark() {
        val context = _state.value.viewingBookmark ?: return
        val navigate = onEditBookmark ?: return
        componentScope.launch(ioDispatcher) {
            val draftId = dataDraftHelper.createDraft(
                draftType = ListItemType.HTML.id,
                itemId = context.itemId,
            )
            withContext(uiDispatcher) { navigate(context.itemId, draftId) }
        }
    }

    private fun observeBookmarkChanges() {
        componentScope.launch {
            AppEventBus.bookmarkChangedEvents.collect { event ->
                val context = _state.value.viewingBookmark ?: return@collect
                val isSelf = event.itemId == 0 || event.itemId == context.itemId
                if (!isSelf) return@collect
                if (event.isDeleted) {
                    onGoBack()
                } else {
                    openBookmark(itemId = context.itemId, asNewTab = false, showSnapshot = true)
                }
            }
        }
    }

    private fun initializeTabs(url: String) {
        val settings = _state.value.settings
        val currentTabs = _state.value.tabs
        when {
            url.isNotBlank() -> {
                val tab = BrowserTab(id = uuid(), url = url, title = url, isActive = true)
                _state.update {
                    it.copy(tabs = listOf(tab), activeTabId = tab.id, currentUrl = url)
                }
                persistTabs()
            }
            hostMode == BrowserHostMode.TAB && settings.startupMode == StartupMode.CUSTOM_HOME && settings.homeUrl.isNotBlank() -> {
                val target = normalizeUrl(settings.homeUrl, settings.currentSearchEngine)
                val tab = BrowserTab(id = uuid(), url = target, title = target.extractDisplayHost(), isActive = true)
                val kept = currentTabs.filterNot { it.isBlankTab }.map { it.copy(isActive = false) }
                _state.update {
                    it.copy(tabs = kept + tab, activeTabId = tab.id, currentUrl = target)
                }
                persistTabs()
            }
            hostMode == BrowserHostMode.TAB && settings.startupMode == StartupMode.START_PAGE -> {
                val blank = currentTabs.firstOrNull { it.isBlankTab }?.copy(isActive = true)
                    ?: BrowserTab(id = uuid(), isActive = true)
                val others = currentTabs.filter { it.id != blank.id }.map { it.copy(isActive = false) }
                _state.update {
                    it.copy(tabs = others + blank, activeTabId = blank.id, currentUrl = "")
                }
                persistTabs()
            }
            currentTabs.isEmpty() -> {
                val tab = BrowserTab(id = uuid(), isActive = true)
                _state.update {
                    it.copy(tabs = listOf(tab), activeTabId = tab.id)
                }
                persistTabs()
            }
            else -> {
                val active = currentTabs.find { it.isActive }
                if (active != null) {
                    _state.update {
                        it.copy(
                            activeTabId = active.id,
                            currentUrl = active.url,
                            currentTitle = active.title,
                            currentFaviconUrl = active.favicon,
                        )
                    }
                } else {
                    val first = currentTabs.first().copy(isActive = true)
                    val rest = currentTabs.drop(1).map { t -> t.copy(isActive = false) }
                    _state.update {
                        it.copy(
                            tabs = listOf(first) + rest,
                            activeTabId = first.id,
                            currentUrl = first.url,
                            currentTitle = first.title,
                            currentFaviconUrl = first.favicon,
                        )
                    }
                    persistTabs()
                }
            }
        }
    }

    fun getInitializedStageController(): EngineController? =
        if (stageLazy.isInitialized()) stageLazy.value else null

    private fun setSoundEnabled(enabled: Boolean) {
        if (soundLazy.isInitialized()) soundLazy.value.setEnabled(enabled)
    }

    private fun setSoundActive(active: Boolean) {
        soundActive = active
        if (soundLazy.isInitialized()) soundLazy.value.setActive(active)
    }

    /**
     * 为当前活跃标签借出/恢复专属 WebView（真多标签 LRU + ProfileStore 真无痕）。
     */
    @MainThread
    internal fun acquireWebViewForActiveTab(
        activityContext: Context,
        configure: (WebView) -> Unit,
    ): BrowserTabWebViewPool.AcquireResult {
        val s = _state.value
        val tabId = s.activeTabId ?: uuid()
        tabWebViewPool.updateLimits(isWideLayoutCache, s.settings.allowBackgroundMediaPlay)
        val result = tabWebViewPool.acquire(
            activityContext = activityContext,
            tabId = tabId,
            isPrivate = s.settings.enablePrivacyMode,
            configure = configure,
        )
        attachWebView(result.webView)
        onNavigationStateChanged(result.webView.canGoBack(), result.webView.canGoForward())
        return result
    }

    @MainThread
    fun detachWebViewHosting() {
        detachWebView()
        tabWebViewPool.detachAllFromActivityContext()
    }

    fun attachWebView(webView: WebView): Boolean {
        val consumedPending = navigator.attach(webView)
        applyNavigatorSettings()
        return consumedPending
    }

    fun detachWebView() {
        navigator.detach()
    }

    fun syncThemeDark(isDark: Boolean) {
        if (isAppDarkTheme == isDark) return
        isAppDarkTheme = isDark
        applyNavigatorSettings()
    }

    private fun isOnWifiNetwork(): Boolean {
        return runCatching {
            val cm = applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return true
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
            } else {
                true
            }
        }.getOrDefault(true)
    }

    private fun applyNavigatorSettings() {
        val s = _state.value
        val effectiveDesktop = s.isDesktopSiteOverride ||
            (isWideLayoutCache && s.settings.desktopModeOnTablet)
        val allowFileAccess = s.currentUrl.startsWith("file://", ignoreCase = true)
        navigator.applySettings(
            settings = s.settings,
            siteOverride = s.currentSiteOverride,
            desktopOverride = effectiveDesktop,
            isAppDark = isAppDarkTheme,
            isOnWifi = isOnWifiNetwork(),
            allowFileAccessForLocal = allowFileAccess,
        )
    }

    fun playSound(cue: BrowserSoundCue, pan: Float = 0f) {
        if (!_state.value.settings.enableSoundEffects) return
        soundLazy.value.apply {
            setActive(soundActive)
            play(cue, pan)
        }
    }

    fun selectPage(page: BrowserState.BrowserPage) {
        if (page == BrowserState.BrowserPage.Tabs && !_state.value.isHomePage) {
            captureActiveTabThumbnail()
        }
        _state.update { it.copy(selectedPage = page) }
    }

    fun captureActiveTabThumbnail() {
        val tabId = _state.value.activeTabId ?: return
        if (_state.value.isHomePage) return
        componentScope.launch {
            val bmp = navigator.captureViewportThumbnail() ?: return@launch
            thumbnailStore.save(tabId, bmp, ioDispatcher)
            _state.update { it.copy(thumbnailRevision = thumbnailStore.revision) }
        }
    }

    override fun loadUrl(url: String) {
        val normalized = normalizeUrl(url, _state.value.settings.currentSearchEngine)
        navigator.clearFindMatches()
        dismissedExternalSchemesForPage.clear()
        jsDialogCountForPage = 0
        suppressJsDialogsForPage = false
        _state.update {
            it.copy(
                currentUrl = normalized,
                isLoading = true,
                progress = 0f,
                viewingBookmark = null,
                isReaderModeActive = false,
                isReaderLoading = false,
                readerArticle = null,
                findInPage = FindInPageState(),
                pendingExternalAppRequest = null,
                pageError = null,
                blockedAdsCount = 0,
                selectedPage = BrowserState.BrowserPage.Home,
            )
        }
        applyNavigatorSettings()
        getInitializedStageController()?.let { BrowserStageProtocol.triggerFocusPulse(it, 1f) }
        navigator.loadUrl(normalized)
        updateActiveTabUrl(normalized)
    }

    fun goHome() {
        val settings = _state.value.settings
        if (settings.startupMode == StartupMode.CUSTOM_HOME && settings.homeUrl.isNotBlank() &&
            _state.value.currentUrl != normalizeUrl(settings.homeUrl, settings.currentSearchEngine)
        ) {
            loadUrl(settings.homeUrl)
            return
        }
        captureActiveTabThumbnail()
        navigator.clearFindMatches()
        dismissedExternalSchemesForPage.clear()
        jsDialogCountForPage = 0
        suppressJsDialogsForPage = false
        val activeId = _state.value.activeTabId
        _state.update { s ->
            s.copy(
                selectedPage = BrowserState.BrowserPage.Home,
                currentUrl = "",
                currentTitle = "",
                currentFaviconUrl = "",
                isLoading = false,
                progress = 1f,
                viewingBookmark = null,
                isReaderModeActive = false,
                readerArticle = null,
                findInPage = FindInPageState(),
                pendingExternalAppRequest = null,
                pageError = null,
                blockedAdsCount = 0,
                tabs = s.tabs.map { if (it.id == activeId) it.copy(url = "", title = "", favicon = "") else it },
            )
        }
        navigator.loadUrl("about:blank")
        persistTabs()
    }

    override fun goBack() {
        _state.update { it.copy(pageError = null) }
        navigator.goBack()
    }

    override fun goForward() {
        _state.update { it.copy(pageError = null) }
        navigator.goForward()
    }

    fun goBackOrForward(steps: Int) {
        _state.update { it.copy(pageError = null) }
        navigator.goBackOrForward(steps)
    }

    fun getBackForwardEntries(backward: Boolean): List<BackForwardEntry> =
        navigator.getBackForwardEntries(backward)

    override fun reload() {
        _state.update { it.copy(pageError = null, blockedAdsCount = 0) }
        jsDialogCountForPage = 0
        suppressJsDialogsForPage = false
        navigator.reload()
    }

    override fun stopLoading() = navigator.stopLoading()

    fun onPageStarted(url: String?) {
        if (!url.isNullOrBlank() && url != _state.value.currentUrl) {
            dismissedExternalSchemesForPage.clear()
            jsDialogCountForPage = 0
            suppressJsDialogsForPage = false
        }
        _state.update {
            it.copy(
                isLoading = true,
                progress = 0f,
                pendingExternalAppRequest = null,
                pageError = null,
                blockedAdsCount = 0,
            )
        }
    }

    fun onAdRequestBlocked() {
        _state.update { it.copy(blockedAdsCount = it.blockedAdsCount + 1) }
    }

    fun onPageTitleReceived(url: String?, title: String) {
        _state.update { it.copy(currentTitle = title) }
        updateActiveTabTitle(title)
    }

    fun onFaviconResolved(pageUrl: String, faviconUrl: String) {
        if (_state.value.currentUrl != pageUrl) return
        val activeId = _state.value.activeTabId
        _state.update { s ->
            s.copy(
                currentFaviconUrl = faviconUrl,
                tabs = s.tabs.map { if (it.id == activeId) it.copy(favicon = faviconUrl) else it },
            )
        }
        persistTabs()
    }

    fun onPageError(error: BrowserPageError) {
        _state.update { it.copy(isLoading = false, progress = 1f, pageError = error) }
    }

    fun onRenderProcessGone(didCrash: Boolean) {
        val s = _state.value
        val activeId = s.activeTabId
        if (activeId != null) {
            tabWebViewPool.onRenderProcessGone(activeId, s.settings.enablePrivacyMode)
        }
        navigator.detach()
        _webViewEpoch.update { it + 1 }
        if (!s.isHomePage && s.currentUrl.isNotBlank()) {
            navigator.loadUrl(s.currentUrl)
        }
        AppToastHost.showToast(applicationContext.getString(R.string.browser_renderer_recovered))
    }

    fun onSslErrorReceived(prompt: SslErrorPrompt) {
        _state.value.pendingSslError?.handler?.cancel()
        _state.update { it.copy(pendingSslError = prompt) }
    }

    fun resolveSslError(proceed: Boolean) {
        val current = _state.value.pendingSslError ?: return
        _state.update { it.copy(pendingSslError = null) }
        if (proceed) current.handler.proceed() else current.handler.cancel()
    }

    fun onHttpAuthRequested(prompt: HttpAuthPrompt) {
        _state.value.pendingHttpAuth?.handler?.cancel()
        _state.update { it.copy(pendingHttpAuth = prompt) }
    }

    fun resolveHttpAuth(username: String?, password: String?) {
        val current = _state.value.pendingHttpAuth ?: return
        _state.update { it.copy(pendingHttpAuth = null) }
        if (username != null && password != null) {
            current.handler.proceed(username, password)
        } else {
            current.handler.cancel()
        }
    }

    fun onJsDialogRequested(prompt: JsDialogPrompt): Boolean {
        if (suppressJsDialogsForPage) {
            prompt.result?.cancel()
            prompt.promptResult?.cancel()
            return true
        }
        jsDialogCountForPage++
        _state.value.pendingJsDialog?.let { old ->
            old.result?.cancel()
            old.promptResult?.cancel()
        }
        _state.update {
            it.copy(
                pendingJsDialog = prompt.copy(showSuppressOption = jsDialogCountForPage >= 2)
            )
        }
        return true
    }

    fun resolveJsDialog(confirm: Boolean, promptInput: String = "", suppressMore: Boolean = false) {
        val current = _state.value.pendingJsDialog ?: return
        if (suppressMore) suppressJsDialogsForPage = true
        _state.update { it.copy(pendingJsDialog = null) }
        when (current.type) {
            JsDialogType.PROMPT -> {
                if (confirm) current.promptResult?.confirm(promptInput) else current.promptResult?.cancel()
            }
            else -> {
                if (confirm) current.result?.confirm() else current.result?.cancel()
            }
        }
    }

    fun onSitePermissionRequested(prompt: SitePermissionPrompt) {
        _state.update { it.copy(pendingPermission = prompt) }
    }

    fun resolveSitePermission(allow: Boolean, rememberForSite: Boolean) {
        val current = _state.value.pendingPermission ?: return
        _state.update { it.copy(pendingPermission = null) }
        current.geoCallback?.invoke(current.origin, allow, rememberForSite)
        current.webPermissionRequest?.let { req ->
            if (allow) req.grant(req.resources) else req.deny()
        }
        if (rememberForSite && current.host.isNotBlank()) {
            updateSiteOverride(current.host) { prev ->
                when (current.kind) {
                    SitePermissionKind.GEOLOCATION -> prev.copy(allowLocation = allow)
                    SitePermissionKind.CAMERA,
                    SitePermissionKind.MICROPHONE,
                    SitePermissionKind.CAMERA_AND_MIC -> prev.copy(allowCameraMic = allow)
                    SitePermissionKind.PROTECTED_MEDIA -> prev
                }
            }
        }
    }

    fun onHitTestTarget(target: WebHitTestTarget?) {
        _state.update { it.copy(hitTestTarget = target) }
    }

    fun setFullscreenVideo(active: Boolean) {
        _state.update { it.copy(isFullscreenVideo = active) }
    }

    fun recordConsoleLog(entry: ConsoleLogEntry) {
        _state.update { s ->
            val next = (s.consoleLogs + entry).takeLast(MAX_CONSOLE_LOGS)
            s.copy(consoleLogs = next)
        }
    }

    fun clearConsoleLogs() {
        _state.update { it.copy(consoleLogs = emptyList()) }
    }

    // ── 下载与离线归档 ───────────────────────────────────────────────────

    fun enqueueDownload(
        url: String,
        userAgent: String?,
        contentDisposition: String?,
        mimeType: String?,
        contentLength: Long,
    ) {
        if (url.startsWith("data:", ignoreCase = true)) {
            saveDataOrBlobDownload(url, contentDisposition, mimeType)
            return
        }
        if (url.startsWith("blob:", ignoreCase = true)) {
            val guessed = android.webkit.URLUtil.guessFileName(url, contentDisposition, mimeType)
            navigator.evaluateJavascript(
                BrowserScripts.buildBlobFetchScript(url, guessed, mimeType.orEmpty())
            ) {}
            return
        }
        // WebView.settings.userAgentString 只能在主线程读取，不能放进 ioDispatcher 协程
        val effectiveUserAgent = userAgent ?: getActiveUserAgent()
        componentScope.launch(ioDispatcher) {
            val item = downloadManager.enqueueHttpDownload(
                url = url,
                userAgent = effectiveUserAgent,
                contentDisposition = contentDisposition,
                mimeType = mimeType,
                contentLength = contentLength,
            )
            withContext(uiDispatcher) {
                if (item != null) {
                    recordDownloadItem(item)
                    AppToastHost.showToast(
                        applicationContext.getString(R.string.browser_download_started, item.fileName)
                    )
                } else {
                    AppToastHost.showToast(applicationContext.getString(R.string.browser_download_failed))
                }
            }
        }
    }

    fun saveDataOrBlobDownload(dataUri: String, suggestedName: String?, mimeType: String?) {
        componentScope.launch(ioDispatcher) {
            val item = downloadManager.saveDataUriToWorkspace(dataUri, suggestedName, mimeType)
            withContext(uiDispatcher) {
                if (item != null) {
                    recordDownloadItem(item)
                    AppToastHost.showToast(
                        applicationContext.getString(R.string.browser_download_saved, item.fileName)
                    )
                } else {
                    AppToastHost.showToast(applicationContext.getString(R.string.browser_download_failed))
                }
            }
        }
    }

    fun removeDownloadItem(id: String) {
        val next = _state.value.downloads.filterNot { it.id == id }
        _state.update { it.copy(downloads = next) }
        repository.saveDownloads(next)
    }

    fun clearDownloads() {
        _state.update { it.copy(downloads = emptyList()) }
        repository.saveDownloads(emptyList())
    }

    private fun recordDownloadItem(item: BrowserDownloadItem) {
        val next = (listOf(item) + _state.value.downloads).take(BrowserRepository.DEFAULT_MAX_DOWNLOADS)
        _state.update { it.copy(downloads = next) }
        repository.saveDownloads(next)
    }

    fun saveOfflineMhtmlArchive() {
        val s = _state.value
        if (s.isHomePage) return
        val target = downloadManager.resolveUniqueFile(
            downloadManager.archivesDir(),
            "${getExportFileName()}.mht",
        )
        navigator.saveWebArchive(target) { savedPath ->
            if (!savedPath.isNullOrBlank()) {
                val f = File(savedPath)
                recordDownloadItem(
                    BrowserDownloadItem(
                        id = uuid(),
                        fileName = f.name,
                        url = s.currentUrl,
                        mimeType = "multipart/related",
                        filePath = f.absolutePath,
                        sizeBytes = f.length(),
                        status = DownloadStatus.COMPLETED,
                    )
                )
                playSound(BrowserSoundCue.SHUTTER)
                AppToastHost.showToast(
                    applicationContext.getString(R.string.browser_archive_saved, f.name)
                )
            } else {
                AppToastHost.showToast(applicationContext.getString(R.string.browser_download_failed))
            }
        }
    }

    fun fetchWebImageForTool(imageUrl: String, onReady: (Uri?) -> Unit) {
        // WebView.settings.userAgentString 只能在主线程读取，不能放进 ioDispatcher 协程
        val effectiveUserAgent = getActiveUserAgent()
        componentScope.launch(ioDispatcher) {
            val file = downloadManager.fetchImageToStaging(imageUrl, effectiveUserAgent)
            val uri = file?.let { f ->
                runCatching {
                    FileProvider.getUriForFile(
                        applicationContext,
                        "${applicationContext.packageName}.fileprovider",
                        f,
                    )
                }.getOrElse { Uri.fromFile(f) }
            }
            withContext(uiDispatcher) { onReady(uri) }
        }
    }

    // ── 外部协议唤端 ────────────────────────────────────────────────────

    fun onExternalAppLinkIntercepted(request: ExternalAppRequest) {
        val scheme = request.scheme.lowercase()
        if (scheme in dismissedExternalSchemesForPage) return
        val current = _state.value.pendingExternalAppRequest
        if (current != null && current.scheme.equals(scheme, ignoreCase = true)) return
        _state.update { it.copy(pendingExternalAppRequest = request) }
    }

    fun confirmOpenExternalApp(context: Context) {
        val request = _state.value.pendingExternalAppRequest ?: return
        _state.update { it.copy(pendingExternalAppRequest = null) }
        val launched = ExternalAppInterceptor.launch(context, request)
        if (!launched) {
            val fallback = request.fallbackUrl
            if (!fallback.isNullOrBlank()) {
                loadUrl(fallback)
            } else {
                AppToastHost.showToast(
                    applicationContext.getString(R.string.browser_external_app_not_installed)
                )
            }
        }
    }

    fun dismissExternalAppPrompt(rememberForPage: Boolean = true) {
        val current = _state.value.pendingExternalAppRequest ?: return
        if (rememberForPage) {
            dismissedExternalSchemesForPage.add(current.scheme.lowercase())
        }
        _state.update { it.copy(pendingExternalAppRequest = null) }
    }

    fun onPageCommitVisible(url: String?) {
        if (!url.isNullOrBlank() && url != "about:blank") {
            playSound(BrowserSoundCue.PAGE_SETTLED)
        }
    }

    fun onPageFinished(url: String?, title: String?) {
        _state.update {
            it.copy(
                isLoading = false,
                progress = 1f,
                currentUrl = url ?: it.currentUrl,
                currentTitle = title?.takeIf { t -> t.isNotBlank() } ?: it.currentTitle,
                currentFaviconUrl = it.currentFaviconUrl.ifBlank { url?.toFaviconUrl().orEmpty() },
            )
        }
        applyNavigatorSettings()
        url?.let { u ->
            if (u.isNotBlank() && u != "about:blank") {
                updateActiveTabUrl(u, _state.value.currentFaviconUrl.ifBlank { u.toFaviconUrl() })
                if (!_state.value.settings.enablePrivacyMode && isWebUrl(u)) {
                    recordHistory(u, title ?: "")
                }
                captureActiveTabThumbnail()
            }
        }
    }

    fun onProgressChanged(progress: Int) {
        _state.update {
            it.copy(progress = progress / 100f, isLoading = progress < 100)
        }
    }

    fun onNavigationStateChanged(canGoBack: Boolean, canGoForward: Boolean) {
        _state.update { it.copy(canGoBack = canGoBack, canGoForward = canGoForward) }
    }

    // ── 标签管理（真 LRU 多标签） ───────────────────────────────────────

    override fun addTab(url: String, title: String): String {
        return addTabInternal(url = url, title = title, switchToNew = true)
    }

    fun openInBackgroundTab(url: String, title: String = "") {
        addTabInternal(url = url, title = title, switchToNew = false)
        AppToastHost.showToast(applicationContext.getString(R.string.browser_opened_in_background))
    }

    private fun addTabInternal(url: String, title: String, switchToNew: Boolean): String {
        if (switchToNew) {
            captureActiveTabThumbnail()
            dismissedExternalSchemesForPage.clear()
        }
        if (url.isBlank() && switchToNew) {
            val existingBlank = _state.value.tabs.firstOrNull { it.isBlankTab }
            if (existingBlank != null) {
                _state.update { s ->
                    s.copy(
                        tabs = s.tabs.map { it.copy(isActive = it.id == existingBlank.id) },
                        activeTabId = existingBlank.id,
                        currentUrl = "",
                        currentTitle = "",
                        currentFaviconUrl = "",
                        canGoBack = false,
                        canGoForward = false,
                        isReaderModeActive = false,
                        readerArticle = null,
                        findInPage = FindInPageState(),
                        pendingExternalAppRequest = null,
                        pageError = null,
                        selectedPage = BrowserState.BrowserPage.Home,
                    )
                }
                persistTabs()
                return existingBlank.id
            }
        }
        val id = uuid()
        val newTab = BrowserTab(
            id = id,
            url = url,
            title = title.ifEmpty { url.extractDisplayHost().ifBlank { url } },
            favicon = if (url.isNotBlank()) url.toFaviconUrl() else "",
            isActive = switchToNew,
        )
        _state.update { s ->
            if (switchToNew) {
                s.copy(
                    tabs = s.tabs.map { it.copy(isActive = false) } + newTab,
                    activeTabId = id,
                    currentUrl = url,
                    currentTitle = newTab.title,
                    currentFaviconUrl = newTab.favicon,
                    canGoBack = false,
                    canGoForward = false,
                    isReaderModeActive = false,
                    readerArticle = null,
                    findInPage = FindInPageState(),
                    pendingExternalAppRequest = null,
                    pageError = null,
                    blockedAdsCount = 0,
                    selectedPage = BrowserState.BrowserPage.Home,
                )
            } else {
                s.copy(tabs = s.tabs + newTab)
            }
        }
        playSound(BrowserSoundCue.TAB_OPEN)
        persistTabs()
        return id
    }

    override fun closeTab(tabId: String) {
        val currentTabs = _state.value.tabs.toMutableList()
        val index = currentTabs.indexOfFirst { it.id == tabId }
        if (index == -1) return
        val removed = currentTabs.removeAt(index)
        tabWebViewPool.closeTab(tabId)
        playSound(BrowserSoundCue.TAB_CLOSE)

        val wasActive = _state.value.activeTabId == tabId
        var newActiveId: String? = _state.value.activeTabId
        var newUrl = _state.value.currentUrl
        var newTitle = _state.value.currentTitle

        if (currentTabs.isEmpty()) {
            val fresh = BrowserTab(id = uuid(), isActive = true)
            currentTabs.add(fresh)
            newActiveId = fresh.id
            newUrl = ""
            newTitle = ""
        } else if (wasActive) {
            val newIndex = index.coerceAtMost(currentTabs.lastIndex)
            currentTabs[newIndex] = currentTabs[newIndex].copy(isActive = true)
            newActiveId = currentTabs[newIndex].id
            newUrl = currentTabs[newIndex].url
            newTitle = currentTabs[newIndex].title
        }

        _state.update {
            it.copy(
                tabs = currentTabs,
                activeTabId = newActiveId,
                currentUrl = newUrl,
                currentTitle = newTitle,
                currentFaviconUrl = if (newUrl.isNotBlank()) newUrl.toFaviconUrl() else "",
                lastClosedTab = removed.takeIf { t -> !t.isBlankTab },
                isReaderModeActive = false,
                readerArticle = null,
                pendingExternalAppRequest = null,
                pageError = null,
            )
        }
        persistTabs()
    }

    fun undoCloseTab() {
        val closed = _state.value.lastClosedTab ?: return
        val restored = closed.copy(isActive = true)
        _state.update { s ->
            s.copy(
                tabs = s.tabs.map { it.copy(isActive = false) } + restored,
                activeTabId = restored.id,
                currentUrl = restored.url,
                currentTitle = restored.title,
                currentFaviconUrl = restored.favicon.ifEmpty { restored.url.toFaviconUrl() },
                lastClosedTab = null,
                pageError = null,
            )
        }
        playSound(BrowserSoundCue.TAB_UNDO)
        persistTabs()
    }

    fun dismissUndoBanner() {
        val old = _state.value.lastClosedTab ?: return
        thumbnailStore.remove(old.id)
        _state.update { it.copy(lastClosedTab = null) }
    }

    override fun switchTab(tabId: String) {
        if (_state.value.activeTabId == tabId) return
        captureActiveTabThumbnail()
        dismissedExternalSchemesForPage.clear()
        jsDialogCountForPage = 0
        suppressJsDialogsForPage = false

        val tab = _state.value.tabs.find { it.id == tabId } ?: return
        _state.update { s ->
            s.copy(
                tabs = s.tabs.map { it.copy(isActive = it.id == tabId) },
                activeTabId = tabId,
                currentUrl = tab.url,
                currentTitle = tab.title,
                currentFaviconUrl = tab.favicon.ifEmpty { tab.url.toFaviconUrl() },
                isReaderModeActive = false,
                readerArticle = null,
                findInPage = FindInPageState(),
                pendingExternalAppRequest = null,
                pageError = null,
                blockedAdsCount = 0,
            )
        }
        playSound(BrowserSoundCue.TAB_TICK)
        persistTabs()
    }

    fun switchAdjacentTab(delta: Int): Boolean {
        val tabs = _state.value.openedTabs
        if (tabs.size <= 1) return false
        val idx = tabs.indexOfFirst { it.id == _state.value.activeTabId }.coerceAtLeast(0)
        val nextIdx = (idx + delta).coerceIn(0, tabs.lastIndex)
        if (nextIdx == idx) return false
        switchTab(tabs[nextIdx].id)
        return true
    }

    fun closeAllTabs() {
        _state.value.tabs.forEach { tabWebViewPool.closeTab(it.id) }
        val defaultTab = BrowserTab(id = uuid(), isActive = true)
        thumbnailStore.retainOnly(setOf(defaultTab.id))
        playSound(BrowserSoundCue.TAB_CLOSE)
        _state.update {
            it.copy(
                tabs = listOf(defaultTab),
                activeTabId = defaultTab.id,
                currentUrl = "",
                currentTitle = "",
                currentFaviconUrl = "",
                canGoBack = false,
                canGoForward = false,
                lastClosedTab = null,
                isReaderModeActive = false,
                readerArticle = null,
                pendingExternalAppRequest = null,
                pageError = null,
                thumbnailRevision = thumbnailStore.revision,
            )
        }
        persistTabs()
    }

    // ── 阅读模式 / 查找 / 快捷切换 ───────────────────────────────────────

    fun toggleReaderMode() {
        val s = _state.value
        if (s.isHomePage) return
        if (s.isReaderModeActive) {
            playSound(BrowserSoundCue.READER_TOGGLE)
            _state.update { it.copy(isReaderModeActive = false, isReaderLoading = false) }
            return
        }
        if (s.readerArticle != null) {
            playSound(BrowserSoundCue.READER_TOGGLE)
            _state.update { it.copy(isReaderModeActive = true) }
            return
        }
        _state.update { it.copy(isReaderLoading = true) }
        navigator.evaluateJavascript(BrowserReaderExtractor.extractionScript) { raw ->
            val article = BrowserReaderExtractor.parseResult(raw)
            if (article != null) {
                playSound(BrowserSoundCue.READER_TOGGLE)
                _state.update {
                    it.copy(
                        isReaderLoading = false,
                        isReaderModeActive = true,
                        readerArticle = article,
                    )
                }
            } else {
                _state.update { it.copy(isReaderLoading = false) }
                AppToastHost.showToast(applicationContext.getString(R.string.browser_reader_unavailable))
            }
        }
    }

    fun updateReaderTheme(theme: ReaderTheme) {
        updateSettings(_state.value.settings.copy(readerTheme = theme))
    }

    fun updateReaderFontScale(scale: Float) {
        updateSettings(_state.value.settings.copy(readerFontScale = scale.coerceIn(0.85f, 1.55f)))
    }

    fun toggleFindInPage() {
        val currentlyActive = _state.value.findInPage.isActive
        if (currentlyActive) {
            navigator.clearFindMatches()
            _state.update { it.copy(findInPage = FindInPageState()) }
        } else {
            _state.update { it.copy(findInPage = FindInPageState(isActive = true)) }
        }
    }

    fun updateFindQuery(query: String) {
        _state.update { it.copy(findInPage = it.findInPage.copy(query = query)) }
        navigator.findAllAsync(query) { ordinal, total ->
            _state.update {
                it.copy(
                    findInPage = it.findInPage.copy(
                        activeMatchOrdinal = ordinal,
                        totalMatches = total,
                    )
                )
            }
        }
    }

    fun findNextMatch(forward: Boolean) {
        navigator.findNext(forward)
    }

    fun toggleDesktopSite() {
        val next = !_state.value.isDesktopSiteOverride
        _state.update { it.copy(isDesktopSiteOverride = next) }
        applyNavigatorSettings()
        if (!_state.value.isHomePage) {
            navigator.reload()
        }
    }

    fun togglePrivacyMode() {
        val s = _state.value
        val next = !s.settings.enablePrivacyMode
        playSound(BrowserSoundCue.PRIVACY_TOGGLE)
        dismissedExternalSchemesForPage.clear()
        jsDialogCountForPage = 0
        suppressJsDialogsForPage = false

        if (next) {
            // 进入无痕：先持久化并快照当前普通会话，再切入全新隔离内存无痕标签
            persistTabs()
            savedNormalSession = SavedTabSession(
                tabs = s.tabs,
                activeTabId = s.activeTabId,
                currentUrl = s.currentUrl,
                currentTitle = s.currentTitle,
                currentFaviconUrl = s.currentFaviconUrl,
            )
            val privateTab = BrowserTab(id = uuid(), isActive = true)
            _state.update {
                it.copy(
                    tabs = listOf(privateTab),
                    activeTabId = privateTab.id,
                    currentUrl = "",
                    currentTitle = "",
                    currentFaviconUrl = "",
                    canGoBack = false,
                    canGoForward = false,
                    viewingBookmark = null,
                    isReaderModeActive = false,
                    readerArticle = null,
                    findInPage = FindInPageState(),
                    pendingExternalAppRequest = null,
                    pageError = null,
                    blockedAdsCount = 0,
                    selectedPage = BrowserState.BrowserPage.Home,
                )
            }
        } else {
            // 退出无痕：销毁独立 Profile，完整恢复进入无痕前的普通会话与当前 URL
            tabWebViewPool.destroyPrivateSession()
            val restored = savedNormalSession ?: run {
                val persisted = if (hostMode == BrowserHostMode.TAB) repository.loadTabs() else emptyList()
                val active = persisted.find { it.isActive } ?: persisted.firstOrNull()
                if (active != null) {
                    SavedTabSession(
                        tabs = persisted,
                        activeTabId = active.id,
                        currentUrl = active.url,
                        currentTitle = active.title,
                        currentFaviconUrl = active.favicon,
                    )
                } else {
                    val fresh = BrowserTab(id = uuid(), isActive = true)
                    SavedTabSession(listOf(fresh), fresh.id, "", "", "")
                }
            }
            savedNormalSession = null
            _state.update {
                it.copy(
                    tabs = restored.tabs,
                    activeTabId = restored.activeTabId,
                    currentUrl = restored.currentUrl,
                    currentTitle = restored.currentTitle,
                    currentFaviconUrl = restored.currentFaviconUrl,
                    viewingBookmark = null,
                    isReaderModeActive = false,
                    readerArticle = null,
                    findInPage = FindInPageState(),
                    pendingExternalAppRequest = null,
                    pageError = null,
                    blockedAdsCount = 0,
                    selectedPage = BrowserState.BrowserPage.Home,
                )
            }
        }
        updateSettings(s.settings.copy(enablePrivacyMode = next))
    }

    /**
     * 当 LRU 池复用到已加载的活体 WebView（如切标签或退出无痕恢复普通标签）时，
     * 将 WebView 真实 URL / 标题 / 导航栈回写到 state，保证地址栏与页面信息面板严格同步。
     */
    fun syncFromLiveWebView(
        liveUrl: String?,
        liveTitle: String?,
        canGoBack: Boolean,
        canGoForward: Boolean,
    ) {
        val cleanUrl = liveUrl?.takeIf { it.isNotBlank() && it != "about:blank" }
        _state.update { s ->
            val targetUrl = cleanUrl ?: s.currentUrl
            val targetTitle = liveTitle?.takeIf { it.isNotBlank() && it != "about:blank" } ?: s.currentTitle
            s.copy(
                currentUrl = targetUrl,
                currentTitle = targetTitle,
                currentFaviconUrl = if (targetUrl.isNotBlank()) {
                    s.currentFaviconUrl.ifBlank { targetUrl.toFaviconUrl() }
                } else "",
                canGoBack = canGoBack,
                canGoForward = canGoForward,
                isLoading = false,
                progress = 1f,
            )
        }
    }

    fun setMoreMenuStyle(style: MoreMenuStyle) {
        val s = _state.value.settings
        if (s.moreMenuStyle == style) return
        playSound(BrowserSoundCue.TAP)
        updateSettings(s.copy(moreMenuStyle = style))
    }

    fun toggleForceDarkWeb() {
        val s = _state.value.settings
        updateSettings(s.copy(forceDarkWebContent = !s.forceDarkWebContent))
    }

    fun toggleTabViewMode() {
        val s = _state.value.settings
        val next = if (s.tabViewMode == TabViewMode.DECK_3D) TabViewMode.GRID else TabViewMode.DECK_3D
        playSound(BrowserSoundCue.TAP)
        updateSettings(s.copy(tabViewMode = next))
    }

    fun togglePadSidebar() {
        playSound(BrowserSoundCue.TAP)
        _state.update { it.copy(isPadSidebarOpen = !it.isPadSidebarOpen) }
    }

    fun setPadSidebarOpen(open: Boolean) {
        _state.update { it.copy(isPadSidebarOpen = open) }
    }

    // ── 单站设置与数据清理 ──────────────────────────────────────────────

    fun updateSiteOverride(host: String, transform: (SiteOverride) -> SiteOverride) {
        val key = host.lowercase().trim()
        if (key.isBlank()) return
        val currentMap = _state.value.siteOverrides.toMutableMap()
        val updated = transform(currentMap[key] ?: SiteOverride(host = key))
        if (updated.isEmpty) currentMap.remove(key) else currentMap[key] = updated
        _state.update { it.copy(siteOverrides = currentMap) }
        repository.saveSiteOverrides(currentMap)
        applyNavigatorSettings()
    }

    fun clearCurrentSiteData() {
        val s = _state.value
        val host = s.currentHost
        if (host.isBlank()) return
        tabWebViewPool.clearSiteDataForHost(host, s.currentUrl)
        AppToastHost.showToast(applicationContext.getString(R.string.browser_site_data_cleared, host))
    }

    fun clearBrowsingData(options: ClearDataOptions) {
        if (options.history) clearHistory()
        if (options.cache || options.cookiesAndSiteData) {
            tabWebViewPool.clearAllBrowserStorage(
                clearCache = options.cache,
                clearCookiesAndSiteData = options.cookiesAndSiteData,
            )
            if (options.cache) navigator.clearCache()
        }
        if (options.sitePermissions) {
            val cleaned = _state.value.siteOverrides.mapValues { (_, ov) ->
                ov.copy(allowLocation = null, allowCameraMic = null)
            }.filterValues { !it.isEmpty }
            _state.update { it.copy(siteOverrides = cleaned) }
            repository.saveSiteOverrides(cleaned)
        }
        AppToastHost.showToast(applicationContext.getString(R.string.browser_data_cleared_done))
    }

    // ── 自定义搜索引擎 & 起始页九宫格 ───────────────────────────────────

    fun addCustomSearchEngine(name: String, searchUrlTemplate: String) {
        val cleanName = name.trim()
        val cleanUrl = searchUrlTemplate.trim()
        if (cleanName.isBlank() || cleanUrl.isBlank()) return
        val normalizedTemplate = if (cleanUrl.contains("://")) cleanUrl else "https://$cleanUrl"
        val home = runCatching {
            val parsed = java.net.URL(normalizedTemplate)
            "${parsed.protocol}://${parsed.host}"
        }.getOrDefault(normalizedTemplate)
        val entry = SearchEngine(cleanName, normalizedTemplate, home, isCustom = true)
        val s = _state.value.settings
        val list = s.customSearchEngines.filterNot { it.name.equals(cleanName, ignoreCase = true) } + entry
        updateSettings(s.copy(customSearchEngines = list, searchEngineName = cleanName))
    }

    fun removeCustomSearchEngine(name: String) {
        val s = _state.value.settings
        val list = s.customSearchEngines.filterNot { it.name == name }
        val nextSelected = if (s.searchEngineName == name) SearchEngine.GOOGLE.name else s.searchEngineName
        updateSettings(s.copy(customSearchEngines = list, searchEngineName = nextSelected))
    }

    fun saveCustomSpeedDials(items: List<CustomSpeedDialItem>?) {
        _state.update { it.copy(customSpeedDials = items) }
        repository.saveCustomSpeedDials(items)
    }

    fun pinCurrentPageToHome(defaultLocaleSites: List<CustomSpeedDialItem>) {
        val s = _state.value
        if (s.isHomePage || s.currentUrl.isBlank()) return
        val base = (s.customSpeedDials ?: defaultLocaleSites).toMutableList()
        if (base.any { it.url.canonicalHistoryKey() == s.currentUrl.canonicalHistoryKey() }) {
            AppToastHost.showToast(applicationContext.getString(R.string.browser_already_pinned))
            return
        }
        base.add(
            CustomSpeedDialItem(
                id = uuid(),
                title = s.currentTitle.ifBlank { s.currentUrl.extractDisplayHost() },
                url = s.currentUrl,
                faviconUrl = s.currentFaviconUrl.ifBlank { s.currentUrl.toFaviconUrl() },
            )
        )
        saveCustomSpeedDials(base)
        AppToastHost.showToast(applicationContext.getString(R.string.browser_pinned_to_home))
    }

    // ── 书签 CRUD & HTML 导入导出 ───────────────────────────────────────

    fun toggleBookmark() {
        val url = _state.value.currentUrl
        if (url.isEmpty()) return
        val title = _state.value.currentTitle.ifEmpty { url }
        componentScope.launch(ioDispatcher) {
            if (bookmarkService.findByUrl(url) != null) {
                bookmarkService.removeByUrl(url)
                playSound(BrowserSoundCue.BOOKMARK_REMOVE)
            } else {
                bookmarkService.saveBookmark(url, title)
                playSound(BrowserSoundCue.BOOKMARK_ADD)
            }
        }
    }

    fun addBookmark(url: String, title: String, folderId: String = "") {
        if (url.isEmpty()) return
        componentScope.launch(ioDispatcher) {
            bookmarkService.saveBookmark(
                url = url,
                title = title.ifEmpty { url },
                categoryId = folderId.toLongOrNull(),
            )
        }
    }

    fun removeBookmark(bookmarkId: String) {
        val itemId = bookmarkId.toLongOrNull() ?: return
        componentScope.launch(ioDispatcher) {
            bookmarkService.removeBookmark(itemId)
        }
    }

    fun addBookmarkFolder(name: String) {
        if (name.isBlank()) return
        componentScope.launch(ioDispatcher) {
            bookmarkService.createCategory(name)
        }
    }

    fun renameBookmarkFolder(folderId: String, newName: String) {
        val categoryId = folderId.toLongOrNull() ?: return
        componentScope.launch(ioDispatcher) {
            bookmarkService.renameCategory(categoryId, newName)
        }
    }

    fun deleteBookmarkFolder(folderId: String) {
        val categoryId = folderId.toLongOrNull() ?: return
        componentScope.launch(ioDispatcher) {
            bookmarkService.deleteCategory(categoryId)
        }
    }

    fun exportBookmarksHtml(targetUri: Uri) {
        val s = _state.value
        val uncategorized = applicationContext.getString(R.string.browser_uncategorized)
        componentScope.launch(ioDispatcher) {
            val html = BookmarkHtmlCodec.exportToHtml(s.bookmarks, s.bookmarkFolders, uncategorized)
            val result = fileController.writeBytes(targetUri.toString()) {
                it.writeBytes(html.toByteArray(Charsets.UTF_8))
            }
            withContext(uiDispatcher) {
                if (result is SaveResult.Success) {
                    AppToastHost.showToast(
                        applicationContext.getString(R.string.browser_bookmarks_exported, s.bookmarks.size)
                    )
                } else {
                    AppToastHost.showToast(applicationContext.getString(R.string.browser_download_failed))
                }
            }
        }
    }

    fun importBookmarksHtml(sourceUri: Uri) {
        componentScope.launch(ioDispatcher) {
            val raw = runCatching {
                applicationContext.contentResolver.openInputStream(sourceUri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull().orEmpty()
            val imported = BookmarkHtmlCodec.importFromHtml(raw)
            var count = 0
            imported.forEach { entry ->
                if (bookmarkService.findByUrl(entry.url) == null) {
                    bookmarkService.saveBookmark(url = entry.url, title = entry.title)
                    count++
                }
            }
            withContext(uiDispatcher) {
                AppToastHost.showToast(
                    applicationContext.getString(R.string.browser_bookmarks_imported, count)
                )
            }
        }
    }

    fun clearHistory() {
        repository.clearHistory()
        _state.update { it.copy(history = emptyList()) }
    }

    fun removeHistoryItem(historyId: String) {
        _state.update { it.copy(history = it.history.filter { h -> h.id != historyId }) }
        repository.saveHistory(_state.value.history)
    }

    fun updateSettings(newSettings: BrowserSettings) {
        val prev = _state.value.settings
        _state.update { it.copy(settings = newSettings) }
        repository.saveSettings(newSettings)
        setSoundEnabled(newSettings.enableSoundEffects)
        tabWebViewPool.updateLimits(isWideLayoutCache, newSettings.allowBackgroundMediaPlay)
        applyNavigatorSettings()
        if (prev.forceEnableZoom != newSettings.forceEnableZoom ||
            prev.unlockCopyPaste != newSettings.unlockCopyPaste ||
            prev.desktopModeOnTablet != newSettings.desktopModeOnTablet ||
            prev.userAgentPresetId != newSettings.userAgentPresetId ||
            prev.customUserAgent != newSettings.customUserAgent ||
            prev.enableJavaScript != newSettings.enableJavaScript ||
            prev.imageLoadingPolicy != newSettings.imageLoadingPolicy
        ) {
            if (!_state.value.isHomePage) {
                navigator.reload()
            }
        }
    }

    fun exportPdf(context: Context) {
        val jobName = getExportFileName()
        val printAdapter = navigator.createPrintDocumentAdapter(jobName) ?: return
        val printManager = context.getSystemService(Context.PRINT_SERVICE)
            as? android.print.PrintManager ?: return
        printManager.print(
            jobName,
            printAdapter,
            android.print.PrintAttributes.Builder()
                .setMediaSize(android.print.PrintAttributes.MediaSize.ISO_A4)
                .setResolution(android.print.PrintAttributes.Resolution("pdf", "pdf", 600, 600))
                .setMinMargins(android.print.PrintAttributes.Margins.NO_MARGINS)
                .build()
        )
    }

    fun sharePage() {
        componentScope.launch {
            val bitmap = navigator.captureBitmap()
            if (bitmap == null) {
                withContext(uiDispatcher) {
                    AppToastHost.showToast(
                        applicationContext.getString(R.string.browser_share_unavailable)
                    )
                }
                return@launch
            }
            val imageInfo = ImageInfo(
                width = bitmap.width,
                height = bitmap.height,
                imageFormat = ImageFormat.Png.Lossless,
            )
            val shared = runCatching {
                val cachedUri = shareProvider.cacheImage(
                    image = bitmap,
                    imageInfo = imageInfo,
                    filename = getExportFileName() + ".png",
                ) ?: return@runCatching false
                shareProvider.shareUri(
                    uri = cachedUri,
                    type = imageInfo.imageFormat.mimeType,
                    onComplete = {},
                )
                true
            }.getOrElse { false }
            bitmap.recycle()
            withContext(uiDispatcher) {
                AppToastHost.showToast(
                    applicationContext.getString(
                        if (shared) R.string.browser_shared else R.string.browser_share_unavailable
                    )
                )
            }
        }
    }

    fun savePngFile(fileUri: Uri, onResult: (SaveResult) -> Unit) {
        componentScope.launch {
            val bitmap = navigator.captureBitmap()
            val result = withContext(defaultDispatcher) {
                runCatching {
                    if (bitmap != null) {
                        fileController.writeBytes(
                            uri = fileUri.toString(),
                            block = { it.writeBytes(ImageUtils.bitmapToByteArray(bitmap)) }
                        )
                    } else {
                        SaveResult.Error.Exception(Exception("WebView not available"))
                    }
                }.getOrElse { SaveResult.Error.Exception(it) }
            }
            withContext(uiDispatcher) { onResult(result) }
        }
    }

    fun getExportFileName(): String {
        val timestamp = SimpleDateFormat("yyyyMMdd_HH", Locale.getDefault()).format(Date())
        val pageTitle = _state.value.currentTitle.takeIf { it.isNotEmpty() }
            ?: _state.value.currentUrl.takeIf { it.isNotEmpty() }
            ?: "untitled"
        val sanitized = pageTitle.take(20).replace("[\\\\/:*?\"<>|]".toRegex(), "_")
        return "${sanitized}_$timestamp"
    }

    fun clearCache() {
        tabWebViewPool.clearAllBrowserStorage(clearCache = true, clearCookiesAndSiteData = true)
        navigator.clearCache()
    }

    fun clearAllData() {
        tabWebViewPool.clearAllBrowserStorage(clearCache = true, clearCookiesAndSiteData = true)
        navigator.clearCache()
        repository.clearAll()
        val defaultTab = BrowserTab(id = uuid(), isActive = true)
        _state.update {
            it.copy(
                tabs = listOf(defaultTab),
                activeTabId = defaultTab.id,
                history = emptyList(),
                settings = BrowserSettings(),
                siteOverrides = emptyMap(),
                currentUrl = "",
                currentTitle = "",
                currentFaviconUrl = "",
                canGoBack = false,
                canGoForward = false
            )
        }
    }

    private fun updateActiveTabUrl(url: String, favicon: String = "") {
        val activeId = _state.value.activeTabId ?: return
        _state.update { s ->
            s.copy(tabs = s.tabs.map {
                if (it.id == activeId) {
                    it.copy(
                        url = url,
                        title = s.currentTitle.ifEmpty { it.title },
                        favicon = favicon.ifEmpty { it.favicon }
                    )
                } else it
            })
        }
        persistTabs()
    }

    private fun updateActiveTabTitle(title: String) {
        val activeId = _state.value.activeTabId ?: return
        _state.update { s ->
            s.copy(tabs = s.tabs.map { if (it.id == activeId) it.copy(title = title) else it })
        }
        persistTabs()
    }

    private fun recordHistory(url: String, title: String) {
        val item = HistoryItem(
            id = uuid(),
            url = url,
            title = title.ifEmpty { url },
            favicon = _state.value.currentFaviconUrl.ifBlank { url.toFaviconUrl() }
        )
        repository.addHistory(item)
        _state.update { it.copy(history = repository.loadHistory()) }
    }

    private fun persistTabs() {
        if (hostMode == BrowserHostMode.TAB && !_state.value.settings.enablePrivacyMode) {
            repository.saveTabs(_state.value.tabs)
        }
    }

    private fun uuid(): String = UUID.randomUUID().toString()

    // ===== BrowserController 实现 =====

    override fun getCurrentUrl(): String = _state.value.currentUrl
    override fun getCurrentTitle(): String = _state.value.currentTitle
    override fun canGoBack(): Boolean = _state.value.canGoBack
    override fun canGoForward(): Boolean = _state.value.canGoForward
    override fun isLoading(): Boolean = _state.value.isLoading

    override fun getTabs(): List<BrowserTabInfo> = _state.value.openedTabs.map { tab ->
        BrowserTabInfo(
            id = tab.id,
            url = tab.url,
            title = tab.title,
            isActive = tab.id == _state.value.activeTabId
        )
    }

    override fun evaluateJavascript(script: String, callback: (String?) -> Unit) {
        navigator.evaluateJavascript(script, callback)
    }

    override suspend fun captureScreenshotBase64(): String? {
        val bitmap = navigator.captureBitmap() ?: return null
        return withContext(defaultDispatcher) {
            runCatching {
                val stream = ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
                Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
            }.getOrNull()
        }
    }

    override suspend fun exportCurrentPage(
        format: BrowserExportFormat,
        fullPage: Boolean,
        fileName: String?,
    ): BrowserExportResult {
        val currentState = _state.value
        if (currentState.isHomePage) {
            return BrowserExportResult.failure(
                format = format,
                message = applicationContext.getString(R.string.browser_share_unavailable),
            )
        }
        val exportDir = File(storageRegistry.dir(StorageDirectory.WORKSPACE_ROOT), "browser_exports").apply {
            mkdirs()
        }
        val baseName = fileName
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.removeSuffix(".${format.extension}")
            ?.removeSuffix(".${format.extension.uppercase()}")
            ?.replace("[\\\\/:*?\"<>|]".toRegex(), "_")
            ?.take(60)
            ?.ifBlank { null }
            ?: getExportFileName()
        val targetFile = resolveUniqueExportFile(exportDir, "$baseName.${format.extension}")
        val pageUrl = currentState.currentUrl
        val pageTitle = currentState.currentTitle.ifBlank { pageUrl.extractDisplayHost() }

        return when (format) {
            BrowserExportFormat.PNG -> {
                val bitmap = (if (fullPage) navigator.captureFullPageBitmap() else navigator.captureBitmap())
                    ?: return BrowserExportResult.failure(
                        format = format,
                        message = applicationContext.getString(R.string.webview_capture_not_ready),
                    )
                val width = bitmap.width
                val height = bitmap.height
                val writeResult = withContext(ioDispatcher) {
                    runCatching {
                        FileOutputStream(targetFile).use { out ->
                            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                                error("Failed to encode PNG bitmap")
                            }
                        }
                    }.also {
                        bitmap.recycle()
                    }
                }
                writeResult.fold(
                    onSuccess = {
                        val fileUri = Uri.fromFile(targetFile).toString()
                        recordBrowserExportLog(
                            format = format,
                            file = targetFile,
                            fileUri = fileUri,
                            pageTitle = pageTitle,
                        )
                        BrowserExportResult(
                            success = true,
                            format = format,
                            filePath = targetFile.absolutePath,
                            fileUri = fileUri,
                            fileName = targetFile.name,
                            sizeBytes = targetFile.length(),
                            url = pageUrl,
                            title = pageTitle,
                            width = width,
                            height = height,
                        )
                    },
                    onFailure = { err ->
                        runCatching { if (targetFile.exists()) targetFile.delete() }.getOrNull()
                        BrowserExportResult.failure(
                            format = format,
                            message = err.message ?: "PNG export failed",
                        )
                    },
                )
            }

            BrowserExportFormat.PDF -> {
                val pdfResult = runCatching {
                    navigator.exportSilentPdf(jobName = baseName, outputFile = targetFile)
                        ?: error(applicationContext.getString(R.string.webview_pdf_export_failed))
                }
                pdfResult.fold(
                    onSuccess = { file ->
                        val fileUri = Uri.fromFile(file).toString()
                        recordBrowserExportLog(
                            format = format,
                            file = file,
                            fileUri = fileUri,
                            pageTitle = pageTitle,
                        )
                        BrowserExportResult(
                            success = true,
                            format = format,
                            filePath = file.absolutePath,
                            fileUri = fileUri,
                            fileName = file.name,
                            sizeBytes = file.length(),
                            url = pageUrl,
                            title = pageTitle,
                        )
                    },
                    onFailure = { err ->
                        runCatching { if (targetFile.exists()) targetFile.delete() }.getOrNull()
                        BrowserExportResult.failure(
                            format = format,
                            message = err.message ?: applicationContext.getString(R.string.webview_pdf_export_failed),
                        )
                    },
                )
            }
        }
    }

    private fun resolveUniqueExportFile(dir: File, fileName: String): File =
        downloadManager.resolveUniqueFile(dir, fileName)

    private suspend fun recordBrowserExportLog(
        format: BrowserExportFormat,
        file: File,
        fileUri: String,
        pageTitle: String,
    ) {
        try {
            val payload = org.json.JSONObject().apply {
                put("fileUri", fileUri)
                put("fileName", file.name)
                put("savePath", file.parentFile?.absolutePath.orEmpty())
                put("format", format.extension)
            }.toString()
            activityLogRecorder.record(
                category = ActivityCategory.FILE_CONVERT,
                title = file.name,
                appTitle = pageTitle.ifBlank { file.name },
                description = applicationContext.getString(
                    if (format == BrowserExportFormat.PDF) R.string.browser_export_pdf else R.string.browser_export_png
                ),
                screenRoute = "web_browser",
                payload = payload,
                thumbnailUri = if (format == BrowserExportFormat.PNG) fileUri else null,
                dedupKey = "browser_export_${format.extension}_${System.currentTimeMillis()}_${file.name.hashCode()}",
            )
        } catch (_: Throwable) {
        }
    }

    @AssistedFactory
    interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            onGoBack: () -> Unit,
            hostMode: BrowserHostMode = BrowserHostMode.STANDALONE,
            initialUrl: String = "",
            bookmarkItemId: Int = 0,
            initialLocalUri: Uri? = null,
            @Assisted("initialSearchQuery") initialSearchQuery: String = "",
            onEditBookmark: ((itemId: Int, draftId: Long) -> Unit)? = null,
        ): BrowserComponent
    }

    companion object {
        const val SNAPSHOT_URL_PREFIX = "onebox:snapshot/"
        private const val MAX_CONSOLE_LOGS = 200

        fun isWebUrl(url: String): Boolean =
            url.startsWith("http://") || url.startsWith("https://")
    }
}
