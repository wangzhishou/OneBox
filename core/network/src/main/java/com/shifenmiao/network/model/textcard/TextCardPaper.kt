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

package com.shifenmiao.network.model.textcard

import com.shifenmiao.model.StrapiImage
import kotlinx.serialization.Serializable

/**
 * 后台下发的图文卡片纸张背景(text-card-paper)。
 *
 * sort 约定:1–99 是 1.5.x 及更早版本的「举牌」背景,100 起才是新编辑器可用的整图信纸,
 * 客户端据此过滤,避免旧版人物举牌图混进新信纸列表。
 */
@Serializable
data class TextCardPaper(
    val id: Int = 0,
    val documentId: String = "",
    val title: String = "",
    val sort: Int = 0,
    val updatedAt: String = "",
    val image: StrapiImage? = null,
    // 以下为向后兼容的可选扩展元数据，后端下发时自动启用暗调信纸、自定义安全区与长图九宫格
    val category: String? = null,
    val categoryLabel: String? = null,
    val isDark: Boolean? = null,
    val defaultTextColor: String? = null,
    val insetTop: Float? = null,
    val insetBottom: Float? = null,
    val insetLeft: Float? = null,
    val insetRight: Float? = null,
    val longImageMode: String? = null,
    val nineSliceTop: Float? = null,
    val nineSliceBottom: Float? = null,
)

@Serializable
data class TextCardPaperListResponse(
    val data: List<TextCardPaper> = emptyList(),
)
