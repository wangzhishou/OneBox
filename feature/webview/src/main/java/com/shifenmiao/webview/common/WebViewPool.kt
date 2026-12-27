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

package com.shifenmiao.webview.common

import android.annotation.SuppressLint
import android.content.Context
import android.content.MutableContextWrapper
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.os.MessageQueue
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.annotation.MainThread
import androidx.web.WebContentView
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewOutcomeReceiver
import androidx.webkit.WebViewStartUpConfig
import androidx.webkit.WebViewStartUpResult
import androidx.webkit.WebViewStartupException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.shifenmiao.webview.diagnostics.WebViewDiagnostics
import com.shifenmiao.webview.utils.Utils
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

private const val TAG = "WebViewPool"

/**
 * WebView 通用配置工具
 */
object WebViewSettings {

    /**
     * 应用通用的 WebView 设置
     *
     * @param webView 要配置的 WebView
     * @param context Context，用于获取缓存路径等
     */
    @SuppressLint("SetJavaScriptEnabled")
    fun applyCommonSettings(webView: WebView, context: Context) {
        webView.settings.apply {
            // 基础设置（安全与现代浏览基线：默认 LOAD_DEFAULT 防读脏缓存，启用双指缩放不显示悬浮按钮）
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = true
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE

            // 缓存（严格遵守 HTTP 缓存头，避免动态网页长期不更新）
            cacheMode = WebSettings.LOAD_DEFAULT

            // 缩放设置（允许双指缩放但隐藏原生 +/- 浮标）
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false

            // 文本和字体
            textZoom = 100
            defaultFontSize = 16
            minimumFontSize = 12
            defaultTextEncodingName = "utf-8"

            // 图片加载
            loadsImagesAutomatically = true

            // 窗口和布局（开启多窗口桥接，禁止非用户手势自动弹窗）
            setSupportMultipleWindows(true)
            javaScriptCanOpenWindowsAutomatically = false
            layoutAlgorithm = WebSettings.LayoutAlgorithm.NORMAL
            loadWithOverviewMode = false
            useWideViewPort = true

            // 地理位置与媒体
            setGeolocationEnabled(true)
            mediaPlaybackRequiresUserGesture = true

            // 焦点
            setNeedInitialFocus(true)

            // 自定义 UA（基于系统默认 UA 仅拼接一次）
            userAgentString = Utils.customUserAgent(webView)
        }
        if (androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.SAFE_BROWSING_ENABLE)) {
            runCatching { androidx.webkit.WebSettingsCompat.setSafeBrowsingEnabled(webView.settings, true) }
        }
    }
}

/**
 * WebView 内核预热与视图工厂。
 *
 * 页面会话由 PersistentWebView 管理，这里不持有或复用页面视图。
 */
object WebViewPool {

    private val isInitialized = AtomicBoolean(false)

    /** 预热是否已经发起过（与"是否已完成"分开：startUpWebView 是异步的） */
    private val isStartupRequested = AtomicBoolean(false)
    private val _engineReadyFlow = MutableStateFlow(false)
    val engineReadyFlow: StateFlow<Boolean> = _engineReadyFlow.asStateFlow()

    /** 空闲热实例池：仅在引擎预热完成后于主线程空闲时填充，容量 1，仅由主线程访问。 */
    private val idleWarmViews = ArrayList<WebView>(2)
    private var idlePrewarmScheduled = false

