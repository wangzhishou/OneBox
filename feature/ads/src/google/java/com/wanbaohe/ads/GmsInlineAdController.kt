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
import android.graphics.Outline
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.nativead.AdChoicesView
import com.google.android.gms.ads.nativead.MediaView
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdView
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
 * google 渠道实现：优先 AdMob 原生液态玻璃卡片（NativeAd），兼容 Banner 兜底。
 *
 * 零跳动与缓存策略：
 * - 卡片与 Banner 均统一收敛在 [InlineAdGlassFrame] 内并锁定确定高度（Native 固定 144dp），
 *   加载中显示液态玻璃呼吸骨架，就绪后原位淡入，无填充/超时显示自绘「虚位以待 · 联系商务」卡片；
 * - Native 卡片在同一 Holder 上复用单一 [NativeAdView]，滑出再滑回直接重挂秒出；
 * - Banner 复用 [AdView]，滑出时 pause 保留在 LRU 缓存中，滑回直接 resume；
 * - 注册 [Application.ActivityLifecycleCallbacks] 随宿主 Activity 暂停/恢复/销毁同步清理。
 */
@Singleton
class GmsInlineAdController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val adsConsent: AdsConsentService,
) : InlineAdController {

    override val isSupported: Boolean = true

    override val preferredHomeFormat: InlineAdFormat = InlineAdFormat.CARD

    private val mainHandler = Handler(Looper.getMainLooper())

    private class Holder(
        val key: String,
        val unitId: String,
        val format: InlineAdFormat,
        val widthDp: Float,
        private val mainHandler: Handler,
    ) {
        var adView: AdView? = null
        var nativeAdView: NativeAdView? = null
        var ownerActivityRef: WeakReference<Activity>? = null
        var nativeAd: NativeAd? = null
        val ready = mutableStateOf(false)
        val failedAtMs = mutableLongStateOf(0L)
        var loading: Boolean = false
        var retrySuppressed: Boolean = false
        var pendingLoadRunnable: Runnable? = null
        var loadedAtMs: Long = 0L
        var refCount: Int = 0

        fun cancelPendingLoad() {
            pendingLoadRunnable?.let { mainHandler.removeCallbacks(it) }
            pendingLoadRunnable = null
        }

        fun suppressRetries() {
            retrySuppressed = true
            cancelPendingLoad()
        }

        fun isExpired(now: Long): Boolean =
            ready.value && loadedAtMs > 0L && now - loadedAtMs > AD_CACHE_TTL_MS

        fun isInFailureCooldown(now: Long): Boolean {
            val failedAt = failedAtMs.longValue
            return failedAt > 0L && now - failedAt < FAILED_RETRY_COOLDOWN_MS
        }

        fun destroy() {
            cancelPendingLoad()
            adView?.let { view ->
                (view.parent as? ViewGroup)?.removeView(view)
                ignoreError { view.destroy() }
            }
            adView = null
            nativeAdView?.let { view ->
                (view.parent as? ViewGroup)?.removeView(view)
                ignoreError { view.destroy() }
            }
            nativeAdView = null
            ownerActivityRef = null
            ignoreError { nativeAd?.destroy() }
            nativeAd = null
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

                override fun onActivityResumed(activity: Activity) = onMain {
                    holders.values.forEach { holder ->
                        if (holder.refCount > 0 && holder.ownerActivityRef?.get() === activity) {
                            ignoreError { holder.adView?.resume() }
                        }
                    }
                }

                override fun onActivityPaused(activity: Activity) = onMain {
                    holders.values.forEach { holder ->
                        if (holder.ownerActivityRef?.get() === activity) {
                            ignoreError { holder.adView?.pause() }
                        }
                    }
                }

                override fun onActivityStopped(activity: Activity) = Unit
                override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit

                override fun onActivityDestroyed(activity: Activity) = onMain {
                    val owned = holders.values
                        .filter { it.ownerActivityRef?.get() === activity }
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
            InlineAdFormat.BANNER -> config.admobBannerId
            InlineAdFormat.CARD -> config.admobNativeId
        }?.takeIf { it.isNotBlank() }
        // google debug 构建默认只用官方测试单元，避免开发调试触发正式广告被判无效流量；
        // release 回退内置正式单元，远端显式下发的 ID 优先级最高。
        val debugFallback = if (BuildConfig.DEBUG) {
            when (format) {
                InlineAdFormat.BANNER -> HomeInlineAdDefaults.ADMOB_TEST_BANNER_ID
                InlineAdFormat.CARD -> HomeInlineAdDefaults.ADMOB_TEST_NATIVE_ID
            }
        } else null
        val fallback = when (format) {
            InlineAdFormat.BANNER -> HomeInlineAdDefaults.ADMOB_BANNER_ID
            InlineAdFormat.CARD -> HomeInlineAdDefaults.ADMOB_NATIVE_ID
        }.takeIf { it.isNotBlank() }
        return remote ?: debugFallback ?: fallback
    }

    private fun innerBannerWidthDp(requestWidthDp: Float): Float =
        requestWidthDp.coerceAtLeast(120f)

    private fun bannerAdSize(bannerContext: Context, requestWidthDp: Float): AdSize {
        val widthDp = innerBannerWidthDp(requestWidthDp).roundToInt().coerceAtLeast(120)
        return AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(bannerContext, widthDp)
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

    private fun attachHolder(holder: Holder) {
        onMain {
            val wasDetached = holder.refCount == 0
            holder.refCount++
            if (wasDetached && !holder.ready.value) {
                holder.retrySuppressed = false
                if (!holder.isInFailureCooldown(System.currentTimeMillis())) {
                    holder.failedAtMs.longValue = 0L
                }
            }
            if (holder.adView != null) {
                ignoreError { holder.adView?.resume() }
            }
        }
    }

    private fun releaseHolder(holder: Holder) {
        onMain {
            holder.refCount = (holder.refCount - 1).coerceAtLeast(0)
            if (holder.refCount == 0) {
                if (holders[holder.key] !== holder) {
                    holder.destroy()
                } else {
                    if (holder.adView != null) {
                        ignoreError { holder.adView?.pause() }
                    }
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
            val sameSpec = cached.unitId == request.unitId &&
                cached.format == request.format &&
                (request.format == InlineAdFormat.CARD || cached.widthDp == request.widthDp)
            val ownerValid = activity == null ||
                cached.ownerActivityRef?.get().let { it == null || (!it.isDestroyed && it === activity) }
            // 规格与宿主一致时才复用仍在屏的 Holder；widthDp 变化（折叠屏/分屏）允许 Banner 重建。
            if (cached.refCount > 0 && sameSpec && ownerValid) return cached
            if (sameSpec && ownerValid && !cached.isExpired(now)) {
                if (cached.refCount == 0 && !cached.ready.value) {
                    cached.retrySuppressed = false
                    if (!cached.isInFailureCooldown(now)) {
                        cached.failedAtMs.longValue = 0L
                    }
                }
                if (activity != null && cached.ownerActivityRef == null) {
                    cached.ownerActivityRef = WeakReference(activity)
                }
                return cached
            }
            if (cached.refCount == 0) destroyHolder(cached)
        }

        val holder = Holder(request.key, request.unitId, request.format, request.widthDp, mainHandler)
        if (activity != null) {
            holder.ownerActivityRef = WeakReference(activity)
        }
        holders[request.key] = holder
        trimCache()
        return holder
    }

    override fun preload(request: InlineAdRequest, context: Context) {
        if (request.unitId.isBlank() || request.widthDp <= 0f) return
        val activity = findActivity(context)
        onMain {
            val holder = obtainHolderOnMain(request, activity) ?: return@onMain
            ensureLoaded(holder, request, activity ?: this.context)
        }
    }

    private fun ensureLoaded(holder: Holder, request: InlineAdRequest, viewContext: Context) {
        onMain {
            if (holders[holder.key] !== holder || holder.retrySuppressed) return@onMain
            val now = System.currentTimeMillis()
            if (holder.loading || holder.ready.value) return@onMain
            if (holder.isInFailureCooldown(now)) return@onMain
            if (!adsConsent.canRequestAds()) return@onMain
            adsConsent.initializeMobileAdsIfAllowed {
                onMain {
                    if (holders[holder.key] === holder && !holder.retrySuppressed) {
                        loadAd(holder, request, viewContext)
                    }
                }
            }
        }
    }

    private fun loadAd(holder: Holder, request: InlineAdRequest, viewContext: Context) {
        val now = System.currentTimeMillis()
        if (holder.loading || holder.ready.value || holder.retrySuppressed) return
        if (holder.isInFailureCooldown(now)) return
        holder.loading = true
        val lastStart = lastLoadStartMs[holder.key] ?: 0L
        val delayMs = (MIN_LOAD_INTERVAL_MS - (now - lastStart)).coerceAtLeast(0L)
        lastLoadStartMs[holder.key] = now + delayMs
        if (delayMs == 0L) {
            startAdLoad(holder, request, viewContext)
        } else {
            holder.cancelPendingLoad()
            val runnable = Runnable {
                holder.pendingLoadRunnable = null
                startAdLoad(holder, request, viewContext)
            }
            holder.pendingLoadRunnable = runnable
            mainHandler.postDelayed(runnable, delayMs)
        }
    }

    private fun startAdLoad(holder: Holder, request: InlineAdRequest, viewContext: Context) {
        if (holders[holder.key] !== holder || holder.retrySuppressed || !holder.loading) {
            holder.loading = false
            return
        }
        val adRequest = AdRequest.Builder().build()
        if (request.format == InlineAdFormat.BANNER) {
            val activity = holder.ownerActivityRef?.get() ?: findActivity(viewContext)
            if (activity != null && activity.isDestroyed) {
                holder.loading = false
                destroyHolder(holder)
                return
            }
            val bannerContext = activity ?: viewContext
            if (activity != null) holder.ownerActivityRef = WeakReference(activity)
            val adSize = bannerAdSize(bannerContext, request.widthDp)
            val adView = AdView(bannerContext)
            holder.adView = adView
            adView.adUnitId = request.unitId
            adView.setAdSize(adSize)
            adView.adListener = object : AdListener() {
                override fun onAdLoaded() {
                    holder.loading = false
                    holder.failedAtMs.longValue = 0L
                    if (holders[holder.key] === holder) {
                        holder.loadedAtMs = System.currentTimeMillis()
                        if (holder.refCount == 0) ignoreError { adView.pause() }
                        holder.ready.value = true
                    } else {
                        ignoreError { adView.destroy() }
                    }
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    holder.loading = false
                    holder.ready.value = false
                    // 仅在前台可见时标记冷却失败，避免后台预加载 NO_FILL 阻止用户首次滑入时发起正常前台加载。
                    if (holder.refCount > 0) {
                        holder.failedAtMs.longValue = System.currentTimeMillis()
                    }
                    (adView.parent as? ViewGroup)?.removeView(adView)
                    ignoreError { adView.destroy() }
                    if (holder.adView === adView) holder.adView = null
                }
            }
            adView.loadAd(adRequest)
        } else {
            val loader = AdLoader.Builder(context, request.unitId)
                .forNativeAd { nativeAd ->
                    holder.loading = false
                    holder.failedAtMs.longValue = 0L
                    if (holders[holder.key] !== holder) {
                        nativeAd.destroy()
                        return@forNativeAd
                    }
                    holder.nativeAdView?.let { oldView ->
                        (oldView.parent as? ViewGroup)?.removeView(oldView)
                        ignoreError { oldView.destroy() }
                    }
                    holder.nativeAdView = null
                    ignoreError { holder.nativeAd?.destroy() }
                    holder.nativeAd = nativeAd
                    holder.loadedAtMs = System.currentTimeMillis()
                    holder.ready.value = true
                }
                .withAdListener(object : AdListener() {
                    override fun onAdFailedToLoad(error: LoadAdError) {
                        holder.loading = false
                        holder.ready.value = false
                        if (holder.refCount > 0) {
                            holder.failedAtMs.longValue = System.currentTimeMillis()
                        }
                        ignoreError { holder.nativeAd?.destroy() }
                        holder.nativeAd = null
                    }
                })
                .build()
            loader.loadAd(adRequest)
        }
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
            if (request.format == InlineAdFormat.CARD) 0f else request.widthDp,
            activity,
        ) { obtainHolderOnMain(request, activity) }

        DisposableEffect(holder) {
            if (holder != null) attachHolder(holder)
            onDispose {
                if (holder != null) releaseHolder(holder)
            }
        }

        val isReady = holder != null && holder.ready.value &&
            (if (holder.format == InlineAdFormat.CARD) holder.nativeAd != null else holder.adView != null)
        val hasFailed = holder != null && holder.failedAtMs.longValue > 0L
        var loadTimedOut by remember(holder) { mutableStateOf(false) }
        // 本轮可见周期进入「虚位以待」兜底卡（前台失败或 7s 超时）后即锁定本轮展示并停止本轮重试，
        // 避免迟到广告顶替引发误触（AdMob 政策红线）；滑出再滑回后 remember(holder) 复位，冷却过后可再发起请求。
        var fallbackLocked by remember(holder) { mutableStateOf(false) }

        LaunchedEffect(holder, request.unitId, request.widthDp) {
            if (holder == null || holder.ready.value || holder.failedAtMs.longValue > 0L) return@LaunchedEffect
            ensureLoaded(holder, request, composeContext)
        }

        LaunchedEffect(holder, isReady, hasFailed) {
            if (isReady) {
                loadTimedOut = false
            } else if (hasFailed) {
                loadTimedOut = false
                fallbackLocked = true
                holder.suppressRetries()
            } else if (holder != null) {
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
            holder == null || hasFailed || loadTimedOut || fallbackLocked -> InlineAdSlotPhase.FALLBACK
            else -> InlineAdSlotPhase.LOADING
        }

        val density = LocalDensity.current
        val nativeCardHeightDp = remember(density.fontScale) {
            (NATIVE_CARD_HEIGHT_DP * density.fontScale.coerceIn(1f, 1.35f))
                .coerceAtMost(MAX_NATIVE_CARD_HEIGHT_DP)
        }
        val bannerWidthDp = remember(request.widthDp) { innerBannerWidthDp(request.widthDp) }
        val bannerHeightDp = remember(request.format, bannerWidthDp, composeContext, nativeCardHeightDp) {
            if (request.format == InlineAdFormat.BANNER) {
                bannerAdSize(composeContext, request.widthDp).height.takeIf { it > 0 }?.toFloat() ?: 90f
            } else {
                nativeCardHeightDp
            }
        }
        val contentHeightDp = if (request.format == InlineAdFormat.CARD) nativeCardHeightDp else bannerHeightDp

        InlineAdGlassFrame(
            phase = phase,
            format = request.format,
            contentHeight = contentHeightDp.dp,
            showVipPromo = request.showVipPromo,
            modifier = modifier,
        ) {
            if (holder != null && holder.format == InlineAdFormat.CARD) {
                val nativeAd = holder.nativeAd
                if (nativeAd != null) {
                    val onSurface = MaterialTheme.colorScheme.onSurface.toArgb()
                    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()
                    val surfaceContainerHighest = MaterialTheme.colorScheme.surfaceContainerHighest.toArgb()
                    val primaryContainer = MaterialTheme.colorScheme.primaryContainer.toArgb()
                    val onPrimaryContainer = MaterialTheme.colorScheme.onPrimaryContainer.toArgb()

                    GlassSurface(
                        modifier = Modifier.fillMaxSize(),
                        style = GlassStyle.Regular,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = InlineAdInnerShape,
                    ) {
                        key(holder, nativeAd) {
                            AndroidView(
                                factory = { FrameLayout(it) },
                                onRelease = { wrapper -> wrapper.removeAllViews() },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(InlineAdInnerShape),
                                update = { wrapper ->
                                    val adView = holder.nativeAdView ?: bindNativeCard(composeContext, nativeAd).also {
                                        holder.nativeAdView = it
                                        if (activity != null) holder.ownerActivityRef = WeakReference(activity)
                                    }
                                    if (adView.parent !== wrapper) {
                                        (adView.parent as? ViewGroup)?.removeView(adView)
                                        wrapper.removeAllViews()
                                        wrapper.addView(
                                            adView,
                                            FrameLayout.LayoutParams(
                                                ViewGroup.LayoutParams.MATCH_PARENT,
                                                ViewGroup.LayoutParams.MATCH_PARENT,
                                            ),
                                        )
                                    }
                                    applyNativeCardColors(
                                        adView = adView,
                                        onSurface = onSurface,
                                        onSurfaceVariant = onSurfaceVariant,
                                        surfaceContainerHighest = surfaceContainerHighest,
                                        primaryContainer = primaryContainer,
                                        onPrimaryContainer = onPrimaryContainer,
                                    )
                                },
                            )
                        }
                    }
                }
            } else if (holder != null) {
                val adView = holder.adView
                if (adView != null) {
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
                            key(holder, adView) {
                                AndroidView(
                                    factory = { FrameLayout(it) },
                                    onRelease = { wrapper -> wrapper.removeAllViews() },
                                    modifier = Modifier
                                        .width(bannerWidthDp.dp)
                                        .height(bannerHeightDp.dp)
                                        .clip(InlineAdInnerShape),
                                    update = { wrapper ->
                                        if (adView.parent !== wrapper) {
                                            (adView.parent as? ViewGroup)?.removeView(adView)
                                            wrapper.removeAllViews()
                                            wrapper.addView(
                                                adView,
                                                FrameLayout.LayoutParams(
                                                    ViewGroup.LayoutParams.WRAP_CONTENT,
                                                    ViewGroup.LayoutParams.WRAP_CONTENT,
                                                    Gravity.CENTER,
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
        }
    }

    private fun bindNativeCard(context: Context, nativeAd: NativeAd): NativeAdView {
        val adView = LayoutInflater.from(context)
            .inflate(R.layout.inline_ad_native_card, null, false) as NativeAdView
        val density = context.resources.displayMetrics.density
        adView.adChoicesView = adView.findViewById<AdChoicesView>(R.id.inline_ad_choices)
        adView.headlineView = adView.findViewById<TextView>(R.id.inline_ad_headline)
        adView.bodyView = adView.findViewById<TextView>(R.id.inline_ad_body)
        adView.iconView = adView.findViewById<ImageView>(R.id.inline_ad_icon)
        adView.callToActionView = adView.findViewById<TextView>(R.id.inline_ad_cta)
        adView.mediaView = adView.findViewById<MediaView>(R.id.inline_ad_media)

        val headline = adView.headlineView as TextView
        val body = adView.bodyView as TextView
        val icon = adView.iconView as ImageView
        val cta = adView.callToActionView as TextView
        val media = adView.mediaView as MediaView

        headline.text = nativeAd.headline

        val bodyText = nativeAd.body
        body.text = bodyText
        body.visibility = if (bodyText.isNullOrBlank()) View.GONE else View.VISIBLE

        val iconDrawable = nativeAd.icon?.drawable
        if (iconDrawable != null) {
            icon.setImageDrawable(iconDrawable)
            icon.clipToRoundRect(6f * density)
            icon.visibility = View.VISIBLE
        } else {
            icon.visibility = View.GONE
        }

        val ctaText = nativeAd.callToAction
        cta.text = ctaText
        cta.visibility = if (ctaText.isNullOrBlank()) View.GONE else View.VISIBLE

        if (nativeAd.mediaContent != null) {
            media.setImageScaleType(ImageView.ScaleType.CENTER_CROP)
            media.clipToRoundRect(10f * density)
            media.visibility = View.VISIBLE
        } else {
            media.visibility = View.GONE
        }

        adView.setNativeAd(nativeAd)
        return adView
    }

    private fun View.clipToRoundRect(radiusPx: Float) {
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, radiusPx)
            }
        }
        clipToOutline = true
    }

    private fun applyNativeCardColors(
        adView: NativeAdView,
        onSurface: Int,
        onSurfaceVariant: Int,
        surfaceContainerHighest: Int,
        primaryContainer: Int,
        onPrimaryContainer: Int,
    ) {
        (adView.headlineView as? TextView)?.setTextColor(onSurface)
        (adView.bodyView as? TextView)?.setTextColor(onSurfaceVariant)
        adView.findViewById<TextView>(R.id.inline_ad_label)?.let { label ->
            label.setTextColor(onSurfaceVariant)
            val bg = (label.background as? GradientDrawable) ?: GradientDrawable().also {
                it.shape = GradientDrawable.RECTANGLE
                it.cornerRadius = 999f
                label.background = it
            }
            bg.setColor(surfaceContainerHighest)
        }
        (adView.callToActionView as? TextView)?.let { cta ->
            cta.setTextColor(onPrimaryContainer)
            val bg = (cta.background as? GradientDrawable) ?: GradientDrawable().also {
                it.shape = GradientDrawable.RECTANGLE
                it.cornerRadius = 999f
                cta.background = it
            }
            bg.setColor(primaryContainer)
        }
    }

    private tailrec fun findActivity(ctx: Context?): Activity? = when (ctx) {
        null -> null
        is Activity -> ctx
        is ContextWrapper -> findActivity(ctx.baseContext)
        else -> null
    }

    companion object {
        private const val NATIVE_CARD_HEIGHT_DP = 144f
        private const val MAX_NATIVE_CARD_HEIGHT_DP = 196f
        private const val MAX_CACHE = 8
        private const val MIN_LOAD_INTERVAL_MS = 3_000L
        private const val FAILED_RETRY_COOLDOWN_MS = 30_000L
        private const val AD_CACHE_TTL_MS = 45 * 60_000L

        private inline fun ignoreError(block: () -> Unit) {
            try {
                block()
            } catch (_: Exception) {
            }
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class InlineAdModule {

    @Binds
    @Singleton
    abstract fun bindInlineAdController(impl: GmsInlineAdController): InlineAdController

    @Binds
    @Singleton
    abstract fun bindAdsConsentService(impl: GmsAdConsentService): AdsConsentService
}
