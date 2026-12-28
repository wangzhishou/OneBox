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

package com.wanbaohe.adwatch.ads

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.bytedance.sdk.openadsdk.AdSlot
import com.bytedance.sdk.openadsdk.TTAdConstant
import com.bytedance.sdk.openadsdk.TTAdLoadType
import com.bytedance.sdk.openadsdk.TTAdNative
import com.bytedance.sdk.openadsdk.TTAdSdk
import com.bytedance.sdk.openadsdk.TTRewardVideoAd
import com.shifenmiao.base.utils.CoreUtils
import com.shifenmiao.storage.RemoteConfigStorage
import com.wanbaohe.ads.GroMoreSdkInitializer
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton

/** GroMore 聚合广告位 ID:「广告看看看激励视频」(瀑布流: 穿山甲竞价/兜底 + GroMore ADX 竞价) */
private const val GROMORE_REWARD_SLOT_ID = "104527254"

/**
 * 国内渠道真实实现: 封装 GroMore 聚合 SDK (mediation-sdk, 内含穿山甲 ADN) 懒初始化 + 激励视频加载/展示。
 * 仅 src/domestic 编译, google 渠道见 src/google, foss 见 src/nogms 的同签名 stub。
 *
 * 合规红线: 复用 [GroMoreSdkInitializer] 统一初始化与隐私控制，用户未同意隐私协议前绝不触达 SDK。
 */
