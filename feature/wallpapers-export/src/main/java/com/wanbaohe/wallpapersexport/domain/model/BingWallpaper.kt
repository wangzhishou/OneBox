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

package com.wanbaohe.wallpapersexport.domain.model

import androidx.compose.runtime.Immutable

enum class BingWallpaperOrientation {
    PORTRAIT,
    LANDSCAPE,
}

@Immutable
data class BingWallpaper(
    val id: String,
    val startDate: String,
    val title: String,
    val copyright: String,
    val urlBase: String,
    val host: String,
    val defaultUrl: String,
) {
    val formattedDate: String
        get() = if (startDate.length == 8) {
            "${startDate.substring(0, 4)}-${startDate.substring(4, 6)}-${startDate.substring(6, 8)}"
        } else {
            startDate
        }

    fun thumbnailUrl(orientation: BingWallpaperOrientation): String = when (orientation) {
        BingWallpaperOrientation.PORTRAIT -> "$host${urlBase}_720x1280.jpg"
        BingWallpaperOrientation.LANDSCAPE -> "$host${urlBase}_800x480.jpg"
    }

    fun fullUrl(
        orientation: BingWallpaperOrientation,
        portraitFallback: Boolean = false,
    ): String = when (orientation) {
        BingWallpaperOrientation.PORTRAIT -> {
            if (portraitFallback) defaultUrl else "$host${urlBase}_1080x1920.jpg"
        }

        // 横屏使用接口保证存在的 1920x1080 原图，避免 _UHD 404 以及多页预加载时的内存峰值
        BingWallpaperOrientation.LANDSCAPE -> defaultUrl
    }

    fun fallbackUrl(): String = defaultUrl
}

sealed interface BingWallpapersState {
    data object Loading : BingWallpapersState
    data class Success(val wallpapers: List<BingWallpaper>) : BingWallpapersState
    data class Error(val message: String?) : BingWallpapersState
}
