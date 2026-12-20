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

package com.wanbaohe.wallpapersexport.domain.model

import androidx.compose.runtime.Immutable

enum class BingWallpaperOrientation {
    PORTRAIT,
    LANDSCAPE,
}

@Immutable
data class BingWallpaperCategory(
    val id: String,
    val name: String,
)

@Immutable
data class BingWallpaperCatalog(
    val wallpapers: List<BingWallpaper>,
    val categories: List<BingWallpaperCategory>,
)

@Immutable
data class BingWallpaper(
    val id: String,
    val startDate: String,
    val title: String,
    val copyright: String,
    val landscapeUrl: String,
    val landscapeThumbnailUrl: String,
    val portraitUrl: String,
    val portraitThumbnailUrl: String,
    val categoryIds: List<String>,
) {
    val formattedDate: String
        get() = if (startDate.length == 8) {
            "${startDate.substring(0, 4)}-${startDate.substring(4, 6)}-${startDate.substring(6, 8)}"
        } else {
            startDate
        }

    val hasPortraitImage: Boolean
        get() = portraitUrl.isNotBlank() || portraitThumbnailUrl.isNotBlank()

    fun thumbnailUrl(orientation: BingWallpaperOrientation): String = when (orientation) {
        BingWallpaperOrientation.PORTRAIT -> portraitThumbnailUrl
            .ifBlank { portraitUrl }
            .ifBlank { landscapeThumbnailUrl }
            .ifBlank { landscapeUrl }

        BingWallpaperOrientation.LANDSCAPE -> landscapeThumbnailUrl.ifBlank { landscapeUrl }
    }

    fun fullUrl(
        orientation: BingWallpaperOrientation,
        portraitFallback: Boolean = false,
    ): String = when (orientation) {
        BingWallpaperOrientation.PORTRAIT -> {
            if (portraitFallback) {
                landscapeUrl
            } else {
                portraitUrl.ifBlank { portraitThumbnailUrl }.ifBlank { landscapeUrl }
            }
        }

        BingWallpaperOrientation.LANDSCAPE -> landscapeUrl
    }

    fun fallbackUrl(): String = landscapeUrl
}

fun List<BingWallpaper>.filterByCategory(categoryId: String?): List<BingWallpaper> {
    if (categoryId == null) return this
    return filter { categoryId in it.categoryIds }
}

sealed interface BingWallpapersState {
    data object Loading : BingWallpapersState
    data class Success(
        val wallpapers: List<BingWallpaper>,
        val categories: List<BingWallpaperCategory> = emptyList(),
    ) : BingWallpapersState

    data class Error(val message: String?) : BingWallpapersState
}
