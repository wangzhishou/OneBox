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

package com.shifenmiao.common.handle

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.compose.runtime.compositionLocalOf
import androidx.core.net.toUri
import com.shifenmiao.common.handle.navigation.AppNavigationRegistry
import com.shifenmiao.common.handle.navigation.AppNavigationResolvedTarget
import com.shifenmiao.common.handle.navigation.DeeplinkRecentRecorder
import com.shifenmiao.common.handle.navigation.ItemDeeplinkResolver
import com.shifenmiao.core.constants.UrlConstants
import com.shifenmiao.model.image.ImageViewerInfo
import com.t8rin.imagetoolbox.core.data.utils.SafUriUtils
import com.wanbaohe.core.ui.utils.content.ContentRouter
import com.wanbaohe.core.ui.utils.navigation.Screen

// 创建一个CompositionLocal来提供UrlNavigator
val LocalUrlNavigator = compositionLocalOf<UrlNavigator> { error("No UrlNavigator provided") }

/**
 * URL导航工具类，处理各种类型URL的导航
 */
class UrlNavigator(
    private val context: Context,
    val onNavigate: (Screen) -> Unit,
    private val contentRouter: ContentRouter? = null,
) {

    /**
     * 处理URL导航
     * @param url 需要导航的URL
     * @return 是否成功处理
     */
    fun navigate(url: String?): Boolean {
        if (url.isNullOrBlank()) return false

        val target = appLinkToDeepLink(url) ?: url

        // 特殊处理：onebox://action/open?uri=... 直接走 ContentRouter 做智能路由
        if (contentRouter != null && isOpenActionDeeplink(target)) {
            return handleOpenDeeplink(target, contentRouter)
        }

        val handler = UrlHandlerFactory.getHandler(target, contentRouter)
        return handler.handleUrl(target, context, onNavigate)
    }

    /**
     * 判断是否为 "智能打开" DeepLink：onebox://action/open?uri=...
     *
     * 使用 Uri 精确匹配，避免 startsWith 误匹配 open_anything 等前缀。
     */
    private fun isOpenActionDeeplink(url: String): Boolean {
        return runCatching {
            val uri = url.toUri()
            val scheme = uri.scheme?.lowercase().orEmpty()
            val host = uri.host?.lowercase().orEmpty()
            val firstPath = uri.pathSegments.firstOrNull().orEmpty()
            (scheme == "onebox" || scheme == "app") &&
                host == UrlConstants.DEEP_LINK_HOST_ACTION &&
                firstPath == "open"
        }.getOrDefault(false)
    }

    /**
     * 处理 open action deeplink：提取 uri 参数并委托给 ContentRouter
     */
    private fun handleOpenDeeplink(url: String, contentRouter: ContentRouter): Boolean {
        val uri = runCatching { url.toUri() }.getOrNull() ?: return false
        val uriParam = uri.getQueryParameter("uri")
            ?.let { runCatching { Uri.parse(it) }.getOrNull() }
            ?: return false
        return contentRouter.route(
            uri = uriParam,
            context = context,
            onNavigate = onNavigate,
            allSiblings = emptyList(),
            fallbackToExternal = true
        )
    }

    /**
     * 把 App Link(https://www.oneboxable.com/link/...)翻译为内部 onebox:// 深链,
     * 使外部分享的 https 链接与站内 onebox:// 走同一条导航管线。
     * 例:https://www.oneboxable.com/link/screen/poem?poem_id=1 -> onebox://screen/poem?poem_id=1
     * 非 App Link 返回 null。
     */
    private fun appLinkToDeepLink(url: String): String? {
        val uri = runCatching { url.toUri() }.getOrNull() ?: return null
        if (uri.scheme != "https" && uri.scheme != "http") return null
        val host = uri.host.orEmpty()
        val isAppLinkHost = host.equals(UrlConstants.APP_LINK_HOST, ignoreCase = true) ||
            host.equals(UrlConstants.APP_LINK_HOST.removePrefix("www."), ignoreCase = true)
        if (!isAppLinkHost) return null
        val path = uri.path ?: return null
        val prefix = UrlConstants.APP_LINK_PATH_PREFIX
        if (path != prefix && !path.startsWith("$prefix/")) return null
        val tail = path.removePrefix(prefix).removePrefix("/")
        return buildString {
            append(UrlConstants.DEEP_LINKS_PREFIX)
            append(tail)
            uri.encodedQuery?.let { append('?').append(it) }
            uri.encodedFragment?.let { append('#').append(it) }
        }
    }

    /**
     * 直接使用Screen对象进行导航
     * @param screen 导航目标Screen
     */
    fun navigate(screen: Screen) {
        onNavigate(screen)
    }
}

