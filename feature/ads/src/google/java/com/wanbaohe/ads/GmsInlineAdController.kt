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
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.nativead.AdChoicesView
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdView
import com.shifenmiao.model.remote.HomeFeedAdsConfig
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.util.LinkedHashMap
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * google 渠道实现：AdMob 通栏自适应 Banner + 单列 Native 卡片广告。
 * View 与素材按 key 缓存（LRU 上限 MAX_CACHE），Lazy 滑出屏幕再滑回不重复 loadAd。
 */
@Singleton
class GmsInlineAdController @Inject constructor(
    @ApplicationContext private val context: Context,
) : InlineAdController {

    override val isSupported: Boolean = true

    private val mainHandler = Handler(Looper.getMainLooper())
    private val sdkInitialized = AtomicBoolean(false)

    private class Holder(val key: String, val unitId: String, val format: InlineAdFormat) {
        var adView: AdView? = null
        var nativeAdView: NativeAdView? = null
        var nativeAd: NativeAd? = null
        val ready = mutableStateOf(false)
        var loading: Boolean = false

        val view: View?
            get() = adView ?: nativeAdView

        fun detach() {
            view?.let { (it.parent as? ViewGroup)?.removeView(it) }
        }

        fun destroy() {
            detach()
            adView?.destroy()
            adView = null
            nativeAdView?.destroy()
            nativeAdView = null
            nativeAd?.destroy()
            nativeAd = null
            ready.value = false
        }
    }

    private val holders = LinkedHashMap<String, Holder>(MAX_CACHE, 0.75f, true)

    private inline fun onMain(crossinline block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block() else mainHandler.post { block() }
    }

    override fun unitIdFor(format: InlineAdFormat, config: HomeFeedAdsConfig): String? {
        val remote = when (format) {
            InlineAdFormat.BANNER -> config.admobBannerId
            InlineAdFormat.CARD -> config.admobNativeId
        }?.takeIf { it.isNotBlank() }
        // google debug 构建默认只用官方测试单元，避免开发调试触发正式广告被判无效流量；
        // release 或未配置测试时回退内置正式单元，远端显式下发的 ID 优先级最高。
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

    private fun trimCache() {
        val iterator = holders.entries.iterator()
        while (holders.size > MAX_CACHE && iterator.hasNext()) {
            val eldest = iterator.next().value
            // 正在屏幕上的 View 仍有父容器；优先只清理未挂载项，万不得已才销毁最老项。
            if (eldest.view?.parent == null) {
                eldest.destroy()
                iterator.remove()
            }
        }
        while (holders.size > MAX_CACHE * 2) {
            val iterator2 = holders.entries.iterator()
            if (!iterator2.hasNext()) break
            iterator2.next().value.destroy()
            iterator2.remove()
        }
    }

    private fun obtain(request: InlineAdRequest): Holder? {
        if (request.unitId.isBlank()) return null
        val cached = holders[request.key]
        if (cached != null && cached.unitId == request.unitId) return cached
        cached?.destroy()
        holders.remove(request.key)

        val holder = Holder(request.key, request.unitId, request.format)
        holders[request.key] = holder
        trimCache()

        onMain {
            if (holders[request.key] !== holder) return@onMain
            val start = { loadAd(holder, request) }
            if (sdkInitialized.get()) {
                start()
            } else {
                MobileAds.initialize(context) {
                    sdkInitialized.set(true)
                    if (holders[request.key] === holder) start()
                }
            }
        }
        return holder
    }

    private fun loadAd(holder: Holder, request: InlineAdRequest) {
        if (holder.loading || holder.ready.value) return
        holder.loading = true
        val adRequest = AdRequest.Builder().build()
        if (request.format == InlineAdFormat.BANNER) {
            val widthDp = request.widthDp.toInt().coerceAtLeast(320)
            val adSize = AdSize.getLargeAnchoredAdaptiveBannerAdSize(context, widthDp)
            val adView = AdView(context)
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
                }
            }
            adView.loadAd(adRequest)
        } else {
            val loader = AdLoader.Builder(context, request.unitId)
                .forNativeAd { nativeAd ->
                    holder.loading = false
                    if (holders[holder.key] !== holder) {
                        nativeAd.destroy()
                        return@forNativeAd
                    }
                    val nativeAdView = bindNativeCard(context, nativeAd)
                    holder.nativeAd?.destroy()
                    holder.nativeAd = nativeAd
                    holder.nativeAdView = nativeAdView
                    holder.ready.value = true
                }
                .withAdListener(object : AdListener() {
                    override fun onAdFailedToLoad(error: LoadAdError) {
                        holder.loading = false
                        holder.ready.value = false
                    }
                })
                .build()
            loader.loadAd(adRequest)
        }
    }

    @Composable
    override fun Render(request: InlineAdRequest, modifier: Modifier) {
        val holder = remember(
            request.key,
            request.unitId,
            request.format,
            request.widthDp,
            request.heightDp,
        ) { obtain(request) }
        if (holder == null || !holder.ready.value) return
        val view = holder.view ?: return
        AndroidView(
            factory = {
                holder.detach()
                view
            },
            modifier = modifier,
        )
    }

    private fun bindNativeCard(context: Context, nativeAd: NativeAd): NativeAdView {
        val adView = LayoutInflater.from(context)
            .inflate(R.layout.inline_ad_native_card, null, false) as NativeAdView
        val headline = adView.findViewById<TextView>(R.id.inline_ad_headline)
        val body = adView.findViewById<TextView>(R.id.inline_ad_body)
        val icon = adView.findViewById<ImageView>(R.id.inline_ad_icon)
        val cta = adView.findViewById<Button>(R.id.inline_ad_cta)
        val media = adView.findViewById<com.google.android.gms.ads.nativead.MediaView>(R.id.inline_ad_media)
        val adChoices = adView.findViewById<AdChoicesView>(R.id.inline_ad_choices)

        adView.headlineView = headline
        adView.bodyView = body
        adView.iconView = icon
        adView.callToActionView = cta
        adView.mediaView = media
        adView.adChoicesView = adChoices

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

    companion object {
        private const val MAX_CACHE = 8
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class InlineAdModule {

    @Binds
    @Singleton
    abstract fun bindInlineAdController(impl: GmsInlineAdController): InlineAdController
}
