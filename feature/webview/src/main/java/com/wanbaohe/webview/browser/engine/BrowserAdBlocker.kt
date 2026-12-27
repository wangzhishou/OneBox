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

package com.wanbaohe.webview.browser.engine

import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import java.io.ByteArrayInputStream
import java.util.Locale

/**
 * 零外部依赖、零包体积膨胀的轻量广告与追踪器拦截器：
 * - O(1) 域名后缀链查询（`a.b.c.com` → `b.c.com` → `c.com`），执行在 WebView IO 线程，对渲染帧率零开销；
 * - 永不拦截主文档导航（`request.isForMainFrame`）与站内同源核心请求，避免误杀导致白屏；
 * - 命中后返回空 200 响应（对应 MIME）以消除控制台红错与页面占位塌陷。
 */
object BrowserAdBlocker {

    private val blockedDomains: HashSet<String> = hashSetOf(
        // Google / DoubleClick Ads & Analytics
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "google-analytics.com",
        "googletagmanager.com",
        "googletagservices.com",
        "adservice.google.com",
        "pagead2.googlesyndication.com",
        "tpc.googlesyndication.com",
        "imasdk.googleapis.com",
        // Meta / Social Trackers
        "connect.facebook.net",
        "an.facebook.com",
        "pixel.facebook.com",
        "ads-twitter.com",
        "analytics.twitter.com",
        "ads.linkedin.com",
        "px.ads.linkedin.com",
        "analytics.tiktok.com",
        "ads.tiktok.com",
        "tr.snapchat.com",
        "sc-static.net",
        "ct.pinterest.com",
        // Global Ad Networks & Programmatic SSP/DSP
        "amazon-adsystem.com",
        "adnxs.com",
        "adsrvr.org",
        "criteo.com",
        "criteo.net",
        "outbrain.com",
        "taboola.com",
        "pubmatic.com",
        "rubiconproject.com",
        "openx.net",
        "casalemedia.com",
        "indexww.com",
        "smartadserver.com",
        "sharethrough.com",
        "triplelift.com",
        "3lift.com",
        "yieldmo.com",
        "moatads.com",
        "doubleverify.com",
        "adsafeprotected.com",
        "media.net",
        "bidswitch.net",
        "demdex.net",
        "krxd.net",
        "bluekai.com",
        "rlcdn.com",
        "liadm.com",
        "quantserve.com",
        "scorecardresearch.com",
        "omtrdc.net",
        "2o7.net",
        "branch.io",
        "app.link",
        "adjust.com",
        "appsflyer.com",
        "hotjar.com",
        "fullstory.com",
        "clarity.ms",
        "mixpanel.com",
        "segment.io",
        "segment.com",
        "amplitude.com",
        "braze.com",
        "onesignal.com",
        "newrelic.com",
        "nr-data.net",
        "bugsnag.com",
        "sentry-cdn.com",
        "popads.net",
        "popcash.net",
        "propellerads.com",
        "adsterra.com",
        "exoclick.com",
        "juicyads.com",
        "revcontent.com",
        "mgid.com",
        "zemanta.com",
        "tapad.com",
        "teads.tv",
        "spotxchange.com",
        "springserve.com",
        "vungle.com",
        "applovin.com",
        "unityads.unity3d.com",
        "chartboost.com",
        "inmobi.com",
        "mopub.com",
        "flurry.com",
        "bat.bing.com",
        "ads.yahoo.com",
        "analytics.yahoo.com",
        // China Ad Networks & Telemetry
        "cpro.baidu.com",
        "pos.baidu.com",
        "cbjs.baidu.com",
        "eclick.baidu.com",
        "hm.baidu.com",
        "hmcdn.baidu.com",
        "mobads.baidu.com",
        "als.baidu.com",
        "dup.baidustatic.com",
        "tanx.com",
        "alimama.com",
        "mmstat.com",
        "cnzz.com",
        "umeng.com",
        "umengcloud.com",
        "e.qq.com",
        "gdt.qq.com",
        "l.qq.com",
        "trace.qq.com",
        "beacon.qq.com",
        "pingjs.qq.com",
        "tajs.qq.com",
        "pangolin-sdk-toutiao.com",
        "pglstatp-toutiao.com",
        "snssdk.com",
        "bytedance.map.fastly.net",
        "ad.toutiao.com",
        "dm.toutiao.com",
        "log-hl.snssdk.com",
        "51.la",
        "51yes.com",
        "mediav.com",
        "360fenxi.com",
        "s.360.cn",
        "ad.weibo.com",
        "beacon.sina.com.cn",
        "sax.sina.com.cn",
        "d0.sina.com.cn",
        "g.163.com",
        "nex.163.com",
        "iadmat.nosdn.127.net",
        "jpush.cn",
        "igexin.com",
        "getui.com",
        "talkingdata.com",
        "growingio.com",
        "sensorsdata.cn",
        "miaozhen.com",
        "admaster.com.cn",
        "irs01.com",
        "allyes.com",
        "wrating.com",
        "gridsumdissector.com",
        "doubleclick.cn",
        "googlesyndication.cn",
        "googleadservices.cn",
    )

