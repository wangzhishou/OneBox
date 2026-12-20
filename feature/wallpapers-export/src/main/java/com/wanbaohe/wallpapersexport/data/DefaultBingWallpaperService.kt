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

package com.wanbaohe.wallpapersexport.data

import com.shifenmiao.model.remote.WallpaperCategoryDto
import com.shifenmiao.model.remote.WallpaperDto
import com.shifenmiao.network.api.ApiService
import com.wanbaohe.wallpapersexport.domain.BingWallpaperService
import com.wanbaohe.wallpapersexport.domain.model.BingWallpaper
import com.wanbaohe.wallpapersexport.domain.model.BingWallpaperCatalog
import com.wanbaohe.wallpapersexport.domain.model.BingWallpaperCategory
import kotlinx.coroutines.CancellationException
import java.io.IOException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

private const val CACHE_TTL_MS = 30 * 60 * 1000L

@Singleton
internal class DefaultBingWallpaperService @Inject constructor(
    private val apiService: ApiService,
) : BingWallpaperService {

    private data class CacheEntry(
        val fetchedAtMs: Long,
        val catalog: BingWallpaperCatalog,
    )

    private val cache = ConcurrentHashMap<String, CacheEntry>()

    override suspend fun fetchRecentWallpapers(
        locale: Locale,
        forceRefresh: Boolean,
    ): Result<BingWallpaperCatalog> {
        val cacheKey = locale.toLanguageTag()
        val now = System.currentTimeMillis()
        if (!forceRefresh) {
            cache[cacheKey]?.takeIf { now - it.fetchedAtMs < CACHE_TTL_MS }?.let { cached ->
                return Result.success(cached.catalog)
            }
        }

        return try {
            val response = apiService.fetchWallpapers(
                forceRefresh = true.takeIf { forceRefresh },
            )
            if (!response.isSuccessful) throw IOException("Wallpaper catalog HTTP ${response.code()}")
            val data = response.body()?.data ?: throw IOException("Empty wallpaper catalog response")
            val wallpapers = data.wallpapers
                .mapNotNull(WallpaperDto::toDomain)
                .ifEmpty { throw IOException("No wallpapers returned") }
            val catalog = BingWallpaperCatalog(
                wallpapers = wallpapers,
                categories = data.categories.mapNotNull(WallpaperCategoryDto::toDomain),
            )
            cache[cacheKey] = CacheEntry(fetchedAtMs = now, catalog = catalog)
            Result.success(catalog)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Result.failure(error)
        }
    }
}

private fun WallpaperDto.toDomain(): BingWallpaper? {
    if (id.isBlank() || landscapeUrl.isBlank()) return null
    return BingWallpaper(
        id = id,
        startDate = wallpaperDate,
        title = title,
        copyright = copyright,
        landscapeUrl = landscapeUrl,
        landscapeThumbnailUrl = landscapeThumbnailUrl,
        portraitUrl = portraitUrl,
        portraitThumbnailUrl = portraitThumbnailUrl,
        categoryIds = categoryIds,
    )
}

private fun WallpaperCategoryDto.toDomain(): BingWallpaperCategory? {
    if (id.isBlank() || name.isBlank()) return null
    return BingWallpaperCategory(id = id, name = name)
}
