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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.bytedance.sdk.openadsdk.AdSlot
import com.bytedance.sdk.openadsdk.TTAdConstant
import com.bytedance.sdk.openadsdk.TTAdDislike
import com.bytedance.sdk.openadsdk.TTAdLoadType
import com.bytedance.sdk.openadsdk.TTAdNative
import com.bytedance.sdk.openadsdk.TTAdSdk
import com.bytedance.sdk.openadsdk.TTNativeExpressAd
import com.bytedance.sdk.openadsdk.mediation.ad.MediationAdSlot
import com.shifenmiao.base.utils.CoreUtils
import com.shifenmiao.interfaces.ads.AdsConsentService
import com.shifenmiao.model.remote.HomeFeedAdsConfig
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.delay
import java.lang.ref.WeakReference
import java.util.LinkedHashMap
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
    private val sdkInitializer: GroMoreSdkInitializer,
) : InlineAdController {

    override val isSupported: Boolean = true

    private val mainHandler = Handler(Looper.getMainLooper())

    private class Holder(
        val key: String,
        val slotId: String,
        val format: InlineAdFormat,
        val widthDp: Float,
        val container: FrameLayout,
        private val mainHandler: Handler,
    ) {
        var ad: TTNativeExpressAd? = null
        var activityRef: WeakReference<Activity>? = null
        val ready = mutableStateOf(false)
        val closed = mutableStateOf(false)
        val renderHeightDp = mutableStateOf(0f)
        val failedAtMs = mutableLongStateOf(0L)
        var loading: Boolean = false
        var pendingBackoff: Boolean = false
        var retrySuppressed: Boolean = false
        var pendingLoadRunnable: Runnable? = null
        var pendingRetryRunnable: Runnable? = null
        var loadedAtMs: Long = 0L
        var configRetried: Boolean = false
        var retryCount: Int = 0
        var refCount: Int = 0

        fun cancelPendingRunnables() {
            pendingLoadRunnable?.let { mainHandler.removeCallbacks(it) }
            pendingLoadRunnable = null
            pendingRetryRunnable?.let { mainHandler.removeCallbacks(it) }
            pendingRetryRunnable = null
            pendingBackoff = false
        }

        fun suppressRetries() {
            retrySuppressed = true
            cancelPendingRunnables()
        }

        fun isExpired(now: Long): Boolean =
            ready.value && loadedAtMs > 0L && now - loadedAtMs > AD_CACHE_TTL_MS

        fun isInFailureCooldown(now: Long): Boolean {
            val failedAt = failedAtMs.longValue
            return failedAt > 0L && now - failedAt < FAILED_RETRY_COOLDOWN_MS
        }

        fun destroy() {
            cancelPendingRunnables()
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
        requestWidthDp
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
                holder.retrySuppressed = false
                holder.retryCount = 0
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
                if (cached.refCount == 0 && !cached.ready.value) {
                    cached.retrySuppressed = false
                    cached.retryCount = 0
                    if (!cached.isInFailureCooldown(now)) {
                        cached.failedAtMs.longValue = 0L
                    }
                }
                if (activity != null && cached.activityRef == null) {
                    cached.activityRef = WeakReference(activity)
                }
                return cached
            }
            if (cached.refCount == 0) destroyHolder(cached)
        }

        val container = FrameLayout(activity ?: context)
        val holder = Holder(request.key, request.unitId, request.format, request.widthDp, container, mainHandler)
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
            ensureSdkAndLoad(holder, request)
        }
    }

    private fun ensureSdkAndLoad(holder: Holder, request: InlineAdRequest) {
        if (CoreUtils.isShowPrivacyPolicyDialog()) return
        sdkInitializer.ensureStarted(
            onSuccess = { startLoad(holder, request) },
            onFailure = { _, _ ->
                if (holders[holder.key] === holder && !holder.ready.value) {
                    holder.loading = false
                    // 仅在前台槽位可见时记录失败，避免后台预加载失败误伤用户首次滑入时的正常加载。
                    if (holder.refCount > 0) {
                        holder.failedAtMs.longValue = System.currentTimeMillis()
                    }
                }
            },
        )
    }

    private fun startLoad(holder: Holder, request: InlineAdRequest, bypassThrottle: Boolean = false) {
        onMain {
            val now = System.currentTimeMillis()
            if (holders[holder.key] !== holder || holder.closed.value || holder.retrySuppressed) return@onMain
            if (holder.loading || holder.pendingBackoff || holder.ready.value) return@onMain
            if (holder.isInFailureCooldown(now)) return@onMain
            if (CoreUtils.isShowPrivacyPolicyDialog()) return@onMain
            if (request.widthDp <= 0f) return@onMain

            holder.loading = true
            val delayMs = if (bypassThrottle) {
                0L
            } else {
                (MIN_LOAD_INTERVAL_MS - (now - (lastLoadStartMs[holder.key] ?: 0L))).coerceAtLeast(0L)
            }
            lastLoadStartMs[holder.key] = now + delayMs
            if (delayMs == 0L) {
                loadExpressAdInternal(holder, request)
            } else {
                holder.pendingLoadRunnable?.let { mainHandler.removeCallbacks(it) }
                val runnable = Runnable {
                    holder.pendingLoadRunnable = null
                    loadExpressAdInternal(holder, request)
                }
                holder.pendingLoadRunnable = runnable
                mainHandler.postDelayed(runnable, delayMs)
            }
        }
    }

    private fun loadExpressAdInternal(holder: Holder, request: InlineAdRequest) {
        onMain {
            if (holders[holder.key] !== holder || holder.closed.value || holder.retrySuppressed || !holder.loading) {
                holder.loading = false
                return@onMain
            }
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
            // Banner 代码位平台锁定 300*150 比例，按广告位可用宽度保持 2:1 确定尺寸；
            // 信息流代码位开启优选模板，官方要求 express 高度传 0 让模板自适应高度。
            val bannerWidthDp = innerBannerWidthDp(request.widthDp)
            val expressWidthDp = if (request.format == InlineAdFormat.BANNER) {
                bannerWidthDp
            } else {
                request.widthDp.coerceAtLeast(120f)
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
                    if (
                        code == GROMORE_CONFIG_NOT_READY &&
                        !holder.configRetried &&
                        holder.refCount > 0 &&
                        !holder.retrySuppressed
                    ) {
                        // 冷启动聚合配置未就绪(840040)：2s 后绕过 5s 限流快速重试一次，确保在 7s 超时窗口内完成恢复。
                        holder.configRetried = true
                        holder.pendingBackoff = true
                        holder.pendingRetryRunnable?.let { mainHandler.removeCallbacks(it) }
                        val retryRunnable = Runnable {
                            holder.pendingRetryRunnable = null
                            holder.pendingBackoff = false
                            if (holders[holder.key] === holder && !holder.closed.value && holder.refCount > 0 && !holder.retrySuppressed) {
                                startLoad(holder, request, bypassThrottle = true)
                            }
                        }
                        holder.pendingRetryRunnable = retryRunnable
                        mainHandler.postDelayed(retryRunnable, CONFIG_RETRY_DELAY_MS)
                    } else if (
                        code == GROMORE_ALL_ADN_FAILED &&
                        holder.retryCount < MAX_RETRY_COUNT &&
                        holder.refCount > 0 &&
                        !holder.retrySuppressed
                    ) {
                        // 20005 无填充：在超时窗口内仅做一次快速重试，避免 10s/20s/30s 慢退避与兜底卡锁定打架浪费流量。
                        holder.retryCount++
                        holder.pendingBackoff = true
                        holder.pendingRetryRunnable?.let { mainHandler.removeCallbacks(it) }
                        val retryRunnable = Runnable {
                            holder.pendingRetryRunnable = null
                            holder.pendingBackoff = false
                            if (holders[holder.key] === holder && !holder.closed.value && holder.refCount > 0 && !holder.retrySuppressed) {
                                startLoad(holder, request, bypassThrottle = true)
                            }
                        }
                        holder.pendingRetryRunnable = retryRunnable
                        mainHandler.postDelayed(retryRunnable, FAST_RETRY_DELAY_MS)
                    } else if (holder.refCount > 0) {
                        // 仅在前台槽位可见时落冷却失败标记；后台预加载失败直接静默结束，待用户滑入时正常发起前台请求。
                        holder.failedAtMs.longValue = System.currentTimeMillis()
                    }
                }

                override fun onNativeExpressAdLoad(ads: MutableList<TTNativeExpressAd>?) {
                    val ad = ads?.firstOrNull()
                    if (ad == null) {
                        holder.loading = false
                        if (holder.refCount > 0) {
                            holder.failedAtMs.longValue = System.currentTimeMillis()
                        }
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
                                if (holder.refCount > 0) {
                                    holder.failedAtMs.longValue = System.currentTimeMillis()
                                }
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
                                        if (holder.refCount > 0) {
                                            holder.failedAtMs.longValue = System.currentTimeMillis()
                                        }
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
                                    holder.failedAtMs.longValue = 0L
                                    holder.loadedAtMs = System.currentTimeMillis()
                                    holder.renderHeightDp.value = actualHeightDp
                                    attachExpressView(holder, expressView, bannerWidthDp)
                                    holder.ready.value = true
                                } catch (e: Exception) {
                                    Log.w(TAG, "onRenderSuccess attach error: ${e.message}")
                                    holder.loading = false
                                    if (holder.refCount > 0) {
                                        holder.failedAtMs.longValue = System.currentTimeMillis()
                                    }
                                    holder.ready.value = false
                                }
                            }

                            override fun onAdDismiss() {
                                holder.closed.value = true
                                holder.ready.value = false
                                holder.suppressRetries()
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
                                        holder.suppressRetries()
                                        if (holder.ad === ad) holder.ad = null
                                        try {
                                            ad.destroy()
                                        } catch (_: Exception) {
                                        }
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
                        if (holder.refCount > 0) {
                            holder.failedAtMs.longValue = System.currentTimeMillis()
                        }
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
                if (holder.refCount > 0) {
                    holder.failedAtMs.longValue = System.currentTimeMillis()
                }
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

    override fun releaseAll() = onMain {
        if (holders.isEmpty()) return@onMain
        val all = holders.values.toList()
        holders.clear()
        all.forEach { it.destroy() }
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
        val isReady = holder != null && holder.ready.value && !holder.closed.value
        val isClosedOrFailed = holder == null || holder.closed.value || holder.failedAtMs.longValue > 0L
        var loadTimedOut by remember(holder) { mutableStateOf(false) }
        // 一旦本轮可见周期展示过「虚位以待」兜底卡（前台失败、7s 超时或用户 Dislike），即锁定本轮展示并停止本轮后续重试；
        // 滑出再滑回后 remember(holder) 自然复位（若在 30s 冷却期内直接沿用兜底卡，冷却过后再次进入组合时可重新发起请求，已缓存素材直接 READY）。
        var fallbackLocked by remember(holder) { mutableStateOf(false) }
        LaunchedEffect(holder, request.unitId, request.widthDp, activity) {
            if (holder == null || holder.ready.value || holder.closed.value || holder.failedAtMs.longValue > 0L) {
                return@LaunchedEffect
            }
            if (activity != null) holder.activityRef = WeakReference(activity)
            ensureSdkAndLoad(holder, request)
        }
        LaunchedEffect(holder, isReady, isClosedOrFailed) {
            if (isReady) {
                loadTimedOut = false
            } else if (isClosedOrFailed) {
                loadTimedOut = false
                fallbackLocked = true
                holder?.suppressRetries()
            } else {
                delay(INLINE_AD_LOAD_FALLBACK_TIMEOUT_MS)
                if (!holder.ready.value) {
                    loadTimedOut = true
                    fallbackLocked = true
                    holder.suppressRetries()
                }
            }
        }

        val phase = when {
            isReady && !fallbackLocked -> InlineAdSlotPhase.READY
            isClosedOrFailed || loadTimedOut || fallbackLocked -> InlineAdSlotPhase.FALLBACK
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
                if (request.format == InlineAdFormat.BANNER) {
                    // 外层与骨架/兜底卡保持同等满宽液态玻璃底衬，避免 300dp Banner 在宽屏/平板上淡入时视觉骤缩留白。
                    GlassSurface(
                        modifier = Modifier.fillMaxSize(),
                        style = GlassStyle.Regular,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = InlineAdInnerShape,
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            key(holder) {
                                AndroidView(
                                    factory = { FrameLayout(it) },
                                    onRelease = { wrapper -> wrapper.removeAllViews() },
                                    modifier = Modifier
                                        .width(bannerWidthDp.dp)
                                        .height(bannerHeightDp.dp)
                                        .clip(InlineAdInnerShape),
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
                } else {
                    key(holder) {
                        AndroidView(
                            factory = { FrameLayout(it) },
                            onRelease = { wrapper -> wrapper.removeAllViews() },
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(InlineAdInnerShape),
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
    }

    private tailrec fun findActivity(ctx: Context?): Activity? = when (ctx) {
        null -> null
        is Activity -> ctx
        is ContextWrapper -> findActivity(ctx.baseContext)
        else -> null
    }

    private companion object {
        const val TAG = "GmInlineAd"
        const val GROMORE_CONFIG_NOT_READY = 840040
        const val GROMORE_ALL_ADN_FAILED = 20005
        const val CONFIG_RETRY_DELAY_MS = 2_000L
        const val FAST_RETRY_DELAY_MS = 2_000L
        const val MAX_RETRY_COUNT = 1
        const val BANNER_ASPECT_RATIO = 2f
        const val BANNER_TEMPLATE_WIDTH_DP = 300f
        const val MAX_CACHE = 8
        const val MIN_LOAD_INTERVAL_MS = 3_000L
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
