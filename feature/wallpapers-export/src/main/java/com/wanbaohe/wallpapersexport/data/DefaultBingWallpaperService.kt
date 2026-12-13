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

package com.wanbaohe.wallpapersexport.data

import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.wallpapersexport.domain.BingWallpaperService
import com.wanbaohe.wallpapersexport.domain.model.BingWallpaper
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONObject
import java.io.IOException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val HOST_CN = "https://cn.bing.com"
private const val HOST_GLOBAL = "https://www.bing.com"
private const val CACHE_TTL_MS = 30 * 60 * 1000L
private const val BATCH_SIZE = 8

@Singleton
internal class DefaultBingWallpaperService @Inject constructor(
    @Named("OpenAICompatibleOkHttpClient") baseOkHttpClient: OkHttpClient,
    dispatchersHolder: DispatchersHolder,
) : BingWallpaperService, DispatchersHolder by dispatchersHolder {

    private data class CacheEntry(
        val fetchedAtMs: Long,
        val items: List<BingWallpaper>,
    )

    // 复用全局无鉴权 OkHttpClient 的连接池与 Dispatcher，不新建线程池且不携带 OneBox 登录态
    private val client: OkHttpClient = baseOkHttpClient.newBuilder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .callTimeout(15, TimeUnit.SECONDS)
        .build()

    private val cache = ConcurrentHashMap<String, CacheEntry>()

    override suspend fun fetchRecentWallpapers(
        locale: Locale,
        forceRefresh: Boolean,
    ): Result<List<BingWallpaper>> = withContext(ioDispatcher) {
        val market = resolveBingMarket(locale)
        val now = System.currentTimeMillis()
        if (!forceRefresh) {
            cache[market]?.takeIf { now - it.fetchedAtMs < CACHE_TTL_MS }?.let { cached ->
                return@withContext Result.success(cached.items)
            }
        }

        val hosts = if (market == "zh-CN") {
            listOf(HOST_CN)
        } else {
            listOf(HOST_GLOBAL, HOST_CN)
        }

        var lastError: Throwable? = null
        for (host in hosts) {
            val attempt = runCatching { fetchAllBatches(host = host, market = market) }
            val items = attempt.getOrNull()
            if (!items.isNullOrEmpty()) {
                cache[market] = CacheEntry(fetchedAtMs = now, items = items)
                return@withContext Result.success(items)
            }
            lastError = attempt.exceptionOrNull()
        }

        Result.failure(lastError ?: IllegalStateException("No Bing wallpapers returned"))
    }

    private suspend fun fetchAllBatches(
        host: String,
        market: String,
    ): List<BingWallpaper> = coroutineScope {
        val firstBatch = async { runCatching { fetchBatch(host = host, idx = 0, market = market) } }
        val secondBatch = async { runCatching { fetchBatch(host = host, idx = 7, market = market) } }

        val firstResult = firstBatch.await()
        val secondResult = secondBatch.await()

        val combined = buildList {
            firstResult.getOrNull()?.let(::addAll)
            secondResult.getOrNull()?.let(::addAll)
        }
        if (combined.isEmpty()) {
            throw firstResult.exceptionOrNull()
                ?: secondResult.exceptionOrNull()
                ?: IllegalStateException("No Bing wallpapers returned")
        }

        val merged = LinkedHashMap<String, BingWallpaper>()
        combined
            .sortedByDescending { it.startDate }
            .forEach { wallpaper ->
                merged.putIfAbsent(wallpaper.urlBase, wallpaper)
            }
        merged.values.toList()
    }

    private suspend fun fetchBatch(
        host: String,
        idx: Int,
        market: String,
    ): List<BingWallpaper> {
        val url = "$host/HPImageArchive.aspx?format=js&idx=$idx&n=$BATCH_SIZE&mkt=$market"
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("Accept-Language", market)
            .build()

        val body = client.newCall(request).awaitBodyString()
        return parseImages(body = body, host = host)
    }

    private suspend fun Call.awaitBodyString(): String = suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { cancel() }
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (continuation.isActive) {
                    continuation.resumeWithException(e)
                }
            }

            override fun onResponse(call: Call, response: Response) {
                response.use { res ->
                    if (!res.isSuccessful) {
                        if (continuation.isActive) {
                            continuation.resumeWithException(IllegalStateException("HTTP ${res.code}"))
                        }
                        return
                    }
                    try {
                        val body = res.body.string()
                        if (continuation.isActive) {
                            continuation.resume(body)
                        }
                    } catch (e: IOException) {
                        if (continuation.isActive) {
                            continuation.resumeWithException(e)
                        }
                    }
                }
            }
        })
    }

    private fun parseImages(
        body: String,
        host: String,
    ): List<BingWallpaper> {
        val root = JSONObject(body)
        val images = root.optJSONArray("images") ?: return emptyList()
        val result = ArrayList<BingWallpaper>(images.length())
        for (i in 0 until images.length()) {
            val item = images.optJSONObject(i) ?: continue
            val urlBase = item.optString("urlbase").trim()
            if (urlBase.isEmpty()) continue
            val startDate = item.optString("startdate").trim()
            val rawCopyright = item.optString("copyright").trim()
            val rawTitle = item.optString("title").trim()
            val resolvedTitle = rawTitle.ifEmpty {
                rawCopyright.substringBefore(" (").substringBefore("（").trim()
            }
            val defaultPath = item.optString("url").trim()
            val defaultUrl = when {
                defaultPath.startsWith("http") -> defaultPath
                defaultPath.startsWith("/") -> "$host$defaultPath"
                else -> "$host${urlBase}_1920x1080.jpg"
            }

            result.add(
                BingWallpaper(
                    id = urlBase,
                    startDate = startDate,
                    title = resolvedTitle,
                    copyright = rawCopyright,
                    urlBase = urlBase,
                    host = host,
                    defaultUrl = defaultUrl,
                )
            )
        }
        return result
    }

    private fun resolveBingMarket(locale: Locale): String {
        val lang = locale.language.lowercase(Locale.ROOT)
        val country = locale.country.uppercase(Locale.ROOT)
        val script = locale.script.lowercase(Locale.ROOT)
        return when (lang) {
            "zh" -> when {
                script == "hant" || country in setOf("TW", "HK", "MO") -> "zh-TW"
                else -> "zh-CN"
            }
            "ja" -> "ja-JP"
            "ko" -> "ko-KR"
            "de" -> "de-DE"
            "fr" -> "fr-FR"
            "es" -> "es-ES"
            "it" -> "it-IT"
            "pt" -> "pt-BR"
            "ru" -> "ru-RU"
            "ar" -> "ar-SA"
            "hi" -> "en-IN"
            "pl" -> "pl-PL"
            "tr" -> "tr-TR"
            "vi" -> "vi-VN"
            "th" -> "th-TH"
            "uk" -> "uk-UA"
            "id", "in" -> "id-ID"
            "fil", "tl" -> "en-PH"
            "en" -> if (country == "GB") "en-GB" else "en-US"
            else -> "en-US"
        }
    }
}