/**
 * URL处理接口
 */
interface UrlHandler {
    /**
     * 判断是否能处理该URL
     */
    fun canHandle(url: String): Boolean

    /**
     * 处理URL导航
     */
    fun handleUrl(url: String, context: Context, onNavigate: (Screen) -> Unit): Boolean
}

/**
 * 处理内部导航URL (app://...)
 */
class AppUrlHandler : UrlHandler {

    override fun canHandle(url: String): Boolean {
        return url.startsWith(UrlConstants.APP_URL_PREFIX)
    }

    override fun handleUrl(url: String, context: Context, onNavigate: (Screen) -> Unit): Boolean {
        return handleInternalNavigation(url = url, context = context, onNavigate = onNavigate)
    }
}

/**
 * 处理内部导航URL (onebox://...)
 */
class OneBoxUrlHandler : UrlHandler {

    override fun canHandle(url: String): Boolean {
        return url.startsWith(UrlConstants.DEEP_LINKS_PREFIX)
    }

    override fun handleUrl(url: String, context: Context, onNavigate: (Screen) -> Unit): Boolean {
        return handleInternalNavigation(url = url, context = context, onNavigate = onNavigate)
    }
}

/**
 * 处理外部链接URL (http://, https://)
 *
 * 统一落内置浏览器 [Screen.WebBrowser]（与「网址」tab 里打开收藏一致），
 * 而不是另起一个简易 WebView —— 站内所有网页打开体验共用同一套浏览器。
 */
class WebUrlHandler : UrlHandler {
    override fun canHandle(url: String): Boolean {
        return url.startsWith("http://") || url.startsWith("https://")
    }

    override fun handleUrl(url: String, context: Context, onNavigate: (Screen) -> Unit): Boolean {
        onNavigate(Screen.WebBrowser(url = url))
        return true
    }
}

/**
 * 处理电话拨打URL (tel:)
 */
class TelUrlHandler : UrlHandler {
    override fun canHandle(url: String): Boolean {
        return url.startsWith("tel:")
    }

    override fun handleUrl(url: String, context: Context, onNavigate: (Screen) -> Unit): Boolean {
        val intent = Intent(Intent.ACTION_DIAL, url.toUri())
        if (intent.resolveActivity(context.packageManager) != null) {
            context.startActivity(intent, null)
            return true
        }
        return false
    }
}

/**
 * URL处理器工厂
 */
object UrlHandlerFactory {
    private val baseHandlers = listOf(
        AppUrlHandler(),
        WebUrlHandler(),
        TelUrlHandler(),
        OneBoxUrlHandler()
    )

    /**
     * 获取能处理该URL的处理器
     */
    fun getHandler(url: String, contentRouter: ContentRouter? = null): UrlHandler {
        return when {
            url.startsWith("dir://") -> DirContentUrlHandler()
            url.startsWith("file://", ignoreCase = true) -> FileUrlHandler(contentRouter)
            url.startsWith("content://") -> ContentUrlHandler(contentRouter)
            else -> baseHandlers.find { it.canHandle(url) } ?: DefaultUrlHandler()
        }
    }
}

/**
 * 处理Content URI (content://)
 *
 * 优先委托给 [ContentRouter] 做统一路由决策；
 * 当 ContentRouter 不可用时，回退到简单的 ImageViewer / FileBrowser 二分逻辑。
 */
