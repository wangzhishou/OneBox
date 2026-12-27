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

package com.wanbaohe.webview.browser.engine

import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.os.Message
import android.view.View
import android.webkit.ConsoleMessage
import android.webkit.GeolocationPermissions
import android.webkit.HttpAuthHandler
import android.webkit.JavascriptInterface
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import com.shifenmiao.webview.R
import com.shifenmiao.webview.browser.BrowserComponent
import com.shifenmiao.webview.browser.BrowserPageError
import com.shifenmiao.webview.browser.ConsoleLogEntry
import com.shifenmiao.webview.browser.ExternalAppPolicy
import com.shifenmiao.webview.browser.HttpAuthPrompt
import com.shifenmiao.webview.browser.JsDialogPrompt
import com.shifenmiao.webview.browser.JsDialogType
import com.shifenmiao.webview.browser.SitePermissionKind
import com.shifenmiao.webview.browser.SitePermissionPrompt
import com.shifenmiao.webview.browser.SslErrorPrompt
import com.shifenmiao.webview.browser.WebHitTestKind
import com.shifenmiao.webview.browser.WebHitTestTarget
import com.shifenmiao.webview.browser.extractNormalizedHost
import com.shifenmiao.webview.resource.WebResourceEngine
import com.wanbaohe.webview.browser.ExternalAppInterceptor

/**
 * 浏览器完整 `WebViewClient`：
 * - 接入 [WebResourceEngine] 与 [BrowserAdBlocker]（按站点白名单与总开关生效并计数）；
 * - 接管主帧错误页、SSL 证书安全提示、HTTP Basic Auth、外部协议三档策略、渲染进程崩溃自愈；
 * - 页面完成时按需注入极简微脚本（强制缩放 / 解除复制限制 / 高清 Favicon 提取）。
 */
