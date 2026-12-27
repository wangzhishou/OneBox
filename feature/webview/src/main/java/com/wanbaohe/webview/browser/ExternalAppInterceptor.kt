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

package com.wanbaohe.webview.browser

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build

/**
 * 网页触发的非 Web 外部协议（如 `baiduboxapp://`、`intent://`、`zhihu://` 等）拦截请求。
 *
 * 原则：WebView 永不直接加载非标准协议，彻底杜绝 `ERR_UNKNOWN_URL_SCHEME` 白屏报错页与静默强跳，
 * 而是通过底部克制悬浮提示层把跳转决定权交回给用户。
 */
data class ExternalAppRequest(
    val id: Long = System.nanoTime(),
    val rawUrl: String,
    val scheme: String,
    val appLabel: String?,
    val fallbackUrl: String? = null,
)

internal object ExternalAppInterceptor {

    private val webHandledSchemes = setOf(
        "http",
        "https",
        "about",
        "data",
        "blob",
        "file",
        "content",
        "javascript",
        "ftp",
    )

    private val knownSchemeLabels = mapOf(
        "baiduboxapp" to "百度",
        "baiduboxlite" to "百度极速版",
        "bdnetdisk" to "百度网盘",
        "zhihu" to "知乎",
        "bilibili" to "哔哩哔哩",
        "tbopen" to "淘宝",
        "taobao" to "淘宝",
        "tmall" to "天猫",
        "openapp.jdmobile" to "京东",
        "sinaweibo" to "微博",
        "weibo" to "微博",
        "weixin" to "微信",
        "wechat" to "微信",
        "alipays" to "支付宝",
        "alipay" to "支付宝",
        "snssdk1128" to "抖音",
        "xhsdiscover" to "小红书",
        "kwai" to "快手",
        "pinduoduo" to "拼多多",
        "meituanwaimai" to "美团外卖",
        "imeituan" to "美团",
        "amapuri" to "高德地图",
        "baidumap" to "百度地图",
        "mqq" to "QQ",
        "mqqapi" to "QQ",
        "tg" to "Telegram",
        "whatsapp" to "WhatsApp",
        "twitter" to "X",
        "youtube" to "YouTube",
        "vnd.youtube" to "YouTube",
    )

    private val knownPackageLabels = mapOf(
        "com.baidu.searchbox" to "百度",
        "com.baidu.searchbox.lite" to "百度极速版",
        "com.zhihu.android" to "知乎",
        "tv.danmaku.bili" to "哔哩哔哩",
        "com.taobao.taobao" to "淘宝",
        "com.jingdong.app.mall" to "京东",
        "com.sina.weibo" to "微博",
        "com.tencent.mm" to "微信",
        "com.eg.android.AlipayGphone" to "支付宝",
        "com.ss.android.ugc.aweme" to "抖音",
        "com.xingin.xhs" to "小红书",
    )

    private val systemCommunicationSchemes = setOf(
        "tel",
        "mailto",
        "sms",
        "smsto",
        "geo",
    )

    fun isWebHandledScheme(uri: Uri): Boolean {
        val scheme = uri.scheme?.lowercase() ?: return true
        return scheme in webHandledSchemes
    }

    fun isSystemCommunicationScheme(scheme: String): Boolean =
        scheme.lowercase() in systemCommunicationSchemes

    fun inspect(context: Context, uri: Uri): ExternalAppRequest? {
        val scheme = uri.scheme?.lowercase() ?: return null
        if (scheme in webHandledSchemes) return null
        val rawUrl = uri.toString()
        val parsedIntent = buildLaunchIntent(rawUrl, scheme)
        val fallbackUrl = parsedIntent
            ?.getStringExtra("browser_fallback_url")
            ?.takeIf { it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true) }

        val resolvedLabel = parsedIntent?.let { resolveAppLabel(context, it) }
            ?: parsedIntent?.`package`?.let { knownPackageLabels[it] }
            ?: knownSchemeLabels[scheme]

        return ExternalAppRequest(
            rawUrl = rawUrl,
            scheme = scheme,
            appLabel = resolvedLabel,
            fallbackUrl = fallbackUrl,
        )
    }

    fun launch(context: Context, request: ExternalAppRequest): Boolean {
        val intent = buildLaunchIntent(request.rawUrl, request.scheme) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrElse { false }
    }

    private fun buildLaunchIntent(rawUrl: String, scheme: String): Intent? {
        return runCatching {
            if (scheme == "intent") {
                Intent.parseUri(rawUrl, Intent.URI_INTENT_SCHEME).apply {
                    addCategory(Intent.CATEGORY_BROWSABLE)
                    component = null
                    selector = null
                }
            } else {
                Intent(Intent.ACTION_VIEW, Uri.parse(rawUrl)).apply {
                    addCategory(Intent.CATEGORY_BROWSABLE)
                }
            }
        }.getOrNull()
    }

    private fun resolveAppLabel(context: Context, intent: Intent): String? {
        return runCatching {
            val pm = context.packageManager
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.resolveActivity(intent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
            }
            val pkg = info?.activityInfo?.packageName ?: return@runCatching null
            if (pkg == context.packageName || pkg == "android") return@runCatching null
            info.loadLabel(pm).toString().takeIf { it.isNotBlank() }
        }.getOrNull()
    }
}
