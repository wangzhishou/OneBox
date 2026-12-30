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

package com.wanbaohe.productranking.domain.model

import androidx.compose.runtime.Immutable

@Immutable
enum class ProductRankingTab(val apiValue: String) {
    FEATURED("featured"),
    TODAY("today"),
}

enum class ProductProvider(
    val apiValue: String,
    val deepLinkSchemes: Set<String>,
) {
    CSJ(apiValue = "csj", deepLinkSchemes = setOf("snssdk1128")),
    PDD(apiValue = "pdd", deepLinkSchemes = setOf("pinduoduo"));

    companion object {
        fun fromApiValue(value: String): ProductProvider? = entries.find {
            it.apiValue == value.trim().lowercase()
        }
    }
}

@Immutable
data class Product(
    val provider: ProductProvider,
    val id: String,
    val title: String,
    val cover: String,
    val detailUrl: String,
    val ext: String,
    val price: Long,
    val couponPrice: Long,
    val sales: Long,
    val shopName: String,
    val postFree: Boolean,
    val rank: Int,
) {
    val stableId: String = "${provider.apiValue}:$id"

    val displayPrice: Long
        get() = couponPrice.takeIf { it > 0 } ?: price

    val hasDiscount: Boolean
        get() = couponPrice > 0 && couponPrice < price
}

@Immutable
data class ProductRankingPage(
    val provider: ProductProvider,
    val page: Int,
    val hasMore: Boolean,
    val products: List<Product>,
)

@Immutable
data class ProductLink(
    val provider: ProductProvider,
    val deepLink: String,
    val shareLink: String,
)
