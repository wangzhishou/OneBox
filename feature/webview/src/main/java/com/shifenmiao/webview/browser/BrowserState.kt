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

import android.webkit.GeolocationPermissions
import android.webkit.HttpAuthHandler
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.PermissionRequest
import android.webkit.SslErrorHandler
import com.shifenmiao.interfaces.bookmark.SiteDirectoryEntry
import com.wanbaohe.webview.browser.ExternalAppRequest
import com.wanbaohe.webview.browser.reader.ReaderArticle

data class FindInPageState(
    val isActive: Boolean = false,
    val query: String = "",
    val activeMatchOrdinal: Int = 0,
    val totalMatches: Int = 0,
)

data class BrowserPageError(
    val url: String,
    val message: String,
    val details: String,
    val errorCode: Int = 0,
)

data class SslErrorPrompt(
    val id: Long = System.nanoTime(),
    val host: String,
    val url: String,
    val reason: String,
    val handler: SslErrorHandler,
)

data class HttpAuthPrompt(
    val id: Long = System.nanoTime(),
    val host: String,
    val realm: String,
    val handler: HttpAuthHandler,
)

enum class JsDialogType { ALERT, CONFIRM, PROMPT }

data class JsDialogPrompt(
    val id: Long = System.nanoTime(),
    val type: JsDialogType,
    val host: String,
    val message: String,
    val defaultValue: String = "",
    val showSuppressOption: Boolean = false,
    val result: JsResult? = null,
    val promptResult: JsPromptResult? = null,
)

enum class SitePermissionKind { GEOLOCATION, CAMERA, MICROPHONE, CAMERA_AND_MIC, PROTECTED_MEDIA }

data class SitePermissionPrompt(
    val id: Long = System.nanoTime(),
    val host: String,
    val origin: String,
    val kind: SitePermissionKind,
    val geoCallback: GeolocationPermissions.Callback? = null,
    val webPermissionRequest: PermissionRequest? = null,
)

enum class WebHitTestKind { LINK, IMAGE, IMAGE_LINK, PHONE, EMAIL }

data class WebHitTestTarget(
    val kind: WebHitTestKind,
    val extra: String,
    val linkUrl: String = "",
    val imageUrl: String = "",
)

data class ConsoleLogEntry(
    val id: Long = System.nanoTime(),
    val level: String,
    val message: String,
    val source: String,
    val lineNumber: Int,
    val timestamp: Long = System.currentTimeMillis(),
)

data class BackForwardEntry(
    val index: Int,
    val steps: Int,
    val title: String,
    val url: String,
)

data class BrowserState(
    val selectedPage: BrowserPage = BrowserPage.Home,
    val currentUrl: String = "",
    val currentTitle: String = "",
    val currentFaviconUrl: String = "",
    val isLoading: Boolean = false,
    val progress: Float = 1f,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val tabs: List<BrowserTab> = emptyList(),
    val activeTabId: String? = null,
    val bookmarks: List<BookmarkItem> = emptyList(),
    val bookmarkFolders: List<BookmarkFolder> = emptyList(),
    /** 与首页「网址」Tab 同源共享的全量网址目录（云端精选 + 本地网址）。 */
    val catalogSites: List<SiteDirectoryEntry> = emptyList(),
    val history: List<HistoryItem> = emptyList(),
    val settings: BrowserSettings = BrowserSettings(),
    val siteOverrides: Map<String, SiteOverride> = emptyMap(),
    val customSpeedDials: List<CustomSpeedDialItem>? = null,
    val downloads: List<BrowserDownloadItem> = emptyList(),
    /**
     * 当前正在查看的网址收藏（从收藏列表/深链进来时非空）。
     * 非空即「收藏查看器」形态：底栏主页槽位换成编辑入口。
     */
    val viewingBookmark: BookmarkContext? = null,
    val isReaderModeActive: Boolean = false,
    val isReaderLoading: Boolean = false,
    val readerArticle: ReaderArticle? = null,
    val findInPage: FindInPageState = FindInPageState(),
    val isDesktopSiteOverride: Boolean = false,
    val lastClosedTab: BrowserTab? = null,
    /** 被拦截的外部 App deeplink 跳转确认请求（底部克制悬浮提示层展示）。 */
    val pendingExternalAppRequest: ExternalAppRequest? = null,
    val pageError: BrowserPageError? = null,
    val pendingSslError: SslErrorPrompt? = null,
    val pendingHttpAuth: HttpAuthPrompt? = null,
    val pendingJsDialog: JsDialogPrompt? = null,
    val pendingPermission: SitePermissionPrompt? = null,
    val hitTestTarget: WebHitTestTarget? = null,
    val blockedAdsCount: Int = 0,
    val consoleLogs: List<ConsoleLogEntry> = emptyList(),
    val isFullscreenVideo: Boolean = false,
    val thumbnailRevision: Long = 0L,
    val isPadSidebarOpen: Boolean = false,
) {
    val isCurrentPageBookmarked: Boolean
        get() = currentUrl.isNotEmpty() && bookmarks.any { it.url == currentUrl }

    val isHomePage: Boolean
        get() = currentUrl.isBlank() || currentUrl == "about:blank"

    val currentHost: String
        get() = currentUrl.extractNormalizedHost()

    val currentSiteOverride: SiteOverride?
        get() = currentHost.takeIf { it.isNotBlank() }?.let { siteOverrides[it] }

    /** 仅统计实际打开了网页的有效标签，空起始页占位不计入标签数。 */
    val openedTabs: List<BrowserTab>
        get() = tabs.filterNot { it.isBlankTab }

    val openedTabCount: Int
        get() = openedTabs.size

    /** 收藏查看器：底栏显示编辑入口而不是主页。 */
    val isBookmarkViewer: Boolean
        get() = viewingBookmark != null

    /** 正在展示的是本地快照（离线），可一键切到线上原页。 */
    val isShowingSnapshot: Boolean
        get() = viewingBookmark?.let { it.hasSnapshot && it.showSnapshot } == true

    fun folderName(folderId: String): String {
        if (folderId.isEmpty()) return ""
        return bookmarkFolders.find { it.id == folderId }?.name ?: ""
    }

    enum class BrowserPage { Home, Tabs, Bookmarks, Settings }

    /** 收藏查看器上下文。 */
    data class BookmarkContext(
        val itemId: Int,
        val title: String,
        val url: String,
        val hasSnapshot: Boolean,
        /** 当前渲染的是快照（true）还是线上原页（false）。 */
        val showSnapshot: Boolean,
    )
}
