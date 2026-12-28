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

import kotlinx.serialization.Serializable
import java.net.URL
import java.net.URLEncoder

@Serializable
data class BrowserTab(
    val id: String,
    val url: String = "",
    val title: String = "",
    val favicon: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val isActive: Boolean = false
) {
    val isBlankTab: Boolean
        get() = url.isBlank() || url == "about:blank"
}

@Serializable
data class BookmarkFolder(
    val id: String,
    val name: String,
    val order: Int = 0,
    /** 全局分类池语义：远端/系统分类不可改名删除 */
    val canEdit: Boolean = true,
    val isLocal: Boolean = true,
)

@Serializable
data class BookmarkItem(
    val id: String,
    val url: String,
    val title: String,
    val folderId: String = "",
    val favicon: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Serializable
data class HistoryItem(
    val id: String,
    val url: String,
    val title: String,
    val favicon: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Serializable
data class SearchEngine(
    val name: String,
    val searchUrl: String,
    val homeUrl: String,
    val isCustom: Boolean = false,
) {
    fun buildQueryUrl(query: String): String {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        return when {
            searchUrl.contains("%s") -> searchUrl.replace("%s", encoded)
            searchUrl.contains("{query}") -> searchUrl.replace("{query}", encoded)
            else -> searchUrl + encoded
        }
    }

    companion object {
        val GOOGLE = SearchEngine("Google", "https://www.google.com/search?q=", "https://www.google.com")
        val BAIDU = SearchEngine("Baidu", "https://www.baidu.com/s?wd=", "https://www.baidu.com")
        val BING = SearchEngine("Bing", "https://www.bing.com/search?q=", "https://www.bing.com")
        val DUCKDUCKGO = SearchEngine("DuckDuckGo", "https://duckduckgo.com/?q=", "https://duckduckgo.com")

        val all = listOf(GOOGLE, BAIDU, BING, DUCKDUCKGO)

        fun byName(name: String, customEngines: List<SearchEngine> = emptyList()): SearchEngine =
            (all + customEngines).find { it.name == name } ?: GOOGLE
    }
}

@Serializable
data class UserAgentPreset(
    val id: String,
    val displayName: String,
    val userAgent: String
) {
    companion object {
        val DEFAULT = UserAgentPreset("default", "Default", "")

        val all = listOf(
            DEFAULT,
            UserAgentPreset(
                "iphone_safari",
                "iPhone Safari",
                "Mozilla/5.0 (iPhone; CPU iPhone OS 18_3 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.3 Mobile/15E148 Safari/604.1"
            ),
            UserAgentPreset(
                "ipad_safari",
                "iPad Safari",
                "Mozilla/5.0 (iPad; CPU OS 18_3 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.3 Mobile/15E148 Safari/604.1"
            ),
            UserAgentPreset(
                "android_chrome",
                "Android Chrome",
                "Mozilla/5.0 (Linux; Android 15; Pixel 9 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Mobile Safari/537.36"
            ),
            UserAgentPreset(
                "pc_chrome",
                "PC Chrome",
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36"
            ),
            UserAgentPreset(
                "pc_firefox",
                "PC Firefox",
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:136.0) Gecko/20100101 Firefox/136.0"
            ),
            UserAgentPreset(
                "pc_safari",
                "PC Safari",
                "Mozilla/5.0 (Macintosh; Intel Mac OS X 15_3) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.3 Safari/605.1.15"
            ),
            UserAgentPreset(
                "pc_edge",
                "PC Edge",
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36 Edg/134.0.0.0"
            ),
            UserAgentPreset(
                "wechat_android",
                "微信 Android",
                "Mozilla/5.0 (Linux; Android 15; Pixel 9 Pro Build/AP4A.250105.002) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/134.0.0.0 Mobile Safari/537.36 MicroMessenger/8.0.56.2800 NetType/WIFI Language/zh_CN"
            ),
            UserAgentPreset(
                "wechat_ios",
                "微信 iOS",
                "Mozilla/5.0 (iPhone; CPU iPhone OS 18_3 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Mobile/15E148 MicroMessenger/8.0.56 NetType/WIFI Language/zh_CN"
            ),
        )

        fun byId(id: String): UserAgentPreset = all.find { it.id == id } ?: DEFAULT
    }
}

@Serializable
enum class ReaderTheme {
    SYSTEM,
    PAPER,
    NIGHT,
}

@Serializable
enum class TabViewMode {
    DECK_3D,
    GRID,
}

@Serializable
enum class MoreMenuStyle {
    CAPSULE,
    LIST,
    GRID,
}

@Serializable
enum class StartupMode {
    RESTORE_TABS,
    START_PAGE,
    CUSTOM_HOME,
}

@Serializable
enum class ImageLoadingPolicy {
    ALWAYS,
    WIFI_ONLY,
    NO_IMAGES,
}

@Serializable
enum class ExternalAppPolicy {
    ASK,
    SYSTEM_ONLY,
    BLOCK_ALL,
}

@Serializable
enum class AddressBarPosition {
    TOP,
    BOTTOM,
}

@Serializable
data class SiteOverride(
    val host: String,
    val desktopSite: Boolean? = null,
    val disableAdBlock: Boolean = false,
    val javaScriptEnabled: Boolean? = null,
    val disableForceDark: Boolean = false,
    val allowLocation: Boolean? = null,
    val allowCameraMic: Boolean? = null,
) {
    val isEmpty: Boolean
        get() = desktopSite == null &&
            !disableAdBlock &&
            javaScriptEnabled == null &&
            !disableForceDark &&
            allowLocation == null &&
            allowCameraMic == null
}

@Serializable
data class CustomSpeedDialItem(
    val id: String,
    val title: String,
    val url: String,
    val faviconUrl: String = url.toFaviconUrl(),
)

@Serializable
enum class DownloadStatus {
    DOWNLOADING,
    COMPLETED,
    FAILED,
}

@Serializable
data class BrowserDownloadItem(
    val id: String,
    val fileName: String,
    val url: String,
    val mimeType: String = "*/*",
    val filePath: String = "",
    val sizeBytes: Long = 0L,
    val timestamp: Long = System.currentTimeMillis(),
    val status: DownloadStatus = DownloadStatus.COMPLETED,
    val systemDownloadId: Long = -1L,
)

data class ClearDataOptions(
    val history: Boolean = true,
    val cache: Boolean = true,
    val cookiesAndSiteData: Boolean = true,
    val sitePermissions: Boolean = false,
)

/**
 * 浏览器承载形态：
 * - [TAB]：一级底栏/导航轨常驻浏览器 Tab（持久化多标签会话、零双重底栏、无退出返回箭头）；
 * - [STANDALONE]：从工具/书签/AI/深链独立推入（独立内存会话不覆写常驻多标签，带完整独立底栏与返回）。
 */
enum class BrowserHostMode {
    TAB,
    STANDALONE,
}

@Serializable
data class BrowserSettings(
    val searchEngineName: String = SearchEngine.GOOGLE.name,
    val customSearchEngines: List<SearchEngine> = emptyList(),
    val homeUrl: String = "",
    val startupMode: StartupMode = StartupMode.RESTORE_TABS,
    val enablePrivacyMode: Boolean = false,
    val blockAds: Boolean = true,
    val blockThirdPartyCookies: Boolean = true,
    val enableSafeBrowsing: Boolean = true,
    val clearCacheOnExit: Boolean = false,
    val enableJavaScript: Boolean = true,
    val textSize: Int = 100,
    val forceEnableZoom: Boolean = false,
    val imageLoadingPolicy: ImageLoadingPolicy = ImageLoadingPolicy.ALWAYS,
    val externalAppPolicy: ExternalAppPolicy = ExternalAppPolicy.ASK,
    val addressBarPosition: AddressBarPosition = AddressBarPosition.TOP,
    val userAgentPresetId: String = UserAgentPreset.DEFAULT.id,
    val customUserAgent: String = "",
    val enableSoundEffects: Boolean = true,
    val autoHideBarsOnScroll: Boolean = true,
    val forceDarkWebContent: Boolean = false,
    val desktopModeOnTablet: Boolean = true,
    val mediaPlaybackRequiresUserGesture: Boolean = true,
    val allowBackgroundMediaPlay: Boolean = false,
    val pullToRefreshEnabled: Boolean = true,
    val unlockCopyPaste: Boolean = false,
    val developerToolsEnabled: Boolean = false,
    val readerTheme: ReaderTheme = ReaderTheme.PAPER,
    val readerFontScale: Float = 1.05f,
    val tabViewMode: TabViewMode = TabViewMode.DECK_3D,
    val moreMenuStyle: MoreMenuStyle = MoreMenuStyle.GRID,
) {
    val allSearchEngines: List<SearchEngine>
        get() = SearchEngine.all + customSearchEngines

    val currentSearchEngine: SearchEngine
        get() = SearchEngine.byName(searchEngineName, customSearchEngines)

    val effectiveUserAgent: String?
        get() {
            val preset = UserAgentPreset.byId(userAgentPresetId)
            return when {
                preset.id == "default" -> null
                preset.id == "custom" -> customUserAgent.takeIf { it.isNotBlank() }
                else -> preset.userAgent
            }
        }

    companion object {
        const val CUSTOM_PRESET_ID = "custom"
        const val DESKTOP_FALLBACK_UA =
            "Mozilla/5.0 (Macintosh; Intel Mac OS X 15_3) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.3 Safari/605.1.15"
    }
}

fun String.toFaviconUrl(): String {
    return try {
        val url = URL(this)
        "${url.protocol}://${url.host}/favicon.ico"
    } catch (_: Exception) {
        ""
    }
}

fun String.extractDisplayHost(): String {
    if (isBlank() || this == "about:blank") return ""
    if (startsWith("onebox:snapshot/")) return ""
    if (startsWith("file://") || startsWith("content://")) {
        return substringAfterLast('/').ifBlank { this }
    }
    return try {
        URL(this).host.removePrefix("www.")
    } catch (_: Exception) {
        this
    }
}

fun String.extractNormalizedHost(): String =
    extractDisplayHost().lowercase()

fun String.isSecureHttps(): Boolean = startsWith("https://", ignoreCase = true)

/**
 * 历史记录去重规范化键：统一域名大小写、忽略 `www.` 前缀差异、去掉根路径尾斜杠与 fragment，
 * 并合并搜索引擎主页的无意义重定向参数（如 `google.com/?gws_rd=ssl`），避免历史列表出现成对重复站点。
 */
fun String.canonicalHistoryKey(): String {
    val trimmed = trim()
    if (trimmed.isBlank()) return ""
    return try {
        val parsed = URL(trimmed)
        val host = parsed.host.lowercase().removePrefix("www.")
        val rawPath = parsed.path.orEmpty().trimEnd('/')
        val query = parsed.query.orEmpty()
        val isTrivialRootRedirect = rawPath.isEmpty() &&
            (query.startsWith("gws_rd=") || query.startsWith("gfe_rd="))
        if (query.isEmpty() || isTrivialRootRedirect) {
            "$host$rawPath"
        } else {
            "$host$rawPath?$query"
        }
    } catch (_: Exception) {
        trimmed.trimEnd('/').lowercase()
    }
}

fun String.monogramChar(): String {
    val host = extractDisplayHost().ifBlank { trim() }
    val first = host.firstOrNull { it.isLetterOrDigit() } ?: return "W"
    return first.uppercase()
}

fun normalizeUrl(input: String, searchEngine: SearchEngine = SearchEngine.GOOGLE): String {
    val trimmed = input.trim()
    // file:// / content:// / about:blank 等完整 scheme：原样交给 WebView，
    // 不能套 domains-含点 的猜测规则（"content://..." 会被拼成 https://content://...）
    if (trimmed.contains("://") || trimmed.startsWith("about:") || trimmed.startsWith("data:")) {
        return trimmed
    }
    return when {
        trimmed.contains(".") && !trimmed.contains(" ") -> "https://$trimmed"
        else -> searchEngine.buildQueryUrl(trimmed)
    }
}

/**
 * 明确按「搜索」处理，不做「含点即域名」的猜测。
 *
 * 给"选中文字 → 搜索"这类入口用：选中内容常常带点又没空格（`feature/online.core`），
 * 走 [normalizeUrl] 会被当成网址。搜索引擎由调用方从用户设置里取。
 */
fun buildSearchUrl(query: String, searchEngine: SearchEngine): String =
    searchEngine.buildQueryUrl(query)
