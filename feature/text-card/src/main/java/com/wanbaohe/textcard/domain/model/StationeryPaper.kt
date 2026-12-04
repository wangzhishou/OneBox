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
enum class NineSliceMiddleMode {
    Tile,
    Stretch,
}

/**
 * 单图纵向三段切片配置：固定顶部抬头与底部落款，中段按 [middleMode] 平铺或拉伸，
 * 使一张完整信纸同时支持分页卡片与任意长度的长图。
 */
@Serializable
data class NineSliceSpec(
    val topRatio: Float,
    val bottomRatio: Float,
    val middleMode: NineSliceMiddleMode = NineSliceMiddleMode.Tile,
) {
    companion object {
        const val MAX_EDGE_RATIO = 0.45f
        const val MAX_TOTAL_RATIO = 0.9f

        fun fromRatios(
            topRatio: Float?,
            bottomRatio: Float?,
            middleMode: NineSliceMiddleMode = NineSliceMiddleMode.Tile,
        ): NineSliceSpec? {
            if (topRatio == null || bottomRatio == null) return null
            if (!topRatio.isFinite() || !bottomRatio.isFinite()) return null
            if (topRatio !in 0f..MAX_EDGE_RATIO || bottomRatio !in 0f..MAX_EDGE_RATIO) return null
            val sum = topRatio + bottomRatio
            if (sum <= 0f || sum > MAX_TOTAL_RATIO) return null
            return NineSliceSpec(
                topRatio = topRatio,
                bottomRatio = bottomRatio,
                middleMode = middleMode,
            )
        }
    }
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
    val nineSlice: NineSliceSpec? = null,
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
        nineSlice = nineSlice,
    )
}
