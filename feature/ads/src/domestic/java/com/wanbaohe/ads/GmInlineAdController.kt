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
import android.content.ContextWrapper
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.bytedance.sdk.openadsdk.AdSlot
import com.bytedance.sdk.openadsdk.TTAdConfig
import com.bytedance.sdk.openadsdk.TTAdConstant
import com.bytedance.sdk.openadsdk.TTAdDislike
import com.bytedance.sdk.openadsdk.TTAdLoadType
import com.bytedance.sdk.openadsdk.TTAdNative
import com.bytedance.sdk.openadsdk.TTAdSdk
import com.bytedance.sdk.openadsdk.TTCustomController
import com.bytedance.sdk.openadsdk.TTNativeExpressAd
import com.bytedance.sdk.openadsdk.mediation.ad.MediationAdSlot
import com.shifenmiao.base.utils.CoreUtils
import com.shifenmiao.interfaces.ads.AdsConsentService
import com.shifenmiao.model.remote.HomeFeedAdsConfig
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.lang.ref.WeakReference
import java.util.LinkedHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 国内 6 渠道实现：GroMore 聚合 Banner（loadBannerExpressAd）与信息流模板广告（loadNativeExpressAd）。
 *
 * 仅 src/domestic 编译。TTAdSdk 初始化与 feature/ad-watch 的 GmRewardedAdController 保持同一份配置
 * （appId + useMediation(true) + 敏感权限 customController），SDK init 幂等，谁先触发都可以完成初始化。
 *
 * 合规红线：未同意隐私协议前绝不调 TTAdSdk.init/start。
 */
