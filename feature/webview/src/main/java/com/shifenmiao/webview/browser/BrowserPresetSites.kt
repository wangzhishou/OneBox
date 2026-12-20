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

package com.shifenmiao.webview.browser

import java.util.Locale

internal data class PresetSite(
    val title: String,
    val url: String,
    val faviconUrl: String = url.toFaviconUrl(),
)

/**
 * 根据当前语言/地区返回本地化预置常用网站，未单独适配的语言回落到英文通用列表。
 */
internal object BrowserPresetSites {

    private val englishFallback = listOf(
        PresetSite("Google", "https://www.google.com"),
        PresetSite("YouTube", "https://www.youtube.com"),
        PresetSite("Wikipedia", "https://www.wikipedia.org"),
        PresetSite("Reddit", "https://www.reddit.com"),
        PresetSite("X", "https://x.com"),
        PresetSite("Amazon", "https://www.amazon.com"),
        PresetSite("GitHub", "https://github.com"),
        PresetSite("BBC News", "https://www.bbc.com"),
    )

    private val zhCnSites = listOf(
        PresetSite("百度", "https://www.baidu.com"),
        PresetSite("哔哩哔哩", "https://www.bilibili.com"),
        PresetSite("知乎", "https://www.zhihu.com"),
        PresetSite("微博", "https://www.weibo.com"),
        PresetSite("京东", "https://www.jd.com"),
        PresetSite("淘宝", "https://www.taobao.com"),
        PresetSite("腾讯新闻", "https://news.qq.com"),
        PresetSite("网易", "https://www.163.com"),
    )

    private val zhTwSites = listOf(
        PresetSite("Google", "https://www.google.com.tw"),
        PresetSite("YouTube", "https://www.youtube.com"),
        PresetSite("Yahoo 奇摩", "https://tw.yahoo.com"),
        PresetSite("巴哈姆特", "https://www.gamer.com.tw"),
        PresetSite("Dcard", "https://www.dcard.tw"),
        PresetSite("蝦皮購物", "https://shopee.tw"),
        PresetSite("維基百科", "https://zh.wikipedia.org"),
        PresetSite("PChome", "https://24h.pchome.com.tw"),
    )

    private val zhHkSites = listOf(
        PresetSite("Google", "https://www.google.com.hk"),
        PresetSite("YouTube", "https://www.youtube.com"),
        PresetSite("Yahoo 香港", "https://hk.yahoo.com"),
        PresetSite("LIHKG", "https://lihkg.com"),
        PresetSite("HKTVmall", "https://www.hktvmall.com"),
        PresetSite("香港01", "https://www.hk01.com"),
        PresetSite("OpenRice", "https://www.openrice.com"),
        PresetSite("維基百科", "https://zh.wikipedia.org"),
    )

    private val jaSites = listOf(
        PresetSite("Google", "https://www.google.co.jp"),
        PresetSite("Yahoo!", "https://www.yahoo.co.jp"),
        PresetSite("YouTube", "https://www.youtube.com"),
        PresetSite("X", "https://x.com"),
        PresetSite("Amazon", "https://www.amazon.co.jp"),
        PresetSite("楽天市場", "https://www.rakuten.co.jp"),
        PresetSite("Wikipedia", "https://ja.wikipedia.org"),
        PresetSite("NHK", "https://www.nhk.or.jp"),
    )

    private val koSites = listOf(
        PresetSite("Naver", "https://www.naver.com"),
        PresetSite("Google", "https://www.google.co.kr"),
        PresetSite("YouTube", "https://www.youtube.com"),
        PresetSite("Daum", "https://www.daum.net"),
        PresetSite("Coupang", "https://www.coupang.com"),
        PresetSite("나무위키", "https://namu.wiki"),
        PresetSite("X", "https://x.com"),
        PresetSite("Wikipedia", "https://ko.wikipedia.org"),
    )

    private val deSites = listOf(
        PresetSite("Google", "https://www.google.de"),
        PresetSite("YouTube", "https://www.youtube.com"),
        PresetSite("Wikipedia", "https://de.wikipedia.org"),
        PresetSite("Amazon", "https://www.amazon.de"),
        PresetSite("SPIEGEL", "https://www.spiegel.de"),
        PresetSite("eBay", "https://www.ebay.de"),
        PresetSite("Reddit", "https://www.reddit.com"),
        PresetSite("X", "https://x.com"),
    )

