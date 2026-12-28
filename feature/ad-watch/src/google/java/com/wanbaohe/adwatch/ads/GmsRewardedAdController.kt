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
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.gms.ads.rewarded.ServerSideVerificationOptions
import com.shifenmiao.interfaces.ads.AdsConsentService
import com.wanbaohe.adwatch.BuildConfig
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

/**
 * google 渠道真实实现: 封装 MobileAds 懒初始化 + RewardedAd 加载/展示。
 * 仅 src/google 编译, 其余渠道见 src/nogms 的同签名 stub。
 */
@Singleton
class GmsRewardedAdController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val adsConsent: AdsConsentService,
) : RewardedAdController {

    private val _status = MutableStateFlow(RewardedAdStatus.IDLE)
    override val status: StateFlow<RewardedAdStatus> = _status.asStateFlow()

    override val isSupported: Boolean = true

    private var rewardedAd: RewardedAd? = null
    private var loading = false
    private var consentAndShowInFlight = false
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val mainHandler = Handler(Looper.getMainLooper())

    /** AdMob 所有接口强制主线程调用(登录成功回调等可能从子线程重试进来) */
    private inline fun onMain(crossinline block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post { block() }
        }
    }

    override fun preload(userId: String?) = onMain {
        preloadInternal()
    }

    private fun preloadInternal() {
        if (rewardedAd != null || loading) return
        // UMP 同意未就绪时不预请求广告，避免欧盟用户未同意前触达广告请求。
        if (!adsConsent.canRequestAds()) return
        loading = true
        _status.value = RewardedAdStatus.LOADING
        val started = adsConsent.initializeMobileAdsIfAllowed {
            if (rewardedAd != null) {
                loading = false
                _status.value = RewardedAdStatus.READY
                return@initializeMobileAdsIfAllowed
            }
            val adUnitId = if (BuildConfig.DEBUG) {
                AdWatchAds.TEST_REWARDED_AD_UNIT_ID
            } else {
                AdWatchAds.REWARDED_AD_UNIT_ID
            }
            RewardedAd.load(
                context,
                adUnitId,
                AdRequest.Builder().build(),
                object : RewardedAdLoadCallback() {
                    override fun onAdLoaded(ad: RewardedAd) {
                        rewardedAd = ad
                        loading = false
                        _status.value = RewardedAdStatus.READY
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        rewardedAd = null
                        loading = false
                        _status.value = RewardedAdStatus.FAILED
                    }
                },
            )
        }
        if (!started) {
            loading = false
            _status.value = RewardedAdStatus.IDLE
        }
    }

    override fun show(
        activity: Activity,
        userId: String?,
        onEarned: () -> Unit,
        onClosed: () -> Unit,
        onError: () -> Unit,
    ) = onMain {
        val cachedAd = rewardedAd
        if (cachedAd != null && adsConsent.canRequestAds()) {
            presentLoadedAd(activity, cachedAd, userId, onEarned, onClosed, onError)
            return@onMain
        }
        // 用户主动点「观看」时若尚未完成 UMP 同意或广告未就绪，串起同意→预载→展示，失败再回退错误提示。
        if (consentAndShowInFlight) {
            onError()
            return@onMain
        }
        consentAndShowInFlight = true
        scope.launch {
            try {
                val allowed = adsConsent.requestConsentIfNeeded(activity)
                if (!allowed) {
                    onError()
                    return@launch
                }
                rewardedAd?.let { readyAd ->
                    presentLoadedAd(activity, readyAd, userId, onEarned, onClosed, onError)
                    return@launch
                }
                preloadInternal()
                val ready = withTimeoutOrNull(SHOW_LOAD_TIMEOUT_MS) {
                    status.first { it != RewardedAdStatus.LOADING } == RewardedAdStatus.READY
                } ?: false
                val loaded = rewardedAd
                if (ready && loaded != null) {
                    presentLoadedAd(activity, loaded, userId, onEarned, onClosed, onError)
                } else {
                    onError()
                }
            } finally {
                consentAndShowInFlight = false
            }
        }
    }

    private fun presentLoadedAd(
        activity: Activity,
        ad: RewardedAd,
        userId: String?,
        onEarned: () -> Unit,
        onClosed: () -> Unit,
        onError: () -> Unit,
    ) {
        val uid = userId?.trim().orEmpty()
        if (uid.isNotEmpty()) {
            ad.setServerSideVerificationOptions(
                ServerSideVerificationOptions.Builder()
                    .setUserId(uid)
                    .build()
            )
        }
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                rewardedAd = null
                _status.value = RewardedAdStatus.IDLE
                onClosed()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                rewardedAd = null
                _status.value = RewardedAdStatus.FAILED
                onError()
            }
        }
        _status.value = RewardedAdStatus.LOADING
        ad.show(activity) { onEarned() }
    }

    private companion object {
        const val SHOW_LOAD_TIMEOUT_MS = 25_000L
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RewardedAdModule {

    @Binds
    @Singleton
    abstract fun bindRewardedAdController(
        impl: GmsRewardedAdController
    ): RewardedAdController
}
