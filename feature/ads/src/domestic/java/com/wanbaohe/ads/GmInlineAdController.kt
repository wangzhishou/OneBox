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
import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import kotlinx.coroutines.delay
import java.lang.ref.WeakReference
import java.util.LinkedHashMap
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/**
 * 国内 6 渠道实现：GroMore 聚合 Banner（loadBannerExpressAd）与信息流模板广告（loadNativeExpressAd）。
 *
 * 仅 src/domestic 编译。TTAdSdk 初始化与 feature/ad-watch 的 GmRewardedAdController 保持同一份配置
 * （appId + useMediation(true) + 敏感权限 customController），SDK init 幂等，谁先触发都可以完成初始化。
 *
 * 零跳动策略：Banner 按外框内宽精确计算 `min(width - 20dp, 300dp)` 与 2:1 高度提前占位，
 * 并在 [InlineAdGlassFrame] 内精准裁切圆角；加载失败/无填充/超时/关闭时原位淡入「虚位以待 · 联系商务」卡片。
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
        val failedAtMs = mutableLongStateOf(0L)
        var loading: Boolean = false
        var pendingBackoff: Boolean = false
        var loadedAtMs: Long = 0L
        var configRetried: Boolean = false
        var retryCount: Int = 0
        var cooldownRetryCount: Int = 0
        var refCount: Int = 0

        fun isExpired(now: Long): Boolean =
            ready.value && loadedAtMs > 0L && now - loadedAtMs > AD_CACHE_TTL_MS

        fun isInFailureCooldown(now: Long): Boolean {
            val failedAt = failedAtMs.longValue
            return failedAt > 0L && now - failedAt < FAILED_RETRY_COOLDOWN_MS
        }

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
            loading = false
            pendingBackoff = false
            ready.value = false
        }
    }

    private val holders = LinkedHashMap<String, Holder>(MAX_CACHE, 0.75f, true)
    private val lastLoadStartMs = HashMap<String, Long>()

    init {
        (context.applicationContext as? Application)?.registerActivityLifecycleCallbacks(
            object : Application.ActivityLifecycleCallbacks {
                override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
                override fun onActivityStarted(activity: Activity) = Unit
                override fun onActivityResumed(activity: Activity) = Unit
                override fun onActivityPaused(activity: Activity) = Unit
                override fun onActivityStopped(activity: Activity) = Unit
                override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit

                override fun onActivityDestroyed(activity: Activity) = onMain {
                    val owned = holders.values
                        .filter { it.activityRef?.get() === activity }
                        .toList()
                    owned.forEach { destroyHolder(it) }
                }
            },
        )
    }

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

    private fun innerBannerWidthDp(requestWidthDp: Float): Float =
        (requestWidthDp - INLINE_AD_FRAME_HORIZONTAL_INSET_DP)
            .coerceAtLeast(120f)
            .coerceAtMost(BANNER_TEMPLATE_WIDTH_DP)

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

    private fun attachHolder(holder: Holder) {
        onMain {
            val wasDetached = holder.refCount == 0
            holder.refCount++
            if (wasDetached && !holder.ready.value && !holder.closed.value) {
                holder.retryCount = 0
                holder.cooldownRetryCount = 0
                if (!holder.isInFailureCooldown(System.currentTimeMillis())) {
                    holder.failedAtMs.longValue = 0L
                }
            }
        }
    }

    private fun releaseHolder(holder: Holder) {
        onMain {
            holder.refCount = (holder.refCount - 1).coerceAtLeast(0)
            if (holder.refCount == 0) {
                if (holders[holder.key] !== holder || holder.closed.value) {
                    destroyHolder(holder)
                } else {
                    trimCache()
                }
            }
        }
    }

    private fun obtainHolderOnMain(request: InlineAdRequest, activity: Activity?): Holder? {
        if (request.unitId.isBlank() || request.widthDp <= 0f) return null
        val now = System.currentTimeMillis()
        val cached = holders[request.key]
        if (cached != null) {
            val sameSpec = cached.slotId == request.unitId &&
                cached.format == request.format &&
                cached.widthDp == request.widthDp
            val ownerValid = activity == null ||
                cached.activityRef?.get().let { it == null || (!it.isDestroyed && it === activity) }
            if (cached.refCount > 0 && sameSpec && ownerValid && !cached.closed.value) return cached
            if (sameSpec && ownerValid && !cached.isExpired(now) && !cached.closed.value) {
                if (activity != null && cached.activityRef == null) {
                    cached.activityRef = WeakReference(activity)
                }
                return cached
            }
            if (cached.refCount == 0) destroyHolder(cached)
        }

        val container = FrameLayout(activity ?: context)
        val holder = Holder(request.key, request.unitId, request.format, request.widthDp, container)
        if (activity != null) holder.activityRef = WeakReference(activity)
        holders[request.key] = holder
        trimCache()
        return holder
    }

    override fun preload(request: InlineAdRequest, context: Context) {
        if (request.unitId.isBlank() || request.widthDp <= 0f) return
        val activity = findActivity(context)
        onMain {
            val holder = obtainHolderOnMain(request, activity) ?: return@onMain
            ensureSdkStarted { startLoad(holder, request) }
        }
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
            val now = System.currentTimeMillis()
            if (holders[holder.key] !== holder || holder.closed.value) return@onMain
            if (holder.loading || holder.pendingBackoff || holder.ready.value) return@onMain
            if (holder.cooldownRetryCount >= MAX_COOLDOWN_RETRIES) return@onMain
            if (holder.isInFailureCooldown(now)) return@onMain
            if (CoreUtils.isShowPrivacyPolicyDialog()) return@onMain
            if (request.widthDp <= 0f) return@onMain

            holder.loading = true
            val delayMs = (MIN_LOAD_INTERVAL_MS - (now - (lastLoadStartMs[holder.key] ?: 0L))).coerceAtLeast(0L)
            lastLoadStartMs[holder.key] = now + delayMs
            if (delayMs == 0L) {
                loadExpressAdInternal(holder, request)
            } else {
                mainHandler.postDelayed({ loadExpressAdInternal(holder, request) }, delayMs)
            }
        }
    }

    private fun loadExpressAdInternal(holder: Holder, request: InlineAdRequest) {
        onMain {
            if (holders[holder.key] !== holder || holder.closed.value || !holder.loading) return@onMain
            if (holder.ready.value) return@onMain
            if (CoreUtils.isShowPrivacyPolicyDialog()) {
                holder.loading = false
                return@onMain
            }

            val activity = holder.activityRef?.get()
            if (activity != null && activity.isDestroyed) {
                holder.loading = false
                destroyHolder(holder)
                return@onMain
            }
            val adContext: Context = activity ?: context
            val density = context.resources.displayMetrics.density
            // Banner 代码位平台锁定 300*150 比例，按画框内可用宽度保持 2:1 确定尺寸；
            // 信息流代码位开启优选模板，官方要求 express 高度传 0 让模板自适应高度。
            val bannerWidthDp = innerBannerWidthDp(request.widthDp)
            val expressWidthDp = if (request.format == InlineAdFormat.BANNER) {
                bannerWidthDp
            } else {
                (request.widthDp - INLINE_AD_FRAME_HORIZONTAL_INSET_DP).coerceAtLeast(120f)
            }
            val expressHeightDp = if (request.format == InlineAdFormat.BANNER) {
                bannerWidthDp / BANNER_ASPECT_RATIO
            } else {
                0f
            }
            val imageHeightDp = if (request.format == InlineAdFormat.BANNER) {
                expressHeightDp
            } else {
                expressWidthDp * 0.75f
            }
            val adNative = TTAdSdk.getAdManager().createAdNative(adContext)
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
                        holder.pendingBackoff = true
                        mainHandler.postDelayed({
                            holder.pendingBackoff = false
                            if (holders[holder.key] === holder) startLoad(holder, request)
                        }, CONFIG_RETRY_DELAY_MS)
                    } else if (code == GROMORE_ALL_ADN_FAILED && holder.retryCount < MAX_RETRY_COUNT) {
                        // 新代码位冷启动无填充(20005)较常见，做有限退避重试，期间通过 pendingBackoff 挡住并发重复请求。
                        holder.retryCount++
                        holder.pendingBackoff = true
                        val delayMs = holder.retryCount * RETRY_BASE_DELAY_MS
                        mainHandler.postDelayed({
                            holder.pendingBackoff = false
                            if (holders[holder.key] === holder && !holder.closed.value) {
                                startLoad(holder, request)
                            }
                        }, delayMs)
                    } else {
                        holder.cooldownRetryCount++
                        holder.failedAtMs.longValue = System.currentTimeMillis()
                    }
                }

                override fun onNativeExpressAdLoad(ads: MutableList<TTNativeExpressAd>?) {
                    val ad = ads?.firstOrNull()
                    if (ad == null) {
                        holder.loading = false
                        holder.cooldownRetryCount++
                        holder.failedAtMs.longValue = System.currentTimeMillis()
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
                                holder.cooldownRetryCount++
                                holder.failedAtMs.longValue = System.currentTimeMillis()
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
                                        holder.cooldownRetryCount++
                                        holder.failedAtMs.longValue = System.currentTimeMillis()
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
                                    holder.cooldownRetryCount = 0
                                    holder.failedAtMs.longValue = 0L
                                    holder.loadedAtMs = System.currentTimeMillis()
                                    holder.renderHeightDp.value = actualHeightDp
                                    attachExpressView(holder, expressView, bannerWidthDp)
                                    holder.ready.value = true
                                } catch (e: Exception) {
                                    Log.w(TAG, "onRenderSuccess attach error: ${e.message}")
                                    holder.loading = false
                                    holder.cooldownRetryCount++
                                    holder.failedAtMs.longValue = System.currentTimeMillis()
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
                        holder.cooldownRetryCount++
                        holder.failedAtMs.longValue = System.currentTimeMillis()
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
                holder.cooldownRetryCount++
                holder.failedAtMs.longValue = System.currentTimeMillis()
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
            FrameLayout.LayoutParams(
                (bannerWidthDp * density).roundToInt(),
                (h * density).roundToInt(),
                Gravity.CENTER,
            )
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
    override fun Render(
        request: InlineAdRequest,
        modifier: Modifier,
    ) {
        val composeContext = LocalContext.current
        val activity = remember(composeContext) { findActivity(composeContext) }
        val holder = remember(
            request.key,
            request.unitId,
            request.format,
            request.widthDp,
            activity,
        ) { obtainHolderOnMain(request, activity) }
        DisposableEffect(holder) {
            if (holder != null) attachHolder(holder)
            onDispose {
                if (holder != null) releaseHolder(holder)
            }
        }
        val failedAt = holder?.failedAtMs?.longValue ?: 0L
        LaunchedEffect(holder, request.unitId, request.widthDp, activity, failedAt) {
            if (holder == null || holder.ready.value || holder.closed.value) return@LaunchedEffect
            if (activity != null) holder.activityRef = WeakReference(activity)
            if (failedAt > 0L) {
                if (holder.cooldownRetryCount >= MAX_COOLDOWN_RETRIES) return@LaunchedEffect
                val remaining = (FAILED_RETRY_COOLDOWN_MS - (System.currentTimeMillis() - failedAt)).coerceAtLeast(0L)
                if (remaining > 0L) delay(remaining)
            }
            ensureSdkStarted { startLoad(holder, request) }
        }

        val isReady = holder != null && holder.ready.value && !holder.closed.value
        val isClosedOrFailed = holder == null || holder.closed.value || holder.failedAtMs.longValue > 0L
        var loadTimedOut by remember(holder) { mutableStateOf(false) }
        LaunchedEffect(holder, isReady, isClosedOrFailed) {
            if (isReady || isClosedOrFailed) {
                loadTimedOut = false
            } else if (holder != null) {
                delay(INLINE_AD_LOAD_FALLBACK_TIMEOUT_MS)
                if (!holder.ready.value) loadTimedOut = true
            }
        }

        val phase = when {
            isReady -> InlineAdSlotPhase.READY
            isClosedOrFailed || loadTimedOut -> InlineAdSlotPhase.FALLBACK
            else -> InlineAdSlotPhase.LOADING
        }

        val bannerWidthDp = remember(request.widthDp) { innerBannerWidthDp(request.widthDp) }
        val bannerHeightDp = remember(bannerWidthDp) { bannerWidthDp / BANNER_ASPECT_RATIO }
        val contentHeightDp = if (request.format == InlineAdFormat.BANNER) {
            bannerHeightDp
        } else {
            holder?.renderHeightDp?.value?.takeIf { it > 0f } ?: request.heightDp.coerceAtLeast(144f)
        }

        InlineAdGlassFrame(
            phase = phase,
            format = request.format,
            contentHeight = contentHeightDp.dp,
            showVipPromo = request.showVipPromo,
            modifier = modifier,
        ) {
            if (holder != null) {
                val adModifier = if (request.format == InlineAdFormat.BANNER) {
                    Modifier
                        .width(bannerWidthDp.dp)
                        .height(bannerHeightDp.dp)
                        .clip(InlineAdInnerShape)
                } else {
                    Modifier
                        .fillMaxSize()
                        .clip(InlineAdInnerShape)
                }
                key(holder) {
                    AndroidView(
                        factory = { FrameLayout(it) },
                        onRelease = { wrapper -> wrapper.removeAllViews() },
                        modifier = adModifier,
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
            }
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
        const val MAX_COOLDOWN_RETRIES = 3
        const val BANNER_ASPECT_RATIO = 2f
        const val BANNER_TEMPLATE_WIDTH_DP = 300f
        const val MAX_CACHE = 8
        const val MIN_LOAD_INTERVAL_MS = 5_000L
        const val FAILED_RETRY_COOLDOWN_MS = 30_000L
        const val AD_CACHE_TTL_MS = 45 * 60_000L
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
