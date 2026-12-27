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

import android.content.Context
import android.content.MutableContextWrapper
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.annotation.MainThread
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.shifenmiao.webview.common.WebViewPool
import com.shifenmiao.webview.common.WebViewSettings

/**
 * 真多标签 LRU WebView 池 + Chromium `ProfileStore` 真无痕隔离管理器：
 * - 维护最多 [maxLiveViews] 个活跃 WebView（手机 3 个 / 平板 4 个），切标签保留独立 `BackForwardList` 与滚动进度，零重载；
 * - 超出 LRU 上限的后台标签调用 `saveState(Bundle)` 冻结历史栈与滚动位置，切回时 `restoreState(Bundle)` 恢复，避免 OOM；
 * - 隐私模式在支持 `MULTI_PROFILE` 的内核上自动绑定独立 `ProfileStore`（Cookie/Storage/Cache 完全隔离），退出即 `deleteProfile` 彻底销毁。
 */
internal class BrowserTabWebViewPool(
    private val appContext: Context,
) {
    data class AcquireResult(
        val webView: WebView,
        val isPrivate: Boolean,
        val alreadyLoaded: Boolean,
    )

    private data class LiveEntry(
        val key: String,
        val tabId: String,
        val isPrivate: Boolean,
        val webView: WebView,
    )

    private val mainHandler = Handler(Looper.getMainLooper())
    private val liveEntries = LinkedHashMap<String, LiveEntry>(6, 0.75f, true)
    private val frozenStates = LinkedHashMap<String, Bundle>(MAX_FROZEN_STATES + 2, 0.75f, true)

    private var activeKey: String? = null
    private var maxLiveViews: Int = 3
    private var allowBackgroundMediaPlay: Boolean = false
    private var usedPrivateModeWithoutMultiProfile: Boolean = false

    val supportsNativeMultiProfile: Boolean
        get() = WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)

    fun updateLimits(isWideLayout: Boolean, allowBackgroundPlay: Boolean) {
        maxLiveViews = if (isWideLayout) 4 else 3
        allowBackgroundMediaPlay = allowBackgroundPlay
    }

    @MainThread
    fun acquire(
        activityContext: Context,
        tabId: String,
        isPrivate: Boolean,
        configure: (WebView) -> Unit,
    ): AcquireResult {
        val key = keyOf(tabId, isPrivate)

        // 暂停旧活跃标签以降低后台 JS/渲染耗电
        if (activeKey != null && activeKey != key) {
            liveEntries[activeKey]?.let { prev ->
                if (!allowBackgroundMediaPlay) {
                    runCatching { prev.webView.onPause() }
                }
            }
        }

        val existing = liveEntries[key]
        if (existing != null) {
            activeKey = key
            rebindContext(existing.webView, activityContext)
            runCatching { existing.webView.onResume() }
            configure(existing.webView)
            return AcquireResult(existing.webView, isPrivate, alreadyLoaded = true)
        }

        evictOverflowIfNeeded(preserveKey = key)

        val view = createOrBorrowView(activityContext, isPrivate)
        configure(view)
        val restored = frozenStates.remove(key)?.let { bundle ->
            runCatching { view.restoreState(bundle) != null }.getOrDefault(false)
        } ?: false

        liveEntries[key] = LiveEntry(key, tabId, isPrivate, view)
        activeKey = key
        runCatching { view.onResume() }
        return AcquireResult(view, isPrivate, alreadyLoaded = restored)
    }

    @MainThread
    fun detachAllFromActivityContext() {
        liveEntries.values.forEach { entry ->
            (entry.webView.parent as? ViewGroup)?.removeView(entry.webView)
            (entry.webView.context as? MutableContextWrapper)?.baseContext = appContext
            if (!allowBackgroundMediaPlay) {
                runCatching { entry.webView.onPause() }
            }
        }
    }

    @MainThread
    fun resumeActive() {
        val entry = activeKey?.let { liveEntries[it] } ?: return
        runCatching { entry.webView.onResume() }
    }

    @MainThread
    fun pauseAllIfNeeded() {
        if (allowBackgroundMediaPlay) return
        liveEntries.values.forEach { entry ->
            runCatching { entry.webView.onPause() }
        }
    }

    @MainThread
    fun closeTab(tabId: String) {
        val keys = listOf(keyOf(tabId, false), keyOf(tabId, true))
        keys.forEach { key ->
            frozenStates.remove(key)
            val removed = liveEntries.remove(key)
            if (activeKey == key) activeKey = null
            if (removed != null) {
                disposeEntry(removed, allowRecycle = !removed.isPrivate && liveEntries.isEmpty())
            }
        }
    }

    @MainThread
    fun onRenderProcessGone(tabId: String, isPrivate: Boolean) {
        val key = keyOf(tabId, isPrivate)
        frozenStates.remove(key)
        val removed = liveEntries.remove(key)
        if (activeKey == key) activeKey = null
        if (removed != null) {
            (removed.webView.parent as? ViewGroup)?.removeView(removed.webView)
            runCatching { removed.webView.destroy() }
        }
    }

    /**
     * 退出隐私模式时彻底清理独立 Profile 的 Cookie / WebStorage / Cache。
     */
    fun destroyPrivateSession() {
        runOnMain {
            val privateKeys = liveEntries.values.filter { it.isPrivate }.map { it.key }
            privateKeys.forEach { key ->
                val removed = liveEntries.remove(key)
                if (activeKey == key) activeKey = null
                if (removed != null) {
                    disposeEntry(removed, allowRecycle = false)
                }
            }
            frozenStates.keys.removeAll { it.startsWith("priv:") }

            if (supportsNativeMultiProfile) {
                runCatching {
                    ProfileStore.getInstance().deleteProfile(INCOGNITO_PROFILE_NAME)
                }
            } else if (usedPrivateModeWithoutMultiProfile) {
                usedPrivateModeWithoutMultiProfile = false
                runCatching {
                    CookieManager.getInstance().removeSessionCookies(null)
                    CookieManager.getInstance().flush()
                }
            }
        }
    }

    fun clearAllBrowserStorage(
        clearCache: Boolean,
        clearCookiesAndSiteData: Boolean,
    ) {
        runOnMain {
            if (clearCache) {
                liveEntries.values.forEach { entry ->
                    runCatching { entry.webView.clearCache(true) }
                    runCatching { entry.webView.clearFormData() }
                }
            }
            if (clearCookiesAndSiteData) {
                runCatching {
                    val cm = CookieManager.getInstance()
                    cm.removeAllCookies(null)
                    cm.flush()
                }
                runCatching {
                    WebStorage.getInstance().deleteAllData()
                }
                if (supportsNativeMultiProfile) {
                    runCatching {
                        val store = ProfileStore.getInstance()
                        store.getProfile(INCOGNITO_PROFILE_NAME)?.let { profile ->
                            profile.cookieManager.removeAllCookies(null)
                            profile.cookieManager.flush()
                            profile.webStorage.deleteAllData()
                        }
                    }
                }
            }
        }
    }

    /** 仅清除指定站点的 Cookie 与 WebStorage（站点信息面板单站清理）。 */
    fun clearSiteDataForHost(host: String, originUrl: String) {
        if (host.isBlank()) return
        runOnMain {
            runCatching {
                val cm = CookieManager.getInstance()
                val cookieUrls = listOf("https://$host", "http://$host", "https://www.$host")
                cookieUrls.forEach { target ->
                    val raw = cm.getCookie(target).orEmpty()
                    raw.split(";").forEach { part ->
                        val name = part.substringBefore('=').trim()
                        if (name.isNotEmpty()) {
                            cm.setCookie(target, "$name=; Max-Age=0; Path=/")
                            cm.setCookie(target, "$name=; Max-Age=0; Domain=.$host; Path=/")
                        }
                    }
                }
                cm.flush()
            }
            runCatching {
                if (originUrl.startsWith("http://") || originUrl.startsWith("https://")) {
                    WebStorage.getInstance().deleteOrigin(originUrl)
                }
                WebStorage.getInstance().deleteOrigin("https://$host")
                WebStorage.getInstance().deleteOrigin("https://www.$host")
            }
        }
    }

    fun releaseAll(clearCacheOnExit: Boolean) {
        runOnMain {
            if (clearCacheOnExit) {
                liveEntries.values.forEach { entry ->
                    runCatching {
                        entry.webView.clearCache(true)
                        entry.webView.clearHistory()
                        entry.webView.clearFormData()
                    }
                }
            }
            var recycledOne = false
            val all = liveEntries.values.toList()
            liveEntries.clear()
            frozenStates.clear()
            activeKey = null
            all.forEach { entry ->
                val shouldRecycle = !entry.isPrivate && !recycledOne
                if (shouldRecycle) recycledOne = true
                disposeEntry(entry, allowRecycle = shouldRecycle)
            }
            if (supportsNativeMultiProfile) {
                runCatching { ProfileStore.getInstance().deleteProfile(INCOGNITO_PROFILE_NAME) }
            }
        }
    }

    private fun createOrBorrowView(activityContext: Context, isPrivate: Boolean): WebView {
        if (isPrivate) {
            val view = WebViewPool.create(MutableContextWrapper(appContext), Color.TRANSPARENT)
            rebindContext(view, activityContext)
            if (supportsNativeMultiProfile) {
                runCatching {
                    ProfileStore.getInstance().getOrCreateProfile(INCOGNITO_PROFILE_NAME)
                    WebViewCompat.setProfile(view, INCOGNITO_PROFILE_NAME)
                }
            } else {
                usedPrivateModeWithoutMultiProfile = true
            }
            WebViewSettings.applyCommonSettings(view, activityContext)
            return view
        }
        val view = if (liveEntries.none { !it.value.isPrivate }) {
            WebViewPool.borrowWarm(activityContext)
        } else {
            WebViewPool.create(MutableContextWrapper(appContext), Color.TRANSPARENT).also {
                rebindContext(it, activityContext)
                WebViewSettings.applyCommonSettings(it, activityContext)
            }
        }
        return view
    }

    private fun evictOverflowIfNeeded(preserveKey: String) {
        while (liveEntries.size >= maxLiveViews) {
            val eldest = liveEntries.entries.firstOrNull { it.key != preserveKey } ?: break
            val entry = eldest.value
            liveEntries.remove(eldest.key)
            val bundle = Bundle()
            val saved = runCatching { entry.webView.saveState(bundle) != null }.getOrDefault(false)
            if (saved && !entry.isPrivate) {
                frozenStates[entry.key] = bundle
                while (frozenStates.size > MAX_FROZEN_STATES) {
                    val oldestFrozen = frozenStates.keys.firstOrNull() ?: break
                    frozenStates.remove(oldestFrozen)
                }
            }
            disposeEntry(entry, allowRecycle = false)
        }
    }

    private fun disposeEntry(entry: LiveEntry, allowRecycle: Boolean) {
        val view = entry.webView
        (view.parent as? ViewGroup)?.removeView(view)
        if (allowRecycle) {
            WebViewPool.recycleWarm(view)
        } else {
            runCatching {
                view.stopLoading()
                view.webViewClient = WebViewClient()
                view.webChromeClient = WebChromeClient()
                view.setOnScrollChangeListener(null)
                view.setDownloadListener(null)
                (view.context as? MutableContextWrapper)?.baseContext = appContext
                view.destroy()
            }
        }
    }

    private fun rebindContext(webView: WebView, activityContext: Context) {
        (webView.parent as? ViewGroup)?.removeView(webView)
        (webView.context as? MutableContextWrapper)?.baseContext = activityContext
    }

    private fun keyOf(tabId: String, isPrivate: Boolean): String =
        "${if (isPrivate) "priv" else "std"}:$tabId"

    private fun runOnMain(action: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) action()
        else mainHandler.post(action)
    }

    companion object {
        private const val INCOGNITO_PROFILE_NAME = "onebox_incognito"
        private const val MAX_FROZEN_STATES = 12
    }
}
