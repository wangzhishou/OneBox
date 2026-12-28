/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.ads

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.google.android.gms.ads.MobileAds
import com.google.android.ump.ConsentDebugSettings
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.FormError
import com.google.android.ump.UserMessagingPlatform
import com.shifenmiao.base.utils.CoreUtils
import com.shifenmiao.interfaces.ads.AdsConsentService
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/**
 * google 渠道 AdMob UMP（GDPR 同意）与 MobileAds 共享懒初始化实现。
 * 非 EEA 用户 UMP 返回 NOT_REQUIRED 时不弹窗直接放行；EEA 用户同意结果由 UMP 缓存跨会话复用。
 */
@Singleton
class GmsAdConsentService @Inject constructor(
    @ApplicationContext private val context: Context,
) : AdsConsentService {

    private val consentInfo: ConsentInformation by lazy { UserMessagingPlatform.getConsentInformation(context) }
    private val mainHandler = Handler(Looper.getMainLooper())
    private val mutex = Mutex()

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // 构造期不在主线程触发 consentInfo.canRequestAds()，避免冷启动首帧主线程加载 UMP 与读 SharedPreferences；
    // 改为在 IO 线程立即异步读取本地已缓存的 UMP 同意态并回填，让老用户/非 EEA 用户无需干等 1200ms + 网络往返。
    private val _canRequestAdsFlow = MutableStateFlow(false)
    override val canRequestAdsFlow: StateFlow<Boolean> = _canRequestAdsFlow.asStateFlow()

    init {
        ioScope.launch {
            runCatching { syncConsentStateNow() }
                .onFailure { e -> Log.w(TAG, "cached UMP consent sync failed: ${e.message}") }
        }
    }

    private val sdkInitialized = AtomicBoolean(false)
    private var sdkInitializing = false
    private val sdkCallbacks = ArrayList<() -> Unit>()
    private var consentUpdatedInProcess = false

    override fun canRequestAds(): Boolean = consentInfo.canRequestAds()

    override fun isPrivacyOptionsRequired(): Boolean =
        consentInfo.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

    override fun initializeMobileAdsIfAllowed(onReady: () -> Unit): Boolean {
        if (!canRequestAds()) return false
        mainHandler.post {
            if (!canRequestAds()) return@post
            if (sdkInitialized.get()) {
                onReady()
                return@post
            }
            sdkCallbacks.add(onReady)
            if (sdkInitializing) return@post
            sdkInitializing = true
            MobileAds.initialize(context) {
                mainHandler.post {
                    sdkInitialized.set(true)
                    sdkInitializing = false
                    val callbacks = ArrayList(sdkCallbacks)
                    sdkCallbacks.clear()
                    callbacks.forEach { it() }
                }
            }
        }
        return true
    }

    override suspend fun requestConsentIfNeeded(activity: Activity): Boolean = mutex.withLock {
        if (CoreUtils.isShowPrivacyPolicyDialog()) return@withLock false
        if (!consentUpdatedInProcess) {
            val updated = updateConsentInfo(activity)
            if (updated) {
                showConsentFormIfRequired(activity)
                consentUpdatedInProcess = true
            } else {
                Log.w(TAG, "UMP consent info update failed; fall back to cached canRequestAds=${canRequestAds()}")
            }
        }
        val allowed = syncConsentStateNow()
        // 不在此处提前调 MobileAds.initialize()：真正请求/预加载广告时再由控制器按需懒初始化，
        // 避免仅完成 UMP 检查但用户从未滑到广告位时白白承担 AdMob SDK 初始化开销。
        allowed
    }

    override suspend fun showPrivacyOptions(activity: Activity): Boolean = mutex.withLock {
        withContext(Dispatchers.Main.immediate) {
            suspendCancellableCoroutine { cont ->
                runCatching {
                    UserMessagingPlatform.showPrivacyOptionsForm(activity) { formError ->
                        if (formError != null) Log.w(TAG, "privacy options form error: ${formError.message}")
                        if (cont.isActive) cont.resume(true)
                    }
                }.onFailure { e ->
                    Log.w(TAG, "showPrivacyOptionsForm failed: ${e.message}")
                    if (cont.isActive) cont.resume(false)
                }
            }
        }
        syncConsentStateNow()
    }

    private suspend fun updateConsentInfo(activity: Activity): Boolean =
        withContext(Dispatchers.Main.immediate) {
            suspendCancellableCoroutine { cont ->
                val onSuccess = ConsentInformation.OnConsentInfoUpdateSuccessListener {
                    if (cont.isActive) cont.resume(true)
                }
                val onFailure = ConsentInformation.OnConsentInfoUpdateFailureListener { error: FormError ->
                    Log.w(TAG, "UMP update failed code=${error.errorCode} msg=${error.message}")
                    if (cont.isActive) cont.resume(false)
                }
                runCatching {
                    consentInfo.requestConsentInfoUpdate(activity, buildRequestParams(), onSuccess, onFailure)
                }.onFailure { e ->
                    Log.w(TAG, "UMP requestConsentInfoUpdate exception: ${e.message}")
                    if (cont.isActive) cont.resume(false)
                }
            }
        }

    private suspend fun showConsentFormIfRequired(activity: Activity): Unit =
        withContext(Dispatchers.Main.immediate) {
            suspendCancellableCoroutine { cont ->
                runCatching {
                    UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { formError ->
                        if (formError != null) Log.w(TAG, "UMP consent form error: ${formError.message}")
                        if (cont.isActive) cont.resume(Unit)
                    }
                }.onFailure { e ->
                    Log.w(TAG, "loadAndShowConsentFormIfRequired exception: ${e.message}")
                    if (cont.isActive) cont.resume(Unit)
                }
            }
        }

    private fun buildRequestParams(): ConsentRequestParameters {
        val builder = ConsentRequestParameters.Builder().setTagForUnderAgeOfConsent(false)
        if (BuildConfig.DEBUG) {
            val forceEea = context.getSharedPreferences(DEBUG_PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_FORCE_EEA, false)
            if (forceEea) {
                val debugBuilder = ConsentDebugSettings.Builder(context)
                    .setDebugGeography(ConsentDebugSettings.DebugGeography.DEBUG_GEOGRAPHY_EEA)
                    .setForceTesting(true)
                val hashedId = context.getSharedPreferences(DEBUG_PREFS_NAME, Context.MODE_PRIVATE)
                    .getString("test_device_hash", null)
                if (!hashedId.isNullOrBlank()) debugBuilder.addTestDeviceHashedId(hashedId)
                builder.setConsentDebugSettings(debugBuilder.build())
            }
        }
        return builder.build()
    }

    private fun syncConsentStateNow(): Boolean {
        val allowed = canRequestAds()
        if (Looper.myLooper() == Looper.getMainLooper()) {
            _canRequestAdsFlow.value = allowed
        } else {
            mainHandler.post { _canRequestAdsFlow.value = allowed }
        }
        return allowed
    }

    companion object {
        private const val TAG = "GmsAdConsent"
        private const val DEBUG_PREFS_NAME = "debug_ump_consent"
        private const val KEY_FORCE_EEA = "force_eea"
    }
}