    private var applicationContext: Context? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    private val startupExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "WebViewPool-Startup").apply {
            isDaemon = true
        }
    }

    /**
     * 初始化（应在 Application 中调用）
     */
    fun init(context: Context) {
        if (isInitialized.compareAndSet(false, true)) {
            applicationContext = context.applicationContext
            // 打一行内核信息（debug 构建）：版本、Chromium 主版本、是否具备 mermaid 所需的 ES2020。
            // 国内渠道没有任何回传通道，这是目前唯一能看到"设备上到底是什么内核"的地方。
            WebViewDiagnostics.logKernelInfo(context)
        }
    }

    /**
     * 在主线程空闲时预热 WebView 内核
     *
     * 优先走官方的 [WebViewCompat.startUpWebView]（androidx.webkit 1.16.0 起 stable）。
     * 官方文档明确说明：隐式启动 WebView 是 "entirely on the main thread" 的，
     * 会 "drastically increases the risk of Application Not Responding (ANRs)"；
     * 而靠 getUserAgentString() 之类的手工预热属于 "unsupported practices"，
     * 行为可能在后续 WebView 版本里变化。startUpWebView 把启动负载挪到后台线程并分块执行
     * （UI 线程那部分由 androidx.webkit 按当前内核能力决定怎么切）。
     *
     * 老内核上如果这一步失败，回退到原来的手工预热，保证引擎照样被拉起来。
     */
    fun initWhenIdle() {
        if (!isInitialized.get()) return
        if (isStartupRequested.get()) return

        val context = applicationContext ?: return

        mainHandler.post {
            Looper.myQueue().addIdleHandler(object : MessageQueue.IdleHandler {
                override fun queueIdle(): Boolean {
                    if (isStartupRequested.compareAndSet(false, true)) {
                        startUpEngine(context)
                    }
                    return false
                }
            })
        }
    }

    /**
     * 走官方启动路径；失败则回退手工预热。
     *
     * 用的是接 [WebViewOutcomeReceiver] 的那个重载 —— 另一个接
     * [WebViewCompat.WebViewStartUpCallback] 的重载在 androidx.webkit 1.17.1 里
     * 仍标着 `@ExperimentalAsyncStartUp`（lint 会以 UnsafeOptInUsageError 拦下），
     * OutcomeReceiver 这个才是 stable 的。重载有二义性，所以接收器必须写成显式的 object 表达式。
     */
    private fun startUpEngine(context: Context) {
        val started = runCatching {
            val config = WebViewStartUpConfig.Builder(startupExecutor).build()
            WebViewCompat.startUpWebView(
                context,
                config,
                object : WebViewOutcomeReceiver<WebViewStartUpResult, WebViewStartupException> {
                    override fun onResult(result: WebViewStartUpResult) {
                        Log.d(TAG, "startUpWebView finished: $result")
                        notifyEngineReady()
                    }

                    override fun onError(error: WebViewStartupException) {
                        Log.w(TAG, "startUpWebView failed", error)
                        // 启动失败不阻塞后续 new WebView()：那条路会自己触发隐式启动
                        notifyEngineReady()
                    }
                }
            )
        }.isSuccess

        if (!started) {
            warmUpEngine(context)
        }
    }

    /**
     * 老内核的兜底预热：创建临时 WebView，加载空白页触发引擎初始化，然后销毁
     */
    private fun warmUpEngine(context: Context) {
        mainHandler.post {
            val tempWebView = WebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(0, 0)
                loadUrl("about:blank")
            }
            // 引擎初始化在 WebView 构造时已完成，loadUrl 进一步确保渲染管线就绪
            // 延迟销毁，确保内核初始化充分完成
            mainHandler.postDelayed({
                tempWebView.stopLoading()
                tempWebView.destroy()
                notifyEngineReady()
            }, 1000)
        }
    }

    private fun notifyEngineReady() {
        _engineReadyFlow.value = true
        scheduleIdleInstancePrewarm()
    }

    /**
     * 引擎预热完成后，等主线程空闲再预建 1 个热实例并预配通用 settings。
     * 不提前引擎预热时机；实例预热不发额外导航，避免与浏览器首屏加载争用绘制管线。
     */
    private fun scheduleIdleInstancePrewarm() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { scheduleIdleInstancePrewarm() }
            return
        }
        if (idlePrewarmScheduled || idleWarmViews.isNotEmpty()) return
        idlePrewarmScheduled = true
        mainHandler.postDelayed({
            Looper.myQueue().addIdleHandler(object : MessageQueue.IdleHandler {
                override fun queueIdle(): Boolean {
                    idlePrewarmScheduled = false
                    val context = applicationContext ?: return false
                    if (idleWarmViews.isEmpty()) {
                        val t0 = SystemClock.uptimeMillis()
                        val view = createWarmInstance(context)
                        idleWarmViews.add(view)
                        Log.d(TAG, "idle warm WebView instance ready in ${SystemClock.uptimeMillis() - t0}ms")
                    }
                    return false
                }
            })
        }, IDLE_PREWARM_DELAY_MS)
    }

    private fun createWarmInstance(context: Context): WebView {
        return WebViewPool.create(MutableContextWrapper(context), Color.TRANSPARENT).apply {
            visibility = View.VISIBLE
            WebViewSettings.applyCommonSettings(this, context)
        }
    }

    /**
     * 借出一个热 WebView：优先取空闲池实例，没有则立即新建。
     * 返回实例尚未配置业务 client，调用方负责设置 client 并 attach。
     */
    @MainThread
    fun borrowWarm(context: Context): WebView {
        val t0 = SystemClock.uptimeMillis()
        val reused = idleWarmViews.isNotEmpty()
        val view = if (reused) idleWarmViews.removeAt(idleWarmViews.lastIndex) else {
            WebViewPool.create(MutableContextWrapper(applicationContext ?: context), Color.TRANSPARENT)
        }
        (view.parent as? ViewGroup)?.removeView(view)
        (view.context as? MutableContextWrapper)?.baseContext = context
        view.visibility = View.VISIBLE
        Log.d(TAG, "borrowWarm reused=$reused cost=${SystemClock.uptimeMillis() - t0}ms")
        return view
    }

    /**
     * 组件销毁时归还 WebView 到热实例池：清理旧业务回调与上下文引用，重载 about:blank 保持渲染进程热备。
     * 若池已满则直接销毁，避免常驻多个实例。
     */
    fun recycleWarm(webView: WebView?) {
        if (webView == null) return
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { recycleWarm(webView) }
            return
        }
        val appContext = applicationContext ?: run {
            (webView.parent as? ViewGroup)?.removeView(webView)
            webView.destroy()
            return
        }
        (webView.parent as? ViewGroup)?.removeView(webView)
        webView.stopLoading()
        webView.webViewClient = WebViewClient()
        webView.webChromeClient = WebChromeClient()
        webView.setOnScrollChangeListener(null)
        webView.clearHistory()
        webView.setBackgroundColor(Color.TRANSPARENT)
        (webView.context as? MutableContextWrapper)?.baseContext = appContext
        webView.loadUrl("about:blank")
        if (idleWarmViews.size < MAX_IDLE_WARM_VIEWS && idleWarmViews.none { it === webView }) {
            idleWarmViews.add(webView)
        } else {
            webView.destroy()
        }
    }

    // ======================== WebView 工厂 ========================

    /**
     * 创建新的 WebView 实例
     *
     * 每次调用都会创建全新的 WebContentView，不会复用旧实例。
     *
     * @param context Context
     * @param backgroundColor 背景色
     * @return 全新的 WebView 实例
     */
    fun create(context: Context, backgroundColor: Int = Color.TRANSPARENT): WebContentView {
        return WebContentView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(backgroundColor)
            // 这里是全应用唯一的 WebView 工厂，埋点挂这一次就覆盖了所有页面。
            // 内部按 debug 构建 + 内核能力双重判断，正式包是空操作。
            WebViewDiagnostics.attachPageMetrics(this, tag = "webview")
        }
    }

    private const val MAX_IDLE_WARM_VIEWS = 1
    private const val IDLE_PREWARM_DELAY_MS = 200L
}
