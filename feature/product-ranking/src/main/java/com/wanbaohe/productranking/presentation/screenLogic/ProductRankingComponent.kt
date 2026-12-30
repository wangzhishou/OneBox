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

package com.wanbaohe.productranking.presentation.screenLogic

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.arkivanov.decompose.ComponentContext
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.productranking.domain.ProductRankingService
import com.wanbaohe.productranking.domain.model.Product
import com.wanbaohe.productranking.domain.model.ProductLink
import com.wanbaohe.productranking.domain.model.ProductRankingTab
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Job

@Immutable
data class ProductTabState(
    val products: List<Product> = emptyList(),
    val keyword: String = "",
    val page: Int = 0,
    val hasMore: Boolean = true,
    val initialized: Boolean = false,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val isError: Boolean = false,
    val appendError: Boolean = false,
)

class ProductRankingComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val onGoBack: () -> Unit,
    private val productRankingService: ProductRankingService,
    dispatchersHolder: DispatchersHolder,
) : BaseComponent(dispatchersHolder, componentContext) {

    private val states = mutableStateMapOf<ProductRankingTab, ProductTabState>().apply {
        ProductRankingTab.entries.forEach { put(it, ProductTabState()) }
    }
    private val jobs = mutableMapOf<ProductRankingTab, Job>()
    private val requestIds = mutableMapOf<ProductRankingTab, Long>()

    var activeTab by mutableStateOf(ProductRankingTab.FEATURED)
        private set

    var openingProductId by mutableStateOf<String?>(null)
        private set

    fun state(tab: ProductRankingTab): ProductTabState =
        states[tab] ?: ProductTabState()

    fun selectTab(tab: ProductRankingTab) {
        activeTab = tab
    }

    fun loadInitial(
        tab: ProductRankingTab,
        forceRefresh: Boolean = false,
        keyword: String = state(tab).keyword,
    ) {
        val current = state(tab)
        val keywordChanged = current.keyword != keyword
        if (!keywordChanged && (current.isLoading || current.isRefreshing || current.isLoadingMore)) return
        if (current.initialized && !keywordChanged && !forceRefresh) return
        val requestId = nextRequestId(tab)
        jobs[tab]?.cancel()
        states[tab] = if (keywordChanged) {
            ProductTabState(keyword = keyword, isLoading = true)
        } else {
            current.copy(
                isLoading = current.products.isEmpty(),
                isRefreshing = current.products.isNotEmpty(),
                isError = false,
                appendError = false,
            )
        }
        jobs[tab] = componentScope.launch {
            try {
                productRankingService.fetchProducts(tab, page = 1, keyword = keyword)
                    .onSuccess { result ->
                        if (requestIds[tab] != requestId) return@onSuccess
                        states[tab] = ProductTabState(
                            products = result.products.distinctBy(Product::stableId),
                            keyword = keyword,
                            page = result.page,
                            hasMore = result.hasMore,
                            initialized = true,
                        )
                    }
                    .onFailure {
                        if (requestIds[tab] != requestId) return@onFailure
                        val latest = state(tab)
                        states[tab] = latest.copy(
                            initialized = true,
                            isError = latest.products.isEmpty(),
                        )
                        if (latest.products.isNotEmpty()) {
                            AppToastHost.showFailureToast(R.string.product_ranking_load_failed)
                        }
                    }
            } finally {
                if (requestIds[tab] == requestId) {
                    states[tab] = state(tab).copy(isLoading = false, isRefreshing = false)
                }
            }
        }
    }

    fun search(tab: ProductRankingTab, keyword: String) {
        loadInitial(tab, forceRefresh = true, keyword = keyword.trim())
    }

    fun loadNextPage(tab: ProductRankingTab) {
        val current = state(tab)
        if (!current.initialized || !current.hasMore || current.isLoading ||
            current.isRefreshing || current.isLoadingMore
        ) return
        val requestId = nextRequestId(tab)
        states[tab] = current.copy(isLoadingMore = true, appendError = false)
        jobs[tab] = componentScope.launch {
            try {
                productRankingService.fetchProducts(tab, page = current.page + 1, keyword = current.keyword)
                    .onSuccess { result ->
                        if (requestIds[tab] != requestId) return@onSuccess
                        val latest = state(tab)
                        val knownIds = latest.products.mapTo(HashSet(), Product::stableId)
                        states[tab] = latest.copy(
                            products = latest.products + result.products.filterNot { it.stableId in knownIds },
                            page = result.page,
                            hasMore = result.hasMore,
                            appendError = false,
                        )
                    }
                    .onFailure {
                        if (requestIds[tab] != requestId) return@onFailure
                        states[tab] = state(tab).copy(appendError = true)
                        AppToastHost.showFailureToast(R.string.product_ranking_load_failed)
                    }
            } finally {
                if (requestIds[tab] == requestId) {
                    states[tab] = state(tab).copy(isLoadingMore = false)
                }
            }
        }
    }

    fun openProduct(
        product: Product,
        onOpen: (ProductLink) -> Unit,
    ) {
        if (openingProductId != null) return
        openingProductId = product.stableId
        componentScope.launch {
            try {
                productRankingService.createProductLink(product)
                    .onSuccess(onOpen)
                    .onFailure {
                        AppToastHost.showFailureToast(R.string.product_ranking_link_failed)
                    }
            } finally {
                openingProductId = null
            }
        }
    }

    private fun nextRequestId(tab: ProductRankingTab): Long {
        val next = (requestIds[tab] ?: 0L) + 1L
        requestIds[tab] = next
        return next
    }

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            onGoBack: () -> Unit,
        ): ProductRankingComponent
    }
}
