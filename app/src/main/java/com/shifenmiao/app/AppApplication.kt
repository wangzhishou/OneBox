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

package com.shifenmiao.app

import android.app.LocaleManager
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.Process
import android.webkit.WebView
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import coil3.ImageLoader
import coil3.SingletonImageLoader
import com.arkivanov.decompose.DecomposeSettings
import com.arkivanov.decompose.ExperimentalDecomposeApi
import com.shifenmiao.ai.request.di.LocalLlmEntryPoint
import com.shifenmiao.app.functions.attachLogWriter
import com.shifenmiao.app.functions.injectBaseComponent
import com.shifenmiao.app.functions.registerSecurityProviders
import com.shifenmiao.app.functions.setupFlags
import com.shifenmiao.app.utils.isMain
import com.shifenmiao.base.BaseApplication
import com.shifenmiao.base.utils.CoreUtils
import com.shifenmiao.core.BuildConfig
import com.shifenmiao.database.AppDatabase
import com.shifenmiao.model.channel.FlavorType
import com.shifenmiao.model.event.AppEventBus
import com.shifenmiao.model.event.StartupTraceMarkEvent
import com.shifenmiao.model.wechat.Wechat
import com.shifenmiao.network.NetworkBuilder
import com.shifenmiao.storage.AppSharedStorage
import com.shifenmiao.webview.common.WebViewPool
import com.shifenmiao.app.BuildConfig as AppBuildConfig
import com.t8rin.imagetoolbox.core.crash.presentation.components.applyGlobalExceptionHandler
import com.t8rin.imagetoolbox.core.domain.performance.StartupTrace
import com.t8rin.imagetoolbox.core.domain.saving.KeepAliveService
import com.t8rin.imagetoolbox.core.utils.LocaleSwitchWatcher
import com.t8rin.imagetoolbox.core.utils.LocaleUtils
import com.t8rin.imagetoolbox.core.utils.initAppContext
import com.tencent.mmkv.MMKV
import dagger.Lazy
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject

@OptIn(ExperimentalDecomposeApi::class)
@HiltAndroidApp
class AppApplication : BaseApplication(), SingletonImageLoader.Factory {
    @Inject
    lateinit var imageLoader: Lazy<ImageLoader>

    // 壁纸可能早于图片工具首次请求 Coil。两条路径共用 Hilt 配置的同一实例。
    override fun newImageLoader(context: Context): ImageLoader = imageLoader.get()

    @Inject
    lateinit var keepAliveService: KeepAliveService
    private val backgroundInitStarted = AtomicBoolean(false)

    override fun onCreate() {
        super.onCreate()

        Wechat.applyChannelEnabled(enabled = AppBuildConfig.ENABLE_WECHAT)
        NetworkBuilder.setBaseUrl(AppBuildConfig.API_BASE_URL)

        StartupTrace.addFileSink(File(cacheDir, "startup_trace.log"))
        StartupTrace.addSink { entry ->
            AppEventBus.emitStartupTraceMark(
                StartupTraceMarkEvent(
                    stage = entry.stage,
                    totalMs = entry.totalMs,
                    deltaMs = entry.deltaMs,
                )
            )
        }
        StartupTrace.begin("AppApplication.onCreate")

        if (!isMain()) {
            StartupTrace.mark("AppApplication.non_main_process_exit")
            handleNonMainProcess(false)
            return
        }

        MMKV.initialize(this)
        StartupTrace.setEnabled(AppSharedStorage.loadStartupTraceOverlayEnabled())
        StartupTrace.mark("MMKV.initialize")
        val needShowPrivacyPolicyDialog = CoreUtils.isShowPrivacyPolicyDialog()
        initializeMainProcess(needShowPrivacyPolicyDialog)
        StartupTrace.mark("AppApplication.initializeMainProcess.done")
    }

