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
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.textcard.data.paper

import android.util.AtomicFile
import com.shifenmiao.network.NetworkBuilder
import com.shifenmiao.network.api.ApiService
import com.shifenmiao.network.model.textcard.TextCardStationery
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.logger.makeLog
import com.wanbaohe.core.storage.AppStorageRegistry
import com.wanbaohe.core.storage.StorageDirectory
import com.wanbaohe.textcard.domain.TextCardPaperRepository
import com.wanbaohe.textcard.domain.model.BackgroundSpec
import com.wanbaohe.textcard.domain.model.ContentInsets
import com.wanbaohe.textcard.domain.model.LongImageMode
import com.wanbaohe.textcard.domain.model.NineSliceMiddleMode
import com.wanbaohe.textcard.domain.model.NineSliceSpec
import com.wanbaohe.textcard.domain.model.StationeryPaper
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class StationeryRepository @Inject constructor(
    private val storageRegistry: AppStorageRegistry,
    private val apiService: ApiService,
    private val dispatchersHolder: DispatchersHolder,
) : TextCardPaperRepository {

    private val papersDir: File
        get() = storageRegistry.dir(StorageDirectory.TEXT_CARD_PAPERS)

    private val manifestFile: File
        get() = File(papersDir, ManifestName)

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val downloads = ConcurrentHashMap<String, Deferred<String?>>()

    override suspend fun loadCachedPapers(): List<StationeryPaper> =
        withContext(dispatchersHolder.ioDispatcher) {
            storageRegistry.prepare(StorageDirectory.TEXT_CARD_PAPERS)
            readManifest()
        }

    override suspend fun refreshPapers(): List<StationeryPaper> =
        withContext(dispatchersHolder.ioDispatcher) {
            storageRegistry.prepare(StorageDirectory.TEXT_CARD_PAPERS)
            val cached = readManifest()
            val fresh = runCatching { fetchAllPages() }
                .onFailure { it.makeLog("TextCardStationery") }
                .getOrNull() ?: return@withContext cached
            writeManifest(fresh)
            fresh
        }

    override suspend fun ensureOriginal(stationery: BackgroundSpec.Stationery): String? =
        withContext(dispatchersHolder.ioDispatcher) {
            storageRegistry.prepare(StorageDirectory.TEXT_CARD_PAPERS)
            stationery.localPath?.let(::File)?.takeIf { it.isFile && it.length() > 0L }
                ?.let { return@withContext it.absolutePath }
            val destination = originalFile(stationery)
            if (destination.isFile && destination.length() > 0L) {
                return@withContext destination.absolutePath
            }
            val key = destination.name
            downloads[key]?.let { return@withContext it.await() }
            val created = async(start = CoroutineStart.LAZY) {
                downloadOriginal(stationery.imageUrl, destination)
            }
            val active = downloads.putIfAbsent(key, created)
            if (active != null) {
                created.cancel()
                return@withContext active.await()
            }
            created.start()
            try {
                created.await()
            } finally {
                downloads.remove(key, created)
            }
        }

    private suspend fun fetchAllPages(): List<StationeryPaper> {
        val result = mutableListOf<StationeryPaper>()
        var page = 1
        do {
            val response = apiService.fetchTextCardStationery(page = page)
            if (!response.isSuccessful) throw IOException("Stationery request failed: ${response.code()}")
            val body = response.body() ?: throw IOException("Stationery response is empty")
            result += body.data.mapNotNull(::toDomainPaper)
            val pagination = body.meta.pagination
            if (pagination.page != page) {
                throw IOException("Stationery response page mismatch: expected $page, got ${pagination.page}")
            }
            if (pagination.pageCount <= page) break
            page++
        } while (true)
        return result.distinctBy { it.documentId }
    }

    private fun toDomainPaper(dto: TextCardStationery): StationeryPaper? {
        val image = dto.image ?: return null
        val width = image.width?.takeIf { it in 1..4096 } ?: return null
        val height = image.height?.takeIf { it in 1..16384 } ?: return null
        val imageUrl = resolveUrl(image.url) ?: return null
        val thumbnailUrl = resolveUrl(
            image.formats?.small?.url?.takeIf(String::isNotBlank)
                ?: image.formats?.thumbnail?.url?.takeIf(String::isNotBlank)
                ?: image.url
        ) ?: imageUrl
        if (dto.documentId.isBlank() || dto.title.isBlank()) return null
        val insets = dto.contentInsets?.let {
            ContentInsets(
                top = it.top.validInset(),
                bottom = it.bottom.validInset(),
                left = it.left.validInset(),
                right = it.right.validInset(),
            )
        } ?: ContentInsets.Default
        val parsedNineSlice = NineSliceSpec.fromRatios(
            topRatio = dto.sliceTopRatio,
            bottomRatio = dto.sliceBottomRatio,
            middleMode = when (dto.sliceMiddleMode.lowercase()) {
                "stretch" -> NineSliceMiddleMode.Stretch
                else -> NineSliceMiddleMode.Tile
            },
        )
        val longImageMode = when (dto.longImageMode) {
            "tile" -> LongImageMode.Tile
            "nine_slice" -> if (parsedNineSlice != null) {
                LongImageMode.NineSlice
            } else {
                LongImageMode.PaginateOnly
            }
            else -> LongImageMode.PaginateOnly
        }
        return StationeryPaper(
            documentId = dto.documentId,
            title = dto.title,
            category = dto.category.ifBlank { "uncategorized" },
            categoryLabel = dto.categoryLabel.ifBlank { dto.category },
            width = width,
            height = height,
            thumbnailUrl = thumbnailUrl,
            imageUrl = imageUrl,
            updatedAt = dto.updatedAt,
            insets = insets,
            defaultTextColor = parseTextColor(dto.defaultTextColor, dto.isDark),
            isDark = dto.isDark,
            longImageMode = longImageMode,
            nineSlice = if (longImageMode == LongImageMode.NineSlice) parsedNineSlice else null,
        )
    }

    private fun readManifest(): List<StationeryPaper> {
        val file = manifestFile
        if (!file.isFile) return emptyList()
        return runCatching {
            AtomicFile(file).openRead().bufferedReader().use { reader ->
                json.decodeFromString<List<StationeryPaper>>(reader.readText())
            }.filter { it.documentId.isNotBlank() && it.imageUrl.isNotBlank() }
        }.onFailure { it.makeLog("TextCardStationeryCache") }
            .getOrDefault(emptyList())
    }

    private fun writeManifest(papers: List<StationeryPaper>) {
        val atomic = AtomicFile(manifestFile)
        val output = atomic.startWrite()
        try {
            output.write(json.encodeToString(papers).toByteArray(Charsets.UTF_8))
            output.flush()
            output.fd.sync()
            atomic.finishWrite(output)
        } catch (failure: Throwable) {
            atomic.failWrite(output)
            throw failure
        }
    }

    private fun downloadOriginal(url: String, destination: File): String? {
        val pending = File(destination.path + ".tmp")
        return runCatching {
            pending.delete()
            client.newCall(Request.Builder().url(url).build()).execute().use { response ->
                if (!response.isSuccessful) throw IOException("Image download failed: ${response.code}")
                val body = response.body
                val expectedBytes = body.contentLength()
                val written = FileOutputStream(pending).use { output ->
                    body.byteStream().use { input -> input.copyTo(output) }.also {
                        output.flush()
                        output.fd.sync()
                    }
                }
                if (written <= 0L || expectedBytes >= 0L && written != expectedBytes) {
                    throw IOException("Incomplete stationery download")
                }
            }
            if (!pending.renameTo(destination)) throw IOException("Could not publish stationery")
            destination.absolutePath
        }.onFailure { it.makeLog("TextCardStationeryDownload") }
            .getOrNull()
            .also { pending.delete() }
    }

    private fun originalFile(stationery: BackgroundSpec.Stationery): File {
        val safeId = unsafeIdChars.replace(stationery.paperId, "_")
            .take(80).ifBlank { "paper" }
        val version = (stationery.updatedAt + stationery.imageUrl).sha256().take(16)
        return File(papersDir, "${safeId}_$version.img")
    }

    private fun resolveUrl(url: String?): String? {
        if (url.isNullOrBlank()) return null
        if (url.startsWith("https://") || url.startsWith("http://")) return url
        val base = NetworkBuilder.getBaseUrl().trimEnd('/')
        if (base.isBlank()) return null
        return base + if (url.startsWith("/")) url else "/$url"
    }

    private fun parseTextColor(value: String?, isDark: Boolean): Long {
        val parsed = value?.removePrefix("#")
            ?.takeIf { it.matches(Regex("[0-9a-fA-F]{6}")) }
            ?.let { runCatching { it.toLong(16) or 0xFF000000L }.getOrNull() }
        return parsed ?: if (isDark) 0xFFF5F5F5 else 0xFF1F1F1F
    }

    private fun Float.validInset(): Float = takeIf { it.isFinite() }
        ?.coerceIn(0.03f, 0.35f) ?: ContentInsets.DefaultRatio

    private fun String.sha256(): String = MessageDigest.getInstance("SHA-256")
        .digest(toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it.toInt() and 0xff) }

    private companion object {
        const val ManifestName = "stationery_manifest.json"
        val unsafeIdChars = Regex("[^A-Za-z0-9_-]")
    }
}
