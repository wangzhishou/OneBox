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

package com.shifenmiao.model.remote

import kotlinx.serialization.Serializable

@Serializable
data class WallpaperCatalogEnvelope(
    val data: WallpaperCatalogDto = WallpaperCatalogDto(),
)

@Serializable
data class WallpaperCatalogDto(
    val locale: String = "",
    val categories: List<WallpaperCategoryDto> = emptyList(),
    val wallpapers: List<WallpaperDto> = emptyList(),
)

@Serializable
data class WallpaperCategoryDto(
    val id: String = "",
    val name: String = "",
    val order: Int = 0,
)

@Serializable
data class WallpaperDto(
    val id: String = "",
    val title: String = "",
    val copyright: String = "",
    val source: String = "",
    val wallpaperDate: String = "",
    val landscapeUrl: String = "",
    val landscapeThumbnailUrl: String = "",
    val portraitUrl: String = "",
    val portraitThumbnailUrl: String = "",
    val sortOrder: Int = 0,
    val categoryIds: List<String> = emptyList(),
)
