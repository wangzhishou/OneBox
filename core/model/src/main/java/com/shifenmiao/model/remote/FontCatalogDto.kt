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
data class FontCatalogEnvelope(
    val data: FontCatalogDto,
    val meta: FontCatalogMetaDto = FontCatalogMetaDto(),
)

@Serializable
data class FontCatalogMetaDto(
    val catalogVersion: Long = 0,
)

@Serializable
data class FontCatalogDto(
    val locale: String = "",
    val categories: List<FontCategoryDto> = emptyList(),
    val fonts: List<FontDto> = emptyList(),
)

@Serializable
data class FontCategoryDto(
    val id: String,
    val name: String,
    val description: String? = null,
    val coverUrl: String? = null,
    val order: Int = 0,
)

@Serializable
data class FontDto(
    val id: String,
    val name: String,
    val subtitle: String? = null,
    val previewText: String? = null,
    val previewImageUrl: String? = null,
    val badge: String? = null,
    val downloadUrls: List<String> = emptyList(),
    val fileName: String,
    val fileSizeBytes: Long = 0,
    val sha256: String? = null,
    val format: String = "ttf",
    val categoryIds: List<String> = emptyList(),
    val order: Int = 0,
)