internal class BrowserWebViewClientImpl(
    private val component: BrowserComponent,
    private val resourceEngine: WebResourceEngine,
    private val onAddressUpdate: (String) -> Unit,
    private val onRenderProcessCrash: () -> Unit,
) : WebViewClient() {

    override fun shouldInterceptRequest(
        view: WebView?,
        request: WebResourceRequest,
    ): WebResourceResponse? {
        resourceEngine.intercept(request)?.let { return it }

        val state = component.state.value
        val host = state.currentHost
        val adBlockEnabled = state.settings.blockAds && state.siteOverrides[host]?.disableAdBlock != true
        if (adBlockEnabled && BrowserAdBlocker.shouldBlock(request, host)) {
            component.onAdRequestBlocked()
            return BrowserAdBlocker.emptyResponse(request.url)
        }
        return null
    }

    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
        super.onPageStarted(view, url, favicon)
        component.onPageStarted(url)
        url?.let(onAddressUpdate)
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
            injectPageEnhancementScripts(view, url)
        }
        onAddressUpdate(url ?: "")
    }

    private fun injectPageEnhancementScripts(view: WebView, url: String?) {
        if (url.isNullOrBlank() || url == "about:blank") return
        val settings = component.state.value.settings
        if (settings.forceEnableZoom) {
            view.evaluateJavascript(BrowserScripts.FORCE_ZOOM_SCRIPT, null)
        }
        if (settings.unlockCopyPaste) {
            view.evaluateJavascript(BrowserScripts.UNLOCK_COPY_PASTE_SCRIPT, null)
        }
        if (url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)) {
            view.evaluateJavascript(BrowserScripts.EXTRACT_BEST_FAVICON_SCRIPT) { raw ->
                val resolved = decodeJsString(raw)?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
                if (resolved != null) {
                    component.onFaviconResolved(url, resolved)
                }
            }
        }
    }

    override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
        super.onReceivedError(view, request, error)
        if (request?.isForMainFrame != true) return
        val failingUrl = request.url?.toString().orEmpty()
        if (failingUrl.isBlank() || failingUrl == "about:blank") return
        val code = error?.errorCode ?: ERROR_UNKNOWN
        val ctx = view?.context
        val message = when (code) {
            ERROR_HOST_LOOKUP -> ctx?.getString(R.string.browser_err_dns) ?: "DNS lookup failed"
            ERROR_CONNECT -> ctx?.getString(R.string.browser_err_connect) ?: "Connection failed"
            ERROR_TIMEOUT -> ctx?.getString(R.string.browser_err_timeout) ?: "Connection timed out"
            ERROR_BAD_URL -> ctx?.getString(R.string.browser_err_bad_url) ?: "Invalid URL"
            ERROR_FAILED_SSL_HANDSHAKE -> ctx?.getString(R.string.browser_err_ssl) ?: "SSL handshake failed"
            else -> ctx?.getString(R.string.browser_err_generic) ?: "Page failed to load"
        }
        val details = error?.description?.toString()?.takeIf { it.isNotBlank() } ?: "ERR_CODE_$code"
        component.onPageError(
            BrowserPageError(
                url = failingUrl,
                message = message,
                details = details,
                errorCode = code,
            )
        )
    }

    override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler?, error: SslError?) {
        if (handler == null) return
        val url = error?.url.orEmpty().ifBlank { component.state.value.currentUrl }
        val host = url.extractNormalizedHost()
        val ctx = view?.context
        val reason = when (error?.primaryError) {
            SslError.SSL_UNTRUSTED -> ctx?.getString(R.string.browser_ssl_untrusted) ?: "Certificate untrusted"
            SslError.SSL_EXPIRED -> ctx?.getString(R.string.browser_ssl_expired) ?: "Certificate expired"
            SslError.SSL_IDMISMATCH -> ctx?.getString(R.string.browser_ssl_mismatch) ?: "Hostname mismatch"
            SslError.SSL_NOTYETVALID -> ctx?.getString(R.string.browser_ssl_not_yet_valid) ?: "Not yet valid"
            else -> ctx?.getString(R.string.browser_ssl_generic) ?: "SSL certificate error"
        }
        component.onSslErrorReceived(
            SslErrorPrompt(
                host = host.ifBlank { url },
                url = url,
                reason = reason,
                handler = handler,
            )
        )
    }

    override fun onReceivedHttpAuthRequest(
        view: WebView?,
        handler: HttpAuthHandler?,
        host: String?,
        realm: String?,
    ) {
        if (handler == null) return
        component.onHttpAuthRequested(
            HttpAuthPrompt(
                host = host.orEmpty(),
                realm = realm.orEmpty(),
                handler = handler,
            )
        )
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
        val policy = component.state.value.settings.externalAppPolicy
        if (policy == ExternalAppPolicy.BLOCK_ALL) return true
        val scheme = uri.scheme?.lowercase().orEmpty()
        if (policy == ExternalAppPolicy.SYSTEM_ONLY && !ExternalAppInterceptor.isSystemCommunicationScheme(scheme)) {
            return true
        }
        val context = view?.context ?: return true
        ExternalAppInterceptor.inspect(context, uri)?.let { request ->
            component.onExternalAppLinkIntercepted(request)
        }
        return true
    }

    override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
        val didCrash = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) detail?.didCrash() == true else true
        component.onRenderProcessGone(didCrash)
        onRenderProcessCrash()
        return true
    }

    private fun reveal(view: WebView?, url: String?) {
        if (url.isNullOrBlank() || url == "about:blank") return
        view?.visibility = View.VISIBLE
    }

    private fun decodeJsString(raw: String?): String? {
        if (raw.isNullOrBlank() || raw == "null" || raw == "undefined") return null
        return runCatching { org.json.JSONTokener(raw).nextValue()?.toString() }.getOrNull() ?: raw.trim('"')
    }
}

