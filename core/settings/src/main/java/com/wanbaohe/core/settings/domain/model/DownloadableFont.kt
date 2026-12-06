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

package com.wanbaohe.core.settings.domain.model

/**
 * 可下载字体。目录与下载镜像全部由后台 `/api/fonts/catalog` 下发,
 * 客户端不再内置字体清单/下载地址,换镜像或上新字体无需发版。
 */
data class DownloadableFont(
    val id: String,
    val urls: List<String> = emptyList(),
    val fileName: String,
    val approxSizeMb: Float? = null,
    val name: String? = null,
    val subtitle: String? = null,
    val previewText: String? = null,
    val previewImageUrl: String? = null,
    val badge: String? = null,
    val categoryIds: List<String> = emptyList(),
    val order: Int = 0,
    val sha256: String? = null,
)

data class FontCategory(
    val id: String,
    val name: String? = null,
    val order: Int = 0,
)

data class FontCatalogSnapshot(
    val fonts: List<DownloadableFont>,
    val categories: List<FontCategory>,
) {
    companion object {
        val Empty = FontCatalogSnapshot(emptyList(), emptyList())
    }
}

fun DownloadableFont.displayName(): String =
    name?.takeIf { it.isNotBlank() } ?: id

fun FontCategory.displayName(): String =
    name?.takeIf { it.isNotBlank() } ?: id