    private val frSites = listOf(
        PresetSite("Google", "https://www.google.fr"),
        PresetSite("YouTube", "https://www.youtube.com"),
        PresetSite("Wikipédia", "https://fr.wikipedia.org"),
        PresetSite("Amazon", "https://www.amazon.fr"),
        PresetSite("Le Monde", "https://www.lemonde.fr"),
        PresetSite("Leboncoin", "https://www.leboncoin.fr"),
        PresetSite("Reddit", "https://www.reddit.com"),
        PresetSite("X", "https://x.com"),
    )

    private val esSites = listOf(
        PresetSite("Google", "https://www.google.com"),
        PresetSite("YouTube", "https://www.youtube.com"),
        PresetSite("Wikipedia", "https://es.wikipedia.org"),
        PresetSite("Amazon", "https://www.amazon.com"),
        PresetSite("Mercado Libre", "https://www.mercadolibre.com"),
        PresetSite("El País", "https://elpais.com"),
        PresetSite("Reddit", "https://www.reddit.com"),
        PresetSite("X", "https://x.com"),
    )

    private val ptBrSites = listOf(
        PresetSite("Google", "https://www.google.com.br"),
        PresetSite("YouTube", "https://www.youtube.com"),
        PresetSite("Globo", "https://www.globo.com"),
        PresetSite("UOL", "https://www.uol.com.br"),
        PresetSite("Mercado Livre", "https://www.mercadolivre.com.br"),
        PresetSite("Amazon", "https://www.amazon.com.br"),
        PresetSite("Wikipédia", "https://pt.wikipedia.org"),
        PresetSite("X", "https://x.com"),
    )

    private val ruSites = listOf(
        PresetSite("Яндекс", "https://ya.ru"),
        PresetSite("ВКонтакте", "https://vk.com"),
        PresetSite("YouTube", "https://www.youtube.com"),
        PresetSite("Википедия", "https://ru.wikipedia.org"),
        PresetSite("Ozon", "https://www.ozon.ru"),
        PresetSite("Wildberries", "https://www.wildberries.ru"),
        PresetSite("Telegram", "https://web.telegram.org"),
        PresetSite("Хабр", "https://habr.com"),
    )

    private val ukSites = listOf(
        PresetSite("Google", "https://www.google.com.ua"),
        PresetSite("YouTube", "https://www.youtube.com"),
        PresetSite("Вікіпедія", "https://uk.wikipedia.org"),
        PresetSite("Rozetka", "https://rozetka.com.ua"),
        PresetSite("OLX", "https://www.olx.ua"),
        PresetSite("Ukr.net", "https://www.ukr.net"),
        PresetSite("Telegram", "https://web.telegram.org"),
        PresetSite("Reddit", "https://www.reddit.com"),
    )

    private val itSites = listOf(
        PresetSite("Google", "https://www.google.it"),
        PresetSite("YouTube", "https://www.youtube.com"),
        PresetSite("Wikipedia", "https://it.wikipedia.org"),
        PresetSite("Amazon", "https://www.amazon.it"),
        PresetSite("Repubblica", "https://www.repubblica.it"),
        PresetSite("Subito", "https://www.subito.it"),
        PresetSite("Reddit", "https://www.reddit.com"),
        PresetSite("X", "https://x.com"),
    )

    private val plSites = listOf(
        PresetSite("Google", "https://www.google.pl"),
        PresetSite("YouTube", "https://www.youtube.com"),
        PresetSite("Allegro", "https://allegro.pl"),
        PresetSite("Onet", "https://www.onet.pl"),
        PresetSite("WP", "https://www.wp.pl"),
        PresetSite("Wikipedia", "https://pl.wikipedia.org"),
        PresetSite("OLX", "https://www.olx.pl"),
        PresetSite("Reddit", "https://www.reddit.com"),
    )

    private val trSites = listOf(
        PresetSite("Google", "https://www.google.com.tr"),
        PresetSite("YouTube", "https://www.youtube.com"),
        PresetSite("Trendyol", "https://www.trendyol.com"),
        PresetSite("Hepsiburada", "https://www.hepsiburada.com"),
        PresetSite("Ekşi Sözlük", "https://eksisozluk.com"),
        PresetSite("Vikipedi", "https://tr.wikipedia.org"),
        PresetSite("Sahibinden", "https://www.sahibinden.com"),
        PresetSite("X", "https://x.com"),
    )