/**
 * 浏览器完整 `WebChromeClient`：
 * - 文件选择 `<input type="file">`；
 * - H5 视频全屏（`onShowCustomView` / `onHideCustomView`）；
 * - WebRTC / 定位 / DRM 运行时权限弹窗与单站记忆；
 * - 多窗口 `onCreateWindow`（拦截非用户手势广告弹窗，支持新标签或 OAuth 浮窗）；
 * - JS Alert / Confirm / Prompt 玻璃弹窗与防弹窗轰炸抑制；
 * - SPA 标题实时更新与 Console 日志采集（开发者工具）。
 */
internal class BrowserWebChromeClientImpl(
    private val component: BrowserComponent,
    private val onShowFileChooserRequest: (
        callback: ValueCallback<Array<Uri>>,
        params: FileChooserParams?,
    ) -> Boolean,
    private val onEnterFullscreen: (View, CustomViewCallback) -> Unit,
    private val onExitFullscreen: () -> Unit,
    private val onCreatePopupWindow: (Message) -> Boolean,
) : WebChromeClient() {

    override fun onProgressChanged(view: WebView?, newProgress: Int) {
        component.onProgressChanged(newProgress)
    }

    override fun onReceivedTitle(view: WebView?, title: String?) {
        super.onReceivedTitle(view, title)
        if (!title.isNullOrBlank() && title != "about:blank") {
            component.onPageTitleReceived(view?.url, title)
        }
    }

    override fun onShowFileChooser(
        webView: WebView?,
        filePathCallback: ValueCallback<Array<Uri>>?,
        fileChooserParams: FileChooserParams?,
    ): Boolean {
        if (filePathCallback == null) return false
        return onShowFileChooserRequest(filePathCallback, fileChooserParams)
    }

    override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
        if (view == null || callback == null) return
        onEnterFullscreen(view, callback)
    }

    override fun onHideCustomView() {
        onExitFullscreen()
    }

    override fun onGeolocationPermissionsShowPrompt(
        origin: String?,
        callback: GeolocationPermissions.Callback?,
    ) {
        if (origin.isNullOrBlank() || callback == null) return
        val host = origin.extractNormalizedHost().ifBlank { origin }
        val remembered = component.state.value.siteOverrides[host]?.allowLocation
        if (remembered != null) {
            callback.invoke(origin, remembered, false)
            return
        }
        component.onSitePermissionRequested(
            SitePermissionPrompt(
                host = host,
                origin = origin,
                kind = SitePermissionKind.GEOLOCATION,
                geoCallback = callback,
            )
        )
    }

    override fun onPermissionRequest(request: PermissionRequest?) {
        if (request == null) return
        val resources = request.resources ?: emptyArray()
        val hasVideo = resources.contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE)
        val hasAudio = resources.contains(PermissionRequest.RESOURCE_AUDIO_CAPTURE)
        val hasDrm = resources.contains(PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID)
        val origin = request.origin?.toString().orEmpty()
        val host = origin.extractNormalizedHost().ifBlank { origin }

        val kind = when {
            hasVideo && hasAudio -> SitePermissionKind.CAMERA_AND_MIC
            hasVideo -> SitePermissionKind.CAMERA
            hasAudio -> SitePermissionKind.MICROPHONE
            hasDrm -> SitePermissionKind.PROTECTED_MEDIA
            else -> {
                request.deny()
                return
            }
        }
        if (kind != SitePermissionKind.PROTECTED_MEDIA) {
            val remembered = component.state.value.siteOverrides[host]?.allowCameraMic
            if (remembered != null) {
                if (remembered) request.grant(resources) else request.deny()
                return
            }
        }
        component.onSitePermissionRequested(
            SitePermissionPrompt(
                host = host,
                origin = origin,
                kind = kind,
                webPermissionRequest = request,
            )
        )
    }

    override fun onCreateWindow(
        view: WebView?,
        isDialog: Boolean,
        isUserGesture: Boolean,
        resultMsg: Message?,
    ): Boolean {
        if (!isUserGesture || resultMsg == null) return false
        // 优先提取普通 target="_blank" 链接直接开新标签；需 opener 通信的 window.open 交给 OAuth 浮窗 WebView
        val hit = view?.hitTestResult
        val href = hit?.extra?.takeIf {
            (hit.type == WebView.HitTestResult.SRC_ANCHOR_TYPE ||
                hit.type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE) &&
                (it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true))
        }
        if (href != null && !isDialog) {
            component.addTab(url = href)
            return false
        }
        return onCreatePopupWindow(resultMsg)
    }

    override fun onJsAlert(view: WebView?, url: String?, message: String?, result: JsResult?): Boolean {
        if (result == null) return false
        return component.onJsDialogRequested(
            JsDialogPrompt(
                type = JsDialogType.ALERT,
                host = url.orEmpty().extractNormalizedHost(),
                message = message.orEmpty(),
                result = result,
            )
        )
    }

    override fun onJsConfirm(view: WebView?, url: String?, message: String?, result: JsResult?): Boolean {
        if (result == null) return false
        return component.onJsDialogRequested(
            JsDialogPrompt(
                type = JsDialogType.CONFIRM,
                host = url.orEmpty().extractNormalizedHost(),
                message = message.orEmpty(),
                result = result,
            )
        )
    }

    override fun onJsPrompt(
        view: WebView?,
        url: String?,
        message: String?,
        defaultValue: String?,
        result: JsPromptResult?,
    ): Boolean {
        if (result == null) return false
        return component.onJsDialogRequested(
            JsDialogPrompt(
                type = JsDialogType.PROMPT,
                host = url.orEmpty().extractNormalizedHost(),
                message = message.orEmpty(),
                defaultValue = defaultValue.orEmpty(),
                promptResult = result,
            )
        )
    }

    override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
        if (consoleMessage != null) {
            component.recordConsoleLog(
                ConsoleLogEntry(
                    level = consoleMessage.messageLevel()?.name ?: "LOG",
                    message = consoleMessage.message().orEmpty(),
                    source = consoleMessage.sourceId().orEmpty().substringAfterLast('/'),
                    lineNumber = consoleMessage.lineNumber(),
                )
            )
        }
        return true
    }
}

