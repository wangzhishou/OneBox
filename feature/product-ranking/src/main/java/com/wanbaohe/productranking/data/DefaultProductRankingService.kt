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

package com.wanbaohe.productranking.data

import com.shifenmiao.model.remote.ProductDto
import com.shifenmiao.model.remote.ProductLinkRequest
import com.shifenmiao.network.api.ApiService
import com.wanbaohe.productranking.domain.ProductRankingService
import com.wanbaohe.productranking.domain.model.Product
import com.wanbaohe.productranking.domain.model.ProductLink
import com.wanbaohe.productranking.domain.model.ProductProvider
import com.wanbaohe.productranking.domain.model.ProductRankingPage
import com.wanbaohe.productranking.domain.model.ProductRankingTab
import kotlinx.coroutines.CancellationException
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class DefaultProductRankingService @Inject constructor(
    private val apiService: ApiService,
) : ProductRankingService {

    override suspend fun fetchProducts(
        tab: ProductRankingTab,
        page: Int,
        keyword: String,
        provider: ProductProvider,
    ): Result<ProductRankingPage> = runProductRequest {
        val response = apiService.fetchProductRanking(
            provider = provider.apiValue,
            tab = tab.apiValue,
            page = page,
            keyword = keyword.ifBlank { null },
        )
        if (!response.isSuccessful) throw IOException("Product ranking HTTP ${response.code()}")
        val data = response.body()?.data ?: throw IOException("Empty product ranking response")
        if (ProductProvider.fromApiValue(data.provider) != provider) {
            throw IOException("Unexpected product provider")
        }
        ProductRankingPage(
            provider = provider,
            page = data.page,
            hasMore = data.hasMore,
            products = data.products.mapNotNull(ProductDto::toDomain),
        )
    }

    override suspend fun createProductLink(product: Product): Result<ProductLink> = runProductRequest {
        val response = apiService.createProductLink(
            ProductLinkRequest(
                provider = product.provider.apiValue,
                productUrl = product.detailUrl,
                productExt = product.ext,
            )
        )
        if (!response.isSuccessful) throw IOException("Product link HTTP ${response.code()}")
        val data = response.body()?.data ?: throw IOException("Empty product link response")
        if (data.deepLink.isBlank() && data.shareLink.isBlank()) {
            throw IOException("Product link response contains no usable link")
        }
        if (ProductProvider.fromApiValue(data.provider) != product.provider) {
            throw IOException("Unexpected product link provider")
        }
        ProductLink(
            provider = product.provider,
            deepLink = data.deepLink,
            shareLink = data.shareLink,
        )
    }

    private suspend fun <T> runProductRequest(block: suspend () -> T): Result<T> {
        return try {
            Result.success(block())
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Result.failure(error)
        }
    }
}

private fun ProductDto.toDomain(): Product? {
    val productProvider = ProductProvider.fromApiValue(provider) ?: return null
    if (id.isBlank() || title.isBlank() || cover.isBlank() || detailUrl.isBlank()) return null
    return Product(
        provider = productProvider,
        id = id,
        title = title,
        cover = cover,
        detailUrl = detailUrl,
        ext = ext,
        price = price,
        couponPrice = couponPrice,
        sales = sales,
        shopName = shopName,
        postFree = postFree,
        rank = rank,
    )
}
