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
import com.shifenmiao.model.common.Meta
import com.shifenmiao.model.common.Pagination
import kotlinx.serialization.Serializable

@Serializable
data class TextCardStationery(
    val documentId: String = "",
    val title: String = "",
    val category: String = "",
    val categoryLabel: String = "",
    val sort: Int = 0,
    val updatedAt: String = "",
    val image: StrapiImage? = null,
    val contentInsets: TextCardContentInsets? = null,
    val defaultTextColor: String? = null,
    val isDark: Boolean = false,
    val longImageMode: String = "paginate_only",
    val sliceTopRatio: Float? = null,
    val sliceBottomRatio: Float? = null,
    val sliceMiddleMode: String = "tile",
)

@Serializable
data class TextCardContentInsets(
    val top: Float = 0.075f,
    val bottom: Float = 0.075f,
    val left: Float = 0.075f,
    val right: Float = 0.075f,
)

@Serializable
data class TextCardStationeryListResponse(
    val data: List<TextCardStationery> = emptyList(),
    val meta: Meta = Meta(pagination = Pagination(page = 1, pageSize = 50, pageCount = 0, total = 0)),
)