    private val arSites = listOf(
        PresetSite("Google", "https://www.google.com"),
        PresetSite("YouTube", "https://www.youtube.com"),
        PresetSite("ويكيبيديا", "https://ar.wikipedia.org"),
        PresetSite("الجزيرة", "https://www.aljazeera.net"),
        PresetSite("أمازون", "https://www.amazon.sa"),
        PresetSite("BBC عربي", "https://www.bbc.com/arabic"),
        PresetSite("Reddit", "https://www.reddit.com"),
        PresetSite("X", "https://x.com"),
    )

    private val hiSites = listOf(
        PresetSite("Google", "https://www.google.co.in"),
        PresetSite("YouTube", "https://www.youtube.com"),
        PresetSite("Amazon", "https://www.amazon.in"),
        PresetSite("Flipkart", "https://www.flipkart.com"),
        PresetSite("Wikipedia", "https://hi.wikipedia.org"),
        PresetSite("Cricbuzz", "https://www.cricbuzz.com"),
        PresetSite("Reddit", "https://www.reddit.com"),
        PresetSite("X", "https://x.com"),
    )

    private val idSites = listOf(
        PresetSite("Google", "https://www.google.co.id"),
        PresetSite("YouTube", "https://www.youtube.com"),
        PresetSite("Tokopedia", "https://www.tokopedia.com"),
        PresetSite("Shopee", "https://shopee.co.id"),
        PresetSite("Kompas", "https://www.kompas.com"),
        PresetSite("Detik", "https://www.detik.com"),
        PresetSite("Wikipedia", "https://id.wikipedia.org"),
        PresetSite("X", "https://x.com"),
    )

    private val thSites = listOf(
        PresetSite("Google", "https://www.google.co.th"),
        PresetSite("YouTube", "https://www.youtube.com"),
        PresetSite("Shopee", "https://shopee.co.th"),
        PresetSite("Lazada", "https://www.lazada.co.th"),
        PresetSite("Pantip", "https://pantip.com"),
        PresetSite("Sanook", "https://www.sanook.com"),
        PresetSite("Wikipedia", "https://th.wikipedia.org"),
        PresetSite("X", "https://x.com"),
    )

    private val viSites = listOf(
        PresetSite("Google", "https://www.google.com.vn"),
        PresetSite("YouTube", "https://www.youtube.com"),
        PresetSite("Shopee", "https://shopee.vn"),
        PresetSite("VnExpress", "https://vnexpress.net"),
        PresetSite("Dân trí", "https://dantri.com.vn"),
        PresetSite("Tinh tế", "https://tinhte.vn"),
        PresetSite("Wikipedia", "https://vi.wikipedia.org"),
        PresetSite("Facebook", "https://www.facebook.com"),
    )

    private val filSites = listOf(
        PresetSite("Google", "https://www.google.com.ph"),
        PresetSite("YouTube", "https://www.youtube.com"),
        PresetSite("Shopee", "https://shopee.ph"),
        PresetSite("Lazada", "https://www.lazada.com.ph"),
        PresetSite("Facebook", "https://www.facebook.com"),
        PresetSite("Rappler", "https://www.rappler.com"),
        PresetSite("Wikipedia", "https://en.wikipedia.org"),
        PresetSite("Reddit", "https://www.reddit.com"),
    )

    fun forLocale(locale: Locale): List<PresetSite> {
        val lang = locale.language.lowercase(Locale.ROOT)
        val country = locale.country.uppercase(Locale.ROOT)
        val script = locale.script

        return when (lang) {
            "zh" -> when {
                country == "HK" || country == "MO" -> zhHkSites
                country == "TW" || script.equals("Hant", ignoreCase = true) -> zhTwSites
                else -> zhCnSites
            }
            "ja" -> jaSites
            "ko" -> koSites
            "de" -> deSites
            "fr" -> frSites
            "es" -> esSites
            "pt" -> ptBrSites
            "ru" -> ruSites
            "uk" -> ukSites
            "it" -> itSites
            "pl" -> plSites
            "tr" -> trSites
            "ar" -> arSites
            "hi" -> hiSites
            "id", "in" -> idSites
            "th" -> thSites
            "vi" -> viSites
            "fil", "tl" -> filSites
            else -> englishFallback
        }
    }
}