    private val blockedHostPrefixes = listOf(
        "ad.",
        "ads.",
        "adserver.",
        "adservice.",
        "adsystem.",
        "adtrack.",
        "adclick.",
        "pagead.",
        "pixel.",
        "track.",
        "tracker.",
        "tracking.",
        "telemetry.",
        "metrics.",
        "beacon.",
    )

    private val blockedPathSegments = listOf(
        "/pagead/",
        "/adservice/",
        "/ads/js/",
        "/adserver/",
        "/googleads/",
        "/doubleclick/",
        "/gtag/js",
        "/gtm.js",
        "/fbevents.js",
        "/analytics.js",
    )

    fun shouldBlock(request: WebResourceRequest, pageHost: String?): Boolean {
        if (request.isForMainFrame) return false
        val uri = request.url ?: return false
        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return false
        if (scheme != "http" && scheme != "https") return false
        val host = uri.host?.lowercase(Locale.ROOT) ?: return false
        if (host.isBlank()) return false

        // 不拦截同根域名的核心站点资源（避免误伤站点自身静态脚本），但明确广告子域仍拦截
        val normalizedPage = pageHost?.lowercase(Locale.ROOT)?.removePrefix("www.")
        if (isBlockedDomain(host)) return true

        val isSameSite = !normalizedPage.isNullOrBlank() &&
            (host == normalizedPage || host.endsWith(".$normalizedPage"))
        if (!isSameSite && blockedHostPrefixes.any { host.startsWith(it) }) {
            return true
        }

        val path = uri.path?.lowercase(Locale.ROOT).orEmpty()
        if (path.isNotEmpty() && blockedPathSegments.any { path.contains(it) }) {
            return true
        }
        return false
    }

    private fun isBlockedDomain(host: String): Boolean {
        if (host in blockedDomains) return true
        var dotIndex = host.indexOf('.')
        while (dotIndex > 0 && dotIndex < host.lastIndex) {
            val suffix = host.substring(dotIndex + 1)
            if (suffix in blockedDomains) return true
            dotIndex = host.indexOf('.', dotIndex + 1)
        }
        return false
    }

    fun emptyResponse(uri: Uri?): WebResourceResponse {
        val path = uri?.path?.lowercase(Locale.ROOT).orEmpty()
        val mime = when {
            path.endsWith(".js") -> "application/javascript"
            path.endsWith(".css") -> "text/css"
            path.endsWith(".json") -> "application/json"
            path.endsWith(".png") || path.endsWith(".jpg") || path.endsWith(".webp") || path.endsWith(".gif") -> "image/gif"
            else -> "text/plain"
        }
        return WebResourceResponse(
            mime,
            "utf-8",
            200,
            "Blocked",
            mapOf("X-OneBox-Blocked" to "1"),
            ByteArrayInputStream(ByteArray(0)),
        )
    }
}
