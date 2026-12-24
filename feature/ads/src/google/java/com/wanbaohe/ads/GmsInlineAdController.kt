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
import android.content.res.ColorStateList
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.nativead.MediaView
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdView
import com.shifenmiao.model.remote.HomeFeedAdsConfig
import com.shifenmiao.interfaces.ads.AdsConsentService
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.util.LinkedHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * google 渠道实现：AdMob 通栏自适应 Banner + 单列 Native 卡片广告。
 * 同一组合实例内通过引用计数（refCount）复用 Holder，避免 Lazy 重排时误销毁仍在屏广告；
 * 广告彻底滑出组合后延迟一拍清理并销毁 WebView，下次进入组合重新加载新素材，避免复用已失效的 WebView 白屏。
 */
@Singleton
class GmsInlineAdController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val adsConsent: AdsConsentService,
) : InlineAdController {

    override val isSupported: Boolean = true

    private val mainHandler = Handler(Looper.getMainLooper())

    private class Holder(
        val key: String,
        val unitId: String,
        val format: InlineAdFormat,
        val widthDp: Float,
    ) {
        var adView: AdView? = null
        var nativeAdView: NativeAdView? = null
        var nativeAd: NativeAd? = null
        val ready = mutableStateOf(false)
        var loading: Boolean = false
        var failed: Boolean = false
        var refCount: Int = 0

        val view: View?
            get() = adView ?: nativeAdView

        fun detach() {
            view?.let { (it.parent as? ViewGroup)?.removeView(it) }
        }

        fun destroy() {
            detach()
            try {
                adView?.destroy()
            } catch (_: Exception) {
            }
            adView = null
            try {
                nativeAdView?.destroy()
            } catch (_: Exception) {
            }
            nativeAdView = null
            try {
                nativeAd?.destroy()
            } catch (_: Exception) {
            }
            nativeAd = null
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
            // 下一拍再检查 refCount：若 Lazy 在同一帧内释放并重建同一槽位，新组合已先 ++，不会误杀。
            mainHandler.post {
                if (holder.refCount == 0) destroyHolder(holder)
            }
        }
    }

    private fun obtainHolder(request: InlineAdRequest): Holder? {
        if (request.unitId.isBlank() || request.widthDp <= 0f) return null
        var result: Holder? = null
        onMain {
            val cached = holders[request.key]
            if (cached != null && cached.unitId == request.unitId && cached.widthDp == request.widthDp) {
                result = cached
                return@onMain
            }
            if (cached != null) destroyHolder(cached)

            val holder = Holder(request.key, request.unitId, request.format, request.widthDp)
            holders[request.key] = holder
            trimCache()
            result = holder
        }
        return result
    }

    private fun ensureLoaded(holder: Holder, request: InlineAdRequest, viewContext: Context) {
        onMain {
            if (holders[holder.key] !== holder) return@onMain
            if (holder.loading || holder.ready.value || holder.failed) return@onMain
            if (!adsConsent.canRequestAds()) return@onMain
            adsConsent.initializeMobileAdsIfAllowed {
                onMain {
                    if (holders[holder.key] === holder) loadAd(holder, request, viewContext)
                }
            }
        }
    }

    private fun loadAd(holder: Holder, request: InlineAdRequest, viewContext: Context) {
        if (holder.loading || holder.ready.value || holder.failed) return
        holder.loading = true
        val now = System.currentTimeMillis()
        val lastStart = lastLoadStartMs[holder.key] ?: 0L
        val delayMs = (MIN_LOAD_INTERVAL_MS - (now - lastStart)).coerceAtLeast(0L)
        lastLoadStartMs[holder.key] = now + delayMs
        mainHandler.postDelayed({ startAdLoad(holder, request, viewContext) }, delayMs)
    }

    private fun startAdLoad(holder: Holder, request: InlineAdRequest, viewContext: Context) {
        if (holders[holder.key] !== holder || !holder.loading) return
        if (holder.refCount <= 0) {
            destroyHolder(holder)
            return
        }
        val adRequest = AdRequest.Builder().build()
        if (request.format == InlineAdFormat.BANNER) {
            val widthDp = request.widthDp.toInt().coerceAtLeast(1)
            val adSize = AdSize.getLargeAnchoredAdaptiveBannerAdSize(viewContext, widthDp)
            val adView = AdView(viewContext)
            holder.adView = adView
            adView.adUnitId = request.unitId
            adView.setAdSize(adSize)
            adView.adListener = object : AdListener() {
                override fun onAdLoaded() {
                    holder.loading = false
                    if (holders[holder.key] === holder) holder.ready.value = true
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    holder.loading = false
                    holder.ready.value = false
                    holder.failed = true
                    (adView.parent as? ViewGroup)?.removeView(adView)
                    adView.destroy()
                    if (holder.adView === adView) holder.adView = null
                }
            }
            adView.loadAd(adRequest)
        } else {
            val loader = AdLoader.Builder(viewContext, request.unitId)
                .forNativeAd { nativeAd ->
                    holder.loading = false
                    if (holders[holder.key] !== holder) {
                        nativeAd.destroy()
                        return@forNativeAd
                    }
                    holder.nativeAd = nativeAd
                    holder.ready.value = true
                }
                .withAdListener(object : AdListener() {
                    override fun onAdFailedToLoad(error: LoadAdError) {
                        holder.loading = false
                        holder.ready.value = false
                        holder.failed = true
                        holder.nativeAd?.destroy()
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

    @Composable
    override fun Render(request: InlineAdRequest, modifier: Modifier) {
        val composeContext = LocalContext.current
        val holder = remember(
            request.key,
            request.unitId,
            request.format,
            request.widthDp,
        ) { obtainHolder(request) }
        DisposableEffect(holder) {
            if (holder != null) {
                onMain { holder.refCount++ }
            }
            onDispose {
                if (holder != null) releaseHolder(holder)
            }
        }
        LaunchedEffect(holder, request.unitId, request.widthDp, holder?.ready?.value) {
            if (holder != null) ensureLoaded(holder, request, composeContext)
        }
        if (holder == null || !holder.ready.value) return

        Column(modifier = modifier) {
            if (holder.format == InlineAdFormat.CARD) {
                val nativeAd = holder.nativeAd
                if (nativeAd != null) {
                    val onSurface = MaterialTheme.colorScheme.onSurface.toArgb()
                    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()
                    val primaryContainer = MaterialTheme.colorScheme.primaryContainer.toArgb()
                    val onPrimaryContainer = MaterialTheme.colorScheme.onPrimaryContainer.toArgb()
                    val cardShape = MaterialTheme.shapes.large
                    val cardModifier = Modifier
                        .fillMaxWidth()
                        .glassBackground(
                            shape = cardShape,
                            style = GlassStyle.Thin,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                        )
                        .clip(cardShape)
                    key(holder) {
                        AndroidView(
                            factory = { FrameLayout(it) },
                            onRelease = { wrapper ->
                                wrapper.removeAllViews()
                            },
                            modifier = cardModifier,
                            update = { wrapper ->
                                val adView = holder.nativeAdView
                                    ?: bindNativeCard(composeContext, nativeAd).also { holder.nativeAdView = it }
                                if (adView.parent !== wrapper) {
                                    (adView.parent as? ViewGroup)?.removeView(adView)
                                    wrapper.removeAllViews()
                                    wrapper.addView(
                                        adView,
                                        FrameLayout.LayoutParams(
                                            ViewGroup.LayoutParams.MATCH_PARENT,
                                            ViewGroup.LayoutParams.WRAP_CONTENT,
                                        ),
                                    )
                                }
                                applyNativeCardColors(
                                    adView, onSurface, onSurfaceVariant, primaryContainer, onPrimaryContainer,
                                )
                            },
                        )
                    }
                }
            } else {
                val adView = holder.adView
                if (adView != null) {
                    key(holder) {
                        AndroidView(
                            factory = { FrameLayout(it) },
                            onRelease = { wrapper -> wrapper.removeAllViews() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.large),
                            update = { wrapper ->
                                if (adView.parent !== wrapper) {
                                    (adView.parent as? ViewGroup)?.removeView(adView)
                                    wrapper.removeAllViews()
                                    wrapper.addView(
                                        adView,
                                        FrameLayout.LayoutParams(
                                            ViewGroup.LayoutParams.WRAP_CONTENT,
                                            ViewGroup.LayoutParams.WRAP_CONTENT,
                                        ),
                                    )
                                }
                            },
                        )
                    }
                }
            }
            if (request.showVipPromo) InlineAdVipPromoFooter()
        }
    }

    private fun bindNativeCard(context: Context, nativeAd: NativeAd): NativeAdView {
        val adView = LayoutInflater.from(context)
            .inflate(R.layout.inline_ad_native_card, null, false) as NativeAdView
        adView.headlineView = adView.findViewById<TextView>(R.id.inline_ad_headline)
        adView.bodyView = adView.findViewById<TextView>(R.id.inline_ad_body)
        adView.iconView = adView.findViewById<ImageView>(R.id.inline_ad_icon)
        adView.callToActionView = adView.findViewById<Button>(R.id.inline_ad_cta)
        adView.mediaView = adView.findViewById<MediaView>(R.id.inline_ad_media)

        val headline = adView.headlineView as TextView
        val body = adView.bodyView as TextView
        val icon = adView.iconView as ImageView
        val cta = adView.callToActionView as Button
        val media = adView.mediaView as MediaView

        headline.text = nativeAd.headline

        val bodyText = nativeAd.body
        body.text = bodyText
        body.visibility = if (bodyText.isNullOrBlank()) View.GONE else View.VISIBLE

        val iconDrawable = nativeAd.icon?.drawable
        if (iconDrawable != null) {
            icon.setImageDrawable(iconDrawable)
            icon.visibility = View.VISIBLE
        } else {
            icon.visibility = View.GONE
        }

        val ctaText = nativeAd.callToAction
        cta.text = ctaText
        cta.visibility = if (ctaText.isNullOrBlank()) View.GONE else View.VISIBLE

        media.visibility = if (nativeAd.mediaContent != null) View.VISIBLE else View.GONE

        adView.setNativeAd(nativeAd)
        return adView
    }

    private fun applyNativeCardColors(
        adView: NativeAdView,
        onSurface: Int,
        onSurfaceVariant: Int,
        primaryContainer: Int,
        onPrimaryContainer: Int,
    ) {
        (adView.headlineView as? TextView)?.setTextColor(onSurface)
        (adView.bodyView as? TextView)?.setTextColor(onSurfaceVariant)
        adView.findViewById<TextView>(R.id.inline_ad_label)?.setTextColor(onSurfaceVariant)
        (adView.callToActionView as? Button)?.let { cta ->
            cta.backgroundTintList = ColorStateList.valueOf(primaryContainer)
            cta.setTextColor(onPrimaryContainer)
        }
    }

    companion object {
        private const val MAX_CACHE = 8
        private const val MIN_LOAD_INTERVAL_MS = 3_000L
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
