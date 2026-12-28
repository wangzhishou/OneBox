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

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.bytedance.sdk.openadsdk.TTAdConfig
import com.bytedance.sdk.openadsdk.TTAdConstant
import com.bytedance.sdk.openadsdk.TTAdSdk
import com.bytedance.sdk.openadsdk.TTCustomController
import com.bytedance.sdk.openadsdk.mediation.init.IMediationPrivacyConfig
import com.bytedance.sdk.openadsdk.mediation.init.MediationPrivacyConfig
import com.shifenmiao.base.utils.CoreUtils
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 国内 6 渠道 GroMore / 穿山甲 SDK 统一懒初始化器。
 *
 * 供信息流 [GmInlineAdController] 与激励视频（`feature/ad-watch` 的 `GmRewardedAdController`）共享同一份
 * 初始化状态机与隐私合规配置，避免两处重复调用 `TTAdSdk.init/start` 或配置漂移。
 *
 * 合规红线：
 * 1. 用户未同意隐私协议前绝不触达 `TTAdSdk.init/start`；
 * 2. 关闭位置、应用列表、电话状态、WiFi 状态、外置存储、ANDROID_ID、录音权限、消息推送及 OAID 采集；
 * 3. `TTAdSdk.Callback` 可能从子线程回调，所有状态流转与回调派发统一收口到主线程保证线程安全。
 */
@Singleton
class GroMoreSdkInitializer @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    private data class PendingStart(
        val onSuccess: () -> Unit,
        val onFailure: (code: Int, msg: String?) -> Unit,
    )

    private val mainHandler = Handler(Looper.getMainLooper())
    private val sdkStarted = AtomicBoolean(false)
    private var sdkStarting = false
    private var startGeneration = 0L
    private var startTimeoutRunnable: Runnable? = null
    private val pendingStarts = ArrayList<PendingStart>()

    private inline fun onMain(crossinline block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post { block() }
        }
    }

    private fun cancelStartTimeout() {
        startTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
        startTimeoutRunnable = null
    }

    private fun dispatchSuccess(callbacks: List<PendingStart>) {
        callbacks.forEach { cb ->
            runCatching { cb.onSuccess() }
                .onFailure { e -> Log.w(TAG, "onSuccess callback error: ${e.message}") }
        }
    }

    private fun dispatchFailure(callbacks: List<PendingStart>, code: Int, msg: String?) {
        callbacks.forEach { cb ->
            runCatching { cb.onFailure(code, msg) }
                .onFailure { e -> Log.w(TAG, "onFailure callback error: ${e.message}") }
        }
    }

    /**
     * 确保 GroMore SDK 已完成 init + start；所有回调保证在主线程执行。
     * 未同意隐私协议时立即拒绝并不触发任何 SDK 调用；内置启动超时兜底防止弱网永久挂起。
     */
    fun ensureStarted(
        onSuccess: () -> Unit,
        onFailure: (code: Int, msg: String?) -> Unit = { _, _ -> },
    ) {
        onMain {
            if (CoreUtils.isShowPrivacyPolicyDialog()) {
                runCatching { onFailure(ERR_PRIVACY_NOT_ACCEPTED, "privacy_not_accepted") }
                    .onFailure { e -> Log.w(TAG, "onFailure callback error: ${e.message}") }
                return@onMain
            }
            if (sdkStarted.get()) {
                runCatching { onSuccess() }
                    .onFailure { e -> Log.w(TAG, "onSuccess callback error: ${e.message}") }
                return@onMain
            }
            pendingStarts.add(PendingStart(onSuccess, onFailure))
            if (sdkStarting) return@onMain
            sdkStarting = true
            val myGen = ++startGeneration
            cancelStartTimeout()
            val timeoutRunnable = Runnable {
                if (startGeneration != myGen || !sdkStarting) return@Runnable
                Log.w(TAG, "TTAdSdk.start timeout (${SDK_START_TIMEOUT_MS}ms)")
                startGeneration++
                sdkStarting = false
                startTimeoutRunnable = null
                val callbacks = ArrayList(pendingStarts)
                pendingStarts.clear()
                dispatchFailure(callbacks, ERR_START_TIMEOUT, "sdk_start_timeout")
            }
            startTimeoutRunnable = timeoutRunnable
            mainHandler.postDelayed(timeoutRunnable, SDK_START_TIMEOUT_MS)

            runCatching {
                TTAdSdk.init(context, buildAdConfig())
                TTAdSdk.start(object : TTAdSdk.Callback {
                    override fun success() {
                        onMain {
                            sdkStarted.set(true)
                            if (startGeneration != myGen) return@onMain
                            cancelStartTimeout()
                            sdkStarting = false
                            val callbacks = ArrayList(pendingStarts)
                            pendingStarts.clear()
                            dispatchSuccess(callbacks)
                        }
                    }

                    override fun fail(code: Int, msg: String?) {
                        Log.w(TAG, "TTAdSdk.start fail: code=$code msg=$msg")
                        onMain {
                            if (startGeneration != myGen) return@onMain
                            cancelStartTimeout()
                            sdkStarting = false
                            val callbacks = ArrayList(pendingStarts)
                            pendingStarts.clear()
                            dispatchFailure(callbacks, code, msg)
                        }
                    }
                })
            }.onFailure { e ->
                Log.w(TAG, "TTAdSdk.init/start exception: ${e.message}")
                if (startGeneration != myGen) return@onFailure
                cancelStartTimeout()
                sdkStarting = false
                val callbacks = ArrayList(pendingStarts)
                pendingStarts.clear()
                dispatchFailure(callbacks, ERR_INIT_EXCEPTION, e.message)
            }
        }
    }

    private fun buildAdConfig(): TTAdConfig =
        TTAdConfig.Builder()
            .appId(GROMORE_APP_ID)
            .appName(context.applicationInfo.loadLabel(context.packageManager).toString())
            .titleBarTheme(TTAdConstant.TITLE_BAR_THEME_DARK)
            .allowShowNotify(true)
            .debug(false)
            .supportMultiProcess(false)
            // 聚合 SDK 必须显式开启聚合功能，否则瀑布流不生效（报 40006）
            .useMediation(true)
            // 合规：全量收紧敏感权限与设备标识采集，避免国内渠道机审/隐私审查误伤
            .customController(object : TTCustomController() {
                override fun isCanUseLocation(): Boolean = false
                override fun alist(): Boolean = false
                override fun isCanUsePhoneState(): Boolean = false
                override fun isCanUseWifiState(): Boolean = false
                override fun isCanUseWriteExternal(): Boolean = false
                override fun isCanUseAndroidId(): Boolean = false
                override fun isCanUsePermissionRecordAudio(): Boolean = false
                override fun isCanUseMessage(): Boolean = false
                override fun getMediationPrivacyConfig(): IMediationPrivacyConfig =
                    object : MediationPrivacyConfig() {
                        // 默认关闭 OAID 采集，保持与当前隐私政策最小化采集承诺一致
                        override fun isCanUseOaid(): Boolean = false
                    }
            })
            .build()

    companion object {
        private const val TAG = "GroMoreSdkInit"
        private const val GROMORE_APP_ID = "5882609"
        private const val SDK_START_TIMEOUT_MS = 15_000L
        const val ERR_PRIVACY_NOT_ACCEPTED = -1
        const val ERR_INIT_EXCEPTION = -2
        const val ERR_START_TIMEOUT = -3
    }
}
