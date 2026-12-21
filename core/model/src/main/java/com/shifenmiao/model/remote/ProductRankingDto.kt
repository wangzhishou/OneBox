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
data class ProductRankingEnvelope(
    val data: ProductRankingPageDto = ProductRankingPageDto(),
)

@Serializable
data class ProductRankingPageDto(
    val provider: String = "csj",
    val page: Int = 1,
    val hasMore: Boolean = false,
    val products: List<ProductDto> = emptyList(),
)

@Serializable
data class ProductDto(
    val provider: String = "csj",
    val id: String = "",
    val title: String = "",
    val cover: String = "",
    val detailUrl: String = "",
    val ext: String = "",
    val price: Long = 0,
    val couponPrice: Long = 0,
    val sales: Long = 0,
    val shopName: String = "",
    val postFree: Boolean = false,
    val rank: Int = 0,
)

@Serializable
data class ProductLinkRequest(
    val provider: String = "csj",
    val productUrl: String,
    val productExt: String,
)

@Serializable
data class ProductLinkEnvelope(
    val data: ProductLinkDto = ProductLinkDto(),
)

@Serializable
data class ProductLinkDto(
    val provider: String = "csj",
    val deepLink: String = "",
    val shareLink: String = "",
)