@Singleton
class GmRewardedAdController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val sdkInitializer: GroMoreSdkInitializer,
) : RewardedAdController {

    private val _status = MutableStateFlow(RewardedAdStatus.IDLE)
    override val status: StateFlow<RewardedAdStatus> = _status.asStateFlow()

    override val isSupported: Boolean = true

    /** 仅在 onRewardVideoCached(ad) 视频缓存完成后赋值，确保 rewardedAd 非空即绝对可播。 */
    private var rewardedAd: TTRewardVideoAd? = null
    /** onRewardVideoAdLoad 阶段暂存引用防止 GC 回收，不参与 READY / 播放判定。 */
    private var pendingCachingAd: TTRewardVideoAd? = null
    private var loadedForUserId: String? = null
    private var activeUserId: String? = null
    private var loading = false
    private var loadGeneration = 0L
    private var loadTimeoutRunnable: Runnable? = null
    private var showWaitInFlight = false
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** 840040 (首次冷启动聚合配置未拉取到) 已自动重试过 */
    private var configRetried = false

    private val mainHandler = Handler(Looper.getMainLooper())

    private companion object {
        const val TAG = "GmRewardedAd"
        const val GROMORE_CONFIG_NOT_READY = 840040
        const val CONFIG_RETRY_DELAY_MS = 3_000L
        const val LOAD_CACHE_TIMEOUT_MS = 25_000L
        const val SHOW_LOAD_TIMEOUT_MS = 25_000L
    }

    private fun cancelLoadTimeout() {
        loadTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
        loadTimeoutRunnable = null
    }

    override fun preload(userId: String?) {
        val normalizedUid = userId?.trim()?.takeIf { it.isNotEmpty() }
        // 隐私协议未同意: 不触碰广告 SDK, 状态置 FAILED 供页面展示重试
        if (CoreUtils.isShowPrivacyPolicyDialog()) {
            _status.value = RewardedAdStatus.FAILED
            return
        }
        // 穿山甲系 SDK 要求 init/start 在主线程调用
        mainHandler.post {
            preloadOnMain(normalizedUid)
        }
    }

    private fun preloadOnMain(normalizedUid: String?) {
        if (CoreUtils.isShowPrivacyPolicyDialog()) {
            _status.value = RewardedAdStatus.FAILED
            return
        }
        activeUserId = normalizedUid
        if (rewardedAd != null && loadedForUserId == normalizedUid) {
            _status.value = RewardedAdStatus.READY
            return
        }
        if (rewardedAd != null && loadedForUserId != normalizedUid) {
            // 登录态或用户切换后作废旧广告, 重新按新 userId 预加载以保证 SSV 归属准确
            rewardedAd = null
            pendingCachingAd = null
            loadedForUserId = null
        }
        if (loading) return
        loading = true
        _status.value = RewardedAdStatus.LOADING
        sdkInitializer.ensureStarted(
            onSuccess = { loadAd(activeUserId) },
            onFailure = { _, _ ->
                loading = false
                _status.value = RewardedAdStatus.FAILED
            },
        )
    }

    private fun loadAd(userId: String?) {
        if (rewardedAd != null && loadedForUserId == userId) {
            loading = false
            _status.value = RewardedAdStatus.READY
            return
        }
        loading = true
        _status.value = RewardedAdStatus.LOADING
        val myGen = ++loadGeneration
        cancelLoadTimeout()
        val timeout = Runnable {
            if (loadGeneration != myGen || !loading) return@Runnable
            Log.w(TAG, "loadRewardVideoAd cache timeout (${LOAD_CACHE_TIMEOUT_MS}ms)")
            loadGeneration++
            rewardedAd = null
            pendingCachingAd = null
            loadedForUserId = null
            loading = false
            _status.value = RewardedAdStatus.FAILED
        }
        loadTimeoutRunnable = timeout
        mainHandler.postDelayed(timeout, LOAD_CACHE_TIMEOUT_MS)

        val adNative: TTAdNative = TTAdSdk.getAdManager().createAdNative(context)
        val slotBuilder = AdSlot.Builder()
            .setCodeId(GROMORE_REWARD_SLOT_ID)
            .setOrientation(TTAdConstant.ORIENTATION_VERTICAL)
            .setAdLoadType(TTAdLoadType.LOAD)
            // 奖励配置: 用于竞价挽留弹窗展示, 与实际发放积分同一来源(远程配置 adWatchRewardPoints)
            .setRewardName("积分")
            .setRewardAmount(
                RemoteConfigStorage.getRemoteConfig().adWatchRewardPoints
                    ?: AdWatchAds.DEFAULT_REWARD_POINTS
            )
        if (!userId.isNullOrBlank()) {
            slotBuilder.setUserID(userId)
        }
        val adSlot = slotBuilder.build()
        adNative.loadRewardVideoAd(adSlot, object : TTAdNative.RewardVideoAdListener {
            override fun onError(code: Int, msg: String?) {
                mainHandler.post {
                    if (loadGeneration != myGen) return@post
                    Log.w(TAG, "loadRewardVideoAd onError: code=$code msg=$msg")
                    cancelLoadTimeout()
                    rewardedAd = null
                    pendingCachingAd = null
                    loadedForUserId = null
                    // 840040: 首次冷启动聚合配置未拉取到, SDK 文档建议稍后重试; 自动重试一次, 仍失败再走手动重试
                    if (code == GROMORE_CONFIG_NOT_READY && !configRetried) {
                        configRetried = true
                        mainHandler.postDelayed({
                            if (loadGeneration == myGen) loadAd(activeUserId)
                        }, CONFIG_RETRY_DELAY_MS)
                        return@post
                    }
                    loading = false
                    _status.value = RewardedAdStatus.FAILED
                }
            }

            override fun onRewardVideoAdLoad(ad: TTRewardVideoAd) {
                mainHandler.post {
                    if (loadGeneration != myGen) return@post
                    // 物料已下发但视频尚未缓存完成，仅暂存防 GC，绝不提前写入 rewardedAd 或置 READY。
                    pendingCachingAd = ad
                }
            }

            @Deprecated("SDK 兼容回调, 以带参版本为准")
            override fun onRewardVideoCached() = Unit

            override fun onRewardVideoCached(ad: TTRewardVideoAd) {
                mainHandler.post {
                    if (loadGeneration != myGen) return@post
                    cancelLoadTimeout()
                    pendingCachingAd = null
                    rewardedAd = ad
                    loadedForUserId = userId
                    loading = false
                    _status.value = RewardedAdStatus.READY
                }
            }
        })
    }

    override fun show(
        activity: Activity,
        userId: String?,
        onEarned: () -> Unit,
        onClosed: () -> Unit,
        onError: () -> Unit,
    ) {
        // 穿山甲系展示接口同样要求主线程(登录成功回调等可能从子线程重试进来)
        mainHandler.post {
            showInternal(activity, userId?.trim()?.takeIf { it.isNotEmpty() }, onEarned, onClosed, onError)
        }
    }

    private fun showInternal(
        activity: Activity,
        userId: String?,
        onEarned: () -> Unit,
        onClosed: () -> Unit,
        onError: () -> Unit,
    ) {
        if (CoreUtils.isShowPrivacyPolicyDialog()) {
            onError()
            return
        }
        activeUserId = userId
        val ad = rewardedAd
        if (ad != null && (userId == null || loadedForUserId == userId)) {
            presentAd(activity, ad, onEarned, onClosed, onError)
            return
        }
        // 尚未就绪或切号作废时：触发加载并等待就绪后自动展示（避免 IDLE 状态下直接报错）
        if (showWaitInFlight) {
            onError()
            return
        }
        showWaitInFlight = true
        preloadOnMain(userId)
        scope.launch {
            try {
                val ready = withTimeoutOrNull(SHOW_LOAD_TIMEOUT_MS) {
                    status.first { it != RewardedAdStatus.LOADING } == RewardedAdStatus.READY
                } ?: false
                val loaded = rewardedAd
                if (ready && loaded != null && !activity.isDestroyed && !activity.isFinishing) {
                    presentAd(activity, loaded, onEarned, onClosed, onError)
                } else {
                    onError()
                }
            } finally {
                showWaitInFlight = false
            }
        }
    }

    private fun presentAd(
        activity: Activity,
        ad: TTRewardVideoAd,
        onEarned: () -> Unit,
        onClosed: () -> Unit,
        onError: () -> Unit,
    ) {
        ad.setRewardAdInteractionListener(object : TTRewardVideoAd.RewardAdInteractionListener {
            override fun onAdShow() = Unit

            override fun onAdVideoBarClick() = Unit

            override fun onAdClose() {
                mainHandler.post {
                    rewardedAd = null
                    loadedForUserId = null
                    _status.value = RewardedAdStatus.IDLE
                    onClosed()
                }
            }

            override fun onVideoComplete() = Unit

            override fun onVideoError() {
                Log.w(TAG, "showRewardVideoAd onVideoError")
                mainHandler.post {
                    rewardedAd = null
                    loadedForUserId = null
                    _status.value = RewardedAdStatus.FAILED
                    onError()
                }
            }

            @Deprecated("SDK 兼容回调, 以 onRewardArrived 为准")
            override fun onRewardVerify(
                rewardValid: Boolean,
                rewardType: Int,
                rewardName: String?,
                rewardAmount: Int,
                errorMsg: String?,
            ) = Unit

            override fun onRewardArrived(isRewardValid: Boolean, rewardType: Int, extra: android.os.Bundle?) {
                if (isRewardValid) onEarned()
            }

            override fun onSkippedVideo() = Unit
        })
        _status.value = RewardedAdStatus.LOADING
        ad.showRewardVideoAd(activity)
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RewardedAdModule {

    @Binds
    @Singleton
    abstract fun bindRewardedAdController(
        impl: GmRewardedAdController
    ): RewardedAdController
}