/**
 * 前端 `blob:` 下载链接回传桥接。
 */
internal class BlobDownloadJsBridge(
    private val onBlobReady: (dataUri: String, fileName: String, mimeType: String) -> Unit,
) {
    @JavascriptInterface
    fun onBlobData(dataUri: String?, fileName: String?, mimeType: String?) {
        if (dataUri.isNullOrBlank()) return
        onBlobReady(dataUri, fileName.orEmpty(), mimeType.orEmpty())
    }
}

internal fun WebView.inspectHitTestTarget(): WebHitTestTarget? {
    val result = hitTestResult ?: return null
    val extra = result.extra?.takeIf { it.isNotBlank() } ?: return null
    return when (result.type) {
        WebView.HitTestResult.SRC_ANCHOR_TYPE -> WebHitTestTarget(
            kind = WebHitTestKind.LINK,
            extra = extra,
            linkUrl = extra,
        )
        WebView.HitTestResult.IMAGE_TYPE -> WebHitTestTarget(
            kind = WebHitTestKind.IMAGE,
            extra = extra,
            imageUrl = extra,
        )
        WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE -> WebHitTestTarget(
            kind = WebHitTestKind.IMAGE_LINK,
            extra = extra,
            linkUrl = extra,
            imageUrl = extra,
        )
        WebView.HitTestResult.PHONE_TYPE -> WebHitTestTarget(
            kind = WebHitTestKind.PHONE,
            extra = extra,
        )
        WebView.HitTestResult.EMAIL_TYPE -> WebHitTestTarget(
            kind = WebHitTestKind.EMAIL,
            extra = extra,
        )
        else -> null
    }
}
