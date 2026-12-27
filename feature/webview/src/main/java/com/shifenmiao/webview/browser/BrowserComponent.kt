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
import android.content.MutableContextWrapper
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.view.ViewGroup
import android.webkit.WebView
import androidx.annotation.MainThread
import com.arkivanov.decompose.ComponentContext
import com.arkivanov.essenty.instancekeeper.getOrCreate
import com.arkivanov.essenty.lifecycle.doOnDestroy
import com.arkivanov.essenty.lifecycle.doOnStart
import com.arkivanov.essenty.lifecycle.doOnStop
import com.shifenmiao.base.utils.ImageUtils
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
import com.shifenmiao.model.event.AppEventBus
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.domain.image.ImageShareProvider
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.image.model.ImageInfo
import com.t8rin.imagetoolbox.core.domain.saving.FileController
import com.t8rin.imagetoolbox.core.domain.saving.model.SaveResult
import com.shifenmiao.webview.R
import com.shifenmiao.webview.common.WebViewPool
import com.wanbaohe.core.storage.AppStorageRegistry
import com.wanbaohe.core.storage.StorageDirectory
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.engine.android.EngineController
import com.wanbaohe.webview.browser.ExternalAppInterceptor
import com.wanbaohe.webview.browser.ExternalAppRequest
import com.wanbaohe.webview.browser.audio.BrowserSoundCue
import com.wanbaohe.webview.browser.audio.BrowserStageSound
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
    private val storageRegistry: AppStorageRegistry,
    private val activityLogRecorder: ActivityLogRecorder,
    appDatabase: AppDatabase,
    @ApplicationContext private val applicationContext: Context,
) : BaseComponent(dispatchersHolder, componentContext), BrowserController {

    private val navigator: WebViewNavigator = AndroidWebViewNavigator()
    private val mainHandler = Handler(Looper.getMainLooper())

    /** 当前组件持有的 WebView：离开组合（返回栈/配置变更）时保留，组件销毁时归还热实例池。 */
    private var ownedWebView: WebView? = null
    private var webViewHolderToken: Any? = null

    private val stageLazy = lazy { EngineController(BrowserStageProtocol.GAME_ID) }
    val stageController: EngineController
        get() = stageLazy.value

    private val soundLazy = lazy { BrowserStageSound(applicationContext) }
    private var soundActive: Boolean = true

    @Volatile
    private var isAppDarkTheme: Boolean = false

    private val itemDao = appDatabase.itemEntityDao()
    private val itemDataDao = appDatabase.itemDataDao()

    /** init 载入过目标收藏：可见时跳过首次重复加载。 */
    @Volatile
    private var isInitialBookmarkLoaded = false

    private var isFirstLifecycleStart = true
    private val dismissedExternalSchemesForPage = mutableSetOf<String>()

    private val _state = MutableStateFlow(
        BrowserState(
            tabs = if (hostMode == BrowserHostMode.TAB) repository.loadTabs() else emptyList(),
            history = repository.loadHistory(),
            settings = repository.loadSettings(),
        )
    )
    val state: StateFlow<BrowserState> = _state.asStateFlow()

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
        // 生命周期 STARTED = 页面重新可见：同步最新历史/设置；从编辑页返回时按最新数据重载收藏
        componentContext.lifecycle.doOnStart {
            setSoundActive(true)
            if (isFirstLifecycleStart) {
                isFirstLifecycleStart = false
            } else {
                syncSharedBrowserPrefs()
            }
            onResumed()
        }
        componentContext.lifecycle.doOnStop {
            setSoundActive(false)
        }
        componentContext.lifecycle.doOnDestroy {
            automationService.detach()
            if (_state.value.settings.clearCacheOnExit) {
                navigator.clearCache()
            }
            navigator.detach()
            val viewToRecycle = ownedWebView
            ownedWebView = null
            webViewHolderToken = null
            WebViewPool.recycleWarm(viewToRecycle)
            if (soundLazy.isInitialized()) soundLazy.value.release()
            if (stageLazy.isInitialized()) stageLazy.value.close()
        }
    }

    /** 跨 TAB / STANDALONE 双宿实例保持历史与设置同步，避免一处修改另一处滞后。 */
    private fun syncSharedBrowserPrefs() {
        val latestSettings = repository.loadSettings()
        val latestHistory = repository.loadHistory()
        setSoundEnabled(latestSettings.enableSoundEffects)
        _state.update { s ->
            if (s.settings == latestSettings && s.history == latestHistory) s
            else s.copy(settings = latestSettings, history = latestHistory)
        }
        applyNavigatorSettings()
    }

    /**
     * 为 Pad 横屏右侧 AI 助手提取当前网页上下文并拼装带明确指令的提示词。
     * - 阅读模式已提取过正文时直接复用；
     * - 普通浏览态自动通过 WebView JS 抓取主正文摘录（最多 1,200 字），确保 AI 能读到真实内容而非空标题+链接。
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
            ?.take(1200)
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

        navigator.evaluateJavascript(PAGE_EXCERPT_SCRIPT) { raw ->
            val extracted = decodeJsStringLiteral(raw)
                ?.replace(Regex("\\s+"), " ")
                ?.trim()
                ?.take(1200)
                ?.takeIf { it.isNotBlank() }
            onReady(assemble(extracted))
        }
    }

    private fun decodeJsStringLiteral(raw: String?): String? {
        if (raw.isNullOrBlank() || raw == "null" || raw == "undefined") return null
        return runCatching {
            org.json.JSONTokener(raw).nextValue()?.toString()
        }.getOrNull() ?: raw.trim('"')
    }

    /**
     * 页面重新可见时按最新数据重载收藏。
     *
     * 从编辑页返回、或去别的页面转一圈回来时，收藏可能已改过标题/正文/分类；
     * 本组件常驻返回栈、并不会离场重建，所以在这一刻补齐刷新最稳。
     */
    private fun onResumed() {
        if (isInitialBookmarkLoaded) {
            // init 已经载入过：首次可见跳过，避免重复渲染同一份快照
            isInitialBookmarkLoaded = false
            return
        }
        val context = _state.value.viewingBookmark
        val target = context?.itemId?.takeIf { it > 0 }
            ?: bookmarkItemId.takeIf { it > 0 }
            ?: return
        openBookmark(itemId = target, asNewTab = false, showSnapshot = true)
    }

    /**
     * 本地 HTML 文件（file:// / content://）：直接交给 WebView 渲染，
     * 标题用文件名兜底，避免列表里只显示一串 URI。
     */
    fun loadLocalFile(uri: Uri, displayName: String? = null) {
        val url = uri.toString()
        val title = displayName?.takeIf { it.isNotBlank() } ?: uri.lastPathSegment.orEmpty()
        _state.update {
            it.copy(
                currentTitle = title,
                viewingBookmark = null,
            )
        }
        updateActiveTabTitle(title)
        loadUrl(url)
    }

    /** 书签与「网址收藏」共用 Room 存储，由 Flow 驱动 state，写操作无需手动刷新。 */
    private fun observeUrlBookmarks() {
        componentScope.launch {
            bookmarkService.observeBookmarks().collect { bookmarks ->
                _state.update { it.copy(bookmarks = bookmarks.map(::toBookmarkItem)) }
            }
        }
    }

    /** 订阅首页「网址」全量目录（云端精选 + 本地网址），供起始页、搜索建议与资料库无缝复用。 */
    private fun observeCatalogSites() {
        componentScope.launch {
            bookmarkService.observeCatalogSites().collect { sites ->
                _state.update { it.copy(catalogSites = sites) }
            }
        }
    }

    /** 打开首页网址目录中的一条站点：带离线快照时走收藏查看器，否则直接加载网页。 */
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

    /**
     * 打开一条网址收藏：有快照就离线渲染快照（base 用原始网址，相对路径/图片仍按站点解析），
     * 没有快照则直接加载线上页面。地址栏始终显示原始网址，不暴露 loadDataWithBaseURL 的伪装地址。
     */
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
                // 首开时浏览器会给一个空标签占位，直接复用它，
                // 否则「每看一条收藏多一个标签」，标签数会越滚越大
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

    /** 快照 ⇄ 线上原页 切换（仅当前查看的收藏有快照时可用）。 */
    fun toggleSnapshotView() {
        val context = _state.value.viewingBookmark ?: return
        if (!context.hasSnapshot) return
        openBookmark(
            itemId = context.itemId,
            asNewTab = false,
            showSnapshot = !context.showSnapshot,
        )
    }

    /** 回到收藏快照（从原页返回离线内容）。 */
    fun showBookmarkSnapshot() {
        val context = _state.value.viewingBookmark ?: return
        if (context.showSnapshot) return
        openBookmark(itemId = context.itemId, asNewTab = false, showSnapshot = true)
    }

    /**
     * 进入编辑：由页面层提供 [BrowserScreen] 的导航回调时可用。
     * 这里只负责准备草稿并交回 itemId + draftId，导航实现留在 UI 层。
     */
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

    /** 编辑页保存/删除后广播：正在看这条收藏就重载，保证不显示旧快照。 */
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
        val currentTabs = _state.value.tabs
        when {
            url.isNotBlank() -> {
                val tab = BrowserTab(id = uuid(), url = url, title = url, isActive = true)
                _state.update {
                    it.copy(tabs = listOf(tab), activeTabId = tab.id, currentUrl = url)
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
                    _state.update { it.copy(activeTabId = active.id, currentUrl = active.url) }
                } else if (currentTabs.isNotEmpty()) {
                    val first = currentTabs.first().copy(isActive = true)
                    val rest = currentTabs.drop(1).map { t -> t.copy(isActive = false) }
                    _state.update {
                        it.copy(tabs = listOf(first) + rest, activeTabId = first.id, currentUrl = first.url)
                    }
                    persistTabs()
                }
            }
        }
    }

    /** 舞台已初始化时才返回，避免起始页/普通导航把 GL 引擎拉起来。 */
    fun getInitializedStageController(): EngineController? =
        if (stageLazy.isInitialized()) stageLazy.value else null

    private fun setSoundEnabled(enabled: Boolean) {
        if (soundLazy.isInitialized()) soundLazy.value.setEnabled(enabled)
    }

    private fun setSoundActive(active: Boolean) {
        soundActive = active
        if (soundLazy.isInitialized()) soundLazy.value.setActive(active)
    }

    /** 获取组件持有的 WebView（首次向 [WebViewPool] 借热实例），并绑定到当前 Activity context。 */
    @MainThread
    fun obtainOwnedWebView(context: Context, holderToken: Any): WebView {
        val view = ownedWebView ?: WebViewPool.borrowWarm(context).also { ownedWebView = it }
        webViewHolderToken = holderToken
        (view.parent as? ViewGroup)?.removeView(view)
        (view.context as? MutableContextWrapper)?.baseContext = context
        return view
    }

    /**
     * 视图离开组合（返回栈隐藏或配置变更）：解绑 navigator 并把 context 切回 Application 防泄漏，
     * 保留 WebView 实例供本组件后续重新挂载。过期 holder 的晚到释放直接忽略。
     */
    fun releaseOwnedWebView(view: WebView, holderToken: Any) {
        if (webViewHolderToken !== holderToken) return
        webViewHolderToken = null
        detachWebView()
        val detachAction = {
            (view.parent as? ViewGroup)?.removeView(view)
            (view.context as? MutableContextWrapper)?.baseContext = applicationContext
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            detachAction()
        } else {
            mainHandler.post(detachAction)
        }
    }

    /** @return 见 [WebViewNavigator.attach] */
    fun attachWebView(webView: android.webkit.WebView): Boolean {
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

    private fun applyNavigatorSettings() {
        val s = _state.value
        navigator.applySettings(
            settings = s.settings,
            desktopOverride = s.isDesktopSiteOverride,
            isAppDark = isAppDarkTheme,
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
        // 手动输入/跳转即离开收藏快照语义与阅读模式：底栏恢复浏览器形态
        navigator.clearFindMatches()
        dismissedExternalSchemesForPage.clear()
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
            )
        }
        getInitializedStageController()?.let { BrowserStageProtocol.triggerFocusPulse(it, 1f) }
        navigator.loadUrl(normalized)
        updateActiveTabUrl(normalized)
    }

    fun goHome() {
        captureActiveTabThumbnail()
        navigator.clearFindMatches()
        dismissedExternalSchemesForPage.clear()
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
                tabs = s.tabs.map { if (it.id == activeId) it.copy(url = "", title = "", favicon = "") else it },
            )
        }
        navigator.loadUrl("about:blank")
        persistTabs()
    }

    override fun goBack() = navigator.goBack()
    override fun goForward() = navigator.goForward()
    override fun reload() = navigator.reload()
    override fun stopLoading() = navigator.stopLoading()

    fun onPageStarted(url: String?) {
        if (!url.isNullOrBlank() && url != _state.value.currentUrl) {
            dismissedExternalSchemesForPage.clear()
        }
        _state.update { it.copy(isLoading = true, progress = 0f, pendingExternalAppRequest = null) }
    }

    /** WebView 拦截到非 Web 外部协议时，在页面底部克制提示，绝不静默强跳或落入报错页。 */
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
                currentFaviconUrl = url?.toFaviconUrl() ?: it.currentFaviconUrl
            )
        }
        url?.let { u ->
            if (u.isNotBlank() && u != "about:blank") {
                updateActiveTabUrl(u, u.toFaviconUrl())
                // 本地文件 / 收藏快照不进浏览历史：前者是外部文件，后者是收藏自身的离线副本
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

    override fun addTab(url: String, title: String): String {
        captureActiveTabThumbnail()
        dismissedExternalSchemesForPage.clear()
        // 新建空白标签时，若池中已存在空起始页占位，直接复用避免堆出多个无意义的空标签
        if (url.isBlank()) {
            val existingBlank = _state.value.tabs.firstOrNull { it.isBlankTab }
            if (existingBlank != null) {
                _state.update { s ->
                    s.copy(
                        tabs = s.tabs.map { it.copy(isActive = it.id == existingBlank.id) },
                        activeTabId = existingBlank.id,
                        currentUrl = "",
                        currentTitle = "",
                        currentFaviconUrl = "",
                        isReaderModeActive = false,
                        readerArticle = null,
                        findInPage = FindInPageState(),
                        pendingExternalAppRequest = null,
                        selectedPage = BrowserState.BrowserPage.Home,
                    )
                }
                navigator.loadUrl("about:blank")
                persistTabs()
                return existingBlank.id
            }
        }
        val id = uuid()
        val newTab = BrowserTab(
            id = id,
            url = url,
            title = title.ifEmpty { url },
            isActive = true
        )
        _state.update { s ->
            s.copy(
                tabs = s.tabs.map { it.copy(isActive = false) } + newTab,
                activeTabId = id,
                currentUrl = url,
                currentTitle = title,
                currentFaviconUrl = if (url.isNotBlank()) url.toFaviconUrl() else "",
                isReaderModeActive = false,
                readerArticle = null,
                findInPage = FindInPageState(),
                pendingExternalAppRequest = null,
                selectedPage = BrowserState.BrowserPage.Home,
            )
        }
        playSound(BrowserSoundCue.TAB_OPEN)
        if (url.isNotEmpty()) {
            navigator.loadUrl(url)
        } else {
            navigator.loadUrl("about:blank")
        }
        persistTabs()
        return id
    }

    override fun closeTab(tabId: String) {
        val currentTabs = _state.value.tabs.toMutableList()
        val index = currentTabs.indexOfFirst { it.id == tabId }
        if (index == -1) return
        val removed = currentTabs.removeAt(index)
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
            navigator.loadUrl("about:blank")
        } else if (wasActive) {
            val newIndex = index.coerceAtMost(currentTabs.lastIndex)
            currentTabs[newIndex] = currentTabs[newIndex].copy(isActive = true)
            newActiveId = currentTabs[newIndex].id
            newUrl = currentTabs[newIndex].url
            newTitle = currentTabs[newIndex].title
            navigator.loadUrl(newUrl.ifEmpty { "about:blank" })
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
            )
        }
        playSound(BrowserSoundCue.TAB_UNDO)
        if (restored.url.isNotBlank()) {
            navigator.loadUrl(restored.url)
        }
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

        _state.update { s ->
            s.copy(
                tabs = s.tabs.map { it.copy(isActive = it.id == tabId) },
                activeTabId = tabId,
                isReaderModeActive = false,
                readerArticle = null,
                findInPage = FindInPageState(),
                pendingExternalAppRequest = null,
            )
        }
        val tab = _state.value.tabs.find { it.id == tabId }
        tab?.let {
            _state.update { s ->
                s.copy(
                    currentUrl = it.url,
                    currentTitle = it.title,
                    currentFaviconUrl = it.favicon.ifEmpty { it.url.toFaviconUrl() },
                )
            }
            navigator.loadUrl(it.url.ifEmpty { "about:blank" })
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
                thumbnailRevision = thumbnailStore.revision,
            )
        }
        navigator.loadUrl("about:blank")
        persistTabs()
    }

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
        val s = _state.value.settings
        val next = !s.enablePrivacyMode
        playSound(BrowserSoundCue.PRIVACY_TOGGLE)
        updateSettings(s.copy(enablePrivacyMode = next))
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

    fun clearHistory() {
        repository.clearHistory()
        _state.update { it.copy(history = emptyList()) }
    }

    fun removeHistoryItem(historyId: String) {
        _state.update { it.copy(history = it.history.filter { h -> h.id != historyId }) }
        repository.saveHistory(_state.value.history)
    }

    fun updateSettings(newSettings: BrowserSettings) {
        _state.update { it.copy(settings = newSettings) }
        repository.saveSettings(newSettings)
        setSoundEnabled(newSettings.enableSoundEffects)
        applyNavigatorSettings()
    }

    fun exportPdf(context: android.content.Context) {
        val jobName = getExportFileName()
        val printAdapter = navigator.createPrintDocumentAdapter(jobName) ?: return
        val printManager = context.getSystemService(android.content.Context.PRINT_SERVICE)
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

    /**
     * 分享当前页面：整页截图走系统分享（与旧预览页的分享能力对齐）。
     * WebView 尚未就绪时给出提示而不是静默失败。
     */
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
        navigator.clearCache()
    }

    fun clearAllData() {
        navigator.clearCache()
        repository.clearAll()
        val defaultTab = BrowserTab(id = uuid(), isActive = true)
        // 书签已迁入 Room 网址收藏体系，不属于浏览器私有数据，清浏览数据不动它
        _state.update {
            it.copy(
                tabs = listOf(defaultTab),
                activeTabId = defaultTab.id,
                history = emptyList(),
                settings = BrowserSettings(),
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
            favicon = url.toFaviconUrl()
        )
        repository.addHistory(item)
        _state.update { it.copy(history = repository.loadHistory()) }
    }

    private fun persistTabs() {
        // 仅常驻浏览器 Tab 持久化多标签会话；独立推入（外部链接/书签快照）隔离为内存会话，避免覆写常驻标签。
        if (hostMode == BrowserHostMode.TAB) {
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
                bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, stream)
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

    private fun resolveUniqueExportFile(dir: File, fileName: String): File {
        var candidate = File(dir, fileName)
        if (!candidate.exists()) return candidate
        val dot = fileName.lastIndexOf('.')
        val stem = if (dot > 0) fileName.substring(0, dot) else fileName
        val ext = if (dot > 0) fileName.substring(dot) else ""
        var index = 1
        while (candidate.exists()) {
            candidate = File(dir, "${stem}_$index$ext")
            index++
        }
        return candidate
    }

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
        /** 无 url 的纯快照收藏展示用的伪地址（仅用于列表/标签标题，不参与网络请求）。 */
        const val SNAPSHOT_URL_PREFIX = "onebox:snapshot/"

        private const val PAGE_EXCERPT_SCRIPT =
            "(function(){try{var el=document.querySelector('article,main,[role=\"main\"]')||document.body;return el&&el.innerText?el.innerText.slice(0,1800):'';}catch(e){return '';}})()"

        fun isWebUrl(url: String): Boolean =
            url.startsWith("http://") || url.startsWith("https://")
    }
}
