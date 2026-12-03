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

package com.wanbaohe.textcard.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class ContentInsets(
    val top: Float = DefaultRatio,
    val bottom: Float = DefaultRatio,
    val left: Float = DefaultRatio,
    val right: Float = DefaultRatio,
) {
    companion object {
        const val DefaultRatio = 0.075f
        val Default = ContentInsets()
    }
}

@Serializable
enum class LongImageMode {
    PaginateOnly,
    Tile,
    NineSlice,
}

@Serializable
data class StationeryPaper(
    val documentId: String,
    val title: String,
    val category: String,
    val categoryLabel: String,
    val width: Int,
    val height: Int,
    val thumbnailUrl: String,
    val imageUrl: String,
    val updatedAt: String,
    val insets: ContentInsets = ContentInsets.Default,
    val defaultTextColor: Long = 0xFF1F1F1F,
    val isDark: Boolean = false,
    val longImageMode: LongImageMode = LongImageMode.PaginateOnly,
) {
    fun toBackground(localPath: String? = null) = BackgroundSpec.Stationery(
        paperId = documentId,
        title = title,
        localPath = localPath,
        imageUrl = imageUrl,
        thumbnailUrl = thumbnailUrl,
        nativeWidth = width,
        nativeHeight = height,
        updatedAt = updatedAt,
        insets = insets,
        defaultTextColor = defaultTextColor,
        isDark = isDark,
        longImageMode = longImageMode,
    )
}
