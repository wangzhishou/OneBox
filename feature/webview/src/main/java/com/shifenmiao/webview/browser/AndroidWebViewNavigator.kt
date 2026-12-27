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

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.print.PrintDocumentAdapter
import android.print.SilentPdfPrinter
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import com.shifenmiao.webview.utils.Utils
import com.shifenmiao.webview.utils.WebViewExportUtils
import com.wanbaohe.webview.browser.stage.BrowserThumbnailStore
import java.io.File
import java.lang.ref.WeakReference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AndroidWebViewNavigator : WebViewNavigator {

    private var webViewRef: WeakReference<WebView>? = null
    private var pendingContent: PendingContent? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    /** WebView 还没 attach 时先记住要渲染什么，attach 后补投。 */
    private sealed interface PendingContent {
        data class Url(val url: String) : PendingContent
        data class Html(val html: String, val baseUrl: String?) : PendingContent
    }

    override fun attach(webView: WebView): Boolean {
        val isSameInstance = webViewRef?.get() === webView
        webViewRef = WeakReference(webView)
        if (isSameInstance) return false
        val pending = pendingContent ?: return false
        pendingContent = null
        postOnMain { applyContent(webView, pending) }
        return true
    }

    override fun detach() {
        pendingContent = null
        webViewRef?.clear()
        webViewRef = null
    }

    override fun loadUrl(url: String) {
        val webView = webViewRef?.get()
        if (webView != null) {
            postOnMain {
                webView.settings.allowFileAccess = url.startsWith("file://", ignoreCase = true)
                webView.loadUrl(url)
            }
        } else {
            pendingContent = PendingContent.Url(url)
        }
    }

    override fun loadHtml(html: String, baseUrl: String?) {
        val webView = webViewRef?.get()
        if (webView != null) {
            postOnMain { applyContent(webView, PendingContent.Html(html, baseUrl)) }
        } else {
            pendingContent = PendingContent.Html(html, baseUrl)
        }
    }

    private fun applyContent(webView: WebView, content: PendingContent) {
        when (content) {
            is PendingContent.Url -> {
                webView.settings.allowFileAccess = content.url.startsWith("file://", ignoreCase = true)
                webView.loadUrl(content.url)
            }
            is PendingContent.Html -> webView.loadDataWithBaseURL(
                content.baseUrl,
                content.html,
                "text/html",
                "utf-8",
                null,
            )
        }
    }

    override fun goBack() {
        webViewRef?.get()?.let { postOnMain { if (it.canGoBack()) it.goBack() } }
    }

    override fun goForward() {
        webViewRef?.get()?.let { postOnMain { if (it.canGoForward()) it.goForward() } }
    }

    override fun goBackOrForward(steps: Int) {
        webViewRef?.get()?.let { postOnMain { if (it.canGoBackOrForward(steps)) it.goBackOrForward(steps) } }
    }

    override fun getBackForwardEntries(backward: Boolean): List<BackForwardEntry> {
        val webView = webViewRef?.get() ?: return emptyList()
        val list = runCatching { webView.copyBackForwardList() }.getOrNull() ?: return emptyList()
        val current = list.currentIndex
        val result = mutableListOf<BackForwardEntry>()
        if (backward) {
            for (i in (current - 1) downTo 0) {
                val item = list.getItemAtIndex(i) ?: continue
                val url = item.url.orEmpty()
                if (url.isBlank() || url == "about:blank") continue
                result.add(
                    BackForwardEntry(
                        index = i,
                        steps = i - current,
                        title = item.title.orEmpty().ifBlank { url.extractDisplayHost() },
                        url = url,
                    )
                )
            }
        } else {
            for (i in (current + 1) until list.size) {
                val item = list.getItemAtIndex(i) ?: continue
                val url = item.url.orEmpty()
                if (url.isBlank() || url == "about:blank") continue
                result.add(
                    BackForwardEntry(
                        index = i,
                        steps = i - current,
                        title = item.title.orEmpty().ifBlank { url.extractDisplayHost() },
                        url = url,
                    )
                )
            }
        }
        return result
    }

    override fun reload() {
        webViewRef?.get()?.let { postOnMain { it.reload() } }
    }

    override fun stopLoading() {
        webViewRef?.get()?.let { postOnMain { it.stopLoading() } }
    }

    override fun canGoBack(): Boolean = webViewRef?.get()?.canGoBack() == true

    override fun canGoForward(): Boolean = webViewRef?.get()?.canGoForward() == true

    override fun currentUserAgent(): String =
        webViewRef?.get()?.settings?.userAgentString.orEmpty()

    override suspend fun captureBitmap(): Bitmap? {
        val webView = webViewRef?.get() ?: return null
        return withContext(Dispatchers.Main.immediate) {
            runCatching { WebViewExportUtils.captureWebViewToBitmap(webView) }.getOrNull()
        }
    }

    override suspend fun captureFullPageBitmap(): Bitmap? {
        val webView = webViewRef?.get() ?: return null
        return withContext(Dispatchers.Main.immediate) {
            runCatching { WebViewExportUtils.captureWebViewFullPageBitmap(webView) }.getOrNull()
        }
    }

    override suspend fun captureViewportThumbnail(): Bitmap? {
        val webView = webViewRef?.get() ?: return null
        return withContext(Dispatchers.Main.immediate) {
            val w = webView.width
            val h = webView.height
            if (w <= 0 || h <= 0) return@withContext null
            runCatching {
                val scale = (BrowserThumbnailStore.THUMB_W.toFloat() / w.toFloat()).coerceAtMost(1f)
                val bmp = Bitmap.createBitmap(
                    BrowserThumbnailStore.THUMB_W,
                    BrowserThumbnailStore.THUMB_H,
                    Bitmap.Config.RGB_565,
                )
                val canvas = android.graphics.Canvas(bmp)
                canvas.scale(scale, scale)
                canvas.translate(-webView.scrollX.toFloat(), -webView.scrollY.toFloat())
                webView.draw(canvas)
                bmp
            }.getOrNull()
        }
    }

    override fun createPrintDocumentAdapter(jobName: String): PrintDocumentAdapter? {
        return webViewRef?.get()?.createPrintDocumentAdapter(jobName)
    }

    override suspend fun exportSilentPdf(jobName: String, outputFile: File): File? {
        val webView = webViewRef?.get() ?: return null
        return withContext(Dispatchers.Main.immediate) {
            val adapter = webView.createPrintDocumentAdapter(jobName)
            SilentPdfPrinter.printToFile(adapter, outputFile)
        }
    }

    override fun saveWebArchive(outputFile: File, onComplete: (String?) -> Unit) {
        val webView = webViewRef?.get()
        if (webView == null) {
            onComplete(null)
            return
        }
        postOnMain {
            runCatching {
                webView.saveWebArchive(outputFile.absolutePath, false) { savedPath ->
                    onComplete(savedPath)
                }
            }.onFailure {
                onComplete(null)
            }
        }
    }

    override fun applySettings(
        settings: BrowserSettings,
        siteOverride: SiteOverride?,
        desktopOverride: Boolean,
        isAppDark: Boolean,
        isOnWifi: Boolean,
        allowFileAccessForLocal: Boolean,
    ) {
        webViewRef?.get()?.let { webView ->
            postOnMain {
                val effectiveJs = siteOverride?.javaScriptEnabled ?: settings.enableJavaScript
                val effectiveDesktop = siteOverride?.desktopSite ?: desktopOverride
                val blockImages = when (settings.imageLoadingPolicy) {
                    ImageLoadingPolicy.ALWAYS -> false
                    ImageLoadingPolicy.WIFI_ONLY -> !isOnWifi
                    ImageLoadingPolicy.NO_IMAGES -> true
                }
                val allowDark = !((siteOverride?.disableForceDark) == true) &&
                    (isAppDark || settings.forceDarkWebContent)

                webView.settings.apply {
                    javaScriptEnabled = effectiveJs
                    textZoom = settings.textSize.coerceIn(75, 160)
                    useWideViewPort = true
                    loadWithOverviewMode = effectiveDesktop
                    setSupportZoom(true)
                    builtInZoomControls = true
                    displayZoomControls = false
                    blockNetworkImage = blockImages
                    loadsImagesAutomatically = !blockImages
                    mediaPlaybackRequiresUserGesture = settings.mediaPlaybackRequiresUserGesture
                    cacheMode = WebSettings.LOAD_DEFAULT
                    allowFileAccess = allowFileAccessForLocal
                    setSupportMultipleWindows(true)
                    javaScriptCanOpenWindowsAutomatically = false
                }

                val ua = when {
                    effectiveDesktop -> BrowserSettings.DESKTOP_FALLBACK_UA
                    settings.effectiveUserAgent != null -> settings.effectiveUserAgent
                    else -> Utils.customUserAgent(webView)
                }
                if (ua != null && webView.settings.userAgentString != ua) {
                    webView.settings.userAgentString = ua
                }

                runCatching {
                    CookieManager.getInstance()
                        .setAcceptThirdPartyCookies(webView, !settings.blockThirdPartyCookies)
                }

                if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
                    runCatching {
                        WebSettingsCompat.setAlgorithmicDarkeningAllowed(webView.settings, allowDark)
                    }
                }
                if (WebViewFeature.isFeatureSupported(WebViewFeature.SAFE_BROWSING_ENABLE)) {
                    runCatching {
                        WebSettingsCompat.setSafeBrowsingEnabled(webView.settings, settings.enableSafeBrowsing)
                    }
                }
            }
        }
    }

    override fun findAllAsync(query: String, onResult: (activeOrdinal: Int, total: Int) -> Unit) {
        webViewRef?.get()?.let { webView ->
            postOnMain {
                webView.setFindListener { activeMatchOrdinal, numberOfMatches, _ ->
                    onResult(activeMatchOrdinal, numberOfMatches)
                }
                if (query.isBlank()) {
                    webView.clearMatches()
                    onResult(0, 0)
                } else {
                    webView.findAllAsync(query)
                }
            }
        }
    }

    override fun findNext(forward: Boolean) {
        webViewRef?.get()?.let { webView ->
            postOnMain { webView.findNext(forward) }
        }
    }

    override fun clearFindMatches() {
        webViewRef?.get()?.let { webView ->
            postOnMain {
                webView.clearMatches()
                webView.setFindListener(null)
            }
        }
    }

    override fun clearCache() {
        webViewRef?.get()?.let { webView ->
            postOnMain {
                webView.clearCache(true)
                webView.clearHistory()
                webView.clearFormData()
            }
        }
    }

    override fun evaluateJavascript(script: String, callback: (String?) -> Unit) {
        val webView = webViewRef?.get()
        if (webView != null) {
            postOnMain { webView.evaluateJavascript(script) { result -> callback(result) } }
        } else {
            callback(null)
        }
    }

    private fun postOnMain(action: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            action()
        } else {
            mainHandler.post(action)
        }
    }
}