class ContentUrlHandler(
    private val contentRouter: ContentRouter? = null
) : UrlHandler {
    override fun canHandle(url: String): Boolean {
        return url.startsWith("content://")
    }

    override fun handleUrl(url: String, context: Context, onNavigate: (Screen) -> Unit): Boolean {
        val uri = url.toUri()

        // 优先使用统一内容路由器
        contentRouter?.let { router ->
            return router.route(uri, context, onNavigate, emptyList(), fallbackToExternal = false)
        }

        // Fallback：原有简单逻辑（ContentRouter 不可用时）
        return handleUriLegacy(uri, context, onNavigate)
    }

    private fun handleUriLegacy(uri: Uri, context: Context, onNavigate: (Screen) -> Unit): Boolean {
        return try {
            val accessibleUri = SafUriUtils.documentUriToFileUri(uri) ?: uri
            val mimeType = context.contentResolver.getType(accessibleUri)
                ?: MimeTypeMap.getSingleton()
                    .getMimeTypeFromExtension(
                        MimeTypeMap.getFileExtensionFromUrl(accessibleUri.toString())
                            ?: ""
                    )

            when {
                mimeType?.startsWith("image/") == true -> {
                    onNavigate(
                        Screen.ImageViewer(
                            imageViewerInfo = ImageViewerInfo(
                                images = listOf(accessibleUri.toString()),
                                initialIndex = 0
                            )
                        )
                    )
                }
                else -> {
                    onNavigate(Screen.FileBrowser(accessibleUri))
                }
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
}

/**
 * 处理目录链接 (dir://content://...) — 用于活动日志中"保存到 xxx 文件夹"的可点击路径。
 * 导航到 FileBrowser 打开对应目录。
 */
class DirContentUrlHandler : UrlHandler {

    override fun canHandle(url: String): Boolean {
        return url.startsWith("dir://")
    }

    override fun handleUrl(url: String, context: Context, onNavigate: (Screen) -> Unit): Boolean {
        runCatching {
            val contentUri = url.removePrefix("dir://").toUri()
            val accessibleUri = SafUriUtils.treeUriToFileUri(contentUri) ?: contentUri
            onNavigate(Screen.FileBrowser(accessibleUri))
        }.getOrElse {
            it.printStackTrace()
            return false
        }
        return true
    }
}

/**
 * 处理本地文件/目录链接 (file://...) — 例如 AI 回复中的工作目录或生成文件超链接。
 *
 * 避免把原始 file:// URI 直接交给系统 Intent（Android 7.0+ 会抛出 FileUriExposedException）：
 * - 目录直接打开 [Screen.FileBrowser]
 * - 存在的文件优先尝试 [ContentRouter]（如图片/文本/HTML 预览），未命中时回退到所在目录的 [Screen.FileBrowser]
 */
class FileUrlHandler(
    private val contentRouter: ContentRouter? = null,
) : UrlHandler {

    override fun canHandle(url: String): Boolean {
        return url.startsWith("file://", ignoreCase = true)
    }

    override fun handleUrl(url: String, context: Context, onNavigate: (Screen) -> Unit): Boolean {
        return runCatching {
            val uri = url.toUri()
            val path = uri.path?.takeIf { it.isNotBlank() } ?: return false
            val target = java.io.File(path)
            if (target.isDirectory) {
                onNavigate(Screen.FileBrowser(Uri.fromFile(target)))
                return true
            }
            if (target.exists() && contentRouter != null) {
                if (contentRouter.route(uri, context, onNavigate, emptyList(), fallbackToExternal = false)) {
                    return true
                }
            }
            val looksLikeFile = target.name.contains('.') && !path.endsWith("/")
            val navTarget = if (looksLikeFile) {
                target.parentFile ?: target
            } else {
                target
            }
            onNavigate(Screen.FileBrowser(Uri.fromFile(navTarget)))
            true
        }.getOrElse {
            it.printStackTrace()
            false
        }
    }
}

/**
 * 默认URL处理器，用于处理未知类型的URL
 */
class DefaultUrlHandler : UrlHandler {
    override fun canHandle(url: String): Boolean = true

    override fun handleUrl(url: String, context: Context, onNavigate: (Screen) -> Unit): Boolean {
        try {
            val intent = Intent(Intent.ACTION_VIEW, url.toUri())
            context.startActivity(intent, null)
            return true
        } catch (_: Exception) {
            return false
        }
    }
}

private fun handleInternalNavigation(
    url: String,
    context: Context,
    onNavigate: (Screen) -> Unit
): Boolean {
    ItemDeeplinkResolver.resolveTracked(url = url, context = context)?.let { tracked ->
        onNavigate(tracked.screen)
        DeeplinkRecentRecorder.recordItem(tracked.itemId)
        return true
    }

    AppNavigationRegistry.resolveDeeplink(url)?.let { resolved ->
        val screen = resolved.buildScreen()
        onNavigate(screen)
        DeeplinkRecentRecorder.recordScreen(screen.id) {
            entryScreenId(resolved)
        }
        return true
    }

    val legacyScreen = Screen.valueOf(url)
    val normalizedRoute = Uri.decode(url)
        .substringAfter("://", "")
        .substringBefore('?')
        .substringAfter('/')
        .trim()

    val shouldTreatAsUnknown = legacyScreen is Screen.NewApp &&
        normalizedRoute.isNotBlank() &&
        normalizedRoute.lowercase() !in setOf("newapp", "new_app", "main")

    if (shouldTreatAsUnknown) return false

    onNavigate(legacyScreen)
    DeeplinkRecentRecorder.recordScreen(legacyScreen.id)
    return true
}

/** 不带参数时这条路由会落到的入口屏；和实际打开的屏相同就不用再查一次。 */
private fun entryScreenId(resolved: AppNavigationResolvedTarget): Int {
    return runCatching { resolved.target.screenBuilder(emptyMap()).id }.getOrDefault(0)
}