@Singleton
class GmInlineAdController @Inject constructor(
    @ApplicationContext private val context: Context,
) : InlineAdController {

    override val isSupported: Boolean = true

    private val mainHandler = Handler(Looper.getMainLooper())
    private val sdkStarted = AtomicBoolean(false)
    private var sdkStarting = false
    private val pendingStarts = ArrayList<() -> Unit>()

    private class Holder(
        val key: String,
        val slotId: String,
        val format: InlineAdFormat,
        val widthDp: Float,
        val container: FrameLayout,
    ) {
        var ad: TTNativeExpressAd? = null
        var activityRef: WeakReference<Activity>? = null
        val ready = mutableStateOf(false)
        val closed = mutableStateOf(false)
        val renderHeightDp = mutableStateOf(0f)
        var loading: Boolean = false
        var failed: Boolean = false
        var configRetried: Boolean = false
        var retryCount: Int = 0
        var refCount: Int = 0

        fun destroy() {
            val adRef = ad
            ad = null
            activityRef = null
            try {
                (container.parent as? ViewGroup)?.removeView(container)
                container.removeAllViews()
                adRef?.destroy()
            } catch (e: Exception) {
                Log.w(TAG, "destroy ad error: ${e.message}")
            }
            ready.value = false
        }
    }

    private val holders = LinkedHashMap<String, Holder>(MAX_CACHE, 0.75f, true)
    private val lastLoadStartMs = HashMap<String, Long>()

    private inline fun onMain(crossinline block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block() else mainHandler.post { block() }
    }

    override fun unitIdFor(format: InlineAdFormat, config: HomeFeedAdsConfig): String? {
        val remote = when (format) {
            InlineAdFormat.BANNER -> config.gmBannerSlotId
            InlineAdFormat.CARD -> config.gmFeedSlotId
        }?.takeIf { it.isNotBlank() }
        val fallback = when (format) {
            InlineAdFormat.BANNER -> HomeInlineAdDefaults.GM_BANNER_SLOT_ID
            InlineAdFormat.CARD -> HomeInlineAdDefaults.GM_FEED_SLOT_ID
        }.takeIf { it.isNotBlank() }
        return remote ?: fallback
    }

    private fun destroyHolder(holder: Holder) {
        if (holders[holder.key] === holder) holders.remove(holder.key)
        holder.destroy()
    }

    private fun trimCache() {
        if (holders.size <= MAX_CACHE) return
        val keys = holders.keys.toList()
        for (key in keys) {
            if (holders.size <= MAX_CACHE) break
            val h = holders[key] ?: continue
            if (h.refCount == 0) destroyHolder(h)
        }
    }

    private fun releaseHolder(holder: Holder) {
        onMain {
            holder.refCount = (holder.refCount - 1).coerceAtLeast(0)
            if (holder.refCount > 0) return@onMain
            mainHandler.post {
                if (holder.refCount == 0) destroyHolder(holder)
            }
        }
    }

    private fun obtainHolder(request: InlineAdRequest, activity: Activity?): Holder? {
        if (request.unitId.isBlank() || request.widthDp <= 0f) return null
        var result: Holder? = null
        onMain {
            val cached = holders[request.key]
            if (cached != null && cached.slotId == request.unitId && cached.widthDp == request.widthDp) {
                if (activity != null) cached.activityRef = WeakReference(activity)
                result = cached
                return@onMain
            }
            if (cached != null) destroyHolder(cached)

            val container = FrameLayout(activity ?: context)
            val holder = Holder(request.key, request.unitId, request.format, request.widthDp, container)
            if (activity != null) holder.activityRef = WeakReference(activity)
            holders[request.key] = holder
            trimCache()
            result = holder
        }
        return result
    }

    private fun ensureSdkStarted(onReady: () -> Unit) {
        // 所有调用方均已切到主线程。
        if (CoreUtils.isShowPrivacyPolicyDialog()) return
        if (sdkStarted.get()) {
            onReady()
            return
        }
        pendingStarts.add(onReady)
        if (sdkStarting) return
        sdkStarting = true

        TTAdSdk.init(context, buildAdConfig())
        TTAdSdk.start(object : TTAdSdk.Callback {
            override fun success() {
                sdkStarting = false
                sdkStarted.set(true)
                val callbacks = ArrayList(pendingStarts)
                pendingStarts.clear()
                callbacks.forEach { it() }
            }

            override fun fail(code: Int, msg: String?) {
                Log.w(TAG, "TTAdSdk.start fail: code=$code msg=$msg")
                sdkStarting = false
                pendingStarts.clear()
            }
        })
    }

    private fun buildAdConfig(): TTAdConfig =
        TTAdConfig.Builder()
            .appId(GROMORE_APP_ID)
            .appName(context.applicationInfo.loadLabel(context.packageManager).toString())
            .titleBarTheme(TTAdConstant.TITLE_BAR_THEME_DARK)
            .allowShowNotify(true)
            .debug(false)
            .supportMultiProcess(false)
            .useMediation(true)
            .customController(object : TTCustomController() {
                override fun isCanUseLocation(): Boolean = false
                override fun alist(): Boolean = false
                override fun isCanUsePhoneState(): Boolean = false
                override fun isCanUseWifiState(): Boolean = false
                override fun isCanUseWriteExternal(): Boolean = false
            })
            .build()

    private fun startLoad(holder: Holder, request: InlineAdRequest) {
        onMain {
            if (holders[holder.key] !== holder || holder.closed.value) return@onMain
            if (holder.loading || holder.ready.value || holder.failed) return@onMain
            if (CoreUtils.isShowPrivacyPolicyDialog()) return@onMain
            if (request.widthDp <= 0f) return@onMain

            holder.loading = true
            val now = System.currentTimeMillis()
            val delayMs = (MIN_LOAD_INTERVAL_MS - (now - (lastLoadStartMs[holder.key] ?: 0L))).coerceAtLeast(0L)
            lastLoadStartMs[holder.key] = now + delayMs
            mainHandler.postDelayed({ loadExpressAdInternal(holder, request) }, delayMs)
        }
    }

    private fun loadExpressAdInternal(holder: Holder, request: InlineAdRequest) {
        onMain {
            if (holders[holder.key] !== holder || holder.closed.value || !holder.loading) return@onMain
            if (holder.ready.value || holder.failed) return@onMain
            if (holder.refCount <= 0) {
                destroyHolder(holder)
                return@onMain
            }
            if (CoreUtils.isShowPrivacyPolicyDialog()) {
                holder.loading = false
                return@onMain
            }

            val activity = holder.activityRef?.get()
            val adContext: Context = activity ?: context
            val density = context.resources.displayMetrics.density
            // Banner 代码位平台锁定 300*150 比例，express 尺寸保持 1:1 原生物理尺寸；
            // 信息流代码位开启优选模板，官方要求 express 高度传 0 让模板自适应高度。
            val bannerWidthDp = request.widthDp.coerceAtMost(BANNER_TEMPLATE_WIDTH_DP)
            val expressHeightDp = if (request.format == InlineAdFormat.BANNER) {
                bannerWidthDp / BANNER_ASPECT_RATIO
            } else {
                0f
            }
            val imageHeightDp = if (request.format == InlineAdFormat.BANNER) {
                expressHeightDp
            } else {
                request.widthDp * 0.75f
            }
            val adNative = TTAdSdk.getAdManager().createAdNative(adContext)
            val expressWidthDp = if (request.format == InlineAdFormat.BANNER) bannerWidthDp else request.widthDp
            val slot = AdSlot.Builder()
                .setCodeId(request.unitId)
                .setAdCount(1)
                .setOrientation(TTAdConstant.ORIENTATION_VERTICAL)
                .setAdLoadType(TTAdLoadType.LOAD)
                .setImageAcceptedSize(
                    (expressWidthDp * density).roundToInt(),
                    (imageHeightDp * density).roundToInt(),
                )
                .setExpressViewAcceptedSize(expressWidthDp, expressHeightDp)
                .setMediationAdSlot(
                    MediationAdSlot.Builder()
                        .setExtraObject("show_adn_load_error_detail", BuildConfig.DEBUG)
                        .build()
                )
                .build()

            val listener = object : TTAdNative.NativeExpressAdListener {
                override fun onError(code: Int, msg: String?) {
                    Log.w(TAG, "express ad load onError: code=$code msg=$msg format=${holder.format}")
                    holder.loading = false
                    holder.ready.value = false
                    if (code == GROMORE_CONFIG_NOT_READY && !holder.configRetried) {
                        holder.configRetried = true
                        mainHandler.postDelayed({
                            if (holders[holder.key] === holder) startLoad(holder, request)
                        }, CONFIG_RETRY_DELAY_MS)
                    } else if (code == GROMORE_ALL_ADN_FAILED && holder.retryCount < MAX_RETRY_COUNT) {
                        // 新代码位冷启动无填充(20005)较常见，做有限退避重试，不立刻永久置失败。
                        holder.retryCount++
                        val delayMs = holder.retryCount * RETRY_BASE_DELAY_MS
                        mainHandler.postDelayed({
                            if (holders[holder.key] === holder && !holder.closed.value) {
                                startLoad(holder, request)
                            }
                        }, delayMs)
                    } else {
                        holder.failed = true
                    }
                }

                override fun onNativeExpressAdLoad(ads: MutableList<TTNativeExpressAd>?) {
                    val ad = ads?.firstOrNull()
                    if (ad == null) {
                        holder.loading = false
                        holder.failed = true
                        holder.ready.value = false
                        return
                    }
                    if (holders[holder.key] !== holder || holder.closed.value) {
                        ad.destroy()
                        holder.loading = false
                        return
                    }
                    holder.ad = ad
                    try {
                        ad.setExpressInteractionListener(object : TTNativeExpressAd.AdInteractionListener {
                            override fun onAdClicked(view: View?, intExtra: Int) = Unit

                            override fun onAdShow(view: View?, intExtra: Int) = Unit

                            override fun onRenderFail(view: View?, msg: String?, code: Int) {
                                holder.loading = false
                                holder.failed = true
                                holder.ready.value = false
                            }

                            override fun onRenderSuccess(view: View?, width: Float, height: Float) {
                                try {
                                    // GroMore 聚合包装器回调 onRenderSuccess 时 view 可能为 null，优先取 getExpressAdView()。
                                    val expressView = try {
                                        ad.getExpressAdView()
                                    } catch (_: Exception) {
                                        null
                                    } ?: view
                                    holder.loading = false
                                    if (expressView == null) {
                                        holder.failed = true
                                        holder.ready.value = false
                                        return
                                    }
                                    val lpHeightPx = expressView.layoutParams?.height ?: 0
                                    val actualHeightDp = when {
                                        request.format == InlineAdFormat.BANNER ->
                                            bannerWidthDp / BANNER_ASPECT_RATIO
                                        lpHeightPx > 0 -> lpHeightPx / density
                                        height in 20f..500f -> height
                                        else -> request.heightDp
                                    }
                                    holder.renderHeightDp.value = actualHeightDp
                                    attachExpressView(holder, expressView, bannerWidthDp)
                                    holder.ready.value = true
                                } catch (e: Exception) {
                                    Log.w(TAG, "onRenderSuccess attach error: ${e.message}")
                                    holder.loading = false
                                    holder.failed = true
                                    holder.ready.value = false
                                }
                            }

                            override fun onAdDismiss() {
                                holder.closed.value = true
                                holder.ready.value = false
                                holder.ad = null
                                try {
                                    ad.destroy()
                                } catch (_: Exception) {
                                }
                            }
                        })
                        val dislikeActivity = activity ?: (adContext as? Activity)
                        if (dislikeActivity != null) {
                            try {
                                ad.setDislikeCallback(dislikeActivity, object : TTAdDislike.DislikeInteractionCallback {
                                    override fun onShow() = Unit

                                    override fun onSelected(position: Int, reason: String?, hasMeedeedFilter: Boolean) {
                                        holder.closed.value = true
                                        holder.ready.value = false
                                    }

                                    override fun onCancel() = Unit
                                })
                            } catch (e: Exception) {
                                Log.w(TAG, "setDislikeCallback error: ${e.message}")
                            }
                        }
                        ad.render()
                    } catch (e: Exception) {
                        Log.w(TAG, "ad render error: ${e.message}")
                        holder.loading = false
                        holder.failed = true
                        holder.ready.value = false
                    }
                }
            }

            try {
                if (request.format == InlineAdFormat.BANNER) {
                    adNative.loadBannerExpressAd(slot, listener)
                } else {
                    adNative.loadNativeExpressAd(slot, listener)
                }
            } catch (e: Exception) {
                Log.w(TAG, "loadExpressAd error: ${e.message}")
                holder.loading = false
                holder.failed = true
                holder.ready.value = false
            }
        }
    }

    private fun attachExpressView(holder: Holder, view: View, bannerWidthDp: Float) {
        (view.parent as? ViewGroup)?.removeView(view)
        holder.container.removeAllViews()
        val density = context.resources.displayMetrics.density
        val lp = if (holder.format == InlineAdFormat.BANNER) {
            val h = bannerWidthDp / BANNER_ASPECT_RATIO
            FrameLayout.LayoutParams((bannerWidthDp * density).roundToInt(), (h * density).roundToInt(), Gravity.CENTER_HORIZONTAL)
        } else {
            val h = view.layoutParams?.height?.takeIf { it > 0 } ?: ViewGroup.LayoutParams.WRAP_CONTENT
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, h)
        }
        holder.container.addView(view, lp)
    }

    override fun releaseDetached() = onMain {
        if (holders.isEmpty()) return@onMain
        val idle = holders.values.filter { it.refCount == 0 }.toList()
        idle.forEach { destroyHolder(it) }
    }

    @Composable
    override fun Render(request: InlineAdRequest, modifier: Modifier) {
        val activity = findActivity(LocalContext.current)
        val holder = remember(
            request.key,
            request.unitId,
            request.format,
            request.widthDp,
        ) { obtainHolder(request, activity) }
        DisposableEffect(holder) {
            if (holder != null) {
                onMain { holder.refCount++ }
            }
            onDispose {
                if (holder != null) releaseHolder(holder)
            }
        }
        LaunchedEffect(holder, request.unitId, request.widthDp, activity, holder?.ready?.value) {
            if (holder != null) {
                if (activity != null) holder.activityRef = WeakReference(activity)
                ensureSdkStarted { startLoad(holder, request) }
            }
        }
        if (holder == null || !holder.ready.value || holder.closed.value) return
        val measuredHeight = holder.renderHeightDp.value
        val sizedModifier = Modifier
            .fillMaxWidth()
            .let { if (measuredHeight > 0f) it.height(measuredHeight.dp) else it }
            .clip(MaterialTheme.shapes.large)
        Column(modifier = modifier) {
            key(holder) {
                AndroidView(
                    factory = { FrameLayout(it) },
                    onRelease = { wrapper -> wrapper.removeAllViews() },
                    modifier = sizedModifier,
                    update = { wrapper ->
                        if (holder.container.parent !== wrapper) {
                            (holder.container.parent as? ViewGroup)?.removeView(holder.container)
                            wrapper.removeAllViews()
                            wrapper.addView(
                                holder.container,
                                FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                ),
                            )
                        }
                    },
                )
            }
            if (request.showVipPromo) InlineAdVipPromoFooter()
        }
    }

    private tailrec fun findActivity(ctx: Context?): Activity? = when (ctx) {
        null -> null
        is Activity -> ctx
        is ContextWrapper -> findActivity(ctx.baseContext)
        else -> null
    }

    private companion object {
        const val TAG = "GmInlineAd"
        const val GROMORE_APP_ID = "5882609"
        const val GROMORE_CONFIG_NOT_READY = 840040
        const val GROMORE_ALL_ADN_FAILED = 20005
        const val CONFIG_RETRY_DELAY_MS = 3000L
        const val RETRY_BASE_DELAY_MS = 10000L
        const val MAX_RETRY_COUNT = 3
        const val BANNER_ASPECT_RATIO = 2f
        const val BANNER_TEMPLATE_WIDTH_DP = 300f
        const val MAX_CACHE = 8
        const val MIN_LOAD_INTERVAL_MS = 5_000L
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class InlineAdModule {

    @Binds
    @Singleton
    abstract fun bindInlineAdController(impl: GmInlineAdController): InlineAdController

    @Binds
    @Singleton
    abstract fun bindAdsConsentService(impl: DefaultAdsConsentService): AdsConsentService
}