    private fun handleNonMainProcess(needShowPrivacyPolicyDialog: Boolean) {
        if (needShowPrivacyPolicyDialog) {
            Process.killProcess(Process.myPid())
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // 语言在进程存活期间被切换(应用内选择或系统 per-app 语言设置):
        // Room/MMKV 按语言分库, Hilt 单例只在进程创建时注入, 需要冷重启整体切换到新语言数据源
        LocaleSwitchWatcher.onConfigurationChanged(this)
    }

    /**
     * 内存压力保命路径: 端侧 LLM Engine 持有数 GB native 权重, 系统内存紧张时
     * 主动释放比等进程被 LMK 杀掉代价小得多。
     * 触发级别: TRIM_MEMORY_MODERATE(60, 应用退到后台且系统内存紧张) 及以上
     * (含 TRIM_MEMORY_COMPLETE(80)); 前台级别(RUNNING_*)不触发, 避免打断正在进行的推理。
     * 经 OnDeviceLlmService 释放并同步加载状态; 国内渠道为 no-op。
     */
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_MODERATE) {
            releaseLocalLlmEngine()
        }
    }

    private fun releaseLocalLlmEngine() {
        val onDeviceLlmService = EntryPointAccessors.fromApplication(
            this,
            LocalLlmEntryPoint::class.java,
        ).onDeviceLlmService()
        CoroutineScope(Dispatchers.Default).launch {
            runCatching { onDeviceLlmService.releaseAll() }
                .onFailure { android.util.Log.w("AppApplication", "OnDeviceLlmService.releaseAll failed", it) }
        }
    }

    private fun initializeMainProcess(needShowPrivacyPolicyDialog: Boolean) {
        // 最先初始化 AppContext: LocaleUtils 在 API 33+ 需经它直查系统 LocaleManager
        initAppContext()
        // 国内渠道仅支持简体中文(国内后端无英文等其他语种数据), 启动即锁死数据源与请求 locale
        if (!FlavorType.fromName().isOverseas) {
            LocaleUtils.lockLocaleTag("zh-CN")
        }
        // 记录进程启动时的语言, 之后运行中语言变化会触发冷重启(见 onConfigurationChanged)
        LocaleSwitchWatcher.onProcessStart()
        applyLocaleFallbackIfNeeded()
        DecomposeSettings.update { it.copy(duplicateConfigurationsEnabled = true) }

        setupFlags()
        applyGlobalExceptionHandler()
        if (BuildConfig.DEBUG) {
            WebView.setWebContentsDebuggingEnabled(true)
        }
        if (needShowPrivacyPolicyDialog) {
            registerAgreePrivacyPolicyEventListenerIfNeeded()
        } else {
            startBackgroundInitIfNeeded()
        }
    }

    private fun registerAgreePrivacyPolicyEventListenerIfNeeded() {
        CoroutineScope(Dispatchers.Main).launch {
            AppEventBus.agreePrivacyPolicyEvents.collect { event ->
                if (event.isAgreed) {
                    startBackgroundInitIfNeeded()
                }
            }
        }
    }

    private     fun startBackgroundInitIfNeeded() {
        if (!backgroundInitStarted.compareAndSet(false, true)) return
        StartupTrace.mark("background_init.scheduled")
        WebViewPool.init(this)
        CoroutineScope(Dispatchers.IO).launch {
            StartupTrace.mark("background_init.started")
            // Stage 2-D：Room 预热必须排在最前，否则 Wechat.register / Security 等
            // 重操作会拖慢 IO 协程，main thread 抢在前面打开 Room，AppComponent ctor
            // 付 320ms。把 Room 预热拆出来在 background init 协程第一行就跑，
            // 让 IO 路径有 ~250ms 的领先优势。
            AppDatabase.getInstanceOrCreate(this@AppApplication)
            StartupTrace.mark("background_init.room_prewarmed")
            registerSecurityProviders()
            attachLogWriter()
            if (AppBuildConfig.ENABLE_WECHAT) {
                Wechat.register(this@AppApplication, Wechat.appId)
            }
            WebViewPool.initWhenIdle()
            injectBaseComponent()
            tryInvokeGoogleChannelInitializer()
            tryUploadFcmToken()
            StartupTrace.mark("background_init.completed")
        }
    }

    /**
     * 语言兜底:
     * - 国内渠道: 国内后端无英文等其他语种数据, 无论系统语言或历史 per-app 语言为何,
     *   无条件锁定 zh-CN, 自愈老版本/系统设置误切英文导致界面变英文且拉不到数据的问题。
     * - 海外渠道(google/foss): 用户从未手动选择过应用语言时, 系统语言非中文则兜底到
     *   en-US; 用户一旦选过语言(应用内选择页落 LANGUAGE_USER_CHOSEN 标记——含"跟随系统";
     *   或系统侧 per-app locales 非空), 本逻辑不再干预。
     *
     * API 33+ 必须直查/直写系统 LocaleManager: AppCompatDelegate 静态方法在
     * Application.onCreate 期间(尚无 Activity delegate)读恒为空、写为 no-op——
     * 之前因此每次冷启动都误判"从未选择", 虽没改成系统存储, 但会把
     * LocaleUtils 缓存错误覆写成 "en"(strings 与数据源语言不一致的根因)。
     */
    private fun applyLocaleFallbackIfNeeded() {
        val perAppTag: String? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getSystemService(LocaleManager::class.java)
                ?.applicationLocales
                ?.takeIf { !it.isEmpty }
                ?.toLanguageTags()
        } else {
            AppCompatDelegate.getApplicationLocales()
                .takeIf { !it.isEmpty }
                ?.toLanguageTags()
        }
        if (!FlavorType.fromName().isOverseas) {
            val isPerAppZhCn = perAppTag.equals("zh-CN", ignoreCase = true)
            val systemLocale = Resources.getSystem().configuration.locales[0]
            val isSystemZhCn = systemLocale?.language == Locale.CHINESE.language &&
                (systemLocale.country.isEmpty() || systemLocale.country.equals("CN", ignoreCase = true))
            val needsOverride = if (!perAppTag.isNullOrBlank()) !isPerAppZhCn else !isSystemZhCn
            if (needsOverride) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    getSystemService(LocaleManager::class.java).applicationLocales =
                        android.os.LocaleList.forLanguageTags("zh-CN")
                } else {
                    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("zh-CN"))
                }
                LocaleSwitchWatcher.onLocaleOverriddenAtStartup("zh-CN")
            }
            return
        }
        // 旧版语言列表同时有 en 和 en-US。locale config 现在只留 en-US，
        // 已保存的裸 en 要先改写，否则 Android 15 会因 locale 不在包内而 NPE。
        val migratedTag = perAppTag?.split(',')?.joinToString(",") { part ->
            if (part.equals("en", ignoreCase = true)) "en-US" else part
        }
        if (!perAppTag.isNullOrBlank() && migratedTag != perAppTag) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                getSystemService(LocaleManager::class.java).applicationLocales =
                    android.os.LocaleList.forLanguageTags(migratedTag)
            } else {
                AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(migratedTag))
            }
            LocaleSwitchWatcher.onLocaleOverriddenAtStartup(migratedTag!!)
            return
        }
        // 用户显式选择过语言(含"跟随系统")就不再干预;
        // 否则"跟随系统"的用户每次冷启动都会被强制改写语言
        if (AppSharedStorage.loadLanguageUserChosen()) return
        if (!perAppTag.isNullOrBlank()) return
        val systemLanguage = Resources.getSystem().configuration.locales[0]?.language
        if (systemLanguage == Locale.CHINESE.language) return
        val fallbackTag = "en-US"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getSystemService(LocaleManager::class.java).applicationLocales =
                android.os.LocaleList.forLanguageTags(fallbackTag)
        } else {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(fallbackTag))
        }
        // 启动期主动改写语言, 告知 watcher 避免被误判为运行中切换而触发重启
        LocaleSwitchWatcher.onLocaleOverriddenAtStartup(fallbackTag)
    }

    /**
     * 调用 google flavor 专属的 GoogleChannelInitializer (src/google/ 源集).
     * 用反射避免在 main 源集里硬引用 google-only 类, 国内 flavor 编译时找不到类也不报错.
     */
    private fun tryInvokeGoogleChannelInitializer() {
        if (!AppBuildConfig.ENABLE_GMS) return
        runCatching {
            val cls = Class.forName("com.shifenmiao.app.channel.GoogleChannelInitializer")
            // GoogleChannelInitializer 是 Kotlin object, tryInit 是单例的实例方法,
            // 必须取 INSTANCE 作为接收者, 传 null 会抛 IllegalArgumentException
            val instance = cls.getDeclaredField("INSTANCE").get(null)
            val method = cls.getMethod("tryInit", android.content.Context::class.java)
            method.invoke(instance, this)
        }.onFailure {
            android.util.Log.w("AppApplication", "GoogleChannelInitializer invoke failed", it)
        }
    }

    /**
     * google 渠道 FCM token 冷启动补报 (src/google/ 源集, 反射调用)。
     * 必须在 MMKV.initialize 之后调用(只挂在 startBackgroundInitIfNeeded 里);
     * 非 google flavor 直接短路返回，避免冷启动反射抛 ClassNotFoundException。
     */
    private fun tryUploadFcmToken() {
        if (!AppBuildConfig.ENABLE_GMS) return
        runCatching {
            val cls = Class.forName("com.shifenmiao.app.push.FcmTokenUploader")
            val instance = cls.getDeclaredField("INSTANCE").get(null)
            val method = cls.getMethod("tryUpload", android.content.Context::class.java)
            method.invoke(instance, this)
        }.onFailure {
            android.util.Log.w("AppApplication", "FcmTokenUploader invoke failed", it)
        }
    }

}
